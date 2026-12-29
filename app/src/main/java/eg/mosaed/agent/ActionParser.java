package eg.mosaed.agent;

import java.util.Map;

/** Turns the backend's answer into an Action, or into a refusal. Never throws at the caller. */
public final class ActionParser {

    private ActionParser() {}

    public static Action parse(String body) {
        Map<String, Object> root;
        try {
            root = MiniJson.parseObject(body);
        } catch (Exception e) {
            return Action.refuse("رد الخادم مش مفهوم: " + shortMsg(e));
        }
        Map<String, Object> a = MiniJson.map(root, "action");
        if (a == null) a = root;
        String type = MiniJson.str(a, "type").trim();
        if (!Action.isKnownType(type)) {
            return Action.refuse("الخادم طلب خطوة مش مسموح بها: " + (type.isEmpty() ? "(فاضي)" : type));
        }
        if (Action.OPEN_APP.equals(type)) {
            String app = MiniJson.str(a, "app");
            if (app.isEmpty()) app = MiniJson.str(a, "text");
            return Action.openApp(app);
        }
        if (Action.TAP_TEXT.equals(type)) return Action.tapText(MiniJson.str(a, "text"));
        if (Action.TYPE_TEXT.equals(type)) return Action.typeText(MiniJson.str(a, "text"));
        if (Action.SCROLL.equals(type)) return Action.scroll();
        if (Action.BACK.equals(type)) return Action.back();
        if (Action.HOME.equals(type)) return Action.home();
        if (Action.WAIT.equals(type)) {
            Object ms = a.get("ms");
            int v = ms instanceof Number ? ((Number) ms).intValue() : 800;
            if (v < 0) v = 0;
            if (v > 3000) v = 3000;
            return Action.wait(v);
        }
        if (Action.SAY.equals(type)) return Action.say(MiniJson.str(a, "message"));
        if (Action.DONE.equals(type)) return Action.done(MiniJson.str(a, "message"));
        return Action.refuse(MiniJson.str(a, "message"));
    }

    /**
     * The Worker may look something up before it answers. This turns that into one log line
     * so he can see what was researched and where it came from. Empty when nothing was looked up.
     */
    public static String traceSummary(String body) {
        try {
            Map<String, Object> root = MiniJson.parseObject(body);
            Map<String, Object> trace = MiniJson.map(root, "trace");
            if (trace == null) return "";
            Map<String, Object> lookup = MiniJson.map(trace, "lookup");
            if (lookup == null) return "";
            String query = MiniJson.str(lookup, "query");
            String provider = MiniJson.str(lookup, "provider");
            Object sources = lookup.get("sources");
            StringBuilder b = new StringBuilder();
            b.append(query.isEmpty() ? "(بدون سؤال)" : query);
            if (!provider.isEmpty()) b.append(" · ").append(provider);
            if (sources instanceof java.util.List) {
                java.util.List<?> list = (java.util.List<?>) sources;
                for (int i = 0; i < list.size() && i < 3; i++) {
                    b.append(" · ").append(String.valueOf(list.get(i)));
                }
            }
            return b.toString();
        } catch (Exception e) {
            return "";
        }
    }

    private static String shortMsg(Exception e) {
        String m = e.getMessage();
        return m == null ? e.getClass().getSimpleName() : m;
    }
}
