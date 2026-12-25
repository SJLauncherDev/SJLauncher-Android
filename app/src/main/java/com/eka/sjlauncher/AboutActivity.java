package com.eka.sjlauncher;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.net.Uri;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.util.Log;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import android.view.View;

public class AboutActivity extends Activity {

    @Override
    protected void onResume() {
        super.onResume();
        AccountDisplayHelper.bind(findViewById(R.id.btnAccountTop), this);
    }


    private static final String TAG = "AboutActivity";

    private Button btnBackAbout;
    private Button btnAccountTop;
    private TextView btnSettingsTop;
    private View cardGitHubLink;

    private TextView txtAppName;
    private TextView txtVersion;
    private TextView txtBuild;
    private TextView txtPackageName;

    private TextView txtArchitecture;
    private TextView txtDeviceModel;
    private TextView txtAndroidVersion;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        setContentView(R.layout.activity_about);

        bindViews();
        setupTopBar();
        loadApplicationInfo();
        loadDeviceInfo();
        setupAcknowledgementsAndLibraries();

        if (btnBackAbout != null) {
            btnBackAbout.setOnClickListener(v -> finish());
        }

        if (cardGitHubLink != null) {
            cardGitHubLink.setOnClickListener(v -> openGitHubRepository());
        }
    }

    private void bindViews() {

        btnBackAbout = findViewById(R.id.btnBackAbout);
        btnAccountTop = findViewById(R.id.btnAccountTop);
        AccountDisplayHelper.bind(btnAccountTop, this);
        btnSettingsTop = findViewById(R.id.btnSettingsTop);
        cardGitHubLink = findViewById(R.id.cardGitHubLink);

        txtAppName = findViewById(R.id.txtAppName);
        txtVersion = findViewById(R.id.txtVersion);
        txtBuild = findViewById(R.id.txtBuild);
        txtPackageName = findViewById(R.id.txtPackageName);

        txtArchitecture = findViewById(R.id.txtArchitecture);
        txtDeviceModel = findViewById(R.id.txtDeviceModel);
        txtAndroidVersion = findViewById(R.id.txtAndroidVersion);
    }

    private void setupTopBar() {

        if (btnAccountTop != null) {
            btnAccountTop.setOnClickListener(v -> {
                try {
                    startActivity(new Intent(
                            AboutActivity.this,
                            AddAccountActivity.class
                    ));
                } catch (Exception e) {
                    Log.e(TAG, "Unable to open account", e);

                    Toast.makeText(
                            this,
                            "Unable to open account screen",
                            Toast.LENGTH_SHORT
                    ).show();
                }
            });
        }

        if (btnSettingsTop != null) {
            btnSettingsTop.setOnClickListener(v -> {
                Intent intent = new Intent(
                        AboutActivity.this,
                        MainActivity.class
                );

                intent.addFlags(
                        Intent.FLAG_ACTIVITY_CLEAR_TOP
                        | Intent.FLAG_ACTIVITY_SINGLE_TOP
                );

                startActivity(intent);
                finish();
            });
        }
    }

    private void openGitHubRepository() {
        Intent intent = new Intent(
                Intent.ACTION_VIEW,
                Uri.parse("https://github.com/SJLauncherDev/SJLauncher")
        );
        try {
            startActivity(intent);
        } catch (Exception e) {
            Log.e(TAG, "Unable to open GitHub repository", e);
            Toast.makeText(
                    this,
                    "Unable to open GitHub",
                    Toast.LENGTH_SHORT
            ).show();
        }
    }


    private void setupAcknowledgementsAndLibraries() {
        bindLicenseCard(R.id.cardLicenseGl4es,
                "GL4ES", "licenses/GL4ES-LICENSE.txt");
        bindLicenseCard(R.id.cardLicenseKrypton,
                "Krypton Wrapper", "licenses/KRYPTON-WRAPPER-LICENSE.txt");
        bindLicenseCard(R.id.cardLicenseMobileGlues,
                "MobileGlues", "licenses/MOBILEGLUES-LICENSE.txt");
        bindLicenseCard(R.id.cardLicenseMesa,
                "Mesa 3D / OSMesa", "licenses/MESA-LICENSE.txt");
        bindLicenseCard(R.id.cardLicenseMesaLgpl,
                "GNU LGPL v2.1 Notice", "licenses/LGPL-2.1-LICENSE.txt");
        bindLicenseCard(R.id.cardLicenseKopper,
                "Kopper Zink", "licenses/KOPPER-ZINK-LICENSE.txt");
        bindLicenseCard(R.id.cardLicenseKopperNotices,
                "Kopper Zink Third-Party Notices",
                "licenses/KOPPER-ZINK-THIRD-PARTY-NOTICES.txt");
        bindLicenseCard(R.id.cardLicenseAngle,
                "ANGLE", "licenses/ANGLE-LICENSE.txt");
        bindLicenseCard(R.id.cardLicenseRangle,
                "RANGLE Packaging", "licenses/RANGLE-LICENSE.txt");
    }

    private void bindLicenseCard(int viewId, String libraryName, String assetPath) {
        View card = findViewById(viewId);
        if (card != null) {
            card.setOnClickListener(v -> showLicense(libraryName, assetPath));
        }
    }

    private void showLicense(String libraryName, String assetPath) {
        StringBuilder licenseText = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(
                        getAssets().open(assetPath),
                        StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                licenseText.append(line).append('\n');
            }
        } catch (Exception e) {
            Log.e(TAG, "Unable to read license: " + assetPath, e);
            Toast.makeText(this, "License file is unavailable",
                    Toast.LENGTH_SHORT).show();
            return;
        }

        TextView content = new TextView(this);
        content.setText(licenseText.toString());
        content.setTextIsSelectable(true);
        content.setTextColor(0xFFD9F4FF);
        content.setTextSize(13);
        content.setPadding(32, 24, 32, 24);

        android.widget.ScrollView scrollView =
                new android.widget.ScrollView(this);
        scrollView.addView(content);

        new AlertDialog.Builder(this)
                .setTitle(libraryName + " License")
                .setView(scrollView)
                .setPositiveButton("Close", null)
                .setNeutralButton("License files on GitHub",
                        (dialog, which) -> openLicenseFolder())
                .show();
    }

    private void openLicenseFolder() {
        Intent intent = new Intent(
                Intent.ACTION_VIEW,
                Uri.parse("https://github.com/SJLauncherDev/SJLauncher/tree/main/app/src/main/assets/licenses")
        );
        try {
            startActivity(intent);
        } catch (Exception e) {
            Log.e(TAG, "Unable to open license folder", e);
            Toast.makeText(this, "Unable to open GitHub",
                    Toast.LENGTH_SHORT).show();
        }
    }

    private void loadApplicationInfo() {

        try {
            PackageManager pm = getPackageManager();

            PackageInfo info = pm.getPackageInfo(
                    getPackageName(), 0
            );

            String appName = "SJ Launcher";

            if (txtAppName != null) {
                txtAppName.setText(appName);
            }

            String versionName = info.versionName;

            if (versionName == null || versionName.isEmpty()) {
                versionName = "Unknown";
            }

            if (txtVersion != null) {
                txtVersion.setText(versionName);
            }

            String buildType =
                    (getApplicationInfo().flags
                    & android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) != 0
                    ? "Debug"
                    : "Release";

            if (txtBuild != null) {
                txtBuild.setText(buildType);
            }

            if (txtPackageName != null) {
                txtPackageName.setText(getPackageName());
            }

        } catch (PackageManager.NameNotFoundException e) {
            Log.e(TAG, "Unable to load application info", e);
        }
    }

    private void loadDeviceInfo() {

        String architecture = "Unknown";

        if (Build.SUPPORTED_ABIS != null
                && Build.SUPPORTED_ABIS.length > 0) {

            architecture = Build.SUPPORTED_ABIS[0];

            if ("arm64-v8a".equals(architecture)
                    || "aarch64".equalsIgnoreCase(architecture)) {
                architecture = "arm64";
            } else if ("armeabi-v7a".equals(architecture)) {
                architecture = "arm";
            }
        }

        if (txtArchitecture != null) {
            txtArchitecture.setText(architecture);
        }

        String manufacturer = Build.MANUFACTURER;
        String model = Build.MODEL;

        String deviceModel = model;

        if (manufacturer != null
                && !manufacturer.isEmpty()
                && model != null
                && !model.toLowerCase().startsWith(
                        manufacturer.toLowerCase())) {

            deviceModel = manufacturer + " " + model;
        }

        if (txtDeviceModel != null) {
            txtDeviceModel.setText(deviceModel);
        }

        String androidVersion =
                "Android " + Build.VERSION.RELEASE
                + " (API " + Build.VERSION.SDK_INT + ")";

        if (txtAndroidVersion != null) {
            txtAndroidVersion.setText(androidVersion);
        }
    }
}
