package com.lumina.ae2_gvt.payload;

import java.util.Map;

import com.lumina.ae2_gvt.AE2GravityTech;
import com.lumina.ae2_gvt.factory.FactoryCircuits;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Server → client: the circuit numbers of the gravity factory's recipes, for JEI and EMI; they are kept with the world. */
public record FactoryCircuitsPayload(Map<ResourceLocation, Integer> numbers) implements CustomPacketPayload {
    public static final Type<FactoryCircuitsPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(AE2GravityTech.MODID, "factory_circuits"));
    public static final StreamCodec<FriendlyByteBuf, FactoryCircuitsPayload> STREAM_CODEC =
            StreamCodec.ofMember(FactoryCircuitsPayload::write, FactoryCircuitsPayload::read);

    public void write(FriendlyByteBuf buf) {
        buf.writeMap(numbers, (b, id) -> b.writeResourceLocation(id), (b, number) -> b.writeVarInt(number));
    }

    public static FactoryCircuitsPayload read(FriendlyByteBuf buf) {
        return new FactoryCircuitsPayload(buf.readMap(b -> b.readResourceLocation(), b -> b.readVarInt()));
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(FactoryCircuitsPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> FactoryCircuits.set(payload.numbers()));
    }
}
