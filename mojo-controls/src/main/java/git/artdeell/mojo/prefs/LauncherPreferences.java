package git.artdeell.mojo.prefs;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.preference.PreferenceManager;

/**
 * SJ-backed subset of Mojo preferences used by the controls editor.
 * This deliberately does not import Mojo's launcher-wide settings system.
 */
public final class LauncherPreferences {
    private static final String KEY_BUTTON_TRANSPARENCY = "mojo_controls_button_transparency";
    private static final String KEY_BUTTON_SIZE = "mojo_controls_button_size";
    private static final String KEY_BUTTON_ALL_CAPS = "mojo_controls_button_all_caps";
    private static final String KEY_DEFAULT_LAYOUT = "mojo_controls_default_layout";

    public static volatile int PREF_BUTTON_TRANSPARENCY = 100;
    public static volatile float PREF_BUTTONSIZE = 100f;
    public static volatile boolean PREF_BUTTON_ALL_CAPS = false;
    public static volatile String PREF_DEFAULTCTRL_PATH = "";

    public static volatile SharedPreferences DEFAULT_PREF;

    private LauncherPreferences() {}

    public static synchronized void initialize(Context context) {
        if (context == null) return;
        DEFAULT_PREF = PreferenceManager.getDefaultSharedPreferences(context.getApplicationContext());
        PREF_BUTTON_TRANSPARENCY = DEFAULT_PREF.getInt(KEY_BUTTON_TRANSPARENCY, 100);
        PREF_BUTTONSIZE = DEFAULT_PREF.getFloat(KEY_BUTTON_SIZE, 100f);
        PREF_BUTTON_ALL_CAPS = DEFAULT_PREF.getBoolean(KEY_BUTTON_ALL_CAPS, false);
        PREF_DEFAULTCTRL_PATH = DEFAULT_PREF.getString(KEY_DEFAULT_LAYOUT, "");
    }

    public static synchronized void setButtonTransparency(int value) {
        PREF_BUTTON_TRANSPARENCY = Math.max(0, Math.min(100, value));
        if (DEFAULT_PREF != null) DEFAULT_PREF.edit().putInt(KEY_BUTTON_TRANSPARENCY, PREF_BUTTON_TRANSPARENCY).apply();
    }

    public static synchronized void setButtonSize(float value) {
        PREF_BUTTONSIZE = Math.max(25f, Math.min(200f, value));
        if (DEFAULT_PREF != null) DEFAULT_PREF.edit().putFloat(KEY_BUTTON_SIZE, PREF_BUTTONSIZE).apply();
    }

    public static synchronized void setButtonAllCaps(boolean value) {
        PREF_BUTTON_ALL_CAPS = value;
        if (DEFAULT_PREF != null) DEFAULT_PREF.edit().putBoolean(KEY_BUTTON_ALL_CAPS, value).apply();
    }

    public static synchronized void setDefaultControlPath(String value) {
        PREF_DEFAULTCTRL_PATH = value == null ? "" : value;
        if (DEFAULT_PREF != null) DEFAULT_PREF.edit().putString(KEY_DEFAULT_LAYOUT, PREF_DEFAULTCTRL_PATH).apply();
    }
}
