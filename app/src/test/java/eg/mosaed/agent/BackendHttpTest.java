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
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

/**
 * The wire contract over real HTTP, against a local fake server: what the phone sends to
 * /plan and /act, and that a failure is loud instead of silent.
 */
public class BackendHttpTest {

    private ServerSocket server;
    private Thread thread;
    private volatile String lastPath = "";
    private volatile String lastBody = "";
    private volatile String lastToken = "";
    private volatile String reply = "{\"seq\":1,\"screen_hash\":\"h\",\"action\":{\"type\":\"done\",\"message\":\"تمام\"}}";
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
        String[] headLines = head.split("\r\n");
        String requestLine = headLines.length > 0 ? headLines[0] : "";
        String[] parts = requestLine.split(" ");
        lastPath = parts.length > 1 ? parts[1] : "";

        int length = 0;
        String token = "";
        for (String line : headLines) {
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

    private String endpoint() { return "http://127.0.0.1:" + server.getLocalPort() + "/act"; }

    @Test public void baseStripsTheStepPath() {
        assertEquals("https://x.workers.dev", Backend.base("https://x.workers.dev/act"));
        assertEquals("https://x.workers.dev", Backend.base("https://x.workers.dev/"));
        assertEquals("https://x.workers.dev", Backend.base("https://x.workers.dev"));
    }

    @Test public void planGoesToThePlanRouteWithOnlyTheCommand() throws Exception {
        reply = "{\"scope\":{\"packages\":[],\"actions\":[],\"typed_text\":\"\"},\"digest\":\"\"}";
        String body = Backend.plan(endpoint(), "tok", "دوّر على فيديو");
        assertEquals("/plan", lastPath);
        assertEquals("tok", lastToken);
        assertTrue(lastBody.contains("\"command\":\"دوّر على فيديو\""));
        assertTrue(!lastBody.contains("screen"));
        assertTrue(body.contains("scope"));
    }

    @Test public void actSendsTheBindingAndTheHistory() throws Exception {
        List<String> history = new ArrayList<>(Arrays.asList("tap_text بحث -> ok"));
        String body = Backend.act(endpoint(), "tok", "task-1", 3, "abc123", "افتح يوتيوب", history, "0 B \"بحث\"\n");
        assertEquals("/act", lastPath);
        assertTrue(lastBody.contains("\"task_id\":\"task-1\""));
        assertTrue(lastBody.contains("\"seq\":3"));
        assertTrue(lastBody.contains("\"screen_hash\":\"abc123\""));
        assertTrue(lastBody.contains("tap_text"));
        assertTrue(lastBody.contains("\"text_only\":true"));

        ActionParser.Reply r = ActionParser.parseReply(body);
        assertEquals(1, r.seq);
        assertEquals("h", r.screenHash);
        assertEquals(Action.DONE, r.action.type);
    }

    @Test public void serverErrorIsLoud() {
        status = 500;
        reply = "{\"error\":\"boom\"}";
        try {
            Backend.act(endpoint(), "", "t", 1, "h", "c", new ArrayList<String>(), "");
            fail("expected IOException");
        } catch (Exception e) {
            assertTrue(String.valueOf(e.getMessage()).contains("500"));
        }
    }

    @Test public void noEndpointMeansNoNetworkCall() {
        try {
            Backend.plan("", "", "افتح يوتيوب");
            fail("expected IOException");
        } catch (Exception e) {
            assertTrue(String.valueOf(e.getMessage()).contains("خادم"));
        }
    }
}
