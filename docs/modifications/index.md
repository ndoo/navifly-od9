---
description: "Tested modifications for the Navifly OD9 and other JCAC10003 (AC8227L) head units, such as debloat, 60 Hz panel, Play services fix, Wi-Fi country picker and a DSP equaliser, what each changes and how it is installed."
---

# Modifications

This page is for drivers who want to improve a unit that already works: it lists each tested modification, what it changes in the car, and whether it needs a firmware package or goes in over ADB. Every modification was run on the tested OD9 with V1.1.80R6. **[OD9]**

Each modification has a recipe directory under `recipes/` with the scripts and the plan that stage it into a package, and [Building your own package](../guides/repacking.md) combines the recipes you choose into one [hybrid package](../start/glossary.md#hybrid-package), a package that keeps your unit's own kernel and boot splash. Every page has the same sections in the same order: what it changes, which units it applies to, what it needs, build, install, check the result, undo, measurements, what was not tested, and how it works.

| Page | What it changes | How it is installed |
|---|---|---|
| [Recovery that keeps your data](recovery-nowipe.md) | An install through the recovery keeps Wi-Fi networks, pairings, accounts and app data, and a failed install reboots into Android | Written to `RECOVERY` over ADB, without a package |
| [Debloat and boot-time patch](debloat-optimize.md) | Removes unused apps, replaces the Android 8 WebView with Google WebView 138, optionally moves updated Play services into `/system`, and ends the boot animation at 18.6–18.9 s instead of 22.0–23.2 s | Package (`ANDROID`) |
| [60 Hz panel timing](panel-60hz.md) | The panel refreshes at 60.008 Hz instead of 55.5 Hz | Two `METAZONE` entries written over ADB; the [boot job](boot-job.md) writes them again at every boot |
| [Play services settings loop](play-services-loop.md) | Play services stops using about one CPU core from boot onward | A script over ADB; the [boot job](boot-job.md) repeats the fix at every boot |
| [Boot job](boot-job.md) | Keeps the panel timing and the Play services fix applied at every boot | Package (`ANDROID`) |
| [Wi-Fi country code picker](wifi-country-picker.md) | A country picker for the Wi-Fi radio in the two Settings apps | Package (`ANDROID`); the code alone is a property that can be set as root ([Country code](../software/wifi.md#country-code)) |
| [DSP sound app](dsp/index.md) | A sound app with a parametric equaliser, presets, cabin calibration and a speaker phase check, and a 0–50 volume scale | The app with `adb install`; its effect library and the volume scale with a package (`ANDROID`) |

Install the [recovery that keeps your data](recovery-nowipe.md) before the first package: with the stock recovery, each package install erases `/data`.
