---
description: "Map of the /jancar/config files (ivi-config.ini, ivi-customer.ini and others) that set features, MCU, CAN and panel options on the Navifly OD9 and other JCAC10003 head units."
---

# Config files

The Jancar apps read their platform and customer settings from `/jancar/config` on the `jancar` partition, with fallback copies in `/system/etc`. The same files travel inside `iviconfig.zip` in an [`AutoUpdate`](../start/glossary.md#autoupdate) package and in the factory page's config export, whose password is in [Keys and passwords](keys-and-passwords.md#archive-and-config-crypto). The files in `reference/firmware/V1.1.80R6/config/` serve as a reference for any build, because every package uses the same format.

Tags as in [the index](../index.md#confidence-tags); file contents from V1.1.80R6.

## File map

- `ivi-config.ini` is the large platform config, with sections `[Environment] [AVIn] [Audio*] [Radio] [Bluetooth] [Voice] [Platform] [Ota] [McuUpdateDate] …`.
- `ivi-customer.ini` holds the [identity spoof](overview.md#os-identity-and-the-spoofing) and feature switches, among them `BackCarVideoSource`, `PanelConfigID`, [`InterconnectAPP`](projection.md#turning-carplay-and-android-auto-on), `SpeechWakeUpWord`, backlight, language and time zone.
- `ivi-settings.ini` holds the Settings app's options, including the factory password and the hotspot overrides ([Keys and passwords](keys-and-passwords.md#defaults)).
- `can_config.json` holds the CAN feature switches and the reverse-trajectory camera geometry.
- `displayparams.json` and `screen_voltage.json` hold panel tuning (AVDD, VCOM, brightness and similar).
- `ivi-radio-cfg.ini` holds per-tuner seek thresholds.
- `ivi-studykey.ini` holds steering-wheel and rotary-knob codes.
- `jlink.conf` configures AutoAI jlink mirroring (maximum mirror resolution 1920×1080, AOA/EAP/wireless).
- Per-resolution `pointercal-*.xml` files hold resistive-touch calibration.
