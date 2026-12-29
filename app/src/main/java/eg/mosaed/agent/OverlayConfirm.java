package eg.mosaed.agent;

import android.content.Context;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * The confirmation window. Drawn over the target app with TYPE_ACCESSIBILITY_OVERLAY, so the
 * app he is confirming about stays where it is and nothing extra is granted to us.
 *
 * Touch only, ignores touches that pass through another window, and denies itself after 30
 * seconds. That 30 second timeout is the only timer in the whole app, and it exists only while
 * a confirmation is on screen.
 */
final class OverlayConfirm {

    static final long VALID_MS = 30_000;

    interface Result { void onResult(boolean approved); }

    /** The window that is on screen right now, if any, so it can be taken down from outside. */
    private static WindowManager currentWm;
    private static View currentView;
    private static Runnable currentDeny;

    private OverlayConfirm() {}

    /** Called when a task ends or the service dies: nothing may outlive the task on his screen. */
    static void dismissNow() {
        Runnable deny = currentDeny;
        currentDeny = null;
        if (deny != null) deny.run();
    }

    static void show(final Context ctx, final WindowManager wm, final String title,
                     final String body, final Result cb) {
        final LinearLayout root = new LinearLayout(ctx);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(36, 30, 36, 30);
        root.setBackgroundColor(Color.parseColor("#F2121212"));
        root.setFilterTouchesWhenObscured(true);

        TextView t = new TextView(ctx);
        t.setText(title);
        t.setTextColor(Color.WHITE);
        t.setTextSize(18);
        t.setGravity(Gravity.START);

        TextView b = new TextView(ctx);
        b.setText(body);
        b.setTextColor(Color.WHITE);
        b.setTextSize(15);
        b.setPadding(0, 18, 0, 26);

        Button yes = new Button(ctx);
        yes.setText(R.string.confirm_yes);
        yes.setFilterTouchesWhenObscured(true);

        Button no = new Button(ctx);
        no.setText(R.string.confirm_no);
        no.setFilterTouchesWhenObscured(true);

        root.addView(t);
        root.addView(b);
        root.addView(yes);
        root.addView(no);

        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.BOTTOM;
        lp.y = 60;

        final Handler handler = new Handler(Looper.getMainLooper());
        final boolean[] done = new boolean[]{false};

        try {
            dismissNow();                 // never two confirmations stacked
            wm.addView(root, lp);
            currentWm = wm;
            currentView = root;
        } catch (Exception e) {
            cb.onResult(false);
            return;
        }

        final Runnable finish = new Runnable() {
            @Override public void run() {
                handler.removeCallbacksAndMessages(null);
            }
        };

        final Runnable deny = new Runnable() {
            @Override public void run() {
                if (done[0]) return;
                done[0] = true;
                currentDeny = null;
                try { wm.removeView(root); } catch (Exception ignored) { }
                finish.run();
                cb.onResult(false);
            }
        };
        currentDeny = deny;
        handler.postDelayed(deny, VALID_MS);

        yes.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (done[0]) return;
                done[0] = true;
                currentDeny = null;
                handler.removeCallbacks(deny);
                try { wm.removeView(root); } catch (Exception ignored) { }
                finish.run();
                cb.onResult(true);
            }
        });
        no.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (done[0]) return;
                done[0] = true;
                currentDeny = null;
                handler.removeCallbacks(deny);
                try { wm.removeView(root); } catch (Exception ignored) { }
                finish.run();
                cb.onResult(false);
            }
        });
    }
}
