package com.lumina.bridge.legacy;

import java.util.IdentityHashMap;
import java.util.Map;

import org.jetbrains.annotations.Nullable;

import com.lumina.bridge.Pos;
import com.lumina.bridge.network.HostNode;
import com.lumina.bridge.network.NetworkHost;
import com.lumina.bridge.network.NetworkNode;
import com.lumina.bridge.port.World;

import net.minecraft.world.WorldServer;

/** The neutral {@link World} of each of Minecraft's. */
public final class Worlds {
    private static final Map<WorldServer, World> WORLDS = new IdentityHashMap<>();

    private Worlds() {
    }

    /** Null for none; the same one always gives the same. */
    public static synchronized @Nullable World of(@Nullable WorldServer world) {
        return world == null ? null : WORLDS.computeIfAbsent(world, LegacyWorld::new);
    }

    /** It is unloaded: ours holds a player that holds it. */
    static synchronized void forget(net.minecraft.world.World world) {
        WORLDS.remove(world);
    }

    /** Puts a host at {@code pos}, in no network yet. */
    public static HostNode host(World world, Pos pos, NetworkHost host) {
        Ae2Host node = new Ae2Host(((LegacyWorld) world).world, pos, new NetworkNode.Spec(false, true, false), host);
        node.join(-1);
        return node;
    }
}
