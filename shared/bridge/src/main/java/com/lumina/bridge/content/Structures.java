package com.lumina.bridge.content;

import com.lumina.bridge.Face;
import com.lumina.bridge.Pos;
import com.lumina.bridge.data.Data;
import com.lumina.bridge.port.World;
import com.lumina.bridge.look.Looks;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.function.BiFunction;

/** What structures of many blocks need of the game. Server thread only. */
public interface Structures {
    enum Half {
        WHOLE, LOWER, UPPER
    }

    /**
     * A block as far as a structure cares.
     *
     * @param id    its name; for our own and AE2's that of the newest version, whatever this one calls it
     * @param front where the front of one of ours looks, a crystal points or stairs lead up; null for the others
     * @param half  which half a slab or the foot of stairs fills; a double one is WHOLE, and so is any other block
     */
    record Block(String id, @Nullable Face front, Half half) {
        public static final Block AIR = new Block("minecraft:air", null, Half.WHOLE);
    }

    /** Null while its chunk is not loaded; never loads one. */
    @Nullable Block at(World world, Pos pos);

    boolean isLoaded(World world, int chunkX, int chunkZ);

    /** Loads it, and makes it if it is new. */
    void load(World world, int chunkX, int chunkZ);

    /** Puts it there, and loads the chunk for it; false when this version has no such block or there is no such height. */
    boolean place(World world, Pos pos, Block block);

    /** A whole block that is no liquid. */
    boolean isSolid(World world, Pos pos);

    /** Takes it away without a trace: nothing falls out, and the blocks beside it are not told. Its name; null where there was none. */
    @Nullable String erase(World world, Pos pos);

    /** Air, or still water that something may stand in. */
    boolean isOpen(World world, Pos pos);

    /** What this version builds with where the newest has {@code id}: the same, or the nearest there is. Always a name {@link #at} gives. */
    String named(String id);

    /** Its item; null when it has none. */
    com.lumina.bridge.key.@Nullable Key item(String id);

    int lowest(World world);

    /** The first height above the world. */
    int highest(World world);

    /**
     * One watcher for each world, from when it loads until it is gone. Asked for while the game starts.
     *
     * @param name of what it saves with the world
     * @param each makes it; the second is called when it has something new to save
     */
    void watch(String name, BiFunction<World, Runnable, Watcher> each);

    /** Tells all players in a world how a structure looks from now on; null: as its blocks are. */
    void show(World world, Pos structure, @Nullable Data shown);

    /** Tells all players in a world something once, for their {@link com.lumina.bridge.effect.Scene}s. */
    void tell(World world, Pos at, Data what);

    /** What becomes of {@link #show} on a player's computer. Once, while the game starts. */
    void looks(Looks looks);

    interface Watcher {
        /** All that a player who comes into the world is told, as {@link #show} did. */
        default Map<Pos, Data> shown() {
            return Map.of();
        }

        /** What {@link #save} wrote; only when there is something. First of all. */
        void load(Data saved);

        void save(Data out);

        /** Whoever changed it. At once. */
        void changed(Pos pos, Block now);

        /** A chunk came in; before the next {@link #tick}. */
        void loaded(int chunkX, int chunkZ);

        void tick();

        /** The world is gone. */
        void closed();
    }
}
