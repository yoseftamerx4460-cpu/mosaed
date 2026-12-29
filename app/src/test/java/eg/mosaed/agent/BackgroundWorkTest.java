package eg.mosaed.agent;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

import org.junit.Test;

/**
 * The battery promise, checked as a test rather than a sentence: nothing in this app is
 * periodic, nothing runs in the background, and the only timer is the confirmation window.
 */
public class BackgroundWorkTest {

    private static final File SRC = new File("src/main/java/eg/mosaed/agent");

    private static List<File> files() {
        List<File> out = new ArrayList<>();
        File[] fs = SRC.listFiles();
        if (fs == null) return out;
        for (File f : fs) if (f.getName().endsWith(".java")) out.add(f);
        return out;
    }

    private static String read(File f) throws Exception {
        return new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
    }

    @Test public void nothingSchedulesOrPolls() throws Exception {
        String[] banned = {"AlarmManager", "JobScheduler", "WorkManager", "JobIntentService",
                "SyncAdapter", "registerReceiver", "new Timer(", "setRepeating", "setInexactRepeating"};
        List<String> offenders = new ArrayList<>();
        for (File f : files()) {
            String body = read(f);
            for (String b : banned) {
                if (body.contains(b)) offenders.add(f.getName() + ":" + b);
            }
        }
        assertTrue("periodic or background work found: " + offenders, offenders.isEmpty());
    }

    @Test public void theOnlyTimerIsTheConfirmationWindow() throws Exception {
        List<String> offenders = new ArrayList<>();
        for (File f : files()) {
            if (read(f).contains("postDelayed") && !f.getName().equals("OverlayConfirm.java")) {
                offenders.add(f.getName());
            }
        }
        assertTrue("a timer outside the confirmation window: " + offenders, offenders.isEmpty());
    }

    @Test public void theServiceDoesNotRestartItself() throws Exception {
        String service = read(new File(SRC, "AgentService.java"));
        assertTrue(service.contains("START_NOT_STICKY"));
        assertFalse(service.contains("START_STICKY"));
    }

    @Test public void eventsAreOffUnlessATaskIsRunning() throws Exception {
        String service = read(new File(SRC, "AgentService.java"));
        assertTrue(service.contains("setEventSubscription(false)"));
        assertTrue(service.contains("setEventSubscription(true)"));
        assertTrue(service.contains("info.eventTypes = on"));
    }
}
