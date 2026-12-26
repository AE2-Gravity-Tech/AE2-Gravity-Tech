package com.lumina.ae2_gvt.payload;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;

import com.lumina.ae2_gvt.elevator.Minerals;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.item.Item;
import net.minecraftforge.network.NetworkEvent;

/** Server → client: which ores there are to mine, how rare each is and what it grows in, for JEI and EMI; the client knows no world generation. Comes before the recipes. */
public record OreFindsPayload(Map<Item, Minerals.Find> finds) {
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

    public static void handle(OreFindsPayload payload, Supplier<NetworkEvent.Context> context) {
        NetworkEvent.Context ctx = context.get();
        ctx.enqueueWork(() -> Minerals.finds(payload.finds()));
        ctx.setPacketHandled(true);
    }
}
