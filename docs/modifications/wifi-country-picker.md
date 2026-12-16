---
description: "A Wi-Fi country code picker for the Settings apps of the Navifly OD9 and other JCAC10003 (AC8227L) head units, built as patched system apps for a hybrid firmware package: build, install, check and undo."
---

# Wi-Fi country code picker

This page is for drivers who use the unit outside China and want its Wi-Fi radio to follow their own country's rules: it adds a country code picker to the two Wi-Fi screens of the Settings apps, so the code can be changed and kept without ADB.

## What it changes

The tested OD9 ships with the Wi-Fi country code `CN` from its bootloader command line, and the stock Settings apps have no control for it, so a unit used elsewhere runs under China's radio rules. **[OD9]** The recipe adds the picker in both places: **[src]**

- **Settings → Network → ⋮ → Country code.** A "Country code" entry under Refresh opens a "Wi-Fi country code" list of the 234 codes with country names from `java.util.Locale`, as radio buttons with the current code checked and scrolled into view.
- **The Jancar Wi-Fi dialog.** A "Wi-Fi country code" row under the switch shows the active code and opens the same list.

The list holds only the codes in the driver's table ([Country list](../software/wifi.md#country-list)), because a code outside it has no regulatory domain. The choice survives reboots and an install through the [recovery that keeps your data](recovery-nowipe.md).

The package writes `ANDROID` and replaces six files: the APK, odex and vdex of `/system/priv-app/MtkSettings/` (the Android Settings app) and of `/system/priv-app/ivi-settings/` (the Jancar Settings app).

## Which units it applies to

The recipe assumes the stock V1.1.80R6 copies of the six files, which the script checks by hash, and it conflicts with any other change to `MtkSettings` or `ivi-settings`. **[src]** It was tested on the tested OD9 running V1.1.80R6. **[OD9]**

An owner who sets the code once over ADB can skip the package: setting `persist.jancar.wificountrycode` as root and rebooting changes the code ([How the code reaches the driver](../software/wifi.md#how-the-code-reaches-the-driver)).

## What it needs

- The stock V1.1.80R6 `system.img` and the AOSP platform key pair, unpacked and fetched as in [Building your own package](../guides/repacking.md).
- The `tools/` image from [Build environment](../start/build-environment.md).
- Root in the `od9-tools` container started with `--privileged`, which `apk.sh` needs to run the stock `dex2oat` under `qemu-arm` for the odex files.

The script downloads smali and baksmali 2.5.2 and checks them by hash.

## Build

Run `apk.sh` after the inputs are unpacked. It writes the APK, odex and vdex of both apps to `recipes/settings-wifi-country/stage/`, next to `apk.plan`, whose host paths are relative to `recipes/settings-wifi-country/`:

```sh
recipes/settings-wifi-country/apk.sh in/system.img in/keys/platform.x509.pem in/keys/platform.key.pem
```

[Choose modifications](../guides/repacking.md#choose-modifications) in the package guide combines `apk.plan` with the plans of other recipes and builds the package.

## Install

Install the package as [Building your own package](../guides/repacking.md) describes. The package carries an odex file for each app. A copy of an older APK in `/data/dalvik-cache` fails ART's dex checksum test and is skipped for the odex next to the APK, as MtkSettings and ivi-settings showed on the tested OD9: after a package install over the stock image with their dalvik-cache copies compiled from the stock APKs, both running apps mapped the odex files under `/system/priv-app/*/oat/arm/`. **[OD9]**

## Check the result

Open Settings → Network → ⋮ → Country code, and the Jancar Wi-Fi dialog: both show the list with the current code checked. Choosing a code turns Wi-Fi off and on once when it is enabled, and the unit rejoins the same network by itself.

On the tested OD9 both entries opened the list. Choosing `MY` from either changed the property, the driver and the logged code (`setCountryCode uid=1000`), and the unit reconnected. **[OD9]** After choosing `MY` in the Jancar dialog and rebooting, `MY` was still active. **[OD9]**

## Undo

To return to the stock state, clear `persist.jancar.wificountrycode` and set `CN` again. To remove the picker, install a package with the stock copies of the six files. **[?]**

## Measurements

On the tested OD9 running V1.1.80R6: **[OD9]**

- Two builds of `ivi-settings` from the stock image gave byte-identical APK and vdex files, and odex files that differ.
- With an `ivi-settings` APK that lacked the 4096-byte alignment, `com.jancar.settings` crashed several times during boot, and the aligned APK starts without a crash.

## Not tested

- Removing the picker by installing a package with the stock files. **[?]**
- Builds other than V1.1.80R6: the script stops when the hashes of the stock files differ. **[?]**

## How it works

Choosing a code writes `persist.jancar.wificountrycode`, calls `setCountryCode`, which both apps may do because they run with the system user id, and turns Wi-Fi off and on once when it is enabled, so the driver takes the code even while connected. **[src]** [Country code](../software/wifi.md#country-code) describes how the property reaches the driver and which codes it accepts.

Neither app ships a `classes.dex`: their code exists only as quickened odex and vdex files. `apk.sh` therefore deodexes each app with [baksmali](https://github.com/JesusFreke/smali) against the V1.1.80R6 framework, applies a smali diff (the menu entry in `WifiSettings`, the row in `WifiSettingService.initView`), adds the new classes, rebuilds `classes.dex`, re-signs the APK with the AOSP platform test key (`tools/ota/sign_apk.py`; the stock apps carry the same certificate), aligns it (`tools/ota/zipalign.py`) and compiles the odex with the `dex2oat` of `system.img` under `qemu-arm` (`tools/ota/dex2oat_host.sh`). **[src]**

The alignment step is needed for `ivi-settings`. The app loads its native libraries straight from the APK, which works only while each library is stored uncompressed on a 4096-byte boundary, and `sign_apk.py` rewrites the archive without that padding. **[OD9]** [Replacing a system app](../software/packages.md#replacing-a-system-app) describes these steps for any system app.
