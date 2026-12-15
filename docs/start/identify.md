---
description: "How to tell which Navifly OD9 / Jancar JCAC10003 (AC8227L) head unit you have, its MCU family, touch controller, panel and audio chip, before you choose firmware."
---

# Identify your unit

This page is for drivers who want to know which head unit they have before they update or modify it. Firmware is specific to the [ODM](glossary.md#odm) that built the board, and within one Jancar board it is also specific to the touch controller and the [MCU](glossary.md#mcu) family, so each value below can make an otherwise matching image unusable on your unit. Collect them before you choose a package or follow a guide here; [Before you flash](before-you-flash.md) explains what each mismatch breaks. The examples are from the tested OD9.

## What to check

- **Version string.** Settings → About shows the full string, for example `JCAC10003-OC2-V1.1.64R5-250520_0757`. The prefix must be [`JCAC10003-`](glossary.md#jcac10003): a different platform id means a different ODM, and a string starting `F133-` belongs to the Allwinner unit also sold as "OD9", which these pages do not cover. Mekede and Podofo units can carry the same string. **[JC]** [Firmware builds](../software/firmware-builds.md#version-string-decode) decodes its parts.
- **MCU string.** Settings → About also shows the MCU version, for example `JCMM30-…`. Its first part is the MCU family (`JCCM10`, `JCCM20`, `JCMM30` or `JCST_8229E2_8T7`), and a package must carry an image for that family. **[JC]**
- **Touch controller.** With ADB root, `adb shell su 0 cat /proc/jadard_touch/debug` prints an `IC ID` line when a Jadard driver has bound, and the tested OD9 prints `JD9261T`. **[OD9]** `adb shell getevent -i` lists the input devices by name and works for any controller. [Connecting to and dumping the unit](../guides/dumping.md) shows how to reach the unit over ADB.
- **Panel resolution.** The panel of the tested OD9 is 1280×480 **[OD9]**, and the firmware also ships profiles for 1024×768, 1280×720 and 1600×600 **[JC]**. [Display](../hardware/display.md) shows where the panel timing and the boot splash are stored.
- **Audio IC.** The engineering menu "Audio IC" switch shows which sound processor is set (BD37534, TM2313 or an NXP part), and `ivi-config.ini` carries a matching `[Audio_*]` section. **[JC]** [Audio](../hardware/audio.md) shows how to confirm the fitted chip on the I²C bus.
- **Product device.** `adb shell getprop ro.product.device` returns `8227L_demo` on every 8227L_demo build, whichever ODM made it, so it does not tell units apart. **[JC]**

## Check a kernel for your touch driver

Before you install a package, check that its kernel has a driver for your touch controller. The command needs the package's `boot.img` and the repository on a computer with Python 3:

```sh
tools/ota/kernel_has.py <boot.img> jd9261t     # replace jd9261t with your touch IC
```

The script prints how often the string occurs in the kernel, and a count of zero means that kernel has no driver for your controller. The V1.1.80R6 kernel has no driver for the JD9261T of the tested OD9 ([Kernels and touch drivers](../software/overview.md#kernels-and-touch-drivers)). **[OD9]** With a count of zero, keep your own `BOOTIMG` from your dump, either by building a [hybrid package](glossary.md#hybrid-package) as in [Building your own package](../guides/repacking.md), or by writing it back after the install as in [Updating and rolling back](../guides/updating.md).
