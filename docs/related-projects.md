# Related projects

This page lists the public projects that work on the same hardware family (AutoChips AC8227L head units with Jancar JCAC10003 firmware) and explains why a clean AOSP or GSI build is out of reach for now. The realistic goal is an improved stock image, which [repacking.md](guides/repacking.md) describes; the projects below supply kernel, MCU-service, launcher, debloat and recovery material around it.

Confidence tags: **[OD9]** confirmed on an OD9, **[JC]** from JCAC10003 firmware or dumps, **[AC]** general AC8227L, **[?]** unverified.

## Why a clean AOSP or GSI is hard

The AC8227L is a MediaTek MT8127 derivative (4x Cortex-A7, Mali-450) from the Android 6 and 8.1 era. It has no mainline support and no public board support package, and the stock system depends on proprietary parts that have no open replacement **[AC]**:

- **SoC and kernel.** The stock kernel is 3.18.79, built by Jancar, and its source is not published. [LibreHU's kernel tree](https://github.com/LibreHU/android_kernel_autochips_AC8227L) is an attempt built from a MediaTek ALPS 3.18.79 tree plus MT8127 platform code and the stock IKCONFIG; it does not boot on a unit yet. A newer Android needs GPU, display (MIPI DSI), camera and codec HALs that exist only as vendor blobs.
- **Phone projection.** CarPlay and Android Auto come from closed, licence-bound pieces: `SpeedPlay` (`libCarplayJni.so`, `libAirPlay.so`), `EasyConnection` (CarBit), `ivi-CarPlay`, `CarplayService` and `ivi-AndroidAuto`, together with MFi authentication (`mfi_encrypt` in the kernel) **[JC]**.
- **Bluetooth and A2DP.** The MediaTek `blueangel` stack and the AC8227L Bluetooth HAL **[JC]**.
- **MCU link.** `com.jancar.services` talks to the MCU over the serial port `/dev/ttyMT0`. Without that protocol the unit loses power and ACC handling, reverse trigger, steering-wheel keys and illumination **[JC]**.
- **CAN, steering-wheel keys and cameras.** `com.autoai.canbus` with the CAN box protocol, and the TP9950 camera path **[JC]**.

The realistic target is therefore an improved stock image: debloated, optionally de-spoofed, with updated apps and a chosen Google-services setup, and with the vendor stack kept. [repacking.md](guides/repacking.md) shows how to build one that installs through the stock recovery.

A Treble GSI is reported to run on another AC8227L board. The [sandrrei/ac8227l-headunit](https://github.com/sandrrei/ac8227l-headunit) notes describe a phh-treble Android 10 GSI on the stock 8.1 vendor partition of a B9212B unit, with the stock boot and recovery images left in place. According to that report Wi-Fi, audio, touch and the bezel keys work, while Google services, FM radio, steering-wheel keys, ACC-off sleep, the reverse camera app, the factory settings app and Android Bluetooth do not. On an OD9 such an image would also drop CarPlay, Android Auto and the CAN integration until they are ported back, and no OD9 has run it **[?]**.

## Projects

All URLs below answered HTTP 200 when checked.

| Project | What it is |
|---|---|
| [LibreHU/android_kernel_autochips_AC8227L](https://github.com/LibreHU/android_kernel_autochips_AC8227L) | Kernel source attempt for the AC8227L: MediaTek ALPS 3.18.79 plus MT8127 platform code and the stock defconfig. It does not boot on a unit and its README says not to flash it. GPL-2.0 |
| [LibreHU/LibreHU-service](https://github.com/LibreHU/LibreHU-service) | Open replacement for `com.jancar.services` (MCU link, power, audio chip, radio, keys, camera) with per-subsystem docs (audio, Bluetooth, reverse view, CAN vehicles, Android Auto) and importable MCU profiles. It targets the AC8257 (UJC201) board first and has not been tried on a head unit. AGPL-3.0 with additional terms (attribution and a "modified version" marking) |
| [twrpdtgen/android_device_alps_8227L_demo](https://github.com/twrpdtgen/android_device_alps_8227L_demo) | TWRP device tree generated for the `alps/8227L_demo` device (armv7-a-neon, ext4 partitions); the OTA assert uses the same `8227L_demo` device name as the update packages. Apache-2.0 header |
| [web-gdl/Laucher_8227L_JCAC10003](https://github.com/web-gdl/Laucher_8227L_JCAC10003) | Lightweight native launcher for JCAC10003 units that replaces the factory launcher and uses the unit's own music, steering-wheel, ACC and camera services without the vendor SDK. Public domain |
| [ejjat0909/carplay-flashrom](https://github.com/ejjat0909/carplay-flashrom) | Debloat and tuning of a Jancar AC8227L unit's own stock firmware, with a read-only check script, partition backup and extraction tools, a debloat list, notes on the eMMC write-protect switch and a small app that opens hidden Settings screens |
| [tarekis/cardebloat](https://github.com/tarekis/cardebloat) | Notes and scripts for cleaning up a JCAC10003-OC2 V1.1.30R5 unit (VW 7" head unit sold as "Android 15"): ADB access, the factory-menu codes reported for this firmware family and a debloat approach |
| [ebjerk01/android-headunit-re](https://github.com/ebjerk01/android-headunit-re) | Reverse engineering of aftermarket head units across several models. The FF-5000 (AC8227L, TS/Junsun firmware) entry documents unauthenticated ADB, the vendor `su` whitelist, CAN decoding and flash routes. A different firmware family from JCAC10003, so its access codes and root method do not carry over |
| [sandrrei/ac8227l-headunit](https://github.com/sandrrei/ac8227l-headunit) | Reverse engineering, backup and upgrade notes for a B9212B (AC8227L) unit, with partition layout, MCU protocol notes, scripts and the phh Android 10 GSI write-up. MIT |

### LibreHU-service and the OD9

LibreHU-service keeps MCU protocols in JSON profiles (`docs/mcu-profiles/jancar-jc-8227l.json`, documented in `docs/mcu-profiles.md`). The `jancar-jc-8227l` profile covers the JCCM10, JCCM20 and JCMM30 MCUs of AC8227L boards and is marked untested on a head unit. Its serial entry reads `/dev/ttyS1` at 115200 baud, while the JCAC10003 OD9 firmware uses `/dev/ttyMT0` at 115200 baud for the MCU link (`init.jancar.rc` hands `ttyMT0` and `ttyMT3` to the `system` user) **[JC]**. Adjust `port` in an exported copy of the profile before using it on an OD9.

### Using their code

Each repository carries its own licence (listed in the table where the repository has one); the other repositories have no licence file, so confirm the terms before copying code from them into your own tree.

## Sources

- XDA Forums: main JCAC10003 thread [4487887](https://xdaforums.com/t/4487887/) (pages 23, 24, 30, 33, 38); posts and threads [4499311](https://xdaforums.com/t/4499311/), [4630349](https://xdaforums.com/t/4630349/), [4749378](https://xdaforums.com/t/4749378/), [4757342](https://xdaforums.com/t/4757342/), [4770366](https://xdaforums.com/t/4770366/) and [4783389](https://xdaforums.com/t/4783389/).
- 4pda: topic 1080009 (the JCAC10003 FAQ: harness pinout, SP Flash region map, test-point method, `AutoUpdate`/`ATCUPG` details, TWRP and root notes) and topic 1033789 (discussion, firmware and TWRP). 4pda sits behind a human check.
- firmwaredrive.com: V1.1.30R5 (`https://firmwaredrive.com/files/125693`).
- gsmfixzone.com: V1.0.71R5.
- dumps.tadiphone.dev: V1.0.97R3 system dump.
- forum.hardware.fr autoradio thread: V1.1.71R7 report and the V1.1.80R6 Mega link.
- avtolos.ru: JCAC10003 knowledge base.
- GitHub reverse-engineering repositories: carplay-flashrom, LibreHU (kernel attempt and service), twrpdtgen device tree, Laucher_8227L_JCAC10003, cardebloat, android-headunit-re and ac8227l-headunit; see [related-projects.md](related-projects.md).
