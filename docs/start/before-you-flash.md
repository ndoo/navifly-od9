# Updating and flashing JCAC10003 firmware

This document covers how a JCAC10003 unit takes an update (the USB `AutoUpdate/` package, the `update.img` inside it, and the MCU firmware), what to check before you flash, what went wrong when V1.1.80R6 was installed on an OD9, and how to roll back. The key point: the recovery installs any image that passes its signature and device check, so you have to verify compatibility yourself, and you need a dump of your own unit to go back to.

Confidence tags: **[OD9]** confirmed on an OD9 (including what the tested unit showed), **[JC]** from JCAC10003 firmware or dumps, **[AC]** general AC8227L, **[?]** unverified.

## The core rule

Firmware is not interchangeable across 8227L ODMs, and not freely across Jancar board, touch and MCU revisions. A JCAC10003 `update.img` is gated only by `ro.product.device == "8227L_demo"`, which is true for every 8227L_demo build, so the recovery installs a wrong image without verification. The checks below are the real constraints. Versions and download links are in [firmware.md](../software/firmware-builds.md).

## Before you flash

Take a full dump of your own unit first ([dumping.md](../guides/dumping.md)). It is the only source of your unit's own `BOOTIMG`, `METAZONE`, `LOGO` and `jancar` partitions, and the rollback depends on it.

1. **Platform.** The package must be `JCAC10003` (Jancar), board `JAC_8229`. Reject images from XY, Junsun, YT, FF5000, B100 and CVD; those are different ODMs on the same SoC.
2. **MCU family.** Read your MCU string in Settings (for example `JCMM30-…`); the package must support it. A system-only flash onto a mismatched MCU shows *"The MCU does not match the system…"*. `JCMM20` and `JCMM30` boards are not interchangeable, and the V1.1.80R6 package ships all four MCU images (`JCCM10`, `JCCM20`, `JCMM30`, `JCST_8229E2_8T7`), so confirm which one your unit takes.
3. **Panel and resolution.** Panel timing lives in `METAZONE` (`metazone.bin`) and `displayparams.json`, and the LK splash comes from `LOGO`. A package built for another panel can boot to a blank or garbled screen, so keep your own `METAZONE`, `LOGO` and `config/displayparams.json` from your dump when you are unsure. The OD9 panel is 1280×480.
4. **Touch driver.** Check that the package kernel has a driver for your touch IC: `tools/ota/kernel_has.py <boot.img> <your touch IC, e.g. jd9261t>`. If it reports none, keep your own `BOOTIMG` from your dump.
5. **Audio IC.** BD37534, TM2313 and NXP variants differ. The engineering menu "Audio IC" switch and the `[Audio_*]` sections of `ivi-config.ini` must match the fitted processor, or you get no sound or the wrong sound.
6. **Partition layout.** Compare the package's `scatter.txt` with your unit's `by-name` table from the dump. They must line up. On the tested OD9 all 25 partition start offsets (`/sys/class/block/mmcblk0p*/start`) equal those in V1.1.80R6's `scatter.txt`. **[OD9]**
7. **Direction of travel.** Prefer newer builds. Going backwards can leave the MCU newer than the system, so keep the matching MCU image if you need to re-flash it.
8. **Camera source.** V1.1.80R6's `ivi-customer.ini` sets `CustomAndroidVersion=15` and `BackCarVideoSource=1` (AHD). If your reverse camera is wired CVBS, set `BackCarVideoSource` back to `0` after updating.

Record the MCU version before you flash. The dump does not contain the MCU, and restoring an older MCU needs the matching `jacmcu.bin` from an older package.

## Why not other ODMs' images

The SoC is shared by many Chinese head-unit brands, and their images look interchangeable because they carry the same Android 8.1 base. Do not flash images from XY, Junsun, YT, FF5000, B100 or CVD units onto a JCAC10003 board. The Allwinner F133 units sold under the name "OD9" are a different SoC altogether and their firmware cannot run here.

Each of these differs between ODMs, and a wrong image gets the wrong version of all of them:

- **MCU and serial protocol.** The vehicle/power MCU speaks an ODM-specific protocol over `/dev/ttyMT0`; the service layer (`com.jancar.services`) of another ODM does not talk to it, so ACC, reverse, steering-wheel keys and illumination stop working.
- **Board wiring.** GPIO assignments, the audio IC, the amplifier control and the tuner differ per board, and the device tree (`ODMDTBO`) and the kernel carry them.
- **Panel timing.** `METAZONE` and the `LOGO` partition hold timing and splash for one panel, and a mismatch gives a blank, garbled or rotated screen.
- **Kernel drivers.** Touch and display drivers are compiled in per build. A kernel without your touch IC leaves the screen unresponsive.
- **Bootloader and partition layout.** LK, the preloader and the partition table must line up with the eMMC layout.

Recovery does not stop you. The package gate in `updater-script` is `ro.product.device == "8227L_demo"`, which every 8227L_demo build satisfies, so the recovery installs a wrong image without verification. The outcomes range from no touch or no sound, through a garbled or blank screen and an "MCU does not match the system" message, up to a hard brick when the preloader is overwritten. A brick of that kind is recoverable only through BROM with SP Flash Tool (see [dumping.md](../guides/dumping.md)).
