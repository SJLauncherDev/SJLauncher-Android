package git.artdeell.mojo;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.widget.Toast;

import java.io.File;

/** Small SJ Launcher compatibility layer for the Mojo controls editor only. */
public final class Tools {
    private static final String TAG = "SJMojoControls";
    private static volatile Context appContext;
    public static volatile String CTRLMAP_PATH = "";

    private Tools() {}

    public static void initialize(Context context) {
        if (context == null) return;
        appContext = context.getApplicationContext();
        File directory = new File(appContext.getFilesDir(), "controls");
        if (!directory.exists() && !directory.mkdirs()) {
            Log.e(TAG, "Could not create controls directory: " + directory);
        }
        CTRLMAP_PATH = directory.getAbsolutePath();
    }

    public static boolean isValidString(String value) {
        return value != null && !value.trim().isEmpty() && !"null".equalsIgnoreCase(value.trim());
    }

    public static float dpToPx(float dp) {
        Context context = appContext;
        if (context == null) return dp;
        return dp * context.getResources().getDisplayMetrics().density;
    }

    public static float pxToDp(float px) {
        Context context = appContext;
        if (context == null) return px;
        float density = context.getResources().getDisplayMetrics().density;
        return density == 0f ? px : px / density;
    }

    public static void runOnUiThread(Runnable runnable) {
        if (runnable == null) return;
        Context context = appContext;
        if (context instanceof android.app.Activity) {
            ((android.app.Activity) context).runOnUiThread(runnable);
        } else if (Looper.myLooper() == Looper.getMainLooper()) {
            runnable.run();
        } else {
            new Handler(Looper.getMainLooper()).post(runnable);
        }
    }

    public static void showError(Context context, Throwable error) {
        showError(context, error, true);
    }

    public static void showError(Context context, Throwable error, boolean showToast) {
        if (error == null) return;
        Log.e(TAG, "Mojo controls operation failed", error);
        Context target = context != null ? context : appContext;
        if (showToast && target != null) {
            final String message = error.getLocalizedMessage() == null
                    ? error.getClass().getSimpleName() : error.getLocalizedMessage();
            Toast.makeText(target, message, Toast.LENGTH_LONG).show();
        }
    }
}
