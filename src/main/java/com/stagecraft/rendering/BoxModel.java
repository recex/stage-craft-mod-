package com.stagecraft.rendering;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/**
 * Peças 3D articuladas feitas de caixas (coordenadas em "pixels" 0..16 do bloco).
 * Cada peça pega a cor de um pixel da paleta (textura 16x16).
 */
public final class BoxModel {
    public static final int BODY = 0, METAL = 1, LENS = 2, LIGHT_METAL = 3, ACCENT = 4;

    private BoxModel() {}

    public static void box(VertexConsumer vc, PoseStack.Pose pose,
                           float x0, float y0, float z0, float x1, float y1, float z1,
                           int palette, float r, float g, float b, int light) {
        x0 /= 16F; y0 /= 16F; z0 /= 16F; x1 /= 16F; y1 /= 16F; z1 /= 16F;
        float u = (palette + 0.5F) / 16F, v = 0.5F / 16F;
        Matrix4f m = pose.pose();
        Matrix3f n = pose.normal();
        quad(vc, m, n, u, v, r, g, b, light, 0, -1, 0, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1);
        quad(vc, m, n, u, v, r, g, b, light, 0, 1, 0, x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0);
        quad(vc, m, n, u, v, r, g, b, light, 0, 0, -1, x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0);
        quad(vc, m, n, u, v, r, g, b, light, 0, 0, 1, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1);
        quad(vc, m, n, u, v, r, g, b, light, -1, 0, 0, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0);
        quad(vc, m, n, u, v, r, g, b, light, 1, 0, 0, x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1);
    }

    private static void quad(VertexConsumer vc, Matrix4f m, Matrix3f n, float u, float v,
                             float r, float g, float b, int light, float nx, float ny, float nz,
                             float ax, float ay, float az, float bx, float by, float bz,
                             float cx, float cy, float cz, float dx, float dy, float dz) {
        vert(vc, m, n, ax, ay, az, u, v, r, g, b, light, nx, ny, nz);
        vert(vc, m, n, bx, by, bz, u, v, r, g, b, light, nx, ny, nz);
        vert(vc, m, n, cx, cy, cz, u, v, r, g, b, light, nx, ny, nz);
        vert(vc, m, n, dx, dy, dz, u, v, r, g, b, light, nx, ny, nz);
    }

    private static void vert(VertexConsumer vc, Matrix4f m, Matrix3f n, float x, float y, float z,
                             float u, float v, float r, float g, float b, int light,
                             float nx, float ny, float nz) {
        vc.vertex(m, x, y, z).color(r, g, b, 1F).uv(u, v)
                .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light)
                .normal(n, nx, ny, nz).endVertex();
    }
}
