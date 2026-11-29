package com.stagecraft.stage_editor;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

/** Desenha no mundo: grade, contorno da seleção, bloco sob o cursor e o local de colagem. */
final class EditorRender {
    private EditorRender() {}

    static void draw(PoseStack ps, Vec3 cam) {
        Minecraft mc = Minecraft.getInstance();
        MultiBufferSource.BufferSource buf = mc.renderBuffers().bufferSource();
        VertexConsumer vc = buf.getBuffer(RenderType.lines());
        ps.pushPose();
        ps.translate(-cam.x, -cam.y, -cam.z);
        PoseStack.Pose pose = ps.last();

        // grade no nível do chão da seleção (ou do pivô)
        int gy = EditorState.selection.isEmpty() ? (int) Math.floor(StageCamera.pivot.y)
                : EditorState.selection.stream().mapToInt(BlockPos::getY).min().orElse(0);
        int cx = (int) Math.floor(StageCamera.pivot.x), cz = (int) Math.floor(StageCamera.pivot.z), r = 16;
        for (int i = -r; i <= r; i++) {
            line(vc, pose, cx + i, gy, cz - r, cx + i, gy, cz + r, 0, 0, 1, 0.5F, 0.55F, 0.62F, 0.35F);
            line(vc, pose, cx - r, gy, cz + i, cx + r, gy, cz + i, 1, 0, 0, 0.5F, 0.55F, 0.62F, 0.35F);
        }
        for (BlockPos p : EditorState.selection) box(ps, vc, p, 0.002D, 0.13F, 0.78F, 0.72F, 1F);
        if (EditorState.hover != null && !EditorState.selection.contains(EditorState.hover)) {
            box(ps, vc, EditorState.hover, 0.002D, 1F, 1F, 1F, 0.9F);
        }
        if (EditorState.cursor != null) box(ps, vc, EditorState.cursor, -0.2D, 1F, 0.7F, 0.28F, 0.9F);

        ps.popPose();
        buf.endBatch(RenderType.lines());
    }

    private static void box(PoseStack ps, VertexConsumer vc, BlockPos p, double grow, float r, float g, float b, float a) {
        LevelRenderer.renderLineBox(ps, vc, p.getX() - grow, p.getY() - grow, p.getZ() - grow,
                p.getX() + 1D + grow, p.getY() + 1D + grow, p.getZ() + 1D + grow, r, g, b, a);
    }

    private static void line(VertexConsumer vc, PoseStack.Pose pose, float x1, float y1, float z1, float x2, float y2, float z2,
                             float nx, float ny, float nz, float r, float g, float b, float a) {
        vc.vertex(pose.pose(), x1, y1, z1).color(r, g, b, a).normal(pose.normal(), nx, ny, nz).endVertex();
        vc.vertex(pose.pose(), x2, y2, z2).color(r, g, b, a).normal(pose.normal(), nx, ny, nz).endVertex();
    }
}
