package eg.mosaed.agent;

import android.content.Context;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/** Every step, on the phone, readable by him. Nothing leaves the phone. */
final class ActionLog {

    private static final String FILE = "actions.log";
    private static final long MAX_BYTES = 256 * 1024;

    private ActionLog() {}

    static synchronized void append(Context c, String source, String type, String target,
                                    String result, long cpuMs) {
        try {
            File f = new File(c.getApplicationContext().getFilesDir(), FILE);
            if (f.length() > MAX_BYTES) {
                File old = new File(f.getParentFile(), FILE + ".1");
                if (old.exists()) old.delete();
                f.renameTo(old);
            }
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("ts", new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(new Date()));
            row.put("source", source);
            row.put("type", type);
            row.put("target", target);
            row.put("result", result);
            row.put("cpu_ms", cpuMs);
            FileOutputStream out = new FileOutputStream(f, true);
            try {
                out.write((MiniJson.write(row) + "\n").getBytes("UTF-8"));
            } finally {
                out.close();
            }
        } catch (Exception ignored) {
            // A log write must never break a task.
        }
    }

    static synchronized String readAll(Context c) {
        StringBuilder b = new StringBuilder();
        try {
            File f = new File(c.getApplicationContext().getFilesDir(), FILE);
            if (!f.exists()) return "مفيش سجل لسه.";
            BufferedReader r = new BufferedReader(new InputStreamReader(new java.io.FileInputStream(f), "UTF-8"));
            try {
                String line;
                while ((line = r.readLine()) != null) b.append(line).append('\n');
            } finally {
                r.close();
            }
        } catch (Exception e) {
            return "مش قادر أقرا السجل: " + e;
        }
        return b.toString();
    }

    static synchronized void clear(Context c) {
        File f = new File(c.getApplicationContext().getFilesDir(), FILE);
        if (f.exists()) f.delete();
    }
}
