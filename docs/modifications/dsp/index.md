---
description: "DSP, a sound app for the Navifly OD9 and other JCAC10003 (AC8227L) head units with a TM2313 sound processor: parametric equaliser, presets, cabin calibration and a speaker phase check, with what it needs and how to build, install and remove it."
---

# DSP sound app

This page is for drivers who want better sound from the head unit than its bass and treble controls give: it describes what the **DSP** app does, what it needs, and how to build, install, check and remove it. DSP (`org.od9.dsp`, source in `apps/dsp/`) shows the controls of the unit's sound chip, adds a parametric equaliser and presets, and measures the cabin with a microphone. Developers will find how it divides the work between the chip and software in [DSP app internals](internals.md).

The unit has a PT2313-class sound processor, which the firmware calls TM2313 ([Sound processor](../../hardware/audio.md)). The measurements on this page were taken on the tested OD9 running V1.1.80R6.

## What it changes

The TM2313 has a bass control and a treble control at frequencies the board fixes, and the ten "equaliser" sliders of the stock app reach only those two ([Audio software](../../software/audio.md#stock-sound-settings-app)). DSP adds the following on top **[src]**:

- **A parametric equaliser** of up to twelve bands. The chip realises as much of the curve as its two controls can, and a software effect adds the remainder.
- **Presets** fitted to published listening research, and your own saved curves.
- **Air, Body and Stereo**, three software effects for treble sparkle, warmth and width.
- **A cabin correction** measured with a microphone at your seat ([Cabin calibration with a microphone](calibration.md)).
- **A speaker phase check** with the unit's built-in microphone ([Speaker phase check](phase.md)).
- **Fade, balance, loudness and the subwoofer output** as the chip and the board have them.

Installed through `recipes/dsp/`, the package also carries [a 0–50 volume scale](volume-scale.md) in single 1.25 dB steps. The stock sound app stays installed, and the app used last decides the sound.

The recipe writes the `ANDROID` (system) partition and nothing else in the package **[src]**:

| Change | Files |
|---|---|
| Added | `/system/priv-app/Dsp/Dsp.apk` with its odex and vdex, `/system/lib/soundfx/libod9dsp.so` |
| Replaced | `/system/etc/audio_effects.conf`, `/system/etc/qb_list.xml`, `/system/etc/ivi-config.ini`, `/system/etc/ivi-customer.ini`, and the APK, odex and vdex of `/system/priv-app/ivi-services/` |
| Converted on the unit | the volume settings in `/jancar/config` and `/data`, by `recipes/dsp/volume_jancar.sh` |

### Finding your way

The panel is 1280×480 and DSP hides the status bar to use all of it; a swipe down from the top shows the bar for a moment. **[OD9]** Six pages sit in a vertical bar on the driver's side: Presets, Equaliser, Tone, Effects, Sound field and Calibration. **[src]**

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

### On every page

These elements are the same on all six pages **[src]**:

- **Page bar.** Each page has a Material icon with its name. The bar's side comes from the property `persist.jancar.right.drive` (1 = right-hand drive), which the unit's phone-projection settings set; at 1 the tested OD9 shows the bar on the right. **[OD9]** DSP opens on Tone or Equaliser, whichever was used last.
- **State row.** The first line is the preset name, with `*` when the settings differ from it, or "Unsaved settings". The second line names the parts in use: "chip only", "chip only, software off" or "chip + SW", with "+ cal" while the cabin correction is on, "+ phase" while a channel is inverted, and the software attenuation in dB. The row also holds the `DSP` / `DSP+SW` button, `Flat (Hold)` and undo.
- **Plot.** The target curve is a white line. The chip's part (`DSP` in the legend, where "DSP" means the sound processor chip) is shaded from 0 dB to the chip curve, and the software's part (`SW`) from the chip curve to the target. Loudness is a third area above the target, with the boost at 20 Hz in its legend. A thin line shows the cabin correction while it is on, and another the target with the tilt of Air and Body while they are in use.
- **`DSP` / `DSP+SW`.** The label is `DSP` while the chip alone gives the target and becomes `DSP+SW` when an edit leaves a software remainder. Tapping `DSP+SW` saves the band list, keeps the chip positions and turns the software off; the state row reads "chip only, curve kept" and the button carries a restore mark. Tapping `DSP` restores the list unless a chip position or band was changed in between.
- **Hearing a change.** Changes apply at once. `Flat (Hold)` plays flat (chip at 0 dB, effect off) while held. Undo restores the state before the last change, preset load or calibration, with a held step counting as one change, and then turns into redo, so two taps compare two settings.
- **First start.** DSP reads bass and treble from the unit and shows them, the state row reads "Unsaved settings", and the sound stays as it was.
- **Faults.** Without the effect library the Equaliser page says so in place of the plot and the Tone page keeps working. With the vendor audio service unreachable the state row says so and DSP changes nothing.

### Pages

Each page has its picture (plot, pad or preset list) at full height on the side away from the driver, and a column of controls between the picture and the page bar **[src]**:

- **Tone.** `−` and `+` around the value in dB for bass and treble, each with a bar of the 15 positions, then loudness, `Save current…` and `Reset to flat`. The plot shows the curve in use and, with loudness on, the predicted boost at the current volume ([Loudness](../../hardware/audio.md#loudness)).
- **Equaliser.** Each band is a numbered node, counted from the lowest frequency; chip bands, which stand for the bass and treble controls, are drawn as squares. The selected band's frequency, gain, Q and type sit in the controls with step buttons, under the band selector and the `Add`, `Delete` and `Spread` row. Tapping a node selects it, and the arrows step through bands whose nodes overlap.
- **Equaliser plot lock.** The plot opens locked so that a touch in a moving car cannot shift a band. Holding it for Android's long-press time unlocks it, and holding again or 15 s without a touch locks it, with a corner label and dimmed nodes showing the state. Dragging a node changes frequency and gain, with a label of both beside it, and the step buttons work in either state.
- **Effects.** Air (treble sparkle), Body (warmth) and Stereo (width), each a slider between `−` and `+` with the value in percent. Steps of 5 % catch on the neutral value and on Stereo 140 %, and `Reset effects` returns all three to neutral. With an effect library that lacks the width stage, Stereo is greyed out and says so.
- **Presets.** Tiles in two columns with name, kind and a small plot of the curve; tapping one loads it, and the one in use is highlighted. Built-in tiles are darker with an outline and their source and cannot be changed, while holding a user tile offers `Rename` and `Delete`. Unsaved settings appear as a `Current` tile first: loading a preset puts them aside without a question, and tapping `Current` brings them back.
- **Sound field.** A fade and balance pad, arrows (1.25 dB per step) around a centre button, the four seat presets and the `Subwoofer output` switch, which is the "Bass" switch of the stock app ([Audio software](../../software/audio.md#stock-sound-settings-app)).
- **Calibration.** A strip above the plot names the stages (Setup, Noise, Sweep, Fit, Check) and marks the one running. The buttons are the microphone, `Measure cabin`, `Phase`, the `Correction` switch and `Delete`, which removes the stored correction after a question; undo reverses it. [Cabin calibration with a microphone](calibration.md) and [Speaker phase check](phase.md) describe the two runs.

### Placing bands

`Add` and `Spread` on the Equaliser page place bands for you **[src]**:

- **`Add`.** While every band still has its given frequency and 0 dB, `Add` spaces them all evenly with the new one. Once a band has been changed, `Add` leaves the others and puts the new band on the third-octave frequency nearest the logarithmic centre of the widest gap, with a Q spanning half the gap. The gaps to 20 Hz and 20 kHz count, and the lowest of equal gaps wins.
- **Even spacing.** Bands sit at equal logarithmic distances between 63 Hz and 16 kHz (100 Hz–10 kHz for two or three bands, 31.5 Hz–16 kHz from ten, 1 kHz for one), snapped to third-octave centres. Five bands land on 63, 250, 1k, 4k and 16k, seven on 63, 160, 400, 1k, 2.5k, 6.3k and 16k, and nine and ten on the octave series. A chip band keeps its frequency and takes the nearest slot.
- **`Spread`** applies the even spacing at any time. Bands keep their order, gain and type, peaking bands get the Q at which neighbours meet, and chip bands stay; undo takes it back.

On the tested OD9, `Add` three times on Flat gave 100 Hz, 1 kHz and 10 kHz. With the middle band dragged to 410 Hz, a fourth `Add` gave 2 kHz, and `Spread` then moved the four to 63 Hz, 400 Hz, 2.5 kHz and 16 kHz with their gains. **[OD9]**

### Presets

A preset holds the band list, or the bass and treble positions when saved from the Tone page with no software part. Loudness, fade, balance, Air, Body, Stereo and the cabin correction stay outside presets. **Flat** has no bands: chip at 0 dB, effect off. The other built-in presets follow published listening research instead of music genres, and they describe the sound at the seat only on top of a cabin correction. **[src]**

| Preset | Curve | Source | Bands |
|---|---|---|---|
| Harman curve | preferred in-room response, all listeners | Olive, Welti and McMullin, AES Convention 135 (2013), paper 8994, as plotted in Toole, J. Audio Eng. Soc. 63(7/8), 2015, Fig. 14 | low shelf 105 Hz +6 dB Q 0.68, peak 8.55 kHz −2.5 dB Q 0.3, high shelf 16.7 kHz −4.5 dB Q 0.77 |
| Harman trained | the same study, trained listeners | as above | low shelf 135 Hz +4.5 dB Q 0.5, high shelf 5.1 kHz −7.5 dB Q 0.43, peak 12.9 kHz +2.5 dB Q 0.88 |
| Harman car | preferred in-car response | Olive and Welti (2009), as plotted in Toole 2015, Fig. 15 | low shelf 92 Hz +8.5 dB Q 0.7, high shelf 9.45 kHz −5.5 dB Q 0.38 |
| Room tilt | optimum curve for hi-fi listening rooms | Møller, Brüel & Kjær application note 17-197 (1974), Fig. 5 | low shelf 460 Hz +2 dB Q 0.47, high shelf 4.65 kHz −4 dB Q 0.39 |
| Low volume | difference between the 60 and 80 phon equal-loudness contours | ISO 226:2003 | low shelf 125 Hz +5.5 dB Q 0.38, high shelf 9.85 kHz +1.5 dB Q 1.02 |

The first four curves were read from the published figures to about ±0.5 dB and the fifth computed from the standard's formula, each then fitted with two or three bands at 48 kHz. **[?]**

The save dialog takes a free-text name. It is pre-filled with the user preset in use, so that saving writes back to it, or with `Preset ` and the local date and time. Saving over another user preset asks first, built-in names are refused, and deleting the preset in use leaves the sound as it is. **[src]**

## Which units it applies to

The recipe is built for the stock V1.1.80R6 system image and for units whose vendor audio service drives a TM2313: `recipes/dsp/ivi-services.sh` patches that build's `ivi-services`, and the volume files it converts hold the TM2313 volume table. **[src]** [Sound processor](../../hardware/audio.md#identification) shows how to confirm the chip on your unit.

It was installed on the tested OD9 and on a second OD9 in a car, both on V1.1.80R6. **[OD9]** Owners content with the stock bass and treble can skip it.

## What it needs

A full install is a firmware package, so it needs everything [Building your own package](../../guides/repacking.md) asks for, plus the following **[src]**:

- the stock V1.1.80R6 `system.img`;
- the `apps/dsp` build image (JDK, SDK platform 27, build tools, NDK), described by `apps/dsp/Dockerfile`;
- the AOSP platform key pair, because the firmware is signed with the public AOSP test keys ([Keys and passwords](../../software/keys-and-passwords.md#signing-keys)) and the platform key gives the app its signature permissions;
- root in the `od9-tools` container started with `--privileged`, which `stage.sh` and `ivi-services.sh` need to run the stock `dex2oat` under `qemu-arm` for the odex files;
- smali and baksmali 2.5.2, which `ivi-services.sh` downloads and checks by hash;
- an empty directory for the backup of the unit's volume settings, which the way back needs.

The recipe conflicts with any other change to `ivi-services`, to `audio_effects.conf` or to the volume keys of `ivi-config.ini` and `ivi-customer.ini`.

Without a package, DSP installs as an ordinary app with `adb install`. In that form the Tone page, the sound field and the presets work, and the Equaliser page, the software effects and the 0–50 volume are missing. **[OD9]**

## Build

`apps/dsp/` holds the app (Java, Android framework only) and the effect library (`jni/od9dsp.c`). `build.sh` compiles both and signs the APK with the platform key pair named in `SIGN_KEY` and `SIGN_CERT`, and `apps/dsp/test/run.sh` runs host tests of the filter maths, the split, the band fit, the calibration file parser, the sweep analysis and the library's processing. **[src]**

1. Build the image, the app and the library from the top of the repository:

   ```sh
   docker build -t od9-dsp-build apps/dsp/
   docker run --rm -v "$PWD":/work -v <keys-dir>:/keys:ro \
       -e SIGN_KEY=/keys/platform.pk8 -e SIGN_CERT=/keys/platform.x509.pem \
       -w /work/apps/dsp od9-dsp-build ./build.sh
   ```

   The APK and `libod9dsp.so` are then in `apps/dsp/out/`.

2. Stage the files of the package:

   ```sh
   recipes/dsp/stage.sh in/system.img
   ```

   `stage.sh` copies the APK and the library, compiles the APK to odex and vdex with the system image's own `dex2oat` run under `qemu-arm` (`tools/ota/dex2oat_host.sh`, `speed` filter), writes the extended `audio_effects.conf`, adds DSP to the quick-boot whitelist in `qb_list.xml`, and edits the two ini files for the [0–50 volume scale](volume-scale.md).

3. Build the patched audio service:

   ```sh
   recipes/dsp/ivi-services.sh in/system.img <keys-dir>/platform.x509.pem <keys-dir>/platform.key.pem
   ```

   The script rebuilds `ivi-services` with a wider pre-volume range and the 0–50 volume range (`ivi-services.diff`), as [How the update packages are built](../../software/packages.md#replacing-a-system-app) describes for any system app.

Both scripts leave `recipes/dsp/dsp.plan` ready to use as `EDIT_PLAN` on its own. To combine DSP with other recipes, add `dsp.plan` in the step of [Building your own package](../../guides/repacking.md) that chooses modifications, which rewrites its host paths.

## Install

1. Build the package with `dsp.plan`, push it and write the recovery command as [Building your own package](../../guides/repacking.md) describes, and stop before `adb reboot recovery`.
2. Run the volume conversion in place of that reboot. It saves the unit's volume settings to the backup directory, converts them and reboots into recovery ([A 0–50 volume scale](volume-scale.md#install)):

   ```sh
   recipes/dsp/volume_jancar.sh <unit-ip> <backup-dir>
   ```

3. Wait for the install to finish and the unit to boot. DSP is in the launcher, and the volume bar shows 0–50.

Keep the backup directory: the way back needs it.

To update only the app later, `adb install -r` the new APK over the system copy. On the tested OD9 the update ran from the next boot, because the persistent process kept the `/system` code until then; after that boot, each further `adb install -r` stopped the process and the next start loaded the new build. **[OD9]**

## Check the result

After an install through the recipe, the tested OD9 showed the following **[OD9]**:

- DSP runs as a persistent priv-app: the system starts it at boot and its service runs in the foreground.
- The Equaliser page opens with its plot, and `adb shell dumpsys media.audio_flinger` lists `od9dsp` among the effect libraries.
- Loading the Harman car preset sets bass +2 dB and treble −6 dB with −8.6 dB in software, and the state row reads "chip + SW".
- The volume bar runs from 0 to 50.

Installed as an ordinary app, the Equaliser page reports the library missing and the other pages work.

## Undo

Going back takes a package with the stock audio service and config files, and the backup of the volume settings **[src]**:

1. Build and push a package without `dsp.plan`, and write the recovery command.
2. In place of `adb reboot recovery`, restore the saved volume settings, which also reboots into recovery:

   ```sh
   recipes/dsp/volume_jancar.sh --restore <unit-ip> <backup-dir>
   ```

[A 0–50 volume scale](volume-scale.md#undo) explains why the two must happen in one step. To remove only an `adb install -r` update and return to the system copy, run `adb shell pm uninstall org.od9.dsp` and reboot.

## Measurements

All of these were observed on the tested OD9 running V1.1.80R6 **[OD9]**:

- **As an ordinary app**, each bass and treble position sent its own byte to the chip (`0x60`–`0x6F`, `0x70`–`0x7F`), fade and balance moved one code per step, and loudness sent `0x40` and `0x44`.
- **An update loses the persistent flag.** The package manager listed the updated app without `PERSISTENT`. It stayed stopped after an install until opened, and at boot it started from its boot receiver 25 s after the kernel, 12 s after the launcher. Without the flag, the vendor software stops the app 6 s after ignition off, also when `qb_list.xml` lists it, and the volume make-up then stays without the effect ([DSP app internals](internals.md#sharing-the-chip-with-the-stock-app)). **[code]** The copy that the package installs in `/system` keeps the flag.
- **A system copy with a higher version code replaces the update.** At boot the package manager logged `reverting from /data/app` with the two version codes and kept the app's data. With the same version code the `/data` copy hides the system one until it is uninstalled.
- **Alignment of the service APK.** With the service's native library stored unaligned in its APK, the service failed at every start with `UnsatisfiedLinkError` and DSP reported it unreachable; `ivi-services.sh` aligns it ([How the update packages are built](../../software/packages.md#replacing-a-system-app)).

The measurements of the split, the effect library and the volume make-up are in [DSP app internals](internals.md), those of the volume scale in [A 0–50 volume scale](volume-scale.md).

The DSP app's `Dsp.odex` compiled under `qemu-arm` with the `speed` filter was mapped by the running app after a package install, and `dumpsys package dexopt` reported it as `kOatUpToDate`. **[OD9]**

## Not tested

- How Air, Body and Stereo sound, and the width stage on a unit. **[?]**
- Whether the response played through the effect matches the requested curve, compared by numbers. **[?]**
- Whether Bluetooth audio, CarPlay and Android Auto pass through the effect. **[?]**
- A unit on a build other than V1.1.80R6, and a unit with a different sound chip. **[?]**
- Whether the quick-boot entry and the app's power-off handling keep the sound unchanged over a long ignition-off in the car. **[?]**
- Whether the compiled odex files change the DSP app's start time or the unit's boot time. **[?]**

## How it works

DSP keeps one target curve and splits it: the chip's bass and treble controls take the part they can realise without costing resolution, and a software effect in the Android audio mixer adds the remainder and makes up its attenuation in the chip's volume. It sets the chip only through the vendor audio service, so that service stays the only writer on the bus. [DSP app internals](internals.md) describes the split, the effect library, how DSP shares the chip with the stock app and the rules its screens follow.
