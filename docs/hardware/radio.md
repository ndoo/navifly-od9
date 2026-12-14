# Wi-Fi and Bluetooth radio

## Radio and driver

Wi-Fi, Bluetooth, GPS and FM share one MediaTek **CONSYS** combo chip (`persist.mtk.wcn.combo.chipid` is `0x8127`) that loads `WIFI_RAM_CODE_8127` from `/vendor/firmware` **[OD9]**. The radio is dual-band (`ro.wlan.mtk.wifi.5g=1`) and uses the `gen2` driver (`ro.wlan.gen=gen2`) **[OD9]**. The antennas are carried by the camera cable, and a missing antenna makes the link weak and drop ([hardware.md](overview.md) section 5.6).

The kernel modules are in `/vendor/lib/modules`: `wmt_drv.ko` for the combo chip, `wmt_chrdev_wifi.ko` and `wlan_drv_gen2.ko` for Wi-Fi, next to the Bluetooth, GPS and FM modules **[JC]**. The `wmt_loader` and `wmt_launcher` services bring the chip up; once `service.wcn.driver.ready` is `yes`, `init.wlan_drv.rc` loads `wmt_chrdev_wifi.ko` and then `wlan_drv_${ro.wlan.gen}.ko` **[JC]**. The framework side is the stock Android 8.1 stack: `wifi-service` in `system_server`, `wificond`, the `android.hardware.wifi@1.0` HAL service and the legacy HAL (`wifi_hal_legacy`), all running on the tested OD9 **[OD9]**.

## Interfaces

| Interface | Use | Source |
|---|---|---|
| `wlan0` | Client Wi-Fi (`wifi.interface`) | **[OD9]** |
| `p2p0` | Wi-Fi Direct (`wifi.direct.interface`); the wireless projection flows do not use it | **[OD9]** |
| `ap0` | Hotspot and tethering (`wifi.tethering.interface`) | **[OD9]** |

ADB over Wi-Fi (TCP 5555) runs on `wlan0`, so turning Wi-Fi off ends the session. After a Wi-Fi off/on the tested OD9 rejoined the same network without input and `adb connect` worked again within about half a minute **[OD9]**.
