---
description: "Remove unused apps from a Navifly OD9 (JCAC10003, AC8227L) system image, replace the Android 8 WebView with Google WebView 138, optionally move Play services into /system, and patch services.jar to cut about 3 s from the boot."
---

# Debloat and boot-time patch

`recipes/debloat-optimize/` changes the V1.1.80R6 system image in three separable parts: it removes bundled apps the unit does not use and replaces the AOSP WebView with Google WebView 138, it can move the unit's updated Play services and Play Store into `/system`, and it patches `services.jar` so that the boot animation stops waiting on a keyguard and a wallpaper that never draw. This page explains each part, the build commands, and what was tried on the way to the boot patch.

Tags as in [the index](../index.md#confidence-tags); measurements on the tested OD9 running V1.1.80R6 with its own kernel.

## Why use it

The stock image leaves 125 MB free in `/system` and ships apps a car unit has little use for, such as a voice assistant, a second gallery, a sound recorder, MediaTek logging and GPS test tools, and bundled Chrome, YouTube and Maps, together with the Android 8 AOSP WebView. After this recipe `/system` has about 430 MB free, apps that embed a web view use Google WebView 138, and the boot animation ends about 3 s sooner. With `--gms`, the Play services and Play Store you already updated stay in place after a factory reset. Keep any app you use by deleting its line from `apps.plan`, and leave out the boot patch with `--no-boot`. All three parts change `/system`, so they need a package.

## Recipe

| Field | Value |
|---|---|
| Recipe directory | `recipes/debloat-optimize/` |
| Changes | `/system/app` and `/system/priv-app` entries in `apps.plan`, `/system/app/GoogleWebView`; with `--gms` `/system/priv-app/PrebuiltGmsCore` and `Phonesky`; without `--no-boot` `/system/framework/services.jar` and `oat/arm/services.{odex,vdex}`, minus `services.art` |
| Partitions written | `ANDROID` (plus your own `BOOTIMG` and `LOGO`, as in every [hybrid package](../start/glossary.md#hybrid-package)) |
| Build inputs | stock V1.1.80R6 `system.img`; Google WebView 138.0.7204.181 for armeabi-v7a (versionCode `720418100`); the `tools/` image |
| Needs the unit during build | yes: `stage.sh` reads the unit, the boot patch compiles its odex on it, and `--gms` copies the apps from it |
| Plan file | `build.plan`, written by `stage.sh` from `apps.plan`, `gms.plan` (`--gms`) and `services.plan` (unless `--no-boot`); host paths are relative to the recipe directory |
| Depends on / conflicts with | the boot patch needs the unit already running V1.1.80R6, whose boot image the odex is compiled against / — |
| Unit-side steps | — |
| Revert | write the dumped `ANDROID.img`, or install the stock `update.img` (which also restores the stock recovery) |
| Tested on | V1.1.80R6, tested OD9 **[OD9]** |

## Build

Stage the files on a host set up as in [build environment](../start/build-environment.md), with the inputs unpacked as in [repacking.md](../guides/repacking.md):

```bash
recipes/debloat-optimize/stage.sh in/system.img GoogleWebView-138.0.7204.181-armeabi-v7a.apk <unit-ip>
# or, to also move the unit's updated Play services and Play Store into /system:
recipes/debloat-optimize/stage.sh --gms in/system.img GoogleWebView-138.0.7204.181-armeabi-v7a.apk <unit-ip>
```

`stage.sh` collects the parts into `recipes/debloat-optimize/stage/` and writes the matching `build.plan`:

- **Apps** (`apps.plan`): removes AISpeech, OP01Gallery, OP01SoundRecorder, ivi-alcohol, ivi-dabpro, YGPS, MTKLogger, WAPPushManager, MtkSimProcessor, the bundled Chrome, YouTube and Maps, and the AOSP WebView, and adds Google WebView. Delete a line from the plan to keep that app. The script checks the WebView APK's hash (`a7de80d7…`), or at least its Google WebView signing certificate. WebView 138 is the last line that supports Android 8.x.
- **Play services and Play Store** (`gms.plan`, only with `--gms`): copies `/data/app/com.google.android.gms-*` and `com.android.vending-*` (APKs and `lib/arm`, without `oat/`) from the unit. They are signed with the same Google certificate as the system copies, so they replace them as system updates.
- **Boot-time patch** (`services.plan`): see [below](#boot-time-patch). `--no-boot` leaves it out.

The package is built and installed as in [repacking.md](../guides/repacking.md). After the install, these checks gave the values in the comments on the tested OD9 **[OD9]**:

```bash
adb shell cat /system/etc/od9-repack.txt           # debloat-optimize
adb shell dumpsys webviewupdate | grep -i current   # com.google.android.webview 138.0.7204.181
adb shell df /system                                # about 430 MB free, was 125 MB
adb logcat -b events -d | grep wm_boot_animation_done   # about 18.7 s after the next cold boot, was 22–23 s
```

Play services may crash once during the first boot and then stay up **[OD9]**. Updated copies in `/data/app` with the same versionCode stay active; the `/system` copies are the fallback after a factory reset.

## Boot-time patch

`services.sh` changes `services.jar` so that the boot waits 1 s instead of 5 s for the keyguard and does not wait for the wallpaper, the two waits described in [Where the time goes](../software/boot-time.md#where-the-time-goes). It downloads smali/baksmali 2.5.2 (checked by hash), deodexes `services.odex` from `in/system.img`, applies `services.diff`, reassembles it (the `classes.dex` hash is `8715aa12…`), and compiles the odex/vdex on the unit with the stock build's `dex2oat` flags. The odex has to be compiled against the unit's own boot image, so this part needs the unit already running V1.1.80R6, and the script checks that.

### What was tried

| Change | Result **[OD9]** |
|---|---|
| `cmd package compile -m speed -f` for 19 boot-path packages (SystemUI, launcher, Jancar services/settings/BT, CAN, phone, BT, CarPlay, providers) | ActivityManager-ready → screen-enable fell from 6.3 s to 5.1 s, but the keyguard wait absorbs the gain. The compiled code takes 459 MB in `/data/dalvik-cache`; `cmd package compile --reset <pkg>` undoes it. |
| Static vendor overlay signed with the platform key, pointing `config_keyguardComponent` at a component that does not exist | `deviceHasKeyguard` became false, but both waits remained: the delegate learns there is no keyguard only when it tries to bind, after the boot-time `screenTurningOn()`. Removed. |
| `PhoneWindowManager.getKeyguardDrawnTimeout()` returns 1000 ms before boot completes too (was 5000 ms) | Both waits end after 1 s; the animation ended at 20.0–21.3 s over three boots, down from 22.0–23.2 s. |
| …plus `DisplayContent.checkWaitingForWindows` treats the wallpaper as disabled | The animation ended at 18.6–18.9 s over two boots, about 1.1 s after screen-enable; that second is the remaining keyguard wait. With the bootloaders, about 21 s from power-on to the launcher. |

The last two rows together are `recipes/debloat-optimize/services.diff`.

### Patching services.jar

`/system/framework/services.jar` is a 304-byte stub; the code lives in `oat/arm/services.{odex,vdex}`, compiled with the `speed` filter. The dex inside the vdex is not a usable source: 1,405 instructions in 359 classes are still quickened (`invoke-virtual-quick`, `return-void-no-barrier` …), a dex carved from it fails verification, and the unit's `dex2oat` accepts it only without `--abort-on-hard-verifier-error`.

`recipes/debloat-optimize/services.sh` takes this route instead:

1. Read `/framework/arm/` (the boot oat/vdex files), `services.odex`/`.vdex` and the stub jar from the system image, and deodex with `baksmali x -a 27 -d fw/arm -b fw/arm/boot.oat services.odex`, which resolves every quickened instruction. [smali/baksmali](https://github.com/JesusFreke/smali) 2.5.2 is the last release with prebuilt jars.
2. Apply the smali diff and reassemble with `smali a -j 1 -a 27`; one thread makes the output byte-reproducible. A clean round trip differs from the deodexed source in one place: smali drops a duplicate, unreachable `NumberFormatException` handler in `AppWidgetServiceImpl`.
3. Build `services.jar` from the stub's `META-INF/` plus the new `classes.dex`.
4. Compile it on the unit with the stock build's flags, taken from the stock odex's `dex2oat-cmdline` (`--compiler-filter=speed`, `--compile-pic`, `--abort-on-hard-verifier-error`, `--boot-image=/system/framework/boot.art`), and stop if `logcat -s dex2oat` reports anything besides timing lines. The unit's boot image must match the one in the system image being built.
5. The plan ships the jar, odex and vdex and removes the stale `services.art` app image. The new odex has no app image, because there is no profile to build one from.

### Notes on the framework

- The platform certificate is the public AOSP platform test key ([Signing keys](../software/keys-and-passwords.md#signing-keys)), so APKs and overlays signed with it get the platform signature.
- This build does not activate overlays installed to `/data` for target `android`. Static overlays in `/vendor/overlay` work once `AndroidManifest.xml` is deflate-compressed; `idmap --scan` skips an APK whose manifest is stored.
- This build has no `config_checkWallpaperAtBoot`. The wallpaper wait depends only on `config_enableWallpaperService`, and setting that to false would also stop the wallpaper service.
- Writing `/vendor` live works with the [eMMC write protection](../software/partitions-and-boot.md#emmc-write-protection) lifted and `mount -o remount,rw /vendor`. Deleting an APK that a running process has mapped leaves `/vendor` busy until the next reboot.
