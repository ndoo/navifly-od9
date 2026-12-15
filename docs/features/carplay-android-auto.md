---
description: "Using wired and wireless Apple CarPlay and Android Auto on the Navifly OD9 and other JCAC10003 head units: what is installed, how to switch it on, what it needs connected and what has not been tested."
---

# Using CarPlay and Android Auto

This page is for drivers who want their phone's CarPlay or Android Auto on the head unit's screen. The software for both ships in the stock firmware, and one setting decides whether it is active, so switching them on needs no new firmware. No phone was connected while these pages were written: everything about a connection comes from reading the vendor's apps, and no session has been run. **[code]**

## On a stock unit

The firmware carries several phone-link programs, and a setting called [`InterconnectAPP`](../start/glossary.md#interconnectapp) selects which of them the unit installs and uses. On the tested OD9 the setting is `6`, which activates CarPlay and Android Auto together with one mirroring app, and both are set to connect automatically. **[OD9]** Units that ship with the setting on another program show no CarPlay or Android Auto until it is changed ([below](#switching-carplay-and-android-auto-on)).

| | CarPlay | Android Auto |
|---|---|---|
| By cable | The iPhone must be on one particular USB port | Any USB port **[?]** |
| Without cable | Pairs over Bluetooth, then runs over the unit's own Wi-Fi hotspot | Pairs over Bluetooth, then runs over the unit's own Wi-Fi hotspot |
| Bluetooth during a session | The unit powers Bluetooth off; calls go over the CarPlay link | Bluetooth stays on for hands-free calls; music moves to Wi-Fi |
| Special hardware | An Apple authentication chip, which the tested OD9 has and which answered at start-up **[OD9]** | none |

One phone link runs at a time, and each app stands down while another is active. **[OD9]** While a session plays, the unit mutes or pauses the radio and its own players, and CarPlay lowers other audio to a quarter of its level. The phone-link key of the steering wheel or panel opens the projection app, and the answer and hang-up keys go to the phone. **[code]** CarPlay is set up for the full 1280×480 screen at 60 frames per second. **[OD9]**

Two side effects follow from the way the unit uses its radios:

- **Bluetooth devices drop during CarPlay.** While Bluetooth is powered off, anything else that uses it, such as a Bluetooth OBD adapter, is disconnected.
- **The hotspot takes over Wi-Fi.** A wireless session runs on the unit's own hotspot on 5 GHz. Stock Android 8.1 disconnects from other Wi-Fi networks when a hotspot starts, so a home Wi-Fi connection, and an ADB connection over it, is expected to drop for the length of a wireless session; this has not been run. **[?]**

## What it needs

- **Power.** B+, ACC and ground ([In the car](index.md#what-must-be-connected-for-each-feature)).
- **By cable: a rear or front USB port.** Wired CarPlay works only on the port of the USB controller that can change its role, and which physical connector that is has not been mapped. **[?]** The developer page shows how to find it with a USB stick ([USB controllers](../software/projection.md#usb-controllers)). Leave the factory menu's Device Port switch on host.
- **Without cable: the Wi-Fi and Bluetooth antenna leads**, which are on the reverse-camera cable ([Wi-Fi, hotspot and Bluetooth](wifi-bluetooth.md)). **[OD9]**
- **A new hotspot password.** The hotspot ships with the password `12345678`, and the unit's debugging port is open on its networks, so change the password before you rely on wireless projection ([Changing the hotspot password](wifi-bluetooth.md#changing-the-hotspot-password)).
- **The setting switched on**, as follows.

### Switching CarPlay and Android Auto on

The values of the setting are:

| Value | Phone link |
|---|---|
| 0, 1 | Tmax (`钛马星`, Taimaxing) |
| 2 | EasyConn (`亿联`, Yilian) |
| 3 | SpeedPlay (CarPlay and Android Auto) |
| 4 | CarPlay and Android Auto, the stack this page describes |
| 5 | Android Auto only |
| 6 | As 4, plus the mirroring app of value 0 |
| 7 | As 4, plus the app of value 2 **[?]** |

1. Open Settings and go to Factory Setup. A keypad asks for a password.
2. Enter the factory code, `1234` unless it was changed ([Keys and passwords](../software/keys-and-passwords.md#codes-the-keypad-accepts)). The Factory Setup page opens. **[OD9]**
3. Note the current phone-link value, then change it to `4` or `6`. The factory settings app turns the value into the list of phone-link apps the unit keeps installed, so the CarPlay and Android Auto apps stay and the others go. **[code]**

Owners with root access over ADB can instead change `InterconnectAPP` in `/jancar/config/ivi-customer.ini`. **[code]** A package that circulates as "Deepcuts" makes the same single change for projection on V1.1.30R5 and carries its author's personal settings besides, so changing the value yourself is the smaller step ([Firmware builds](../software/firmware-builds.md)). **[JC]**

To go back, set the value you noted in step 3.

## Improving it

- [60 Hz panel timing](../modifications/panel-60hz.md): CarPlay video runs at 60 frames per second and the stock panel at 55.5 Hz, so one frame in every 13 is lost until the panel runs at 60 Hz ([Screen](screen.md)). **[OD9]**
- [Wi-Fi country code picker](../modifications/wifi-country-picker.md): the hotspot runs on 5 GHz and the tested OD9 ships with the Wi-Fi country code `CN`. The picker changes the code on the screen; what a code does to the hotspot's channels has not been tested. **[?]**

## Not tested

- Any actual CarPlay or Android Auto session, wired or wireless. **[?]**
- Which physical USB connector belongs to which controller. **[?]**
- Whether the unit's client Wi-Fi stays connected while the hotspot is up. **[?]**
- Whether a hotspot client can reach ADB. **[?]**
- The Android Auto video mode, which was not determined. **[?]**
- The on-screen name of the phone-link entry in Factory Setup, and whether the change needs a restart. **[?]**

## How it works

For wired CarPlay the head unit turns its USB port into a device and the iPhone becomes the host; for wired Android Auto the unit stays the host. Wireless sessions of both start over Bluetooth, which hands the phone the hotspot's name and password, and then run over Wi-Fi. [CarPlay and Android Auto](../software/projection.md) has the software involved, the connection sequences, the authentication chip and the commands to watch a session.
