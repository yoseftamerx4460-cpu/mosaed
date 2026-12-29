package eg.mosaed.agent;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.provider.Settings;
import android.speech.RecognizerIntent;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;

/** The trigger. Nothing runs until he taps something here. */
public class MainActivity extends Activity implements AgentService.Listener {

    static final String EXTRA_VOICE = "voice";
    private static final int REQ_VOICE = 101;

    private TextView status;
    private TextView preview;
    private EditText command;
    private EditText endpoint;
    private EditText token;
    private CheckBox wifiOnly;
    private EditText extraBlocked;
    private Prefs prefs;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_main);
        prefs = Prefs.get(this);

        status = (TextView) findViewById(R.id.status);
        preview = (TextView) findViewById(R.id.preview);
        command = (EditText) findViewById(R.id.command);
        endpoint = (EditText) findViewById(R.id.endpoint);
        token = (EditText) findViewById(R.id.token);
        wifiOnly = (CheckBox) findViewById(R.id.wifiOnly);
        extraBlocked = (EditText) findViewById(R.id.extraBlocked);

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
            @Override public void onClick(View v) { listen(); }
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
                Toast.makeText(MainActivity.this, "اتحفظ", Toast.LENGTH_SHORT).show();
            }
        });
        findViewById(R.id.btnLog).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { startActivity(new Intent(MainActivity.this, LogActivity.class)); }
        });

        if (getIntent() != null && getIntent().getBooleanExtra(EXTRA_VOICE, false)) listen();
    }

    @Override protected void onResume() {
        super.onResume();
        AgentService.setListener(this);
        refreshStatus();
    }

    @Override protected void onPause() {
        AgentService.setListener(null);
        super.onPause();
    }

    @Override public void onStatus(final String text) {
        runOnUiThread(new Runnable() {
            @Override public void run() {
                if (status != null) status.setText(text);
            }
        });
    }

    private void refreshStatus() {
        boolean on = accessibilityEnabled();
        status.setText(on ? getString(R.string.status_ready) : getString(R.string.status_no_service));
        preview.setText("");
    }

    private void stop() {
        Intent i = new Intent(this, AgentService.class);
        i.setAction(AgentService.ACTION_STOP);
        startService(i);
        status.setText("وقفت");
    }

    private void listen() {
        if (!accessibilityEnabled()) {
            Toast.makeText(this, R.string.permission_needed, Toast.LENGTH_LONG).show();
            startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
            return;
        }
        Intent i = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ar-EG");
        i.putExtra(RecognizerIntent.EXTRA_PROMPT, "اتكلم…");
        try {
            startActivityForResult(i, REQ_VOICE);
        } catch (Exception e) {
            Toast.makeText(this, "مفيش برنامج صوت على الجهاز", Toast.LENGTH_LONG).show();
        }
    }

    private void run(String cmd) {
        String c = cmd == null ? "" : cmd.trim();
        if (c.isEmpty()) { Toast.makeText(this, "اكتب أمر الأول", Toast.LENGTH_SHORT).show(); return; }
        if (!accessibilityEnabled()) {
            Toast.makeText(this, R.string.permission_needed, Toast.LENGTH_LONG).show();
            startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
            return;
        }
        status.setText("بدأت: " + c);
        Intent i = new Intent(this, AgentService.class);
        i.setAction(AgentService.ACTION_COMMAND);
        i.putExtra(AgentService.EXTRA_COMMAND, c);
        startService(i);
    }

    @Override protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req != REQ_VOICE || res != RESULT_OK || data == null) return;
        ArrayList<String> results = data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
        if (results == null || results.isEmpty()) return;
        String said = results.get(0);
        command.setText(said);
        run(said);
    }

    private boolean accessibilityEnabled() {
        String flat = Settings.Secure.getString(getContentResolver(), Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        if (flat == null) return false;
        String a = getPackageName() + "/" + AgentService.class.getName();
        String b = getPackageName() + "/.AgentService";
        return flat.contains(a) || flat.contains(b);
    }
}
