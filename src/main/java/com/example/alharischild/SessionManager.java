package com.example.alharischild;

import android.content.Context;
import android.content.SharedPreferences;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

public class SessionManager {

    private static final String PREF_NAME = "alharis_session";
    private static final String KEY_LOGGED_IN = "logged_in";
    private static final String KEY_PIN_HASH = "parent_pin_hash";
    private static final String KEY_ATTEMPTS = "pin_attempts";
    private static final String KEY_CHILD_ID = "child_id";
    private static final int MAX_ATTEMPTS = 3;

    private final SharedPreferences prefs;

    public SessionManager(Context context) {
        prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
    }

    public void setLoggedIn(boolean value) {
        prefs.edit().putBoolean(KEY_LOGGED_IN, value).apply();
    }

    public boolean isLoggedIn() {
        return prefs.getBoolean(KEY_LOGGED_IN, false);
    }

    public void saveChildId(int childId) {
        prefs.edit().putInt(KEY_CHILD_ID, childId).apply();
    }

    public int getChildId() {
        return prefs.getInt(KEY_CHILD_ID, -1);
    }

    public boolean hasChildId() {
        return getChildId() > 0;
    }

    public void savePin(String pin) {
        prefs.edit()
                .putString(KEY_PIN_HASH, hash(pin))
                .putInt(KEY_ATTEMPTS, 0)
                .apply();
    }

    public boolean checkPin(String pin) {
        if (isLocked()) return false;

        String savedHash = prefs.getString(KEY_PIN_HASH, null);
        if (savedHash == null) return false;

        boolean success = savedHash.equals(hash(pin));

        if (success) {
            resetPinAttempts();
        } else {
            incrementAttempts();
        }

        return success;
    }

    public boolean hasPin() {
        return prefs.contains(KEY_PIN_HASH);
    }

    public boolean isLocked() {
        return prefs.getInt(KEY_ATTEMPTS, 0) >= MAX_ATTEMPTS;
    }

    public void resetPinAttempts() {
        prefs.edit().putInt(KEY_ATTEMPTS, 0).apply();
    }

    private void incrementAttempts() {
        int attempts = prefs.getInt(KEY_ATTEMPTS, 0) + 1;
        prefs.edit().putInt(KEY_ATTEMPTS, attempts).apply();
    }

    public void logout() {
        prefs.edit().putBoolean(KEY_LOGGED_IN, false).apply();
    }

    private String hash(String value) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] bytes = md.digest(value.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(bytes.length * 2);
            for (byte b : bytes) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (Exception e) {
            return null;
        }
    }
}
