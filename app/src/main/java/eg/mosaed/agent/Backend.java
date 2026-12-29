package eg.mosaed.agent;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The only network call in the app. It sends the command and the visible text to OUR
 * backend, which is the only place that holds the model key. The phone holds no secret.
 */
final class Backend {

    private Backend() {}

    static String ask(Prefs prefs, String command, String screen) throws IOException {
        return ask(prefs.endpoint(), prefs.token(), command, screen);
    }

    /** Same call without Android types, so it can be tested against a local fake server. */
    static String ask(String endpoint, String token, String command, String screen) throws IOException {
        if (endpoint == null || endpoint.trim().isEmpty()) throw new IOException("مفيش خادم متظبط في الإعدادات");
        endpoint = endpoint.trim();

        HttpURLConnection c = null;
        try {
            c = (HttpURLConnection) new URL(endpoint).openConnection();
            c.setConnectTimeout(8000);
            c.setReadTimeout(20000);
            c.setRequestMethod("POST");
            c.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            if (token != null && !token.trim().isEmpty()) c.setRequestProperty("X-Mosaed-Token", token.trim());
            c.setDoOutput(true);

            Map<String, Object> body = new LinkedHashMap<>();
            body.put("command", command);
            body.put("screen", screen);
            body.put("text_only", true);
            body.put("locale", "ar-EG");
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
