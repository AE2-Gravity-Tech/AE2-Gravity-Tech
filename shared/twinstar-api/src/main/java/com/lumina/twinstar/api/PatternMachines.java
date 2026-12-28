package com.lumina.twinstar.api;

import com.lumina.bridge.key.Key;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.Function;

/**
 * Which machine a hub pattern is for. The pattern item keeps it (Gravity Tech's synthesis pattern);
 * the mod that owns that item tells the engine how to read it. A hub pattern with a machine is sent
 * to that kind of machine through machine access interfaces ({@link IMachineAccess}); one without
 * is finished inside the hub. It may also name sub-machines: blocks near the machine (an altar's
 * pedestals) that the materials set to go there go into, in their order.
 */
public final class PatternMachines {
    private static Function<Key, @Nullable Key> reader = key -> null;
    private static Function<Key, List<Key>> subReader = key -> List.of();
    private static Function<Key, @Nullable Key> toolReader = key -> null;

    private static java.util.function.BinaryOperator<Key> writer = (pattern, machine) -> pattern;

    private PatternMachines() {
    }

    /** Called once by the mod whose pattern items name a machine. */
    public static void setReader(Function<Key, @Nullable Key> reader) {
        PatternMachines.reader = reader;
    }

    /** Called once by the mod whose pattern items name a machine: the pattern it is given, with that machine. */
    public static void setWriter(java.util.function.BinaryOperator<Key> writer) {
        PatternMachines.writer = writer;
    }

    /** The encoded pattern {@code pattern} with {@code machine} as its machine. */
    public static Key with(Key pattern, Key machine) {
        return writer.apply(pattern, machine);
    }

    /** Called once by the mod whose pattern items name sub-machines. */
    public static void setSubMachineReader(Function<Key, List<Key>> reader) {
        PatternMachines.subReader = reader;
    }

    /** Called once by the mod whose pattern items name a tool. */
    public static void setToolReader(Function<Key, @Nullable Key> reader) {
        PatternMachines.toolReader = reader;
    }

    /**
     * The tool of the encoded pattern {@code definition}, or null: once every material of a run is in the
     * machine, the machine is right-clicked with it.
     */
    public static @Nullable Key toolOf(Key definition) {
        return toolReader.apply(definition);
    }

    /** The sub-machines of the encoded pattern {@code definition}, in the order they are tried. */
    public static List<Key> subMachinesOf(Key definition) {
        return subReader.apply(definition);
    }

    /** The machine of the encoded pattern {@code definition}, or null. */
    public static @Nullable Key of(Key definition) {
        return reader.apply(definition);
    }
}
