package eg.mosaed.agent;

import android.content.Context;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;

import java.util.Locale;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/** Speaks the short answer in Arabic. Created per task and shut down at the end. */
final class Tts {

    private Tts() {}

    static void speak(Context context, String text) {
        if (text == null || text.trim().isEmpty()) return;
        final CountDownLatch ready = new CountDownLatch(1);
        TextToSpeech tts = new TextToSpeech(context.getApplicationContext(), new TextToSpeech.OnInitListener() {
            @Override public void onInit(int status) { ready.countDown(); }
        });
        try {
            if (!ready.await(4, TimeUnit.SECONDS)) return;
            tts.setLanguage(new Locale("ar"));
            final CountDownLatch spoken = new CountDownLatch(1);
            tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
                @Override public void onStart(String id) { }
                @Override public void onDone(String id) { spoken.countDown(); }
                @Override public void onError(String id) { spoken.countDown(); }
            });
            tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "mosaed");
            spoken.await(8, TimeUnit.SECONDS);
        } catch (Exception ignored) {
        } finally {
            try { tts.shutdown(); } catch (Exception ignored) { }
        }
    }
}
