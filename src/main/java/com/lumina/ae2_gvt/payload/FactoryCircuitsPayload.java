package com.lumina.ae2_gvt.payload;

import java.util.Map;
import java.util.function.Supplier;

import com.lumina.ae2_gvt.factory.FactoryCircuits;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.NetworkEvent;

/** Server → client: the circuit numbers of the gravity factory's recipes, for JEI and EMI; they are kept with the world. */
public record FactoryCircuitsPayload(Map<ResourceLocation, Integer> numbers) {
    public void write(FriendlyByteBuf buf) {
        buf.writeMap(numbers, FriendlyByteBuf::writeResourceLocation, FriendlyByteBuf::writeVarInt);
    }

    public static FactoryCircuitsPayload read(FriendlyByteBuf buf) {
        return new FactoryCircuitsPayload(buf.readMap(FriendlyByteBuf::readResourceLocation, FriendlyByteBuf::readVarInt));
    }

    public static void handle(FactoryCircuitsPayload payload, Supplier<NetworkEvent.Context> context) {
        NetworkEvent.Context ctx = context.get();
        ctx.enqueueWork(() -> FactoryCircuits.set(payload.numbers()));
        ctx.setPacketHandled(true);
    }
}
