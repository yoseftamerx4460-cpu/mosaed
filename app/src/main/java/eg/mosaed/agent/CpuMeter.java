package eg.mosaed.agent;

import java.io.BufferedReader;
import java.io.FileReader;

/** How much CPU this app actually used, measured on the phone from /proc/self/stat. */
final class CpuMeter {

    private CpuMeter() {}

    /** CPU milliseconds used by this process since it started, or -1 when unavailable. */
    static long selfCpuMs() {
        BufferedReader r = null;
        try {
            r = new BufferedReader(new FileReader("/proc/self/stat"));
            String line = r.readLine();
            if (line == null) return -1;
            int close = line.lastIndexOf(')');
            if (close < 0) return -1;
            String[] rest = line.substring(close + 2).trim().split("\\s+");
            if (rest.length < 13) return -1;
            long utime = Long.parseLong(rest[11]);
            long stime = Long.parseLong(rest[12]);
            long ticks = utime + stime;
            long hz = 100;
            return ticks * 1000L / hz;
        } catch (Exception e) {
            return -1;
        } finally {
            try { if (r != null) r.close(); } catch (Exception ignored) {}
        }
    }
}
