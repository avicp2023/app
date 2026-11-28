package com.avicp2023.budgetmanager;

import org.junit.Test;
import static org.junit.Assert.*;

public class PinHashingTest {
    @Test public void asciiDigitsRemainUnchanged() {
        assertEquals("123456", PinHashing.normalizeDigits("123456"));
    }

    @Test public void arabicIndicDigitsNormalizeToAscii() {
        assertEquals("1234", PinHashing.normalizeDigits("١٢٣٤"));
    }

    @Test public void rejectsNonDecimalCharacters() {
        assertNull(PinHashing.normalizeDigits("12a4"));
        assertFalse(PinHashing.isValidPin(PinHashing.normalizeDigits("123")));
    }

    @Test public void samePinAndSaltAlwaysVerify() {
        byte[] salt = new byte[16];
        for (int i=0;i<salt.length;i++) salt[i]=(byte)(i+1);
        byte[] hash = PinHashing.derive("2580",salt);
        assertTrue(PinHashing.matches("2580",salt,hash));
        assertFalse(PinHashing.matches("2581",salt,hash));
    }
}
