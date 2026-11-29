package com.stagecraft.rendering;

import com.stagecraft.configuration.StageCraftConfig;
import com.stagecraft.core.StageCraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Reinicia o orçamento de feixes no começo de cada frame (antes dos block entities serem desenhados). */
@Mod.EventBusSubscriber(modid = StageCraft.MODID, value = Dist.CLIENT)
public final class RenderEvents {
    private RenderEvents() {}

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent e) {
        if (e.getStage() == RenderLevelStageEvent.Stage.AFTER_SKY) {
            BeamBudget.beginFrame(StageCraftConfig.CLIENT.maxBeams.get());
        }
    }
}
