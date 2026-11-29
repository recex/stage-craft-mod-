package com.stagecraft.rendering;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.stagecraft.core.StageCraft;
import com.stagecraft.core.registry.ModBlockEntities;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterShadersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.io.IOException;

@Mod.EventBusSubscriber(modid = StageCraft.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientSetup {
    private ClientSetup() {}

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ModBlockEntities.FIXTURE.get(), FixtureRenderer::new);
    }

    @SubscribeEvent
    public static void registerShaders(RegisterShadersEvent event) throws IOException {
        event.registerShader(new ShaderInstance(event.getResourceProvider(),
                new ResourceLocation(StageCraft.MODID, "stagecraft_beam"),
                DefaultVertexFormat.POSITION_TEX_COLOR_NORMAL), ModShaders::setBeam);
        event.registerShader(new ShaderInstance(event.getResourceProvider(),
                new ResourceLocation(StageCraft.MODID, "stagecraft_pool"),
                DefaultVertexFormat.POSITION_COLOR_TEX), ModShaders::setPool);
    }
}
