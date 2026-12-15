---
description: "Install a JCAC10003 firmware update on a Navifly OD9 or other AC8227L head unit from a USB stick, what broke with V1.1.80R6 on a JD9261T unit and how to fix it, and how to roll back."
---

# Updating and rolling back

This guide is for drivers who want to install a stock `JCAC10003` firmware package on a Navifly OD9 or a similar unit. It gives the USB procedure, describes what broke when V1.1.80R6 went onto the tested OD9 and how that was fixed, and lists the ways back. Work through [Before you flash](../start/before-you-flash.md) first, because the recovery installs images meant for other units and only a dump of your own unit gets you back. [Update mechanism](../software/update-mechanism.md) explains how the package and the recovery work. The measurements are from the tested OD9 going from V1.1.64R5 to V1.1.80R6.

## USB update

You need:

- a full dump of your unit ([Connecting to and dumping the unit](dumping.md)) and your MCU version written down;
- a package you have checked against your unit with the [checklist](../start/before-you-flash.md#checklist);
- a USB stick formatted as FAT32; sticks of 8 GB or smaller are reported to work best. **[JC]**

The steps are the vendor's own update route, as owners report it. **[JC]**

1. Copy the package's [`AutoUpdate/`](../start/glossary.md#autoupdate) folder to the root of the stick.
2. Insert the stick into the rear USB port of the running unit. The unit detects the folder and asks whether to update.
3. Accept. The unit reboots several times while it patches system and vendor and writes boot, LK, TEE, logo and DTBO. It may also update the MCU, and it resets the settings.
4. When Android is back, check the version string in Settings → About, then the touch screen, the reverse camera, the steering-wheel keys, CarPlay or Android Auto, and the sound.

A unit that shows the new version string and passes those checks is done. If the touch screen does not respond or the boot splash is garbled, continue with the next section.

## Known issues with V1.1.80R6

These problems appeared when V1.1.80R6 was installed on the tested OD9, which has a Jadard JD9261T touch controller and a 1280×480 panel. **[OD9]** That install did not use the USB stick: the package's `update.img` was installed through the recovery over ADB, as in [Install over ADB](repacking.md#install-over-adb). The reseller `config/`, apps and system UI files of the `AutoUpdate/` folder were therefore not applied, and `/jancar/config` stayed the unit's own. Android booted, and Wi-Fi, ADB and the MCU worked, but two things broke:

- **The touch screen did not respond.** The V1.1.80R6 kernel's Jadard driver (`jadard_tp`) supports only the JD9366T, so no driver binds the JD9261T. The unit's own kernel carries `jadard_tp2`, which supports both; [Kernels and touch drivers](../software/overview.md#kernels-and-touch-drivers) compares the two builds.
- **The boot splash was garbled and rotated by 90°.** The splash that [LK](../start/glossary.md#lk) draws comes from the package's `LOGO`, which does not fit this panel. The boot animation that follows it was correct.

After the install, `LK`, `ODMDTBO`, `ARM2`, `TEE1` and `TEE2` were byte-identical to the V1.1.64R5 dump, while `RECOVERY` and `BOOTIMG` had changed. The two boot images share the same ramdisk and device tree, both kernels carry the same modified gt9xx driver, and the six WMT kernel modules in `/vendor/lib/modules` are identical between the two versions. **[OD9]**

Whether the V1.1.64R5 recovery keeps `/data` across an install was not established on the tested OD9 **[?]**. The V1.1.80R6 recovery, which the package installs, wipes `/data` after every later install ([Stock recovery behaviour](../software/update-mechanism.md#stock-recovery-behaviour)). **[OD9]**

### Putting your own kernel and splash back

Write the `BOOTIMG.img` and `LOGO.img` of your dump back over the package's, following [Write a partition back over ADB](recovering.md#write-a-partition-back-over-adb). If the unit lost its Wi-Fi settings in the install, a USB mouse lets you rejoin the network without the touch screen. **[?]** After the reboot the tested OD9 ran the V1.1.80R6 system on its own kernel: Wi-Fi reconnected, `jadard_tp2` bound the controller at `0x68` and reported `IC ID: JD9261T` in `/proc/jadard_touch/debug`, and the touch interrupt ([EINT](../start/glossary.md#eint)21) was registered. **[OD9]**

A [hybrid package](../start/glossary.md#hybrid-package) carries your own `BOOTIMG` and `LOGO` from the start, so a unit updated with one never loses touch; [Building your own package](repacking.md) builds it.

V1.1.80R6 also sets the reverse camera input to AHD, and step 8 of the [checklist](../start/before-you-flash.md#checklist) has the setting for a CVBS camera.

## Rollback

The dump of your own unit is the rollback image. To go back after a V1.1.80R6 install, restore the ten partitions the update writes (`ANDROID`, `VENDOR`, `BOOTIMG`, `RECOVERY`, `LK`, `LOGO`, `ARM2`, `ODMDTBO`, `TEE1`, `TEE2`), plus `jancar` if the `AutoUpdate` installer changed `/jancar/config`. There are three routes:

1. **Write the partitions with `dd` over ADB**, as in [Write a partition back over ADB](recovering.md#write-a-partition-back-over-adb). The route needs a system that still boots. On the tested OD9 it was used for `LOGO`, `BOOTIMG` and `RECOVERY`, each write confirmed by hash. **[OD9]**
2. **Install a repacked package.** Repack the dumped images into an `AutoUpdate/` package that writes every partition raw with `package_extract_file` and is signed with the public test key, and install it from USB. [How the update packages are built](../software/packages.md) describes the package format. **[OD9]**
3. **Flash through BROM.** Write the raw images with SP Flash Tool, using a scatter file built from your unit's partition offsets. The route is the one that remains when the system does not boot, and it was not run on an OD9; see [BROM with SP Flash Tool or mtkclient](recovering.md#brom-with-sp-flash-tool-or-mtkclient). **[?]**

Restoring the MCU to an older version needs the matching `jacmcu.bin` from a package of that era. **[JC]**

## Not tested

- A full stock `AutoUpdate/` install from a USB stick, with its config, app and MCU parts, on the tested OD9. **[?]**
- Rollback through BROM. **[?]**
