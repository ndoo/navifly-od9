package org.od9.dsp;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.view.View;

/** The speakers seen from above, around the run dialog's animation, each with its verdict. */
final class SpeakerView extends View {
    private static final String[] NAMES = {"Front left", "Front right", "Rear left", "Rear right",
            "Subwoofer"};
    private static final String[] TEXT = {"In phase", "Out of phase", "Not connected", "Unclear",
            "Output off", "Heard", "Connected", "Swap wires"};
    private static final int CENTRE = 240, GAP = 8, SUB_TOP = 136;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private int[] verdict;
    private int playing;

    SpeakerView(Context c) {
        super(c);
        p.setTextAlign(Paint.Align.CENTER);
    }

    /** Verdicts as PhaseAnalysis gives them, or null before a result. */
    void set(int[] v) {
        verdict = v;
        playing = 0;
        invalidate();
    }

    /** Highlights the speakers of a bit mask (bit 4 = subwoofer). */
    void playing(int mask) {
        playing = mask;
        invalidate();
    }

    private void tile(Canvas c, int i, float l, float t, float r, float b) {
        boolean on = (playing >> i & 1) == 1;
        int v = verdict == null ? -1 : verdict[i];
        p.setColor(on ? Ui.KEY_DOWN : Ui.BG);
        c.drawRoundRect(l, t, r, b, 8, 8, p);
        boolean two = b - t >= 60;
        p.setTypeface(Typeface.DEFAULT);
        p.setTextSize(18);
        p.setColor(Ui.DIM);
        float x = (l + r) / 2, y = (t + b) / 2;
        String say = v < 0 ? "" : i == PhaseAnalysis.SUB && v == PhaseAnalysis.NONE ? "Not heard"
                : TEXT[v];
        if (!two) {
            c.drawText(NAMES[i] + (say.isEmpty() ? "" : ": " + say), x, y + 6, p);
            return;
        }
        c.drawText(NAMES[i], x, say.isEmpty() ? y + 6 : y - 8, p);
        p.setTypeface(Typeface.DEFAULT_BOLD);
        p.setTextSize(20);
        p.setColor(v == PhaseAnalysis.IN ? Ui.SOFT : v == PhaseAnalysis.OUT ? Ui.CHIP
                : v == PhaseAnalysis.UNCLEAR || v == PhaseAnalysis.REWIRE ? Ui.WARN
                : v == PhaseAnalysis.NONE || v == PhaseAnalysis.OFF ? Ui.DIM : Ui.TEXT);
        c.drawText(say, x, y + 20, p);
        if (v == PhaseAnalysis.REWIRE) {
            p.setColor(Ui.WARN);
            c.drawCircle(r - 18, t + 18, 12, p);
            p.setColor(Ui.TEXT);
            c.drawText("!", r - 18, t + 25, p);
        }
    }

    @Override
    protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight(), side = (w - CENTRE) / 2, row = (h - GAP) / 2;
        for (int i = 0; i < 4; i++) {
            float l = i % 2 == 0 ? 0 : w - side, t = i < 2 ? 0 : row + GAP;
            tile(c, i, l, t, l + side, t + row);
        }
        if (h - SUB_TOP >= 28) {
            tile(c, PhaseAnalysis.SUB, side + GAP, SUB_TOP, w - side - GAP, h);
        }
    }
}
