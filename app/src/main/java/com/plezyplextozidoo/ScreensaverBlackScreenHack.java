package com.plezyplextozidoo;

import android.content.Context;

import androidx.preference.PreferenceManager;

/**
 * When enabled, ending the system DayDream while native Zidoo playback is paused ends the
 * session and returns to Plezy instead of leaving a black paused video frame.
 */
public final class ScreensaverBlackScreenHack {

    public static final String PREF_KEY = "screensaver_black_screen_hack";

    private ScreensaverBlackScreenHack() {
    }

    public static boolean isEnabled(Context context) {
        return PreferenceManager.getDefaultSharedPreferences(context.getApplicationContext())
                .getBoolean(PREF_KEY, true);
    }
}