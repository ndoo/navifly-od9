---
description: "Write dumped partitions back to a Navifly OD9 or other JCAC10003 (AC8227L) head unit over ADB, and the reported ways to recover a unit that does not boot: RecoveryUpdate, MediaTek BROM with SP Flash Tool or mtkclient, and the test point."
---

# Writing partitions back and recovering through BROM

This guide is for drivers who need to put a dumped partition back, or whose unit does not start after a flash. It begins with the route that was run on the tested OD9, writing an image back over ADB, and continues with the routes for a unit that does not boot, which come from forum reports and were not run on an OD9. Those reports are posts in 4pda topic 1080009, the JCAC10003 FAQ, which [Related projects and credits](../related-projects.md) lists with the other sources. All of the routes need the dump from [Connecting to and dumping the unit](dumping.md).

## Write a partition back over ADB

This route needs a unit that still boots Android and answers on ADB with root. On the tested OD9 it wrote `LOGO`, `BOOTIMG` and `RECOVERY`, each write confirmed by hash. **[OD9]**

The kernel drops writes from Android to protected partitions while the switch [`sw_wp_en`](../start/glossary.md#sw_wp_en) reads `1`. `BOOTIMG` is protected and `LOGO` took the write with the switch untouched **[OD9]**; which other partitions are protected was not established **[?]**. The commands below lift the protection for every write, which covers both cases, and set it back afterwards. [eMMC write protection](../software/partitions-and-boot.md#emmc-write-protection) explains the mechanism.

1. Push the images from your dump to the unit. The example restores your own kernel and boot splash.

   ```sh
   P=/dev/block/platform/soc/11230000.mmc/by-name
   adb push BOOTIMG.img LOGO.img /data/local/tmp/
   ```

2. Lift the protection, write each image onto its partition, and set the protection back.

   ```sh
   adb shell "su 0 sh -c 'echo 0 > /sys/kernel/debug/mmc0/sw_wp_en; \
     dd if=/data/local/tmp/BOOTIMG.img of=$P/BOOTIMG bs=1048576; \
     dd if=/data/local/tmp/LOGO.img of=$P/LOGO bs=1048576; \
     echo 1 > /sys/kernel/debug/mmc0/sw_wp_en; sync'"
   ```

3. Hash the partitions and compare the result with the `BOOTIMG.img` and `LOGO.img` lines of your dump's `SHA256SUMS`. `dd` exits 0 even when the protection drops the write, so matching hashes are the only proof that the write happened. **[OD9]**

   ```sh
   adb shell su 0 sha256sum $P/BOOTIMG $P/LOGO
   ```

4. Remove the pushed files and reboot.

   ```sh
   adb shell su 0 rm /data/local/tmp/BOOTIMG.img /data/local/tmp/LOGO.img
   adb reboot
   ```

To go back to the build you dumped, write every partition an update changed; [Rollback](updating.md#rollback) lists them. Writing `ANDROID` or `VENDOR` this way replaces the file system Android is running from, and a unit that then fails to boot has no ADB either, which leaves the routes below. A package installed through the recovery writes those two partitions while Android is stopped ([Building your own package](repacking.md)).

## RecoveryUpdate from a USB stick

When a bad package left the unit looping in recovery, rename a good package's [`AutoUpdate/`](../start/glossary.md#autoupdate) folder to `RecoveryUpdate/` on a FAT32 stick and insert it, and the stock recovery reflashes from it. The route needs no computer. It is reported in post 46 of the 4pda FAQ and described in [AutoUpdate, ATCUPG and RecoveryUpdate](../software/update-mechanism.md#autoupdate-atcupg-and-recoveryupdate). **[JC]**

## BROM with SP Flash Tool or mtkclient

MediaTek download mode ([BROM](../start/glossary.md#brom)) over USB reads and writes the eMMC with SP Flash Tool or [mtkclient](https://github.com/bkerler/mtkclient) when nothing on the eMMC boots. It reports hardware code `0x8127`. **[AC]**

The unit must be powered for any flash or read-back. It enters BROM when +12 V (yellow) and GND (black) are applied after the tool is already waiting, with the computer connected through a USB A-to-A (male to male) adapter on the rear USB lead. The red progress bar at the bottom of SP Flash Tool shows that the connection is up. This procedure is reported in post 28 of the 4pda FAQ. **[JC]**

### Region map

The Memory Test function (RAM Test only) with the unit's scatter file gives the region map, in which four regions are non-zero according to posts 24 and 25 of the 4pda FAQ: **[JC]**

| Region | Size |
|---|---|
| `EMMC_PART_BOOT1` | `0x400000` (4 MiB), holds the preloader |
| `EMMC_PART_BOOT2` | `0x400000` (4 MiB) |
| `EMMC_PART_RPMB` | `0x400000` (4 MiB) |
| `EMMC_PART_USER` | depends on the eMMC: `0x748000000` (about 29824 MiB) on the FAQ's 32 GB unit |

The tested OD9 has a 64 GB eMMC (`mmcblk0` = 61063168 KiB), about twice the FAQ's user region. **[OD9]**

Read back each region with start `0x0` and its size as the end. The `EMMC_PART_USER` read-back times out at about 15 minutes, and what has been read by then holds system, vendor, boot and the other firmware partitions, which 7-Zip can carve out. [WwR MTK](../start/glossary.md#wwr-mtk) extracts the preloader and a scatter file from a `BOOT1` dump (preloader analysis → save; autopilot → create scatter). **[JC]**

### mtkclient

```sh
mtk r preloader preloader.bin        # or: mtk rl dump_full/   (read all by scatter)
mtk gpt                              # dump the partition table
```

mtkclient support for hardware code `0x8127` is reported and was not confirmed on a [`JAC_8229`](../start/glossary.md#jac_8229) board. **[?]**

### What to avoid

Read back until a full backup exists, and write nothing before that. `Format All` and `Firmware Upgrade` in SP Flash Tool, and flashing another unit's `preloader`, can each leave the unit without a working preloader. Such a unit does not enumerate on USB, and the test point below is then the reported way back. **[JC]** Whether a unit in that state always recovers was not established. **[?]**

## Test point

When the preloader is wiped and the unit does not enumerate, a test point on the JCAC10003 board forces BROM: short it to GND while applying power, and release it once the SP Flash Tool red bar starts. Post 45 of the 4pda FAQ has a board photo with the pad location; find it on your own board first. **[JC]**

To restore a wiped preloader, post 49 of the FAQ uses SP Flash Tool's Write Memory (Ctrl+Alt+V → Window → Write Memory): write a known `BOOT1` dump at `0x0` in region BOOT1, then `userdata` at `0x0` in region Emmc User, then reset to factory settings. **[JC]**

## UART

The MediaTek preloader and [LK](../start/glossary.md#lk) print a log on the UART, and on some 8227L boards TX runs at 921600 baud. **[AC]** No verified UART pad location is documented for a `JAC_8229` board. **[?]**

## Not tested

- Every BROM route on an OD9: entering BROM, SP Flash Tool read-back and Write Memory, mtkclient, and the test point. **[?]**
- `RecoveryUpdate` from a USB stick on the tested OD9. **[?]**
- Writing `ANDROID`, `VENDOR` or the bootloader partitions back over ADB. **[?]**
