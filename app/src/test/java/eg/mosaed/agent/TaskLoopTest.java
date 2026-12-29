package eg.mosaed.agent;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

import org.junit.Test;

/**
 * The decision pipeline without Android: what the loop decides for a command, and whether
 * it would stop and ask him first. This is the same order AgentService.runTask uses.
 */
public class TaskLoopTest {

    /** Mirrors AgentService: local rules first, then the safety gate. */
    private static Action decide(String command, String modelAnswer) {
        Action local = LocalRules.decide(command);
        if (local != null) return local;
        return ActionParser.parse(modelAnswer);
    }

    @Test public void openYouTubeNeedsNoModelAndNoApproval() {
        Action a = decide("افتح يوتيوب", "");
        assertEquals(Action.OPEN_APP, a.type);
        assertEquals("يوتيوب", a.app);
        assertNull(SafetyPolicy.confirmationNeeded(a, "افتح يوتيوب", ""));
    }

    @Test public void sendMessageStopsForApprovalEvenWhenStepOneIsHarmless() {
        Action a = decide("ابعت رسالة لماما", "{\"action\":{\"type\":\"open_app\",\"app\":\"واتساب\"}}");
        assertEquals(Action.OPEN_APP, a.type);
        assertNotNull(SafetyPolicy.confirmationNeeded(a, "ابعت رسالة لماما", ""));
    }

    @Test public void payingInsideABlockedAppIsRefusedOutright() {
        Action a = decide("ادفع الفاتورة", "{\"action\":{\"type\":\"tap_text\",\"text\":\"ادفع\"}}");
        assertNotNull(SafetyPolicy.confirmationNeeded(a, "ادفع الفاتورة", ""));
        assertEquals(true, SafetyPolicy.isBlockedPackage("com.fawry.fawrypay"));
    }

    @Test public void scrollingIsSafe() {
        Action a = decide("انزل", "");
        assertEquals(Action.SCROLL, a.type);
        assertNull(SafetyPolicy.confirmationNeeded(a, "انزل", ""));
    }
}
