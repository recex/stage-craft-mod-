package com.stagecraft.networking;

import com.stagecraft.controller.StageData;
import com.stagecraft.controller.StageOps;
import com.stagecraft.controller.StagePermissions;
import com.stagecraft.controller.StageRole;
import com.stagecraft.timeline.ShowCodec;
import com.stagecraft.timeline.ShowEngine;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Cliente -> servidor: substitui o show de trabalho (animações, cue lists, executores). O servidor valida tudo. */
public record ShowPacket(CompoundTag show) {
    public static void encode(ShowPacket m, FriendlyByteBuf buf) {
        buf.writeNbt(m.show);
    }

    public static ShowPacket decode(FriendlyByteBuf buf) {
        CompoundTag t = buf.readNbt();
        return new ShowPacket(t == null ? new CompoundTag() : t);
    }

    public static void handle(ShowPacket m, Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context c = ctx.get();
        c.enqueueWork(() -> {
            ServerPlayer p = c.getSender();
            if (p == null || !StagePermissions.has(p, StageRole.DESIGNER)) return;
            ServerLevel level = p.serverLevel();
            StageData d = StageData.get(level);
            d.show = ShowCodec.read(m.show(), d.fixtures::containsKey);
            d.setDirty();
            StageOps.sync(level);
            ShowEngine.broadcastStatus(level);
        });
        c.setPacketHandled(true);
    }
}
