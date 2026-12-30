package com.modpackoptimizer.fix;

import com.modpackoptimizer.ModpackOptimizer;
import net.minecraft.server.MinecraftServer;
import net.minecraftforge.server.ServerLifecycleHooks;

/**
 * Stands in for the global lock of Tan's Huge Trees. The original takes the lock on one thread and frees it 20 server
 * ticks later; when the server itself waits for a chunk that waits for the lock, those ticks never come.
 */
public final class TreesLock {
    /** Time without a single server tick after which the unlock, which needs 20 of them, can no longer be expected. */
    private static final long NO_TICKS_NANOS = 2_000_000_000L;
    private static final long GIVE_UP_NANOS = 20_000_000_000L;
    private static final Object MONITOR = new Object();
    private static boolean locked;
    private static Thread owner;
    private static long since;
    private static int lastTick;
    private static long lastTickAt;

    public static void await() {
        synchronized (MONITOR) {
            waitUntilFree();
        }
    }

    public static void lock() {
        synchronized (MONITOR) {
            // Waiting again here closes the gap between the mod's separate "test" and "lock" calls.
            waitUntilFree();
            locked = true;
            owner = Thread.currentThread();
            since = System.nanoTime();
            lastTick = -1;
        }
    }

    public static void unlock() {
        synchronized (MONITOR) {
            locked = false;
            owner = null;
            MONITOR.notifyAll();
        }
    }

    private static void waitUntilFree() {
        while (locked) {
            // The same thread cannot be inside twice: an error skipped its unlock.
            if (owner == Thread.currentThread() || unlockOverdue() && !atWork(owner)) {
                ModpackOptimizer.LOG.warn("Tan's Huge Trees left its lock closed; opened it so that the world can go on loading");
                unlock();
                return;
            }
            try {
                MONITOR.wait(250L);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            }
        }
    }

    private static boolean unlockOverdue() {
        long now = System.nanoTime();
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        int tick = server == null ? 0 : server.getTickCount();
        if (tick != lastTick) {
            lastTick = tick;
            lastTickAt = now;
        }
        return now - lastTickAt > NO_TICKS_NANOS || now - since > GIVE_UP_NANOS;
    }

    private static boolean atWork(Thread thread) {
        for (StackTraceElement frame : thread.getStackTrace()) {
            if (frame.getClassName().startsWith("tannyjung.")) {
                return true;
            }
        }
        return false;
    }

    private TreesLock() {}
}
