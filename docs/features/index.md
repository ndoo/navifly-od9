---
description: "What a Navifly OD9 or other JCAC10003 head unit does in the car: navigation, radio, reverse camera, steering-wheel keys, sound, CarPlay, Android Auto, Wi-Fi and the screen, with what each needs connected."
---

# In the car

This section is for drivers who use a Navifly OD9 or another [JCAC10003](../start/glossary.md#jcac10003) head unit and arrive with one function in mind. Each page says what that function does on a stock unit, what must be connected or switched on for it, which modification improves it, and what has not been tested. The pages leave out chip registers, partitions and code paths and link to the hardware and software pages that hold them.

| Page | What it covers |
|---|---|
| [Navigation and GPS](navigation.md) | The GPS receiver, its antenna and the navigation volume |
| [FM and AM radio](fm-radio.md) | The tuner, the radio antenna and its booster feed, the region setting |
| [Reverse camera](reverse-camera.md) | The camera input, AHD and CVBS cameras, the reverse trigger |
| [CAN and steering-wheel keys](can-and-steering-wheel.md) | Resistive key leads and key learning, the CAN box, the OBD adapter |
| [Sound quality](sound.md) | The stock sound settings, their limits, and the DSP app with calibration and a finer volume scale |
| [Using CarPlay and Android Auto](carplay-android-auto.md) | Wired and wireless phone projection and how to switch it on |
| [Wi-Fi, hotspot and Bluetooth](wifi-bluetooth.md) | Joining a network, the hotspot and its password, the country code, what an open network exposes |
| [Screen](screen.md) | Panel size, the stock 55.5 Hz refresh rate and the 60 Hz timing |
| [Ignition off and standby](ignition.md) | What happens when the ignition is switched off, the Sleep setting, which apps are closed |

## What must be connected for each feature

The table shows which wires each feature needs. A ✓ means the line must be connected for the feature to work, and a blank means the feature works without it. The pin numbers are those of the harness plugs in [Rear connectors and wiring](../hardware/wiring.md), which has the wire colours.

**Pwr** is the baseline for everything: B+ (A16), ACC (A13) and ground (A15). **Spk** is the four speaker pairs A1–A8, **ILL** the illumination lead A14, **ANT** the blue auto-antenna and amplifier-remote lead A10, **BACK** the reverse trigger A11, and **SWC** the steering-wheel leads KEY1 and KEY2 (A9, A12). **Ebrk** is the handbrake lead E1, **CAN** the CAN box on F1 and F2, **Cam** the camera power E3 with the camera input E6, **USB** the rear USB leads C and D, and **Line** the RCA outputs, AUX input and subwoofer output (B6, B15–B18). **Ant** is an antenna lead, and the row names which one: radio, GPS, or the Wi-Fi and Bluetooth leads on the camera cable.

| Feature | Pwr | Spk | ILL | ANT | BACK | SWC | Ebrk | CAN | Cam | USB | Line | Ant |
|---|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|
| Powers on and boots | ✓ | | | | | | | | | | | |
| Settings persist across restarts¹ | ✓ | | | | | | | | | | | |
| Built-in speakers | ✓ | ✓ | | | | | | | | | | |
| External amplifier or subwoofer | ✓ | | | ✓ | | | | | | | ✓ | |
| Day and night button dimming | ✓ | | ✓ | | | | | | | | | |
| FM and AM radio | ✓ | | | ✓² | | | | | | | | ✓ radio |
| Steering-wheel keys, resistive | ✓ | | | | | ✓ | | | | | | |
| Steering-wheel keys through CAN | ✓ | | | | | | | ✓ | | | | |
| Reverse-camera automatic switch | ✓ | | | | ✓ | | | | ✓ | | | |
| Video playback while moving³ | ✓ | | | | | | ✓ | | | | | |
| Wi-Fi, Bluetooth, ADB over Wi-Fi⁴ | ✓ | | | | | | | | | | | ✓ Wi-Fi/BT |
| Wireless CarPlay and Android Auto⁴ | ✓ | | | | | | | | | | | ✓ Wi-Fi/BT |
| Wired CarPlay, Android Auto, USB media | ✓ | | | | | | | | | ✓ | | |
| GPS navigation | ✓ | | | | | | | | | | | ✓ GPS |
| CAN data (doors, climate, radar, keys) | ✓ | | | | | | | ✓ | | | | |

¹ B+ (yellow, A16) must be a constant 12 V and ACC (red, A13) the switched ignition feed. With the two swapped the unit cold-boots at every start, as post #18 of the 4pda JCAC10003 FAQ (topic 1080009, listed in [Related projects and credits](../related-projects.md)) reports. **[JC]**

² A10 (blue) powers the antenna booster, and the radio also needs the radio antenna lead.

³ E1 must read "parking" for the lockout to release. Grounding it permanently defeats the moving-video lockout, which is the owner's decision and subject to local law.

⁴ The Wi-Fi and Bluetooth antenna leads are carried by the camera cable. With the antenna missing, the tested OD9's link was weak and dropped ([Wi-Fi, hotspot and Bluetooth](wifi-bluetooth.md)). **[OD9]**

Wired CarPlay works only on the USB port that belongs to the unit's dual-role USB controller, and which connector that is has not been mapped ([Using CarPlay and Android Auto](carplay-android-auto.md#what-it-needs)). **[?]**
