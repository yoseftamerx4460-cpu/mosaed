package eg.mosaed.agent;

import android.accessibilityservice.AccessibilityService;
import android.view.accessibility.AccessibilityNodeInfo;

import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The screen as the model sees it: a node tree, one line per node he could read or touch.
 * No pixels, no screenshots, no class names, no coordinates.
 *
 * Budget: 60 nodes and 3500 characters, and it says so when it had to cut.
 */
final class ScreenModel {

    static final int MAX_NODES = ScreenBudget.MAX_NODES;
    static final int MAX_CHARS = ScreenBudget.MAX_CHARS;

    static final class Node {
        final int id;
        final String role;
        final String text;
        final boolean clickable, editable, scrollable, checkable, checked, disabled, focused, password;
        final AccessibilityNodeInfo info;

        Node(int id, String role, String text, AccessibilityNodeInfo info,
             boolean clickable, boolean editable, boolean scrollable, boolean checkable,
             boolean checked, boolean disabled, boolean focused, boolean password) {
            this.id = id;
            this.role = role;
            this.text = text;
            this.info = info;
            this.clickable = clickable;
            this.editable = editable;
            this.scrollable = scrollable;
            this.checkable = checkable;
            this.checked = checked;
            this.disabled = disabled;
            this.focused = focused;
            this.password = password;
        }
    }

    static final class Snapshot {
        final String pkg;
        final List<Node> nodes;
        final String text;
        final String hash;
        final boolean truncated;

        Snapshot(String pkg, List<Node> nodes, String text, String hash, boolean truncated) {
            this.pkg = pkg == null ? "" : pkg;
            this.nodes = nodes;
            this.text = text;
            this.hash = hash;
            this.truncated = truncated;
        }

        Node byId(int id) {
            for (Node n : nodes) if (n.id == id) return n;
            return null;
        }

        boolean hasLabel(int id, String label) {
            Node n = byId(id);
            if (n == null) return false;
            return TextNorm.norm(n.text).equals(TextNorm.norm(label));
        }
    }

    private ScreenModel() {}

    private static final class Raw {
        AccessibilityNodeInfo info;
        String text;
        boolean clickable, editable, scrollable, checkable, checked, disabled, focused, password;
        int order;
        int priority;
    }

    static Snapshot read(AccessibilityService svc) {
        AccessibilityNodeInfo root;
        try {
            root = svc.getRootInActiveWindow();
        } catch (Exception e) {
            root = null;
        }
        if (root == null) return new Snapshot("", new ArrayList<Node>(), "", "", false);

        String pkg = root.getPackageName() == null ? "" : root.getPackageName().toString();
        List<Raw> raw = new ArrayList<>();
        walk(root, raw, 0);

        // de-duplicate identical labels with the same role, keeping the first (top-most)
        Map<String, Raw> seen = new LinkedHashMap<>();
        for (Raw r : raw) {
            String key = r.editable + "|" + r.clickable + "|" + TextNorm.norm(r.text);
            if (!seen.containsKey(key)) seen.put(key, r);
        }
        List<Raw> kept = new ArrayList<>(seen.values());
        kept.sort((a, b) -> a.priority != b.priority ? a.priority - b.priority : a.order - b.order);

        boolean codeOnScreen = false;
        for (Raw r : kept) {
            if (TextNorm.redactCodes(r.text, r.text).contains("####")) { codeOnScreen = true; break; }
        }

        List<Node> nodes = new ArrayList<>();
        StringBuilder rendered = new StringBuilder();
        boolean truncated = false;
        int id = 0;
        for (Raw r : kept) {
            if (nodes.size() >= ScreenBudget.MAX_NODES) { truncated = true; break; }
            String role = roleOf(r);
            StringBuilder line = new StringBuilder();
            line.append(id).append(' ').append(role).append(' ');
            if (r.password) {
                line.append("\"••••\"");
            } else {
                String safe = TextNorm.redactCodes(r.text, r.text);
                if (codeOnScreen && TextNorm.isBareCode(safe)) safe = "####";
                line.append('"').append(clip(safe)).append('"');
            }
            if (r.focused) line.append(" focused");
            if (r.checked) line.append(" checked");
            if (r.disabled) line.append(" disabled");
            if (r.password) line.append(" password");
            line.append('\n');
            if (!ScreenBudget.fits(nodes.size(), rendered.length(), line.length())) { truncated = true; break; }
            rendered.append(line);
            nodes.add(new Node(id, role, r.text, r.info, r.clickable, r.editable, r.scrollable,
                    r.checkable, r.checked, r.disabled, r.focused, r.password));
            id++;
        }

        String text = rendered.toString();
        return new Snapshot(pkg, nodes, text, hash(pkg, nodes), truncated);
    }

    private static String roleOf(Raw r) {
        if (r.editable) return "E";
        if (r.clickable) return "B";
        if (r.scrollable) return "S";
        if (r.checkable) return "C";
        return "T";
    }

    private static void walk(AccessibilityNodeInfo node, List<Raw> out, int depth) {
        if (node == null || depth > 30 || out.size() > 400) return;
        boolean visible;
        try {
            visible = node.isVisibleToUser();
        } catch (Exception e) {
            visible = true;
        }
        if (visible) {
            String text = textOf(node);
            boolean clickable = node.isClickable();
            boolean editable = node.isEditable();
            boolean scrollable = node.isScrollable();
            boolean checkable = node.isCheckable();
            if (!text.isEmpty() || clickable || editable || scrollable || checkable) {
                Raw r = new Raw();
                r.info = node;
                r.text = text;
                r.clickable = clickable;
                r.editable = editable;
                r.scrollable = scrollable;
                r.checkable = checkable;
                r.checked = node.isChecked();
                r.disabled = !node.isEnabled();
                r.focused = node.isFocused();
                r.password = node.isPassword();
                r.order = out.size();
                r.priority = r.focused ? 0 : (editable ? 1 : (clickable ? 2 : 3));
                out.add(r);
            }
        }
        int count = node.getChildCount();
        for (int i = 0; i < count; i++) {
            AccessibilityNodeInfo child;
            try {
                child = node.getChild(i);
            } catch (Exception e) {
                continue;
            }
            if (child == null) continue;
            walk(child, out, depth + 1);
        }
    }

    /** The node's own text, else its description, else the first text found under a clickable parent. */
    private static String textOf(AccessibilityNodeInfo node) {
        CharSequence t = node.getText();
        if (t != null && t.toString().trim().length() > 0) return t.toString().trim();
        CharSequence d = node.getContentDescription();
        if (d != null && d.toString().trim().length() > 0) return d.toString().trim();
        if (node.isClickable()) {
            int n = node.getChildCount();
            for (int i = 0; i < n; i++) {
                AccessibilityNodeInfo c = node.getChild(i);
                if (c == null) continue;
                CharSequence ct = c.getText();
                if (ct != null && ct.toString().trim().length() > 0) return ct.toString().trim();
                CharSequence cd = c.getContentDescription();
                if (cd != null && cd.toString().trim().length() > 0) return cd.toString().trim();
            }
        }
        return "";
    }

    private static String clip(String s) {
        String t = s == null ? "" : s.replace('\n', ' ').trim();
        return t.length() > 120 ? t.substring(0, 120) + "…" : t;
    }

    static String hash(String pkg, List<Node> nodes) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            md.update(pkg.getBytes("UTF-8"));
            for (Node n : nodes) {
                md.update((byte) '|');
                md.update((n.id + n.role + TextNorm.norm(n.text)).getBytes("UTF-8"));
            }
            byte[] d = md.digest();
            StringBuilder b = new StringBuilder();
            for (int i = 0; i < 8; i++) b.append(String.format(Locale.US, "%02x", d[i]));
            return b.toString();
        } catch (Exception e) {
            return "0";
        }
    }
}
