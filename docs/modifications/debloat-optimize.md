---
description: "Remove unused apps from a Navifly OD9 (JCAC10003, AC8227L) system image, replace the Android 8 WebView with Google WebView 138, optionally move Play services into /system, and patch services.jar so the boot animation ends about 4 s sooner."
---

# Debloat and boot-time patch

This page is for drivers who want more free space, a current web view and a shorter boot on a unit running V1.1.80R6. The recipe in `recipes/debloat-optimize/` changes the system image in three parts that can be chosen separately, and all three change `/system`, so they need a package.

## What it changes

- **Apps.** It removes bundled apps a car unit has little use for: a voice assistant, a second gallery, a sound recorder, MediaTek logging and GPS test tools, and the bundled Chrome, YouTube and Maps. Keep any app you use by deleting its line from `apps.plan`.
- **Web view.** It replaces the Android 8 AOSP WebView with Google WebView 138, the last line that supports Android 8.x, so apps that embed a web view use it.
- **Play services (optional, `--gms`).** It moves the Play services and Play Store you already updated into `/system`, so they stay in place after a factory reset. Without `--gms` the Play services of the stock image stay: their `base.apk` declares `androidx.startup.InitializationProvider` and none of its 11 dex files holds that class, so the `com.google.android.gms` process crashes and is restarted over and over. An image with no modification at all did the same on the tested OD9, 23 crashes in the first 4 minutes, so the fault is in the stock APK. **[OD9]**
- **Boot (unless `--no-boot`).** It patches `services.jar` so that the boot animation stops waiting on a keyguard and a wallpaper that never draw.

On the tested OD9 the free space in `/system` rose from 125 MiB to about 430 MiB, and the boot animation ended at 18.6–18.9 s after kernel start instead of 22.0–23.2 s. **[OD9]**

The package writes `ANDROID`, plus your own `BOOTIMG` and `LOGO` as every [hybrid package](../start/glossary.md#hybrid-package) does. In `/system` it changes the `app` and `priv-app` entries listed in `apps.plan` and `/system/app/GoogleWebView`; with `--gms` also `/system/priv-app/PrebuiltGmsCore` and `Phonesky`; and with the boot patch `/system/framework/services.jar` and `oat/arm/services.{odex,vdex}`, while `services.art` is removed.

## Which units it applies to

The recipe starts from the stock V1.1.80R6 `system.img` and was tested on the tested OD9 with that build and its own kernel. **[OD9]** The boot patch is compiled against the V1.1.80R6 boot image in `system.img`, so the package belongs on a unit that runs that build; `--no-boot` leaves the patch out. **[src]**

## What it needs

- The stock V1.1.80R6 `system.img`, unpacked as in [Building your own package](../guides/repacking.md).
- Google WebView 138.0.7204.181 for armeabi-v7a (versionCode `720418100`), downloaded by you.
- The `tools/` image from [Build environment](../start/build-environment.md).
- Root in the `od9-tools` container started with `--privileged`, which the boot patch needs to run the stock `dex2oat` under `qemu-arm`.
- With `--gms` only: the unit on Wi-Fi ADB with root during the build, because the two Google apps are copied from its `/data/app`.
- The [recovery that keeps your data](recovery-nowipe.md), if the install is to keep `/data`.

## Build

Stage the files, with or without the Play services part:

```sh
recipes/debloat-optimize/stage.sh in/system.img GoogleWebView-138.0.7204.181-armeabi-v7a.apk
# or, to also move the unit's updated Play services and Play Store into /system:
recipes/debloat-optimize/stage.sh --gms <unit-ip> in/system.img GoogleWebView-138.0.7204.181-armeabi-v7a.apk
```

`stage.sh` collects the parts into `recipes/debloat-optimize/stage/` and writes `build.plan`, whose host paths are relative to the recipe directory, from three plans: **[src]**

- `apps.plan` removes AISpeech, OP01Gallery, OP01SoundRecorder, ivi-alcohol, ivi-dabpro, YGPS, MTKLogger, WAPPushManager, MtkSimProcessor, the bundled Chrome, YouTube and Maps, and the AOSP WebView, and adds Google WebView. The script checks the WebView APK's hash (`a7de80d7…`) and, for another build of it, its Google WebView signing certificate.
- `gms.plan`, only with `--gms`, copies `/data/app/com.google.android.gms-*` and `com.android.vending-*` (APKs and `lib/arm`, without `oat/`) from the unit. They carry the same Google certificate as the system copies, so they replace them as system updates.
- `services.plan`, unless `--no-boot`, ships the patched `services.jar` with its odex and vdex, which `services.sh` builds.

[Choose modifications](../guides/repacking.md#choose-modifications) in the package guide combines `build.plan` with the plans of other recipes and builds the package.

## Install

Install the package as [Building your own package](../guides/repacking.md) describes. The recipe has no further step on the unit. The first boot after a package that changes `/system/app` takes about 3 s longer while the package manager rescans. **[OD9]**

## Check the result

These checks gave the values in the comments on the tested OD9: **[OD9]**

```sh
adb shell cat /system/etc/od9-repack.txt           # debloat-optimize
adb shell dumpsys webviewupdate | grep -i current   # com.google.android.webview 138.0.7204.181
adb shell df /system                                # about 430 MiB free, against 125 MiB stock
adb logcat -b events -d | grep wm_boot_animation_done   # about 18.7 s after the next cold boot, against 22–23 s
```

Play services crashed once during the first boot and then stayed up. **[OD9]** Updated copies in `/data/app` with the same versionCode stay active, and the `/system` copies are the fallback after a factory reset.

## Undo

Write the `ANDROID.img` of your dump back, or install the stock `update.img`, which also puts the stock recovery back.

## Measurements

All figures are from the tested OD9 running V1.1.80R6 with its own kernel and the app changes of this recipe, and each time is the `wm_boot_animation_done` event, counted from kernel start. **[OD9]**

| Build | Boot animation ends |
|---|---|
| Stock `services.jar` | 22.0–23.2 s |
| Keyguard-drawn timeout 1000 ms before boot completes (stock 5000 ms) | 20.0–21.3 s over three boots |
| The same, plus the wallpaper treated as disabled | 18.6–18.9 s over two boots |

With both changes the animation ends about 1.1 s after screen-enable, and that second is the remaining keyguard wait. Counting the bootloaders, the unit takes about 21 s from power-on to the launcher. Both changes together are `recipes/debloat-optimize/services.diff`. [Boot time](../software/boot-time.md) has the full timeline and the other changes that were measured against these waits.

A package with `--gms` replaced the stock Play services on the bench with the updated copy from a unit: the `androidx.startup` crash loop stopped and the process stayed up. One crash per boot remained, an `UnsatisfiedLinkError` for `libgeller_jni_lite_lib.so`, which is in the stock APK's `lib/armeabi-v7a` and not in the copied `lib/arm`. Three boots of that package ended the boot animation at 19.7, 19.8 and 19.8 s, with the odex files and Play services in `/system`. **[OD9]**

A package built with the odex files compiled under `qemu-arm` booted a unit on V1.1.80R6. `system_server` mapped the compiled `services.odex`, and `dumpsys package dexopt` reported the odex of MtkSettings, ivi-settings and ivi-services as `kOatUpToDate`. **[OD9]**

## Not tested

- A unit running another build: the boot patch is compiled against the V1.1.80R6 boot image, so the package suits only a unit that runs it. **[?]**

## How it works

The boot waits 5 s for the keyguard and then for the wallpaper, as [Where the time goes](../software/boot-time.md#where-the-time-goes) describes. `services.sh` changes `PhoneWindowManager.getKeyguardDrawnTimeout()` to return 1000 ms before boot completes too, and `DisplayContent.checkWaitingForWindows` to treat the wallpaper as disabled. **[src]**

`/system/framework/services.jar` is a 304-byte stub, and the code lives in `oat/arm/services.{odex,vdex}`, compiled with the `speed` filter. The dex inside the vdex is not a usable source: 1,405 instructions in 359 classes are still quickened (`invoke-virtual-quick`, `return-void-no-barrier` and others), a dex carved from it fails verification, and the unit's `dex2oat` accepts it only without `--abort-on-hard-verifier-error`. **[OD9]** `recipes/debloat-optimize/services.sh` therefore takes these steps: **[src]**

1. It downloads [smali/baksmali](https://github.com/JesusFreke/smali) 2.5.2, the last release with prebuilt jars, and checks both by hash.
2. It reads `/framework/arm/` (the boot oat and vdex files), `services.odex`, `services.vdex` and the stub jar from the system image, and deodexes with `baksmali x -a 27 -d fw/arm -b fw/arm/boot.oat services.odex`, which resolves every quickened instruction.
3. It applies `services.diff` and reassembles with `smali a -j 1 -a 27`; one thread makes the output byte-reproducible, and the `classes.dex` hash is `8715aa12…`. A round trip without the diff differs from the deodexed source in one place: smali drops a duplicate, unreachable `NumberFormatException` handler in `AppWidgetServiceImpl`.
4. It builds `services.jar` from the stub's `META-INF/` plus the new `classes.dex`.
5. It compiles the jar with the stock build's flags, taken from the stock odex's `dex2oat-cmdline` (`--compiler-filter=speed`, `--compile-pic`, `--abort-on-hard-verifier-error`, `--boot-image=/system/framework/boot.art`), using the `dex2oat` of `system.img` under `qemu-arm` (`tools/ota/dex2oat_host.sh`), and stops if it logs anything besides timing lines.

The plan ships the jar, odex and vdex and removes the stale `services.art` app image. The new odex has no app image, because there is no profile to build one from. [Replacing a system app](../software/packages.md#replacing-a-system-app) covers the same deodex, sign and compile steps for APKs.

Three properties of the framework on this build shaped the patch: **[OD9]**

- The platform certificate is the public AOSP platform test key ([Signing keys](../software/keys-and-passwords.md#signing-keys)), so APKs and overlays signed with it get the platform signature.
- Overlays installed to `/data` for target `android` are not activated. Static overlays in `/vendor/overlay` work once `AndroidManifest.xml` is deflate-compressed, because `idmap --scan` skips an APK whose manifest is stored.
- There is no `config_checkWallpaperAtBoot`. The wallpaper wait depends only on `config_enableWallpaperService`, and setting that to false would also stop the wallpaper service.
