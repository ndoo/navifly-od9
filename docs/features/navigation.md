---
description: "GPS and navigation on the Navifly OD9 and other JCAC10003 head units: the built-in GPS receiver, the antenna it needs, the navigation volume, and what has not been tested."
---

# Navigation and GPS

This page is for drivers who want to navigate with the head unit and need to know what the unit provides for it and what must be connected. The docs hold only the hardware facts and a few settings for this feature, so the page is short.

## On a stock unit

The OD9 is sold with GPS among its functions. **[OD9]** The GPS receiver is part of the same radio chip that carries Wi-Fi, Bluetooth and FM, a MediaTek combo chip the firmware calls [CONSYS](../start/glossary.md#consys). **[OD9]** The system is Android 8.1 (API 27), which matters for the compatibility of navigation apps as of any other app ([Software overview](../software/overview.md)). **[JC]**

The stock volume page has a navigation slider next to the master, Bluetooth call and reverse-camera levels, so navigation audio has its own level. **[OD9]** During a CarPlay session the head unit passes its own location to the iPhone ([Using CarPlay and Android Auto](carplay-android-auto.md)). **[code]**

## What it needs

- **Power.** B+, ACC and ground, as for every feature ([In the car](index.md#what-must-be-connected-for-each-feature)).
- **The GPS antenna.** An active GPS antenna comes in the box and plugs into the GPS antenna socket on the rear. It is one of the two antennas the installer connects; the other is the radio antenna. **[OD9]**

[Rear connectors and wiring](../hardware/wiring.md) shows the rear connectors.

## Improving it

The docs describe no modification of the GPS receiver or of navigation itself. One modification touches the apps: [Debloat and boot-time patch](../modifications/debloat-optimize.md) removes the bundled Maps app and a GPS test tool (`YGPS`) together with other bundled apps, and each app stays when its line is deleted from the recipe's list.

## Not tested

- GPS reception and position accuracy: the docs record no measurement of either on the tested OD9. **[?]**
- Navigation apps: none was run for these pages. **[?]**

## How it works

The combo chip and its kernel modules are described on [the radio hardware page](../hardware/radio.md), and the antennas in [Rear connectors and wiring](../hardware/wiring.md#antennas). The volume sliders and the service behind them are in [Audio software](../software/audio.md).
