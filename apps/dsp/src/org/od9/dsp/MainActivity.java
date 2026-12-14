package org.od9.dsp;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class MainActivity extends Activity {
    private static final int PRESETS = 0, EQ = 1, TONE = 2, FX = 3, FIELD = 4, CAL = 5;
    private static final String[] PAGES = {"Presets", "Equaliser", "Tone", "Effects", "Sound field",
            "Calibration"};
    private static final int[] PAGE_ICONS = {R.drawable.ic_md_list,
            R.drawable.ic_md_equalizer, R.drawable.ic_md_tune, R.drawable.ic_md_effects,
            R.drawable.ic_md_field, R.drawable.ic_md_mic};
    private static final int VIEWS = PAGES.length;
    private static final int NAV_WIDTH = 128, PANEL_WIDTH = 540;
    private static final double SEMITONE = Math.pow(2, 1 / 12.0);

    Engine e;
    private final Runnable refresh = this::refresh;
    private int page = -1;
    private final Button[] navButtons = new Button[PAGES.length];
    private final View[] canvases = new View[VIEWS];
    private final View[] panels = new View[VIEWS];
    private CalibrationPage calibration;

    private TextView presetLabel, statusLabel;
    private Button swButton, undoButton, holdButton;

    private PlotView tonePlot, plot, fxPlot;
    private FxSlider airSlider, bodySlider, stereoSlider;
    private Button stereoMinus, stereoPlus, fxReset;
    private TextView fxNote;
    private Ui.Stepper toneBass, toneTreble, bandFreq, bandGain, bandQ;
    private Button loudButton, bassSwitchButton;
    private TextView eqFault, bandTitle, emptyHint;
    private View eqPanelRows, editor;
    private Button prevButton, nextButton, deleteButton, spreadButton, bandType;
    private PadView pad;
    private boolean redoShown;
    private BaseAdapter presetAdapter;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_FULLSCREEN);
        e = Engine.get(this);
        try {
            startForegroundService(new android.content.Intent(this, DspService.class));
        } catch (RuntimeException ex) {
            // the persistent process does not need it
        }
        build();
    }

    @Override
    public void onWindowFocusChanged(boolean focus) {
        super.onWindowFocusChanged(focus);
        if (focus) {
            getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN
                    | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                    | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        e.addListener(refresh);
        e.setVisible(true);
    }

    @Override
    protected void onPause() {
        e.setHold(false);
        if (calibration != null) {
            calibration.cancel();
        }
        e.removeListener(refresh);
        e.setVisible(false);
        super.onPause();
    }

    private boolean rightHandDrive() {
        try {
            Object v = Class.forName("android.os.SystemProperties")
                    .getMethod("get", String.class, String.class)
                    .invoke(null, "persist.jancar.right.drive", "0");
            return "1".equals(v);
        } catch (ReflectiveOperationException ex) {
            return false;
        }
    }

    private void build() {
        LinearLayout root = Ui.row(this);
        root.setBackgroundColor(Ui.BG);
        root.setPadding(4, 4, 4, 4);

        LinearLayout nav = Ui.column(this);
        for (int i = 0; i < PAGES.length; i++) {
            final int n = i;
            navButtons[i] = Ui.icon(Ui.button(this, "", v -> showPage(n)), PAGE_ICONS[i], PAGES[i],
                    true);
            nav.addView(navButtons[i], Ui.lp(-1, 0, 1));
        }

        buildTone();
        buildPresets();
        buildEqualiser();
        buildEffects();
        buildField();
        calibration = new CalibrationPage(this);
        canvases[CAL] = calibration.canvas;
        panels[CAL] = calibration.panel;

        FrameLayout canvasFrame = new FrameLayout(this), panelFrame = new FrameLayout(this);
        for (int i = 0; i < VIEWS; i++) {
            canvasFrame.addView(canvases[i], new FrameLayout.LayoutParams(-1, -1));
            panelFrame.addView(panels[i], new FrameLayout.LayoutParams(-1, -1));
        }
        LinearLayout side = Ui.column(this);
        side.addView(buildGlobal(), Ui.share(false, 1));
        side.addView(panelFrame, Ui.share(false, 4));

        // controls sit between the picture and the page bar, on the driver's side
        View[] order = {canvasFrame, side, nav};
        boolean rhd = rightHandDrive();
        for (int i = 0; i < 3; i++) {
            View v = order[rhd ? i : 2 - i];
            root.addView(v, v == canvasFrame ? new LinearLayout.LayoutParams(0, -1, 1)
                    : new LinearLayout.LayoutParams(v == nav ? NAV_WIDTH : PANEL_WIDTH, -1));
        }
        setContentView(root);
        showPage(e.hardwareView || !e.softwareAvailable() ? TONE : EQ);
    }

    private void showPage(int n) {
        if (page == CAL && n != CAL) {
            calibration.cancel();
        }
        page = n;
        showPageViews();
        if (n == TONE) {
            e.setHardwareView(true);
        } else if (n == EQ && e.softwareAvailable()) {
            e.setHardwareView(false);
        }
        if (n == FX) {
            e.probeEffect();
        }
        refresh();
    }

    private void showPageViews() {
        for (int i = 0; i < VIEWS; i++) {
            canvases[i].setVisibility(i == page ? View.VISIBLE : View.GONE);
            panels[i].setVisibility(i == page ? View.VISIBLE : View.GONE);
        }
        for (int i = 0; i < PAGES.length; i++) {
            navButtons[i].setSelected(i == page);
        }
    }

    /** Refreshes every page, for state that is not the engine's. */
    void refreshAll() {
        refresh();
    }

    @Override
    public void onRequestPermissionsResult(int request, String[] permissions, int[] results) {
        calibration.onPermission(request, results.length > 0
                && results[0] == android.content.pm.PackageManager.PERMISSION_GRANTED);
    }

    void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_LONG).show();
    }

    // ---- state, DSP button, compare and undo: the top row of the controls on every page ----

    private View buildGlobal() {
        LinearLayout s = Ui.row(this);
        LinearLayout name = Ui.column(this);
        name.setGravity(Gravity.CENTER_VERTICAL);
        presetLabel = Ui.note(this, "", 18, Ui.TEXT, 1);
        presetLabel.setTypeface(Typeface.DEFAULT_BOLD);
        presetLabel.setEllipsize(TextUtils.TruncateAt.END);
        name.addView(presetLabel, new LinearLayout.LayoutParams(-1, -2));
        statusLabel = Ui.note(this, "", 18, Ui.DIM, 2);
        name.addView(statusLabel, new LinearLayout.LayoutParams(-1, -2));
        s.addView(name, Ui.lp(0, -1, 1));

        swButton = Ui.button(this, "DSP", v -> e.toggleSoftware());
        swButton.setTypeface(Typeface.DEFAULT_BOLD);
        s.addView(swButton, Ui.lp(104, -1, 0));
        holdButton = Ui.button(this, "Flat (Hold)", null);
        holdButton.setTextSize(18);
        holdButton.setOnTouchListener((v, ev) -> {
            if (ev.getActionMasked() == MotionEvent.ACTION_DOWN) {
                v.setPressed(true);
                e.setHold(true);
            } else if (ev.getActionMasked() == MotionEvent.ACTION_UP
                    || ev.getActionMasked() == MotionEvent.ACTION_CANCEL) {
                v.setPressed(false);
                e.setHold(false);
            }
            return true;
        });
        s.addView(holdButton, Ui.lp(124, -1, 0));
        undoButton = Ui.icon(Ui.button(this, "", v -> e.undo()), R.drawable.ic_md_undo, "Undo",
                false);
        s.addView(undoButton, Ui.lp(Ui.TOUCH, -1, 0));
        return s;
    }

    /** Save and reset, the last row of the tone and equaliser controls. */
    private View buildKeepRow() {
        LinearLayout r = Ui.row(this);
        r.addView(Ui.button(this, "Save current…", v -> askSave()), Ui.lp(0, -1, 1));
        r.addView(Ui.button(this, "Reset to flat", v -> {
            boolean tone = page == TONE;
            e.loadPreset(e.presets.get(0));
            if (tone) {
                e.setHardwareView(true);
            }
        }), Ui.lp(0, -1, 1));
        return r;
    }

    // ---- tone page ----

    private void buildTone() {
        tonePlot = new PlotView(this);
        tonePlot.bind(e, null);
        tonePlot.editable = false;
        canvases[TONE] = margin(tonePlot);

        LinearLayout col = Ui.column(this);
        toneBass = Ui.stepper(this, "BASS", 120, true, f -> chipStep(f, -1, 0),
                f -> chipStep(f, 1, 0));
        col.addView(toneBass.row, Ui.share(false, 1));
        toneTreble = Ui.stepper(this, "TREBLE", 120, true, f -> chipStep(f, 0, -1),
                f -> chipStep(f, 0, 1));
        col.addView(toneTreble.row, Ui.share(false, 1));
        LinearLayout sw = Ui.row(this);
        loudButton = Ui.button(this, "", v -> e.setLoudness(!e.loudness));
        sw.addView(loudButton, Ui.lp(0, -1, 1));
        col.addView(sw, Ui.share(false, 1));
        col.addView(buildKeepRow(), Ui.share(false, 1));
        panels[TONE] = col;
    }

    private View margin(View v) {
        FrameLayout f = new FrameLayout(this);
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(-1, -1);
        p.setMargins(4, 4, 4, 4);
        f.addView(v, p);
        return f;
    }

    private void chipStep(boolean first, int bass, int treble) {
        int b = Math.max(-ChipModel.STEPS, Math.min(ChipModel.STEPS, e.bassPos + bass));
        int t = Math.max(-ChipModel.STEPS, Math.min(ChipModel.STEPS, e.treblePos + treble));
        if (b == e.bassPos && t == e.treblePos) {
            return;
        }
        if (first) {
            e.beginEdit();
        }
        e.setChip(b, t);
    }

    // ---- equaliser page ----

    private void buildEqualiser() {
        FrameLayout canvas = new FrameLayout(this);
        plot = new PlotView(this);
        plot.bind(e, this::refresh);
        FrameLayout.LayoutParams pp = new FrameLayout.LayoutParams(-1, -1);
        pp.setMargins(4, 4, 4, 4);
        canvas.addView(plot, pp);
        eqFault = Ui.note(this, "The equaliser needs the DSP effect library, which is not installed "
                + "on this unit. The Tone page works without it.", 20, Ui.WARN, 4);
        eqFault.setGravity(Gravity.CENTER);
        canvas.addView(eqFault, new FrameLayout.LayoutParams(-1, -1));
        canvases[EQ] = canvas;

        LinearLayout col = Ui.column(this);
        LinearLayout sel = Ui.row(this), nav = Ui.row(this), acts = Ui.row(this);
        sel.addView(nav, Ui.share(true, 1));
        sel.addView(acts, Ui.share(true, 1));
        prevButton = Ui.icon(Ui.button(this, "", v -> step(-1)), R.drawable.ic_md_left, "Previous",
                false);
        nav.addView(prevButton, Ui.lp(Ui.TOUCH, -1, 0));
        bandTitle = Ui.value(this);
        bandTitle.setTextSize(20);
        nav.addView(bandTitle, Ui.lp(0, -1, 1));
        nextButton = Ui.icon(Ui.button(this, "", v -> step(1)), R.drawable.ic_md_right, "Next",
                false);
        nav.addView(nextButton, Ui.lp(Ui.TOUCH, -1, 0));
        acts.addView(Ui.icon(Ui.button(this, "", v -> addBand()), R.drawable.ic_md_add, "Add",
                false),
                Ui.lp(0, -1, 1));
        deleteButton = Ui.icon(Ui.button(this, "", v -> deleteBand()), R.drawable.ic_md_delete,
                "Delete", false);
        acts.addView(deleteButton, Ui.lp(0, -1, 1));
        spreadButton = Ui.icon(Ui.button(this, "", v -> e.spreadBands()), R.drawable.ic_md_spread,
                "Spread", true);
        acts.addView(spreadButton, Ui.lp(0, -1, 1));
        col.addView(sel, Ui.share(false, 1));

        LinearLayout ed = Ui.column(this);
        LinearLayout r1 = Ui.row(this);
        bandFreq = Ui.stepper(this, "FREQ", Ui.TOUCH, false,
                f -> edit(f, b -> setFreq(b, b.f / SEMITONE)),
                f -> edit(f, b -> setFreq(b, b.f * SEMITONE)));
        r1.addView(bandFreq.row, Ui.share(true, 1));
        bandGain = Ui.stepper(this, "GAIN", Ui.TOUCH, false,
                f -> edit(f, b -> setGain(b, b.gain - 0.5)),
                f -> edit(f, b -> setGain(b, b.gain + 0.5)));
        r1.addView(bandGain.row, Ui.share(true, 1));
        ed.addView(r1, Ui.share(false, 1));
        LinearLayout r2 = Ui.row(this);
        bandQ = Ui.stepper(this, "WIDTH Q", Ui.TOUCH, false,
                f -> edit(f, b -> setQ(b, b.q / 1.122)),
                f -> edit(f, b -> setQ(b, b.q * 1.122)));
        r2.addView(bandQ.row, Ui.share(true, 1));
        bandType = Ui.button(this, "", v -> edit(true, b -> {
            b.type = (b.type + 1) % 3;
            b.chip = Band.NONE;
        }));
        LinearLayout typeCell = Ui.row(this);
        typeCell.addView(bandType, Ui.lp(0, -1, 1));
        r2.addView(typeCell, Ui.share(true, 1));
        ed.addView(r2, Ui.share(false, 1));
        editor = ed;
        col.addView(ed, Ui.share(false, 2));
        emptyHint = Ui.note(this, "The curve is flat and has no bands. Add puts in a band; drag "
                + "it in the plot or use its buttons here.", 18, Ui.DIM, 4);
        emptyHint.setGravity(Gravity.CENTER);
        col.addView(emptyHint, Ui.share(false, 2));
        col.addView(buildKeepRow(), Ui.share(false, 1));
        eqPanelRows = col;
        panels[EQ] = col;
    }

    private interface BandEdit {
        void apply(Band b);
    }

    private void edit(boolean first, BandEdit ed) {
        Band b = plot.selected();
        if (b == null) {
            return;
        }
        if (first) {
            e.beginEdit();
        }
        ed.apply(b);
        b.auto = false;
        e.bandsChanged(false);
    }

    private static void setFreq(Band b, double f) {
        b.f = Math.rint(Math.max(20, Math.min(20000, f)) * 10) / 10;
        b.chip = Band.NONE;
    }

    private static void setGain(Band b, double g) {
        double lim = b.chip != Band.NONE ? 14 : 15;
        b.gain = Math.max(-lim, Math.min(lim, Math.rint(g * 2) / 2));
    }

    private static void setQ(Band b, double q) {
        b.q = Math.rint(Math.max(0.3, Math.min(10, q)) * 100) / 100;
        b.chip = Band.NONE;
    }

    private void step(int d) {
        int n = e.bands.size();
        if (n > 0) {
            plot.select(e.bands.get((plot.selectedIndex() + d + n) % n));
        }
    }

    private void addBand() {
        Band b = e.addBand();
        if (b == null) {
            toast("The equaliser holds " + Engine.MAX_BANDS + " bands at most.");
        } else {
            plot.select(b);
        }
    }

    private void deleteBand() {
        Band b = plot.selected();
        if (b == null) {
            return;
        }
        e.beginEdit();
        e.bands.remove(b);
        e.bandsChanged(false);
    }

    // ---- effects page ----

    private void buildEffects() {
        fxPlot = new PlotView(this);
        fxPlot.bind(e, null);
        fxPlot.editable = false;
        canvases[FX] = margin(fxPlot);

        LinearLayout col = Ui.column(this);
        Button[] b = new Button[2];
        airSlider = slider(col, "Air", Engine.AIR_MIN, Engine.AIR_MAX, new int[] {0}, 0, b);
        bodySlider = slider(col, "Body", Engine.BODY_MIN, Engine.BODY_MAX, new int[] {0}, 1, b);
        stereoSlider = slider(col, "Stereo", 0, Engine.WIDTH_MAX, new int[] {100, 140}, 2, b);
        stereoMinus = b[0];
        stereoPlus = b[1];
        LinearLayout last = Ui.row(this);
        fxReset = Ui.button(this, "Reset effects", v -> e.setEffects(0, 0, 100, false));
        last.addView(fxReset, Ui.lp(190, -1, 0));
        fxNote = Ui.note(this, "", 18, Ui.DIM, 3);
        last.addView(fxNote, Ui.lp(0, -1, 1));
        col.addView(last, Ui.share(false, 1));
        panels[FX] = col;
    }

    private void setEffect(int which, int value, boolean dragging) {
        e.setEffects(which == 0 ? value : e.air, which == 1 ? value : e.body,
                which == 2 ? value : e.width, dragging);
    }

    private int effect(int which) {
        return which == 0 ? e.air : which == 1 ? e.body : e.width;
    }

    private FxSlider slider(LinearLayout col, String name, int min, int max, int[] detents,
            int which, Button[] buttons) {
        LinearLayout r = Ui.row(this);
        FxSlider s = new FxSlider(this, name, min, max, Engine.FX_STEP, detents,
                (v, d) -> setEffect(which, v, d));
        buttons[0] = Ui.stepButton(this, "−",
                f -> setEffect(which, effect(which) - Engine.FX_STEP, false));
        buttons[1] = Ui.stepButton(this, "+",
                f -> setEffect(which, effect(which) + Engine.FX_STEP, false));
        r.addView(buttons[0], Ui.lp(Ui.TOUCH, -1, 0));
        r.addView(s, Ui.lp(0, -1, 1));
        r.addView(buttons[1], Ui.lp(Ui.TOUCH, -1, 0));
        col.addView(r, Ui.share(false, 1));
        return s;
    }

    // ---- sound field page ----

    private void buildField() {
        pad = new PadView(this);
        pad.bind(e);
        canvases[FIELD] = margin(pad);

        LinearLayout r = Ui.row(this);
        LinearLayout steps = Ui.column(this);
        String[][] names = {{null, "Front", null}, {"Left", "Centre", "Right"},
                {null, "Rear", null}};
        int[][] icons = {{0, R.drawable.ic_md_up, 0}, {R.drawable.ic_md_left,
                R.drawable.ic_md_centre, R.drawable.ic_md_right}, {0, R.drawable.ic_md_down, 0}};
        for (int y = 0; y < 3; y++) {
            LinearLayout row = Ui.row(this);
            for (int x = 0; x < 3; x++) {
                final int dx = x - 1, dy = y - 1;
                View v = names[y][x] == null ? new View(this)
                        : Ui.button(this, names[y][x], b -> {
                            if (dx == 0 && dy == 0) {
                                e.setField(e.fieldMax / 2, e.fieldMax / 2);
                            } else {
                                e.setField(e.balance + dx, e.fade + dy);
                            }
                        });
                if (icons[y][x] != 0) {
                    Ui.icon((Button) v, icons[y][x], names[y][x], false);
                }
                row.addView(v, Ui.lp(0, -1, 1));
            }
            steps.addView(row, Ui.share(false, 1));
        }
        bassSwitchButton = Ui.button(this, "", v -> e.setBassSwitch(!e.bassSwitch));
        LinearLayout subCell = Ui.row(this);
        subCell.addView(bassSwitchButton, Ui.lp(0, -1, 1));
        steps.addView(subCell, Ui.share(false, 1));
        r.addView(steps, Ui.share(true, 3));

        LinearLayout seats = Ui.column(this);
        seats.addView(Ui.button(this, "Driver", v -> seat(rightHandDrive() ? 6 : -6, -4)),
                Ui.lp(-1, 0, 1));
        seats.addView(Ui.button(this, "Front seats", v -> seat(0, -6)), Ui.lp(-1, 0, 1));
        seats.addView(Ui.button(this, "All seats", v -> seat(0, 0)), Ui.lp(-1, 0, 1));
        seats.addView(Ui.button(this, "Rear seats", v -> seat(0, 6)), Ui.lp(-1, 0, 1));
        r.addView(seats, Ui.share(true, 2));
        panels[FIELD] = r;
    }

    private void seat(int db, int df) {
        int c = e.fieldMax / 2;
        e.setField(c + db, c + df);
    }

    // ---- presets page ----

    private boolean liveCurrent() {
        return e.presetName == null || e.modified;
    }

    /** The Current tile holds the unsaved settings: those in use, or those a preset load put aside. */
    private boolean showCurrent() {
        return liveCurrent() || e.kept != null;
    }

    private void buildPresets() {
        GridView grid = new GridView(this);
        grid.setNumColumns(2);
        grid.setSelector(new android.graphics.drawable.ColorDrawable(0));
        presetAdapter = new BaseAdapter() {
            @Override
            public int getCount() {
                return e.presets.size() + (showCurrent() ? 1 : 0);
            }

            @Override
            public Object getItem(int i) {
                int n = i - (showCurrent() ? 1 : 0);
                return n < 0 ? null : e.presets.get(n);
            }

            @Override
            public long getItemId(int i) {
                return i;
            }

            @Override
            public View getView(int i, View old, ViewGroup parent) {
                PresetTile t = old != null ? (PresetTile) old : new PresetTile(MainActivity.this);
                Preset p = (Preset) getItem(i);
                if (p == null && liveCurrent()) {
                    t.set("Current", e.presetName == null ? "Not saved · tap to save"
                            : "Changed from " + e.presetName, e.split.target, true, false);
                    return t;
                }
                if (p == null) {
                    Preset k = e.kept;
                    t.set("Current", "Not saved · tap to go back to it", e.split.curve(
                            k.hardware ? e.chipBands(k.bass, k.treble) : k.bands), false, false);
                    return t;
                }
                boolean used = !liveCurrent() && p.name.equals(e.presetName);
                String kind = p.builtin ? "Built in" + (p.source == null ? "" : " · " + p.source)
                        : p.hardware ? "Yours · tone controls" : "Yours";
                t.set(p.name, used ? "In use · " + (p.builtin ? "built in" : "yours") : kind,
                        e.split.curve(p.hardware ? e.chipBands(p.bass, p.treble) : p.bands),
                        used, p.builtin);
                return t;
            }
        };
        grid.setAdapter(presetAdapter);
        grid.setOnItemClickListener((parent, v, pos, id) -> {
            Preset p = (Preset) presetAdapter.getItem(pos);
            if (p != null) {
                e.loadPreset(p);
            } else if (liveCurrent()) {
                askSave();
            } else {
                e.restoreKept();
            }
        });
        grid.setOnItemLongClickListener((parent, v, pos, id) -> {
            Preset p = (Preset) presetAdapter.getItem(pos);
            if (p == null) {
                if (liveCurrent()) {
                    askSave();
                }
            } else if (p.builtin) {
                toast("Built-in presets stay as they are. Load one, change it and save it "
                        + "under your own name.");
            } else {
                Ui.show(new AlertDialog.Builder(this).setMessage("Your preset \"" + p.name + "\"")
                        .setPositiveButton("Rename", (d, w) -> askPresetName(null, p))
                        .setNeutralButton("Delete", (d, w) -> confirm("Delete the preset \""
                                + p.name + "\"? The sound stays as it is.", "Delete",
                                () -> e.deletePreset(p)))
                        .setNegativeButton("Cancel", null));
            }
            return true;
        });
        canvases[PRESETS] = margin(grid);

        LinearLayout col = Ui.column(this);
        LinearLayout r1 = Ui.row(this);
        r1.addView(Ui.button(this, "Save current…", v -> askSave()), Ui.lp(0, -1, 1));
        col.addView(r1, Ui.share(false, 1));
        TextView hint = Ui.note(this, "Tap a preset to load it; settings you have not saved stay under Current. Hold one of "
                + "your own presets to rename or delete it. The darker tiles are built in and "
                + "stay as they are.", 18, Ui.DIM, 5);
        col.addView(hint, Ui.lp(-1, 0, 3));
        panels[PRESETS] = col;
    }

    /** The user preset in use, or null. */
    private Preset presetInUse() {
        Preset p = e.presetName == null ? null : e.findPreset(e.presetName);
        return p == null || p.builtin ? null : p;
    }

    private void confirm(String msg, String yes, Runnable action) {
        Ui.show(new AlertDialog.Builder(this).setMessage(msg)
                .setPositiveButton(yes, (d, w) -> action.run())
                .setNegativeButton("Cancel", null));
    }

    /** Saving over the user preset in use needs no second question; its name is filled in. */
    private void askSave() {
        Preset used = presetInUse();
        askPresetName(used == null ? null : used.name, null);
    }

    /** Name dialog for saving the current settings, or for renaming a preset. */
    private void askPresetName(String name, Preset rename) {
        EditText t = new EditText(this);
        t.setSingleLine(true);
        t.setText(rename != null ? rename.name : name != null ? name
                : "Preset " + new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(new Date()));
        t.setSelection(t.getText().length());
        t.setTextSize(22);
        FrameLayout box = new FrameLayout(this);
        box.setPadding(20, 0, 20, 0);
        box.addView(t);
        Ui.show(new AlertDialog.Builder(this).setTitle(rename != null ? "Rename preset" : "Save preset")
                .setView(box)
                .setPositiveButton("Save", (d, w) -> {
                    String typed = t.getText().toString().trim();
                    if (typed.isEmpty()) {
                        return;
                    }
                    Preset old = e.findPreset(typed);
                    if (rename != null) {
                        if (old != null) {
                            toast("A preset with that name exists.");
                        } else {
                            e.renamePreset(rename, typed);
                        }
                    } else if (old != null && old.builtin) {
                        toast("\"" + typed + "\" is a built-in preset; choose another name.");
                    } else if (old != null && !typed.equals(e.presetName)) {
                        confirm("Overwrite \"" + typed + "\"?", "Overwrite",
                                () -> e.savePreset(typed));
                    } else {
                        e.savePreset(typed);
                    }
                })
                .setNegativeButton("Cancel", null));
    }

    // ---- refresh ----

    private void refresh() {
        if (page == EQ && e.hardwareView && e.softwareAvailable()) {
            page = TONE;
            showPageViews();
        }
        boolean linked = e.link.connected();
        boolean sw = e.softwareActive();
        presetLabel.setText(!linked ? "Sound service not reachable"
                : e.presetName == null ? "Unsaved settings"
                        : e.presetName + (e.modified ? " *" : ""));
        presetLabel.setTextColor(linked ? Ui.TEXT : Ui.WARN);
        boolean fault = sw && !e.effect.ready();
        statusLabel.setText(e.holding() ? "playing flat" : fault ? "software part not running"
                : !sw ? (e.softwareOff() ? "chip only, software off"
                        : e.canRestore() ? "chip only, curve kept" : "chip only")
                        + (e.polarity() != 0 ? " + phase" : "")
                        : "chip + SW" + (e.calibrationLive() ? " + cal" : "")
                                + (e.polarity() != 0 ? " + phase" : "")
                                + (e.split.preGainDb < 0 ? ", " + Ui.db(e.split.preGainDb)
                                        : ", cuts only"));
        statusLabel.setTextColor(fault ? Ui.WARN : Ui.DIM);
        swButton.setText(sw ? "DSP+SW" : e.canRestore() ? "DSP ↺" : "DSP");
        swButton.setSelected(sw);
        boolean measuring = calibration.busy();
        Ui.enable(swButton, !measuring && (sw || e.canRestore()));
        Ui.enable(holdButton, linked && !measuring);
        if (e.canRedo() != redoShown) {
            redoShown = e.canRedo();
            Ui.icon(undoButton, redoShown ? R.drawable.ic_md_redo : R.drawable.ic_md_undo,
                    redoShown ? "Redo" : "Undo", false);
        }
        Ui.enable(undoButton, e.canUndo() && !measuring);

        toneBass.value.setText(Ui.db(e.bassPos * ChipModel.STEP_DB));
        toneBass.bar.set(e.bassPos);
        toneTreble.value.setText(Ui.db(e.treblePos * ChipModel.STEP_DB));
        toneTreble.bar.set(e.treblePos);
        Ui.enable(toneBass.minus, e.bassPos > -ChipModel.STEPS);
        Ui.enable(toneBass.plus, e.bassPos < ChipModel.STEPS);
        Ui.enable(toneTreble.minus, e.treblePos > -ChipModel.STEPS);
        Ui.enable(toneTreble.plus, e.treblePos < ChipModel.STEPS);
        loudButton.setText(e.loudness ? "Loudness: on" : "Loudness: off");
        loudButton.setSelected(e.loudness);
        bassSwitchButton.setText(e.bassSwitch ? "Subwoofer output: on" : "Subwoofer output: off");
        bassSwitchButton.setSelected(e.bassSwitch);
        tonePlot.invalidate();

        boolean eq = e.softwareAvailable();
        plot.setVisibility(eq ? View.VISIBLE : View.INVISIBLE);
        eqFault.setVisibility(eq ? View.GONE : View.VISIBLE);
        if (page == EQ) {
            eqPanelRows.setVisibility(eq ? View.VISIBLE : View.INVISIBLE);
        }
        Band b = plot.selected();
        int n = e.bands.size();
        boolean chip = b != null && e.model.matches(b);
        bandTitle.setText(b == null ? "No bands" : "Band " + (plot.selectedIndex() + 1) + "/" + n);
        Ui.enable(prevButton, n > 1);
        Ui.enable(nextButton, n > 1);
        Ui.enable(deleteButton, b != null);
        Ui.enable(spreadButton, e.movableBands() > 0);
        editor.setVisibility(b == null ? View.GONE : View.VISIBLE);
        emptyHint.setVisibility(b == null ? View.VISIBLE : View.GONE);
        if (b != null) {
            bandType.setText(chip ? (b.chip == Band.CHIP_BASS ? "Chip bass" : "Chip treble")
                    : "Type: " + Band.TYPE_NAMES[b.type]);
            bandFreq.value.setText(Ui.hz(b.f));
            bandGain.value.setText(Ui.db(b.gain));
            bandQ.value.setText(String.format(Locale.US, "%.2f", b.q));
        }
        plot.invalidate();

        boolean stereo = e.stereoAvailable();
        airSlider.set(e.air, "treble sparkle");
        bodySlider.set(e.body, "warmth");
        stereoSlider.set(e.width, stereo ? "image width"
                : "needs a newer effect library");
        stereoSlider.setEnabled(stereo);
        Ui.enable(stereoMinus, stereo);
        Ui.enable(stereoPlus, stereo);
        Ui.enable(fxReset, !e.effectsNeutral());
        fxNote.setText(!eq ? "The effects need the DSP effect library, which is not installed."
                : e.effectsOff() ? "Off with the software part. The DSP button or a slider "
                        + "switches the effects back on."
                        : "");
        fxNote.setTextColor(eq && !e.effectsOff() ? Ui.DIM : Ui.WARN);
        fxPlot.invalidate();

        pad.invalidate();
        presetAdapter.notifyDataSetChanged();
        calibration.refresh();
    }
}
