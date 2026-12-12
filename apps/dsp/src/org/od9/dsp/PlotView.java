package org.od9.dsp;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.view.MotionEvent;
import android.view.View;

import java.util.List;
import java.util.Locale;

/** Response plot: target, chip part, software part, loudness overlay and draggable band nodes. */
final class PlotView extends View {
    private static final double F_LO = 20, F_HI = 20000;
    private static final int[] GRID_F = {20, 50, 100, 200, 500, 1000, 2000, 5000, 10000, 20000};
    private static final String[] GRID_NAME =
            {"20", "50", "100", "200", "500", "1k", "2k", "5k", "10k", "20k"};
    private static final float LEFT = 48, RIGHT = 14, TOP = 10, BOTTOM = 32;
    private static final float NODE = 18, REACH = 56, SLOP = 12;
    private static final int EFFECTS = 0xfff06292;
    private static final long RELOCK_MS = 15000;
    static final int MEASURED = 0xffba68c8;
    private float legendY;

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private Engine engine;
    private Runnable onSelect;
    private Band sel;
    private int selIndex;
    boolean editable = true;
    /** Calibration page: named curves around a flat target, in place of the sound state. */
    double[][] shown;
    String[] shownNames;
    int[] shownColors;
    /** Per shown curve, the points the measurement trusts; the rest is drawn faint. Null: all. */
    boolean[][] shownOk;
    private boolean locked = true, held;
    private final Runnable relock = () -> setLocked(true);
    private final Runnable hold = () -> {
        held = true;
        drag = null;
        performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS);
        setLocked(!locked);
    };
    private Band drag;
    private boolean moved;
    private float downX, downY, offX, offY;
    private double range = 12;

    PlotView(Context c) {
        super(c);
        setBackground(Ui.box(Ui.PANEL));
    }

    void bind(Engine e, Runnable onSelect) {
        engine = e;
        this.onSelect = onSelect;
    }

    /** The selected band; a list that lost it (undo, preset load) keeps the selection by position. */
    Band selected() {
        List<Band> l = engine.bands;
        if (l.isEmpty()) {
            sel = null;
            selIndex = 0;
            return null;
        }
        int i = l.indexOf(sel);
        if (i < 0) {
            i = Math.max(0, Math.min(selIndex, l.size() - 1));
            sel = l.get(i);
        }
        selIndex = i;
        return sel;
    }

    int selectedIndex() {
        return selected() == null ? -1 : selIndex;
    }

    void select(Band b) {
        sel = b;
        selected();
        invalidate();
        if (onSelect != null) {
            onSelect.run();
        }
    }

    private void setLocked(boolean on) {
        locked = on;
        removeCallbacks(relock);
        if (!on) {
            postDelayed(relock, RELOCK_MS);
        }
        invalidate();
    }

    private float x(double f) {
        return (float) (LEFT + (getWidth() - LEFT - RIGHT) * Math.log(f / F_LO)
                / Math.log(F_HI / F_LO));
    }

    private float y(double db) {
        float h = getHeight() - TOP - BOTTOM;
        float py = (float) (TOP + h / 2 - db / range * h / 2);
        return Math.max(TOP, Math.min(TOP + h, py));
    }

    private double freqAt(float px) {
        double t = (px - LEFT) / (getWidth() - LEFT - RIGHT);
        return F_LO * Math.pow(F_HI / F_LO, Math.max(0, Math.min(1, t)));
    }

    private double dbAt(float py) {
        float h = getHeight() - TOP - BOTTOM;
        return -(py - TOP - h / 2) / (h / 2) * range;
    }

    private static double round(double f) {
        double step = f < 200 ? 1 : f < 1000 ? 5 : f < 2000 ? 10 : f < 10000 ? 50 : 100;
        return Math.rint(f / step) * step;
    }

    private void trace(double[] d, double[] base) {
        path.rewind();
        for (int i = 0; i < Split.N; i++) {
            float px = x(Split.FREQ[i]);
            float py = y(d[i] + (base == null ? 0 : base[i]));
            if (i == 0) {
                path.moveTo(px, py);
            } else {
                path.lineTo(px, py);
            }
        }
    }

    private void curve(Canvas c, double[] d, int color, float width) {
        trace(d, null);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(width);
        p.setColor(color);
        c.drawPath(path, p);
    }

    private void fill(Canvas c, double[] top, double[] base, int color) {
        trace(top, base);
        for (int i = Split.N - 1; i >= 0; i--) {
            path.lineTo(x(Split.FREQ[i]), y(base == null ? 0 : base[i]));
        }
        path.close();
        p.setStyle(Paint.Style.FILL);
        p.setColor(color);
        c.drawPath(path, p);
    }

    @Override
    protected void onDraw(Canvas c) {
        if (engine == null) {
            return;
        }
        Split s = engine.split;
        boolean cal = shown != null;
        boolean corrected = !cal && engine.calibrationLive();
        double[] loud = cal ? null : engine.loudnessCurve();
        if (drag == null) {
            double max = 0;
            for (int i = 0; i < Split.N; i++) {
                for (int k = 0; cal && k < shown.length; k++) {
                    max = Math.max(max, Math.min(18, Math.abs(shown[k][i])));
                }
                if (!cal) {
                    max = Math.max(max, Math.max(Math.max(Math.abs(s.target[i]),
                            Math.abs(s.chip[i])), Math.min(18, Math.abs(s.heard[i]))));
                }
                if (corrected) {
                    max = Math.max(max, Math.min(11, Math.abs(s.calCurve[i])));
                }
            }
            if (loud != null) {
                max = Math.max(max, s.heard[0] + loud[0]);
            }
            range = max > 17 ? 30 : max > 11 ? 18 : 12;
        }

        p.setTypeface(Typeface.DEFAULT);
        p.setTextAlign(Paint.Align.LEFT);
        p.setStrokeWidth(1);
        p.setTextSize(18);
        float bottom = getHeight() - BOTTOM;
        for (int i = 0; i < GRID_F.length; i++) {
            float px = x(GRID_F[i]);
            p.setColor(0xff34404c);
            p.setStyle(Paint.Style.STROKE);
            c.drawLine(px, TOP, px, bottom, p);
            p.setColor(Ui.DIM);
            p.setStyle(Paint.Style.FILL);
            c.drawText(GRID_NAME[i], Math.min(px - 10, getWidth() - 38), getHeight() - 9, p);
        }
        for (double d = -range; d <= range; d += range / 3) {
            float py = y(d);
            p.setColor(d == 0 ? 0xff5c6b78 : 0xff34404c);
            p.setStyle(Paint.Style.STROKE);
            c.drawLine(LEFT, py, getWidth() - RIGHT, py, p);
            p.setColor(Ui.DIM);
            p.setStyle(Paint.Style.FILL);
            c.drawText(String.format(Locale.US, "%+d", (int) d).replace("+0", "0"), 6,
                    Math.max(py + 6, TOP + 14), p);
        }

        if (loud != null) {
            fill(c, loud, s.heard, Ui.LOUD);
        }
        float lx = LEFT + 12;
        legendY = 0;
        if (cal) {
            for (int k = 0; k < shown.length; k++) {
                boolean[] ok = shownOk != null && k < shownOk.length ? shownOk[k] : null;
                if (ok == null) {
                    curve(c, shown[k], shownColors[k], 3);
                } else {
                    curve(c, shown[k], Ui.blend(shownColors[k], 0.3f), 2);
                    path.rewind();
                    boolean pen = false;
                    for (int i = 0; i < Split.N; i++) {
                        if (!ok[i]) {
                            pen = false;
                        } else if (pen) {
                            path.lineTo(x(Split.FREQ[i]), y(shown[k][i]));
                        } else {
                            path.moveTo(x(Split.FREQ[i]), y(shown[k][i]));
                            pen = true;
                        }
                    }
                    p.setStrokeWidth(3);
                    p.setColor(shownColors[k]);
                    c.drawPath(path, p);
                }
                lx = legend(c, lx, shownNames[k], shownColors[k]);
            }
            return;
        }
        Band b = editable ? selected() : null;
        fill(c, s.chip, null, Ui.blend(Ui.CHIP, 0.35f));
        if (s.active) {
            double[] rest = new double[Split.N];
            for (int i = 0; i < Split.N; i++) {
                rest[i] = s.heard[i] - s.chip[i];
            }
            fill(c, rest, s.chip, Ui.blend(Ui.SOFT, 0.55f));
        }
        curve(c, s.chip, Ui.CHIP, 2);
        curve(c, s.target, Ui.TARGET, 4);
        boolean tilt = s.air != 0 || s.body != 0;
        if (tilt) {
            curve(c, s.heard, EFFECTS, 2);
        }
        if (corrected) {
            curve(c, s.calCurve, MEASURED, 2);
        }

        List<Band> bands = engine.bands;
        for (int i = 0; editable && i < bands.size(); i++) {
            if (bands.get(i) != b) {
                node(c, bands.get(i), i, false);
            }
        }
        if (b != null) {
            node(c, b, selIndex, true);
        }

        lx = legend(c, lx, "target", Ui.TARGET);
        lx = legend(c, lx, "DSP", Ui.CHIP);
        if (s.active) {
            lx = legend(c, lx, "SW", Ui.SOFT);
        }
        if (tilt) {
            lx = legend(c, lx, "effects", EFFECTS);
        }
        if (corrected) {
            lx = legend(c, lx, "calibration", MEASURED);
        }
        if (loud != null) {
            legend(c, lx, "loudness " + Ui.db(Math.rint(loud[0])), 0xff4caf50);
        }
        if (editable) {
            p.setTextAlign(Paint.Align.RIGHT);
            p.setColor(locked ? Ui.DIM : Ui.SOFT);
            c.drawText(locked ? "Hold to edit" : "Editing · hold to lock", getWidth() - RIGHT - 8,
                    bottom - 10, p);
            p.setTextAlign(Paint.Align.LEFT);
            if (drag != null && moved && bands.contains(drag)) {
                bubble(c, drag);
            }
        }
    }

    private void bubble(Canvas c, Band b) {
        String t = (engine.model.matches(b) ? "" : Ui.hz(b.f) + "   ") + Ui.db(b.gain);
        p.setTypeface(Typeface.DEFAULT_BOLD);
        p.setTextSize(20);
        float w = p.measureText(t) + 24, h = 36;
        float px = Math.max(LEFT + 4, Math.min(getWidth() - RIGHT - w - 4, x(b.f) - w / 2));
        float py = y(b.gain) - NODE - 14 - h;
        if (py < TOP) {
            py = y(b.gain) + NODE + 14;
        }
        p.setStyle(Paint.Style.FILL);
        p.setColor(Ui.KEY_DOWN);
        c.drawRoundRect(px, py, px + w, py + h, 8, 8, p);
        p.setColor(Ui.TEXT);
        c.drawText(t, px + 12, py + 26, p);
        p.setTypeface(Typeface.DEFAULT);
        p.setTextSize(18);
    }

    private void node(Canvas c, Band b, int index, boolean selected) {
        float px = x(b.f), py = y(b.gain), r = selected ? NODE + 3 : NODE;
        boolean chip = engine.model.matches(b);
        p.setStyle(Paint.Style.FILL);
        p.setColor(Ui.blend(selected ? Ui.SOFT : chip ? Ui.CHIP : Ui.TEXT,
                locked ? 0.45f : selected ? 1f : 0.8f));
        if (chip) {
            c.drawRect(px - r, py - r, px + r, py + r, p);
        } else {
            c.drawCircle(px, py, r, p);
        }
        if (selected) {
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(3);
            p.setColor(Ui.TARGET);
            if (chip) {
                c.drawRect(px - r, py - r, px + r, py + r, p);
            } else {
                c.drawCircle(px, py, r, p);
            }
            p.setStyle(Paint.Style.FILL);
        }
        p.setColor(Ui.BG);
        p.setTextSize(20);
        p.setTypeface(Typeface.DEFAULT_BOLD);
        p.setTextAlign(Paint.Align.CENTER);
        c.drawText(String.valueOf(index + 1), px, py + 7, p);
        p.setTypeface(Typeface.DEFAULT);
        p.setTextAlign(Paint.Align.LEFT);
        p.setTextSize(18);
    }

    private float legend(Canvas c, float lx, String name, int color) {
        float w = 34 + p.measureText(name);
        if (lx + w > getWidth() - RIGHT && lx > LEFT + 12) {
            lx = LEFT + 12;
            legendY += 24;
        }
        p.setStyle(Paint.Style.FILL);
        p.setColor(color);
        c.drawRect(lx, legendY + 18, lx + 18, legendY + 24, p);
        p.setColor(Ui.DIM);
        c.drawText(name, lx + 24, legendY + 27, p);
        return lx + w;
    }

    @Override
    public boolean onTouchEvent(MotionEvent ev) {
        if (engine == null || !editable) {
            return false;
        }
        List<Band> bands = engine.bands;
        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_DOWN: {
                Band best = null;
                double bestD = REACH * REACH;
                for (Band b : bands) {
                    double dx = x(b.f) - ev.getX(), dy = y(b.gain) - ev.getY();
                    double d = dx * dx + dy * dy;
                    if (d < bestD || (d == bestD && b == sel)) {
                        bestD = d;
                        best = b;
                    }
                }
                held = false;
                moved = false;
                downX = ev.getX();
                downY = ev.getY();
                postDelayed(hold, android.view.ViewConfiguration.getLongPressTimeout());
                if (!locked) {
                    setLocked(false);
                }
                drag = locked ? null : best;
                if (best != null) {
                    offX = x(best.f) - downX;
                    offY = y(best.gain) - downY;
                    select(best);
                }
                getParent().requestDisallowInterceptTouchEvent(true);
                return true;
            }
            case MotionEvent.ACTION_MOVE:
                if (!moved && !held
                        && Math.hypot(ev.getX() - downX, ev.getY() - downY) >= SLOP) {
                    removeCallbacks(hold);
                    moved = true;
                    if (drag != null) {
                        engine.beginEdit();
                    }
                }
                if (drag == null || !moved || !bands.contains(drag)) {
                    return true;
                }
                boolean chip = engine.model.matches(drag);
                double lim = chip ? 14 : 15;
                double g = Math.rint(dbAt(ev.getY() + offY) * 2) / 2;
                drag.gain = Math.max(-lim, Math.min(lim, g));
                if (!chip) {
                    drag.f = Math.max(F_LO, Math.min(F_HI, round(freqAt(ev.getX() + offX))));
                    drag.chip = Band.NONE;
                }
                drag.auto = false;
                engine.bandsChanged(true);
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                removeCallbacks(hold);
                boolean changed = drag != null && moved;
                drag = null;
                if (changed) {
                    engine.bandsChanged(false);
                }
                invalidate();
                return true;
            default:
                return false;
        }
    }
}
