package eg.mosaed.agent;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class RouterTest {

    @Test public void openingAnAppIsAnApp() {
        Router.Route r = Router.decide("افتح يوتيوب");
        assertEquals(Router.Kind.OPEN_APP, r.kind);
        assertEquals("يوتيوب", r.target);
        assertEquals(Router.Kind.OPEN_APP, Router.decide("open google").kind);
    }

    @Test public void aChannelIsNotAnApp() {
        Router.Route r = Router.decide("افتح قناة كذا");
        assertEquals(Router.Kind.SEARCH_IN_APP, r.kind);
        assertEquals("كذا", r.query);
        assertEquals(Router.Kind.SEARCH_IN_APP, Router.decide("شغل أغنية محمد منير").kind);
        assertEquals(Router.Kind.SEARCH_IN_APP, Router.decide("open channel MrBeast").kind);
        assertEquals(Router.Kind.SEARCH_IN_APP, Router.decide("play video funny cats").kind);
    }

    @Test public void aWebsiteIsAWebsite() {
        assertEquals(Router.Kind.OPEN_URL, Router.decide("افتح youtube.com").kind);
        assertEquals("https://x.dev", Router.decide("open https://x.dev").target);
        assertEquals(Router.Kind.OPEN_URL, Router.decide("افتح موقع google.com").kind);
    }

    @Test public void anythingElseSaysSoInsteadOfGuessing() {
        assertEquals(Router.Kind.UNKNOWN, Router.decide("اعمل اللي محتاج").kind);
        assertEquals(Router.Kind.UNKNOWN, Router.decide("").kind);
        assertEquals(Router.Kind.UNKNOWN, Router.decide(null).kind);
        // a bare word with no verb is not an app lookup
        assertEquals(Router.Kind.UNKNOWN, Router.decide("كذا").kind);
    }

    @Test public void theChannelQueryKeepsHisWords() {
        Router.Route r = Router.decide("افتح قناة محمد صلاح");
        assertEquals("محمد صلاح", r.query);
        assertTrue(r.app.isEmpty() || "يوتيوب".equals(r.app));
    }
}
