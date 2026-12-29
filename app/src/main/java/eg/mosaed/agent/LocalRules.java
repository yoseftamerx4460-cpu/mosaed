package eg.mosaed.agent;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * A small offline brain for the everyday commands. It runs before the backend, so
 * "افتح يوتيوب" works with no network and no model at all, and it costs no battery.
 * Anything it does not recognise goes to our backend.
 */
public final class LocalRules {

    private LocalRules() {}

    private static final Pattern OPEN = Pattern.compile("^(?:افتح|شغل|open)\\s+(.+)$");
    private static final Pattern TAP = Pattern.compile("^(?:اضغط|دوس)(?:\\s+على)?\\s+(.+)$");
    private static final Pattern TYPE = Pattern.compile("^(?:اكتب|type)\\s+(.+)$");

    public static Action decide(String command) {
        if (command == null) return null;
        String c = command.trim();
        if (c.isEmpty()) return null;

        if (c.equals("انزل") || c.equals("تحت") || c.equals("scroll")) return Action.scroll();
        if (c.equals("اطلع") || c.equals("فوق")) return Action.scroll();
        if (c.equals("ارجع") || c.equals("back")) return Action.back();
        if (c.equals("الرئيسية") || c.equals("home")) return Action.home();
        if (c.equals("بطل") || c.equals("قف") || c.equals("خلاص") || c.equals("stop")) {
            return Action.done("وقفت");
        }

        Matcher m = OPEN.matcher(c);
        if (m.matches()) return Action.openApp(clean(m.group(1)));

        m = TAP.matcher(c);
        if (m.matches()) return Action.tapText(clean(m.group(1)));

        m = TYPE.matcher(c);
        if (m.matches()) return Action.typeText(m.group(1).trim());

        return null;
    }

    private static String clean(String s) {
        return s.trim().replaceAll("^(تطبيق|app)\\s+", "").trim();
    }
}
