package com.lumina.bridge;

import com.lumina.bridge.content.Items;
import com.lumina.bridge.content.Structures;
import com.lumina.bridge.network.HostNode;
import com.lumina.bridge.network.NetworkHost;
import com.lumina.bridge.port.World;
import org.jetbrains.annotations.Nullable;

/** What the mod asks of the game it runs in. Each version fills it in; nothing above the bridge knows which one did. */
public interface Platform {
    /** The Minecraft version, for messages only: behaviour must not depend on it. */
    String minecraft();

    /** AE2's version, for messages only. */
    String ae2();

    void log(String message);

    /** Something that should not have happened; {@code error} may be null. */
    void warn(String message, @Nullable Throwable error);

    /** Where the player's settings are kept. */
    java.nio.file.Path configFolder();

    /** Puts a host at {@code pos}, in no network yet. */
    HostNode host(World world, Pos pos, NetworkHost host);

    Items items();

    /**
     * The mod's own kinds of recipes, as the newest version writes them: data/…/gvt_recipe/(kind)/….json. The same list each time until
     * something was loaded anew.
     */
    default java.util.List<com.lumina.bridge.data.Data> recipes(String kind) {
        return java.util.List.of();
    }

    /** The mod's own files of a kind just as they are written, for what {@link #recipes} has no room for. */
    default java.util.List<com.google.gson.JsonObject> files(String kind) {
        return java.util.List.of();
    }

    /** The recipes other mods or the game have of a kind, which is the "type" in their files; as those are written, with an "id". */
    default java.util.List<com.google.gson.JsonObject> others(String type) {
        return java.util.List.of();
    }

    /**
     * All ores there are. Only while a server runs; it takes a moment.
     *
     * @param extra   a tag whose things count as ores, too
     * @param more    others that do
     * @param without those left out
     */
    default java.util.List<com.lumina.bridge.content.Ore> ores(String extra, java.util.List<com.lumina.bridge.key.Key> more, java.util.function.Predicate<com.lumina.bridge.key.Key> without) {
        return java.util.List.of();
    }

    /**
     * Where the game leaves one of our natural things, the nearest first; whether it is still there is not known. Loads next to nothing. The heights are 0.
     *
     * @param chunks how far
     */
    default java.util.List<Pos> natural(String id, World world, Pos from, int chunks) {
        return java.util.List.of();
    }

    /** Only while a server runs. */
    default com.lumina.bridge.recipe.Workshop workshop() {
        throw new UnsupportedOperationException();
    }

    Structures structures();

    /** Where the world that is played is kept. Only while a server runs. */
    default java.nio.file.Path worldFolder() {
        throw new UnsupportedOperationException();
    }

    /** A file as the game writes its own; all at once or not at all. */
    default void write(java.nio.file.Path file, com.lumina.bridge.data.Data data) throws java.io.IOException {
        throw new UnsupportedOperationException();
    }

    default com.lumina.bridge.data.Data read(java.nio.file.Path file) throws java.io.IOException {
        throw new UnsupportedOperationException();
    }

    /** By its {@link World#name name}; null when there is none. */
    default @Nullable World world(String name) {
        return null;
    }
}
