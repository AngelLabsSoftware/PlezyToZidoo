package com.plezyplextozidoo;

import android.view.KeyEvent;

import org.junit.After;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class PlaybackScreensaverOverlayTest {

    @After
    public void tearDown() {
        ZidooPlaybackDreamGate.setSuppressSystemDream(false);
    }

    @Test
    public void dismissOnlyKeys_coverRemoteNavSelectBack() {
        assertTrue(PlaybackScreensaverOverlay.isDismissOnlyKey(KeyEvent.KEYCODE_DPAD_UP));
        assertTrue(PlaybackScreensaverOverlay.isDismissOnlyKey(KeyEvent.KEYCODE_DPAD_DOWN));
        assertTrue(PlaybackScreensaverOverlay.isDismissOnlyKey(KeyEvent.KEYCODE_DPAD_LEFT));
        assertTrue(PlaybackScreensaverOverlay.isDismissOnlyKey(KeyEvent.KEYCODE_DPAD_RIGHT));
        assertTrue(PlaybackScreensaverOverlay.isDismissOnlyKey(KeyEvent.KEYCODE_DPAD_CENTER));
        assertTrue(PlaybackScreensaverOverlay.isDismissOnlyKey(KeyEvent.KEYCODE_ENTER));
        assertTrue(PlaybackScreensaverOverlay.isDismissOnlyKey(KeyEvent.KEYCODE_BACK));
        assertFalse(PlaybackScreensaverOverlay.isDismissOnlyKey(KeyEvent.KEYCODE_MEDIA_PLAY));
    }

    @Test
    public void playResumeKeys_areDistinctFromSelect() {
        assertTrue(PlaybackScreensaverOverlay.isPlayResumeKey(KeyEvent.KEYCODE_MEDIA_PLAY));
        assertTrue(PlaybackScreensaverOverlay.isPlayResumeKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE));
        assertFalse(PlaybackScreensaverOverlay.isPlayResumeKey(KeyEvent.KEYCODE_DPAD_CENTER));
        assertFalse(PlaybackScreensaverOverlay.isPlayResumeKey(KeyEvent.KEYCODE_BACK));
    }

    @Test
    public void dreamGate_defaultsClearAndToggles() {
        assertFalse(ZidooPlaybackDreamGate.shouldSuppressSystemDream());
        ZidooPlaybackDreamGate.setSuppressSystemDream(true);
        assertTrue(ZidooPlaybackDreamGate.shouldSuppressSystemDream());
        ZidooPlaybackDreamGate.setSuppressSystemDream(false);
        assertFalse(ZidooPlaybackDreamGate.shouldSuppressSystemDream());
    }

    @Test
    public void activationTimeout_normalizesNeverAndTinyValues() {
        assertEquals(ScreensaverActivationTimeout.DEFAULT_MS,
                ScreensaverActivationTimeout.normalize(-1));
        assertEquals(ScreensaverActivationTimeout.DEFAULT_MS,
                ScreensaverActivationTimeout.normalize(Integer.MAX_VALUE));
        assertEquals(ScreensaverActivationTimeout.MIN_MS,
                ScreensaverActivationTimeout.normalize(1000));
        assertEquals(120_000L, ScreensaverActivationTimeout.normalize(120_000L));
        assertEquals(ScreensaverActivationTimeout.MAX_MS,
                ScreensaverActivationTimeout.normalize(ScreensaverActivationTimeout.MAX_MS + 1));
    }

    @Test
    public void isZidooPaused_prefersStatusOverPosition() {
        assertTrue(Play.isZidooPaused(2, null, false));
        assertTrue(Play.isZidooPaused(3, null, false));
        assertFalse(Play.isZidooPaused(1, null, true));
        assertTrue(Play.isZidooPaused(null, "paused", false));
        assertFalse(Play.isZidooPaused(null, "playing", true));
        assertTrue(Play.isZidooPaused(null, null, true));
        assertFalse(Play.isZidooPaused(null, null, false));
        // status 0 falls through to frozen playhead (do not treat as hard "not paused")
        assertTrue(Play.isZidooPaused(0, null, true));
        assertFalse(Play.isZidooPaused(0, null, false));
    }

    @Test
    public void dreamGate_logsReasonCallerOnChange() {
        ZidooPlaybackDreamGate.setSuppressSystemDream(false, "reset", "test");
        assertFalse(ZidooPlaybackDreamGate.shouldSuppressSystemDream());
        ZidooPlaybackDreamGate.setSuppressSystemDream(true, "zidoo_launch", "Play.playButton");
        assertTrue(ZidooPlaybackDreamGate.shouldSuppressSystemDream());
        ZidooPlaybackDreamGate.setSuppressSystemDream(false, "zidoo_activity_result", "Play.stopProgressPoller");
        assertFalse(ZidooPlaybackDreamGate.shouldSuppressSystemDream());
    }

    @Test
    public void pollerIntegration_afterDismissReset_noActivateUntilTimeout() {
        // Mirrors updatePlaybackScreensaverFromPoll + dismiss callback using IdlePolicy.
        long timeoutMs = ScreensaverActivationTimeout.MIN_MS;
        long pauseAt = 1_000_000L;
        long afterTimeout = pauseAt + timeoutMs;
        assertTrue("overlay should arm after idle",
                PlaybackScreensaverIdlePolicy.shouldActivateOverlay(
                        true, true, false, pauseAt, afterTimeout, timeoutMs));

        // dismiss_only_callback → resetPlaybackScreensaverIdleTimer (monotonic now).
        long dismissAt = afterTimeout + 250L;
        long pausedSinceAfterDismiss = dismissAt;
        long pollOneSecondLater = dismissAt + 1_000L;
        assertFalse("poll ~1s after dismiss must not recreate overlay",
                PlaybackScreensaverIdlePolicy.shouldActivateOverlay(
                        true, true, false, pausedSinceAfterDismiss, pollOneSecondLater, timeoutMs));

        long queuedShowAttempt = dismissAt + 50L;
        assertFalse("queued show after reset must abort",
                PlaybackScreensaverIdlePolicy.shouldActivateOverlay(
                        true, true, false, pausedSinceAfterDismiss, queuedShowAttempt, timeoutMs));
    }

    @Test
    public void pollerIntegration_resumePending_blocksUntilPlayingClears() {
        long timeoutMs = 60_000L;
        long pausedSince = 50_000L;
        assertFalse(PlaybackScreensaverIdlePolicy.shouldActivateOverlay(
                true, true, true, pausedSince, pausedSince + timeoutMs, timeoutMs));
        // After poll sees playing: resumePending=false and timer cleared (pausedSince=-1).
        assertFalse(PlaybackScreensaverIdlePolicy.shouldActivateOverlay(
                true, false, false, -1, pausedSince + timeoutMs, timeoutMs));
    }
}
