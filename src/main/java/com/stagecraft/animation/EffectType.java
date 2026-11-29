package com.stagecraft.animation;

import com.stagecraft.controller.Param;

/**
 * Efeitos procedurais predefinidos. Efeitos de movimento são deslocamentos em torno dos valores
 * base do fixture (pan/tilt capturados quando o efeito começa); efeitos de cor/dimmer são absolutos.
 * Fase (em ciclos) de cada fixture = t * velocidade - spread * (posição / total).
 */
public enum EffectType {
    CIRCLE("Circle Movement", 0.25F, 0.6F, 0.25F),
    FIGURE_EIGHT("Figure Eight", 0.25F, 0.6F, 0.25F),
    SWEEP("Sweep", 0.25F, 0.7F, 0.0F),
    RANDOM("Random Movement", 0.3F, 0.6F, 0.0F),
    FAN("Fan", 0.2F, 0.8F, 0.0F),
    WAVE("Wave", 0.3F, 0.6F, 1.0F),
    COLOR_CHASE("Color Chase", 0.5F, 1.0F, 1.0F),
    RAINBOW("Rainbow", 0.2F, 1.0F, 1.0F),
    PULSE("Pulse", 1.0F, 0.9F, 0.0F),
    STROBE_SEQUENCE("Strobe Sequence", 2.0F, 1.0F, 0.0F),
    ALTERNATING("Alternating Movement", 0.4F, 0.6F, 0.0F);

    private static final int[] CHASE = {0xFF0000, 0xFFA000, 0x00FF00, 0x00FFFF, 0x0000FF, 0xFF00FF};
    private static final float TAU = (float) (Math.PI * 2.0);

    private final String label;
    public final float defSpeed, defSize, defSpread;

    EffectType(String label, float defSpeed, float defSize, float defSpread) {
        this.label = label; this.defSpeed = defSpeed; this.defSize = defSize; this.defSpread = defSpread;
    }

    public String label() { return label; }

    public EffectType next() {
        EffectType[] v = values();
        return v[(ordinal() + 1) % v.length];
    }

    public EffectType prev() {
        EffectType[] v = values();
        return v[(ordinal() + v.length - 1) % v.length];
    }

    public static EffectType byOrdinal(int i) {
        EffectType[] v = values();
        return i >= 0 && i < v.length ? v[i] : CIRCLE;
    }

    /** t em segundos; i = índice do fixture; n = total; base = valores base indexados por Param.ordinal(). */
    public void sample(EffectConfig c, float t, int i, int n, float[] base, ParamOut out) {
        float ph = t * c.speed - c.spread * (n > 1 ? (float) i / n : 0F);
        float sz = c.size;
        float pan = base[Param.PAN.ordinal()], tilt = base[Param.TILT.ordinal()];
        switch (this) {
            case CIRCLE -> {
                out.set(Param.PAN, pan + sz * 60F * (float) Math.cos(TAU * ph), 1F);
                out.set(Param.TILT, tilt + sz * 40F * (float) Math.sin(TAU * ph), 1F);
            }
            case FIGURE_EIGHT -> {
                out.set(Param.PAN, pan + sz * 60F * (float) Math.sin(TAU * ph), 1F);
                out.set(Param.TILT, tilt + sz * 30F * (float) Math.sin(2F * TAU * ph), 1F);
            }
            case SWEEP -> out.set(Param.PAN, pan + sz * 70F * tri(ph), 1F);
            case RANDOM -> {
                out.set(Param.PAN, pan + sz * 60F * noise(i * 2 + 1, t * c.speed * 2F), 1F);
                out.set(Param.TILT, tilt + sz * 40F * noise(i * 2 + 2, t * c.speed * 2F), 1F);
            }
            case FAN -> {
                float open = 0.5F - 0.5F * (float) Math.cos(TAU * t * c.speed);
                float pos = n > 1 ? 2F * i / (n - 1) - 1F : 0F;
                out.set(Param.PAN, pan + sz * 70F * open * pos, 1F);
            }
            case WAVE -> out.set(Param.TILT, tilt + sz * 50F * (float) Math.sin(TAU * ph), 1F);
            case COLOR_CHASE -> rgb(out, CHASE[Math.floorMod((int) Math.floor(ph * 6F), CHASE.length)]);
            case RAINBOW -> rgb(out, hsv(ph - (float) Math.floor(ph)));
            case PULSE -> out.set(Param.DIMMER, 1F - sz * (0.5F - 0.5F * (float) Math.cos(TAU * ph)), 1F);
            case STROBE_SEQUENCE -> {
                int active = Math.floorMod((int) Math.floor(t * c.speed * Math.max(1, n)), Math.max(1, n));
                out.set(Param.DIMMER, i == active ? 1F : 0F, 1F);
            }
            case ALTERNATING -> out.set(Param.PAN,
                    pan + sz * 60F * (float) Math.sin(TAU * t * c.speed) * ((i & 1) == 0 ? 1F : -1F), 1F);
        }
    }

    private static void rgb(ParamOut out, int rgb) {
        out.set(Param.RED, (rgb >> 16) & 255, 1F);
        out.set(Param.GREEN, (rgb >> 8) & 255, 1F);
        out.set(Param.BLUE, rgb & 255, 1F);
    }

    /** Onda triangular em [-1,1] com período 1 (começa em 0, sobe). */
    static float tri(float x) {
        float f = x + 0.25F;
        f -= (float) Math.floor(f);
        return 1F - 4F * Math.abs(f - 0.5F);
    }

    /** Ruído de valor suave em [-1,1]; a mesma semente dá a mesma sequência. */
    static float noise(int seed, float x) {
        int x0 = (int) Math.floor(x);
        float f = x - x0;
        float a = hash(seed, x0), b = hash(seed, x0 + 1);
        float s = f * f * (3F - 2F * f);
        return a + (b - a) * s;
    }

    private static float hash(int seed, int x) {
        int h = seed * 374761393 + x * 668265263;
        h = (h ^ (h >>> 13)) * 1274126177;
        h ^= h >>> 16;
        return (h & 0xFFFF) / 32767.5F - 1F;
    }

    private static int hsv(float h) {
        float r, g, b;
        int i = (int) Math.floor(h * 6F);
        float f = h * 6F - i, q = 1F - f, t = f;
        switch (((i % 6) + 6) % 6) {
            case 0 -> { r = 1F; g = t; b = 0F; }
            case 1 -> { r = q; g = 1F; b = 0F; }
            case 2 -> { r = 0F; g = 1F; b = t; }
            case 3 -> { r = 0F; g = q; b = 1F; }
            case 4 -> { r = t; g = 0F; b = 1F; }
            default -> { r = 1F; g = 0F; b = q; }
        }
        return ((int) (r * 255F) << 16) | ((int) (g * 255F) << 8) | (int) (b * 255F);
    }
}
