---
description: "Map of the /jancar/config files (ivi-config.ini, ivi-customer.ini and others) that set features, MCU, CAN and panel options on the Navifly OD9 and other JCAC10003 head units, and the order in which the apps look them up."
---

# Config files

This page is for developers who need to find the file behind a setting on a JCAC10003 unit. The Jancar apps read their platform and customer settings from `/jancar/config` on the `jancar` partition, with fallback copies in `/system/etc`. The same files travel inside `iviconfig.zip` in an [`AutoUpdate`](../start/glossary.md#autoupdate) package and in the factory page's config export, whose password is in [Keys and passwords](keys-and-passwords.md#archive-and-config-crypto). **[JC]**

Every package seen uses the same file format, so the 16 files in `reference/firmware/V1.1.80R6/config/` serve as a reference for any build. **[JC]** The descriptions below state what those files contain in V1.1.80R6.

## Lookup order

The vendor classes `IVIConfig` and `IVICustomer` read `/jancar/config/ivi-config.ini` and `/jancar/config/ivi-customer.ini` when they exist and the `/etc` copies otherwise. **[JC]** The tested OD9 has both `/jancar` copies, and they differ from the `/etc` ones, so a value read from the system image is the default and the `/jancar` file holds what the unit uses. **[OD9]**

## File map

| File | Contents in V1.1.80R6 |
|---|---|
| `ivi-config.ini` | The platform config, about 20 KiB with a Chinese comment on most sections. Its sections cover storage paths (`[Environment]`), camera and AV inputs (`[CameraIndex]`, `[AVInput]`, `[AVIn]`, the video and audio channel maps), remote-control and mode keys, `[Radio]`, `[Power]`, `[Bluetooth]`, `[Voice]`, `[Media]`, the audio sections (`[Audio]`, `[Audio_D2]`, `[Audio_D1_2313]`, `[Audio_D1_NXP]`, `[Audio_E0]`, `[Audio8230]`, `[AudioSettings]`), `[SystemUI]`, `[Platform]`, `[Volume]`, `[Brightness]`, `[Ota]` and `[McuUpdateDate]`. **[JC]** |
| `ivi-customer.ini` | Customer values without section headers: the [displayed identity strings](overview.md#os-identity-and-the-displayed-labels) and the feature switches, among them `BackCarVideoSource`, `PanelConfigID`, [`InterconnectAPP`](projection.md#turning-carplay-and-android-auto-on), `SpeechWakeUpWord`, `NeedRds`, the radio region, backlight, language and time zone. **[JC]** |
| `ivi-settings.ini` | The Settings app's options in the sections `[Network]`, `[Global]`, `[System]`, `[ModeControl]`, `[Volume]` and `[Radio]`, including the factory password and the hotspot overrides ([Keys and passwords](keys-and-passwords.md#defaults)). **[JC]** |
| `ivi-radio-cfg.ini` | Seek-stop thresholds for each tuner type, in the sections `Radio_NXP6686_12MHZ`, `Radio_NXP6856_12MHZ`, `Radio_SAA7708L`, `Radio_TSC4745` and `Radio_C9636`. **[JC]** |
| `ivi-studykey.ini` | Steering-wheel key sections (`StudyKey_05`, `StudyKey_06`, both empty) and the rotary-knob code table. **[JC]** |
| `ivi-launcher.json` | The launcher's radio package name and the default and selectable home-screen themes for landscape and portrait. **[JC]** |
| `ivi-appthemes.json` | The default theme number of the radio, music, video, Bluetooth, settings and sound-settings apps. **[JC]** |
| `ivi-priapps.ini` | Empty in this build. **[JC]** |
| `can_config.json` | The CAN app's feature switches, each with a Chinese display name (360° and radar display, door popup, dynamic trajectory lines, HVAC popup and others), and the reverse-trajectory camera geometry. **[JC]** |
| `displayparams.json` | Panel tuning presets (`type1`, `type2`, …) with values for AVDD, VCOM, brightness, contrast, hue, saturation and sharpness, and the selected preset. **[JC]** |
| `screen_voltage.json` | Two panel voltages, `avdd` and `vcom`. **[JC]** |
| `jac_settings.json` | The minimum and maximum brightness (`30` and `80`). **[JC]** |
| `jac_config.json` | The `persist.jancar.keep_dir` and `persist.jancar.filter_dir` app-directory lists ([`jac_config.json` and removable apps](overview.md#jac_configjson-and-removable-apps)). **[JC]** |
| `jac_rear_output.json` | Empty in this build. **[JC]** |
| `duraspeed.ini` | One line, the package whitelist (`com.jancar`, `com.google.android`, `com.jan.autotest`) of DuraSpeed, MediaTek's background-app restriction feature. **[JC]** |
| `jlink.conf` | AutoAI jlink mirroring: the maximum mirror resolution (1920×1080) and the AOA, EAP and wireless link options. **[JC]** |

A unit with a resistive touch panel also carries per-resolution `pointercal-*.xml` calibration files in `/jancar/config`; the V1.1.80R6 reference directory has none. **[?]**
