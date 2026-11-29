package com.stagecraft.ai;

import com.stagecraft.animation.Animation;
import com.stagecraft.animation.EffectConfig;
import com.stagecraft.animation.EffectType;
import com.stagecraft.animation.Interp;
import com.stagecraft.animation.Track;
import com.stagecraft.controller.Param;
import com.stagecraft.equipment.FixtureType;
import com.stagecraft.lighting.FixtureState;
import com.stagecraft.timeline.Cue;
import com.stagecraft.timeline.CueList;
import com.stagecraft.timeline.LayerSpec;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Gerador de espetáculos por regras (não é um modelo de IA): dado um estilo e os fixtures, monta uma cue list
 * com seções (intro, build, drop...), cada cue com cores, movimentos, estado gravado, efeitos e
 * animações por keyframes. TUDO é gerado como dados comuns do show: editável nas abas Time/Efx/Cues.
 * Nada é executado automaticamente; o controle manual continua livre. Mesma semente = mesmo show.
 */
public final class ShowGenerator {
    public record Fixture(BlockPos pos, FixtureType type) {}

    public record Result(List<Animation> animations, CueList cueList, float bpm) {}

    /** Seção do show: nome, compassos, intensidade, energia (velocidade dos efeitos), se usa strobe/pulso forte. */
    private record Section(String name, int bars, float intensity, float energy, boolean hit) {}

    private ShowGenerator() {}

    private static List<Section> sections(LightStyle st) {
        return switch (st.structure) {
            case CLUB -> List.of(new Section("Intro", 4, 0.45F, 0.5F, false), new Section("Build", 4, 0.70F, 0.8F, false),
                    new Section("Drop", 8, 1.00F, 1.0F, true), new Section("Break", 4, 0.50F, 0.6F, false),
                    new Section("Drop 2", 8, 1.00F, 1.2F, true), new Section("Outro", 4, 0.40F, 0.4F, false));
            case SONG -> List.of(new Section("Abertura", 4, 0.50F, 0.5F, false), new Section("Verso", 8, 0.55F, 0.6F, false),
                    new Section("Refrão", 8, 0.90F, 1.0F, true), new Section("Ponte", 4, 0.60F, 0.7F, false),
                    new Section("Refrão 2", 8, 1.00F, 1.0F, true), new Section("Final", 4, 0.40F, 0.4F, false));
            case FLOW -> List.of(new Section("Amanhecer", 8, 0.35F, 0.4F, false), new Section("Fluxo", 8, 0.50F, 0.5F, false),
                    new Section("Pico", 8, 0.70F, 0.6F, false), new Section("Fluxo 2", 8, 0.50F, 0.5F, false),
                    new Section("Anoitecer", 8, 0.30F, 0.3F, false));
        };
    }

    private static float clamp(float v, float lo, float hi) { return Math.max(lo, Math.min(hi, v)); }

    private static boolean lit(FixtureType t) { return t.style() != FixtureType.BeamStyle.NONE; }
    private static boolean mover(FixtureType t) { return t.hasPan() && lit(t); }
    private static boolean strobe(FixtureType t) { return t == FixtureType.STROBE || t == FixtureType.ATOMIC_STROBE; }

    public static Result generate(LightStyle st, List<Fixture> fixtures, long seed) {
        Random rnd = new Random(seed);
        String base = "AI " + st.label();

        // grupos por papel (a ordem recebida define a defasagem dos efeitos)
        List<BlockPos> movers = new ArrayList<>(), statics = new ArrayList<>(), strobes = new ArrayList<>(), allOut = new ArrayList<>();
        for (Fixture f : fixtures) {
            if (mover(f.type())) movers.add(f.pos());
            else if (strobe(f.type())) strobes.add(f.pos());
            else if (f.type().hasTilt() && lit(f.type())) statics.add(f.pos());
            allOut.add(f.pos());
        }
        List<BlockPos> lights = new ArrayList<>(movers);
        lights.addAll(statics);
        lights.addAll(strobes);

        // ---- animações por keyframes (editáveis na aba Time)
        List<Animation> anims = new ArrayList<>();
        Animation build = new Animation(base + " Build");
        build.duration = 16F; // em batidas (camadas sync)
        build.loop = false;
        Track ramp = new Track(Param.DIMMER);
        ramp.add(0F, 0.2F, Interp.EASE_IN);
        ramp.add(16F, 1F, Interp.EASE_IN);
        build.tracks.add(ramp);
        build.clamp();
        anims.add(build);

        Animation colors = new Animation(base + " Colors");
        colors.duration = 8F;
        colors.loop = true;
        colors.spread = 1F;
        int n = st.palette.length;
        Track tr = new Track(Param.RED), tg = new Track(Param.GREEN), tb = new Track(Param.BLUE);
        for (int i = 0; i <= n; i++) { // volta à primeira cor no fim: loop sem salto
            int rgb = st.palette[i % n];
            float t = colors.duration * i / n;
            tr.add(t, (rgb >> 16) & 255, Interp.SMOOTH);
            tg.add(t, (rgb >> 8) & 255, Interp.SMOOTH);
            tb.add(t, rgb & 255, Interp.SMOOTH);
        }
        colors.tracks.add(tr);
        colors.tracks.add(tg);
        colors.tracks.add(tb);
        colors.clamp();
        anims.add(colors);

        // ---- cue list
        CueList list = new CueList(base);
        list.loop = true;
        List<Section> secs = sections(st);
        for (int si = 0; si < secs.size(); si++) {
            Section sec = secs.get(si);
            Cue cue = new Cue(sec.name());
            cue.fade = st.structure == LightStyle.Structure.FLOW ? 3F : (si == 0 ? 2F : 0.5F);
            cue.follow = sec.bars() * 4F; // 4 batidas por compasso
            cue.followSync = true;
            addStates(cue, st, sec, si, fixtures, movers.size(), rnd);

            // movimento nos movers
            if (!movers.isEmpty() && st.moveFx.length > 0) {
                EffectType type = st.moveFx[(si + rnd.nextInt(st.moveFx.length)) % st.moveFx.length];
                EffectConfig cfg = new EffectConfig(type);
                cfg.speed = 0.125F * sec.energy() * st.energy; // ciclos por batida (1 ciclo a cada ~8 batidas)
                cfg.size = clamp(st.movement * (0.5F + 0.5F * sec.intensity()), 0.1F, 1F);
                cfg.clamp();
                addLayer(cue, effect(cfg, movers));
            }
            // cor
            boolean colorEffect = sec.hit() && st.colorFx.length > 0;
            if (colorEffect) {
                EffectConfig cfg = new EffectConfig(st.colorFx[rnd.nextInt(st.colorFx.length)]);
                cfg.speed = cfg.type == EffectType.RAINBOW ? 0.125F : 0.25F;
                cfg.clamp();
                addLayer(cue, effect(cfg, allOut));
            } else {
                addLayer(cue, anim(colors.name, allOut));
            }
            if (st.structure != LightStyle.Structure.FLOW && sec.name().equals("Build")) addLayer(cue, anim(build.name, lights));
            // pulso na batida (ou respiração lenta no ambient)
            if (!statics.isEmpty() || !movers.isEmpty()) {
                if (st.structure == LightStyle.Structure.FLOW) {
                    EffectConfig cfg = new EffectConfig(EffectType.PULSE);
                    cfg.speed = 0.0625F;
                    cfg.size = 0.3F;
                    cfg.spread = 0F;
                    cfg.clamp();
                    addLayer(cue, effect(cfg, lights));
                } else if (sec.hit() || sec.energy() >= 0.8F) {
                    EffectConfig cfg = new EffectConfig(EffectType.PULSE);
                    cfg.speed = 1F; // um pulso por batida
                    cfg.size = clamp(0.4F + 0.4F * sec.intensity(), 0.2F, 0.9F);
                    cfg.spread = 0F;
                    cfg.clamp();
                    addLayer(cue, effect(cfg, statics.isEmpty() ? movers : statics));
                }
            }
            // strobe sequencial só nos clímaxes e só se o estilo usa
            if (sec.hit() && st.strobe >= 0.3F && !strobes.isEmpty()) {
                EffectConfig cfg = new EffectConfig(EffectType.STROBE_SEQUENCE);
                cfg.speed = 0.25F;
                cfg.clamp();
                addLayer(cue, effect(cfg, strobes));
            }
            list.cues.add(cue);
        }
        return new Result(anims, list, st.bpm);
    }

    /** Camadas sem fixtures não fazem nada: não entram no cue. */
    private static void addLayer(Cue cue, LayerSpec l) {
        if (!l.positions.isEmpty() && cue.layers.size() < 8) cue.layers.add(l);
    }

    private static LayerSpec effect(EffectConfig cfg, List<BlockPos> pos) {
        LayerSpec l = new LayerSpec();
        l.kind = LayerSpec.EFFECT;
        l.effect = cfg;
        l.sync = true;
        l.positions.addAll(pos);
        return l;
    }

    private static LayerSpec anim(String name, List<BlockPos> pos) {
        LayerSpec l = new LayerSpec();
        l.kind = LayerSpec.ANIM;
        l.anim = name;
        l.sync = true;
        l.positions.addAll(pos);
        return l;
    }

    /** Estado gravado do cue: dimmer da seção, cor da paleta, abertura do feixe, leque de pan, gobo/prisma nos clímaxes. */
    private static void addStates(Cue cue, LightStyle st, Section sec, int si, List<Fixture> fixtures, int moverCount, Random rnd) {
        int mi = 0;
        for (int i = 0; i < fixtures.size(); i++) {
            Fixture f = fixtures.get(i);
            FixtureState s = new FixtureState(f.type());
            s.dimmer = clamp(sec.intensity() * (0.85F + 0.15F * rnd.nextFloat()), 0F, 1F);
            int rgb = st.palette[(i + si) % st.palette.length];
            s.red = (rgb >> 16) & 255;
            s.green = (rgb >> 8) & 255;
            s.blue = rgb & 255;
            if (mover(f.type())) {
                s.tilt = 40F + rnd.nextFloat() * 30F;
                s.pan = (mi - (moverCount - 1) / 2F) * Math.min(25F, 120F / Math.max(1, moverCount)); // leque de abertura
                mi++;
                s.speed = 30F;
                float span = f.type().zoomMax() - f.type().zoomMin();
                s.zoom = f.type().zoomMin() + span * (sec.hit() ? 0.15F + 0.2F * rnd.nextFloat() : 0.4F + 0.3F * rnd.nextFloat());
                if (sec.hit() && st.strobe > 0.5F && f.type().style() == FixtureType.BeamStyle.CONE) s.gobo = 1 + rnd.nextInt(7);
                if (sec.hit() && (st == LightStyle.EDM || st == LightStyle.FESTIVAL)) s.prism = 3;
            }
            if (strobe(f.type())) s.dimmer = 0F; // strobes ficam apagados até o efeito de strobe acender
            s.clamp();
            CompoundTag t = new CompoundTag();
            s.save(t);
            cue.states.put(f.pos(), t);
        }
    }
}
