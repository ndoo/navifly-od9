package org.od9.dsp;

import android.Manifest;
import android.content.Context;
import android.content.SharedPreferences;
import android.media.AudioDeviceInfo;
import android.media.AudioManager;
import android.widget.Button;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.io.IOException;

/** The Phase button: the guided check of left against right, its stored result and its switch. */
final class PhaseCheck implements PhaseAnalysis.Rig {
    private static final int ASK_RECORD = 1, HEIGHT = 464;

    final Button button;
    private final MainActivity a;
    private final CalibrationPage page;
    private final Engine e;
    private final AudioManager am;
    private final SharedPreferences prefs;
    private final AudioManager.OnAudioFocusChangeListener focus = change -> { };
    private PhaseAnalysis.Result stored;
    private RunDialog dialog;
    private SpeakerView map;
    private Thread worker;
    private AudioDeviceInfo mic, out;
    private int takes, shownIcon, shownTint;

    PhaseCheck(MainActivity activity, CalibrationPage page) {
        a = activity;
        this.page = page;
        e = activity.e;
        am = (AudioManager) a.getSystemService(Context.AUDIO_SERVICE);
        prefs = a.getSharedPreferences("calibration", 0);
        button = Ui.button(a, "", v -> tap());
        button.setOnLongClickListener(v -> {
            open(false);
            return true;
        });
        load();
    }

    boolean busy() {
        return worker != null;
    }

    void cancel() {
        Thread w = worker;
        if (w != null) {
            w.interrupt();
        }
    }

    private boolean filter() {
        return stored != null && stored.kind == PhaseAnalysis.FILTER && e.phaseInvert != 0;
    }

    private boolean usable() {
        return filter() && !e.phaseBlocked() && e.phaseAvailable();
    }

    void refresh(boolean busy) {
        int res = filter() && !e.phaseOn ? R.drawable.mdi_phase_off : R.drawable.mdi_phase;
        int tint = stored == null ? Ui.DIM : stored.kind == PhaseAnalysis.WIRING
                || (filter() && !usable()) ? Ui.WARN : Ui.TEXT;
        if (res != shownIcon || tint != shownTint) {
            shownIcon = res;
            shownTint = tint;
            Ui.icon(button, res, "Phase", true, tint);
        }
        button.setSelected(e.polarity() != 0);
        Ui.enable(button, !busy);
    }

    private void tap() {
        if (stored == null) {
            open(false);
        } else if (usable()) {
            e.setPhaseOn(!e.phaseOn);
            a.toast("Phase correction " + (e.phaseOn ? "on" : "off")
                    + (e.hasCalibration() ? "; measure the cabin again." : "."));
        } else {
            open(true);
        }
    }

    // ---- stored result ----

    private void load() {
        try {
            JSONObject o = new JSONObject(prefs.getString("phase", ""));
            PhaseAnalysis.Result r = new PhaseAnalysis.Result();
            JSONArray v = o.getJSONArray("verdict");
            for (int i = 0; i < r.verdict.length; i++) {
                r.verdict[i] = v.getInt(i);
            }
            r.kind = o.getInt("kind");
            r.text = o.getString("text");
            stored = r;
        } catch (JSONException ex) {
            stored = null;
        }
    }

    private void store(PhaseAnalysis.Result r) {
        stored = r;
        try {
            JSONArray v = new JSONArray();
            for (int x : r.verdict) {
                v.put(x);
            }
            prefs.edit().putString("phase", new JSONObject().put("verdict", v)
                    .put("kind", r.kind).put("text", r.text).toString()).apply();
        } catch (JSONException ex) {
            throw new IllegalStateException(ex);
        }
    }

    private String title(PhaseAnalysis.Result r) {
        return r.kind == PhaseAnalysis.OK ? "Speakers in Phase"
                : r.kind == PhaseAnalysis.FILTER
                        ? (usable() && e.phaseOn ? "Phase Corrected" : "Left and Right Out of Phase")
                        : r.kind == PhaseAnalysis.WIRING ? "Rewire Speakers" : "Phase Check Stopped";
    }

    /** The one thing to do next, when the correction state overrides the stored advice. */
    private String advice(PhaseAnalysis.Result r, boolean cabin) {
        return !filter() ? r.text
                : !e.phaseAvailable() ? "Update the system to correct this."
                : e.phaseBlocked() ? "Turn Subwoofer output off to use the correction."
                : !e.phaseOn ? "Tap Phase to turn the correction on."
                : cabin ? "Measure the cabin again to suit the correction." : r.text;
    }

    private void result(PhaseAnalysis.Result r, String text) {
        map.set(r.verdict);
        dialog.show(title(r), r.kind == PhaseAnalysis.OK ? RunDialog.DONE
                : r.kind == PhaseAnalysis.FILTER ? (usable() ? RunDialog.ALERT : RunDialog.UNSUPPORTED)
                : r.kind == PhaseAnalysis.WIRING ? RunDialog.REWIRE : RunDialog.UNHEARD,
                text, RunDialog.END);
        if (r.kind != PhaseAnalysis.OK && r.kind != PhaseAnalysis.FILTER) {
            dialog.offer("Check again");
        }
    }

    // ---- guided run ----

    /** Opens the dialog on the stored result, or ready for a run. */
    private void open(boolean result) {
        if (page.busy() || dialog != null || !page.allowed(Manifest.permission.RECORD_AUDIO,
                ASK_RECORD, () -> open(result))) {
            return;
        }
        map = new SpeakerView(a);
        dialog = new RunDialog(a, HEIGHT, map, this::start, this::cancel, () -> {
            dialog = null;
            cancel();
        });
        if (result && stored != null) {
            result(stored, advice(stored, false));
            dialog.offer("Check again");
            return;
        }
        dialog.show("Check Speaker Phase", "", "Close the doors, set a normal volume and stay "
                + "quiet.", RunDialog.READY);
    }

    private void start() {
        if (page.busy() || dialog == null) {
            return;
        }
        mic = null;
        out = null;
        for (AudioDeviceInfo d : am.getDevices(AudioManager.GET_DEVICES_INPUTS)) {
            if (d.getType() == AudioDeviceInfo.TYPE_BUILTIN_MIC) {
                mic = d;
            }
        }
        for (AudioDeviceInfo d : am.getDevices(AudioManager.GET_DEVICES_OUTPUTS)) {
            if (!CalibrationPage.usb(d) && (out == null
                    || d.getType() == AudioDeviceInfo.TYPE_WIRED_HEADPHONES
                    || d.getType() == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER)) {
                out = d;
            }
        }
        boolean subOn = e.bassSwitch;
        int before = e.polarity();
        if (!e.beginOverride(true)) {
            dialog.show("Phase Check Stopped", RunDialog.ERROR,
                    "The sound service is not reachable.", RunDialog.END);
            return;
        }
        map.set(null);
        takes = 0;
        am.requestAudioFocus(focus, AudioManager.STREAM_MUSIC,
                AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_EXCLUSIVE);
        final RunDialog d = dialog;
        worker = new Thread(() -> {
            PhaseAnalysis.Result r = null;
            String end = null;
            try {
                e.testSub(false);
                d.step("Checking Speaker Phase", "Stay still and quiet.", "Listening");
                r = PhaseAnalysis.run(this, subOn);
            } catch (InterruptedException | IOException ex) {
                end = ex instanceof InterruptedException || "cancelled".equals(ex.getMessage())
                        ? "" : ex.getMessage();
            } catch (RuntimeException ex) {
                end = ex.toString();
            }
            final PhaseAnalysis.Result res = r;
            final String msg = end;
            a.runOnUiThread(() -> finish(res, msg, before));
        });
        a.refreshAll();
        worker.start();
    }

    private void finish(PhaseAnalysis.Result r, String msg, int before) {
        e.endOverride();
        am.abandonAudioFocus(focus);
        worker = null;
        if (r != null && r.kind != PhaseAnalysis.STOPPED) {
            store(r);
            e.probeEffect();
            if (r.invert != 0 || e.phaseInvert != 0) {
                e.setPhase(r.invert, r.subOk);
            }
            if (dialog != null) {
                result(r, advice(r, e.polarity() != before && e.hasCalibration()));
            }
        } else if (dialog == null) {
            a.toast(r != null ? r.text : msg.isEmpty() ? "Phase check cancelled."
                    : "Stopped: " + msg);
        } else if (r != null) {
            result(r, r.text);
        } else if (msg.isEmpty()) {
            dialog.close();
            a.toast("Phase check cancelled.");
        } else {
            dialog.show("Phase Check Stopped", RunDialog.ERROR, Character.toUpperCase(
                    msg.charAt(0)) + msg.substring(1) + ". Nothing was changed.", RunDialog.END);
        }
        a.refreshAll();
    }

    @Override
    public double[] record(int fade, short[] stereo, int frames, int switchAt, int speakers)
            throws IOException, InterruptedException {
        int centre = e.fieldMax / 2;
        e.testField(centre, fade == PhaseAnalysis.FRONT ? 0 : fade == PhaseAnalysis.REAR
                ? e.fieldMax : fade == PhaseAnalysis.TILT ? centre + PhaseAnalysis.TILT_STEPS
                : centre);
        if (switchAt >= 0) {
            e.testSub(false);
        }
        a.runOnUiThread(() -> map.playing(speakers));
        Thread.sleep(250);
        for (int tries = 0; tries < 3; tries++) {
            int v0 = e.link.get(AudioLink.ID_VOLUME);
            Sweep.Take t = Sweep.record(am, mic, out, stereo, frames, switchAt,
                    switchAt < 0 ? null : () -> e.testSub(true));
            if (e.link.get(AudioLink.ID_VOLUME) != v0) {
                continue;
            }
            if (t.peak > 0.98) {
                throw new IOException("the recording clips; lower the volume");
            }
            if (mic != null && t.routedType != 0
                    && t.routedType != AudioDeviceInfo.TYPE_BUILTIN_MIC) {
                throw new IOException("the recording came from " + t.routedInput
                        + " in place of the built-in microphone; unplug it");
            }
            CalibrationPage.storeWav(new File(a.getFilesDir(), "phase"), "take" + ++takes,
                    t.samples);
            return t.samples;
        }
        throw new IOException("the volume kept changing");
    }
}
