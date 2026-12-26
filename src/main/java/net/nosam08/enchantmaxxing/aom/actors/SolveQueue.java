package net.nosam08.enchantmaxxing.aom.actors;

import java.util.concurrent.CancellationException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.FutureTask;

/** Runs solves one at a time on a background daemon thread, each under a key it can be cancelled by. */
public final class SolveQueue {

    private final ConcurrentHashMap<String, Solve> pending = new ConcurrentHashMap<>();
    private final ExecutorService worker = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "ftt-aom-solver");
        t.setDaemon(true);
        return t;
    });

    /** Whether a solve under this key is queued or running. */
    boolean contains(String key) {
        return pending.containsKey(key);
    }

    /** Queues a solve, unless one is already pending under this key. */
    void submit(String key, Runnable work) {
        var solve = new Solve(key, work);
        if (pending.putIfAbsent(key, solve) == null) worker.execute(solve);
    }

    /** Drops the solve under this key, interrupting it if it's already running. */
    void cancel(String key) {
        var solve = pending.remove(key);
        if (solve != null) solve.cancel(true);
    }

    /** Called regularly by the solvers, so a cancelled solve frees the thread for the next one. */
    public static void check() {
        if (Thread.currentThread().isInterrupted()) throw new CancellationException();
    }

    private final class Solve extends FutureTask<Void> {
        private final String key;

        Solve(String key, Runnable work) {
            super(work, null);
            this.key = key;
        }

        @Override
        protected void done() {
            pending.remove(key, this); // only itself: the key may have been queued again since
        }

        @Override
        protected void setException(Throwable t) {
            super.setException(t);
            // FutureTask would swallow a real failure, such as running out of memory.
            if (!isCancelled()) {
                var thread = Thread.currentThread();
                thread.getUncaughtExceptionHandler().uncaughtException(thread, t);
            }
        }
    }
}
