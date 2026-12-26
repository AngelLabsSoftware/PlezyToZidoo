package com.plezyplextozidoo;

import android.content.Context;
import android.util.Log;

/**
 * Links {@link PlexArtDreamService} stop events to an active {@link Play} Zidoo session.
 * Does not use the later pause-overlay / DreamGate architecture.
 */
public final class DayDreamScreensaverHackBridge {

    private static final String TAG = "DayDreamSsHack";

    public interface SessionHost {
        boolean hasOwnedNativePlaybackSession();

        void endPlaybackSessionFromDayDreamPause();
    }

    private static volatile SessionHost host;
    private static volatile boolean lastSessionActive;
    private static volatile boolean lastPaused;

    private DayDreamScreensaverHackBridge() {
    }

    public static void setHost(SessionHost sessionHost) {
        host = sessionHost;
    }

    public static void clearHost(SessionHost sessionHost) {
        if (host == sessionHost) {
            host = null;
        }
    }

    /** Test-only: whether a session host is still registered (e.g. after Play {@code onStop}). */
    static boolean isHostRegisteredForTests() {
        return host != null;
    }

    static SessionHost peekHostForTests() {
        return host;
    }

    static void updatePlaybackState(boolean sessionActive, boolean paused) {
        lastSessionActive = sessionActive;
        lastPaused = paused;
    }

    /** Called from {@link PlexArtDreamService} when the system screensaver ends. */
    public static void onDayDreamStopped(Context context) {
        if (!ScreensaverBlackScreenHack.isEnabled(context)) {
            return;
        }
        SessionHost sessionHost = host;
        if (sessionHost == null || !sessionHost.hasOwnedNativePlaybackSession()) {
            return;
        }
        new Thread(() -> {
            boolean paused = Play.queryZidooPausedFromLocalApi();
            if (!paused) {
                paused = lastSessionActive && lastPaused;
            }
            if (!paused || !lastSessionActive) {
                Log.d(TAG, "DayDream stopped but playback not paused-in-session; no hack action");
                return;
            }
            SessionHost active = host;
            if (active != null) {
                Log.i(TAG, "DayDream stopped during paused playback; ending owned session");
                active.endPlaybackSessionFromDayDreamPause();
            }
        }, "daydream-hack-check").start();
    }
}