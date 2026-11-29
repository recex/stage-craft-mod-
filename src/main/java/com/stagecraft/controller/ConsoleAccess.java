package com.stagecraft.controller;

import com.stagecraft.gui.ClientHooks;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;

/** Abre a controladora (GUI) no cliente, se o jogador tiver permissão. Chamar só do lado cliente. */
public final class ConsoleAccess {
    private ConsoleAccess() {}

    public static void openEditor(Player player) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> ClientHooks::openEditor); // o servidor decide o que cada papel pode fazer
    }

    public static void open(Player player) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> ClientHooks::openConsole);
    }
}
