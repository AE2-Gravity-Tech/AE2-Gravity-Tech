package com.lumina.ae2_gvt.payload;

import java.util.HashMap;
import java.util.Map;

import com.lumina.ae2_gvt.AE2GravityTech;
import com.lumina.ae2_gvt.elevator.Minerals;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Server → client: which ores there are to mine, how rare each is and what it grows in, for JEI and EMI; the client knows no world generation. Comes before the recipes. */
public record OreFindsPayload(Map<Item, Minerals.Find> finds) implements CustomPacketPayload {
    public static final Type<OreFindsPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(AE2GravityTech.MODID, "ore_finds"));
    public static final StreamCodec<FriendlyByteBuf, OreFindsPayload> STREAM_CODEC = StreamCodec.ofMember(OreFindsPayload::write, OreFindsPayload::read);

    public void write(FriendlyByteBuf buf) {
        buf.writeVarInt(finds.size());
        finds.forEach((item, find) -> {
            buf.writeVarInt(BuiltInRegistries.ITEM.getId(item));
            buf.writeVarInt(find.level());
            buf.writeVarInt(BuiltInRegistries.ITEM.getId(find.rock()));
            buf.writeDouble(find.blocks());
            buf.writeVarInt(find.number());
        });
    }

    public static OreFindsPayload read(FriendlyByteBuf buf) {
        Map<Item, Minerals.Find> finds = new HashMap<>();
        for (int i = buf.readVarInt(); i > 0; i--)
            finds.put(BuiltInRegistries.ITEM.byId(buf.readVarInt()),
                    new Minerals.Find(buf.readVarInt(), BuiltInRegistries.ITEM.byId(buf.readVarInt()), buf.readDouble(), buf.readVarInt()));
        return new OreFindsPayload(finds);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(OreFindsPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> Minerals.finds(payload.finds()));
    }
}
