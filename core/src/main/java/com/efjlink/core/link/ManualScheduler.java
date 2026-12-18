package com.efjlink.core.link;

import java.util.PriorityQueue;

/** A {@link Scheduler} whose clock moves only when told to. For tests and the desktop demo. */
public final class ManualScheduler implements Scheduler {

    private static final class Task implements Comparable<Task> {
        final long due;
        final long order;
        final Runnable run;

        Task(long due, long order, Runnable run) {
            this.due = due;
            this.order = order;
            this.run = run;
        }

        @Override
        public int compareTo(Task o) {
            if (due != o.due) {
                return Long.compare(due, o.due);
            }
            return Long.compare(order, o.order);
        }
    }

    private final PriorityQueue<Task> tasks = new PriorityQueue<>();
    private long now;
    private long order;

    public ManualScheduler(long startMillis) {
        now = startMillis;
    }

    @Override
    public long now() {
        return now;
    }

    @Override
    public void schedule(long delayMillis, Runnable task) {
        tasks.add(new Task(now + Math.max(0, delayMillis), order++, task));
    }

    /** Moves the clock forward, running every task that falls due on the way, in order. */
    public void advance(long millis) {
        final long target = now + millis;
        while (!tasks.isEmpty() && tasks.peek().due <= target) {
            final Task t = tasks.poll();
            now = Math.max(now, t.due);
            t.run.run();
        }
        now = target;
    }

    public int pending() {
        return tasks.size();
    }
}
