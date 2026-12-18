package com.example.divine.network;

import com.example.divine.DivineMod;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

public final class DivineNetwork {
    private static final String PROTOCOL = "1";

    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(DivineMod.MODID, "main"),
            () -> PROTOCOL,
            PROTOCOL::equals,
            PROTOCOL::equals);

    private DivineNetwork() {
    }

    public static void register() {
        CHANNEL.registerMessage(0, HeavenPacket.class,
                HeavenPacket::encode, HeavenPacket::decode, HeavenPacket::handle);
    }
}
