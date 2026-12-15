---
description: "How a Navifly OD9 or other JCAC10003 (AC8227L) head unit takes a firmware update - AutoUpdate, ATCUPG and RecoveryUpdate folders, the update.img OTA format, stock recovery behaviour and MCU firmware."
---

# Update mechanism

This page is for developers who build, inspect or debug firmware updates for a JCAC10003 unit. It describes the USB [`AutoUpdate`](../start/glossary.md#autoupdate) folder and its variants, the `update.img` OTA inside it, how the stock recovery behaves, and how the [MCU](../start/glossary.md#mcu) firmware is flashed. The checks before a flash are in [Before you flash](../start/before-you-flash.md), the install and rollback steps in [Updating and rolling back](../guides/updating.md), and the way this repository builds its own packages in [How the update packages are built](packages.md).

## AutoUpdate layout

```text
AutoUpdate/
  system/update.img       the full block-OTA zip (see below)
  config/                 iviconfig.zip (password jancar) and default_logo.png (1280×720)
  apk/*.apk               apps installed into the system
  logo/logo.bmp           boot logo
  mcu/<family>/           MCU images, one folder per family
  parameter/metazone.bin  panel and boot config of one unit; flash only your own
  ui/                     ivi-launcher.apk, ivi-systemui.apk, bootanimation.zip and update_* scripts
  copyfile/               empty in the packages seen
```

The vendor script `jancar_cmd.sh` runs the `update_*` scripts in `ui/`. A package can leave folders out: one with only `config/` and `ui/`, holding a new `default_logo.png` and `bootanimation.zip`, updates only those. **[JC]**

The boot logo can also be changed from the factory menus after flashing. [Keys and passwords](keys-and-passwords.md#codes-the-keypad-accepts) lists the boot logo under the Factory Setup page that code `1234` opens, and `ChangeBootLogoVisible` in `[Global]` of `ivi-settings.ini` controls whether the entry shows; a report that code `56789` reaches it was not confirmed in the V1.1.80R6 apps. **[?]**

## AutoUpdate, ATCUPG and RecoveryUpdate

The folder name on the USB stick selects one of three behaviours:

- `AutoUpdate` starts by itself from USB and also updates the MCU. It keeps `cache` and `userdata` unless the package carries `cache.img`, `userdata` or `recovery.img`, according to post 29 of the 4pda FAQ topic 1080009. **[JC]**
- `ATCUPG`, also written `ACUPG`, is the forced service package. A five-finger touch starts it, and it rewrites cache and userdata clean, according to 4pda posts. **[JC]**
- `RecoveryUpdate` forces a reflash through recovery and is the route used for unbricking. Renaming `AutoUpdate` to `RecoveryUpdate` selects it, and `RecoveryUpdate` wins when both folders are present. Recovery reads `…/RecoveryUpdate/system/update.img`. **[JC]**

The firmware scans the USB mounts `/storage/udisk0` to `/storage/udisk2`. An MCU mismatch after a system-only update shows *"The MCU does not match the system, please upgrade the MCU!!!"*. **[JC]**

## update.img format

`update.img` is an AOSP [block-based OTA](https://source.android.com/docs/core/ota) zip (`ota-type=BLOCK`) signed by SignApk with the public AOSP test key. The key is published, so the signature proves nothing about who built the package; [Keys and passwords](keys-and-passwords.md#signing-keys) gives the otacert fingerprint. A repacked or modified OTA therefore installs through the stock recovery, which is what [Building your own package](../guides/repacking.md) relies on. **[OD9]**

It contains `system.new.dat.br` and `vendor.new.dat.br` (brotli, block OTA) plus the raw images `boot.img`, `lk.img`, `recovery.img`, `tee.img`, `arm2.bin`, `logo.bin` and `odmdtbo.img`. The `updater-script` gates only on `ro.product.device == "8227L_demo"`, which every 8227L_demo build satisfies, writes each raw image to its `by-name` partition, patches system and vendor with `block_image_update`, and switches the active `TEE1`/`TEE2` copy. **[JC]**

V1.1.80R6's `updater-script` writes:

- `ANDROID` and `VENDOR` as block OTA;
- `BOOTIMG`, `RECOVERY`, `LK`, `LOGO`, `ARM2`, `ODMDTBO`, `TEE1` and `TEE2` as raw images.

The preloader, `METAZONE`, `NVRAM` and `jancar` are outside the script and keep their contents. The package's separate `config/` folder and the MCU image are applied by the `AutoUpdate` installer after the `updater-script`. The V1.1.30R5 script in `reference/firmware/V1.1.30R5-deepcuts/updater-script` has the same shape. **[JC]**

## Stock recovery behaviour

The stock V1.1.80R6 recovery has two traits that matter for unattended or repeated installs: **[OD9]**

- It wipes `/data` and `/cache` after every successful `--update_package` install, with no flag or package file to prevent it. Wi-Fi, Bluetooth pairings, accounts and app data go, while `/jancar/config` survives on its own partition.
- It does not reboot after a failed install. It prints `Please pull out the Update device and reboot!!!` and waits, so the unit stays off the network until someone reboots it at the screen.

[Recovery that keeps your data](../modifications/recovery-nowipe.md) patches both. Any package that carries a `recovery.img`, as every stock package does, replaces the patched recovery with the stock one. **[OD9]** Whether the V1.1.64R5 recovery keeps `/data` across an install was not established on the tested OD9 **[?]**.

## MCU firmware

The MCU image on a unit is `/jancar/mcu/jacmcu.bin`, flashed by `com.jancar.services` through the service `chg_mcu_val` (`/vendor/bin/chg_mcu_val`), which starts on `sys.boot_completed`. **[JC]** A package carries one image per family, `JCCM10`, `JCCM20`, `JCMM30` and `JCST_8229E2_8T7`, as `vendor/data/mcu/<family>/jacmcu.bin` inside `update.img` and under `AutoUpdate/mcu/`. **[JC]** `reference/firmware/V1.1.80R6/mcu/README.md` gives the size and SHA-256 of each V1.1.80R6 image.

An MCU flash has to run to its end with the power on, because a half-written MCU image leaves the unit without power or ignition (ACC) control. **[JC]**
