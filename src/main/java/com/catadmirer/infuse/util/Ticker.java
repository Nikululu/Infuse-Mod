package com.catadmirer.infuse.util;

import java.util.ArrayList;
import java.util.List;

/**
 * Minimal replacement for the Bukkit scheduler the original plugin relied on. Tasks are plain
 * server-tick callbacks, which keeps every timer on the world thread.
 */
public final class Ticker {
    /** Return {@code false} to stop the task. */
    public interface Task {
        boolean tick();
    }

    private record Scheduled(Task task, long period, int remaining, long nextIn) {
    }

    private static final List<Scheduled> TASKS = new ArrayList<>();

    private Ticker() {
    }

    /** Runs {@code task} every tick until it returns {@code false}. */
    public static void eachTick(Task task) {
        TASKS.add(new Scheduled(task, 1, -1, 0));
    }

    /** Runs {@code task} after {@code delayTicks}, once. */
    public static void after(long delayTicks, Task task) {
        TASKS.add(new Scheduled(task, 0, 1, Math.max(0, delayTicks)));
    }

    /** Runs {@code task} every {@code periodTicks} until it returns {@code false}. */
    public static void every(long periodTicks, Task task) {
        TASKS.add(new Scheduled(task, Math.max(1, periodTicks), -1, Math.max(0, periodTicks)));
    }

    /** Runs {@code task} every {@code periodTicks} for {@code times} iterations. */
    public static void repeat(long periodTicks, int times, Task task) {
        TASKS.add(new Scheduled(task, Math.max(1, periodTicks), times, Math.max(0, periodTicks)));
    }

    public static void tick() {
        if (TASKS.isEmpty()) return;

        List<Scheduled> expired = new ArrayList<>();

        for (int i = 0; i < TASKS.size(); i++) {
            Scheduled scheduled = TASKS.get(i);
            long next = scheduled.nextIn() - 1;

            if (next > 0) {
                TASKS.set(i, new Scheduled(scheduled.task(), scheduled.period(), scheduled.remaining(), next));
                continue;
            }

            boolean keep;
            try {
                keep = scheduled.task().tick();
            } catch (RuntimeException e) {
                com.catadmirer.infuse.Infuse.LOGGER.error("Scheduled task failed", e);
                keep = false;
            }

            int remaining = scheduled.remaining() < 0 ? -1 : scheduled.remaining() - 1;

            if (!keep || remaining == 0) {
                expired.add(scheduled);
                continue;
            }

            TASKS.set(i, new Scheduled(scheduled.task(), scheduled.period(), remaining, scheduled.period()));
        }

        TASKS.removeAll(expired);
    }

    public static void clear() {
        TASKS.clear();
    }
}
