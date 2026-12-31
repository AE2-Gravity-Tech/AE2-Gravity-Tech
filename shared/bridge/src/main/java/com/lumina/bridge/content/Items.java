package com.lumina.bridge.content;

import com.lumina.bridge.data.Data;
import com.lumina.bridge.key.Key;
import com.lumina.bridge.port.World;
import org.jetbrains.annotations.Nullable;

/** Items without a network: a machine is loaded before it is in one. Once the game has started. */
public interface Items {
    /** An item by its full name; null when there is none. */
    @Nullable Key named(String id);

    /** Whether a recipe means it: an item by its name, or with a "#" before it all of a group. */
    boolean matches(Key key, String name);

    /** The fluids of that name, or with a "#" before it of that group. */
    default java.util.List<Key> fluids(String name) {
        return java.util.List.of();
    }

    /** All that {@link #matches} would say yes to, without data on them; one for a mere name. */
    default java.util.List<Key> all(String name) {
        return java.util.List.of();
    }

    /** An item that remembers something, as one with a {@link Tool} or a {@link Cell} does. */
    Key with(Key item, Data data);

    Data write(Key key);

    /** Null when what it was is not in the game any more. */
    @Nullable Key read(Data data);

    /** A mark ({@link ItemSpec#drawnAs}) that stands for something. */
    Key mark(String id, Key origin);

    boolean isMark(Key key);

    /** What a mark stands for; null when it does not say. */
    @Nullable Key origin(Key mark);

    /** AE2's card that has things crafted. */
    Key craftingCard();

    /** AE2's card that makes machines faster. */
    Key speedCard();

    /** An encoded pattern of AE2 or of a mod that adds to it. */
    boolean isPattern(Key key);

    /** What an encoded pattern says; null when it is none, or cannot be read any more. */
    com.lumina.bridge.network.@Nullable NetworkPattern pattern(Key pattern, World world);

    /** A pattern of the crafting table, stonecutter or smithing table: what a molecular assembler makes. */
    boolean isForAssembler(Key pattern, World world);
}
