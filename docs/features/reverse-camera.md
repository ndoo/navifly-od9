---
description: "Reverse camera on the Navifly OD9 and other JCAC10003 head units: the camera input, AHD and CVBS cameras and the BackCarVideoSource setting, the reverse trigger lead, and what has not been tested."
---

# Reverse camera

This page is for drivers who fit or already have a reverse camera and want the head unit to show it when reverse gear is engaged. The tested OD9 has no camera fitted, so the page states what the manual, the wiring card and the firmware show, and no camera picture has been checked. **[OD9]**

## On a stock unit

The unit has a reverse-video input, and the OD9 is sold with a reverse-camera function. **[OD9]** The automatic switch to the camera uses the reverse trigger lead of the harness. **[JC]** The camera decoder accepts two kinds of camera: analogue composite video (CVBS) and AHD, a higher-resolution analogue format. **[JC]** One setting, `BackCarVideoSource`, tells the unit which kind to expect: **[OD9]**

| Value | Camera |
|---|---|
| 0 | CVBS |
| 1 | AHD 720p, 25 frames per second |
| 2 | AHD 720p, 30 frames per second |
| 3 | AHD 1080p, 25 frames per second |
| 4 | AHD 1080p, 30 frames per second |

The firmware default is `1`, and V1.1.80R6 ships with it. **[OD9]** The camera plugs in through a yellow RCA connector, which carries either kind, so check the camera's label or manual for its type. One OD9 came with a camera described as composite (CVBS). **[OD9]** A CVBS camera needs the value set to `0` after an update to V1.1.80R6 ([Before you flash](../start/before-you-flash.md)).

The stock volume page has a slider for the media level while the camera shows. **[OD9]** The camera services start at every boot, with or without a camera. **[OD9]**

## What it needs

- **Power.** B+, ACC and ground ([In the car](index.md#what-must-be-connected-for-each-feature)).
- **The reverse trigger, A11.** The violet "car reversing" lead of the power plug tells the unit that reverse is engaged. **[JC]**
- **Camera video.** The camera's video goes to the reverse-video input, which the wiring card names CAM-IN (E6, yellow). **[JC]**
- **Camera power.** The OD9 manual takes the camera's power from the reverse light, red to +12 V and black to ground. **[OD9]** The LEDs of the camera supplied with that OD9 stay lit while it has power, so feeding it from the reverse light also keeps them off while driving. **[OD9]** The wiring card also has an optional back-camera power pin, E3. **[JC]**
- **The matching `BackCarVideoSource` value** for the camera type, as above. The value is in `ivi-customer.ini`, and the Factory Setup page has a reverse source entry ([Keys and passwords](../software/keys-and-passwords.md#codes-the-keypad-accepts)). **[JC]**

The reverse-video cable also carries the Wi-Fi and Bluetooth antenna leads, so it stays connected on a unit without a camera ([Wi-Fi, hotspot and Bluetooth](wifi-bluetooth.md)). **[OD9]** [Rear connectors and wiring](../hardware/wiring.md) has the pinouts.

## Improving it

The docs describe no modification of the camera path.

## Not tested

- A CVBS or an AHD camera on the tested OD9: the unit has no camera, so neither input type has been run. **[?]**
- The reverse-trajectory lines that the CAN configuration describes. **[?]**

## How it works

The camera signal goes through a TP9950 or TP9951 decoder chip to the SoC, and the MCU reads the reverse lead ([Hardware overview](../hardware/overview.md), [Rear connectors and wiring](../hardware/wiring.md)). The setting is one of the feature switches in `ivi-customer.ini` ([Config files](../software/config-files.md)), and the camera services appear in the boot measurements in [Boot time](../software/boot-time.md).
