package com.stagecraft.networking;

import com.stagecraft.controller.StageData;
import com.stagecraft.controller.StageOps;
import com.stagecraft.controller.StagePermissions;
import com.stagecraft.controller.StageRole;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.PacketDistributor;

import java.util.function.Supplier;

/** Cliente -> servidor. kind 0 = pedir os dados da mesa; kind 1 = pedir o monitor DMX do universo "arg". */
public record RequestPacket(int kind, int arg) {
    public static final int DATA = 0, MONITOR = 1;

    public static void encode(RequestPacket m, FriendlyByteBuf buf) {
        buf.writeVarInt(m.kind);
        buf.writeVarInt(m.arg);
    }

    public static RequestPacket decode(FriendlyByteBuf buf) {
        return new RequestPacket(buf.readVarInt(), buf.readVarInt());
    }

    public static void handle(RequestPacket m, Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context c = ctx.get();
        c.enqueueWork(() -> {
            ServerPlayer p = c.getSender();
            if (p == null) return;
            StagePermissions.sendRole(p); // o cliente mostra o papel; sem acesso, não recebe dados
            if (!StagePermissions.has(p, StageRole.OPERATOR)) return;
            if (m.kind() == DATA) {
                StageOps.sendTo(p);
            } else if (m.kind() == MONITOR && m.arg() >= 0 && m.arg() < StageData.UNIVERSES) {
                byte[] out = StageData.get(p.serverLevel()).computeOutput(p.serverLevel(), m.arg());
                StageNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), new MonitorPacket(m.arg(), out));
            }
        });
        c.setPacketHandled(true);
    }
}
