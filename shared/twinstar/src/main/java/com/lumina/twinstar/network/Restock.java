package com.lumina.twinstar.network;

import com.lumina.bridge.key.Key;
import com.lumina.bridge.network.Craft;
import org.jetbrains.annotations.Nullable;

/**
 * Has one thing made whenever there is too little of it: never twice at a time, and after a failed try it waits longer each time. Example: iron
 * without a pattern is tried again after 5 seconds, then 10, then every 20, not every tick.
 */
public final class Restock {
    /** ticks */
    private static final long FIRST_WAIT = 100, MOST_WAIT = 400;

    public enum State {
        /** nothing to do */
        IDLE,
        /** it is planned, or a job is at it */
        WORKING,
        /** the last try failed; another one comes */
        WAITING
    }

    private @Nullable Craft craft;
    private boolean planning;
    private int failures;
    private long until;

    /**
     * @param engine   of the network it is for
     * @param need     how much is missing now; 0 for enough
     * @param now      in ticks
     * @param mayStart false: there is enough going on, it has to wait for its turn
     */
    public void tick(NetworkEngine engine, Key what, long need, long now, boolean mayStart) {
        if (craft != null) {
            Craft.Stage stage = craft.look(need > 0);
            planning = stage == Craft.Stage.PLANNING;
            if (planning || stage == Craft.Stage.RUNNING)
                return;
            craft = null;
            if (stage == Craft.Stage.FAILED)
                until = now + Math.min(MOST_WAIT, FIRST_WAIT << Math.min(failures++, 6));
            else
                failures = 0;
        }
        if (need <= 0) {
            failures = 0;
            until = 0;
        } else if (mayStart && now >= until) {
            craft = engine.craft(what, need);
            planning = craft != null;
        }
    }

    public State state() {
        return craft != null ? State.WORKING : failures > 0 ? State.WAITING : State.IDLE;
    }

    /** It is being worked out how to make it, which takes time of a processor. */
    public boolean isPlanning() {
        return planning;
    }

    /** What is not started is not any more; a job that runs goes on: its products are welcome. */
    public void drop() {
        if (craft != null)
            craft.drop();
        craft = null;
        planning = false;
        failures = 0;
        until = 0;
    }
}
