package org.od9.dsp;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Locale;

final class Ui {
    static final int BG = 0xff0f1318, PANEL = 0xff1b222a, KEY = 0xff2a343f, KEY_DOWN = 0xff3d4b5a,
            TEXT = 0xffe8eef2, DIM = 0xff8a98a5, TARGET = 0xffffffff, CHIP = 0xffffb74d,
            SOFT = 0xff4dd0e1, LOUD = 0x554caf50, WARN = 0xffef5350, ACTIVE = 0xff00695c,
            BUILTIN = 0xff14202b, GRID = 0xff34404c;
    static final int TOUCH = 72;

    interface Step {
        void run(boolean first);
    }

    static final class Stepper {
        LinearLayout row;
        TextView value;
        StepBar bar;
        Button minus, plus;
    }

    private Ui() {
    }

    static GradientDrawable box(int color) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(8);
        return d;
    }

    static Button button(Context c, String text, View.OnClickListener l) {
        Button b = new Button(c);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextColor(TEXT);
        b.setTextSize(20);
        b.setPadding(6, 0, 6, 0);
        b.setMaxLines(1);
        b.setEllipsize(android.text.TextUtils.TruncateAt.END);
        b.setMinWidth(TOUCH);
        b.setMinimumWidth(TOUCH);
        b.setMinHeight(0);
        b.setMinimumHeight(0);
        StateListDrawable s = new StateListDrawable();
        s.addState(new int[] {android.R.attr.state_pressed}, box(KEY_DOWN));
        s.addState(new int[] {android.R.attr.state_selected}, box(ACTIVE));
        s.addState(new int[] {-android.R.attr.state_enabled}, box(PANEL));
        s.addState(new int[] {}, box(KEY));
        b.setBackground(s);
        b.setStateListAnimator(null);
        b.setOnClickListener(l);
        return b;
    }

    /** Shows an icon, alone or with the label below it as a caption. */
    static Button icon(Button b, int res, String label, boolean caption) {
        return icon(b, res, label, caption, 0);
    }

    /** The same with the icon in one colour, for 0 as it is drawn. */
    static Button icon(Button b, int res, String label, boolean caption, int tint) {
        android.graphics.drawable.Drawable d = b.getContext().getDrawable(res).mutate();
        if (tint != 0) {
            d.setTint(tint);
        }
        int size = caption ? 28 : 40;
        d.setBounds(0, 0, size, size);
        android.text.SpannableString t = new android.text.SpannableString(
                caption ? "\uFFFC\n" + label : "\uFFFC");
        t.setSpan(new android.text.style.ImageSpan(d), 0, 1, 0);
        if (caption) {
            t.setSpan(new android.text.style.AbsoluteSizeSpan(18, true), 1, t.length(), 0);
            b.setMaxLines(2);
            b.setLineSpacing(0, 0.85f);
        }
        b.setText(t);
        b.setContentDescription(label);
        return b;
    }

    /** Acts on touch-down and repeats while held; first is true for the touch-down only. */
    static Button stepButton(Context c, String text, Step s) {
        Button b = button(c, text, null);
        b.setTextSize(30);
        Runnable[] again = new Runnable[1];
        again[0] = () -> {
            if (b.isPressed() && b.isEnabled()) {
                s.run(false);
                b.postDelayed(again[0], android.view.ViewConfiguration.getKeyRepeatDelay());
            }
        };
        b.setOnTouchListener((v, ev) -> {
            int a = ev.getActionMasked();
            if (a == MotionEvent.ACTION_DOWN && v.isEnabled()) {
                v.setPressed(true);
                s.run(true);
                v.postDelayed(again[0], android.view.ViewConfiguration.getLongPressTimeout());
            } else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) {
                v.setPressed(false);
                v.removeCallbacks(again[0]);
            }
            return true;
        });
        return b;
    }

    /** Shows a dialog with buttons large enough for the car. */
    static void show(android.app.AlertDialog.Builder builder) {
        android.app.AlertDialog d = builder.create();
        // the keyboard would cover the buttons; it opens when the name field is tapped
        d.getWindow().setSoftInputMode(
                android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
        d.show();
        for (int which : new int[] {android.content.DialogInterface.BUTTON_POSITIVE,
                android.content.DialogInterface.BUTTON_NEGATIVE,
                android.content.DialogInterface.BUTTON_NEUTRAL}) {
            Button b = d.getButton(which);
            if (b != null) {
                b.setTextSize(20);
                b.setMinHeight(TOUCH);
                b.setMinimumHeight(TOUCH);
                b.setMinWidth(2 * TOUCH);
                b.setMinimumWidth(2 * TOUCH);
            }
        }
        TextView msg = d.findViewById(android.R.id.message);
        if (msg != null) {
            msg.setTextSize(20);
        }
    }

    static void enable(View v, boolean on) {
        v.setEnabled(on);
        v.setAlpha(on ? 1f : 0.35f);
    }

    static TextView label(Context c, String text, int size, int color) {
        TextView t = new TextView(c);
        t.setText(text);
        t.setTextSize(size);
        t.setTextColor(color);
        t.setGravity(Gravity.CENTER_VERTICAL);
        t.setSingleLine(true);
        return t;
    }

    static TextView note(Context c, String text, int size, int color, int lines) {
        TextView t = label(c, text, size, color);
        t.setSingleLine(false);
        t.setMaxLines(lines);
        t.setPadding(8, 0, 8, 0);
        return t;
    }

    static TextView value(Context c) {
        TextView t = label(c, "", 22, TEXT);
        t.setGravity(Gravity.CENTER);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    static LinearLayout row(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    static LinearLayout column(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    static LinearLayout.LayoutParams lp(int w, int h, float weight) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w, h, weight);
        p.setMargins(4, 4, 4, 4);
        return p;
    }

    /** A row or column that takes a share of its parent and leaves the margins to its children. */
    static LinearLayout.LayoutParams share(boolean horizontal, float weight) {
        return horizontal ? new LinearLayout.LayoutParams(0, -1, weight)
                : new LinearLayout.LayoutParams(-1, 0, weight);
    }

    /** Minus button, caption over value (and a step bar when asked for), plus button. */
    static Stepper stepper(Context c, String caption, int buttonWidth, boolean bar, Step minus,
            Step plus) {
        Stepper s = new Stepper();
        s.row = row(c);
        s.minus = stepButton(c, "−", minus);
        s.plus = stepButton(c, "+", plus);
        LinearLayout mid = column(c);
        mid.setGravity(Gravity.CENTER);
        TextView cap = label(c, caption, 18, DIM);
        cap.setGravity(Gravity.CENTER);
        mid.addView(cap, new LinearLayout.LayoutParams(-1, -2));
        s.value = value(c);
        mid.addView(s.value, new LinearLayout.LayoutParams(-1, -2));
        if (bar) {
            s.bar = new StepBar(c);
            LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(-1, 12);
            bp.setMargins(12, 4, 12, 0);
            mid.addView(s.bar, bp);
        }
        s.row.addView(s.minus, lp(buttonWidth, -1, 0));
        s.row.addView(mid, lp(0, -1, 1));
        s.row.addView(s.plus, lp(buttonWidth, -1, 0));
        return s;
    }

    static String db(double v) {
        if (Math.abs(v) < 0.05) {
            return "0 dB";
        }
        String s = v == Math.rint(v) ? String.format(Locale.US, "%+.0f", v)
                : String.format(Locale.US, "%+.1f", v);
        return s.replace('-', '−') + " dB";
    }

    private static String trim(String s) {
        return s.contains(".") ? s.replaceAll("0+$", "").replaceAll("\\.$", "") : s;
    }

    static String hz(double f) {
        if (f >= 10000) {
            return trim(String.format(Locale.US, "%.1f", f / 1000)) + " kHz";
        }
        if (f >= 1000) {
            return trim(String.format(Locale.US, "%.2f", f / 1000)) + " kHz";
        }
        return trim(String.format(Locale.US, f < 100 ? "%.1f" : "%.0f", f)) + " Hz";
    }

    static int blend(int color, float alpha) {
        return Color.argb((int) (alpha * 255), Color.red(color), Color.green(color),
                Color.blue(color));
    }
}
