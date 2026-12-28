package com.lumina.bridge.wire;

import io.netty.buffer.ByteBuf;

/** Minecraft's packet buffer (Netty's) as a {@link WireBuf}. */
public final class Wire {
    private Wire() {
    }

    public static WireBuf of(ByteBuf buf) {
        return new ByteWire() {
            @Override
            protected void writeByte(int value) {
                buf.writeByte(value);
            }

            @Override
            protected byte readByte() {
                return buf.readByte();
            }

            @Override
            public void writeBytes(byte[] bytes) {
                buf.writeBytes(bytes);
            }

            @Override
            public byte[] readBytes(int length) {
                byte[] out = new byte[length];
                buf.readBytes(out);
                return out;
            }
        };
    }
}
