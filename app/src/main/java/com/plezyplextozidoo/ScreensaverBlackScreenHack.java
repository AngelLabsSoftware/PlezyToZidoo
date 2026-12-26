package com.plezyplextozidoo;

import android.content.Context;

import androidx.preference.PreferenceManager;

/**
 * When enabled, dismissing the pause playback screensaver ends the Zidoo session and returns
 * to Plezy instead of leaving a paused video frame (black-screen workaround on some Z9X builds).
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