package com.lumina.bridge.network;

/** Something being made for no player: planned in the background, then a job. Its products go into the network. */
public interface Craft {
    enum Stage {
        /** it is worked out how */
        PLANNING,
        /** a job is at it */
        RUNNING,
        DONE,
        /** no pattern, no material, no room, or the job was cancelled */
        FAILED
    }

    /**
     * How it stands; the job is started in here. To be asked again and again until it is over.
     *
     * @param wanted false: it is not needed any more, so nothing is started. What runs already goes on
     */
    Stage look(boolean wanted);

    /** It is over, and what is not started never will be. */
    void drop();
}
