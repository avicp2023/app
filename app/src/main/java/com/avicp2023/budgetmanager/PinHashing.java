package com.avicp2023.budgetmanager;

import java.security.MessageDigest;
import java.util.Arrays;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/** Pure-Java PIN normalization and hashing, shared by storage and unit tests. */
public final class PinHashing {
    private static final int ITERATIONS = 120_000;
    private static final int KEY_LENGTH_BITS = 256;
    private PinHashing() {}

    public static String normalizeDigits(String value) {
        if (value == null) return null;
        StringBuilder out = new StringBuilder(value.length());
        for (int offset = 0; offset < value.length();) {
            int codePoint = value.codePointAt(offset);
            offset += Character.charCount(codePoint);
            if (Character.getType(codePoint) != Character.DECIMAL_DIGIT_NUMBER) return null;
            int digit = Character.digit(codePoint, 10);
            if (digit < 0 || digit > 9) return null;
            out.append((char) ('0' + digit));
        }
        return out.toString();
    }

    public static boolean isValidPin(String pin) {
        return pin != null && pin.matches("[0-9]{4,8}");
    }

    public static byte[] derive(String pin, byte[] salt) {
        if (!isValidPin(pin)) throw new IllegalArgumentException("Invalid PIN");
        if (salt == null || salt.length < 16) throw new IllegalArgumentException("Invalid salt");
        PBEKeySpec spec = new PBEKeySpec(pin.toCharArray(), salt, ITERATIONS, KEY_LENGTH_BITS);
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                    .generateSecret(spec).getEncoded();
        } catch (Exception e) {
            throw new IllegalStateException("לא ניתן לאבטח את קוד ה-PIN במכשיר זה", e);
        } finally {
            spec.clearPassword();
        }
    }

    public static boolean matches(String pin, byte[] salt, byte[] expected) {
        if (!isValidPin(pin) || salt == null || expected == null) return false;
        byte[] actual = derive(pin, salt);
        try {
            return MessageDigest.isEqual(expected, actual);
        } finally {
            Arrays.fill(actual, (byte) 0);
        }
    }
}
