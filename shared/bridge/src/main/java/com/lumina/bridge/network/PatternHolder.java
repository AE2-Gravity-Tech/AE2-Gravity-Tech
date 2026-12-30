package com.lumina.bridge.network;

import com.lumina.bridge.key.Key;
import com.lumina.bridge.port.ItemSlots;

import java.util.List;
import java.util.Map;

/** What a block that offers patterns to its ME network does with them. */
public interface PatternHolder {
    /** The pattern items the network may use now. */
    List<Key> patterns();

    boolean isBusy();

    /**
     * The network sends the materials of {@code runs} runs.
     *
     * @param oneRun the same thing from several places added up
     * @return false when it does not take them; then nothing of them is kept
     */
    boolean push(NetworkPattern pattern, Map<Key, Long> oneRun, long runs);

    /** All its pattern slots, for AE2's terminal that shows those of the whole network. */
    ItemSlots shelf();
}
