package com.eka.sjlauncher;

import android.content.Context;
import android.graphics.Typeface;
import android.util.AttributeSet;
import android.util.TypedValue;

import androidx.appcompat.widget.AppCompatButton;

public class MineButton extends AppCompatButton {

    public MineButton(Context context) {
        this(context, null);
    }

    public MineButton(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    private void init() {
        setTypeface(Typeface.DEFAULT_BOLD);

        setTextSize(
                TypedValue.COMPLEX_UNIT_SP,
                13
        );

        setAllCaps(false);
    }
}