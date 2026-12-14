---
description: "The real OS of the Navifly OD9 and other JCAC10003 (AutoChips AC8227L) head units, Android 8.1 behind an \"Android 15\" label, with its kernels, touch drivers and Jancar app stack."
---

# Software overview

The OD9 runs Android 8.1 (API 27) on kernel 3.18.79, and the Android 13/15, 2 GB RAM and 32 GB storage figures it advertises come from config strings in `ivi-customer.ini`. This page covers the OS identity and the spoof, the kernel builds and their touch drivers, and the Jancar app and service stack. The partition table and boot chain are in [Partitions and boot chain](partitions-and-boot.md), the config files in [Config files](config-files.md), the update packages in [Update mechanism](update-mechanism.md), and factory codes, passwords and keys in [Keys and passwords](keys-and-passwords.md).

Tags as in [the index](../index.md#confidence-tags); unless noted, facts come from the unpacked `JCAC10003-OC2-V1.1.80R6-251118_0756` package (files under `reference/firmware/V1.1.80R6/`), and **[OD9]** readings from the tested OD9 over ADB.

## OS identity and the spoofing

| Property | Value | Meaning |
|---|---|---|
| `ro.build.version.sdk` | **27** | **real OS = Android 8.1 (Oreo)** |
| `ro.build.version.release` | `12` | cosmetic; not the real version |
| `ro.build.id` | `SP1A.210812.016.A1` | cosmetic (an Android 12 id) |
| `ro.build.version.security_patch` | `2021-10-05` | |
| `ro.build.fingerprint` | `alps/full_evb3561sv_w_65_m0/evb3561sv_w_65_m0:6.0/MRA58K/1763423853:user/release-keys` | contains a bogus "6.0" |
| kernel | **`Linux version 3.18.79+ (jac0416@jacxp) gcc 6.3.1 Linaro 2017.05`** | read from `boot.img` |
| `ro.build.type` / tags | `user` / `release-keys` | V1.1.80R6 is a `user` build (older dumps were `userdebug`) |
| `ro.mediatek.version.branch` | `alps-mp-o1.mp5` | MTK Oreo branch |
| `ro.product.device` | `8227L_demo` | the updater's device gate (`pre-device`) |
| `ro.product.version` | `JCAC10003-OC2-20412011210` | fixed across all builds |

**The on-screen Android version, RAM and storage are set in config, not in the OS.** `reference/firmware/V1.1.80R6/config/ivi-customer.ini` holds:

- `CustomAndroidVersion=15`, the version the Settings "About" screen shows.
- `CustomRAM=`, `CustomROM=`, `ORIGIN_RAM_SIZE=` and `ORIGIN_ROM_SIZE=`, the RAM and storage shown (blank here, which selects the built-in default spoof). The `/proc/meminfo` RAM inflation seen on older builds is a kernel-level patch.
- `CustomCpuInfo=`, `CustomSystemVersionPrefix=`, `CustomMCUVersionPrefix=` and `SystemVersionCompanyName=`, other cosmetic identity overrides.

The true machine is therefore **Android 8.1 / kernel 3.18.79 / ~1 GiB RAM**, dressed up as "Android 15 / 2 GB". This matters for app compatibility (API 27) and for security (2021 patch level, test keys, permissive SELinux). **[JC]**

## Kernels and touch drivers

Kernel builds seen are all `3.18.79+`, ARMv7, `modversions`, load address `0xc0008000`. The two boot images below share a byte-identical ramdisk and appended DTB, and the vendor WMT modules in `/vendor/lib/modules` load under both. **[OD9]**

| Where | Build | Touch drivers |
|---|---|---|
| BOOTIMG on the tested OD9 (`V1.1.64R5` unit) | `#40`, `xiezhenhua@jac`, 2026-01-06 | gt9xx, `jadard_tp2` (JD9366T + **JD9261T**), `axs_ts` (AXS15260), fts, synaptics |
| V1.1.80R6 package `boot.img` | `#2`, `jac0416@jacxp`, 2025-11-18 | gt9xx, `jadard_tp` (JD9366T only), fts, synaptics |

The touch controller of the tested OD9 is a Jadard JD9261T, which the device tree describes as `cap_touch@5d` (`mediatek,cap_touch`). The MTK tpd framework tries each driver in turn against that single node, and the one that binds moves the I2C client to its own chip's address (0x68 for the JD9261T). On the tested OD9 the seven drivers are probed one after another for about 4.7 s at boot until `jadard_tp2` binds. **[OD9]**

The V1.1.80R6 kernel's `jadard_tp` supports only the JD9366T, so on a JD9261T unit no driver binds and the touch screen does not respond. A unit with the JD9261T therefore needs its own `V1.1.64R5` kernel; [Updating and rolling back](../guides/updating.md#known-issues-with-v1180r6) describes the install where this showed up and the fix. With that kernel restored, `jadard_tp2` binds and `/proc/jadard_touch/debug` reports `IC ID: JD9261T`. **[OD9]** Check that file on your unit to see which touch IC it has, and check a package's kernel with `tools/ota/kernel_has.py` ([Identify your unit](../start/identify.md)).

Symbol tables for either kernel can be recovered with [vmlinux-to-elf](https://github.com/marin-m/vmlinux-to-elf). Read them with `tools/re/kdis.py` (disassemble a function) and `tools/re/kcallers.py` (list callers).

## The Jancar app and service stack

Vendor apps (`com.jancar.*`) are odexed, with code in `.vdex`. Carve the DEX with `tools/re/vdex_carve.py` plus a checksum patch, then open it in [jadx](https://github.com/skylot/jadx). **[JC]**

| APK | Package | Role |
|---|---|---|
| `ivi-launcher` | runs as `com.android.launcher3` | home |
| `ivi-services` | `com.jancar.services` | **core**: MCU link, binder services `IMedia/IAudio/IRadio/IVoice/IAVIn/ICar`, media scan |
| `ivi-settings` / `ivi-audio-settings` | `com.jancar.settings` / `.audiosettings` | settings + factory menu + DSP |
| `ivi-bt` / `ivi-btservice` | `com.jancar.bluetooth` / `.btservice` | Bluetooth + A2DP/HFP/phonebook |
| `ivi-radio` | `com.jancar.radio` | FM/AM |
| `ivi-canbus` | `com.can.activity` + `com.autoai.canbus` | CAN box + SWC + radar/HVAC |
| `ivi-car-cameras` | | reverse / AHD camera |
| `ivi-wheelkeystudy` | `com.jancar.steeringwheelkeys` | SWC learning |
| `ivi-OTA` | `com.jancar.ota` | system/app/MCU/CAN updater (USB + network) |
| `ivi-tftdisplay`, `ivi-music`, `ivi-videoplayer`, `ivi-gallery`, `ivi-manual`, `ivi-dabpro`, `ivi-alcohol`, `ivi-filemanager`, `ivi-float-menu` | | misc |

The phone-projection and mirroring apps are selected by [`InterconnectAPP`](../start/glossary.md#interconnectapp) in `ivi-customer.ini`, which is `6` in V1.1.80R6. Its values, and how CarPlay and Android Auto work end to end, are in [CarPlay and Android Auto](projection.md#turning-carplay-and-android-auto-on).

- `ivi-AndroidAuto`, `CarplayService` and `ivi-CarPlay` form the AutoChips Android Auto / CarPlay stack, the one in use at `InterconnectAPP=6`.
- `SpeedPlay` (`com.suding.speedplay`, `sd_carplay`) is a CarPlay/AA engine with native libs (`libCarplayJni.so`, `libAirPlay.so`, …). It is not installed at `InterconnectAPP=6`.
- `EasyConnection` (`net.easyconn`) is the **CarBit** engine, also not installed at `6`.
- `WeLink` (`com.autoai.car.jlink`) is AutoAI jlink mirroring, `TXZ*` is TXZ voice and `AISpeech` is wake-word voice.
- A2DP is standard MTK Bluetooth (`ro.btstack=blueangel`); CarPlay audio is handled in the projection engine.

Root and debug tools in the image are **`/system/xbin/su`**, `/system/xbin/tcpdump` and `adb-carnet` (ADB on 5555). `ro.adb.secure=1` is set in the vendor props, but the carnet service bypasses authentication. **[JC]** On the tested OD9 (`V1.1.64R5`, a `user` build) the ADB shell is `uid=2000`, `su 0 <command>` gives root, and SELinux is permissive. **[OD9]**

### `jac_config.json`, the debloat guard

`reference/firmware/V1.1.80R6/config/jac_config.json` lists `persist.jancar.keep_dir` (must-keep: `ivi-CarPlay`, `CarplayService`, `ivi-AndroidAuto`, `WeLink`) and `filter_dir` (the full projection and voice set). Check it when deciding what is safe to remove; [the debloat recipe](../modifications/debloat-optimize.md) applies a tested debloat. **[JC]**
