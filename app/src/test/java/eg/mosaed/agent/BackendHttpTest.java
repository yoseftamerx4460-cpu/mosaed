package eg.mosaed.agent;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

/**
 * Proves the wire contract over real HTTP: what the phone sends to our backend, and that a
 * model answer turns into exactly one action. A tiny fake server runs on localhost, so no
 * key is needed and nothing is spent.
 */
public class BackendHttpTest {

    private ServerSocket server;
    private Thread thread;
    private volatile String lastBody = "";
    private volatile String lastToken = "";
    private volatile String reply = "{\"action\":{\"type\":\"tap_text\",\"text\":\"بحث\"},\"say\":\"بدور\"}";
    private volatile int status = 200;

    @Before public void start() throws Exception {
        server = new ServerSocket(0, 4, InetAddress.getByName("127.0.0.1"));
        thread = new Thread(new Runnable() {
            @Override public void run() {
                while (!server.isClosed()) {
                    Socket s = null;
                    try {
                        s = server.accept();
                        handle(s);
                    } catch (Exception e) {
                        return;
                    } finally {
                        try { if (s != null) s.close(); } catch (Exception ignored) { }
                    }
                }
            }
        });
        thread.setDaemon(true);
        thread.start();
    }

    private void handle(Socket s) throws Exception {
        InputStream in = s.getInputStream();
        ByteArrayOutputStream all = new ByteArrayOutputStream();
        byte[] buf = new byte[1024];
        int headerEnd = -1;
        while (headerEnd < 0) {
            int n = in.read(buf);
            if (n < 0) return;
            all.write(buf, 0, n);
            headerEnd = all.toString("ISO-8859-1").indexOf("\r\n\r\n");
        }
        byte[] sofar = all.toByteArray();
        String head = new String(sofar, 0, headerEnd, StandardCharsets.ISO_8859_1);
        int length = 0;
        String token = "";
        for (String line : head.split("\r\n")) {
            String lower = line.toLowerCase();
            if (lower.startsWith("content-length:")) length = Integer.parseInt(line.substring(15).trim());
            if (lower.startsWith("x-mosaed-token:")) token = line.substring(15).trim();
        }
        ByteArrayOutputStream body = new ByteArrayOutputStream();
        int bodyStart = headerEnd + 4;
        body.write(sofar, bodyStart, sofar.length - bodyStart);
        while (body.size() < length) {
            int n = in.read(buf);
            if (n < 0) break;
            body.write(buf, 0, n);
        }
        lastBody = body.toString("UTF-8");
        lastToken = token;

        byte[] out = reply.getBytes(StandardCharsets.UTF_8);
        OutputStream os = s.getOutputStream();
        String responseHead = "HTTP/1.1 " + status + " X\r\n"
                + "Content-Type: application/json; charset=utf-8\r\n"
                + "Content-Length: " + out.length + "\r\n"
                + "Connection: close\r\n\r\n";
        os.write(responseHead.getBytes(StandardCharsets.ISO_8859_1));
        os.write(out);
        os.flush();
    }

    @After public void stop() {
        try { if (server != null) server.close(); } catch (Exception ignored) { }
    }

    private String url() { return "http://127.0.0.1:" + server.getLocalPort() + "/act"; }

    @Test public void sendsTextOnlyRequestAndParsesTheAction() throws Exception {
        String body = Backend.ask(url(), "secret-token", "دوّر على فيديو", "#0 click=1 text=\"بحث\"\n");
        assertEquals("secret-token", lastToken);
        assertTrue(lastBody.contains("\"command\":\"دوّر على فيديو\""));
        assertTrue(lastBody.contains("\"text_only\":true"));
        assertTrue(lastBody.contains("click=1"));

        Action a = ActionParser.parse(body);
        assertEquals(Action.TAP_TEXT, a.type);
        assertEquals("بحث", a.text);
    }

    @Test public void serverErrorBecomesAnExceptionNotASilentSuccess() {
        status = 500;
        reply = "{\"error\":\"boom\"}";
        try {
            Backend.ask(url(), "", "افتح يوتيوب", "");
            fail("expected IOException");
        } catch (Exception e) {
            assertTrue(String.valueOf(e.getMessage()).contains("500"));
        }
    }

    @Test public void missingEndpointIsRefusedBeforeAnyNetworkUse() {
        try {
            Backend.ask("", "", "افتح يوتيوب", "");
            fail("expected IOException");
        } catch (Exception e) {
            assertTrue(String.valueOf(e.getMessage()).contains("خادم"));
        }
    }
}
