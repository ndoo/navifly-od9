---
description: "The screen of the Navifly OD9 and other JCAC10003 head units: a 6.86-inch 1280×480 panel that refreshes at 55.5 Hz with the stock timing, and the modification that runs it at 60 Hz."
---

# Screen

This page is for drivers who want to know what the screen is and why motion on it stutters slightly with the stock firmware, and who are deciding whether the 60 Hz modification applies to their unit.

## On a stock unit

The OD9 has a 6.86-inch capacitive touchscreen with 1280×480 pixels, and each Android pixel is one panel pixel. **[OD9]** The touch controller reports BOE as the panel's maker. **[OD9]**

With the stock timing the panel refreshes at 55.5 Hz, while Android reports 60 Hz to apps. **[OD9]** Android draws at the panel's real rate, so content made at 60 frames per second, such as CarPlay video, loses one frame in every 13. **[OD9]**

The firmware serves several panel sizes, and the settings that belong to the panel live outside the system image: its timing in a small settings partition called [METAZONE](../start/glossary.md#metazone), its tuning in the unit's config files, and the splash picture shown at power-on in its own partition. **[JC]** A firmware package built for another panel can boot to a blank or garbled screen, which is why [Before you flash](../start/before-you-flash.md) tells you to keep your own copies.

The Factory Setup page, behind the factory code, holds the touch calibration, panel and boot logo entries ([Keys and passwords](../software/keys-and-passwords.md#codes-the-keypad-accepts)). **[JC]**

## What it needs

The screen needs only power: B+, ACC and ground ([In the car](index.md#what-must-be-connected-for-each-feature)). The button backlight and its day and night dimming also need the illumination lead A14 fed from the parking lights, as post #17 of the 4pda JCAC10003 FAQ (topic 1080009, listed in [Related projects and credits](../related-projects.md)) reports. **[JC]**

Touch needs a kernel with a driver for the unit's touch controller. The tested OD9 has a Jadard JD9261T, which the kernel of the V1.1.80R6 package does not drive, so a unit like it keeps its own kernel when it takes that firmware ([Identify your unit](../start/identify.md), [Updating and rolling back](../guides/updating.md)). **[OD9]**

## Improving it

[60 Hz panel timing](../modifications/panel-60hz.md) changes two timing values so that the panel refreshes at 60.008 Hz, measured on two OD9s. **[OD9]** A 60 frames-per-second source then repeats one frame about every 125 s instead of losing one in every 13. The values fit a panel with the same stock timing as the tested OD9, so the modification's page has you read your own values first. They can be written by hand over ADB without a firmware package, and the [boot job](../modifications/boot-job.md) writes them again at every boot.

## Not tested

- The 60 Hz values on a panel with a different stock timing. **[?]**
- Whether the Factory Setup panel option writes the stock timing back. **[?]**
- What a timing the panel does not accept looks like on screen; the modification's page expects a blank or garbled picture with ADB still reachable. **[?]**

## How it works

The SoC drives the panel over a MIPI DSI link and reads the timing from METAZONE at boot; the refresh rate follows from the link's clock and the number of lines per frame. [Display](../hardware/display.md) has the link, the timing entries and the measurement of the stock rate.
