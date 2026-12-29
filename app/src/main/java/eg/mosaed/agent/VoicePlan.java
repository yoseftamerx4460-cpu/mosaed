package eg.mosaed.agent;

/**
 * Which way to get his voice, decided before anything opens the microphone.
 *
 * The phone this runs on is Android 12 Go: the Google app may not be installed, and an
 * Arabic model may not be downloaded. So voice is never the only way in - when there is no
 * recogniser at all, the app says so and puts the cursor in the text box instead of failing.
 *
 * Pure Java, so every combination is unit-tested off the phone.
 */
public final class VoicePlan {

    public enum Path {
        /** The system's own speech dialog (no microphone permission needed by us). */
        SYSTEM_DIALOG,
        /** A recogniser exists but has no dialog: listen in-app, one utterance. */
        IN_APP,
        /** Nothing to listen with: type the command. */
        TYPE_ONLY
    }

    private VoicePlan() {}

    public static Path decide(boolean systemRecognizer, boolean inAppRecognizer) {
        if (systemRecognizer) return Path.SYSTEM_DIALOG;
        if (inAppRecognizer) return Path.IN_APP;
        return Path.TYPE_ONLY;
    }

    public static String explanation(Path path) {
        switch (path) {
            case SYSTEM_DIALOG:
                return "هفتح برنامج الصوت بتاع التليفون. اتكلم عادي.";
            case IN_APP:
                return "بسمعك من جوه التطبيق. اتكلم مرة واحدة.";
            default:
                return "مفيش تعرّف صوت عربي على التليفون. اكتب الأمر في الخانة وهنفذه.";
        }
    }
}
