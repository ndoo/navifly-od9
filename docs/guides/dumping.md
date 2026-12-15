---
description: "Connect to a Navifly OD9 or other JCAC10003 (AC8227L) head unit over Wi-Fi ADB, take a read-only inventory and dump every partition with checksums as a restore point."
---

# Connecting to and dumping the unit

This guide is for drivers who want a backup of their unit before they change anything on it. It shows how to reach a Navifly OD9 or another `JCAC10003` head unit over Wi-Fi ADB, take a read-only inventory, and copy every partition off the unit with checksums. The dump is your restore point, and the source of your own `BOOTIMG` and `LOGO` for [hybrid packages](../start/glossary.md#hybrid-package). Every step was run on the tested OD9 running `V1.1.64R5`.

## What you need

- A computer with `adb`, set up as in [Build environment](../start/build-environment.md). The unit runs Android 8.1 (API 27), and a recent `adb` from Android platform-tools works against it.
- The unit and the computer on the same Wi-Fi network, or a route from the computer's subnet to the unit's address on TCP 5555.
- Free space on the computer for the images; [Partitions](../software/partitions-and-boot.md#partitions) lists their sizes.

## Connect over Wi-Fi ADB

ADB listens on TCP 5555 (`service.adb.tcp.port=5555`) with no key prompt, so only the unit's IP address is needed, which Settings → Wi-Fi shows. **[OD9]**

```sh
adb connect <unit-ip>:5555
adb devices            # expect: <unit-ip>:5555  device
adb shell id           # uid=2000(shell) on V1.1.64R5
adb shell su 0 id      # uid=0(root)
```

On `V1.1.64R5` (`ro.build.type=user`) the ADB shell is the unprivileged `shell` user. Root comes from the setuid `/system/xbin/su`, called as `su 0 <command>`; the `su -c` form is refused. SELinux is permissive, so root has full block-device access. **[OD9]** The open port is reachable from any network the unit joins, which the [security note](../software/keys-and-passwords.md#security-note) covers.

A weak Wi-Fi link shows up as about 200 ms latency and `device offline` every few minutes. On the tested OD9 the cause was the missing Wi-Fi and Bluetooth antenna, which is carried by the camera cable ([Antennas](../hardware/wiring.md#antennas)). **[OD9]**

The factory settings (Settings → factory settings, password `1234`, listed in [Keys and passwords](../software/keys-and-passwords.md#codes-the-keypad-accepts)) have a **Device Port** switch that moves ADB between the network and USB device mode. On the tested OD9 neither the rear USB lead nor the front Type-C port enumerated on a Mac in USB device mode, including after setting `/sys/devices/platform/mt_usb/cmode` by hand, so Wi-Fi is the working route. **[OD9]**

## Read-only inventory

`tools/unit/collect.sh <unit-ip> [out-dir]` pulls the inventory into `./unit-capture/`, or into the directory you name. It captures: **[src]**

- `getprop`, `uname`, `/proc/{cpuinfo,meminfo,cmdline,partitions,mounts,version}`
- the `by-name` partition links and `pm list packages -f`
- `dumpsys` for display, audio and Bluetooth
- the touch IC report (`/proc/jadard_touch/debug`) and the MCU properties
- `ivi-customer.ini`

The output contains the unit's serial number and network details, so review it before you share it.

Check the identity before you flash anything, because a package built for a different head unit can leave yours unusable. [Identify your unit](../start/identify.md) has the full list, and the inventory shows these values:

- `getprop ro.build.version.sdk` is `27`.
- `getprop ro.build.display.id` starts with `JCAC10003-`; the tested OD9 reports `JCAC10003-OC2-V1.1.64R5-250520_0757`. **[OD9]**
- `uname -a` shows kernel 3.18.79.
- The board revision is on the board-id ADC, `/sys/devices/virtual/mtk-adc-cali/mtk-adc-cali/jancar_board_id`. **[JC]**

## Full partition dump

The dump needs root and only reads. Each partition is copied to a file on the unit's own `userdata`, which is nearly empty, and hashed there before you pull it. Writing on the unit keeps the Wi-Fi link out of the copy, so a dropped connection costs a retried pull and never a corrupt image. `userdata` and `CACHE` are left out.

[Partitions](../software/partitions-and-boot.md#partitions) lists every partition with its size. `userdata` is the only one whose size depends on the eMMC (16, 32 or 64 GB), and the dump skips it. `mmcblk0boot0` (the preloader), `mmcblk0boot1` and `mmcblk0rpmb` (4 MiB each) are block devices too. The first two read with plain `dd` as root, boot0 stays write-protected (`/sys/block/mmcblk0boot0/force_ro` = 1), and RPMB was not read. **[OD9]**

1. Start the copy on the unit, detached, so that it survives the ADB connection ending. The script writes two checksum files: `PARTSUMS` holds the hash of each partition, and `SHA256SUMS` holds the hash of each image file in the form `sha256sum -c` reads.

   ```sh
   A="adb -s <unit-ip>:5555"
   cat > ondevice_dump.sh <<'EOF'
   B=/dev/block/platform/soc/11230000.mmc/by-name; O=/data/local/tmp/dump; mkdir -p $O
   for p in PRO_INFO NVRAM PROTECT_F PROTECT_S SECCFG LK TEE1 TEE2 ARM2 BOOTIMG \
            RECOVERY SEC_RO MISC LOGO METAZONE ODMDTBO VENDOR EXPDB KB DKB FRP \
            jancar ANDROID; do
     dd if=$B/$p of=$O/$p.img bs=1048576 && chmod 644 $O/$p.img
   done
   sync; cd $O
   for p in *.img; do sha256sum $B/${p%.img}; done > PARTSUMS
   sha256sum *.img > SHA256SUMS
   chmod 644 PARTSUMS SHA256SUMS; touch DONE
   EOF
   $A push ondevice_dump.sh /data/local/tmp/
   $A shell "su 0 sh -c 'setsid nohup sh /data/local/tmp/ondevice_dump.sh \
     >/dev/null 2>&1 </dev/null &'"
   ```

2. Wait until `$A shell ls /data/local/tmp/dump/DONE` finds the file, then pull the two checksum files and confirm on the computer that every image file has the hash of its partition. Both files list the partitions in the same order, so the hash columns must be identical, and `cmp` prints nothing when they are.

   ```sh
   mkdir dump && cd dump
   $A pull /data/local/tmp/dump/PARTSUMS
   $A pull /data/local/tmp/dump/SHA256SUMS
   cut -d' ' -f1 PARTSUMS > part.txt; cut -d' ' -f1 SHA256SUMS > img.txt
   cmp part.txt img.txt && rm part.txt img.txt
   ```

3. Pull every image and check the pulled files against `SHA256SUMS`. Each line must end in `OK`; pull a file again when its line says `FAILED`.

   ```sh
   for f in $(cut -c67- SHA256SUMS); do $A pull /data/local/tmp/dump/$f; done
   sha256sum -c SHA256SUMS
   ```

4. Remove the copies from the unit once every file has passed.

   ```sh
   $A shell su 0 rm -rf /data/local/tmp/dump /data/local/tmp/ondevice_dump.sh
   ```

The dump directory on the computer then holds one `.img` per partition plus `PARTSUMS` and `SHA256SUMS`. `tools/ota/build_hybrid.sh` reads `BOOTIMG.img`, `LOGO.img` and `SHA256SUMS` from it. **[src]**

The run on the tested OD9 showed these points: **[OD9]**

- toybox `dd` takes `bs=1048576`, and `bs=1M` fails with "illegal number".
- Files written by root have mode `600`. `adb pull` runs as `shell` and gets 0 bytes until they are `chmod 644`.
- The unit has no `awk`, which is why the hashes are compared on the computer.
- Streaming with `adb exec-out dd …` and single large pulls over a weak link truncated silently. A truncated pull shows up only as a checksum mismatch, so check every pulled file.
- A 512 MiB pull took about 15 minutes when the computer reached the unit through a router from another subnet.

## After dumping

Keep the images and both checksum files somewhere off the unit. The exact build on your unit is usually not available online, so this set may be the only copy of it, and every rollback starts from it.

To look inside the dump, mount the images or open them with `debugfs`: dumped partitions are raw ext4, whereas `tools/ota/sdat2img.py` is for the `.new.dat` files of an update package. Confirm that the dumped `build.prop` matches the live `getprop` and the version on the screen. On the tested OD9, `ANDROID.img` mounted read-only (`mount -o ro,loop,noload`) and its `build.prop` matched the live `getprop` on `ro.build.display.id`, `type`, `tags`, `fingerprint`, `date` and `sdk`. **[OD9]**

[Writing partitions back and recovering through BROM](recovering.md) describes how to write an image back, and the routes that work when the unit does not boot. [Building your own package](repacking.md) uses the dump's `BOOTIMG.img` and `LOGO.img`.

## Not tested

- Reading the RPMB partition. **[?]**
- The dump on builds other than `V1.1.64R5`. **[?]**
- The checksum commands of steps 1 to 3 on a unit. They were run against scratch files on a computer. **[?]**
