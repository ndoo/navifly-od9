package org.od9.dsp;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.View;

/** One tile of the preset grid: name, kind and a thumbnail of the target curve. */
final class PresetTile extends View {
    private static final int HEIGHT = 168;
    private static final double RANGE_DB = 12;

    private final TextPaint p = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private String name = "", tag = "";
    private double[] curve;
    private boolean used, builtin;

    PresetTile(Context c) {
        super(c);
    }

    void set(String name, String tag, double[] curve, boolean used, boolean builtin) {
        this.name = name;
        this.tag = tag;
        this.curve = curve;
        this.used = used;
        this.builtin = builtin;
        invalidate();
    }

    @Override
    protected void onMeasure(int w, int h) {
        setMeasuredDimension(MeasureSpec.getSize(w), HEIGHT);
    }

    private void line(Canvas c, String s, float y) {
        c.drawText(TextUtils.ellipsize(s, p, getWidth() - 36, TextUtils.TruncateAt.END).toString(),
                18, y, p);
    }

    @Override
    protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight();
        p.setStyle(Paint.Style.FILL);
        p.setColor(used ? Ui.ACTIVE : builtin ? Ui.BUILTIN : Ui.KEY);
        c.drawRoundRect(4, 4, w - 4, h - 4, 8, 8, p);
        if (builtin && !used) {
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(2);
            p.setColor(Ui.GRID);
            c.drawRoundRect(5, 5, w - 5, h - 5, 8, 8, p);
            p.setStyle(Paint.Style.FILL);
        }
        p.setColor(Ui.TEXT);
        p.setTextSize(20);
        p.setTypeface(Typeface.DEFAULT_BOLD);
        line(c, name, 36);
        p.setTypeface(Typeface.DEFAULT);
        p.setTextSize(18);
        p.setColor(used ? Ui.TEXT : Ui.DIM);
        line(c, tag, 62);
        if (curve == null) {
            return;
        }
        float top = 76, bottom = h - 16, mid = (top + bottom) / 2;
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1);
        p.setColor(used ? Ui.blend(Ui.TEXT, 0.4f) : Ui.GRID);
        c.drawLine(18, mid, w - 18, mid, p);
        path.rewind();
        for (int i = 0; i < Split.N; i++) {
            float px = 18 + (w - 36) * i / (Split.N - 1);
            double d = Math.max(-RANGE_DB, Math.min(RANGE_DB, curve[i]));
            float py = (float) (mid - d / RANGE_DB * (bottom - top) / 2);
            if (i == 0) {
                path.moveTo(px, py);
            } else {
                path.lineTo(px, py);
            }
        }
        p.setStrokeWidth(3);
        p.setColor(builtin && !used ? Ui.DIM : Ui.TEXT);
        c.drawPath(path, p);
    }
}
