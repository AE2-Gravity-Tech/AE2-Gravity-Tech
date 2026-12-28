package com.lumina.bridge.port;

import com.lumina.bridge.Pos;

/**
 * How a block gets a redstone signal with nothing next to it. The mod that can do that says how; without one, a
 * step that sends a signal does nothing.
 */
public final class RemoteSignal {
    public interface Sender {
        void send(World world, Pos pos, int strength, int ticks);
    }

    private static Sender sender = (world, pos, strength, ticks) -> {
    };

    private RemoteSignal() {
    }

    /** Called once by the mod that sends them. */
    public static void setSender(Sender sender) {
        RemoteSignal.sender = sender;
    }

    public static void send(World world, Pos pos, int strength, int ticks) {
        sender.send(world, pos, strength, ticks);
    }
}
