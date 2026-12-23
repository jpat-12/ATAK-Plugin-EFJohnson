package com.atakmap.android.efjlink.plugin;

import com.efjlink.core.link.Scheduler;

import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/** {@link Scheduler} on the link's single worker thread. */
final class ExecutorScheduler implements Scheduler {

    private final ScheduledExecutorService executor;

    ExecutorScheduler(ScheduledExecutorService executor) {
        this.executor = executor;
    }

    @Override
    public long now() {
        return System.currentTimeMillis();
    }

    @Override
    public void schedule(long delayMillis, Runnable task) {
        try {
            executor.schedule(task, Math.max(0, delayMillis), TimeUnit.MILLISECONDS);
        } catch (RejectedExecutionException ignored) {
            // The link is shutting down; work scheduled now has nowhere to run.
        }
    }
}
