package com.stagecraft.networking;

import com.stagecraft.gui.ClientStageState;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Servidor -> cliente: Grand Master, Blackout e o estado dos 8 executores + prévia (9 entradas). */
public record StatusPacket(float grandMaster, boolean blackout, int[] state, int[] cue, float[] level, boolean[] flash,
                           float bpm, int beatSource, long beatAnchor) {
    public static final int N = 9;

    public static void encode(StatusPacket m, FriendlyByteBuf buf) {
        buf.writeFloat(m.grandMaster);
        buf.writeBoolean(m.blackout);
        for (int i = 0; i < N; i++) {
            buf.writeByte(m.state[i]);
            buf.writeVarInt(m.cue[i] + 1);
            buf.writeFloat(m.level[i]);
            buf.writeBoolean(m.flash[i]);
        }
        buf.writeFloat(m.bpm);
        buf.writeByte(m.beatSource);
        buf.writeLong(m.beatAnchor);
    }

    public static StatusPacket decode(FriendlyByteBuf buf) {
        float gm = buf.readFloat();
        boolean bo = buf.readBoolean();
        int[] state = new int[N], cue = new int[N];
        float[] level = new float[N];
        boolean[] flash = new boolean[N];
        for (int i = 0; i < N; i++) {
            state[i] = buf.readByte();
            cue[i] = buf.readVarInt() - 1;
            level[i] = buf.readFloat();
            flash[i] = buf.readBoolean();
        }
        return new StatusPacket(gm, bo, state, cue, level, flash, buf.readFloat(), buf.readByte(), buf.readLong());
    }

    public static void handle(StatusPacket m, Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context c = ctx.get();
        c.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientStageState.setStatus(m)));
        c.setPacketHandled(true);
    }
}
