package eg.mosaed.agent;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class TextNormTest {

    @Test public void arabicIndicDigitsBecomeAscii() {
        assertEquals("483920", TextNorm.asciiDigits("٤٨٣٩٢٠"));
        assertEquals("1234", TextNorm.asciiDigits("۱۲۳۴"));
    }

    @Test public void codeInArabicDigitsIsScrubbed() {
        assertEquals("كود التحقق ####", TextNorm.redactCodes("كود التحقق ٤٨٣٩٢٠", "كود التحقق"));
        assertEquals("OTP: ####", TextNorm.redactCodes("OTP: 483920", "OTP code"));
    }

    @Test public void aNumberWithNoCodeContextIsLeftAlone() {
        assertEquals("السعر 1234 جنيه", TextNorm.redactCodes("السعر ١٢٣٤ جنيه", "السعر"));
    }

    @Test public void aCodeSittingAloneInItsNodeIsRecognised() {
        assertTrue(TextNorm.isBareCode("٤٨٣٩٢٠"));
        assertTrue(TextNorm.isBareCode("483920"));
        assertFalse(TextNorm.isBareCode("كود 483920"));
        assertFalse(TextNorm.isBareCode("12"));
    }

    @Test public void matchingIsDiacriticAndAlefInsensitive() {
        assertEquals(TextNorm.norm("أحمد"), TextNorm.norm("احمد"));
        assertEquals(TextNorm.norm("مُحَمَّد"), TextNorm.norm("محمد"));
        assertEquals("بحث", TextNorm.norm("بحـث"));
    }
}
