---
description: "How to tell which Navifly OD9 / Jancar JCAC10003 (AC8227L) head unit you have, its MCU family, touch controller, panel and audio chip, before you choose firmware."
---

# Identify your unit

Firmware is not interchangeable between ODMs on the AC8227L, and not even between the touch-controller and MCU variants of one Jancar board. Collect the facts below before you choose a package or follow a guide here, because each of them can make an otherwise matching image unusable on your unit. [Before you flash](before-you-flash.md) explains what each mismatch breaks.

Tags as in [the index](../index.md#confidence-tags); the examples are from the tested OD9.

## What to check

- **Version string.** Settings → About shows the full string, for example `JCAC10003-OC2-V1.1.64R5-250520_0757`. The prefix must be [`JCAC10003-`](glossary.md#jcac10003); a different platform id means a different ODM, and a string starting `F133-` is the Allwinner unit also sold as "OD9", to which nothing here applies. Mekede and Podofo units can carry the same string. [Firmware builds](../software/firmware-builds.md#version-string-decode) decodes its parts.
- **MCU string.** Settings → About also shows the [MCU](glossary.md#mcu) version, for example `JCMM30-…`. A package must carry an image for your MCU family, and `JCMM20` and `JCMM30` boards are not interchangeable. **[JC]**
- **Touch controller.** With ADB root, `adb shell su 0 cat /proc/jadard_touch/debug` prints an `IC ID` line when a Jadard driver has bound; the tested OD9 prints `JD9261T`, which the V1.1.80R6 kernel does not support ([Kernels and touch drivers](../software/overview.md#kernels-and-touch-drivers)). `adb shell getevent -i` lists the input devices by name and works for any controller. [Connecting and dumping](../guides/dumping.md) shows how to reach the unit over ADB.
- **Panel resolution.** The OD9 panel is 1280×480; the firmware also ships profiles for 1024×768, 1280×720 and 1600×600. Panel timing lives in [`METAZONE`](glossary.md#metazone) and the LK splash in `LOGO` ([Display](../hardware/display.md)).
- **Audio IC.** The engineering menu "Audio IC" switch shows which processor is set (BD37534, TM2313 or an NXP part), and `ivi-config.ini` carries a matching `[Audio_*]` section. [Audio](../hardware/audio.md) shows how to confirm the fitted chip on the I²C bus.
- **Product device.** `adb shell getprop ro.product.device` returns `8227L_demo` on every 8227L_demo build, so it does not tell ODMs apart.

## Check a kernel for your touch driver

Before you install a package, check that its kernel has a driver for your touch controller:

```bash
tools/ota/kernel_has.py <boot.img> jd9261t     # replace jd9261t with your touch IC
```

A zero count means that kernel has no driver for your controller. Keep your own `BOOTIMG` from your dump then, either by building a [hybrid package](glossary.md#hybrid-package) ([Building your own package](../guides/repacking.md)) or by writing it back after the install ([Updating and rolling back](../guides/updating.md)).
