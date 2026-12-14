package com.lumina.ae2_gvt.payload;

import java.math.BigInteger;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;

import appeng.api.stacks.AEKey;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

/** Server → client: what a terminal's network holds beyond AE2's long, per key (exact), so the terminal can show it. */
public record BigAmountsPayload(Map<AEKey, BigInteger> amounts) {
    public void write(FriendlyByteBuf buf) {
        buf.writeVarInt(amounts.size());
        amounts.forEach((key, amount) -> {
            // readKey expects the key type id first; writeToPacket alone leaves it out and the client drops the connection
            AEKey.writeKey(buf, key);
            buf.writeUtf(amount.toString());
        });
    }

    public static BigAmountsPayload read(FriendlyByteBuf buf) {
        int size = buf.readVarInt();
        Map<AEKey, BigInteger> read = new LinkedHashMap<>();
        for (int i = 0; i < size; i++) {
            AEKey key = AEKey.readKey(buf);
            BigInteger amount = new BigInteger(buf.readUtf());
            if (key != null)
                read.put(key, amount);
        }
        return new BigAmountsPayload(read);
    }

    public static void handle(BigAmountsPayload payload, Supplier<NetworkEvent.Context> context) {
        NetworkEvent.Context ctx = context.get();
        ctx.enqueueWork(() -> com.lumina.ae2_gvt.client.BigAmounts.set(payload.amounts()));
        ctx.setPacketHandled(true);
    }
}
