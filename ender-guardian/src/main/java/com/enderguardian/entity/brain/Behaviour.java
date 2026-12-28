package com.enderguardian.entity.brain;

/** One thing she can be busy with. The first behaviour in the list that wants to run does. */
interface Behaviour {
    /** Also asked while running: false ends it. */
    boolean wantsToRun();

    default void start() {
    }

    void tick();

    default void stop() {
    }
}
