---
description: "Wiring diagram and harness pinout of the Navifly OD9 and other JCAC10003 head units - power, speakers, ACC, ILL, steering-wheel keys, RCA, USB, CAN and antennas, with what each feature needs."
---

# Rear connectors and wiring

This page gives the connectors of the OD9 and other JCAC10003 units, the pinout of the power and speaker plug and of the RCA, USB and CAN breakout, the antennas, and which wires each feature needs. The power rows of the [feature table](#what-must-be-connected-for-each-feature) are all you need to bench-power a unit.

Tags as in [the index](../index.md#confidence-tags); the pinout comes from the manufacturer's wiring card, and the antenna findings from the tested OD9.

## Connector inventory

**OD9 connector inventory (from the OD9 user manual).** **[OD9]** Front: TF card, Type-C, USB, MIC, AUX, RST, IR, control knob. Rear: Power cable, RCA cable (A/V out), **Digital TV CAN** connector, **4-pin USB**, **6-pin USB**, Reverse-video input, Radio antenna, GPS antenna. Box contents: head unit, power cable, RCA cable, 4-pin + 6-pin USB cables, reverse video cable (which also carries the Wi-Fi/BT antenna leads, see [Antennas](#antennas)), GPS antenna. Body 188×140×62 mm, 0.95 kg. Rearview camera power is taken from the reverse light (RED +12 V, BLACK GND); video to the reverse-video input.

## Connector A: power and speakers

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

## Connectors B–F: RCA, AV, USB and CAN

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
| E2 / E10 | **Wi-Fi/BT antenna** | carried by the camera cable ([Antennas](#antennas)) |
| E3 | **Back-camera power** | optional |
| E6 | CAM-IN (Yellow) | |
| F1/2 | **CAN_BUS** | optional; the Digital-TV-CAN connector |

The Wi-Fi/BT antenna leads are carried by the camera cable ([Antennas](#antennas)). The OD9 manual's connector list does not mention them. The pin numbers come from the card, and the camera-cable finding comes from the tested unit. **[JC/OD9]**

## Steering-wheel control (SWC)

- Resistive: KEY1/KEY2 go to the MCU; learned in the engineering menu or the `ivi-wheelkeystudy` app. Rotary-encoder knob types are enumerated in `ivi-studykey.ini` (`key_rotary_knob_types`). **[JC]**
- CAN-based SWC comes through the CAN box instead ([CAN and OBD box](#can-and-obd-box)).

## A/V, camera and USB

```mermaid
flowchart TB
    CAM["Reverse camera<br/>power E3 · video E6"]
    DEC["Camera decoder TP9950<br/>AHD or CVBS"]
    CAN["CAN box<br/>F1 / F2"]
    USB["Rear USB leads C / D"]
    SOC["SoC: AC8227L"]
    CAM --> DEC --> SOC
    CAN -->|"serial, TTL 3.3 V"| SOC
    USB --- SOC
```

- **Reverse camera**: composite RCA (CVBS) on the OD9 teardown; firmware default is actually **AHD 720p25** (`ivi-customer.ini` `BackCarVideoSource=1`, options 0=CVBS, 1=AHD720p25, 2=AHD720p30, 3=AHD1080p25, 4=AHD1080p30, via the TP9950 decoder). **[OD9]** V1.1.80R6 ships with the AHD default, so set `BackCarVideoSource=0` after updating if your camera outputs CVBS. The tested unit has no camera, so neither input type has been run on it.
- RCA A/V in/out and AUX on a breakout harness. **[OD9]**
- USB: rear pigtails, reported as 4-pin and 6-pin. One USB port is switchable between host and **device** mode in the engineering menu (enables ADB over that lead). **[JC]**

## CAN and OBD box

- External CAN decoder box on a serial (TTL **3.3 V**) link, separate connector with RX/TX. Handled by `ivi-canbus` using the **AutoAI** (`com.autoai.canbus`) stack; the box model is chosen in the car/factory settings. **[JC]**
- The CAN box carries SWC, door/HVAC/radar/trajectory data; its own firmware updates over the air (AutoAI servers) or by package; the AutoAI endpoints are in [Keys and passwords](../software/keys-and-passwords.md#autoai-can-box-and-ads). **[JC]**
- **OBD2** is not a wired port: it is a **Bluetooth ELM327** dongle paired through the BT app (plug the ELM into the car, start the engine, scan, pair with PIN `1234`). **[JC — 4pda #14]**

## Antennas

- **External** leads the installer connects: **GPS** (active antenna, in the box) and the **radio** antenna (fed by the Blue A10 booster line on [connector A](#connector-a-power-and-speakers)). These are the only two antennas in the OD9 manual's rear-connector list / box contents. **[OD9]**
- **The Wi-Fi/BT antennas are on the camera cable** (E2/E10 on the card, [connectors B–F](#connectors-bf-rca-av-usb-and-can)), so Wi-Fi, Bluetooth and wireless CarPlay/Android Auto depend on that cable's antenna leads being connected. With the antenna missing, the tested unit's Wi-Fi ran at ~200 ms and ADB dropped to `device offline` every few minutes. **[OD9]** The OD9 manual's connector list and box contents do not name these leads.
- **What the two leads are is open.** The driver side shows one shared Wi-Fi/BT antenna path and no Wi-Fi diversity. `WMT_SOC.cfg` on the unit holds `coex_wmt_ant_mode=1`, `wmt_gps_lna_enable=0` and `co_clock_flag=0`. A third-party MT6572 WMT port reads `coex_wmt_ant_mode=1` as Bluetooth and Wi-Fi sharing one antenna, but its source gives no value table, so that reading is unconfirmed **[?]**. `wlan_drv_gen2.ko` and `wmt_drv.ko` contain no antenna-diversity or antenna-switch code; the only "antenna selection" string is the generic 802.11n HT capability field. So a second lead is not used by this software for Wi-Fi diversity, and it could be for another function of the combo chip, or a spare. Which of E2/E10 is which, and whether either works with no camera on the cable, is not determined. **[OD9]**
- 4G is **not** present on this platform (no modem partition is used; the MediaTek RIL/telephony props in the image are inert MTK stock). **[JC]**

## What must be connected for each feature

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

¹ B+ (yellow, A16) must be a **constant** 12 V and ACC (red, A13) the **switched** ignition feed; swapping them makes the unit cold-boot every start ([connector A](#connector-a-power-and-speakers), 4pda #18).

² A10 (blue) powers the antenna booster; the radio also needs the radio-antenna lead.

³ E1 must read "parking" for the lockout to release — grounding it permanently defeats the moving-video lockout (the owner's call, and subject to local law).

⁴ The Wi-Fi/BT antenna leads are carried by the camera cable ([Antennas](#antennas)). With the antenna missing, the link is weak and drops.

Wired CarPlay works only on the USB port that belongs to the dual-role controller. Which connector that is has not been mapped; see [USB controllers](../software/projection.md#usb-controllers).
