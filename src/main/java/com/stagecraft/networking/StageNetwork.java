package com.stagecraft.networking;

import com.stagecraft.core.StageCraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

/** Canal de rede do mod. O servidor é a fonte da verdade; os clientes só pedem alterações. */
public final class StageNetwork {
    private static final String PROTOCOL = "1";

    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(StageCraft.MODID, "main"), () -> PROTOCOL, PROTOCOL::equals, PROTOCOL::equals);

    private StageNetwork() {}

    public static void register() {
        int id = 0;
        CHANNEL.registerMessage(id++, ApplyPacket.class, ApplyPacket::encode, ApplyPacket::decode, ApplyPacket::handle);
        CHANNEL.registerMessage(id++, DataPacket.class, DataPacket::encode, DataPacket::decode, DataPacket::handle);
        CHANNEL.registerMessage(id++, RequestPacket.class, RequestPacket::encode, RequestPacket::decode, RequestPacket::handle);
        CHANNEL.registerMessage(id++, MonitorPacket.class, MonitorPacket::encode, MonitorPacket::decode, MonitorPacket::handle);
        CHANNEL.registerMessage(id++, PresetPacket.class, PresetPacket::encode, PresetPacket::decode, PresetPacket::handle);
        CHANNEL.registerMessage(id++, ShowPacket.class, ShowPacket::encode, ShowPacket::decode, ShowPacket::handle);
        CHANNEL.registerMessage(id++, ControlPacket.class, ControlPacket::encode, ControlPacket::decode, ControlPacket::handle);
        CHANNEL.registerMessage(id++, StatusPacket.class, StatusPacket::encode, StatusPacket::decode, StatusPacket::handle);
        CHANNEL.registerMessage(id++, EditPacket.class, EditPacket::encode, EditPacket::decode, EditPacket::handle);
        CHANNEL.registerMessage(id++, EditResultPacket.class, EditResultPacket::encode, EditResultPacket::decode, EditResultPacket::handle);
        CHANNEL.registerMessage(id++, RolePacket.class, RolePacket::encode, RolePacket::decode, RolePacket::handle);
    }
}
