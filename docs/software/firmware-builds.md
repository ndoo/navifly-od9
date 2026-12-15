---
description: "Navifly OD9 and JCAC10003 firmware downloads with checksums, the version-string decode, known builds, which images fit which unit, and what the Deepcuts Android Auto / CarPlay package changes."
---

# Firmware builds and downloads

This page is for developers and for owners comparing firmware packages. It decodes the [JCAC10003](../start/glossary.md#jcac10003) version string, lists the known builds and where to download them with their checksums, and says which images fit a 1280×480 OD9 with the JD9261T touch controller, with verdicts taken on the tested OD9. It ends with what the Deepcuts package, a community build that turns on Android Auto and CarPlay, changes.

Firmware is not interchangeable between manufacturers (ODMs), or even between the touch-controller and MCU variants of one manufacturer's board, so the checks in [Identify your unit](../start/identify.md) and [Before you flash](../start/before-you-flash.md) come before flashing anything from this list.

## Version-string decode

```text
JCAC10003 - OC2 - V1.1.64R5 - 250520_0757 - AC-CO
   |          |        |           |           |
   |          |        |           |           └─ customer/config suffix (AA, AA0, AC0,
   |          |        |           |              AA-C0, AC-C0, JA0-OH …)
   |          |        |           └─ build date_time: 2025-05-20 07:57
   |          |        └─ firmware version V1.1.64, release R5
   |          └─ product/customer line code (OC2; older AO3 seen)
   └─ Jancar AutoChips platform/project id (also written JAC10003)
```

The suffix `AC-CO` in this example differs from the listed `AC-C0` only in its last character; whether it is the same suffix written with a letter O is not established. **[?]** `ro.product.version=JCAC10003-OC2-20412011210` is the same in every build and is not a date. **[JC]** The tested OD9 shipped with `V1.1.64R5-250520_0757`, built in May 2025. **[OD9]**

## Known builds

The builds below are reported for JCAC10003-OC2 units, in date order. **[JC]** The OS is Android 8.1 with kernel 3.18.79 in every build, and the label column is the Android version the build displays ([Software overview](overview.md#os-identity-and-the-displayed-labels)).

| Build | Date | Label | MCU | Notes / source |
|---|---|---|---|---|
| V1.0.33B7 | 2021-08 | — | — | twrpdtgen device tree |
| V1.0.04R4 / R7 | 2021-11 | — | — | XDA thread [4499311](https://xdaforums.com/t/4499311/) |
| V1.0.08R5 | 2022-02 | 10 | — | carplay-flashrom device-info |
| V1.0.50R0 | 2022-11 | — | — | XDA thread [4630349](https://xdaforums.com/t/4630349/) |
| V1.0.62R7 | 2023-02 | — | — | |
| V1.0.71R5 | 2023-04 | 11 | JCCM20 | gsmfixzone (965 MB), drive2 |
| V1.0.90R9 | 2023-09 | — | — | |
| V1.0.97R3 | 2023-10 | 12/13 | JCMM30 | system dump at tadiphone; XDA thread [4749378](https://xdaforums.com/t/4749378/) |
| V1.1.30R5 | 2024-07 | 13 | JCMM30-0-2024.06.09 | confirmed by an owner on a Navifly OD9 in an XDA post (page 38 of its thread); firmwaredrive, 1.16 GB |
| V1.1.64R5 | 2025-05 | 12 | — | the build the tested OD9 shipped with; no download is known |
| V1.1.71R7 | 2025-07 | 15 | — | forum.hardware.fr autoradio thread |
| V1.1.80R6 | 2025-11 | 15 | JCMM30 | reference files in `reference/firmware/V1.1.80R6/`. Its kernel lacks the JD9261T touch driver ([Kernels and touch drivers](overview.md#kernels-and-touch-drivers)) |

The MCU strings seen are `JCMM30-0-2024.01.11`, `JCMM30-0-2024.04.13`, `JCMM30-0-2024.06.09_23:12` and `JCCM20-0-2022.11.30`. **[JC]**

The vendor publishes no changelogs. The differences owners report between builds are Android Auto and CarPlay fixes, UI changes and higher displayed version labels, with the same OS underneath. **[JC]**

## Downloads

| Build | Source | sha256 | MCU images included | Kernel touch drivers | Verdict for a 1280×480 JD9261T OD9 |
|---|---|---|---|---|---|
| V1.1.80R6-251118_0756 (`8227-961车扬软件-20251118-AutoUpdate.zip`, 1,164,365,292 B) | [Mega](https://mega.nz/file/lQ43lAbC#X3UpZOq-CdliRh5LHv6lZfiy1RTT1Bysy_fo9gNClLM), posted in the forum.hardware.fr autoradio thread | `45e7e55ed4edca99612d8a6835dd029ce2debff02b9c102cf3f4aff8a6aeb164` | JCCM10, JCCM20, JCMM30, JCST_8229E2_8T7 | `jadard_tp` (JD9366T only), gt9xx, fts, synaptics | `system` and `vendor` are usable. Keep your own `BOOTIMG` and `LOGO` if your touch IC is the JD9261T, because the package's kernel has no driver for it and its `LOGO` does not fit the 1280×480 panel ([Updating and rolling back](../guides/updating.md)). **[OD9]** |
| V1.1.30R5-240718 "Deepcuts" (`deepcuts-20240718.rar`, 1,150,719,665 B) | [Google Drive](https://drive.google.com/file/d/1YQsKxSb5RhsOLbq6dF3RQeeWMwQOhFfk/view) (id `1YQsKxSb5RhsOLbq6dF3RQeeWMwQOhFfk`), XDA thread [4487887](https://xdaforums.com/t/4487887/), page 30 | `773c3c366d3319fb650d60f2f0da68205c955503cc35072080e01d13d7f68147` | JCCM20 only | not checked | Unverified. Run the [identification checks](../start/identify.md) on its kernel and LOGO first, and keep its MCU image away from a JCMM30 unit. **[?]** |
| V1.0.97R3-231023_1114 (system dump) | [dumps.tadiphone.dev/dumps/alps/8227l_demo](https://dumps.tadiphone.dev/dumps/alps/8227l_demo), branch `JCAC10003-OC2-V1.0.97R3-231023_1114` | — | — | not checked | A dump of the partitions, which serves as a reference tree and cannot be installed. **[JC]** |
| V1.1.30R5 | [firmwaredrive.com/files/125693](https://firmwaredrive.com/files/125693) (free login), 1.16 GB; copies in XDA threads [4783389](https://xdaforums.com/t/4783389/) and [4770366](https://xdaforums.com/t/4770366/) | — | — | not checked | Unverified. Run the [identification checks](../start/identify.md). **[?]** |
| V1.0.71R5 | [gsmfixzone.com](https://gsmfixzone.com/index.php?a=downloads&b=file&id=4626), 965 MB | — | JCCM20 | not checked | Unverified. Run the [identification checks](../start/identify.md). **[?]** |
| V1.0.97R3 package | sharifofuganda.com (file id 2666, RAR); XDA threads [4749378](https://xdaforums.com/t/4749378/) and [4757342](https://xdaforums.com/t/4757342/) (Google Drive) | — | — | not checked | Unverified. Run the [identification checks](../start/identify.md). **[?]** |
| Various (flash-stick firmware, SP Flash service firmware, drivers) | avtolos.ru JCAC10003 knowledge base (cloud.mail.ru links) | — | — | not checked | Unverified. Run the [identification checks](../start/identify.md). **[?]** |
| Deepcuts "AA + CarPlay" `AutoUpdate` packages | XDA thread [4487887](https://xdaforums.com/t/4487887/), pages 23, 24, 30 and 33 | — | — | not checked | Unverified. Run the [identification checks](../start/identify.md). **[?]** |

The Deepcuts package dated 23 Oct 2023 (Google Drive id `18pmGw60ZSqR3z4fRLfRPdlTrMrx5QOCK`, page 23 of XDA thread [4487887](https://xdaforums.com/t/4487887/)) returns no file on Google Drive. **[JC]**

XDA (`xdaforums.com`) refuses automated downloads and loads in a browser. The 4pda attachments (TWRP images, `ATCUPG+TWRP.zip`, `config.zip`, dump PDFs) and the firmwaredrive package need a free account.

[Config files](config-files.md) describes the configuration inside every package from the V1.1.80R6 copies. The MCU images stay outside this repository, and [MCU firmware](update-mechanism.md#mcu-firmware) says where a package keeps them.

## Deepcuts: what the package changes

The Deepcuts package enables Android Auto and CarPlay on units that ship with the phone link set to Tmax, one of the mirroring stacks the firmware can select. Its `system/update.img` is a full block OTA carrying the stock `V1.1.30R5-240718_1125` build (metadata `post-display-id`), so the base OS is unmodified stock. The stock factory config ships inside that image at `/system/etc/ivi-*.ini`, and the changes live in the overlay `config/iviconfig.zip` (ZipCrypto, password `jancar`) that the `AutoUpdate` installer writes on top. Diffing the overlay against `/system/etc` of the same version gives the exact change set. **[JC]**

For projection the package changes one line in `ivi-customer.ini`:

```text
InterconnectAPP = 0  →  4
```

[CarPlay and Android Auto](projection.md#turning-carplay-and-android-auto-on) lists what each value selects.

Stock selects Tmax (`0`) and Deepcuts selects the ATC stack (`4`). Everything that value activates already ships in stock V1.1.30R5 and in the V1.0.97R3 dump of October 2023: `CarplayService.apk`, `ivi-AndroidAuto.apk`, `AtciService.apk`, `AtcLocationService.apk`, `libCarPlayHID.so`, `libcarplay_*.so` and `/system/etc/carplay/`. The package adds no projection app and changes no system file, and the auto-connect flags `CarplayAutomaticConnection` and `AndroidAutoAutomaticConnection` are already `true` in stock. Enabling Android Auto and CarPlay therefore needs `InterconnectAPP=4` in the live config, set in the factory settings or by editing the file over ADB, with no reflash and no new app. **[JC]** The tested OD9 has `InterconnectAPP=6`, which includes the ATC stack ([CarPlay and Android Auto](projection.md#which-stack-is-active)). **[OD9]**

The rest of the package is the author's personal and regional setup, which fits their car and region and needs checking against yours before you copy any of it: **[JC]**

- radio `Location` set to Europe/US (stock `0` = Asia) and `NeedRds=true`;
- `DefaultTimeZone=Europe/Bucharest` and Bluetooth name `Car` (stock shipped `Toyota`);
- brightness, volume and loudness tweaks;
- `HttpIp` blanked (stock `47.107.34.247`), which disables the Jancar app OTA so that it does not overwrite the change;
- a `ui/ivi-canbus.apk` that the installer puts over the stock CAN app, and a JCCM20 `jacmcu.bin`.

The system partition was not compared byte for byte with stock V1.1.30R5, because no clean copy of that build was available. The build identity and the placement of every edit in the external overlay both indicate untouched stock. **[?]**

The analysis files are in `reference/firmware/V1.1.30R5-deepcuts/`:

- `deepcuts/` holds the four overlay config files from `iviconfig.zip`, and `stock/` holds the same four from the package's own `/system/etc`;
- `config.diff` is the unified diff from stock to Deepcuts;
- `system-apps.txt` lists the APKs in the V1.1.30R5 system partition;
- `updater-script` and `ota-metadata` are the OTA's own install script and metadata;
- `README.md` describes the package layout.
