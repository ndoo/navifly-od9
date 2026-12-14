# Debloat and boot-time patch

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

## Notes for later work

- The platform certificate is the public AOSP platform test key ([keys-and-passwords.md](../software/keys-and-passwords.md)), so APKs and overlays signed with it get the platform signature.
- This build does not activate overlays installed to `/data` for target `android`. Static overlays in `/vendor/overlay` work once `AndroidManifest.xml` is deflate-compressed; `idmap --scan` skips an APK whose manifest is stored.
- This build has no `config_checkWallpaperAtBoot`. The wallpaper wait depends only on `config_enableWallpaperService`, and setting that to false would also stop the wallpaper service.
- Writing `/vendor` live works with `sw_wp_en=0` and `mount -o remount,rw /vendor`. Deleting an APK that a running process has mapped leaves `/vendor` busy until the next reboot.
