package com.plezyplextozidoo;

import android.os.Build;
import android.service.dreams.DreamService;
import android.util.Log;
import android.view.View;

/**
 * DayDream / screensaver entry point selectable from Android Settings → Screensaver
 * (including Zidoo Advanced / Android Settings). Uses {@link ScreensaverRenderer}.
 * Aborts immediately while a native Zidoo session is active so the pause overlay owns
 * in-session artwork instead of this dream covering the video plane.
 */
public class PlexArtDreamService extends DreamService {

    private static final String TAG = "PlexArtDream";

    private ScreensaverRenderer renderer;

    @Override
    public void onAttachedToWindow() {
        super.onAttachedToWindow();
        ScreensaverDiag.init(getApplicationContext());
        boolean gate = ZidooPlaybackDreamGate.shouldSuppressSystemDream();
        ScreensaverDiag.log("dream_attach", "gate=" + gate);
        ScreensaverDiag.logDisplaySnapshot(getApplicationContext(), "dream_attach_display");
        if (gate) {
            Log.i(TAG, "Abort DayDream: Zidoo playback session active");
            ScreensaverDiag.log("dream_abort", "phase=attach", "gate=true");
            finish();
            return;
        }
        setInteractive(false);
        setFullscreen(true);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            setScreenBright(true);
        }

        SecureStorage.removeLegacyPlaintextPassword(getApplicationContext());
        SecureStorage.migrateSmbPasswords(getApplicationContext());
        String deviceId = SecureStorage.getDeviceId(getApplicationContext());
        PlexApi.setClientIdentity(Build.MODEL, deviceId, BuildConfig.VERSION_NAME);

        View root = View.inflate(this, R.layout.screensaver_scene, null);
        setContentView(root);
        renderer = new ScreensaverRenderer(this, root);
        ScreensaverDiag.log("dream_content_set", "gate=false");
    }

    @Override
    public void onDreamingStarted() {
        super.onDreamingStarted();
        boolean gate = ZidooPlaybackDreamGate.shouldSuppressSystemDream();
        ScreensaverDiag.log("dream_start", "gate=" + gate);
        if (gate) {
            Log.i(TAG, "Abort DayDream on start: Zidoo playback session active");
            if (renderer != null) {
                renderer.stop();
                renderer = null;
            }
            ScreensaverDiag.log("dream_abort", "phase=start", "gate=true");
            finish();
            return;
        }
        if (renderer != null) {
            renderer.start();
        }
    }

    @Override
    public void onDreamingStopped() {
        ScreensaverDiag.log("dream_stop",
                "gate=" + ZidooPlaybackDreamGate.shouldSuppressSystemDream());
        ScreensaverDiag.logDisplaySnapshot(getApplicationContext(), "dream_stop_display");
        if (renderer != null) {
            renderer.stop();
        }
        super.onDreamingStopped();
    }

    @Override
    public void onDetachedFromWindow() {
        ScreensaverDiag.log("dream_detach",
                "gate=" + ZidooPlaybackDreamGate.shouldSuppressSystemDream());
        if (renderer != null) {
            renderer.stop();
            renderer = null;
        }
        super.onDetachedFromWindow();
    }
}
