package eg.mosaed.agent;

/** The task deadline, with the time he spends on a confirmation taken out of the count. */
public final class TaskClock {

    public static final long MAX_TASK_MS = 90_000L;

    private TaskClock() {}

    public static boolean expired(long startedAt, long now, long confirmMs) {
        return (now - startedAt - Math.max(0, confirmMs)) > MAX_TASK_MS;
    }

    public static long remaining(long startedAt, long now, long confirmMs) {
        long used = now - startedAt - Math.max(0, confirmMs);
        return Math.max(0, MAX_TASK_MS - used);
    }
}
