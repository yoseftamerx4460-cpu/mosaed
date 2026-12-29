package eg.mosaed.agent;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class ActionParserTest {

    @Test public void readsAWholeReplyWithSeqHashAndNode() {
        String body = "{\"seq\":7,\"screen_hash\":\"ab12cd34\","
                + "\"action\":{\"type\":\"tap_text\",\"id\":4,\"label\":\"بحث\"}}";
        ActionParser.Reply r = ActionParser.parseReply(body);
        assertEquals(7, r.seq);
        assertEquals("ab12cd34", r.screenHash);
        assertEquals(Action.TAP_TEXT, r.action.type);
        assertEquals(4, r.action.id);
        assertEquals("بحث", r.action.label);
    }

    @Test public void typingKeepsTheNodeItWasBoundTo() {
        ActionParser.Reply r = ActionParser.parseReply(
                "{\"seq\":2,\"screen_hash\":\"x\",\"action\":{\"type\":\"type_text\",\"id\":9,\"label\":\"بحث\",\"text\":\"قطط\"}}");
        assertEquals(9, r.action.id);
        assertEquals("قطط", r.action.text);
    }

    @Test public void unknownTypeBecomesRefusal() {
        Action a = ActionParser.parse("{\"action\":{\"type\":\"shell\"}}");
        assertEquals(Action.REFUSE, a.type);
        assertTrue(a.message.contains("shell"));
    }

    @Test public void brokenJsonBecomesRefusal() {
        assertEquals(Action.REFUSE, ActionParser.parse("not json").type);
    }

    @Test public void clampsWait() {
        assertEquals(3000, ActionParser.parse("{\"type\":\"wait\",\"ms\":999999}").ms);
        assertEquals(0, ActionParser.parse("{\"type\":\"wait\",\"ms\":-5}").ms);
        assertEquals(800, ActionParser.parse("{\"type\":\"wait\"}").ms);
    }

    @Test public void keepsArabicTextIntact() {
        assertEquals("مرحبا يا يوسف", ActionParser.parse("{\"type\":\"type_text\",\"text\":\"مرحبا يا يوسف\"}").text);
    }

    @Test public void missingSeqIsFlaggedNotGuessed() {
        assertEquals(-1, ActionParser.parseReply("{\"action\":{\"type\":\"done\"}}").seq);
        assertEquals("", ActionParser.parseReply("{\"action\":{\"type\":\"done\"}}").screenHash);
    }
}
