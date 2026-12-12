package org.od9.dsp;

import android.Manifest;
import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.media.AudioDeviceInfo;
import android.media.AudioManager;
import android.os.Environment;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.FileReader;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CountDownLatch;

/** Measurement from one microphone position: the cabin correction, and the chip control shapes. */
final class CalibrationPage {
    private static final int ASK_RECORD = 1, ASK_FILES = 2;
    private static final String[] STAGES = {"Setup", "Noise", "Sweep", "Fit", "Check"};

    final View canvas, panel;
    private final MainActivity a;
    private final Engine e;
    private final AudioManager am;
    private final SharedPreferences prefs;
    private final PlotView plot;
    private final TextView[] stages = new TextView[STAGES.length];
    private final Button micButton, cabinButton, useButton, deleteButton;
    private final List<MicList.Entry> mics;
    private MicCal mic;
    private String micName = "none";
    private Thread worker;
    private final AudioManager.OnAudioFocusChangeListener runFocus = change -> { };
    private int stage;
    private double[] measured, fitted, after;
    private boolean[] measuredOk;
    private double[] lastTake;
    private Runnable afterGrant;
    private static final int READY = 0, RUN = 1, END = 2;
    private AlertDialog dialog;
    private LinearLayout wizBox;
    private static final String MIC = "mic", SPIN = "spin", DONE = "done", FAIL = "fail";
    private TextView wizTitle, wizBig, wizText;
    private android.widget.FrameLayout wizMid;
    private android.widget.ProgressBar wizSpin;
    private android.widget.ImageView wizMic;
    private RingView wizRing;
    private Button wizCancel, wizGo;
    private boolean wizEnded;
    private String result;
    private final Runnable wizClose = this::closeWizard;

    CalibrationPage(MainActivity activity) {
        a = activity;
        e = activity.e;
        am = (AudioManager) a.getSystemService(Context.AUDIO_SERVICE);
        prefs = a.getSharedPreferences("calibration", 0);
        mics = MicList.load(a);
        LinearLayout left = Ui.column(a);
        LinearLayout strip = Ui.row(a);
        for (int i = 0; i < STAGES.length; i++) {
            stages[i] = Ui.label(a, STAGES[i], 18, Ui.DIM);
            stages[i].setGravity(android.view.Gravity.CENTER);
            strip.addView(stages[i], Ui.lp(0, -1, 1));
        }
        left.addView(strip, Ui.lp(-1, 40, 0));
        plot = new PlotView(a);
        plot.bind(e, null);
        plot.editable = false;
        left.addView(plot, Ui.lp(-1, 0, 1));
        canvas = left;

        LinearLayout col = Ui.column(a);
        micButton = Ui.button(a, "", v -> pickMic());
        cabinButton = Ui.button(a, "Measure cabin", v -> openWizard());
        useButton = Ui.button(a, "", v -> {
            if (e.calOn && !e.calibrationLive() && e.softwareOff()) {
                e.toggleSoftware();
            } else {
                e.setCalibrationOn(!e.calOn);
            }
        });
        deleteButton = Ui.button(a, "Delete", v -> Ui.show(new AlertDialog.Builder(a)
                .setMessage("Delete the stored cabin correction? The undo button brings it back.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Delete", (d, w) -> {
                    measured = null;
                    measuredOk = null;
                    fitted = null;
                    after = null;
                    e.clearCalibration();
                })));
        Button[][] rows = {{micButton}, {cabinButton}, {useButton, deleteButton}};
        for (Button[] row : rows) {
            LinearLayout r = Ui.row(a);
            for (Button b : row) {
                r.addView(b, Ui.lp(0, -1, b == deleteButton ? 1 : 3));
            }
            col.addView(r, Ui.share(false, 1));
        }
        panel = col;
        restoreMic();
        restoreCabin();
    }

    boolean busy() {
        return worker != null;
    }

    void refresh() {
        boolean busy = busy();
        micButton.setText("Mic: " + micName);
        boolean live = e.calibrationLive();
        useButton.setText(!e.hasCalibration() ? "Correction: none stored"
                : live ? "Correction: on" : e.calOn ? "Correction: off with the DSP button"
                        : "Correction: off");
        useButton.setSelected(live);
        Ui.enable(useButton, !busy && e.hasCalibration());
        Ui.enable(deleteButton, !busy && e.hasCalibration());
        for (Button b : new Button[] {micButton, cabinButton}) {
            Ui.enable(b, !busy);
        }
        for (int i = 0; i < STAGES.length; i++) {
            boolean now = i == stage, done = i < stage;
            stages[i].setBackground(Ui.box(now ? Ui.KEY_DOWN : done ? Ui.ACTIVE : Ui.PANEL));
            stages[i].setTextColor(now || done ? Ui.TEXT : Ui.DIM);
        }
        List<double[]> curves = new ArrayList<>();
        List<String> names = new ArrayList<>();
        List<Integer> colors = new ArrayList<>();
        plot.shownOk = measured != null ? new boolean[][] {measuredOk} : null;
        if (measured != null) {
            curves.add(measured);
            names.add("measured");
            colors.add(PlotView.MEASURED);
        }
        double[] corr = fitted != null ? fitted : e.hasCalibration() ? e.split.curve(e.cal) : null;
        if (corr != null && !busy || fitted != null) {
            curves.add(corr);
            names.add("correction");
            colors.add(Ui.SOFT);
        }
        if (after != null) {
            curves.add(after);
            names.add("measured with correction");
            colors.add(Ui.TARGET);
        }
        plot.shown = curves.toArray(new double[0][]);
        plot.shownNames = names.toArray(new String[0]);
        plot.shownColors = new int[colors.size()];
        for (int i = 0; i < colors.size(); i++) {
            plot.shownColors[i] = colors.get(i);
        }
        plot.invalidate();
    }

    void cancel() {
        Thread w = worker;
        if (w != null) {
            w.interrupt();
        }
    }

    void onPermission(int request, boolean granted) {
        Runnable r = afterGrant;
        afterGrant = null;
        if (r == null || (request != ASK_RECORD && request != ASK_FILES)) {
            return;
        }
        if (granted) {
            r.run();
        } else {
            a.toast(request == ASK_RECORD ? "Recording is not allowed for DSP."
                    : "Reading files is not allowed for DSP.");
        }
    }

    private boolean allowed(String permission, int request, Runnable again) {
        if (a.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED) {
            return true;
        }
        afterGrant = again;
        a.requestPermissions(new String[] {permission}, request);
        return false;
    }

    // ---- guided run ----

    private void openWizard() {
        if (worker != null || dialog != null
                || !allowed(Manifest.permission.RECORD_AUDIO, ASK_RECORD, this::openWizard)) {
            return;
        }
        wizBox = Ui.column(a);
        wizBox.setPadding(24, 16, 24, 8);
        wizBox.setMinimumHeight(432);
        wizTitle = Ui.label(a, "", 32, Ui.TEXT);
        wizBig = Ui.label(a, "", 88, Ui.SOFT);
        wizText = Ui.note(a, "", 24, Ui.TEXT, 6);
        wizText.setPadding(8, 0, 8, 16);
        for (TextView t : new TextView[] {wizTitle, wizBig, wizText}) {
            t.setGravity(android.view.Gravity.CENTER);
        }
        wizCancel = Ui.button(a, "Cancel", v -> {
            if (worker != null) {
                cancel();
            } else {
                closeWizard();
            }
        });
        wizGo = Ui.button(a, "Start", v -> start(this::runCabin));
        LinearLayout row = Ui.row(a);
        row.addView(wizCancel, Ui.lp(0, -1, 1));
        row.addView(wizGo, Ui.lp(0, -1, 1));
        wizBox.addView(wizTitle, Ui.lp(-1, 56, 0));
        wizMid = new android.widget.FrameLayout(a);
        wizSpin = new android.widget.ProgressBar(a, null, android.R.attr.progressBarStyleLarge);
        wizSpin.setIndeterminateTintList(android.content.res.ColorStateList.valueOf(Ui.SOFT));
        wizMic = new android.widget.ImageView(a);
        wizMic.setImageResource(R.drawable.ic_md_mic);
        wizRing = new RingView(a);
        int centre = android.view.Gravity.CENTER;
        wizMid.addView(wizBig, new android.widget.FrameLayout.LayoutParams(-1, -1));
        wizMid.addView(wizSpin, new android.widget.FrameLayout.LayoutParams(128, 128, centre));
        wizMid.addView(wizRing, new android.widget.FrameLayout.LayoutParams(128, 128, centre));
        wizMid.addView(wizMic, new android.widget.FrameLayout.LayoutParams(52, 52, centre));
        wizBox.addView(wizMid, Ui.lp(-1, 0, 1));
        wizBox.addView(wizText, Ui.lp(-1, 0, 1));
        wizBox.addView(row, Ui.lp(-1, Ui.TOUCH + 12, 0));
        wizBox.setOnClickListener(v -> {
            if (wizEnded) {
                closeWizard();
            }
        });
        dialog = new AlertDialog.Builder(a).setView(wizBox).create();
        dialog.setCanceledOnTouchOutside(false);
        final LinearLayout box = wizBox;
        dialog.setOnDismissListener(d -> {
            box.removeCallbacks(wizClose);
            dialog = null;
            cancel();
        });
        dialog.show();
        dialog.getWindow().setBackgroundDrawable(Ui.box(Ui.PANEL));
        dialog.getWindow().setLayout(860, 432);
        String input = null;
        for (AudioDeviceInfo d : am.getDevices(AudioManager.GET_DEVICES_INPUTS)) {
            if (usb(d)) {
                input = String.valueOf(d.getProductName());
            }
        }
        android.text.SpannableStringBuilder t = new android.text.SpannableStringBuilder(
                "Put the microphone at the listening seat, set a comfortable volume and close "
                + "the doors and windows.\n\nYou are measuring with ");
        bold(t, mic == null ? "no microphone correction" : micName);
        t.append(input == null ? " through the unit's " : " through ");
        bold(t, input == null ? "built-in microphone" : input);
        t.append(input == null ? ", as no USB input is connected." : ".");
        wizard("Measure Cabin", "", t, READY);
    }

    private static void bold(android.text.SpannableStringBuilder t, String s) {
        int at = t.length();
        t.append(s);
        t.setSpan(new android.text.style.StyleSpan(android.graphics.Typeface.BOLD), at,
                t.length(), 0);
    }

    private void closeWizard() {
        if (dialog != null) {
            dialog.dismiss();
        }
    }

    private void wizard(String title, String big, CharSequence text, int mode) {
        if (dialog == null) {
            return;
        }
        wizEnded = mode == END;
        wizTitle.setText(title);
        boolean mic = big.equals(MIC), spin = mic || big.equals(SPIN), fail = big.equals(FAIL);
        boolean done = fail || big.equals(DONE);
        wizBig.setText(spin || done ? "" : big);
        wizMid.setVisibility(big.isEmpty() ? View.GONE : View.VISIBLE);
        // the text takes the middle when nothing else is there, and sits above the buttons otherwise
        wizText.setLayoutParams(big.isEmpty() ? Ui.lp(-1, 0, 1) : Ui.lp(-1, -2, 0));
        wizSpin.setVisibility(spin ? View.VISIBLE : View.GONE);
        wizMic.setVisibility(spin || fail ? View.VISIBLE : View.GONE);
        wizMic.setImageResource(mic ? R.drawable.ic_md_mic : fail ? R.drawable.mdi_engine
                : R.drawable.mdi_sine_wave);
        if (fail) {
            wizMic.setColorFilter(Ui.WARN);
        } else {
            wizMic.clearColorFilter();
        }
        wizRing.setVisibility(done ? View.VISIBLE : View.GONE);
        if (done) {
            wizRing.play(!fail);
        }
        wizText.setText(text);
        wizGo.setVisibility(mode == READY ? View.VISIBLE : View.GONE);
        wizCancel.setText(mode == END ? "Close" : "Cancel");
    }

    /** Counts down from three in the dialog, then shows what is running. */
    private void step(String title, String ahead, String running) throws InterruptedException {
        for (int n = 3; n > 0; n--) {
            String big = String.valueOf(n);
            a.runOnUiThread(() -> wizard(title, big, ahead, RUN));
            Thread.sleep(1000);
        }
        a.runOnUiThread(() -> wizard(title, MIC, running, RUN));
    }

    private void say(String s) {
        a.runOnUiThread(() -> {
            if (dialog != null) {
                wizText.setText(s);
            }
        });
    }

    private void stage(int n) {
        a.runOnUiThread(() -> {
            stage = n;
            refresh();
        });
    }

    private void onUi(Runnable r) throws InterruptedException {
        CountDownLatch l = new CountDownLatch(1);
        a.runOnUiThread(() -> {
            try {
                r.run();
            } finally {
                l.countDown();
            }
        });
        l.await();
    }

    private interface Job {
        void run(AudioDeviceInfo in, AudioDeviceInfo out) throws IOException, InterruptedException;
    }

    private void start(Job job) {
        if (worker != null) {
            return;
        }
        AudioDeviceInfo in = null, out = null;
        for (AudioDeviceInfo d : am.getDevices(AudioManager.GET_DEVICES_INPUTS)) {
            if (usb(d)) {
                in = d;
            }
        }
        for (AudioDeviceInfo d : am.getDevices(AudioManager.GET_DEVICES_OUTPUTS)) {
            if (!usb(d) && (out == null || d.getType() == AudioDeviceInfo.TYPE_WIRED_HEADPHONES
                    || d.getType() == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER)) {
                out = d;
            }
        }
        if (!e.beginOverride()) {
            wizard("Calibration Stopped", FAIL, "The sound service is not reachable.", END);
            return;
        }
        measured = null;
        measuredOk = null;
        fitted = null;
        after = null;
        final AudioDeviceInfo fin = in, fout = out;
        am.requestAudioFocus(runFocus, AudioManager.STREAM_MUSIC,
                AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_EXCLUSIVE);
        result = null;
        worker = new Thread(() -> {
            String end;
            try {
                job.run(fin, fout);
                end = null;
            } catch (InterruptedException | IOException ex) {
                end = ex instanceof InterruptedException || "cancelled".equals(ex.getMessage())
                        ? "" : ex.getMessage();
            } catch (RuntimeException ex) {
                end = ex.toString();
            }
            final String msg = end;
            a.runOnUiThread(() -> {
                stage = msg != null ? 0 : STAGES.length;
                e.endOverride();
                am.abandonAudioFocus(runFocus);
                worker = null;
                if (msg == null) {
                    wizard(result == null ? "Calibrated" : "No Correction Needed", DONE,
                            result == null ? e.cal.size() + " bands are stored as the cabin "
                                    + "correction and switched on." + (e.split.userEq ? ""
                                    : " The target is flat; Presets has curves such as Harman "
                                    + "to lay over it.") : result, END);
                    if (dialog != null) {
                        wizBox.postDelayed(wizClose, 10000);
                    }
                } else if (msg.isEmpty()) {
                    closeWizard();
                    a.toast("Cancelled; the earlier settings are back.");
                } else if (dialog != null) {
                    wizard("Calibration Stopped", FAIL, Character.toUpperCase(msg.charAt(0))
                            + msg.substring(1) + ". The earlier settings are back.", END);
                } else {
                    a.toast("Stopped: " + msg);
                }
                a.refreshAll();
            });
        });
        a.refreshAll();
        worker.start();
    }

    private static boolean usb(AudioDeviceInfo d) {
        int t = d.getType();
        return t == AudioDeviceInfo.TYPE_USB_DEVICE || t == AudioDeviceInfo.TYPE_USB_HEADSET
                || t == AudioDeviceInfo.TYPE_USB_ACCESSORY;
    }

    /** One sweep, repeated when the volume moved; fails on clipping. */
    private double[] sweep(AudioDeviceInfo in, AudioDeviceInfo out) throws IOException {
        for (int tries = 0; tries < 3; tries++) {
            int v0 = e.link.get(AudioLink.ID_VOLUME);
            Sweep.Take t = Sweep.record(am, in, out, true);
            if (e.link.get(AudioLink.ID_VOLUME) != v0) {
                say("The volume changed: the sweep plays again.");
                continue;
            }
            if (t.peak > 0.98) {
                throw new IOException("the recording clips; lower the volume or the input gain");
            }
            lastTake = t.samples;
            return Measure.response(t.samples);
        }
        throw new IOException("the volume kept changing");
    }

    private double[] micCapped() {
        double[] m = new double[Split.N];
        for (int i = 0; mic != null && i < Split.N; i++) {
            m[i] = Math.max(mic.at(Split.FREQ[i]), -Measure.MIC_CAP_DB);
        }
        return m;
    }

    private void runCabin(AudioDeviceInfo in, AudioDeviceInfo out)
            throws IOException, InterruptedException {
        if (!e.softwareAvailable()) {
            throw new IOException("the correction needs the DSP effect library");
        }
        stage(1);
        step("Measuring Noise Floor", "Keep the cabin quiet. Nothing plays in this step.",
                "Listening");
        double[] rawNoise = Sweep.record(am, in, out, false).samples;
        double[] noise = Measure.response(rawNoise);
        stage(2);
        step("Measuring Cabin", "A rising tone plays through the speakers. Stay still and quiet.",
                "Playing the sweep");
        Measure.Cabin c = Measure.cabin(sweep(in, out), noise, mic);
        double[] rawSweep = lastTake;
        if (c == null) {
            throw new IOException("the sweep is too close to the noise; raise the volume");
        }
        measured = c.rel;
        measuredOk = c.ok;
        stage(3);
        a.runOnUiThread(() -> wizard("Fitting Correction", SPIN,
                "Fitting the correction to the measurement.", RUN));
        List<Band> bands = BandFit.fit(e.split, Measure.correction(c, new double[Split.N]),
                Measure.weight(c), Engine.CAL_BANDS);
        if (bands.isEmpty()) {
            result = "The response at this seat is within 0.25 dB of flat where it can be "
                    + "corrected; the stored correction stays as it was.";
            return;
        }
        fitted = e.split.curve(bands);
        boolean[] ok = new boolean[1];
        onUi(() -> ok[0] = e.playCorrection(bands));
        if (!ok[0]) {
            throw new IOException("the DSP effect did not start");
        }
        stage(4);
        step("Measuring Correction", "The same tone plays again, through the correction.",
                "Playing the check sweep");
        double[] check = sweep(in, out), m = micCapped();
        for (int i = 0; i < Split.N; i++) {
            check[i] -= m[i];
        }
        double ref = Measure.mean(check, c.ok, 300, 3000);
        for (int i = 0; i < Split.N; i++) {
            check[i] -= ref;
        }
        after = check;
        storeCabin(c);
        storeRaw("noise", rawNoise);
        storeRaw("sweep", rawSweep);
        storeRaw("check", lastTake);
        lastTake = null;
        String note = micName + ", " + new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm",
                Locale.US).format(new java.util.Date());
        onUi(() -> e.setCalibration(bands, note));
    }

    // ---- stored measurement ----

    private void storeCabin(Measure.Cabin c) {
        try {
            JSONArray rel = new JSONArray(), ok = new JSONArray(), aft = new JSONArray();
            for (int i = 0; i < Split.N; i++) {
                rel.put(Math.rint(c.rel[i] * 100) / 100);
                ok.put(c.ok[i]);
                if (after != null) {
                    aft.put(Math.rint(after[i] * 100) / 100);
                }
            }
            prefs.edit().putString("cabin", new JSONObject().put("rel", rel).put("ok", ok)
                    .put("after", aft).put("fit", BandFit.VERSION).put("mic", micName)
                    .put("volume", e.volume).toString()).apply();
        } catch (JSONException ex) {
            throw new IllegalStateException(ex);
        }
    }

    /** Keeps a recording of the last stored run as a 16-bit mono WAV file in the app's files. */
    private void storeRaw(String name, double[] x) throws IOException {
        File dir = new File(a.getFilesDir(), "calibration");
        if (!dir.isDirectory() && !dir.mkdirs()) {
            throw new IOException("the recordings could not be stored");
        }
        ByteBuffer b = ByteBuffer.allocate(44 + 2 * x.length).order(ByteOrder.LITTLE_ENDIAN);
        b.put("RIFF".getBytes()).putInt(36 + 2 * x.length).put("WAVEfmt ".getBytes()).putInt(16)
                .putShort((short) 1).putShort((short) 1).putInt(Measure.FS).putInt(2 * Measure.FS)
                .putShort((short) 2).putShort((short) 16).put("data".getBytes())
                .putInt(2 * x.length);
        for (double v : x) {
            b.putShort((short) Math.round(v * 32768));
        }
        try (FileOutputStream f = new FileOutputStream(new File(dir, name + ".wav"))) {
            f.write(b.array());
        }
    }

    /** Shows the stored measurement, and fits it again when the fit has changed since. */
    private void restoreCabin() {
        String s = prefs.getString("cabin", null);
        if (s == null || !e.hasCalibration()) {
            return;
        }
        try {
            JSONObject o = new JSONObject(s);
            JSONArray rel = o.getJSONArray("rel"), ok = o.getJSONArray("ok"),
                    aft = o.getJSONArray("after");
            if (rel.length() != Split.N || ok.length() != Split.N) {
                return;
            }
            Measure.Cabin c = new Measure.Cabin();
            for (int i = 0; i < Split.N; i++) {
                c.rel[i] = rel.getDouble(i);
                c.ok[i] = ok.getBoolean(i);
            }
            measured = c.rel;
            measuredOk = c.ok;
            if (o.optInt("fit") != BandFit.VERSION) {
                new Thread(() -> {
                    List<Band> bands = BandFit.fit(e.split, Measure.correction(c,
                            new double[Split.N]), Measure.weight(c), Engine.CAL_BANDS);
                    a.runOnUiThread(() -> {
                        if (!bands.isEmpty() && worker == null) {
                            boolean on = e.calOn;
                            e.setCalibration(bands, e.calNote);
                            e.setCalibrationOn(on);
                            storeCabin(c);
                            a.toast("The correction was fitted again from the stored measurement.");
                            a.refreshAll();
                        }
                    });
                }).start();
            } else if (aft.length() == Split.N) {
                after = new double[Split.N];
                for (int i = 0; i < Split.N; i++) {
                    after[i] = aft.getDouble(i);
                }
            }
        } catch (JSONException ex) {
            // starts without the stored measurement
        }
    }

    // ---- microphone ----

    private void setMic(MicCal cal, String name, String key, String file) {
        mic = cal;
        micName = name;
        prefs.edit().putString("mic", key).putString("file", file).apply();
        refresh();
    }

    private void restoreMic() {
        String key = prefs.getString("mic", null), file = prefs.getString("file", null);
        try {
            if (file != null && a.checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE)
                    == PackageManager.PERMISSION_GRANTED) {
                File f = new File(file);
                mic = MicCal.read(f.getName(), new FileReader(f));
                micName = (key == null ? "" : key + ", ") + f.getName();
                return;
            }
            for (MicList.Entry m : mics) {
                if (m.title().equals(key)) {
                    mic = m.response(a);
                    micName = m.title();
                }
            }
        } catch (IOException ex) {
            // the file is gone: starts without a microphone
        }
    }

    private void pickMic() {
        List<Picker.Item> items = new ArrayList<>();
        items.add(new Picker.Item("Other microphone", "no correction for the microphone", null, null));
        items.add(new Picker.Item("Calibration file…", "REW format: .txt, .cal or .frd", null, "file"));
        for (MicList.Entry m : mics) {
            items.add(new Picker.Item(m.title(), m.detail(), m.maker, m));
        }
        Picker.show(a, "Microphone", items, it -> {
            if (it.tag == null) {
                setMic(null, "other, no correction", null, null);
            } else if (it.tag instanceof String) {
                pickFile(null);
            } else {
                picked((MicList.Entry) it.tag);
            }
        });
    }

    private void picked(MicList.Entry m) {
        if (MicList.UNIT.equals(m.kind)) {
            Ui.show(new AlertDialog.Builder(a)
                    .setMessage("The " + m.title() + " comes with a calibration file for each "
                            + "microphone. Without the file DSP takes it as flat"
                            + (m.lo > 0 ? " over its stated range." : "."))
                    .setPositiveButton("Choose the file", (d, w) -> pickFile(m))
                    .setNegativeButton("Use without", (d, w) -> use(m)));
        } else {
            use(m);
        }
    }

    private void use(MicList.Entry m) {
        try {
            setMic(m.response(a), m.title(), m.title(), null);
        } catch (IOException ex) {
            a.toast("The response of the " + m.title() + " could not be read.");
            return;
        }
        String warn = m.warning();
        if (warn != null) {
            Ui.show(new AlertDialog.Builder(a).setMessage(warn).setPositiveButton("OK", null));
        }
    }

    private void pickFile(MicList.Entry m) {
        if (!allowed(Manifest.permission.READ_EXTERNAL_STORAGE, ASK_FILES, () -> pickFile(m))) {
            return;
        }
        List<File> files = new ArrayList<>();
        File own = Environment.getExternalStorageDirectory();
        scan(own, 2, files);
        File[] roots = new File("/storage").listFiles();
        for (int i = 0; roots != null && i < roots.length; i++) {
            if (!"emulated".equals(roots[i].getName()) && !"self".equals(roots[i].getName())) {
                scan(roots[i], 2, files);
            }
        }
        if (files.isEmpty()) {
            a.toast("No .txt, .cal or .frd file found on the internal storage or a USB stick.");
            return;
        }
        List<Picker.Item> items = new ArrayList<>();
        for (File f : files) {
            File dir = f.getParentFile();
            boolean internal = f.getPath().startsWith(own.getPath());
            String folder = dir.equals(own) || "storage".equals(dir.getParentFile().getName())
                    ? "" : "/" + dir.getName();
            items.add(new Picker.Item(f.getName(), (internal ? "Internal storage" : "USB storage")
                    + folder, internal ? "Internal storage" : "USB storage", f));
        }
        Picker.show(a, "Calibration file", items, it -> {
            File f = (File) it.tag;
            try {
                MicCal cal = MicCal.read(f.getName(), new FileReader(f));
                setMic(cal, (m == null ? "" : m.title() + ", ") + f.getName(),
                        m == null ? null : m.title(), f.getPath());
                a.toast(f.getName() + ": " + cal.describe());
            } catch (IOException ex) {
                a.toast("Not a calibration file: " + ex.getMessage());
            }
        });
    }

    private static void scan(File dir, int depth, List<File> out) {
        File[] l = dir == null ? null : dir.listFiles();
        for (int i = 0; l != null && i < l.length && out.size() < 200; i++) {
            String n = l[i].getName().toLowerCase(Locale.US);
            if (l[i].isDirectory()) {
                if (depth > 0 && !n.startsWith(".") && !n.equals("android")) {
                    scan(l[i], depth - 1, out);
                }
            } else if (n.endsWith(".txt") || n.endsWith(".cal") || n.endsWith(".frd")) {
                out.add(l[i]);
            }
        }
    }
}
