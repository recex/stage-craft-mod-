package com.stagecraft.animation;

import com.stagecraft.controller.Param;

import java.util.EnumMap;
import java.util.Map;

/** Um efeito configurado: tipo + velocidade (ciclos/s) + tamanho (0..1) + spread (0..1). */
public final class EffectConfig {
    public EffectType type;
    public float speed, size, spread;

    public EffectConfig(EffectType type) {
        this.type = type;
        this.speed = type.defSpeed;
        this.size = type.defSize;
        this.spread = type.defSpread;
    }

    public void clamp() {
        speed = Float.isFinite(speed) ? Math.max(0.05F, Math.min(4F, speed)) : type.defSpeed;
        size = Float.isFinite(size) ? Math.max(0F, Math.min(1F, size)) : type.defSize;
        spread = Float.isFinite(spread) ? Math.max(0F, Math.min(1F, spread)) : type.defSpread;
    }

    public void sample(float t, int i, int n, float[] base, ParamOut out) {
        type.sample(this, t, i, n, base, out);
    }

    public EffectConfig copy() {
        EffectConfig c = new EffectConfig(type);
        c.speed = speed; c.size = size; c.spread = spread;
        return c;
    }

    /**
     * Converte o efeito numa animação por keyframes editável (um ciclo, 16 passos, loop).
     * Base neutra: pan 0, tilt 90 (frente), dimmer 1, branco.
     */
    public Animation bake(String name) {
        Animation a = new Animation(name);
        a.duration = Math.max(0.5F, Math.min(60F, 1F / speed));
        a.loop = true;
        float[] base = new float[Param.values().length];
        for (Param p : Param.values()) base[p.ordinal()] = p.def();
        base[Param.PAN.ordinal()] = 0F;
        base[Param.TILT.ordinal()] = 90F;
        Map<Param, Track> tracks = new EnumMap<>(Param.class);
        int steps = 16;
        for (int k = 0; k <= steps; k++) {
            float frac = (float) k / steps;
            float at = a.duration * frac;
            type.sample(this, frac / speed, 0, 1, base,
                    (p, v, amt) -> tracks.computeIfAbsent(p, Track::new).add(at, v, Interp.SMOOTH));
        }
        a.tracks.addAll(tracks.values());
        a.clamp();
        return a;
    }
}
