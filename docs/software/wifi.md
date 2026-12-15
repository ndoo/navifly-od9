---
description: "The Android side of Wi-Fi on the Navifly OD9 (JCAC10003, Android 8.1): the framework stack and network interfaces, where settings are kept, how the country code reaches the driver, and the Wi-Fi screens of the Settings apps."
---

# Wi-Fi software

This page is for developers who work on the Android side of Wi-Fi on the Navifly OD9: the framework stack and the network interfaces, where the settings are kept, how the Wi-Fi country code reaches the driver and which codes the driver knows, and the two Wi-Fi screens of the Settings apps. The chip and its kernel modules are in [Wi-Fi, Bluetooth, GPS and FM radio](../hardware/radio.md). The hotspot used for wireless CarPlay and Android Auto is in [CarPlay and Android Auto](projection.md#the-hotspot), and its factory password in [Keys and passwords](keys-and-passwords.md#defaults). A country picker for the Settings screens is the [Wi-Fi country code picker](../modifications/wifi-country-picker.md) modification. The measurements were taken on the tested OD9 running V1.1.80R6.

## Framework and interfaces

The framework side is the stock Android 8.1 stack: `wifi-service` in `system_server`, `wificond`, the `android.hardware.wifi@1.0` HAL service and the legacy HAL (`wifi_hal_legacy`), all running on the tested OD9. **[OD9]** It creates three interfaces on the combo chip. **[OD9]**

| Interface | Property | Use |
|---|---|---|
| `wlan0` | `wifi.interface` | Client Wi-Fi |
| `p2p0` | `wifi.direct.interface` | Wi-Fi Direct; the wireless projection flows do not use it |
| `ap0` | `wifi.tethering.interface` | Hotspot and tethering ([The hotspot](projection.md#the-hotspot)) |

ADB over Wi-Fi (TCP 5555) runs on `wlan0`, so turning Wi-Fi off ends the connection. After a Wi-Fi off and on, the tested OD9 rejoined the same network without input and `adb connect` worked again within about half a minute. **[OD9]** [Keys and passwords](keys-and-passwords.md) covers what the open ADB port and the hotspot expose.

## Where Wi-Fi settings are kept

| Path | Holds | Source |
|---|---|---|
| `/data/misc/wifi/WifiConfigStore.xml` | Saved networks and passwords | **[OD9]** |
| `/data/misc/wifi/hostapd.conf`, `softap.conf` | Hotspot configuration | **[OD9]** |
| `/data/misc/wifi/p2p_supplicant.conf` | Wi-Fi Direct configuration | **[OD9]** |
| `/vendor/etc/wifi/wpa_supplicant*.conf` | Supplicant defaults and overlays | **[JC]** |
| `persist.jancar.wificountrycode` (in `/data/property`) | Country code override | **[OD9]** |

All of these except the vendor files live in `/data`, so an install that erases `/data` removes the saved networks ([Stock recovery behaviour](update-mechanism.md#stock-recovery-behaviour)), and the [patched recovery](../modifications/recovery-nowipe.md) keeps them. Do not copy `WifiConfigStore.xml` or the hotspot files into a repository, because they hold network names and passwords.

## Country code

The unit tells its Wi-Fi driver which country's radio rules to use. On the tested OD9 the code is `CN`, taken from the bootloader command line, and the stock Settings app has no control for it. **[OD9]**

### How the code reaches the driver

`WifiInjector` in `wifi-service` reads the property `persist.jancar.wificountrycode` when the Wi-Fi service is created and falls back to `ro.boot.wificountrycode` only when the first is empty. The result becomes the default of `WifiCountryCode`, which sends it to the driver over the nl80211 vendor command `wifi_set_country_code` (`libwifi-hal`), handled by `mtk_cfg80211_vendor_set_country_code` in `wlan_drv_gen2.ko`. **[JC]** `ro.boot.wificountrycode` comes from the kernel command line and cannot be changed from Android, whereas the `persist.` property lives in `/data/property` and survives reboots and the no-wipe recovery install. **[OD9]**

`/proc/net/wlan/country` reads back the code the driver uses. Setting the property to `MY` on the tested OD9 and rebooting changed it from `CN` to `MY`, and `dumpsys wifi` then logged `CountryCode sent to driver MY`. **[OD9]**

Changing the code of a running system works through `WifiManager.setCountryCode(String, boolean)` (hidden API, Binder transaction 26 of `IWifiManager` on V1.1.80R6, caller needs `CONNECTIVITY_INTERNAL`). This build's `WifiCountryCode` ignores the second argument, so the call is not persistent by itself. While `wlan0` is associated to a network, the call is accepted but the driver keeps the old code: `WifiStateMachine` marks `WifiCountryCode` as not ready in `L2ConnectedState.enter` and ready again in `exit`. After a Wi-Fi off/on the driver reported the new code. **[OD9]** No kernel module reload is needed, because `wlan_drv_gen2.ko` has no module parameters and takes the code at run time. **[JC]**

### Country list

The driver's regulatory table is `arSupportedRegDomains` in `wlan_drv_gen2.ko`: 23 entries, each with a pointer to an array of two-letter codes and a count, 237 codes in all. **[JC]** `tools/re/wlan_countries.py` prints them. The codes `DF`, `FF` and `UD` sit alone in their own entries and are not countries, which leaves 234, among them `CN`, `MY`, `US`, `DE`, `JP`, `AU`, `SG` and `GB`. A code outside the table has no domain. **[JC]**

## Wi-Fi screens in Settings

The launcher's Settings icon opens the Jancar Settings app (`com.jancar.settings`, `/system/priv-app/ivi-settings`). Its first entry, Network (WLAN), opens the Wi-Fi screen of the Android Settings app (`com.android.settings/.Settings$WifiSettingsActivity`, `/system/priv-app/MtkSettings`): an On/Off switch, the saved networks under "Credible access points", the others under "Unknown access points", and a ⋮ menu whose only stock entry is Refresh, added by the MediaTek plugin call `IWifiSettingsExt.customRefreshButton`. **[OD9]**

The Jancar app has a second Wi-Fi view, a floating dialog shown by the service `com.jancar.factorysettings.service.WifiSettingService`, with the "使用WLAN" (use WLAN) switch, the connected network, the list of available networks and a "More Settings" link. **[OD9]** `ConnectSettingFragment` starts that service when its Wi-Fi row is tapped. **[JC]** `am startservice -n com.jancar.settings/com.jancar.factorysettings.service.WifiSettingService` shows the dialog directly. **[OD9]**

## Not tested

- Whether a running hotspot (`ap0`) keeps its channels until it restarts after the country code changes. **[?]**
- The effect of a country code on the 5 GHz channel list, and which channels and power limits each regulatory entry allows. **[?]**
- Which on-screen menu leads to the floating Wi-Fi dialog. **[?]**
