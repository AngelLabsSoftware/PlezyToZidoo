package com.plezyplextozidoo;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * Regression: dismiss must reset the inactivity deadline so the poller / queued show
 * cannot recreate the overlay within one poll (~1s).
 */
public class PlaybackScreensaverIdlePolicyTest {

    @Test
    public void shouldActivate_requiresSessionPausedAndDeadline() {
        long timeout = 60_000L;
        long pausedSince = 1_000L;
        assertFalse(PlaybackScreensaverIdlePolicy.shouldActivateOverlay(
                false, true, false, pausedSince, pausedSince + timeout, timeout));
        assertFalse(PlaybackScreensaverIdlePolicy.shouldActivateOverlay(
                true, false, false, pausedSince, pausedSince + timeout, timeout));
        assertFalse(PlaybackScreensaverIdlePolicy.shouldActivateOverlay(
                true, true, false, -1, pausedSince + timeout, timeout));
        assertFalse(PlaybackScreensaverIdlePolicy.shouldActivateOverlay(
                true, true, false, pausedSince, pausedSince + timeout - 1, timeout));
        assertTrue(PlaybackScreensaverIdlePolicy.shouldActivateOverlay(
                true, true, false, pausedSince, pausedSince + timeout, timeout));
    }

    @Test
    public void dismissReset_blocksImmediateReshowUntilFullTimeout() {
        long timeout = 30_000L;
        long pauseAt = 10_000L;
        // Already past original deadline (overlay was showing).
        assertTrue(PlaybackScreensaverIdlePolicy.shouldActivateOverlay(
                true, true, false, pauseAt, pauseAt + timeout + 5_000L, timeout));

        // User dismiss → reset pausedSince to "now" (monotonic).
        long dismissAt = pauseAt + timeout + 5_000L;
        long resetSince = dismissAt;
        // Next poll ~1s later must NOT re-show.
        assertFalse(PlaybackScreensaverIdlePolicy.shouldActivateOverlay(
                true, true, false, resetSince, dismissAt + 1_000L, timeout));
        // Full timeout after dismiss is required again.
        assertTrue(PlaybackScreensaverIdlePolicy.shouldActivateOverlay(
                true, true, false, resetSince, resetSince + timeout, timeout));
    }

    @Test
    public void resumePending_blocksActivationEvenPastDeadline() {
        long timeout = 60_000L;
        long pausedSince = 1_000L;
        assertFalse(PlaybackScreensaverIdlePolicy.shouldActivateOverlay(
                true, true, true, pausedSince, pausedSince + timeout, timeout));
    }

    @Test
    public void inactivityDeadline_tracksOldAndNewOnDismiss() {
        long timeout = 45_000L;
        long oldSince = 100_000L;
        long oldDeadline = PlaybackScreensaverIdlePolicy.inactivityDeadline(oldSince, timeout);
        assertEquals(145_000L, oldDeadline);

        long newSince = 200_000L;
        long newDeadline = PlaybackScreensaverIdlePolicy.inactivityDeadline(newSince, timeout);
        assertEquals(245_000L, newDeadline);
        assertTrue(newDeadline > oldDeadline);
        assertEquals(-1L, PlaybackScreensaverIdlePolicy.inactivityDeadline(-1, timeout));
    }

    @Test
    public void keyRepeat_mustNotRetriggerDismiss() {
        assertTrue(PlaybackScreensaverOverlay.shouldHandleDismissDown(true, false, 0));
        assertFalse(PlaybackScreensaverOverlay.shouldHandleDismissDown(true, false, 1));
        assertFalse(PlaybackScreensaverOverlay.shouldHandleDismissDown(true, true, 0));
        assertFalse(PlaybackScreensaverOverlay.shouldHandleDismissDown(false, false, 0));
    }
}
