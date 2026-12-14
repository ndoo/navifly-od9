---
description: "DSP, a sound app for the Navifly OD9 and other JCAC10003 (AC8227L) head units with a TM2313 sound processor: parametric equaliser, presets, cabin calibration, a speaker phase check and a 0–50 volume scale."
---

# DSP sound app

**DSP** (`org.od9.dsp`, source in `apps/dsp/`) is a sound app for the Navifly OD9 that exposes the [sound processor](../../hardware/audio.md)'s controls, adds a parametric equaliser that uses software only for what the chip cannot do, and calibrates the cabin with a microphone. It is installed as a platform-signed priv-app through `recipes/dsp/`, with every vendor package left as shipped apart from a few constants in the service and the volume lines of its config files. It sets the chip through the stock service and adds its own audio effect for what the chip lacks. This page covers its use, build and install; how it splits a curve between chip and software, its effect library and the 0–50 volume scale are in [DSP app internals](internals.md), the microphone calibration in [Cabin calibration](calibration.md), and the speaker polarity check in [Speaker phase check](phase.md).

Tags as in [the index](../../index.md#confidence-tags); measurements on the tested OD9 running V1.1.80R6.

## Why use it

The chip has a bass control and a treble control at frequencies the board fixes, and the stock app's ten "equaliser" sliders reach only those two ([Stock sound settings app](../../software/audio.md#stock-sound-settings-app)). The stock volume moves in uneven steps of 2.5–5 dB below index 10 ([Volume table](../../software/audio.md#volume-table)). DSP gives a parametric equaliser that the chip realises first, presets fitted to listening research, a cabin correction measured with a microphone, and a 0–50 volume scale in single 1.25 dB chip steps. Owners content with the stock bass and treble can skip it. Installed as an ordinary app with `adb install`, without a package, DSP still offers the Tone page, the sound field and the presets; the Equaliser page, the software effects and the 0–50 volume need the recipe ([Install and update](#install-and-update)).

## Recipe

| Field | Value |
|---|---|
| Recipe directory | `recipes/dsp/`, with the app and effect library in `apps/dsp/` |
| Changes | adds `/system/priv-app/Dsp/Dsp.apk` and `/system/lib/soundfx/libod9dsp.so`; replaces `/system/etc/audio_effects.conf`, `/system/etc/ivi-config.ini`, `/system/etc/ivi-customer.ini` and the APK, odex and vdex of `/system/priv-app/ivi-services/` |
| Partitions written | `ANDROID`; on the unit, `volume_jancar.sh` also converts files in `/jancar/config` and `/data` |
| Build inputs | stock V1.1.80R6 `system.img`; the `apps/dsp` build image; the AOSP platform key pair; smali/baksmali 2.5.2 (downloaded and checked by hash) |
| Needs the unit during build | yes: `ivi-services.sh` compiles the odex on a unit running V1.1.80R6 |
| Plan file | `dsp.plan`; its host paths are relative to `recipes/dsp/` |
| Depends on / conflicts with | — / any other change to `ivi-services`, `audio_effects.conf` or the volume keys of the two ini files |
| Unit-side steps | `volume_jancar.sh <unit-ip> <backup-dir>` in place of `adb reboot recovery` at install ([0–50 volume](internals.md#050-volume)) |
| Revert | install a package with the stock service and config files, running `volume_jancar.sh --restore <unit-ip> <backup-dir>` in place of `adb reboot recovery` |
| Tested on | V1.1.80R6, the tested OD9, and a second OD9 in a car **[OD9]** |

## State and views

DSP keeps one state and draws everything from it: the **band list**, whose sum is the target curve, and the **split** of that curve into a chip setting (bass and treble positions) and a software remainder ([Split between chip and software](internals.md#split-between-chip-and-software)). Two views edit it:

- **Hardware**, the Tone page: bass, treble and loudness as the chip has them.
- **Parametric**, the Equaliser page: the band list and the plot, realised with the chip first and software for the remainder.

A band edit runs the split forwards. A move of the bass or treble position runs it backwards: DSP adds the change of the chip's response to the band list as a **chip band**, pinned to the frequency and shape of that control with a gain that follows the position, so the target again equals chip plus software and the forward split returns the position the user chose. The Equaliser page draws chip bands as squares, and changing a chip band's frequency, Q or type turns it into an ordinary band. The Tone page's buttons work the same way with a software part in use: the chip moves one step and the curve moves with it.

## Screens

The panel is 1280×480 and DSP hides the status bar to use all of it (a swipe down from the top shows the bar for a moment). Height is the scarce dimension, and the app is used by touch at arm's length, often at a glance. **[OD9]**

| Task | Steps |
|---|---|
| More or less bass or treble | Tone page, `+` or `−`; holding repeats. |
| Try a preset and compare | Presets page, tap the preset. `Flat (Hold)` compares with no processing; `Undo` then `Redo` switches between before and after. |
| Shape a curve and keep it | Equaliser page: `Add` or `Spread`, hold the plot to unlock it, drag the bands, `Save current…`. |
| Change a saved curve | Load it, edit it, `Save current…` (offers the preset's name). |
| More sparkle, warmth or width | Effects page: Air, Body or Stereo slider, or `+` / `−` beside it. |
| Move the sound to a seat | Sound field page: `Driver`, `Front seats`, `All seats` or `Rear seats`. |
| Correct the cabin | Calibration page, `Measure cabin`. |
| Check the speaker wiring | Calibration page, `Phase` (hold if there's a saved correction). |
| Go back after a mistake | `Undo` on any page, or `Reset to flat` on Tone and Equaliser. |
| See what is in use | The top row on every page. |

**Layout rules.** Each page has its picture (plot, pad or preset list) at full height on the side away from the driver and a 540 px column of controls between the picture and the page bar. A change to a screen is checked against these rules:

- **The picture stays put.** Equaliser, Tone and Effects share the plot and sit next to each other in the page bar; Presets and Sound field sit at the ends.
- **One grid.** Every page has five rows, so buttons are at least 72 px high, and controls in a row share column edges with the rows around them.
- **Words where a symbol is unclear.** Page bar entries and `Spread` carry a word under the icon; undo, redo, arrows, centre, add and delete stand alone. Text is 18 px or more, and a label stays on one line (`FREQ`, `Band 3/12`, `Flat (Hold)`).
- **Things keep their place.** A label that changes with the state changes in place without moving its neighbours.
- **The plot shows cause.** Shaded areas show what chip and software each contribute, and values that move by themselves, such as the loudness boost, are drawn apart from what the user set.
- **No level jumps.** Software attenuation is made up in the chip's volume, in the order that passes through the quieter state ([volume make-up](internals.md#split-between-chip-and-software)).
- **Few words.** Help text appears only when a control is unavailable for a reason that is not visible.

**Common elements:**

- **Page bar.** Presets, Equaliser, Tone, Effects, Sound field and Calibration in a vertical bar on the driver's side, each a Material icon with its name. The side comes from `persist.jancar.right.drive` (1 = right-hand drive), which the unit's phone-projection settings set; at 1 the tested OD9 shows the bar on the right. **[OD9]** DSP opens on Tone or Equaliser, whichever was used last.
- **State row.** The preset name (with `*` when the settings differ from it, or "Unsaved settings"), below it the parts in use ("chip only", "chip only, software off", "chip + SW", with "+ cal" while the cabin correction is on, "+ phase" while a channel is inverted, and the software attenuation in dB), and the `DSP` / `DSP+SW` button, `Flat (Hold)` and undo.
- **Plot.** The target is a white line. The chip's part (`DSP` in the legend) is shaded from 0 dB to the chip curve and the software's part (`SW`) from the chip curve to the target, so they stack where they add and overlap where software takes back a chip overshoot. Loudness is a third area above the target, its legend giving the boost at 20 Hz. A thin line shows the cabin correction while it is on, and another the target with Air and Body's tilt while they are in use.
- **`DSP` / `DSP+SW`.** ("DSP" here is the sound processor chip.) The label is `DSP` while the chip alone gives the target and becomes `DSP+SW` when an edit leaves a software remainder. Tapping `DSP+SW` saves the band list, keeps the chip positions, reduces the list to the two chip bands and turns the effect off; the state row reads "chip only, curve kept" and the button carries a restore mark. Tapping `DSP` restores the list unless a chip position or band was changed in between.
- **Hearing a change.** Changes apply at once. `Flat (Hold)` plays flat (chip at 0 dB, effect off) while held. Undo restores the state before the last change, preset load or calibration (a held step counts as one change) and then turns into redo, so two taps compare two settings.
- **First start changes nothing.** DSP reads bass and treble from the service and builds chip bands from them; the state row reads "Unsaved settings".
- **Faults.** Without the effect library the Equaliser page says so in place of the plot and the Tone page keeps working. With the service unreachable the state row says so and DSP changes nothing.

**Pages:**

- **Tone.** `−` and `+` around the value in dB for bass and treble, each with a bar of the 15 positions, then loudness, `Save current…` and `Reset to flat`. The plot shows the curve in use and, with loudness on, the predicted boost at the current volume ([Loudness](../../hardware/audio.md#loudness)).
- **Equaliser.** A numbered node per band, counted from the lowest frequency. The selected band's frequency, gain, Q and type sit in the controls with step buttons, under the band selector and the `Add`, `Delete` and `Spread` row; tapping a node selects it, and the arrows step through bands whose nodes overlap. The plot opens locked so a touch in a moving car cannot shift a band: holding it for Android's long-press time unlocks it, and holding again or 15 s without a touch locks it, with a corner label and dimmed nodes showing the state; the step buttons work either way. Dragging a node changes frequency and gain, with a label of both beside it. With no bands, a line explains `Add`.
- **Effects.** Air (treble sparkle), Body (warmth) and Stereo (width) ([Air, Body and Stereo](internals.md#air-body-and-stereo)), each a slider between `−` and `+` with the value in percent. Steps of 5 % catch on the neutral value and on Stereo 140 %. `Reset effects` returns all three to neutral. With a library lacking the width stage, Stereo is greyed out and says so.
- **Presets.** Tiles in two columns with name, kind and a small plot of the curve; tapping one loads it, and the one in use is highlighted. Built-in tiles are darker with an outline and their source and cannot be changed; holding a user tile offers `Rename` and `Delete`. Unsaved settings appear as a `Current` tile first. Loading a preset puts them aside without a question, and tapping `Current` brings them back; one such set is kept, with the app's state.
- **Sound field.** A fade and balance pad, arrows (1.25 dB per step) around a centre button, the four seat presets and the `Subwoofer output` switch (ID 52, see [Stock sound settings app](../../software/audio.md#stock-sound-settings-app)).
- **Calibration.** A strip above the plot names the stages (Setup, Noise, Sweep, Fit, Check) and marks the one running. The plot shows the measurement, the correction and the check measurement around 0 dB; the measured curve is faint where it failed the [measurement limits](calibration.md#microphone-handling) and took no part in the fit. The buttons are the microphone, `Measure cabin`, `Phase` beside it ([Speaker phase check](phase.md)), the `Correction` switch and `Delete`, which removes the stored correction after a question (undo reverses it). The run itself is a dialog over the dimmed page:
  1. The first screen says where to put the microphone and which microphone and input are in use; `Start` begins.
  2. Noise, sweep and check sweep each follow a count of three, with the step named while it runs.
  3. `Cancel` or the back key ends the run at any stage, leaving the stored correction and the sound as they were.
  4. A failed run keeps the dialog open with the reason (clipping, too little level above the noise, a volume that kept changing); a successful one ends on a tick with the number of bands stored and closes on a tap or after ten seconds.

**Band placement** on the Equaliser page:

- **`Add`.** While every band still has its given frequency and 0 dB, `Add` spaces them all evenly with the new one. Once a band has been changed, `Add` leaves the others and puts the new band on the third-octave frequency nearest the logarithmic centre of the widest gap (counting the gaps to 20 Hz and 20 kHz, the lowest of equal gaps), with a Q spanning half the gap.
- **Even spacing.** Equal logarithmic distances between 63 Hz and 16 kHz (100 Hz–10 kHz for two or three bands, 31.5 Hz–16 kHz from ten, 1 kHz for one), snapped to third-octave centres: five bands land on 63, 250, 1k, 4k and 16k, seven on 63, 160, 400, 1k, 2.5k, 6.3k and 16k, nine and ten on the octave series. A chip band keeps its frequency and takes the nearest slot.
- **`Spread`** applies the even spacing at any time. Bands keep their order, gain and type, peaking bands get the Q at which neighbours meet, and chip bands stay; undo takes it back.

On the tested OD9, `Add` three times on Flat gave 100 Hz, 1 kHz and 10 kHz; with the middle band dragged to 410 Hz, a fourth `Add` gave 2 kHz, and `Spread` then moved the four to 63 Hz, 400 Hz, 2.5 kHz and 16 kHz with their gains. **[OD9]**

## Presets

A preset holds the band list, or the bass and treble positions when saved from the Tone page with no software part. Loudness, fade, balance, Air, Body, Stereo and the cabin correction stay outside presets. **Flat** has no bands: chip at 0 dB, effect off. The other built-in presets are fitted to published listening research rather than music genres, and describe the sound at the seat only on top of a cabin correction ([Cabin calibration](calibration.md)).

| Preset | Curve | Source | Bands |
|---|---|---|---|
| Harman curve | preferred in-room response, all listeners | Olive, Welti and McMullin, AES Convention 135 (2013), paper 8994, as plotted in Toole, J. Audio Eng. Soc. 63(7/8), 2015, Fig. 14 | low shelf 105 Hz +6 dB Q 0.68, peak 8.55 kHz −2.5 dB Q 0.3, high shelf 16.7 kHz −4.5 dB Q 0.77 |
| Harman trained | the same study, trained listeners | as above | low shelf 135 Hz +4.5 dB Q 0.5, high shelf 5.1 kHz −7.5 dB Q 0.43, peak 12.9 kHz +2.5 dB Q 0.88 |
| Harman car | preferred in-car response | Olive and Welti (2009), as plotted in Toole 2015, Fig. 15 | low shelf 92 Hz +8.5 dB Q 0.7, high shelf 9.45 kHz −5.5 dB Q 0.38 |
| Room tilt | optimum curve for hi-fi listening rooms | Møller, Brüel & Kjær application note 17-197 (1974), Fig. 5 | low shelf 460 Hz +2 dB Q 0.47, high shelf 4.65 kHz −4 dB Q 0.39 |
| Low volume | difference between the 60 and 80 phon equal-loudness contours | ISO 226:2003 | low shelf 125 Hz +5.5 dB Q 0.38, high shelf 9.85 kHz +1.5 dB Q 1.02 |

The first four curves were read from the published figures to about ±0.5 dB and the fifth computed from the standard's formula, each then fitted with two or three bands at 48 kHz. **[?]**

The save dialog takes a free-text name, pre-filled with the user preset in use (so saving writes back to it) or with `Preset ` and the local date and time. Saving over another user preset asks first, built-in names are refused, and deleting the preset in use leaves the sound as it is.

## Build

`apps/dsp/` holds the app (Java, Android framework only) and the effect library (`jni/od9dsp.c`). `apps/dsp/Dockerfile` describes a build image (JDK, SDK platform 27, build tools, NDK), and `build.sh` compiles both and signs the APK with the platform key pair in `SIGN_KEY` and `SIGN_CERT`. `apps/dsp/test/run.sh` runs host tests of the filter maths, the split, the band fit, the calibration file parser, the sweep analysis and the library's processing.

```sh
docker build -t od9-dsp-build apps/dsp/
docker run --rm -v "$PWD":/work -v <keys-dir>:/keys:ro \
    -e SIGN_KEY=/keys/platform.pk8 -e SIGN_CERT=/keys/platform.x509.pem \
    -w /work/apps/dsp od9-dsp-build ./build.sh
recipes/dsp/stage.sh in/system.img
recipes/dsp/ivi-services.sh in/system.img <unit-ip> <keys-dir>/platform.x509.pem <keys-dir>/platform.key.pem
```

- **`stage.sh`** copies the APK and the library, writes the extended `audio_effects.conf`, and edits `/etc/ivi-config.ini` and `/etc/ivi-customer.ini` with `volume_conf.py` for the 0–50 volume below.
- **`ivi-services.sh`** deodexes `ivi-services` from the stock image with baksmali, changes the pre-volume limit in `AudioInfo.addBuildInPreVolume` from 6 to 24 and the master, call and ring volume ranges from 0–40 to 0–50 with their defaults moved to the matching levels (`ivi-services.diff`), rebuilds `classes.dex`, re-signs with the platform test key, aligns the APK and compiles the odex on a unit, as the [Wi-Fi country code picker](../wifi-country-picker.md#how-the-patch-is-built) recipe does.
- **Alignment.** The service loads `libJanCarIVI.so` from inside its APK, which needs the library stored uncompressed on a 4096-byte boundary; `tools/ota/zipalign.py` restores that after `sign_apk.py`. Unaligned, the service failed at every start with `UnsatisfiedLinkError` and DSP reported it unreachable. **[OD9]**
- Both scripts leave `recipes/dsp/dsp.plan` ready to use as `EDIT_PLAN` on its own in [Building and installing your own firmware package](../../guides/repacking.md). The firmware is signed with the public AOSP test keys ([Signing keys](../../software/keys-and-passwords.md#signing-keys)), so their platform key gives the app its signature permissions.
- To combine DSP with other recipes, add `dsp.plan` in [Choose modifications](../../guides/repacking.md#choose-modifications), which rewrites its host paths.

## Install and update

Install the package as in [Building and installing your own firmware package](../../guides/repacking.md), with `volume_jancar.sh` as its last step ([0–50 volume](internals.md#050-volume)). Installing and updating on the tested OD9 **[OD9]**:

- **Through the recipe**, DSP is a persistent priv-app: the system starts it at boot, its service runs in the foreground, the parametric view opens, and the Harman car preset sets bass +2 dB and treble −6 dB with −8.6 dB in software.
- **As an ordinary app** (`adb install`), the Tone page, the sound field and the presets work and the Equaliser page reports the library missing. Each bass and treble position sent its own byte (`0x60`–`0x6F`, `0x70`–`0x7F`), fade and balance moved one code per step, and loudness sent `0x40` and `0x44`.
- **An `adb install -r` update over the system copy** runs from the next boot: until then the persistent process keeps the `/system` code through `am force-stop` and kills. After that boot, each further `adb install -r` stops the process and the next start loads the new build.
- **An update loses the persistent flag.** The package manager listed it without `PERSISTENT`; it stayed stopped after an install until opened, and at boot it started from its boot receiver 25 s after the kernel, 12 s after the launcher.
- **Back into `/system`.** A system image whose copy has a higher version code replaces the `/data` update at boot (`reverting from /data/app … new version 4 better than installed 3`) and keeps the app's data; with the same version code the `/data` copy hides the system one until `pm uninstall org.od9.dsp` and a reboot.
