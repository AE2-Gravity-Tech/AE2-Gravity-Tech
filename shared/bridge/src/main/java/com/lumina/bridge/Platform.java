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

    Structures structures();
}
