package com.lumina.bridge.port;

import com.lumina.bridge.Pos;
import com.lumina.bridge.Place;

/**
 * One loaded world as the engine sees it: what it asks about blocks and time, and the two ways it works on machines in
 * it ({@link #storage()}, {@link #actions()}). The version's adapter fills it in. Equal worlds are the same world.
 * Server thread only.
 */
public interface World {
    /** The machines' own containers in this world. */
    MachineStorage storage();

    /** What a player would do in this world (right click, GUI, placing). */
    WorldActions actions();

    /** What lies and lives in it. */
    default com.lumina.bridge.content.Life life() {
        throw new UnsupportedOperationException();
    }

    /** Its full name, as "minecraft:overworld", for {@link com.lumina.bridge.Platform#world}. */
    default String name() {
        throw new UnsupportedOperationException();
    }

    boolean isLoaded(Pos pos);

    long getGameTime();

    /** The redstone signal at the position: what its neighbours give it or what a comparator reads off it, the stronger. */
    int signalAt(Pos pos);

    /** Whether the block shows that it is running (a lit furnace); false when it has no such look. */
    boolean isWorking(Pos pos);

    boolean hasTag(com.lumina.bridge.key.Key key, String tag);

    /** What kind of machine stands at the position: the {@link com.lumina.bridge.key.Key#variety() variety} of the block's item; null when there is no block. */
    @org.jetbrains.annotations.Nullable String blockVariety(Pos pos);

    /** The block's item, to show it; null when it has none. */
    default com.lumina.bridge.key.@org.jetbrains.annotations.Nullable Key blockItem(Pos pos) {
        return null;
    }

    /** The registry name of the block at the position, for the debug log. */
    String blockId(Pos pos);

    /** The machine of ours that stands there; null for anything else and in a chunk that is not loaded. */
    default @org.jetbrains.annotations.Nullable com.lumina.bridge.content.Machine machine(Pos pos) {
        return null;
    }

    /** The same for a part on that side of a cable; null as the side for a block. */
    default @org.jetbrains.annotations.Nullable com.lumina.bridge.content.Machine machine(Pos pos, com.lumina.bridge.@org.jetbrains.annotations.Nullable Face side) {
        return side == null ? machine(pos) : null;
    }

    /** Of the network whose ME controller, or one of our blocks, stands there; null for no network. */
    default com.lumina.bridge.network.@org.jetbrains.annotations.Nullable Channels channels(Pos pos) {
        return null;
    }

    /** The position together with this world, to keep for later. */
    Place place(Pos pos);
}
