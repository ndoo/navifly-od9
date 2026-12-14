---
description: "Glossary of Jancar, AutoChips and MediaTek terms used for the Navifly OD9 and other JCAC10003 (AC8227L) head units, from AutoUpdate to METAZONE."
---

# Glossary

Vendor, platform and project terms that appear across these pages, with a link to the page that covers each in full.

## AutoUpdate

The folder name the vendor's USB update looks for on a FAT32 stick. An `AutoUpdate/` folder holds the system `update.img`, config, apps, boot logo, MCU images and panel parameters, and the unit installs it when the stick is inserted. `ATCUPG` and `RecoveryUpdate` are variants that force a service install or a reflash through recovery. See [Update mechanism](../software/update-mechanism.md).

## BROM

The MediaTek boot ROM's USB download mode, which reads and writes the eMMC through SP Flash Tool or mtkclient even when nothing on the eMMC boots. It is the last way back from a wiped preloader. See [BROM and SP Flash Tool](../guides/dumping.md#brom-and-sp-flash-tool).

## CONSYS

MediaTek's connectivity subsystem: one combo chip for Wi-Fi, Bluetooth, GPS and FM, driven by the `wmt_*` kernel modules. See [Radio](../hardware/radio.md).

## Hybrid package

A package built by `tools/ota/build_hybrid.sh` that carries a chosen system image together with the unit's own `BOOTIMG` and `LOGO` from its dump, so that a newer system keeps a kernel that drives the unit's touch controller and a boot splash that fits its panel. See [Building your own package](../guides/repacking.md).

## InterconnectAPP

The key in `ivi-customer.ini` that selects which phone-projection stack (CarPlay, Android Auto, mirroring) the unit installs and uses. See [Turning CarPlay and Android Auto on](../software/projection.md#turning-carplay-and-android-auto-on).

## JAC_8229

The board family of the JCAC10003 units, in revisions B1, B2, C1 and C2 and an E2 camera variant. See [Hardware overview](../hardware/overview.md).

## JCAC10003

Jancar's platform and project id for its AutoChips AC8227L head units, and the prefix of their firmware version string (`JCAC10003-OC2-V1.1.80R6-…`). The Navifly OD9 and some Mekede and Podofo units carry it. See [Identify your unit](identify.md) and [Firmware builds](../software/firmware-builds.md).

## LK

Little Kernel, the MediaTek bootloader that runs after the preloader, shows the boot splash from `LOGO`, reads the panel timing from `METAZONE` and starts the Linux kernel or the recovery. See [Partitions and boot chain](../software/partitions-and-boot.md).

## MCU

The separate microcontroller on the board that handles ignition (ACC), illumination, reverse, steering-wheel keys and the power sequence, and talks to the SoC over a serial port. Its firmware families are `JCCM10`, `JCCM20`, `JCMM30` and `JCST_8229E2_8T7`. See [Hardware overview](../hardware/overview.md).

## METAZONE

A small partition that holds unit-specific settings read by LK, the kernel and the vendor apps: the panel timing, the boot counter and the MFi chip address among them. See [Display](../hardware/display.md#timing-entries-in-metazone).

## Phenotype

Google Play services' store of server-set feature flags, kept in the database `phenotype.db`. On this Android 8.1 build an older table layout in it makes Play services retry one query without end. See [Play services settings loop](../modifications/play-services-loop.md).
