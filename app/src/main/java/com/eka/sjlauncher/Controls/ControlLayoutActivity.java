package com.eka.sjlauncher;

import android.app.Activity;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.Toast;

/**
 * Editor for the normalized SJ control layout model.
 * The same ControlLayout JSON is consumed by the runtime controls bridge.
 */
public class ControlLayoutActivity extends Activity {

    private FrameLayout controlCanvas;
    private ControlEditorView editorView;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_control_layout);

        controlCanvas = findViewById(R.id.controlCanvas);
        if (controlCanvas == null) {
            finish();
            return;
        }

        editorView = new ControlEditorView(this);
        controlCanvas.removeAllViews();
        controlCanvas.addView(editorView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT));

        // The editor view consumes touch events for dragging controls, so a
        // long-click listener on its parent canvas never receives the gesture.
        // Attach reset to the actual touch target instead.
        editorView.setLongClickable(true);
        editorView.setOnLongClickListener(v -> {
            editorView.resetControls();
            Toast.makeText(this, "Controls reset to default", Toast.LENGTH_SHORT).show();
            return true;
        });

        Button save = findViewById(R.id.btnSaveLayout);
        Button back = findViewById(R.id.btnBackLayout);

        if (save != null) {
            save.setOnClickListener(v -> {
                editorView.getControlLayout().save(this);
                getSharedPreferences("SJLauncher", MODE_PRIVATE)
                        .edit().putBoolean("control_layout_saved", true).apply();
                Toast.makeText(this, "Control layout saved", Toast.LENGTH_SHORT).show();
                finish();
            });
        }

        if (back != null) back.setOnClickListener(v -> finish());
    }
}
