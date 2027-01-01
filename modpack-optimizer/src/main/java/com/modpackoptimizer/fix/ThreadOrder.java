package com.modpackoptimizer.fix;

/**
 * On a computer with few cores the work in the background (planning streams, drawing maps, making new land) takes the
 * processor away from the game itself, which then stutters. Windows runs threads with a higher priority first.
 */
public final class ThreadOrder {
    private static final int EVERY_TICKS = 100;
    private static final int LAST = 2;
    private static final int LATER = 4;
    private static final int FIRST = 7;
    private static int ticks;

    public static synchronized void tick() {
        if (ticks++ % EVERY_TICKS == 0) {
            arrange();
        }
    }

    static void arrange() {
        ThreadGroup all = Thread.currentThread().getThreadGroup();
        while (all.getParent() != null) {
            all = all.getParent();
        }
        Thread[] threads = new Thread[all.activeCount() + 64];
        int count = all.enumerate(threads, true);
        for (int i = 0; i < count; i++) {
            Thread thread = threads[i];
            int wanted = wanted(thread.getName(), thread.getPriority());
            if (wanted != thread.getPriority()) {
                thread.setPriority(wanted);
            }
        }
    }

    /** Background work is only ever put further back, the picture only ever further forward. */
    public static int wanted(String name, int now) {
        // With four processors or fewer the game leaves the thread that moves the mobs among all the others. Below 7 Windows
        // would see no difference.
        if (name.equals("Render thread") || name.equals("Server thread")) {
            return Math.max(now, FIRST);
        }
        if (name.startsWith("streamsreflowing-") || name.regionMatches(true, 0, "HYW-", 0, 4)) {
            return Math.min(now, LAST);
        }
        // C2ME makes the land on threads of its own, as many as the processor has.
        if (name.startsWith("C2ME worker") || name.startsWith("Worker-Main") || name.startsWith("UTF-WorldGen")) {
            return Math.min(now, LATER);
        }
        return now;
    }

    private ThreadOrder() {}
}
