package eg.mosaed.agent;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.provider.Settings;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Locale;

/** The trigger. Nothing runs until he taps something here, and the microphone closes itself. */
public class MainActivity extends Activity implements AgentService.Listener {

    static final String EXTRA_VOICE = "voice";
    private static final int REQ_VOICE_DIALOG = 101;
    private static final int REQ_MIC = 102;

    private TextView status;
    private TextView preview;
    private TextView cpuLine;
    private TextView banner;
    private EditText command;
    private EditText endpoint;
    private EditText token;
    private EditText extraBlocked;
    private CheckBox wifiOnly;
    private Button btnStopListening;
    private Prefs prefs;

    private SpeechRecognizer recognizer;
    private boolean listening;
    private boolean waitingForPermission;

    @Override protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(wrap(base));
    }

    /** Per-app language: English by default, Arabic on the switch. */
    static android.content.Context wrap(android.content.Context base) {
        String lang = base.getSharedPreferences("mosaed", MODE_PRIVATE).getString("lang", "en");
        java.util.Locale locale = new java.util.Locale("ar".equals(lang) ? "ar" : "en");
        java.util.Locale.setDefault(locale);
        android.content.res.Configuration c =
                new android.content.res.Configuration(base.getResources().getConfiguration());
        c.setLocale(locale);
        c.setLayoutDirection(locale);
        return base.createConfigurationContext(c);
    }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_main);
        prefs = Prefs.get(this);

        status = (TextView) findViewById(R.id.status);
        preview = (TextView) findViewById(R.id.preview);
        cpuLine = (TextView) findViewById(R.id.cpuLine);
        banner = (TextView) findViewById(R.id.listeningBanner);
        btnStopListening = (Button) findViewById(R.id.btnStopListening);
        command = (EditText) findViewById(R.id.command);
        endpoint = (EditText) findViewById(R.id.endpoint);
        token = (EditText) findViewById(R.id.token);
        extraBlocked = (EditText) findViewById(R.id.extraBlocked);
        wifiOnly = (CheckBox) findViewById(R.id.wifiOnly);

        endpoint.setText(prefs.endpoint());
        token.setText(prefs.token());
        wifiOnly.setChecked(prefs.wifiOnly());
        extraBlocked.setText(prefs.extraBlocked());

        findViewById(R.id.btnAccess).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
            }
        });
        findViewById(R.id.btnVoice).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { startVoice(); }
        });
        btnStopListening.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { stopListening("وقفت السماع"); }
        });
        findViewById(R.id.btnRun).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { run(command.getText().toString()); }
        });
        findViewById(R.id.btnStop).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { stop(); }
        });
        findViewById(R.id.btnSave).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                prefs.setEndpoint(endpoint.getText().toString());
                prefs.setToken(token.getText().toString());
                prefs.setWifiOnly(wifiOnly.isChecked());
                prefs.setExtraBlocked(extraBlocked.getText().toString());
                Toast.makeText(MainActivity.this, "الإعدادات اتحفظت", Toast.LENGTH_SHORT).show();
            }
        });
        findViewById(R.id.btnLog).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { startActivity(new Intent(MainActivity.this, LogActivity.class)); }
        });
        findViewById(R.id.btnLang).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                boolean arabicNow = "ar".equals(prefs.lang());
                prefs.setLang(arabicNow ? "en" : "ar");
                recreate();
            }
        });

        if (getIntent() != null && getIntent().getBooleanExtra(EXTRA_VOICE, false)) startVoice();
    }

    @Override protected void onResume() {
        super.onResume();
        AgentService.setListener(this);
        refreshStatus();
    }

    @Override protected void onPause() {
        // The microphone never outlives the screen he is looking at.
        stopListening(null);
        AgentService.setListener(null);
        super.onPause();
    }

    @Override protected void onDestroy() {
        destroyRecognizer();
        super.onDestroy();
    }

    @Override public void onStatus(final String text) {
        runOnUiThread(new Runnable() {
            @Override public void run() {
                if (status != null) status.setText(text);
            }
        });
    }

    @Override public void onCpu(final long millis) {
        runOnUiThread(new Runnable() {
            @Override public void run() {
                if (cpuLine != null) {
                    cpuLine.setText("استهلاك المعالج في المهمة: " + millis + " مللي ثانية");
                    cpuLine.setVisibility(View.VISIBLE);
                }
            }
        });
    }

    private void refreshStatus() {
        boolean on = accessibilityEnabled();
        status.setText(on ? getString(R.string.status_ready) : getString(R.string.status_no_service));
        if (cpuLine != null) { cpuLine.setText(""); cpuLine.setVisibility(View.GONE); }
        preview.setText("");
    }

    // ------------------------------------------------------------ voice

    private void startVoice() {
        if (!accessibilityEnabled()) {
            Toast.makeText(this, R.string.permission_needed, Toast.LENGTH_LONG).show();
            startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
            return;
        }
        VoicePlan.Path path = VoicePlan.decide(
                Voice.hasSystemRecognizer(this), Voice.hasInAppRecognizer(this));
        Toast.makeText(this, VoicePlan.explanation(path), Toast.LENGTH_SHORT).show();

        if (path == VoicePlan.Path.SYSTEM_DIALOG) {
            try {
                startActivityForResult(Voice.dialogIntent(), REQ_VOICE_DIALOG);
                return;
            } catch (Exception e) {
                // fall through to the in-app path
            }
        }
        if (path == VoicePlan.Path.IN_APP || Voice.hasInAppRecognizer(this)) {
            if (!hasMicPermission()) {
                waitingForPermission = true;
                requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, REQ_MIC);
                return;
            }
            startInAppListening();
            return;
        }
        fallBackToTyping();
    }

    private boolean hasMicPermission() {
        return checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED;
    }

    @Override public void onRequestPermissionsResult(int req, String[] perms, int[] granted) {
        super.onRequestPermissionsResult(req, perms, granted);
        if (req != REQ_MIC) return;
        waitingForPermission = false;
        if (granted.length > 0 && granted[0] == PackageManager.PERMISSION_GRANTED) {
            startInAppListening();
        } else {
            fallBackToTyping();
        }
    }

    private void startInAppListening() {
        destroyRecognizer();
        try {
            recognizer = SpeechRecognizer.createSpeechRecognizer(this);
        } catch (Exception e) {
            fallBackToTyping();
            return;
        }
        recognizer.setRecognitionListener(new RecognitionListener() {
            @Override public void onReadyForSpeech(Bundle params) { }
            @Override public void onBeginningOfSpeech() { }
            @Override public void onRmsChanged(float rmsdB) { }
            @Override public void onBufferReceived(byte[] buffer) { }
            @Override public void onEndOfSpeech() { }
            @Override public void onPartialResults(Bundle partial) { }
            @Override public void onEvent(int type, Bundle params) { }

            @Override public void onError(int error) {
                stopListening(null);
                if (error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) {
                    fallBackToTyping();
                } else {
                    fallBackToTyping();
                }
            }

            @Override public void onResults(Bundle results) {
                ArrayList<String> said = results == null ? null
                        : results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                stopListening(null);
                if (said == null || said.isEmpty() || said.get(0).trim().isEmpty()) {
                    fallBackToTyping();
                    return;
                }
                command.setText(said.get(0));
                run(said.get(0));
            }
        });

        Intent i = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE, Voice.LANGUAGE);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, Voice.LANGUAGE);
        i.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false);
        i.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1);
        try {
            recognizer.startListening(i);
            listening = true;
            showListening(true);
        } catch (Exception e) {
            stopListening(null);
            fallBackToTyping();
        }
    }

    private void stopListening(String message) {
        if (recognizer != null) {
            try { recognizer.stopListening(); } catch (Exception ignored) { }
            try { recognizer.cancel(); } catch (Exception ignored) { }
        }
        destroyRecognizer();
        listening = false;
        showListening(false);
        if (message != null) status.setText(message);
    }

    private void destroyRecognizer() {
        if (recognizer != null) {
            try { recognizer.destroy(); } catch (Exception ignored) { }
            recognizer = null;
        }
    }

    private void showListening(boolean on) {
        banner.setVisibility(on ? View.VISIBLE : View.GONE);
        btnStopListening.setVisibility(on ? View.VISIBLE : View.GONE);
    }

    private void fallBackToTyping() {
        stopListening(null);
        Toast.makeText(this, R.string.type_instead, Toast.LENGTH_LONG).show();
        command.requestFocus();
    }

    @Override protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req != REQ_VOICE_DIALOG) return;
        if (res != RESULT_OK || data == null) {
            fallBackToTyping();
            return;
        }
        ArrayList<String> results = data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
        if (results == null || results.isEmpty() || results.get(0).trim().isEmpty()) {
            fallBackToTyping();
            return;
        }
        String said = results.get(0);
        command.setText(said);
        run(said);
    }

    // ------------------------------------------------------------ tasks

    private void stop() {
        Intent i = new Intent(this, AgentService.class);
        i.setAction(AgentService.ACTION_STOP);
        startService(i);
        status.setText("وقفت");
    }

    private void run(String cmd) {
        String c = cmd == null ? "" : cmd.trim();
        if (c.isEmpty()) { Toast.makeText(this, "اكتب الأمر الأول", Toast.LENGTH_SHORT).show(); return; }
        if (!accessibilityEnabled()) {
            Toast.makeText(this, R.string.permission_needed, Toast.LENGTH_LONG).show();
            startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
            return;
        }
        status.setText("بدأت: " + c);
        if (cpuLine != null) { cpuLine.setText(""); cpuLine.setVisibility(View.GONE); }
        Intent i = new Intent(this, AgentService.class);
        i.setAction(AgentService.ACTION_COMMAND);
        i.putExtra(AgentService.EXTRA_COMMAND, c);
        startService(i);
    }

    private boolean accessibilityEnabled() {
        String flat = Settings.Secure.getString(getContentResolver(), Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        if (flat == null) return false;
        String a = getPackageName() + "/" + AgentService.class.getName();
        String b = getPackageName() + "/.AgentService";
        return flat.contains(a) || flat.contains(b);
    }
}
