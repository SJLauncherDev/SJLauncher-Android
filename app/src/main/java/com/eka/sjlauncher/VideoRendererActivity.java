package com.eka.sjlauncher;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.SeekBar;
import android.widget.Spinner;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.util.Locale;

public class VideoRendererActivity extends Activity {

    private static final String TAG = "VideoRendererActivity";
    private static final String PREFS_NAME = "SJLauncher";

    private static final String[] RENDERER_NAMES = {
            "Krypton Wrapper",
            "GL4ES",
            "MobileGlues",
            "Kopper Zink",
            "VirGLRenderer",
            "Freedreno (Adreno GPU)",
            "Panfrost (Mali GPU)",
            "ANGLE"
    };

    private static final String[] RENDERER_IDS = {
            SJLaunchEngine.Renderer.KRYPTON,
            SJLaunchEngine.Renderer.GL4ES,
            SJLaunchEngine.Renderer.MOBILEGLUES,
            SJLaunchEngine.Renderer.KOPPER_ZINK,
            SJLaunchEngine.Renderer.VIRGL,
            SJLaunchEngine.Renderer.FREEDRENO,
            SJLaunchEngine.Renderer.PANFROST,
            SJLaunchEngine.Renderer.ANGLE
    };

    private static final String[] FPS_OPTIONS = {
            "30 FPS",
            "60 FPS",
            "90 FPS",
            "120 FPS",
            "Unlimited"
    };

    private static final int[] FPS_VALUES = {
            30, 60, 90, 120, 0
    };

    private SharedPreferences prefs;

    private Spinner rendererSpinner;
    private Spinner fpsSpinner;
    private SeekBar resolutionScale;

    private TextView txtResolutionScale;
    private TextView txtGpu;

    private Switch switchIgnoreNotch;
    private Switch switchSustainedPerformance;
    private Switch switchAlternateSurface;
    private Switch switchZinkVsync;
    private Switch switchSystemVulkan;
    private Switch switchSurfaceView;
    private Switch switchShaderLogging;

    private boolean loadingSettings = true;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        try {
            setContentView(R.layout.activity_video_renderer);

            prefs = getSharedPreferences(
                    PREFS_NAME,
                    Context.MODE_PRIVATE
            );

            bindViews();
            setupSpinners();
            loadSettings();
            setupListeners();
            setupButtons();

            loadingSettings = false;

            showGpuInformation();

        } catch (Exception e) {
            Log.e(TAG, "Unable to initialize Video Renderer", e);

            Toast.makeText(
                    this,
                    "Video Renderer error: "
                            + e.getClass().getSimpleName(),
                    Toast.LENGTH_LONG
            ).show();

            finish();
        }
    }

    private void bindViews() {

        rendererSpinner = findViewById(R.id.rendererSpinner);
        fpsSpinner = findViewById(R.id.fpsSpinner);
        resolutionScale = findViewById(R.id.resolutionScale);

        txtResolutionScale =
                findViewById(R.id.txtResolutionScale);

        txtGpu = findViewById(R.id.txtGpu);

        switchIgnoreNotch =
                findViewById(R.id.switchIgnoreNotch);

        switchSustainedPerformance =
                findViewById(R.id.switchSustainedPerformance);

        switchAlternateSurface =
                findViewById(R.id.switchAlternateSurface);

        switchZinkVsync =
                findViewById(R.id.switchZinkVsync);

        switchSystemVulkan =
                findViewById(R.id.switchSystemVulkan);

        switchSurfaceView =
                findViewById(R.id.switchSurfaceView);

        switchShaderLogging =
                findViewById(R.id.switchShaderLogging);

        requireView(rendererSpinner, "rendererSpinner");
        requireView(fpsSpinner, "fpsSpinner");
        requireView(resolutionScale, "resolutionScale");
        requireView(txtResolutionScale, "txtResolutionScale");
        requireView(txtGpu, "txtGpu");

        requireView(switchIgnoreNotch, "switchIgnoreNotch");
        requireView(switchSustainedPerformance,
                "switchSustainedPerformance");
        requireView(switchAlternateSurface,
                "switchAlternateSurface");
        requireView(switchZinkVsync, "switchZinkVsync");
        requireView(switchSystemVulkan, "switchSystemVulkan");
        requireView(switchSurfaceView, "switchSurfaceView");
        requireView(switchShaderLogging, "switchShaderLogging");
    }

    private void requireView(View view, String idName) {
        if (view == null) {
            throw new IllegalStateException(
                    "Missing XML view ID: " + idName
            );
        }
    }

    private void setupSpinners() {

    ArrayAdapter<String> rendererAdapter =
            new ArrayAdapter<String>(
                    this,
                    android.R.layout.simple_spinner_item,
                    RENDERER_NAMES
            ) {

        @Override
        public View getView(
                int position,
                View convertView,
                android.view.ViewGroup parent) {

            TextView text = (TextView) super.getView(
                    position, convertView, parent);

            text.setTextColor(0xFFD9F4FF);
            text.setTextSize(16);
            text.setPadding(16, 8, 16, 8);

            return text;
        }

        @Override
        public View getDropDownView(
                int position,
                View convertView,
                android.view.ViewGroup parent) {

            TextView text = (TextView) super.getDropDownView(
                    position, convertView, parent);

            text.setTextColor(0xFFD9F4FF);
            text.setTextSize(16);
            text.setBackgroundColor(0xFF0B2134);
            text.setPadding(20, 16, 20, 16);

            return text;
        }
    };

    rendererAdapter.setDropDownViewResource(
            android.R.layout.simple_spinner_dropdown_item);

    rendererSpinner.setAdapter(rendererAdapter);

    ArrayAdapter<String> fpsAdapter =
            new ArrayAdapter<String>(
                    this,
                    android.R.layout.simple_spinner_item,
                    FPS_OPTIONS
            ) {

        @Override
        public View getView(
                int position,
                View convertView,
                android.view.ViewGroup parent) {

            TextView text = (TextView) super.getView(
                    position, convertView, parent);

            text.setTextColor(0xFFD9F4FF);
            text.setTextSize(16);
            text.setPadding(16, 8, 16, 8);

            return text;
        }

        @Override
        public View getDropDownView(
                int position,
                View convertView,
                android.view.ViewGroup parent) {

            TextView text = (TextView) super.getDropDownView(
                    position, convertView, parent);

            text.setTextColor(0xFFD9F4FF);
            text.setTextSize(16);
            text.setBackgroundColor(0xFF0B2134);
            text.setPadding(20, 16, 20, 16);

            return text;
        }
    };

    fpsAdapter.setDropDownViewResource(
            android.R.layout.simple_spinner_dropdown_item);

            fpsSpinner.setAdapter(fpsAdapter);
    }

    private void loadSettings() {

        String rendererId = getStringPreference(
                "selected_renderer_id",
                getRendererId(
                        getStringPreference(
                                "selected_renderer",
                                "GL4ES"
                        )
                )
        );

        rendererId = getRendererId(rendererId);

        rendererSpinner.setSelection(
                findRendererPosition(rendererId)
        );

        int savedFps = getIntPreference("fps_limit", 60);

        fpsSpinner.setSelection(
                findFpsPosition(savedFps)
        );

        int scale = clamp(
                getIntPreference("resolution_scale", 100),
                25,
                200
        );

        resolutionScale.setMax(175);
        resolutionScale.setProgress(scale - 25);

        updateResolutionLabel(scale);

        switchIgnoreNotch.setChecked(
                getBooleanPreference(
                        "video_ignore_notch", false
                )
        );

        switchSustainedPerformance.setChecked(
                getBooleanPreference(
                        "video_sustained_performance", false
                )
        );

        switchAlternateSurface.setChecked(
                getBooleanPreference(
                        "video_alternate_surface", false
                )
        );

        switchZinkVsync.setChecked(
                getBooleanPreference(
                        "video_zink_vsync", true
                )
        );

        switchSystemVulkan.setChecked(
                getBooleanPreference(
                        "video_system_vulkan", false
                )
        );

        switchSurfaceView.setChecked(
                getBooleanPreference(
                        "video_surface_view", true
                )
        );

        switchShaderLogging.setChecked(
                getBooleanPreference(
                        "video_shader_logging", false
                )
        );
    }

    private void setupListeners() {

        rendererSpinner.setOnItemSelectedListener(
                new AdapterView.OnItemSelectedListener() {

                    @Override
                    public void onItemSelected(
                            AdapterView<?> parent,
                            View view,
                            int position,
                            long id) {

                        if (!loadingSettings
                                && position >= 0
                                && position < RENDERER_IDS.length) {

                            Log.i(
                                    TAG,
                                    "Selected renderer: "
                                            + RENDERER_IDS[position]
                            );
                        }
                    }

                    @Override
                    public void onNothingSelected(
                            AdapterView<?> parent) {
                    }
                }
        );

        resolutionScale.setOnSeekBarChangeListener(
                new SeekBar.OnSeekBarChangeListener() {

                    @Override
                    public void onProgressChanged(
                            SeekBar seekBar,
                            int progress,
                            boolean fromUser) {

                        updateResolutionLabel(progress + 25);
                    }

                    @Override
                    public void onStartTrackingTouch(
                            SeekBar seekBar) {
                    }

                    @Override
                    public void onStopTrackingTouch(
                            SeekBar seekBar) {
                    }
                }
        );
    }

    @Override
    protected void onResume() {
        super.onResume();
        AccountDisplayHelper.bind(
                findViewById(R.id.btnAccountTop),
                this
        );
    }

    private void setupButtons() {

        Button saveButton =
                findViewById(R.id.btnSaveRenderer);

        Button resetButton =
                findViewById(R.id.btnResetRenderer);

        Button backButton =
                findViewById(R.id.btnBackRenderer);

        Button accountButton =
                findViewById(R.id.btnAccountTop);
        AccountDisplayHelper.bind(accountButton, this);

        // Save
        if (saveButton != null) {
            saveButton.setOnClickListener(
                    v -> saveSettings()
            );
        }

        // Reset
        if (resetButton != null) {
            resetButton.setOnClickListener(
                    v -> resetSettings()
            );
        }

        // Back
        if (backButton != null) {
            backButton.setOnClickListener(
                    v -> finish()
            );
        }

        // Add Account
        if (accountButton != null) {
            accountButton.setOnClickListener(v -> {

                try {
                    startActivity(
                            new Intent(
                                    VideoRendererActivity.this,
                                    AddAccountActivity.class
                            )
                    );

                } catch (Exception e) {

                    Log.e(TAG, "Cannot open account screen", e);

                    Toast.makeText(
                            this,
                            "Unable to open account screen",
                            Toast.LENGTH_SHORT
                    ).show();
                }
            });
        }

        // Home
        TextView homeButton =
                findViewById(R.id.btnSettingsTop);

        if (homeButton != null) {
            homeButton.setOnClickListener(v -> {

                try {
                    Intent intent = new Intent(
                            VideoRendererActivity.this,
                            MainActivity.class
                    );

                    intent.addFlags(
                            Intent.FLAG_ACTIVITY_CLEAR_TOP
                                    | Intent.FLAG_ACTIVITY_SINGLE_TOP
                    );

                    startActivity(intent);
                    finish();

                } catch (Exception e) {

                    Log.e(TAG, "Cannot open home screen", e);

                    Toast.makeText(
                            this,
                            "Unable to open home screen",
                            Toast.LENGTH_SHORT
                    ).show();
                }
            });
        }
    }

    private void saveSettings() {

        try {
            int rendererPosition =
                    rendererSpinner.getSelectedItemPosition();

            if (rendererPosition < 0
                    || rendererPosition >= RENDERER_IDS.length) {
                rendererPosition = 1;
            }

            int fpsPosition =
                    fpsSpinner.getSelectedItemPosition();

            if (fpsPosition < 0
                    || fpsPosition >= FPS_VALUES.length) {
                fpsPosition = 1;
            }

            String rendererName =
                    RENDERER_NAMES[rendererPosition];

            String rendererId =
                    RENDERER_IDS[rendererPosition];

            int fps = FPS_VALUES[fpsPosition];

            int scale =
                    resolutionScale.getProgress() + 25;

            prefs.edit()
                    .putString("selected_renderer", rendererName)
                    .putString("selected_renderer_id", rendererId)
                    .putString("instance_renderer", rendererId)
                    .putInt("fps_limit", fps)
                    .putInt("resolution_scale", scale)
                    .putBoolean(
                            "video_ignore_notch",
                            switchIgnoreNotch.isChecked()
                    )
                    .putBoolean(
                            "video_sustained_performance",
                            switchSustainedPerformance.isChecked()
                    )
                    .putBoolean(
                            "video_alternate_surface",
                            switchAlternateSurface.isChecked()
                    )
                    .putBoolean(
                            "video_zink_vsync",
                            switchZinkVsync.isChecked()
                    )
                    .putBoolean(
                            "video_system_vulkan",
                            switchSystemVulkan.isChecked()
                    )
                    .putBoolean(
                            "video_surface_view",
                            switchSurfaceView.isChecked()
                    )
                    .putBoolean(
                            "video_shader_logging",
                            switchShaderLogging.isChecked()
                    )
                    .apply();

            Log.i(
                    TAG,
                    "Settings saved: renderer=" + rendererId
                            + ", fps=" + fps
                            + ", scale=" + scale
            );

            Toast.makeText(
                    this,
                    "Video settings saved",
                    Toast.LENGTH_SHORT
            ).show();

        } catch (Exception e) {

            Log.e(TAG, "Failed to save video settings", e);

            Toast.makeText(
                    this,
                    "Could not save video settings",
                    Toast.LENGTH_LONG
            ).show();
        }
    }

    private void resetSettings() {

        prefs.edit()
                .remove("selected_renderer")
                .remove("selected_renderer_id")
                .remove("instance_renderer")
                .remove("fps_limit")
                .remove("resolution_scale")
                .remove("video_ignore_notch")
                .remove("video_sustained_performance")
                .remove("video_alternate_surface")
                .remove("video_zink_vsync")
                .remove("video_system_vulkan")
                .remove("video_surface_view")
                .remove("video_shader_logging")
                .apply();

        loadingSettings = true;

        rendererSpinner.setSelection(1);
        fpsSpinner.setSelection(1);

        resolutionScale.setProgress(75);
        updateResolutionLabel(100);

        switchIgnoreNotch.setChecked(false);
        switchSustainedPerformance.setChecked(false);
        switchAlternateSurface.setChecked(false);
        switchZinkVsync.setChecked(true);
        switchSystemVulkan.setChecked(false);
        switchSurfaceView.setChecked(true);
        switchShaderLogging.setChecked(false);

        loadingSettings = false;

        Toast.makeText(
                this,
                "Video settings reset",
                Toast.LENGTH_SHORT
        ).show();
    }

    private String getStringPreference(
            String key,
            String defaultValue) {

        try {
            Object value = prefs.getAll().get(key);

            if (value instanceof String) {
                return (String) value;
            }

        } catch (Exception e) {
            Log.w(
                    TAG,
                    "Cannot read string preference: " + key,
                    e
            );
        }

        return defaultValue;
    }

    private int getIntPreference(
            String key,
            int defaultValue) {

        try {
            Object value = prefs.getAll().get(key);

            if (value instanceof Number) {
                return ((Number) value).intValue();
            }

            if (value instanceof String) {
                return Integer.parseInt(
                        ((String) value).trim()
                );
            }

        } catch (Exception e) {
            Log.w(
                    TAG,
                    "Cannot read integer preference: " + key,
                    e
            );
        }

        return defaultValue;
    }

    private boolean getBooleanPreference(
            String key,
            boolean defaultValue) {

        try {
            Object value = prefs.getAll().get(key);

            if (value instanceof Boolean) {
                return (Boolean) value;
            }

            if (value instanceof String) {
                return Boolean.parseBoolean((String) value);
            }

        } catch (Exception e) {
            Log.w(
                    TAG,
                    "Cannot read boolean preference: " + key,
                    e
            );
        }

        return defaultValue;
    }

    private int findRendererPosition(String rendererId) {

        for (int i = 0; i < RENDERER_IDS.length; i++) {

            if (RENDERER_IDS[i].equalsIgnoreCase(rendererId)) {
                return i;
            }
        }

        return 1;
    }

    private int findFpsPosition(int fps) {

        for (int i = 0; i < FPS_VALUES.length; i++) {

            if (FPS_VALUES[i] == fps) {
                return i;
            }
        }

        return 1;
    }

    public static String getRendererId(String rendererName) {

        if (rendererName == null
                || rendererName.trim().isEmpty()) {

            return SJLaunchEngine.Renderer.GL4ES;
        }

        return SJLaunchEngine.Renderer.normalize(rendererName);
    }

    private void updateResolutionLabel(int scale) {

        if (txtResolutionScale != null) {

            txtResolutionScale.setText(
                    String.format(
                            Locale.US,
                            "%d%%",
                            scale
                    )
            );
        }
    }

    private int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    private void showGpuInformation() {

        if (txtGpu != null) {

            txtGpu.setText(
                    "GPU information is not available "
                            + "until a graphics context is initialized."
            );
        }
    }
}