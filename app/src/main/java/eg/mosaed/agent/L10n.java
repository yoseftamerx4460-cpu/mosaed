package eg.mosaed.agent;

import java.util.HashMap;
import java.util.Map;

/**
 * The words the app says back to him, in both languages, without needing an Android Context
 * (so the pure classes stay pure and testable). The UI labels live in res/values and
 * res/values-ar; this table is only for the sentences the loop and the gate produce.
 *
 * English is the default, Arabic is the switch.
 */
public final class L10n {

    public static final String EN = "en";
    public static final String AR = "ar";

    private static volatile String lang = EN;

    private static final Map<String, String[]> T = new HashMap<>();

    static {
        // key, English, Arabic
        add("ready", "Ready", "جاهز");
        add("stopped", "Stopped", "وقفت");
        add("task_running", "A task is already running", "في مهمة شغالة بالفعل");
        add("searching", "Looking up one fact first", "ببحث عن المعلومة اللي محتاجها الأول");
        add("screen_truncated", "The screen has a lot on it, so I will work from the top of it",
                "الشاشة فيها عناصر كتير، هشتغل على أهمها");
        add("no_server", "No server is set, so commands that need understanding will not work. "
                        + "Add the server address in settings, or use a simple command like: open YouTube",
                "مفيش خادم متظبط، فالأوامر اللي محتاجة فهم مش هتشتغل. حط عنوان الخادم في الإعدادات، "
                        + "أو استخدم أمر بسيط زي: افتح يوتيوب");
        add("wifi_only", "Settings say Wi-Fi only, and Wi-Fi is not connected",
                "الإعدادات بتقول اشتغل على الواي فاي بس، والواي فاي مش متوصل دلوقتي");
        add("cant_read_screen", "I cannot read this screen", "مش قادر أقرا الشاشة");
        add("own_screen", "I will not read Mosaed's own screen. Switch to the other app first.",
                "مش هقرا شاشة مساعد نفسه. روح للتطبيق التاني الأول.");
        add("blocked_package", "%s is blocked in Mosaed (banking or payment). I will not touch it.",
                "%s محظور في مساعد (بنك أو دفع). مش هلمس الشاشة دي.");
        add("no_app", "There is no installed app called %s", "مفيش تطبيق متثبت اسمه %s");
        add("cant_open", "I cannot open %s", "مش عارف أفتح %s");
        add("opened", "Opened %s", "فتحت %s");
        add("opened_url", "Opened the website", "فتحت الموقع");
        add("bad_url", "That does not look like a web address", "ده مش عنوان موقع");
        add("no_element", "I cannot find anything called %s", "مش لاقي حاجة اسمها %s");
        add("not_clickable", "That element cannot be tapped", "العنصر مش قابل للضغط");
        add("click_failed", "Tapping it failed", "الضغط على العنصر فشل");
        add("clicked", "Tapped it", "دوست");
        add("click_no_effect", "I tapped it and the screen did not change", "دوست والشاشة ما اتغيرتش");
        add("no_field", "There is no text field on this screen", "مفيش خانة كتابة ظاهرة على الشاشة");
        add("password_field", "That is a password field, and I will not type in it",
                "دي خانة كلمة سر، ومش هكتب فيها");
        add("type_failed", "Typing into the field failed", "الكتابة في الخانة فشلت");
        add("typed", "Typed it", "كتبت");
        add("type_no_effect", "I typed it and the screen did not change", "كتبت والشاشة ما اتغيرتش");
        add("nothing_to_scroll", "There is nothing to scroll on this screen", "الشاشة دي مفيش فيها حاجة تتنزل");
        add("scrolled", "Scrolled down", "نزلت");
        add("scroll_no_effect", "Scrolling did nothing", "النزول ما عملش حاجة");
        add("went_back", "Went back", "رجعت");
        add("went_home", "Went to the home screen", "روحت للرئيسية");
        add("waited", "Waited", "استنيت");
        add("denied", "Cancelled", "اتلغى");
        add("stale_screen", "The screen changed, so I will not do it", "الشاشة اتغيرت، مش هنفذ");
        add("stale_target", "The target changed, so I will not do it", "الهدف اتغير، مش هنفذ");
        add("unknown_action", "Unknown step, so I stopped", "خطوة مش معروفة، فوقفت");
        add("failed", "Something went wrong: %s", "حصل خطأ: %s");
        add("model_stale_reply", "The reply did not match the screen, so I stopped",
                "الرد مش مطابق للشاشة اللي قدامي، فوقفت");
        add("model_bad_node", "The model pointed at an element that is not on the screen, so I stopped",
                "الموديل أشار لعنصر مش موجود على الشاشة، فوقفت");
        add("repeated_no_effect", "The same step did nothing twice, so I stopped",
                "نفس الخطوة ما عملتش حاجة مرتين، فوقفت");
        add("gave_up", "I could not finish, so I stopped", "مش عارف أكمل، فوقفت");
        add("nothing_to_do", "Nothing to do", "مفيش خطوة");
        add("not_understood", "Mosaed does three things: open an installed app, open a website, "
                        + "or search inside an app for a channel, a video or a song. That command is not one of them.",
                "مساعد بيعمل تلات حاجات بس: يفتح تطبيق متثبت، يفتح موقع، أو يدوّر جوه تطبيق على قناة "
                        + "أو فيديو أو أغنية. الأمر ده مش واحد منهم.");
        add("search_needs_server", "Searching inside an app needs the server, and no server is set yet",
                "البحث جوه تطبيق محتاج الخادم، ومفيش خادم متظبط لسه");
        add("confirm_title", "Confirm", "تأكيد مطلوب");
        add("confirm_open_app", "Open the app %s", "هفتح تطبيق %s");
        add("confirm_tap", "Tap %s in %s", "هدوس على %s في %s");
        add("confirm_type", "Type: %s", "هكتب: %s");
        add("confirm_scroll", "Scroll the screen", "هنزل في الشاشة");
        add("confirm_back", "Go back", "هرجع لورا");
        add("confirm_home", "Go to the home screen", "هروح للشاشة الرئيسية");
        add("cpu_line", "Processor time for that task: %s ms",
                "استهلاك المعالج في المهمة: %s مللي ثانية");
        add("started", "Started: %s", "بدأت: %s");
    }

    private static void add(String key, String en, String ar) {
        T.put(key, new String[]{en, ar});
    }

    private L10n() {}

    public static void setLang(String code) {
        lang = AR.equals(code) ? AR : EN;
    }

    public static String lang() { return lang; }

    public static boolean isArabic() { return AR.equals(lang); }

    public static String t(String key) {
        String[] pair = T.get(key);
        if (pair == null) return key;
        return AR.equals(lang) ? pair[1] : pair[0];
    }

    public static String t(String key, Object arg) {
        return t(key).replaceFirst("%s", java.util.regex.Matcher.quoteReplacement(String.valueOf(arg)));
    }

    public static String t(String key, Object first, Object second) {
        String out = t(key, first);
        return out.replaceFirst("%s", java.util.regex.Matcher.quoteReplacement(String.valueOf(second)));
    }
}
