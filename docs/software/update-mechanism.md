---
description: "How a Navifly OD9 or other JCAC10003 (AC8227L) head unit takes a firmware update - AutoUpdate, ATCUPG and RecoveryUpdate folders, the update.img OTA format, stock recovery behaviour and MCU firmware."
---

# Update mechanism

This page describes how a JCAC10003 unit takes an update: the USB [`AutoUpdate`](../start/glossary.md#autoupdate) folder and its variants, the `update.img` OTA inside it, how the stock recovery behaves, and how the [MCU](../start/glossary.md#mcu) firmware is flashed. What to check before you flash is in [Before you flash](../start/before-you-flash.md), and the step-by-step install and rollback are in [Updating and rolling back](../guides/updating.md).

Tags as in [the index](../index.md#confidence-tags); recovery behaviour observed on the tested OD9 with the V1.1.80R6 recovery.

## AutoUpdate layout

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

A package does not have to include every folder. A package with only `config/` and `ui/` containing a new `default_logo.png` and `bootanimation.zip` updates only those. **[JC]**

## AutoUpdate, ATCUPG and RecoveryUpdate

- **`AutoUpdate`** starts by itself from USB and also updates the MCU. It does not wipe `cache` or `userdata` unless the package carries `cache.img`, `userdata` or `recovery.img` (4pda FAQ 1080009, #29). **[JC]**
- **`ATCUPG`** (also written `ACUPG`) is the forced service package. It starts through the five-finger touch and rewrites cache and userdata clean. **[JC]**
- **`RecoveryUpdate`** forces a reflash through recovery and is the route used for unbricking. Renaming `AutoUpdate` to `RecoveryUpdate` selects it, and if both folders are present `RecoveryUpdate` wins. Recovery reads `…/RecoveryUpdate/system/update.img`. **[JC]**

The firmware scans the USB mounts `/storage/udisk0` to `/storage/udisk2`. An MCU mismatch after a system-only update shows *"The MCU does not match the system, please upgrade the MCU!!!"*.

## update.img format

`update.img` is an AOSP [block-based OTA](https://source.android.com/docs/core/ota) zip (`ota-type=BLOCK`) signed by SignApk with the public AOSP test key. The key is published, so the signature proves nothing about who built the package; [Keys and passwords](keys-and-passwords.md#signing-keys) gives the otacert fingerprint. A repacked or modified OTA therefore installs through the stock recovery, which is what [Building your own firmware package](../guides/repacking.md) relies on. **[OD9]**

It contains `system.new.dat.br` and `vendor.new.dat.br` (brotli, block OTA) plus the raw images `boot.img`, `lk.img`, `recovery.img`, `tee.img`, `arm2.bin`, `logo.bin` and `odmdtbo.img`. The `updater-script` gates only on `ro.product.device == "8227L_demo"`, which every 8227L_demo build satisfies, writes each raw image to its `by-name` partition, patches system and vendor with `block_image_update`, and switches the active `TEE1`/`TEE2` copy.

V1.1.80R6's `updater-script` writes:

- `ANDROID` and `VENDOR` as block OTA;
- `BOOTIMG`, `RECOVERY`, `LK`, `LOGO`, `ARM2`, `ODMDTBO`, `TEE1` and `TEE2` as raw images.

It does not write the preloader, `METAZONE`, `NVRAM` or `jancar`. The package's separate `config/` folder and the MCU image are applied outside the `updater-script`, by the `AutoUpdate` installer. The V1.1.30R5 script in `reference/firmware/V1.1.30R5-deepcuts/updater-script` has the same shape.

## Stock recovery behaviour

The stock V1.1.80R6 recovery has two traits that matter for unattended or repeated installs: **[OD9]**

- It wipes `/data` and `/cache` after every successful `--update_package` install, with no flag or package file to prevent it. Wi-Fi, Bluetooth pairings, accounts and app data go, while `/jancar/config` survives on its own partition.
- It does not reboot after a failed install. It prints `Please pull out the Update device and reboot!!!` and waits, so the unit stays off the network until someone reboots it at the screen.

[Recovery that keeps your data](../modifications/recovery-nowipe.md) patches both. Any package that carries a `recovery.img`, as every stock package does, replaces the patched recovery with the stock one. The V1.1.64R5 recovery kept `/data` across an install on the tested OD9. **[OD9]**

## MCU firmware

The MCU image is `/jancar/mcu/jacmcu.bin`, flashed by `com.jancar.services` (service `chg_mcu_val`, `/vendor/bin/chg_mcu_val`, started on `sys.boot_completed`). The four family images live in `vendor/data/mcu/<family>/jacmcu.bin` inside the system image. Never interrupt an MCU flash: a half-written MCU image leaves the unit without power or ACC control.
