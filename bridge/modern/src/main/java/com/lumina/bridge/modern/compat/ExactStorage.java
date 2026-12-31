package com.lumina.bridge.modern.compat;

//? if <26.1 {
import appeng.api.stacks.AEKey;

import java.math.BigInteger;

/**
 * What the adapters share: they read and take out. Putting in stays AE2's way, with its priorities and
 * partitions, unless an adapter has a big insert of its own to offer.
 */
abstract class ExactStorage implements AeStorage {
    @Override
    public BigInteger insertBig(AEKey key, BigInteger amount, boolean simulate) {
        return BigInteger.ZERO;
    }
}
//?}
