# Navifly OD9 — Hardware

The OD9 is a JCAC10003 head unit built by Jancar around the AutoChips AC8227L SoC (a rebadged MediaTek MT8127), and Mekede and Podofo sell the same board. This page lists the chips, the MCU link, the rear connectors with their wiring, and the ways in for debugging and dumping. The wiring tables in section 5 are all you need to bench-power a unit.

Confidence tags:

- **[OD9]** confirmed on an OD9, including what the tested unit showed over ADB. That unit shipped with `V1.1.64R5` and now runs V1.1.80R6 userspace on its own `V1.1.64R5` kernel and boot logo (see [updating.md](updating.md)), so hardware readings taken before and after the update apply to the same board.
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
- Marketed as 2 GB RAM / 32 GB storage, "Android 13" (older listings) or "Android 15" (current). The **real** figures are smaller and the Android version is faked — see [software.md](software.md). **[OD9]**
- Brand note: Navifly, **Mekede** and **Podofo** sell the same or near-identical hardware; firmware is shared across them. **[OD9]**

## 2. SoC — AutoChips AC8227L

- Rebadged **MediaTek MT8127**. The device tree is literally `mediatek,ac8227l-*` and `ro.board.platform=ac8227l`, `ro.mediatek.platform=AC8227L`. **[JC]**
- CPU: 4× ARM **Cortex-A7** (ARMv7, 32-bit). GPU: ARM **Mali-450 MP4**. 28 nm. AEC-Q100 automotive grade. **[AC]**
- Clock: the maximum is **1.3 GHz** per core. During boot the `interactive` governor holds all four cores at that maximum, the SoC reads about 45 °C, and nothing throttles. **[OD9]**
- Boot chain timing on a cold start: preloader 0.95 s, LK 1.2 s, kernel init 1.1 s, then Android. The whole boot takes about 24–25 s on V1.1.80R6 and is CPU-bound, with the four cores about 86 % busy. The breakdown is in [boot.md](boot.md). **[OD9]**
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
| Audio processor | **TM2313** (PT2313-class) on I²C bus 3 at `0x44` on the tested OD9: the stock service's writes go there and are acknowledged. **[OD9]** The device tree also lists `bd37534@40` and `audio@44` on bus 1; neither has a driver bound and the firmware never writes to them. **[OD9]** Other boards use a BD37534, an AK7604 or NXP parts, and the firmware carries drivers for all of them. **[JC]** See [sound.md](sound.md). | I²C trace of the stock service; `odmdtbo.img`; `ivi-config.ini` audio sections `Audio_D1_2313`, `Audio_D1_NXP` |
| FM/AM tuner | **NXP6686 / NXP6856** (TEF668x family), alt **SAA7708L** | `ivi-radio-cfg.ini` sections `Radio_NXP6686_12MHZ`, `Radio_NXP6856_12MHZ`, `Radio_SAA7708L` |
| Wi-Fi/BT/GPS/FM combo | MediaTek **CONSYS**: `WIFI_RAM_CODE_8127`, `ROMv2_patch_1_*_hdr.bin`, `mt6627_fm_*`, `WMT_SOC.cfg`. The Wi-Fi radio is dual-band: the unit scans 2.4 GHz and 5 GHz channels (5180, 5200, 5745 MHz seen) and its driver (`wlan_drv_gen2`) carries 5 GHz calibration and DFS code, so the part is not a 2.4 GHz-only MT6627 even though the FM firmware carries that name. The exact part number is not identified; `wmt_drv` supports the MT6620, MT6625, MT6628, MT6630 and MT6632. **[OD9]** | `vendor/firmware/`; `/vendor/lib/modules/` |
| Capacitive touch | Jadard **JD9261T** (BOE panel, touch firmware `0x6600`) at I2C bus 2, 0x68. **[OD9]** The device tree describes it as `cap_touch@5d`; reset EINT17, INT EINT21. It needs the `jadard_tp2` driver, which the unit's own kernel (the `V1.1.64R5` `BOOTIMG`, built 2026-01-06) has and the V1.1.80R6 kernel lacks (it supports only the JD9366T), so the tested unit keeps its own kernel. The MTK touch framework probes seven drivers one after another for about 4.7 s at boot until `jadard_tp2` binds. Builds also carry gt9xx (GT928), AXS15260, fts and synaptics drivers for other panels | `/proc/jadard_touch/debug`; [updating.md](updating.md) |
| Apple MFi authentication coprocessor | device version 5 at I²C bus 3, `0x11`. **[OD9]** | `iapd` start-up log; [projection.md](projection.md) |
| Panel link | **MIPI DSI**, 4 lanes, video mode, on the tested OD9 **[OD9]**. The SoC also has DPI, LVDS and HDMI blocks, and the device tree names the display node `ac8227l-disp-lvds` | DSI registers via `/sys/kernel/debug/mtkfb`; [display.md](display.md) |
| Camera (reverse/AHD) decoder | **TP9950/TP9951** (AHD+CVBS). No camera is fitted to the tested unit, and the camera services (`camerahalserver`, `camhal3lite`, `backcar_daemon`, `com.autochips.backcarapp`) still start at every boot. **[OD9]** | DTB `ac8227l-backcar`, `camera_hw`; research |

## 4. MCU (vehicle/power co-processor)

A separate MCU on the board handles ACC/ignition, illumination, reverse, brake, steering-wheel keys, panel LEDs/knob and the power sequence, and talks to the SoC over a UART. **[JC]**

- **Serial link: `/dev/ttyMT0`** (the OD9 firmware chmod/chowns `ttyMT0` and `ttyMT3` to `system` in `init.jancar.rc`). Baud 115200. Earlier LibreHU notes cite `/dev/ttyS1` for a different board revision. **[JC]**
- Frame format `EE FA LEN CMD data… CS` (CS = 8-bit sum). **[JC]** — LibreHU MCU profile.
- MCU families shipped as `vendor/data/mcu/<family>/jacmcu.bin`: **JCCM10**, **JCCM20** (8051 cores), **JCMM30** (Cortex-M, likely MM32, app at `0x08001000`), **JCST_8229E2_8T7** (HK32C030C8T7). Current OD9 units ship **JCMM30**. The four images ship in the V1.1.80R6 package (see [firmware.md](firmware.md)). **[JC]**
- JCMM10/20 are end-of-life for updates; only JCMM30 still receives new MCU firmware. JCMM20 and JCMM30 boards are **not interchangeable**. **[JC/?]**

## 5. Rear connectors and wiring

**OD9 connector inventory (from the OD9 user manual).** **[OD9]** Front: TF card, Type-C, USB, MIC, AUX, RST, IR, control knob. Rear: Power cable, RCA cable (A/V out), **Digital TV CAN** connector, **4-pin USB**, **6-pin USB**, Reverse-video input, Radio antenna, GPS antenna. Box contents: head unit, power cable, RCA cable, 4-pin + 6-pin USB cables, reverse video cable (which also carries the Wi-Fi/BT antenna leads, §5.6), GPS antenna. Body 188×140×62 mm, 0.95 kg. Rearview camera power is taken from the reverse light (RED +12 V, BLACK GND); video to the reverse-video input.

### 5.1 Main power/speaker plug — connector A (16-pin)

Authoritative pinout, transcribed from the manufacturer "WIRING CONNECTIONS" card and the colour harness photo in the 4pda JCAC10003 FAQ (topic 1080009, post #68). Colours match the harness photo. **[JC — matches the OD9 family]**

| Pin | Function | Wire colour |
|---|---|---|
| A1 | Front-Left speaker **+** | White |
| A2 | Rear-Right speaker **−** | Purple/black |
| A3 | Front-Left speaker **−** | White/black |
| A4 | Rear-Right speaker **+** | Purple |
| A5 | Front-Right speaker **+** | Gray |
| A6 | Rear-Left speaker **+** | Green |
| A7 | Front-Right speaker **−** | Gray/black |
| A8 | Rear-Left speaker **−** | Green/black |
| A9 | **KEY1** steering-wheel control | Orange |
| A10 | **Auto antenna** (ANT / amp remote) | Blue |
| A11 | **Car reversing** control (BACK) | Violet |
| A12 | **KEY2** steering-wheel control | Brown/violet |
| A13 | **ACC** | Red |
| A14 | **ILLUMINATE** control (ILL) | Orange |
| A15 | **GROUND** | Black |
| A16 | **B+** power (constant 12 V) | Yellow |

Notes: the **Blue** wire is A10 "Auto antenna" — it powers the antenna booster and its voltage depends on the antenna settings (4pda #72). For button backlight, ILL (A14) must be fed from the parking lights (4pda #17). If the unit cold-boots every start, B+ (yellow) and ACC (red) are likely swapped (4pda #18). Steering-wheel keys are resistive: wire each line to KEY1/KEY2 separately, never tied together (4pda #52).

### 5.2 RCA / AV / USB / CAN breakout — connectors B–F

From the same card. The RCA tails hang off a 20-pin connector (connector B). **[JC]**

| Pin(s) | Function | Notes |
|---|---|---|
| B4 / B3 | VIDEO-IN 1 / VIDEO-IN2 (Yellow) | camera / AV in; B3 optional |
| B8 | VIDEO-OUT (Yellow) | to headrest monitor; optional |
| B6 | SUB-OUT | subwoofer RCA (green), optional |
| B15/17 | AUX-IN L/R | White/red |
| B16/18 | RCA-OUT L/R | White/red |
| B19 | **Amplifier control** (AMP-C) | blue single wire; also the cooling-fan power pin (4pda #73) |
| C / D | **REAR USB 1 / USB 2** | the 4-pin and 6-pin USB tails |
| E1 | **Handbrake** control | optional, video lockout |
| E2 / E10 | **Wi-Fi/BT antenna** | carried by the camera cable (§5.6) |
| E3 | **Back-camera power** | optional |
| E6 | CAM-IN (Yellow) | |
| F1/2 | **CAN_BUS** | optional; the Digital-TV-CAN connector |

The Wi-Fi/BT antenna leads are carried by the camera cable (§5.6). The OD9 manual's connector list does not mention them. The pin numbers come from the card, and the camera-cable finding comes from the tested unit. **[JC/OD9]**

### 5.3 Steering-wheel control (SWC)

- Resistive: KEY1/KEY2 go to the MCU; learned in the engineering menu or the `ivi-wheelkeystudy` app. Rotary-encoder knob types are enumerated in `ivi-studykey.ini` (`key_rotary_knob_types`). **[JC]**
- CAN-based SWC comes through the CAN box instead (§5.4).

### 5.4 A/V, camera, USB

- **Reverse camera**: composite RCA (CVBS) on the OD9 teardown; firmware default is actually **AHD 720p25** (`ivi-customer.ini` `BackCarVideoSource=1`, options 0=CVBS, 1=AHD720p25, 2=AHD720p30, 3=AHD1080p25, 4=AHD1080p30, via the TP9950 decoder). **[OD9]** V1.1.80R6 ships with the AHD default, so set `BackCarVideoSource=0` after updating if your camera outputs CVBS. The tested unit has no camera, so neither input type has been run on it.
- RCA A/V in/out and AUX on a breakout harness. **[OD9]**
- USB: rear pigtails, reported as 4-pin and 6-pin. One USB port is switchable between host and **device** mode in the engineering menu (enables ADB over that lead). **[JC]**

### 5.5 CAN / OBD box

- External CAN decoder box on a serial (TTL **3.3 V**) link, separate connector with RX/TX. Handled by `ivi-canbus` using the **AutoAI** (`com.autoai.canbus`) stack; the box model is chosen in the car/factory settings. **[JC]**
- The CAN box carries SWC, door/HVAC/radar/trajectory data; its own firmware updates over the air (AutoAI servers) or by package. See [software.md](software.md). **[JC]**
- **OBD2** is not a wired port: it is a **Bluetooth ELM327** dongle paired through the BT app (plug the ELM into the car, start the engine, scan, pair with PIN `1234`). **[JC — 4pda #14]**

### 5.6 Antennas

- **External** leads the installer connects: **GPS** (active antenna, in the box) and the **radio** antenna (fed by the Blue A10 booster line in §5.1). These are the only two antennas in the OD9 manual's rear-connector list / box contents. **[OD9]**
- **The Wi-Fi/BT antennas are on the camera cable** (E2/E10 on the card, §5.2), so Wi-Fi, Bluetooth and wireless CarPlay/Android Auto depend on that cable's antenna leads being connected. With the antenna missing, the tested unit's Wi-Fi ran at ~200 ms and ADB dropped to `device offline` every few minutes. **[OD9]** The OD9 manual's connector list and box contents do not name these leads.
- **What the two leads are is open.** The driver side shows one shared Wi-Fi/BT antenna path and no Wi-Fi diversity. `WMT_SOC.cfg` on the unit holds `coex_wmt_ant_mode=1`, `wmt_gps_lna_enable=0` and `co_clock_flag=0`. A third-party MT6572 WMT port reads `coex_wmt_ant_mode=1` as Bluetooth and Wi-Fi sharing one antenna, but its source gives no value table, so that reading is unconfirmed **[?]**. `wlan_drv_gen2.ko` and `wmt_drv.ko` contain no antenna-diversity or antenna-switch code; the only "antenna selection" string is the generic 802.11n HT capability field. So a second lead is not used by this software for Wi-Fi diversity, and it could be for another function of the combo chip, or a spare. Which of E2/E10 is which, and whether either works with no camera on the cable, is not determined. **[OD9]**
- 4G is **not** present on this platform (no modem partition is used; the MediaTek RIL/telephony props in the image are inert MTK stock). **[JC]**

### 5.7 What must be connected for each feature

Which wires each feature needs. A ✓ means that line must be connected for the feature to work; a blank means it is not needed. Power (**Pwr**) is the baseline for everything.

Column key:

- **Pwr** — B+ (A16) · ACC (A13) · GND (A15)
- **Spk** — speaker pairs A1–A8
- **ILL** — illumination A14
- **ANT** — auto-antenna / amp-remote A10 (blue)
- **BACK** — reverse trigger A11
- **SWC** — steering-wheel KEY1/KEY2 A9/A12
- **Ebrk** — handbrake E1
- **CAN** — CAN box F1/F2
- **Cam** — back-camera power E3 + CAM-IN E6
- **USB** — rear USB C/D
- **Line** — RCA-out / AUX / Sub B6/B15–B18
- **Ant** — antenna lead (which one is noted in the row: radio, GPS, or Wi-Fi/BT on the camera cable)

| Feature | Pwr | Spk | ILL | ANT | BACK | SWC | Ebrk | CAN | Cam | USB | Line | Ant |
|---|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|
| Powers on & boots | ✓ | | | | | | | | | | | |
| Settings persist across restarts¹ | ✓ | | | | | | | | | | | |
| Built-in speakers | ✓ | ✓ | | | | | | | | | | |
| External amp / subwoofer | ✓ | | | ✓ | | | | | | | ✓ | |
| Day/night button dimming | ✓ | | ✓ | | | | | | | | | |
| FM/AM radio | ✓ | | | ✓² | | | | | | | | ✓ radio |
| Steering-wheel keys — resistive | ✓ | | | | | ✓ | | | | | | |
| Steering-wheel keys — via CAN | ✓ | | | | | | | ✓ | | | | |
| Reverse-camera auto switch | ✓ | | | | ✓ | | | | ✓ | | | |
| Video playback while moving³ | ✓ | | | | | | ✓ | | | | | |
| Wi-Fi / Bluetooth / ADB over Wi-Fi⁴ | ✓ | | | | | | | | | | | ✓ Wi-Fi/BT |
| Wireless CarPlay / Android Auto⁴ | ✓ | | | | | | | | | | | ✓ Wi-Fi/BT |
| Wired CarPlay / AA / USB media | ✓ | | | | | | | | | ✓ | | |
| GPS navigation | ✓ | | | | | | | | | | | ✓ GPS |
| CAN data (doors / HVAC / radar / SWC) | ✓ | | | | | | | ✓ | | | | |

¹ B+ (yellow, A16) must be a **constant** 12 V and ACC (red, A13) the **switched** ignition feed; swapping them makes the unit cold-boot every start (§5.1, 4pda #18).

² A10 (blue) powers the antenna booster; the radio also needs the radio-antenna lead.

³ E1 must read "parking" for the lockout to release — grounding it permanently defeats the moving-video lockout (the owner's call, and subject to local law).

⁴ The Wi-Fi/BT antenna leads are carried by the camera cable (§5.6). With the antenna missing, the link is weak and drops.

Wired CarPlay works only on the USB port that belongs to the dual-role controller. Which connector that is has not been mapped; see [projection.md](projection.md) §4.

## 6. Debug / service access

- **ADB over TCP 5555** is on by default with no key prompt and is the main route in; see [dumping.md](dumping.md). On `V1.1.64R5` the shell is `uid=2000`, and root comes from `su 0 <command>`.- **eMMC write protection.** The kernel's MSDC driver aborts writes to protected partitions such as `BOOTIMG` (`[MSDC_WP]... force fail`) while `/sys/kernel/debug/mmc0/sw_wp_en` is `1`, its value at every boot; `dd` still exits 0. Writing `0` there lifts the protection until it is set back or the unit reboots, so do that before writing a partition from the running system. Writing `/vendor` live also needs `mount -o remount,rw /vendor` after the `sw_wp_en` change. **[OD9]**
- **USB device mode** is selected with the factory menu's Device Port switch (password `1234`, see [keys-and-passwords.md](keys-and-passwords.md)). On the tested OD9 neither the rear USB lead nor the front Type-C port enumerated on a Mac in that mode, so Wi-Fi ADB is the working route. **[OD9]**
- **MediaTek BROM** (USB) for SP Flash Tool / mtkclient read-back and unbrick; reached with a USB A-to-A (male-male) cable with power applied after the tool is waiting, or by shorting a board **test point** to GND while the tool waits. A test point does exist on JCAC10003 boards (its photo is in the 4pda FAQ topic 1080009 #45); locate the pad on your board before relying on it. BROM is untested on an OD9. **[JC]**
- **UART**: MediaTek preloader/LK log. On some 8227L boards TX is 921600 baud; no verified `JAC_8229` UART pad location is documented. **[AC/?]**
- Board-id ADC: `/sys/devices/virtual/mtk-adc-cali/mtk-adc-cali/jancar_board_id`. **[JC]**
