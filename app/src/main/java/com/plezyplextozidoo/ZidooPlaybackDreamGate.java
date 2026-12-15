package com.plezyplextozidoo;

/**
 * Process-wide gate so {@link PlexArtDreamService} can abort immediately while a native
 * Zidoo playback session is active. Keeps DayDream available for idle/home when clear.
 *
 * <p>Owned by Play launch / genuine session-end paths only — not by flaky status polls.
 */
public final class ZidooPlaybackDreamGate {

    private static final Object LOCK = new Object();
    private static boolean suppressSystemDream;

    private ZidooPlaybackDreamGate() {
    }

    /** Test helper — prefer {@link #setSuppressSystemDream(boolean, String, String)}. */
    public static void setSuppressSystemDream(boolean suppress) {
        setSuppressSystemDream(suppress, "unspecified", "test_or_legacy");
    }

    public static void setSuppressSystemDream(boolean suppress, String reason, String caller) {
        boolean previous;
        synchronized (LOCK) {
            previous = suppressSystemDream;
            suppressSystemDream = suppress;
        }
        if (previous != suppress) {
            ScreensaverDiag.log("dream_gate",
                    "suppress=" + suppress,
                    "previous=" + previous,
                    "reason=" + (reason != null ? reason : ""),
                    "caller=" + (caller != null ? caller : ""));
        }
    }

    public static boolean shouldSuppressSystemDream() {
        synchronized (LOCK) {
            return suppressSystemDream;
        }
    }
}
