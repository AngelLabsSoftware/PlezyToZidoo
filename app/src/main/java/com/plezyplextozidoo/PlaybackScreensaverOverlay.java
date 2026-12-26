package com.plezyplextozidoo;

import android.content.Context;
import android.graphics.PixelFormat;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.util.Log;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;

/**
 * Full-screen {@link WindowManager} overlay that hosts {@link ScreensaverRenderer} above a
 * paused native Zidoo player without using DayDream (so the paused video plane stays intact).
 */
public class PlaybackScreensaverOverlay {

    public interface Listener {
        /**
         * D-pad / Select / Back dismiss without resume.
         *
         * @return {@code true} to keep the overlay attached (caller ends the playback session).
         */
        boolean onDismissOnly();

        /** Play — remove overlay and resume Zidoo once (caller issues a single resume). */
        void onDismissAndResume();

        /**
         * Called on the UI thread immediately before {@link WindowManager#addView}.
         * Return false to abort a queued show after dismiss / timer reset / resume pending.
         */
        default boolean stillEligibleToShow() {
            return true;
        }
    }

    private static final String TAG = "PlaybackSsOverlay";

    private final Context appContext;
    private final WindowManager windowManager;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private Listener listener;
    private FrameLayout root;
    private View scene;
    private ScreensaverRenderer renderer;
    private WindowManager.LayoutParams layoutParams;
    private boolean attached;
    /** KeyCode whose ACTION_DOWN we already handled; consume matching ACTION_UP. */
    private int handledKeyDown = -1;
    private boolean resumeIssued;
    /** Prevents dismiss/recreate thrash from key repeats or double DOWN before detach. */
    private boolean dismissIssued;

    public PlaybackScreensaverOverlay(Context context) {
        this.appContext = context.getApplicationContext();
        this.windowManager = (WindowManager) appContext.getSystemService(Context.WINDOW_SERVICE);
    }

    public void setListener(Listener listener) {
        this.listener = listener;
    }

    public static boolean canDrawOverlays(Context context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) {
            return true;
        }
        return Settings.canDrawOverlays(context);
    }

    public boolean isShowing() {
        return attached;
    }

    public void show() {
        mainHandler.post(() -> {
            if (attached) {
                return;
            }
            Listener gate = listener;
            if (gate != null && !gate.stillEligibleToShow()) {
                ScreensaverDiag.log("overlay_show_aborted", "reason=not_eligible");
                return;
            }
            if (!canDrawOverlays(appContext)) {
                Log.w(TAG, "Overlay permission missing; not showing playback screensaver");
                return;
            }
            ensureViews();
            // Fresh attach after Play cleared resume-pending / idle deadline revalidated.
            resumeIssued = false;
            dismissIssued = false;
            handledKeyDown = -1;
            try {
                ScreensaverDiag.init(appContext);
                ScreensaverDiag.log("overlay_show_begin",
                        "format=OPAQUE",
                        "focusable=true",
                        "gate=" + ZidooPlaybackDreamGate.shouldSuppressSystemDream());
                ScreensaverDiag.logDisplaySnapshot(appContext, "overlay_show_display_before");
                // Re-check after logging in case dismiss raced onto this queue.
                if (gate != null && !gate.stillEligibleToShow()) {
                    ScreensaverDiag.log("overlay_show_aborted", "reason=not_eligible_before_attach");
                    return;
                }
                windowManager.addView(root, layoutParams);
                attached = true;
                boolean focusOk = root.requestFocus();
                if (renderer != null) {
                    renderer.start();
                }
                Log.i(TAG, "Playback screensaver overlay shown");
                ScreensaverDiag.log("overlay_show",
                        "reason=timeout_or_reshow",
                        "focusOk=" + focusOk,
                        "hasFocus=" + root.hasFocus(),
                        "gate=" + ZidooPlaybackDreamGate.shouldSuppressSystemDream());
                ScreensaverDiag.logDisplaySnapshot(appContext, "overlay_show_display_after");
            } catch (Exception e) {
                Log.w(TAG, "Failed to add overlay: " + e.getMessage());
                ScreensaverDiag.log("overlay_show_fail", "err=" + e.getMessage());
                attached = false;
                stopRenderer();
            }
        });
    }

    public void hide() {
        mainHandler.post(this::hideInternal);
    }

    public void destroy() {
        mainHandler.post(() -> {
            hideInternal();
            listener = null;
            root = null;
            scene = null;
            layoutParams = null;
        });
    }

    private void ensureViews() {
        if (root != null && scene != null && renderer != null && layoutParams != null) {
            return;
        }

        scene = View.inflate(appContext, R.layout.screensaver_scene, null);
        renderer = new ScreensaverRenderer(appContext, scene);

        root = new FrameLayout(appContext) {
            @Override
            public boolean dispatchKeyEvent(KeyEvent event) {
                if (onRootKey(this, event.getKeyCode(), event)) {
                    return true;
                }
                return super.dispatchKeyEvent(event);
            }
        };
        root.setFocusable(true);
        root.setFocusableInTouchMode(true);
        root.setDescendantFocusability(FrameLayout.FOCUS_BLOCK_DESCENDANTS);
        root.addView(scene, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT));

        int type = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                : WindowManager.LayoutParams.TYPE_PHONE;

        layoutParams = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                type,
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
                        | WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
                PixelFormat.OPAQUE);
        layoutParams.gravity = Gravity.TOP | Gravity.START;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            layoutParams.layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        }
    }

    private boolean onRootKey(View v, int keyCode, KeyEvent event) {
        if (!attached) {
            return false;
        }
        int action = event.getAction();
        if (action == KeyEvent.ACTION_DOWN) {
            // Key repeats / held arrow must not thrash dismiss → recreate.
            if (event.getRepeatCount() > 0) {
                return true;
            }
            if (isPlayResumeKey(keyCode)) {
                handledKeyDown = keyCode;
                dismissAndResumeOnce();
                return true;
            }
            if (isDismissOnlyKey(keyCode) || shouldConsumeWhileShowing(keyCode)) {
                handledKeyDown = keyCode;
                if (isDismissOnlyKey(keyCode)) {
                    dismissOnlyOnce();
                }
                // Non-dismiss media keys (FF/RW etc.): consume so Zidoo does not seek under overlay.
                return true;
            }
            // Consume everything else while showing to avoid unintended player commands.
            handledKeyDown = keyCode;
            return true;
        }
        if (action == KeyEvent.ACTION_UP) {
            if (keyCode == handledKeyDown) {
                handledKeyDown = -1;
                return true;
            }
            // Pending key-up after dismiss/hide: always consume while we still own the window.
            return true;
        }
        return true;
    }

    static boolean isDismissOnlyKey(int keyCode) {
        switch (keyCode) {
            case KeyEvent.KEYCODE_DPAD_UP:
            case KeyEvent.KEYCODE_DPAD_DOWN:
            case KeyEvent.KEYCODE_DPAD_LEFT:
            case KeyEvent.KEYCODE_DPAD_RIGHT:
            case KeyEvent.KEYCODE_DPAD_CENTER:
            case KeyEvent.KEYCODE_ENTER:
            case KeyEvent.KEYCODE_NUMPAD_ENTER:
            case KeyEvent.KEYCODE_BACK:
            case KeyEvent.KEYCODE_ESCAPE:
            case KeyEvent.KEYCODE_MEDIA_PAUSE:
                return true;
            default:
                return false;
        }
    }

    static boolean isPlayResumeKey(int keyCode) {
        switch (keyCode) {
            case KeyEvent.KEYCODE_MEDIA_PLAY:
            case KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE:
                return true;
            default:
                return false;
        }
    }

    static boolean shouldConsumeWhileShowing(int keyCode) {
        switch (keyCode) {
            case KeyEvent.KEYCODE_MEDIA_FAST_FORWARD:
            case KeyEvent.KEYCODE_MEDIA_REWIND:
            case KeyEvent.KEYCODE_MEDIA_NEXT:
            case KeyEvent.KEYCODE_MEDIA_PREVIOUS:
            case KeyEvent.KEYCODE_MEDIA_STOP:
            case KeyEvent.KEYCODE_MEDIA_SKIP_FORWARD:
            case KeyEvent.KEYCODE_MEDIA_SKIP_BACKWARD:
            case KeyEvent.KEYCODE_MEDIA_STEP_FORWARD:
            case KeyEvent.KEYCODE_MEDIA_STEP_BACKWARD:
                return true;
            default:
                return false;
        }
    }

    /**
     * Visible for tests: first DOWN dismisses; repeats and post-dismiss DOWN must not.
     */
    static boolean shouldHandleDismissDown(boolean attached, boolean dismissIssued, int repeatCount) {
        return attached && !dismissIssued && repeatCount == 0;
    }

    private void dismissOnlyOnce() {
        if (!shouldHandleDismissDown(attached, dismissIssued, 0)) {
            return;
        }
        dismissIssued = true;
        // Notify listener first so Play resets the idle timer BEFORE hide / poll / queued show.
        boolean retainOverlay = false;
        Listener l = listener;
        if (l != null) {
            retainOverlay = l.onDismissOnly();
        }
        ScreensaverDiag.log("overlay_dismiss_only",
                "retain=" + retainOverlay,
                "gate=" + ZidooPlaybackDreamGate.shouldSuppressSystemDream());
        ScreensaverDiag.logDisplaySnapshot(appContext, "overlay_dismiss_only_display");
        if (!retainOverlay) {
            hideInternal("dismiss_only");
        }
    }

    private void dismissAndResumeOnce() {
        if (!attached) {
            return;
        }
        if (resumeIssued || dismissIssued) {
            return;
        }
        resumeIssued = true;
        dismissIssued = true;
        Listener l = listener;
        if (l != null) {
            l.onDismissAndResume();
        }
        ScreensaverDiag.log("overlay_dismiss_resume",
                "gate=" + ZidooPlaybackDreamGate.shouldSuppressSystemDream());
        ScreensaverDiag.logDisplaySnapshot(appContext, "overlay_dismiss_resume_display");
        hideInternal("dismiss_resume");
    }

    private void hideInternal() {
        hideInternal("hide");
    }

    private void hideInternal(String reason) {
        stopRenderer();
        if (!attached || root == null) {
            attached = false;
            return;
        }
        try {
            windowManager.removeView(root);
        } catch (Exception e) {
            Log.w(TAG, "Failed to remove overlay: " + e.getMessage());
            ScreensaverDiag.log("overlay_hide_fail", "reason=" + reason, "err=" + e.getMessage());
        }
        attached = false;
        handledKeyDown = -1;
        Log.i(TAG, "Playback screensaver overlay hidden");
        ScreensaverDiag.log("overlay_hide", "reason=" + reason,
                "gate=" + ZidooPlaybackDreamGate.shouldSuppressSystemDream());
        ScreensaverDiag.logDisplaySnapshot(appContext, "overlay_hide_display");
    }

    private void stopRenderer() {
        if (renderer != null) {
            try {
                renderer.stop();
            } catch (Exception e) {
                Log.w(TAG, "renderer.stop: " + e.getMessage());
            }
        }
    }
}
