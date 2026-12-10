# JCAC10003 firmware: versions, downloads and applicability

This document decodes the JCAC10003 version string, lists the known builds and where to download them, and explains which images fit which unit. Firmware is not interchangeable between ODMs or even between touch-controller and MCU variants of the same ODM, so identify your unit with the checklist below before you flash anything from this list.

Confidence tags: **[OD9]** confirmed on an OD9 (including what the tested unit showed), **[JC]** from JCAC10003 firmware or dumps, **[AC]** general AC8227L, **[?]** unverified.

## Version-string decode

```
JCAC10003 - OC2 - V1.1.64R5 - 250520_0757 - AC-CO
   |          |        |           |           |
   |          |        |           |           └─ customer/config suffix (AA, AA0, AC0,
   |          |        |           |              AA-C0, AC-C0, JA0-OH …); "AC-CO" is
   |          |        |           |              almost certainly "AC-C0" (zero).
   |          |        |           └─ build date_time: 2025-05-20 07:57
   |          |        └─ firmware version V1.1.64, release R5
   |          └─ product/customer line code (OC2; older AO3 seen)
   └─ Jancar AutoChips platform/project id (also written JAC10003)
```

`ro.product.version=JCAC10003-OC2-20412011210` is constant across builds and is not a date. The tested OD9 runs `V1.1.64R5-250520_0757` (May 2025).

## Known builds

Confirmed on JCAC10003-OC2 unless noted. The real OS is Android 8.1 with kernel 3.18.79 in every build; the label column is the cosmetic Android version the build reports.

| Build | Date | Label | MCU | Notes / source |
|---|---|---|---|---|
| V1.0.04R4 / R7 | 2021-11 | — | — | XDA [4499311](https://xdaforums.com/t/4499311/) |
| V1.0.08R5 | 2022-02 | 10 | — | carplay-flashrom device-info |
| V1.0.33B7 | 2021-08 | — | — | twrpdtgen device tree |
| V1.0.50R0 | 2022-11 | — | — | XDA [4630349](https://xdaforums.com/t/4630349/) |
| V1.0.62R7 | 2023-02 | — | — | |
| V1.0.71R5 | 2023-04 | 11 | JCCM20 | gsmfixzone (965 MB), drive2 |
| V1.0.90R9 | 2023-09 | — | — | |
| V1.0.97R3 | 2023-10 | 12/13 | JCMM30 | system dump at tadiphone; XDA [4749378](https://xdaforums.com/t/4749378/) |
| V1.1.30R5 | 2024-07 | 13 | JCMM30-0-2024.06.09 | owner-confirmed on a NaviFly OD9 (XDA p38); firmwaredrive 1.16 GB |
| V1.1.64R5 | 2025-05 | 12 | — | the build on the tested OD9; not found online |
| V1.1.71R7 | 2025-07 | 15 | — | hardware.fr thread |
| V1.1.80R6 | 2025-11 | 15 | JCMM30 | newest found; reference files in `reference/firmware/V1.1.80R6/`. Its kernel lacks the JD9261T touch driver (see [updating.md](updating.md)) |

MCU strings seen: `JCMM30-0-2024.01.11`, `…2024.04.13`, `…2024.06.09_23:12`; `JCCM20-0-2022.11.30`.

No official changelogs exist. Reported differences between builds are Android Auto and CarPlay fixes, UI changes and bumped cosmetic version labels, not OS upgrades.

## Identify your unit first

Collect these facts before you choose a package. Every one of them can make an otherwise matching image unusable on your unit.

- **Version string.** Settings shows the full string. The prefix must be `JCAC10003-…`; a different platform id means a different ODM (see the next section).
- **MCU string.** Settings also shows the MCU version, for example `JCMM30-…`. The package must carry an image for your MCU family, and `JCMM20` and `JCMM30` boards are not interchangeable. **[JC]**
- **Touch controller.** With ADB root, `adb shell su 0 cat /proc/jadard_touch/debug` prints an `IC ID` line when a Jadard driver has bound (the OD9 prints `JD9261T`). `adb shell getevent -i` lists the input devices by name and works for any controller.
- **Panel resolution.** The OD9 panel is 1280×480; the firmware also ships profiles for 1024×768, 1280×720 and 1600×600. Panel timing lives in `METAZONE` and the LK splash in `LOGO`. See [hardware.md](hardware.md).
- **Audio IC.** The engineering menu "Audio IC" switch shows which processor is set (BD37534, TM2313 or an NXP part); `ivi-config.ini` carries a matching `[Audio_*]` section.
- **Product device.** `adb shell getprop ro.product.device` returns `8227L_demo` on every 8227L_demo build, so it does not tell ODMs apart.

Then check the kernel of the package you want against your touch IC:

```bash
tools/ota/kernel_has.py <boot.img> jd9261t     # replace jd9261t with your touch IC
```

A zero count means that kernel has no driver for your controller, and the package needs your own `BOOTIMG` kept (see [updating.md](updating.md)).

## Downloads

| Build | Source | sha256 | MCU images included | Kernel touch drivers | Verdict for a 1280×480 JD9261T OD9 |
|---|---|---|---|---|---|
| V1.1.80R6-251118_0756 (`8227-961车扬软件-20251118-AutoUpdate.zip`, 1,164,365,292 B) | [Mega](https://mega.nz/file/lQ43lAbC#X3UpZOq-CdliRh5LHv6lZfiy1RTT1Bysy_fo9gNClLM), posted in the forum.hardware.fr autoradio thread | `45e7e55ed4edca99612d8a6835dd029ce2debff02b9c102cf3f4aff8a6aeb164` | JCCM10, JCCM20, JCMM30, JCST_8229E2_8T7 | `jadard_tp` (JD9366T only), gt9xx, fts, synaptics | `system` and `vendor` are usable. Keep your own `BOOTIMG` and `LOGO` if your touch IC is the JD9261T: the kernel has no driver for it, and its LOGO draws the LK splash garbled and rotated on 1280×480. **[OD9]** |
| V1.1.30R5-240718 "Deepcuts" (`deepcuts-20240718.rar`, 1,150,719,665 B) | [Google Drive](https://drive.google.com/file/d/1YQsKxSb5RhsOLbq6dF3RQeeWMwQOhFfk/view) (id `1YQsKxSb5RhsOLbq6dF3RQeeWMwQOhFfk`), XDA thread [4487887](https://xdaforums.com/t/4487887/) p30 | `773c3c366d3319fb650d60f2f0da68205c955503cc35072080e01d13d7f68147` | JCCM20 only | not checked | Unverified. Run the checklist above on its kernel and LOGO first, and never apply its MCU image to a JCMM30 unit. **[?]** |
| V1.0.97R3-231023_1114 (system dump) | [dumps.tadiphone.dev/dumps/alps/8227l_demo](https://dumps.tadiphone.dev/dumps/alps/8227l_demo), branch `JCAC10003-OC2-V1.0.97R3-231023_1114` | — | — | not checked | A dump of the partitions, not an installable package. Useful as a reference tree. |
| V1.1.30R5 | [firmwaredrive.com/files/125693](https://firmwaredrive.com/files/125693) (free login), 1.16 GB; backups in XDA threads [4783389](https://xdaforums.com/t/4783389/) and [4770366](https://xdaforums.com/t/4770366/) | — | — | not checked | Unverified. Run the checklist. **[?]** |
| V1.0.71R5 | [gsmfixzone.com](https://gsmfixzone.com/index.php?a=downloads&b=file&id=4626), 965 MB | — | JCCM20 | not checked | Unverified. Run the checklist. **[?]** |
| V1.0.97R3 package | sharifofuganda.com (file id 2666, RAR); XDA [4749378](https://xdaforums.com/t/4749378/) and [4757342](https://xdaforums.com/t/4757342/) (Google Drive) | — | — | not checked | Unverified. Run the checklist. **[?]** |
| Various (flash-stick firmware, SP Flash service firmware, drivers) | avtolos.ru JCAC10003 knowledge base (cloud.mail.ru links) | — | — | not checked | Unverified. Run the checklist. **[?]** |
| Deepcuts "AA + CarPlay" `AutoUpdate` packages | XDA thread [4487887](https://xdaforums.com/t/4487887/), pages 23, 24, 30 and 33 | — | — | not checked | Unverified. Run the checklist. **[?]** |

The 23 Oct 2023 Deepcuts package (Google Drive id `18pmGw60ZSqR3z4fRLfRPdlTrMrx5QOCK`, XDA p23) has been removed from Drive and cannot be downloaded.

XDA (`xdaforums.com`) refuses automated downloads but loads in a browser. 4pda attachments (TWRP images, `ATCUPG+TWRP.zip`, `config.zip`, dump PDFs) and the firmwaredrive package need a free account.

The `ivi-*.ini` configuration inside every package is the same format, so the files in `reference/firmware/V1.1.80R6/config/` serve as a reference for any build. The four MCU images of V1.1.80R6 are not published in this repository; take them from the package (`vendor/data/mcu/<family>/jacmcu.bin` inside `update.img`, or `AutoUpdate/mcu/`).

## Why not other ODMs' images

The SoC is shared by many Chinese head-unit brands, and their images look interchangeable because they carry the same Android 8.1 base. Do not flash images from XY, Junsun, YT, FF5000, B100 or CVD units onto a JCAC10003 board. The Allwinner F133 units sold under the name "OD9" are a different SoC altogether and their firmware cannot run here.

Each of these differs between ODMs, and a wrong image gets the wrong version of all of them:

- **MCU and serial protocol.** The vehicle/power MCU speaks an ODM-specific protocol over `/dev/ttyMT0`; the service layer (`com.jancar.services`) of another ODM does not talk to it, so ACC, reverse, steering-wheel keys and illumination stop working.
- **Board wiring.** GPIO assignments, the audio IC, the amplifier control and the tuner differ per board, and the device tree (`ODMDTBO`) and the kernel carry them.
- **Panel timing.** `METAZONE` and the `LOGO` partition hold timing and splash for one panel, and a mismatch gives a blank, garbled or rotated screen.
- **Kernel drivers.** Touch and display drivers are compiled in per build. A kernel without your touch IC leaves the screen unresponsive.
- **Bootloader and partition layout.** LK, the preloader and the partition table must line up with the eMMC layout.

Recovery does not stop you. The package gate in `updater-script` is `ro.product.device == "8227L_demo"`, which every 8227L_demo build satisfies, so the recovery installs a wrong image without verification. The outcomes range from no touch or no sound, through a garbled or blank screen and an "MCU does not match the system" message, up to a hard brick when the preloader is overwritten. A brick of that kind is recoverable only through BROM with SP Flash Tool (see [dumping.md](dumping.md)).

## Deepcuts: what the package changes

The Deepcuts package enables Android Auto and CarPlay on units that ship with the phone link set to the Tmax stack. Its `system/update.img` is a full block OTA carrying the stock `V1.1.30R5-240718_1125` build (metadata `post-display-id`), so the base OS is unmodified stock. The stock factory config ships inside that image at `/system/etc/ivi-*.ini`, and the changes live in the overlay `config/iviconfig.zip` (ZipCrypto, password `jancar`) that the `AutoUpdate` installer writes on top. Diffing the overlay against `/system/etc` of the same version gives the exact change set. **[JC]**

The whole AA/CarPlay enablement is one line in `ivi-customer.ini`:

```
InterconnectAPP = 0  →  4
# 0/1=钛马星(Tmax)  2=亿联(EasyConn)  3=SpeedPlay(CarPlay+Auto)  4=ATC-CarPlay+Auto  5=ATC-Auto  6=4+0  7=4+2
```

Stock selects Tmax (`0`) and Deepcuts selects the ATC stack (`4`). Everything that value activates already ships in stock V1.1.30R5 and in the Oct-2023 V1.0.97R3 dump: `CarplayService.apk`, `ivi-AndroidAuto.apk`, `AtciService.apk`, `AtcLocationService.apk`, `libCarPlayHID.so`, `libcarplay_*.so` and `/system/etc/carplay/`. No APK is added and no system file changes, and the auto-connect flags `CarplayAutomaticConnection` and `AndroidAutoAutomaticConnection` were already `true` in stock. Enabling AA/CarPlay therefore needs `InterconnectAPP=4` in the live config (engineering menu, or editing the file over ADB), with no reflash and no new app. The tested OD9 already has `InterconnectAPP=6`, which includes the ATC stack; see [projection.md](projection.md).

The rest of the config diff is the author's personal and regional setup, which you should not copy blindly:

- radio `Location` set to Europe/US (stock `0` = Asia) and `NeedRds=true`;
- `DefaultTimeZone=Europe/Bucharest` and Bluetooth name `Car` (stock shipped `Toyota`);
- brightness, volume and loudness tweaks;
- `HttpIp` blanked (stock `47.107.34.247`), which disables the Jancar OTA so the mod is not overwritten;
- a bundled `ui/ivi-canbus.apk` overlay and a JCCM20 `jacmcu.bin`.

One point is unverified: clean stock V1.1.30R5 is not archived, so the system partition was not byte-diffed against it. The build identity and the fact that every edit sits in the external overlay both indicate untouched stock, and a byte diff would confirm it. **[?]**

The analysis files are in `reference/firmware/V1.1.30R5-deepcuts/`:

- `deepcuts/` holds the four overlay config files from `iviconfig.zip`, and `stock/` holds the same four from the package's own `/system/etc`;
- `config.diff` is the unified diff from stock to Deepcuts;
- `system-apps.txt` lists the APKs in the V1.1.30R5 system partition;
- `updater-script` and `ota-metadata` are the OTA's own install script and metadata;
- `README.md` describes the package layout.

## Sources

- XDA Forums: main JCAC10003 thread [4487887](https://xdaforums.com/t/4487887/) (pages 23, 24, 30, 33, 38); posts and threads [4499311](https://xdaforums.com/t/4499311/), [4630349](https://xdaforums.com/t/4630349/), [4749378](https://xdaforums.com/t/4749378/), [4757342](https://xdaforums.com/t/4757342/), [4770366](https://xdaforums.com/t/4770366/) and [4783389](https://xdaforums.com/t/4783389/).
- 4pda: topic 1080009 (the JCAC10003 FAQ: harness pinout, SP Flash region map, test-point method, `AutoUpdate`/`ATCUPG` details, TWRP and root notes) and topic 1033789 (discussion, firmware and TWRP). 4pda sits behind a human check.
- firmwaredrive.com: V1.1.30R5 (`https://firmwaredrive.com/files/125693`).
- gsmfixzone.com: V1.0.71R5.
- dumps.tadiphone.dev: V1.0.97R3 system dump.
- forum.hardware.fr autoradio thread: V1.1.71R7 report and the V1.1.80R6 Mega link.
- avtolos.ru: JCAC10003 knowledge base.
- GitHub reverse-engineering repositories: carplay-flashrom, LibreHU (kernel attempt and service), twrpdtgen device tree, Laucher_8227L_JCAC10003, cardebloat, android-headunit-re and ac8227l-headunit; see [related-projects.md](related-projects.md).
