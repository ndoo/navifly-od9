package org.od9.dsp;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.media.AudioManager;
import android.os.SystemClock;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** Holds the one sound state and applies it to the chip (through the vendor service) and the effect. */
final class Engine {
    static final int MAX_BANDS = 12, CAL_BANDS = 40;

    private static Engine instance;

    static synchronized Engine get(Context c) {
        if (instance == null) {
            instance = new Engine(c.getApplicationContext());
        }
        return instance;
    }

    private static final class Snapshot {
        List<Band> bands, saved;
        int bass, treble, savedBass, savedTreble;
        String presetName;
        boolean modified, hardwareView, fxBypass, calOn, phaseOn, phaseSubOk;
        int phaseInvert;
        List<Band> cal;
        String calNote;
    }

    private final SharedPreferences prefs;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final List<Runnable> listeners = new ArrayList<>();
    final ChipModel model = new ChipModel();
    final Split split;
    final AudioLink link;
    final Effect effect = new Effect();
    final List<Preset> presets = new ArrayList<>();

    List<Band> bands = new ArrayList<>();
    int bassPos, treblePos;
    private List<Band> saved;
    private int savedBass, savedTreble;
    String presetName;
    boolean modified;
    /** Unsaved settings put aside by a preset load; its name is the preset they came from. */
    Preset kept;
    boolean hardwareView = true;
    private Snapshot undo;
    private boolean redo;
    private boolean haveState;
    private boolean hold, flat, holdLoudness, comparing, holdRaw, holdSub;
    private int holdField = AudioLink.NO_VALUE;
    private boolean visible;

    boolean loudness, bassSwitch;
    int volume = AudioLink.NO_VALUE, volumeMax = 40, balance, fade, fieldMax = 60;
    private double madeUp = Double.NaN, raised;
    private static final int RAISE_MS = 250;
    private final Runnable raiseStep = this::raiseStep;
    private long retryAt, retryMs;
    private boolean asleep;
    private static final String QB_POWEROFF = "autochips.intent.action.QB_POWEROFF",
            QB_POWERON = "autochips.intent.action.QB_POWERON";

    static final int AIR_MIN = -50, AIR_MAX = 200, BODY_MIN = -50, BODY_MAX = 75, WIDTH_MAX = 200;
    static final int FX_STEP = 5;
    int air, body, width = 100;
    private boolean fxBypass;

    List<Band> cal = new ArrayList<>();
    boolean calOn;
    String calNote;

    /** Channels the phase correction inverts (bit 0 = left), from the last phase check. */
    int phaseInvert;
    boolean phaseOn;
    /** True when that check found the inversion safe with the subwoofer output on. */
    private boolean phaseSubOk;

    private Engine(Context context) {
        prefs = context.createDeviceProtectedStorageContext()
                .getSharedPreferences("dsp", Context.MODE_PRIVATE);
        double fs = 48000;
        try {
            AudioManager am = (AudioManager) context.getSystemService(Context.AUDIO_SERVICE);
            fs = Double.parseDouble(am.getProperty(AudioManager.PROPERTY_OUTPUT_SAMPLE_RATE));
        } catch (RuntimeException e) {
            // keeps 48000
        }
        prefs.edit().remove("model").apply();
        split = new Split(model, fs);
        load();
        link = new AudioLink(context, this::onLink);
        link.bind();
        handler.postDelayed(this::tick, 1000);
        IntentFilter qb = new IntentFilter(QB_POWEROFF);
        qb.addAction(QB_POWERON);
        qb.addAction(Intent.ACTION_SCREEN_ON);
        context.registerReceiver(new BroadcastReceiver() {
            @Override
            public void onReceive(Context c, Intent i) {
                quickBoot(!QB_POWEROFF.equals(i.getAction()));
            }
        }, qb, null, handler);
    }

    void addListener(Runnable r) {
        listeners.add(r);
    }

    void removeListener(Runnable r) {
        listeners.remove(r);
    }

    void setVisible(boolean v) {
        visible = v;
        if (v) {
            quickBoot(true);
            checkChip();
            readAux();
            changed(false);
        }
    }

    private void changed(boolean persist) {
        if (persist) {
            save();
        }
        for (Runnable r : new ArrayList<>(listeners)) {
            r.run();
        }
    }

    // ---- start-up, service link and periodic check ----

    private void onLink() {
        if (link.connected()) {
            madeUp = Double.NaN;
            if (hold) {
                hold = false;
                flat = false;
                restoreField();
                writeTone();
                if (holdLoudness) {
                    link.set(AudioLink.ID_LOUDNESS, 1);
                }
            }
            checkChip();
            readAux();
            resplit(false, false);
        }
        changed(true);
    }

    private void tick() {
        handler.postDelayed(this::tick, visible ? 1000 : 2000);
        if (!link.connected()) {
            link.bind();
            return;
        }
        if (hold) {
            return;
        }
        boolean c = checkChip();
        if (visible && readAux()) {
            c = true;
            // the subwoofer output decides whether the phase correction may run
            pushSoftware();
        }
        long now = SystemClock.uptimeMillis();
        if ((split.active || polarity() != 0) && !effect.alive() && now >= retryAt) {
            pushSoftware();
            retryMs = effect.ready() ? 0 : Math.min(60000, Math.max(2000, retryMs * 2));
            retryAt = now + retryMs;
            c = true;
        }
        if (c) {
            changed(true);
        }
    }

    /** The stock app was used last when the service holds other tone values: take them as they are. */
    private boolean checkChip() {
        int sb = link.get(AudioLink.ID_BASS), st = link.get(AudioLink.ID_TREBLE);
        if (sb == AudioLink.NO_VALUE || st == AudioLink.NO_VALUE || hold) {
            return false;
        }
        int b = ChipModel.position(sb), t = ChipModel.position(st);
        if (haveState && b == bassPos && t == treblePos) {
            return false;
        }
        haveState = true;
        bands = chipBands(b, t);
        bassPos = b;
        treblePos = t;
        saved = null;
        undo = null;
        presetName = null;
        modified = false;
        resplit(false, false);
        return true;
    }

    private boolean readAux() {
        if (hold && holdField != AudioLink.NO_VALUE) {
            return false;
        }
        int l = link.get(AudioLink.ID_LOUDNESS), v = link.get(AudioLink.ID_VOLUME);
        int bf = link.get(AudioLink.ID_BALANCE_FADE), bs = link.get(AudioLink.ID_BASS_SWITCH);
        if (l == AudioLink.NO_VALUE || bf == AudioLink.NO_VALUE) {
            return false;
        }
        int m = link.max(AudioLink.ID_BALANCE_FADE), vm = link.max(AudioLink.ID_VOLUME);
        if (vm > 0 && vm != AudioLink.NO_VALUE) {
            volumeMax = vm;
        }
        int nb = AudioLink.balance(bf), nf = AudioLink.fade(bf);
        boolean c = loudness != (l != 0) || volume != v || balance != nb || fade != nf
                || bassSwitch != (bs == 1);
        loudness = l != 0;
        volume = v;
        balance = nb;
        fade = nf;
        bassSwitch = bs == 1;
        if (m != AudioLink.NO_VALUE && AudioLink.balance(m) > 0) {
            fieldMax = AudioLink.balance(m);
        }
        return c;
    }

    // ---- applying ----

    private void writeTone() {
        link.set(AudioLink.ID_BASS, ChipModel.serviceValue(bassPos));
        link.set(AudioLink.ID_TREBLE, ChipModel.serviceValue(treblePos));
    }

    private void pushSoftware() {
        if (flat || asleep) {
            return;
        }
        handler.removeCallbacks(raiseStep);
        if (!split.active && polarity() == 0) {
            makeUp(0);
            effect.off();
            return;
        }
        if (!effect.ready()) {
            if (!effect.create()) {
                makeUp(0);
                return;
            }
            int rate = effect.rate();
            if (rate > 0 && rate != split.fs) {
                split.setRate(rate);
            }
            split.capacity = effect.capacity();
            applySplit();
            if (!split.active && polarity() == 0) {
                return;
            }
        }
        double cut = -split.preGainDb;
        if (cut < madeUp) {
            makeUp(cut);
        }
        if (!effect.on(split.sections, split.preGainDb, split.width, polarity())) {
            makeUp(0);
        } else if (cut != madeUp) {
            // also the first push after a connect, when madeUp is NaN
            handler.postDelayed(raiseStep, RAISE_MS);
        }
    }

    /** The vendor service stores and restores the make-up, so it must not outlive the effect over a quick boot. */
    private void quickBoot(boolean on) {
        if (!on) {
            asleep = true;
            handler.removeCallbacks(raiseStep);
            makeUp(0);
            effect.off();
            return;
        }
        if (!asleep) {
            return;
        }
        asleep = false;
        retryAt = 0;
        retryMs = 0;
        pushSoftware();
        changed(false);
    }

    /** The volume rises only after the effect has taken its cut, so that the level never jumps up. */
    private void raiseStep() {
        if (!flat && !asleep && effect.ready()) {
            makeUp(-split.preGainDb);
        }
    }

    /** Raises the pre-volume of the sources that pass the effect by the software cut. */
    private void makeUp(double cutDb) {
        if (cutDb == madeUp || !link.connected()) {
            return;
        }
        if (AudioLink.volumeSteps(cutDb) != AudioLink.volumeSteps(madeUp)) {
            for (int ch : AudioLink.SOC_CHANNELS) {
                raised = link.setPreVolume(ch, cutDb);
            }
        }
        madeUp = cutDb;
    }

    /** The inversion in use: it stays on with the rest of the software off, and off for a phase check. */
    int polarity() {
        return phaseOn && !phaseBlocked() && !(hold && holdRaw) && phaseAvailable()
                ? phaseInvert : 0;
    }

    boolean phaseAvailable() {
        return !effect.ready() || effect.hasPolarity();
    }

    /** True while the subwoofer output is on and the inversion would cancel its feed. */
    boolean phaseBlocked() {
        return phaseInvert != 0 && bassSwitch && !phaseSubOk;
    }

    /** Stores the outcome of a phase check and switches its correction on. */
    void setPhase(int invert, boolean subOk) {
        beginEdit();
        phaseInvert = invert;
        phaseSubOk = subOk;
        phaseOn = invert != 0;
        resplit(false, false);
        changed(true);
    }

    void setPhaseOn(boolean on) {
        if (phaseOn == on || phaseInvert == 0) {
            return;
        }
        beginEdit();
        phaseOn = on;
        resplit(false, false);
        changed(true);
    }

    /** Air, Body and Stereo run with the software part, and stay out of a calibration. */
    private boolean effectsLive() {
        return !fxBypass && !(hold && !comparing);
    }

    boolean stereoAvailable() {
        return !effect.ready() || effect.hasWidth();
    }

    /** Creates the effect, left disabled, so that the library version is known. */
    void probeEffect() {
        if (!effect.ready() && softwareAvailable() && effect.create()) {
            changed(false);
        }
    }

    boolean effectsNeutral() {
        return air == 0 && body == 0 && width == 100;
    }

    /** True while the DSP button holds Air, Body and Stereo off. */
    boolean effectsOff() {
        return fxBypass && !effectsNeutral();
    }

    boolean hasCalibration() {
        return !cal.isEmpty();
    }

    /** True while the DSP button holds the effects or the cabin correction off. */
    boolean softwareOff() {
        return fxBypass && (!effectsNeutral() || (calOn && hasCalibration()));
    }

    /** True while the cabin correction is part of the sound. */
    boolean calibrationLive() {
        return calOn && hasCalibration() && !fxBypass && split.active;
    }

    /** Stores a new cabin correction and switches it on. */
    void setCalibration(List<Band> bands, String note) {
        beginEdit();
        cal = copy(bands);
        calNote = note;
        calOn = true;
        fxBypass = false;
        resplit(false, false);
        changed(true);
    }

    void clearCalibration() {
        if (!hasCalibration()) {
            return;
        }
        beginEdit();
        cal = new ArrayList<>();
        calNote = null;
        resplit(false, false);
        changed(true);
    }

    void setCalibrationOn(boolean on) {
        if (calOn == on || !hasCalibration()) {
            return;
        }
        beginEdit();
        calOn = on;
        if (on) {
            fxBypass = false;
        }
        resplit(false, false);
        changed(true);
    }

    /** Calibration check: plays a correction alone while the override holds everything else flat. */
    boolean playCorrection(List<Band> bands) {
        if (!hold || (!effect.ready() && !effect.create())) {
            return false;
        }
        int rate = effect.rate();
        Split s = new Split(model, rate > 0 ? rate : split.fs);
        s.capacity = effect.capacity();
        s.setCalibration(bands);
        s.apply(new ArrayList<>(), 0, 0);
        boolean on = effect.on(s.sections, s.preGainDb, 1, polarity());
        makeUp(on ? -s.preGainDb : 0);
        return on;
    }

    private void applySplit() {
        boolean live = effectsLive();
        split.setEffects(live ? air / 100.0 : 0, live ? body / 100.0 : 0,
                live && stereoAvailable() ? width / 100.0 : 1);
        split.setCalibration(calOn && !fxBypass ? cal : new ArrayList<>());
        split.apply(bands, bassPos, treblePos);
    }

    void setEffects(int a, int b, int w, boolean dragging) {
        air = Math.max(AIR_MIN, Math.min(AIR_MAX, a));
        body = Math.max(BODY_MIN, Math.min(BODY_MAX, b));
        width = Math.max(0, Math.min(WIDTH_MAX, w));
        fxBypass = false;
        resplit(false, false);
        changed(!dragging);
    }

    private void resplit(boolean rechoose, boolean keep) {
        if (rechoose) {
            split.choose(bands, bassPos, treblePos, keep);
            if (split.bassPos != bassPos || split.treblePos != treblePos) {
                bassPos = split.bassPos;
                treblePos = split.treblePos;
                writeTone();
            }
        }
        applySplit();
        pushSoftware();
    }

    List<Band> chipBands(int b, int t) {
        List<Band> l = new ArrayList<>();
        if (b != 0) {
            l.add(model.bassBand(b * ChipModel.STEP_DB));
        }
        if (t != 0) {
            l.add(model.trebleBand(t * ChipModel.STEP_DB));
        }
        return l;
    }

    // ---- user operations ----

    boolean softwareAvailable() {
        return Effect.installed();
    }

    boolean softwareActive() {
        return split.active;
    }

    boolean canRestore() {
        return savedValid() || softwareOff();
    }

    private boolean savedValid() {
        return saved != null && savedBass == bassPos && savedTreble == treblePos;
    }

    void beginEdit() {
        Snapshot s = new Snapshot();
        s.bands = copy(bands);
        s.saved = saved;
        s.bass = bassPos;
        s.treble = treblePos;
        s.savedBass = savedBass;
        s.savedTreble = savedTreble;
        s.presetName = presetName;
        s.modified = modified;
        s.hardwareView = hardwareView;
        s.fxBypass = fxBypass;
        s.cal = cal;
        s.calOn = calOn;
        s.calNote = calNote;
        s.phaseOn = phaseOn;
        s.phaseInvert = phaseInvert;
        s.phaseSubOk = phaseSubOk;
        undo = s;
        redo = false;
    }

    boolean canUndo() {
        return undo != null;
    }

    /** True when the next undo() takes back the undo before it. */
    boolean canRedo() {
        return undo != null && redo;
    }

    void undo() {
        Snapshot s = undo;
        if (s == null) {
            return;
        }
        boolean wasRedo = redo;
        beginEdit();
        redo = !wasRedo;
        bands = s.bands;
        saved = s.saved;
        savedBass = s.savedBass;
        savedTreble = s.savedTreble;
        presetName = s.presetName;
        modified = s.modified;
        hardwareView = s.hardwareView;
        fxBypass = s.fxBypass;
        cal = s.cal;
        calOn = s.calOn;
        calNote = s.calNote;
        phaseOn = s.phaseOn;
        phaseInvert = s.phaseInvert;
        phaseSubOk = s.phaseSubOk;
        boolean tone = s.bass != bassPos || s.treble != treblePos;
        bassPos = s.bass;
        treblePos = s.treble;
        if (tone) {
            writeTone();
        }
        resplit(false, false);
        changed(true);
    }

    /** Call after changing the band list; dragging keeps the chip setting until the gesture ends. */
    void bandsChanged(boolean dragging) {
        if (!dragging) {
            sortBands();
        }
        saved = null;
        fxBypass = false;
        modified = true;
        resplit(!dragging, true);
        changed(!dragging);
    }

    private void sortBands() {
        bands.sort((a, b) -> Double.compare(a.f, b.f));
    }

    private boolean pinned(Band b) {
        return model.matches(b);
    }

    /** Add re-spaces the bands only while none of the movable ones has been edited. */
    private boolean allUnplaced() {
        for (Band b : bands) {
            if (!pinned(b) && !b.auto) {
                return false;
            }
        }
        return true;
    }

    int movableBands() {
        int n = 0;
        for (Band b : bands) {
            if (!pinned(b)) {
                n++;
            }
        }
        return n;
    }

    /** Moves the movable bands onto the regular spacing around the chip bands, in frequency order. */
    private void respace() {
        sortBands();
        double[] fixed = new double[bands.size() - movableBands()];
        int k = 0;
        for (Band b : bands) {
            if (pinned(b)) {
                fixed[k++] = b.f;
            }
        }
        double[] slots = BandLayout.spread(fixed, movableBands());
        double q = BandLayout.gridQ(bands.size());
        k = 0;
        for (Band b : bands) {
            if (!pinned(b)) {
                b.f = slots[k++];
                b.chip = Band.NONE;
                if (b.type == Biquad.PEAK) {
                    b.q = q;
                }
                b.auto = b.gain == 0;
            }
        }
    }

    /** Returns the new band, or null when the list is full. */
    Band addBand() {
        if (bands.size() >= MAX_BANDS) {
            return null;
        }
        beginEdit();
        Band n = new Band(Biquad.PEAK, 1000, 0, 1.0, Band.NONE);
        n.auto = true;
        if (allUnplaced()) {
            bands.add(n);
            respace();
        } else {
            double[] f = new double[bands.size()];
            for (int i = 0; i < f.length; i++) {
                f[i] = bands.get(i).f;
            }
            double[] place = BandLayout.gap(f);
            n.f = place[0];
            n.q = place[1];
            bands.add(n);
        }
        bandsChanged(false);
        return n;
    }

    /** The Spread button: gains and types stay, peaking bands get the Q of the spacing. */
    void spreadBands() {
        if (movableBands() == 0) {
            return;
        }
        beginEdit();
        respace();
        bandsChanged(false);
    }

    /** A hand-set chip position moves the target with it, through the chip bands. */
    void setChip(int b, int t) {
        b = clampPos(b);
        t = clampPos(t);
        if (b == bassPos && t == treblePos) {
            return;
        }
        fold(Band.CHIP_BASS, (b - bassPos) * ChipModel.STEP_DB);
        fold(Band.CHIP_TREBLE, (t - treblePos) * ChipModel.STEP_DB);
        bassPos = b;
        treblePos = t;
        saved = null;
        modified = true;
        writeTone();
        resplit(false, false);
        changed(true);
    }

    private void fold(int chip, double delta) {
        if (delta == 0) {
            return;
        }
        for (Band band : bands) {
            if (band.chip == chip && model.matches(band)) {
                band.gain += delta;
                if (band.gain == 0) {
                    bands.remove(band);
                }
                return;
            }
        }
        bands.add(chip == Band.CHIP_BASS ? 0 : bands.size(),
                chip == Band.CHIP_BASS ? model.bassBand(delta) : model.trebleBand(delta));
    }

    /** The DSP / DSP+SW button. */
    void toggleSoftware() {
        if (split.active) {
            beginEdit();
            saved = copy(bands);
            savedBass = bassPos;
            savedTreble = treblePos;
            bands = chipBands(bassPos, treblePos);
            fxBypass = true;
        } else if (canRestore()) {
            beginEdit();
            if (savedValid()) {
                bands = saved;
                hardwareView = false;
            }
            saved = null;
            fxBypass = false;
        } else {
            return;
        }
        resplit(false, false);
        changed(true);
    }

    void setHardwareView(boolean hw) {
        if (hardwareView == hw) {
            return;
        }
        hardwareView = hw;
        changed(true);
    }

    void setHold(boolean on) {
        if (comparing == on || (on && hold) || !link.connected()) {
            return;
        }
        comparing = on;
        if (on) {
            hold = true;
            holdLoudness = false;
            holdRaw = false;
            holdField = AudioLink.NO_VALUE;
            save();
            setFlat(true);
        } else {
            setFlat(false);
            hold = false;
            save();
        }
        changed(false);
    }

    /**
     * A measurement: blocks the chip check, switches loudness off and plays flat until endOverride.
     * raw also holds the phase correction off; fade, balance and the subwoofer output come back.
     */
    boolean beginOverride(boolean raw) {
        if (hold || !link.connected()) {
            return false;
        }
        readAux();
        hold = true;
        holdRaw = raw;
        holdField = AudioLink.pack(balance, fade);
        holdSub = bassSwitch;
        holdLoudness = loudness;
        save();
        link.set(AudioLink.ID_LOUDNESS, 0);
        loudness = false;
        setFlat(true);
        changed(false);
        return true;
    }

    void setFlat(boolean on) {
        flat = on;
        handler.removeCallbacks(raiseStep);
        if (on) {
            rawTone(0, 0);
            makeUp(0);
            if (polarity() == 0 || (!effect.ready() && !effect.create())
                    || !effect.on(new ArrayList<>(), 0, 1, polarity())) {
                effect.off();
            }
        } else {
            writeTone();
            pushSoftware();
        }
    }

    void rawTone(int b, int t) {
        link.set(AudioLink.ID_BASS, ChipModel.serviceValue(b));
        link.set(AudioLink.ID_TREBLE, ChipModel.serviceValue(t));
    }

    void endOverride() {
        if (!hold) {
            return;
        }
        boolean loud = holdLoudness;
        hold = false;
        holdLoudness = false;
        flat = false;
        restoreField();
        writeTone();
        resplit(false, false);
        if (loud) {
            link.set(AudioLink.ID_LOUDNESS, 1);
            loudness = true;
        }
        save();
        changed(false);
    }


    /** Fade and balance for a test, at the service only: the stored setting stays for endOverride. */
    void testField(int b, int f) {
        link.set(AudioLink.ID_BALANCE_FADE, AudioLink.pack(b, f));
    }

    void testSub(boolean on) {
        link.set(AudioLink.ID_BASS_SWITCH, on ? 1 : 0);
    }

    private void restoreField() {
        if (holdField != AudioLink.NO_VALUE) {
            link.set(AudioLink.ID_BALANCE_FADE, holdField);
            link.set(AudioLink.ID_BASS_SWITCH, holdSub ? 1 : 0);
            holdField = AudioLink.NO_VALUE;
        }
    }

    boolean holding() {
        return hold;
    }

    void setLoudness(boolean on) {
        link.set(AudioLink.ID_LOUDNESS, on ? 1 : 0);
        loudness = on;
        changed(false);
    }

    void setBassSwitch(boolean on) {
        link.set(AudioLink.ID_BASS_SWITCH, on ? 1 : 0);
        bassSwitch = on;
        resplit(false, false);
        changed(false);
    }

    void setField(int b, int f) {
        b = Math.max(0, Math.min(fieldMax, b));
        f = Math.max(0, Math.min(fieldMax, f));
        link.set(AudioLink.ID_BALANCE_FADE, AudioLink.pack(b, f));
        balance = b;
        fade = f;
        changed(false);
    }

    double[] loudnessCurve() {
        if (!loudness || volume == AudioLink.NO_VALUE) {
            return null;
        }
        double att = Math.max(0, ChipModel.attenuationForVolume(volume, volumeMax) - raised);
        double boost = ChipModel.loudnessBoost(att);
        return split.curve(new Band(Biquad.LOW_SHELF, model.loudF, boost, model.loudQ, Band.NONE));
    }

    // ---- presets ----

    Preset findPreset(String name) {
        for (Preset p : presets) {
            if (p.name.equals(name)) {
                return p;
            }
        }
        return null;
    }

    /** True while the settings in use are not stored under a preset name. */
    boolean unsaved() {
        return modified || (presetName == null && !bands.isEmpty());
    }

    void loadPreset(Preset p) {
        beginEdit();
        if (unsaved()) {
            kept = new Preset();
            kept.name = presetName;
            kept.hardware = hardwareView && !split.userEq;
            kept.bass = bassPos;
            kept.treble = treblePos;
            kept.bands = copy(bands);
        }
        apply(p, p.name, false);
    }

    /** Brings back the unsaved settings that the last preset load put aside. */
    void restoreKept() {
        Preset k = kept;
        if (k == null) {
            return;
        }
        beginEdit();
        kept = null;
        apply(k, k.name, k.name != null);
    }

    private void apply(Preset p, String name, boolean changedFrom) {
        bands = p.hardware ? chipBands(p.bass, p.treble) : copy(p.bands);
        saved = null;
        fxBypass = false;
        presetName = name;
        modified = changedFrom;
        hardwareView = p.hardware;
        sortBands();
        resplit(true, false);
        changed(true);
    }

    void savePreset(String name) {
        Preset p = findPreset(name);
        if (p != null && p.builtin) {
            return;
        }
        if (p == null) {
            p = new Preset();
            p.name = name;
            presets.add(p);
        }
        p.hardware = hardwareView && !split.userEq;
        p.bass = bassPos;
        p.treble = treblePos;
        p.bands = copy(bands);
        presetName = name;
        modified = false;
        changed(true);
    }

    void renamePreset(Preset p, String name) {
        if (p.builtin || findPreset(name) != null) {
            return;
        }
        if (p.name.equals(presetName)) {
            presetName = name;
        }
        p.name = name;
        changed(true);
    }

    void deletePreset(Preset p) {
        if (!p.builtin) {
            presets.remove(p);
            if (p.name.equals(presetName)) {
                presetName = null;
            }
            changed(true);
        }
    }

    // ---- persistence ----

    static List<Band> copy(List<Band> l) {
        List<Band> c = new ArrayList<>();
        for (Band b : l) {
            c.add(b.copy());
        }
        return c;
    }

    private static int clampPos(int p) {
        return Math.max(-ChipModel.STEPS, Math.min(ChipModel.STEPS, p));
    }

    private void load() {
        presets.add(Preset.flat());
        for (Preset p : Preset.researched()) {
            presets.add(p);
        }
        try {
            JSONArray ps = new JSONArray(prefs.getString("presets", "[]"));
            for (int i = 0; i < ps.length(); i++) {
                presets.add(Preset.fromJson(ps.getJSONObject(i)));
            }
            String s = prefs.getString("state", null);
            if (s != null) {
                JSONObject o = new JSONObject(s);
                bands = Preset.bandsFromJson(o.getJSONArray("bands"));
                bassPos = o.getInt("bass");
                treblePos = o.getInt("treble");
                presetName = o.isNull("preset") ? null : o.getString("preset");
                modified = o.optBoolean("modified");
                hardwareView = o.optBoolean("hw", true);
                hold = o.optBoolean("hold");
                holdLoudness = o.optBoolean("holdLoud");
                air = o.optInt("air");
                body = o.optInt("body");
                width = o.optInt("width", 100);
                fxBypass = o.optBoolean("fxBypass");
                cal = Preset.bandsFromJson(o.optJSONArray("cal"));
                calOn = o.optBoolean("calOn");
                calNote = o.optString("calNote", null);
                phaseInvert = o.optInt("phaseInvert");
                phaseOn = o.optBoolean("phaseOn");
                phaseSubOk = o.optBoolean("phaseSubOk");
                holdField = o.optInt("holdField", AudioLink.NO_VALUE);
                holdSub = o.optBoolean("holdSub");
                if (o.has("kept")) {
                    kept = Preset.fromJson(o.getJSONObject("kept"));
                    kept.name = o.isNull("keptFrom") ? null : o.getString("keptFrom");
                }
                if (o.has("saved")) {
                    saved = Preset.bandsFromJson(o.getJSONArray("saved"));
                    savedBass = o.getInt("savedBass");
                    savedTreble = o.getInt("savedTreble");
                }
                haveState = true;
            }
        } catch (JSONException e) {
            bands = new ArrayList<>();
            haveState = false;
        }
        sortBands();
        applySplit();
    }

    private void save() {
        if (!haveState) {
            return;
        }
        try {
            JSONObject o = new JSONObject().put("bands", Preset.bandsToJson(bands))
                    .put("bass", bassPos).put("treble", treblePos)
                    .put("preset", presetName == null ? JSONObject.NULL : presetName)
                    .put("modified", modified).put("hw", hardwareView).put("hold", hold).put("holdLoud", holdLoudness)
                    .put("air", air).put("body", body).put("width", width)
                    .put("fxBypass", fxBypass).put("cal", Preset.bandsToJson(cal))
                    .put("calOn", calOn).put("calNote", calNote)
                    .put("phaseInvert", phaseInvert).put("phaseOn", phaseOn)
                    .put("phaseSubOk", phaseSubOk).put("holdField", holdField)
                    .put("holdSub", holdSub);
            if (kept != null) {
                o.put("kept", kept.toJson())
                        .put("keptFrom", kept.name == null ? JSONObject.NULL : kept.name);
            }
            if (saved != null) {
                o.put("saved", Preset.bandsToJson(saved)).put("savedBass", savedBass)
                        .put("savedTreble", savedTreble);
            }
            JSONArray ps = new JSONArray();
            for (Preset p : presets) {
                if (!p.builtin) {
                    ps.put(p.toJson());
                }
            }
            prefs.edit().putString("state", o.toString()).putString("presets", ps.toString())
                    .apply();
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
    }
}
