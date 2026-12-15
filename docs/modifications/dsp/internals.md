---
description: "How the DSP sound app for the Navifly OD9 splits an equaliser curve between the TM2313 chip and software, its audio effect library, its state model, how it shares the chip with the stock app, and the rules its screens follow."
---

# DSP app internals

This page is for developers who want to change the [DSP sound app](index.md) or reuse its parts: it explains how the app divides a target curve between the sound chip and its own software effect, what the effect library does, how the app keeps its state, how it shares the chip with the stock sound app, and how the phase check measures. Installing and using the app is covered on the [DSP sound app](index.md) page.

The chip is a PT2313-class sound processor, which the firmware calls TM2313 ([Sound processor](../../hardware/audio.md)). Statements about the app come from the source in `apps/dsp/` **[src]**, and the measurements were taken on the tested OD9 running V1.1.80R6.

## Split between chip and software

The primary output mix runs at 48 kHz with 16-bit samples. **[OD9]** A software boost needs the whole signal attenuated by its size, which costs a bit per 6 dB, while a software cut needs no attenuation and the chip's analogue controls cost no bits. DSP therefore splits the target curve in three steps **[src]**:

1. **Chip model.** Bass is modelled as a peaking filter and treble as a high shelf at the frequency and Q of the reference circuit ([below](#chip-model)), with 15 gains each, which gives 225 chip curves.
2. **Choice.** For each chip curve DSP takes the residual (target minus chip curve) over 20 Hz–20 kHz. It picks the smallest span around 0 dB (largest boost minus largest cut), then the smallest RMS. The span is the worst loss of resolution, since a software boost costs its size in attenuation, and a software cut that the chip boosts back raises the quantization noise by the same amount.
3. **Remainder.** The effect runs the user's bands in series with the exact inverse of the chosen chip curve and attenuates by the residual's positive peak, plus what Air, Body and Stereo need ([Air, Body and Stereo](#air-body-and-stereo)).

These rules apply around the split **[src]**:

- **Bypass.** With the residual within ±0.5 dB everywhere, the effect is off.
- **Stable choice.** During a drag only software changes. When the drag ends DSP moves the chip only if that narrows the span by 1 dB or more, or keeps the span and lowers the RMS by 0.5 dB, because a chip step and a software change cannot land at the same instant. A position set by hand is held the same way.
- **Model error.** Where the chip differs from the model, the played curve differs from the target by that error; the plot shows the model.
- **Sources outside AudioFlinger** get no effect, so DSP gives them the chip setting with the smallest RMS residual.
- **Loudness stays outside the state.** It moves with every volume step ([Loudness](../../hardware/audio.md#loudness)), so it is never part of the band list, the split, the `DSP` / `DSP+SW` state or a preset.

The plot's loudness overlay uses the chip attenuation after the volume make-up, so it shrinks when software comes on: at one volume it read +12 dB with the chip alone and +7 dB with the software part of the Harman car preset. **[OD9]**

### Chip model

DSP uses the reference circuit's shapes for bass and treble and has no measurement of them: bass is a peak at 101 Hz with Q 1.4, and treble a shelf at 3.2 kHz with Q 0.5. **[src]** A difference measurement in a car, with the microphone at a speaker and the same sweep at a control's 0 and ±8 dB positions, fitted the treble control as a shelf at 2.3 kHz, Q 0.48, within 1.3 dB of the reference. It fitted the bass control as a peak at 164 Hz, Q 0.47, up to 6 dB above the reference between 200 and 400 Hz. **[OD9]** A speaker or cabin resonance that grows with level would read the same way, so the measurement leaves the board's bass shape open. **[?]**

### Volume make-up

DSP raises the pre-volume of the four SoC sources (`PC`, `PC_MUSIC`, `PC_VIDEO`, `PC_VOICE`) by the software attenuation, rounded to whole 1.25 dB steps, while the volume index and the display stay as they are ([Audio software](../../software/audio.md#pre-volume) describes the pre-volume). **[src]**

- **Reconnect.** The service forgets the value on restart, so DSP sets it whenever it connects. With a preset asking for six steps, the chip's volume code was `0x0C` after a boot and one second after a service restart, against `0x12` with the software part off. **[OD9]**
- **Limit.** The stock limit of +6 leaves two steps above the default of 4, so `recipes/dsp/ivi-services.sh` raises it to 24. **[src]**
- **Order.** When the attenuation shrinks or software goes off, the pre-volume drops first and the effect changes after. When it grows, the effect changes first and the pre-volume rises 0.25 s later, after the crossfade, so the level always passes through the quieter state. **[src]** The Harman car preset (−8.6 dB) moved the code from `0x12` to `0x0B` and back this way. **[OD9]**
- **Top of the range.** Near full volume the chip runs out of steps and stops at `0x00`: with that preset, indices 30 to 40 all sent `0x00`, and index 10 returned to `0x0B`. **[OD9]** The top of the range is therefore flat with a software part in use, and the loudest setting is quieter by the attenuation.

## Software effect

The unit's own effects cannot place filters at arbitrary frequencies: the AOSP `Equalizer` has five fixed bands, and `DynamicsProcessing` came after Android 8.1. DSP brings `libod9dsp.so`, a cascade of second-order sections followed by a stereo width stage and a polarity switch per channel. Its 64 sections hold twelve user bands, the inverses of the two chip controls, the Air and Body section and the forty bands of the cabin correction ([Cabin calibration with a microphone](calibration.md)). **[src]**

- **Installation.** `libod9dsp.so` goes into `/system/lib/soundfx/`, one of the Android 8.1 effect factory's directories, and is registered in `/system/etc/audio_effects.conf`; `/vendor`, a separate partition on this unit, stays as shipped. **[src]** `dumpsys media.audio_flinger` then lists `od9dsp` among the effect libraries. **[OD9]**
- **Attachment.** DSP's service creates the effect on session 0, which needs `MODIFY_AUDIO_SETTINGS`, and sets it from the saved state at boot ([Sharing the chip with the stock app](#sharing-the-chip-with-the-stock-app)). **[src]** With a software remainder, `dumpsys media.audio_flinger` shows one session 0 effect chain on the mixer output, and `DSP+SW` stops and restarts it. **[OD9]**
- **Parameters.** Parameter 0 sets the sections and pre-gain, 2 the width and 4 the channels to invert (a bit each, bit 0 for left); 1 reads the library version and 3 the configured sample rate. **[src]**
- **Processing.** The sections run in double precision and the output is rounded to 16 bits with dither. **[src]** The processing loop, run as a test program on the unit, took 0.35 % of one of the four cores per section for 48 kHz stereo (9 % for 24 sections, 18 % for 48), and twice that during a crossfade. **[OD9]** A host test gave the requested gain within 0.03 dB at two frequencies. **[src]**

### Crossfade

A change of sections, pre-gain or width runs the new cascade unheard for 40 ms, so that its start-up decays, and then fades over 40 ms; leading sections that are the same keep their state. Switching on and off is the same crossfade from or to the dry signal, after which AudioFlinger takes a disabled effect out of the chain. **[src]**

The crossfade exists because a section's state belongs to its coefficients and its place, and the app re-orders the sections whenever a chip control moves, as the chip inverse joins or leaves the list. In the host test a 60 Hz tone through three re-ordered sections left its steady output by 64 % of its amplitude without the crossfade, against 0.5 % with it. **[src]** In a car, bass and treble steps with a software part in use thumped with a library that lacks the crossfade and did not with it. **[OD9]**

### Library versions

The app reads the library's version through parameter 1 and uses what that version offers, so an app update installed with `adb install -r` runs on the library that the system image holds. `recipes/dsp/` installs version 5. **[src]**

| Reported version | Sections | What the app uses |
|---|---|---|
| 1 | 16 | sections and pre-gain |
| 2 | 16 | the above and the width stage; the library reports its sample rate |
| 3 | 24 | the above with more sections |
| 4 | 64 | the above with the crossfade on every change |
| 5 | 64 | the above and the polarity switch per channel |

With a library below version 2 the width stays at 100 % and the Stereo slider is unavailable, and below version 5 the phase check measures and cannot correct. With 16 or 24 sections, cabin correction bands that do not fit beside the user's are left out. **[src]**

## State and views

DSP keeps one state and draws everything from it: the **band list**, whose sum is the target curve, and the **split** of that curve into a chip setting (bass and treble positions) and a software remainder. Two views edit it **[src]**:

- **Hardware**, the Tone page: bass, treble and loudness as the chip has them.
- **Parametric**, the Equaliser page: the band list and the plot, realised with the chip first and software for the remainder.

A band edit runs the split forwards. A move of the bass or treble position runs it backwards: DSP adds the change of the chip's response to the band list as a **chip band**, pinned to the frequency and shape of that control with a gain that follows the position. The target then again equals chip plus software, and the forward split returns the position the user chose. **[src]**

The Equaliser page draws chip bands as squares, and changing a chip band's frequency, Q or type turns it into an ordinary band. The Tone page's buttons work the same way with a software part in use: the chip moves one step and the curve moves with it. At first start DSP reads bass and treble from the service and builds chip bands from them, so the sound stays as it was. **[src]**

## Sharing the chip with the stock app

DSP writes the chip only through the `IAudio` binder of `com.jancar.services`, so the service stays the only writer on the bus and restores the chip at boot and when the ignition input ([ACC](../../start/glossary.md#acc)) comes on. For each position DSP sends a service value that the driver maps to it, and the input gain stays at +11.25 dB ([Audio software](../../software/audio.md#service-state-and-ids)). **[src]** The stock app stays installed, and the app used last decides the sound:

- **DSP used last.** The service holds and restores DSP's values like any client's. The stock app's sliders and preset name keep their old positions, from its own preferences.
- **Stock app used last.** The service sends no change events, so DSP reads bass and treble every one to two seconds. When they differ from what it set, DSP turns its software part off and takes the chip values as its state, as at first start. Air, Body and Stereo keep running, and the previous band list survives only as a saved preset.
- **Loudness, fade and balance** live in the service alone, so either app shows what the other set.

The restore at boot and at ACC-on has three parts **[src]**:

- **Chip part.** The service re-applies DSP's values itself, and DSP writes nothing at start.
- **Software part.** DSP keeps its state in device-protected storage. Its process is persistent, so it starts early in boot and applies the saved remainder once the service answers with the bass and treble the split expects; otherwise the stock app was used last and the rule above applies. Until then the chip part plays alone.
- **Afterwards.** DSP checks every one to two seconds that the effect is attached and recreates it after an audio server restart.
- **Quick boot.** After ignition off the vendor software stops apps in two passes that spare persistent ones: `com.jancar.services` after 6 s, by a list inside its APK, and quick boot after 11 s, by `/system/etc/qb_list.xml` ([Which apps are stopped](../../software/quick-boot.md#which-apps-are-stopped)). An `adb install -r` update is not persistent, and a stopped DSP would leave the service restoring the raised pre-volume at ACC-on with no effect to take the cut. The recipe adds `org.od9.dsp` to `qb_list.xml`, which covers the second pass. The list of the first pass does not name DSP, so that pass stops an update before `QB_POWEROFF` arrives. **[code]** On `QB_POWEROFF` DSP also lowers the make-up to 0 and disables the effect, and holds both until `QB_POWERON`, the screen coming on or its window opening, when it applies the software part again.

## Air, Body and Stereo

Three effects follow the equaliser in software. Air is foobar2000's Noise Sharpening DSP (`foo_dsp_delta`), and Body and Stereo are the additions of a port of it. They act on each sample `x` and the previous one, `x_prev`, per channel **[src]**:

| Effect | Formula | Range | Neutral |
|---|---|---|---|
| Air `a` | `y = x + a·(x − x_prev)` | −50 to 200 % | 0 % |
| Body `b` | `y += b·(x + x_prev)` | −50 to 75 % | 0 % |
| Stereo `w` | `M = (L + R)/2`, `S = (L − R)/2`, `L' = M + w·S`, `R' = M − w·S` | 0 to 200 % | 100 % |

Air and Body together are one two-tap filter, `y = (1 + a + b)·x + (b − a)·x_prev`, which takes one section with `b0 = 1 + a + b` and `b1 = b − a`. Its gain is `1 + 2b` at 0 Hz and `1 + 2a` at half the sample rate, with a gradual tilt and no corner frequency. Stereo scales only the side signal, so a mono downmix is unchanged and 0 % is mono. **[src]**

- **Sample rate.** The formulas are per sample, so the curve depends on the rate. At 48 kHz, Air 40 % gives +2.6 dB at 10 kHz and +4.9 dB at 20 kHz, and Body 25 % gives +3.5 dB up to 1 kHz, +2.5 dB at 10 kHz and +0.4 dB at 20 kHz. The plot uses the rate the effect reports, or the output rate with a library below version 2.
- **Global settings.** The three values are stored like loudness, outside the band list and presets, so loading a preset or `Reset to flat` leaves them.
- **Clipping.** The software attenuation is the positive peak of the remainder and the Air and Body section together, over 20 Hz–20 kHz and at 0 Hz and half the sample rate, plus 0.2 dB. Stereo above 100 % adds `20·log10(w)`, the most it can give a one-channel signal. Alone, Air 40 % costs 5.3 dB, Body 75 % 8.2 dB and Stereo 200 % 6.0 dB.
- **`DSP` / `DSP+SW`.** A value away from neutral counts as a software part. `DSP+SW` turns the effects off with the rest of the software ("chip only, effects off"), and `DSP`, a slider, a band edit or a preset load turns them back on.
- **Comparison and calibration.** `Flat (Hold)` bypasses them, and a calibration keeps them off through its check sweep so that the correction does not contain them.

A host test of the library gave, for Air 40 % with Body 20 %, the impulse response 1.6, −0.2 (gain 1.4 at 0 Hz, 1.8 at half the sample rate). It gave silence at half the sample rate for Air −50 % and at 0 Hz for Body −50 %, and for a left-only signal the outputs (0.5, 0.5), (1, 0) and (1.5, −0.5) at Stereo 0, 100 and 200 %. **[src]**

## Speaker phase check

With the fader at one end, the [speaker phase check](phase.md) plays a 50–120 Hz sweep through that pair with both channels alike and then with one inverted, and takes the louder setting as the in-phase one. The inversion is written into the test signal and the correction is held off during a run, so the check works with any effect library, and only the correction needs library version 5. **[src]**

The chip has no polarity control ([Sound processor](../../hardware/audio.md#what-the-chip-offers)) and the effect sees only a left and a right channel, so only left against right can be corrected. The choices below come from runs in a car with front speakers only. **[OD9]**

- **Band.** The setting with both channels alike was 8.9 dB louder than the one with one inverted at 50–80 Hz, 6.3 dB at 80–120 Hz, 2.7 dB at 120–180 Hz and 1.0 dB at 180–250 Hz. Above 120 Hz the door speakers reach the dash with different phase and carry most of the energy, so a 50–250 Hz sweep gave 3.5 dB in total against 7.8 dB for 50–120 Hz.
- **Recording start.** The built-in microphone began recording 160–220 ms after playback had started, so the sweeps arrived earlier in the recording than they were written into the signal. The check leaves 0.6 s of silence before the first sweep and searches the delay from the start of that silence.
- **Impulse responses.** Two repeated wideband recordings of the same pair gave different signs for the first arrival in the bass, while the level comparison held, which is why the check compares levels.
- **Speaker to rewire.** When one side disagrees, each side plays alone at full front, full rear and with the fader six steps towards the rear, and the speaker marked is on the side where front and rear add up least. **[src]** With the rear a metre or more further from the microphone this can be the correctly wired speaker; swapping it still brings the pair into phase. **[?]**
- **Summed subwoofer feed.** With `Subwoofer output` on, a sweep plays twice with the output switched in between. When the difference of the two is 10 dB weaker with one channel inverted, the feed is a sum of left and right and the app advises rewiring instead of the correction ([Sound processor](../../hardware/audio.md#subwoofer-feed-and-leftright-phase) explains the cancellation). **[src]**

## Screen layout rules

The panel is 1280×480, so height is the scarce dimension, and the app is used by touch at arm's length, often at a glance. Each page has its picture (plot, pad or preset list) at full height on the side away from the driver and a 540 px column of controls between the picture and the page bar. A change to a screen is checked against these rules **[src]**:

- **The picture stays put.** Equaliser, Tone and Effects share the plot and sit next to each other in the page bar, while Presets and Sound field sit at the ends.
- **One grid.** Every page has five rows, so buttons are at least 72 px high, and controls in a row share column edges with the rows around them.
- **Words where a symbol is unclear.** Page bar entries and `Spread` carry a word under the icon, while undo, redo, arrows, centre, add and delete stand alone. Text is 18 px or more, and a label stays on one line (`FREQ`, `Band 3/12`, `Flat (Hold)`).
- **Things keep their place.** A label that changes with the state changes in place without moving its neighbours.
- **The plot shows cause.** Shaded areas show what chip and software each contribute, and values that move by themselves, such as the loudness boost, are drawn apart from what the user set.
- **No level jumps.** Software attenuation is made up in the chip's volume, in the order that passes through the quieter state ([Volume make-up](#volume-make-up)).
- **Few words.** Help text appears only when a control is unavailable for a reason that is not visible.

## Not tested

- Whether the response measured through the effect matches the requested one. **[?]**
- How Air, Body and Stereo sound, and the width stage on a unit. **[?]**
- Which path Bluetooth audio, CarPlay and Android Auto take, and whether they get the volume make-up. With the vendor radio app open and no aerial, the app had an active track on the primary mixer output, the one holding the effect, and the chip stayed on input 1 at the same volume code. **[OD9]** The other sources were not measured. **[?]**
- How the speaker phase check reads a car with four speakers or a subwoofer, and a way to compare front with rear speakers. **[?]**
- When the persistent app starts during boot, the gap before the effect is applied, and the boot-time cost against the [boot timeline](../../software/boot-time.md). **[?]**
