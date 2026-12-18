package com.efjlink.core.link;

/**
 * Time and delayed work. The plugin uses a real executor; tests use
 * {@link ManualScheduler} so a minute of radio traffic runs in milliseconds.
 */
public interface Scheduler {

    long now();

    void schedule(long delayMillis, Runnable task);
}
