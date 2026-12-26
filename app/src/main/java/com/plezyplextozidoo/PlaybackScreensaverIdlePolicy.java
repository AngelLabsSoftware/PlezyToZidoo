package com.plezyplextozidoo;

import android.os.SystemClock;

/**
 * Pure helpers for pause-only overlay idle timing (monotonic clock).
 * Keeps dismiss → poll → show decisions unit-testable without WindowManager.
 */
public final class PlaybackScreensaverIdlePolicy {

    private PlaybackScreensaverIdlePolicy() {
    }

    /** Monotonic millis suitable for inactivity intervals. */
    public static long nowElapsedRealtime() {
        return SystemClock.elapsedRealtime();
    }

    /**
     * Whether the overlay should activate / re-show for the current poll or queued show.
     *
     * @param pausedSinceElapsedMs {@link SystemClock#elapsedRealtime()} when pause (or dismiss
     *                             reset) was observed; {@code < 0} means timer not armed
     */
    public static boolean shouldActivateOverlay(
            boolean sessionActive,
            boolean paused,
            boolean resumePending,
            long pausedSinceElapsedMs,
            long nowElapsedMs,
            long timeoutMs) {
        if (!sessionActive || !paused || resumePending) {
            return false;
        }
        if (pausedSinceElapsedMs < 0 || timeoutMs <= 0) {
            return false;
        }
        return (nowElapsedMs - pausedSinceElapsedMs) >= timeoutMs;
    }

    /** Absolute deadline (elapsedRealtime) when overlay becomes eligible; {@code -1} if unarmed. */
    public static long inactivityDeadline(long pausedSinceElapsedMs, long timeoutMs) {
        if (pausedSinceElapsedMs < 0 || timeoutMs <= 0) {
            return -1;
        }
        return pausedSinceElapsedMs + timeoutMs;
    }
}
