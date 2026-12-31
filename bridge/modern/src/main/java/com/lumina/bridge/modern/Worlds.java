package com.lumina.bridge.modern;

import com.lumina.bridge.Pos;
import com.lumina.bridge.network.HostNode;
import com.lumina.bridge.network.NetworkHost;
import com.lumina.bridge.network.NetworkNode;
import com.lumina.bridge.port.World;
import net.minecraft.server.level.ServerLevel;
import org.jetbrains.annotations.Nullable;

import java.util.IdentityHashMap;
import java.util.Map;

/** The neutral {@link World} of each level. */
public final class Worlds {
    private static final Map<ServerLevel, World> WORLDS = new IdentityHashMap<>();

    private Worlds() {
    }

    /** Null when there is none of that name. */
    static @Nullable World named(String name) {
        var server = ModernItems.server();
        //? if >=26.1 {
        /*var id = net.minecraft.resources.Identifier.tryParse(name);
        *///?} else {
        var id = net.minecraft.resources.ResourceLocation.tryParse(name);
        //?}
        return server == null || id == null ? null : of(server.getLevel(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION, id)));
    }

    /** Null for none; the same level always gives the same world. */
    public static synchronized @Nullable World of(@Nullable ServerLevel level) {
        return level == null ? null : WORLDS.computeIfAbsent(level, ModernWorld::new);
    }

    /** The level is unloaded: its world holds a player and caches that hold the level. */
    static synchronized void forget(ServerLevel level) {
        WORLDS.remove(level);
    }

    /** Puts a host at {@code pos}, in no network yet. */
    public static HostNode host(World world, Pos pos, NetworkHost host) {
        Ae2Host node = new Ae2Host(((ModernWorld) world).level(), pos, new NetworkNode.Spec(false, true, false), host);
        node.join();
        return node;
    }
}
