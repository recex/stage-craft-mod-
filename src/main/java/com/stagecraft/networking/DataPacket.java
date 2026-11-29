package com.stagecraft.networking;

import com.stagecraft.controller.StageData;
import com.stagecraft.controller.StageOps;
import com.stagecraft.controller.StagePermissions;
import com.stagecraft.controller.StageRole;
import com.stagecraft.gui.ClientStageState;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * Dados da mesa em NBT. Servidor -> cliente: estado completo.
 * Cliente -> servidor: só a parte editável (grupos, patch, cores); o servidor valida e re-sincroniza.
 */
public record DataPacket(CompoundTag tag) {
    public static void encode(DataPacket m, FriendlyByteBuf buf) {
        buf.writeNbt(m.tag);
    }

    public static DataPacket decode(FriendlyByteBuf buf) {
        CompoundTag t = buf.readNbt();
        return new DataPacket(t == null ? new CompoundTag() : t);
    }

    public static void handle(DataPacket m, Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context c = ctx.get();
        if (c.getDirection() == NetworkDirection.PLAY_TO_SERVER) {
            c.enqueueWork(() -> {
                ServerPlayer p = c.getSender();
                if (p == null || !StagePermissions.has(p, StageRole.DESIGNER)) return;
                ServerLevel level = p.serverLevel();
                StageData.get(level).readEditable(m.tag());
                StageOps.sync(level);
            });
        } else {
            c.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientStageState.setData(m.tag())));
        }
        c.setPacketHandled(true);
    }
}
