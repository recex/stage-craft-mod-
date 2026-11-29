package com.stagecraft.rendering;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.stagecraft.core.StageCraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;

/** RenderTypes do STAGECRAFT: mistura aditiva, shaders próprios, sem escrever profundidade. */
public class ModRenderTypes extends RenderType {
    private ModRenderTypes(String name, VertexFormat format, VertexFormat.Mode mode, int buf,
                           boolean affectsCrumbling, boolean sortOnUpload, Runnable setup, Runnable clear) {
        super(name, format, mode, buf, affectsCrumbling, sortOnUpload, setup, clear);
    }

    private static final ResourceLocation GOBO_ATLAS =
            new ResourceLocation(StageCraft.MODID, "textures/gobo/atlas.png");

    /** Cone do feixe (usa normais para esmaecer a silhueta). */
    public static final RenderType BEAM = create("stagecraft_beam",
            DefaultVertexFormat.POSITION_TEX_COLOR_NORMAL, VertexFormat.Mode.QUADS, 4096, false, false,
            CompositeState.builder()
                    .setShaderState(new ShaderStateShard(ModShaders::getBeam))
                    .setTransparencyState(ADDITIVE_TRANSPARENCY)
                    .setWriteMaskState(COLOR_WRITE)
                    .setCullState(NO_CULL)
                    .setDepthTestState(LEQUAL_DEPTH_TEST)
                    .createCompositeState(false));

    /** Poça de luz / gobo projetado / halo: amostra o atlas de gobos. */
    public static final RenderType POOL = create("stagecraft_pool",
            DefaultVertexFormat.POSITION_COLOR_TEX, VertexFormat.Mode.QUADS, 4096, false, false,
            CompositeState.builder()
                    .setShaderState(new ShaderStateShard(ModShaders::getPool))
                    .setTextureState(new TextureStateShard(GOBO_ATLAS, true, false))
                    .setTransparencyState(ADDITIVE_TRANSPARENCY)
                    .setWriteMaskState(COLOR_WRITE)
                    .setCullState(NO_CULL)
                    .setDepthTestState(LEQUAL_DEPTH_TEST)
                    .setLayeringState(POLYGON_OFFSET_LAYERING)
                    .createCompositeState(false));
}
