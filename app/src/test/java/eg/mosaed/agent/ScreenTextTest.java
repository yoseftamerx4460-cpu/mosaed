package eg.mosaed.agent;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.Test;

public class ScreenTextTest {

    private static ScreenText.Node node(String text, String desc, boolean clickable) {
        return new ScreenText.Node(text, desc, "android.widget.Button", clickable, false, false);
    }

    @Test public void writesTextAndFlags() {
        List<ScreenText.Node> nodes = new ArrayList<>();
        nodes.add(node("بحث", "", true));
        String out = ScreenText.format(nodes);
        assertTrue(out.contains("click=1"));
        assertTrue(out.contains("text=\"بحث\""));
        assertTrue(out.contains("class=Button"));
    }

    @Test public void skipsEmptyNodes() {
        List<ScreenText.Node> nodes = new ArrayList<>();
        nodes.add(node("", "", false));
        nodes.add(node("موافق", "", true));
        String out = ScreenText.format(nodes);
        assertEquals(1, out.trim().split("\n").length);
    }

    @Test public void capsTheNumberOfNodes() {
        List<ScreenText.Node> nodes = new ArrayList<>();
        for (int i = 0; i < 500; i++) nodes.add(node("عنصر " + i, "", true));
        String out = ScreenText.format(nodes);
        assertTrue(out.length() <= ScreenText.MAX_CHARS + 200);
        assertTrue(out.trim().split("\n").length <= ScreenText.MAX_NODES);
    }

    @Test public void neverExceedsTheCharCap() {
        List<ScreenText.Node> nodes = new ArrayList<>();
        StringBuilder longText = new StringBuilder();
        for (int i = 0; i < 200; i++) longText.append("كلمة ");
        for (int i = 0; i < 120; i++) nodes.add(node(longText.toString(), "", true));
        String out = ScreenText.format(nodes);
        assertTrue(out.length() <= ScreenText.MAX_CHARS + 200);
    }
}
