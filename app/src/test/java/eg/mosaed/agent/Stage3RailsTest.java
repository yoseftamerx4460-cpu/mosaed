package eg.mosaed.agent;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.Test;

/** The rails added in stage 3: passwords, one-time codes, the second tier, his own list. */
public class Stage3RailsTest {

    private static ScreenText.Node field(String text, boolean password) {
        return new ScreenText.Node(text, "", "android.widget.EditText", false, true, false, password);
    }

    @Test public void passwordFieldsNeverLeaveThePhone() {
        List<ScreenText.Node> nodes = new ArrayList<>();
        nodes.add(field("hunter2-secret", true));
        String out = ScreenText.format(nodes);
        assertFalse(out.contains("hunter2-secret"));
        assertTrue(out.contains("password=1"));
        assertTrue(ScreenText.containsPassword(nodes));
    }

    @Test public void oneTimeCodesAreReplaced() {
        assertEquals("كود التحقق ####",
                ScreenText.redactCodes("كود التحقق 483920", "كود التحقق"));
        assertEquals("OTP: ####", ScreenText.redactCodes("OTP: 7712", "OTP code"));
        assertEquals("رقم 1234 في الشاشة", ScreenText.redactCodes("رقم 1234 في الشاشة", "شاشة عادية"));
    }

    @Test public void normalScreensAreNotTouched() {
        List<ScreenText.Node> nodes = new ArrayList<>();
        nodes.add(field("بحث", false));
        String out = ScreenText.format(nodes);
        assertTrue(out.contains("text=\"بحث\""));
        assertFalse(ScreenText.containsPassword(nodes));
    }

    @Test public void appStoresAndSettingsNeedATapEveryStep() {
        assertTrue(SafetyPolicy.isSensitivePackage("com.android.vending"));
        assertTrue(SafetyPolicy.isSensitivePackage("com.android.settings"));
        assertTrue(SafetyPolicy.isSensitivePackage("com.android.packageinstaller"));
        assertFalse(SafetyPolicy.isSensitivePackage("com.google.android.youtube"));
        // and they are not hard-blocked, so he can still use them deliberately
        assertFalse(SafetyPolicy.isBlockedPackage("com.android.vending"));
    }

    @Test public void hisOwnBlocklistIsHonoured() {
        assertTrue(SafetyPolicy.isBlockedPackage("com.example.trading", "com.example.trading"));
        assertTrue(SafetyPolicy.isBlockedPackage("com.example.trading.app", "com.example.trading"));
        assertTrue(SafetyPolicy.isBlockedPackage("com.foo", "com.bar, com.foo"));
        assertFalse(SafetyPolicy.isBlockedPackage("com.google.android.youtube", "com.foo"));
        assertFalse(SafetyPolicy.isBlockedPackage("com.google.android.youtube", ""));
    }

    @Test public void youtubeIsStillFineAfterAllThat() {
        Action a = LocalRules.decide("افتح يوتيوب");
        assertFalse(SafetyPolicy.isBlockedPackage("com.google.android.youtube", ""));
        assertFalse(SafetyPolicy.isSensitivePackage("com.google.android.youtube"));
        assertEquals(null, SafetyPolicy.confirmationNeeded(a, "افتح يوتيوب", ""));
    }
}
