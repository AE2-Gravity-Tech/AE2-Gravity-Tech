package com.lumina.bridge.network;

import com.lumina.bridge.key.Key;

/** A job of the engine, as a crafting status screen shows it. The same object for as long as the job lasts. Server thread only. */
public interface NetworkJob {
    Key target();

    long amount();

    /** All that every step makes, counted in items and buckets; {@link #left}: what of it is not there yet. */
    long total();

    long left();

    long elapsedNanos();

    /** What it holds of the hub's capacity. */
    long held();

    boolean isFinished();

    boolean isSuspended();

    void setSuspended(boolean suspended);

    /** What it holds goes back into the network. */
    void cancel();

    interface Lines {
        /**
         * @param stored  the job has it
         * @param active  machines are at it
         * @param pending still to be made
         */
        void line(Key key, long stored, long active, long pending);
    }

    void status(Lines lines);
}
