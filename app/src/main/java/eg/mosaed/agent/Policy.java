package eg.mosaed.agent;

/**
 * The one place a verdict is decided: ALLOW, CONFIRM or BLOCK.
 * Pure Java, so every rule is unit-tested without a phone.
 */
public final class Policy {

    public enum V { ALLOW, CONFIRM, BLOCK }

    private Policy() {}

    /**
     * @param pkg           the app in front of him right now
     * @param label         the visible label of the node the action points at ("" when none)
     * @param scope         the allowlist taken from his words
     * @param extraBlocked  his own package list
     * @param ownPackage    this app's package - never allowed to read or touch itself
     * @param passwordField true when the action would type into a password field
     */
    public static V verdict(Action a, String pkg, String label, Scope scope,
                            String extraBlocked, String ownPackage, boolean passwordField) {
        if (a == null) return V.BLOCK;
        if (pkg == null || pkg.trim().isEmpty()) return V.BLOCK;      // nothing readable in front
        if (pkg.equals(ownPackage) && !Action.OPEN_APP.equals(a.type)) {
            return V.BLOCK;                                            // never read our own UI
        }
        if (SafetyPolicy.isBlockedPackage(pkg, extraBlocked)) return V.BLOCK;
        if (passwordField && Action.TYPE_TEXT.equals(a.type)) return V.BLOCK;

        if (Action.OPEN_URL.equals(a.type)) {
            if (!scope.allowsType(Action.OPEN_URL)) return V.CONFIRM;
            return scope.commandLooksLikeMoney() ? V.CONFIRM : V.ALLOW;
        }

        if (Action.OPEN_URL.equals(a.type)) {
            if (!scope.allowsType(Action.OPEN_URL)) return V.CONFIRM;
            return scope.commandLooksLikeMoney() ? V.CONFIRM : V.ALLOW;
        }

        if (Action.OPEN_APP.equals(a.type)) {
            String target = a.app;
            if (SafetyPolicy.isBlockedPackage(target, extraBlocked)) return V.BLOCK;
            if (!scope.allowsPackage(target)) return V.CONFIRM;
            return scope.commandLooksLikeMoney() ? V.CONFIRM : V.ALLOW;
        }

        if (!scope.allowsType(a.type)) return V.CONFIRM;
        if (scope.commandLooksLikeMoney()) return V.CONFIRM;
        if (SafetyPolicy.isSensitivePackage(pkg)) return V.CONFIRM;

        if (Action.TAP_TEXT.equals(a.type)) {
            if (label == null || label.trim().isEmpty()) return V.CONFIRM;  // an unlabelled button
            if (SafetyPolicy.looksSensitive(label)) return V.CONFIRM;
            return V.ALLOW;
        }
        if (Action.TYPE_TEXT.equals(a.type)) {
            return scope.allowsTyping(a.text) ? V.ALLOW : V.CONFIRM;
        }
        return V.ALLOW;
    }

    /** A sentence he can read, for the confirmation window. */
    public static String explain(Action a, String appName, String label) {
        if (Action.OPEN_APP.equals(a.type)) return L10n.t("confirm_open_app", a.app);
        if (Action.OPEN_URL.equals(a.type)) return a.text;
        if (Action.TAP_TEXT.equals(a.type)) return L10n.t("confirm_tap", label.isEmpty() ? a.text : label, appName);
        if (Action.TYPE_TEXT.equals(a.type)) return L10n.t("confirm_type", a.text);
        if (Action.SCROLL.equals(a.type)) return L10n.t("confirm_scroll");
        if (Action.BACK.equals(a.type)) return L10n.t("confirm_back");
        if (Action.HOME.equals(a.type)) return L10n.t("confirm_home");
        return a.type;
    }
}
