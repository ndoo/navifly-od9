# Navifly OD9 and other JCAC10003 (AutoChips AC8227L) head units

Documentation, reference files and tools for the **Navifly OD9**, a 1-DIN Android car head unit, and the other units built on the same Jancar `JCAC10003` platform. The repository exists for four reasons:

1. **Document the platform.** Record the hardware, partitions, software stack, factory codes and keys, and the way CarPlay and Android Auto are enabled, so that other owners and later projects can build on checked facts ([hardware.md](docs/hardware/overview.md), [software.md](docs/software/overview.md), [projection.md](docs/software/projection.md), [keys-and-passwords.md](docs/software/keys-and-passwords.md)).
2. **Identify the unit and its firmware.** Show which JCAC10003 / AC8227L unit you have and which firmware fits it, because the stock recovery installs images meant for other units without verification ([firmware.md](docs/software/firmware-builds.md), [updating.md](docs/guides/updating.md)).
3. **Back up and restore.** Take a read-only dump of your own unit over Wi-Fi ADB before you change anything, and keep a way back ([dumping.md](docs/guides/dumping.md)).
4. **Modify the unit through its stock recovery.** Provide tested recipes for removing unused apps, updating WebView and Play services, shortening the boot and keeping your data across installs, together with the tools to build and verify the packages ([repacking.md](docs/guides/repacking.md), `recipes/`, `tools/`). The packages keep your own kernel and boot splash.

The OD9 is a **Jancar** design on the **AutoChips AC8227L** SoC, a rebadged MediaTek MT8127. The box and the Settings screen claim "Android 13" or "Android 15" and 2 GB RAM / 32 GB storage, but the real OS is **Android 8.1 (API 27)** on **Linux 3.18.79** with about 1 GiB RAM. The labels come from a config file ([software.md](docs/software/overview.md)). The firmware is signed with the public AOSP test key and SELinux is permissive, so modified packages install through the stock recovery, and ADB on TCP 5555 gives root with `su 0`.

> **Two different units are sold as "OD9".** This repository covers only the AC8227L one, whose version string starts with `JCAC10003`. The other is an **Allwinner F133** unit (version string `F133-…`), and nothing here applies to it.

## Identify your unit

Check all of these before you use anything here; [firmware.md](docs/software/firmware-builds.md) explains each one.

- **Version string** (Settings → About): starts with `JCAC10003-`, for example `JCAC10003-OC2-V1.1.64R5-250520_0757`. Mekede and Podofo units can carry it too.
- **MCU string** (Settings → About): the MCU family, for example `JCMM30-…`. A firmware package must ship an image for your family.
- **Touch controller**: `adb shell su 0 cat /proc/jadard_touch/debug` prints `IC ID` on Jadard panels. The tested OD9 has a **JD9261T**, which the V1.1.80R6 kernel does not support.
- **Panel**: 1280×480 on the OD9.

## Before you flash anything

> - Make a full dump of your own unit first ([dumping.md](docs/guides/dumping.md)). The exact build on your unit is usually not available online, and your BOOTIMG and LOGO are matched to your panel and touch controller.
> - The recovery only checks `ro.product.device == 8227L_demo`, which every AC8227L "demo" build shares, so **it installs images meant for other units without verification**. Images from other ODMs on the same SoC (XY, Junsun, YT, FF5000, …) can leave you without touch, sound or a usable screen, or hard-brick the unit.
> - Keep your own BOOTIMG and LOGO unless the new kernel supports your touch controller (`tools/ota/kernel_has.py`).
> - Never interrupt an MCU update, and never flash another unit's preloader.

## Documentation

| Doc | Contents |
|---|---|
| [hardware.md](docs/hardware/overview.md) | SoC, board, chips, rear connectors and harness pinout, antennas, debug access |
| [software.md](docs/software/overview.md) | Real OS vs. displayed version, partitions, boot chain, kernels, the Jancar app stack, config files, the Play services settings loop and its database patch, by hand or at every boot |
| [firmware.md](docs/software/firmware-builds.md) | Version-string decode, known builds, **downloads and which units they fit**, the Deepcuts AA/CarPlay package |
| [updating.md](docs/guides/updating.md) | Pre-flash checklist, USB update folders, known issues with V1.1.80R6, rollback |
| [dumping.md](docs/guides/dumping.md) | Connecting over Wi-Fi ADB, read-only inventory, full partition dump, BROM fallback |
| [repacking.md](docs/guides/repacking.md) | **Build and install your own package** step by step: patched recovery, debloat + WebView/GMS, boot-time patch |
| [display.md](docs/hardware/display.md) | The MIPI DSI panel link, the timing entries in METAZONE, the stock 55.5 Hz refresh rate and a tested 60 Hz timing, written by hand or by a boot job |
| [boot.md](docs/software/boot-time.md) | Where the ~24 s boot goes, and the services.jar patch that brings it to ~21 s |
| [wifi.md](docs/software/wifi.md) | Wi-Fi radio, driver and interfaces, where settings are kept, the country code and its stored override, and the country picker in Settings → Network |
| [sound.md](docs/hardware/audio.md) | The PT2313-class sound processor, the stock sound settings, the DSP app with its parametric equaliser and microphone calibration, and a 0–50 volume scale in single chip steps |
| [projection.md](docs/software/projection.md) | How CarPlay and Android Auto work here, wired and wireless, and how to turn them on |
| [keys-and-passwords.md](docs/software/keys-and-passwords.md) | Factory codes, config archive passwords, signing keys, vendor servers and credentials |
| [related-projects.md](docs/related-projects.md) | LibreHU and other AC8227L projects; why a clean AOSP build is hard |

## Repository layout

| Path | Contents |
|---|---|
| `docs/` | The documentation above |
| `reference/firmware/` | Text files from the V1.1.80R6 and Deepcuts V1.1.30R5 packages: build props, partition scatter, decrypted configs, OTA scripts |
| `reference/unit-V1.1.64R5/` | Sanitized captures from an OD9 running V1.1.64R5 (`getprop`, packages, partitions) |
| `tools/` | Tools for OTA packages, recovery images, DEX/vdex and kernels, plus a Dockerfile with every dependency ([tools/README.md](tools/README.md)) |
| `recipes/` | The tested modifications: the patched recovery, a package that removes unused apps, updates WebView (optionally Play services) and shortens the boot, the Wi-Fi country picker in Settings, the DSP app with the 0–50 volume scale, and a boot job that sets the 60 Hz panel timing and keeps the Play services settings loop fixed |
| `apps/dsp/` | Source of the DSP sound app and its audio effect library ([sound.md](docs/hardware/audio.md)) |

No firmware images, MCU binaries or APKs are included. [firmware.md](docs/software/firmware-builds.md) lists where to download packages and their checksums.

## Confidence tags

Facts in the docs carry a tag: **[OD9]** confirmed on an OD9, **[JC]** from JCAC10003 firmware or dumps, **[AC]** general AC8227L knowledge, **[?]** unverified. The tested OD9 runs V1.1.80R6 with its own kernel and LOGO, and was on V1.1.64R5 before that.

## Licence and disclaimer

The documentation is dedicated to the public domain under **CC0 1.0** and the code is **MIT**. The vendor's own files under `reference/firmware/` are included unmodified for reference and carry no licence from this repository. [LICENSE](LICENSE) and [REUSE.toml](REUSE.toml) give the details per path.

This project is not affiliated with Navifly, Jancar, AutoChips, MediaTek, Apple or Google. Flashing firmware can make a head unit unusable, and everything here is at your own risk.
