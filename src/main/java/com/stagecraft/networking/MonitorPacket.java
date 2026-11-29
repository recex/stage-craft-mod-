package com.stagecraft.networking;

import com.stagecraft.gui.ClientStageState;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Servidor -> cliente: 512 canais DMX de um universo (monitor de canais). */
public record MonitorPacket(int universe, byte[] values) {
    public static void encode(MonitorPacket m, FriendlyByteBuf buf) {
        buf.writeVarInt(m.universe);
        buf.writeByteArray(m.values);
    }

    public static MonitorPacket decode(FriendlyByteBuf buf) {
        return new MonitorPacket(buf.readVarInt(), buf.readByteArray(512));
    }

    public static void handle(MonitorPacket m, Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context c = ctx.get();
        c.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> ClientStageState.setMonitor(m.universe(), m.values())));
        c.setPacketHandled(true);
    }
}
