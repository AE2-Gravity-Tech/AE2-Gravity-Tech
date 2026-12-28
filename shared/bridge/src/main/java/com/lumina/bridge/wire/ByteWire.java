package com.lumina.bridge.wire;

/** A {@link WireBuf} over anything that takes single bytes: a version only says how to write and read those. */
public abstract class ByteWire implements WireBuf {
    protected abstract void writeByte(int value);

    protected abstract byte readByte();

    @Override
    public final void writeVarInt(int value) {
        while ((value & ~0x7F) != 0) {
            writeByte((value & 0x7F) | 0x80);
            value >>>= 7;
        }
        writeByte(value);
    }

    @Override
    public final int readVarInt() {
        int value = 0;
        for (int shift = 0; shift < 35; shift += 7) {
            byte b = readByte();
            value |= (b & 0x7F) << shift;
            if ((b & 0x80) == 0)
                return value;
        }
        throw new IllegalArgumentException("VarInt is too big");
    }
}
