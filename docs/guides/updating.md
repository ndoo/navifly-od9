---
description: "Install a JCAC10003 firmware update on a Navifly OD9 or other AC8227L head unit from a USB stick, what broke with V1.1.80R6 on a JD9261T unit and how to fix it, and how to roll back."
---

# Updating and rolling back

This guide installs a `JCAC10003` firmware package on a Navifly OD9 or a similar unit, describes what broke when the newest package, V1.1.80R6, went onto the tested OD9 and how it was fixed, and lists the ways back. Work through [Before you flash](../start/before-you-flash.md) first: the recovery installs images meant for other units, and only a dump of your own unit gets you back. How the package and the recovery work is in [Update mechanism](../software/update-mechanism.md).

Tags as in [the index](../index.md#confidence-tags); measurements on the tested OD9 going from V1.1.64R5 to V1.1.80R6.

## USB update

Format a USB stick as FAT32 (8 GB or smaller works best), copy the package's [`AutoUpdate/`](../start/glossary.md#autoupdate) folder to the root, and insert the stick into the rear USB on a running unit. The unit detects it and prompts; accept. It reboots several times, patches system and vendor, writes boot, LK, TEE, logo and DTBO, may flash the MCU, and resets settings. Afterwards check the version string, camera, steering-wheel keys, CarPlay or Android Auto, and audio.

## Known issues with V1.1.80R6

These are the problems found when V1.1.80R6 was installed on an OD9 with a Jadard JD9261T touch controller and a 1280×480 panel. **[OD9]**

The package's `update.img` was installed through recovery (block map from `uncrypt`, `--update_package=@/cache/recovery/block.map`), and the reseller `config/`, apps and systemui from the `AutoUpdate/` folder were not applied, so `/jancar/config` stayed the unit's own. Android booted, and Wi-Fi, ADB and the MCU worked, but two things broke:

- **Touch is dead.** The V1.1.80R6 kernel's Jadard driver (`jadard_tp`) supports only the JD9366T, so no driver binds the JD9261T and the controller is never initialised. The unit's own kernel carries `jadard_tp2`, which supports both; [Kernels and touch drivers](../software/overview.md#kernels-and-touch-drivers) compares the two builds.
- **The LK splash is garbled and rotated 90°** with the package `LOGO`. The boot animation is correct.

After the install, `LK`, `ODMDTBO`, `ARM2`, `TEE1` and `TEE2` were byte-identical to the V1.1.64R5 dump, while `RECOVERY` and `BOOTIMG` had changed. The two boot images share the same ramdisk and DTB, both kernels carry the same modified gt9xx driver, and the six WMT kernel modules in `/vendor/lib/modules` are identical between the two versions. The stock recovery also wiped `/data` after the install; see [Stock recovery behaviour](../software/update-mechanism.md#stock-recovery-behaviour).

**Fix.** Write your own `LOGO.img` and `BOOTIMG.img` from your dump back over the package's, with the eMMC write protection lifted for `BOOTIMG` ([eMMC write protection](../software/partitions-and-boot.md#emmc-write-protection)). After a reboot the OD9 runs V1.1.80R6 userspace on its own kernel, Wi-Fi reconnects, `jadard_tp2` binds the controller at 0x68 and reports `IC ID: JD9261T` in `/proc/jadard_touch/debug`, and the touch interrupt (EINT21) is registered. The commands are in [repacking.md](repacking.md). A [hybrid package](../start/glossary.md#hybrid-package) keeps your own `BOOTIMG` and `LOGO` from the start, so this step falls away.

V1.1.80R6 also sets the reverse camera input to AHD; the [checklist](../start/before-you-flash.md#checklist) has the setting for a CVBS camera.

## Rollback

The dump of your own unit is the rollback image. To go back after a V1.1.80R6 install, restore the ten partitions the update writes (`ANDROID`, `VENDOR`, `BOOTIMG`, `RECOVERY`, `LK`, `LOGO`, `ARM2`, `ODMDTBO`, `TEE1`, `TEE2`), plus `jancar` if the `AutoUpdate` installer changed `/jancar/config`. There are three ways:

1. **Write the partitions with `dd` over ADB.** With the unit booted and root, write each dumped image back onto its `by-name` partition and reboot. This is the quickest route and needs a system that still boots. `LOGO` takes the write directly, while `BOOTIMG` needs the [eMMC write protection](../software/partitions-and-boot.md#emmc-write-protection) lifted, and other partitions may be on the same protected list. `dd` exits 0 even when the write is refused, so re-hash each partition after writing. **[OD9]** This route was used for `LOGO`, `BOOTIMG` and `RECOVERY`, each write verified by hash.
2. **Install a repacked package.** Repack the dumped images into an `AutoUpdate/` package (raw `package_extract_file` writes for every partition, signed with the public test key) and install it from USB; see [repacking.md](repacking.md). **[OD9]**
3. **Flash through BROM.** Write the raw images with SP Flash Tool using a scatter built from your unit's partition offsets. This works even when the system no longer boots; see [BROM and SP Flash Tool](dumping.md#brom-and-sp-flash-tool).

Restoring the MCU to an older version needs the matching `jacmcu.bin` from a package of that era.
