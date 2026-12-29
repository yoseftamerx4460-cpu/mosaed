package eg.mosaed.agent;

import java.util.Locale;

/**
 * What he is asking for, decided from his words alone, before any model or screen is involved.
 *
 * Mosaed does three things:
 *   OPEN_APP       open an installed app
 *   OPEN_URL       open a website
 *   SEARCH_IN_APP  search inside an app for a named thing (a channel, a video, a song)
 * Everything else is UNKNOWN, and says so plainly - it never turns into "no app by that name".
 *
 * Pure Java, fully unit-tested.
 */
public final class Router {

    public enum Kind { OPEN_APP, OPEN_URL, SEARCH_IN_APP, UNKNOWN }

    public static final class Route {
        public final Kind kind;
        public final String target;   // app name, or the URL
        public final String query;    // what to search for, inside the app
        public final String app;      // which app to search inside ("" = let the model decide)

        Route(Kind kind, String target, String query, String app) {
            this.kind = kind;
            this.target = target == null ? "" : target;
            this.query = query == null ? "" : query;
            this.app = app == null ? "" : app;
        }

        public static Route unknown() { return new Route(Kind.UNKNOWN, "", "", ""); }

        @Override public String toString() {
            return kind + " target=" + target + " query=" + query + " app=" + app;
        }
    }

    private Router() {}

    private static final String[] OPEN_VERBS = {"افتح", "شغل", "open", "launch", "start", "play"};

    /** Words that mean "this is a thing inside an app", not an app. */
    private static final String[] THING_WORDS = normalizeAll(new String[]{
            "قناة", "فيديو", "فيديوهات", "أغنية", "أغاني", "بلاي ليست",
            "channel", "video", "song", "playlist", "track", "album"
    });

    /** Words that mean "the next word is a web address". */
    private static final String[] SITE_WORDS = normalizeAll(new String[]{
            "موقع", "الموقع", "site", "website", "web"
    });

    private static String[] normalizeAll(String[] words) {
        String[] out = new String[words.length];
        for (int i = 0; i < words.length; i++) out[i] = TextNorm.norm(words[i]);
        return out;
    }

    private static String stripSiteWords(String s) {
        String out = s;
        for (String w : SITE_WORDS) out = out.replace(w, " ");
        return out.replaceAll("\\s+", " ").trim();
    }

    /** Which app a thing lives in, when his words name the thing and not the app. */
    private static final String[] VIDEO_APPS = {"يوتيوب", "youtube"};

    public static Route decide(String command) {
        String c = norm(command);
        if (c.isEmpty()) return Route.unknown();

        String rest = stripVerb(c);
        if (rest.isEmpty()) return Route.unknown();

        // A web address, by its shape, not by a guess.
        String maybeUrl = stripSiteWords(rest);
        if (looksLikeUrl(rest)) return new Route(Kind.OPEN_URL, rest, "", "");
        if (looksLikeUrl(maybeUrl)) return new Route(Kind.OPEN_URL, maybeUrl, "", "");

        // "قناة كذا" / "فيديو كذا" / "أغنية كذا": search inside an app, never an app lookup.
        if (containsThingWord(rest)) {
            String app = "";
            for (String a : VIDEO_APPS) {
                if (rest.contains(a)) app = "يوتيوب";
            }
            String query = stripThingWords(rest);
            return new Route(Kind.SEARCH_IN_APP, "", query.isEmpty() ? rest : query, app);
        }

        // Anything else that was asked with an opening verb is an app, if it is one.
        if (hasVerb(c)) return new Route(Kind.OPEN_APP, rest, "", "");

        return Route.unknown();
    }

    private static boolean hasVerb(String c) {
        for (String v : OPEN_VERBS) {
            if (c.startsWith(v + " ")) return true;
        }
        return false;
    }

    private static String stripVerb(String c) {
        for (String v : OPEN_VERBS) {
            if (c.startsWith(v + " ")) return c.substring(v.length() + 1).trim();
        }
        return "";
    }

    static boolean looksLikeUrl(String s) {
        String t = s.trim().toLowerCase(Locale.ROOT);
        if (t.startsWith("http://") || t.startsWith("https://")) return true;
        if (t.contains(" ")) return false;
        return t.matches("^[a-z0-9-]+(\\.[a-z0-9-]+)+.*$") && t.contains(".");
    }

    private static boolean containsThingWord(String s) {
        for (String w : THING_WORDS) {
            if (s.contains(w)) return true;
        }
        return false;
    }

    private static String stripThingWords(String s) {
        String out = s;
        for (String w : THING_WORDS) out = out.replace(w, " ");
        for (String a : VIDEO_APPS) out = out.replace(a, " ");
        return out.replaceAll("\\s+", " ").trim();
    }

    private static String norm(String s) {
        return TextNorm.norm(s).replace("على", " ").replaceAll("\\s+", " ").trim();
    }
}
