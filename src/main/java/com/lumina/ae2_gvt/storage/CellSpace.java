package com.lumina.ae2_gvt.storage;

/**
 * Room in a cell that holds keys of several AE2 types, counted as AE2 counts it in one type's: every key costs a fixed number of
 * bytes, and each type's amounts together fill whole bytes at that type's own rate.
 */
final class CellSpace {
    private final long totalBytes;
    private final int bytesPerKey, maxKeys;

    CellSpace(long totalBytes, int bytesPerKey, int maxKeys) {
        this.totalBytes = totalBytes;
        this.bytesPerKey = bytesPerKey;
        this.maxKeys = maxKeys;
    }

    /** Bytes that {@code amount} of one type fills. */
    static long bytes(long amount, int perByte) {
        return amount / perByte + (amount % perByte == 0 ? 0 : 1);
    }

    long used(int keys, long amountBytes) {
        return amountBytes + (long) keys * bytesPerKey;
    }

    /** Negative in a cell filled when a key cost less. */
    long free(int keys, long amountBytes) {
        return totalBytes - used(keys, amountBytes);
    }

    /**
     * How much more of a key fits.
     *
     * @param isNew  the key is not in the cell yet
     * @param stored of the key's type, all its keys together
     */
    long room(int keys, long amountBytes, boolean isNew, long stored, int perByte) {
        long free = free(keys, amountBytes);
        if (isNew) {
            if (keys >= maxKeys)
                return 0;
            free -= bytesPerKey;
        }
        if (free < 0)
            return 0;
        long inLastByte = stored % perByte;
        return free * perByte + (inLastByte == 0 ? 0 : perByte - inLastByte);
    }

    /** The most of one key when the cell is shared out evenly between so many of them. */
    long evenShare(long keys, int perByte) {
        return Math.max(0, ((totalBytes - keys * bytesPerKey) * perByte + keys - 1) / keys);
    }
}
