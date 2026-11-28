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
    @Test public void immediatePinLockRemainsDefault() {
        assertTrue(PinSecurity.shouldLockAt(1_000L, 1_001L, 0));
    }

    @Test public void fiveMinuteGracePeriodWorks() {
        long start = 1_000_000L;
        assertFalse(PinSecurity.shouldLockAt(start, start + 4 * 60_000L + 59_000L, 5));
        assertTrue(PinSecurity.shouldLockAt(start, start + 5 * 60_000L, 5));
    }

    @Test public void tenMinuteGracePeriodWorks() {
        long start = 2_000_000L;
        assertFalse(PinSecurity.shouldLockAt(start, start + 9 * 60_000L, 10));
        assertTrue(PinSecurity.shouldLockAt(start, start + 10 * 60_000L, 10));
    }

    @Test public void missingOrBackwardsTimestampLocksSafely() {
        assertTrue(PinSecurity.shouldLockAt(0L, 10_000L, 10));
        assertTrue(PinSecurity.shouldLockAt(20_000L, 10_000L, 5));
    }

}
