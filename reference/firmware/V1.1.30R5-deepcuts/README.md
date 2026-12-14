# Deepcuts V1.1.30R5 — what the package changes to enable AA/CarPlay

This directory analyzes the Deepcuts package, `deepcuts-20240718.rar`, listed in [docs/software/firmware-builds.md](../../../docs/software/firmware-builds.md). The package changes one line of the config to turn on Android Auto and CarPlay in the V1.1.30R5 build. The other lines it changes are regional and personal settings, described below.

## Package layout

```
8227-18JUL2024-AutoUpdate/AutoUpdate/
  config/iviconfig.zip   overlay config (ZipCrypto, pw "jancar") — the patch lives here
  config/default_logo.png
  system/update.img      full block OTA, stock build V1.1.30R5-240718_1125 (see ota-metadata)
  ui/ivi-canbus.apk      app overlay installed on top
  mcu/JCCM20/jacmcu.bin  MCU image (JCCM20)
```

## The finding

The AA/CarPlay enablement is a **single config line**, `InterconnectAPP` `0`→`4` (Tmax → ATC-CarPlay+Auto), in `ivi-customer.ini`. The ATC binaries it activates (`CarplayService.apk`, `ivi-AndroidAuto.apk`, `AtciService.apk`, `libCarPlayHID.so`, `libcarplay_*.so`, `etc/carplay/`) **already ship in the stock system** — nothing is added. Auto-connect flags were already `true` in stock. So the feature can be turned on with a live config edit; no reflash, no new APK.

## Files here

- `deepcuts/` — the four config files Deepcuts ships in `iviconfig.zip`.
- `stock/` — the same four as they ship **stock** in `/system/etc/` inside the package's own `update.img` (same V1.1.30R5 build → a true stock-vs-patched diff).
- `config.diff` — unified diff, stock → Deepcuts overlay. The `InterconnectAPP` line is the only AA/CarPlay change; the rest is the author's regional/personal setup (Europe/Bucharest TZ, radio Location Europe/US, RDS, BT name `Car`, brightness) plus blanking `HttpIp` (disables the Jancar OTA server).
- `system-apps.txt` — the 100 APKs in the V1.1.30R5 system partition.
- `updater-script`, `ota-metadata` — the OTA's own install script and metadata.
