---
description: "The MediaTek CONSYS Wi-Fi, Bluetooth, GPS and FM combo chip and the FM/AM tuner of the Navifly OD9 and other JCAC10003 (AC8227L) head units, with the kernel modules that drive the combo chip."
---

# Wi-Fi, Bluetooth, GPS and FM radio

This page is for developers who work on the radio hardware of the Navifly OD9: the combo chip that carries Wi-Fi, Bluetooth, GPS and FM, the separate FM/AM tuner, and the kernel modules and services that bring the combo chip up. The Android side of Wi-Fi (the framework stack, the network interfaces, stored settings and the country code) is in [Wi-Fi software](../software/wifi.md), and the antenna leads are in [Rear connectors and wiring](wiring.md#antennas). The measurements were taken on the tested OD9 running V1.1.80R6.

## Combo chip and driver

Wi-Fi, Bluetooth, GPS and FM share one MediaTek [CONSYS](../start/glossary.md#consys) combo chip (`persist.mtk.wcn.combo.chipid` is `0x8127`) that loads `WIFI_RAM_CODE_8127` from `/vendor/firmware`. **[OD9]** The radio is dual-band (`ro.wlan.mtk.wifi.5g=1`) and uses the `gen2` driver (`ro.wlan.gen=gen2`). **[OD9]** The antennas are carried by the camera cable, and a missing antenna makes the link weak and drop ([Antennas](wiring.md#antennas)).

```mermaid
flowchart TB
    SOC["SoC: AC8227L"]
    COMBO["CONSYS combo<br/>Wi-Fi 2.4 + 5 GHz, Bluetooth, GPS, FM"]
    TUNER["FM/AM tuner"]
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

The kernel modules are in `/vendor/lib/modules`: `wmt_drv.ko` for the combo chip, `wmt_chrdev_wifi.ko` and `wlan_drv_gen2.ko` for Wi-Fi, next to the Bluetooth, GPS and FM modules. **[JC]** The `wmt_loader` and `wmt_launcher` services bring the chip up, and once `service.wcn.driver.ready` is `yes`, `init.wlan_drv.rc` loads `wmt_chrdev_wifi.ko` and then `wlan_drv_${ro.wlan.gen}.ko`. **[JC]**

## Tuner

The FM/AM tuner is a separate chip. `ivi-radio-cfg.ini` holds seek thresholds for the NXP6686, the NXP6856 and the SAA7708L, the parts the firmware supports ([chips referenced by the firmware](overview.md#chips-referenced-by-the-jcac10003-firmware-v1180r6)). **[JC]** Which part the tested OD9 carries has not been read from the board. **[?]**

The tuner's audio reaches the sound processor on the same input as the SoC's audio ([Signal path](audio.md#signal-path)). **[OD9]** Where the two are combined has not been traced. **[?]**
