package com.stagecraft.timeline;

import com.stagecraft.animation.Animation;
import com.stagecraft.animation.EffectConfig;
import com.stagecraft.animation.ParamOut;
import com.stagecraft.audio.BeatTracker;
import com.stagecraft.controller.Param;
import com.stagecraft.controller.StageData;
import com.stagecraft.equipment.FixtureBlockEntity;
import com.stagecraft.lighting.FixtureState;
import com.stagecraft.networking.StageNetwork;
import com.stagecraft.networking.StatusPacket;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Motor de execução do show (servidor, 1 por dimensão). 8 executores com cue list + 1 executor de prévia.
 * A cada tick: avança o tempo, calcula os valores de fades de cue e camadas (animações/efeitos),
 * junta tudo por fixture e aplica de uma vez (só há pacote de rede se algo mudou).
 */
public final class ShowEngine {
    public static final int EXECUTORS = ShowData.EXECUTORS, PREVIEW = ShowData.EXECUTORS;
    private static final float DT = 1F / 20F;
    private static final Map<ResourceKey<Level>, ShowEngine> ENGINES = new HashMap<>();

    /** Camada em execução: animação ou efeito, com os valores base de cada fixture capturados no início. */
    private static final class Layer {
        final LayerSpec spec;
        final Animation anim;
        final EffectConfig fx;
        final List<BlockPos> targets = new ArrayList<>();
        final Map<BlockPos, float[]> base = new HashMap<>();
        float time;
        boolean done;

        Layer(LayerSpec spec, Animation anim, EffectConfig fx) {
            this.spec = spec;
            this.anim = anim;
            this.fx = fx;
        }
    }

    private static final class Exec {
        int state;               // 0 parado, 1 rodando, 2 pausado
        int cue = -1;
        float cueTime, cueBeats, fadeDur;
        boolean fading, flash;
        Map<BlockPos, CompoundTag> fadeFrom = new HashMap<>(), fadeTo = new HashMap<>();
        final List<Layer> layers = new ArrayList<>();
        final Map<BlockPos, CompoundTag> original = new HashMap<>();   // para o Release
        final Map<BlockPos, Float> flashSaved = new HashMap<>();
    }

    private final Exec[] ex = new Exec[EXECUTORS + 1];
    private boolean statusDirty = true;
    private int tickCount = 0;
    private final BeatTracker tracker = new BeatTracker();

    // ------------------------------------------------------------------ acesso
    public static ShowEngine of(ServerLevel level) {
        return ENGINES.computeIfAbsent(level.dimension(), k -> new ShowEngine());
    }

    public static void clearAll() {
        ENGINES.clear();
    }

    public static void tick(ServerLevel level) {
        ShowEngine e = ENGINES.get(level.dimension());
        if (e != null) e.tickLevel(level);
    }

    private Exec exec(int i) {
        if (ex[i] == null) ex[i] = new Exec();
        return ex[i];
    }

    private static FixtureBlockEntity fixtureAt(ServerLevel level, BlockPos pos) {
        if (!level.hasChunkAt(pos)) return null;
        BlockEntity be = level.getBlockEntity(pos);
        return be instanceof FixtureBlockEntity fe ? fe : null;
    }

    // ------------------------------------------------------------------ controles (thread do servidor)
    public void go(ServerLevel level, int i) {
        if (i < 0 || i >= EXECUTORS) return;
        Exec e = exec(i);
        if (e.state == 2) { // GO a partir da pausa: continua
            e.state = 1;
            statusDirty = true;
            return;
        }
        goInternal(level, StageData.get(level), i, e);
    }

    public void back(ServerLevel level, int i) {
        if (i < 0 || i >= EXECUTORS) return;
        StageData d = StageData.get(level);
        CueList cl = d.show.findCueList(d.show.executors[i]);
        Exec e = exec(i);
        if (cl == null || cl.cues.isEmpty()) return;
        startCue(level, d, e, cl, Math.max(0, e.cue - 1));
        e.state = 1;
        statusDirty = true;
    }

    public void pause(int i) {
        if (i < 0 || i > PREVIEW) return;
        Exec e = exec(i);
        if (e.state == 1) e.state = 2;
        else if (e.state == 2) e.state = 1;
        statusDirty = true;
    }

    /** Stop: para o executor e mantém o visual atual dos fixtures. */
    public void stop(int i) {
        if (i < 0 || i > PREVIEW) return;
        doStop(exec(i));
        statusDirty = true;
    }

    /** Release: para o executor e devolve os fixtures ao visual que tinham antes dele agir. */
    public void release(ServerLevel level, int i) {
        if (i < 0 || i > PREVIEW) return;
        Exec e = exec(i);
        for (Map.Entry<BlockPos, CompoundTag> en : e.original.entrySet()) {
            FixtureBlockEntity fe = fixtureAt(level, en.getKey());
            if (fe != null) fe.updateState(s -> s.load(en.getValue()));
        }
        e.flash = false;
        e.flashSaved.clear();
        doStop(e);
        statusDirty = true;
    }

    public void flash(ServerLevel level, int i, boolean on) {
        if (i < 0 || i >= EXECUTORS) return;
        Exec e = exec(i);
        if (on && !e.flash) {
            e.flashSaved.clear();
            for (BlockPos pos : flashTargets(StageData.get(level), i, e)) {
                FixtureBlockEntity fe = fixtureAt(level, pos);
                if (fe != null) e.flashSaved.put(pos, fe.getState().dimmer);
            }
            e.flash = true;
        } else if (!on && e.flash) {
            e.flash = false;
            for (Map.Entry<BlockPos, Float> en : e.flashSaved.entrySet()) {
                FixtureBlockEntity fe = fixtureAt(level, en.getKey());
                if (fe != null) fe.updateState(s -> s.dimmer = en.getValue());
            }
            e.flashSaved.clear();
        }
        statusDirty = true;
    }

    /** Marca uma batida agora (tap tempo, comando/redstone ou note block de bumbo) e reestima o BPM. */
    public void tap(ServerLevel level) {
        StageData d = StageData.get(level);
        long now = level.getGameTime();
        Double bpm = tracker.add(now / 20D);
        d.beatAnchor = now;
        if (bpm != null) d.bpm = (float) Math.max(40D, Math.min(240D, bpm));
        d.setDirty();
        statusDirty = true;
    }

    public void setBpm(ServerLevel level, float bpm) {
        StageData d = StageData.get(level);
        if (!Float.isFinite(bpm)) return;
        d.bpm = Math.max(40F, Math.min(240F, bpm));
        d.beatAnchor = level.getGameTime();
        tracker.reset();
        d.setDirty();
        statusDirty = true;
    }

    public void markStatusDirty() {
        statusDirty = true;
    }

    /** Prévia: roda uma animação nos fixtures indicados (substitui a prévia anterior). */
    public void playAnimation(ServerLevel level, String name, List<BlockPos> targets, float speed, boolean sync) {
        StageData d = StageData.get(level);
        LayerSpec ls = new LayerSpec();
        ls.kind = LayerSpec.ANIM;
        ls.anim = name;
        ls.speed = Math.max(0.1F, Math.min(8F, speed));
        ls.sync = sync;
        ls.positions.addAll(targets);
        startPreview(level, d, ls);
    }

    public void playEffect(ServerLevel level, EffectConfig cfg, List<BlockPos> targets, boolean sync) {
        LayerSpec ls = new LayerSpec();
        ls.kind = LayerSpec.EFFECT;
        ls.effect = cfg;
        ls.sync = sync;
        ls.positions.addAll(targets);
        startPreview(level, StageData.get(level), ls);
    }

    private void startPreview(ServerLevel level, StageData d, LayerSpec ls) {
        Exec e = exec(PREVIEW);
        e.layers.clear();
        Layer l = makeLayer(level, d, e, ls, Map.of());
        if (l != null) {
            e.layers.add(l);
            e.state = 1;
            e.cue = -1;
            statusDirty = true;
        }
    }

    // ------------------------------------------------------------------ cues
    private void goInternal(ServerLevel level, StageData d, int i, Exec e) {
        CueList cl = d.show.findCueList(d.show.executors[i]);
        if (cl == null || cl.cues.isEmpty()) return;
        int next = (e.state == 0 || e.cue < 0) ? 0 : e.cue + 1;
        if (next >= cl.cues.size()) {
            if (!cl.loop) return;
            next = 0;
        }
        startCue(level, d, e, cl, next);
        e.state = 1;
        statusDirty = true;
    }

    private void startCue(ServerLevel level, StageData d, Exec e, CueList cl, int idx) {
        Cue c = cl.cues.get(idx);
        if (!c.keep) e.layers.clear();
        e.cue = idx;
        e.cueTime = 0F;
        e.cueBeats = 0F;
        e.fadeFrom = new HashMap<>();
        e.fadeTo = new HashMap<>();
        for (Map.Entry<BlockPos, CompoundTag> en : c.states.entrySet()) {
            FixtureBlockEntity fe = fixtureAt(level, en.getKey());
            if (fe == null) continue;
            remember(e, en.getKey(), fe);
            CompoundTag from = new CompoundTag();
            fe.getState().save(from);
            e.fadeFrom.put(en.getKey(), from);
            e.fadeTo.put(en.getKey(), en.getValue());
        }
        e.fadeDur = c.fade;
        e.fading = !e.fadeTo.isEmpty();
        for (LayerSpec ls : c.layers) {
            Layer l = makeLayer(level, d, e, ls, c.states);
            if (l != null) e.layers.add(l);
        }
    }

    private static void remember(Exec e, BlockPos pos, FixtureBlockEntity fe) {
        if (e.original.containsKey(pos)) return;
        CompoundTag t = new CompoundTag();
        fe.getState().save(t);
        e.original.put(pos, t);
    }

    private Layer makeLayer(ServerLevel level, StageData d, Exec e, LayerSpec ls, Map<BlockPos, CompoundTag> snapshot) {
        Animation anim = null;
        EffectConfig fx = null;
        if (ls.kind == LayerSpec.ANIM) {
            anim = d.show.findAnimation(ls.anim);
            if (anim == null) return null;
        } else {
            fx = ls.effect;
            if (fx == null) return null;
        }
        Layer l = new Layer(ls, anim, fx);
        for (BlockPos pos : ls.positions) {
            FixtureBlockEntity fe = fixtureAt(level, pos);
            if (fe == null) continue;
            remember(e, pos, fe);
            FixtureState st = fe.getState();
            CompoundTag snap = snapshot.get(pos); // se o cue grava estado, o efeito se move em torno dele
            if (snap != null) {
                st = new FixtureState(fe.getFixtureType());
                st.load(snap);
            }
            float[] b = new float[Param.values().length];
            for (Param p : Param.values()) b[p.ordinal()] = p.get(st);
            l.targets.add(pos);
            l.base.put(pos, b);
        }
        return l;
    }

    private static void doStop(Exec e) {
        e.state = 0;
        e.cue = -1;
        e.layers.clear();
        e.fading = false;
        e.fadeFrom.clear();
        e.fadeTo.clear();
        e.original.clear();
    }

    private Set<BlockPos> flashTargets(StageData d, int i, Exec e) {
        Set<BlockPos> s = new HashSet<>(e.fadeTo.keySet());
        for (Layer l : e.layers) s.addAll(l.targets);
        CueList cl = d.show.findCueList(d.show.executors[i]);
        if (cl != null) {
            for (Cue c : cl.cues) {
                s.addAll(c.states.keySet());
                for (LayerSpec ls : c.layers) s.addAll(ls.positions);
            }
        }
        return s;
    }

    // ------------------------------------------------------------------ tick
    private void tickLevel(ServerLevel level) {
        StageData d = StageData.get(level);
        tickCount++;
        Map<BlockPos, EnumMap<Param, Float>> out = new LinkedHashMap<>();
        for (int i = 0; i <= PREVIEW; i++) {
            Exec e = ex[i];
            if (e == null || (e.state == 0 && !e.flash)) continue;
            if (e.state == 1) advance(level, d, i, e);
            produce(level, d, i, e, out);
        }
        if (!out.isEmpty()) apply(level, out);
        if (statusDirty) {
            statusDirty = false;
            StageNetwork.CHANNEL.send(PacketDistributor.DIMENSION.with(level::dimension), statusPacket(d));
        }
    }

    private void advance(ServerLevel level, StageData d, int i, Exec e) {
        float beatMul = d.bpm / 60F; // batidas por segundo
        e.cueTime += DT;
        e.cueBeats += DT * beatMul;
        for (Layer l : e.layers) l.time += DT * (l.spec.sync ? beatMul : 1F); // camadas sync contam em batidas
        if (i < EXECUTORS && e.cue >= 0) {
            CueList cl = d.show.findCueList(d.show.executors[i]);
            if (cl != null && e.cue < cl.cues.size()) {
                Cue c = cl.cues.get(e.cue);
                boolean hasNext = e.cue + 1 < cl.cues.size() || cl.loop;
                float elapsed = c.followSync ? e.cueBeats : e.cueTime; // follow em batidas ou segundos
                if (c.follow >= 0F && elapsed >= c.follow && hasNext) goInternal(level, d, i, e);
            }
        }
    }

    private void produce(ServerLevel level, StageData d, int i, Exec e, Map<BlockPos, EnumMap<Param, Float>> out) {
        float execLevel = i < EXECUTORS ? d.show.levels[i] : 1F;
        if (e.state != 0) {
            if (e.fading) fade(level, e, out);
            for (Layer l : e.layers) sample(l, execLevel, out);
        }
        if (e.flash) {
            for (BlockPos pos : flashTargets(d, i, e)) {
                out.computeIfAbsent(pos, k -> new EnumMap<>(Param.class)).put(Param.DIMMER, 1F);
            }
        }
    }

    /** Fade do estado gravado: interpola cada parâmetro (gobo e prisma trocam na metade). */
    private void fade(ServerLevel level, Exec e, Map<BlockPos, EnumMap<Param, Float>> out) {
        float p = e.fadeDur <= 0F ? 1F : Math.min(1F, e.cueTime / e.fadeDur);
        for (Map.Entry<BlockPos, CompoundTag> en : e.fadeTo.entrySet()) {
            FixtureBlockEntity fe = fixtureAt(level, en.getKey());
            if (fe == null) continue;
            FixtureState from = new FixtureState(fe.getFixtureType());
            CompoundTag ft = e.fadeFrom.get(en.getKey());
            if (ft != null) from.load(ft);
            FixtureState to = new FixtureState(fe.getFixtureType());
            to.load(en.getValue());
            EnumMap<Param, Float> m = out.computeIfAbsent(en.getKey(), k -> new EnumMap<>(Param.class));
            for (Param pr : Param.values()) {
                float a = pr.get(from), b = pr.get(to);
                boolean discrete = pr == Param.GOBO || pr == Param.PRISM;
                m.put(pr, discrete ? (p < 0.5F ? a : b) : a + (b - a) * p);
            }
        }
        if (p >= 1F) e.fading = false;
    }

    private void sample(Layer l, float execLevel, Map<BlockPos, EnumMap<Param, Float>> out) {
        if (l.done) return;
        int n = l.targets.size();
        for (int k = 0; k < n; k++) {
            BlockPos pos = l.targets.get(k);
            float[] base = l.base.get(pos);
            if (base == null) continue;
            EnumMap<Param, Float> m = out.computeIfAbsent(pos, x -> new EnumMap<>(Param.class));
            ParamOut po = (p, v, amt) -> {
                float b = base[p.ordinal()];
                m.put(p, b + (v - b) * amt * execLevel); // o nível do executor é o "fader" da camada
            };
            if (l.anim != null) l.anim.sample(l.time, k, n, l.spec.speed, po);
            else l.fx.sample(l.time * l.spec.speed, k, n, base, po);
        }
        if (l.anim != null && l.anim.finished(l.time, l.spec.speed)) l.done = true;
    }

    private void apply(ServerLevel level, Map<BlockPos, EnumMap<Param, Float>> out) {
        for (Map.Entry<BlockPos, EnumMap<Param, Float>> en : out.entrySet()) {
            BlockPos pos = en.getKey();
            // fixtures sem nenhum jogador por perto (160 blocos) atualizam 1 a cada 4 ticks: ninguém vê a diferença
            if ((tickCount & 3) != 0 && !level.hasNearbyAlivePlayer(pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D, 160D)) continue;
            FixtureBlockEntity fe = fixtureAt(level, pos);
            if (fe == null) continue;
            fe.updateState(s -> en.getValue().forEach((p, v) -> p.apply(s, v)));
        }
    }

    // ------------------------------------------------------------------ status para a GUI
    public StatusPacket statusPacket(StageData d) {
        int n = EXECUTORS + 1;
        int[] state = new int[n], cue = new int[n];
        float[] level = new float[n];
        boolean[] flash = new boolean[n];
        for (int i = 0; i < n; i++) {
            Exec e = ex[i];
            state[i] = e == null ? 0 : e.state;
            cue[i] = e == null ? -1 : e.cue;
            flash[i] = e != null && e.flash;
            level[i] = i < EXECUTORS ? d.show.levels[i] : 1F;
        }
        return new StatusPacket(d.grandMaster, d.blackout, state, cue, level, flash, d.bpm, d.beatSource, d.beatAnchor);
    }

    /** Status quando ainda não há motor nesta dimensão (tudo parado). */
    public static StatusPacket idleStatus(StageData d) {
        int n = EXECUTORS + 1;
        int[] cue = new int[n];
        java.util.Arrays.fill(cue, -1);
        float[] level = new float[n];
        for (int i = 0; i < n; i++) level[i] = i < EXECUTORS ? d.show.levels[i] : 1F;
        return new StatusPacket(d.grandMaster, d.blackout, new int[n], cue, level, new boolean[n], d.bpm, d.beatSource, d.beatAnchor);
    }

    public static void sendStatusTo(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        StageData d = StageData.get(level);
        ShowEngine e = ENGINES.get(level.dimension());
        StatusPacket p = e == null ? idleStatus(d) : e.statusPacket(d);
        StageNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), p);
    }

    public static void broadcastStatus(ServerLevel level) {
        StageData d = StageData.get(level);
        ShowEngine e = ENGINES.get(level.dimension());
        StatusPacket p = e == null ? idleStatus(d) : e.statusPacket(d);
        StageNetwork.CHANNEL.send(PacketDistributor.DIMENSION.with(level::dimension), p);
    }
}
