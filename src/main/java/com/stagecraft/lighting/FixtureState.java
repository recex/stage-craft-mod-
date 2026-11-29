package com.stagecraft.lighting;

import com.stagecraft.equipment.FixtureType;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;

/**
 * Estado lógico de um refletor. Vive no servidor (fonte da verdade) e é
 * sincronizado para os clientes, que só cuidam da parte visual.
 * Convenção: tilt 0 = feixe apontando para longe da base de fixação.
 */
public class FixtureState {
    private final FixtureType type;
    public float pan = 0F;      // graus, -270..270 (só se o tipo tiver pan)
    public float tilt;          // graus, 0..270
    public float dimmer = 1F;   // 0..1
    public float zoom;          // abertura do feixe (ou leque do laser) em graus
    public float speed = 20F;   // graus por tick
    public float strobe = 0F;   // shutter: flashes por segundo, 0 = aberto
    public int gobo = 0;        // 0 = aberto, 1..7 = padrões do atlas
    public float goboSpin = 0F; // graus por segundo
    public int prism = 0;       // 0 = fora, 3 ou 5 facetas
    public float frost = 0F;    // 0..1 suaviza bordas e reduz brilho do feixe
    public float iris = 0F;     // 0..1 fecha o feixe
    public float focus = 1F;    // 0..1 (1 = nítido); abaixo de 0.5 usa gobo desfocado
    public int red = 255, green = 255, blue = 255;

    public FixtureState(FixtureType type) {
        this.type = type;
        this.tilt = type.defaultTilt();
        this.zoom = type.zoomDefault();
    }

    /** Cópia independente (usada para escalar a saída DMX pelo Grand Master sem alterar o estado real). */
    public FixtureState copy() {
        FixtureState c = new FixtureState(type);
        c.pan = pan; c.tilt = tilt; c.dimmer = dimmer; c.zoom = zoom; c.speed = speed; c.strobe = strobe;
        c.gobo = gobo; c.goboSpin = goboSpin; c.prism = prism; c.frost = frost; c.iris = iris; c.focus = focus;
        c.red = red; c.green = green; c.blue = blue;
        return c;
    }

    public void clamp() {
        pan = type.hasPan() ? Mth.clamp(pan, -270F, 270F) : 0F;
        tilt = type.hasTilt() ? Mth.clamp(tilt, 0F, 270F) : type.defaultTilt();
        dimmer = Mth.clamp(dimmer, 0F, 1F);
        zoom = Mth.clamp(zoom, type.zoomMin(), type.zoomMax());
        speed = Mth.clamp(speed, 0.5F, 90F);
        strobe = Mth.clamp(strobe, 0F, 25F);
        gobo = Mth.clamp(gobo, 0, 7);
        goboSpin = Mth.clamp(goboSpin, -180F, 180F);
        prism = prism < 3 ? 0 : (prism < 5 ? 3 : 5);
        frost = Mth.clamp(frost, 0F, 1F);
        iris = Mth.clamp(iris, 0F, 1F);
        focus = Mth.clamp(focus, 0F, 1F);
        red = Mth.clamp(red, 0, 255);
        green = Mth.clamp(green, 0, 255);
        blue = Mth.clamp(blue, 0, 255);
    }

    public void save(CompoundTag t) {
        t.putFloat("Pan", pan);
        t.putFloat("Tilt", tilt);
        t.putFloat("Dimmer", dimmer);
        t.putFloat("Zoom", zoom);
        t.putFloat("Speed", speed);
        t.putFloat("Strobe", strobe);
        t.putInt("Gobo", gobo);
        t.putFloat("GoboSpin", goboSpin);
        t.putInt("Prism", prism);
        t.putFloat("Frost", frost);
        t.putFloat("Iris", iris);
        t.putFloat("Focus", focus);
        t.putInt("R", red);
        t.putInt("G", green);
        t.putInt("B", blue);
    }

    public void load(CompoundTag t) {
        if (t.contains("Pan")) pan = t.getFloat("Pan");
        if (t.contains("Tilt")) tilt = t.getFloat("Tilt");
        if (t.contains("Dimmer")) dimmer = t.getFloat("Dimmer");
        if (t.contains("Zoom")) zoom = t.getFloat("Zoom");
        if (t.contains("Speed")) speed = t.getFloat("Speed");
        if (t.contains("Strobe")) strobe = t.getFloat("Strobe");
        if (t.contains("Gobo")) gobo = t.getInt("Gobo");
        if (t.contains("GoboSpin")) goboSpin = t.getFloat("GoboSpin");
        if (t.contains("Prism")) prism = t.getInt("Prism");
        if (t.contains("Frost")) frost = t.getFloat("Frost");
        if (t.contains("Iris")) iris = t.getFloat("Iris");
        if (t.contains("Focus")) focus = t.getFloat("Focus");
        if (t.contains("R")) red = t.getInt("R");
        if (t.contains("G")) green = t.getInt("G");
        if (t.contains("B")) blue = t.getInt("B");
        clamp();
    }
}
