# Config files

## 5. MCU / CAN / config file map (`/jancar/config`, packed in `iviconfig.zip`)

Keys and passwords: see [keys-and-passwords.md](keys-and-passwords.md).

Key files:

- `ivi-config.ini` — big platform config: sections `[Environment] [AVIn] [Audio*] [Radio] [Bluetooth] [Voice] [Platform] [Ota] [McuUpdateDate] …`.
- `ivi-customer.ini` — the spoof + feature switches (§1, plus `BackCarVideoSource`, `PanelConfigID`, `InterconnectAPP`, `SpeechWakeUpWord`, backlight, language, TZ).
- `can_config.json` — CAN feature switches, reverse trajectory camera geometry.
- `displayparams.json` + `screen_voltage.json` — panel tuning (AVDD/VCOM/brightness…).
- `ivi-radio-cfg.ini` — per-tuner seek thresholds.
- `ivi-studykey.ini` — SWC + rotary-knob codes.
- `jlink.conf` — AutoAI jlink mirroring (max mirror res 1920×1080, AOA/EAP/wireless).
- per-resolution `pointercal-*.xml` — resistive-touch calibration.
