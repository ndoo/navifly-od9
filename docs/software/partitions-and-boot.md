---
description: "Partition table, eMMC boot areas, boot chain (preloader, LK, kernel) and eMMC write protection of the Navifly OD9 and other JCAC10003 (AutoChips AC8227L) head units."
---

# Partitions and boot chain

This page is for developers who read or write the eMMC of a JCAC10003 unit. It lists the partitions with their sizes on the tested OD9, the boot chain from the preloader through [LK](../start/glossary.md#lk) to Android, the `boot.img` layout, the write protection that the kernel applies to some partitions, and what writing to a system partition on a running unit involves. The kernels themselves are described in [Kernels and touch drivers](overview.md#kernels-and-touch-drivers), and the boot time in [Boot time](boot-time.md). Sizes and boot areas were measured on the tested OD9.

## Partitions

The layout comes from `update.img`'s `scatter.txt` (`reference/firmware/V1.1.80R6/scatter.txt`), and each partition appears as `/dev/block/platform/soc/11230000.mmc/by-name/<NAME>`. The scatter file also lists `preloader` (eMMC boot0), `pgpt` and `sgpt`. **[JC]**

The sizes below are from `/proc/partitions` on the tested OD9, whose eMMC `mmcblk0` is a 64 GB part. **[OD9]** Everything except `userdata` has a fixed size; `userdata` takes the rest of the eMMC, so it is smaller on a 16 or 32 GB part. All 25 partition start offsets (`/sys/class/block/mmcblk0p*/start`) on the tested OD9 equal those in V1.1.80R6's `scatter.txt`, so that package's layout fits the board whatever the eMMC size. **[OD9]**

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

The partitions that the other pages refer to are these: **[JC]**

- `jancar` (ext4, 512 MiB) holds `/jancar/config`, `/jancar/mcu` and `/jancar/res`.
- `ANDROID` is the system partition (ext4, 1.5 GiB) and `VENDOR` is ext4, 512 MiB.
- [`METAZONE`](../start/glossary.md#metazone) holds panel and boot-count config.
- `ODMDTBO` is the device-tree overlay, which carries the audio processor node among others.
- `ARM2` is the image of the SoC's on-die ARM9 coprocessor.
- `TEE1` and `TEE2` are an A/B pair of trusted-execution images that an OTA swaps.

System and vendor carry no dm-verity. **[JC]**

## Boot chain

The chain is `preloader → LK → kernel (boot.img) → Android`, with recovery as the alternative last stage. The LK behaviour below comes from the static analysis of LK by LibreHU, an open-source project for AC8227L head units ([Related projects](../related-projects.md)), and none of it was exercised on the tested OD9:

- LK always appends `androidboot.selinux=permissive` to the kernel command line. **[?]** SELinux is permissive on the tested OD9. **[OD9]**
- LK shows a menu with Recovery, Fastboot and Normal entries, navigated with the volume keys. **[?]**
- A boot counter in `METAZONE` (`0x101A2`) makes LK force recovery after more than 4 unclean boots. **[?]**
- Fastboot supports `flashing unlock`, which needs OEM unlock in the developer settings and wipes data. **[?]**
- LK can run a USB update itself when `jac.upd` or `jac.o2m.upd` and `AC8227L_Android_scatter.txt` are on a stick, triggered by `METAZONE 0x101F2=1` or by a GPIO plus touch at boot. **[?]**

`boot.img` uses header v0 and page size 2048. Its header places the kernel, a zImage with an appended DTB, at `0x80008000` and the ramdisk at `0x84000000`. **[JC]** These are physical load addresses; the decompressed kernel runs at virtual `0xc0008000` ([Kernels and touch drivers](overview.md#kernels-and-touch-drivers)).

## eMMC write protection

The kernel's MSDC (eMMC host) driver aborts writes to protected partitions such as `BOOTIMG` while `/sys/kernel/debug/mmc0/sw_wp_en` is `1`, its value at every boot. The kernel logs `[MSDC_WP]the wp partiton BOOTIMG will be write/erase ... force fail`, while `dd` and `cat` still exit 0, so a write counts as done only after the partition has been hashed again and matches. Writing `0` to `sw_wp_en` lifts the protection until `1` is written back or the unit reboots. **[OD9]** Which other partitions are on the protected list was not mapped. **[?]**

The commands below write one partition and restore the protection in the same shell, then hash the result. A wrong image in `BOOTIMG` stops the boot, and with it Wi-Fi and ADB, which leaves a USB package or BROM as the way back ([Writing partitions back and recovering through BROM](../guides/recovering.md)).

```sh
adb shell "su 0 sh -c 'echo 0 > /sys/kernel/debug/mmc0/sw_wp_en; \
  dd if=/data/local/tmp/BOOTIMG.img of=/dev/block/platform/soc/11230000.mmc/by-name/BOOTIMG bs=1048576; \
  echo 1 > /sys/kernel/debug/mmc0/sw_wp_en; sync'"
adb shell su 0 sha256sum /dev/block/platform/soc/11230000.mmc/by-name/BOOTIMG
```

On the tested OD9 this route wrote `LOGO`, `BOOTIMG` and `RECOVERY`, each write verified by hash. **[OD9]** The protection applies only to writes from Android: the recovery writes `BOOTIMG` directly during a package install. **[OD9]** The boot area `mmcblk0boot0` stays read-only through `/sys/block/mmcblk0boot0/force_ro`, which reads `1`. **[OD9]**

## Writing to system partitions on a running unit

`/system` and `/vendor` can be changed in place over ADB: lift the eMMC write protection as above, run `mount -o remount,rw /system` or `mount -o remount,rw /vendor`, change the files, write `1` back to `sw_wp_en` and reboot. Writing `/vendor` this way worked on the tested OD9. **[OD9]** The route suits a developer who has a full dump and a tested way to restore it, and packages built through recovery remain the route for anything a user installs ([Building your own package](../guides/repacking.md)).

The consequences sit with the commands:

- A bad edit to a file the boot depends on stops the boot, and Wi-Fi and ADB go with it. The ways back are then a USB package or BROM ([Writing partitions back and recovering through BROM](../guides/recovering.md)).
- `sw_wp_en` stays at `0` until `1` is written back or the unit reboots, so every protected partition is writable in the meantime.
- A live write changes ext4 metadata, so the partition matches neither the dump nor any package image afterwards. Writing the dumped image back restores it.
- Deleting a file that a running process has mapped keeps the partition busy until the next reboot. **[OD9]**
- How the stock recovery and a later block-based package react to a partition changed this way was not examined. **[?]**
