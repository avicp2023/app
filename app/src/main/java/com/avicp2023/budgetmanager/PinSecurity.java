package com.avicp2023.budgetmanager;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Base64;

import java.security.SecureRandom;
import java.util.Arrays;

/** Stores a salted PIN hash. Existing PBKDF2-HMAC-SHA256 hashes remain compatible. */
public final class PinSecurity {
    private static final String PREFS = "budget_security";
    private static final String KEY_SALT = "pin_salt";
    private static final String KEY_HASH = "pin_hash";
    private static final String KEY_LOCK_DELAY_MINUTES = "pin_lock_delay_minutes";
    private static final String KEY_BACKGROUND_AT = "pin_backgrounded_at";
    private static final int SALT_LENGTH_BYTES = 16;
    private static final int HASH_LENGTH_BYTES = 32;

    private final SharedPreferences preferences;
    private final SecureRandom random = new SecureRandom();
    private volatile String lastVerificationIssue = "";

    public PinSecurity(Context context) {
        preferences = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public boolean isEnabled() {
        // Do not treat malformed data as "disabled": that would bypass the lock.
        return preferences.contains(KEY_SALT) && preferences.contains(KEY_HASH);
    }

    public static String normalizeDigits(String pin) {
        return PinHashing.normalizeDigits(pin);
    }

    public static boolean isValidPin(String pin) {
        return PinHashing.isValidPin(pin);
    }

    /** 0 means lock immediately; supported grace periods are 5 or 10 minutes. */
    public int getLockDelayMinutes() {
        int value = preferences.getInt(KEY_LOCK_DELAY_MINUTES, 0);
        return value == 5 || value == 10 ? value : 0;
    }

    public boolean setLockDelayMinutes(int minutes) {
        if (minutes != 0 && minutes != 5 && minutes != 10) return false;
        return preferences.edit().putInt(KEY_LOCK_DELAY_MINUTES, minutes).commit();
    }

    public void recordBackgroundedAt(long timestampMillis) {
        preferences.edit().putLong(KEY_BACKGROUND_AT, timestampMillis).commit();
    }

    public void clearBackgroundedAt() {
        preferences.edit().remove(KEY_BACKGROUND_AT).commit();
    }

    public boolean shouldLockNow(long nowMillis) {
        if (!isEnabled()) return false;
        long backgroundedAt = preferences.getLong(KEY_BACKGROUND_AT, 0L);
        return shouldLockAt(backgroundedAt, nowMillis, getLockDelayMinutes());
    }

    /** Pure timing rule, also covered by JVM tests. Unknown timestamps fail closed. */
    public static boolean shouldLockAt(long backgroundedAtMillis, long nowMillis, int delayMinutes) {
        if (delayMinutes <= 0 || backgroundedAtMillis <= 0) return true;
        long elapsed = nowMillis - backgroundedAtMillis;
        if (elapsed < 0) return true; // clock changed backwards: lock rather than extend the grace period
        return elapsed >= delayMinutes * 60_000L;
    }

    public String getLastVerificationIssue() {
        return lastVerificationIssue;
    }

    public void savePin(String pin) {
        String normalized = normalizeDigits(pin);
        if (!isValidPin(normalized)) {
            throw new IllegalArgumentException("קוד PIN חייב להכיל 4 עד 8 ספרות");
        }
        byte[] salt = new byte[SALT_LENGTH_BYTES];
        random.nextBytes(salt);
        byte[] hash = PinHashing.derive(normalized, salt);
        try {
            // Verify the exact bytes before committing them to persistent storage.
            if (!PinHashing.matches(normalized, salt, hash)) {
                throw new IllegalStateException("בדיקת קוד ה-PIN נכשלה לפני השמירה");
            }
            boolean saved = preferences.edit()
                    .putString(KEY_SALT, Base64.encodeToString(salt, Base64.NO_WRAP))
                    .putString(KEY_HASH, Base64.encodeToString(hash, Base64.NO_WRAP))
                    .commit();
            if (!saved) throw new IllegalStateException("לא ניתן לכתוב את קוד ה-PIN לאחסון");
            lastVerificationIssue = "";
        } finally {
            Arrays.fill(hash, (byte) 0);
            Arrays.fill(salt, (byte) 0);
        }
    }

    public boolean verifyPin(String pin) {
        lastVerificationIssue = "";
        if (!isEnabled()) {
            lastVerificationIssue = "נעילת PIN אינה מוגדרת במכשיר";
            return false;
        }
        String normalized = normalizeDigits(pin);
        if (!isValidPin(normalized)) {
            lastVerificationIssue = "יש להזין 4 עד 8 ספרות";
            return false;
        }
        byte[] salt = null;
        byte[] expected = null;
        try {
            salt = Base64.decode(preferences.getString(KEY_SALT, ""), Base64.NO_WRAP);
            expected = Base64.decode(preferences.getString(KEY_HASH, ""), Base64.NO_WRAP);
            if (salt.length != SALT_LENGTH_BYTES || expected.length != HASH_LENGTH_BYTES) {
                lastVerificationIssue = "נתוני ה-PIN השמורים פגומים";
                return false;
            }
            boolean verified = PinHashing.matches(normalized, salt, expected);
            if (!verified) lastVerificationIssue = "הקוד שהוזן אינו תואם לקוד השמור";
            return verified;
        } catch (Exception e) {
            lastVerificationIssue = "לא ניתן לקרוא את נתוני ה-PIN השמורים";
            return false;
        } finally {
            if (salt != null) Arrays.fill(salt, (byte) 0);
            if (expected != null) Arrays.fill(expected, (byte) 0);
        }
    }

    public void clearPin() {
        preferences.edit().remove(KEY_SALT).remove(KEY_HASH).remove(KEY_BACKGROUND_AT).commit();
        lastVerificationIssue = "";
    }
}
