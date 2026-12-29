package eg.mosaed.agent;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

public class LocalRulesTest {

    @Test public void openApp() {
        Action a = LocalRules.decide("افتح يوتيوب");
        assertEquals(Action.OPEN_APP, a.type);
        assertEquals("يوتيوب", a.app);
    }

    @Test public void openAppWithTheWordApp() {
        assertEquals("يوتيوب", LocalRules.decide("افتح تطبيق يوتيوب").app);
    }

    @Test public void tap() {
        Action a = LocalRules.decide("اضغط على بحث");
        assertEquals(Action.TAP_TEXT, a.type);
        assertEquals("بحث", a.text);
        assertEquals("بحث", LocalRules.decide("دوس بحث").text);
    }

    @Test public void type() {
        Action a = LocalRules.decide("اكتب مرحبا");
        assertEquals(Action.TYPE_TEXT, a.type);
        assertEquals("مرحبا", a.text);
    }

    @Test public void navigation() {
        assertEquals(Action.SCROLL, LocalRules.decide("انزل").type);
        assertEquals(Action.BACK, LocalRules.decide("ارجع").type);
        assertEquals(Action.HOME, LocalRules.decide("الرئيسية").type);
        assertEquals(Action.DONE, LocalRules.decide("بطل").type);
    }

    @Test public void unknownGoesToTheModel() {
        assertNull(LocalRules.decide("ابعت رسالة لماما"));
        assertNull(LocalRules.decide(""));
        assertNull(LocalRules.decide(null));
    }
}
