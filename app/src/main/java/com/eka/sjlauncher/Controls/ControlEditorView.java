package com.eka.sjlauncher;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;

public class ControlEditorView extends View {

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final ControlLayout controlLayout;

    private ControlLayout.Control selectedControl;

    private float lastX;
    private float lastY;

    private boolean dragging = false;
    private boolean resizing = false;

    private static final float HANDLE_TOUCH_RADIUS_DP = 28f;

    public ControlEditorView(Context context) {
        super(context);

        controlLayout = new ControlLayout();

        // Load saved layout.
        // If nothing was saved, default layout is used.
        controlLayout.load(context);

        setBackgroundColor(Color.rgb(4, 14, 30));

        paint.setTypeface(
                android.graphics.Typeface.DEFAULT_BOLD
        );

        setFocusable(true);
        setClickable(true);
    }

    public ControlLayout getControlLayout() {
        return controlLayout;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);

        drawGrid(canvas);
        drawControls(canvas);
    }

    private void drawGrid(Canvas canvas) {

        Paint gridPaint =
                new Paint(Paint.ANTI_ALIAS_FLAG);

        gridPaint.setColor(
                Color.argb(35, 120, 180, 255)
        );

        gridPaint.setStrokeWidth(1f);

        float gridSize = 60f;

        for (float x = 0;
             x < getWidth();
             x += gridSize) {

            canvas.drawLine(
                    x,
                    0,
                    x,
                    getHeight(),
                    gridPaint
            );
        }

        for (float y = 0;
             y < getHeight();
             y += gridSize) {

            canvas.drawLine(
                    0,
                    y,
                    getWidth(),
                    y,
                    gridPaint
            );
        }
    }

    private void drawControls(Canvas canvas) {

        for (ControlLayout.Control control :
                controlLayout.getControls()) {

            if (!control.isVisible()) {
                continue;
            }

            RectF bounds =
                    control.getBounds(
                            getWidth(),
                            getHeight()
                    );

            if (ControlLayout.TYPE_FPS.equals(control.getType())) {
                drawFps(canvas, bounds, control);
            } else if (ControlLayout.TYPE_JOYSTICK.equals(control.getType())) {
                drawJoystick(canvas, bounds, control);
            } else {
                drawButton(canvas, bounds, control);
            }
        }
    }

    private void drawButton(
            Canvas canvas,
            RectF bounds,
            ControlLayout.Control control
    ) {

        boolean selected =
                control == selectedControl;

        // Translucent rounded controls, like the Mojo in-game HUD.
        float radius = Math.min(bounds.width(), bounds.height()) / 2f;
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(selected
                ? Color.argb(150, 0, 145, 220)
                : Color.argb(92, 10, 25, 40));
        canvas.drawRoundRect(bounds, radius, radius, paint);

        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(selected ? 3f : 1.5f);
        paint.setColor(selected
                ? Color.rgb(0, 190, 255)
                : Color.argb(185, 220, 242, 255));
        canvas.drawRoundRect(bounds, radius, radius, paint);

        // Text
        paint.setStyle(Paint.Style.FILL);

        paint.setColor(Color.WHITE);

        paint.setTextAlign(Paint.Align.CENTER);

        paint.setTextSize(
                Math.max(
                        18f,
                        bounds.height() * 0.42f
                )
        );

        Paint.FontMetrics metrics =
                paint.getFontMetrics();

        float textY =
                bounds.centerY()
                - (metrics.ascent +
                metrics.descent) / 2f;

        canvas.drawText(
                control.getLabel(),
                bounds.centerX(),
                textY,
                paint
        );

        // Resize handle
        if (selected) {

            paint.setColor(
                    Color.WHITE
            );

            paint.setStyle(
                    Paint.Style.FILL
            );

            float size = 12f;

            canvas.drawCircle(
                    bounds.right,
                    bounds.bottom,
                    size / 2f,
                    paint
            );
        }
    }

    private void drawJoystick(Canvas canvas, RectF bounds,
                               ControlLayout.Control control) {
        boolean selected = control == selectedControl;
        float radius = Math.min(bounds.width(), bounds.height()) / 2f;
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(selected ? Color.argb(105, 0, 145, 220)
                : Color.argb(78, 8, 24, 38));
        canvas.drawCircle(bounds.centerX(), bounds.centerY(), radius, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(selected ? 3f : 1.5f);
        paint.setColor(selected ? Color.rgb(0, 190, 255)
                : Color.argb(190, 220, 242, 255));
        canvas.drawCircle(bounds.centerX(), bounds.centerY(), radius, paint);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.argb(185, 220, 242, 255));
        canvas.drawCircle(bounds.centerX(), bounds.centerY(), radius * 0.34f, paint);
        paint.setColor(Color.WHITE);
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setTextSize(Math.max(12f, radius * 0.28f));
        canvas.drawText("MOVE", bounds.centerX(),
                bounds.bottom + paint.getTextSize() + 3f, paint);
    }

    private void drawFps(
            Canvas canvas,
            RectF bounds,
            ControlLayout.Control control
    ) {

        paint.setStyle(Paint.Style.FILL);

        paint.setColor(
                Color.argb(
                        190,
                        0,
                        0,
                        0
                )
        );

        canvas.drawRoundRect(
                bounds,
                8f,
                8f,
                paint
        );

        paint.setColor(Color.WHITE);

        paint.setTextAlign(
                Paint.Align.CENTER
        );

        paint.setTextSize(
                Math.max(
                        14f,
                        bounds.height() * 0.65f
                )
        );

        Paint.FontMetrics metrics =
                paint.getFontMetrics();

        float textY =
                bounds.centerY()
                - (metrics.ascent +
                metrics.descent) / 2f;

        canvas.drawText(
                "FPS",
                bounds.centerX(),
                textY,
                paint
        );
    }

    @Override
    public boolean onTouchEvent(
            MotionEvent event
    ) {

        float x = event.getX();
        float y = event.getY();

        switch (event.getActionMasked()) {

            case MotionEvent.ACTION_DOWN:

                selectedControl =
                        findControlAt(x, y);

                if (selectedControl != null
                        && !selectedControl.getType().equals(ControlLayout.TYPE_FPS)) {
                    RectF bounds = selectedControl.getBounds(getWidth(), getHeight());
                    float handleRadius = 28f * getResources().getDisplayMetrics().density;
                    resizing = Math.abs(x - bounds.right) <= handleRadius
                            && Math.abs(y - bounds.bottom) <= handleRadius;
                    dragging = !resizing;
                    lastX = x;
                    lastY = y;
                    invalidate();
                    return true;
                }

                invalidate();

                return true;

            case MotionEvent.ACTION_MOVE:

                if ((dragging || resizing) && selectedControl != null) {
                    float dx = x - lastX;
                    float dy = y - lastY;
                    if (resizing) {
                        resizeControl(selectedControl, dx, dy);
                    } else {
                        moveControl(selectedControl, dx, dy);
                    }
                    lastX = x;
                    lastY = y;
                    invalidate();
                    return true;
                }

                return true;

            case MotionEvent.ACTION_UP:

            case MotionEvent.ACTION_CANCEL:

                dragging = false;
                resizing = false;

                controlLayout.save(
                        getContext()
                );

                invalidate();

                return true;
        }

        return true;
    }

    private ControlLayout.Control findControlAt(
            float x,
            float y
    ) {

        for (int i =
                controlLayout
                        .getControls()
                        .size() - 1;
             i >= 0;
             i--) {

            ControlLayout.Control control =
                    controlLayout
                            .getControls()
                            .get(i);

            if (!control.isVisible()) {
                continue;
            }

            RectF bounds =
                    control.getBounds(
                            getWidth(),
                            getHeight()
                    );

            if (bounds.contains(x, y)) {
                return control;
            }
        }

        return null;
    }

    private void resizeControl(ControlLayout.Control control, float dx, float dy) {
        if (getWidth() <= 0 || getHeight() <= 0) return;
        float width = control.getWidth() + (dx / getWidth()) * 100f;
        float height = control.getHeight() + (dy / getHeight()) * 100f;
        control.setSize(width, height);
    }

    private void moveControl(
            ControlLayout.Control control,
            float dx,
            float dy
    ) {

        float percentX =
                (dx / getWidth()) * 100f;

        float percentY =
                (dy / getHeight()) * 100f;

        float newX =
                control.getX() + percentX;

        float newY =
                control.getY() + percentY;

        float maxX =
                100f - control.getWidth();

        float maxY =
                100f - control.getHeight();

        newX = Math.max(
                0f,
                Math.min(
                        maxX,
                        newX
                )
        );

        newY = Math.max(
                0f,
                Math.min(
                        maxY,
                        newY
                )
        );

        control.setPosition(
                newX,
                newY
        );
    }

    public void resetControls() {

        controlLayout.resetToDefault();

        controlLayout.save(
                getContext()
        );

        selectedControl = null;

        dragging = false;

        invalidate();
    }
}