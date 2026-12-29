package eg.mosaed.agent;

import java.util.Map;

/** Turns the Worker's answer into an Action, or into a refusal. Never throws at the caller. */
public final class ActionParser {

    /** The action plus the two things the phone checks before it moves. */
    public static final class Reply {
        public final Action action;
        public final int seq;
        public final String screenHash;

        Reply(Action action, int seq, String screenHash) {
            this.action = action;
            this.seq = seq;
            this.screenHash = screenHash == null ? "" : screenHash;
        }
    }

    private ActionParser() {}

    public static Action parse(String body) {
        return parseReply(body).action;
    }

    public static Reply parseReply(String body) {
        Map<String, Object> root;
        try {
            root = MiniJson.parseObject(body);
        } catch (Exception e) {
            return new Reply(Action.refuse("رد الخادم مش مفهوم: " + shortMsg(e)), -1, "");
        }
        Map<String, Object> a = MiniJson.map(root, "action");
        if (a == null) a = root;

        int seq = -1;
        Object seqObj = root.get("seq");
        if (seqObj instanceof Number) seq = ((Number) seqObj).intValue();
        String hash = MiniJson.str(root, "screen_hash");

        String type = MiniJson.str(a, "type").trim();
        if (!Action.isKnownType(type)) {
            return new Reply(Action.refuse("الخادم طلب خطوة مش مسموح بها: " + (type.isEmpty() ? "(فاضي)" : type)), seq, hash);
        }
        int id = -1;
        Object idObj = a.get("id");
        if (idObj instanceof Number) id = ((Number) idObj).intValue();
        String label = MiniJson.str(a, "label");

        Action action;
        if (Action.OPEN_APP.equals(type)) {
            String app = MiniJson.str(a, "app");
            if (app.isEmpty()) app = MiniJson.str(a, "text");
            action = Action.openApp(app);
        } else if (Action.TAP_TEXT.equals(type)) {
            action = id >= 0 ? Action.tapNode(id, label) : Action.tapText(label.isEmpty() ? MiniJson.str(a, "text") : label);
        } else if (Action.TYPE_TEXT.equals(type)) {
            action = id >= 0 ? Action.typeInto(id, label, MiniJson.str(a, "text")) : Action.typeText(MiniJson.str(a, "text"));
        } else if (Action.SCROLL.equals(type)) {
            action = Action.scroll();
        } else if (Action.BACK.equals(type)) {
            action = Action.back();
        } else if (Action.HOME.equals(type)) {
            action = Action.home();
        } else if (Action.WAIT.equals(type)) {
            Object ms = a.get("ms");
            int v = ms instanceof Number ? ((Number) ms).intValue() : 800;
            action = Action.wait(Math.max(0, Math.min(3000, v)));
        } else if (Action.SAY.equals(type)) {
            action = Action.say(MiniJson.str(a, "message"));
        } else if (Action.DONE.equals(type)) {
            action = Action.done(MiniJson.str(a, "message"));
        } else {
            action = Action.refuse(MiniJson.str(a, "message"));
        }
        return new Reply(action, seq, hash);
    }

    private static String shortMsg(Exception e) {
        String m = e.getMessage();
        return m == null ? e.getClass().getSimpleName() : m;
    }
}
