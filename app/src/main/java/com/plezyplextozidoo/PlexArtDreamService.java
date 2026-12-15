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
        if (ZidooPlaybackDreamGate.shouldSuppressSystemDream()) {
            Log.i(TAG, "Abort DayDream: Zidoo playback session active");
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
    }

    @Override
    public void onDreamingStarted() {
        super.onDreamingStarted();
        if (ZidooPlaybackDreamGate.shouldSuppressSystemDream()) {
            Log.i(TAG, "Abort DayDream on start: Zidoo playback session active");
            if (renderer != null) {
                renderer.stop();
                renderer = null;
            }
            finish();
            return;
        }
        if (renderer != null) {
            renderer.start();
        }
    }

    @Override
    public void onDreamingStopped() {
        if (renderer != null) {
            renderer.stop();
        }
        super.onDreamingStopped();
    }

    @Override
    public void onDetachedFromWindow() {
        if (renderer != null) {
            renderer.stop();
            renderer = null;
        }
        super.onDetachedFromWindow();
    }
}
