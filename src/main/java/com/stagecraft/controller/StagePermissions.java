package com.stagecraft.controller;

import com.stagecraft.configuration.StageCraftConfig;
import com.stagecraft.networking.RolePacket;
import com.stagecraft.networking.StageNetwork;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.PacketDistributor;

/** Papel efetivo de cada jogador e checagens usadas por todos os pacotes. O servidor decide; o cliente só exibe. */
public final class StagePermissions {
    private StagePermissions() {}

    public static StageRole role(ServerPlayer player) {
        if (player.hasPermissions(2)) return StageRole.ADMIN;
        if (player.isCreative() && StageCraftConfig.SERVER.creativeIsAdmin.get()) return StageRole.ADMIN;
        MinecraftServer server = player.getServer();
        if (server == null) return StageRole.NONE;
        return StageData.get(server.overworld()).roleOf(player.getUUID()); // papéis ficam no overworld, valem em todas as dimensões
    }

    public static boolean has(ServerPlayer player, StageRole needed) {
        return role(player).atLeast(needed);
    }

    /** Compatibilidade: operar o show. */
    public static boolean canOperate(ServerPlayer player) {
        return has(player, StageRole.OPERATOR);
    }

    public static void sendRole(ServerPlayer player) {
        StageNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new RolePacket(role(player).ordinal()));
    }
}
