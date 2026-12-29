package eg.mosaed.agent;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class SafetyPolicyTest {

    @Test public void refusesBankingAndPaymentPackages() {
        assertTrue(SafetyPolicy.isBlockedPackage("com.google.android.apps.walletnfcrel"));
        assertTrue(SafetyPolicy.isBlockedPackage("com.paypal.android.p2pmobile"));
        assertTrue(SafetyPolicy.isBlockedPackage("com.instapay.app"));
        assertTrue(SafetyPolicy.isBlockedPackage("com.fawry.fawrypay"));
        assertTrue(SafetyPolicy.isBlockedPackage("com.banquemisr.mobilebanking"));
        assertTrue(SafetyPolicy.isBlockedPackage("com.cib.mobilebanking"));
        assertTrue(SafetyPolicy.isBlockedPackage("com.vodafone.cash"));
        assertTrue(SafetyPolicy.isBlockedPackage("com.my.wallet"));
        assertTrue(SafetyPolicy.isBlockedPackage("BANK_OF_ANYTHING".toLowerCase()));
    }

    @Test public void allowsOrdinaryApps() {
        assertFalse(SafetyPolicy.isBlockedPackage("com.google.android.youtube"));
        assertFalse(SafetyPolicy.isBlockedPackage("com.whatsapp"));
        assertFalse(SafetyPolicy.isBlockedPackage("com.android.chrome"));
        assertFalse(SafetyPolicy.isBlockedPackage("com.google.android.apps.maps"));
        assertFalse(SafetyPolicy.isBlockedPackage(""));
        assertFalse(SafetyPolicy.isBlockedPackage(null));
    }

    @Test public void spotsMoneyAndSendingWords() {
        assertTrue(SafetyPolicy.looksSensitive("ادفع الفاتورة"));
        assertTrue(SafetyPolicy.looksSensitive("ابعت رسالة لماما"));
        assertTrue(SafetyPolicy.looksSensitive("احذف الصورة"));
        assertTrue(SafetyPolicy.looksSensitive("transfer 200"));
        assertTrue(SafetyPolicy.looksSensitive("checkout"));
        assertFalse(SafetyPolicy.looksSensitive("افتح يوتيوب"));
        assertFalse(SafetyPolicy.looksSensitive("انزل تحت"));
        assertFalse(SafetyPolicy.looksSensitive(""));
    }

    @Test public void asksBeforeSendingEvenWhenTheStepLooksHarmless() {
        // The model might answer "open WhatsApp" first; the approval must still be asked,
        // because the thing he said was to send a message.
        String why = SafetyPolicy.confirmationNeeded(
                Action.openApp("com.whatsapp"), "ابعت رسالة لماما", "");
        assertNotNull(why);
    }

    @Test public void asksWhenTheStepItselfIsSensitive() {
        String why = SafetyPolicy.confirmationNeeded(
                Action.tapText("تأكيد الدفع"), "كمّل", "");
        assertNotNull(why);
    }

    @Test public void letsPlainCommandsThroughWithoutAsking() {
        assertNull(SafetyPolicy.confirmationNeeded(Action.openApp("يوتيوب"), "افتح يوتيوب", ""));
        assertNull(SafetyPolicy.confirmationNeeded(Action.scroll(), "انزل", ""));
        assertNull(SafetyPolicy.confirmationNeeded(Action.back(), "ارجع", ""));
        assertNull(SafetyPolicy.confirmationNeeded(null, "افتح يوتيوب", ""));
    }

    @Test public void blockedReasonMentionsThePackage() {
        assertEquals(true, SafetyPolicy.blockedReason("com.paypal.android.p2pmobile")
                .contains("com.paypal.android.p2pmobile"));
    }
}
