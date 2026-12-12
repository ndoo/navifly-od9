package org.od9.dsp;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.MotionEvent;
import android.view.View;

/** Fade and balance pad: x is balance, y is fade. */
final class PadView extends View {
    private static final float EDGE = 40, DOT = 30, GAP = 22;
    private final Path dot = new Path();
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private Engine engine;

    PadView(Context c) {
        super(c);
        setBackground(Ui.box(Ui.PANEL));
    }

    void bind(Engine e) {
        engine = e;
    }

    @Override
    protected void onDraw(Canvas c) {
        if (engine == null) {
            return;
        }
        float w = getWidth(), h = getHeight();
        p.setColor(Ui.GRID);
        p.setStrokeWidth(1);
        c.drawLine(w / 2, EDGE + GAP, w / 2, h - EDGE - GAP, p);
        c.drawLine(EDGE + 2 * GAP, h / 2, w - EDGE - 2 * GAP, h / 2, p);
        float m = engine.fieldMax;
        float px = EDGE + (w - 2 * EDGE) * engine.balance / m;
        float py = EDGE + (h - 2 * EDGE) * engine.fade / m;
        p.setColor(Ui.SOFT);
        c.drawCircle(px, py, DOT, p);
        p.setTextSize(20);
        p.setTextAlign(Paint.Align.CENTER);
        dot.rewind();
        dot.addCircle(px, py, DOT, Path.Direction.CW);
        for (int pass = 0; pass < 2; pass++) {
            // the second pass redraws, in the dark colour, the parts that lie on the dot
            c.save();
            if (pass == 1) {
                c.clipPath(dot);
            }
            p.setColor(pass == 0 ? Ui.DIM : Ui.BG);
            c.drawText("Front", w / 2, EDGE + 7, p);
            c.drawText("Rear", w / 2, h - EDGE + 7, p);
            c.drawText("Left", EDGE, h / 2 + 7, p);
            c.drawText("Right", w - EDGE, h / 2 + 7, p);
            c.restore();
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent ev) {
        if (engine == null) {
            return false;
        }
        if (ev.getActionMasked() == MotionEvent.ACTION_DOWN
                || ev.getActionMasked() == MotionEvent.ACTION_MOVE) {
            float m = engine.fieldMax;
            int b = Math.round((ev.getX() - EDGE) / (getWidth() - 2 * EDGE) * m);
            int f = Math.round((ev.getY() - EDGE) / (getHeight() - 2 * EDGE) * m);
            if (b != engine.balance || f != engine.fade) {
                engine.setField(b, f);
            }
            getParent().requestDisallowInterceptTouchEvent(true);
        }
        return true;
    }
}
