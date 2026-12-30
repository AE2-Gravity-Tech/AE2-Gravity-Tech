package com.lumina.ae2_gvt.assembly;

import com.lumina.bridge.key.Key;
import com.lumina.bridge.network.NetworkPattern.Stack;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.Set;

/** A recipe of a machine that assemblies are built into, as far as the assemblies need to know it. */
public interface AssemblyRecipe {
    /** Different from those of all other machines' recipes too: orders are saved with it. */
    String id();

    /** Everything one run makes. */
    List<Stack> outputs();

    /** Other amounts of a run (energy and the like) whose totals the machine has to be able to count. */
    default long[] perRun() {
        return new long[0];
    }

    /**
     * Tells apart recipes of the same materials, or with some of another's, as chosen in the stock assembly; 0 if it needs none. A pattern says what
     * it makes, so orders do not ask for it.
     */
    default int circuit() {
        return 0;
    }

    /** The runs, up to {@code limit}, that these amounts are enough for. */
    long most(Map<Key, Long> have, long limit);

    /** Of these amounts, what so many runs use up; null when they are not enough. */
    @Nullable Map<Key, Long> take(Map<Key, Long> have, long runs);

    /** Whether any amount of this could go into it. */
    boolean takes(Key key);

    /** What a run needs of these, which are enough for one: the things it uses up, and those that only have to be there. */
    Set<Key> uses(Map<Key, Long> have);
}
