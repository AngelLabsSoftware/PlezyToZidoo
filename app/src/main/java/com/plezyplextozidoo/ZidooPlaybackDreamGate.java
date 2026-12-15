package com.plezyplextozidoo;

/**
 * Process-wide gate so {@link PlexArtDreamService} can abort immediately while a native
 * Zidoo playback session is active. Keeps DayDream available for idle/home when clear.
 */
public final class ZidooPlaybackDreamGate {

    private static final Object LOCK = new Object();
    private static boolean suppressSystemDream;

    private ZidooPlaybackDreamGate() {
    }

    public static void setSuppressSystemDream(boolean suppress) {
        boolean previous;
        synchronized (LOCK) {
            previous = suppressSystemDream;
            suppressSystemDream = suppress;
        }
        if (previous != suppress) {
            ScreensaverDiag.log("dream_gate",
                    "suppress=" + suppress,
                    "previous=" + previous);
        }
    }

    public static boolean shouldSuppressSystemDream() {
        synchronized (LOCK) {
            return suppressSystemDream;
        }
    }
}
