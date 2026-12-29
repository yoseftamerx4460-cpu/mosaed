package eg.mosaed.agent;

import android.app.Activity;
import android.os.Bundle;
import android.view.ViewGroup;
import android.widget.ScrollView;
import android.widget.TextView;

/** The local log, readable by him. Long-press to clear. */
public class LogActivity extends Activity {

    private TextView view;

    @Override protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(MainActivity.wrap(base));
    }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        ScrollView scroll = new ScrollView(this);
        view = new TextView(this);
        view.setTextSize(11);
        view.setPadding(24, 24, 24, 24);
        view.setText(ActionLog.readAll(this));
        view.setOnLongClickListener(new android.view.View.OnLongClickListener() {
            @Override public boolean onLongClick(android.view.View v) {
                ActionLog.clear(LogActivity.this);
                view.setText(ActionLog.readAll(LogActivity.this));
                return true;
            }
        });
        scroll.addView(view, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        setContentView(scroll);
    }
}
