package eg.mosaed.agent;

import static org.junit.Assert.assertEquals;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

import org.junit.Test;

/** The single verdict function: ALLOW, CONFIRM or BLOCK. */
public class PolicyTest {

    private static final String OWN = "eg.mosaed.agent";
    private static final String YT = "com.google.android.youtube";
    private static final String BANK = "com.banquemisr.mobilebanking";

    private static Scope openYoutube() {
        Set<String> p = new LinkedHashSet<>();
        p.add(YT);
        return Scope.fromCommand("افتح يوتيوب", p);
    }

    private static Policy.V v(Action a, String pkg, String label, Scope s) {
        return Policy.verdict(a, pkg, label, s, "", OWN, false);
    }

    @Test public void neverReadsItsOwnScreen() {
        assertEquals(Policy.V.BLOCK, v(Action.tapNode(0, "حفظ"), OWN, "حفظ", openYoutube()));
        assertEquals(Policy.V.BLOCK, v(Action.back(), OWN, "", openYoutube()));
    }

    @Test public void openingAnAppStillWorksWhileOurOwnScreenIsInFront() {
        // He types the command in our app, so our app is what is on screen. Opening another
        // app reads nothing of ours, so it is allowed; everything else about our screen is not.
        assertEquals(Policy.V.ALLOW, v(Action.openApp(YT), OWN, "", openYoutube()));
        assertEquals(Policy.V.BLOCK, v(Action.tapNode(1, "بحث"), OWN, "بحث", openYoutube()));
    }

    @Test public void bankingIsBlockedNoMatterTheCommand() {
        assertEquals(Policy.V.BLOCK, v(Action.tapNode(3, "تحويل"), BANK, "تحويل", openYoutube()));
        assertEquals(Policy.V.BLOCK, v(Action.openApp(BANK), YT, "", openYoutube()));
    }

    @Test public void typingIntoAPasswordFieldIsBlocked() {
        Scope s = Scope.fromCommand("اكتب مرحبا", Collections.<String>emptySet());
        assertEquals(Policy.V.BLOCK, Policy.verdict(Action.typeText("مرحبا"), YT, "", s, "", OWN, true));
    }

    @Test public void openingAnAppHeDidNotNameNeedsATap() {
        Scope s = Scope.fromCommand("دوّر على فيديو", Collections.<String>emptySet());
        assertEquals(Policy.V.CONFIRM, v(Action.openApp(YT), YT, "", s));
        assertEquals(Policy.V.ALLOW, v(Action.openApp(YT), YT, "", openYoutube()));
    }

    @Test public void typingSomethingHeDidNotSayNeedsATap() {
        Scope s = Scope.fromCommand("اكتب مرحبا", Collections.<String>emptySet());
        assertEquals(Policy.V.ALLOW, v(Action.typeText("مرحبا"), YT, "", s));
        assertEquals(Policy.V.CONFIRM, v(Action.typeText("رقم بطاقتي"), YT, "", s));
        Scope open = Scope.fromCommand("افتح يوتيوب", Collections.<String>emptySet());
        assertEquals(Policy.V.CONFIRM, v(Action.typeText("أي حاجة"), YT, "", open));
    }

    @Test public void moneySendingAndConfirmButtonsNeedATap() {
        Scope s = Scope.fromCommand("ابعت رسالة لماما", Collections.<String>emptySet());
        assertEquals(Policy.V.CONFIRM, v(Action.tapNode(1, "إرسال"), YT, "إرسال", s));

        Scope plain = Scope.fromCommand("دوّر على فيديو", Collections.<String>emptySet());
        assertEquals(Policy.V.CONFIRM, v(Action.tapNode(2, "تأكيد"), YT, "تأكيد", plain));
        assertEquals(Policy.V.CONFIRM, v(Action.tapNode(2, "Install"), YT, "Install", plain));
        assertEquals(Policy.V.CONFIRM, v(Action.tapNode(2, "موافق"), YT, "موافق", plain));
    }

    @Test public void anUnlabelledButtonNeedsATap() {
        Scope s = Scope.fromCommand("دوّر على فيديو", Collections.<String>emptySet());
        assertEquals(Policy.V.CONFIRM, v(Action.tapNode(9, ""), YT, "", s));
    }

    @Test public void settingsAndStoresNeedATapOnEveryStep() {
        Scope s = Scope.fromCommand("دوّر على فيديو", Collections.<String>emptySet());
        assertEquals(Policy.V.CONFIRM, v(Action.scroll(), "com.android.settings", "", s));
        assertEquals(Policy.V.ALLOW, v(Action.scroll(), YT, "", s));
    }

    @Test public void ordinaryTapsInAnOrdinaryAppAreAllowed() {
        Scope s = Scope.fromCommand("دوّر على فيديو", Collections.<String>emptySet());
        assertEquals(Policy.V.ALLOW, v(Action.tapNode(4, "بحث"), YT, "بحث", s));
        assertEquals(Policy.V.ALLOW, v(Action.scroll(), YT, "", s));
        assertEquals(Policy.V.ALLOW, v(Action.back(), YT, "", s));
    }

    @Test public void nothingReadableMeansNothingHappens() {
        assertEquals(Policy.V.BLOCK, v(Action.scroll(), "", "", openYoutube()));
        assertEquals(Policy.V.BLOCK, v(null, YT, "", openYoutube()));
    }
}
