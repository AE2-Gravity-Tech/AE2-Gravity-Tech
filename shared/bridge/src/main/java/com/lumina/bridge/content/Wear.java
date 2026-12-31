package com.lumina.bridge.content;

import com.lumina.bridge.Pos;
import com.lumina.bridge.data.Data;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.Function;

/** What armour does for who wears it. One for all pieces of a kind; what a piece remembers is its data. */
public interface Wear {
    enum Piece {
        HEAD, CHEST, LEGS, FEET
    }

    /** Numbers of a player that armour changes. A game that has no such thing leaves it out. */
    enum Stat {
        MAX_HEALTH, DAMAGE,
        /** blows a second */
        ATTACK_SPEED,
        /** a part of it more */
        SPEED, SWIMMING,
        /** more of what a jump begins with, which is 0.42 */
        JUMP,
        /** blocks */
        STEP, REACH,
        LUCK
    }

    enum Potion {
        NIGHT_VISION, WATER_BREATHING, REGENERATION, FIRE_RESISTANCE, ABSORPTION
    }

    enum Hurt {
        LAVA, FIRE,
        /** what nothing protects from, as falling out of the world */
        ALWAYS,
        OTHER
    }

    /** Each tick for each player, whatever they wear. On the server. */
    void tick(Wearer who);

    /** How much that changes; the same on the server and on the player's computer. */
    double amount(Stat stat, Function<Piece, @Nullable Data> worn);

    /** Falling does not hurt. */
    default boolean landsSoftly(Wearer who) {
        return false;
    }

    /** What is left of a blow; 0 for nothing of it. */
    default float hurt(Wearer who, Hurt by, float amount) {
        return amount;
    }

    /** What one who struck the wearer by hand gets back. */
    default float returned(Wearer who) {
        return 0;
    }

    /** Neither flying nor water slows digging. On both sides. */
    default boolean digsAnywhere(Function<Piece, @Nullable Data> worn) {
        return false;
    }

    /** Who flies goes through blocks. On both sides. */
    default boolean goesThrough(Function<Piece, @Nullable Data> worn) {
        return false;
    }

    /** Who flies and holds no key stops. On the player's computer. */
    default boolean stopsInAir(Function<Piece, @Nullable Data> worn) {
        return false;
    }

    /** The key that picks a block was pressed on one: whether to say so to the server. On the player's computer. */
    default boolean picks(Function<Piece, @Nullable Data> worn) {
        return false;
    }

    /** That, on the server. The place comes from a player's computer: it is near. */
    default void picked(Wearer who, Pos pos) {
    }

    default List<Text> hint(Data data) {
        return List.of();
    }
}
