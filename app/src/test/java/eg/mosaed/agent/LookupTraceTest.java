package eg.mosaed.agent;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** The research step: it never reaches the phone as an action, it reaches the log as a line. */
public class LookupTraceTest {

    @Test public void readsWhatWasLookedUp() {
        String body = "{\"action\":{\"type\":\"done\",\"message\":\"تمام\"},"
                + "\"trace\":{\"lookup\":{\"query\":\"سعر الدولار\",\"provider\":\"wikipedia-ar\","
                + "\"sources\":[\"https://ar.wikipedia.org/wiki/x\"]}}}";
        String line = ActionParser.traceSummary(body);
        assertTrue(line.contains("سعر الدولار"));
        assertTrue(line.contains("wikipedia-ar"));
        assertTrue(line.contains("ar.wikipedia.org"));
    }

    @Test public void nothingLookedUpMeansNoLine() {
        assertEquals("", ActionParser.traceSummary("{\"action\":{\"type\":\"done\"}}"));
        assertEquals("", ActionParser.traceSummary("not json"));
        assertEquals("", ActionParser.traceSummary(""));
    }

    @Test public void lookupIsNeverAnActionThePhoneWillRun() {
        // If the Worker ever leaked a lookup through, the phone must refuse it, not run it.
        Action a = ActionParser.parse("{\"action\":{\"type\":\"lookup\",\"query\":\"x\"}}");
        assertEquals(Action.REFUSE, a.type);
    }

    @Test public void theRealActionStillParsesWithATraceAttached() {
        String body = "{\"action\":{\"type\":\"tap_text\",\"text\":\"بحث\"},"
                + "\"trace\":{\"lookup\":{\"query\":\"q\",\"provider\":\"p\",\"sources\":[]}}}";
        Action a = ActionParser.parse(body);
        assertEquals(Action.TAP_TEXT, a.type);
        assertEquals("بحث", a.text);
    }
}
