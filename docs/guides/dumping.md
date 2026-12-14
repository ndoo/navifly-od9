---
description: "Connect to a Navifly OD9 or other JCAC10003 (AC8227L) head unit over Wi-Fi ADB, take a read-only inventory and dump every partition with hashes, with MediaTek BROM as the fallback."
---

# Connecting to and dumping the unit

This guide shows how to reach a Navifly OD9 or another `JCAC10003` head unit over Wi-Fi ADB, take a read-only inventory, and copy every partition off the unit with hashes. It also covers the other ways in: USB device mode, MediaTek [BROM](../start/glossary.md#brom) with SP Flash Tool or mtkclient, and the UART. Take the dump before you flash anything. It is your restore point, and the source of your own `BOOTIMG` and `LOGO` for [hybrid packages](../start/glossary.md#hybrid-package).

Tags as in [the index](../index.md#confidence-tags); the Wi-Fi route was run on the tested OD9 running `V1.1.64R5`, and the BROM route is untested.

The real OS is Android 8.1 (API 27), and a recent `adb` from Android platform-tools works against it ([build environment](../start/build-environment.md)).

## Connect over Wi-Fi ADB

ADB listens on **TCP 5555** (`service.adb.tcp.port=5555`) with no key prompt, so only the unit's IP address is needed (Settings → Wi-Fi). Put the unit and the host on the same network, or allow the host's subnet through to the unit's address on TCP 5555.

```bash
adb connect <unit-ip>:5555
adb devices            # expect: <unit-ip>:5555  device
adb shell id           # uid=2000(shell) on V1.1.64R5
adb shell su 0 id      # uid=0(root)
```

On `V1.1.64R5` (`ro.build.type=user`) the ADB shell is the unprivileged `shell` user. Root comes from the setuid `/system/xbin/su`, called as `su 0 <command>` (the `su -c` form is not accepted). SELinux is permissive, so root has full block-device access. **[OD9]** The open port is reachable from any network the unit joins; see the [security note](../software/keys-and-passwords.md#security-note).

A weak Wi-Fi link shows up as ~200 ms latency and `device offline` every few minutes. On the tested OD9 the cause was the missing Wi-Fi/BT antenna, which is carried by the camera cable ([Antennas](../hardware/wiring.md#antennas)). **[OD9]**

## USB device mode

The factory menu (Settings → factory settings, password `1234`, see [keys-and-passwords.md](../software/keys-and-passwords.md#codes-the-keypad-accepts)) has a **Device Port** switch that moves ADB between network and USB device mode. On the tested OD9 neither the rear USB lead nor the front Type-C port enumerated on a Mac in USB device mode, including after setting `/sys/devices/platform/mt_usb/cmode` by hand, so Wi-Fi is the working route. **[OD9]**

## Read-only inventory

`tools/unit/collect.sh <unit-ip> [out-dir]` pulls the inventory into `./unit-capture/` (or the directory you name). It captures:

- `getprop`, `uname`, `/proc/{cpuinfo,meminfo,cmdline,partitions,mounts,version}`
- the `by-name` partition links and `pm list packages -f`
- `dumpsys` for display, audio and Bluetooth
- the touch IC report (`/proc/jadard_touch/debug`) and the MCU properties
- `ivi-customer.ini`

The output contains the unit's serial number and network details, so review it before you share it.

Check the identity before you flash anything, because a package built for a different head unit can brick yours. [Identify your unit](../start/identify.md) has the full list; the inventory shows these:

- `getprop ro.build.version.sdk` is `27`.
- `getprop ro.build.display.id` starts with `JCAC10003-` (the tested OD9 reports `JCAC10003-OC2-V1.1.64R5-250520_0757`).
- `uname -a` shows kernel 3.18.79.
- The board revision is on the board-id ADC, `/sys/devices/virtual/mtk-adc-cali/mtk-adc-cali/jancar_board_id`. **[JC]**

## Full partition dump

The dump needs root and only reads. Copy each partition to a file on the unit's own `userdata` (nearly empty), hash it there, then pull it. Writing on the unit keeps the Wi-Fi link out of the copy, so a dropped connection costs a retried pull and never a corrupt image. Skip `userdata` and `CACHE`.

The partition table with sizes is in [Partitions](../software/partitions-and-boot.md#partitions). `userdata` is the only size that depends on the eMMC (16, 32 or 64 GB), and you skip it. `mmcblk0boot0` (the preloader), `mmcblk0boot1` and `mmcblk0rpmb` (4 MiB each) are also block devices. The first two read with plain `dd` as root; boot0 stays write-protected (`/sys/block/mmcblk0boot0/force_ro` = 1). RPMB was not read. **[OD9]**

Start the copy on the unit, detached, so it survives the ADB session ending:

```bash
A="adb -s <unit-ip>:5555"
cat > ondevice_dump.sh <<'EOF'
B=/dev/block/platform/soc/11230000.mmc/by-name; O=/data/local/tmp/dump; mkdir -p $O
for p in PRO_INFO NVRAM PROTECT_F PROTECT_S SECCFG LK TEE1 TEE2 ARM2 BOOTIMG \
         RECOVERY SEC_RO MISC LOGO METAZONE ODMDTBO VENDOR EXPDB KB DKB FRP \
         jancar ANDROID; do
  dd if=$B/$p of=$O/$p.img bs=1048576 && chmod 644 $O/$p.img
done
sync; cd $O; for p in *.img; do sha256sum $B/${p%.img} $p; done > HASHES
chmod 644 HASHES; touch DONE
EOF
$A push ondevice_dump.sh /data/local/tmp/
$A shell "su 0 sh -c 'setsid nohup sh /data/local/tmp/ondevice_dump.sh \
  >/dev/null 2>&1 </dev/null &'"
```

When `/data/local/tmp/dump/DONE` exists, check that each partition line in `HASHES` matches its `.img` line, then pull each image and compare the host hash with it:

```bash
$A pull /data/local/tmp/dump/HASHES
for p in VENDOR jancar ANDROID; do        # and the rest
  $A pull /data/local/tmp/dump/$p.img && sha256sum $p.img
done
$A shell su 0 rm -rf /data/local/tmp/dump /data/local/tmp/ondevice_dump.sh
```

Notes from the run on the tested OD9:

- toybox `dd` takes `bs=1048576`; `bs=1M` fails with "illegal number".
- Files written by root are `600`; `adb pull` runs as `shell` and gets 0 bytes until they are `chmod 644`.
- The unit has no `awk`, so compare hashes off the unit.
- Streaming with `adb exec-out dd …` and single large pulls over a weak link truncated silently. Hash every pulled file; a truncated pull shows up only as a mismatch.
- A 512 MiB pull took ~15 minutes when the host reached the unit through a router from another subnet.

A dump of your own unit's firmware may be the only copy of that exact build that exists online, and it is the rollback baseline for every later experiment.

## After dumping

- Keep the images and `SHA256SUMS` somewhere off the unit. That set is your restore point and your `BOOTIMG` / `LOGO` source for hybrid update packages ([repacking.md](repacking.md)).
- Unpack the dumped `boot`/`system`/`vendor` with the same flow as the public images. `tools/ota/sdat2img.py` is for OTA `.new.dat`; dumped partitions are raw ext4, so mount them or use `debugfs`. Confirm that the dumped `build.prop` matches the live `getprop` and the on-screen version. On the tested OD9, `ANDROID.img` mounted read-only (`mount -o ro,loop,noload`) and its `build.prop` matched live `getprop` on `ro.build.display.id`, `type`, `tags`, `fingerprint`, `date` and `sdk`. **[OD9]**

Writing a partition back from the running system needs the eMMC write protection lifted first ([eMMC write protection](../software/partitions-and-boot.md#emmc-write-protection)).

## BROM and SP Flash Tool

MediaTek download mode ([BROM](../start/glossary.md#brom)) over USB serves preloader read-back and unbricking with SP Flash Tool or [mtkclient](https://github.com/bkerler/mtkclient). It reports hw code `0x8127` **[AC]**, and it is the fallback when the system no longer boots. It is untested on an OD9.

The unit must be powered for any flash or read-back. It enters BROM when you apply +12 V (yellow) and GND (black) after the tool is already waiting, connected through a USB A-to-A (male-male) adapter on the rear USB lead. Watch for the red progress bar at the bottom of SP Flash Tool, then stop cutting power. **[JC]** (4pda FAQ 1080009 #28.)

### SP Flash Tool region map

Memory-Test (RAM Test only) with the unit's scatter gives the region map, in which only four regions are non-zero (4pda FAQ #24/#25):

| Region | Size |
|---|---|
| `EMMC_PART_BOOT1` | `0x400000` (4 MiB), holds the **preloader** |
| `EMMC_PART_BOOT2` | `0x400000` (4 MiB) |
| `EMMC_PART_RPMB` | `0x400000` (4 MiB) |
| `EMMC_PART_USER` | depends on the eMMC size: `0x748000000` (≈29824 MiB) on the FAQ's 32 GB unit. The tested OD9 has a 64 GB eMMC (`mmcblk0` = 61063168 KiB), so expect about twice that |

Read back each region with start `0x0` and its size as the finish. The `EMMC_PART_USER` read-back times out at about 15 minutes, and what has been read by then is enough to carve a full clean firmware (system, vendor, boot and the rest) with 7-Zip. Extract the preloader and a scatter from a `BOOT1` dump with WwR MTK (preloader analysis → save; autopilot → create scatter).

### mtkclient

```bash
mtk r preloader preloader.bin        # or: mtk rl dump_full/   (read all by scatter)
mtk gpt                              # dump the partition table
```

Never use `Format All` or `Firmware Upgrade` in SP Flash Tool, and never flash another unit's `preloader`, because either can brick the unit beyond BROM recovery. Read back only until a full backup exists. mtkclient support for hw code `0x8127` is reported but not confirmed on [`JAC_8229`](../start/glossary.md#jac_8229); verify it on the bench before relying on it. **[?]**

### Test point

If the preloader is wiped and the unit does not enumerate, a test point on the JCAC10003 board forces BROM: short it to GND while applying power, and release it once the SP Flash Tool red bar starts. Its pad location is a board photo in the 4pda FAQ (#45); locate it on your board before relying on it. For a wiped preloader, restore with SP Flash Tool Write Memory (Ctrl+Alt+V → Window → Write Memory): write a known `BOOT1` dump at `0x0` in region BOOT1, then `userdata` at `0x0` in region Emmc User, then factory-reset (4pda #49). **[JC]**

### Recovery without a flash tool

If a bad "service" image left the unit boot-looping in recovery, rename a good package's `AutoUpdate/` folder to `RecoveryUpdate/` on a FAT32 stick and insert it, and stock recovery reflashes from it (4pda #46; see [AutoUpdate, ATCUPG and RecoveryUpdate](../software/update-mechanism.md#autoupdate-atcupg-and-recoveryupdate)). This needs no PC and no test point. **[JC]**

## UART

The MediaTek preloader and [LK](../start/glossary.md#lk) print a log on the UART. On some 8227L boards TX runs at 921600 baud, and no verified `JAC_8229` UART pad location is documented. **[AC/?]**
