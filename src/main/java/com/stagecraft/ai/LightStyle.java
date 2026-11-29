package com.stagecraft.ai;

import com.stagecraft.animation.EffectType;

/**
 * Estilos do gerador automático. Cada estilo define andamento, paleta, quanto os movers se mexem,
 * se usa strobe, quais efeitos de movimento/cor prefere e a estrutura do show.
 */
public enum LightStyle {
    EDM("EDM", 128F, Structure.CLUB, 0.9F, 0.8F, 1.0F,
            new int[]{0xFF00FF, 0x00FFFF, 0x7F00FF, 0x00FF7F},
            new EffectType[]{EffectType.CIRCLE, EffectType.FAN, EffectType.WAVE},
            new EffectType[]{EffectType.RAINBOW, EffectType.COLOR_CHASE}),
    TECHNO("Techno", 135F, Structure.CLUB, 0.8F, 1.0F, 1.1F,
            new int[]{0x7F00FF, 0x00E5FF, 0xFF0030, 0xFFFFFF},
            new EffectType[]{EffectType.SWEEP, EffectType.ALTERNATING, EffectType.RANDOM},
            new EffectType[]{EffectType.COLOR_CHASE}),
    ROCK("Rock", 120F, Structure.SONG, 0.7F, 0.5F, 1.0F,
            new int[]{0xFF2000, 0xFFA000, 0xFFFFFF},
            new EffectType[]{EffectType.ALTERNATING, EffectType.SWEEP, EffectType.FAN},
            new EffectType[]{}),
    POP("Pop", 110F, Structure.SONG, 0.6F, 0.3F, 0.9F,
            new int[]{0xFF40A0, 0x00D0FF, 0xFFE040, 0xA040FF},
            new EffectType[]{EffectType.CIRCLE, EffectType.WAVE, EffectType.FIGURE_EIGHT},
            new EffectType[]{EffectType.COLOR_CHASE}),
    FESTIVAL("Festival", 130F, Structure.CLUB, 1.0F, 0.7F, 1.1F,
            new int[]{0xFF0000, 0xFFA000, 0xFFFF00, 0x00FF40, 0x00B0FF, 0xA000FF},
            new EffectType[]{EffectType.FAN, EffectType.CIRCLE, EffectType.WAVE},
            new EffectType[]{EffectType.RAINBOW, EffectType.COLOR_CHASE}),
    DJ_SHOW("DJ Show", 124F, Structure.CLUB, 0.8F, 0.9F, 1.0F,
            new int[]{0x00FFFF, 0xFF00A0, 0xFFFFFF},
            new EffectType[]{EffectType.RANDOM, EffectType.SWEEP, EffectType.ALTERNATING},
            new EffectType[]{EffectType.COLOR_CHASE}),
    CONCERT("Concert", 100F, Structure.SONG, 0.5F, 0.2F, 0.8F,
            new int[]{0xFFB347, 0xFFFFFF, 0x4080FF},
            new EffectType[]{EffectType.FAN, EffectType.WAVE},
            new EffectType[]{}),
    AMBIENT("Ambient", 70F, Structure.FLOW, 0.4F, 0.0F, 0.5F,
            new int[]{0x2040FF, 0x00C0B0, 0x8040FF, 0x40A0FF},
            new EffectType[]{EffectType.WAVE, EffectType.CIRCLE},
            new EffectType[]{});

    /** Estrutura das seções do show. */
    public enum Structure { CLUB, SONG, FLOW }

    private final String label;
    public final float bpm;
    public final Structure structure;
    public final float movement, strobe, energy;
    public final int[] palette;
    public final EffectType[] moveFx, colorFx;

    LightStyle(String label, float bpm, Structure structure, float movement, float strobe, float energy,
               int[] palette, EffectType[] moveFx, EffectType[] colorFx) {
        this.label = label; this.bpm = bpm; this.structure = structure; this.movement = movement;
        this.strobe = strobe; this.energy = energy; this.palette = palette; this.moveFx = moveFx; this.colorFx = colorFx;
    }

    public String label() { return label; }

    public LightStyle next() {
        LightStyle[] v = values();
        return v[(ordinal() + 1) % v.length];
    }

    public LightStyle prev() {
        LightStyle[] v = values();
        return v[(ordinal() + v.length - 1) % v.length];
    }

    public static LightStyle byOrdinal(int i) {
        LightStyle[] v = values();
        return i >= 0 && i < v.length ? v[i] : EDM;
    }
}
