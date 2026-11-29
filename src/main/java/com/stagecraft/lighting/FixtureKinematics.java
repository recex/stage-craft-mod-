package com.stagecraft.lighting;

import net.minecraft.core.Direction;
import org.joml.Matrix4f;

/**
 * Reproduz em matemática a mesma cadeia de transformações que o renderer aplica
 * (facing -> pendurado -> pan -> tilt), para saber onde a lente e o feixe estão no mundo.
 * Coordenadas: blocos, locais ao bloco do fixture.
 */
public final class FixtureKinematics {
    private FixtureKinematics() {}

    public static Matrix4f chain(Direction facing, boolean hanging, float panDeg, float tiltDeg, float[] pivotPx) {
        float px = pivotPx[0] / 16F, py = pivotPx[1] / 16F, pz = pivotPx[2] / 16F;
        Matrix4f m = new Matrix4f();
        m.translate(0.5F, 0.5F, 0.5F).rotateY((float) Math.toRadians(-facing.toYRot()));
        if (hanging) m.rotateZ((float) Math.PI);
        m.translate(-0.5F, -0.5F, -0.5F);
        m.translate(0.5F, 0F, 0.5F).rotateY((float) Math.toRadians(panDeg)).translate(-0.5F, 0F, -0.5F);
        m.translate(px, py, pz).rotateX((float) Math.toRadians(tiltDeg)).translate(-px, -py, -pz);
        return m;
    }
}
