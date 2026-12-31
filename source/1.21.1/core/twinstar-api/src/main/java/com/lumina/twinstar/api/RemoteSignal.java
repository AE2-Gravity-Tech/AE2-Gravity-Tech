package com.lumina.twinstar.api;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/**
 * How a block gets a redstone signal with nothing next to it. The mod that can do that says how; without one, a
 * step that sends a signal does nothing.
 */
public final class RemoteSignal {
    public interface Sender {
        void send(ServerLevel level, BlockPos pos, int strength, int ticks);
    }

    private static Sender sender = (level, pos, strength, ticks) -> {
    };

    private RemoteSignal() {
    }

    /** Called once by the mod that sends them. */
    public static void setSender(Sender sender) {
        RemoteSignal.sender = sender;
    }

    public static void send(ServerLevel level, BlockPos pos, int strength, int ticks) {
        sender.send(level, pos, strength, ticks);
    }
}
