package eg.mosaed.agent;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * The rails. Everything here is enforced on the phone, after the model has spoken, so a
 * wrong or manipulated model answer still cannot make the app touch money, send a message
 * or delete something without a human tap.
 *
 * Three tiers:
 *   BLOCKED   - banks and payment apps. The task stops, always, no approval offered.
 *   SENSITIVE - app stores, package installers, system settings. Every single step needs
 *               his tap, so nothing installs or changes a setting quietly.
 *   normal    - everything else, with the money/send/delete word gate on top.
 *
 * Pure Java on purpose: it is unit-tested on a normal computer (see app/src/test).
 */
public final class SafetyPolicy {

    private SafetyPolicy() {}

    /** Refused outright. No approval can unlock these. */
    public static final List<String> BLOCKED_PACKAGES_EXACT = Arrays.asList(
            "com.google.android.apps.walletnfcrel",
            "com.paypal.android.p2pmobile",
            "com.eg.android.AlipayGphone",
            "com.instapay.app",
            "com.fawry.fawrypay",
            "com.mastercard.mobile.cards",
            "com.visa.android.app"
    );

    /** Package-name fragments that mean "money". Errs on the side of refusing. */
    public static final List<String> BLOCKED_FRAGMENTS = Arrays.asList(
            "bank", "wallet", "pay", "fawry", "instapay", "mada", "sadad", "stcpay",
            "visa", "mastercard", "swift", "cash", "bourse", "tadawul"
    );

    /** Not forbidden, but every step inside needs a tap. */
    public static final List<String> SENSITIVE_PACKAGES = Arrays.asList(
            "com.android.vending",                       // Play Store (purchases)
            "com.google.android.feedback",
            "com.android.packageinstaller",              // installing an APK
            "com.google.android.packageinstaller",
            "com.android.permissioncontroller",
            "com.google.android.permissioncontroller",
            "com.android.settings",                      // changing phone settings
            "com.google.android.settings"
    );

    /** Words that mean the next step spends money, sends something, or deletes something. */
    public static final List<String> SENSITIVE_WORDS = Arrays.asList(
            "دفع", "ادفع", "أدفع", "شراء", "اشتري", "أشتري", "تحويل", "حوّل", "حول",
            "فلوس", "رصيد", "بطاقة", "كارت", "فيزا", "محفظة", "فودافون كاش", "كاش",
            "ارسال", "إرسال", "ابعت", "أبعت", "ابعث", "رسالة", "مسج", "واتساب",
            "امسح", "احذف", "حذف", "الغي", "ألغي", "اشترك", "باقة", "تمويل", "قرض",
            "موافق", "تأكيد", "تاكيد", "متابعة", "متابعه", "تثبيت", "منح", "سماح",
            "pay", "payment", "purchase", "buy", "checkout", "transfer", "send",
            "delete", "remove", "subscribe", "unsubscribe", "wallet", "balance",
            "invoice", "donate", "confirm", "install", "uninstall", "grant", "allow",
            "publish", "share", "post", "call"
    );

    public static boolean isBlockedPackage(String pkg) {
        return isBlockedPackage(pkg, "");
    }

    /** pkg is the app in front of him; extra is his own list, comma or space separated. */
    public static boolean isBlockedPackage(String pkg, String extra) {
        if (pkg == null) return false;
        String p = pkg.trim().toLowerCase(Locale.ROOT);
        if (p.isEmpty()) return false;
        for (String exact : BLOCKED_PACKAGES_EXACT) {
            if (p.equals(exact.toLowerCase(Locale.ROOT))) return true;
        }
        for (String frag : BLOCKED_FRAGMENTS) {
            if (p.contains(frag)) return true;
        }
        if (extra != null) {
            for (String item : extra.split("[,;\\s]+")) {
                String e = item.trim().toLowerCase(Locale.ROOT);
                if (!e.isEmpty() && (p.equals(e) || p.contains(e))) return true;
            }
        }
        return false;
    }

    public static boolean isSensitivePackage(String pkg) {
        if (pkg == null) return false;
        String p = pkg.trim().toLowerCase(Locale.ROOT);
        for (String s : SENSITIVE_PACKAGES) {
            if (p.equals(s)) return true;
        }
        return false;
    }

    public static String blockedReason(String pkg) {
        return "التطبيق " + pkg + " محظور في مساعد (بنك أو دفع). مش هلمس الشاشة دي.";
    }

    public static String sensitiveReason(String pkg) {
        return "إنت جوه " + pkg + " (متجر أو إعدادات). كل خطوة هنا محتاجة موافقتك.";
    }

    public static boolean looksSensitive(String text) {
        if (text == null) return false;
        String t = text.toLowerCase(Locale.ROOT);
        for (String w : SENSITIVE_WORDS) {
            if (t.contains(w.toLowerCase(Locale.ROOT))) return true;
        }
        return false;
    }

    /**
     * Returns the sentence to show before asking for a tap, or null when the step is safe.
     * The command he said is checked too, so "ابعت رسالة" needs approval even if the model
     * decides the first step is just "open the app".
     */
    public static String confirmationNeeded(Action a, String command, String screen) {
        if (a == null) return null;
        if (looksSensitive(command)) {
            return "الأمر فيه " + firstWord(command) + "، وده بيلزمه موافقتك قبل أي خطوة.";
        }
        if (looksSensitive(a.targetWords())) {
            return "الخطوة الجاية: " + a + " — ودي ممكن تدفع أو تبعت أو تمسح.";
        }
        if (screen != null && Action.TAP_TEXT.equals(a.type) && looksSensitive(a.text)) {
            return "هتضغط على " + a.text + " ودي كلمة حساسة.";
        }
        return null;
    }

    private static String firstWord(String s) {
        String[] parts = s.trim().split("\\s+");
        for (String w : parts) {
            if (looksSensitive(w)) return w;
        }
        return "دفع أو إرسال";
    }
}
