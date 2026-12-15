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
        synchronized (LOCK) {
            suppressSystemDream = suppress;
        }
    }

    public static boolean shouldSuppressSystemDream() {
        synchronized (LOCK) {
            return suppressSystemDream;
        }
    }
}
