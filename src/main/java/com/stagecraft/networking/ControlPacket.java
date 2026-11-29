package com.stagecraft.networking;

import com.stagecraft.ai.AiOps;
import com.stagecraft.ai.LightStyle;
import com.stagecraft.animation.EffectConfig;
import com.stagecraft.animation.EffectType;
import com.stagecraft.controller.StageData;
import com.stagecraft.controller.StageOps;
import com.stagecraft.controller.StagePermissions;
import com.stagecraft.controller.StageRole;
import com.stagecraft.timeline.ShowCodec;
import com.stagecraft.timeline.ShowEngine;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/** Cliente -> servidor: transporte dos executores, prévias, Grand Master/Blackout e shows salvos. */
public record ControlPacket(int op, int exec, int arg, String name, float a, float b, float c, List<BlockPos> targets) {
    public static final int GO = 0, BACK = 1, PAUSE = 2, STOP = 3, RELEASE = 4, FLASH = 5, LEVEL = 6,
            PLAY_ANIM = 7, PLAY_EFFECT = 8, STOP_PREVIEW = 9, GRAND = 10, BLACKOUT = 11,
            SAVE_SHOW = 12, LOAD_SHOW = 13, DELETE_SHOW = 14, TAP = 15, BPM = 16, BEAT_SOURCE = 17, GENERATE = 18;

    /** Papel mínimo para cada operação. */
    private static StageRole required(int op) {
        return switch (op) {
            case SAVE_SHOW, LOAD_SHOW, DELETE_SHOW, GENERATE -> StageRole.DESIGNER;
            default -> StageRole.OPERATOR;
        };
    }

    public static ControlPacket simple(int op, int exec) {
        return new ControlPacket(op, exec, 0, "", 0F, 0F, 0F, List.of());
    }

    public static void encode(ControlPacket m, FriendlyByteBuf buf) {
        buf.writeVarInt(m.op);
        buf.writeVarInt(m.exec);
        buf.writeVarInt(m.arg);
        buf.writeUtf(m.name, 32);
        buf.writeFloat(m.a);
        buf.writeFloat(m.b);
        buf.writeFloat(m.c);
        buf.writeVarInt(m.targets.size());
        for (BlockPos p : m.targets) buf.writeBlockPos(p);
    }

    public static ControlPacket decode(FriendlyByteBuf buf) {
        int op = buf.readVarInt(), exec = buf.readVarInt(), arg = buf.readVarInt();
        String name = buf.readUtf(32);
        float a = buf.readFloat(), b = buf.readFloat(), c = buf.readFloat();
        int n = buf.readVarInt();
        if (n < 0 || n > 512) throw new IllegalArgumentException("alvos demais");
        List<BlockPos> t = new ArrayList<>(n);
        for (int i = 0; i < n; i++) t.add(buf.readBlockPos());
        return new ControlPacket(op, exec, arg, name, a, b, c, t);
    }

    private static float unit(float v) {
        return Float.isFinite(v) ? Math.max(0F, Math.min(1F, v)) : 0F;
    }

    public static void handle(ControlPacket m, Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context c = ctx.get();
        c.enqueueWork(() -> {
            ServerPlayer p = c.getSender();
            if (p == null || !StagePermissions.has(p, required(m.op()))) return;
            ServerLevel lvl = p.serverLevel();
            StageData d = StageData.get(lvl);
            int ex = m.exec();
            switch (m.op()) {
                case GO -> ShowEngine.of(lvl).go(lvl, ex);
                case BACK -> ShowEngine.of(lvl).back(lvl, ex);
                case PAUSE -> ShowEngine.of(lvl).pause(ex);
                case STOP -> ShowEngine.of(lvl).stop(ex);
                case RELEASE -> ShowEngine.of(lvl).release(lvl, ex);
                case FLASH -> ShowEngine.of(lvl).flash(lvl, ex, m.arg() != 0);
                case LEVEL -> {
                    if (ex >= 0 && ex < ShowEngine.EXECUTORS) {
                        d.show.levels[ex] = unit(m.a());
                        d.setDirty();
                        ShowEngine.broadcastStatus(lvl);
                    }
                }
                case PLAY_ANIM -> ShowEngine.of(lvl).playAnimation(lvl, m.name(), m.targets(), m.a() <= 0F ? 1F : m.a(), m.arg() != 0);
                case PLAY_EFFECT -> {
                    EffectConfig cfg = new EffectConfig(EffectType.byOrdinal(m.arg() & 0xFF)); // bit 8 = sync
                    cfg.speed = m.a();
                    cfg.size = m.b();
                    cfg.spread = m.c();
                    cfg.clamp();
                    ShowEngine.of(lvl).playEffect(lvl, cfg, m.targets(), ((m.arg() >> 8) & 1) != 0);
                }
                case STOP_PREVIEW -> ShowEngine.of(lvl).release(lvl, ShowEngine.PREVIEW);
                case GRAND -> {
                    d.grandMaster = unit(m.a());
                    d.setDirty();
                    ShowEngine.broadcastStatus(lvl);
                }
                case BLACKOUT -> {
                    d.blackout = m.arg() != 0;
                    d.setDirty();
                    ShowEngine.broadcastStatus(lvl);
                }
                case SAVE_SHOW -> {
                    String n = m.name().trim();
                    if (!n.isEmpty() && (d.savedShows.containsKey(n) || d.savedShows.size() < 32)) {
                        d.savedShows.put(n, ShowCodec.write(d.show));
                        d.setDirty();
                        StageOps.sync(lvl);
                    }
                }
                case LOAD_SHOW -> {
                    CompoundTag saved = d.savedShows.get(m.name());
                    if (saved != null) {
                        ShowEngine eng = ShowEngine.of(lvl);
                        for (int i = 0; i <= ShowEngine.PREVIEW; i++) eng.stop(i);
                        d.show = ShowCodec.read(saved, d.fixtures::containsKey);
                        d.setDirty();
                        StageOps.sync(lvl);
                        ShowEngine.broadcastStatus(lvl);
                    }
                }
                case DELETE_SHOW -> {
                    if (d.savedShows.remove(m.name()) != null) {
                        d.setDirty();
                        StageOps.sync(lvl);
                    }
                }
                case TAP -> ShowEngine.of(lvl).tap(lvl);
                case BPM -> ShowEngine.of(lvl).setBpm(lvl, m.a());
                case BEAT_SOURCE -> {
                    d.beatSource = m.arg() == 1 ? 1 : 0;
                    d.setDirty();
                    ShowEngine.broadcastStatus(lvl);
                }
                case GENERATE -> p.sendSystemMessage(net.minecraft.network.chat.Component.literal(
                        AiOps.generate(lvl, LightStyle.byOrdinal(m.arg()), ex, (long) m.a(), m.targets())));
                default -> { }
            }
        });
        c.setPacketHandled(true);
    }
}
