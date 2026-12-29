package eg.mosaed.agent;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.AccessibilityServiceInfo;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/**
 * The agent loop.
 *
 * Battery: no wake word, no timers, no receivers. Accessibility events are subscribed only
 * while a task runs and dropped the moment it ends; the foreground notification exists only
 * during a task; the service is START_NOT_STICKY. The one timer in the app is the 30 second
 * confirmation window, and it only runs while a confirmation is on screen.
 *
 * Safety: every action - local or from the model - goes through Gate.execute, which is the
 * only place that can touch another app.
 */
public class AgentService extends AccessibilityService {

    public static final String ACTION_COMMAND = "eg.mosaed.agent.COMMAND";
    public static final String EXTRA_COMMAND = "command";
    public static final String ACTION_STOP = "eg.mosaed.agent.STOP";

    private static final String CHANNEL_ID = "task";
    private static final int NOTIFICATION_ID = 42;
    private static final int MAX_STEPS = 8;
    private static final long MAX_TASK_MS = TaskClock.MAX_TASK_MS;
    private static final int HISTORY_LEN = 4;

    public interface Listener {
        void onStatus(String text);
        /** Diagnostic only, so the main line stays a sentence he can read. */
        default void onCpu(long millis) { }
    }

    private static volatile AgentService instance;
    private static volatile Listener listener;

    public static void setListener(Listener l) { listener = l; }
    public static boolean isConnected() { return instance != null; }

    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private volatile boolean taskActive;
    private volatile boolean cancelled;
    private volatile long confirmMs;
    private volatile CountDownLatch overlayLatch;
    private volatile Boolean overlayAnswer;
    private Gate gate;

    // ---------------------------------------------------------------- lifecycle

    @Override protected void onServiceConnected() {
        super.onServiceConnected();
        setEventSubscription(false);
        instance = this;
        gate = new Gate(this, new Gate.Approver() {
            @Override public boolean ask(String title, String body) { return askOverlay(title, body); }
        });
        ActionLog.append(this, "service", "ready", "", "connected, events off", 0);
        publish(L10n.t("ready"));
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent event) {
        // We subscribe only during a task, and only so the node cache stays fresh. Nothing here.
    }

    @Override public void onInterrupt() { }

    @Override public void onDestroy() {
        OverlayConfirm.dismissNow();
        instance = null;
        worker.shutdownNow();
        super.onDestroy();
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && ACTION_STOP.equals(intent.getAction())) {
            cancelled = true;
            ActionLog.append(this, "task", "stop", "", "he pressed stop", 0);
            publish(L10n.t("stopped"));
            return START_NOT_STICKY;
        }
        if (intent != null && ACTION_COMMAND.equals(intent.getAction())) {
            String command = intent.getStringExtra(EXTRA_COMMAND);
            if (command != null && !command.trim().isEmpty()) startTask(command.trim());
        }
        return START_NOT_STICKY;
    }

    /** Subscribed only while a task is running. Zero events when idle. */
    private void setEventSubscription(boolean on) {
        AccessibilityServiceInfo info = getServiceInfo();
        if (info == null) return;
        info.eventTypes = on
                ? (AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED | AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED)
                : 0;
        info.feedbackType = AccessibilityServiceInfo.FEEDBACK_GENERIC;
        info.flags = 0;
        info.notificationTimeout = 100;
        setServiceInfo(info);
    }

    // ---------------------------------------------------------------- task

    private void startTask(final String command) {
        if (taskActive) { publish(L10n.t("task_running")); return; }
        taskActive = true;
        cancelled = false;
        confirmMs = 0;
        setEventSubscription(true);
        showRunningNotification(command);
        worker.execute(new Runnable() {
            @Override public void run() {
                try {
                    runTask(command);
                } finally {
                    finishTask();
                }
            }
        });
    }

    private void finishTask() {
        OverlayConfirm.dismissNow();
        taskActive = false;
        setEventSubscription(false);
        try { stopForeground(true); } catch (Exception ignored) { }
        NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm != null) nm.cancel(NOTIFICATION_ID);
    }

    private void runTask(String command) {
        long cpuStart = CpuMeter.selfCpuMs();
        String outcome;
        try {
            Prefs prefs = Prefs.get(this);
            L10n.setLang(prefs.lang());
            Scope scope = scopeFor(command);
            ActionLog.append(this, "task", "scope", command, scope.describe(), 0);
            outcome = dispatch(command, scope, prefs);
        } catch (Exception e) {
            outcome = L10n.t("failed", e.getMessage());
        }
        long used = cpuStart < 0 ? -1 : CpuMeter.selfCpuMs() - cpuStart;
        ActionLog.append(this, "task", "end", command, outcome, used);
        publish(outcome);
        Listener l = listener;
        if (l != null && used >= 0) l.onCpu(used);
        Tts.speak(this, outcome);
    }

    /** Three intents, and nothing invented: app, website, or a search inside an app. */
    private String dispatch(String command, Scope scope, Prefs prefs) throws Exception {
        Action local = LocalRules.decide(command);
        if (local != null) {
            Gate.Outcome o = gate.execute(local, scope, prefs.extraBlocked());
            ActionLog.append(this, "local", local.type, local.targetWords(), o.status + " " + o.detail, 0);
            return o.detail.isEmpty() ? o.status : o.detail;
        }
        Router.Route route = Router.decide(command);
        ActionLog.append(this, "route", route.kind.name(), route.target + " " + route.query, "", 0);
        switch (route.kind) {
            case OPEN_APP: {
                if (gate.resolveApp(route.target) == null) return L10n.t("no_app", route.target);
                Gate.Outcome o = gate.execute(Action.openApp(route.target), scope, prefs.extraBlocked());
                return o.detail.isEmpty() ? o.status : o.detail;
            }
            case OPEN_URL: {
                Gate.Outcome o = gate.execute(Action.openUrl(route.target), scope, prefs.extraBlocked());
                return o.detail.isEmpty() ? o.status : o.detail;
            }
            case SEARCH_IN_APP: {
                if (prefs.endpoint().isEmpty()) return L10n.t("search_needs_server");
                String appName = route.app.isEmpty() ? "يوتيوب" : route.app;
                Gate.Outcome opened = gate.execute(Action.openApp(appName), scope, prefs.extraBlocked());
                ActionLog.append(this, "open", Action.OPEN_APP, appName, opened.status + " " + opened.detail, 0);
                sleep(1500);
                return runModelLoop(command, scope, prefs);
            }
            default:
                return L10n.t("not_understood");
        }
    }

    /** The allowlist comes from his words alone. */
    private Scope scopeFor(String command) {
        Set<String> named = new LinkedHashSet<>();
        Router.Route route = Router.decide(command);
        String appName = "";
        if (route.kind == Router.Kind.OPEN_APP) appName = route.target;
        if (route.kind == Router.Kind.SEARCH_IN_APP) appName = route.app.isEmpty() ? "يوتيوب" : route.app;
        if (!appName.isEmpty()) {
            String pkg = gate.resolveApp(appName);
            if (pkg != null) named.add(pkg);
        }
        return Scope.fromCommand(command, named);
    }

    private String runModelLoop(String command, Scope scope, Prefs prefs) throws Exception {
        if (prefs.endpoint().isEmpty()) {
            return L10n.t("no_server");
        }
        if (prefs.wifiOnly() && !onWifi()) {
            return L10n.t("wifi_only");
        }

        String taskId = UUID.randomUUID().toString();
        long started = SystemClock.elapsedRealtime();
        List<String> history = new ArrayList<>();
        String lastKey = "";
        int repeats = 0;
        int seq = 0;
        String last = L10n.t("gave_up");

        // Plan first: the scope and, if needed, one researched fact - before any screen leaves.
        try {
            String planBody = Backend.plan(prefs, command);
            String digest = MiniJson.str(MiniJson.parseObject(planBody), "digest");
            if (!digest.isEmpty()) {
                ActionLog.append(this, "plan", "lookup", command, digest, 0);
                publish(L10n.t("searching"));
            }
        } catch (Exception e) {
            ActionLog.append(this, "plan", "skip", command, "plan failed: " + e.getMessage(), 0);
        }

        for (int step = 0; step < MAX_STEPS; step++) {
            if (stopped(started)) return "وقفت";
            ScreenModel.Snapshot s = ScreenModel.read(this);
            if (s.pkg.isEmpty()) return L10n.t("cant_read_screen");
            if (s.pkg.equals(getPackageName())) return L10n.t("own_screen");
            if (SafetyPolicy.isBlockedPackage(s.pkg, prefs.extraBlocked())) {
                return SafetyPolicy.blockedReason(s.pkg);
            }
            if (s.truncated) publish(L10n.t("screen_truncated"));

            seq++;
            String body = Backend.act(prefs, taskId, seq, s.hash, command, history, s.text);
            ActionParser.Reply reply = ActionParser.parseReply(body);

            if (reply.seq != seq || !reply.screenHash.equals(s.hash)) {
                ActionLog.append(this, "model", "stale", "", "seq/hash mismatch", 0);
                return L10n.t("model_stale_reply");
            }
            Action a = reply.action;
            if (a.id >= 0 && !s.hasLabel(a.id, a.label)) {
                ActionLog.append(this, "model", a.type, a.targetWords(), "label mismatch", 0);
                return L10n.t("model_bad_node");
            }

            Gate.Outcome o = gate.execute(a, scope, prefs.extraBlocked());
            String key = s.hash + "|" + a.type + "|" + a.label;
            repeats = (key.equals(lastKey) && "no_effect".equals(o.status)) ? repeats + 1 : 0;
            lastKey = key;

            history.add(a.type + " " + a.label + " -> " + o.status);
            while (history.size() > HISTORY_LEN) history.remove(0);
            ActionLog.append(this, "step", a.type, a.targetWords(), o.status + " " + o.detail, 0);
            last = o.detail.isEmpty() ? o.status : o.detail;

            if ("blocked".equals(o.status) || "denied".equals(o.status) || "stale".equals(o.status)) break;
            if (repeats >= 1) { last = L10n.t("repeated_no_effect"); break; }
            if (Action.DONE.equals(a.type) || Action.REFUSE.equals(a.type) || Action.SAY.equals(a.type)) break;
            sleep(300);
        }
        return last;
    }

    /** The deadline is 90 seconds of our own work; time spent waiting on his tap does not count. */
    private boolean stopped(long startedAt) {
        if (cancelled) return true;
        return TaskClock.expired(startedAt, SystemClock.elapsedRealtime(), confirmMs);
    }

    // ---------------------------------------------------------------- confirmation

    private boolean askOverlay(String title, String body) {
        overlayAnswer = null;
        overlayLatch = new CountDownLatch(1);
        final long t0 = SystemClock.elapsedRealtime();
        final WindowManager wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        new Handler(Looper.getMainLooper()).post(new Runnable() {
            @Override public void run() {
                OverlayConfirm.show(AgentService.this, wm, title, body, new OverlayConfirm.Result() {
                    @Override public void onResult(boolean approved) {
                        overlayAnswer = approved;
                        CountDownLatch latch = overlayLatch;
                        if (latch != null) latch.countDown();
                    }
                });
            }
        });
        try {
            CountDownLatch latch = overlayLatch;
            if (latch != null) latch.await(OverlayConfirm.VALID_MS + 5000, TimeUnit.MILLISECONDS);
        } catch (InterruptedException ignored) {
            return false;
        } finally {
            confirmMs += SystemClock.elapsedRealtime() - t0;
            if (overlayAnswer == null) OverlayConfirm.dismissNow();   // never leave it hanging
        }
        return Boolean.TRUE.equals(overlayAnswer);
    }

    // ---------------------------------------------------------------- helpers

    private void sleep(int ms) {
        try { Thread.sleep(Math.max(50, Math.min(ms, 3000))); } catch (InterruptedException ignored) { }
    }

    private boolean onWifi() {
        ConnectivityManager cm = (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
        if (cm == null) return false;
        NetworkInfo info = cm.getActiveNetworkInfo();
        return info != null && info.isConnected() && info.getType() == ConnectivityManager.TYPE_WIFI;
    }

    private void publish(String text) {
        Listener l = listener;
        if (l != null) l.onStatus(text);
    }

    private void showRunningNotification(String command) {
        NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel ch = new NotificationChannel(CHANNEL_ID, "مهمة شغالة", NotificationManager.IMPORTANCE_LOW);
            ch.setShowBadge(false);
            ch.enableVibration(false);
            nm.createNotificationChannel(ch);
        }
        Notification.Builder b = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(this, CHANNEL_ID)
                : new Notification.Builder(this);
        b.setSmallIcon(R.drawable.ic_launcher)
                .setContentTitle("مساعد شغال")
                .setContentText(command)
                .setOngoing(true);
        Intent stopIntent = new Intent(this, AgentService.class);
        stopIntent.setAction(ACTION_STOP);
        int piFlags = Build.VERSION.SDK_INT >= 23
                ? PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
                : PendingIntent.FLAG_UPDATE_CURRENT;
        b.addAction(0, "إيقاف", PendingIntent.getService(this, 1, stopIntent, piFlags));
        startForeground(NOTIFICATION_ID, b.build());
    }
}
