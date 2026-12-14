# Navifly OD9 — Sound

This page identifies the OD9's sound processor, lists what it can do and traces the software that sets it (§1–§3). It then describes **DSP**, a separate app that exposes the chip's controls, adds a parametric equaliser that uses software only for what the chip cannot do, and calibrates the cabin with a microphone (§4–§5). Owners of other `JCAC10003` boards can use §1 to check which processor their board carries, since the firmware holds drivers for several and the device tree does not tell them apart (see [hardware.md](overview.md)).

Confidence tags follow [hardware.md](overview.md):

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

## 6. Open questions

- The marking on the sound processor, and the tone and loudness components on the board.
- Where SoC audio and the tuner join ahead of input 1, and what inputs 2 and 3 carry. With the vendor radio app open (no aerial), the app had an active track on the primary mixer output, the one holding the effect, and the chip stayed on input 1 at the same volume code. **[OD9]** Whether Bluetooth audio, CarPlay and Android Auto take the same path and get the volume make-up is not measured. **[?]**
- Which stage GPIO 52 (ID 52) enables, and how the RCA and subwoofer pre-outs are derived.
- When the persistent app starts during boot, the gap before the effect is applied, and the boot-time cost.
