---
description: "Steering-wheel keys, the CAN box and the Bluetooth OBD adapter on the Navifly OD9 and other JCAC10003 head units: the leads, key learning, the box settings and what has not been tested."
---

# CAN and steering-wheel keys

This page is for drivers who want the steering-wheel keys to control the head unit, or who connect the unit to the car's data bus for door, climate and parking-sensor information. The unit reads the keys in one of two ways, through two resistive leads or through a CAN box, and the car decides which applies.

## On a stock unit

- **Resistive keys.** Cars whose steering-wheel keys change a resistance connect to the unit's KEY1 and KEY2 leads. The unit learns which key is which in the engineering menu or in the key-learning app, `ivi-wheelkeystudy`. **[JC]** The same configuration also lists rotary-knob types. **[JC]**
- **Keys through CAN.** Cars that send key presses on the CAN bus need an external CAN decoder box, which also carries door, climate, radar and reverse-trajectory data to the unit. The vendor's CAN app (`ivi-canbus`, built on the AutoAI stack) handles the box, and the box model is chosen in the car or factory settings. **[JC]**
- **OBD.** The unit has no wired OBD port. It pairs with a Bluetooth ELM327 adapter through the Bluetooth app. **[JC]**

During CarPlay and Android Auto, the phone-link key opens the projection app and the answer and hang-up keys go to the phone session. **[code]**

## What it needs

For resistive keys:

1. Connect each of the car's key lines to its own lead, KEY1 (A9, orange) or KEY2 (A12, brown/violet). The two leads stay separate and are never tied together, as post #52 of the 4pda JCAC10003 FAQ (topic 1080009, listed in [Related projects and credits](../related-projects.md)) reports. **[JC]**
2. Open Settings, then Factory Setup, and enter the factory code ([Keys and passwords](../software/keys-and-passwords.md#codes-the-keypad-accepts)). The page has a key learning entry, where the unit learns the keys. **[JC]**

For a CAN box:

- The box connects to the CAN connector (F1 and F2 on the wiring card, the "Digital TV CAN" connector of the OD9 manual) and talks to the unit over a 3.3 V serial link. **[JC]**
- Choose the box model in the car or factory settings; the Factory Setup page has a CAN entry. **[JC]**

For OBD, plug the ELM327 adapter into the car, start the engine, scan in the Bluetooth app and pair with PIN `1234`, as post #14 of the same FAQ describes. **[JC]**

[Rear connectors and wiring](../hardware/wiring.md) has the pinouts and the wire colours.

## Improving it

The docs describe no modification of the key or CAN functions. One side effect matters for a Bluetooth OBD adapter: during a CarPlay session the unit powers Bluetooth off, which disconnects the adapter until the session ends ([Using CarPlay and Android Auto](carplay-android-auto.md)). **[code]**

## Not tested

- Key learning and resistive keys: the steps come from the firmware and from forum reports, and the docs record no run on the tested OD9. **[?]**
- A CAN box or an OBD adapter on the tested OD9. **[?]**

## How it works

The resistive leads go to the MCU, the board's separate microcontroller for vehicle signals, which reports key presses to Android ([Hardware overview](../hardware/overview.md), [MCU](../start/glossary.md#mcu)). The CAN box has its own firmware, which the vendor updates from AutoAI servers or by package; the servers and the constants the CAN app holds for them are in [Keys and passwords](../software/keys-and-passwords.md). The key and knob codes are in `ivi-studykey.ini` and the CAN feature switches in `can_config.json` ([Config files](../software/config-files.md)).
