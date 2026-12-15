---
description: "Where the 24–25 s cold boot of a Navifly OD9 (JCAC10003, AC8227L, Android 8.1) goes, measured phase by phase, why the boot animation waits on the keyguard and the wallpaper, and what each change against those waits measured."
---

# Boot time

This page is for developers who want to know where the boot time of a JCAC10003 unit goes and how to measure it. A cold boot of V1.1.80R6 takes about 24–25 s from power-on to the end of the boot animation, when the launcher shows. The time goes into a CPU-bound Android start and two timeouts in the window manager: the boot animation waits 5 s twice for a keyguard that never draws, and then for a wallpaper no window shows. A `services.jar` patch that shortens the keyguard waits and skips the wallpaper wait brings the boot to about 21 s, and [Debloat and boot-time patch](../modifications/debloat-optimize.md) installs it.

Every measurement on this page was taken on the tested OD9 running the V1.1.80R6 system with the app changes of `recipes/debloat-optimize/` applied and its own kernel, the build dated 2026-01-06. Stock V1.1.80R6 without those app changes was not timed. **[?]** Figures in milliseconds or seconds "into Android" count from kernel start, as `/proc/bootprof` does, and figures "from power-on" add the 2.2 s the preloader and LK take.

## Measuring

`/proc/bootprof` is MediaTek's boot profile, with timestamps in ms from kernel start. Together with the `events` log (`logcat -b events`) and an init bootchart (`touch /data/bootchart/enabled`) it shows each phase:

```sh
adb shell su 0 cat /proc/bootprof
adb logcat -b events -d | grep -E 'boot_progress|wm_boot_animation_done|sf_stop_bootanim'
```

## Timeline of a cold boot

The table shows a cold boot with the stock `services.jar`, that is, before the boot-time patch. The last row is the `wm_boot_animation_done` event. **[OD9]**

| Phase | Ends at (ms) | Takes |
|---|---|---|
| preloader | — | 952 |
| LK (bootloader, splash) | — | 1207 |
| kernel init (`Kernel_init_done`) | 1100 | 1100 |
| init, mounts, native services → zygote start | 4500–4700 | 3500 |
| zygote preload (4715 classes, 105 resources) | 7700–7900 | 3200 |
| system_server → PackageManager ready | 10400–10600 | 2700 |
| → ActivityManager ready | 12600–12800 | 2200 |
| → screen enabled (launcher drawn) | 17700–19100 | 5100–6300 |
| → boot animation ends (`wm_boot_animation_done`) | 22100–23100 | 4000–4400 |

That is 2.2 s in the bootloaders plus 22–23 s in Android, which gives the 24–25 s from power-on. The first boot after a package that changes `/system/app` takes about 3 s longer while the package manager rescans. **[OD9]**

## Where the time goes

- **The boot is CPU-bound.** Over the 19.4 s the bootchart covers, processes used 66.8 s of CPU time on 4 cores, about 86 % of what the cores could deliver. No process dominates: system_server 10.7 s, init 3.7 s, SystemUI 3.5 s, zygote 3.5 s, the CAN app (`com.can.activity`) 2.8 s, `com.jancar.services` 2.5 s, SurfaceFlinger 2.4 s, the Jancar launcher (package `com.android.launcher3`) 2.2 s, `camerahalserver` 2.0 s and `mtkbootanimation` 1.8 s. **[OD9]**
- **The CPU is not throttled.** All four cores run the `interactive` governor at their 1.3 GHz maximum almost the whole time, at 45.7 °C. The idle load average of 9–11 comes from kernel threads in D state (`hps_main`, `hang_detect`, `led_kthread` …), not from CPU use. **[OD9]**
- **The boot animation waits on the keyguard.** PhoneWindowManager calls `onScreenTurningOn()` twice during boot, at screen-on and at screen-enable, before SystemUI's `KeyguardService` has connected (`no keyguard service!`). Each call waits for the keyguard-drawn timeout, which is 5000 ms until boot completes and 1000 ms after. SystemUI starts at ActivityManager-ready and logs nothing for about 5 s, so both waits run to the full 5 s. **[OD9]**
- **Then it waits for the wallpaper.** After the keyguard wait, `DisplayContent.checkWaitingForWindows` keeps the animation up until SystemUI draws ImageWallpaper (`haveWall=false`), about 2.8 s more, although no window on the unit sets `SHOW_WALLPAPER`. **[OD9]**
- **Boot-path apps ship as `quicken` odex** (interpreter plus JIT): SystemUI, the Jancar launcher, `com.jancar.services`, the CAN app, settings and phone. **[OD9]**
- **Touch probing** runs the kernel's touch drivers one after another in a kworker for 4.7 s until `jadard_tp2` matches ([Kernels and touch drivers](overview.md#kernels-and-touch-drivers)). It mostly waits on I²C and stays off the critical path, and it delays the moment touch becomes ready. **[OD9]**
- **Reverse-camera services** (`camerahalserver`, `camhal3lite`, `backcar_daemon`, `com.autochips.backcarapp`) start at every boot, with or without a camera. **[OD9]**

## Changes measured against the waits

Each row is one change applied to the build described at the top of the page, with the marker it moved. **[OD9]**

| Change | Marker and result |
|---|---|
| `cmd package compile -m speed -f` for 19 boot-path packages (SystemUI, launcher, Jancar services, settings and Bluetooth, CAN, phone, Bluetooth, CarPlay, providers) | The span from ActivityManager-ready to screen-enabled fell from 6.3 s to 5.1 s, and `wm_boot_animation_done` stayed where it was because the keyguard wait absorbs the gain. The compiled code takes 459 MiB in `/data/dalvik-cache`, and `cmd package compile --reset <pkg>` undoes it. |
| A static vendor overlay signed with the platform key that points `config_keyguardComponent` at a component that does not exist | `deviceHasKeyguard` became false and both keyguard waits remained: the delegate learns that there is no keyguard only when it tries to bind, after the boot-time `screenTurningOn()`. The overlay is not part of any recipe. |
| `PhoneWindowManager.getKeyguardDrawnTimeout()` returns 1000 ms before boot completes as well as after (stock: 5000 ms before) | Both waits end after 1 s. `wm_boot_animation_done` came at 20.0–21.3 s into Android over three boots, against 22.0–23.2 s with the stock jar. |
| The same change plus `DisplayContent.checkWaitingForWindows` treating the wallpaper as disabled | `wm_boot_animation_done` came at 18.6–18.9 s into Android over two boots, about 1.1 s after screen-enabled; that second is the remaining keyguard wait. With the bootloaders this is about 21 s from power-on. |

The last row is `recipes/debloat-optimize/services.diff`, the patch that [Debloat and boot-time patch](../modifications/debloat-optimize.md) ships. Against the 22.0–23.2 s of the stock jar, the patched boot reaches `wm_boot_animation_done` between 3.1 and 4.6 s sooner.

Three properties of this build's framework shaped those attempts: **[OD9]**

- Overlays installed to `/data` for target `android` are not activated. Static overlays in `/vendor/overlay` work once `AndroidManifest.xml` is deflate-compressed, because `idmap --scan` skips an APK whose manifest is stored.
- The build has no `config_checkWallpaperAtBoot`. The wallpaper wait depends only on `config_enableWallpaperService`, and setting that to false would also stop the wallpaper service.
- The platform certificate is the public AOSP platform test key ([Signing keys](keys-and-passwords.md#signing-keys)), so APKs and overlays signed with it get the platform signature.

## Tracing SystemUI

SystemUI cannot be traced during boot on this build:

- `persist.debug.atrace.boottrace=1` makes init log "service boottrace does not have a SELinux domain defined", and it refuses the service. **[OD9]**
- `log.tag=I` hides debug logs, and the per-tag override `persist.log.tag.SystemUIBootTiming` is longer than the 31-character property-name limit of Android 8.1's liblog. **[OD9]**
- Wi-Fi, and with it ADB, comes up at about 24 s, after SystemUI has started. **[OD9]**

The logs show enough without a trace. **[OD9]** The first `onScreenTurningOn()` happens about 0.2 s before the SystemUI process starts, so a faster SystemUI could not shorten the first wait. SystemUI then logs nothing for about 5 s while about a dozen Jancar and system apps start alongside it.
