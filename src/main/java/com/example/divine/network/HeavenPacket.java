package com.example.divine.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public class HeavenPacket {
    private final long endGameTime;

    public HeavenPacket(long endGameTime) {
        this.endGameTime = endGameTime;
    }

    public static void encode(HeavenPacket p, FriendlyByteBuf buf) {
        buf.writeLong(p.endGameTime);
    }

    public static HeavenPacket decode(FriendlyByteBuf buf) {
        return new HeavenPacket(buf.readLong());
    }

    public static void handle(HeavenPacket p, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> HeavenState.endGameTime = p.endGameTime);
        ctx.get().setPacketHandled(true);
    }
}
