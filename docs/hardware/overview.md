# Navifly OD9 — Hardware

The OD9 is a JCAC10003 head unit built by Jancar around the AutoChips AC8227L SoC (a rebadged MediaTek MT8127), and Mekede and Podofo sell the same board. This page lists the chips, the MCU link, the rear connectors with their wiring, and the ways in for debugging and dumping. The wiring tables in section 5 are all you need to bench-power a unit.

Confidence tags:

- **[OD9]** confirmed on an OD9, including what the tested unit showed over ADB. That unit shipped with `V1.1.64R5` and now runs V1.1.80R6 userspace on its own `V1.1.64R5` kernel and boot logo (see [updating.md](../guides/updating.md)), so hardware readings taken before and after the update apply to the same board.
- **[JC]** from JCAC10003 / `JAC_8229` firmware or dumps. The OD9 is one of these, so it holds unless your board revision differs.
- **[AC]** general AutoChips AC8227L fact, not verified on this board.
- **[?]** reported but unverified.

## Block diagram

Signal/power overview, drawn top-to-bottom so it stays readable on screen and on a printed page. Chips are the `JAC_8229` parts from §3–§4; a given board populates a subset. Pin names in parentheses refer to the connectors in §5.

```mermaid
flowchart TB
    subgraph VEH["Vehicle harness — 12 V"]
        direction LR
        BATT["B+ A16 · ACC A13 · GND A15"]
        ILLW["ILL A14"]
        BACKW["Reverse A11"]
        KEYW["SWC KEY1/2 A9/A12"]
    end

    subgraph MCU["MCU co-processor — JCMM30"]
        MCUC["ACC / ILL / reverse / SWC / panel LEDs<br/>+ power sequence"]
    end

    subgraph SOC["SoC — AC8227L (MediaTek MT8127)"]
        direction LR
        CPU["4× Cortex-A7 + Mali-450 MP4"]
        PMIC["PMIC MT6323"]
        ARM9["ARM9 coproc (ARM2)"]
        EMMC["eMMC 16–64 GB"]
    end

    subgraph AUDIO["Audio"]
        direction LR
        DSP["Sound processor TM2313<br/>I²C bus 3, 0x44"]
        AMP["Amp TDA7388<br/>4×45 W"]
        SPK["Speakers FL/FR/RL/RR<br/>A1–A8"]
        LINE["RCA-out / AUX / Sub<br/>B6 / B15–B18"]
    end

    subgraph RF["Radio + connectivity"]
        direction LR
        TUNER["Tuner NXP6686"]
        CONSYS["CONSYS combo<br/>Wi-Fi / BT / GPS / FM"]
        ANT["External: radio (A10 boost), GPS<br/>Wi-Fi/BT: E2/E10 on the camera cable"]
    end

    subgraph DISP["Display / input"]
        direction LR
        PANEL["MIPI DSI panel 1280×480"]
        TOUCH["Touch Jadard JD9261T<br/>(I2C 2, 0x68)"]
    end

    subgraph PERI["Camera / CAN / USB"]
        direction LR
        CAM["TP9950 AHD/CVBS<br/>← reverse cam (E3/E6)"]
        CANBOX["External CAN box"]
        USB["Rear USB ×2 (C/D)<br/>host / device"]
    end

    VEH --> MCU
    MCU -->|"UART /dev/ttyMT0 @115200"| SOC
    SOC --> AUDIO
    DSP --> AMP --> SPK
    DSP --> LINE
    SOC --> RF
    TUNER --- ANT
    CONSYS --- ANT
    SOC --> DISP
    SOC --> PERI
    CANBOX -->|"TTL 3.3 V RX/TX"| SOC
```

## 1. The unit as sold

- 1-DIN, 6.86-inch capacitive touchscreen, **1280×480** glass. **[OD9]** The panel maker is **BOE**, as reported by the touch controller's firmware (JD9261T, `PANEL_MAKER: BOE`, `PANEL_VER: 01`). **[OD9]** The firmware has no panel part number: LK and the kernel drive it over MIPI DSI with timing from `METAZONE`; [display.md](display.md) has the link, the timing entries and the refresh rate. **[OD9]** The part number has to be read from the panel's label or flex cable. (The firmware also ships touch-calibration profiles for 1024×768, 1280×720 and 1600×600, so the same software covers several panel sizes. **[JC]**)
- Wireless CarPlay + Android Auto, Bluetooth, FM/AM radio, steering-wheel control, AUX, reverse-camera input, 2× USB, GPS, Wi-Fi. **[OD9]**
- Marketed as 2 GB RAM / 32 GB storage, "Android 13" (older listings) or "Android 15" (current). The **real** figures are smaller and the Android version is faked — see [software.md](../software/overview.md). **[OD9]**
- Brand note: Navifly, **Mekede** and **Podofo** sell the same or near-identical hardware; firmware is shared across them. **[OD9]**

## 2. SoC — AutoChips AC8227L

- Rebadged **MediaTek MT8127**. The device tree is literally `mediatek,ac8227l-*` and `ro.board.platform=ac8227l`, `ro.mediatek.platform=AC8227L`. **[JC]**
- CPU: 4× ARM **Cortex-A7** (ARMv7, 32-bit). GPU: ARM **Mali-450 MP4**. 28 nm. AEC-Q100 automotive grade. **[AC]**
- Clock: the maximum is **1.3 GHz** per core. During boot the `interactive` governor holds all four cores at that maximum, the SoC reads about 45 °C, and nothing throttles. **[OD9]**
- Boot chain timing on a cold start: preloader 0.95 s, LK 1.2 s, kernel init 1.1 s, then Android. The whole boot takes about 24–25 s on V1.1.80R6 and is CPU-bound, with the four cores about 86 % busy. The breakdown is in [boot.md](../software/boot-time.md). **[OD9]**
- PMIC **MT6323**. **[AC]** An on-die ARM9 coprocessor is present and has its own partition (`ARM2`, image `arm2.bin`). **[JC]**
- Download/recovery is **MediaTek BROM**; `mtkclient` reports hw code **0x8127**. **[AC]**

## 3. Mainboard

- Board family **`JAC_8229`**, revisions **B1 / B2 / C1 / C2** (and an `E2` camera variant). ODM is **Jancar** ("JC"): kernel built by `jac0416@jacxp`, apps are `com.jancar.*`, init is `/vendor/etc/init/init.jancar.rc`, config lives in `/jancar/`. **[JC]**
- SoC silkscreen mark reported as **AC8227LTVA**. **[JC/?]**
- eMMC: **Samsung KLMBG2JETD-B041** or **Foresee NCEMBSF-32** depending on batch. **[JC/?]**
- RAM is about 1 GiB regardless of the advertised figure. **[AC]** The eMMC size varies by batch: 16, 32 and 64 GB units have been seen. The tested OD9 has a 64 GB part: `mmcblk0` is 61063168 KiB, of which `userdata` takes 55.4 GiB. **[OD9]**
- The eMMC boot areas are 4 MiB each. `mmcblk0boot0` holds the preloader (`AC8227L_Board`, build stamp `20231025-180340`) and `mmcblk0boot1` is all zeros. All 25 partition start offsets match those in the V1.1.80R6 `scatter.txt`, so that package's layout fits the board whatever the eMMC size. **[OD9]**

### Chips referenced by the JCAC10003 firmware (V1.1.80R6)

Read from the device tree, vendor firmware blobs, `odmdtbo.img` and the config/radio files. A given board populates a subset. **[JC]**

| Function | Part(s) | Evidence |
|---|---|---|
| Audio power amp | TDA7388 / YD7388S clone (4×45 W) | OD9 teardown; `ro.need.b.plus` |
| Audio processor | **TM2313** (PT2313-class) on I²C bus 3 at `0x44` on the tested OD9: the stock service's writes go there and are acknowledged. **[OD9]** The device tree also lists `bd37534@40` and `audio@44` on bus 1; neither has a driver bound and the firmware never writes to them. **[OD9]** Other boards use a BD37534, an AK7604 or NXP parts, and the firmware carries drivers for all of them. **[JC]** See [sound.md](audio.md). | I²C trace of the stock service; `odmdtbo.img`; `ivi-config.ini` audio sections `Audio_D1_2313`, `Audio_D1_NXP` |
| FM/AM tuner | **NXP6686 / NXP6856** (TEF668x family), alt **SAA7708L** | `ivi-radio-cfg.ini` sections `Radio_NXP6686_12MHZ`, `Radio_NXP6856_12MHZ`, `Radio_SAA7708L` |
| Wi-Fi/BT/GPS/FM combo | MediaTek **CONSYS**: `WIFI_RAM_CODE_8127`, `ROMv2_patch_1_*_hdr.bin`, `mt6627_fm_*`, `WMT_SOC.cfg`. The Wi-Fi radio is dual-band: the unit scans 2.4 GHz and 5 GHz channels (5180, 5200, 5745 MHz seen) and its driver (`wlan_drv_gen2`) carries 5 GHz calibration and DFS code, so the part is not a 2.4 GHz-only MT6627 even though the FM firmware carries that name. The exact part number is not identified; `wmt_drv` supports the MT6620, MT6625, MT6628, MT6630 and MT6632. **[OD9]** | `vendor/firmware/`; `/vendor/lib/modules/` |
| Capacitive touch | Jadard **JD9261T** (BOE panel, touch firmware `0x6600`) at I2C bus 2, 0x68. **[OD9]** The device tree describes it as `cap_touch@5d`; reset EINT17, INT EINT21. It needs the `jadard_tp2` driver, which the unit's own kernel (the `V1.1.64R5` `BOOTIMG`, built 2026-01-06) has and the V1.1.80R6 kernel lacks (it supports only the JD9366T), so the tested unit keeps its own kernel. The MTK touch framework probes seven drivers one after another for about 4.7 s at boot until `jadard_tp2` binds. Builds also carry gt9xx (GT928), AXS15260, fts and synaptics drivers for other panels | `/proc/jadard_touch/debug`; [updating.md](../guides/updating.md) |
| Apple MFi authentication coprocessor | device version 5 at I²C bus 3, `0x11`. **[OD9]** | `iapd` start-up log; [projection.md](../software/projection.md) |
| Panel link | **MIPI DSI**, 4 lanes, video mode, on the tested OD9 **[OD9]**. The SoC also has DPI, LVDS and HDMI blocks, and the device tree names the display node `ac8227l-disp-lvds` | DSI registers via `/sys/kernel/debug/mtkfb`; [display.md](display.md) |
| Camera (reverse/AHD) decoder | **TP9950/TP9951** (AHD+CVBS). No camera is fitted to the tested unit, and the camera services (`camerahalserver`, `camhal3lite`, `backcar_daemon`, `com.autochips.backcarapp`) still start at every boot. **[OD9]** | DTB `ac8227l-backcar`, `camera_hw`; research |

## 4. MCU (vehicle/power co-processor)

A separate MCU on the board handles ACC/ignition, illumination, reverse, brake, steering-wheel keys, panel LEDs/knob and the power sequence, and talks to the SoC over a UART. **[JC]**

- **Serial link: `/dev/ttyMT0`** (the OD9 firmware chmod/chowns `ttyMT0` and `ttyMT3` to `system` in `init.jancar.rc`). Baud 115200. Earlier LibreHU notes cite `/dev/ttyS1` for a different board revision. **[JC]**
- Frame format `EE FA LEN CMD data… CS` (CS = 8-bit sum). **[JC]** — LibreHU MCU profile.
- MCU families shipped as `vendor/data/mcu/<family>/jacmcu.bin`: **JCCM10**, **JCCM20** (8051 cores), **JCMM30** (Cortex-M, likely MM32, app at `0x08001000`), **JCST_8229E2_8T7** (HK32C030C8T7). Current OD9 units ship **JCMM30**. The four images ship in the V1.1.80R6 package (see [firmware.md](../software/firmware-builds.md)). **[JC]**
- JCMM10/20 are end-of-life for updates; only JCMM30 still receives new MCU firmware. JCMM20 and JCMM30 boards are **not interchangeable**. **[JC/?]**
