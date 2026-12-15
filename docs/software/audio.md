---
description: "How the Navifly OD9 (JCAC10003) vendor service drives its PT2313-class sound processor (TM2313 in the firmware): the audio path, the 0–40 volume table, service parameter IDs and the stock sound settings app."
---

# Audio software

This page is for developers who work on the audio software of the Navifly OD9. It traces the vendor code that sets the [sound processor](../hardware/audio.md), a PT2313-class sound processor, which the firmware calls TM2313: the path of audio samples and of settings, the volume table and pre-volume, the parameters `com.jancar.services` keeps, and the stock sound settings app. The [DSP sound app](../modifications/dsp/index.md) modification builds on the same service.

The measurements were taken on the tested OD9 running V1.1.80R6. The **[JC]** facts on this page are read from the decompiled `ivi-services` and `ivi-audio-settings` and the disassembled `libJanCarIVI.so`.

## Software chain

Audio samples take Android's normal path to the SoC's audio output, and settings take the vendor's service to the I²C bus; the two meet at the chip.

```mermaid
flowchart TB
    subgraph AUDIOPATH["Audio samples"]
        APP1["Media / navigation apps"] --> AF["AudioFlinger<br/>music stream fixed at 0 dB"] --> HAL["MTK audio HAL"] --> DAC["SoC audio out"]
    end
    subgraph CTRL["Settings"]
        UI["com.jancar.audiosettings<br/>stock sound app"] --> MGR["IVIAudioManager<br/>com.jancar.sdk"]
        VOLK["Volume keys and slider"] --> MGR
        MGR -->|"binder IAudio"| SVC["com.jancar.services<br/>AudioInfo table"]
        SVC -->|JNI| JNI["AudioDevice"] --> LIB["libJanCarIVI.so<br/>class AudioTM2313"]
    end
    DAC --> CHIP["TM2313"]
    LIB -->|"one byte per command"| CHIP
```

No software equaliser runs: the stock app links no `android.media.audiofx` class and every control ends in a chip command. **[JC]** AudioFlinger lists no effect chain on its outputs. **[OD9]** The firmware does carry one for other boards: the `Platform_AutoChips_8227l_8229` class attaches Android's `Equalizer`, `BassBoost`, `Virtualizer` and `PresetReverb` to the global output (session 0) through `EqualizerUtil`, using the five-band AOSP bundle in `/vendor/lib/soundfx/libbundlewrapper.so`. **[JC]**

## Volume

The system volume is applied only in the chip. At boot the service sets Android's music stream to index 100 of 100 on the "headphone" device, 0 dB on the primary output. **[OD9]** It turns the 0–40 master volume index into a chip volume code through a table and subtracts a per-source offset, the "built-in pre-volume" (`内置前置音量`) of `ivi-config.ini`. **[JC]** The table gives the attenuation in dB for each master volume index with SoC audio selected. **[OD9]**

| Index | +0 | +1 | +2 | +3 | +4 | +5 | +6 | +7 | +8 | +9 |
|---|---|---|---|---|---|---|---|---|---|---|
| 0 | 78.75 | 63.75 | 60 | 55 | 51.25 | 46.25 | 41.25 | 37.5 | 33.75 | 30 |
| 10 | 27.5 | 23.75 | 23.75 | 22.5 | 21.25 | 20 | 18.75 | 18.75 | 17.5 | 17.5 |
| 20 | 16.25 | 15 | 15 | 13.75 | 12.5 | 11.25 | 11.25 | 11.25 | 10 | 10 |
| 30 | 8.75 | 7.5 | 7.5 | 6.25 | 5 | 3.75 | 3.75 | 3.75 | 2.5 | 2.5 |
| 40 | 1.25 | | | | | | | | | |

With the radio, index 9 gave `0x12` (−22.5 dB) and index 10 `0x10` (−20 dB). **[OD9]** A source switch ramps the volume down to `0x3F`, sends the audio switch byte and ramps up to the new source's level. **[OD9]**

### Volume table

`AudioTM2313::setVolume` in `libJanCarIVI.so` looks the index up in a table of 41 chip codes (`63, 51, 48, 44, 41, 37, 33, 30, 27, 24, 22, 19, 19, 18, …, 2, 2, 1, 0`), subtracts the pre-volume, clamps to 0–63 and ramps the chip one code at a time. **[JC]** The measured attenuations above follow it except at indices 37, 39 and 40, which measured one step quieter. **[OD9]** Below index 10 the table moves 2.5–5 dB per index, and index 10 to 11 is 3.75 dB while 11 to 12 changes nothing. **[JC]**

- **Override.** At start-up the service reads `BD37534VolumeCurve` from `[Audio]` of `ivi-config.ini` (the name is shared with the other chip's code) and hands it to the library only when it has exactly one entry per index. Each entry is `<value>(<index>)`, split on `,`; the library truncates the value to an integer and uses it as a chip code, not as dB. An entry without `(` throws in the parser. The stock value `-79.0(0)` has one entry, so the built-in table stays. **[JC]**
- **Shared table.** `AudioTM2313::setParam` sends the master volume (parameter 10) to `setVolume(index, false)` and `setMonoVolume`, and the Bluetooth call volume (12) and ring volume (13) to `setVolume(index, true)`, so all three index the same table. The `false` path first scales the index by a media volume percentage. **[JC]**
- **Range.** The 0–40 range is a constant in the service: the maximum of parameters 10, 12 and 13 in `TM2313.getAudioInfo`, which clients read through `IAudio` and the volume bar receives as `masterVolumeMax`, and the maximum passed to `AudioDevice` in `Platform_AutoChips_8227l_8229B.init`, the platform class the tested OD9 runs (board ID `C2_CDAN`). The same calls give the defaults, 10 for the master and ring volumes and 15 for calls, which a unit uses when it has no saved value and which the Reset button of the vendor's volume page sets. The built-in table is followed by zeros, so a range above 40 without an override curve would play indices 41 and up at full volume. **[JC]**
- **Config files.** `IVIConfig` and `IVICustomer` read `/jancar/config/ivi-config.ini` and `/jancar/config/ivi-customer.ini` when they exist and the `/etc` copies otherwise ([Config files](config-files.md)). The tested OD9 has both `/jancar` copies, and they differ from `/etc`. **[OD9]**
- **Boot volume.** `ivi-customer.ini` sets `IsRebootNeedRestoreConfigVolumeMaster=true` and `DefaultVolumeMaster=10`, so the master volume returns to index 10 at every boot that is not a soft reboot. **[JC]** `MaxSafeVolume=40` in the same file is the ceiling the service restores after power or [ACC](../start/glossary.md#mcu) loss. **[JC]**

### Pre-volume

A value per source from −6 to +6, applied when set through `setBuildInPreVolumeValue` and not stored. **[JC]** One unit is one chip volume step, 1.25 dB: the SoC sources `PC` and `PC_MUSIC` start at 4, raising them to 6 lowered the code by two, and with the limit raised by the [DSP recipe](../modifications/dsp/internals.md#split-between-chip-and-software) a value of 11 lowered it by seven, from `0x12` to `0x0B`. **[OD9]**

## Service state and IDs

`com.jancar.services` picks a platform class at boot from the board ID and the global setting `isHasTM2313`; with `isHasTM2313=1`, as on the tested OD9, it picks `Platform_AutoChips_8227l_8229B`, which fills its parameter table from `TM2313.getAudioInfo`. **[JC]** The table declares six EQ gain IDs (1000–1005, each 0–20 with 10 flat), but the driver acts on two: 1000 sets treble, 1002 sets bass, and `setMiddle` does nothing. **[JC]** The "Rock" preset stores `19,10,19,7,7,16` in IDs 1000–1005 and sends only `0x79` and `0x69`. **[OD9]**

| ID | Parameter | Service range | Chip command |
|---|---|---|---|
| 10 | master volume | 0–40 index | volume |
| 24 | balance / fade, packed | | the four attenuators |
| 27 | loudness | 0 = off, other = on | audio switch, `L` bit |
| 32 | EQ mode (preset) | 1 = user, 2 = standard, 3 = rock, … | copies the preset into 1000–1005 |
| 52 | subwoofer output switch (`SUBWOOFER_SPEAKER_SWITCH`), "Bass" in the stock app | 0 / 1 | none; drives GPIO 52 |
| 1000 | treble gain | 0–20, 10 = flat | treble |
| 1002 | bass gain | 0–20, 10 = flat | bass |
| 1001, 1003–1005 | other EQ gains | 0–20 | none |

The 0–20 scale has 21 values for the chip's 15, so neighbours can give the same gain. A trace of fifteen values fits step = ⌊value × 15 / 21⌋ counted from −14 dB in 2 dB steps: 0 and 1 give −14 dB, 10 and 11 give 0 dB, 19 gives +12 dB and 20 gives +14 dB. The service sends a command only when the value changes, in every EQ mode. **[OD9]**

The service runs as the system user, keeps every audio parameter in an `AudioInfo` object and saves each one a client has set in `/data/user_de/0/com.jancar.services/shared_prefs/Audio.xml`, keyed by ID. **[OD9]** It re-applies them at boot and when the ignition (ACC) comes on. **[JC]**

- **Boot.** `AudioService.onCreate` calls the platform's `initAudioInfo`, then `AudioInfo.load` (from `Audio.xml` or the table default) and `AudioInfo.apply`. A service restart sends the full state: volume, `0x44`, a ramp, bass, treble and the four attenuators. **[OD9]**
- **ACC-on.** `IVICore.onEventAcc` posts an audio power-on event, and `Platform.powerOnAudio` mutes, initializes the chip, calls `AudioInfo.apply` and restores the main volume.
- **Clamping.** `Param.set` clamps each parameter to its range. Input gain and input selection are not in the table; the driver sets them itself.
- **No change events.** `IAudioCallback` reports volume, mute and channel changes only, so a client sees another client's bass, treble, loudness or balance change only by reading the parameter again.

## Stock sound settings app

`com.jancar.audiosettings` (`/system/priv-app/ivi-audio-settings/`, version `1.2.6.ac8229.e23db28.20251010`) has two entry points, `.ui.activity.MainActivity` (launcher) and `.ui.activity.VolumeActivity`. **[OD9]** It picks its effect screen from the board ID and `isHasTM2313`: the tested OD9 reports board ID `C2_CDAN` (`/sys/devices/virtual/mtk-adc-cali/mtk-adc-cali/jancar_board_id`) and `isHasTM2313=1`, which selects `EffectFragment_2313_37534`. **[OD9]**

The "Sound Effect" tab shows ten sliders from −4 to +4 labelled 60, 230, 910, 3.6k, 5k, 11k, 13k, 14k, 16k and 19.9k Hz under a response curve. The screen has the look of a graphic equaliser, but the traced commands show two tone controls. **[OD9]**

- The five left sliders send only bass commands and the five right ones only treble, so the sliders labelled 910, 3.6k and 5k change the bass. The labels are fixed strings.
- Each group is folded into one value, `result = WEIGHT_RATIO × Σ progressᵢ·(i+1) / 8`, so sliders further right weigh more. **[JC]** At −4 alone, the 60 Hz slider gave −2 dB of bass and the 5k slider −6 dB; at +4 alone, the first three gave nothing and the 5k slider +4 dB.
- The traced commands ran from −14 to +12 dB despite the "±4" scale.
- Slider positions live in the app's own preferences and values are sent only from touch handlers, so opening the screen changes nothing. **[JC]**

The preset list (User, Standard, Rock, Pop, Live, Dance, Classical and more) sets EQ mode (ID 32), and each preset reaches the chip as one bass and one treble gain. **[OD9]** The "Sound Field" tab has fade and balance step buttons (1.25 dB per step), a loudness switch, a "Default" button and two more switches. **[OD9]**

- **Right-hand drive** ("Right peptide" in the English strings), stored as `Settings.Global` `right_rudder` (1 = right-hand drive, unset = left). Among the vendor apps that were read, only this one reads it, to mirror the car picture and swap the seat labels. **[JC]** The DSP app takes its side from a different place, the system property `persist.jancar.right.drive` (`apps/dsp/src/org/od9/dsp/MainActivity.java`). **[src]**
- **"Bass"**, ID 52. The service calls it `SUBWOOFER_SPEAKER_SWITCH` and drives GPIO 52 with its inverse. **[JC]** The pin reads 0 with the switch on and 1 with it off, and toggling sends nothing to the chip. **[OD9]** By its name the pin enables the subwoofer pre-out stage on the board; which stage it is, and whether it has a fixed low-pass filter, has not been traced. **[?]**

`VolumeActivity` holds the volume sliders: master (ID 10), Bluetooth call (12), navigation (16) and the reverse-camera media level. **[OD9]**
