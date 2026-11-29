package com.stagecraft.dmx;

import com.stagecraft.equipment.FixtureType;
import com.stagecraft.lighting.FixtureState;

/**
 * Personalidade DMX: ordem e largura dos canais de um fixture.
 * Endereços são 1-based (1..512). Pan/Tilt de movers usam 16 bits (coarse, fine).
 * apply(): DMX -> estado do fixture. write(): estado -> DMX (monitor de canais).
 */
public final class DmxPersonality {
    public enum Ch {
        PAN(2), TILT16(2), TILT(1), SPEED(1), DIMMER(1), STROBE(1), RED(1), GREEN(1), BLUE(1),
        ZOOM(1), FOCUS(1), GOBO(1), GOBO_SPIN(1), PRISM(1), FROST(1), IRIS(1);

        final int width;
        Ch(int width) { this.width = width; }
    }

    public static final DmxPersonality MOVER = new DmxPersonality("Mover", Ch.PAN, Ch.TILT16, Ch.SPEED, Ch.DIMMER,
            Ch.STROBE, Ch.RED, Ch.GREEN, Ch.BLUE, Ch.ZOOM, Ch.FOCUS, Ch.GOBO, Ch.GOBO_SPIN, Ch.PRISM, Ch.FROST, Ch.IRIS);
    public static final DmxPersonality STATIC = new DmxPersonality("Static", Ch.TILT, Ch.DIMMER, Ch.STROBE,
            Ch.RED, Ch.GREEN, Ch.BLUE, Ch.ZOOM);
    public static final DmxPersonality SCREEN = new DmxPersonality("Screen", Ch.DIMMER, Ch.RED, Ch.GREEN, Ch.BLUE);

    private final String name;
    private final Ch[] channels;
    private final int footprint;

    private DmxPersonality(String name, Ch... channels) {
        this.name = name;
        this.channels = channels;
        int n = 0;
        for (Ch c : channels) n += c.width;
        this.footprint = n;
    }

    public static DmxPersonality of(FixtureType t) {
        if (t == null) return STATIC;
        return t.hasPan() ? MOVER : (t.hasTilt() ? STATIC : SCREEN);
    }

    public int footprint() { return footprint; }
    public String label() { return name + " " + footprint + "ch"; }

    /** DMX -> estado. */
    public void apply(FixtureType t, FixtureState s, byte[] d, int address) {
        int idx = address - 1;
        for (Ch ch : channels) {
            if (idx < 0 || idx + ch.width > d.length) break;
            int v = ch.width == 2 ? (((d[idx] & 255) << 8) | (d[idx + 1] & 255)) : (d[idx] & 255);
            float f8 = v / 255F;
            switch (ch) {
                case PAN -> s.pan = -270F + 540F * v / 65535F;
                case TILT16 -> s.tilt = 270F * v / 65535F;
                case TILT -> s.tilt = 270F * f8;
                case SPEED -> s.speed = 0.5F + 89.5F * f8;
                case DIMMER -> s.dimmer = f8;
                case STROBE -> s.strobe = 25F * f8;
                case RED -> s.red = v;
                case GREEN -> s.green = v;
                case BLUE -> s.blue = v;
                case ZOOM -> s.zoom = t.zoomMin() + (t.zoomMax() - t.zoomMin()) * f8;
                case FOCUS -> s.focus = f8;
                case GOBO -> s.gobo = Math.min(7, v / 32);
                case GOBO_SPIN -> s.goboSpin = (v - 128) / 127F * 180F;
                case PRISM -> s.prism = v < 64 ? 0 : (v < 160 ? 3 : 5);
                case FROST -> s.frost = f8;
                case IRIS -> s.iris = f8;
            }
            idx += ch.width;
        }
        s.clamp();
    }

    /** Estado -> DMX. */
    public void write(FixtureType t, FixtureState s, byte[] d, int address) {
        int idx = address - 1;
        for (Ch ch : channels) {
            if (idx < 0 || idx + ch.width > d.length) break;
            switch (ch) {
                case PAN -> put16(d, idx, (s.pan + 270F) / 540F);
                case TILT16 -> put16(d, idx, s.tilt / 270F);
                case TILT -> put8(d, idx, s.tilt / 270F);
                case SPEED -> put8(d, idx, (s.speed - 0.5F) / 89.5F);
                case DIMMER -> put8(d, idx, s.dimmer);
                case STROBE -> put8(d, idx, s.strobe / 25F);
                case RED -> d[idx] = (byte) s.red;
                case GREEN -> d[idx] = (byte) s.green;
                case BLUE -> d[idx] = (byte) s.blue;
                case ZOOM -> {
                    float span = t.zoomMax() - t.zoomMin();
                    put8(d, idx, span <= 0F ? 0F : (s.zoom - t.zoomMin()) / span);
                }
                case FOCUS -> put8(d, idx, s.focus);
                case GOBO -> d[idx] = (byte) (s.gobo * 32 + 16);
                case GOBO_SPIN -> put8(d, idx, (s.goboSpin / 180F * 127F + 128F) / 255F);
                case PRISM -> d[idx] = (byte) (s.prism == 0 ? 0 : (s.prism == 3 ? 100 : 200));
                case FROST -> put8(d, idx, s.frost);
                case IRIS -> put8(d, idx, s.iris);
            }
            idx += ch.width;
        }
    }

    private static float clamp01(float n) { return Math.max(0F, Math.min(1F, n)); }

    private static void put8(byte[] d, int i, float n) {
        d[i] = (byte) Math.round(clamp01(n) * 255F);
    }

    private static void put16(byte[] d, int i, float n) {
        int v = Math.round(clamp01(n) * 65535F);
        d[i] = (byte) (v >> 8);
        d[i + 1] = (byte) v;
    }
}
