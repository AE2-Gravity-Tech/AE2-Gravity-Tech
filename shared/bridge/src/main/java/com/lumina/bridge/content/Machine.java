package com.lumina.bridge.content;

import java.util.Map;
import com.lumina.bridge.port.Energy;
import com.lumina.bridge.network.NetworkPattern;
import com.lumina.bridge.Face;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.port.FluidTanks;
import com.lumina.bridge.port.ItemSlots;
import org.jetbrains.annotations.Nullable;

import java.util.function.BiConsumer;

/** What stands in one placed block. Written once; the version's block entity only passes calls on. Server thread only. */
public interface Machine {
    /** What {@link #save} wrote; empty when it was just placed. */
    default void load(Data saved) {
    }

    default void save(Data out) {
    }

    /** It was just placed by an item that keeps something: what {@link Items#with} put on it. */
    default void placed(Data item) {
    }

    /** It is in the world now: placed, or its chunk loaded. After {@link #load}. */
    default void started() {
    }

    /** Its chunk unloads or it is gone; {@link #save} is still asked after an unload. Not when the whole server ends. */
    default void stopped() {
    }

    /** Ticks from one {@link #tick} to the next; 0 = never. */
    default int every() {
        return 0;
    }

    default void tick() {
    }

    /** Broken: what falls out besides the block. Before {@link #stopped}. */
    default void broken(BiConsumer<Key, Long> drops) {
    }

    /** Right click; true when it did something. */
    default boolean used(Player player, Face face) {
        return false;
    }

    /** What hoppers and pipes see at a side; the same one each time. Null for nothing. */
    default @Nullable ItemSlots slots(@Nullable Face side) {
        return null;
    }

    /** What cables of energy see there. */
    default @Nullable Energy energy(@Nullable Face side) {
        return null;
    }

    /** A pattern provider beside it hands it whole patterns, and does not put things into its slots. */
    default boolean takesPatterns() {
        return false;
    }

    /** As {@link com.lumina.bridge.network.PatternHolder#push}, from such a provider. */
    default boolean push(NetworkPattern pattern, Map<Key, Long> oneRun, long runs) {
        return false;
    }

    /** What other mods' block information says of it, asked a few times a second while somebody looks at it. */
    default java.util.List<Text> about() {
        return java.util.List.of();
    }

    /** What AE2's memory card copies from it; null for nothing. */
    default @Nullable Data settings() {
        return null;
    }

    /** From such a card, for a player who holds it. Everything in it comes from an item: check it. */
    default void settings(Data copied, Player player) {
    }

    /** The same for fluids. */
    default @Nullable FluidTanks tanks(@Nullable Face side) {
        return null;
    }
}
