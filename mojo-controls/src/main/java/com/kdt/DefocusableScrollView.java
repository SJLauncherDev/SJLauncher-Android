package com.kdt;

import android.content.Context;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.widget.ScrollView;

/** Scroll container used by the Mojo side editor; keeps touch gestures inside the panel. */
public class DefocusableScrollView extends ScrollView {
    public DefocusableScrollView(Context context) { super(context); setFillViewport(true); }
    public DefocusableScrollView(Context context, AttributeSet attrs) { super(context, attrs); setFillViewport(true); }
    public DefocusableScrollView(Context context, AttributeSet attrs, int defStyleAttr) { super(context, attrs, defStyleAttr); setFillViewport(true); }
    @Override public boolean onTouchEvent(MotionEvent event) {
        if (event.getActionMasked() == MotionEvent.ACTION_DOWN) requestFocus();
        return super.onTouchEvent(event);
    }
}
