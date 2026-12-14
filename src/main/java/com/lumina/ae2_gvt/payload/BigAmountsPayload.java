package com.lumina.ae2_gvt.payload;

import java.math.BigInteger;
import java.util.LinkedHashMap;
import java.util.Map;

import appeng.api.stacks.AEKey;
import com.lumina.ae2_gvt.AE2GravityTech;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Server → client: what a terminal's network holds beyond AE2's long, per key (exact), so the terminal can show it. */
public record BigAmountsPayload(Map<AEKey, BigInteger> amounts) implements CustomPacketPayload {
    public static final Type<BigAmountsPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(AE2GravityTech.MODID, "big_amounts"));
    public static final StreamCodec<RegistryFriendlyByteBuf, BigAmountsPayload> STREAM_CODEC = StreamCodec.of(
            (buf, payload) -> {
                buf.writeVarInt(payload.amounts.size());
                payload.amounts.forEach((key, amount) -> {
                    AEKey.writeKey(buf, key);
                    buf.writeUtf(amount.toString());
                });
            },
            buf -> {
                int size = buf.readVarInt();
                Map<AEKey, BigInteger> read = new LinkedHashMap<>();
                for (int i = 0; i < size; i++) {
                    AEKey key = AEKey.readKey(buf);
                    BigInteger amount = new BigInteger(buf.readUtf());
                    if (key != null)
                        read.put(key, amount);
                }
                return new BigAmountsPayload(read);
            });

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(BigAmountsPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> com.lumina.ae2_gvt.client.BigAmounts.set(payload.amounts()));
    }
}
