package com.lumina.corelib.util;

import com.lumina.bridge.wire.WireBuf;

import java.math.BigInteger;

/**
 * Exact amounts on the wire: a length (a varint, the same as Minecraft's byte-array prefix) and the number's
 * two's-complement bytes, about 0.42 bytes per decimal digit (a decimal string would take 1). Bounded, so a bad
 * packet cannot make the other side allocate megabytes. Reads and writes through the bridge's {@link WireBuf},
 * so it knows no Minecraft version.
 */
public final class BigIntCodec {
    /**
     * Screen data from the server: materials and capacity can exceed the order (1e10000 × the
     * amount per item). Plans stop below the unlimited-capacity stand-in (2^65536 = 8 KiB).
     */
    public static final int SCREEN_MAX_BYTES = 4 * 1024;

    private BigIntCodec() {
    }

    /** Significant bytes kept of a number too big to send whole: the client only shows it. */
    private static final int KEPT_BYTES = 64;
    /** Most bits a shortened number may be shifted by on read (bounds what a bad packet can make the client allocate). */
    private static final int MAX_SHIFT_BITS = 1 << 23;

    /**
     * Screen data (server → client). Only displayed, so a number past {@link #SCREEN_MAX_BYTES} goes as its top bytes
     * and a shift (length 0 marks that form): same size on the wire for any number, about 150 digits right.
     */
    public static void write(WireBuf buf, BigInteger v) {
        byte[] bytes = v.toByteArray();
        if (bytes.length > SCREEN_MAX_BYTES) {
            int shiftBytes = bytes.length - KEPT_BYTES;
            buf.writeVarInt(0);
            buf.writeVarInt(shiftBytes * 8);
            buf.writeVarInt(KEPT_BYTES);
            buf.writeBytes(java.util.Arrays.copyOf(bytes, KEPT_BYTES));
            return;
        }
        buf.writeVarInt(bytes.length);
        buf.writeBytes(bytes);
    }

    public static BigInteger read(WireBuf buf) {
        int length = buf.readVarInt();
        if (length == 0) {
            int shift = buf.readVarInt();
            int kept = buf.readVarInt();
            if (shift < 0 || shift > MAX_SHIFT_BITS || kept < 1 || kept > KEPT_BYTES)
                throw new IllegalArgumentException("Bad shortened number");
            return new BigInteger(buf.readBytes(kept)).shiftLeft(shift);
        }
        if (length < 0 || length > SCREEN_MAX_BYTES)
            throw new IllegalArgumentException("ByteArray with size " + length + " is bigger than allowed " + SCREEN_MAX_BYTES);
        return new BigInteger(buf.readBytes(length));
    }
}
