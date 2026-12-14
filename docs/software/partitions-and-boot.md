---
description: "Partition table, eMMC boot areas, boot chain (preloader, LK, kernel) and eMMC write protection of the Navifly OD9 and other JCAC10003 (AutoChips AC8227L) head units."
---

# Partitions and boot chain

This page lists the eMMC partitions of a JCAC10003 unit with their sizes on the tested OD9, the boot chain from the preloader through [LK](../start/glossary.md#lk) to Android, the `boot.img` layout, and the write protection that the kernel applies to some partitions. The kernels themselves are described in [Kernels and touch drivers](overview.md#kernels-and-touch-drivers), and the boot time in [Boot time](boot-time.md).

Tags as in [the index](../index.md#confidence-tags); sizes and boot areas measured on the tested OD9.

## Partitions

The layout comes from `update.img`'s `scatter.txt` (`reference/firmware/V1.1.80R6/scatter.txt`), and each partition appears as `/dev/block/platform/soc/11230000.mmc/by-name/<NAME>`. The scatter file also lists `preloader` (eMMC boot0), `pgpt` and `sgpt`.

Sizes below are from `/proc/partitions` on the tested OD9 (eMMC `mmcblk0`, 64 GB part). **[OD9]** Everything except `userdata` has a fixed size; `userdata` takes the rest of the eMMC, so it is smaller on a 16 or 32 GB part. All 25 partition start offsets (`/sys/class/block/mmcblk0p*/start`) on the tested OD9 equal those in V1.1.80R6's `scatter.txt`, so that package's layout fits the board whatever the eMMC size. **[OD9]**

| p | Name | Size | p | Name | Size |
|---|---|---|---|---|---|
| 1 | PRO_INFO | 3 MiB | 14 | LOGO | 3 MiB |
| 2 | NVRAM | 5 MiB | 15 | METAZONE | 1 MiB |
| 3 | PROTECT_F | 10 MiB | 16 | ODMDTBO | 512 KiB |
| 4 | PROTECT_S | 10 MiB | 17 | VENDOR | 512 MiB |
| 5 | SECCFG | 128 KiB | 18 | EXPDB | 10 MiB |
| 6 | LK | 384 KiB | 19 | KB | 1 MiB |
| 7 | TEE1 | 5 MiB | 20 | DKB | 1 MiB |
| 8 | TEE2 | 5 MiB | 21 | FRP | 1 MiB |
| 9 | ARM2 | 4 MiB | 22 | jancar | 512 MiB |
| 10 | BOOTIMG | 16 MiB | 23 | ANDROID (system) | 1536 MiB |
| 11 | RECOVERY | 16 MiB | 24 | CACHE | 256 MiB |
| 12 | SEC_RO | 6 MiB | 25 | userdata | 55.4 GiB on 64 GB |
| 13 | MISC | 512 KiB | | | |

`mmcblk0boot0`, `mmcblk0boot1` and `mmcblk0rpmb` (4 MiB each) are exposed as block devices too. On the tested OD9 boot0 holds the preloader (`EMMC_BOOT` header, `AC8227L_Board`, build stamp `20231025-180340`) and boot1 is all zeros. **[OD9]**

Notable partitions:

- **`jancar`** (ext4, 512 MiB) holds `/jancar/config`, `/jancar/mcu` and `/jancar/res`.
- **`ANDROID`** is system (ext4, 1.5 GiB) and **`VENDOR`** is ext4, 512 MiB.
- **[`METAZONE`](../start/glossary.md#metazone)** holds panel and boot-count config.
- **`ODMDTBO`** is the DTB overlay (audio processor and others).
- **`ARM2`** is the image of the SoC's on-die ARM9 coprocessor.
- **`TEE1`/`TEE2`** are an A/B TEE pair that an OTA swaps.

There is **no dm-verity** on system or vendor. **[JC]**

## Boot chain

The chain is `preloader → LK → kernel (boot.img) → Android`, or `→ recovery`. **[?]** (LibreHU static analysis of LK.)

- LK always appends `androidboot.selinux=permissive`, so **SELinux is permissive**.
- LK shows a Vol±-navigated **Recovery / Fastboot / Normal** menu.
- A boot counter in `METAZONE` (`0x101A2`) makes LK force recovery after more than 4 unclean boots.
- Fastboot supports `flashing unlock`, which needs OEM-unlock in developer settings and wipes data.
- LK can run a USB update itself if `jac.upd`/`jac.o2m.upd` and `AC8227L_Android_scatter.txt` are on a stick, triggered by `METAZONE 0x101F2=1` or a GPIO plus touch at boot.

`boot.img` uses header v0, page size 2048, the kernel at `0x80008000` (zImage with an appended DTB) and the ramdisk at `0x84000000`. **[JC]**

## eMMC write protection

The kernel's MSDC driver aborts writes to protected partitions such as `BOOTIMG` while `/sys/kernel/debug/mmc0/sw_wp_en` is `1`, its value at every boot. The kernel logs `[MSDC_WP]the wp partiton BOOTIMG will be write/erase ... force fail`, but `dd` and `cat` still exit 0, so re-hash every partition after writing it. Writing `0` to `sw_wp_en` lifts the protection until it is set back or the unit reboots; write `1` back when done. Other partitions may be on the same protected list. **[OD9]**

```sh
adb shell "su 0 sh -c 'echo 0 > /sys/kernel/debug/mmc0/sw_wp_en; \
  dd if=/data/local/tmp/BOOTIMG.img of=/dev/block/platform/soc/11230000.mmc/by-name/BOOTIMG bs=1048576; \
  echo 1 > /sys/kernel/debug/mmc0/sw_wp_en; sync'"
adb shell su 0 sha256sum /dev/block/platform/soc/11230000.mmc/by-name/BOOTIMG
```

On the tested OD9 this route wrote `LOGO`, `BOOTIMG` and `RECOVERY`, each write verified by hash. **[OD9]** Writing `/vendor` from the running system also needs `mount -o remount,rw /vendor` after the `sw_wp_en` change, and deleting a file that a running process has mapped keeps the partition busy until the next reboot. **[OD9]** The protection applies only to writes from Android: the recovery writes `BOOTIMG` directly during a package install. **[OD9]** The boot partition `mmcblk0boot0` stays read-only through `/sys/block/mmcblk0boot0/force_ro` = 1. **[OD9]**
