package eg.mosaed.agent;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

import org.junit.Test;

public class ScopeTest {

    private static Set<String> pkgs(String... p) {
        Set<String> s = new LinkedHashSet<>();
        Collections.addAll(s, p);
        return s;
    }

    @Test public void aLocalCommandAllowsOnlyThatOneThing() {
        Scope s = Scope.fromCommand("افتح يوتيوب", pkgs("com.google.android.youtube"));
        assertTrue(s.allowsType(Action.OPEN_APP));
        assertTrue(s.allowsType(Action.DONE));
        assertFalse(s.allowsType(Action.TAP_TEXT));
        assertFalse(s.allowsType(Action.TYPE_TEXT));
        assertTrue(s.allowsPackage("com.google.android.youtube"));
        assertFalse(s.allowsPackage("com.android.chrome"));
    }

    @Test public void typingIsAllowedOnlyForTheExactTextHeSaid() {
        Scope s = Scope.fromCommand("اكتب مرحبا", pkgs());
        assertTrue(s.allowsTyping("مرحبا"));
        assertTrue(s.allowsTyping(" مَرْحَبًا "));
        assertFalse(s.allowsTyping("مرحبا بيك"));
        assertFalse(Scope.fromCommand("افتح يوتيوب", pkgs()).allowsTyping("أي حاجة"));
    }

    @Test public void anOpenEndedCommandWidensTypesButNotPackages() {
        Scope s = Scope.fromCommand("دوّر على فيديو عن القطط", pkgs());
        assertTrue(s.allowsType(Action.OPEN_APP));
        assertTrue(s.allowsType(Action.TAP_TEXT));
        assertFalse(s.allowsPackage("com.google.android.youtube"));
    }

    @Test public void searchingForAChannelAllowsTypingThatName() {
        Scope s = Scope.fromCommand("افتح قناة MrBeast", pkgs());
        assertTrue(s.allowsType(Action.TYPE_TEXT));
        assertTrue(s.allowsTyping("MrBeast"));
        assertFalse(s.allowsTyping("حاجة تانية"));
    }

    @Test public void moneyInTheCommandIsRemembered() {
        assertTrue(Scope.fromCommand("ابعت رسالة لماما", pkgs()).commandLooksLikeMoney());
        assertFalse(Scope.fromCommand("افتح يوتيوب", pkgs()).commandLooksLikeMoney());
    }
}
