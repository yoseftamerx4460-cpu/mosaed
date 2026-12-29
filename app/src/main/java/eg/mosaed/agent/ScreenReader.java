package eg.mosaed.agent;

import android.view.accessibility.AccessibilityNodeInfo;

import java.util.ArrayList;
import java.util.List;

/** Walks the live view tree and flattens it. Called only while a task is running. */
final class ScreenReader {

    private ScreenReader() {}

    static List<ScreenText.Node> collect(AccessibilityNodeInfo root) {
        List<ScreenText.Node> out = new ArrayList<>();
        if (root == null) return out;
        walk(root, out, 0);
        return out;
    }

    private static void walk(AccessibilityNodeInfo node, List<ScreenText.Node> out, int depth) {
        if (node == null || depth > 30 || out.size() >= ScreenText.MAX_NODES * 2) return;
        CharSequence text = node.getText();
        CharSequence desc = node.getContentDescription();
        CharSequence cls = node.getClassName();
        boolean clickable = node.isClickable();
        boolean editable = node.isEditable();
        boolean scrollable = node.isScrollable();
        boolean password = node.isPassword();
        if (text != null || desc != null || clickable || editable) {
            out.add(new ScreenText.Node(
                    text == null ? "" : text.toString(),
                    desc == null ? "" : desc.toString(),
                    cls == null ? "" : cls.toString(),
                    clickable, editable, scrollable, password));
        }
        int count = node.getChildCount();
        for (int i = 0; i < count; i++) {
            AccessibilityNodeInfo child = node.getChild(i);
            if (child == null) continue;
            try {
                walk(child, out, depth + 1);
            } finally {
                child.recycle();
            }
        }
    }
}
