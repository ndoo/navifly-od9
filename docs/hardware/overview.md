---
description: "Hardware of the Navifly OD9 and other Jancar JCAC10003 head units - AutoChips AC8227L (MediaTek MT8127) SoC, JAC_8229 mainboard, chips, MCU and block diagram."
---

# Hardware overview

The OD9 is a [JCAC10003](../start/glossary.md#jcac10003) head unit built by Jancar around the AutoChips AC8227L SoC, a rebadged MediaTek MT8127, and Mekede and Podofo sell the same board. This page covers the unit as sold, the SoC, the [`JAC_8229`](../start/glossary.md#jac_8229) mainboard and the chips its firmware supports, and the [MCU](../start/glossary.md#mcu) that handles power and vehicle signals. The rear connectors and the wiring needed to bench-power a unit are in [Rear connectors and wiring](wiring.md), and the ways in for debugging and dumping are in [Connecting to and dumping the unit](../guides/dumping.md).

Tags as in [the index](../index.md#confidence-tags). The tested OD9 shipped with `V1.1.64R5` and runs V1.1.80R6 userspace on its own `V1.1.64R5` kernel and boot logo, so hardware readings taken before and after that update apply to the same board. **[JC]** facts hold for an OD9 unless your board revision differs.

## Block diagram

The vehicle harness feeds the MCU, which handles power and the car's signals and reports to the SoC over a serial link. Everything else hangs off the SoC. Each block has a detailed diagram where it is described:

- **MCU and harness signals**: [MCU](#mcu)
- **Display and touch**: [Panel link](display.md#panel-link)
- **Audio**: [Signal path](audio.md#signal-path)
- **Radio and wireless**: [Radio and driver](radio.md#radio-and-driver)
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

- 1-DIN, 6.86-inch capacitive touchscreen, **1280×480** glass. **[OD9]** The panel maker is **BOE**, as reported by the touch controller's firmware (JD9261T, `PANEL_MAKER: BOE`, `PANEL_VER: 01`). **[OD9]** The firmware has no panel part number: LK and the kernel drive it over MIPI DSI with timing from `METAZONE`; [Display](display.md) has the link, the timing entries and the refresh rate. **[OD9]** The part number has to be read from the panel's label or flex cable. (The firmware also ships touch-calibration profiles for 1024×768, 1280×720 and 1600×600, so the same software covers several panel sizes. **[JC]**)
- Wireless CarPlay + Android Auto, Bluetooth, FM/AM radio, steering-wheel control, AUX, reverse-camera input, 2× USB, GPS, Wi-Fi. **[OD9]**
- Marketed as 2 GB RAM / 32 GB storage, "Android 13" (older listings) or "Android 15" (current). The **real** figures are smaller and the Android version is faked — see [Software overview](../software/overview.md#os-identity-and-the-spoofing). **[OD9]**
- Brand note: Navifly, **Mekede** and **Podofo** sell the same or near-identical hardware; firmware is shared across them. **[OD9]**

## SoC: AutoChips AC8227L

- Rebadged **MediaTek MT8127**. The device tree is literally `mediatek,ac8227l-*` and `ro.board.platform=ac8227l`, `ro.mediatek.platform=AC8227L`. **[JC]**
- CPU: 4× ARM **Cortex-A7** (ARMv7, 32-bit). GPU: ARM **Mali-450 MP4**. 28 nm. AEC-Q100 automotive grade. **[AC]**
- Clock: the maximum is **1.3 GHz** per core. During boot the `interactive` governor holds all four cores at that maximum, the SoC reads about 45 °C, and nothing throttles. **[OD9]**
- A cold boot takes about 24–25 s on V1.1.80R6 and is CPU-bound; [Boot time](../software/boot-time.md) has the breakdown. **[OD9]**
- PMIC **MT6323**. **[AC]** An on-die ARM9 coprocessor is present and has its own partition (`ARM2`, image `arm2.bin`). **[JC]**
- Download and recovery mode is **MediaTek [BROM](../start/glossary.md#brom)**; [mtkclient](https://github.com/bkerler/mtkclient) reports hw code **0x8127** ([BROM and SP Flash Tool](../guides/dumping.md#brom-and-sp-flash-tool)). **[AC]**

## Mainboard

- Board family **`JAC_8229`**, revisions **B1 / B2 / C1 / C2** (and an `E2` camera variant). ODM is **Jancar** ("JC"): kernel built by `jac0416@jacxp`, apps are `com.jancar.*`, init is `/vendor/etc/init/init.jancar.rc`, config lives in `/jancar/`. **[JC]**
- SoC silkscreen mark reported as **AC8227LTVA**. **[JC/?]**
- eMMC: **Samsung KLMBG2JETD-B041** or **Foresee NCEMBSF-32** depending on batch. **[JC/?]**
- RAM is about 1 GiB regardless of the advertised figure. **[AC]** The eMMC size varies by batch: 16, 32 and 64 GB units have been seen. The tested OD9 has a 64 GB part: `mmcblk0` is 61063168 KiB, of which `userdata` takes 55.4 GiB. **[OD9]**
- The eMMC boot areas, the partition table and how it matches the V1.1.80R6 scatter file are in [Partitions and boot chain](../software/partitions-and-boot.md).

### Chips referenced by the JCAC10003 firmware (V1.1.80R6)

Read from the device tree, vendor firmware blobs, `odmdtbo.img` and the config/radio files. A given board populates a subset. **[JC]**

| Function | Part(s) | Evidence |
|---|---|---|
| Audio power amp | TDA7388 / YD7388S clone (4×45 W) | OD9 teardown; `ro.need.b.plus` |
| Audio processor | **TM2313** (PT2313-class) on I²C bus 3 at `0x44` on the tested OD9: the stock service's writes go there and are acknowledged. **[OD9]** The device tree also lists `bd37534@40` and `audio@44` on bus 1; neither has a driver bound and the firmware never writes to them. **[OD9]** Other boards use a BD37534, an AK7604 or NXP parts, and the firmware carries drivers for all of them. **[JC]** See [Sound processor](audio.md). | I²C trace of the stock service; `odmdtbo.img`; `ivi-config.ini` audio sections `Audio_D1_2313`, `Audio_D1_NXP` |
| FM/AM tuner | **NXP6686 / NXP6856** (TEF668x family), alt **SAA7708L** | `ivi-radio-cfg.ini` sections `Radio_NXP6686_12MHZ`, `Radio_NXP6856_12MHZ`, `Radio_SAA7708L` |
| Wi-Fi/BT/GPS/FM combo | MediaTek **[CONSYS](../start/glossary.md#consys)**: `WIFI_RAM_CODE_8127`, `ROMv2_patch_1_*_hdr.bin`, `mt6627_fm_*`, `WMT_SOC.cfg`. The Wi-Fi radio is dual-band: the unit scans 2.4 GHz and 5 GHz channels (5180, 5200, 5745 MHz seen) and its driver (`wlan_drv_gen2`) carries 5 GHz calibration and DFS code, so the part is not a 2.4 GHz-only MT6627 even though the FM firmware carries that name. The exact part number is not identified; `wmt_drv` supports the MT6620, MT6625, MT6628, MT6630 and MT6632. **[OD9]** See [Wi-Fi and Bluetooth radio](radio.md). | `vendor/firmware/`; `/vendor/lib/modules/` |
| Capacitive touch | Jadard **JD9261T** (BOE panel, touch firmware `0x6600`) at I2C bus 2, 0x68. **[OD9]** The device tree describes it as `cap_touch@5d`; reset EINT17, INT EINT21. It needs the `jadard_tp2` driver, which the V1.1.80R6 kernel lacks, so the tested unit keeps its own kernel ([Kernels and touch drivers](../software/overview.md#kernels-and-touch-drivers)). Builds also carry gt9xx (GT928), AXS15260, fts and synaptics drivers for other panels | `/proc/jadard_touch/debug` |
| Apple MFi authentication coprocessor | device version 5 at I²C bus 3, `0x11`. **[OD9]** | `iapd` start-up log; [CarPlay and Android Auto](../software/projection.md#apple-authentication-mfi) |
| Panel link | **MIPI DSI**, 4 lanes, video mode, on the tested OD9 **[OD9]**. The SoC also has DPI, LVDS and HDMI blocks, and the device tree names the display node `ac8227l-disp-lvds` | DSI registers via `/sys/kernel/debug/mtkfb`; [Display](display.md) |
| Camera (reverse/AHD) decoder | **TP9950/TP9951** (AHD+CVBS). No camera is fitted to the tested unit, and the camera services (`camerahalserver`, `camhal3lite`, `backcar_daemon`, `com.autochips.backcarapp`) still start at every boot. **[OD9]** | DTB `ac8227l-backcar`, `camera_hw`; research |

## MCU

A separate MCU (vehicle and power co-processor) on the board handles ACC/ignition, illumination, reverse, brake, steering-wheel keys, panel LEDs/knob and the power sequence, and talks to the SoC over a UART. **[JC]**

```mermaid
flowchart TB
    PWR["B+ A16 · ACC A13 · GND A15"]
    SIG["Lights A14 · reverse A11"]
    KEYS["Steering-wheel keys<br/>KEY1 A9 · KEY2 A12"]
    MCU["MCU (JCMM30 on current OD9s)<br/>power sequence, panel LEDs, knob"]
    SOC["SoC: AC8227L"]
    PWR --> MCU
    SIG --> MCU
    KEYS --> MCU
    MCU -->|"UART /dev/ttyMT0, 115200 baud"| SOC
```

- **Serial link: `/dev/ttyMT0`** (the OD9 firmware chmod/chowns `ttyMT0` and `ttyMT3` to `system` in `init.jancar.rc`). Baud 115200. Earlier LibreHU notes cite `/dev/ttyS1` for a different board revision. **[JC]**
- Frame format `EE FA LEN CMD data… CS` (CS = 8-bit sum). **[JC]** — LibreHU MCU profile.
- MCU families shipped as `vendor/data/mcu/<family>/jacmcu.bin`: **JCCM10**, **JCCM20** (8051 cores), **JCMM30** (Cortex-M, likely MM32, app at `0x08001000`), **JCST_8229E2_8T7** (HK32C030C8T7). Current OD9 units ship **JCMM30**. The four images ship in the V1.1.80R6 package ([Firmware builds](../software/firmware-builds.md#downloads)). **[JC]**
- JCMM10/20 are end-of-life for updates; only JCMM30 still receives new MCU firmware. JCMM20 and JCMM30 boards are **not interchangeable**. **[JC/?]**
