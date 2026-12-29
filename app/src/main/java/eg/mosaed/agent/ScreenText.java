package eg.mosaed.agent;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Turns the visible screen into plain text for the model: no pixels, no screenshots, ever.
 *
 * Two things never leave the phone, whatever the model asks:
 *   - anything inside a password field (marked password=1, contents dropped);
 *   - one-time codes: a 4-8 digit number on a line that talks about a code is replaced.
 *
 * Pure Java so it can be unit-tested off the phone.
 */
public final class ScreenText {

    private ScreenText() {}

    /** One visible element, already flattened out of the Android tree. */
    public static final class Node {
        public final String text;
        public final String desc;
        public final String cls;
        public final boolean clickable;
        public final boolean editable;
        public final boolean scrollable;
        public final boolean password;

        public Node(String text, String desc, String cls,
                    boolean clickable, boolean editable, boolean scrollable) {
            this(text, desc, cls, clickable, editable, scrollable, false);
        }

        public Node(String text, String desc, String cls,
                    boolean clickable, boolean editable, boolean scrollable, boolean password) {
            this.text = text == null ? "" : text;
            this.desc = desc == null ? "" : desc;
            this.cls = cls == null ? "" : cls;
            this.clickable = clickable;
            this.editable = editable;
            this.scrollable = scrollable;
            this.password = password;
        }

        public boolean isEmpty() {
            return text.trim().isEmpty() && desc.trim().isEmpty();
        }
    }

    public static final int MAX_NODES = 120;
    public static final int MAX_CHARS = 6000;

    private static final String[] CODE_WORDS = {
            "كود", "رمز", "تحقق", "تأكيد", "otp", "pin", "code", "verification", "password", "كلمة السر"
    };

    public static String format(List<Node> nodes) {
        StringBuilder b = new StringBuilder();
        int used = 0;
        int index = 0;
        for (Node n : nodes) {
            if (n == null || n.isEmpty()) continue;
            if (used++ >= MAX_NODES) break;
            StringBuilder line = new StringBuilder();
            line.append('#').append(index++).append(' ');
            if (n.clickable) line.append("click=1 ");
            if (n.editable) line.append("edit=1 ");
            if (n.scrollable) line.append("scroll=1 ");
            if (n.password) line.append("password=1 ");
            if (!n.cls.isEmpty()) {
                String c = n.cls;
                int dot = c.lastIndexOf('.');
                if (dot >= 0) c = c.substring(dot + 1);
                line.append("class=").append(c).append(' ');
            }
            if (n.password) {
                line.append("text=\"••••\"");
            } else {
                String ctx = n.text + " " + n.desc;
                if (!n.text.trim().isEmpty()) line.append("text=").append(MiniJson.quote(clip(redactCodes(n.text, ctx))));
                if (!n.desc.trim().isEmpty()) line.append(" desc=").append(MiniJson.quote(clip(redactCodes(n.desc, ctx))));
            }
            line.append('\n');
            if (b.length() + line.length() > MAX_CHARS) break;
            b.append(line);
        }
        return b.toString();
    }

    /** True when the screen has a password field: the whole screen is then never sent. */
    public static boolean containsPassword(List<Node> nodes) {
        if (nodes == null) return false;
        for (Node n : nodes) {
            if (n != null && n.password) return true;
        }
        return false;
    }

    /** Replaces a 4-8 digit run with #### when the line is about a code. */
    public static String redactCodes(String value, String context) {
        if (value == null) return "";
        String ctx = (context == null ? "" : context).toLowerCase(Locale.ROOT);
        boolean codeLine = false;
        for (String w : CODE_WORDS) {
            if (ctx.contains(w)) { codeLine = true; break; }
        }
        if (!codeLine) return value;
        return value.replaceAll("(?<!\\d)\\d{4,8}(?!\\d)", "####");
    }

    private static String clip(String s) {
        String t = s.trim().replace('\n', ' ');
        return t.length() > 120 ? t.substring(0, 120) + "…" : t;
    }

    public static List<Node> emptyList() { return new ArrayList<>(); }
}
