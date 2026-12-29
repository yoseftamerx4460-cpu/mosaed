package eg.mosaed.agent;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class ActionParserTest {

    @Test public void readsNestedAction() {
        Action a = ActionParser.parse("{\"action\":{\"type\":\"open_app\",\"app\":\"يوتيوب\"},\"say\":\"تمام\"}");
        assertEquals(Action.OPEN_APP, a.type);
        assertEquals("يوتيوب", a.app);
    }

    @Test public void readsFlatAction() {
        Action a = ActionParser.parse("{\"type\":\"tap_text\",\"text\":\"بحث\"}");
        assertEquals(Action.TAP_TEXT, a.type);
        assertEquals("بحث", a.text);
    }

    @Test public void unknownTypeBecomesRefusal() {
        Action a = ActionParser.parse("{\"action\":{\"type\":\"shell\"}}");
        assertEquals(Action.REFUSE, a.type);
        assertTrue(a.message.contains("shell"));
    }

    @Test public void brokenJsonBecomesRefusal() {
        Action a = ActionParser.parse("not json at all");
        assertEquals(Action.REFUSE, a.type);
    }

    @Test public void clampsWait() {
        assertEquals(3000, ActionParser.parse("{\"type\":\"wait\",\"ms\":999999}").ms);
        assertEquals(0, ActionParser.parse("{\"type\":\"wait\",\"ms\":-5}").ms);
        assertEquals(800, ActionParser.parse("{\"type\":\"wait\"}").ms);
    }

    @Test public void keepsArabicTextIntact() {
        Action a = ActionParser.parse("{\"type\":\"type_text\",\"text\":\"مرحبا يا يوسف\"}");
        assertEquals("مرحبا يا يوسف", a.text);
    }
}
