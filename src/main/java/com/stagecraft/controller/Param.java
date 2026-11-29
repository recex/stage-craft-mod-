package com.stagecraft.controller;

import com.stagecraft.lighting.FixtureState;

import java.util.Locale;
import java.util.function.BiConsumer;
import java.util.function.Function;

/** Parâmetros controláveis de um fixture (usados pela GUI e pelos pacotes de rede). */
public enum Param {
    DIMMER("Dimmer", 0F, 1F, 1F, (s, v) -> s.dimmer = v, s -> s.dimmer),
    PAN("Pan", -270F, 270F, 0F, (s, v) -> s.pan = v, s -> s.pan),
    TILT("Tilt", 0F, 270F, 0F, (s, v) -> s.tilt = v, s -> s.tilt),
    ZOOM("Zoom", 1.5F, 60F, 20F, (s, v) -> s.zoom = v, s -> s.zoom),
    FOCUS("Focus", 0F, 1F, 1F, (s, v) -> s.focus = v, s -> s.focus),
    FROST("Frost", 0F, 1F, 0F, (s, v) -> s.frost = v, s -> s.frost),
    IRIS("Iris", 0F, 1F, 0F, (s, v) -> s.iris = v, s -> s.iris),
    SPEED("Velocidade", 0.5F, 90F, 20F, (s, v) -> s.speed = v, s -> s.speed),
    STROBE("Strobe", 0F, 25F, 0F, (s, v) -> s.strobe = v, s -> s.strobe),
    GOBO("Gobo", 0F, 7F, 0F, (s, v) -> s.gobo = Math.round(v), s -> (float) s.gobo),
    GOBO_SPIN("Giro gobo", -180F, 180F, 0F, (s, v) -> s.goboSpin = v, s -> s.goboSpin),
    PRISM("Prisma", 0F, 5F, 0F, (s, v) -> s.prism = Math.round(v), s -> (float) s.prism),
    RED("R", 0F, 255F, 255F, (s, v) -> s.red = Math.round(v), s -> (float) s.red),
    GREEN("G", 0F, 255F, 255F, (s, v) -> s.green = Math.round(v), s -> (float) s.green),
    BLUE("B", 0F, 255F, 255F, (s, v) -> s.blue = Math.round(v), s -> (float) s.blue);

    private final String label;
    private final float min, max, def;
    private final BiConsumer<FixtureState, Float> setter;
    private final Function<FixtureState, Float> getter;

    Param(String label, float min, float max, float def,
          BiConsumer<FixtureState, Float> setter, Function<FixtureState, Float> getter) {
        this.label = label; this.min = min; this.max = max; this.def = def;
        this.setter = setter; this.getter = getter;
    }

    public String label() { return label; }
    public float min() { return min; }
    public float max() { return max; }
    public float def() { return def; }
    public void apply(FixtureState s, float v) { setter.accept(s, v); }
    public float get(FixtureState s) { return getter.apply(s); }

    /** Texto do valor para exibir em sliders. */
    public String format(float v) {
        return switch (this) {
            case DIMMER, FOCUS, FROST, IRIS -> Math.round(v * 100F) + "%";
            case GOBO, PRISM, RED, GREEN, BLUE -> Integer.toString(Math.round(v));
            default -> String.format(Locale.ROOT, "%.1f", v);
        };
    }

    public static Param byOrdinal(int i) {
        Param[] all = values();
        return i >= 0 && i < all.length ? all[i] : null;
    }
}
