---
description: "Patch the stock V1.1.80R6 recovery of a Navifly OD9 (JCAC10003, AC8227L) so that installs keep /data and a failed install reboots into Android."
---

# Recovery that keeps your data

The stock V1.1.80R6 recovery of `JCAC10003` units erases `/data` after every successful install and waits at its screen after a failed one. This page describes a two-byte-pair patch to the recovery binary that changes both, and how to build and install it. Every other recipe is installed through this recovery.

Tags as in [the index](../index.md#confidence-tags); tested on the tested OD9 with the V1.1.80R6 recovery.

## Why use it

With the stock recovery, each package you install removes saved Wi-Fi networks, Bluetooth pairings, accounts and app data ([Stock recovery behaviour](../software/update-mechanism.md#stock-recovery-behaviour)), and a failed install leaves the unit off the network until someone reboots it at the screen. With this recovery, installs keep `/data`, and a failed install boots back into Android after 5 s, so a unit you reach only over Wi-Fi ADB stays reachable. Skip it only if you install a single package and accept the wipe. The recovery goes in over ADB without a package, and any package that carries a `recovery.img`, which includes every stock package, puts the stock recovery back.

## Recipe

| Field | Value |
|---|---|
| Recipe directory | `recipes/recovery-nowipe/` |
| Changes | `sbin/recovery` in the recovery ramdisk, two patches |
| Partitions written | `RECOVERY`, written over ADB (not through a package) |
| Build inputs | stock V1.1.80R6 `recovery.img` (from the package's `update.img`); the `tools/` image, run as root |
| Needs the unit during build | no |
| Plan file | — |
| Depends on / conflicts with | — / any package with a `recovery.img` replaces it |
| Unit-side steps | write `RECOVERY` with the eMMC write protection lifted |
| Revert | install a stock package, or write the dumped `RECOVERY.img` back |
| Tested on | V1.1.80R6, tested OD9 **[OD9]** |

## Build

Run `make.sh` as root (the `tools/` container is root, see [build environment](../start/build-environment.md)) on the stock recovery unpacked in [repacking.md](../guides/repacking.md):

```bash
recipes/recovery-nowipe/make.sh in/ota/recovery.img recovery-nowipe.img
# f9e1ea3093f2e2b115a221333be3c51c5c6258f0d7f8c163f736679e050517a6, 10821632 bytes
```

## Install

Write the image to `RECOVERY` over ADB with the [eMMC write protection](../software/partitions-and-boot.md#emmc-write-protection) lifted, and check the hash of what was written:

```bash
P=/dev/block/platform/soc/11230000.mmc/by-name
adb push recovery-nowipe.img /data/local/tmp/
adb shell "su 0 sh -c 'echo 0 > /sys/kernel/debug/mmc0/sw_wp_en; \
  dd if=/data/local/tmp/recovery-nowipe.img of=$P/RECOVERY bs=1048576; \
  echo 1 > /sys/kernel/debug/mmc0/sw_wp_en; sync'"
adb shell "su 0 dd if=$P/RECOVERY bs=2048 count=5284 2>/dev/null | sha256sum"   # f9e1ea30…
adb shell su 0 rm /data/local/tmp/recovery-nowipe.img
```

`init.rc` has `flash_recovery` commented out, so Android does not restore the stock recovery at boot. **[OD9]**

## How the recovery patches work

The recovery binary's function names come from its `.gnu_debugdata` section. At the end of `main()` the Jancar recovery branches on the install status **[JC]**:

- **Failed install.** It reboots only if `/udisk/format_hd` exists on a USB stick. Otherwise it prints `Please pull out the Update device and reboot!!!` and calls `loop_pause()`, which sleeps `reboot_delay_time_seconds` and reboots if that is positive. Nothing sets it above 0, so the recovery waits in `pause()` forever. Patch: `sbin/recovery` file offset `0x7ad8` (vaddr `0xfad8`), `3a d1` (`bne` to the pause branch) → `00 bf` (`nop`). A failed install then prints `Please reboot the device and try again!!!`, waits 5 s and boots Android. Tested with a package missing `scatter.txt`: the unit was back in Android 76 s after `reboot recovery` **[OD9]**.
- **Successful install.** Right after `install_package()` returns, `main()` calls `erase_volume("/data")` and `erase_volume("/cache")` unconditionally, which removes Wi-Fi, Bluetooth pairings, accounts and app data (`/jancar/config` is a separate partition and survives). Patch: file offset `0x73e6` (vaddr `0xf3e6`), `5f f8` (start of an `ldr.w`) → `1c e0` (`b 0xf422`), so the success path continues at the status re-check and AOSP's own `wipe_cache` handling. Every install since kept `/data` **[OD9]**.

`recipes/recovery-nowipe/make.sh` applies both with `unpack_bootimg`, `cpio`, `xxd` and `mkbootimg`, checking the old bytes first. Its ramdisk has the same files, contents, owners and modes as the image tested on the unit. `mkbootimg` drops the 256-byte trailer after the last section, a vendor signature over the old contents that LK does not check, and writes 0 for the unused second-stage address. `tools/ota/patch_bootimg_ramdisk.py` is a rootless alternative:

```bash
patch_bootimg_ramdisk.py recovery.img recovery-nowipe.img sbin/recovery 0x7ad8:3ad1:00bf 0x73e6:5ff8:1ce0
```
