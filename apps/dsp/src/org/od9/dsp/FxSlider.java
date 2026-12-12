package org.od9.dsp;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.view.MotionEvent;
import android.view.View;

/** Percent slider with a caption line, a large thumb and marks at its detents. */
final class FxSlider extends View {
    interface Listener {
        void onValue(int value, boolean dragging);
    }

    private static final float PAD = 26, THUMB = 17;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final String name;
    private final int min, max, step;
    private final int[] detents;
    private final Listener listener;
    private int value;
    private String note = "";
    private boolean dragged;

    FxSlider(Context c, String name, int min, int max, int step, int[] detents, Listener l) {
        super(c);
        this.name = name;
        this.min = min;
        this.max = max;
        this.step = step;
        this.detents = detents;
        listener = l;
    }

    void set(int v, String note) {
        if (v != value || !note.equals(this.note)) {
            value = v;
            this.note = note;
            invalidate();
        }
    }

    private float x(int v) {
        return PAD + (getWidth() - 2 * PAD) * (v - min) / (float) (max - min);
    }

    @Override
    protected void onDraw(Canvas c) {
        float w = getWidth(), y = getHeight() - THUMB - 6;
        boolean on = isEnabled();
        p.setStyle(Paint.Style.FILL);
        p.setTypeface(Typeface.DEFAULT_BOLD);
        p.setTextSize(18);
        p.setTextAlign(Paint.Align.LEFT);
        p.setColor(on ? Ui.TEXT : Ui.DIM);
        c.drawText(name, 6, 20, p);
        float nx = 6 + p.measureText(name) + 10;
        p.setTextAlign(Paint.Align.RIGHT);
        String val = on ? value + " %" : "";
        c.drawText(val, w - 6, 20, p);
        p.setTypeface(Typeface.DEFAULT);
        p.setTextSize(18);
        p.setTextAlign(Paint.Align.LEFT);
        p.setColor(Ui.DIM);
        c.drawText(note, nx, 20, p);

        p.setColor(Ui.KEY);
        c.drawRect(PAD, y - 3, w - PAD, y + 3, p);
        for (int d : detents) {
            p.setColor(Ui.DIM);
            c.drawRect(x(d) - 2, y - 12, x(d) + 2, y + 12, p);
        }
        if (on) {
            p.setColor(Ui.SOFT);
            c.drawRect(Math.min(x(detents[0]), x(value)), y - 3, Math.max(x(detents[0]), x(value)),
                    y + 3, p);
            c.drawCircle(x(value), y, THUMB, p);
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent ev) {
        if (!isEnabled()) {
            return false;
        }
        int a = ev.getActionMasked();
        if (a == MotionEvent.ACTION_DOWN || a == MotionEvent.ACTION_MOVE) {
            getParent().requestDisallowInterceptTouchEvent(true);
            float t = (ev.getX() - PAD) / (getWidth() - 2 * PAD);
            int v = min + Math.round(Math.max(0, Math.min(1, t)) * (max - min) / step) * step;
            for (int d : detents) {
                if (Math.abs(v - d) <= step) {
                    v = d;
                }
            }
            if (v != value) {
                dragged = true;
                listener.onValue(v, true);
            }
        } else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) {
            if (dragged) {
                dragged = false;
                listener.onValue(value, false);
            }
        }
        return true;
    }
}
