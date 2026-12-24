---
description: "Hardware, firmware and modding documentation for the Navifly OD9 and other Jancar JCAC10003 (AutoChips AC8227L) Android car head units."
---

# Navifly OD9 and JCAC10003 head units

These pages document the **Navifly OD9**, a 1-DIN Android car head unit, and the other units built on the same Jancar [`JCAC10003`](start/glossary.md#jcac10003) platform, which Mekede and Podofo also sell. They are written for two groups of readers. Drivers who want navigation, radio, a reverse camera, steering-wheel keys, good sound, CarPlay or Android Auto from the unit find what each feature needs and how to improve it. Firmware, hardware and software developers find the board, the boot chain, the vendor software and the update format, with the evidence for each statement.

The OD9 is a **Jancar** design on the **AutoChips AC8227L** SoC, a rebadged MediaTek MT8127. The box and the Settings screen claim "Android 13" or "Android 15" and 2 GB RAM / 32 GB storage, and those labels come from a config file. **[JC]** The unit runs **Android 8.1 (API 27)** on **Linux 3.18.79** **[OD9]** with about 1 GiB RAM **[JC]**; the [software overview](software/overview.md) shows where each figure is read. The firmware is signed with the public AOSP test key and SELinux is permissive, so modified packages install through the stock recovery, and ADB on TCP 5555 gives root with `su 0`. **[OD9]**

> **Two different units are sold as "OD9".** These pages cover only the AC8227L one, whose version string starts with `JCAC10003`. The other is an **Allwinner F133** unit (version string `F133-…`), and nothing here applies to it.

Start with [Identify your unit](start/identify.md) and [Before you flash](start/before-you-flash.md): the stock recovery installs images meant for other units without verification, so the checks there are the only protection.

## Confidence tags

Each fact carries a tag that says where it comes from. On this site a tag is a small label that shows its meaning when the pointer rests on it and links back to this table.

| Tag | Meaning |
|---|---|
| **[OD9]** | Confirmed on an OD9, including what the tested unit showed over ADB. |
| **[JC]** | Read from JCAC10003 firmware, apps or dumps, or reported for JCAC10003 units in the forums. |
| **[AC]** | General AutoChips AC8227L fact, not verified on this board. |
| **[DS]** | From a chip datasheet; the sound pages name the datasheets. |
| **[code]** | Read from the vendor's apps and libraries, with the code path not exercised on a unit. |
| **[src]** | Behaviour of this repository's own code (the DSP app, the recipes and the tools), read from its source. |
| **[?]** | Reported, inferred or unverified. |

"The tested OD9" is the unit the measurements come from. It shipped with `V1.1.64R5` and runs the V1.1.80R6 userspace on its own `V1.1.64R5` kernel and boot logo, so hardware readings taken on either build apply to the same board. Each page names the build its measurements were taken on, and lists what was not run under "Not tested".

## Reading map

The first four sections are for drivers and owners, and the last two are reference for developers.

**Start here**

| Page | Contents |
|---|---|
| [Identify your unit](start/identify.md) | Version string, MCU family, touch controller, panel, audio IC, and checking a kernel for your touch driver |
| [Before you flash](start/before-you-flash.md) | What each mismatch between a package and a unit breaks, and the checklist before any flash |
| [Build environment](start/build-environment.md) | Docker, `adb` and the build images on macOS and Linux |
| [Glossary](start/glossary.md) | Vendor and platform terms used across the pages |

**In the car**

| Page | Contents |
|---|---|
| [In the car](features/index.md) | The features at a glance, and what must be connected for each |
| [Navigation and GPS](features/navigation.md) | The GPS receiver and its antenna |
| [FM and AM radio](features/fm-radio.md) | The tuner, its antenna and its region settings |
| [Reverse camera](features/reverse-camera.md) | Camera input, the reverse lead and the video formats |
| [CAN and steering-wheel keys](features/can-and-steering-wheel.md) | Steering-wheel control leads, the CAN box and the OBD box |
| [Sound quality](features/sound.md) | The stock sound settings, the sound chip's limits and the DSP app |
| [Using CarPlay and Android Auto](features/carplay-android-auto.md) | Wired and wireless projection and how to switch it on |
| [Wi-Fi, hotspot and Bluetooth](features/wifi-bluetooth.md) | Joining a network, the hotspot, the country code and what ADB over Wi-Fi exposes |
| [Screen](features/screen.md) | The panel, its 55.5 Hz stock refresh rate and the 60 Hz timing |
| [Ignition off and standby](features/ignition.md) | Standby, the Sleep setting and which apps are closed |

**Guides**

| Page | Contents |
|---|---|
| [Connecting and dumping](guides/dumping.md) | Wi-Fi ADB, a read-only inventory and a full partition dump |
| [Updating and rolling back](guides/updating.md) | USB update, the V1.1.80R6 known issues and their fix, rollback |
| [Building your own package](guides/repacking.md) | Building and installing a [hybrid](start/glossary.md#hybrid-package) V1.1.80R6 package with the modifications you choose |
| [Writing partitions back and recovering through BROM](guides/recovering.md) | Restoring partitions from a dump, MediaTek download mode and SP Flash Tool |

**Modifications**

| Page | Contents |
|---|---|
| [Overview](modifications/index.md) | What each modification changes and whether it needs a package |
| [Recovery that keeps your data](modifications/recovery-nowipe.md) | Patched stock recovery: keeps `/data`, reboots after a failed install |
| [Debloat and boot-time patch](modifications/debloat-optimize.md) | Unused apps removed, Google WebView 138, optional Play services in `/system`, a shorter boot |
| [60 Hz panel timing](modifications/panel-60hz.md) | Running the panel at 60 Hz instead of 55.5 Hz |
| [Play services settings loop](modifications/play-services-loop.md) | Stopping Play services from using a CPU core from boot onward |
| [Boot job](modifications/boot-job.md) | The job that applies the panel timing and the Play services fix at every boot |
| [Wi-Fi country code picker](modifications/wifi-country-picker.md) | A country picker in Settings → Network |
| [DSP sound app](modifications/dsp/index.md) | Parametric equaliser, cabin calibration, a speaker phase check and a 0–50 volume scale |

**Hardware**

| Page | Contents |
|---|---|
| [Overview](hardware/overview.md) | SoC, mainboard, chips, MCU, block diagram |
| [Parts](hardware/parts.md) | Part numbers, packages and sizes for repair and upgrades |
| [Wiring](hardware/wiring.md) | Rear connectors, harness pinout, antennas |
| [Display](hardware/display.md) | MIPI DSI panel link, timing entries in [METAZONE](start/glossary.md#metazone), the stock refresh rate |
| [Audio](hardware/audio.md) | The TM2313 sound processor: commands, signal path, loudness |
| [Radio](hardware/radio.md) | The [CONSYS](start/glossary.md#consys) Wi-Fi / Bluetooth / GPS / FM combo, its driver and the tuner |

**Software**

| Page | Contents |
|---|---|
| [Overview](software/overview.md) | The OS against the displayed version, kernels and touch drivers, the Jancar app stack |
| [Partitions and boot chain](software/partitions-and-boot.md) | Partition table, boot chain, `boot.img`, eMMC write protection, writing to a running unit |
| [Config files](software/config-files.md) | The `/jancar/config` files and the keys the other pages refer to |
| [Firmware builds](software/firmware-builds.md) | Version-string decode, known builds, downloads, the [Deepcuts](start/glossary.md#deepcuts) package |
| [Update mechanism](software/update-mechanism.md) | `AutoUpdate`, `ATCUPG`, `RecoveryUpdate`, the `update.img` format, stock recovery behaviour, MCU firmware |
| [How the update packages are built](software/packages.md) | What a hybrid package contains, replacing a system app, other install routes |
| [Audio software](software/audio.md) | Volume table, the vendor audio service, the stock sound settings app |
| [Wi-Fi](software/wifi.md) | Where Wi-Fi settings are kept, the country code, the Settings Wi-Fi screens |
| [CarPlay and Android Auto](software/projection.md) | The wired and wireless projection stacks, the hotspot, the selecting config value |
| [Boot time](software/boot-time.md) | Where the cold boot time goes |
| [Ignition off and quick boot](software/quick-boot.md) | What runs when ACC is cut and returns, which apps are stopped, the delayed power cut |
| [Keys and passwords](software/keys-and-passwords.md) | Factory codes, archive passwords, signing keys, vendor servers, defaults |

[Related projects and credits](related-projects.md) lists other AC8227L projects, explains why a clean AOSP build is hard and names the sources these pages rely on.

## Repository layout

| Path | Contents |
|---|---|
| `docs/` | These pages |
| `reference/firmware/` | Text files from the V1.1.80R6 and [Deepcuts](start/glossary.md#deepcuts) V1.1.30R5 packages: build props, partition scatter, decrypted configs, OTA scripts |
| `reference/unit-V1.1.64R5/` | Sanitized captures from an OD9 running V1.1.64R5 (`getprop`, packages, partitions) |
| `tools/` | Tools for OTA packages, recovery images, DEX/vdex and kernels, plus a Dockerfile with every dependency ([tools/README.md](../tools/README.md)) |
| `recipes/` | One directory per modification, with the scripts and plans that stage it into a package |
| `apps/dsp/` | Source of the DSP sound app and its audio effect library |

No firmware images, MCU binaries or APKs are included. [Firmware builds](software/firmware-builds.md#downloads) lists where to download packages and their checksums.
