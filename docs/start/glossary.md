---
description: "Glossary of Jancar, AutoChips and MediaTek terms used for the Navifly OD9 and other JCAC10003 (AC8227L) head units, from ACC to WwR MTK."
---

# Glossary

This page is for every reader: it explains the vendor, platform and project terms that appear across these pages and links each to the page that covers it in full.

## ACC

The accessory line of the car's ignition switch, which carries 12 V while the key is in the accessory or run position. The unit's [MCU](#mcu) watches it to start and shut down the unit. See [Rear connectors and wiring](../hardware/wiring.md).

## AHD and CVBS

Two analogue video formats for the reverse camera. CVBS is standard-definition composite video, and AHD (Analog High Definition) carries 720p or 1080p over the same kind of cable. The unit's decoder accepts both, and the `BackCarVideoSource` key in `ivi-customer.ini` selects which one it expects. **[JC]** See [Rear connectors and wiring](../hardware/wiring.md).

## ATC

Short for AutoChips, the SoC maker, in the names of its own software. On these pages "the ATC stack" is the AutoChips CarPlay and Android Auto software that ships in the stock image (`CarplayService`, `ivi-AndroidAuto`, `AtciService`). **[JC]** See [CarPlay and Android Auto](../software/projection.md).

## AutoAI

The vendor of the CAN-box software stack (`com.autoai.canbus`) that `ivi-canbus` uses, and of the servers that update CAN-box firmware. **[JC]** See [Rear connectors and wiring](../hardware/wiring.md) and [Keys and passwords](../software/keys-and-passwords.md).

## AutoUpdate

The folder name the vendor's USB update looks for on a FAT32 stick. An `AutoUpdate/` folder holds the system `update.img`, config, apps, boot logo, MCU images and panel parameters, and the unit installs it when the stick is inserted. `ATCUPG` and `RecoveryUpdate` are variants that force a service install or a reflash through recovery. See [Update mechanism](../software/update-mechanism.md).

## BROM

The MediaTek boot ROM's USB download mode, which reads and writes the eMMC through SP Flash Tool or mtkclient even when nothing on the eMMC boots. It is the last way back from a wiped preloader. See [Writing partitions back and recovering through BROM](../guides/recovering.md).

## CONSYS

MediaTek's connectivity subsystem: one combo chip for Wi-Fi, Bluetooth, GPS and FM, driven by the `wmt_*` kernel modules. See [Radio](../hardware/radio.md).

## Deepcuts

The name these pages use for `deepcuts-20240718.rar`, a community package from the XDA forums that installs stock V1.1.30R5 with a config overlay that turns on CarPlay and Android Auto. **[JC]** See [Firmware builds](../software/firmware-builds.md).

## EasyConnection

A phone-mirroring app (`net.easyconn`) from CarBit, one of the projection stacks the firmware can select with [`InterconnectAPP`](#interconnectapp). **[JC]** See [CarPlay and Android Auto](../software/projection.md).

## EINT

An external interrupt line of the SoC. The device tree assigns one to each interrupt source on the board, for example EINT21 to the touch controller's interrupt on the tested OD9. **[OD9]** See [Hardware overview](../hardware/overview.md).

## Hybrid package

A package built by `tools/ota/build_hybrid.sh` that carries a chosen system image together with the unit's own `BOOTIMG` and `LOGO` from its dump, so that a different system keeps a kernel that drives the unit's touch controller and a boot splash that fits its panel. See [Building your own package](../guides/repacking.md).

## InterconnectAPP

The key in `ivi-customer.ini` that selects which phone-projection stack (CarPlay, Android Auto, mirroring) the unit installs and uses. See [Turning CarPlay and Android Auto on](../software/projection.md#turning-carplay-and-android-auto-on).

## JAC_8229

The board family of the JCAC10003 units, in revisions B1, B2, C1 and C2 and an E2 camera variant. See [Hardware overview](../hardware/overview.md).

## JCAC10003

Jancar's platform and project id for its AutoChips AC8227L head units, and the prefix of their firmware version string (`JCAC10003-OC2-V1.1.80R6-…`). The Navifly OD9 and some Mekede and Podofo units carry it. See [Identify your unit](identify.md) and [Firmware builds](../software/firmware-builds.md).

## LibreHU

A community project that publishes research and code for AC8227L head units, among them an MCU protocol description and a kernel source tree. See [Related projects and credits](../related-projects.md).

## LK

Little Kernel, the MediaTek bootloader that runs after the preloader, shows the boot splash from `LOGO`, reads the panel timing from `METAZONE` and starts the Linux kernel or the recovery. See [Partitions and boot chain](../software/partitions-and-boot.md).

## MCU

The separate microcontroller on the board that handles ignition ([ACC](#acc)), illumination, reverse, steering-wheel keys and the power sequence, and talks to the SoC over a serial port. Its firmware families are `JCCM10`, `JCCM20`, `JCMM30` and `JCST_8229E2_8T7`. See [Hardware overview](../hardware/overview.md).

## METAZONE

A small partition that holds unit-specific settings read by LK, the kernel and the vendor apps: the panel timing, the boot counter and the MFi chip address among them. See [Display](../hardware/display.md#timing-entries-in-metazone).

## MFi

Apple's "Made for iPhone" accessory programme. CarPlay requires an Apple authentication coprocessor in the accessory, and the tested OD9 has one on I²C bus 3 at `0x11`. **[OD9]** See [CarPlay and Android Auto](../software/projection.md#apple-authentication-mfi).

## ODM

Original design manufacturer: the company that designs and builds a board that several brands then sell under their own names. Jancar is the ODM of the JCAC10003 units. **[JC]** See [Before you flash](before-you-flash.md).

## Phenotype

Google Play services' store of server-set feature flags, kept in the database `phenotype.db`. On this Android 8.1 build an older table layout in it makes Play services retry one query without end. See [Play services settings loop](../modifications/play-services-loop.md).

## Quick boot

AutoChips' name for standby: after ignition off the unit sleeps with its memory kept and wakes without a reboot. The `QB_` in broadcast and property names stands for it. **[code]** See [Ignition off and quick boot](../software/quick-boot.md).

## SpeedPlay

A CarPlay and Android Auto app (`com.suding.speedplay`) with its own native libraries, one of the projection stacks the firmware can select with [`InterconnectAPP`](#interconnectapp). **[JC]** See [CarPlay and Android Auto](../software/projection.md).

## sw_wp_en

The switch of the kernel's eMMC write protection, at `/sys/kernel/debug/mmc0/sw_wp_en`. While it reads `1`, its value at every boot, the kernel drops writes from Android to protected partitions such as `BOOTIMG`. **[OD9]** See [eMMC write protection](../software/partitions-and-boot.md#emmc-write-protection).

## SWC

Steering-wheel control: the audio and phone keys on the steering wheel, which reach the unit either as resistance values on the KEY1 and KEY2 harness wires or through a CAN box. See [Rear connectors and wiring](../hardware/wiring.md).

## Tmax

The phone-mirroring stack (`钛马星`, Taimaxing) that [`InterconnectAPP`](#interconnectapp) values `0` and `1` select. **[JC]** See [CarPlay and Android Auto](../software/projection.md).

## tpd

The touch panel driver framework of MediaTek kernels. It tries each compiled-in touch driver in turn against one device-tree node and keeps the one that binds. See [Kernels and touch drivers](../software/overview.md#kernels-and-touch-drivers).

## uncrypt

The Android tool that writes a block map of an update package stored on `/data`, so that the recovery can read the package from the raw partition. The ADB install route on these pages runs it before rebooting into recovery. See [Building your own package](../guides/repacking.md).

## WwR MTK

A Windows tool for MediaTek devices that analyses a preloader dump and builds a scatter file from it. See [Writing partitions back and recovering through BROM](../guides/recovering.md).
