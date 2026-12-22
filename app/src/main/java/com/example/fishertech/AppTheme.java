package com.example.fishertech;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.appcompat.app.AppCompatDelegate;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

public final class AppTheme {
    public static final String PREFS_NAME = "FisherTechPrefs";
    public static final String KEY_DARK_MODE = "dark_mode_enabled";
    public static final String KEY_LAST_DARK_MODE = "last_dark_mode";

    private AppTheme() {
    }

    public static void applySavedTheme(Context context) {
        SharedPreferences preferences = context.getSharedPreferences(
                PREFS_NAME, Context.MODE_PRIVATE);
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        boolean enabled = user == null
                ? preferences.getBoolean(KEY_LAST_DARK_MODE, false)
                : preferences.getBoolean(getDarkModeKey(user.getUid()), false);
        setDarkMode(enabled);
    }

    public static void applySavedMode(Context context) {
        applySavedTheme(context);
    }

    public static boolean isDarkModeEnabled(SharedPreferences preferences) {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        return user == null
                ? preferences.getBoolean(KEY_LAST_DARK_MODE, false)
                : preferences.getBoolean(getDarkModeKey(user.getUid()), false);
    }

    public static void saveDarkMode(SharedPreferences preferences, boolean enabled) {
        preferences.edit()
                .putBoolean(getDarkModeKey(), enabled)
                .putBoolean(KEY_LAST_DARK_MODE, enabled)
                .apply();
    }

    public static void rememberCurrentUserMode(SharedPreferences preferences) {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user != null) {
            boolean enabled = preferences.getBoolean(getDarkModeKey(user.getUid()), false);
            preferences.edit().putBoolean(KEY_LAST_DARK_MODE, enabled).apply();
        }
    }

    private static String getDarkModeKey() {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        String userId = user != null ? user.getUid() : "default";
        return KEY_DARK_MODE + "_" + userId;
    }

    private static String getDarkModeKey(String userId) {
        return KEY_DARK_MODE + "_" + userId;
    }

    public static void setDarkMode(boolean enabled) {
        AppCompatDelegate.setDefaultNightMode(enabled
                ? AppCompatDelegate.MODE_NIGHT_YES
                : AppCompatDelegate.MODE_NIGHT_NO);
    }
}
