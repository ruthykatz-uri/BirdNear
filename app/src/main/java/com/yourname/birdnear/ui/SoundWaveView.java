package com.yourname.birdnear.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.android.material.color.MaterialColors;

/** Draws the loudness of the last two seconds as a row of bars. Android has no such view, so we draw it. */
public class SoundWaveView extends View {

    private static final int BARS = 40;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float[] levels = new float[BARS];

    /** Where the next level goes. After the last place it starts again at the first one. */
    private int next;

    /** Android uses this constructor when it reads the view from a layout file. */
    public SoundWaveView(Context context, @Nullable AttributeSet attributes) {
        super(context, attributes);
        paint.setColor(MaterialColors.getColor(this, androidx.appcompat.R.attr.colorPrimary));
        paint.setStrokeCap(Paint.Cap.ROUND);
    }

    void addLevel(float level) {
        levels[next] = level;
        next = (next + 1) % BARS;
        invalidate(); // Asks Android to call onDraw again.
    }

    void clear() {
        for (int i = 0; i < BARS; i++) {
            addLevel(0);
        }
    }

    @Override
    protected void onDraw(@NonNull Canvas canvas) {
        super.onDraw(canvas);
        float step = getWidth() / (float) BARS;
        float middle = getHeight() / 2f;
        paint.setStrokeWidth(step / 2);
        float longest = middle - step / 4;
        for (int i = 0; i < BARS; i++) {
            float level = levels[(next + i) % BARS]; // The oldest one first
            float half = Math.max(0.5f, level * longest);
            float x = (i + 0.5f) * step;
            canvas.drawLine(x, middle - half, x, middle + half, paint);
        }
    }
}
