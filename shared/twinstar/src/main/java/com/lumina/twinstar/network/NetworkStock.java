package com.lumina.twinstar.network;

import com.lumina.bridge.key.Key;
import com.lumina.bridge.network.Network;
import com.lumina.bridge.port.Contents;
import com.lumina.bridge.port.IBigStorage;

import java.math.BigInteger;
import java.util.List;
import com.lumina.twinstar.algorithm.execution.Stock;
import com.lumina.twinstar.algorithm.model.Amount;

/** The network's storage as the engine uses it. */
final class NetworkStock implements Stock {
    /** AE2 counts in longs: an astronomical amount goes in and out over many ticks. */
    private static final int MOST_CALLS = 16;

    private final Network network;
    private final Contents storage;
    /** the engine puts something in itself: that is not a machine giving back what a job waits for */
    private boolean delivering;

    NetworkStock(Network network) {
        this.network = network;
        storage = network.storage();
    }

    boolean isDelivering() {
        return delivering;
    }

    @Override
    public Amount insert(Key key, Amount amount) {
        delivering = true;
        try {
            List<IBigStorage> big = network.bigStorages();
            if (big.isEmpty())
                return insert(key, amount, MOST_CALLS);
            // what fits a long goes as AE2 would have it, by its priorities; the rest, or all of an astronomical amount, at once
            Amount done = amount.isBig() ? Amount.ZERO : insert(key, amount, 1);
            for (IBigStorage each : big) {
                if (done.compareTo(amount) >= 0)
                    return done;
                done = done.add(Amount.of(each.insertBig(key, amount.sub(done).bigValue(), false)));
            }
            return done.compareTo(amount) < 0 ? done.add(insert(key, amount.sub(done), MOST_CALLS)) : done;
        } finally {
            delivering = false;
        }
    }

    private Amount insert(Key key, Amount amount, int calls) {
        Amount done = Amount.ZERO;
        for (int i = 0; i < calls && done.compareTo(amount) < 0; i++) {
            long want = amount.sub(done).saturatedLong(), in = storage.insert(key, want, false);
            done = done.add(Amount.of(in));
            if (in < want)
                break;
        }
        return done;
    }

    @Override
    public Amount extract(Key key, Amount amount) {
        Amount done = Amount.ZERO;
        for (IBigStorage each : network.bigStorages()) {
            if (done.compareTo(amount) >= 0)
                return done;
            done = done.add(Amount.of(each.extractBig(key, amount.sub(done).bigValue(), false)));
        }
        for (int i = 0; i < MOST_CALLS && done.compareTo(amount) < 0; i++) {
            long want = amount.sub(done).saturatedLong(), out = storage.extract(key, want, false);
            done = done.add(Amount.of(out));
            if (out < want)
                break;
        }
        return done;
    }

    @Override
    public boolean isInfinite(Key key) {
        return network.isEndless(key);
    }

    /** What there is of it, where AE2 can only say that it is more than it counts to. */
    Amount exact(Key key, long shown) {
        if (shown < Long.MAX_VALUE)
            return Amount.of(shown);
        BigInteger all = BigInteger.ZERO;
        for (IBigStorage each : network.bigStorages())
            all = all.add(each.getAmount(key));
        return Amount.of(all.max(BigInteger.valueOf(shown)));
    }
}
