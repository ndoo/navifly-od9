---
description: "Where the 24–25 s cold boot of a Navifly OD9 (JCAC10003, AC8227L, Android 8.1) goes, measured phase by phase, and why the boot animation waits on the keyguard and the wallpaper."
---

# Boot time

A cold boot of V1.1.80R6 takes about 24–25 s from power-on to the launcher. The time goes into a CPU-bound Android start and two timeouts in the window manager: the boot animation waits 5 s twice for a keyguard that never draws, and then for a wallpaper no window shows. This page shows how to measure the boot and where each second goes. A `services.jar` patch that shortens the first wait and skips the second brings the boot to about 21 s; it is part of the [debloat-optimize recipe](../modifications/debloat-optimize.md#boot-time-patch).

Tags as in [the index](../index.md#confidence-tags); measurements on the tested OD9 running V1.1.80R6 with the app changes from `recipes/debloat-optimize/` and its own kernel built 2026-01-06.

## Measuring

`/proc/bootprof` is MediaTek's boot profile, with timestamps in ms from kernel start. Together with the `events` log (`logcat -b events`) and an init bootchart (`touch /data/bootchart/enabled`) it shows each phase:

```sh
adb shell su 0 cat /proc/bootprof
adb logcat -b events -d | grep -E 'boot_progress|wm_boot_animation_done|sf_stop_bootanim'
```

## Timeline of a cold boot

**[OD9]**, before the patch:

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
| → boot animation ends | 22100–23100 | 4000–4400 |

That is 2.2 s in the bootloaders plus 22–23 s in Android. The first boot after a package that changes `/system/app` takes about 3 s longer while the package manager rescans.

## Where the time goes

- **The boot is CPU-bound.** Over the 19.4 s the bootchart covers, processes used 66.8 s of CPU time on 4 cores, about 86 % of what the cores could deliver. No process dominates: system_server 10.7 s, init 3.7 s, SystemUI 3.5 s, zygote 3.5 s, the CAN app (`com.can.activity`) 2.8 s, `com.jancar.services` 2.5 s, SurfaceFlinger 2.4 s, the Jancar launcher (package `com.android.launcher3`) 2.2 s, `camerahalserver` 2.0 s and `mtkbootanimation` 1.8 s. **[OD9]**
- **The CPU is not throttled.** All four cores run the `interactive` governor at their 1.3 GHz maximum almost the whole time, at 45.7 °C. The idle load average of 9–11 comes from kernel threads in D state (`hps_main`, `hang_detect`, `led_kthread` …), not from CPU use. **[OD9]**
- **The boot animation waits on the keyguard.** PhoneWindowManager calls `onScreenTurningOn()` twice during boot, at screen-on and at screen-enable, before SystemUI's `KeyguardService` has connected (`no keyguard service!`). Each call waits for the keyguard-drawn timeout, which is 5000 ms until boot completes and 1000 ms after. SystemUI starts at ActivityManager-ready and logs nothing for about 5 s, so both waits run to the full 5 s. **[OD9]**
- **Then it waits for the wallpaper.** After the keyguard wait, `DisplayContent.checkWaitingForWindows` keeps the animation up until SystemUI draws ImageWallpaper (`haveWall=false`), about 2.8 s more, although no window on the unit sets `SHOW_WALLPAPER`. **[OD9]**
- **Boot-path apps ship as `quicken` odex** (interpreter plus JIT): SystemUI, the Jancar launcher, `com.jancar.services`, the CAN app, settings and phone. **[OD9]**
- **Touch probing** runs seven touch drivers one after another in a kworker for 4.7 s until `jadard_tp2` matches ([Kernels and touch drivers](overview.md#kernels-and-touch-drivers)). It mostly waits on I²C and stays off the critical path, but it delays when touch becomes ready. **[OD9]**
- **Reverse-camera services** (`camerahalserver`, `camhal3lite`, `backcar_daemon`, `com.autochips.backcarapp`) start at every boot, with or without a camera.

The changes tried against these waits, and their results, are in [What was tried](../modifications/debloat-optimize.md#what-was-tried).

## Tracing SystemUI

SystemUI cannot be traced during boot on this build:

- `persist.debug.atrace.boottrace=1` makes init log "service boottrace does not have a SELinux domain defined", and it refuses the service.
- `log.tag=I` hides debug logs, and the per-tag override `persist.log.tag.SystemUIBootTiming` is longer than the 31-character property-name limit of Android 8.1's liblog.
- Wi-Fi, and with it ADB, comes up at about 24 s, after SystemUI has started.

The logs show enough without a trace. The first `onScreenTurningOn()` happens about 0.2 s before the SystemUI process starts, so a faster SystemUI could not shorten the first wait. SystemUI then logs nothing for about 5 s while about a dozen Jancar and system apps start alongside it.
