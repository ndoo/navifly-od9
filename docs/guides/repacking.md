---
description: "Step-by-step guide to building and installing a modified V1.1.80R6 firmware package for the Navifly OD9 and other JCAC10003 (AC8227L) head units through the stock recovery."
---

# Building your own package

This guide builds a [hybrid package](../start/glossary.md#hybrid-package): the stock V1.1.80R6 system with the modifications you choose, together with your own kernel and boot splash, installed through a patched stock recovery that keeps your data. It starts with a base procedure that every build shares, then lets you choose the [modifications](../modifications/index.md), and ends with the build, the install and the way back. The last part explains how the packages work.

Tags as in [the index](../index.md#confidence-tags); the procedure was run on the tested OD9.

## Why build a hybrid V1.1.80R6 package

- **Newest known build.** V1.1.80R6 is the newest JCAC10003 firmware found ([Firmware builds](../software/firmware-builds.md#known-builds)), and its system image is the base every recipe here is built from.
- **Your touch screen and splash keep working.** The V1.1.80R6 kernel has no driver for the JD9261T touch controller of the tested OD9, and its `LOGO` draws the splash garbled on a 1280×480 panel. A hybrid package carries your own `BOOTIMG` and `LOGO` from your dump, and the build refuses a kernel without your touch driver.
- **It installs through the stock recovery.** The recovery accepts any package signed with the public AOSP test key, so no unlocked bootloader, TWRP or flash tool is needed.
- **Your data stays.** With the [patched recovery](../modifications/recovery-nowipe.md), an install keeps Wi-Fi, pairings, accounts and app data, and a failed install boots back into Android.
- **Checked results.** The build replays the image it wrote against its source and checks the package signature against the recovery's key, and the Settings recipe checks the stock files it replaces by hash.

The cost is a full dump of your unit, a computer with Docker and about 10 GB free, the stock package download, and roughly an hour of steps **[?]**. Not every change needs a package: the [modifications overview](../modifications/index.md) shows which ones can be applied to a running stock unit over ADB instead, such as the panel timing or the Play services fix. If those are all you want, stay on stock and skip this guide.

## Order of steps

Each step depends on the ones before it:

1. **Your own dump** comes first ([Connecting and dumping](dumping.md)). The package takes your `BOOTIMG` and `LOGO` from it, and it is your way back.
2. **The tools and the stock V1.1.80R6 package** ([Set up the tools](#set-up-the-tools), [Unpack the inputs](#unpack-the-inputs)) give the system image to modify, the recovery image to patch, the recovery's key list and the scatter files every package needs.
3. **The unit runs V1.1.80R6 with its own kernel and LOGO** ([Get the unit onto V1.1.80R6](#get-the-unit-onto-v1180r6)). Several recipes compile code on the unit against the V1.1.80R6 boot image, and the stock install also puts back the stock recovery, so this comes before the next step.
4. **The patched recovery** ([Install the patched recovery](#install-the-patched-recovery)) goes in over ADB. Without it the install of your package wipes `/data`, and a failed install leaves the unit waiting at the recovery screen.
5. **The modifications** ([Choose modifications](#choose-modifications)) are staged from the system image and, for some recipes, the running unit.
6. **Build and install** ([Build](#build), [Install over ADB](#install-over-adb)) need the staged files, your dump's `BOOTIMG`/`LOGO`, the stock scatter files and the test key.

A unit that already runs V1.1.80R6 with its own kernel and LOGO starts at step 4.

## What you need

- A JCAC10003 unit you have identified ([Identify your unit](../start/identify.md)), reachable over Wi-Fi ADB with root through `su 0` ([Connecting and dumping](dumping.md)).
- **A full dump of your own unit** ([Connecting and dumping](dumping.md)). The packages take your `BOOTIMG.img` and `LOGO.img` from it, and it is your only way back.
- The computer setup in [Build environment](../start/build-environment.md).
- The V1.1.80R6 `AutoUpdate` package (link and sha256 in [Firmware builds](../software/firmware-builds.md#downloads)).
- Whatever the modifications you choose list as build inputs, such as the Google WebView APK for `debloat-optimize`.
- A USB mouse is useful **[?]**: if the unit loses its Wi-Fi settings while touch does not work, you need some input device to rejoin the network.

## Set up the tools

Build the `od9-tools` image and start a shell in it as [Build environment](../start/build-environment.md#the-two-build-images) describes. All later commands run inside that container from the top of the repository, except the app builds that the modification pages run in `od9-dsp-build`.

## Unpack the inputs

Create `in/` at the top of the repository and copy the V1.1.80R6 `AutoUpdate` zip into it, then run the following inside the `od9-tools` container:

```bash
mkdir -p in && cd in
sha256sum 8227-961*-20251118-AutoUpdate.zip    # 45e7e55ed4edca99612d8a6835dd029ce2debff02b9c102cf3f4aff8a6aeb164
unzip -j 8227-961*-20251118-AutoUpdate.zip '*/system/update.img'
mkdir ota && (cd ota && unzip -q ../update.img)
brotli -d ota/system.new.dat.br -o system.new.dat
sdat2img.py ota/system.transfer.list system.new.dat system.img && rm system.new.dat
sha256sum system.img                            # 8c21458271194d4829d7f98ee702d039bbd773d992f28a6610f3eeab71bed7cc

# the public AOSP test key that signs these packages
mkdir -p keys
B=https://android.googlesource.com/platform/build/+/refs/heads/oreo-mr1-release/target/product/security
for f in testkey.pk8 testkey.x509.pem; do curl -fsSL "$B/$f?format=TEXT" | base64 -d > keys/$f; done
openssl pkcs8 -inform DER -nocrypt -in keys/testkey.pk8 -out keys/testkey.key.pem
# the AOSP platform key, which signs the patched apps (Settings, DSP)
for f in platform.pk8 platform.x509.pem; do curl -fsSL "$B/$f?format=TEXT" | base64 -d > keys/$f; done
openssl pkcs8 -inform DER -nocrypt -in keys/platform.pk8 -out keys/platform.key.pem

# the recovery's key list, used to check each package before you install it
mkdir -p rec/rd && unpack_bootimg --boot_img ota/recovery.img --out rec/img
(cd rec/rd && gzip -dc ../img/ramdisk | cpio -id --quiet res/keys) && cp rec/rd/res/keys res_keys
cd ..
```

Copy your dump's `BOOTIMG.img`, `LOGO.img` and `SHA256SUMS` into `in/dump/`. Then check that your kernel drives your touch controller; for a JD9261T panel:

```bash
kernel_has.py in/dump/BOOTIMG.img jd9261t
```

If your panel uses another controller, pass its name to `build_hybrid.sh` as `KERNEL_MUST_HAVE` in [Build](#build).

## Get the unit onto V1.1.80R6

Skip this step if the unit already runs V1.1.80R6 with its own kernel and LOGO. This is the route the tested OD9 took from V1.1.64R5 **[OD9]**:

1. Install the stock `update.img` through the unit's current recovery, using the ADB route in [Install over ADB](#install-over-adb) with `in/update.img` as the package. The V1.1.64R5 recovery kept `/data`, so Wi-Fi and ADB came back after the install. Other builds' recoveries may wipe it **[?]**.
2. The new kernel may not drive your touch screen and the new LOGO may garble the splash ([Known issues](updating.md#known-issues-with-v1180r6)). Write your own back over ADB, with the [eMMC write protection](../software/partitions-and-boot.md#emmc-write-protection) lifted for the write:

```bash
P=/dev/block/platform/soc/11230000.mmc/by-name
adb push in/dump/BOOTIMG.img in/dump/LOGO.img /data/local/tmp/
adb shell "su 0 sh -c 'echo 0 > /sys/kernel/debug/mmc0/sw_wp_en; \
  dd if=/data/local/tmp/BOOTIMG.img of=$P/BOOTIMG bs=1048576; \
  dd if=/data/local/tmp/LOGO.img of=$P/LOGO bs=1048576; \
  echo 1 > /sys/kernel/debug/mmc0/sw_wp_en; sync'"
adb shell su 0 sha256sum $P/BOOTIMG $P/LOGO     # must match your dump's SHA256SUMS
adb shell su 0 rm /data/local/tmp/BOOTIMG.img /data/local/tmp/LOGO.img
adb reboot
```

`dd` exits 0 even when the write protection drops the write, so the hash check is the only proof that it worked.

## Install the patched recovery

The stock V1.1.80R6 recovery wipes `/data` and `/cache` after every successful install, and after a failed one it waits for someone at the screen ([Stock recovery behaviour](../software/update-mechanism.md#stock-recovery-behaviour)). Build the patched recovery from `in/ota/recovery.img` and write it to the unit as [Recovery that keeps your data](../modifications/recovery-nowipe.md#build) describes. It stays in place until a package that carries a `recovery.img`, which includes every stock package, puts the stock recovery back.

## Choose modifications

Each modification is a recipe directory under `recipes/`. Its page in [Modifications](../modifications/index.md) says why you might want it and gives a recipe card with its inputs, the files it changes and how to revert it. Stage each recipe you choose as its page's Build section describes; staging writes the recipe's files into its own `stage/` or `out/` directory and leaves a plan next to them:

| Recipe | Page | Plan left by staging | Needs the unit while staging |
|---|---|---|---|
| `debloat-optimize` | [Debloat and boot-time patch](../modifications/debloat-optimize.md) | `build.plan` (from `apps.plan`, plus `gms.plan` with `--gms` and `services.plan` unless `--no-boot`) | yes, for the `services.jar` patch and for `--gms` |
| `settings-wifi-country` | [Wi-Fi country code picker](../modifications/wifi-country-picker.md) | `apk.plan` | yes, to compile the odex files |
| `dsp` | [DSP sound app](../modifications/dsp/index.md) | `dsp.plan` | yes, to compile the patched audio service |
| `boot-job` | [60 Hz panel timing](../modifications/panel-60hz.md) and [Play services settings loop](../modifications/play-services-loop.md) | `bootjob.plan` | no |

The plans touch disjoint files, so any subset can be combined in any order. A plan's host paths are relative to the plan file ([Editing the system image](#editing-the-system-image)), so combine them into one plan under `out/` and prefix each `put` and `tree` source with its recipe directory. Leave out the `add` lines of recipes you did not stage:

```bash
mkdir -p out && : > out/build.plan
add() { sed -E "s#^(put|tree) #\1 ../recipes/$1/#" "recipes/$1/$2" >> out/build.plan; }
add debloat-optimize build.plan
add settings-wifi-country apk.plan
add dsp dsp.plan
add boot-job bootjob.plan
```

## Build

```bash
EDIT_PLAN=out/build.plan LABEL=od9-custom MARKER_TEXT="debloat-optimize settings-wifi-country dsp boot-job" \
  build_hybrid.sh in/system.img in/dump in/ota in/keys in/res_keys out/od9-custom
```

`MARKER_TEXT` is written to `/system/etc/od9-repack.txt`, so list the recipes you combined. The script checks the dump and the kernel, applies the plan, converts and compresses the image, replays the result against the source image, writes the `updater-script`, signs the zip with `signapk -w`, and checks the signature against `res_keys`. It ends with `built out/od9-custom/update.zip` and writes `SHA256SUMS`. Your `system.img` hash differs from the tested one when your staged files differ, for example with other Play services versions.

To edit the image with standard tools instead of `sysedit.py`, apply the same plan with a loop mount and build without `EDIT_PLAN`. This gives the same files, owners, modes and SELinux labels, but it needs root and a host that is not SELinux-enforcing (the container on macOS or Debian works; Fedora refuses the label writes):

```bash
cp in/system.img work-system.img && truncate -s $((393216 * 4096)) work-system.img
plan_mount.sh work-system.img out/build.plan
LABEL=od9-custom MARKER_TEXT="debloat-optimize settings-wifi-country dsp boot-job" \
  build_hybrid.sh work-system.img in/dump in/ota in/keys in/res_keys out/od9-custom
```

## Install over ADB

The ADB shell user cannot write to `/data/ota_package`, so the package goes to `/data/local/tmp` first and is moved in as root. `uncrypt` maps whatever `update.zip` is in that directory, so check that the second line of the block map holds your package's size in bytes before you reboot; an older package left there from an earlier install would otherwise be installed instead **[OD9]**.

```bash
adb push out/od9-custom/update.zip /data/local/tmp/update.zip
adb shell "su 0 sh -c 'mv /data/local/tmp/update.zip /data/ota_package/update.zip && chown system:cache /data/ota_package/update.zip && chmod 0660 /data/ota_package/update.zip'"
adb shell su 0 uncrypt /data/ota_package/update.zip /cache/recovery/block.map
adb shell su 0 sed -n 2p /cache/recovery/block.map   # <size of update.zip> 4096
adb shell "su 0 sh -c 'echo --update_package=@/cache/recovery/block.map > /cache/recovery/command'"
adb reboot recovery
```

A package that includes `dsp` needs one more step on the unit: run `recipes/dsp/volume_jancar.sh` in place of `adb reboot recovery`, as the [DSP sound app](../modifications/dsp/index.md) page describes, so that the unit's own volume settings move to the 0–50 scale with the package. On a unit that already runs a package with `dsp`, the script reports `nothing to convert` and does not reboot; run `adb reboot recovery` then.

The install takes a few minutes, after which the unit reboots into Android and rejoins Wi-Fi **[OD9]**. If the install fails, the patched recovery shows `Please reboot the device and try again!!!` and boots Android after 5 s.

Check the result:

```bash
adb shell cat /system/etc/od9-repack.txt           # your MARKER_TEXT
adb shell su 0 cat /proc/jadard_touch/debug         # IC ID: JD9261T (Jadard panels)
adb shell su 0 cat /cache/recovery/last_install     # first line = package, second = 1
```

With `debloat-optimize`, the tested OD9 also showed **[OD9]**:

```bash
adb shell dumpsys webviewupdate | grep -i current   # com.google.android.webview 138.0.7204.181
adb shell df /system                                # about 430 MB free, was 125 MB
adb logcat -b events -d | grep wm_boot_animation_done   # about 18.7 s after the next cold boot, was 22–23 s
```

Play services may crash once during the first boot and then stay up **[OD9]**. Updated copies in `/data/app` with the same versionCode stay active; the `/system` copies are the fallback after a factory reset. Each modification page lists its own checks.

## Going back

Every package writes `ANDROID`, `BOOTIMG` and `LOGO` and nothing else. To undo, write the `ANDROID.img` from your dump (or install the stock `update.img`, which also restores the stock recovery). [Rollback](updating.md#rollback) describes the routes, and each modification page lists anything its revert needs beyond the system image, such as `METAZONE` values or converted config files.

## How the packages work

### The hybrid rule

`build_hybrid.sh` puts your own `BOOTIMG` and `LOGO` in every package and refuses to build unless the kernel contains the touch driver string (`KERNEL_MUST_HAVE`, default `jd9261t`). A plain repack of the stock package would bring back the V1.1.80R6 kernel and LOGO, which leave a JD9261T panel without touch and draw a garbled, rotated splash **[OD9]**. RECOVERY, LK, TEE, ARM2, ODMDTBO and VENDOR are left as they are on the unit.

### What the Jancar recovery requires

Besides a valid signature, the stock recovery needs `scatter.txt` in the package root. Without it the recovery logs `Error: Invalid OTA package, missing scatter` and aborts before the `updater-script` runs. It compares the scatter's partition offsets with the eMMC (`Error: Partition table not match`) and reads `product_version.txt` **[OD9]**. `build_hybrid.sh` copies the stock `scatter.txt`, `type.txt`, `product_version.txt` and `file_contexts.bin` into every package and leaves out zip directory entries, which the stock package does not have. The `updater-script` keeps the stock device gate (`ro.product.device == "8227L_demo"`), runs `block_image_update` on `ANDROID`, and writes `boot.img` → `BOOTIMG` and `logo.bin` → `LOGO`. Recovery can write `BOOTIMG` directly, because the [eMMC write protection](../software/partitions-and-boot.md#emmc-write-protection) applies only to writes from Android.

### Signing

The stock recovery's `res/keys` is a mincrypt v1 key (RSA-2048, e=3, SHA-1) whose modulus is the AOSP test key's, so any package signed with that public key passes ([Signing keys](../software/keys-and-passwords.md#signing-keys)). `build_hybrid.sh` signs with Debian's `signapk.jar -w`. Without it, `sign_ota.py` produces the same kind of whole-file signature with the `openssl` CLI; on Fedora/RHEL it sets a temporary `OPENSSL_CONF` because the system crypto policy refuses SHA-1 signatures. `verify_ota.py` checks a package the way the recovery's `verify_file` does. The package format itself is AOSP's block-based OTA ([AOSP OTA documentation](https://source.android.com/docs/core/ota)).

### Editing the system image

`sysedit.py` edits the ext4 image through `debugfs -w` and needs no root or mount, which is why it also works on SELinux-enforcing hosts. New directories get mode 0755, new files 0644, owner root and the label `u:object_r:system_file:s0`, as in the stock `/system/app` and `/system/priv-app`. Every written file is read back and compared by hash. `plan_mount.sh` does the same through a loop mount. Plan lines are `rm <path>`, `mkdir <path>`, `put <host-file> <path>` and `tree <host-dir> <path>`, with image paths relative to the partition root and host paths relative to the plan file.

Each `put` also sets the modification time of the directory it writes into. Android keeps a parsed copy of every app under `/data/system/package_cache` and reuses it while the app's directory is older than that copy, and `debugfs` leaves the directory time alone when a file in it is replaced. On the tested OD9 a package that replaced the APK of a platform-signed app in its `/system/priv-app` directory without the new directory time kept the old version code after the install, so an older copy of the app under `/data/app` stayed in use; the same package built with the directory time set made the system copy take over. **[OD9]**

`img2sdat.py` writes a v4 transfer list that covers every block of the 393216-block `ANDROID` partition (`new` for data, `zero` for all-zero runs), so the result does not depend on what the partition held before, and `apply_sdat.py` replays it against the source image.

## Other routes

- **Live over ADB**, for quick experiments: lift the [eMMC write protection](../software/partitions-and-boot.md#emmc-write-protection), `mount -o remount,rw /system` (or `/vendor`), change files, and reboot. A live write changes ext4 metadata, so the partition no longer matches any image, and a file that a running process has mapped keeps the partition busy until the next reboot. Your dump undoes it.
- **TWRP and Magisk**: TWRP 3.4.0-0 and 3.3.1 ports exist for JCAC10003 in 1/16, 2/16, 1/32 and 2/32 (RAM/eMMC GB) variants, and an `ATCUPG+TWRP` package installs TWRP over a running system. A Magisk-patched `boot.img` then gives systemless root. Pick the variant for your RAM and eMMC size **[JC, 4pda FAQ #64/#67; untested here]**.
- **USB stick**: the stock [`AutoUpdate/`](../start/glossary.md#autoupdate) installer ([Update mechanism](../software/update-mechanism.md)) also runs `ui/update_*` scripts and installs APKs from `apk/`, which suits adding apps without touching `/system`.
