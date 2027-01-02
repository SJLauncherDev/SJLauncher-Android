package com.eka.sjlauncher;

import android.app.Activity;
import android.os.Bundle;
import android.content.Intent;
import android.graphics.Color;
import android.widget.Button;
import android.widget.TextView;

public class CreateInstanceActivity extends Activity {

    private Button btnCreateVanilla;
    private Button btnCreateForge;
    private Button btnCreateFabric;
    private Button btnInstallOptiFine;
    private Button btnCreateQuilt;
    private Button btnCreateNeoForge;
    private Button btnCreateLegacyFabric;
    private Button btnHorizonInstance;

    private TextView btnHome;
    private Button btnAddAccount;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_create_instance);

        // Home and Add Account
        btnHome = findViewById(R.id.btnHome);
        btnAddAccount = findViewById(R.id.btnAddAccount);
        AccountDisplayHelper.bind(btnAddAccount, this);

        btnHome.setOnClickListener(v -> {
            Intent intent = new Intent(
                    CreateInstanceActivity.this,
                    MainActivity.class
            );

            intent.addFlags(
                    Intent.FLAG_ACTIVITY_CLEAR_TOP
                            | Intent.FLAG_ACTIVITY_SINGLE_TOP
            );

            startActivity(intent);
            finish();
        });

        btnAddAccount.setOnClickListener(v -> {
            Intent intent = new Intent(
                    CreateInstanceActivity.this,
                    AddAccountActivity.class
            );
            startActivity(intent);
        });

        // Create Instance buttons
        btnCreateVanilla = findViewById(R.id.btnVanilla);
        btnInstallOptiFine = findViewById(R.id.btnOptiFine);
        btnCreateFabric = findViewById(R.id.btnFabric);
        btnCreateQuilt = findViewById(R.id.btnQuilt);
        btnCreateLegacyFabric = findViewById(R.id.btnLegacyFabric);
        btnCreateForge = findViewById(R.id.btnForge);
        btnCreateNeoForge = findViewById(R.id.btnNeoForge);
        btnHorizonInstance = findViewById(R.id.btnHorizonInstance);

        // Button design
        styleInstanceButton(btnCreateVanilla);
        styleInstanceButton(btnInstallOptiFine);
        styleInstanceButton(btnCreateFabric);
        styleInstanceButton(btnCreateQuilt);
        styleInstanceButton(btnCreateLegacyFabric);
        styleInstanceButton(btnCreateForge);
        styleInstanceButton(btnCreateNeoForge);
        styleInstanceButton(btnHorizonInstance);

        // Vanilla
        btnCreateVanilla.setOnClickListener(v ->
                openInstanceSettings("Vanilla")
        );

        // Forge
        btnCreateForge.setOnClickListener(v -> {
            Intent intent = new Intent(
                    CreateInstanceActivity.this,
                    ForgeInstallActivity.class
            );
            startActivity(intent);
        });

        // Fabric
        btnCreateFabric.setOnClickListener(v -> {
            Intent intent = new Intent(
                    CreateInstanceActivity.this,
                    FabricInstallActivity.class
            );
            startActivity(intent);
        });

        // OptiFine
        btnInstallOptiFine.setOnClickListener(v -> {
            Intent intent = new Intent(
                    CreateInstanceActivity.this,
                    OptiFineInstallActivity.class
            );
            startActivity(intent);
        });

        // Quilt
        btnCreateQuilt.setOnClickListener(v -> {
            Intent intent = new Intent(
                    CreateInstanceActivity.this,
                    QuiltInstallActivity.class
            );
            startActivity(intent);
        });

        // NeoForge
        btnCreateNeoForge.setOnClickListener(v -> {
            Intent intent = new Intent(
                    CreateInstanceActivity.this,
                    NeoForgeInstallActivity.class
            );
            startActivity(intent);
        });

        // Legacy Fabric
        btnCreateLegacyFabric.setOnClickListener(v -> {
            Intent intent = new Intent(
                    CreateInstanceActivity.this,
                    LegacyFabricInstallActivity.class
            );
            startActivity(intent);
        });

        // SJ Horizon Engine - dedicated native instance setup.
        btnHorizonInstance.setOnClickListener(v ->
                startActivity(new Intent(
                        CreateInstanceActivity.this,
                        HorizonCreateInstanceActivity.class
                ))
        );
    }

    @Override
    protected void onResume() {
        super.onResume();
        AccountDisplayHelper.bind(btnAddAccount, this);
    }

    private void styleInstanceButton(Button button) {

        button.setBackgroundResource(
                R.drawable.bg_instance_button
        );

        button.setBackgroundTintList(null);

        button.setTextColor(
                Color.parseColor("#D8F3FF")
        );
    }

    private void openInstanceSettings(String type) {

        Intent intent = new Intent(
                CreateInstanceActivity.this,
                InstanceSettingsActivity.class
        );

        intent.putExtra("instance_type", type);
        startActivity(intent);
    }
}
