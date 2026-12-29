package eg.mosaed.agent;

import android.content.Context;
import android.content.Intent;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;

/** Thin wrappers over the two ways Android can hear him. */
final class Voice {

    private Voice() {}

    static final String LANGUAGE = "ar-EG";

    /** The system speech dialog: another app listens and hands back text. */
    static boolean hasSystemRecognizer(Context c) {
        try {
            Intent probe = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
            probe.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
            return probe.resolveActivity(c.getPackageManager()) != null;
        } catch (Exception e) {
            return false;
        }
    }

    /** An in-app recogniser we can drive ourselves, one utterance at a time. */
    static boolean hasInAppRecognizer(Context c) {
        try {
            return SpeechRecognizer.isRecognitionAvailable(c);
        } catch (Exception e) {
            return false;
        }
    }

    static Intent dialogIntent() {
        Intent i = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE, LANGUAGE);
        i.putExtra(RecognizerIntent.EXTRA_PROMPT, "اتكلم…");
        return i;
    }
}
