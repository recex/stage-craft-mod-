package com.stagecraft.networking;

import com.stagecraft.gui.ClientStageState;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Servidor -> cliente: papel do jogador (só para exibir; o servidor revalida toda ação). */
public record RolePacket(int role) {
    public static void encode(RolePacket m, FriendlyByteBuf buf) {
        buf.writeVarInt(m.role);
    }

    public static RolePacket decode(FriendlyByteBuf buf) {
        return new RolePacket(buf.readVarInt());
    }

    public static void handle(RolePacket m, Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context c = ctx.get();
        c.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientStageState.role = m.role()));
        c.setPacketHandled(true);
    }
}
