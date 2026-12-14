---
description: "The MediaTek CONSYS Wi-Fi, Bluetooth, GPS and FM combo chip of the Navifly OD9 and other JCAC10003 (AC8227L) head units, its kernel modules and network interfaces."
---

# Wi-Fi and Bluetooth radio

This page describes the radio side of Wi-Fi on the Navifly OD9: the combo chip that carries Wi-Fi, Bluetooth, GPS and FM, the kernel modules that drive it, and the network interfaces Android creates on it. How Android stores its Wi-Fi settings and chooses the country code is in [Wi-Fi software](../software/wifi.md), and the antenna leads are in [Rear connectors and wiring](wiring.md#antennas).

Tags as in [the index](../index.md#confidence-tags); measurements on the tested OD9 running V1.1.80R6.

## Radio and driver

Wi-Fi, Bluetooth, GPS and FM share one MediaTek [CONSYS](../start/glossary.md#consys) combo chip (`persist.mtk.wcn.combo.chipid` is `0x8127`) that loads `WIFI_RAM_CODE_8127` from `/vendor/firmware` **[OD9]**. The radio is dual-band (`ro.wlan.mtk.wifi.5g=1`) and uses the `gen2` driver (`ro.wlan.gen=gen2`) **[OD9]**. The antennas are carried by the camera cable, and a missing antenna makes the link weak and drop ([Antennas](wiring.md#antennas)).

```mermaid
flowchart TB
    SOC["SoC: AC8227L"]
    COMBO["CONSYS combo<br/>Wi-Fi 2.4 + 5 GHz, Bluetooth, GPS, FM"]
    TUNER["Tuner NXP6686<br/>FM/AM"]
    WANT["Wi-Fi/BT antenna leads<br/>E2 / E10, on the camera cable"]
    GANT["GPS antenna"]
    RANT["Radio antenna<br/>booster fed from A10"]
    CHIP["Sound processor, input 1"]
    SOC --- COMBO
    COMBO --- WANT
    COMBO --- GANT
    SOC --- TUNER
    TUNER --- RANT
    TUNER --> CHIP
```

The tuner's audio reaches the sound processor on the same input as the SoC's audio; where the two are combined has not been traced ([Signal path](audio.md#signal-path)).

The kernel modules are in `/vendor/lib/modules`: `wmt_drv.ko` for the combo chip, `wmt_chrdev_wifi.ko` and `wlan_drv_gen2.ko` for Wi-Fi, next to the Bluetooth, GPS and FM modules **[JC]**. The `wmt_loader` and `wmt_launcher` services bring the chip up; once `service.wcn.driver.ready` is `yes`, `init.wlan_drv.rc` loads `wmt_chrdev_wifi.ko` and then `wlan_drv_${ro.wlan.gen}.ko` **[JC]**. The framework side is the stock Android 8.1 stack: `wifi-service` in `system_server`, `wificond`, the `android.hardware.wifi@1.0` HAL service and the legacy HAL (`wifi_hal_legacy`), all running on the tested OD9 **[OD9]**.

## Interfaces

| Interface | Use | Source |
|---|---|---|
| `wlan0` | Client Wi-Fi (`wifi.interface`) | **[OD9]** |
| `p2p0` | Wi-Fi Direct (`wifi.direct.interface`); the wireless projection flows do not use it | **[OD9]** |
| `ap0` | Hotspot and tethering (`wifi.tethering.interface`); see [the hotspot](../software/projection.md#the-hotspot) | **[OD9]** |

ADB over Wi-Fi (TCP 5555) runs on `wlan0`, so turning Wi-Fi off ends the session. After a Wi-Fi off/on the tested OD9 rejoined the same network without input and `adb connect` worked again within about half a minute **[OD9]**.
