package com.lumina.twinstar.network;

import com.lumina.bridge.key.Key;
import com.lumina.bridge.port.Contents;
import com.lumina.twinstar.algorithm.execution.Stock;
import com.lumina.twinstar.algorithm.model.Amount;

/** The network's storage as the engine uses it. */
final class NetworkStock implements Stock {
    /** AE2 counts in longs: an astronomical amount goes in and out over many ticks. */
    private static final int MOST_CALLS = 16;

    private final Contents storage;
    /** the engine puts something in itself: that is not a machine giving back what a job waits for */
    private boolean delivering;

    NetworkStock(Contents storage) {
        this.storage = storage;
    }

    boolean isDelivering() {
        return delivering;
    }

    @Override
    public Amount insert(Key key, Amount amount) {
        delivering = true;
        try {
            Amount done = Amount.ZERO;
            for (int i = 0; i < MOST_CALLS && done.compareTo(amount) < 0; i++) {
                long want = amount.sub(done).saturatedLong(), in = storage.insert(key, want, false);
                done = done.add(Amount.of(in));
                if (in < want)
                    break;
            }
            return done;
        } finally {
            delivering = false;
        }
    }

    @Override
    public Amount extract(Key key, Amount amount) {
        Amount done = Amount.ZERO;
        for (int i = 0; i < MOST_CALLS && done.compareTo(amount) < 0; i++) {
            long want = amount.sub(done).saturatedLong(), out = storage.extract(key, want, false);
            done = done.add(Amount.of(out));
            if (out < want)
                break;
        }
        return done;
    }

    /** Which cells never run out is a list the packs keep; it is not connected yet. */
    @Override
    public boolean isInfinite(Key key) {
        return false;
    }
}
