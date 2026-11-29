package com.stagecraft.animation;

/** Curva de interpolação entre dois keyframes (aplicada do keyframe atual até o próximo). */
public enum Interp {
    LINEAR("Linear"), STEP("Degrau"), SMOOTH("Suave"), EASE_IN("Entrada"), EASE_OUT("Saída");

    private final String label;

    Interp(String label) { this.label = label; }

    public String label() { return label; }

    /** t em [0,1] -> fração do caminho percorrido. */
    public float ease(float t) {
        return switch (this) {
            case LINEAR -> t;
            case STEP -> 0F;
            case SMOOTH -> t * t * (3F - 2F * t);
            case EASE_IN -> t * t;
            case EASE_OUT -> 1F - (1F - t) * (1F - t);
        };
    }

    public Interp next() {
        Interp[] v = values();
        return v[(ordinal() + 1) % v.length];
    }

    public static Interp byOrdinal(int i) {
        Interp[] v = values();
        return i >= 0 && i < v.length ? v[i] : LINEAR;
    }
}
