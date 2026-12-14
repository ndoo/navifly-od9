package org.od9.dsp;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

/** A ring in the proportions of the system's progress spinner that fills once around a mark. */
final class RingView extends View {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path tick = new Path();
    private float t;
    private boolean tickOn;

    RingView(Context c) {
        super(c);
        p.setStyle(Paint.Style.STROKE);
        p.setColor(Ui.SOFT);
        p.setStrokeCap(Paint.Cap.SQUARE);
        p.setStrokeJoin(Paint.Join.MITER);
    }

    /** Fills the ring, in the warning colour unless ok, and draws a tick in it when tick. */
    void play(boolean ok, boolean tick) {
        tickOn = tick;
        p.setColor(ok ? Ui.SOFT : Ui.WARN);
        ValueAnimator a = ValueAnimator.ofFloat(0, 1);
        a.setDuration(900);
        a.addUpdateListener(v -> {
            t = (float) v.getAnimatedValue();
            invalidate();
        });
        a.start();
    }

    @Override
    protected void onDraw(Canvas c) {
        float s = Math.min(getWidth(), getHeight()), cx = getWidth() / 2f, cy = getHeight() / 2f;
        float r = 0.395f * s, ring = Math.min(1, t / 0.7f), mark = Math.max(0, (t - 0.7f) / 0.3f);
        p.setStrokeWidth(0.083f * s);
        c.drawArc(cx - r, cy - r, cx + r, cy + r, -90, 360 * ring, false, p);
        if (mark > 0 && tickOn) {
            float x0 = cx - 0.42f * r, y0 = cy + 0.04f * r, x1 = cx - 0.12f * r, y1 = cy + 0.34f * r;
            float x2 = cx + 0.46f * r, y2 = cy - 0.3f * r, a = Math.min(1, mark / 0.4f);
            float b = Math.max(0, (mark - 0.4f) / 0.6f);
            tick.rewind();
            tick.moveTo(x0, y0);
            tick.lineTo(x0 + (x1 - x0) * a, y0 + (y1 - y0) * a);
            if (b > 0) {
                tick.lineTo(x1 + (x2 - x1) * b, y1 + (y2 - y1) * b);
            }
            c.drawPath(tick, p);
        }
    }
}
