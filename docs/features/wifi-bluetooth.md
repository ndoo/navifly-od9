---
description: "Wi-Fi, the hotspot and Bluetooth on the Navifly OD9 and other JCAC10003 head units: the antenna leads on the camera cable, the default hotspot password and how to change it, the Wi-Fi country code, and what an open network exposes."
---

# Wi-Fi, hotspot and Bluetooth

This page is for drivers who connect the head unit to a network or a phone: joining Wi-Fi, the hotspot the unit creates for wireless CarPlay and Android Auto, the country setting of the Wi-Fi radio, and Bluetooth. It also says what the unit exposes on a network, because the stock firmware leaves a debugging door open.

## On a stock unit

Wi-Fi and Bluetooth come from one radio chip, which also holds the GPS and FM receivers. Its Wi-Fi works on 2.4 GHz and 5 GHz. **[OD9]**

- **Joining a network.** Settings → Network opens the Wi-Fi screen with an on/off switch, the saved networks and the others in range. **[OD9]** Saved networks are user data, which the stock recovery erases after every successful firmware install. **[OD9]**
- **The hotspot.** The unit creates its own Wi-Fi network for wireless CarPlay and Android Auto, on 5 GHz, named `CarAP_` plus the last five characters of its serial number. **[OD9]** Its factory password is `12345678`, and the Settings page for it is hidden in V1.1.80R6. **[JC]**
- **The country code.** The Wi-Fi radio follows the rules of one country, and the tested OD9 ships set to `CN` (China) with no control for it in Settings. **[OD9]**
- **Bluetooth** serves hands-free calls, music from a phone, the first step of wireless CarPlay and Android Auto, and an OBD adapter ([CAN and steering-wheel keys](can-and-steering-wheel.md)). **[JC]** During a CarPlay session the unit powers Bluetooth off, and during Android Auto it keeps Bluetooth on for calls. **[code]**

### What the unit exposes

The unit accepts ADB, Android's debugging connection, over Wi-Fi on TCP port 5555 without asking for a key, and a command there can run as root. **[OD9]** Whoever shares a network with the unit can therefore take full control of a device that sits on the car's CAN bus. Whether a phone or laptop that joins the unit's own hotspot can reach that port has not been tested. **[?]** Until the hotspot password is changed, treat the factory password as known to everyone, and keep the unit off networks you do not control.

## What it needs

- **Power.** B+, ACC and ground ([In the car](index.md#what-must-be-connected-for-each-feature)).
- **The Wi-Fi and Bluetooth antenna leads, which are on the reverse-camera cable.** That cable stays connected even without a camera. With the antenna missing, Wi-Fi on the tested OD9 ran at about 200 ms latency and the ADB connection dropped every few minutes. **[OD9]** The OD9 manual does not name these leads.

### Changing the hotspot password

The password is a line in the unit's settings file, since the hotspot page is hidden. This needs root access over ADB ([Connecting and dumping](../guides/dumping.md)) or an update package that carries the settings file.

1. Open `/jancar/config/ivi-settings.ini` on the unit, or the `ivi-settings.ini` inside `iviconfig.zip` of an [`AutoUpdate`](../start/glossary.md#autoupdate) package.
2. Under `[Network]`, add `HotspotPassword=` followed by a password of 8 or more characters. The Settings app rejects shorter ones. **[JC]**

The result has not been checked on a unit: whether a hotspot password the unit has already stored is replaced by the new line is open. **[?]** `HotspotName` in the same section sets the network name. **[JC]**

### Choosing the Wi-Fi country

Without any modification, setting the property `persist.jancar.wificountrycode` as root and restarting changes the code; on the tested OD9 the value `MY` replaced `CN` this way. **[OD9]** The choice is kept across restarts and across installs that keep user data. **[OD9]** The [Wi-Fi country code picker](../modifications/wifi-country-picker.md) adds the choice to the Settings screens.

## Improving it

- [Wi-Fi country code picker](../modifications/wifi-country-picker.md) adds a country list to both Wi-Fi screens, so the code is chosen on the screen and kept.
- [Recovery that keeps your data](../modifications/recovery-nowipe.md) keeps the saved networks, Bluetooth pairings and accounts when a firmware package is installed.

## Not tested

- Whether a client of the hotspot can reach ADB on port 5555. **[?]**
- Whether the unit stays connected to a home Wi-Fi network while its hotspot is up. **[?]**
- Whether a running hotspot keeps its channels after the country code changes, and what each code does to the 5 GHz channel list. **[?]**
- Which of the two antenna leads on the camera cable does what, and whether either works with no camera on the cable. **[?]**
- Bluetooth calls and music on the tested OD9: the docs record no measurement of them. **[?]**

## How it works

The radio chip is MediaTek's [CONSYS](../start/glossary.md#consys) combo. [The radio hardware page](../hardware/radio.md) describes the chip, its driver and the three network interfaces, and [Wi-Fi software](../software/wifi.md) where the settings are kept and how the country code reaches the driver. The hotspot's part in phone projection is in [CarPlay and Android Auto](../software/projection.md), and the defaults and the security note in [Keys and passwords](../software/keys-and-passwords.md).
