package org.od9.dsp;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;

/** Position of a chip tone control among its 15 steps. */
final class StepBar extends View {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private int pos;

    StepBar(Context c) {
        super(c);
    }

    void set(int position) {
        if (pos != position) {
            pos = position;
            invalidate();
        }
    }

    @Override
    protected void onDraw(Canvas c) {
        int n = 2 * ChipModel.STEPS + 1;
        float w = getWidth() / (float) n, h = getHeight();
        for (int i = 0; i < n; i++) {
            int s = i - ChipModel.STEPS;
            boolean on = s == 0 || (pos > 0 && s > 0 && s <= pos) || (pos < 0 && s < 0 && s >= pos);
            p.setColor(on ? (s == 0 ? Ui.TEXT : Ui.CHIP) : Ui.KEY);
            c.drawRect(i * w + 2, s == 0 ? 0 : h / 4, (i + 1) * w - 2, s == 0 ? h : h * 3 / 4, p);
        }
    }
}
