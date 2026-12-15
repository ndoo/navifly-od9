---
description: "The real OS of the Navifly OD9 and other JCAC10003 (AutoChips AC8227L) head units, Android 8.1 behind an \"Android 15\" label, with its kernels, touch drivers and Jancar app stack."
---

# Software overview

This page is for developers who need to know what a JCAC10003 unit runs before they patch or port it. The OD9 runs Android 8.1 (API 27) on kernel 3.18.79, and the Android 13/15, 2 GB RAM and 32 GB storage figures it advertises come from config strings in `ivi-customer.ini`. The sections below cover the OS identity and the displayed labels, the kernel builds and their touch drivers, and the Jancar app and service stack.

The neighbouring pages hold the rest of the software picture: [Partitions and boot chain](partitions-and-boot.md), [Config files](config-files.md), [Update mechanism](update-mechanism.md), and [Keys and passwords](keys-and-passwords.md) for factory codes, keys and the open ADB port. Unless a sentence says otherwise, facts come from the unpacked `JCAC10003-OC2-V1.1.80R6-251118_0756` package, whose text files are under `reference/firmware/V1.1.80R6/`, and **[OD9]** readings come from the tested OD9 over ADB.

## OS identity and the displayed labels

| Property | Value | Meaning |
|---|---|---|
| `ro.build.version.sdk` | **27** | the OS is Android 8.1 (Oreo) |
| `ro.build.version.release` | `12` | a label; the SDK level gives the version |
| `ro.build.id` | `SP1A.210812.016.A1` | a label (an Android 12 id) |
| `ro.build.version.security_patch` | `2021-10-05` | |
| `ro.build.fingerprint` | `alps/full_evb3561sv_w_65_m0/evb3561sv_w_65_m0:6.0/MRA58K/1763423853:user/release-keys` | carries "6.0", which matches neither the OS nor the label |
| kernel | `Linux version 3.18.79+ (jac0416@jacxp) gcc 6.3.1 Linaro 2017.05` | read from `boot.img` |
| `ro.build.type` / tags | `user` / `release-keys` | V1.1.80R6 is a `user` build; the older dumps seen are `userdebug` |
| `ro.mediatek.version.branch` | `alps-mp-o1.mp5` | MediaTek Oreo branch |
| `ro.product.device` | `8227L_demo` | the updater's device gate (`pre-device`) |
| `ro.product.version` | `JCAC10003-OC2-20412011210` | the same in every build |

The Android version, RAM and storage that the Settings screens show are set in config. `reference/firmware/V1.1.80R6/config/ivi-customer.ini` holds: **[JC]**

- `CustomAndroidVersion=15`, the version the Settings "About" screen shows.
- `CustomRAM=`, `CustomROM=`, `ORIGIN_RAM_SIZE=` and `ORIGIN_ROM_SIZE=`, the RAM and storage shown. They are blank in this build, which selects the built-in default figures.
- `CustomCpuInfo=`, `CustomSystemVersionPrefix=`, `CustomMCUVersionPrefix=` and `SystemVersionCompanyName=`, further overrides of displayed identity strings.

A kernel-level patch is reported to inflate the RAM figure in `/proc/meminfo` on some builds. **[?]**

The machine is therefore Android 8.1 on kernel 3.18.79 with about 1 GiB RAM, labelled "Android 15 / 2 GB". App compatibility follows API 27, and the security state follows the 2021 patch level, the public test keys and permissive SELinux. **[JC]**

## Kernels and touch drivers

The kernel builds seen are all `3.18.79+`, ARMv7, with `modversions`, and the decompressed kernel is linked at virtual address `0xc0008000`, the base that `tools/re/kdis.py` and `tools/re/kcallers.py` use. **[JC]** The two boot images below share a byte-identical ramdisk and appended DTB, and the vendor WMT modules in `/vendor/lib/modules` load under both. **[OD9]**

| Where | Build | Touch drivers |
|---|---|---|
| `BOOTIMG` on the tested OD9, which shipped with V1.1.64R5 | `#40`, `xiezhenhua@jac`, 2026-01-06 | gt9xx, `jadard_tp2` (JD9366T and JD9261T), `axs_ts` (AXS15260), fts, synaptics |
| V1.1.80R6 package `boot.img` | `#2`, `jac0416@jacxp`, 2025-11-18 | gt9xx, `jadard_tp` (JD9366T only), fts, synaptics |

The build line of the tested OD9's kernel is in `reference/unit-V1.1.64R5/uname.txt`. **[OD9]** Its date is later than the V1.1.64R5 system build (2025-05) and than the V1.1.80R6 package, and its builder differs from the package kernel's; which firmware release that kernel belongs to is not established. **[?]** These pages call it the unit's own kernel.

The touch controller of the tested OD9 is a Jadard JD9261T, which the device tree describes as `cap_touch@5d` (`mediatek,cap_touch`). MediaTek's touch-panel framework (`tpd`) tries each driver in turn against that single node, and the driver that binds moves the I²C client to its own chip's address, `0x68` for the JD9261T. On the tested OD9 the drivers are probed one after another for about 4.7 s at boot until `jadard_tp2` binds. **[OD9]** The table names five drivers in that kernel; a count of seven probed drivers was also recorded, and the two other names were not identified. **[?]**

The V1.1.80R6 kernel's `jadard_tp` supports only the JD9366T, so on a JD9261T unit no driver binds and the touch screen does not respond. A unit with the JD9261T therefore needs its own kernel, and [Updating and rolling back](../guides/updating.md) describes the symptoms and the fix. With that kernel in place, `jadard_tp2` binds and `/proc/jadard_touch/debug` reports `IC ID: JD9261T`. **[OD9]** That file shows which touch IC a unit has, and `tools/ota/kernel_has.py` checks a package's kernel for a driver string ([Identify your unit](../start/identify.md)).

Symbol tables for either kernel can be recovered with [vmlinux-to-elf](https://github.com/marin-m/vmlinux-to-elf). `tools/re/kdis.py` disassembles a function from them and `tools/re/kcallers.py` lists its callers.

## The Jancar app and service stack

Vendor apps (`com.jancar.*`) are odexed, with their code in `.vdex` files. `tools/re/vdex_carve.py` carves the DEX and patches its checksum, and [jadx](https://github.com/skylot/jadx) opens the result. **[JC]**

| APK | Package | Role |
|---|---|---|
| `ivi-launcher` | runs as `com.android.launcher3` | home screen |
| `ivi-services` | `com.jancar.services` | the core service: MCU link, binder services `IMedia`, `IAudio`, `IRadio`, `IVoice`, `IAVIn` and `ICar`, media scan |
| `ivi-settings`, `ivi-audio-settings` | `com.jancar.settings`, `com.jancar.audiosettings` | settings, factory menu, sound settings |
| `ivi-bt`, `ivi-btservice` | `com.jancar.bluetooth`, `com.jancar.btservice` | Bluetooth, A2DP, HFP, phonebook |
| `ivi-radio` | `com.jancar.radio` | FM/AM |
| `ivi-canbus` | `com.can.activity` and `com.autoai.canbus` | CAN box, steering-wheel keys, radar and HVAC display |
| `ivi-car-cameras` | | reverse and AHD camera |
| `ivi-wheelkeystudy` | `com.jancar.steeringwheelkeys` | steering-wheel key learning |
| `ivi-OTA` | `com.jancar.ota` | updater for system, apps, MCU and CAN (USB and network) |
| `ivi-tftdisplay`, `ivi-music`, `ivi-videoplayer`, `ivi-gallery`, `ivi-manual`, `ivi-dabpro`, `ivi-alcohol`, `ivi-filemanager`, `ivi-float-menu` | | other vendor apps |

The image also carries several phone-projection and voice packages, and [`InterconnectAPP`](../start/glossary.md#interconnectapp) in `ivi-customer.ini` selects which of them stay installed. [CarPlay and Android Auto](projection.md#which-stack-is-active) owns that selection and the stack a unit ends up with. The packages are: **[JC]**

- `ivi-AndroidAuto`, `CarplayService` and `ivi-CarPlay`, the AutoChips (ATC) Android Auto and CarPlay stack.
- `SpeedPlay` (`com.suding.speedplay`, `sd_carplay`), a CarPlay and Android Auto engine with native libraries such as `libCarplayJni.so` and `libAirPlay.so`.
- `EasyConnection` (`net.easyconn`), the CarBit mirroring engine.
- `WeLink` (`com.autoai.car.jlink`), AutoAI's jlink mirroring, the `TXZ*` voice assistant packages and the `AISpeech` wake-word package.

`QuickBootManager` (`com.autochips.quickbootmanager`, `/system/app/QuickBootManager`) handles the quick-boot power-off at ignition off. On `autochips.intent.action.KILL_APPS` its `doQuickBootPowerOff` force-stops every running app whose package is missing from the `app_whitelist` entries of `/system/etc/qb_list.xml`, a path it builds from the system root with no override in `/jancar/config`. Its service also registers for `autochips.intent.action.QB_POWEROFF` and `autochips.intent.action.QB_POWERON`. **[code]** The stock list holds core Android packages, the Jancar and AutoChips apps and the projection and voice packages. **[JC]** The framework's force-stop spares persistent processes, and an app it stops stays stopped until it is opened, because waking from quick boot is no reboot and sends no `BOOT_COMPLETED`. **[code]**

A2DP is the standard MediaTek Bluetooth stack (`ro.btstack=blueangel`), and CarPlay audio is handled in the projection engine. **[JC]**

The image ships `/system/xbin/su`, `/system/xbin/tcpdump` and `adb-carnet`, the vendor service that serves ADB on TCP 5555. **[JC]** [Keys and passwords](keys-and-passwords.md#security-note) describes the resulting open ADB port and root access.

### `jac_config.json` and removable apps

`reference/firmware/V1.1.80R6/config/jac_config.json` holds two lists of app directories. `persist.jancar.keep_dir` names the ones that must stay (`ivi-CarPlay`, `CarplayService`, `ivi-AndroidAuto`, `WeLink`), and `persist.jancar.filter_dir` names the full projection and voice set that the selection chooses from. **[JC]** The file shows which apps the vendor treats as optional, and [Debloat and boot-time patch](../modifications/debloat-optimize.md) applies a tested removal list.
