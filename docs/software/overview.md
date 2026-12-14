# Navifly OD9 — Software

The OD9 runs Android 8.1 (API 27) on kernel 3.18.79, and the Android 13/15, 2 GB RAM and 32 GB storage figures it advertises come from config strings in `ivi-customer.ini`. This page covers the OS identity and the spoof, the partition table, the boot chain and kernel builds, the Jancar app and service stack, the config file map, and a Play services database loop. Updating is in [updating.md](../guides/updating.md), and keys, passwords and factory codes are in [keys-and-passwords.md](keys-and-passwords.md).

Unless noted, facts come from the unpacked `JCAC10003-OC2-V1.1.80R6-251118_0756` package (files under `reference/firmware/V1.1.80R6/`). Tags:

- **[OD9]** confirmed on an OD9, including what the tested unit (running `V1.1.64R5`) showed over ADB.
- **[JC]** from JCAC10003 firmware or dumps.
- **[AC]** general AC8227L fact.
- **[?]** unverified.

## 1. OS identity and the spoofing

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

**The on-screen Android version / RAM / storage are set in config, not in the OS.** `reference/firmware/V1.1.80R6/config/ivi-customer.ini` holds:

- `CustomAndroidVersion=15` — the version the Settings "About" screen shows.
- `CustomRAM=`, `CustomROM=`, `ORIGIN_RAM_SIZE=`, `ORIGIN_ROM_SIZE=` — RAM/storage shown (blank here ⇒ built-in default spoof). The `/proc/meminfo` RAM inflation seen on older builds is a kernel-level patch.
- `CustomCpuInfo=`, `CustomSystemVersionPrefix=`, `CustomMCUVersionPrefix=`, `SystemVersionCompanyName=` — other cosmetic identity overrides.

So the true machine is **Android 8.1 / kernel 3.18.79 / ~1 GiB RAM**, dressed up as "Android 15 / 2 GB". This matters for app compatibility (API 27) and for security (2021 patch level, test-keys, permissive SELinux). **[JC]**

## 4. The Jancar app / service stack

Vendor apps (`com.jancar.*`) are odexed, with code in `.vdex`. Carve the DEX with `tools/re/vdex_carve.py` plus a checksum patch, then open it in jadx. **[JC]**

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

Phone-projection / mirroring stack (selected by `ivi-customer.ini` `InterconnectAPP`, values: 0/1 Tmax, 2 EasyConn, 3 SpeedPlay=CarPlay+Auto, 4 ATC CarPlay+Auto, 5 ATC Auto, 6 "4+0", 7 "4+2"; V1.1.80R6 ships **6**). How CarPlay and Android Auto work end to end, and how to change the value, is in [projection.md](projection.md).

- `ivi-AndroidAuto`, `CarplayService`, `ivi-CarPlay` — the AutoChips Android Auto / CarPlay stack, the one in use at `InterconnectAPP=6`.
- `SpeedPlay` (`com.suding.speedplay`, `sd_carplay`) — a CarPlay/AA engine with native libs (`libCarplayJni.so`, `libAirPlay.so`, …). Not installed at `InterconnectAPP=6`.
- `EasyConnection` (`net.easyconn`) — **CarBit** engine. Not installed at `6`.
- `WeLink` (`com.autoai.car.jlink`) — AutoAI jlink mirroring. `TXZ*` — TXZ voice. `AISpeech` — wake-word voice.
- A2DP is standard MTK Bluetooth (`ro.btstack=blueangel`); CarPlay audio is handled in the projection engine.

Root and debug tools in the image: **`/system/xbin/su`**, `/system/xbin/tcpdump` and `adb-carnet` (ADB on 5555). `ro.adb.secure=1` in the vendor props, but the carnet service bypasses auth. **[JC]** On the tested OD9 (`V1.1.64R5`, a `user` build) the ADB shell is `uid=2000`, `su 0 <command>` gives root, and SELinux is permissive. **[OD9]**

### `jac_config.json` — the debloat guard

`reference/firmware/V1.1.80R6/config/jac_config.json` lists `persist.jancar.keep_dir` (must-keep: `ivi-CarPlay`, `CarplayService`, `ivi-AndroidAuto`, `WeLink`) and `filter_dir` (the full projection/voice set). Check it when deciding what is safe to remove; `recipes/debloat-optimize/apps.plan` applies a debloat. **[JC]**

## 6. Update mechanisms

USB local update, `AutoUpdate/` package layout, MCU firmware and the network OTA endpoints are in [updating.md](../guides/updating.md).

## 7. Factory / engineering codes

Factory menu, developer settings and engineering menu codes are in [keys-and-passwords.md](keys-and-passwords.md).
