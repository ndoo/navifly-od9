---
description: "Tested modifications for the Navifly OD9 and other JCAC10003 (AC8227L) head units, such as debloat, 60 Hz panel, Play services fix, Wi-Fi country picker and a DSP equaliser, and what each changes."
---

# Modifications

Each modification is a recipe directory under `recipes/` with the scripts and plan that stage it into a package. Its page explains why you might want it and opens with a recipe card listing its inputs, the files and partitions it changes, the steps on the unit and the way back. [Building your own package](../guides/repacking.md) combines the recipes you choose into one [hybrid package](../start/glossary.md#hybrid-package). Several changes can also be applied to a running stock unit over ADB, which the last column shows.

Tags as in [the index](../index.md#confidence-tags); every recipe was run on the tested OD9 with V1.1.80R6.

| Page | What it changes | Partitions | Without a package |
|---|---|---|---|
| [Recovery that keeps your data](recovery-nowipe.md) | Two byte patches in the stock recovery: an install keeps `/data`, and a failed install reboots into Android | `RECOVERY` | It is written over ADB, not installed as a package |
| [Debloat and boot-time patch](debloat-optimize.md) | Removes unused apps, replaces the Android 8 WebView with Google WebView 138, optionally moves updated Play services into `/system`, and patches `services.jar` for a boot about 3 s shorter | `ANDROID` | No |
| [60 Hz panel timing](panel-60hz.md) | Two `METAZONE` timing entries, for a 60.01 Hz panel refresh instead of 55.5 Hz; the boot job writes them again at every boot | `METAZONE`; `ANDROID` for the boot job | Yes, with the `METAZONE` tool over ADB |
| [Play services settings loop](play-services-loop.md) | Adds the missing columns to Play services' `phenotype.db`, which stops a CPU-bound retry loop; the boot job repeats it at every boot | `/data`; `ANDROID` for the boot job | Yes, with `tools/unit/gms_phenotype.sh` |
| [Wi-Fi country code picker](wifi-country-picker.md) | Patched Android and Jancar Settings apps with a country picker for the Wi-Fi radio | `ANDROID` | The picker needs a package; the code itself is a property that can be set as root ([Country code](../software/wifi.md#country-code)) |
| [DSP sound app](dsp/index.md) | A sound app with a parametric equaliser, presets, cabin calibration and a speaker phase check, its audio effect library, and a vendor audio service with a 0–50 volume scale | `ANDROID`; files in `/jancar/config` and `/data` on the unit | Partly: installed with `adb install`, the app runs without the effect library, so the equaliser page is unavailable |

The boot job (`recipes/boot-job/`) is one recipe that serves two pages, the panel timing and the Play services fix, and is described on both.
