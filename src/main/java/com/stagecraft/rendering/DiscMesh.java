package com.stagecraft.rendering;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Disco/elipse achatado num plano (poças de luz, gobos, halo da lente).
 * Centro e anel interno com alpha cheio; do anel interno até a borda o alpha cai a zero
 * (a "inner" controla a nitidez da borda = foco). UVs mapeiam um tile do atlas de gobos.
 */
public final class DiscMesh {
    private static final int SEGMENTS = 24;
    private static final float[] COS = new float[SEGMENTS + 1], SIN = new float[SEGMENTS + 1];

    static {
        for (int i = 0; i <= SEGMENTS; i++) {
            COS[i] = (float) Math.cos(Math.PI * 2.0 * i / SEGMENTS);
            SIN[i] = (float) Math.sin(Math.PI * 2.0 * i / SEGMENTS);
        }
    }

    private DiscMesh() {}

    public static void disc(VertexConsumer vc, Matrix4f m, Vector3f c, Vector3f u, Vector3f v,
                            float ru, float rv, float inner, float r, float g, float b, float a,
                            float tileU, float tileV, float tileSize, float rot) {
        float cosR = Mth.cos(rot), sinR = Mth.sin(rot);
        for (int i = 0; i < SEGMENTS; i++) {
            float c0 = COS[i], s0 = SIN[i], c1 = COS[i + 1], s1 = SIN[i + 1];
            // centro -> anel interno
            vert(vc, m, c, u, v, ru, rv, 0F, 0F, r, g, b, a, tileU, tileV, tileSize, cosR, sinR);
            vert(vc, m, c, u, v, ru, rv, c0 * inner, s0 * inner, r, g, b, a, tileU, tileV, tileSize, cosR, sinR);
            vert(vc, m, c, u, v, ru, rv, c1 * inner, s1 * inner, r, g, b, a, tileU, tileV, tileSize, cosR, sinR);
            vert(vc, m, c, u, v, ru, rv, c1 * inner, s1 * inner, r, g, b, a, tileU, tileV, tileSize, cosR, sinR);
            // anel interno -> borda (alpha 0)
            vert(vc, m, c, u, v, ru, rv, c0 * inner, s0 * inner, r, g, b, a, tileU, tileV, tileSize, cosR, sinR);
            vert(vc, m, c, u, v, ru, rv, c0, s0, r, g, b, 0F, tileU, tileV, tileSize, cosR, sinR);
            vert(vc, m, c, u, v, ru, rv, c1, s1, r, g, b, 0F, tileU, tileV, tileSize, cosR, sinR);
            vert(vc, m, c, u, v, ru, rv, c1 * inner, s1 * inner, r, g, b, a, tileU, tileV, tileSize, cosR, sinR);
        }
    }

    private static void vert(VertexConsumer vc, Matrix4f m, Vector3f c, Vector3f u, Vector3f v,
                             float ru, float rv, float lx, float ly, float r, float g, float b, float a,
                             float tileU, float tileV, float tileSize, float cosR, float sinR) {
        float px = c.x + u.x * ru * lx + v.x * rv * ly;
        float py = c.y + u.y * ru * lx + v.y * rv * ly;
        float pz = c.z + u.z * ru * lx + v.z * rv * ly;
        // coordenadas do gobo: o padrão gira em torno do centro do tile
        float gu = 0.5F + 0.5F * (lx * cosR - ly * sinR);
        float gv = 0.5F + 0.5F * (lx * sinR + ly * cosR);
        vc.vertex(m, px, py, pz).color(r, g, b, a).uv(tileU + gu * tileSize, tileV + gv * tileSize).endVertex();
    }
}
