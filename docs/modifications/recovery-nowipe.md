---
description: "Patch the stock V1.1.80R6 recovery of a Navifly OD9 (JCAC10003, AC8227L) so that installs keep /data and a failed install reboots into Android: build, install, check and undo."
---

# Recovery that keeps your data

This page is for drivers who install firmware packages and want to keep their settings: it replaces the stock V1.1.80R6 recovery with a patched copy that keeps `/data` across an install and reboots after a failed one. Every other modification that needs a package is installed through this recovery.

## What it changes

With the stock recovery, each package you install removes saved Wi-Fi networks, Bluetooth pairings, accounts and app data, and a failed install leaves the unit off the network until someone reboots it at the screen ([Stock recovery behaviour](../software/update-mechanism.md#stock-recovery-behaviour)). With the patched recovery, an install keeps `/data`, and a failed install boots back into Android after 5 s, so a unit you reach only over Wi-Fi ADB stays reachable. **[OD9]**

The change is two patches in `sbin/recovery` inside the recovery ramdisk, and the only partition written is `RECOVERY`.

## Which units it applies to

The recipe accepts only the stock V1.1.80R6 `recovery.img`, which it checks by hash before patching. **[src]** It was tested on the tested OD9 with that recovery. **[OD9]** Skip it if you install a single package and accept the wipe.

## What it needs

- The stock V1.1.80R6 `recovery.img`, unpacked from the package's `update.img` as in [Building your own package](../guides/repacking.md).
- The `tools/` image from [Build environment](../start/build-environment.md), run as root, which the container is.
- ADB with root on the unit, and a dump that includes `RECOVERY` ([Connecting and dumping](../guides/dumping.md)).

The build runs on the computer alone and has no plan file, because the image is written over ADB instead of through a package.

## Build

Run `recipes/recovery-nowipe/make.sh` on the stock recovery. The script fixes timestamps and inode numbers so that the output is byte-reproducible **[src]**, and the build for the tested OD9 gave the hash and size in the comment: **[OD9]**

```sh
recipes/recovery-nowipe/make.sh in/ota/recovery.img recovery-nowipe.img
# f9e1ea3093f2e2b115a221333be3c51c5c6258f0d7f8c163f736679e050517a6, 10821632 bytes
```

## Install

Write the image to `RECOVERY` over ADB with the [eMMC write protection](../software/partitions-and-boot.md#emmc-write-protection) lifted for the length of the write:

```sh
P=/dev/block/platform/soc/11230000.mmc/by-name
adb push recovery-nowipe.img /data/local/tmp/
adb shell "su 0 sh -c 'echo 0 > /sys/kernel/debug/mmc0/sw_wp_en; \
  dd if=/data/local/tmp/recovery-nowipe.img of=$P/RECOVERY bs=1048576; \
  echo 1 > /sys/kernel/debug/mmc0/sw_wp_en; sync'"
```

`init.rc` has `flash_recovery` commented out, so Android leaves the written recovery in place at boot. **[OD9]**

## Check the result

Read back the bytes that were written and compare the hash with the build's, then remove the pushed file. A `dd` that the write protection blocks still exits 0 **[OD9]**, so this hash is the proof that the write happened:

```sh
adb shell "su 0 dd if=$P/RECOVERY bs=2048 count=5284 2>/dev/null | sha256sum"   # f9e1ea30…
adb shell su 0 rm /data/local/tmp/recovery-nowipe.img
```

## Undo

Any package that carries a `recovery.img`, which includes every stock package, puts the stock recovery back when it is installed. Writing the `RECOVERY.img` of your dump with the commands under [Install](#install) does the same without a package.

## Measurements

On the tested OD9 with the V1.1.80R6 recovery: **[OD9]**

- A package without `scatter.txt`, which the recovery rejects, left the unit back in Android 76 s after `reboot recovery`.
- Installs through the patched recovery kept `/data`.

## Not tested

- Recoveries of other builds: the offsets belong to the V1.1.80R6 binary, and `make.sh` stops on any other image. **[?]**

## How it works

The recovery binary's function names come from its `.gnu_debugdata` section. At the end of `main()` the Jancar recovery branches on the install status: **[JC]**

- **Failed install.** It reboots only if `/udisk/format_hd` exists on a USB stick. Otherwise it prints `Please pull out the Update device and reboot!!!` and calls `loop_pause()`, which sleeps `reboot_delay_time_seconds` and reboots if that is positive. Nothing sets it above 0, so the recovery waits in `pause()` without end. The patch at `sbin/recovery` file offset `0x7ad8` (vaddr `0xfad8`) turns `3a d1` (`bne` to the pause branch) into `00 bf` (`nop`). A failed install then prints `Please reboot the device and try again!!!`, waits 5 s and boots Android.
- **Successful install.** Right after `install_package()` returns, `main()` calls `erase_volume("/data")` and `erase_volume("/cache")` unconditionally; `/jancar/config` is a separate partition and survives. The patch at file offset `0x73e6` (vaddr `0xf3e6`) turns `5f f8` (start of an `ldr.w`) into `1c e0` (`b 0xf422`), so the success path continues at the status re-check and AOSP's own `wipe_cache` handling.

`recipes/recovery-nowipe/make.sh` applies both with `unpack_bootimg`, `cpio`, `xxd` and `mkbootimg`, checking the old bytes first. **[src]** Its ramdisk has the same files, contents, owners and modes as the image tested on the unit. **[OD9]** `mkbootimg` drops the 256-byte trailer after the last section, a vendor signature over the old contents that [LK](../start/glossary.md#lk) does not check, and writes 0 for the unused second-stage address. `tools/ota/patch_bootimg_ramdisk.py` applies the same patches without root:

```sh
tools/ota/patch_bootimg_ramdisk.py recovery.img recovery-nowipe.img sbin/recovery 0x7ad8:3ad1:00bf 0x73e6:5ff8:1ce0
```

[Stock recovery behaviour](../software/update-mechanism.md#stock-recovery-behaviour) describes the stock recovery from the outside.
