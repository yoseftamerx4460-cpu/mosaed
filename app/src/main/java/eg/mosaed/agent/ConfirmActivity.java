package eg.mosaed.agent;

import android.app.Activity;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;

/** Shown only when a step could spend money, send something, or delete something. */
public class ConfirmActivity extends Activity {

    static final String EXTRA_TEXT = "text";

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_confirm);
        String text = getIntent() == null ? "" : String.valueOf(getIntent().getStringExtra(EXTRA_TEXT));
        ((TextView) findViewById(R.id.confirmText)).setText(text);

        findViewById(R.id.btnYes).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                AgentService.deliverApproval(true);
                finish();
            }
        });
        findViewById(R.id.btnNo).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                AgentService.deliverApproval(false);
                finish();
            }
        });
    }

    @Override public void onBackPressed() {
        AgentService.deliverApproval(false);
        super.onBackPressed();
    }
}
