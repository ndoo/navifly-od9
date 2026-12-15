---
description: "What a Navifly OD9 or other JCAC10003 head unit does when you switch the ignition off and on: the first seconds, standby, the Sleep setting, and why some apps are closed when you come back."
---

# Ignition off and standby

This page is for drivers who want to know what the unit does when the ignition is switched off, why it sometimes starts at once and sometimes boots for 25 seconds, and why an app they installed is closed after a stop.

## On a stock unit

The unit does not shut down when you switch the ignition off. It goes into standby, keeps its memory, and wakes from there at the next start without booting. The times below come from the V1.1.80R6 software. **[code]**

| After ignition off | What happens |
|---|---|
| At once | The sound is muted and the screen goes dark. Everything keeps running. |
| 6 seconds | The radio, media and the amplifier output are switched off, and apps you installed are closed. |
| 11 seconds | Wi-Fi, Bluetooth and GPS are switched off and the unit enters standby. |
| 2 days, the stock setting | The unit is switched off fully. |

What you find at the next start depends on how long the stop was: **[code]**

- **Under 6 seconds**, for example while the engine is cranking, the picture and the sound return as they were.
- **Within the sleep time**, the unit wakes from standby. Wi-Fi and Bluetooth return to the state they were in and the radio follows after about 2 seconds. The tested OD9 resumes at once after short stops. **[OD9]**
- **After the sleep time**, the unit boots from the beginning, which takes about 24–25 seconds on the tested OD9. **[OD9]**

Most apps you installed yourself are closed during the stop and stay closed until you open them. The vendor's apps, Google's apps, CarPlay and Android Auto, and a few navigation apps are exempt. Play services is closed too. **[code]**

## What it needs

- **B+ (yellow, A16) on constant 12 V and ACC (red, A13) on the switched ignition feed.** With the two swapped, the unit loses its standby power with the ignition and boots from the beginning at every start ([In the car](index.md#what-must-be-connected-for-each-feature)). **[JC]**

## Changing the sleep time

Settings → Sleep sets how long the unit stays in standby before it switches off. **[code]**

| Choice | Effect |
|---|---|
| Do not sleep | The unit is told to switch off about 11 seconds after the ignition, so every longer stop ends in a full boot. |
| 1, 2 or 3 days | The unit stays in standby for that time. |

Standby draws current from the car battery, and how much has not been measured. **[?]** For a car that stands for weeks, a shorter time means less drain, and the price is a full boot at the next start.

## Improving it

- The [debloat and boot-time patch](../modifications/debloat-optimize.md) shortens the full boot to about 21 seconds. **[OD9]**
- An app that has to keep running through a stop needs to be installed as a persistent system app, as the package of the [DSP app](../modifications/dsp/index.md) does. **[code]**

## Not tested

- The times in the table on a unit in a car. **[?]**
- The standby current. **[?]**
- Whether the unit switches off at the end of the chosen time. **[?]**

## How it works

[Ignition off and quick boot](../software/quick-boot.md) has the full sequence with the code behind it, the lists of apps that survive, and the messages an app can listen for.
