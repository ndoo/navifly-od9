---
description: "Step-by-step guide to building and installing a modified V1.1.80R6 firmware package for the Navifly OD9 and other JCAC10003 (AC8227L) head units through the stock recovery."
---

# Building your own package

This guide is for drivers who want modifications that change system files, such as the debloat patch, the Wi-Fi country picker or the DSP app's effect library. It builds a [hybrid package](../start/glossary.md#hybrid-package): the stock V1.1.80R6 system with the modifications you choose, together with your own kernel and boot splash, installed through a patched stock recovery that keeps your data. The whole procedure was run on the tested OD9. **[OD9]**

## Who needs a package

Some modifications go onto a running stock unit over ADB and need no package: the panel timing, the Play services fix and the DSP app itself. The [modifications overview](../modifications/index.md) says how each one is installed. If those are all you want, stay on stock and skip this guide.

A package is the route for everything that changes `/system`, and it brings these properties:

- **The touch screen and the boot splash keep working.** The V1.1.80R6 kernel has no driver for the JD9261T touch controller of the tested OD9, and its `LOGO` draws the splash garbled on a 1280×480 panel ([Known issues with V1.1.80R6](updating.md#known-issues-with-v1180r6)). A hybrid package carries your own `BOOTIMG` and `LOGO` from your dump, and the build stops when the kernel lacks your touch driver.
- **It installs through the stock recovery.** The recovery accepts any package signed with the public AOSP test key, so the install needs no unlocked bootloader, custom recovery or flash tool.
- **Your data stays.** With the [recovery that keeps your data](../modifications/recovery-nowipe.md), an install keeps Wi-Fi networks, pairings, accounts and app data, and a failed install boots back into Android.
- **The result is checked.** The build replays the image it wrote against its source and checks the package signature against the recovery's key, and the Settings recipe checks the stock files it replaces by hash.

The cost is a full dump of your unit, a computer with Docker and about 10 GiB free, the stock package download, and roughly an hour of steps. **[?]**

## What you need

- A JCAC10003 unit you have identified ([Identify your unit](../start/identify.md)), reachable over Wi-Fi ADB with root through `su 0`.
- A full dump of your own unit ([Connecting to and dumping the unit](dumping.md)). The package takes your `BOOTIMG.img` and `LOGO.img` from it, and it is your way back.
- The computer setup in [Build environment](../start/build-environment.md).
- The V1.1.80R6 `AutoUpdate` package; [Downloads](../software/firmware-builds.md#downloads) has the link and the checksum.
- Whatever the modifications you choose list under "What it needs", such as the Google WebView APK for `debloat-optimize`.
- A USB mouse, in case the unit loses its Wi-Fi settings while the touch screen does not work and you have to rejoin the network. **[?]**

## Order of steps

Each step depends on the ones before it, and a unit that already runs V1.1.80R6 with its own kernel and boot splash starts at step 4.

1. [Set up the tools](#1-set-up-the-tools).
2. [Unpack the inputs](#2-unpack-the-inputs): the stock package gives the system image to modify, the recovery image to patch, the recovery's key list and the scatter files every package needs.
3. [Get the unit onto V1.1.80R6](#3-get-the-unit-onto-v1180r6) with its own kernel and boot splash. The stock install also puts back the stock recovery, so this comes before the next step.
4. [Install the patched recovery](#4-install-the-patched-recovery). Without it the install of your package erases `/data`, and a failed install leaves the unit waiting at the recovery screen.
5. [Choose modifications](#5-choose-modifications) and stage them.
6. [Build](#6-build) the package from the staged files, your dump, the stock scatter files and the test key.
7. [Install over ADB](#install-over-adb) and [check the result](#check-the-result).

## 1. Set up the tools

Build the `od9-tools` image and start a shell in it as [The two build images](../start/build-environment.md#the-two-build-images) describes. All later commands run inside that container from the top of the repository, except the app builds that the modification pages run in `od9-dsp-build`. Start the container with `--privileged`: the staging scripts compile each odex file with the system image's own `dex2oat` under `qemu-arm`, which Docker's default seccomp profile blocks.

The container puts the scripts of `tools/` on `PATH` as they were when the image was built, which is why the commands below call them by bare name. After changing a script, build the image again or call the script by its path under `tools/`. **[src]**

## 2. Unpack the inputs

Create `in/` at the top of the repository and copy the V1.1.80R6 `AutoUpdate` zip into it, then run the following inside the container. The two `sha256sum` lines must print the hashes in their comments.

```sh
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

```sh
kernel_has.py in/dump/BOOTIMG.img jd9261t
```

The command prints the number of matches and must report at least one. If your panel uses another controller, pass its name here and to `build_hybrid.sh` as `KERNEL_MUST_HAVE` in [Build](#6-build).

## 3. Get the unit onto V1.1.80R6

Skip this step if the unit already runs V1.1.80R6 with its own kernel and boot splash. The tested OD9 took this route from V1.1.64R5: **[OD9]**

1. Install the stock `update.img` through the unit's current recovery, using the commands in [Install over ADB](#install-over-adb) with `in/update.img` as the package. Whether the V1.1.64R5 recovery keeps `/data` across an install was not established on the tested OD9 **[?]**, so expect to set up Wi-Fi again.
2. The stock kernel may not drive your touch screen and the stock `LOGO` may garble the splash ([Known issues with V1.1.80R6](updating.md#known-issues-with-v1180r6)). Write `in/dump/BOOTIMG.img` and `in/dump/LOGO.img` back as in [Write a partition back over ADB](recovering.md#write-a-partition-back-over-adb), and reboot.

The unit then shows the V1.1.80R6 version string in Settings → About, the touch screen responds, and the boot splash is upright.

## 4. Install the patched recovery

The stock V1.1.80R6 recovery wipes `/data` and `/cache` after every successful install, and after a failed one it waits for someone at the screen ([Stock recovery behaviour](../software/update-mechanism.md#stock-recovery-behaviour)). Build the patched recovery from `in/ota/recovery.img` and write it to the unit as [Recovery that keeps your data](../modifications/recovery-nowipe.md) describes. It stays in place until a package that carries a `recovery.img`, which includes every stock package, puts the stock recovery back.

## 5. Choose modifications

Each modification is a recipe directory under `recipes/`, and its page under [Modifications](../modifications/index.md) says what it changes, what it needs and how to undo it. Stage each recipe you choose as the Build section of its page describes. Staging writes the recipe's files into its own `stage/` or `out/` directory and leaves a plan next to them:

| Recipe | Page | Plan left by staging | Needs the unit while staging |
|---|---|---|---|
| `debloat-optimize` | [Debloat and boot-time patch](../modifications/debloat-optimize.md) | `build.plan` (from `apps.plan`, plus `gms.plan` with `--gms` and `services.plan` unless `--no-boot`) | only with `--gms`, which copies the apps from it |
| `settings-wifi-country` | [Wi-Fi country code picker](../modifications/wifi-country-picker.md) | `apk.plan` | no |
| `dsp` | [DSP sound app](../modifications/dsp/index.md) | `dsp.plan` | no |
| `boot-job` | [Boot job](../modifications/boot-job.md) | `bootjob.plan` | no |

The plans touch disjoint files, so any subset can be combined in any order. A plan's host paths are relative to the plan file, so combine them into one plan under `out/` and prefix each `put` and `tree` source with its recipe directory. Leave out the `add` lines of recipes you did not stage:

```sh
mkdir -p out && : > out/build.plan
add() { sed -E "s#^(put|tree) #\1 ../recipes/$1/#" "recipes/$1/$2" >> out/build.plan; }
add debloat-optimize build.plan
add settings-wifi-country apk.plan
add dsp dsp.plan
add boot-job bootjob.plan
```

## 6. Build

```sh
EDIT_PLAN=out/build.plan LABEL=od9-custom MARKER_TEXT="debloat-optimize settings-wifi-country dsp boot-job" \
  build_hybrid.sh in/system.img in/dump in/ota in/keys in/res_keys out/od9-custom
```

`MARKER_TEXT` is written to `/system/etc/od9-repack.txt`, so list the recipes you combined. The script checks the dump and the kernel, applies the plan, converts and compresses the image, replays the result against the source image, writes the `updater-script`, signs the zip and checks the signature against `res_keys`. **[src]** A successful build ends with the line `built out/od9-custom/update.zip` and writes a `SHA256SUMS` file next to the package. Your `system.img` hash differs from the tested one when your staged files differ, for example with other Play services versions.

[How the update packages are built](../software/packages.md) explains each of these steps and describes a second way to apply the plan, through a loop mount.

## Install over ADB

The ADB shell user cannot write to `/data/ota_package`, so the package goes to `/data/local/tmp` first and is moved in as root. [`uncrypt`](../start/glossary.md#uncrypt) then maps whatever `update.zip` is in that directory. Before you reboot, check that the second line of the block map holds your package's size in bytes: a package left there by a previous install would otherwise be installed in its place. **[OD9]**

```sh
adb push out/od9-custom/update.zip /data/local/tmp/update.zip
adb shell "su 0 sh -c 'mv /data/local/tmp/update.zip /data/ota_package/update.zip && chown system:cache /data/ota_package/update.zip && chmod 0660 /data/ota_package/update.zip'"
adb shell su 0 uncrypt /data/ota_package/update.zip /cache/recovery/block.map
adb shell su 0 sed -n 2p /cache/recovery/block.map   # <size of update.zip> 4096
adb shell "su 0 sh -c 'echo --update_package=@/cache/recovery/block.map > /cache/recovery/command'"
adb reboot recovery
```

A package that includes `dsp` needs one more step on the unit: run `recipes/dsp/volume_jancar.sh` in place of `adb reboot recovery`, as [A 0–50 volume scale](../modifications/dsp/volume-scale.md) describes, so that the unit's own volume settings move to the 0–50 scale with the package. On a unit that already runs a package with `dsp`, the script reports `nothing to convert` and does not reboot; run `adb reboot recovery` then.

The install takes a few minutes, after which the unit reboots into Android and rejoins Wi-Fi. **[OD9]** If the install fails, the patched recovery shows `Please reboot the device and try again!!!` and boots Android after 5 s.

## Check the result

```sh
adb shell cat /system/etc/od9-repack.txt           # your MARKER_TEXT
adb shell su 0 cat /proc/jadard_touch/debug         # IC ID: JD9261T (Jadard panels)
adb shell su 0 cat /cache/recovery/last_install     # first line = package, second = 1
```

Each modification page lists its own checks under "Check the result".

## Going back

Every package built here writes `ANDROID`, `BOOTIMG` and `LOGO` and leaves the other partitions as they are. To undo one, install a package built from the unmodified `in/system.img` without `EDIT_PLAN`, or install the stock `update.img`, which also restores the stock recovery, kernel and `LOGO`. [Rollback](updating.md#rollback) describes the routes back to the build you dumped, and each modification page lists under "Undo" anything its removal needs beyond the system image, such as `METAZONE` values or converted config files.

## Not tested

- The procedure on a unit other than the tested OD9, and from a starting build other than V1.1.64R5. **[?]**
- Controllers other than the JD9261T as `KERNEL_MUST_HAVE`. **[?]**
