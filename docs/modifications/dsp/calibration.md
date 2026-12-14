---
description: "Measuring a car cabin with a USB or XLR microphone on the Navifly OD9 (JCAC10003) and fitting a correction in the DSP sound app, with the supported microphones and their response data."
---

# Cabin calibration with a microphone

Calibration measures the cabin at one seat and fits bands that bring the response there to flat. The result, the cabin correction, is a band list stored apart from the presets, added in the software part and switched on the Calibration page. Presets and the other pages shape the sound on top of it. It runs only in software: the chip follows the user's curve alone ([Split between chip and software](internals.md#split-between-chip-and-software)), `DSP` turns the correction off with the rest of the software part, and a source outside AudioFlinger gets none.

This page belongs to the [DSP sound app](index.md); the Calibration page's controls are described under [Screens](index.md#screens).

Tags as in [the index](../../index.md#confidence-tags); measurements on the tested OD9 running V1.1.80R6.

## Speaker phase

Check the speaker phase before measuring the cabin. The `Phase` button beside `Measure cabin` runs the [speaker phase check](phase.md) with the unit's built-in microphone, whichever microphone is chosen for the cabin. When it corrects a left/right mismatch, the cabin response changes, so a stored cabin correction should be measured again.

![Calibration page with the Phase button beside Measure cabin](img/phase-button.png)

## Recording

USB audio class devices reach `AudioRecord`: the kernel has `CONFIG_SND_USB_AUDIO=y` and the audio policy routes `USB Device In` through `audio.usb.ac8227l.so`. A RØDE AI-1 on the front USB-A port enumerates as ALSA card 2 with capture and playback. **[OD9]** DSP sets the devices explicitly, built-in output for `AudioTrack` and the USB input for `AudioRecord`, and uses the built-in microphone when no USB input is connected. A full calibration ran in a car through a USB interface with an SM7B. **[OD9]**

## Steps

1. **Chip model.** DSP uses the reference circuit's shapes for bass and treble and does not measure them. A difference measurement in a car (microphone at a speaker, the same sweep with a control at 0 and ±8 dB) fitted the treble control as a shelf at 2.3 kHz, Q 0.48, within 1.3 dB of the reference (3.2 kHz, Q 0.5), and the bass control as a peak at 164 Hz, Q 0.47, up to 6 dB above the reference (101 Hz, Q 1.4) between 200 and 400 Hz. **[OD9]** A speaker or cabin resonance that grows with level would read the same way, so this does not settle the board's bass shape, and the app has no such measurement. **[?]**
2. **Cabin measurement.** The user sets a comfortable volume and places the microphone where their head is; a calibration belongs to that one position, and a new run replaces it. DSP switches loudness off for the run (its boost depends on the volume, see [Loudness](../../hardware/audio.md#loudness)), sets the chip to 0 dB with the effect off, records the background noise, then plays and records one log sweep. The recording is smoothed over a window that widens with frequency (1/6 octave to 200 Hz, 1/3 octave from 500 Hz to 2 kHz, one octave from 4 kHz), since the treble at a single point changes within centimetres, and the mic response is removed. A short test tone before the sweep, to check level and clipping, exists as design only.
3. **Correction.** The full difference between flat and the measurement, limited to +3 dB boost and −12 dB cut, and 0 dB where the measurement failed the [limits below](#microphone-handling). A dip narrower than a third of an octave gets no boost. The correction is for the seat the owner chose; the low boost limit and the dip rule keep it from filling cancellations that hold only at the microphone.
4. **Band fit.** Up to forty peaking bands, each at the largest remaining error until none exceeds 0.25 dB, with gains in 0.1 dB steps and Q limited by frequency (6 below 500 Hz, 4.3 below 2 kHz, 3 above). The widening smoothing keeps the bands from following one position's detail: in the host test a curve with ripples about an octave apart fitted to 0.3 dB RMS with 27 bands against 1.0 dB with eight. A last pass moves each band in gain, frequency and Q against the others.
5. **Check and store.** A second sweep plays through the fitted bands alone (chip at 0 dB, loudness and Air, Body, Stereo off) and is shown against 0 dB. DSP stores the bands with the microphone's name and the time and switches the correction on. It also stores the measured response and the check, so the page shows them after a restart and a build with a changed fit refits the stored measurement without a new sweep, and keeps the three recordings (noise, sweep, check) as WAV files in its own storage. Undo brings back the previous correction. With a 16- or 24-section library, bands that do not fit beside the user's are left out.
6. **Restore.** Loudness returns to the user's setting when the run ends or is cancelled. A volume change during a sweep repeats that sweep. The correction is independent of volume, and loudness adds on top, as the plot shows.

In an early car run with an SM7B and its chart curve (eight bands), the check sweep moved in the direction and by about the size of each band, read from the plot: 2–3 dB down around 1.5 kHz, about 2 dB up from 5 to 13 kHz, and no change below 100 Hz, where the sweep stayed within 10 dB of the noise and the fit applied nothing. **[OD9]** The response through the effect has not been compared with the request by numbers. **[?]**

## Microphone handling

- **Calibration file.** The [REW](https://www.roomeqwizard.com/) (Room EQ Wizard) format ([REW help: calibration files](https://www.roomeqwizard.com/help/help/html/calfiles.html)): one `frequency dB [phase]` line per point, separated by spaces, tabs or comma and space, frequencies increasing, at least two points, other lines ignored. Two headers are read, `Sens Factor =…dB` (UMIK-1/2, UMM-6 and similar) and `Sensitivity … dBFS` (analogue mics, valid only at the interface gain it was measured with). A file without decimal points is read with a decimal comma. The browser lists `.txt`, `.cal` and `.frd` files on internal and USB storage, so the 0° or the 90° file can be chosen.
- **Built-in list.** The microphones of the table below, in `apps/dsp/assets/mics.json` with maker, connection, stated range and kind of data. A built-in curve's origin follows the name: `(Datasheet)` read from the maker's chart, `(Surrey)` from the dataset below. Two fixed choices come first (no correction, calibration file), and a search field and maker buttons appear from ten entries. A mic with a per-unit file asks for it.
- **Mic response.** Removed over 20 Hz–20 kHz wherever a curve exists. The correction is capped at +20 dB, and a frequency counts only where the sweep is 10 dB or more above the noise; failures stay in the plot, drawn faint, with a low weight in the fit. A mic with no numeric curve gets a modelled second-order roll-off at each end of its stated range, labelled as such.
- **Warnings.** Without a per-unit file, a notice says placement and direction change the result (bass gain close to a speaker, treble loss off-axis, presence peaks). The SM7B's switches must be flat, and mics with built-in processing (MV7+, PodMic USB) need it off or the XLR output used.
- **XLR mics** go through a USB audio class interface. Measuring the interface's own loopback (output to input with a cable) once and removing it from every measurement exists as design only.
- **Curves from charts.** `tools/sound/chart_curve.py` finds a chart's frame and grid, follows the line drawn thicker than the grid and prints the level at twelfth-octave steps. The Shure curves in `apps/dsp/assets/mics/` were read this way from the user guides: SM58 (51 Hz–15 kHz), SM7B with both switches flat (52 Hz–19 kHz), MV7 (52 Hz–17 kHz) and MV7+ (52 Hz–18 kHz). A chart shows a typical unit, so one microphone differs by the maker's tolerance; outside the charted range DSP holds the end values.
- **Open response data.** The University of Surrey "Multi-Angle, Multi-Distance Microphone Impulse Response Dataset" ([Zenodo 4633508](https://zenodo.org/records/4633508), CC BY 4.0; Franco et al., J. Audio Eng. Soc. 70(10), 2022, doi `10.17743/jaes.2022.0027`) holds quasi-anechoic impulse responses of 25 microphones at 0–355°, including the SM58, the SM57 and the Class-1 reference NTi M2211. `tools/sound/surrey_mic.py` divides a microphone's power spectrum by the M2211's at the same distance and angle, averages over a twelfth of an octave and sets 1 kHz to 0 dB. The `(Surrey)` SM58 and SM57 curves come from the 0° responses at 1.25 m and cover 50 Hz–16 kHz, and each file names the dataset and its licence. The responses are about 28 ms long, so values below about 100 Hz average over a wider band.

The two SM58 curves share their shape (−8.3 dB at 53 Hz, +4.3 dB at 5.3 kHz on the chart) but differ in level, so they give different corrections. With both at 0 dB at 1 kHz, the Surrey curve lies:

| Range | Surrey against chart |
|---|---|
| 60–210 Hz | up to 3.8 dB lower |
| 210 Hz–6.5 kHz | within 1.5 dB |
| 6.7–14 kHz | up to 6.3 dB lower |

Which is closer to a given SM58 has not been measured. **[?]**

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
