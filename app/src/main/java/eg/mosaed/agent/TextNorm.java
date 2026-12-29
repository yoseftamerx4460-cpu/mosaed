package eg.mosaed.agent;

import java.util.Locale;

/**
 * Text handling shared by matching, redaction and the screen budget.
 * Pure Java so every rule here is unit-tested off the phone.
 */
public final class TextNorm {

    private TextNorm() {}

    /** Bidi marks, diacritics and tatweel out; alef/ya/ta-marbuta unified; lower case. */
    public static String norm(String s) {
        if (s == null) return "";
        return s.replaceAll("[\\u200E\\u200F\\u202A-\\u202E\\u2066-\\u2069\\u064B-\\u065F\\u0640]", "")
                .replaceAll("[أإآ]", "ا")
                .replace('ى', 'ي')
                .replace('ة', 'ه')
                .trim()
                .toLowerCase(Locale.ROOT);
    }

    /** Arabic-Indic and Persian digits to ASCII, so ٤٨٣٩٢٠ and 483920 are the same number. */
    public static String asciiDigits(String s) {
        if (s == null) return "";
        StringBuilder b = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c >= '\u0660' && c <= '\u0669') b.append((char) ('0' + (c - '\u0660')));
            else if (c >= '\u06F0' && c <= '\u06F9') b.append((char) ('0' + (c - '\u06F0')));
            else b.append(c);
        }
        return b.toString();
    }

    private static final String[] CODE_WORDS = {
            "كود", "رمز", "تحقق", "تأكيد", "otp", "pin", "code", "verification", "password", "كلمة السر"
    };

    private static boolean codeContext(String context) {
        String ctx = norm(context);
        for (String w : CODE_WORDS) {
            if (ctx.contains(norm(w))) return true;
        }
        return false;
    }

    /** A 4-8 digit run becomes #### when the line is about a code (Arabic-Indic included). */
    public static String redactCodes(String value, String context) {
        if (value == null) return "";
        String ascii = asciiDigits(value);
        if (!codeContext(context)) return ascii;
        return ascii.replaceAll("(?<!\\d)\\d{4,8}(?!\\d)", "####");
    }

    /** True when the value is nothing but a code: the case where the number sits in its own node. */
    public static boolean isBareCode(String value) {
        String ascii = asciiDigits(value == null ? "" : value).trim();
        return ascii.matches("\\d{4,8}");
    }
}
