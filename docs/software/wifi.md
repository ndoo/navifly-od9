---
description: "Where the Navifly OD9 (JCAC10003, Android 8.1) keeps its Wi-Fi settings, how the Wi-Fi country code reaches the driver, and the Wi-Fi screens of its Settings apps."
---

# Wi-Fi software

This page covers the Android side of Wi-Fi on the Navifly OD9: where the settings are kept, how the Wi-Fi country code reaches the driver and which codes the driver knows, and the two Wi-Fi screens of the Settings apps. The chip, its modules and the network interfaces are in [Wi-Fi and Bluetooth radio](../hardware/radio.md). The hotspot used for wireless CarPlay and Android Auto is in [CarPlay and Android Auto](projection.md#the-hotspot), and its factory password in [Keys and passwords](keys-and-passwords.md#defaults). A country picker for the Settings screens is the [Wi-Fi country code picker](../modifications/wifi-country-picker.md) modification.

Tags as in [the index](../index.md#confidence-tags); measurements on the tested OD9 running V1.1.80R6.

## Where Wi-Fi settings are kept

| Path | Holds | Source |
|---|---|---|
| `/data/misc/wifi/WifiConfigStore.xml` | Saved networks and passwords | **[OD9]** |
| `/data/misc/wifi/hostapd.conf`, `softap.conf` | Hotspot configuration | **[OD9]** |
| `/data/misc/wifi/p2p_supplicant.conf` | Wi-Fi Direct configuration | **[OD9]** |
| `/vendor/etc/wifi/wpa_supplicant*.conf` | Supplicant defaults and overlays | **[JC]** |
| `persist.jancar.wificountrycode` (in `/data/property`) | Country code override | **[OD9]** |

All of these except the vendor files live in `/data`. The stock recovery erases `/data` after every successful install ([Stock recovery behaviour](update-mechanism.md#stock-recovery-behaviour)), which removes the saved networks, and the [patched recovery](../modifications/recovery-nowipe.md) keeps them. Do not copy `WifiConfigStore.xml` or the hotspot files into a repository, because they hold network names and passwords.

## Country code

The unit tells its Wi-Fi driver which country's radio rules to use. On the tested OD9 the code is `CN`, taken from the bootloader command line, and the stock Settings app has no control for it.

### How the code reaches the driver

`WifiInjector` in `wifi-service` reads the property `persist.jancar.wificountrycode` when the Wi-Fi service is created and falls back to `ro.boot.wificountrycode` only when the first is empty. The result becomes the default of `WifiCountryCode`, which sends it to the driver over the nl80211 vendor command `wifi_set_country_code` (`libwifi-hal`), handled by `mtk_cfg80211_vendor_set_country_code` in `wlan_drv_gen2.ko` **[JC]**. `ro.boot.wificountrycode` comes from the kernel command line and cannot be changed from Android, whereas the `persist.` property lives in `/data/property` and survives reboots and the no-wipe recovery install **[OD9]**.

`/proc/net/wlan/country` reads back the code the driver uses. Setting the property to `MY` on the tested OD9 and rebooting changed it from `CN` to `MY`, and `dumpsys wifi` then logged `CountryCode sent to driver MY` **[OD9]**.

Changing the code of a running system works through `WifiManager.setCountryCode(String, boolean)` (hidden API, Binder transaction 26 of `IWifiManager` on V1.1.80R6, caller needs `CONNECTIVITY_INTERNAL`). This build's `WifiCountryCode` ignores the second argument, so the call is not persistent by itself. While `wlan0` is associated to a network, the call is accepted but the driver keeps the old code: `WifiStateMachine` marks `WifiCountryCode` as not ready in `L2ConnectedState.enter` and ready again in `exit`. After a Wi-Fi off/on the driver reported the new code **[OD9]**. No kernel module reload is needed, because `wlan_drv_gen2.ko` has no module parameters and takes the code at run time **[JC]**.

Whether a running hotspot (`ap0`) keeps its channels until it restarts is untested **[?]**, and so is the effect of a code on the 5 GHz channel list.

### Country list

The driver's regulatory table is `arSupportedRegDomains` in `wlan_drv_gen2.ko`: 23 entries, each with a pointer to an array of two-letter codes and a count, 237 codes in all **[JC]**. `tools/re/wlan_countries.py` prints them. The codes `DF`, `FF` and `UD` sit alone in their own entries and are not countries, which leaves 234, among them `CN`, `MY`, `US`, `DE`, `JP`, `AU`, `SG` and `GB`. Which channels and power limits each entry allows is not decoded here **[?]**. A code outside the table has no domain.

## Wi-Fi screens in Settings

The launcher's Settings icon opens the Jancar Settings app (`com.jancar.settings`, `/system/priv-app/ivi-settings`). Its first entry, Network (WLAN), opens the Wi-Fi screen of the Android Settings app (`com.android.settings/.Settings$WifiSettingsActivity`, `/system/priv-app/MtkSettings`): an On/Off switch, the saved networks under "Credible access points", the others under "Unknown access points", and a ⋮ menu whose only stock entry is Refresh, added by the MediaTek plugin call `IWifiSettingsExt.customRefreshButton` **[OD9]**.

The Jancar app has a second Wi-Fi view, a floating dialog shown by the service `com.jancar.factorysettings.service.WifiSettingService`, with the "使用WLAN" (use WLAN) switch, the connected network, the list of available networks and a "More Settings" link **[OD9]**. `ConnectSettingFragment` starts that service when its Wi-Fi row is tapped **[JC]**; which on-screen menu leads there was not traced **[?]**. `am startservice -n com.jancar.settings/com.jancar.factorysettings.service.WifiSettingService` shows the dialog directly **[OD9]**.
