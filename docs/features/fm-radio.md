---
description: "FM and AM radio on the Navifly OD9 and other JCAC10003 head units: the tuner, the radio antenna and its booster feed, the region and RDS settings, and what has not been tested."
---

# FM and AM radio

This page is for drivers who listen to broadcast radio on the head unit and want to know what the unit needs for reception and which settings belong to the radio.

## On a stock unit

The OD9 is sold with FM and AM radio. **[OD9]** The radio app is the vendor's `ivi-radio` (`com.jancar.radio`). **[JC]** The firmware supports three tuner chips, the NXP6686, the NXP6856 and the SAA7708L, and carries seek thresholds for each of them; a board is fitted with one. **[JC]** Which of the three the tested OD9 carries has not been read from the board. **[?]**

The tuner's audio goes to the same sound processor as all other audio, so the volume, bass, treble, fade and balance settings apply to the radio as well ([Sound quality](sound.md)). **[OD9]** While CarPlay or Android Auto plays, the unit mutes or pauses the radio. **[code]**

## What it needs

- **Power.** B+, ACC and ground ([In the car](index.md#what-must-be-connected-for-each-feature)).
- **The radio antenna.** The car's antenna lead plugs into the radio antenna socket on the rear. **[OD9]**
- **The blue lead A10.** It powers the antenna booster, and its voltage depends on the antenna settings, as post #72 of the 4pda JCAC10003 FAQ (topic 1080009, listed in [Related projects and credits](../related-projects.md)) reports. **[JC]** The [feature table](index.md#what-must-be-connected-for-each-feature) lists it with the antenna lead as what the radio needs.
- **The region.** The radio region is the `Location` value of the unit's configuration, and the stock V1.1.30R5 config sets it to `0`, which stands for Asia. **[JC]** The Factory Setup page has a radio region entry, and Factory Setup opens from Settings with the factory code ([Keys and passwords](../software/keys-and-passwords.md#codes-the-keypad-accepts)). **[JC]**
- **RDS.** The configuration has a `NeedRds` value. The Deepcuts package, a V1.1.30R5 package that carries its author's regional setup, ships `Location` set to Europe/US and `NeedRds=true` ([Firmware builds](../software/firmware-builds.md)). **[JC]**

[Rear connectors and wiring](../hardware/wiring.md) has the pinout of the power plug with the blue lead.

## Improving it

The docs describe no modification of the radio itself. The [DSP sound app](../modifications/dsp/index.md) sets the bass and treble controls of the sound processor, which the radio passes through like every other source. Whether the radio also passes through the app's software equaliser is an open question on the [DSP app internals](../modifications/dsp/internals.md) page. **[?]**

## Not tested

- Reception, seek behaviour and RDS on the tested OD9. **[?]**
- Which tuner chip the tested OD9 carries. **[?]**
- The effect of each region value and of `NeedRds`. **[?]**

## How it works

The tuner is a separate chip beside the SoC, with its own antenna input, and it feeds the sound processor on the same input as the SoC's audio ([the radio hardware page](../hardware/radio.md), [Sound processor](../hardware/audio.md)). The per-tuner seek thresholds are in `ivi-radio-cfg.ini` ([Config files](../software/config-files.md)).
