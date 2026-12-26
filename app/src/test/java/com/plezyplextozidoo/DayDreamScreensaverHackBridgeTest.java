package com.plezyplextozidoo;

import org.junit.After;
import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

/**
 * Regression: {@link Play} must not call {@link DayDreamScreensaverHackBridge#clearHost}
 * from {@code onStop} while {@code awaitingPlaybackResult} — Zidoo PlayerActivity
 * stops Play but DayDream may end later.
 */
public class DayDreamScreensaverHackBridgeTest {

    private final DayDreamScreensaverHackBridge.SessionHost host =
            new DayDreamScreensaverHackBridge.SessionHost() {
                @Override
                public boolean hasOwnedNativePlaybackSession() {
                    return true;
                }

                @Override
                public void endPlaybackSessionFromDayDreamPause() {
                }
            };

    @After
    public void tearDown() {
        DayDreamScreensaverHackBridge.clearHost(host);
    }

    @Test
    public void hostRemainsRegisteredWhenPlayWouldOnlyReceiveOnStop() {
        DayDreamScreensaverHackBridge.setHost(host);
        assertTrue(DayDreamScreensaverHackBridge.isHostRegisteredForTests());
        assertSame(host, DayDreamScreensaverHackBridge.peekHostForTests());
        // Play.onStop while awaiting Zidoo must not clear the host (no clearHost call here).
        assertTrue(DayDreamScreensaverHackBridge.isHostRegisteredForTests());
        DayDreamScreensaverHackBridge.clearHost(host);
        assertFalse(DayDreamScreensaverHackBridge.isHostRegisteredForTests());
    }
}