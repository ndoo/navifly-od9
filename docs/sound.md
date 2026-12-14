# Navifly OD9 — Sound

This page identifies the OD9's sound processor, lists what it can do and traces the software that sets it (§1–§3). It then describes **DSP**, a separate app that exposes the chip's controls, adds a parametric equaliser that uses software only for what the chip cannot do, and calibrates the cabin with a microphone (§4–§5). Owners of other `JCAC10003` boards can use §1 to check which processor their board carries, since the firmware holds drivers for several and the device tree does not tell them apart (see [hardware.md](hardware.md)).

Confidence tags follow [hardware.md](hardware.md):

- **[OD9]** measured on the tested OD9 running V1.1.80R6.
- **[JC]** read from the V1.1.80R6 firmware (decompiled `ivi-services` and `ivi-audio-settings`, disassembled `libJanCarIVI.so`).
- **[DS]** from the chip datasheets: the SGS-Thomson [TDA7313](https://electronix.org.ru/datasheet/TDA/TDA7313.PDF), the original part and the only one with response curves, and the Princeton [PT2313L](https://www.dessy.ru/include/images/ware/pdf/p/pt2313l.pdf) (v1.7) and Titan Micro [TM2313](https://atta.szlcsc.com/upload/public/pdf/source/20240709/7D392AA95477B07FF8FD8BDED2E2527A.pdf) (V2.4), which state compatibility with it. That the TDA7313 curves hold for the compatible parts is assumed. **[?]**
- **[?]** unverified.

## 1. Sound processor

The tested OD9 uses a **PT2313-class analogue audio processor** on I²C bus 3 at address `0x44`. The firmware calls it TM2313, after the Titan Micro part with the same command set; the marking on the chip has not been read, so the maker is open. **[?]** The chip is a volume control with bass and treble controls, a loudness switch and four speaker attenuators, and it has no parametric or graphic equaliser, no middle band and no crossover.

Three measurements identify it **[OD9]**:

- **Address test.** A one-byte write is acknowledged at bus 3 `0x44` and refused (`ENXIO`) at `0x40` and `0x44` on buses 1 and 2 and at `0x40` on bus 3. A read from bus 3 `0x44` is refused too, as expected of a write-only chip.
- **Driver binding.** `com.jancar.services` holds `/dev/i2c-3` open and writes the chip from user space. The device-tree nodes `1-0040` (`bd37534`) and `1-0044` (`audio`) have no driver bound, and no write to them appears in a trace.
- **Command trace.** With the kernel's `i2c_write` and `i2c_result` trace events on, every write of the service is one acknowledged byte to bus 3 `0x44`, and each control of the stock app sends the PT2313 command for its function (table below).

To repeat the trace on another unit, enable the two events under `/sys/kernel/debug/tracing/events/i2c/` (and `tracing_on`), restart `com.jancar.services` or move a control in the sound app, and read `/sys/kernel/debug/tracing/trace`. A BD37534 board shows two-byte writes (register, value) to `0x40` instead.

### 1.1 What the chip offers

Each command is one byte whose top bits select the function. **[DS]** The last column shows what the stock software sent on the tested OD9. **[OD9]**

| Function | Command byte | Range | Traced |
|---|---|---|---|
| Volume | `00vvvvvv` | 0 to −78.75 dB in 1.25 dB steps (64 codes) | master volume 10 of 40 → `0x16` (−27.5 dB); changes ramp one code at a time |
| Attenuators LF / RF / LR / RR | `100aaaaa` / `101aaaaa` / `110aaaaa` / `111aaaaa` | 0 to −37.5 dB in 1.25 dB steps, `11111` = mute | `0x80`, `0xA0`, `0xC0`, `0xE0` centred; one fade or balance step = one code |
| Audio switch | `010ggLss` | input 1–3 (`ss`), loudness on (`L` = 0) or off, input gain +11.25 / +7.5 / +3.75 / 0 dB (`gg` = 00…11) | `0x44`: input 1, loudness off, +11.25 dB; loudness on → `0x40` |
| Bass | `0110bbbb` | −14 to +14 dB in 2 dB steps (15 settings): `0000`–`0111` = −14…0 dB, `1111`–`1000` = 0…+14 dB | flat `0x67`; lowest `0x60`; "Rock" preset `0x69` (+12 dB) |
| Treble | `0111tttt` | as bass | flat `0x77`; "Rock" preset `0x79` (+12 dB) |

The limits that shape everything below **[DS]**:

- **Two tone bands, shaped by the board.** The bass control is a resonant boost or cut around one centre frequency and the treble control is a shelf. Board components set their frequencies and the bass Q, so software changes only the gain. With the reference circuit (2 × 100 nF and 5.6 kΩ on the bass pins, 2.7 nF on the treble pin) the bass control peaks between 30 and 100 Hz and the treble control rises from about 1 kHz to full gain near 10 kHz. The OD9's components have not been read. **[?]**
- **Loudness is a switch** that adds a bass boost growing as the volume goes down (§1.3).
- **Input gain has four values**; the stock software always selects +11.25 dB. **[OD9]**
- **Four outputs**, with no subwoofer output, low-pass filter or mixing input.
- **Signal levels.** At a 9 V supply inputs and outputs clip at 2 Vrms minimum (2.5 typical), and the output limit falls with the supply, to about 1.5 Vrms at 6 V. The OD9's supply voltage has not been measured. **[?]**
- **Write-only**, so software must remember what it wrote.

### 1.2 Signal path

```mermaid
flowchart TB
    subgraph SRC["Sources"]
        direction LR
        SOC["AC8227L audio out<br/>media, Bluetooth, navigation"]
        TUN["Tuner NXP6686"]
    end
    subgraph PT["PT2313-class processor — I²C bus 3, 0x44"]
        SEL["Input selector<br/>input 1 in every trace"]
        IG["Input gain<br/>fixed at +11.25 dB"]
        VOL["Volume<br/>0…−78.75 dB, 1.25 dB"]
        TONE["Bass and treble<br/>±14 dB, 2 dB steps"]
        ATT["4 speaker attenuators<br/>0…−37.5 dB, mute"]
        SEL --> IG --> VOL --> TONE --> ATT
    end
    SRC --> SEL
    ATT --> AMP["Power amp, TDA7388 class"]
    AMP --> SPK["4 speakers"]
    ATT -.-> PRE["RCA pre-outs [?]"]
```

Switching from no source to the radio changed the volume code and re-sent the audio switch byte unchanged (`0x44`), so the radio and SoC audio both reach the chip on input 1. **[OD9]** Where they are combined, what inputs 2 and 3 carry, and how the harness's RCA and subwoofer pre-outs are derived from four speaker outputs have not been traced. **[?]**

### 1.3 Loudness

Loudness is a bass boost tied to the volume control. A pin per channel taps the volume attenuator, and a capacitor from it to ground (100 nF in the reference circuit) makes the attenuation frequency-dependent. **[DS]** From the TDA7313 figures **[DS]**:

- **Against volume:** 0 dB at full volume, about 2 dB at 10 dB of attenuation, then about 6 dB more per further 10 dB, up to 20 dB at 40 dB of attenuation.
- **Against frequency:** level below about 100 Hz, gone near 1 kHz, nothing in the treble. A capacitor from 10 to 220 nF moves the transition, lower for a larger one.

The boost follows the volume control, not the music; the chip has no level detector and no dynamic processing. With the reference capacitor and the volume codes of §2, the boost is near 12 dB at master volume 10 and near 5 dB at 20. **[?]**

## 2. Software chain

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
    DAC --> CHIP["PT2313-class chip"]
    LIB -->|"one byte per command"| CHIP
```

No software equaliser runs: the stock app links no `android.media.audiofx` class and every control ends in a chip command **[JC]**, and AudioFlinger lists no effect chain on its outputs. **[OD9]** The firmware does carry one for other boards: the `Platform_AutoChips_8227l_8229` class attaches Android's `Equalizer`, `BassBoost`, `Virtualizer` and `PresetReverb` to the global output (session 0) through `EqualizerUtil`, using the five-band AOSP bundle in `/vendor/lib/soundfx/libbundlewrapper.so`. **[JC]**

**Volume.** The system volume is applied only in the chip. At boot the service sets Android's music stream to index 100 of 100 on the "headphone" device, 0 dB on the primary output. **[OD9]** It turns the 0–40 master volume index into a chip volume code through a table and subtracts a per-source offset, the "built-in pre-volume" (`内置前置音量`) of `ivi-config.ini`. **[JC]** Attenuation in dB by master volume index with SoC audio selected **[OD9]**:

| Index | +0 | +1 | +2 | +3 | +4 | +5 | +6 | +7 | +8 | +9 |
|---|---|---|---|---|---|---|---|---|---|---|
| 0 | 78.75 | 63.75 | 60 | 55 | 51.25 | 46.25 | 41.25 | 37.5 | 33.75 | 30 |
| 10 | 27.5 | 23.75 | 23.75 | 22.5 | 21.25 | 20 | 18.75 | 18.75 | 17.5 | 17.5 |
| 20 | 16.25 | 15 | 15 | 13.75 | 12.5 | 11.25 | 11.25 | 11.25 | 10 | 10 |
| 30 | 8.75 | 7.5 | 7.5 | 6.25 | 5 | 3.75 | 3.75 | 3.75 | 2.5 | 2.5 |
| 40 | 1.25 | | | | | | | | | |

With the radio, index 9 gave `0x12` (−22.5 dB) and index 10 `0x10` (−20 dB). **[OD9]** A source switch ramps the volume down to `0x3F`, sends the audio switch byte and ramps up to the new source's level. **[OD9]**

**Volume table.** `AudioTM2313::setVolume` in `libJanCarIVI.so` looks the index up in a table of 41 chip codes (`63, 51, 48, 44, 41, 37, 33, 30, 27, 24, 22, 19, 19, 18, …, 2, 2, 1, 0`), subtracts the pre-volume, clamps to 0–63 and ramps the chip one code at a time. **[JC]** The measured attenuations above follow it except at indices 37, 39 and 40, which measured one step quieter. **[OD9]** Below index 10 the table moves 2.5–5 dB per index, and index 10 to 11 is 3.75 dB while 11 to 12 changes nothing.

- **Override.** At start-up the service reads `BD37534VolumeCurve` from `[Audio]` of `ivi-config.ini` (the name is shared with the other chip's code) and hands it to the library only when it has exactly one entry per index. Each entry is `<value>(<index>)`, split on `,`; the library truncates the value to an integer and uses it as a chip code, not as dB. An entry without `(` throws in the parser. The stock value `-79.0(0)` has one entry, so the built-in table stays. **[JC]**
- **Shared table.** `AudioTM2313::setParam` sends the master volume (parameter 10) to `setVolume(index, false)` and `setMonoVolume`, and the Bluetooth call volume (12) and ring volume (13) to `setVolume(index, true)`, so all three index the same table. The `false` path first scales the index by a media volume percentage. **[JC]**
- **Range.** The 0–40 range is a constant in the service: the maximum of parameters 10, 12 and 13 in `TM2313.getAudioInfo`, which clients read through `IAudio` and the volume bar receives as `masterVolumeMax`, and the maximum passed to `AudioDevice` in `Platform_AutoChips_8227l_8229B.init`, the platform class the tested OD9 runs (board ID `C2_CDAN`). The same calls give the defaults, 10 for the master and ring volumes and 15 for calls, which a unit uses when it has no saved value and which the Reset button of the vendor's volume page sets. The built-in table is followed by zeros, so a range above 40 without an override curve would play indices 41 and up at full volume. **[JC]**
- **Config files.** `IVIConfig` and `IVICustomer` read `/jancar/config/ivi-config.ini` and `/jancar/config/ivi-customer.ini` when they exist and the `/etc` copies otherwise; the tested OD9 has both `/jancar` copies, and they differ from `/etc`. **[OD9]**
- **Boot volume.** `ivi-customer.ini` sets `IsRebootNeedRestoreConfigVolumeMaster=true` and `DefaultVolumeMaster=10`, so the master volume returns to index 10 at every boot that is not a soft reboot. **[JC]** `MaxSafeVolume=40` in the same file is the ceiling the service restores after power or ACC loss. **[JC]**

**Pre-volume.** A value per source from −6 to +6, applied when set through `setBuildInPreVolumeValue` and not stored. **[JC]** One unit is one chip volume step, 1.25 dB: the SoC sources `PC` and `PC_MUSIC` start at 4, raising them to 6 lowered the code by two, and with the limit raised (§4.3) a value of 11 lowered it by seven, from `0x12` to `0x0B`. **[OD9]**

### 2.1 Service state and IDs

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

The service runs as the system user, keeps every audio parameter in an `AudioInfo` object and saves each one a client has set in `/data/user_de/0/com.jancar.services/shared_prefs/Audio.xml`, keyed by ID. **[OD9]** It re-applies them at boot and ACC-on **[JC]**:

- **Boot.** `AudioService.onCreate` calls the platform's `initAudioInfo`, then `AudioInfo.load` (from `Audio.xml` or the table default) and `AudioInfo.apply`. A service restart sends the full state: volume, `0x44`, a ramp, bass, treble and the four attenuators. **[OD9]**
- **ACC-on.** `IVICore.onEventAcc` posts an audio power-on event, and `Platform.powerOnAudio` mutes, initializes the chip, calls `AudioInfo.apply` and restores the main volume.
- **Clamping.** `Param.set` clamps each parameter to its range. Input gain and input selection are not in the table; the driver sets them itself.
- **No change events.** `IAudioCallback` reports volume, mute and channel changes only, so a client sees another client's bass, treble, loudness or balance change only by reading the parameter again.

## 3. Stock sound settings app

`com.jancar.audiosettings` (`/system/priv-app/ivi-audio-settings/`, version `1.2.6.ac8229.e23db28.20251010`) has two entry points, `.ui.activity.MainActivity` (launcher) and `.ui.activity.VolumeActivity`. **[OD9]** It picks its effect screen from the board ID and `isHasTM2313`: the tested OD9 reports board ID `C2_CDAN` (`/sys/devices/virtual/mtk-adc-cali/mtk-adc-cali/jancar_board_id`) and `isHasTM2313=1`, which selects `EffectFragment_2313_37534`. **[OD9]**

The "Sound Effect" tab shows ten sliders from −4 to +4 labelled 60, 230, 910, 3.6k, 5k, 11k, 13k, 14k, 16k and 19.9k Hz under a response curve. It looks like a graphic equaliser but is not **[OD9]**:

- The five left sliders send only bass commands and the five right ones only treble, so the sliders labelled 910, 3.6k and 5k change the bass. The labels are fixed strings.
- Each group is folded into one value, `result = WEIGHT_RATIO × Σ progressᵢ·(i+1) / 8`, so sliders further right weigh more. **[JC]** At −4 alone, the 60 Hz slider gave −2 dB of bass and the 5k slider −6 dB; at +4 alone, the first three gave nothing and the 5k slider +4 dB.
- The traced commands ran from −14 to +12 dB despite the "±4" scale.
- Slider positions live in the app's own preferences and values are sent only from touch handlers, so opening the screen changes nothing. **[JC]**

The preset list (User, Standard, Rock, Pop, Live, Dance, Classical and more) sets EQ mode (ID 32), and each preset reaches the chip as one bass and one treble gain. **[OD9]** The "Sound Field" tab has fade and balance step buttons (1.25 dB per step), a loudness switch, a "Default" button and two more switches **[OD9]**:

- **Right-hand drive** ("Right peptide" in the English strings), stored as `Settings.Global` `right_rudder` (1 = right-hand drive, unset = left). Only this app reads it, to mirror the car picture and swap the seat labels. **[JC]**
- **"Bass"**, ID 52. The service calls it `SUBWOOFER_SPEAKER_SWITCH` and drives GPIO 52 with its inverse. **[JC]** The pin reads 0 with the switch on and 1 with it off, and toggling sends nothing to the chip. **[OD9]** It enables a stage on the board, by its name the subwoofer pre-out; which stage, and whether it has a fixed low-pass filter, has not been traced. **[?]**

`VolumeActivity` holds the volume sliders: master (ID 10), Bluetooth call (12), navigation (16) and the reverse-camera media level. **[OD9]**

## 4. DSP app

**DSP** (`org.od9.dsp`, source in `apps/dsp/`) is installed as a platform-signed priv-app through `recipes/dsp/` (§4.7), with every vendor package left as shipped apart from a few constants in the service and the volume lines of its config files. It sets the chip through the stock service and adds its own audio effect for what the chip lacks.

### 4.1 State and views

DSP keeps one state and draws everything from it: the **band list**, whose sum is the target curve, and the **split** of that curve into a chip setting (bass and treble positions) and a software remainder (§4.3). Two views edit it:

- **Hardware**, the Tone page: bass, treble and loudness as the chip has them.
- **Parametric**, the Equaliser page: the band list and the plot, realised with the chip first and software for the remainder.

A band edit runs the split forwards. A move of the bass or treble position runs it backwards: DSP adds the change of the chip's response to the band list as a **chip band**, pinned to the frequency and shape of that control with a gain that follows the position, so the target again equals chip plus software and the forward split returns the position the user chose. The Equaliser page draws chip bands as squares, and changing a chip band's frequency, Q or type turns it into an ordinary band. The Tone page's buttons work the same way with a software part in use: the chip moves one step and the curve moves with it.

### 4.2 Screens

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
| Go back after a mistake | `Undo` on any page, or `Reset to flat` on Tone and Equaliser. |
| See what is in use | The top row on every page. |

**Layout rules.** Each page has its picture (plot, pad or preset list) at full height on the side away from the driver and a 540 px column of controls between the picture and the page bar. A change to a screen is checked against these rules:

- **The picture stays put.** Equaliser, Tone and Effects share the plot and sit next to each other in the page bar; Presets and Sound field sit at the ends.
- **One grid.** Every page has five rows, so buttons are at least 72 px high, and controls in a row share column edges with the rows around them.
- **Words where a symbol is unclear.** Page bar entries and `Spread` carry a word under the icon; undo, redo, arrows, centre, add and delete stand alone. Text is 18 px or more, and a label stays on one line (`FREQ`, `Band 3/12`, `Flat (Hold)`).
- **Things keep their place.** A label that changes with the state changes in place without moving its neighbours.
- **The plot shows cause.** Shaded areas show what chip and software each contribute, and values that move by themselves, such as the loudness boost, are drawn apart from what the user set.
- **No level jumps.** Software attenuation is made up in the chip's volume, in the order that passes through the quieter state (§4.3).
- **Few words.** Help text appears only when a control is unavailable for a reason that is not visible.

**Common elements:**

- **Page bar.** Presets, Equaliser, Tone, Effects, Sound field and Calibration in a vertical bar on the driver's side, each a Material icon with its name. The side comes from `persist.jancar.right.drive` (1 = right-hand drive), which the unit's phone-projection settings set; at 1 the tested OD9 shows the bar on the right. **[OD9]** DSP opens on Tone or Equaliser, whichever was used last.
- **State row.** The preset name (with `*` when the settings differ from it, or "Unsaved settings"), below it the parts in use ("chip only", "chip only, software off", "chip + SW", with "+ cal" while the cabin correction is on, and the software attenuation in dB), and the `DSP` / `DSP+SW` button, `Flat (Hold)` and undo.
- **Plot.** The target is a white line. The chip's part (`DSP` in the legend) is shaded from 0 dB to the chip curve and the software's part (`SW`) from the chip curve to the target, so they stack where they add and overlap where software takes back a chip overshoot. Loudness is a third area above the target, its legend giving the boost at 20 Hz. A thin line shows the cabin correction while it is on, and another the target with Air and Body's tilt while they are in use.
- **`DSP` / `DSP+SW`.** ("DSP" here is the sound processor chip.) The label is `DSP` while the chip alone gives the target and becomes `DSP+SW` when an edit leaves a software remainder. Tapping `DSP+SW` saves the band list, keeps the chip positions, reduces the list to the two chip bands and turns the effect off; the state row reads "chip only, curve kept" and the button carries a restore mark. Tapping `DSP` restores the list unless a chip position or band was changed in between.
- **Hearing a change.** Changes apply at once. `Flat (Hold)` plays flat (chip at 0 dB, effect off) while held. Undo restores the state before the last change, preset load or calibration (a held step counts as one change) and then turns into redo, so two taps compare two settings.
- **First start changes nothing.** DSP reads bass and treble from the service and builds chip bands from them; the state row reads "Unsaved settings".
- **Faults.** Without the effect library the Equaliser page says so in place of the plot and the Tone page keeps working. With the service unreachable the state row says so and DSP changes nothing.

**Pages:**

- **Tone.** `−` and `+` around the value in dB for bass and treble, each with a bar of the 15 positions, then loudness, `Save current…` and `Reset to flat`. The plot shows the curve in use and, with loudness on, the predicted boost at the current volume (§1.3).
- **Equaliser.** A numbered node per band, counted from the lowest frequency. The selected band's frequency, gain, Q and type sit in the controls with step buttons, under the band selector and the `Add`, `Delete` and `Spread` row; tapping a node selects it, and the arrows step through bands whose nodes overlap. The plot opens locked so a touch in a moving car cannot shift a band: holding it for Android's long-press time unlocks it, and holding again or 15 s without a touch locks it, with a corner label and dimmed nodes showing the state; the step buttons work either way. Dragging a node changes frequency and gain, with a label of both beside it. With no bands, a line explains `Add`.
- **Effects.** Air (treble sparkle), Body (warmth) and Stereo (width) (§4.8), each a slider between `−` and `+` with the value in percent. Steps of 5 % catch on the neutral value and on Stereo 140 %. `Reset effects` returns all three to neutral. With a library lacking the width stage, Stereo is greyed out and says so.
- **Presets.** Tiles in two columns with name, kind and a small plot of the curve; tapping one loads it, and the one in use is highlighted. Built-in tiles are darker with an outline and their source and cannot be changed; holding a user tile offers `Rename` and `Delete`. Unsaved settings appear as a `Current` tile first. Loading a preset puts them aside without a question, and tapping `Current` brings them back; one such set is kept, with the app's state.
- **Sound field.** A fade and balance pad, arrows (1.25 dB per step) around a centre button, the four seat presets and the `Subwoofer output` switch (ID 52, §3).
- **Calibration.** A strip above the plot names the stages (Setup, Noise, Sweep, Fit, Check) and marks the one running. The plot shows the measurement, the correction and the check measurement around 0 dB; the measured curve is faint where it failed the limits of §5 and took no part in the fit. The buttons are the microphone, `Measure cabin`, the `Correction` switch and `Delete`, which removes the stored correction after a question (undo reverses it). The run itself is a dialog over the dimmed page:
  1. The first screen says where to put the microphone and which microphone and input are in use; `Start` begins.
  2. Noise, sweep and check sweep each follow a count of three, with the step named while it runs.
  3. `Cancel` or the back key ends the run at any stage, leaving the stored correction and the sound as they were.
  4. A failed run keeps the dialog open with the reason (clipping, too little level above the noise, a volume that kept changing); a successful one ends on a tick with the number of bands stored and closes on a tap or after ten seconds.

**Band placement** on the Equaliser page:

- **`Add`.** While every band still has its given frequency and 0 dB, `Add` spaces them all evenly with the new one. Once a band has been changed, `Add` leaves the others and puts the new band on the third-octave frequency nearest the logarithmic centre of the widest gap (counting the gaps to 20 Hz and 20 kHz, the lowest of equal gaps), with a Q spanning half the gap.
- **Even spacing.** Equal logarithmic distances between 63 Hz and 16 kHz (100 Hz–10 kHz for two or three bands, 31.5 Hz–16 kHz from ten, 1 kHz for one), snapped to third-octave centres: five bands land on 63, 250, 1k, 4k and 16k, seven on 63, 160, 400, 1k, 2.5k, 6.3k and 16k, nine and ten on the octave series. A chip band keeps its frequency and takes the nearest slot.
- **`Spread`** applies the even spacing at any time. Bands keep their order, gain and type, peaking bands get the Q at which neighbours meet, and chip bands stay; undo takes it back.

On the tested OD9, `Add` three times on Flat gave 100 Hz, 1 kHz and 10 kHz; with the middle band dragged to 410 Hz, a fourth `Add` gave 2 kHz, and `Spread` then moved the four to 63 Hz, 400 Hz, 2.5 kHz and 16 kHz with their gains. **[OD9]**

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

### 4.6 Presets

A preset holds the band list, or the bass and treble positions when saved from the Tone page with no software part. Loudness, fade, balance, Air, Body, Stereo and the cabin correction stay outside presets. **Flat** has no bands: chip at 0 dB, effect off. The other built-in presets are fitted to published listening research rather than music genres, and describe the sound at the seat only on top of a cabin correction (§5).

| Preset | Curve | Source | Bands |
|---|---|---|---|
| Harman curve | preferred in-room response, all listeners | Olive, Welti and McMullin, AES Convention 135 (2013), paper 8994, as plotted in Toole, J. Audio Eng. Soc. 63(7/8), 2015, Fig. 14 | low shelf 105 Hz +6 dB Q 0.68, peak 8.55 kHz −2.5 dB Q 0.3, high shelf 16.7 kHz −4.5 dB Q 0.77 |
| Harman trained | the same study, trained listeners | as above | low shelf 135 Hz +4.5 dB Q 0.5, high shelf 5.1 kHz −7.5 dB Q 0.43, peak 12.9 kHz +2.5 dB Q 0.88 |
| Harman car | preferred in-car response | Olive and Welti (2009), as plotted in Toole 2015, Fig. 15 | low shelf 92 Hz +8.5 dB Q 0.7, high shelf 9.45 kHz −5.5 dB Q 0.38 |
| Room tilt | optimum curve for hi-fi listening rooms | Møller, Brüel & Kjær application note 17-197 (1974), Fig. 5 | low shelf 460 Hz +2 dB Q 0.47, high shelf 4.65 kHz −4 dB Q 0.39 |
| Low volume | difference between the 60 and 80 phon equal-loudness contours | ISO 226:2003 | low shelf 125 Hz +5.5 dB Q 0.38, high shelf 9.85 kHz +1.5 dB Q 1.02 |

The first four curves were read from the published figures to about ±0.5 dB and the fifth computed from the standard's formula, each then fitted with two or three bands at 48 kHz. **[?]**

The save dialog takes a free-text name, pre-filled with the user preset in use (so saving writes back to it) or with `Preset ` and the local date and time. Saving over another user preset asks first, built-in names are refused, and deleting the preset in use leaves the sound as it is.

### 4.7 Source, build and install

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
- **`ivi-services.sh`** deodexes `ivi-services` from the stock image with baksmali, changes the pre-volume limit in `AudioInfo.addBuildInPreVolume` from 6 to 24 and the master, call and ring volume ranges from 0–40 to 0–50 with their defaults moved to the matching levels (`ivi-services.diff`), rebuilds `classes.dex`, re-signs with the platform test key, aligns the APK and compiles the odex on a unit, as the Settings recipe does ([wifi.md](wifi.md)).
- **Alignment.** The service loads `libJanCarIVI.so` from inside its APK, which needs the library stored uncompressed on a 4096-byte boundary; `tools/ota/zipalign.py` restores that after `sign_apk.py`. Unaligned, the service failed at every start with `UnsatisfiedLinkError` and DSP reported it unreachable. **[OD9]**
- Both scripts leave `recipes/dsp/dsp.plan` ready for `EDIT_PLAN` in [repacking.md](repacking.md). The firmware is signed with the public AOSP test keys ([keys-and-passwords.md](keys-and-passwords.md)), so their platform key gives the app its signature permissions.

Installing and updating on the tested OD9 **[OD9]**:

- **Through the recipe**, DSP is a persistent priv-app: the system starts it at boot, its service runs in the foreground, the parametric view opens, and the Harman car preset sets bass +2 dB and treble −6 dB with −8.6 dB in software.
- **As an ordinary app** (`adb install`), the Tone page, the sound field and the presets work and the Equaliser page reports the library missing. Each bass and treble position sent its own byte (`0x60`–`0x6F`, `0x70`–`0x7F`), fade and balance moved one code per step, and loudness sent `0x40` and `0x44`.
- **An `adb install -r` update over the system copy** runs from the next boot: until then the persistent process keeps the `/system` code through `am force-stop` and kills. After that boot, each further `adb install -r` stops the process and the next start loads the new build.
- **An update loses the persistent flag.** The package manager listed it without `PERSISTENT`; it stayed stopped after an install until opened, and at boot it started from its boot receiver 25 s after the kernel, 12 s after the launcher.
- **Back into `/system`.** A system image whose copy has a higher version code replaces the `/data` update at boot (`reverting from /data/app … new version 4 better than installed 3`) and keeps the app's data; with the same version code the `/data` copy hides the system one until `pm uninstall org.od9.dsp` and a reboot.

**0–50 volume.** The recipe gives the master, call and ring volumes single chip steps, since they share one table (§2): index 0 mutes (volume code 63) and index *n* is code 50 − *n*, so every index above 0 is one 1.25 dB step from −61.25 dB at 1 to 0 dB at 50. The stock table's quietest step is code 51, two codes below index 1 here. Codes 52–62 are left out: the stock table never uses them, and in a car with the tested OD9 every code down to 62 was audible but the quietest level in practical use was about code 43, index 7 here. **[OD9]** A stock index maps to the 0–50 index with the same chip code, 50 minus its table entry, and stock index 1 becomes 1: the defaults become 28 for the master and ring volumes and 34 for calls, and the stock maximum 40 becomes 50. `volume_conf.py` applies this to each file that holds a volume:

- `config` writes the 51-entry `BD37534VolumeCurve` into `ivi-config.ini`.
- `customer` maps `DefaultVolumeMaster`, `MaxSafeVolume`, `MinSafeVolume` and, where present, `DefaultVolumeBluetooth` in `ivi-customer.ini`.
- `prefs` maps the saved master, call and ring volumes (keys `10`, `12`, `13`) in the service's `Audio.xml`.

The package carries the `/etc` copies. A unit reads its `/jancar/config` copies first and keeps its saved volumes in `/data/user_de/0/com.jancar.services/shared_prefs/Audio.xml`, which the running service rewrites from memory on every change. `volume_jancar.sh` converts all three on the unit in the last step of the install: after the package is pushed and `/cache/recovery/command` is written as in [repacking.md](repacking.md), it runs in place of `adb reboot recovery`. It saves the unit's files to the backup directory and converts each file that is still on the 40-step scale. It pauses the service while it writes and checks them, so that the service cannot save its old values over them, and resumes the service before it reboots into recovery, because a unit whose service stayed paused across the reboot was reset by the MCU and did not install the package **[OD9]**:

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

The boot-time cost against [boot.md](boot.md) has not been measured. **[?]**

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

## 5. Calibration with a microphone

Calibration measures the cabin at one seat and fits bands that bring the response there to flat. The result, the cabin correction, is a band list stored apart from the presets, added in the software part and switched on the Calibration page. Presets and the other pages shape the sound on top of it. It runs only in software: the chip follows the user's curve alone (§4.3), `DSP` turns the correction off with the rest of the software part, and a source outside AudioFlinger gets none.

**Recording.** USB audio class devices reach `AudioRecord`: the kernel has `CONFIG_SND_USB_AUDIO=y` and the audio policy routes `USB Device In` through `audio.usb.ac8227l.so`. A RØDE AI-1 on the front USB-A port enumerates as ALSA card 2 with capture and playback. **[OD9]** DSP sets the devices explicitly, built-in output for `AudioTrack` and the USB input for `AudioRecord`, and uses the built-in microphone when no USB input is connected. A full calibration ran in a car through a USB interface with an SM7B. **[OD9]**

The steps:

1. **Chip model.** DSP uses the reference circuit's shapes for bass and treble and does not measure them. A difference measurement in a car (microphone at a speaker, the same sweep with a control at 0 and ±8 dB) fitted the treble control as a shelf at 2.3 kHz, Q 0.48, within 1.3 dB of the reference (3.2 kHz, Q 0.5), and the bass control as a peak at 164 Hz, Q 0.47, up to 6 dB above the reference (101 Hz, Q 1.4) between 200 and 400 Hz. **[OD9]** A speaker or cabin resonance that grows with level would read the same way, so this does not settle the board's bass shape, and the app has no such measurement. **[?]**
2. **Cabin measurement.** The user sets a comfortable volume and places the microphone where their head is; a calibration belongs to that one position, and a new run replaces it. DSP switches loudness off for the run (its boost depends on the volume, §1.3), sets the chip to 0 dB with the effect off, records the background noise, then plays and records one log sweep. The recording is smoothed over a window that widens with frequency (1/6 octave to 200 Hz, 1/3 octave from 500 Hz to 2 kHz, one octave from 4 kHz), since the treble at a single point changes within centimetres, and the mic response is removed. A short test tone before the sweep, to check level and clipping, exists as design only.
3. **Correction.** The full difference between flat and the measurement, limited to +3 dB boost and −12 dB cut, and 0 dB where the measurement failed the limits below. A dip narrower than a third of an octave gets no boost. The correction is for the seat the owner chose; the low boost limit and the dip rule keep it from filling cancellations that hold only at the microphone.
4. **Band fit.** Up to forty peaking bands, each at the largest remaining error until none exceeds 0.25 dB, with gains in 0.1 dB steps and Q limited by frequency (6 below 500 Hz, 4.3 below 2 kHz, 3 above). The widening smoothing keeps the bands from following one position's detail: in the host test a curve with ripples about an octave apart fitted to 0.3 dB RMS with 27 bands against 1.0 dB with eight. A last pass moves each band in gain, frequency and Q against the others.
5. **Check and store.** A second sweep plays through the fitted bands alone (chip at 0 dB, loudness and Air, Body, Stereo off) and is shown against 0 dB. DSP stores the bands with the microphone's name and the time and switches the correction on. It also stores the measured response and the check, so the page shows them after a restart and a build with a changed fit refits the stored measurement without a new sweep, and keeps the three recordings (noise, sweep, check) as WAV files in its own storage. Undo brings back the previous correction. With a 16- or 24-section library, bands that do not fit beside the user's are left out.
6. **Restore.** Loudness returns to the user's setting when the run ends or is cancelled. A volume change during a sweep repeats that sweep. The correction is independent of volume, and loudness adds on top, as the plot shows.

In an early car run with an SM7B and its chart curve (eight bands), the check sweep moved in the direction and by about the size of each band, read from the plot: 2–3 dB down around 1.5 kHz, about 2 dB up from 5 to 13 kHz, and no change below 100 Hz, where the sweep stayed within 10 dB of the noise and the fit applied nothing. **[OD9]** The response through the effect has not been compared with the request by numbers. **[?]**

Microphone handling:

- **Calibration file.** The REW format ([REW help: calibration files](https://www.roomeqwizard.com/help/help/html/calfiles.html)): one `frequency dB [phase]` line per point, separated by spaces, tabs or comma and space, frequencies increasing, at least two points, other lines ignored. Two headers are read, `Sens Factor =…dB` (UMIK-1/2, UMM-6 and similar) and `Sensitivity … dBFS` (analogue mics, valid only at the interface gain it was measured with). A file without decimal points is read with a decimal comma. The browser lists `.txt`, `.cal` and `.frd` files on internal and USB storage, so the 0° or the 90° file can be chosen.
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

## 6. Open questions

- The marking on the sound processor, and the tone and loudness components on the board.
- Where SoC audio and the tuner join ahead of input 1, and what inputs 2 and 3 carry. With the vendor radio app open (no aerial), the app had an active track on the primary mixer output, the one holding the effect, and the chip stayed on input 1 at the same volume code. **[OD9]** Whether Bluetooth audio, CarPlay and Android Auto take the same path and get the volume make-up is not measured. **[?]**
- Which stage GPIO 52 (ID 52) enables, and how the RCA and subwoofer pre-outs are derived.
- When the persistent app starts during boot, the gap before the effect is applied, and the boot-time cost.
