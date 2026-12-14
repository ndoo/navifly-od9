---
description: "Hardware, firmware and modding documentation for the Navifly OD9 and other Jancar JCAC10003 (AutoChips AC8227L) Android car head units."
---

# Navifly OD9 and JCAC10003 head units

These pages document the **Navifly OD9**, a 1-DIN Android car head unit, and the other units built on the same Jancar [`JCAC10003`](start/glossary.md#jcac10003) platform, which Mekede and Podofo also sell. They cover the hardware and wiring, the firmware and how it updates, how to back up a unit and roll back, and tested modifications that install through the stock recovery.

The OD9 is a **Jancar** design on the **AutoChips AC8227L** SoC, a rebadged MediaTek MT8127. The box and the Settings screen claim "Android 13" or "Android 15" and 2 GB RAM / 32 GB storage, but the real OS is **Android 8.1 (API 27)** on **Linux 3.18.79** with about 1 GiB RAM, and the labels come from a config file ([software overview](software/overview.md)). The firmware is signed with the public AOSP test key and SELinux is permissive, so modified packages install through the stock recovery, and ADB on TCP 5555 gives root with `su 0`.

> **Two different units are sold as "OD9".** These pages cover only the AC8227L one, whose version string starts with `JCAC10003`. The other is an **Allwinner F133** unit (version string `F133-…`), and nothing here applies to it.

Start with [Identify your unit](start/identify.md) and [Before you flash](start/before-you-flash.md): the stock recovery installs images meant for other units without verification, so the checks there are the only protection.

## Confidence tags

Each fact carries a tag that says where it comes from:

| Tag | Meaning |
|---|---|
| **[OD9]** | Confirmed on an OD9, including what the tested unit showed over ADB. |
| **[JC]** | Read from JCAC10003 firmware, apps or dumps, or reported for JCAC10003 units in the forums. |
| **[AC]** | General AutoChips AC8227L fact, not verified on this board. |
| **[DS]** | From a chip datasheet; the sound pages name the datasheets. |
| **[code]** | Read from the vendor's apps and libraries, with the code path not exercised on a unit. |
| **[?]** | Reported, inferred or unverified. |

"The tested OD9" is the unit the measurements come from. It shipped with `V1.1.64R5` and runs the V1.1.80R6 userspace on its own `V1.1.64R5` kernel and boot logo, so hardware readings taken before and after the update apply to the same board. Each page names the build its measurements were taken on.

## Reading map

**Start here**

| Page | Contents |
|---|---|
| [Identify your unit](start/identify.md) | Version string, MCU family, touch controller, panel, audio IC, and checking a kernel for your touch driver |
| [Before you flash](start/before-you-flash.md) | Why other ODMs' images fail, and the checklist before any flash |
| [Build environment](start/build-environment.md) | Docker, `adb` and the build images on macOS and Linux |
| [Glossary](start/glossary.md) | Vendor and platform terms used across the pages |

**Hardware**

| Page | Contents |
|---|---|
| [Overview](hardware/overview.md) | SoC, mainboard, chips, MCU, block diagram |
| [Wiring](hardware/wiring.md) | Rear connectors, harness pinout, antennas, what each feature needs connected |
| [Display](hardware/display.md) | MIPI DSI panel link, timing entries in METAZONE, the stock 55.5 Hz refresh rate |
| [Audio](hardware/audio.md) | The PT2313-class sound processor: commands, signal path, loudness |
| [Radio](hardware/radio.md) | The CONSYS Wi-Fi / Bluetooth / GPS / FM combo, its driver and interfaces |

**Software**

| Page | Contents |
|---|---|
| [Overview](software/overview.md) | Real OS against the displayed version, kernels and touch drivers, the Jancar app stack |
| [Partitions and boot chain](software/partitions-and-boot.md) | Partition table, boot chain, `boot.img`, eMMC write protection |
| [Config files](software/config-files.md) | The `/jancar/config` files and the keys the other pages refer to |
| [Firmware builds](software/firmware-builds.md) | Version-string decode, known builds, downloads, the Deepcuts package |
| [Update mechanism](software/update-mechanism.md) | `AutoUpdate`, `ATCUPG`, `RecoveryUpdate`, the `update.img` format, stock recovery behaviour, MCU firmware |
| [Audio software](software/audio.md) | Volume table, the vendor audio service, the stock sound settings app |
| [Wi-Fi](software/wifi.md) | Where Wi-Fi settings are kept, the country code, the Settings Wi-Fi screens |
| [CarPlay and Android Auto](software/projection.md) | Wired and wireless projection, the hotspot, turning the stacks on |
| [Boot time](software/boot-time.md) | Where the ~24 s cold boot goes |
| [Keys and passwords](software/keys-and-passwords.md) | Factory codes, archive passwords, signing keys, vendor servers, defaults |

**Guides**

| Page | Contents |
|---|---|
| [Connecting and dumping](guides/dumping.md) | Wi-Fi ADB, read-only inventory, full partition dump, BROM fallback |
| [Updating and rolling back](guides/updating.md) | USB update, the V1.1.80R6 known issues and fix, rollback |
| [Building your own package](guides/repacking.md) | Building and installing a hybrid V1.1.80R6 package with the modifications you choose |

**Modifications**

| Page | Contents |
|---|---|
| [Overview](modifications/index.md) | What each modification changes and whether it needs a package |
| [Recovery that keeps your data](modifications/recovery-nowipe.md) | Patched stock recovery: keeps `/data`, reboots after a failed install |
| [Debloat and boot-time patch](modifications/debloat-optimize.md) | Unused apps removed, Google WebView 138, optional Play services in `/system`, a faster boot |
| [60 Hz panel timing](modifications/panel-60hz.md) | Running the panel at 60.01 Hz instead of 55.5 Hz |
| [Play services settings loop](modifications/play-services-loop.md) | Stopping Play services from using a CPU core from boot onward |
| [Wi-Fi country code picker](modifications/wifi-country-picker.md) | A country picker in Settings → Network |
| [DSP sound app](modifications/dsp/index.md) | Parametric equaliser, cabin calibration, a speaker phase check and a 0–50 volume scale |

[Related projects and credits](related-projects.md) lists other AC8227L projects, explains why a clean AOSP build is hard and names the sources these pages rely on.

## Repository layout

| Path | Contents |
|---|---|
| `docs/` | These pages |
| `reference/firmware/` | Text files from the V1.1.80R6 and Deepcuts V1.1.30R5 packages: build props, partition scatter, decrypted configs, OTA scripts |
| `reference/unit-V1.1.64R5/` | Sanitized captures from an OD9 running V1.1.64R5 (`getprop`, packages, partitions) |
| `tools/` | Tools for OTA packages, recovery images, DEX/vdex and kernels, plus a Dockerfile with every dependency ([tools/README.md](../tools/README.md)) |
| `recipes/` | One directory per modification, with the scripts and plans that stage it into a package |
| `apps/dsp/` | Source of the DSP sound app and its audio effect library |

No firmware images, MCU binaries or APKs are included. [Firmware builds](software/firmware-builds.md#downloads) lists where to download packages and their checksums.
