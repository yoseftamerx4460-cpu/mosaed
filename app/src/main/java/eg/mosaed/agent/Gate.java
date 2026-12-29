package eg.mosaed.agent;

import android.accessibilityservice.AccessibilityService;
import android.content.Intent;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.accessibility.AccessibilityNodeInfo;

/**
 * THE ONLY PLACE IN THIS APP that touches another app: every performAction and every
 * startActivity for a task goes through execute() below. A unit test fails the build if
 * either call appears anywhere else in the source tree.
 *
 * Order of business, always the same:
 *   read the screen -> Policy verdict -> ALLOW / BLOCK / CONFIRM -> re-read after a
 *   confirmation and refuse if the target changed -> do it -> wait for the screen to change.
 */
final class Gate {

    interface Approver { boolean ask(String title, String body); }

    static final class Outcome {
        final String status;   // ok | no_effect | blocked | denied | stale | failed
        final String detail;

        Outcome(String status, String detail) {
            this.status = status;
            this.detail = detail == null ? "" : detail;
        }

        boolean isOk() { return "ok".equals(status); }
    }

    private static final long EFFECT_WAIT_MS = 2500;

    private final AccessibilityService svc;
    private final Approver approver;

    Gate(AccessibilityService svc, Approver approver) {
        this.svc = svc;
        this.approver = approver;
    }

    Outcome execute(Action a, Scope scope, String extraBlocked) {
        if (a == null) return new Outcome("failed", L10n.t("nothing_to_do"));

        ScreenModel.Snapshot s = ScreenModel.read(svc);
        if (s.pkg.isEmpty()) return new Outcome("blocked", L10n.t("cant_read_screen"));
        if (s.pkg.equals(svc.getPackageName()) && !Action.OPEN_APP.equals(a.type)
                && !Action.OPEN_URL.equals(a.type)) {
            return new Outcome("blocked", L10n.t("own_screen"));
        }

        String label = labelFor(a, s);
        boolean passwordField = false;
        if (Action.TYPE_TEXT.equals(a.type)) {
            ScreenModel.Node target = targetNode(a, s);
            passwordField = target != null && target.password;
        }

        Policy.V v = Policy.verdict(a, s.pkg, label, scope, extraBlocked, svc.getPackageName(), passwordField);
        if (v == Policy.V.BLOCK) {
            String why = passwordField ? L10n.t("password_field")
                    : SafetyPolicy.isBlockedPackage(s.pkg, extraBlocked) ? SafetyPolicy.blockedReason(s.pkg)
                    : L10n.t("denied");
            return new Outcome("blocked", why);
        }
        if (v == Policy.V.CONFIRM) {
            boolean ok = approver.ask(L10n.t("confirm_title"), Policy.explain(a, appName(s.pkg), label));
            if (!ok) return new Outcome("denied", L10n.t("denied"));
            ScreenModel.Snapshot now = ScreenModel.read(svc);
            if (!now.hash.equals(s.hash)) return new Outcome("stale", L10n.t("stale_screen"));
            if (!sameTarget(a, s, now)) return new Outcome("stale", L10n.t("stale_target"));
            s = now;
        }
        return doIt(a, s);
    }

    // ------------------------------------------------------------ doing

    private Outcome doIt(Action a, ScreenModel.Snapshot s) {
        String before = s.hash;
        try {
            if (Action.OPEN_URL.equals(a.type)) {
                String url = a.text.trim();
                if (!url.matches("(?i)^https?://.*")) url = "https://" + url;
                Intent view = new Intent(Intent.ACTION_VIEW, android.net.Uri.parse(url));
                view.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                svc.startActivity(view);
                return new Outcome("ok", L10n.t("opened_url"));
            }
            if (Action.OPEN_APP.equals(a.type)) {
                String pkg = resolveApp(a.app);
                if (pkg == null) return new Outcome("failed", L10n.t("no_app", a.app));
                Intent launch = svc.getPackageManager().getLaunchIntentForPackage(pkg);
                if (launch == null) return new Outcome("failed", L10n.t("cant_open", a.app));
                launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                svc.startActivity(launch);
                return new Outcome("ok", L10n.t("opened", a.app));
            }
            if (Action.TAP_TEXT.equals(a.type)) {
                AccessibilityNodeInfo hit = targetNode(a, s) == null ? null : targetNode(a, s).info;
                if (hit == null) hit = findByLabel(s, a.text);
                if (hit == null) hit = findByLabel(s, a.label);
                if (hit == null) return new Outcome("failed", L10n.t("no_element", a.label.isEmpty() ? a.text : a.label));
                AccessibilityNodeInfo clickable = clickableAncestor(hit);
                if (clickable == null) return new Outcome("failed", L10n.t("not_clickable"));
                boolean ok = clickable.performAction(AccessibilityNodeInfo.ACTION_CLICK);
                if (!ok) return new Outcome("failed", L10n.t("click_failed"));
                return changed(before) ? new Outcome("ok", L10n.t("clicked")) : new Outcome("no_effect", L10n.t("click_no_effect"));
            }
            if (Action.TYPE_TEXT.equals(a.type)) {
                ScreenModel.Node target = targetNode(a, s);
                AccessibilityNodeInfo field = target != null ? target.info : findEditable(s);
                if (field == null) return new Outcome("failed", L10n.t("no_field"));
                if (field.isPassword()) return new Outcome("blocked", L10n.t("password_field"));
                Bundle args = new Bundle();
                args.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, a.text);
                boolean ok = field.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args);
                if (!ok) return new Outcome("failed", L10n.t("type_failed"));
                return changed(before) ? new Outcome("ok", L10n.t("typed")) : new Outcome("no_effect", L10n.t("type_no_effect"));
            }
            if (Action.SCROLL.equals(a.type)) {
                AccessibilityNodeInfo scrollable = findScrollable(s);
                if (scrollable == null) return new Outcome("failed", L10n.t("nothing_to_scroll"));
                scrollable.performAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD);
                return changed(before) ? new Outcome("ok", L10n.t("scrolled")) : new Outcome("no_effect", L10n.t("scroll_no_effect"));
            }
            if (Action.BACK.equals(a.type)) { svc.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK); return new Outcome("ok", L10n.t("went_back")); }
            if (Action.HOME.equals(a.type)) { svc.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME); return new Outcome("ok", L10n.t("went_home")); }
            if (Action.WAIT.equals(a.type)) { sleep(a.ms); return new Outcome("ok", L10n.t("waited")); }
            if (Action.SAY.equals(a.type) || Action.DONE.equals(a.type)) return new Outcome("ok", a.message);
            if (Action.REFUSE.equals(a.type)) return new Outcome("blocked", a.message.isEmpty() ? L10n.t("denied") : a.message);
            return new Outcome("failed", L10n.t("unknown_action"));
        } catch (Exception e) {
            return new Outcome("failed", L10n.t("failed", e.getMessage()));
        }
    }

    /** performAction returning true is not proof anything happened; wait for the screen to move. */
    private boolean changed(String beforeHash) {
        long end = SystemClock.elapsedRealtime() + EFFECT_WAIT_MS;
        while (SystemClock.elapsedRealtime() < end) {
            sleep(200);
            ScreenModel.Snapshot now = ScreenModel.read(svc);
            if (!now.hash.equals(beforeHash)) return true;
        }
        return false;
    }

    private void sleep(int ms) {
        try { Thread.sleep(Math.max(50, Math.min(ms, 3000))); } catch (InterruptedException ignored) { }
    }

    // ------------------------------------------------------------ target lookup

    private String labelFor(Action a, ScreenModel.Snapshot s) {
        if (a.id >= 0) {
            ScreenModel.Node n = s.byId(a.id);
            if (n != null) return n.text;
        }
        if (!a.label.isEmpty()) return a.label;
        return a.text;
    }

    private ScreenModel.Node targetNode(Action a, ScreenModel.Snapshot s) {
        if (a.id >= 0) return s.byId(a.id);
        return null;
    }

    private boolean sameTarget(Action a, ScreenModel.Snapshot before, ScreenModel.Snapshot now) {
        if (Action.OPEN_APP.equals(a.type)) return true;   // opening an app is not a screen target
        if (a.id < 0) return true;                          // nothing positional to compare
        ScreenModel.Node was = before.byId(a.id);
        ScreenModel.Node is = now.byId(a.id);
        if (was == null || is == null) return false;
        return TextNorm.norm(was.text).equals(TextNorm.norm(is.text));
    }

    private AccessibilityNodeInfo findByLabel(ScreenModel.Snapshot s, String want) {
        if (want == null || want.trim().isEmpty()) return null;
        String w = TextNorm.norm(want);
        for (ScreenModel.Node n : s.nodes) {
            if (TextNorm.norm(n.text).equals(w)) return n.info;
        }
        for (ScreenModel.Node n : s.nodes) {
            if (TextNorm.norm(n.text).contains(w)) return n.info;
        }
        return null;
    }

    private AccessibilityNodeInfo clickableAncestor(AccessibilityNodeInfo node) {
        AccessibilityNodeInfo cur = node;
        for (int i = 0; i < 6 && cur != null; i++) {
            if (cur.isClickable()) return cur;
            cur = cur.getParent();
        }
        return null;
    }

    private AccessibilityNodeInfo findEditable(ScreenModel.Snapshot s) {
        for (ScreenModel.Node n : s.nodes) {
            if (n.editable && !n.password) return n.info;
        }
        return null;
    }

    private AccessibilityNodeInfo findScrollable(ScreenModel.Snapshot s) {
        for (ScreenModel.Node n : s.nodes) {
            if (n.scrollable) return n.info;
        }
        return null;
    }

    /** The name he knows the app by, for the confirmation window. */
    private String appName(String pkg) {
        try {
            android.content.pm.ApplicationInfo ai = svc.getPackageManager().getApplicationInfo(pkg, 0);
            String label = String.valueOf(svc.getPackageManager().getApplicationLabel(ai));
            return label == null || label.trim().isEmpty() ? pkg : label;
        } catch (Exception e) {
            return pkg;
        }
    }

    /** Apps by launcher intent, so no QUERY_ALL_PACKAGES permission is needed. */
    String resolveApp(String name) {
        if (name == null || name.trim().isEmpty()) return null;
        String q = TextNorm.norm(name);
        Intent launcher = new Intent(Intent.ACTION_MAIN);
        launcher.addCategory(Intent.CATEGORY_LAUNCHER);
        java.util.List<android.content.pm.ResolveInfo> apps =
                svc.getPackageManager().queryIntentActivities(launcher, 0);
        for (android.content.pm.ResolveInfo ri : apps) {
            String label = String.valueOf(ri.loadLabel(svc.getPackageManager()));
            if (TextNorm.norm(label).equals(q)) return ri.activityInfo.packageName;
        }
        for (android.content.pm.ResolveInfo ri : apps) {
            String label = String.valueOf(ri.loadLabel(svc.getPackageManager()));
            if (TextNorm.norm(label).contains(q)) return ri.activityInfo.packageName;
        }
        for (android.content.pm.ResolveInfo ri : apps) {
            if (ri.activityInfo.packageName.toLowerCase().contains(q)) return ri.activityInfo.packageName;
        }
        return null;
    }
}
