package com.stagecraft.gui;

import com.stagecraft.networking.RequestPacket;
import com.stagecraft.networking.StageNetwork;
import net.minecraft.client.Minecraft;

/** Ponte cliente-only: abre a controladora e pede os dados ao servidor. */
public final class ClientHooks {
    private ClientHooks() {}

    public static void openEditor() {
        StageNetwork.CHANNEL.sendToServer(new RequestPacket(RequestPacket.DATA, 0));
        Minecraft.getInstance().setScreen(new com.stagecraft.stage_editor.EditorScreen());
    }

    public static void openConsole() {
        StageNetwork.CHANNEL.sendToServer(new RequestPacket(RequestPacket.DATA, 0));
        Minecraft.getInstance().setScreen(new ConsoleScreen());
    }
}
