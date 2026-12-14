---
description: "How the DSP sound app for the Navifly OD9 splits an equaliser curve between the TM2313 chip and software, its audio effect library, how it shares the chip with the stock app, and its 0–50 volume scale."
---

# DSP app internals

This page explains how the [DSP sound app](index.md) works inside: how it divides a target curve between the [sound processor](../../hardware/audio.md) and its own software effect, what that effect library does, how DSP and the stock sound app share the chip, the Air, Body and Stereo effects, and the 0–50 volume scale the recipe installs.

Tags as in [the index](../../index.md#confidence-tags); measurements on the tested OD9 running V1.1.80R6.

## Split between chip and software

The primary output mix runs at 48 kHz with 16-bit samples. **[OD9]** A software boost needs the whole signal attenuated by its size, costing a bit per 6 dB; a software cut needs no attenuation, and the chip's analogue controls cost no bits. DSP splits the target in three steps:

1. **Chip model.** Bass as a peaking filter and treble as a high shelf at the reference circuit's frequency and Q ([Cabin calibration](calibration.md#steps), step 1), 15 gains each: 225 chip curves.
2. **Choice.** For each, the residual (target minus chip curve) over 20 Hz–20 kHz. DSP picks the smallest span around 0 dB (largest boost minus largest cut), then the smallest RMS. The span is the worst loss of resolution, since a software boost costs its size in attenuation and a software cut that the chip boosts back raises the quantization noise by the same amount.
3. **Remainder.** The effect runs the user's bands in series with the exact inverse of the chosen chip curve and attenuates by the residual's positive peak, plus what Air, Body and Stereo need ([Air, Body and Stereo](#air-body-and-stereo)).

Rules around it:

- **Bypass.** With the residual within ±0.5 dB everywhere, the effect is off.
- **Stable choice.** During a drag only software changes. When it ends DSP moves the chip only if that narrows the span by 1 dB or more, or keeps the span and lowers the RMS by 0.5 dB, because a chip step and a software change cannot land at the same instant. A position set by hand is held the same way.
- **Model error.** Where the chip differs from the model, the played curve differs from the target by that error; the plot shows the model.
- **Volume make-up.** DSP raises the [pre-volume](../../software/audio.md#pre-volume) of the four SoC sources (`PC`, `PC_MUSIC`, `PC_VIDEO`, `PC_VOICE`) by the attenuation, rounded to whole 1.25 dB steps; the volume index and display stay as they are. Details:
  - The service forgets the value on restart, so DSP sets it whenever it connects. With a preset asking for six steps, the code was `0x0C` after a boot and one second after a service restart, against `0x12` with the software part off. **[OD9]**
  - The stock limit of +6 leaves two steps above the default of 4, so `recipes/dsp/` raises it to 24 ([Build](index.md#build)).
  - Order: when the attenuation shrinks or software goes off, the pre-volume drops first and the effect changes after; when it grows, the effect changes first and the pre-volume rises 0.25 s later, after the crossfade. The Harman car preset (−8.6 dB) moved the code from `0x12` to `0x0B` and back this way. **[OD9]**
  - Near full volume the chip runs out of steps and stops at `0x00`: with that preset, indices 30 to 40 all sent `0x00`, and index 10 returned to `0x0B`. **[OD9]** The top of the range is therefore flat with a software part in use, and the loudest setting is quieter by the attenuation.
- **Sources outside AudioFlinger** get no effect, so DSP gives them the chip setting with the smallest RMS residual. For the radio see [Open questions](#open-questions).
- **Loudness stays outside the state.** It moves with every volume step ([Loudness](../../hardware/audio.md#loudness)), so it is never part of the band list, the split, the `DSP` / `DSP+SW` state or a preset. The plot's overlay uses the chip attenuation after make-up, so it shrinks when software comes on: +12 dB with the chip alone and +7 dB with the Harman car preset's software part at one volume. **[OD9]**

## Software effect

The unit's own effects cannot place filters at arbitrary frequencies: the AOSP `Equalizer` has five fixed bands, and `DynamicsProcessing` came after Android 8.1. DSP brings `libod9dsp.so`, a cascade of second-order sections followed by a stereo width stage ([Air, Body and Stereo](#air-body-and-stereo)) and a polarity switch per channel ([Speaker phase check](phase.md)), with room for twelve user bands, the inverses of the two chip controls, the Air and Body section and the forty bands of the cabin correction ([Cabin calibration](calibration.md)).

| Library version | Sections | Adds |
|---|---|---|
| 1 | 16 | sections and pre-gain (parameter 0) |
| 2 | 16 | width stage (parameter 2) |
| 3 | 24 | |
| 4 | 64 | crossfade on every change |
| 5 | 64 | polarity switch per channel (parameter 4) |

- **Installation.** `libod9dsp.so` goes into `/system/lib/soundfx/`, one of the Android 8.1 effect factory's directories, and is registered in `/system/etc/audio_effects.conf`; `/vendor`, a separate partition here, stays as shipped. `dumpsys media.audio_flinger` then lists `od9dsp` among the effect libraries. **[OD9]**
- **Attachment.** DSP's service creates the effect on session 0 (needs `MODIFY_AUDIO_SETTINGS`) and sets it from the saved state at boot ([below](#sharing-the-chip-with-the-stock-app)). With a software remainder, `dumpsys media.audio_flinger` shows one session 0 effect chain on the mixer output, and `DSP+SW` stops and restarts it. **[OD9]**
- **Parameters.** 0 sets the sections and pre-gain, 2 the width and 4 the channels to invert (a bit each, bit 0 for left); 1 reads the library version and 3 the configured sample rate.
- **Processing.** Double-precision sections, rounded to 16 bits with dither. The processing loop, run as a test program on the unit, took 0.35 % of one of the four cores per section for 48 kHz stereo (9 % for 24 sections, 18 % for 48), twice that during a crossfade. **[OD9]** A host test gave the requested gain within 0.03 dB at two frequencies.
- **Crossfade (version 4).** A change of sections, pre-gain or width runs the new cascade unheard for 40 ms, so its start-up decays, then fades over 40 ms; leading sections that are the same keep their state. On and off are the same crossfade from or to the dry signal, after which AudioFlinger takes a disabled effect out of the chain. It is needed because a section's state belongs to its coefficients and its place: the app re-orders the sections whenever a chip control moves (the chip inverse joins or leaves the list), and in the host test a 60 Hz tone through three re-ordered sections left its steady output by 64 % of its amplitude with version 3, against 0.5 % with the crossfade. In a car, bass and treble steps with a software part in use thumped with version 3 and not with version 4. **[OD9]**

Whether the measured response matches the requested one has not been run. **[?]**

## Sharing the chip with the stock app

DSP writes the chip only through the `IAudio` binder of `com.jancar.services`, so the service stays the only writer on the bus and restores the chip at boot and ACC-on ([Service state and IDs](../../software/audio.md#service-state-and-ids)). For each position DSP sends a service value that the driver maps to it ([Service state and IDs](../../software/audio.md#service-state-and-ids)); input gain stays at +11.25 dB. The stock app stays installed, and the app used last decides the sound:

- **DSP used last.** The service holds and restores DSP's values like any client's. The stock app's sliders and preset name keep their old positions, from its own preferences.
- **Stock app used last.** With no change events ([Service state and IDs](../../software/audio.md#service-state-and-ids)), DSP reads bass and treble every one to two seconds. When they differ from what it set, DSP turns its software part off and takes the chip values as its state, as at first start; Air, Body and Stereo keep running, and the previous band list survives only as a saved preset.
- **Loudness, fade and balance** live in the service alone, so either app shows what the other set.

Restore at boot and ACC-on:

- **Chip part.** The service re-applies DSP's values itself ([Service state and IDs](../../software/audio.md#service-state-and-ids)); DSP writes nothing at start.
- **Software part.** DSP keeps its state in device-protected storage. Its process is persistent, so it starts early in boot and applies the saved remainder once the service answers with the bass and treble the split expects; otherwise the stock app was used last and the rule above applies. Until then the chip part plays alone.
- **Afterwards.** DSP checks every one to two seconds that the effect is attached and recreates it after an audio server restart.

## Air, Body and Stereo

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

## 0–50 volume

The recipe gives the master, call and ring volumes single chip steps, since they share one [table](../../software/audio.md#volume-table): index 0 mutes (volume code 63) and index *n* is code 50 − *n*, so every index above 0 is one 1.25 dB step from −61.25 dB at 1 to 0 dB at 50. The stock table's quietest step is code 51, two codes below index 1 here. Codes 52–62 are left out: the stock table never uses them, and in a car with the tested OD9 every code down to 62 was audible but the quietest level in practical use was about code 43, index 7 here. **[OD9]** A stock index maps to the 0–50 index with the same chip code, 50 minus its table entry, and stock index 1 becomes 1: the defaults become 28 for the master and ring volumes and 34 for calls, and the stock maximum 40 becomes 50. `volume_conf.py` applies this to each file that holds a volume:

- `config` writes the 51-entry `BD37534VolumeCurve` into `ivi-config.ini`.
- `customer` maps `DefaultVolumeMaster`, `MaxSafeVolume`, `MinSafeVolume` and, where present, `DefaultVolumeBluetooth` in `ivi-customer.ini`.
- `prefs` maps the saved master, call and ring volumes (keys `10`, `12`, `13`) in the service's `Audio.xml`.

The package carries the `/etc` copies. A unit reads its `/jancar/config` copies first and keeps its saved volumes in `/data/user_de/0/com.jancar.services/shared_prefs/Audio.xml`, which the running service rewrites from memory on every change. `volume_jancar.sh` converts all three on the unit in the last step of the install: after the package is pushed and `/cache/recovery/command` is written as in [Building and installing your own firmware package](../../guides/repacking.md), it runs in place of `adb reboot recovery`. It saves the unit's files to the backup directory and converts each file that is still on the 40-step scale. It pauses the service while it writes and checks them, so that the service cannot save its old values over them, and resumes the service before it reboots into recovery, because a unit whose service stayed paused across the reboot was reset by the MCU and did not install the package **[OD9]**:

```sh
recipes/dsp/volume_jancar.sh <unit-ip> <backup-dir>
```

The vendor's volume screens follow the service **[JC]**:

- The volume pages of the audio settings app and of Settings take each slider's maximum from the service, and their Reset buttons set the service's defaults.
- The boot volume range dialogs in both apps take their maximum from the master volume and write `MinSafeVolume` and `MaxSafeVolume` into `/jancar/config/ivi-customer.ini`, so the values they store are on the scale of the running service.
- The factory menu's master volume adjustment writes `MasterVolumeAdjust` (0–121) into the same file, and no code in the service reads that key.

Two vendor mechanisms can replace the converted files **[JC]**. A config import from the factory menu and the USB `AutoUpdate` copy files into `/jancar/config`, which brings the stock curve back, and `ivi-config-append.txt` or `ivi-customer-append.txt` in `/jancar/config/config_append/` override single keys. `volume_jancar.sh` refuses a unit whose append files set a volume key. Run again after an import, without a recovery command, it converts the config files and reboots normally. It leaves the saved volumes alone when the installed service is the 0–50 build (the `classes.dex` hash in `ivi-services.sh`), since that service already saves on the 0–50 scale, and it stops without a reboot when no file needs converting.

With the recipe on the tested OD9 **[OD9]**:

- Each master index from 1 to 50 set its own chip code, one code apart and below 50 − *n* by the source's pre-volume: with the DSP correction loaded, Music sat 13 codes lower, so indices 37–50 gave code 0 for Music, and the radio sat 6 codes lower. Indices above 50 were refused, the volume keys stopped at 50, and stepping down to index 0 ramped the chip to `0x3F`.
- After a cold boot the master volume was 28, and at 28 the radio gave `0x10`, as stock index 10 did. The volume bar showed 0–50.
- In a car with a second OD9, the steps from 1 to 50 sounded even and the boot volume 28 matched the stock default by ear.
- A build with a 0–63 range showed that range on the sliders of the volume page and in the boot volume range dialog, and its Reset set the service's defaults for the master and call volumes.
- `volume_jancar.sh` converted the `/jancar/config` files during an install and stopped without a reboot when run again on the converted unit. On a unit with the 40-step patched service it also converted the saved volumes, and the MCU reset the unit when the service was still paused at the reboot into recovery; the package was not installed and `/system` was unchanged.

The level during a call **[?]** and the conversion of saved volumes on a unit with the stock service **[?]** were not run on a unit.

Without the curve the service falls back to the built-in table, whose entries after index 40 are zeros, so indices 41–50 of all three volumes play at full volume. A stock service would read `DefaultVolumeMaster=28` as its own index 28 (code 8, 17.5 dB louder than its default) and saved values above 40 outside its range **[?]**. Going back to the stock service therefore restores the backup in the same step of its install, with `volume_jancar.sh --restore <unit-ip> <backup-dir>`. DSP reads the range from the service and computes its loudness overlay from code 50 − *n* when the range is 0–50.

## Speaker phase check

With the fader at one end, the [speaker phase check](phase.md) plays a 50–120 Hz sweep through that pair with both channels alike and then with one inverted, and takes the louder setting as the in-phase one. The inversion is written into the test signal and the correction is held off during a run, so the check works with any effect library; only the correction needs library version 5. The [sound processor](../../hardware/audio.md#what-the-chip-offers) has no polarity control and the effect sees only a left and a right channel, so only left against right can be corrected. The choices below come from runs in a car with front speakers only. **[OD9]**

- **Band.** The setting with both channels alike was 8.9 dB louder than the one with one inverted at 50–80 Hz, 6.3 dB at 80–120 Hz, 2.7 dB at 120–180 Hz and 1.0 dB at 180–250 Hz. Above 120 Hz the door speakers reach the dash with different phase and carry most of the energy, so a 50–250 Hz sweep gave 3.5 dB in total against 7.8 dB for 50–120 Hz.
- **Recording start.** The built-in microphone began recording 160–220 ms after playback had started, so the sweeps arrived earlier in the recording than they were written into the signal. The check leaves 0.6 s of silence before the first sweep and searches the delay from the start of that silence.
- **Impulse responses.** Two repeated wideband recordings of the same pair gave different signs for the first arrival in the bass, while the level comparison held.
- **Speaker to rewire.** When one side disagrees, each side plays alone at full front, full rear and with the fader six steps towards the rear, and the speaker marked is on the side where front and rear add up least. With the rear a metre or more further from the microphone this can be the correctly wired speaker; swapping it still brings the pair into phase. **[?]**
- **Summed subwoofer feed.** With `Subwoofer output` on, a sweep plays twice with the output switched in between; when the difference of the two is 10 dB weaker with one channel inverted, the feed is a sum and the app advises rewiring instead of the correction.

## Open questions

- With the vendor radio app open (no aerial), the app had an active track on the primary mixer output, the one holding the effect, and the chip stayed on input 1 at the same volume code. **[OD9]** Whether Bluetooth audio, CarPlay and Android Auto take the same path and get the volume make-up is not measured. **[?]**
- How the [speaker phase check](phase.md) reads a car with four speakers or a subwoofer, and a way to compare front with rear speakers. **[?]**
- When the persistent app starts during boot, the gap before the effect is applied, and the boot-time cost against the [boot timeline](../../software/boot-time.md). **[?]**
