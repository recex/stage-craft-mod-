package com.stagecraft.timeline;

import com.stagecraft.animation.Animation;
import com.stagecraft.animation.EffectConfig;
import com.stagecraft.animation.EffectType;
import com.stagecraft.animation.Interp;
import com.stagecraft.animation.Keyframe;
import com.stagecraft.animation.Track;
import com.stagecraft.controller.Param;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

import java.util.function.Predicate;

/**
 * Serialização NBT do show. A leitura VALIDA tudo (limites de tamanho, valores finitos,
 * posições existentes), pois também recebe dados enviados por clientes.
 */
public final class ShowCodec {
    private static final int MAX_ANIMS = 64, MAX_TRACKS = 16, MAX_KEYS = 64, MAX_LISTS = 16, MAX_CUES = 128, MAX_LAYERS = 8;

    private ShowCodec() {}

    private static String clip(String s) { return s.length() > 32 ? s.substring(0, 32) : s; }

    // ------------------------------------------------------------ escrita
    public static CompoundTag write(ShowData sd) {
        CompoundTag t = new CompoundTag();
        ListTag an = new ListTag();
        for (Animation a : sd.animations) an.add(write(a));
        t.put("Anims", an);
        ListTag cl = new ListTag();
        for (CueList c : sd.cueLists) cl.add(write(c));
        t.put("Lists", cl);
        ListTag ex = new ListTag();
        for (int i = 0; i < ShowData.EXECUTORS; i++) {
            CompoundTag e = new CompoundTag();
            e.putString("L", sd.executors[i]);
            e.putFloat("V", sd.levels[i]);
            ex.add(e);
        }
        t.put("Execs", ex);
        return t;
    }

    public static CompoundTag write(Animation a) {
        CompoundTag t = new CompoundTag();
        t.putString("N", a.name);
        t.putFloat("D", a.duration);
        t.putBoolean("L", a.loop);
        t.putFloat("S", a.speed);
        t.putFloat("FI", a.fadeIn);
        t.putFloat("FO", a.fadeOut);
        t.putFloat("DL", a.delay);
        t.putFloat("SP", a.spread);
        ListTag tr = new ListTag();
        for (Track k : a.tracks) {
            CompoundTag c = new CompoundTag();
            c.putInt("P", k.param.ordinal());
            ListTag ks = new ListTag();
            for (Keyframe f : k.keys) {
                CompoundTag e = new CompoundTag();
                e.putFloat("T", f.time);
                e.putFloat("V", f.value);
                e.putInt("C", f.curve.ordinal());
                ks.add(e);
            }
            c.put("K", ks);
            tr.add(c);
        }
        t.put("Tracks", tr);
        return t;
    }

    private static CompoundTag write(EffectConfig e) {
        CompoundTag t = new CompoundTag();
        t.putInt("E", e.type.ordinal());
        t.putFloat("S", e.speed);
        t.putFloat("Z", e.size);
        t.putFloat("P", e.spread);
        return t;
    }

    private static CompoundTag write(LayerSpec l) {
        CompoundTag t = new CompoundTag();
        t.putInt("K", l.kind);
        t.putString("A", l.anim);
        if (l.effect != null) t.put("E", write(l.effect));
        t.putFloat("Sp", l.speed);
        t.putBoolean("Sy", l.sync);
        t.putLongArray("Pos", l.positions.stream().mapToLong(BlockPos::asLong).toArray());
        return t;
    }

    private static CompoundTag write(Cue c) {
        CompoundTag t = new CompoundTag();
        t.putString("N", c.name);
        t.putFloat("F", c.fade);
        t.putFloat("W", c.follow);
        t.putBoolean("Keep", c.keep);
        t.putBoolean("WS", c.followSync);
        ListTag ls = new ListTag();
        for (LayerSpec l : c.layers) ls.add(write(l));
        t.put("Layers", ls);
        ListTag st = new ListTag();
        c.states.forEach((p, s) -> {
            CompoundTag e = new CompoundTag();
            e.putLong("P", p.asLong());
            e.put("S", s);
            st.add(e);
        });
        t.put("States", st);
        return t;
    }

    private static CompoundTag write(CueList c) {
        CompoundTag t = new CompoundTag();
        t.putString("N", c.name);
        t.putBoolean("Loop", c.loop);
        ListTag cs = new ListTag();
        for (Cue q : c.cues) cs.add(write(q));
        t.put("Cues", cs);
        return t;
    }

    // ------------------------------------------------------------ leitura (validada)
    public static ShowData read(CompoundTag t, Predicate<BlockPos> validFixture) {
        ShowData sd = new ShowData();
        for (Tag x : t.getList("Anims", Tag.TAG_COMPOUND)) {
            if (sd.animations.size() >= MAX_ANIMS) break;
            sd.animations.add(readAnimation((CompoundTag) x));
        }
        for (Tag x : t.getList("Lists", Tag.TAG_COMPOUND)) {
            if (sd.cueLists.size() >= MAX_LISTS) break;
            sd.cueLists.add(readList((CompoundTag) x, validFixture));
        }
        ListTag ex = t.getList("Execs", Tag.TAG_COMPOUND);
        for (int i = 0; i < ShowData.EXECUTORS && i < ex.size(); i++) {
            CompoundTag e = ex.getCompound(i);
            String l = clip(e.getString("L"));
            sd.executors[i] = sd.findCueList(l) != null ? l : "";
            float v = e.contains("V") ? e.getFloat("V") : 1F;
            sd.levels[i] = Float.isFinite(v) ? Math.max(0F, Math.min(1F, v)) : 1F;
        }
        return sd;
    }

    public static Animation readAnimation(CompoundTag t) {
        Animation a = new Animation(clip(t.getString("N")));
        a.duration = t.getFloat("D");
        a.loop = t.getBoolean("L");
        a.speed = t.getFloat("S");
        a.fadeIn = t.getFloat("FI");
        a.fadeOut = t.getFloat("FO");
        a.delay = t.getFloat("DL");
        a.spread = t.getFloat("SP");
        for (Tag x : t.getList("Tracks", Tag.TAG_COMPOUND)) {
            if (a.tracks.size() >= MAX_TRACKS) break;
            CompoundTag c = (CompoundTag) x;
            Param p = Param.byOrdinal(c.getInt("P"));
            if (p == null) continue;
            Track tr = new Track(p);
            for (Tag y : c.getList("K", Tag.TAG_COMPOUND)) {
                if (tr.keys.size() >= MAX_KEYS) break;
                CompoundTag e = (CompoundTag) y;
                tr.keys.add(new Keyframe(e.getFloat("T"), e.getFloat("V"), Interp.byOrdinal(e.getInt("C"))));
            }
            a.tracks.add(tr);
        }
        a.clamp();
        return a;
    }

    private static EffectConfig readEffect(CompoundTag t) {
        EffectConfig e = new EffectConfig(EffectType.byOrdinal(t.getInt("E")));
        e.speed = t.getFloat("S");
        e.size = t.getFloat("Z");
        e.spread = t.getFloat("P");
        e.clamp();
        return e;
    }

    private static LayerSpec readLayer(CompoundTag t, Predicate<BlockPos> valid) {
        LayerSpec l = new LayerSpec();
        l.kind = t.getInt("K") == LayerSpec.EFFECT ? LayerSpec.EFFECT : LayerSpec.ANIM;
        l.anim = clip(t.getString("A"));
        if (t.contains("E")) l.effect = readEffect(t.getCompound("E"));
        if (l.kind == LayerSpec.EFFECT && l.effect == null) l.effect = new EffectConfig(EffectType.CIRCLE);
        float sp = t.getFloat("Sp");
        l.sync = t.getBoolean("Sy");
        l.speed = Float.isFinite(sp) ? Math.max(0.1F, Math.min(8F, sp)) : 1F;
        int n = 0;
        for (long p : t.getLongArray("Pos")) {
            if (++n > 512) break;
            BlockPos bp = BlockPos.of(p);
            if (valid.test(bp)) l.positions.add(bp);
        }
        return l;
    }

    private static Cue readCue(CompoundTag t, Predicate<BlockPos> valid) {
        Cue c = new Cue(clip(t.getString("N")));
        float f = t.getFloat("F"), w = t.getFloat("W");
        c.fade = Float.isFinite(f) ? Math.max(0F, Math.min(60F, f)) : 0F;
        c.follow = Float.isFinite(w) && w >= 0F ? Math.min(600F, w) : -1F;
        c.keep = t.getBoolean("Keep");
        c.followSync = t.getBoolean("WS");
        for (Tag x : t.getList("Layers", Tag.TAG_COMPOUND)) {
            if (c.layers.size() >= MAX_LAYERS) break;
            c.layers.add(readLayer((CompoundTag) x, valid));
        }
        int n = 0;
        for (Tag x : t.getList("States", Tag.TAG_COMPOUND)) {
            if (++n > 512) break;
            CompoundTag e = (CompoundTag) x;
            BlockPos bp = BlockPos.of(e.getLong("P"));
            if (valid.test(bp)) c.states.put(bp, e.getCompound("S"));
        }
        return c;
    }

    private static CueList readList(CompoundTag t, Predicate<BlockPos> valid) {
        CueList l = new CueList(clip(t.getString("N")));
        l.loop = t.getBoolean("Loop");
        for (Tag x : t.getList("Cues", Tag.TAG_COMPOUND)) {
            if (l.cues.size() >= MAX_CUES) break;
            l.cues.add(readCue((CompoundTag) x, valid));
        }
        return l;
    }
}
