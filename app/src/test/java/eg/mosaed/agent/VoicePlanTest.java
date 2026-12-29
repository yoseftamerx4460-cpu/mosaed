package eg.mosaed.agent;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** Arabic voice on a Go phone: every combination has a way forward, and typing is always one of them. */
public class VoicePlanTest {

    @Test public void usesTheSystemDialogWhenItExists() {
        assertEquals(VoicePlan.Path.SYSTEM_DIALOG, VoicePlan.decide(true, true));
        assertEquals(VoicePlan.Path.SYSTEM_DIALOG, VoicePlan.decide(true, false));
    }

    @Test public void listensInAppWhenThereIsNoDialog() {
        assertEquals(VoicePlan.Path.IN_APP, VoicePlan.decide(false, true));
    }

    @Test public void degradesToTypingWhenThereIsNoRecogniserAtAll() {
        assertEquals(VoicePlan.Path.TYPE_ONLY, VoicePlan.decide(false, false));
    }

    @Test public void everyPathExplainsItselfInArabic() {
        for (VoicePlan.Path p : VoicePlan.Path.values()) {
            String why = VoicePlan.explanation(p);
            assertTrue(why.length() > 10);
        }
        assertTrue(VoicePlan.explanation(VoicePlan.Path.TYPE_ONLY).contains("اكتب"));
    }
}
