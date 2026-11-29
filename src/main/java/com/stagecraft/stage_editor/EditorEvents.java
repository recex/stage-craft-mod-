package com.stagecraft.stage_editor;

import com.stagecraft.core.StageCraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Ganchos de cliente do editor: overlay 3D, esconder a mão e limpar a câmera ao sair do mundo. */
@Mod.EventBusSubscriber(modid = StageCraft.MODID, value = Dist.CLIENT)
public final class EditorEvents {
    private EditorEvents() {}

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent e) {
        if (e.getStage() == RenderLevelStageEvent.Stage.AFTER_PARTICLES && StageCamera.active()) {
            EditorRender.draw(e.getPoseStack(), e.getCamera().getPosition());
        }
    }

    @SubscribeEvent
    public static void onRenderHand(RenderHandEvent e) {
        if (StageCamera.active()) e.setCanceled(true);
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut e) {
        StageCamera.reset();
        EditorState.selection.clear();
    }
}
