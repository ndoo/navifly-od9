# Navifly OD9 — Connecting to and dumping the unit

This page shows how to reach an OD9 over Wi-Fi ADB, take a read-only inventory, and copy every partition off the unit with hashes. The Wi-Fi route was run on an OD9 running `V1.1.64R5`; the BROM / SP Flash fallback in §4 is untested. Take the dump before you flash anything: it is your restore point.

The real OS is Android 8.1 (API 27). `adb` on the host works against it; use a recent platform-tools. Tags: **[OD9]** confirmed on the tested OD9, **[JC]** from JCAC10003 firmware or forum reports, **[?]** unverified.

## 1. Connect over Wi-Fi ADB (primary route)

ADB listens on **TCP 5555** (`service.adb.tcp.port=5555`) with no key prompt, so only the unit's IP is needed (Settings → Wi-Fi). Put the unit and the host on the same network, or allow the host's subnet through to the unit's address on TCP 5555.

```bash
adb connect <unit-ip>:5555
adb devices            # expect: <unit-ip>:5555  device
adb shell id           # uid=2000(shell) on V1.1.64R5
adb shell su 0 id      # uid=0(root)
```

On `V1.1.64R5` (`ro.build.type=user`) the ADB shell is the unprivileged `shell` user. Root comes from the setuid `/system/xbin/su`, called as `su 0 <command>` (the `su -c` form is not accepted). SELinux is permissive, so root has full block-device access. **[OD9]**

A weak Wi-Fi link shows up as ~200 ms latency and `device offline` every few minutes. On the tested OD9 the cause was the missing Wi-Fi/BT antenna, which is carried by the camera cable (see [hardware.md](../hardware/overview.md) §5.6). **[OD9]**

The factory menu (Settings → factory settings, password in [keys-and-passwords.md](../software/keys-and-passwords.md)) has a **Device Port** switch that moves ADB between network and USB device mode. On the tested OD9 neither the rear USB lead nor the front Type-C port enumerated on a Mac in USB device mode, including after setting `/sys/devices/platform/mt_usb/cmode` by hand, so Wi-Fi is the working route. **[OD9]**

## 2. Read-only inventory (safe, do this first)

`tools/unit/collect.sh <unit-ip> [out-dir]` pulls the inventory into `./unit-capture/` (or the directory you name). It captures:

- `getprop`, `uname`, `/proc/{cpuinfo,meminfo,cmdline,partitions,mounts,version}`
- the `by-name` partition links and `pm list packages -f`
- `dumpsys` for display, audio and Bluetooth
- the touch IC report (`/proc/jadard_touch/debug`) and the MCU properties
- `ivi-customer.ini`

The output contains the unit's serial number and network details, so review it before you share it.

Check the identity before you flash anything, because a package built for a different head unit can brick yours:

- `getprop ro.build.version.sdk` is `27`.
- `getprop ro.build.display.id` starts with `JCAC10003-` (the tested OD9 reports `JCAC10003-OC2-V1.1.64R5-250520_0757`).
- `uname -a` shows kernel 3.18.79.
- the board revision is on the `jancar_board_id` ADC (see [hardware.md](../hardware/overview.md)).

## 3. Full partition dump (read-only, needs root)

Copy each partition to a file on the unit's own `userdata` (nearly empty), hash it there, then pull it. Writing on the unit keeps the Wi-Fi link out of the copy, so a dropped connection costs a retried pull and never a corrupt image. Skip `userdata` and `CACHE`.

The partition table with sizes is in [software.md](../software/overview.md) §2. `userdata` is the only size that depends on the eMMC (16, 32 or 64 GB), and you skip it. `mmcblk0boot0` (the preloader), `mmcblk0boot1` and `mmcblk0rpmb` (4 MiB each) are also block devices. The first two read with plain `dd` as root; boot0 stays write-protected (`/sys/block/mmcblk0boot0/force_ro` = 1). RPMB was not read. **[OD9]**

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

## 4. BROM / SP Flash read-back (fallback, for preloader + unbrick)

MediaTek download mode, hw code `0x8127`. The **unit must be powered** for any flash or read-back: it enters BROM when you apply +12 V (yellow) + GND (black) **after** the tool is already waiting, using a USB **A-to-A (male-male)** adapter from the rear USB lead. Watch for the red progress bar at the bottom of SP Flash Tool, then stop cutting power. **[JC]** (4pda FAQ 1080009 #28.) Untested on an OD9.

### SP Flash Tool region map (from the 4pda FAQ, #24/#25)

Memory-Test (RAM Test only) with the unit's scatter gives the region map; only four regions are non-zero:

| Region | Size |
|---|---|
| `EMMC_PART_BOOT1` | `0x400000` (4 MiB) — holds the **preloader** |
| `EMMC_PART_BOOT2` | `0x400000` (4 MiB) |
| `EMMC_PART_RPMB` | `0x400000` (4 MiB) |
| `EMMC_PART_USER` | depends on the eMMC size: `0x748000000` (≈29824 MiB) on the FAQ's 32 GB unit. The tested OD9 has a 64 GB eMMC (`mmcblk0` = 61063168 KiB), so expect about twice that |

Read-Back each with start `0x0` and the finish = its size. The `EMMC_PART_USER` read-back **times out at ~15 minutes**; what has been read by then is enough to carve a full clean firmware (system/vendor/boot/etc.) with 7-Zip. Extract the preloader + scatter from a `BOOT1` dump with **WwR MTK** (preloader analysis → save; autopilot → create scatter).

### mtkclient alternative

```bash
mtk r preloader preloader.bin        # or: mtk rl dump_full/   (read all by scatter)
mtk gpt                              # dump the partition table
```

Never `Format All` / `Firmware Upgrade` in SP Flash Tool, and never flash another unit's `preloader`: that is the classic hard-brick. Read-back only, until a full backup exists. mtkclient support for hw code `0x8127` is reported but not confirmed on `JAC_8229`; verify on the bench before relying on it. **[?]**

### Test point (unbrick entry)

If the preloader is wiped and the unit won't enumerate, there is a **test point** on the JCAC10003 board: short it to **GND** while applying power, release once the SP Flash Tool red bar starts. Its exact pad location is a board photo in the 4pda FAQ (#45); locate it on your board before relying on it. For a wiped preloader, restore with SP Flash Tool **Write Memory** (Ctrl+Alt+V → Window → Write Memory): write a known `BOOT1` dump at `0x0` region BOOT1, then `userdata` at `0x0` region Emmc User, then factory-reset (4pda #49). **[JC]**

### Recovery without a flash tool

If a bad "service" image left the unit boot-looping recovery, rename a good package's `AutoUpdate/` folder to **`RecoveryUpdate/`** on a FAT32 stick and insert it: stock recovery reflashes from it (4pda #46). This needs no PC and no test point. **[JC]**

## 5. After dumping

- Keep the images and `SHA256SUMS` somewhere off the unit. That set is your restore point and your `BOOTIMG` / `LOGO` source for hybrid update packages (see [repacking.md](repacking.md)).
- Unpack the dumped `boot`/`system`/`vendor` with the same flow as the public images. `tools/ota/sdat2img.py` is for OTA `.new.dat`; dumped partitions are raw ext4, so mount them or use `debugfs`. Confirm that the dumped `build.prop` matches the live `getprop` and the on-screen version. On the tested OD9, `ANDROID.img` mounted read-only (`mount -o ro,loop,noload`) and its `build.prop` matched live `getprop` on `ro.build.display.id`, `type`, `tags`, `fingerprint`, `date` and `sdk`. **[OD9]**

## 6. Debug / service access

- **ADB over TCP 5555** is on by default with no key prompt and is the main route in; see [dumping.md](dumping.md). On `V1.1.64R5` the shell is `uid=2000`, and root comes from `su 0 <command>`.- **eMMC write protection.** The kernel's MSDC driver aborts writes to protected partitions such as `BOOTIMG` (`[MSDC_WP]... force fail`) while `/sys/kernel/debug/mmc0/sw_wp_en` is `1`, its value at every boot; `dd` still exits 0. Writing `0` there lifts the protection until it is set back or the unit reboots, so do that before writing a partition from the running system. Writing `/vendor` live also needs `mount -o remount,rw /vendor` after the `sw_wp_en` change. **[OD9]**
- **USB device mode** is selected with the factory menu's Device Port switch (password `1234`, see [keys-and-passwords.md](../software/keys-and-passwords.md)). On the tested OD9 neither the rear USB lead nor the front Type-C port enumerated on a Mac in that mode, so Wi-Fi ADB is the working route. **[OD9]**
- **MediaTek BROM** (USB) for SP Flash Tool / mtkclient read-back and unbrick; reached with a USB A-to-A (male-male) cable with power applied after the tool is waiting, or by shorting a board **test point** to GND while the tool waits. A test point does exist on JCAC10003 boards (its photo is in the 4pda FAQ topic 1080009 #45); locate the pad on your board before relying on it. BROM is untested on an OD9. **[JC]**
- **UART**: MediaTek preloader/LK log. On some 8227L boards TX is 921600 baud; no verified `JAC_8229` UART pad location is documented. **[AC/?]**
- Board-id ADC: `/sys/devices/virtual/mtk-adc-cali/mtk-adc-cali/jancar_board_id`. **[JC]**
