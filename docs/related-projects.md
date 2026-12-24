---
description: "Other open projects for AutoChips AC8227L / Jancar JCAC10003 car head units such as the Navifly OD9, why a clean AOSP build is hard, and the sources these pages rely on."
---

# Related projects and credits

This page is for both audiences of these docs. Drivers find other public projects for the same hardware family (AutoChips AC8227L head units with Jancar JCAC10003 firmware), and developers find the reasons why a clean AOSP or generic system image (GSI) build is out of reach, the state of each project, and the sources these pages rely on. The projects supply kernel, MCU-service, launcher, debloat and recovery material around the stock image.

## Why a clean AOSP or GSI is hard

The AC8227L is a MediaTek MT8127 derivative (4x Cortex-A7, Mali-450) from the Android 6 and 8.1 era. It has no mainline support and no public board support package, and the stock system depends on proprietary parts that have no open replacement: **[AC]**

- **SoC and kernel.** The stock kernel is 3.18.79, built by Jancar, and its source is not published. [LibreHU's kernel tree](https://github.com/LibreHU/android_kernel_autochips_AC8227L) is an attempt built from a MediaTek ALPS 3.18.79 tree plus MT8127 platform code and the stock IKCONFIG; it does not boot on a unit. A newer Android needs GPU, display (MIPI DSI), camera and codec HALs that exist only as vendor blobs.
- **Phone projection.** CarPlay and Android Auto come from closed, licence-bound pieces: the third-party CarPlay and Android Auto app `SpeedPlay` (`libCarplayJni.so`, `libAirPlay.so`), the phone-link app `EasyConnection` from CarBit, and the AutoChips stack `ivi-CarPlay`, `CarplayService` and `ivi-AndroidAuto`. CarPlay also needs MFi authentication, Apple's accessory check, which the kernel serves through `mfi_encrypt` ([CarPlay and Android Auto](software/projection.md)). **[JC]**
- **Bluetooth and A2DP.** The unit uses `blueangel`, MediaTek's Bluetooth stack, and the AC8227L Bluetooth HAL. **[JC]**
- **MCU link.** `com.jancar.services` talks to the [MCU](start/glossary.md#mcu) over the serial port `/dev/ttyMT0`. Without that protocol the unit loses power and ignition (ACC) handling, reverse trigger, steering-wheel keys and illumination. **[JC]**
- **CAN, steering-wheel keys and cameras.** `com.autoai.canbus` with the CAN box protocol, and the TP9950 camera path. **[JC]**

These pages therefore work on an improved stock image that keeps the vendor stack: unused apps removed, updated apps, a chosen Google-services setup, and optionally the true Android version and memory size shown in place of the labels the vendor's config file sets ([Software overview](software/overview.md)). [Building your own package](guides/repacking.md) shows how to build one that installs through the stock recovery.

A Treble GSI is reported to run on another AC8227L board. The [sandrrei/ac8227l-headunit](https://github.com/sandrrei/ac8227l-headunit) notes describe an Android 10 GSI from the phh-treble project, which builds generic system images for devices with a Treble vendor partition, on the stock 8.1 vendor partition of a B9212B unit, with the stock boot and recovery images left in place. According to that report Wi-Fi, audio, touch and the bezel keys work, while Google services, FM radio, steering-wheel keys, sleep after ignition-off, the reverse camera app, the factory settings app and Android Bluetooth do not. On an OD9 such an image would also drop CarPlay, Android Auto and the CAN integration until they are ported back, and no OD9 has run it. **[?]**

## Projects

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

LibreHU-service, the open replacement for the vendor's MCU service in the table above, keeps MCU protocols in JSON profiles (`docs/mcu-profiles/jancar-jc-8227l.json`, documented in `docs/mcu-profiles.md`). The `jancar-jc-8227l` profile covers the JCCM10, JCCM20 and JCMM30 MCUs of AC8227L boards and is marked untested on a head unit. Its serial entry reads `/dev/ttyS1` at 115200 baud, while the JCAC10003 OD9 firmware uses `/dev/ttyMT0` at 115200 baud for the MCU link (`init.jancar.rc` hands `ttyMT0` and `ttyMT3` to the `system` user). **[JC]** Adjust `port` in an exported copy of the profile before using it on an OD9.

### Using their code

Each repository carries its own licence (listed in the table where the repository has one); the other repositories have no licence file, so confirm the terms before copying code from them into your own tree.

## Credits

These pages and the code in this repository build on the sources below. Each entry says what was taken from it.

### Forums and firmware archives

- **4pda** topic 1080009, the JCAC10003 FAQ, gave the harness pinout and wiring notes, the SP Flash region map, the test-point and BROM method, the `AutoUpdate`, `ATCUPG` and `RecoveryUpdate` details, and the TWRP and root notes, and topic 1033789 gave discussion, firmware and TWRP. 4pda sits behind a human check.
- **XDA Forums**: the main JCAC10003 thread [4487887](https://xdaforums.com/t/4487887/) (pages 23, 24, 30, 33, 38), with the Deepcuts packages, a forum member's V1.1.30R5 packages with CarPlay and Android Auto switched on ([Firmware builds](software/firmware-builds.md)), and an owner's confirmation of V1.1.30R5 on an OD9, and the threads [4499311](https://xdaforums.com/t/4499311/), [4630349](https://xdaforums.com/t/4630349/), [4749378](https://xdaforums.com/t/4749378/), [4757342](https://xdaforums.com/t/4757342/), [4770366](https://xdaforums.com/t/4770366/) and [4783389](https://xdaforums.com/t/4783389/) for builds and backups.
- **forum.hardware.fr** autoradio thread: the V1.1.71R7 report and the V1.1.80R6 package link.
- **firmwaredrive.com** (V1.1.30R5, `https://firmwaredrive.com/files/125693`), **gsmfixzone.com** (V1.0.71R5), [dumps.tadiphone.dev](https://dumps.tadiphone.dev/dumps/alps/8227l_demo) (V1.0.97R3 system dump) and the **avtolos.ru** JCAC10003 knowledge base: firmware packages and dumps listed in [Firmware builds](software/firmware-builds.md#downloads).
- The GitHub projects in the table above: the MCU profile and serial notes from LibreHU, the factory-menu codes reported in cardebloat, the GSI report in ac8227l-headunit, and the access-code comparison in android-headunit-re.

### Hardware

- [CH Lancer: Stereo](https://jaws.tips/cars/lancer/stereo.html) on **jaws.tips**: another owner's OD9 teardown. Its photos and text are the source of the board labels, markings and sizes in [Parts for repair and upgrades](hardware/parts.md), and of the YD7388S amplifier, the 0.5 A bench current and the supplied camera on the hardware, sound and reverse camera pages.
- The CSDN article [芯维尔 CN3903C 4.5-36V/3A 500kHz同步降压转换器 ESOP8 技术解析](https://blog.csdn.net/g2766487515/article/details/164096027) ("technical analysis of the Chipnet CN3903C"): the values of the buck converter and the parts around it.
- [Dongguan Haoyi Electronic Technology](http://www.haoyidg.com/index.asp): the LFMZ capacitor brand and its TE series table.
- The amplifier, buck converter and inductor datasheets linked in [Parts for repair and upgrades](hardware/parts.md), and Panasonic's catalogue of FS series capacitors.

### Software and keys

- **Android Open Source Project**: the public test and platform keys that the firmware is signed with ([Signing keys](software/keys-and-passwords.md#signing-keys)), and the `services.jar` code that `recipes/debloat-optimize/services.diff` patches (Apache-2.0).
- [smali/baksmali](https://github.com/JesusFreke/smali) 2.5.2: deodexing and reassembling the vendor and framework code in the recipes.
- [jadx](https://github.com/skylot/jadx), [vmlinux-to-elf](https://github.com/marin-m/vmlinux-to-elf) and [mtkclient](https://github.com/bkerler/mtkclient): decompiling the vendor apps, recovering kernel symbols, and the BROM read-back route.
- Material Design icons (Google, Apache-2.0) and [Pictogrammers](https://pictogrammers.com/) Material Design Icons (Apache-2.0): the icons in the DSP app.
- foobar2000's Noise Sharpening DSP (`foo_dsp_delta`): the formula behind the DSP app's Air effect.

### Sound research and data

- The chip datasheets cited in [Audio](hardware/audio.md): SGS-Thomson TDA7313, Princeton PT2313L and Titan Micro TM2313.
- The University of Surrey "Multi-Angle, Multi-Distance Microphone Impulse Response Dataset" ([Zenodo 4633508](https://zenodo.org/records/4633508), CC BY 4.0; Franco et al., J. Audio Eng. Soc. 70(10), 2022): the SM58 and SM57 response curves of the DSP app.
- Shure's published user guides: the SM58, SM7B, MV7 and MV7+ response charts read into built-in curves.
- The listening research behind the DSP presets: Olive, Welti and McMullin (AES Convention 135, 2013), Olive and Welti (2009), Toole (J. Audio Eng. Soc. 63(7/8), 2015), Møller (Brüel & Kjær application note 17-197, 1974) and ISO 226:2003 ([Presets](modifications/dsp/index.md#presets)).
- [Room EQ Wizard](https://www.roomeqwizard.com/): the microphone calibration file format the DSP app reads.
