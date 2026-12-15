---
description: "Measuring a car cabin with a USB or XLR microphone on the Navifly OD9 (JCAC10003) and fitting a correction in the DSP sound app: what you need, the steps, what the app does with the measurement, and the supported microphones with their response data."
---

# Cabin calibration with a microphone

This page is for drivers who want the [DSP sound app](index.md) to correct the sound for their seat: it lists what a calibration needs, the steps on the Calibration page, what the app does with the measurement, and which microphones it knows. A calibration measures the cabin at one seat and fits bands that bring the response there to flat. The result, the cabin correction, is stored apart from the presets, and presets and the other pages shape the sound on top of it.

The correction runs only in software. The sound chip follows your own curve alone, the `DSP` button turns the correction off with the rest of the software part, and a source that bypasses Android's mixer gets none ([DSP app internals](internals.md#split-between-chip-and-software)). **[src]** The measurements on this page were taken on the tested OD9 running V1.1.80R6.

## What you need

- **The full install.** The correction needs the effect library, which comes with the package of the [DSP sound app](index.md#install). **[src]**
- **A microphone.** DSP records from a USB microphone, or from an XLR microphone through a USB audio class interface, and uses the built-in microphone when no USB input is connected. **[src]** [Microphones](#microphones) lists the ones with built-in response data.
- **A calibration file**, where the microphone has one for its serial number. The browser lists `.txt`, `.cal` and `.frd` files on internal and USB storage. **[src]**
- **Speakers in phase.** Run the [speaker phase check](phase.md) first with the `Phase` button beside `Measure cabin`. When it corrects a left/right mismatch, the cabin response changes, so a cabin correction stored before that should be measured again.
- **A quiet cabin**, with the doors closed and the engine off, since the sweep must stand 10 dB or more above the noise to count.

USB audio class devices reach Android's recorder on this unit: the kernel has `CONFIG_SND_USB_AUDIO=y` and the audio policy routes `USB Device In` through `audio.usb.ac8227l.so`. A RØDE AI-1 on the front USB-A port enumerated as ALSA card 2 with capture and playback, and a full calibration ran in a car through a USB interface with an SM7B. **[OD9]** DSP sets the devices explicitly, the built-in output for playback and the USB input for recording. **[src]**

## Steps

1. Open the Calibration page and tap the microphone button. Choose your microphone from the list, `Calibration file` to load a file, or no correction.
2. Set a comfortable volume and place the microphone where your head is. A calibration belongs to that one position, and a new run replaces it.
3. Tap `Measure cabin`. A dialog over the dimmed page says where to put the microphone and which microphone and input are in use; `Start` begins.
4. Keep quiet while the noise recording, the sweep and the check sweep run. Each follows a count of three, with the step named while it runs, and the strip above the plot marks the stage (Setup, Noise, Sweep, Fit, Check).
5. A successful run ends on a tick with the number of bands stored and closes on a tap or after ten seconds. The `Correction` switch is on, and the state row shows "+ cal".

`Cancel` or the back key ends the run at any stage and leaves the stored correction and the sound as they were. A failed run keeps the dialog open with the reason: clipping, too little level above the noise, or a volume that kept changing. **[src]**

Afterwards the plot shows the measurement, the correction and the check measurement around 0 dB. The measured curve is faint where it failed the [measurement limits](#microphone-handling) and took no part in the fit. Undo brings back the previous correction, and `Delete` removes the stored one after a question. **[src]**

## What the app does

The run has four stages after the setup **[src]**:

1. **Cabin measurement.** DSP switches loudness off for the run, because its boost depends on the volume ([Loudness](../../hardware/audio.md#loudness)), sets the chip to 0 dB with the effect off, records the background noise, then plays and records one log sweep. The recording is smoothed over a window that widens with frequency (1/6 octave to 200 Hz, 1/3 octave from 500 Hz to 2 kHz, one octave from 4 kHz), since the treble at a single point changes within centimetres, and the microphone's response is removed.
2. **Correction.** The target is the full difference between flat and the measurement, limited to +3 dB of boost and −12 dB of cut, and 0 dB where the measurement failed the limits. A dip narrower than a third of an octave gets no boost. The low boost limit and the dip rule keep the correction from filling cancellations that hold only at the microphone.
3. **Band fit.** Up to forty peaking bands are placed, each at the largest remaining error until none exceeds 0.25 dB, with gains in 0.1 dB steps and Q limited by frequency (6 below 500 Hz, 4.3 below 2 kHz, 3 above). A last pass moves each band in gain, frequency and Q against the others.
4. **Check and store.** A second sweep plays through the fitted bands alone, with the chip at 0 dB and loudness, Air, Body and Stereo off, and is shown against 0 dB. DSP stores the bands with the microphone's name and the time and switches the correction on.

DSP also stores the measured response and the check, so the page shows them after a restart, and it keeps the three recordings (noise, sweep, check) as WAV files in its own storage. When the stored correction was fitted by a different version of the fit, DSP refits the stored measurement without a new sweep. With an effect library of 16 or 24 sections, bands that do not fit beside your own are left out ([DSP app internals](internals.md#library-versions)). **[src]**

Loudness returns to your setting when the run ends or is cancelled, and a volume change during a sweep repeats that sweep. The correction is independent of volume, and loudness adds on top, as the plot shows. **[src]**

The shapes DSP assumes for the chip's bass and treble controls, and a measurement of them in a car, are described under [Chip model](internals.md#chip-model).

## Measurements

The widening smoothing keeps the bands from following one position's detail: in the host test a curve with ripples about an octave apart fitted to 0.3 dB RMS with 27 bands, against 1.0 dB with eight. **[src]**

In a car run with an SM7B, its chart curve and a fit of eight bands, the check sweep moved in the direction and by about the size of each band, read from the plot: 2–3 dB down around 1.5 kHz, about 2 dB up from 5 to 13 kHz, and no change below 100 Hz, where the sweep stayed within 10 dB of the noise and the fit applied nothing. **[OD9]**

## Microphone handling

- **Calibration file.** DSP reads the [REW](https://www.roomeqwizard.com/) (Room EQ Wizard) format ([REW help: calibration files](https://www.roomeqwizard.com/help/help/html/calfiles.html)): one `frequency dB [phase]` line per point, separated by spaces, tabs or comma and space, with frequencies increasing and at least two points; other lines are ignored. A file without decimal points is read with a decimal comma, and the browser lets you choose the 0° or the 90° file. **[src]**
- **Sensitivity headers.** Two headers are read: `Sens Factor =…dB` (UMIK-1/2, UMM-6 and similar) and `Sensitivity … dBFS`, which analogue microphones carry and which is valid only at the interface gain it was measured with. **[src]**
- **Built-in list.** The microphones of the table below are in `apps/dsp/assets/mics.json` with maker, connection, stated range and kind of data. A built-in curve's origin follows the name: `(Datasheet)` was read from the maker's chart and `(Surrey)` comes from the dataset below. Two fixed choices come first (no correction, calibration file), a search field and maker buttons appear from ten entries, and a microphone with a per-unit file asks for it. **[src]**
- **Microphone response.** It is removed over 20 Hz–20 kHz wherever a curve exists, with the correction capped at +20 dB. A frequency counts only where the sweep is 10 dB or more above the noise; failures stay in the plot, drawn faint, with a low weight in the fit. A microphone with no numeric curve gets a modelled second-order roll-off at each end of its stated range, labelled as such. **[src]**
- **Warnings.** Without a per-unit file, a notice says that placement and direction change the result (bass gain close to a speaker, treble loss off-axis, presence peaks). The SM7B's switches must be flat, and microphones with built-in processing (MV7+, PodMic USB) need it off or the XLR output used. **[src]**

### Where the built-in curves come from

- **Curves from charts.** `tools/sound/chart_curve.py` finds a chart's frame and grid, follows the line drawn thicker than the grid and prints the level at twelfth-octave steps. The Shure curves in `apps/dsp/assets/mics/` were read this way from the user guides: SM58 (51 Hz–15 kHz), SM7B with both switches flat (52 Hz–19 kHz), MV7 (52 Hz–17 kHz) and MV7+ (52 Hz–18 kHz). A chart shows a typical unit, so one microphone differs by the maker's tolerance, and outside the charted range DSP holds the end values. **[src]**
- **Open response data.** The University of Surrey "Multi-Angle, Multi-Distance Microphone Impulse Response Dataset" ([Zenodo 4633508](https://zenodo.org/records/4633508), CC BY 4.0; Franco et al., J. Audio Eng. Soc. 70(10), 2022, doi `10.17743/jaes.2022.0027`) holds quasi-anechoic impulse responses of 25 microphones at 0–355°, including the SM58, the SM57 and the Class-1 reference NTi M2211.
- **Curves from the dataset.** `tools/sound/surrey_mic.py` divides a microphone's power spectrum by the M2211's at the same distance and angle, averages over a twelfth of an octave and sets 1 kHz to 0 dB. The `(Surrey)` SM58 and SM57 curves come from the 0° responses at 1.25 m and cover 50 Hz–16 kHz, and each file names the dataset and its licence. The responses are about 28 ms long, so values below about 100 Hz average over a wider band. **[src]**

The two SM58 curves share their shape (−8.3 dB at 53 Hz, +4.3 dB at 5.3 kHz on the chart) but differ in level, so they give different corrections. With both at 0 dB at 1 kHz, the Surrey curve lies **[src]**:

| Range | Surrey against chart |
|---|---|
| 60–210 Hz | up to 3.8 dB lower |
| 210 Hz–6.5 kHz | within 1.5 dB |
| 6.7–14 kHz | up to 6.3 dB lower |

## Microphones

The stated ranges and charts come from the documents below. "Chart" means the response is published only as an image, and "per unit" a numeric file tied to the serial number. The documents state no licence for their charts; the repository holds numbers read from four of them and none of the images.

| Mic | Connection | Stated range | Response data | Source |
|---|---|---|---|---|
| miniDSP UMIK-1 | USB | 20 Hz–20 kHz, ±1 dB with calibration | per unit | [datasheet](https://cdn.shopify.com/s/files/1/0809/2387/files/miniDSP-Umik-1-datasheet.pdf) |
| miniDSP UMIK-2 | USB | 20 Hz–20 kHz (retailers); file covers 10 Hz–20 kHz | per unit | [miniDSP support](https://support.minidsp.com/support/solutions/articles/47001186138-where-do-i-find-the-calibration-files-for-the-umik-2-) |
| Dayton Audio UMM-6 / iMM-6C | USB | 18 Hz–20 kHz (UMM-6) | per unit | [UMM-6 sheet](https://brl.se/bilder/artiklar/pdf/860UMM6USB.pdf) |
| Dayton Audio EMM-6 | XLR | 18 Hz–20 kHz | per unit | [manual](https://archive.org/download/manualsonline-id-54e60e55-b1e7-4c3e-8e45-96fd59660597/54e60e55-b1e7-4c3e-8e45-96fd59660597.pdf) |
| Sonarworks SoundID Reference mic | XLR | not stated | per unit | [Sonarworks support](https://support.sonarworks.com/hc/en-us/articles/360021658579) |
| Behringer ECM8000 / ECM8000-U | XLR / USB | 15 Hz–20 kHz (older manual), 20 Hz–20 kHz (current) | chart | [manual](https://lclark.edu/live/files/14600-behringer-ecm8000-manual) |
| Superlux ECM999 | XLR | 20 Hz–20 kHz | chart | [datasheet](https://JAM.UA/files/files/ss_ecm999_web_en.pdf) |
| dbx RTA-M | XLR | 20 Hz–20 kHz | spec only | [B&H listing](https://www.bhphotovideo.com/c/product/288103-REG/dbx_RTA_M_RTA_M_Microphone.html) |
| Shure SM58 | XLR | 50 Hz–15 kHz | chart, read into a built-in curve; a second curve from the Surrey dataset | [user guide](https://pubs.shure.com/guide/SM58/en-US) |
| Shure SM57 | XLR | 40 Hz–15 kHz | built-in curve from the Surrey dataset | [Zenodo 4633508](https://zenodo.org/records/4633508) |
| Shure SM7B / SM7dB | XLR | 50 Hz–20 kHz, one curve per switch setting | chart, the flat setting read into a built-in curve | [SM7B user guide](https://pubs.shure.com/guide/SM7B/en-US), [SM7dB page](https://www.shure.com/en-US/products/microphones/sm7db) |
| Shure MV7 | USB and XLR | 50 Hz–16 kHz | chart, read into a built-in curve | [user guide](https://pubs.shure.com/guide/MV7/en-US) |
| Shure MV7+ | USB and XLR | 50 Hz–16 kHz | chart, read into a built-in curve | [user guide](https://pubs.shure.com/guide/MV7plus/en-US) |
| RØDE PodMic USB | USB and XLR | 20 Hz–20 kHz | chart | [datasheet](https://edge.rode.com//pdf/products/1045/PodMicUSB%20White_Datasheet_FA.pdf) |
| Samson Q2U | USB and XLR | 50 Hz–15 kHz | chart | [specifications](https://www.cliftoncameras.co.uk/uploads/specifications/Samson%20Technology%20Q2U%20Recording%20and%20Podcasting%20Pack%20Specifications%20.pdf) |
| Audio-Technica ATR2100x-USB | USB and XLR | 50 Hz–15 kHz | chart | [user manual](https://docs.audio-technica.com/us/P52830_01_ATR2100x_USB_UM.pdf) |
| RØDE NT-USB+ | USB | 20 Hz–20 kHz | chart | [datasheet](https://edge.rode.com//pdf/products/1053/NT-USB%20_ds_V02.pdf) |

## Not tested

- The response through the effect compared with the requested correction by numbers. **[?]**
- Which of the two SM58 curves is closer to a given SM58. **[?]**
- A USB interface's own response: the app has no loopback measurement, so the interface's response is part of what it measures. **[?]**
