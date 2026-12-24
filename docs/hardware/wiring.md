---
description: "Wiring diagram and harness pinout of the Navifly OD9 and other JCAC10003 head units - power, speakers, ACC, ILL, steering-wheel keys, RCA, USB, CAN and antennas."
---

# Rear connectors and wiring

This page is for developers and installers who need the pin-level detail of the OD9 and other JCAC10003 units: the connectors, the pinout of the power and speaker plug and of the RCA, USB and CAN breakout, and the antennas. B+ (A16), ACC (A13) and ground (A15) are all a unit needs to power up on a bench. One OD9 drew 0.5 A at 12 V on a bench with the screen on and no speakers connected. **[OD9]** Which wires each feature needs is tabulated for drivers in [In the car](../features/index.md).

The pinout comes from the manufacturer's wiring card, and the antenna findings from the tested OD9.

## Connector inventory

The OD9 user manual lists these connectors and box contents. **[OD9]**

- **Front:** TF card, Type-C, USB, MIC, AUX, RST, IR and the control knob.
- **Rear:** power cable, RCA cable (A/V out), the **Digital TV CAN** connector, a **4-pin USB** and a **6-pin USB** connector, the reverse-video input, the radio antenna and the GPS antenna.
- **In the box:** the head unit, the power cable, the RCA cable, the 4-pin and 6-pin USB cables, the reverse video cable and the GPS antenna. The reverse video cable also carries the Wi-Fi/BT antenna leads ([Antennas](#antennas)).
- **Body:** 188×140×62 mm, 0.95 kg.

The manual takes the rear-view camera's power from the reverse light (red +12 V, black ground) and its video to the reverse-video input. **[OD9]**

## Connector A: power and speakers

The pinout is transcribed from the manufacturer's "WIRING CONNECTIONS" card and the colour harness photo in post 68 of the 4pda JCAC10003 FAQ (topic 1080009), and the colours match the harness photo. The card is for the JCAC10003 family, to which the OD9 belongs. **[JC]**

| Pin | Function | Wire colour |
|---|---|---|
| A1 | Front-Left speaker **+** | White |
| A2 | Rear-Right speaker **−** | Purple/black |
| A3 | Front-Left speaker **−** | White/black |
| A4 | Rear-Right speaker **+** | Purple |
| A5 | Front-Right speaker **+** | Grey |
| A6 | Rear-Left speaker **+** | Green |
| A7 | Front-Right speaker **−** | Grey/black |
| A8 | Rear-Left speaker **−** | Green/black |
| A9 | **KEY1** steering-wheel control | Orange |
| A10 | **Auto antenna** (ANT / amp remote) | Blue |
| A11 | **Car reversing** control (BACK) | Violet |
| A12 | **KEY2** steering-wheel control | Brown/violet |
| A13 | **ACC** | Red |
| A14 | **ILLUMINATE** control (ILL) | Orange |
| A15 | **GROUND** | Black |
| A16 | **B+** power (constant 12 V) | Yellow |

The same FAQ thread reports four wiring points, by post number. **[JC]**

- The blue wire A10, "Auto antenna", powers the antenna booster, and its voltage depends on the antenna settings (post 72).
- The button backlight needs ILL (A14) fed from the parking lights (post 17).
- A unit that cold-boots at every start has B+ (yellow) and ACC (red) swapped (post 18).
- Steering-wheel keys are resistive, so each line goes to KEY1 or KEY2 separately and the two are never tied together (post 52).

## Connectors B–F: RCA, AV, USB and CAN

The pins are from the same card, and the RCA tails hang off a 20-pin connector, connector B. **[JC]**

| Pins | Function | Notes |
|---|---|---|
| B4 / B3 | VIDEO-IN 1 / VIDEO-IN2 (yellow) | camera or AV in; B3 optional |
| B8 | VIDEO-OUT (yellow) | to a headrest monitor; optional |
| B6 | SUB-OUT | subwoofer RCA (green), optional |
| B15/17 | AUX-IN L/R | white/red |
| B16/18 | RCA-OUT L/R | white/red |
| B19 | **Amplifier control** (AMP-C) | blue single wire; also the cooling-fan power pin (FAQ post 73) |
| C / D | **REAR USB 1 / USB 2** | the 4-pin and 6-pin USB tails |
| E1 | **Handbrake** control | optional, video lockout |
| E2 / E10 | **Wi-Fi/BT antenna** | carried by the camera cable ([Antennas](#antennas)) |
| E3 | **Back-camera power** | optional |
| E6 | CAM-IN (yellow) | |
| F1/2 | **CAN_BUS** | optional; the Digital-TV-CAN connector |

The pin numbers of the Wi-Fi/BT antenna leads come from the card. **[JC]** That the camera cable carries them was found on the tested OD9, and the OD9 manual's connector list leaves them out. **[OD9]**

## Steering-wheel control (SWC)

- Resistive keys go to the MCU on KEY1 and KEY2 and are learned in the engineering menu or the `ivi-wheelkeystudy` app. `ivi-studykey.ini` enumerates the rotary-encoder knob types in `key_rotary_knob_types`. **[JC]**
- CAN-based keys come through the CAN box instead ([CAN and OBD box](#can-and-obd-box)).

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

- **Reverse camera.** The TP9950 decoder takes CVBS (composite video) or AHD (analogue HD over the same coaxial lead). The camera connects through an RCA plug, which carries either format, so check the camera's own specification for the one it sends. The camera supplied with the [photographed OD9](parts.md) is described as composite and ran on that unit, while the sticker on its board reads `ASP_AHD_MIPI`. **[OD9]** The firmware default is **AHD 720p25**: `BackCarVideoSource=1` in `ivi-customer.ini`, and [Reverse camera](../features/reverse-camera.md#on-a-stock-unit) has the table of values. **[OD9]** V1.1.80R6 ships with the AHD default, so a CVBS camera needs `BackCarVideoSource=0` after an update. The tested OD9 has no camera, so neither input type has been run on it. **[?]**
- **A/V and AUX.** RCA A/V in and out and AUX are on a breakout harness. **[OD9]**
- **USB.** The rear leads are the 4-pin and 6-pin tails of the manual's inventory. **[OD9]** One USB port switches between host and **device** mode in the engineering menu, which enables ADB over that lead. **[JC]** Wired CarPlay works only on the port of the dual-role controller, and which connector that is has not been mapped ([USB controllers](../software/projection.md#usb-controllers)). **[?]**

## CAN and OBD box

- The CAN decoder is an external box on a serial link at TTL **3.3 V** levels, on its own connector with RX and TX. `ivi-canbus` handles it with the AutoAI CAN stack (`com.autoai.canbus`), and the box model is chosen in the car or factory settings. **[JC]**
- The box carries steering-wheel keys and door, HVAC, radar and trajectory data. Its own firmware updates over the air from AutoAI servers or by package, and the endpoints are in [Keys and passwords](../software/keys-and-passwords.md#autoai-can-box-and-ads). **[JC]**
- **OBD2** has no wired port: the unit pairs a **Bluetooth ELM327** adapter through the Bluetooth app. Post 14 of the 4pda FAQ gives the order: plug the adapter into the car, start the engine, scan and pair. **[JC]** The PIN is in [Keys and passwords](../software/keys-and-passwords.md).

## Antennas

- **External leads.** The installer connects the **GPS** antenna (active, in the box) and the **radio** antenna, whose booster is fed by the blue A10 line of [connector A](#connector-a-power-and-speakers). These are the only two antennas in the OD9 manual's rear-connector list and box contents. **[OD9]**
- **Wi-Fi and Bluetooth.** The Wi-Fi/BT antennas are on the camera cable (E2 and E10 on the card, [connectors B–F](#connectors-bf-rca-av-usb-and-can)), so Wi-Fi, Bluetooth and wireless CarPlay and Android Auto depend on that cable's antenna leads being connected. With the antenna missing, the tested OD9's Wi-Fi ran at about 200 ms latency and ADB dropped to `device offline` every few minutes. **[OD9]**
- **4G.** The platform has no modem: no modem partition is used, and the MediaTek RIL and telephony properties in the image are unused MediaTek defaults. **[JC]**

### The two Wi-Fi/BT leads

The driver side shows one shared Wi-Fi/BT antenna path and no Wi-Fi diversity. `WMT_SOC.cfg` on the unit holds `coex_wmt_ant_mode=1`, `wmt_gps_lna_enable=0` and `co_clock_flag=0`, and `wlan_drv_gen2.ko` and `wmt_drv.ko` contain no antenna-diversity or antenna-switch code; the only "antenna selection" string is the generic 802.11n HT capability field. **[OD9]** This software therefore does not use a second lead for Wi-Fi diversity.

A third-party MT6572 WMT port reads `coex_wmt_ant_mode=1` as Bluetooth and Wi-Fi sharing one antenna, but its source gives no value table, so that reading is unconfirmed. **[?]**

## Not tested

- Either camera input type, since the tested OD9 has no camera. **[?]**
- What the second Wi-Fi/BT lead is for (another function of the combo chip, or a spare), which of E2 and E10 is which, and whether either works with no camera on the cable. **[?]**
- Which rear connector belongs to the dual-role USB controller. **[?]**
