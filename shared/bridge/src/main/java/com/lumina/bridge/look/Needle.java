package com.lumina.bridge.look;

import com.lumina.bridge.Pos;
import org.jetbrains.annotations.Nullable;

/** The picture of an item that points somewhere: one for each of 16 ways round, times how far a ring round its middle has run. */
public final class Needle {
    public static final int WAYS = 16, RINGS = 4;
    /** In a hand and in a slot it is shown turned by so much. */
    private static final double SHOWN = 45;
    private static final int LIFE = 24;

    private Needle() {
    }

    /**
     * Its number, from 0.
     *
     * @param at  what it points at; null for nothing, then it turns round and round
     * @param x   where who holds it is
     * @param yaw where they look, as the game counts it: 0 is south, 90 west
     */
    public static int picture(@Nullable Pos at, double x, double z, double yaw) {
        double ticks = System.currentTimeMillis() / 50.0;
        if (at == null)
            return way(-ticks * 9) * RINGS;
        double dx = at.x() + 0.5 - x, dz = at.z() + 0.5 - z, far = Math.sqrt(dx * dx + dz * dz);
        double way = yaw - Math.toDegrees(Math.atan2(-dx, dz));
        // the nearer, the more often: from five times a second to once in five
        double period = Math.max(6, Math.min(100, 6 + far / 10)), life = Math.min(period, LIFE), run = ticks % period / life;
        return way(way) * RINGS + (run >= 1 ? 0 : 1 + (int) (run * (RINGS - 1)));
    }

    /** @param angle from straight ahead to the left, in degrees */
    private static int way(double angle) {
        return Math.floorMod((int) Math.round((angle - SHOWN) * WAYS / 360), WAYS);
    }
}
