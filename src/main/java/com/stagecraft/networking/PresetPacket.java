package com.stagecraft.networking;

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

/** Cliente -> servidor: salvar (a partir dos alvos), chamar ou excluir um preset. */
public record PresetPacket(int op, String name, List<BlockPos> targets) {
    public static final int SAVE = 0, RECALL = 1, DELETE = 2;

    public static void encode(PresetPacket m, FriendlyByteBuf buf) {
        buf.writeVarInt(m.op);
        buf.writeUtf(m.name, 32);
        buf.writeVarInt(m.targets.size());
        for (BlockPos p : m.targets) buf.writeBlockPos(p);
    }

    public static PresetPacket decode(FriendlyByteBuf buf) {
        int op = buf.readVarInt();
        String name = buf.readUtf(32);
        int n = buf.readVarInt();
        if (n < 0 || n > 512) throw new IllegalArgumentException("alvos demais");
        List<BlockPos> t = new ArrayList<>(n);
        for (int i = 0; i < n; i++) t.add(buf.readBlockPos());
        return new PresetPacket(op, name, t);
    }

    public static void handle(PresetPacket m, Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context c = ctx.get();
        c.enqueueWork(() -> {
            ServerPlayer p = c.getSender();
            StageRole need = m.op() == RECALL ? StageRole.OPERATOR : StageRole.DESIGNER; // gravar/excluir muda o show
            if (p == null || !StagePermissions.has(p, need) || m.name().isBlank()) return;
            switch (m.op()) {
                case SAVE -> StageOps.savePreset(p.serverLevel(), m.name(), m.targets());
                case RECALL -> StageOps.recallPreset(p.serverLevel(), m.name());
                case DELETE -> StageOps.deletePreset(p.serverLevel(), m.name());
                default -> { }
            }
        });
        c.setPacketHandled(true);
    }
}
