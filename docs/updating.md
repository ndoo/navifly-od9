# Updating and flashing JCAC10003 firmware

This document covers how a JCAC10003 unit takes an update (the USB `AutoUpdate/` package, the `update.img` inside it, and the MCU firmware), what to check before you flash, what went wrong when V1.1.80R6 was installed on an OD9, and how to roll back. The key point: the recovery installs any image that passes its signature and device check, so you have to verify compatibility yourself, and you need a dump of your own unit to go back to.

Confidence tags: **[OD9]** confirmed on an OD9 (including what the tested unit showed), **[JC]** from JCAC10003 firmware or dumps, **[AC]** general AC8227L, **[?]** unverified.

## The core rule

Firmware is not interchangeable across 8227L ODMs, and not freely across Jancar board, touch and MCU revisions. A JCAC10003 `update.img` is gated only by `ro.product.device == "8227L_demo"`, which is true for every 8227L_demo build, so the recovery installs a wrong image without verification. The checks below are the real constraints. Versions and download links are in [firmware.md](firmware.md).

## Before you flash

Take a full dump of your own unit first ([dumping.md](dumping.md)). It is the only source of your unit's own `BOOTIMG`, `METAZONE`, `LOGO` and `jancar` partitions, and the rollback depends on it.

1. **Platform.** The package must be `JCAC10003` (Jancar), board `JAC_8229`. Reject images from XY, Junsun, YT, FF5000, B100 and CVD; those are different ODMs on the same SoC.
2. **MCU family.** Read your MCU string in Settings (for example `JCMM30-…`); the package must support it. A system-only flash onto a mismatched MCU shows *"The MCU does not match the system…"*. `JCMM20` and `JCMM30` boards are not interchangeable, and the V1.1.80R6 package ships all four MCU images (`JCCM10`, `JCCM20`, `JCMM30`, `JCST_8229E2_8T7`), so confirm which one your unit takes.
3. **Panel and resolution.** Panel timing lives in `METAZONE` (`metazone.bin`) and `displayparams.json`, and the LK splash comes from `LOGO`. A package built for another panel can boot to a blank or garbled screen, so keep your own `METAZONE`, `LOGO` and `config/displayparams.json` from your dump when you are unsure. The OD9 panel is 1280×480.
4. **Touch driver.** Check that the package kernel has a driver for your touch IC: `tools/ota/kernel_has.py <boot.img> <your touch IC, e.g. jd9261t>`. If it reports none, keep your own `BOOTIMG` from your dump.
5. **Audio IC.** BD37534, TM2313 and NXP variants differ. The engineering menu "Audio IC" switch and the `[Audio_*]` sections of `ivi-config.ini` must match the fitted processor, or you get no sound or the wrong sound.
6. **Partition layout.** Compare the package's `scatter.txt` with your unit's `by-name` table from the dump. They must line up. On the tested OD9 all 25 partition start offsets (`/sys/class/block/mmcblk0p*/start`) equal those in V1.1.80R6's `scatter.txt`. **[OD9]**
7. **Direction of travel.** Prefer newer builds. Going backwards can leave the MCU newer than the system, so keep the matching MCU image if you need to re-flash it.
8. **Camera source.** V1.1.80R6's `ivi-customer.ini` sets `CustomAndroidVersion=15` and `BackCarVideoSource=1` (AHD). If your reverse camera is wired CVBS, set `BackCarVideoSource` back to `0` after updating.

Record the MCU version before you flash. The dump does not contain the MCU, and restoring an older MCU needs the matching `jacmcu.bin` from an older package.

## USB update

Format a USB stick as FAT32 (8 GB or smaller works best), copy the package's `AutoUpdate/` folder to the root, and insert the stick into the rear USB on a running unit. The unit detects it and prompts; accept. It reboots several times, patches system and vendor, writes boot, LK, TEE, logo and DTBO, may flash the MCU, and resets settings. Afterwards check the version string, camera, steering-wheel keys, CarPlay or Android Auto, and audio.

### AutoUpdate layout

```
AutoUpdate/
  system/update.img   ← the full block-OTA zip (see below)
  config/             ← iviconfig.zip (pw jancar) + default_logo.png (1280×720)
  apk/*.apk           ← apps auto-installed into the system
  logo/logo.bmp       ← boot logo (also selectable via 56789 after flashing)
  mcu/<family>/       ← MCU images, one folder per family
  parameter/metazone.bin  ← panel/boot config (unit-specific; flash only your own)
  ui/                 ← ivi-launcher.apk, ivi-systemui.apk, bootanimation.zip + update_* scripts (run by jancar_cmd.sh)
  copyfile/           ← (unused)
```

**[JC]** A package does not have to include every folder. A package with only `config/` and `ui/` containing a new `default_logo.png` and `bootanimation.zip` updates only those.

### AutoUpdate, ATCUPG and RecoveryUpdate

- **`AutoUpdate`** starts by itself from USB and also updates the MCU. It does not wipe `cache` or `userdata` unless the package carries `cache.img`, `userdata` or `recovery.img` (4pda FAQ 1080009, #29). **[JC]**
- **`ATCUPG`** (also written `ACUPG`) is the forced service package. It starts through the five-finger touch and rewrites cache and userdata clean. **[JC]**
- **`RecoveryUpdate`** forces a reflash through recovery and is the route used for unbricking. Renaming `AutoUpdate` to `RecoveryUpdate` selects it, and if both folders are present `RecoveryUpdate` wins. Recovery reads `…/RecoveryUpdate/system/update.img`. **[JC]**

The firmware scans the USB mounts `/storage/udisk0` to `/storage/udisk2`. An MCU mismatch after a system-only update shows *"The MCU does not match the system, please upgrade the MCU!!!"*.

## update.img format

`update.img` is an AOSP block-based OTA zip (`ota-type=BLOCK`) signed by SignApk with the public AOSP test key. The key is published, so the signature proves nothing about who built the package; see [keys-and-passwords.md](keys-and-passwords.md) for the otacert fingerprint. A repacked or modified OTA therefore installs through stock recovery, which is what [repacking.md](repacking.md) relies on. **[OD9]**

It contains `system.new.dat.br` and `vendor.new.dat.br` (brotli, block OTA) plus the raw images `boot.img`, `lk.img`, `recovery.img`, `tee.img`, `arm2.bin`, `logo.bin` and `odmdtbo.img`. The `updater-script` gates on `ro.product.device == "8227L_demo"`, writes each raw image to its `by-name` partition, patches system and vendor with `block_image_update`, and switches the active `TEE1`/`TEE2` copy.

What V1.1.80R6's `updater-script` writes:

- `ANDROID` and `VENDOR` as block OTA;
- `BOOTIMG`, `RECOVERY`, `LK`, `LOGO`, `ARM2`, `ODMDTBO`, `TEE1` and `TEE2` as raw images.

It does not write the preloader, `METAZONE`, `NVRAM` or `jancar`. The package's separate `config/` folder and the MCU image are applied outside the `updater-script`, by the `AutoUpdate` installer. The V1.1.30R5 script in `reference/firmware/V1.1.30R5-deepcuts/updater-script` has the same shape.

## MCU firmware

The MCU image is `/jancar/mcu/jacmcu.bin`, flashed by `com.jancar.services` (service `chg_mcu_val`, `/vendor/bin/chg_mcu_val`, started on `sys.boot_completed`). The four family images live in `vendor/data/mcu/<family>/jacmcu.bin` inside the system image. Never interrupt an MCU flash: a half-written MCU image leaves the unit without power or ACC control.

## Known issues

These are the problems found when V1.1.80R6 (the newest package) was installed on an OD9 with a Jadard JD9261T touch controller and a 1280×480 panel. **[OD9]**

The package's `update.img` was installed through recovery (block map from `uncrypt`, `--update_package=@/cache/recovery/block.map`), and the reseller `config/`, apps and systemui from the `AutoUpdate/` folder were not applied, so `/jancar/config` stayed the unit's own. Android booted, and Wi-Fi, ADB and the MCU worked, but two things broke:

- **Touch is dead.** The JD9261T (BOE panel, touch firmware `0x6600`) sits at I2C bus 2, address 0x68. The device tree describes it as `cap_touch@5d` (`mediatek,cap_touch`), and the MTK tpd framework tries gt9xx, jadard, fts and synaptics against that node in turn; the driver that binds moves the client to its own address. The V1.1.80R6 kernel (built 2025-11-18 by `jac0416@jacxp`) has a Jadard driver (`jadard_tp`) that supports only the JD9366T, so no driver binds and the controller is never initialised.
- **The LK splash is garbled and rotated 90°** with the package `LOGO`. The boot animation is correct.

The OD9's own kernel (built 2026-01-06 by `xiezhenhua@jac`) carries `jadard_tp2`, which supports both the JD9366T and the JD9261T, and an `axs_ts` driver for an AXS15260 controller. Both kernels share the same modified gt9xx driver.

After the install:

- `LK`, `ODMDTBO`, `ARM2`, `TEE1` and `TEE2` were byte-identical to the V1.1.64R5 dump;
- `RECOVERY` and `BOOTIMG` had changed;
- the two boot images share the same ramdisk and DTB, and the six WMT kernel modules in `/vendor/lib/modules` are identical between the two versions.

**Fix.** Write your own `LOGO.img` and `BOOTIMG.img` from your dump back over the package's. `BOOTIMG` needs the eMMC write protection lifted (`sw_wp_en`, see Rollback). After a reboot the OD9 runs V1.1.80R6 userspace on its own kernel, Wi-Fi reconnects, `jadard_tp2` binds the controller at 0x68 and reports `IC ID: JD9261T` in `/proc/jadard_touch/debug`, and the touch interrupt (EINT21) is registered. Alternatively, build a hybrid package that keeps your own `BOOTIMG` and `LOGO` from the start; the procedure is in [repacking.md](repacking.md).

**Recovery behaviour.** The stock V1.1.80R6 recovery has two traits that matter for unattended or repeated installs:

- It wipes `/data` and `/cache` after every successful `--update_package` install, with no flag or package file to prevent it. Wi-Fi, Bluetooth pairings, accounts and app data go, while `/jancar/config` survives on its own partition.
- It does not reboot after a failed install. It prints `Please pull out the Update device and reboot!!!` and waits, so the unit stays off the network until someone reboots it at the screen.

[repacking.md](repacking.md) describes a patched recovery that reboots after a failure and keeps `/data` after a success. Any package that carries a `recovery.img`, as every stock package does, replaces the patched recovery with the stock one.

**Camera source.** V1.1.80R6 sets `BackCarVideoSource=1` (AHD); set it back to `0` for a CVBS camera.

## Rollback

The dump of your own unit is the rollback image. To go back after a V1.1.80R6 install, restore the ten partitions the update writes (`ANDROID`, `VENDOR`, `BOOTIMG`, `RECOVERY`, `LK`, `LOGO`, `ARM2`, `ODMDTBO`, `TEE1`, `TEE2`), plus `jancar` if the `AutoUpdate` installer changed `/jancar/config`. There are three ways.

1. **Write the partitions with `dd` over ADB.** With the unit booted and root, write each dumped image back onto its `by-name` partition and reboot. This is the quickest route and needs a system that still boots. It works directly for `LOGO`. For `BOOTIMG` the MSDC driver aborts every write (`[MSDC_WP]the wp partiton BOOTIMG will be write/erase ... force fail`) while `/sys/kernel/debug/mmc0/sw_wp_en` is `1`, its value at every boot. Write `0` there, write the image, then write `1` back. `dd` and `cat` exit 0 even when the write is refused, so re-hash each partition after writing. Other partitions may be on the same protected list. **[OD9]** This route was used for `LOGO`, `BOOTIMG` and `RECOVERY`, each write verified by hash.
2. **Install a repacked package.** Repack the dumped images into an `AutoUpdate/` package (raw `package_extract_file` writes for every partition, signed with the public test key) and install it from USB; see [repacking.md](repacking.md). **[OD9]**
3. **Flash through BROM.** Write the raw images with SP Flash Tool using a scatter built from your unit's partition offsets. This works even when the system no longer boots; see [dumping.md](dumping.md) for the test-point method.

Restoring the MCU to an older version needs the matching `jacmcu.bin` from a package of that era.
