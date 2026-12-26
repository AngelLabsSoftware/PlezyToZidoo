package com.plezyplextozidoo;

import android.content.Context;
import android.os.Build;
import android.os.Process;
import android.util.DisplayMetrics;
import android.util.Log;
import android.view.Display;
import android.view.WindowManager;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Diagnostic logging for Option A screensaver black-screen investigation.
 * Tag {@code Pp2zSsDiag}; mirrors lines to app external files {@code pp2z-ss-diag.log}.
 * Logging only — no behaviour changes.
 */
public final class ScreensaverDiag {

    public static final String TAG = "Pp2zSsDiag";
    private static final String LOG_FILE = "pp2z-ss-diag.log";
    private static final Object LOCK = new Object();
    private static final ExecutorService IO =
            Executors.newSingleThreadExecutor(r -> {
                Thread t = new Thread(r, "Pp2zSsDiagIo");
                t.setDaemon(true);
                return t;
            });

    private static volatile Context appContext;
    private static volatile String versionLabel = "?";

    private ScreensaverDiag() {
    }

    public static void init(Context context) {
        if (context == null) {
            return;
        }
        Context app = context.getApplicationContext();
        appContext = app;
        try {
            versionLabel = BuildConfig.VERSION_NAME + " (" + BuildConfig.VERSION_CODE + ")";
        } catch (Throwable t) {
            versionLabel = "?";
        }
        int uid = -1;
        try {
            uid = Process.myUid();
        } catch (Throwable ignored) {
        }
        log("diag_init",
                "pid=" + pidSafe(),
                "uid=" + uid,
                "version=" + versionLabel,
                "sdk=" + Build.VERSION.SDK_INT,
                "model=" + safe(Build.MODEL),
                "gate=" + ZidooPlaybackDreamGate.shouldSuppressSystemDream());
        File lf = logFile(app);
        if (lf != null) {
            log("diag_log_file", "path=" + lf.getAbsolutePath());
        }
        logDisplaySnapshot(app, "diag_init_display");
    }

    public static void log(String event, String... fields) {
        StringBuilder sb = new StringBuilder(160);
        sb.append(event);
        if (fields != null) {
            for (String f : fields) {
                if (f != null && !f.isEmpty()) {
                    sb.append(' ').append(f);
                }
            }
        }
        sb.append(" pid=").append(pidSafe());
        sb.append(" v=").append(versionLabel);
        String line = sb.toString();
        try {
            Log.i(TAG, line);
        } catch (Throwable ignored) {
            // Unit tests without Robolectric cannot call android.util.Log.
        }
        appendFile(line);
    }

    private static int pidSafe() {
        try {
            return Process.myPid();
        } catch (Throwable t) {
            return -1;
        }
    }

    public static void logDisplaySnapshot(Context context, String event) {
        if (context == null) {
            return;
        }
        try {
            WindowManager wm = (WindowManager) context.getApplicationContext()
                    .getSystemService(Context.WINDOW_SERVICE);
            if (wm == null) {
                log(event, "display=unavailable");
                return;
            }
            Display display = wm.getDefaultDisplay();
            DisplayMetrics metrics = new DisplayMetrics();
            display.getRealMetrics(metrics);
            String modeInfo = "w=" + metrics.widthPixels + " h=" + metrics.heightPixels
                    + " dens=" + metrics.densityDpi;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                Display.Mode mode = display.getMode();
                modeInfo += " modeId=" + mode.getModeId()
                        + " modeW=" + mode.getPhysicalWidth()
                        + " modeH=" + mode.getPhysicalHeight()
                        + " hz=" + mode.getRefreshRate();
            } else {
                modeInfo += " hz=" + display.getRefreshRate();
            }
            log(event, modeInfo);
        } catch (Throwable t) {
            log(event, "display_err=" + safe(t.getMessage()));
        }
    }

    public static File logFile(Context context) {
        if (context == null) {
            return null;
        }
        File dir = context.getApplicationContext().getExternalFilesDir(null);
        if (dir == null) {
            dir = context.getApplicationContext().getFilesDir();
        }
        return new File(dir, LOG_FILE);
    }

    private static void appendFile(String line) {
        final Context ctx = appContext;
        if (ctx == null) {
            return;
        }
        IO.execute(() -> {
            synchronized (LOCK) {
                File out = logFile(ctx);
                if (out == null) {
                    return;
                }
                try {
                    File parent = out.getParentFile();
                    if (parent != null && !parent.exists()) {
                        //noinspection ResultOfMethodCallIgnored
                        parent.mkdirs();
                    }
                    String ts = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US)
                            .format(new Date());
                    try (OutputStreamWriter w = new OutputStreamWriter(
                            new FileOutputStream(out, true), StandardCharsets.UTF_8)) {
                        w.write(ts);
                        w.write(' ');
                        w.write(line);
                        w.write('\n');
                    }
                } catch (Throwable ignored) {
                    // Never break playback for diag I/O.
                }
            }
        });
    }

    private static String safe(String s) {
        if (s == null) {
            return "";
        }
        return s.replace('\n', ' ').replace('\r', ' ');
    }
}
