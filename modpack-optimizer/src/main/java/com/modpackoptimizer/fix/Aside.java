package com.modpackoptimizer.fix;

import com.modpackoptimizer.ModpackOptimizer;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** One quiet thread for work that the server used to wait for. Takes no second task while one is running. */
public final class Aside {
    private static final ThreadLocal<Boolean> HERE = ThreadLocal.withInitial(() -> false);
    private static final AtomicBoolean BUSY = new AtomicBoolean();
    private static final ExecutorService THREAD = Executors.newSingleThreadExecutor(task -> {
        Thread thread = new Thread(task, "Modpack Optimizer aside");
        thread.setDaemon(true);
        thread.setPriority(Thread.MIN_PRIORITY + 1);
        return thread;
    });

    public static boolean here() {
        return HERE.get();
    }

    public static boolean run(Runnable task) {
        if (!BUSY.compareAndSet(false, true)) {
            return false;
        }
        THREAD.execute(() -> {
            HERE.set(true);
            try {
                task.run();
            } catch (RuntimeException e) {
                ModpackOptimizer.LOG.error("Work on the side failed", e);
            } finally {
                HERE.set(false);
                BUSY.set(false);
            }
        });
        return true;
    }

    private Aside() {}
}
