package com.plezyplextozidoo;

import android.content.ContentResolver;
import android.content.Context;
import android.provider.Settings;
import android.util.Log;

/**
 * Resolves when the in-session pause overlay should activate, mirroring the user's
 * system screensaver / screen-off timeout when readable. No new app preference.
 */
public final class ScreensaverActivationTimeout {

    private static final String TAG = "SsActivateTimeout";

    /** Typical Android TV screensaver delay when no system value is available. */
    static final long DEFAULT_MS = 5 * 60 * 1000L;
    static final long MIN_MS = 30_000L;
    static final long MAX_MS = 60 * 60 * 1000L;

    private ScreensaverActivationTimeout() {
    }

    public static long resolveMs(Context context) {
        if (context == null) {
            return DEFAULT_MS;
        }
        ContentResolver cr = context.getApplicationContext().getContentResolver();
        long raw = readSecureLong(cr, "screensaver_timeout");
        if (raw <= 0) {
            raw = readSecureLong(cr, "screensaver_activate_delay");
        }
        if (raw <= 0) {
            try {
                raw = Settings.System.getLong(cr, Settings.System.SCREEN_OFF_TIMEOUT);
            } catch (Exception e) {
                Log.w(TAG, "SCREEN_OFF_TIMEOUT: " + e.getMessage());
                raw = -1;
            }
        }
        return normalize(raw);
    }

    /** Visible for tests. */
    static long normalize(long rawMs) {
        if (rawMs <= 0 || rawMs >= Integer.MAX_VALUE - 1000L) {
            return DEFAULT_MS;
        }
        if (rawMs < MIN_MS) {
            return MIN_MS;
        }
        if (rawMs > MAX_MS) {
            return MAX_MS;
        }
        return rawMs;
    }

    private static long readSecureLong(ContentResolver cr, String key) {
        try {
            return Settings.Secure.getLong(cr, key);
        } catch (Settings.SettingNotFoundException ignored) {
            return -1;
        } catch (Exception e) {
            Log.w(TAG, key + ": " + e.getMessage());
            return -1;
        }
    }
}
