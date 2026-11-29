package com.stagecraft.rendering;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.util.Mth;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/**
 * Geometria 3D do feixe: cone ao longo do eixo +Y local, com normais (o shader usa a
 * normal para esmaecer a silhueta). UV.y = 0 na lente, 1 na ponta.
 * UV.x = "falloff" (0 = atenuação forte, 1 = quase sem atenuação; laser).
 */
public final class BeamGeometry {
    /** Senos/cossenos pré-calculados para 3..48 lados (evita trigonometria a cada cone, a cada frame). */
    private static final float[][] COS = new float[49][], SIN = new float[49][];

    static {
        for (int n = 3; n <= 48; n++) {
            COS[n] = new float[n + 1];
            SIN[n] = new float[n + 1];
            for (int i = 0; i <= n; i++) {
                double a = Math.PI * 2.0 * i / n;
                COS[n][i] = (float) Math.cos(a);
                SIN[n][i] = (float) Math.sin(a);
            }
        }
    }

    private BeamGeometry() {}

    public static void cone(VertexConsumer vc, PoseStack.Pose pose, float r, float g, float b, float a,
                            float startRadius, float endRadius, float length, int segments, float falloff) {
        Matrix4f m = pose.pose();
        Matrix3f n = pose.normal();
        float slope = (endRadius - startRadius) / Math.max(length, 0.001F);
        float inv = 1F / Mth.sqrt(1F + slope * slope);
        int seg = Mth.clamp(segments, 3, 48);
        float[] cs = COS[seg], sn = SIN[seg];
        for (int i = 0; i < seg; i++) {
            float c0 = cs[i], s0 = sn[i], c1 = cs[i + 1], s1 = sn[i + 1];
            v(vc, m, n, c0 * startRadius, 0, s0 * startRadius, r, g, b, a, falloff, 0, c0 * inv, -slope * inv, s0 * inv);
            v(vc, m, n, c1 * startRadius, 0, s1 * startRadius, r, g, b, a, falloff, 0, c1 * inv, -slope * inv, s1 * inv);
            v(vc, m, n, c1 * endRadius, length, s1 * endRadius, r, g, b, a, falloff, 1, c1 * inv, -slope * inv, s1 * inv);
            v(vc, m, n, c0 * endRadius, length, s0 * endRadius, r, g, b, a, falloff, 1, c0 * inv, -slope * inv, s0 * inv);
        }
    }

    // Ordem dos elementos do formato POSITION_TEX_COLOR_NORMAL: pos, uv, cor, normal
    private static void v(VertexConsumer vc, Matrix4f m, Matrix3f n, float x, float y, float z,
                          float r, float g, float b, float a, float texU, float texV,
                          float nx, float ny, float nz) {
        vc.vertex(m, x, y, z).uv(texU, texV).color(r, g, b, a).normal(n, nx, ny, nz).endVertex();
    }
}
