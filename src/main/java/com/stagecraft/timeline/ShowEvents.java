package com.stagecraft.timeline;

import com.stagecraft.core.StageCraft;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import com.stagecraft.controller.StageData;
import com.stagecraft.controller.StagePermissions;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.NoteBlockEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.LogicalSide;
import net.minecraftforge.fml.common.Mod;

/** Liga o motor do show ao tick do servidor e mantém o status dos jogadores atualizado. */
@Mod.EventBusSubscriber(modid = StageCraft.MODID)
public final class ShowEvents {
    private ShowEvents() {}

    @SubscribeEvent
    public static void onLevelTick(TickEvent.LevelTickEvent e) {
        if (e.phase == TickEvent.Phase.END && e.side == LogicalSide.SERVER && e.level instanceof ServerLevel sl) {
            ShowEngine.tick(sl);
        }
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent e) {
        com.stagecraft.stage_editor.EditorOps.clearUndo();
        ShowEngine.clearAll(); // evita estado de um mundo vazar para o próximo (servidor integrado)
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) {
            ShowEngine.sendStatusTo(p);
            StagePermissions.sendRole(p);
        }
    }

    /**
     * Detecção de batidas por note blocks: com a fonte "Notes" ligada, cada note block de BUMBO tocado marca uma batida
     * e o BPM é reestimado. Vale para qualquer bumbo da dimensão (uma máquina de ritmo de redstone vira o metrônomo do show).
     */
    @SubscribeEvent
    public static void onNote(NoteBlockEvent.Play e) {
        if (!(e.getLevel() instanceof ServerLevel sl) || e.getInstrument() != NoteBlockInstrument.BASEDRUM) return;
        if (StageData.get(sl).beatSource != 1) return;
        ShowEngine.of(sl).tap(sl);
    }

    @SubscribeEvent
    public static void onDimension(PlayerEvent.PlayerChangedDimensionEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) {
            ShowEngine.sendStatusTo(p);
            StagePermissions.sendRole(p);
        }
    }
}
