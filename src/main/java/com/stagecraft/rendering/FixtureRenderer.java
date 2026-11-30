package com.stagecraft.rendering;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.stagecraft.configuration.StageCraftConfig;
import com.stagecraft.core.StageCraft;
import com.stagecraft.equipment.FixtureBlock;
import com.stagecraft.equipment.FixtureBlockEntity;
import com.stagecraft.equipment.FixtureType;
import com.stagecraft.lighting.BeamTracer;
import com.stagecraft.lighting.FixtureKinematics;
import com.stagecraft.lighting.FixtureState;
import com.stagecraft.lighting.MasterOutput;
import com.stagecraft.lighting.ViewHint;
import com.stagecraft.lighting.RayPattern;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Renderiza qualquer fixture a partir da geometria gerada (FixtureGeometry):
 * base (fixa) -> pan (eixo vertical) -> tilt (pivô) -> lente + feixes.
 * Depois das peças: poças de luz com gobo nas superfícies atingidas e halo da lente.
 */
public class FixtureRenderer implements BlockEntityRenderer<FixtureBlockEntity> {
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(StageCraft.MODID, "textures/block/stagecraft_palette.png");

    public FixtureRenderer(BlockEntityRendererProvider.Context ctx) {}

    @Override
    public void render(FixtureBlockEntity be, float pt, PoseStack ps, MultiBufferSource buffers,
                       int light, int overlay) {
        FixtureType type = be.getFixtureType();
        FixtureGeometry.Geometry g = FixtureGeometry.get(type.id());
        BlockState bs = be.getBlockState();
        if (g == null || !(bs.getBlock() instanceof FixtureBlock)) return;

        boolean hanging = bs.getValue(FixtureBlock.HANGING);
        Direction facing = bs.getValue(FixtureBlock.FACING);
        FixtureState s = be.getState();

        float pan = type.hasPan() ? Mth.lerp(pt, be.prevPan, be.curPan) : 0F;
        float tilt = Mth.lerp(pt, be.prevTilt, be.curTilt);

        float dim = s.dimmer * MasterOutput.factor() * shutter(be.getLevel(), s, pt);
        float cr = s.red / 255F * dim, cg = s.green / 255F * dim, cb = s.blue / 255F * dim;
        float lr = Math.max(cr, 0.08F), lg = Math.max(cg, 0.08F), lb = Math.max(cb, 0.08F);

        // distância até a câmera: nível de detalhe, corte por distância/atrás da câmera e orçamento global de feixes
        Camera camera = Minecraft.getInstance().gameRenderer.getMainCamera();
        Vec3 cp = camera.getPosition();
        double distSq = be.getBlockPos().distToCenterSqr(cp.x, cp.y, cp.z);
        float dist = (float) Math.sqrt(distSq);
        float maxDist = StageCraftConfig.CLIENT.maxDistance.get();
        float lodDist = StageCraftConfig.CLIENT.lodDistance.get();

        VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));

        ps.pushPose();
        ps.translate(0.5, 0.5, 0.5);
        ps.mulPose(Axis.YP.rotationDegrees(-facing.toYRot())); // frente do modelo = +Z
        if (hanging) ps.mulPose(Axis.ZP.rotationDegrees(180F));
        ps.translate(-0.5, -0.5, -0.5);

        parts(vc, ps, g.base(), light, lr, lg, lb);

        ps.pushPose(); // PAN
        ps.translate(0.5, 0, 0.5);
        ps.mulPose(Axis.YP.rotationDegrees(pan));
        ps.translate(-0.5, 0, -0.5);
        parts(vc, ps, g.pan(), light, lr, lg, lb);

        ps.pushPose(); // TILT
        float px = g.pivot()[0] / 16F, py = g.pivot()[1] / 16F, pz = g.pivot()[2] / 16F;
        ps.translate(px, py, pz);
        ps.mulPose(Axis.XP.rotationDegrees(tilt));
        ps.translate(-px, -py, -pz);
        parts(vc, ps, g.tilt(), light, lr, lg, lb);

        boolean beamsDrawn = false;
        if (dim > 0.01F && type.style() != FixtureType.BeamStyle.NONE && be.pattern != null) {
            // atrás da câmera e mais longe que o comprimento do feixe: o feixe não alcança a tela
            Vec3 look = new Vec3(camera.getLookVector());
            double axial = new Vec3(be.getBlockPos().getX() + 0.5D - cp.x, be.getBlockPos().getY() + 0.5D - cp.y,
                    be.getBlockPos().getZ() + 0.5D - cp.z).dot(look);
            float len = StageCraftConfig.CLIENT.beamLength.get().floatValue() * type.lengthScale();
            boolean visible = ViewHint.forceFull || (dist <= maxDist && axial > -(len + 1D));
            if (visible && BeamBudget.allow(distSq)) { // os mais próximos têm prioridade quando passa do limite
                int seg = StageCraftConfig.CLIENT.beamSegments.get(), lay = StageCraftConfig.CLIENT.beamLayers.get();
                if (!ViewHint.forceFull && dist > lodDist) { // nível de detalhe por distância
                    lay = Math.min(lay, 2);
                    seg = Math.max(6, seg * 2 / 3);
                }
                if (!ViewHint.forceFull && dist > lodDist * 2F) {
                    lay = 1;
                    seg = Math.max(6, seg / 2);
                }
                ps.translate(g.beam()[0] / 16F, g.beam()[1] / 16F, g.beam()[2] / 16F);
                drawBeams(buffers, ps, be, type, s, cr, cg, cb, seg, lay);
                beamsDrawn = true;
            }
        }
        ps.popPose(); // tilt
        ps.popPose(); // pan
        ps.popPose(); // facing/hanging  -> de volta ao canto do bloco

        if (dim > 0.01F && (ViewHint.forceFull || dist <= maxDist * (beamsDrawn ? 1F : 0.7F))) {
            drawLightEffects(buffers, ps, be, type, s, g, facing, hanging, pan, tilt, cr, cg, cb, pt, beamsDrawn);
        }
    }

    private static void parts(VertexConsumer vc, PoseStack ps, float[][] rows, int light,
                              float lr, float lg, float lb) {
        for (float[] p : rows) {
            boolean emissive = p[7] > 0.5F; // lentes: brilham com a cor do fixture
            BoxModel.box(vc, ps.last(), p[0], p[1], p[2], p[3], p[4], p[5], (int) p[6],
                    emissive ? lr : 1F, emissive ? lg : 1F, emissive ? lb : 1F,
                    emissive ? LightTexture.FULL_BRIGHT : light);
        }
    }

    /** Shutter/strobe: 1 = aberto, 0 = fechado. Pisca 25% do ciclo. */
    private static float shutter(Level level, FixtureState s, float pt) {
        if (level == null || s.strobe < 0.1F) return 1F;
        float t = (level.getGameTime() + pt) / 20F * s.strobe;
        return (t - Mth.floor(t)) < 0.25F ? 1F : 0F;
    }

    /** Cones (um por raio: prisma/leque), cortados no comprimento onde o feixe bate em algo. */
    private void drawBeams(MultiBufferSource buffers, PoseStack ps, FixtureBlockEntity be, FixtureType type,
                           FixtureState s, float r, float g, float b, int segments, int layers) {
        RayPattern pat = be.pattern;
        BeamTracer.Hit[] hits = be.hits;
        if (hits.length != pat.count) return;

        // Na fumaça/haze o feixe fica bem visível; no ar limpo, só discreto.
        float vis = StageCraftConfig.CLIENT.fogBoost.get() ? 0.5F + 0.5F * be.fog : 1F;
        float alpha = type.beamAlpha() * vis * (1F - 0.35F * s.frost);
        float irisK = 1F - 0.85F * s.iris;
        float tanHalf = (float) Math.tan(Math.toRadians(s.zoom / 2.0));
        VertexConsumer beam = buffers.getBuffer(ModRenderTypes.BEAM);

        for (int i = 0; i < pat.count; i++) {
            float len = hits[i].distance();
            if (len < 0.05F) continue;
            ps.pushPose();
            if (pat.az[i] != 0F) ps.mulPose(Axis.YP.rotationDegrees(pat.az[i]));
            if (pat.off[i] != 0F) ps.mulPose(Axis.ZP.rotationDegrees(pat.off[i]));
            if (type.style() == FixtureType.BeamStyle.LASER) {
                BeamGeometry.cone(beam, ps.last(), r, g, b, alpha, 0.012F, 0.012F, len, 4, 0.9F);
            } else {
                float endRadius = len * tanHalf * irisK;
                for (int l = 1; l <= layers; l++) {
                    float k = (float) l / layers; // camadas internas mais estreitas somam brilho no centro
                    BeamGeometry.cone(beam, ps.last(), r, g, b, alpha, 0.04F * k * irisK, endRadius * k, len, segments, 0F);
                }
            }
            ps.popPose();
        }
    }

    /** Poças de luz (com gobo/foco/frost) onde cada raio bate, e halo da lente voltado para a câmera. */
    private void drawLightEffects(MultiBufferSource buffers, PoseStack ps, FixtureBlockEntity be, FixtureType type,
                                  FixtureState s, FixtureGeometry.Geometry g, Direction facing, boolean hanging,
                                  float pan, float tilt, float cr, float cg, float cb, float pt, boolean beamsDrawn) {
        Level level = be.getLevel();
        if (level == null) return;
        VertexConsumer pool = buffers.getBuffer(ModRenderTypes.POOL);
        Matrix4f pm = ps.last().pose(); // espaço do bloco (camera-relativo)

        RayPattern pat = be.pattern;
        BeamTracer.Hit[] hits = be.hits;
        if (beamsDrawn && StageCraftConfig.CLIENT.lightPools.get() && pat != null && hits.length == pat.count
                && type.style() != FixtureType.BeamStyle.NONE) {
            int gobo = Mth.clamp(s.gobo, 0, 7);
            boolean blurred = s.focus < 0.5F; // foco baixo = versão desfocada do gobo
            float tileU = (gobo % 4) * 0.25F, tileV = ((gobo / 4) + (blurred ? 2 : 0)) * 0.25F;
            float rot = (float) Math.toRadians((level.getGameTime() + pt) * s.goboSpin / 20F);
            float inner = Mth.lerp(s.focus, 0.35F, 0.93F) * (1F - 0.6F * s.frost); // borda: nítida -> suave
            float maxLen = StageCraftConfig.CLIENT.beamLength.get().floatValue() * type.lengthScale();
            float tanHalf = (float) Math.tan(Math.toRadians(s.zoom / 2.0));
            BlockPos bp = be.getBlockPos();

            for (BeamTracer.Hit h : hits) {
                if (!h.hit()) continue;
                Vec3 n = h.normal(), d = h.dir();
                Vector3f c = new Vector3f((float) (h.pos().x - bp.getX() + n.x * 0.012),
                        (float) (h.pos().y - bp.getY() + n.y * 0.012),
                        (float) (h.pos().z - bp.getZ() + n.z * 0.012));
                // eixos do plano da superfície: t1 = projeção do feixe (a elipse alonga nessa direção)
                Vec3 t1 = d.subtract(n.scale(d.dot(n)));
                if (t1.lengthSqr() < 1.0E-4) {
                    t1 = Math.abs(n.y) < 0.9 ? new Vec3(0, 1, 0).cross(n) : new Vec3(1, 0, 0);
                }
                t1 = t1.normalize();
                Vec3 t2 = n.cross(t1);
                Vector3f u = new Vector3f((float) t1.x, (float) t1.y, (float) t1.z);
                Vector3f v = new Vector3f((float) t2.x, (float) t2.y, (float) t2.z);

                if (type.style() == FixtureType.BeamStyle.LASER) { // ponto de laser
                    DiscMesh.disc(pool, pm, c, u, v, 0.07F, 0.07F, 0.3F, cr, cg, cb, 1F, 0F, 0F, 0.25F, 0F);
                    continue;
                }
                float radius = h.distance() * tanHalf * (1F - 0.85F * s.iris);
                float stretch = (float) Math.min(4.0, 1.0 / Math.max(0.25, Math.abs(d.dot(n))));
                float a = Mth.clamp(0.55F * Mth.clamp(18F / s.zoom, 0.25F, 1.6F)
                        * (1F - 0.5F * h.distance() / maxLen), 0F, 1F);
                if (s.prism > 0) a *= 0.8F;
                DiscMesh.disc(pool, pm, c, u, v, radius * stretch, radius, inner, cr, cg, cb, a,
                        tileU, tileV, 0.25F, rot);
            }
        }

        if (StageCraftConfig.CLIENT.lensHalo.get() && type.hasTilt()) {
            Matrix4f m = FixtureKinematics.chain(facing, hanging, pan, tilt, g.pivot());
            Vector3f o = m.transformPosition(g.beam()[0] / 16F, g.beam()[1] / 16F, g.beam()[2] / 16F, new Vector3f());
            Vector3f dv = m.transformDirection(0F, 1F, 0F, new Vector3f());
            o.fma(0.06F, dv); // um pouco à frente da lente, fora da carcaça
            Camera cam = Minecraft.getInstance().gameRenderer.getMainCamera();
            Vector3f left = new Vector3f(cam.getLeftVector());
            Vector3f up = new Vector3f(cam.getUpVector());
            DiscMesh.disc(pool, pm, o, left, up, 0.32F, 0.32F, 0.03F, cr, cg, cb, 0.6F, 0F, 0F, 0.25F, 0F);
        }
    }

    @Override
    public int getViewDistance() {
        return 128;
    }
}
