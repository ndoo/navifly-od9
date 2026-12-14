package org.od9.dsp;

import android.app.AlertDialog;
import android.content.res.ColorStateList;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

/** The dialog of a guided measurement: title, a count or an animation, text and two buttons. */
final class RunDialog {
    static final int READY = 0, RUN = 1, END = 2;
    static final String MIC = "mic", SPIN = "spin", DONE = "done", FAIL = "fail",
            REWIRE = "rewire", ALERT = "alert", UNSUPPORTED = "unsupported",
            UNHEARD = "unheard", ERROR = "error";
    private static final int WIDTH = 860, RING = 128;

    private final MainActivity a;
    private final AlertDialog dialog;
    private final LinearLayout box;
    private final TextView title, big, text;
    private final FrameLayout mid;
    private final ProgressBar spin;
    private final ImageView icon;
    private final RingView ring;
    private final Button cancel, go;
    private final Runnable close = this::close;
    private final boolean map;
    private boolean ended, open = true;

    /**
     * under, when given, fills the middle behind the animation, which then sits at its top.
     * onCancel runs for the Cancel button while a run is on; onClosed when the dialog has gone.
     */
    RunDialog(MainActivity activity, int height, View under, Runnable onGo, Runnable onCancel,
            Runnable onClosed) {
        a = activity;
        map = under != null;
        box = Ui.column(a);
        box.setPadding(24, 16, 24, 8);
        box.setMinimumHeight(height);
        title = Ui.label(a, "", 32, Ui.TEXT);
        big = Ui.label(a, "", 88, Ui.SOFT);
        text = Ui.note(a, "", 24, Ui.TEXT, 6);
        text.setPadding(8, 0, 8, 16);
        for (TextView t : new TextView[] {title, big, text}) {
            t.setGravity(Gravity.CENTER);
        }
        go = Ui.button(a, "Start", v -> onGo.run());
        cancel = Ui.button(a, "Cancel", v -> {
            if (ended || go.getVisibility() == View.VISIBLE) {
                close();
            } else {
                onCancel.run();
            }
        });
        LinearLayout row = Ui.row(a);
        row.addView(cancel, Ui.lp(0, -1, 1));
        row.addView(go, Ui.lp(0, -1, 1));
        box.addView(title, Ui.lp(-1, 56, 0));
        mid = new FrameLayout(a);
        spin = new ProgressBar(a, null, android.R.attr.progressBarStyleLarge);
        spin.setIndeterminateTintList(ColorStateList.valueOf(Ui.SOFT));
        icon = new ImageView(a);
        ring = new RingView(a);
        int at = under == null ? Gravity.CENTER : Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        if (under != null) {
            mid.addView(under, new FrameLayout.LayoutParams(-1, -1));
            big.setGravity(Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        }
        mid.addView(big, new FrameLayout.LayoutParams(-1, -1));
        mid.addView(spin, new FrameLayout.LayoutParams(RING, RING, at));
        mid.addView(ring, new FrameLayout.LayoutParams(RING, RING, at));
        FrameLayout.LayoutParams ip = new FrameLayout.LayoutParams(52, 52, at);
        ip.topMargin = under == null ? 0 : (RING - 52) / 2;
        mid.addView(icon, ip);
        box.addView(mid, Ui.lp(-1, 0, 1));
        box.addView(text, Ui.lp(-1, 0, 1));
        box.addView(row, Ui.lp(-1, Ui.TOUCH + 12, 0));
        box.setOnClickListener(v -> {
            if (ended) {
                close();
            }
        });
        dialog = new AlertDialog.Builder(a).setView(box).create();
        dialog.setCanceledOnTouchOutside(false);
        dialog.setOnDismissListener(d -> {
            box.removeCallbacks(close);
            open = false;
            onClosed.run();
        });
        dialog.show();
        dialog.getWindow().setBackgroundDrawable(Ui.box(Ui.PANEL));
        dialog.getWindow().setLayout(WIDTH, height);
    }

    boolean open() {
        return open;
    }

    void close() {
        if (open) {
            dialog.dismiss();
        }
    }

    /** Shows the start button beside Close on an end screen, under another label. */
    void offer(String label) {
        go.setText(label);
        go.setVisibility(View.VISIBLE);
    }

    /** big is a count, one of the icon names above, or empty for text alone. */
    void show(String heading, String what, CharSequence body, int mode) {
        if (!open) {
            return;
        }
        ended = mode == END;
        title.setText(heading);
        boolean mic = what.equals(MIC), spinning = mic || what.equals(SPIN);
        boolean rewire = what.equals(REWIRE), unsupported = what.equals(UNSUPPORTED);
        boolean unheard = what.equals(UNHEARD), error = what.equals(ERROR);
        boolean fail = rewire || unsupported || unheard || error || what.equals(FAIL);
        boolean alert = what.equals(ALERT) || unsupported, done = fail || alert || what.equals(DONE);
        big.setText(spinning || done ? "" : what);
        mid.setVisibility(what.isEmpty() ? View.GONE : View.VISIBLE);
        // the text takes the middle when nothing else is there, and sits above the buttons otherwise
        text.setLayoutParams(what.isEmpty() ? Ui.lp(-1, 0, 1) : Ui.lp(-1, -2, 0));
        spin.setVisibility(spinning ? View.VISIBLE : View.GONE);
        icon.setVisibility(spinning || fail || alert ? View.VISIBLE : View.GONE);
        icon.setImageResource(mic ? R.drawable.ic_md_mic : rewire ? R.drawable.mdi_tools
                : unheard ? R.drawable.mdi_ear_hearing_off : alert ? R.drawable.mdi_alert
                : error ? R.drawable.mdi_alert_circle : fail ? R.drawable.mdi_engine
                : R.drawable.mdi_sine_wave);
        if (fail || alert) {
            icon.setColorFilter(fail ? Ui.WARN : Ui.SOFT);
        } else {
            icon.clearColorFilter();
        }
        ring.setVisibility(done ? View.VISIBLE : View.GONE);
        if (done) {
            ring.play(!fail, !fail && !alert);
        }
        text.setTextSize(map && done && body.length() > 150 ? 20 : 24);
        text.setText(body);
        go.setVisibility(mode == READY ? View.VISIBLE : View.GONE);
        cancel.setText(mode == END ? "Close" : "Cancel");
    }

    /** Counts down from three, then shows what is running; for the worker thread. */
    void step(String heading, String ahead, String running) throws InterruptedException {
        for (int n = 3; n > 0; n--) {
            String count = String.valueOf(n);
            a.runOnUiThread(() -> show(heading, count, ahead, RUN));
            Thread.sleep(1000);
        }
        a.runOnUiThread(() -> show(heading, MIC, running, RUN));
    }

    void say(String s) {
        a.runOnUiThread(() -> {
            if (open) {
                text.setText(s);
            }
        });
    }

    void closeAfter(long ms) {
        if (open) {
            box.postDelayed(close, ms);
        }
    }
}
