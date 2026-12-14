# Building and installing your own firmware package

This guide builds and installs, from start to finish, the same modified firmware that runs on the tested OD9: V1.1.80R6 with unused apps removed, Google WebView 138 in place of the Android 8 WebView, optionally the current Google Play services and Play Store in `/system`, and a `services.jar` patch that cuts about 3 s from the boot, all in one package (`recipes/debloat-optimize/`). The package keeps your own kernel and boot splash, and goes in through a patched stock recovery that keeps your data. The second half explains how the packages and the recovery patches work.

Tags: **[OD9]** done on the tested OD9, **[JC]** from JCAC10003 firmware, **[?]** unverified.

## Order of steps

Each step depends on the ones before it:

1. **Your own dump** comes first. The package takes your `BOOTIMG` and `LOGO` from it, and it is your way back.
2. **The tools and the stock V1.1.80R6 package** (steps 1–2) give the system image to modify, the recovery image to patch, the recovery's key list and the scatter files every package needs.
3. **The unit runs V1.1.80R6 with its own kernel and LOGO** (step 3). The boot-time patch is compiled on the unit against the V1.1.80R6 boot image, and the stock install also puts back the stock recovery, so it has to come before the next step.
4. **The patched recovery** (step 4) goes in over ADB. Without it the install of your package wipes `/data`, and a failed install leaves the unit waiting at the recovery screen.
5. **Staging** (step 5) needs the system image, the WebView APK and the running unit: for the boot-time patch, and with `--gms` for the Play services copies.
6. **Build and install** (steps 6–7) need the staged files, your dump's `BOOTIMG`/`LOGO`, the stock scatter files and the test key.

A unit that already runs V1.1.80R6 with its own kernel and LOGO starts at step 4.

## What you need

- A JCAC10003 unit you have identified ([firmware.md](firmware.md)), reachable over Wi-Fi ADB with root through `su 0` ([dumping.md](dumping.md)).
- **A full dump of your own unit** ([dumping.md](dumping.md)). The packages take your `BOOTIMG.img` and `LOGO.img` from it, and it is your only way back.
- A Linux machine, or Docker on macOS/Windows/Linux, with about 10 GB free.
- The V1.1.80R6 `AutoUpdate` package (link and sha256 in [firmware.md](firmware.md)).
- Google WebView 138.0.7204.181 for armeabi-v7a, Android 8.0+ (versionCode `720418100`), for example from APKMirror. 138 is the last WebView line that supports Android 8.x.
- A USB mouse is useful **[?]**: if the unit loses its Wi-Fi settings while touch does not work, you need some input device to rejoin the network.

## 1. Set up the tools

```bash
git clone <this repository> od9 && cd od9
docker build -t od9-tools tools/
docker run --rm -it --privileged -v "$PWD":/work -w /work od9-tools
```

All later commands run inside that container (or on a Debian/Ubuntu host with the packages in [tools/README.md](../tools/README.md)). `--privileged` is only needed for loop mounts (`plan_mount.sh`); the default route (`sysedit.py`) runs without root.

## 2. Unpack the inputs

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
# the AOSP platform key, which signs the Settings apps (only for recipes/settings-wifi-country)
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

If your panel uses another controller, pass its name to `build_hybrid.sh` as `KERNEL_MUST_HAVE` in step 6.

## 3. Get the unit onto V1.1.80R6 (skip if it already runs it)

This is the route the tested OD9 took from V1.1.64R5 **[OD9]**:

1. Install the stock `update.img` through the unit's current recovery, using the ADB route in step 7 with `in/update.img` as the package. The V1.1.64R5 recovery kept `/data`, so Wi-Fi and ADB came back after the install. Other builds' recoveries may wipe it **[?]**.
2. The new kernel may not drive your touch screen and the new LOGO may garble the splash ([updating.md](updating.md), Known issues). Write your own back over ADB:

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

`dd` exits 0 even when the eMMC write protection silently drops the write, so the hash check is the only proof that it worked.

## 4. Install the patched recovery

The stock V1.1.80R6 recovery wipes `/data` and `/cache` after **every** successful install, and after a failed one it waits forever for someone at the screen. The recipe patches both ([How the recovery patches work](#how-the-recovery-patches-work)). Run it as root (the container is root):

```bash
recipes/recovery-nowipe/make.sh in/ota/recovery.img recovery-nowipe.img
# f9e1ea3093f2e2b115a221333be3c51c5c6258f0d7f8c163f736679e050517a6, 10821632 bytes

P=/dev/block/platform/soc/11230000.mmc/by-name
adb push recovery-nowipe.img /data/local/tmp/
adb shell "su 0 sh -c 'echo 0 > /sys/kernel/debug/mmc0/sw_wp_en; \
  dd if=/data/local/tmp/recovery-nowipe.img of=$P/RECOVERY bs=1048576; \
  echo 1 > /sys/kernel/debug/mmc0/sw_wp_en; sync'"
adb shell "su 0 dd if=$P/RECOVERY bs=2048 count=5284 2>/dev/null | sha256sum"   # f9e1ea30…
adb shell su 0 rm /data/local/tmp/recovery-nowipe.img
```

`init.rc` has `flash_recovery` commented out, so Android does not restore the stock recovery at boot **[OD9]**. Any package that contains a `recovery.img`, which includes every stock package, puts the stock recovery back.

## 5. Stage the files

```bash
recipes/debloat-optimize/stage.sh in/system.img GoogleWebView-138.0.7204.181-armeabi-v7a.apk <unit-ip>
# or, to also move the unit's updated Play services and Play Store into /system:
recipes/debloat-optimize/stage.sh --gms in/system.img GoogleWebView-138.0.7204.181-armeabi-v7a.apk <unit-ip>
```

`stage.sh` collects the three parts of the package into `recipes/debloat-optimize/stage/` and writes the matching `build.plan`:

- **Apps** (`apps.plan`): removes AISpeech, OP01Gallery, OP01SoundRecorder, ivi-alcohol, ivi-dabpro, YGPS, MTKLogger, WAPPushManager, MtkSimProcessor, the bundled Chrome, YouTube and Maps, and the AOSP WebView, and adds Google WebView. Delete a line from the plan to keep that app. The script checks the WebView APK's hash (`a7de80d7…`), or at least its Google WebView signing certificate.
- **Play services and Play Store** (`gms.plan`, only with `--gms`): copies `/data/app/com.google.android.gms-*` and `com.android.vending-*` (APKs and `lib/arm`, without `oat/`) from the unit. They are signed with the same Google certificate as the system copies, so they replace them as system updates.
- **Boot-time patch** (`services.plan`): `services.sh` changes `services.jar` so that the boot waits 1 s instead of 5 s for the keyguard and does not wait for the wallpaper ([boot.md](boot.md)). It downloads smali/baksmali 2.5.2 (checked by hash), deodexes `services.odex` from `in/system.img`, applies `services.diff`, reassembles it (the `classes.dex` hash is `8715aa12…`), and compiles the odex/vdex on the unit with the stock build's `dex2oat` flags. The odex has to be compiled against the unit's own boot image, so this part needs the unit **already running** V1.1.80R6 (step 3), and the script checks that. `--no-boot` leaves the patch out.

**Optional: Wi-Fi country code picker** (`recipes/settings-wifi-country/`). `apk.sh` builds patched copies of the Android Settings app (`MtkSettings`) and the Jancar Settings app (`ivi-settings`) that add a country picker to Settings → Network → ⋮ and to the Jancar Wi-Fi dialog ([wifi.md](wifi.md#country-code-picker)). For each app it deodexes the code from `in/system.img`, applies the smali diff, adds the new classes, re-signs the APK with the platform key, aligns it, compiles the odex on the unit and writes the APK, odex and vdex to `stage/`. Append its plan to the build plan before step 6:

```bash
recipes/settings-wifi-country/apk.sh in/system.img <unit-ip> keys/platform.x509.pem keys/platform.key.pem
cat recipes/settings-wifi-country/apk.plan >> recipes/debloat-optimize/build.plan
```

The plan replaces the two apps' APK, odex and vdex files only, and it assumes the stock V1.1.80R6 copies of those files, which the script checks by hash **[OD9]**. On a unit where an app was compiled into `/data/dalvik-cache` before, `cmd package compile -m speed -f com.android.settings` (and `com.jancar.settings`) replaces the copy that no longer matches **[OD9]**.

**Optional: boot job** (`recipes/boot-job/`). A small Java program, started by an init file at `post-fs-data` on every boot, writes the 60 Hz panel timing to `METAZONE` ([display.md](display.md#5-changing-the-timing)) and gives Play services' `phenotype.db` the columns whose absence keeps Play services busy ([software.md](software.md#8-google-play-services-settings-loop)). `build.sh` compiles it in the `apps/dsp` image, which has the Android SDK. Its plan's host paths are relative to `recipes/boot-job/`, so rewrite them when you append it to the build plan:

```bash
docker run --rm -v "$PWD":/work -w /work/recipes/boot-job od9-dsp-build ./build.sh
sed 's|^put |put ../boot-job/|' recipes/boot-job/bootjob.plan >> recipes/debloat-optimize/build.plan
```

The timing values fit a panel with the same timing as the tested OD9; the job leaves other values alone, but read [display.md](display.md) §4–§5 before you include it.

## 6. Build

```bash
EDIT_PLAN=recipes/debloat-optimize/build.plan LABEL=debloat-optimize MARKER_TEXT="debloat-optimize" \
  build_hybrid.sh in/system.img in/dump in/ota in/keys in/res_keys out/debloat-optimize
```

The script checks the dump and the kernel, applies the plan, converts and compresses the image, replays the result against the source image, writes the `updater-script`, signs the zip with `signapk -w`, and checks the signature against `res_keys`. It ends with `built out/debloat-optimize/update.zip` and writes `SHA256SUMS`. Your `system.img` hash differs from the tested one when your Play services versions differ.

To edit the image with standard tools instead of `sysedit.py`, apply the same plan with a loop mount and build without `EDIT_PLAN`. This gives the same files, owners, modes and SELinux labels, but it needs root and a host that is not SELinux-enforcing (the container on macOS or Debian works; Fedora refuses the label writes):

```bash
cp in/system.img work-system.img && truncate -s $((393216 * 4096)) work-system.img
plan_mount.sh work-system.img recipes/debloat-optimize/build.plan
LABEL=debloat-optimize MARKER_TEXT="debloat-optimize" \
  build_hybrid.sh work-system.img in/dump in/ota in/keys in/res_keys out/debloat-optimize
```

## 7. Install over ADB

```bash
adb push out/debloat-optimize/update.zip /data/ota_package/update.zip
adb shell su 0 uncrypt /data/ota_package/update.zip /cache/recovery/block.map
adb shell "su 0 sh -c 'echo --update_package=@/cache/recovery/block.map > /cache/recovery/command'"
adb reboot recovery
```

The install takes a few minutes, after which the unit reboots into Android and rejoins Wi-Fi **[OD9]**. If the install fails, the patched recovery shows `Please reboot the device and try again!!!` and boots Android after 5 s.

Check the result:

```bash
adb shell cat /system/etc/od9-repack.txt           # debloat-optimize
adb shell dumpsys webviewupdate | grep -i current   # com.google.android.webview 138.0.7204.181
adb shell su 0 cat /proc/jadard_touch/debug         # IC ID: JD9261T (Jadard panels)
adb shell su 0 cat /cache/recovery/last_install     # first line = package, second = 1
adb shell df /system                                # about 430 MB free, was 125 MB
adb logcat -b events -d | grep wm_boot_animation_done   # about 18.7 s after the next cold boot, was 22–23 s
```

Play services may crash once during the first boot and then stay up **[OD9]**. Updated copies in `/data/app` with the same versionCode stay active; the `/system` copies are the fallback after a factory reset.

## 8. Going back

Every package writes `ANDROID`, `BOOTIMG` and `LOGO` and nothing else. To undo, write the `ANDROID.img` from your dump (or install the stock `update.img`, which also restores the stock recovery). [updating.md](updating.md) describes the rollback routes.

## How the packages work

### The hybrid rule

`build_hybrid.sh` puts your own `BOOTIMG` and `LOGO` in every package and refuses to build unless the kernel contains the touch driver string (`KERNEL_MUST_HAVE`, default `jd9261t`). A plain repack of the stock package would bring back the V1.1.80R6 kernel and LOGO, which leave a JD9261T panel without touch and draw a garbled, rotated splash **[OD9]**. RECOVERY, LK, TEE, ARM2, ODMDTBO and VENDOR are left as they are on the unit.

### What the Jancar recovery requires

Besides a valid signature, the stock recovery needs `scatter.txt` in the package root. Without it the recovery logs `Error: Invalid OTA package, missing scatter` and aborts before the `updater-script` runs. It compares the scatter's partition offsets with the eMMC (`Error: Partition table not match`) and reads `product_version.txt` **[OD9]**. `build_hybrid.sh` copies the stock `scatter.txt`, `type.txt`, `product_version.txt` and `file_contexts.bin` into every package and leaves out zip directory entries, which the stock package does not have. The `updater-script` keeps the stock device gate (`ro.product.device == "8227L_demo"`), runs `block_image_update` on `ANDROID`, and writes `boot.img` → `BOOTIMG` and `logo.bin` → `LOGO`. Recovery can write `BOOTIMG` directly: the eMMC write protection applies only to writes from Android.

### Signing

The stock recovery's `res/keys` is a mincrypt v1 key (RSA-2048, e=3, SHA-1) whose modulus is the AOSP test key's, so any package signed with that public key passes ([keys-and-passwords.md](keys-and-passwords.md)). `build_hybrid.sh` signs with Debian's `signapk.jar -w`. Without it, `sign_ota.py` produces the same kind of whole-file signature with the `openssl` CLI; on Fedora/RHEL it sets a temporary `OPENSSL_CONF` because the system crypto policy refuses SHA-1 signatures. `verify_ota.py` checks a package the way the recovery's `verify_file` does.

### Editing the system image

`sysedit.py` edits the ext4 image through `debugfs -w` and needs no root or mount; that is why it also works on SELinux-enforcing hosts. New directories get mode 0755, new files 0644, owner root and the label `u:object_r:system_file:s0`, as in the stock `/system/app` and `/system/priv-app`. Every written file is read back and compared by hash. `plan_mount.sh` does the same through a loop mount. Plan lines are `rm <path>`, `mkdir <path>`, `put <host-file> <path>` and `tree <host-dir> <path>`, with image paths relative to the partition root and host paths relative to the plan file. Each `put` also sets the modification time of the directory it writes into. Android keeps a parsed copy of every app under `/data/system/package_cache` and reuses it while the app's directory is older than that copy, and `debugfs` leaves the directory time alone when a file in it is replaced. On the tested OD9 a package that replaced the APK of a platform-signed app in its `/system/priv-app` directory without the new directory time kept the old version code after the install, so an older copy of the app under `/data/app` stayed in use; the same package built with the directory time set made the system copy take over. **[OD9]**

`img2sdat.py` writes a v4 transfer list that covers every block of the 393216-block `ANDROID` partition (`new` for data, `zero` for all-zero runs), so the result does not depend on what the partition held before, and `apply_sdat.py` replays it against the source image.

### How the recovery patches work

The recovery binary's function names come from its `.gnu_debugdata` section. At the end of `main()` the Jancar recovery branches on the install status **[JC]**:

- **Failed install.** It reboots only if `/udisk/format_hd` exists on a USB stick. Otherwise it prints `Please pull out the Update device and reboot!!!` and calls `loop_pause()`, which sleeps `reboot_delay_time_seconds` and reboots if that is positive. Nothing sets it above 0, so the recovery waits in `pause()` forever. Patch: `sbin/recovery` file offset `0x7ad8` (vaddr `0xfad8`), `3a d1` (`bne` to the pause branch) → `00 bf` (`nop`). A failed install then prints `Please reboot the device and try again!!!`, waits 5 s and boots Android. Tested with a package missing `scatter.txt`: the unit was back in Android 76 s after `reboot recovery` **[OD9]**.
- **Successful install.** Right after `install_package()` returns, `main()` calls `erase_volume("/data")` and `erase_volume("/cache")` unconditionally, which removes Wi-Fi, Bluetooth pairings, accounts and app data (`/jancar/config` is a separate partition and survives). Patch: file offset `0x73e6` (vaddr `0xf3e6`), `5f f8` (start of an `ldr.w`) → `1c e0` (`b 0xf422`), so the success path continues at the status re-check and AOSP's own `wipe_cache` handling. Every install since kept `/data` **[OD9]**.

`recipes/recovery-nowipe/make.sh` applies both with `unpack_bootimg`, `cpio`, `xxd` and `mkbootimg`, checking the old bytes first. Its ramdisk has the same files, contents, owners and modes as the image tested on the unit. `mkbootimg` drops the 256-byte trailer after the last section, a vendor signature over the old contents that LK does not check, and writes 0 for the unused second-stage address. `tools/ota/patch_bootimg_ramdisk.py` is a rootless alternative:

```bash
patch_bootimg_ramdisk.py recovery.img recovery-nowipe.img sbin/recovery 0x7ad8:3ad1:00bf 0x73e6:5ff8:1ce0
```

## Other routes

- **Live over ADB**, for quick experiments: lift the write protection (`echo 0 > /sys/kernel/debug/mmc0/sw_wp_en`), `mount -o remount,rw /system` (or `/vendor`), change files, and reboot. A live write changes ext4 metadata, so the partition no longer matches any image, and a file that a running process has mapped keeps the partition busy until the next reboot. Your dump undoes it.
- **TWRP and Magisk**: TWRP 3.4.0-0 and 3.3.1 ports exist for JCAC10003 in 1/16, 2/16, 1/32 and 2/32 (RAM/eMMC GB) variants, and an `ATCUPG+TWRP` package installs TWRP over a running system. A Magisk-patched `boot.img` then gives systemless root. Pick the variant for your RAM and eMMC size **[JC, 4pda FAQ #64/#67; untested here]**.
- **USB stick**: the stock `AutoUpdate/` installer ([updating.md](updating.md)) also runs `ui/update_*` scripts and installs APKs from `apk/`, which suits adding apps without touching `/system`.
