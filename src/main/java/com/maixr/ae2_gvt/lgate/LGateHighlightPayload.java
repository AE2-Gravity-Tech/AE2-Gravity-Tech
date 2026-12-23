package com.maixr.ae2_gvt.lgate;

import java.util.ArrayList;
import java.util.List;

import com.lumina.ae2_gvt.AE2GravityTech;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Sends the missing L-Gate cells to exactly the player who right-clicked the core. */
public record LGateHighlightPayload(List<BlockPos> positions) implements CustomPacketPayload {
    public static final Type<LGateHighlightPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(AE2GravityTech.MODID, "l_gate_highlight"));

    public static final StreamCodec<ByteBuf, LGateHighlightPayload> STREAM_CODEC = StreamCodec.of(
            (buf, payload) -> {
                buf.writeInt(payload.positions.size());
                for (BlockPos pos : payload.positions)
                    buf.writeLong(pos.asLong());
            },
            buf -> {
                int size = Math.min(buf.readInt(), 4096);
                List<BlockPos> positions = new ArrayList<>(size);
                for (int i = 0; i < size; i++)
                    positions.add(BlockPos.of(buf.readLong()));
                return new LGateHighlightPayload(positions);
            });

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(LGateHighlightPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> com.maixr.ae2_gvt.lgate.client.LGateHighlightClient.show(payload.positions()));
    }
}
