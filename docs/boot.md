# Boot time

A cold boot of V1.1.80R6 takes about 24–25 s from power-on to the launcher. The time goes into a CPU-bound Android start and two timeouts in the window manager: the boot animation waits 5 s twice for a keyguard that never draws, and then for a wallpaper no window shows. Patching `services.jar` to shorten the first and skip the second brings the boot to about 21 s. The patch is part of `recipes/debloat-optimize/`, built and installed as in [repacking.md](repacking.md) steps 5–7; `--no-boot` leaves it out.

Tags: **[OD9]** measured on the tested OD9 (V1.1.80R6 with the app changes from `recipes/debloat-optimize/`, kernel built 2026-01-06), **[?]** unverified.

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
- **Touch probing** runs seven touch drivers one after another in a kworker for 4.7 s until `jadard_tp2` matches. It mostly waits on I²C and stays off the critical path, but it delays when touch becomes ready. **[OD9]**
- **Reverse-camera services** (`camerahalserver`, `camhal3lite`, `backcar_daemon`, `com.autochips.backcarapp`) start at every boot, with or without a camera.

## What was tried

| Change | Result **[OD9]** |
|---|---|
| `cmd package compile -m speed -f` for 19 boot-path packages (SystemUI, launcher, Jancar services/settings/BT, CAN, phone, BT, CarPlay, providers) | ActivityManager-ready → screen-enable fell from 6.3 s to 5.1 s, but the keyguard wait absorbs the gain. The compiled code takes 459 MB in `/data/dalvik-cache`; `cmd package compile --reset <pkg>` undoes it. |
| Static vendor overlay signed with the platform key, pointing `config_keyguardComponent` at a component that does not exist | `deviceHasKeyguard` became false, but both waits remained: the delegate learns there is no keyguard only when it tries to bind, after the boot-time `screenTurningOn()`. Removed. |
| `PhoneWindowManager.getKeyguardDrawnTimeout()` returns 1000 ms before boot completes too (was 5000 ms) | Both waits end after 1 s; the animation ended at 20.0–21.3 s over three boots, down from 22.0–23.2 s. |
| …plus `DisplayContent.checkWaitingForWindows` treats the wallpaper as disabled | The animation ended at 18.6–18.9 s over two boots, about 1.1 s after screen-enable; that second is the remaining keyguard wait. With the bootloaders, about 21 s from power-on to the launcher. |

The last two rows together are `recipes/debloat-optimize/services.diff`.

## Patching services.jar

`/system/framework/services.jar` is a 304-byte stub; the code lives in `oat/arm/services.{odex,vdex}`, compiled with the `speed` filter. The dex inside the vdex is not a usable source: 1,405 instructions in 359 classes are still quickened (`invoke-virtual-quick`, `return-void-no-barrier` …), a dex carved from it fails verification, and the unit's `dex2oat` accepts it only without `--abort-on-hard-verifier-error`.

`recipes/debloat-optimize/services.sh` takes this route instead:

1. Read `/framework/arm/` (the boot oat/vdex files), `services.odex`/`.vdex` and the stub jar from the system image, and deodex with `baksmali x -a 27 -d fw/arm -b fw/arm/boot.oat services.odex`, which resolves every quickened instruction. smali/baksmali 2.5.2 is the last release with prebuilt jars.
2. Apply the smali diff and reassemble with `smali a -j 1 -a 27`; one thread makes the output byte-reproducible. A clean round trip differs from the deodexed source in one place: smali drops a duplicate, unreachable `NumberFormatException` handler in `AppWidgetServiceImpl`.
3. Build `services.jar` from the stub's `META-INF/` plus the new `classes.dex`.
4. Compile it on the unit with the stock build's flags, taken from the stock odex's `dex2oat-cmdline` (`--compiler-filter=speed`, `--compile-pic`, `--abort-on-hard-verifier-error`, `--boot-image=/system/framework/boot.art`), and stop if `logcat -s dex2oat` reports anything besides timing lines. The unit's boot image must match the one in the system image being built.
5. The plan ships the jar, odex and vdex and removes the stale `services.art` app image. The new odex has no app image, because there is no profile to build one from.

## Tracing SystemUI

SystemUI cannot be traced during boot on this build:

- `persist.debug.atrace.boottrace=1` makes init log "service boottrace does not have a SELinux domain defined", and it refuses the service.
- `log.tag=I` hides debug logs, and the per-tag override `persist.log.tag.SystemUIBootTiming` is longer than the 31-character property-name limit of Android 8.1's liblog.
- Wi-Fi, and with it ADB, comes up at about 24 s, after SystemUI has started.

The logs show enough without a trace. The first `onScreenTurningOn()` happens about 0.2 s before the SystemUI process starts, so a faster SystemUI could not shorten the first wait. SystemUI then logs nothing for about 5 s while about a dozen Jancar and system apps start alongside it.

## Notes for later work

- The platform certificate is the public AOSP platform test key ([keys-and-passwords.md](keys-and-passwords.md)), so APKs and overlays signed with it get the platform signature.
- This build does not activate overlays installed to `/data` for target `android`. Static overlays in `/vendor/overlay` work once `AndroidManifest.xml` is deflate-compressed; `idmap --scan` skips an APK whose manifest is stored.
- This build has no `config_checkWallpaperAtBoot`. The wallpaper wait depends only on `config_enableWallpaperService`, and setting that to false would also stop the wallpaper service.
- Writing `/vendor` live works with `sw_wp_en=0` and `mount -o remount,rw /vendor`. Deleting an APK that a running process has mapped leaves `/vendor` busy until the next reboot.
