package com.stagecraft.networking;

import com.stagecraft.controller.Param;
import com.stagecraft.controller.ParamChange;
import com.stagecraft.controller.StageOps;
import com.stagecraft.controller.StagePermissions;
import com.stagecraft.controller.StageRole;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/** Cliente -> servidor: aplica parâmetros a uma lista de fixtures. */
public record ApplyPacket(List<BlockPos> targets, List<ParamChange> changes) {
    private static final int MAX = 512;

    public static void encode(ApplyPacket m, FriendlyByteBuf buf) {
        buf.writeVarInt(m.targets.size());
        for (BlockPos p : m.targets) buf.writeBlockPos(p);
        buf.writeVarInt(m.changes.size());
        for (ParamChange c : m.changes) {
            buf.writeByte(c.param().ordinal());
            buf.writeFloat(c.value());
        }
    }

    public static ApplyPacket decode(FriendlyByteBuf buf) {
        int n = buf.readVarInt();
        if (n < 0 || n > MAX) throw new IllegalArgumentException("alvos demais");
        List<BlockPos> targets = new ArrayList<>(n);
        for (int i = 0; i < n; i++) targets.add(buf.readBlockPos());
        int k = buf.readVarInt();
        if (k < 0 || k > Param.values().length) throw new IllegalArgumentException("parâmetros demais");
        List<ParamChange> changes = new ArrayList<>(k);
        for (int i = 0; i < k; i++) {
            Param p = Param.byOrdinal(buf.readByte());
            float v = buf.readFloat();
            if (p != null && Float.isFinite(v)) changes.add(new ParamChange(p, v));
        }
        return new ApplyPacket(targets, changes);
    }

    public static void handle(ApplyPacket m, Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context c = ctx.get();
        c.enqueueWork(() -> {
            ServerPlayer p = c.getSender();
            if (p == null || !StagePermissions.has(p, StageRole.OPERATOR)) return;
            StageOps.apply(p.serverLevel(), m.targets(), m.changes());
        });
        c.setPacketHandled(true);
    }
}
