package com.stagecraft.networking;

import com.stagecraft.controller.StagePermissions;
import com.stagecraft.controller.StageRole;
import com.stagecraft.stage_editor.EditorOps;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/** Cliente -> servidor: uma operação do editor de palco sobre blocos (ver EditorOps). */
public record EditPacket(int op, int arg, int arg2, int dx, int dy, int dz, String name, List<BlockPos> targets) {
    public static EditPacket of(int op, List<BlockPos> targets) {
        return new EditPacket(op, 0, 0, 0, 0, 0, "", targets);
    }

    public static void encode(EditPacket m, FriendlyByteBuf buf) {
        buf.writeVarInt(m.op);
        buf.writeVarInt(m.arg);
        buf.writeVarInt(m.arg2);
        buf.writeVarInt(m.dx);
        buf.writeVarInt(m.dy);
        buf.writeVarInt(m.dz);
        buf.writeUtf(m.name, 32);
        buf.writeVarInt(m.targets.size());
        for (BlockPos p : m.targets) buf.writeBlockPos(p);
    }

    public static EditPacket decode(FriendlyByteBuf buf) {
        int op = buf.readVarInt(), arg = buf.readVarInt(), arg2 = buf.readVarInt();
        int dx = buf.readVarInt(), dy = buf.readVarInt(), dz = buf.readVarInt();
        String name = buf.readUtf(32);
        int n = buf.readVarInt();
        if (n < 0 || n > 1024) throw new IllegalArgumentException("alvos demais");
        List<BlockPos> t = new ArrayList<>(n);
        for (int i = 0; i < n; i++) t.add(buf.readBlockPos());
        return new EditPacket(op, arg, arg2, dx, dy, dz, name, t);
    }

    public static void handle(EditPacket m, Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context c = ctx.get();
        c.enqueueWork(() -> {
            ServerPlayer p = c.getSender();
            if (p == null || !StagePermissions.has(p, StageRole.ADMIN)) return;
            EditorOps.handle(p, m);
        });
        c.setPacketHandled(true);
    }
}
