package eg.mosaed.agent;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;

/**
 * The allowlist for ONE task, taken from his words alone.
 *
 * This is the real answer to prompt injection: it does not matter what the model (or a line of
 * on-screen text that fooled it) asks for, because an action outside this scope cannot run
 * without him tapping a confirmation. The blocklist stays as an extra layer underneath.
 *
 * Pure Java, fully unit-tested.
 */
public final class Scope {

    public static final Set<String> ALL_TYPES;

    static {
        Set<String> t = new LinkedHashSet<>();
        t.add(Action.OPEN_APP);
        t.add(Action.OPEN_URL);
        t.add(Action.TAP_TEXT);
        t.add(Action.TYPE_TEXT);
        t.add(Action.SCROLL);
        t.add(Action.BACK);
        t.add(Action.HOME);
        t.add(Action.WAIT);
        t.add(Action.SAY);
        t.add(Action.DONE);
        t.add(Action.REFUSE);
        ALL_TYPES = Collections.unmodifiableSet(t);
    }

    private final Set<String> types;
    private final Set<String> packages;
    private final String typedText;
    private final boolean money;

    private Scope(Set<String> types, Set<String> packages, String typedText, boolean money) {
        this.types = Collections.unmodifiableSet(types);
        this.packages = Collections.unmodifiableSet(packages);
        this.typedText = typedText == null ? "" : typedText;
        this.money = money;
    }

    /**
     * @param command        exactly what he said
     * @param namedPackages  packages resolved on the phone for app names inside the command
     */
    public static Scope fromCommand(String command, Set<String> namedPackages) {
        String c = command == null ? "" : command.trim();
        Set<String> types = new LinkedHashSet<>();
        Set<String> pkgs = new LinkedHashSet<>(namedPackages == null ? Collections.<String>emptySet() : namedPackages);
        String typed = "";
        boolean money = SafetyPolicy.looksSensitive(c);

        Router.Route route = Router.decide(c);
        if (route.kind == Router.Kind.SEARCH_IN_APP) {
            // He named the thing to search for, so typing that name is inside his scope.
            types.addAll(ALL_TYPES);
            return new Scope(types, pkgs, route.query, money);
        }
        if (route.kind == Router.Kind.OPEN_URL) {
            types.add(Action.OPEN_URL);
            types.add(Action.DONE);
            types.add(Action.REFUSE);
            return new Scope(types, pkgs, "", money);
        }
        Action local = LocalRules.decide(c);
        if (local != null) {
            // He asked for one concrete thing: allow that thing, and nothing else.
            types.add(local.type);
            types.add(Action.DONE);
            types.add(Action.REFUSE);
            if (Action.TYPE_TEXT.equals(local.type)) typed = local.text;
        } else {
            // An open-ended request: the model may choose among the ordinary actions, but any
            // app it wants to open that he did not name is out of scope and needs a tap.
            types.addAll(ALL_TYPES);
        }
        return new Scope(types, pkgs, typed, money);
    }

    public boolean allowsType(String type) {
        return type != null && types.contains(type);
    }

    public boolean allowsPackage(String pkg) {
        if (pkg == null) return false;
        if (packages.isEmpty()) return false;
        for (String p : packages) {
            if (p.equalsIgnoreCase(pkg)) return true;
        }
        return false;
    }

    /** Typing is in scope only when it is the text he said, character for character. */
    public boolean allowsTyping(String text) {
        if (text == null) return false;
        if (typedText.isEmpty()) return false;
        return TextNorm.norm(typedText).equals(TextNorm.norm(text));
    }

    public boolean commandLooksLikeMoney() { return money; }

    public Set<String> types() { return types; }
    public Set<String> packages() { return packages; }

    @Override public String toString() {
        return "Scope{types=" + types + ", packages=" + packages + ", typed=" + typedText + ", money=" + money + "}";
    }

    /** For logs only: a short line he can read. */
    public String describe() {
        return "أنواع: " + types.size() + " · تطبيقات: " + (packages.isEmpty() ? "مفيش" : packages.toString())
                + (money ? " · الأمر فيه فلوس/إرسال" : "");
    }

    static String lower(String s) { return s == null ? "" : s.toLowerCase(Locale.ROOT); }
}
