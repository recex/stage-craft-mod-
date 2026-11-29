package com.stagecraft.controller;

import com.stagecraft.equipment.FixtureBlockEntity;
import com.stagecraft.networking.DataPacket;
import com.stagecraft.networking.StageNetwork;
import com.stagecraft.timeline.ShowEngine;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.network.PacketDistributor;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/** Operações do servidor sobre fixtures e dados da mesa (chamadas pelos pacotes e comandos). */
public final class StageOps {
    private static final int MAX_TARGETS = 512;

    private StageOps() {}

    private static FixtureBlockEntity fixtureAt(ServerLevel level, BlockPos pos) {
        if (!level.hasChunkAt(pos)) return null;
        BlockEntity be = level.getBlockEntity(pos);
        return be instanceof FixtureBlockEntity fe ? fe : null;
    }

    public static void apply(ServerLevel level, Collection<BlockPos> targets, List<ParamChange> changes) {
        int n = 0;
        for (BlockPos pos : targets) {
            if (++n > MAX_TARGETS) break;
            FixtureBlockEntity fe = fixtureAt(level, pos);
            if (fe == null) continue;
            fe.updateState(s -> {
                for (ParamChange c : changes) c.param().apply(s, c.value());
            });
        }
    }

    public static void savePreset(ServerLevel level, String name, Collection<BlockPos> targets) {
        StageData d = StageData.get(level);
        String nm = name.length() > 32 ? name.substring(0, 32) : name;
        StageData.Preset preset = null;
        for (StageData.Preset p : d.presets) if (p.name.equals(nm)) preset = p;
        if (preset == null) {
            if (d.presets.size() >= 64) return;
            preset = new StageData.Preset(nm);
            d.presets.add(preset);
        }
        preset.states.clear();
        int n = 0;
        for (BlockPos pos : targets) {
            if (++n > MAX_TARGETS) break;
            FixtureBlockEntity fe = fixtureAt(level, pos);
            if (fe == null) continue;
            CompoundTag t = new CompoundTag();
            fe.getState().save(t);
            preset.states.put(pos.immutable(), t);
        }
        d.setDirty();
        sync(level);
    }

    public static void recallPreset(ServerLevel level, String name) {
        for (StageData.Preset p : StageData.get(level).presets) {
            if (!p.name.equals(name)) continue;
            for (Map.Entry<BlockPos, CompoundTag> e : p.states.entrySet()) {
                FixtureBlockEntity fe = fixtureAt(level, e.getKey());
                if (fe != null) fe.updateState(s -> s.load(e.getValue()));
            }
            return;
        }
    }

    public static void deletePreset(ServerLevel level, String name) {
        StageData d = StageData.get(level);
        if (d.presets.removeIf(p -> p.name.equals(name))) {
            d.setDirty();
            sync(level);
        }
    }

    /** Envia o estado completo da mesa a todos na dimensão. */
    public static void sync(ServerLevel level) {
        StageNetwork.CHANNEL.send(PacketDistributor.DIMENSION.with(level::dimension),
                new DataPacket(StageData.get(level).toSyncTag()));
    }

    public static void sendTo(ServerPlayer player) {
        StageNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player),
                new DataPacket(StageData.get(player.serverLevel()).toSyncTag()));
        ShowEngine.sendStatusTo(player);
    }
}
