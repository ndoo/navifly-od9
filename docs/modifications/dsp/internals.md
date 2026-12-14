# DSP app internals

### 4.3 Split between chip and software

The primary output mix runs at 48 kHz with 16-bit samples. **[OD9]** A software boost needs the whole signal attenuated by its size, costing a bit per 6 dB; a software cut needs no attenuation, and the chip's analogue controls cost no bits. DSP splits the target in three steps:

1. **Chip model.** Bass as a peaking filter and treble as a high shelf at the reference circuit's frequency and Q (§5), 15 gains each: 225 chip curves.
2. **Choice.** For each, the residual (target minus chip curve) over 20 Hz–20 kHz. DSP picks the smallest span around 0 dB (largest boost minus largest cut), then the smallest RMS. The span is the worst loss of resolution, since a software boost costs its size in attenuation and a software cut that the chip boosts back raises the quantization noise by the same amount.
3. **Remainder.** The effect runs the user's bands in series with the exact inverse of the chosen chip curve and attenuates by the residual's positive peak, plus what Air, Body and Stereo need (§4.8).

Rules around it:

- **Bypass.** With the residual within ±0.5 dB everywhere, the effect is off.
- **Stable choice.** During a drag only software changes. When it ends DSP moves the chip only if that narrows the span by 1 dB or more, or keeps the span and lowers the RMS by 0.5 dB, because a chip step and a software change cannot land at the same instant. A position set by hand is held the same way.
- **Model error.** Where the chip differs from the model, the played curve differs from the target by that error; the plot shows the model.
- **Volume make-up.** DSP raises the pre-volume (§2) of the four SoC sources (`PC`, `PC_MUSIC`, `PC_VIDEO`, `PC_VOICE`) by the attenuation, rounded to whole 1.25 dB steps; the volume index and display stay as they are. Details:
  - The service forgets the value on restart, so DSP sets it whenever it connects. With a preset asking for six steps, the code was `0x0C` after a boot and one second after a service restart, against `0x12` with the software part off. **[OD9]**
  - The stock limit of +6 leaves two steps above the default of 4, so `recipes/dsp/` raises it to 24 (§4.7).
  - Order: when the attenuation shrinks or software goes off, the pre-volume drops first and the effect changes after; when it grows, the effect changes first and the pre-volume rises 0.25 s later, after the crossfade. The Harman car preset (−8.6 dB) moved the code from `0x12` to `0x0B` and back this way. **[OD9]**
  - Near full volume the chip runs out of steps and stops at `0x00`: with that preset, indices 30 to 40 all sent `0x00`, and index 10 returned to `0x0B`. **[OD9]** The top of the range is therefore flat with a software part in use, and the loudest setting is quieter by the attenuation.
- **Sources outside AudioFlinger** get no effect, so DSP gives them the chip setting with the smallest RMS residual. For the radio see §6.
- **Loudness stays outside the state.** It moves with every volume step (§1.3), so it is never part of the band list, the split, the `DSP` / `DSP+SW` state or a preset. The plot's overlay uses the chip attenuation after make-up, so it shrinks when software comes on: +12 dB with the chip alone and +7 dB with the Harman car preset's software part at one volume. **[OD9]**

### 4.4 Software effect

The unit's own effects cannot place filters at arbitrary frequencies: the AOSP `Equalizer` has five fixed bands, and `DynamicsProcessing` came after Android 8.1. DSP brings `libod9dsp.so`, a cascade of second-order sections followed by a stereo width stage (§4.8), with room for twelve user bands, the inverses of the two chip controls, the Air and Body section and the forty bands of the cabin correction (§5).

| Library version | Sections | Adds |
|---|---|---|
| 1 | 16 | sections and pre-gain (parameter 0) |
| 2 | 16 | width stage (parameter 2) |
| 3 | 24 | |
| 4 | 64 | crossfade on every change |

- **Installation.** `libod9dsp.so` goes into `/system/lib/soundfx/`, one of the Android 8.1 effect factory's directories, and is registered in `/system/etc/audio_effects.conf`; `/vendor`, a separate partition here, stays as shipped. `dumpsys media.audio_flinger` then lists `od9dsp` among the effect libraries. **[OD9]**
- **Attachment.** DSP's service creates the effect on session 0 (needs `MODIFY_AUDIO_SETTINGS`) and sets it from the saved state at boot (§4.5). With a software remainder, `dumpsys media.audio_flinger` shows one session 0 effect chain on the mixer output, and `DSP+SW` stops and restarts it. **[OD9]**
- **Parameters.** 0 sets the sections and pre-gain, 2 the width; 1 reads the library version and 3 the configured sample rate.
- **Processing.** Double-precision sections, rounded to 16 bits with dither. The processing loop, run as a test program on the unit, took 0.35 % of one of the four cores per section for 48 kHz stereo (9 % for 24 sections, 18 % for 48), twice that during a crossfade. **[OD9]** A host test gave the requested gain within 0.03 dB at two frequencies.
- **Crossfade (version 4).** A change of sections, pre-gain or width runs the new cascade unheard for 40 ms, so its start-up decays, then fades over 40 ms; leading sections that are the same keep their state. On and off are the same crossfade from or to the dry signal, after which AudioFlinger takes a disabled effect out of the chain. It is needed because a section's state belongs to its coefficients and its place: the app re-orders the sections whenever a chip control moves (the chip inverse joins or leaves the list), and in the host test a 60 Hz tone through three re-ordered sections left its steady output by 64 % of its amplitude with version 3, against 0.5 % with the crossfade. In a car, bass and treble steps with a software part in use thumped with version 3 and not with version 4. **[OD9]**

Whether the measured response matches the requested one has not been run. **[?]**

### 4.5 Sharing the chip with the stock app

DSP writes the chip only through the `IAudio` binder of `com.jancar.services`, so the service stays the only writer on the bus and restores the chip at boot and ACC-on (§2.1). For each position DSP sends a service value that the driver maps to it (§2.1); input gain stays at +11.25 dB. The stock app stays installed, and the app used last decides the sound:

- **DSP used last.** The service holds and restores DSP's values like any client's. The stock app's sliders and preset name keep their old positions, from its own preferences.
- **Stock app used last.** With no change events (§2.1), DSP reads bass and treble every one to two seconds. When they differ from what it set, DSP turns its software part off and takes the chip values as its state, as at first start; Air, Body and Stereo keep running, and the previous band list survives only as a saved preset.
- **Loudness, fade and balance** live in the service alone, so either app shows what the other set.

Restore at boot and ACC-on:

- **Chip part.** The service re-applies DSP's values itself (§2.1); DSP writes nothing at start.
- **Software part.** DSP keeps its state in device-protected storage. Its process is persistent, so it starts early in boot and applies the saved remainder once the service answers with the bass and treble the split expects; otherwise the stock app was used last and the rule above applies. Until then the chip part plays alone.
- **Afterwards.** DSP checks every one to two seconds that the effect is attached and recreates it after an audio server restart.

### 4.8 Air, Body and Stereo

Three effects follow the equaliser in software. Air is foobar2000's Noise Sharpening DSP (`foo_dsp_delta`), and Body and Stereo are the additions of a port of it. They act on each sample `x` and the previous one, `x_prev`, per channel:

| Effect | Formula | Range | Neutral |
|---|---|---|---|
| Air `a` | `y = x + a·(x − x_prev)` | −50 to 200 % | 0 % |
| Body `b` | `y += b·(x + x_prev)` | −50 to 75 % | 0 % |
| Stereo `w` | `M = (L + R)/2`, `S = (L − R)/2`, `L' = M + w·S`, `R' = M − w·S` | 0 to 200 % | 100 % |

Air and Body together are one two-tap filter, `y = (1 + a + b)·x + (b − a)·x_prev`, taking one section with `b0 = 1 + a + b`, `b1 = b − a`: gain `1 + 2b` at 0 Hz and `1 + 2a` at half the sample rate, with a gradual tilt and no corner frequency. Stereo scales only the side signal, so a mono downmix is unchanged and 0 % is mono.

- **Sample rate.** The formulas are per sample, so the curve depends on the rate. At 48 kHz, Air 40 % gives +2.6 dB at 10 kHz and +4.9 dB at 20 kHz; Body 25 % gives +3.5 dB up to 1 kHz, +2.5 dB at 10 kHz and +0.4 dB at 20 kHz. The plot uses the rate the effect reports, or the output rate with an older library.
- **Global settings.** Stored like loudness, outside the band list and presets; loading a preset or `Reset to flat` leaves them.
- **Clipping.** The software attenuation is the positive peak of the remainder and the Air and Body section together, over 20 Hz–20 kHz and at 0 Hz and half the sample rate, plus 0.2 dB; Stereo above 100 % adds `20·log10(w)`, the most it can give a one-channel signal. Alone, Air 40 % costs 5.3 dB, Body 75 % 8.2 dB and Stereo 200 % 6.0 dB.
- **`DSP` / `DSP+SW`.** A value away from neutral counts as a software part. `DSP+SW` turns the effects off with the rest of the software ("chip only, effects off"); `DSP`, a slider, a band edit or a preset load turns them back on.
- **Comparison and calibration.** `Flat (Hold)` bypasses them, and a calibration keeps them off through its check sweep so the correction does not contain them.
- **Older library.** Air and Body need only parameter 0 (version 1); Stereo needs version 2, and with an older library the width stays at 100 % and the slider is unavailable.

A host test of the library gave, for Air 40 % with Body 20 %, the impulse response 1.6, −0.2 (gain 1.4 at 0 Hz, 1.8 at half the sample rate), silence at half the sample rate for Air −50 % and at 0 Hz for Body −50 %, and for a left-only signal the outputs (0.5, 0.5), (1, 0) and (1.5, −0.5) at Stereo 0, 100 and 200 %. How the effects sound, and the width stage on a unit, have not been checked. **[?]**
