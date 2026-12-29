package eg.mosaed.agent;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.AccessibilityServiceInfo;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.PendingIntent;
import android.app.NotificationManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.os.Build;
import android.os.Bundle;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/**
 * The whole agent loop.
 *
 * Battery rules that are true by construction here:
 *  - eventTypes is set to 0, so the system never wakes us for a screen change;
 *  - there is no Handler, no AlarmManager, no JobScheduler and no timer in this app;
 *  - the foreground notification exists only while runTask() is running;
 *  - the screen is read only inside runTask();
 *  - the service returns START_NOT_STICKY, so Android does not restart it.
 */
public class AgentService extends AccessibilityService {

    public static final String ACTION_COMMAND = "eg.mosaed.agent.COMMAND";
    public static final String EXTRA_COMMAND = "command";
    public static final String ACTION_STOP = "eg.mosaed.agent.STOP";

    private static final String CHANNEL_ID = "task";
    private static final int NOTIFICATION_ID = 42;
    private static final int MAX_STEPS = 8;
    private static final long MAX_TASK_MS = 150_000L;

    /** MainActivity listens here so it never has to poll. */
    public interface Listener { void onStatus(String text); }

    private static volatile AgentService instance;
    private static volatile Listener listener;

    public static void setListener(Listener l) { listener = l; }
    public static boolean isConnected() { return instance != null; }

    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private volatile CountDownLatch approvalLatch;
    private volatile Boolean approvalResult;
    private volatile boolean taskActive;
    private volatile boolean cancelled;
    private volatile long taskStartedAt;

    // ---------------------------------------------------------------- lifecycle

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        AccessibilityServiceInfo info = getServiceInfo();
        if (info != null) {
            info.eventTypes = 0;                 // nothing wakes us up
            info.feedbackType = AccessibilityServiceInfo.FEEDBACK_GENERIC;
            info.flags = 0;
            info.notificationTimeout = 100;
            setServiceInfo(info);
        }
        instance = this;
        ActionLog.append(this, "service", "ready", "", "connected, eventTypes=0", 0);
        publish("جاهز");
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent event) { /* we asked for no events */ }

    @Override public void onInterrupt() { }

    @Override public void onDestroy() {
        instance = null;
        worker.shutdownNow();
        super.onDestroy();
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && ACTION_STOP.equals(intent.getAction())) {
            cancelled = true;
            ActionLog.append(this, "task", "stop", "", "he pressed stop", 0);
            publish("وقفت");
            return START_NOT_STICKY;
        }
        if (intent != null && ACTION_COMMAND.equals(intent.getAction())) {
            String command = intent.getStringExtra(EXTRA_COMMAND);
            if (command != null && !command.trim().isEmpty()) startTask(command.trim());
        }
        return START_NOT_STICKY;
    }

    // ---------------------------------------------------------------- task

    private void startTask(final String command) {
        if (taskActive) { publish("في مهمة شغالة بالفعل"); return; }
        taskActive = true;
        cancelled = false;
        taskStartedAt = System.currentTimeMillis();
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
        taskActive = false;
        try { stopForeground(true); } catch (Exception ignored) { }
        NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm != null) nm.cancel(NOTIFICATION_ID);
    }

    private void runTask(String command) {
        long cpuStart = CpuMeter.selfCpuMs();
        String outcome;
        try {
            Action local = LocalRules.decide(command);
            if (local != null) {
                outcome = perform(local, getRootInActiveWindow());
                ActionLog.append(this, "local", local.type, local.targetWords(), outcome, 0);
            } else {
                outcome = runModelLoop(command);
            }
        } catch (Exception e) {
            outcome = "حصل خطأ: " + e.getMessage();
        }
        long used = cpuStart < 0 ? -1 : CpuMeter.selfCpuMs() - cpuStart;
        ActionLog.append(this, "task", "end", command, outcome, used);
        String line = outcome + (used >= 0 ? " (CPU " + used + " مللي ثانية)" : "");
        publish(line);
        Tts.speak(this, outcome);
    }

    private String runModelLoop(String command) throws Exception {
        Prefs prefs = Prefs.get(this);
        if (prefs.endpoint().isEmpty()) {
            return "مفيش خادم متظبط. افتح الإعدادات وحط العنوان، أو استخدم أمر بسيط زي: افتح يوتيوب";
        }
        if (prefs.wifiOnly() && !onWifi()) {
            return "الإعدادات بتقول اشتغل على الواي فاي بس، والواي فاي مش متوصل";
        }
        String last = "مش عارف أكمل";
        String extraBlocked = prefs.extraBlocked();
        for (int step = 0; step < MAX_STEPS; step++) {
            if (stopRequested()) return "وقفت";
            AccessibilityNodeInfo root = getRootInActiveWindow();
            String pkg = root == null ? "" : String.valueOf(root.getPackageName());
            if (SafetyPolicy.isBlockedPackage(pkg, extraBlocked)) return SafetyPolicy.blockedReason(pkg);
            if (SafetyPolicy.isSensitivePackage(pkg) && !askApproval(SafetyPolicy.sensitiveReason(pkg))) {
                return "وقفت: " + pkg + " محتاج موافقة لكل خطوة";
            }

            java.util.List<ScreenText.Node> nodes = ScreenReader.collect(root);
            if (ScreenText.containsPassword(nodes)) {
                return "الشاشة فيها خانة كلمة سر، مش هبعت أي حاجة منها";
            }
            String screen = ScreenText.format(nodes);
            publish("الشاشة اللي هتتبعت (نص بس):\n" + preview(screen));
            String reply = Backend.ask(prefs, command, screen);
            String looked = ActionParser.traceSummary(reply);
            if (!looked.isEmpty()) {
                ActionLog.append(this, "lookup", "lookup", looked, "researched before acting", 0);
                publish("بحثت عن: " + looked);
            }
            Action action = ActionParser.parse(reply);
            ActionLog.append(this, "model", action.type, action.targetWords(), "asked", 0);

            String why = SafetyPolicy.confirmationNeeded(action, command, screen);
            if (why != null && !askApproval(why)) return "وقفت: الخطوة دي محتاجة موافقتك";

            last = perform(action, root);
            ActionLog.append(this, "step", action.type, action.targetWords(), last, 0);

            if (Action.DONE.equals(action.type) || Action.REFUSE.equals(action.type)
                    || Action.SAY.equals(action.type)) return last;
            sleep(700);
        }
        return last + " (وقفت بعد " + MAX_STEPS + " خطوات)";
    }

    // ---------------------------------------------------------------- doing

    private String perform(Action a, AccessibilityNodeInfo root) {
        if (a == null) return "مفيش خطوة";
        if (Action.OPEN_APP.equals(a.type)) {
            String pkg = resolveApp(a.app);
            if (pkg == null) return "مش لاقي تطبيق اسمه " + a.app;
            if (SafetyPolicy.isBlockedPackage(pkg)) return SafetyPolicy.blockedReason(pkg);
            Intent launch = getPackageManager().getLaunchIntentForPackage(pkg);
            if (launch == null) return "التطبيق " + a.app + " مش عارف أفتحه";
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(launch);
            return "فتحت " + a.app;
        }
        if (Action.TAP_TEXT.equals(a.type)) {
            AccessibilityNodeInfo hit = find(root, a.text);
            if (hit == null) return "مش لاقي حاجة اسمها " + a.text;
            AccessibilityNodeInfo clickable = clickableAncestor(hit);
            if (clickable == null) return "لقيت " + a.text + " بس مش قابل للضغط";
            boolean ok = clickable.performAction(AccessibilityNodeInfo.ACTION_CLICK);
            return ok ? "دوست على " + a.text : "الضغط على " + a.text + " فشل";
        }
        if (Action.TYPE_TEXT.equals(a.type)) {
            AccessibilityNodeInfo field = findEditable(root);
            if (field == null) return "مفيش خانة كتابة ظاهرة";
            Bundle args = new Bundle();
            args.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, a.text);
            boolean ok = field.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args);
            return ok ? "كتبت النص" : "الكتابة فشلت";
        }
        if (Action.SCROLL.equals(a.type)) {
            AccessibilityNodeInfo scrollable = findScrollable(root);
            if (scrollable == null) return "مفيش حاجة تتنزل";
            scrollable.performAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD);
            return "نزلت";
        }
        if (Action.BACK.equals(a.type)) { performGlobalAction(GLOBAL_ACTION_BACK); return "رجعت"; }
        if (Action.HOME.equals(a.type)) { performGlobalAction(GLOBAL_ACTION_HOME); return "روحت للرئيسية"; }
        if (Action.WAIT.equals(a.type)) { sleep(a.ms); return "استنيت"; }
        if (Action.SAY.equals(a.type)) return a.message;
        if (Action.DONE.equals(a.type)) return a.message.isEmpty() ? "خلصت" : a.message;
        return a.message.isEmpty() ? "مش هعمل كده" : a.message;
    }

    private boolean stopRequested() {
        return cancelled || (taskStartedAt > 0 && System.currentTimeMillis() - taskStartedAt > MAX_TASK_MS);
    }

    private void sleep(int ms) {
        try { Thread.sleep(Math.max(50, Math.min(ms, 3000))); } catch (InterruptedException ignored) { }
    }

    // ---------------------------------------------------------------- approval

    private boolean askApproval(String why) {
        approvalResult = null;
        approvalLatch = new CountDownLatch(1);
        try {
            Intent i = new Intent(this, ConfirmActivity.class);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            i.putExtra(ConfirmActivity.EXTRA_TEXT, why);
            startActivity(i);
            if (!approvalLatch.await(60, TimeUnit.SECONDS)) return false;
        } catch (Exception e) {
            return false;
        }
        return Boolean.TRUE.equals(approvalResult);
    }

    static void deliverApproval(boolean approved) {
        AgentService s = instance;
        if (s == null) return;
        s.approvalResult = approved;
        CountDownLatch latch = s.approvalLatch;
        if (latch != null) latch.countDown();
    }

    // ---------------------------------------------------------------- helpers

    private boolean onWifi() {
        ConnectivityManager cm = (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
        if (cm == null) return false;
        NetworkInfo info = cm.getActiveNetworkInfo();
        return info != null && info.isConnected() && info.getType() == ConnectivityManager.TYPE_WIFI;
    }

    private static String preview(String screen) {
        if (screen == null) return "";
        String s = screen.length() > 700 ? screen.substring(0, 700) + "…" : screen;
        return s;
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

    // ---------------------------------------------------------------- app lookup

    private static final Map<String, String> ALIASES = new HashMap<>();
    static {
        ALIASES.put("يوتيوب", "com.google.android.youtube");
        ALIASES.put("youtube", "com.google.android.youtube");
        ALIASES.put("واتساب", "com.whatsapp");
        ALIASES.put("whatsapp", "com.whatsapp");
        ALIASES.put("فيسبوك", "com.facebook.katana");
        ALIASES.put("facebook", "com.facebook.katana");
        ALIASES.put("انستجرام", "com.instagram.android");
        ALIASES.put("instagram", "com.instagram.android");
        ALIASES.put("تليجرام", "org.telegram.messenger");
        ALIASES.put("telegram", "org.telegram.messenger");
        ALIASES.put("كروم", "com.android.chrome");
        ALIASES.put("chrome", "com.android.chrome");
        ALIASES.put("الكاميرا", "camera");
        ALIASES.put("camera", "camera");
    }

    private String resolveApp(String name) {
        if (name == null || name.trim().isEmpty()) return null;
        String q = name.trim().toLowerCase(Locale.ROOT);
        String alias = ALIASES.get(q);
        if (alias != null) {
            if (!"camera".equals(alias)) return alias;
            Intent cam = new Intent(android.provider.MediaStore.ACTION_IMAGE_CAPTURE);
            if (getPackageManager().resolveActivity(cam, 0) != null) return getPackageManager().resolveActivity(cam, 0).activityInfo.packageName;
        }
        PackageManager pm = getPackageManager();
        List<ApplicationInfo> apps = pm.getInstalledApplications(0);
        for (ApplicationInfo app : apps) {
            String label = String.valueOf(pm.getApplicationLabel(app)).toLowerCase(Locale.ROOT);
            if (label.equals(q) || label.contains(q)) return app.packageName;
        }
        for (ApplicationInfo app : apps) {
            if (app.packageName.toLowerCase(Locale.ROOT).contains(q)) return app.packageName;
        }
        return null;
    }

    // ---------------------------------------------------------------- tree search

    private AccessibilityNodeInfo find(AccessibilityNodeInfo node, String target) {
        if (node == null || target == null || target.trim().isEmpty()) return null;
        String want = target.trim().toLowerCase(Locale.ROOT);
        return findInner(node, want, 0);
    }

    private AccessibilityNodeInfo findInner(AccessibilityNodeInfo node, String want, int depth) {
        if (node == null || depth > 30) return null;
        String text = node.getText() == null ? "" : node.getText().toString().trim().toLowerCase(Locale.ROOT);
        String desc = node.getContentDescription() == null ? "" : node.getContentDescription().toString().trim().toLowerCase(Locale.ROOT);
        if (text.equals(want) || desc.equals(want)) return node;
        for (int i = 0; i < node.getChildCount(); i++) {
            AccessibilityNodeInfo r = findInner(node.getChild(i), want, depth + 1);
            if (r != null) return r;
        }
        return null;
    }

    private AccessibilityNodeInfo clickableAncestor(AccessibilityNodeInfo node) {
        AccessibilityNodeInfo cur = node;
        for (int i = 0; i < 6 && cur != null; i++) {
            if (cur.isClickable()) return cur;
            cur = cur.getParent();
        }
        return null;
    }

    private AccessibilityNodeInfo findEditable(AccessibilityNodeInfo node) {
        if (node == null) return null;
        if (node.isEditable()) return node;
        for (int i = 0; i < node.getChildCount(); i++) {
            AccessibilityNodeInfo r = findEditable(node.getChild(i));
            if (r != null) return r;
        }
        return null;
    }

    private AccessibilityNodeInfo findScrollable(AccessibilityNodeInfo node) {
        if (node == null) return null;
        if (node.isScrollable()) return node;
        for (int i = 0; i < node.getChildCount(); i++) {
            AccessibilityNodeInfo r = findScrollable(node.getChild(i));
            if (r != null) return r;
        }
        return null;
    }
}
