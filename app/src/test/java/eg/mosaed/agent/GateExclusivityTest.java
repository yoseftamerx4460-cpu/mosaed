package eg.mosaed.agent;

import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

import org.junit.Test;

/**
 * The rule that keeps the gate a gate: performAction may appear in exactly one file, and
 * startActivity only there or in the app's own screen navigation. If a future change adds a
 * second place that touches another app, this test fails the build.
 */
public class GateExclusivityTest {

    private static final File SRC = new File("src/main/java/eg/mosaed/agent");

    private static List<String> files() {
        List<String> out = new ArrayList<>();
        File[] fs = SRC.listFiles();
        if (fs == null) return out;
        for (File f : fs) {
            if (f.getName().endsWith(".java")) out.add(f.getName());
        }
        return out;
    }

    private static String read(String name) throws Exception {
        return new String(Files.readAllBytes(new File(SRC, name).toPath()), StandardCharsets.UTF_8);
    }

    @Test public void performActionLivesOnlyInTheGate() throws Exception {
        List<String> offenders = new ArrayList<>();
        for (String f : files()) {
            if (f.equals("Gate.java")) continue;
            if (read(f).contains("performAction(")) offenders.add(f);
        }
        assertTrue("performAction found outside Gate.java: " + offenders, offenders.isEmpty());
    }

    @Test public void onlyTheGateAndOurOwnScreensStartActivities() throws Exception {
        List<String> allowed = new ArrayList<>();
        allowed.add("Gate.java");        // opening another app for a task
        allowed.add("MainActivity.java"); // its own settings and log screens
        List<String> offenders = new ArrayList<>();
        for (String f : files()) {
            if (allowed.contains(f)) continue;
            if (read(f).contains("startActivity(")) offenders.add(f);
        }
        assertTrue("startActivity found outside the gate: " + offenders, offenders.isEmpty());
    }

    @Test public void theSourceTreeIsWhereWeThinkItIs() {
        assertTrue("source tree not found from the test working dir", SRC.isDirectory());
    }
}
