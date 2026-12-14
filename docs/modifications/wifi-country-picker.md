---
description: "A Wi-Fi country code picker for the Settings apps of the Navifly OD9 and other JCAC10003 (AC8227L) head units, built as patched system apps for a hybrid firmware package."
---

# Wi-Fi country code picker

This modification adds a Wi-Fi country code picker to the two Wi-Fi screens of the Navifly OD9's Settings apps, so the country code can be changed and kept without ADB. How the country code reaches the driver and which codes it accepts is in [Wi-Fi software](../software/wifi.md#country-code).

Tags as in [the index](../index.md#confidence-tags); measurements on the tested OD9 running V1.1.80R6.

## Why use it

The tested OD9 ships with the Wi-Fi country code `CN` from its bootloader command line, and the stock Settings apps have no control for it, so a unit used elsewhere runs under China's radio rules. The picker lets the owner choose the code on the screen, and the choice survives reboots and the no-wipe recovery install. An owner who does not mind the code, or who sets it once over ADB, can skip this recipe: setting `persist.jancar.wificountrycode` as root and rebooting changes the code without a package ([How the code reaches the driver](../software/wifi.md#how-the-code-reaches-the-driver)).

## Recipe

| Field | Value |
|---|---|
| Recipe directory | `recipes/settings-wifi-country/` |
| Changes | APK, odex and vdex of `/system/priv-app/MtkSettings/` and `/system/priv-app/ivi-settings/` |
| Partitions written | `ANDROID` |
| Build inputs | stock V1.1.80R6 `system.img`; the AOSP platform key pair; smali/baksmali 2.5.2 (downloaded and checked by hash) |
| Needs the unit during build | yes: the odex files are compiled on a unit running V1.1.80R6 |
| Plan file | `apk.plan`; its host paths are relative to `recipes/settings-wifi-country/` |
| Depends on / conflicts with | — / any other change to `MtkSettings` or `ivi-settings` |
| Unit-side steps | none; on a unit where either app was compiled into `/data/dalvik-cache`, recompile it after the install |
| Revert | install a package with the stock copies of the six files **[?]**; clear `persist.jancar.wificountrycode` to return to `CN` |
| Tested on | V1.1.80R6, the tested OD9 **[OD9]** |

## The picker

The recipe adds the picker in both places:

- **Settings → Network → ⋮ → Country code.** A "Country code" entry under Refresh opens a "Wi-Fi country code" list of the 234 codes with country names from `java.util.Locale`, as radio buttons with the current code checked and scrolled into view.
- **The Jancar Wi-Fi dialog.** A "Wi-Fi country code" row under the switch shows the active code and opens the same list.

The list holds only the codes in the driver's table ([Country list](../software/wifi.md#country-list)), because a code outside it has no domain. Choosing a code

- writes `persist.jancar.wificountrycode`,
- calls `setCountryCode`, which both apps may do because they run with the system user id, and
- turns Wi-Fi off and on once when it is enabled, so the driver takes the code even while connected. The unit rejoins the same network by itself.

On the tested OD9 both entries opened the list. Choosing `MY` from either changed the property, the driver and the logged code (`setCountryCode uid=1000`), and the unit reconnected **[OD9]**. After choosing `MY` in the Jancar dialog and rebooting, `MY` was still active **[OD9]**. Clearing the property and setting `CN` again restores the stock state.

## Build

`apk.sh` builds patched copies of the Android Settings app (`MtkSettings`) and the Jancar Settings app (`ivi-settings`). For each app it deodexes the code from the system image, applies the smali diff, adds the new classes, re-signs the APK with the platform key, aligns it, compiles the odex on the unit and writes the APK, odex and vdex to `recipes/settings-wifi-country/stage/`. Run it after the inputs are unpacked and the unit runs V1.1.80R6 ([Building and installing your own firmware package](../guides/repacking.md)). It leaves `apk.plan`, which [Choose modifications](../guides/repacking.md#choose-modifications) combines with the other recipes' plans:

```bash
recipes/settings-wifi-country/apk.sh in/system.img <unit-ip> in/keys/platform.x509.pem in/keys/platform.key.pem
```

The plan replaces the two apps' APK, odex and vdex files only, and it assumes the stock V1.1.80R6 copies of those files, which the script checks by hash **[OD9]**. On a unit where an app was compiled into `/data/dalvik-cache` before, `cmd package compile -m speed -f com.android.settings` (and `com.jancar.settings`) replaces the copy that no longer matches **[OD9]**.

## How the patch is built

Neither app ships a `classes.dex`: their code exists only as quickened odex/vdex files, so the recipe deodexes each with [baksmali](https://github.com/JesusFreke/smali) against the V1.1.80R6 framework, applies a small smali diff (the menu entry in `WifiSettings`, the row in `WifiSettingService.initView`), adds the new classes, rebuilds `classes.dex`, re-signs the APK with the AOSP platform test key (`tools/ota/sign_apk.py`; the stock apps carry the same certificate), aligns it (`tools/ota/zipalign.py`) and compiles the odex on the unit as the [`services.jar` patch](debloat-optimize.md#patching-servicesjar) does. Two builds of `ivi-settings` from the stock image gave byte-identical APK and vdex files on the tested OD9, and odex files that differ **[OD9]**.

The alignment step is needed for `ivi-settings`. The app loads its native libraries straight from the APK, which works only while each library is stored uncompressed on a 4096-byte boundary, and `sign_apk.py` rewrites the archive without that padding. With the padding missing, `com.jancar.settings` crashed several times during boot on the tested OD9, and the aligned APK starts without a crash **[OD9]**.

An odex left in `/data/dalvik-cache` by an earlier `cmd package compile` belongs to the old APK; ART logs `Dex checksum does not match` for it and runs the APK's dex until the app is compiled again, for example with `cmd package compile -m speed -f com.android.settings` **[OD9]**.
