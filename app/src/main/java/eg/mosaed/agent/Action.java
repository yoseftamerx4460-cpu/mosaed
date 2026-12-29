package eg.mosaed.agent;

import java.util.LinkedHashMap;
import java.util.Map;

/** One step. The model (or the local rules) may only ask for one of these. */
public final class Action {

    public static final String OPEN_APP = "open_app";
    public static final String OPEN_URL = "open_url";
    public static final String TAP_TEXT = "tap_text";
    public static final String TYPE_TEXT = "type_text";
    public static final String SCROLL = "scroll";
    public static final String BACK = "back";
    public static final String HOME = "home";
    public static final String WAIT = "wait";
    public static final String SAY = "say";
    public static final String DONE = "done";
    public static final String REFUSE = "refuse";

    public final String type;
    public final String app;     // open_app
    public final String text;    // tap_text / type_text
    public final String message; // say / refuse / done
    public final int ms;         // wait
    public final int id;         // the node id the model pointed at, -1 when none
    public final String label;   // the label it claims that node has, checked on the phone

    private Action(String type, String app, String text, String message, int ms, int id, String label) {
        this.type = type;
        this.app = app == null ? "" : app;
        this.text = text == null ? "" : text;
        this.message = message == null ? "" : message;
        this.ms = ms;
        this.id = id;
        this.label = label == null ? "" : label;
    }

    public static Action openApp(String name) { return new Action(OPEN_APP, name, "", "", 0, -1, ""); }
    public static Action openUrl(String url) { return new Action(OPEN_URL, "", url, "", 0, -1, ""); }
    public static Action tapText(String t) { return new Action(TAP_TEXT, "", t, "", 0, -1, ""); }
    public static Action tapNode(int id, String label) { return new Action(TAP_TEXT, "", label, "", 0, id, label); }
    public static Action typeText(String t) { return new Action(TYPE_TEXT, "", t, "", 0, -1, ""); }
    public static Action typeInto(int id, String label, String t) { return new Action(TYPE_TEXT, "", t, "", 0, id, label); }
    public static Action scroll() { return new Action(SCROLL, "", "", "", 0, -1, ""); }
    public static Action back() { return new Action(BACK, "", "", "", 0, -1, ""); }
    public static Action home() { return new Action(HOME, "", "", "", 0, -1, ""); }
    public static Action wait(int ms) { return new Action(WAIT, "", "", "", ms, -1, ""); }
    public static Action say(String m) { return new Action(SAY, "", "", m, 0, -1, ""); }
    public static Action done(String m) { return new Action(DONE, "", "", m, 0, -1, ""); }
    public static Action refuse(String m) { return new Action(REFUSE, "", "", m, 0, -1, ""); }

    public static boolean isKnownType(String t) {
        return OPEN_APP.equals(t) || OPEN_URL.equals(t) || TAP_TEXT.equals(t) || TYPE_TEXT.equals(t) || SCROLL.equals(t)
                || BACK.equals(t) || HOME.equals(t) || WAIT.equals(t) || SAY.equals(t)
                || DONE.equals(t) || REFUSE.equals(t);
    }

    /** The words this action will act on. Used by the safety checks and the log. */
    public String targetWords() {
        return (app + " " + text + " " + message + " " + label).trim();
    }

    public Map<String, Object> toMap() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("type", type);
        if (!app.isEmpty()) m.put("app", app);
        if (!text.isEmpty()) m.put("text", text);
        if (!message.isEmpty()) m.put("message", message);
        if (ms > 0) m.put("ms", ms);
        if (id >= 0) m.put("id", id);
        if (!label.isEmpty()) m.put("label", label);
        return m;
    }

    @Override public String toString() {
        StringBuilder b = new StringBuilder(type);
        if (id >= 0) b.append(" #").append(id);
        if (!app.isEmpty()) b.append(" app=").append(app);
        if (!text.isEmpty()) b.append(" text=").append(text);
        if (!label.isEmpty()) b.append(" label=").append(label);
        return b.toString();
    }
}
