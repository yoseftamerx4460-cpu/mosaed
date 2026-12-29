package eg.mosaed.agent;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The only network code in the app. It sends the command (and, for a step, the screen text)
 * to OUR backend, which is the only place that holds a model key. The phone holds no secret.
 */
final class Backend {

    private Backend() {}

    /** Planning: what is this task allowed to do, and does it need one fact first? */
    static String plan(Prefs prefs, String command) throws IOException {
        return plan(prefs.endpoint(), prefs.token(), command);
    }

    /** Same call without Android types, so the wire contract can be tested locally. */
    static String plan(String endpoint, String token, String command) throws IOException {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("command", command);
        return post(base(endpoint) + "/plan", token, body, 20000);
    }

    /** One step: here is the screen, give me one action bound to it. */
    static String act(Prefs prefs, String taskId, int seq, String screenHash, String command,
                      List<String> history, String screen) throws IOException {
        return act(prefs.endpoint(), prefs.token(), taskId, seq, screenHash, command, history, screen);
    }

    static String act(String endpoint, String token, String taskId, int seq, String screenHash,
                      String command, List<String> history, String screen) throws IOException {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("task_id", taskId);
        body.put("seq", seq);
        body.put("screen_hash", screenHash);
        body.put("command", command);
        body.put("history", new ArrayList<Object>(history));
        body.put("screen", screen);
        body.put("text_only", true);
        return post(base(endpoint) + "/act", token, body, 20000);
    }

    /** Accepts either the full endpoint (…/act) or the bare base. */
    static String base(String endpoint) {
        String e = endpoint == null ? "" : endpoint.trim();
        while (e.endsWith("/")) e = e.substring(0, e.length() - 1);
        if (e.endsWith("/act")) e = e.substring(0, e.length() - 4);
        if (e.endsWith("/plan")) e = e.substring(0, e.length() - 5);
        return e;
    }

    private static String post(String url, String token, Map<String, Object> body, int readMs) throws IOException {
        if (url == null || url.trim().isEmpty() || url.startsWith("/")) {
            throw new IOException("مفيش خادم متظبط في الإعدادات");
        }
        HttpURLConnection c = null;
        try {
            c = (HttpURLConnection) new URL(url).openConnection();
            c.setConnectTimeout(8000);
            c.setReadTimeout(readMs);
            c.setRequestMethod("POST");
            c.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            if (token != null && !token.trim().isEmpty()) c.setRequestProperty("X-Mosaed-Token", token.trim());
            c.setDoOutput(true);
            byte[] payload = MiniJson.write(body).getBytes("UTF-8");
            OutputStream out = c.getOutputStream();
            try {
                out.write(payload);
            } finally {
                out.close();
            }
            int code = c.getResponseCode();
            InputStream in = code >= 400 ? c.getErrorStream() : c.getInputStream();
            String text = readAll(in);
            if (code != 200) throw new IOException("HTTP " + code + ": " + text);
            return text;
        } finally {
            if (c != null) c.disconnect();
        }
    }

    private static String readAll(InputStream in) throws IOException {
        if (in == null) return "";
        ByteArrayOutputStream buf = new ByteArrayOutputStream();
        byte[] chunk = new byte[4096];
        int n;
        while ((n = in.read(chunk)) > 0) buf.write(chunk, 0, n);
        in.close();
        return buf.toString("UTF-8");
    }
}
