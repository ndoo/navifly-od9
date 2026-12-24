---
description: "Sound quality on the Navifly OD9 and other JCAC10003 head units: what the stock sound settings do, the limits of the sound chip, and the DSP app with a parametric equaliser, cabin calibration, a speaker phase check and a 0–50 volume scale."
---

# Sound quality

This page is for drivers who want better sound from the head unit and need to know what the stock settings do before they change anything. The unit sets volume and tone in one analogue chip, the TM2313 sound processor ([how it was identified](../hardware/audio.md#identification)). What the TM2313 can do sets the limits of the stock sound.

## On a stock unit

The TM2313 offers a volume control, a bass control, a treble control, a loudness switch and four speaker levels for fade and balance. It has no equaliser with more bands, no middle band and no crossover. **[DS]** The stock software runs no equaliser of its own on top. **[OD9]**

- **The ten "equaliser" sliders** of the Sound Effect tab look like a graphic equaliser and reach only those two controls: the five left sliders change the bass and the five right ones the treble, whatever frequency their labels show. **[OD9]**
- **The presets** (User, Standard, Rock, Pop and more) each end as one bass and one treble setting. **[OD9]**
- **Bass and treble frequencies** are fixed by components on the board, so software changes only how much each is boosted or cut, from −14 to +14 dB in 2 dB steps. **[DS]**
- **Loudness** is a switch. It adds a bass boost that grows as the volume goes down and follows the volume control, not the music. **[DS]**
- **Fade and balance** move in steps of 1.25 dB. **[OD9]**
- **The volume** has 41 positions, 0 to 40. Below 10 each position changes the level by 2.5 to 5 dB, and some neighbouring positions higher up give the same level. **[OD9]** The master volume returns to 10 at every boot that is not a soft reboot. **[JC]**
- **The "Bass" switch** of the Sound Field tab drives a pin on the board and sends nothing to the chip. **[OD9]** The firmware names it the subwoofer speaker switch; which stage of the board it enables has not been traced. **[?]**
- **Subwoofer phase.** The chip has no polarity control, so only a phase switch on the subwoofer's own amplifier changes the subwoofer's phase. **[?]**

## What it needs

- **Speakers.** The four speaker pairs A1–A8 of the power plug, driven by the built-in four-channel amplifier. **[JC]** The amplifier found in one OD9 is rated 19 W per channel into 4 Ω at 10 % distortion ([Parts](../hardware/parts.md#amplifier)). **[DS]**
- **An external amplifier or subwoofer** takes the RCA outputs and the subwoofer output of the RCA harness, with the blue lead A10 as its remote switch-on. **[JC]**
- **For the cabin calibration of the DSP app**, a microphone. The app records from a USB audio interface when one is connected and from the unit's built-in microphone otherwise, and a full calibration ran in a car through a USB interface. **[OD9]**

[Rear connectors and wiring](../hardware/wiring.md) has the pinouts and [the feature table](index.md#what-must-be-connected-for-each-feature) the leads per function.

## Improving it

The [DSP sound app](../modifications/dsp/index.md) is a second sound app beside the stock one. It shows the chip's own controls and adds what the chip lacks:

- **A parametric equaliser.** The app sets the chip's bass and treble first and adds in software only what the chip cannot do. Its presets follow published listening research instead of music genres.
- **[Cabin calibration](../modifications/dsp/calibration.md).** The app plays a sweep, measures the cabin at one seat with a microphone and stores a correction that brings the response there to flat.
- **[Speaker phase check](../modifications/dsp/phase.md).** The app plays low tones for about ten seconds, compares the left speakers with the right ones and either corrects a mismatch in software or shows which speaker to rewire.
- **[A 0–50 volume scale](../modifications/dsp/volume-scale.md).** Every position above 0 is one 1.25 dB step of the chip, which removes the uneven steps of the stock scale.

Installed with `adb install`, without a firmware package, the app offers the tone controls, the sound field and the presets. The equaliser, the software effects and the 0–50 volume scale need the app's recipe built into a package ([Building your own package](../guides/repacking.md)). **[OD9]** Owners content with the stock bass and treble can leave it out.

## Not tested

- The bass and treble frequencies of the OD9's board, and the loudness curve on it: the components have not been read. **[?]**
- How the RCA and subwoofer outputs are derived from the chip's four outputs, and whether the subwoofer output is a left-plus-right sum. **[?]**
- Whether Bluetooth audio, CarPlay and Android Auto pass through the DSP app's software part. **[?]**

## How it works

Audio from Android reaches the TM2313 at full level, and the vendor's audio service sets the chip over I²C when a setting changes. [Sound processor](../hardware/audio.md) lists the chip's commands, limits and signal path, and [Audio software](../software/audio.md) the volume table, the service and the stock sound app. The DSP app's split between chip and software is in [DSP app internals](../modifications/dsp/internals.md).
