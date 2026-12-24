---
description: "Hardware of the Navifly OD9 and other Jancar JCAC10003 head units - AutoChips AC8227L (MediaTek MT8127) SoC, JAC_8229 mainboard, chips, MCU and block diagram."
---

# Hardware overview

This page is for developers who need to know what is on the board before they port, patch or probe it. The OD9 is a [JCAC10003](../start/glossary.md#jcac10003) head unit built by Jancar around the AutoChips AC8227L SoC, a rebadged MediaTek MT8127, and Mekede and Podofo sell the same board. The page covers the unit as sold, the SoC, the [`JAC_8229`](../start/glossary.md#jac_8229) mainboard and the chips its firmware supports, and the [MCU](../start/glossary.md#mcu) that handles power and vehicle signals. The part numbers and packages for repairs are in [Parts for repair and upgrades](parts.md), the rear connectors are in [Rear connectors and wiring](wiring.md), and the ways in for debugging and dumping are in [Connecting to and dumping the unit](../guides/dumping.md).

The [index](../index.md) names the tested OD9 and the builds it ran. A **[JC]** fact holds for an OD9 unless your board revision differs.

## Block diagram

The vehicle harness feeds the MCU, which handles power and the car's signals and reports to the SoC over a serial link, and everything else hangs off the SoC. Each block has a detailed diagram where it is described:

- **MCU and harness signals**: [MCU](#mcu)
- **Display and touch**: [Panel link](display.md#panel-link)
- **Audio**: [Signal path](audio.md#signal-path)
- **Radio and wireless**: [Combo chip and driver](radio.md#combo-chip-and-driver)
- **Camera, CAN box and USB**: [A/V, camera and USB](wiring.md#av-camera-and-usb)

```mermaid
flowchart TB
    HARN["Vehicle harness<br/>12 V, ACC, lights, reverse, keys"]
    MCU["MCU<br/>power and vehicle signals"]
    SOC["SoC: AC8227L<br/>4× Cortex-A7, about 1 GiB RAM, eMMC"]
    DISP["Display and touch"]
    AUD["Audio"]
    RAD["Radio and wireless"]
    PERI["Camera, CAN box, USB"]
    HARN --> MCU
    MCU -->|serial| SOC
    SOC --> DISP
    SOC --> AUD
    SOC --> RAD
    SOC --> PERI
```

## The unit as sold

- The unit is a 1-DIN chassis with a 6.86-inch capacitive touchscreen of **1280×480** pixels. **[OD9]** The touch controller's firmware names the panel maker as **BOE** (JD9261T, `PANEL_MAKER: BOE`, `PANEL_VER: 01`). **[OD9]**
- The firmware holds no panel part number, because LK and the kernel drive the panel over MIPI DSI with timing from `METAZONE`; [Display](display.md) has the link, the timing entries and the refresh rate. **[OD9]** The part number has to be read from the panel's label or flex cable.
- The firmware also ships touch-calibration profiles for 1024×768, 1280×720 and 1600×600, so the same software covers several panel sizes. **[JC]**
- The feature list is wireless CarPlay and Android Auto, Bluetooth, FM/AM radio, steering-wheel control, AUX, a reverse-camera input, two USB ports, GPS and Wi-Fi. **[OD9]**
- Listings state 2 GB RAM, 32 GB storage and "Android 13" or "Android 15". The unit has about 1 GiB of RAM and runs Android 8.1, and the displayed values come from a config file ([Software overview](../software/overview.md)). **[OD9]**
- Navifly, **Mekede** and **Podofo** sell the same or near-identical hardware and share its firmware. **[OD9]**

## SoC: AutoChips AC8227L

- The AC8227L is a rebadged **MediaTek MT8127**: the device tree uses `mediatek,ac8227l-*` names, and the properties read `ro.board.platform=ac8227l` and `ro.mediatek.platform=AC8227L`. **[JC]**
- It has four ARM **Cortex-A7** cores (ARMv7, 32-bit) and an ARM **Mali-450 MP4** GPU on a 28 nm process, and it is AEC-Q100 automotive grade. **[AC]**
- The maximum clock is **1.3 GHz** per core. During boot the `interactive` governor holds all four cores at that maximum, the SoC reads about 45 °C, and nothing throttles, so the boot is CPU-bound; [Boot time](../software/boot-time.md) has the figures and the builds they were taken on. **[OD9]**
- The PMIC is an **MT6323**. **[AC]** An on-die ARM9 coprocessor has its own partition (`ARM2`, image `arm2.bin`). **[JC]**
- Download and recovery mode is **MediaTek [BROM](../start/glossary.md#brom)**, and [mtkclient](https://github.com/bkerler/mtkclient) reports hw code **0x8127** ([Writing partitions back and recovering through BROM](../guides/recovering.md)). **[AC]**

## Mainboard

- The board family is **`JAC_8229`**, in revisions **B1 / B2 / C1 / C2** and an `E2` camera variant. **[JC]** The [photographed OD9 board](parts.md) is marked `JAC_8229C2_VER_0.6`. **[OD9]**
- The ODM, the company that designed and built the board, is **Jancar** ("JC"): the apps are `com.jancar.*`, init is `/vendor/etc/init/init.jancar.rc`, and the config lives in `/jancar/`. **[JC]** The V1.1.80R6 package kernel was built by `jac0416@jacxp` and the tested OD9's own kernel by `xiezhenhua@jac` ([Kernels and touch drivers](../software/overview.md#kernels-and-touch-drivers)). **[OD9]**
- Reports for JCAC10003 units give the SoC's silkscreen mark as **AC8227LTVA**, and the eMMC as a **Samsung KLMBG2JETD-B041** or a **Foresee NCEMBSF-32** depending on the batch. **[?]**
- RAM is about 1 GiB whatever the listing states. **[AC]**
- The eMMC size varies by batch: 16, 32 and 64 GB units have been seen, and the tested OD9 has a 64 GB part: `mmcblk0` is 61063168 KiB, of which `userdata` takes 55.4 GiB. **[OD9]**
- The eMMC boot areas, the partition table and how it matches the V1.1.80R6 scatter file are in [Partitions and boot chain](../software/partitions-and-boot.md).

### Chips referenced by the JCAC10003 firmware (V1.1.80R6)

The table is read from the device tree, the vendor firmware blobs, `odmdtbo.img` and the config and radio files, and a given board populates a subset. **[JC]** The notes under the table give what the tested OD9 showed for each row.

| Function | Parts | Evidence |
|---|---|---|
| Audio power amp | TDA7388 or the pin-compatible [YD7388S](parts.md#amplifier) | marking on the [photographed OD9 board](parts.md); `ro.need.b.plus` |
| Sound processor | TM2313; other boards use a BD37534, an AK7604 or NXP parts | I²C trace; `odmdtbo.img`; `ivi-config.ini` sections `Audio_D1_2313`, `Audio_D1_NXP` |
| FM/AM tuner | NXP6686 or NXP6856 (TEF668x family), or SAA7708L | `ivi-radio-cfg.ini` sections `Radio_NXP6686_12MHZ`, `Radio_NXP6856_12MHZ`, `Radio_SAA7708L` |
| Wi-Fi, Bluetooth, GPS and FM combo | MediaTek [CONSYS](../start/glossary.md#consys) | `vendor/firmware/`; `/vendor/lib/modules/` |
| Capacitive touch | Jadard JD9261T; other panels use gt9xx (GT928), AXS15260, fts or synaptics | `/proc/jadard_touch/debug` |
| Apple MFi authentication coprocessor | device version 5 | `iapd` start-up log |
| Panel link | MIPI DSI, 4 lanes, video mode | DSI registers via `/sys/kernel/debug/mtkfb` |
| Camera decoder (reverse, AHD) | TP9950 or TP9951 (AHD and CVBS) | DTB `ac8227l-backcar`, `camera_hw` |

- **Sound processor.** On the tested OD9 the chip sits on I²C bus 3 at `0x44`: the stock service's writes go there and are acknowledged. **[OD9]** It is identified as a TM2313 from the firmware, the command trace and the package. **[?]** The device tree also lists `bd37534@40` and `audio@44` on bus 1; neither has a driver bound and the firmware never writes to them. **[OD9]** The firmware carries drivers for the other boards' chips. **[JC]** [Sound processor](audio.md) has the identification.
- **Tuner.** The config holds seek thresholds for each of the three parts. **[JC]** Which one the tested OD9 carries has not been read from the board. **[?]**
- **Combo chip.** The blobs are `WIFI_RAM_CODE_8127`, `ROMv2_patch_1_*_hdr.bin`, `mt6627_fm_*` and `WMT_SOC.cfg`. The Wi-Fi radio is dual-band: the unit scans 2.4 GHz and 5 GHz channels (5180, 5200 and 5745 MHz seen), and its driver `wlan_drv_gen2` carries 5 GHz calibration and DFS code, so the part is not the 2.4 GHz-only MT6627 that the FM firmware is named after. The exact part number is not identified; `wmt_drv` supports the MT6620, MT6625, MT6628, MT6630 and MT6632. **[OD9]** [Wi-Fi, Bluetooth, GPS and FM radio](radio.md) has the driver and the interfaces.
- **Touch.** The JD9261T of the tested OD9 (BOE panel, touch firmware `0x6600`) answers on I²C bus 2 at `0x68`. **[OD9]** The device tree describes it as `cap_touch@5d` with reset on EINT17 and the interrupt on EINT21. It needs the `jadard_tp2` driver, which the V1.1.80R6 kernel lacks, so the tested OD9 keeps its own kernel ([Kernels and touch drivers](../software/overview.md#kernels-and-touch-drivers)).
- **MFi coprocessor.** It answers on I²C bus 3 at `0x11`. **[OD9]** [Apple authentication (MFi)](../software/projection.md#apple-authentication-mfi) describes its use.
- **Panel link.** The tested OD9 uses MIPI DSI. **[OD9]** The SoC also has DPI, LVDS and HDMI blocks, and the device tree names the display node `ac8227l-disp-lvds` ([Display](display.md)).
- **Camera.** No camera is fitted to the tested OD9, and the camera services (`camerahalserver`, `camhal3lite`, `backcar_daemon`, `com.autochips.backcarapp`) still start at every boot. **[OD9]**

## MCU

A separate MCU (vehicle and power co-processor) on the board handles ignition (ACC), illumination, reverse, brake, steering-wheel keys, the panel LEDs and knob and the power sequence, and it talks to the SoC over a UART. **[JC]**

```mermaid
flowchart TB
    PWR["B+ A16 · ACC A13 · GND A15"]
    SIG["Lights A14 · reverse A11"]
    KEYS["Steering-wheel keys<br/>KEY1 A9 · KEY2 A12"]
    MCU["MCU (JCMM30 on OD9 units)<br/>power sequence, panel LEDs, knob"]
    SOC["SoC: AC8227L"]
    PWR --> MCU
    SIG --> MCU
    KEYS --> MCU
    MCU -->|"UART /dev/ttyMT0, 115200 baud"| SOC
```

- The serial link is **`/dev/ttyMT0`** at 115200 baud; `init.jancar.rc` hands `ttyMT0` and `ttyMT3` to the `system` user. **[JC]** The notes of [LibreHU](../related-projects.md#librehu-service-and-the-od9), an open replacement for the vendor service, cite `/dev/ttyS1` for a different board revision. **[JC]**
- The LibreHU MCU profile gives the frame format as `EE FA LEN CMD data… CS`, where CS is an 8-bit sum. **[JC]**
- The MCU firmware families are **JCCM10** and **JCCM20** (8051 cores), **JCMM30** (Cortex-M, application at `0x08001000`) and **JCST_8229E2_8T7** (HK32C030C8T7). **[JC]** That the JCMM30 part is an MM32 is inferred. **[?]** OD9 units ship **JCMM30**. **[JC]** The four images ship in the V1.1.80R6 package ([Firmware builds](../software/firmware-builds.md#downloads)); where they sit and how one is flashed is in [MCU firmware](../software/update-mechanism.md#mcu-firmware).
- Reports for JCAC10003 units say that JCCM10 and JCCM20 receive no further updates and only JCMM30 gets new MCU firmware, and that JCCM20 and JCMM30 boards are **not interchangeable**. **[?]**
