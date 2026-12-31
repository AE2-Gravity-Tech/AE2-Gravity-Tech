package com.lumina.bridge.port;

import com.lumina.bridge.key.Key;
import com.lumina.bridge.Pos;
import com.lumina.bridge.Face;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Set;
import java.util.function.BiConsumer;

/**
 * What the engine does to a machine's own containers: put in, take out, look inside. The engine only knows this
 * interface; the version's adapter fills it in (capabilities differ between Minecraft versions). One instance
 * is for one world. Server thread only.
 */
public interface MachineStorage {
    /** Whether the position has any item container (what a machine with only a GUI does not have). */
    boolean hasItemStorage(Pos pos);

    /** Puts in; returns how much went in. {@code faces}: the sides to try, null = no side. */
    long insert(Pos pos, List<@Nullable Face> faces, Key key, long amount);

    /** How much of {@code amount} {@link #insert} would take now. */
    long room(Pos pos, List<@Nullable Face> faces, Key key, long amount);

    /** Takes out up to {@code amount} of an item; what is taken is also reported to {@code taken}. */
    long retrieve(Pos pos, Key key, long amount, BiConsumer<Key, Long> taken);

    /** Takes what the machine made: every output except {@code keep}; {@code wantOther} are also taken. */
    void extractOutputs(Pos pos, Set<Key> wantOther, Set<Key> keep, Set<Key> products, BiConsumer<Key, Long> taken);

    boolean holdsAny(Pos pos, Set<Key> keys);

    /** Takes up to {@code limit} of whatever is {@code wanted}, from any slot or tank that gives it. */
    void take(Pos pos, java.util.function.Predicate<Key> wanted, long limit, BiConsumer<Key, Long> taken);

    /** How much of what is {@code wanted} lies in its slots and tanks. */
    long count(Pos pos, java.util.function.Predicate<Key> wanted);

    /** Whether the position shows a container for such a thing at that side; null for no side. */
    default boolean opens(Pos pos, @Nullable Face face, Key key) {
        return false;
    }

    /** Moves everything {@code wanted} that it gives out at these sides into {@code to}, as far as that takes it. */
    default void empty(Pos pos, List<Face> faces, java.util.function.Predicate<Key> wanted, Contents to) {
    }

    /** What cables of energy see at that side; null for nothing. */
    default @Nullable Energy energy(Pos pos, @Nullable Face face) {
        return null;
    }

    /** Forgets what was learnt about the machine at the position (its slot roles). */
    void forget(Pos pos);

    /** Text for the debug log. */
    String describe(Pos pos);

    String contentsAt(Pos pos);

    String describeInsert(Pos pos, List<@Nullable Face> faces, Key key, long amount);
}
