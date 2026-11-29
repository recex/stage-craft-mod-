package com.stagecraft.animation;

import com.stagecraft.controller.Param;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Trilha independente: um parâmetro e seus keyframes ordenados por tempo. */
public final class Track {
    public final Param param;
    public final List<Keyframe> keys = new ArrayList<>();

    public Track(Param param) { this.param = param; }

    public void sort() { keys.sort(Comparator.comparingDouble(k -> k.time)); }

    public Keyframe add(float time, float value, Interp curve) {
        Keyframe k = new Keyframe(time, value, curve);
        keys.add(k);
        sort();
        return k;
    }

    /** Valor no tempo t (antes do primeiro / depois do último: mantém). NaN se a trilha está vazia. */
    public float valueAt(float t) {
        if (keys.isEmpty()) return Float.NaN;
        Keyframe first = keys.get(0);
        if (t <= first.time) return first.value;
        Keyframe last = keys.get(keys.size() - 1);
        if (t >= last.time) return last.value;
        for (int i = 0; i < keys.size() - 1; i++) {
            Keyframe a = keys.get(i), b = keys.get(i + 1);
            if (t >= a.time && t < b.time) {
                float span = b.time - a.time;
                float f = span <= 1.0E-6F ? 1F : (t - a.time) / span;
                return a.value + (b.value - a.value) * a.curve.ease(f);
            }
        }
        return last.value;
    }

    public Track copy() {
        Track t = new Track(param);
        for (Keyframe k : keys) t.keys.add(k.copy());
        return t;
    }
}
