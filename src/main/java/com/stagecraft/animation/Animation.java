package com.stagecraft.animation;

import com.stagecraft.controller.Param;

import java.util.ArrayList;
import java.util.List;

/**
 * Animação por keyframes (um "clip"): trilhas independentes, duração, velocidade, loop,
 * fade in/out, delay e "spread" (defasagem entre fixtures para sincronização em onda/leque).
 */
public final class Animation {
    public String name;
    public float duration = 4F;   // s, 0.5..120
    public float speed = 1F;      // multiplicador, 0.1..8
    public float fadeIn = 0F;     // s
    public float fadeOut = 0F;    // s (só sem loop)
    public float delay = 0F;      // s antes de começar
    public float spread = 0F;     // 0..1: fração da duração distribuída entre os fixtures
    public boolean loop = true;
    public final List<Track> tracks = new ArrayList<>();

    public Animation(String name) { this.name = name; }

    public Track track(Param p) {
        for (Track t : tracks) if (t.param == p) return t;
        return null;
    }

    /** Sem loop: acabou? (tempo de parede, já considerando delay e velocidade) */
    public boolean finished(float time, float speedMul) {
        return !loop && time >= delay + duration / (speed * speedMul);
    }

    /**
     * Amostra a animação para o fixture "index" de "count" no instante "time" (s desde o início da camada).
     * Antes do delay não emite nada.
     */
    public void sample(float time, int index, int count, float speedMul, ParamOut out) {
        float sp = speed * speedMul;
        float t = time - delay;
        if (t < 0F) return;
        float local = t * sp - spread * duration * (count > 1 ? (float) index / count : 0F);
        float amount = 1F;
        if (fadeIn > 0F) amount = Math.min(amount, Math.max(0F, t / fadeIn));
        if (loop) {
            local -= duration * (float) Math.floor(local / duration);
        } else {
            if (fadeOut > 0F) amount = Math.min(amount, Math.max(0F, (duration / sp - t) / fadeOut));
            local = Math.max(0F, Math.min(duration, local));
        }
        for (Track tr : tracks) {
            float v = tr.valueAt(local);
            if (!Float.isNaN(v)) out.set(tr.param, v, amount);
        }
    }

    /** Força limites válidos (usado ao ler dados vindos de clientes/disco). */
    public void clamp() {
        duration = c(duration, 0.5F, 120F, 4F);
        speed = c(speed, 0.1F, 8F, 1F);
        fadeIn = c(fadeIn, 0F, 60F, 0F);
        fadeOut = c(fadeOut, 0F, 60F, 0F);
        delay = c(delay, 0F, 60F, 0F);
        spread = c(spread, 0F, 1F, 0F);
        for (Track t : tracks) {
            for (Keyframe k : t.keys) {
                k.time = c(k.time, 0F, duration, 0F);
                k.value = c(k.value, t.param.min(), t.param.max(), t.param.def());
            }
            t.sort();
        }
    }

    private static float c(float v, float min, float max, float fallback) {
        if (!Float.isFinite(v)) return fallback;
        return Math.max(min, Math.min(max, v));
    }

    public Animation copy() {
        Animation a = new Animation(name);
        a.duration = duration; a.speed = speed; a.fadeIn = fadeIn; a.fadeOut = fadeOut;
        a.delay = delay; a.spread = spread; a.loop = loop;
        for (Track t : tracks) a.tracks.add(t.copy());
        return a;
    }
}
