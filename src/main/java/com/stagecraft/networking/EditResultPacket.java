package com.stagecraft.networking;

import com.stagecraft.stage_editor.EditorState;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/** Servidor -> cliente: nova seleção (os blocos seguem a seleção ao mover/girar) e uma mensagem. */
public record EditResultPacket(List<BlockPos> selection, String message) {
    public static void encode(EditResultPacket m, FriendlyByteBuf buf) {
        buf.writeVarInt(m.selection.size());
        for (BlockPos p : m.selection) buf.writeBlockPos(p);
        buf.writeUtf(m.message, 200);
    }

    public static EditResultPacket decode(FriendlyByteBuf buf) {
        int n = buf.readVarInt();
        if (n < 0 || n > 1024) throw new IllegalArgumentException("seleção grande demais");
        List<BlockPos> sel = new ArrayList<>(n);
        for (int i = 0; i < n; i++) sel.add(buf.readBlockPos());
        return new EditResultPacket(sel, buf.readUtf(200));
    }

    public static void handle(EditResultPacket m, Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context c = ctx.get();
        c.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> EditorState.applyResult(m.selection(), m.message())));
        c.setPacketHandled(true);
    }
}
