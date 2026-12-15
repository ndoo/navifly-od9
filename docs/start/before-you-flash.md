---
description: "What to check before flashing a Navifly OD9 or other JCAC10003 (AC8227L) head unit, and why firmware from other AC8227L brands can brick it."
---

# Before you flash

This page is for drivers who are about to install firmware on a JCAC10003 unit. The stock recovery installs any image that passes its signature and device check, and both checks pass for images meant for other units, so you have to verify compatibility yourself and you need a dump of your own unit to go back to. The page explains what differs between units and gives the checklist to run before any flash. [Identify your unit](identify.md) shows how to read each value, and [Firmware builds](../software/firmware-builds.md) lists the versions and downloads. The measurements are from the tested OD9 with V1.1.80R6.

## Why images from other makers fail

The AC8227L is shared by many head-unit brands, and their images look interchangeable because they carry the same Android 8.1 base. Each board is designed by an [ODM](glossary.md#odm), here Jancar, and firmware is specific to the ODM and, within Jancar, to the board, touch and MCU revision. Images from XY, Junsun, YT, FF5000, B100 or CVD units do not fit a JCAC10003 board. The Allwinner F133 units sold under the name "OD9" use a different SoC, and their firmware cannot run here. **[JC]**

A wrong image brings the wrong version of each of these: **[JC]**

- **MCU and serial protocol.** The [MCU](glossary.md#mcu) speaks an ODM-specific protocol over `/dev/ttyMT0`. The service layer (`com.jancar.services`) of another ODM does not talk to it, so ignition sensing, reverse, steering-wheel keys and illumination stop working.
- **Board wiring.** GPIO assignments, the audio IC, the amplifier control and the tuner differ per board, and the device tree (`ODMDTBO`) and the kernel carry them.
- **Panel timing.** [`METAZONE`](glossary.md#metazone) and the `LOGO` partition hold timing and splash for one panel, and a mismatch gives a blank, garbled or rotated screen.
- **Kernel drivers.** Touch and display drivers are compiled in per build, and a kernel without your touch IC leaves the screen unresponsive.
- **Bootloader and partition layout.** [LK](glossary.md#lk), the preloader and the partition table must line up with the eMMC layout.

The recovery installs a wrong image without complaint, because the package gate in `updater-script` is `ro.product.device == "8227L_demo"`, which every 8227L_demo build satisfies. **[JC]** The outcomes range from no touch or no sound, through a garbled or blank screen and an "MCU does not match the system" message, up to a unit that no longer starts when the preloader is overwritten. The reported way back from an overwritten preloader is [BROM](glossary.md#brom) with SP Flash Tool, described in [Writing partitions back and recovering through BROM](../guides/recovering.md), and it was not run on an OD9. **[?]**

## Checklist

Take a full dump of your own unit first, as [Connecting to and dumping the unit](../guides/dumping.md) describes. It is the only source of your unit's own `BOOTIMG`, `METAZONE`, `LOGO` and `jancar` partitions, the exact build on your unit is usually not available online, and the rollback depends on it. Record the MCU version as well, because the dump does not contain the MCU firmware, and restoring an older MCU needs the matching `jacmcu.bin` from an older package.

1. **Platform.** The package must be `JCAC10003` (Jancar), board [`JAC_8229`](glossary.md#jac_8229).
2. **MCU family.** The package must carry an image for the family in your MCU string (for example `JCMM30-…`). A system-only flash onto a mismatched MCU shows *"The MCU does not match the system…"*. The families are not interchangeable, and the V1.1.80R6 package ships all four images (`JCCM10`, `JCCM20`, `JCMM30`, `JCST_8229E2_8T7`), so confirm which one your unit takes. **[JC]**
3. **Panel and resolution.** Panel timing lives in `METAZONE` (`metazone.bin`) and `displayparams.json`, and the LK splash comes from `LOGO`. A package built for another panel can boot to a blank or garbled screen, so keep your own `METAZONE`, `LOGO` and `config/displayparams.json` from your dump when you are unsure. **[JC]**
4. **Touch driver.** Check that the package kernel has a driver for your touch IC with `tools/ota/kernel_has.py`, as in [Check a kernel for your touch driver](identify.md#check-a-kernel-for-your-touch-driver). If it reports none, keep your own `BOOTIMG` from your dump.
5. **Audio IC.** The engineering menu "Audio IC" switch and the `[Audio_*]` sections of `ivi-config.ini` must match the fitted sound processor (BD37534, TM2313 or an NXP part), or you get no sound or the wrong sound. **[JC]**
6. **Partition layout.** Compare the package's `scatter.txt` with your unit's `by-name` table from the dump; they must line up. On the tested OD9 all 25 partition start offsets (`/sys/class/block/mmcblk0p*/start`) equal those in V1.1.80R6's `scatter.txt`. **[OD9]**
7. **Direction of travel.** Prefer a build with a higher version than the one on the unit. Going backwards can leave the MCU ahead of the system, so keep the matching MCU image if you need to re-flash it. **[JC]**
8. **Camera source.** V1.1.80R6's `ivi-customer.ini` sets `BackCarVideoSource=1`, which selects an [AHD](glossary.md#ahd-and-cvbs) camera. If your reverse camera is wired as CVBS (composite), set `BackCarVideoSource` back to `0` after updating. **[JC]**
9. **Preloader and MCU.** Never flash another unit's preloader, and never interrupt an MCU update: a half-written MCU image leaves the unit without power or ignition control. **[JC]**

[Updating and rolling back](../guides/updating.md) describes the install itself and the way back.
