package com.stagecraft.animation;

/** Ponto de uma trilha: tempo (s), valor e a curva usada até o próximo keyframe. */
public final class Keyframe {
    public float time, value;
    public Interp curve;

    public Keyframe(float time, float value, Interp curve) {
        this.time = time;
        this.value = value;
        this.curve = curve;
    }

    public Keyframe copy() { return new Keyframe(time, value, curve); }
}
