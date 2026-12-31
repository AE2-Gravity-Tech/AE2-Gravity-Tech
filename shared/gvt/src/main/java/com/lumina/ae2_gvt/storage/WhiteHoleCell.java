package com.lumina.ae2_gvt.storage;

import com.lumina.bridge.content.Machine;
import com.lumina.bridge.content.Site;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.network.NetworkNode;
import com.lumina.bridge.port.Contents;

import java.util.function.BiConsumer;

/**
 * The white hole energy cell, the black hole disk's other half: a network with one never runs out of power, and in its terminal lies a heap of FE that does not
 * get smaller, for machines that take that. It gives; it takes nothing in.
 */
final class WhiteHoleCell implements Machine {
    private static final NetworkNode.Spec NODE = new NetworkNode.Spec(true, false, false, new NetworkNode.Source(new Heap(), true));

    private final Site site;

    WhiteHoleCell(Site site) {
        this.site = site;
    }

    @Override
    public void started() {
        site.node(NODE);
    }

    private static final class Heap implements Contents {
        @Override
        public boolean isEndless(Key key) {
            return key.equals(Fe.key());
        }

        @Override
        public void forEach(BiConsumer<Key, Long> each) {
            each.accept(Fe.key(), Long.MAX_VALUE);
        }

        @Override
        public long insert(Key key, long amount, boolean simulate) {
            return 0;
        }

        @Override
        public long extract(Key key, long amount, boolean simulate) {
            return isEndless(key) ? Math.max(0, amount) : 0;
        }
    }
}
