package com.stagecraft.equipment;

/** Registro de tipos de fixture: cada tipo tem limites e comportamento óptico próprios. */
public enum FixtureType {
    //            id                 pan   tilt  estilo           zMin  zMax  zDef  alfa   comp.  tilt0
    MOVING_HEAD_BEAM("moving_head_beam", true,  true, BeamStyle.CONE,  1.5F,  8F,  3F, 0.30F, 1.0F,   0F),
    MOVING_HEAD_SPOT("moving_head_spot", true,  true, BeamStyle.CONE,  8F,   40F, 18F, 0.24F, 1.0F,   0F),
    MOVING_HEAD_WASH("moving_head_wash", true,  true, BeamStyle.CONE, 15F,   60F, 40F, 0.12F, 0.8F,   0F),
    PAR_LED("par_led",                   false, true, BeamStyle.CONE, 15F,   60F, 35F, 0.14F, 0.6F,  90F),
    STROBE("strobe",                     false, true, BeamStyle.NONE,  3F,   60F, 30F, 0.00F, 0.0F,  90F),
    LASER_RGB("laser_rgb",               true,  true, BeamStyle.LASER, 4F,   60F, 20F, 0.90F, 2.0F,   0F),
    MOVING_HEAD_HYBRID("moving_head_hybrid", true, true, BeamStyle.CONE,  3F,   30F, 10F, 0.28F, 1.0F,   0F),
    MOVING_HEAD_PROFILE("moving_head_profile", true, true, BeamStyle.CONE, 5F,  45F, 20F, 0.24F, 1.0F,   0F),
    MOVING_HEAD_LED("moving_head_led",   true,  true, BeamStyle.CONE, 10F,   50F, 30F, 0.18F, 0.9F,   0F),
    MOVING_HEAD_BSW("moving_head_bsw",   true,  true, BeamStyle.CONE,  4F,   35F, 14F, 0.26F, 1.0F,   0F),
    COB_LED("cob_led",                   false, true, BeamStyle.CONE, 20F,   80F, 50F, 0.12F, 0.5F,  90F),
    BLINDER("blinder",                   false, true, BeamStyle.CONE, 40F,   90F, 70F, 0.14F, 0.4F,  90F),
    ATOMIC_STROBE("atomic_strobe",       false, true, BeamStyle.NONE,  3F,   60F, 30F, 0.00F, 0.0F,  90F),
    LED_BAR("led_bar",                   false, true, BeamStyle.CONE, 20F,   70F, 45F, 0.12F, 0.5F,  90F),
    MOVING_BAR("moving_bar",             true,  true, BeamStyle.CONE, 15F,   60F, 35F, 0.14F, 0.6F,   0F),
    FRESNEL("fresnel",                   false, true, BeamStyle.CONE, 10F,   70F, 40F, 0.14F, 0.7F,  90F),
    ELLIPSOIDAL("ellipsoidal",           false, true, BeamStyle.CONE, 10F,   50F, 25F, 0.20F, 1.0F,  90F),
    FOLLOW_SPOT("follow_spot",           true,  true, BeamStyle.CONE,  4F,   20F,  8F, 0.26F, 1.5F,  60F),
    // Telões/painéis: sem movimento nem feixe; a "lente" é a tela (cor e dimmer do fixture)
    LED_SCREEN("led_screen",             false, false, BeamStyle.NONE, 3F,   60F, 30F, 0.00F, 0.0F,   0F),
    LED_MATRIX("led_matrix",             false, false, BeamStyle.NONE, 3F,   60F, 30F, 0.00F, 0.0F,   0F);

    public enum BeamStyle { CONE, LASER, NONE }

    private final String id;
    private final boolean hasPan, hasTilt;
    private final BeamStyle style;
    private final float zoomMin, zoomMax, zoomDefault, beamAlpha, lengthScale, defaultTilt;

    FixtureType(String id, boolean hasPan, boolean hasTilt, BeamStyle style, float zoomMin, float zoomMax,
                float zoomDefault, float beamAlpha, float lengthScale, float defaultTilt) {
        this.id = id; this.hasPan = hasPan; this.hasTilt = hasTilt; this.style = style;
        this.zoomMin = zoomMin; this.zoomMax = zoomMax; this.zoomDefault = zoomDefault;
        this.beamAlpha = beamAlpha; this.lengthScale = lengthScale; this.defaultTilt = defaultTilt;
    }

    public static FixtureType fromId(String id) {
        for (FixtureType t : values()) if (t.id.equals(id)) return t;
        return null;
    }

    public String id() { return id; }
    public boolean hasPan() { return hasPan; }
    public boolean hasTilt() { return hasTilt; }
    public BeamStyle style() { return style; }
    public float zoomMin() { return zoomMin; }
    public float zoomMax() { return zoomMax; }
    public float zoomDefault() { return zoomDefault; }
    public float beamAlpha() { return beamAlpha; }
    public float lengthScale() { return lengthScale; }
    public float defaultTilt() { return defaultTilt; }
}
