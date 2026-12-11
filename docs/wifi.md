# Wi-Fi

How Wi-Fi works on the OD9: the radio and driver, the network interfaces, where Android keeps its Wi-Fi settings, the country code, and the country picker that `recipes/settings-wifi-country/` adds to the Settings screens. The hotspot used for wireless CarPlay and Android Auto is described in [projection.md](projection.md), and its factory password in [keys-and-passwords.md](keys-and-passwords.md).

Tags: **[OD9]** measured on the tested OD9 (V1.1.80R6), **[JC]** read from JCAC10003 firmware, **[?]** unverified.

## Radio and driver

Wi-Fi, Bluetooth, GPS and FM share one MediaTek **CONSYS** combo chip (`persist.mtk.wcn.combo.chipid` is `0x8127`) that loads `WIFI_RAM_CODE_8127` from `/vendor/firmware` **[OD9]**. The radio is dual-band (`ro.wlan.mtk.wifi.5g=1`) and uses the `gen2` driver (`ro.wlan.gen=gen2`) **[OD9]**. The antennas are carried by the camera cable, and a missing antenna makes the link weak and drop ([hardware.md](hardware.md) section 5.6).

The kernel modules are in `/vendor/lib/modules`: `wmt_drv.ko` for the combo chip, `wmt_chrdev_wifi.ko` and `wlan_drv_gen2.ko` for Wi-Fi, next to the Bluetooth, GPS and FM modules **[JC]**. The `wmt_loader` and `wmt_launcher` services bring the chip up; once `service.wcn.driver.ready` is `yes`, `init.wlan_drv.rc` loads `wmt_chrdev_wifi.ko` and then `wlan_drv_${ro.wlan.gen}.ko` **[JC]**. The framework side is the stock Android 8.1 stack: `wifi-service` in `system_server`, `wificond`, the `android.hardware.wifi@1.0` HAL service and the legacy HAL (`wifi_hal_legacy`), all running on the tested OD9 **[OD9]**.

## Interfaces

| Interface | Use | Source |
|---|---|---|
| `wlan0` | Client Wi-Fi (`wifi.interface`) | **[OD9]** |
| `p2p0` | Wi-Fi Direct (`wifi.direct.interface`); the wireless projection flows do not use it | **[OD9]** |
| `ap0` | Hotspot and tethering (`wifi.tethering.interface`) | **[OD9]** |

ADB over Wi-Fi (TCP 5555) runs on `wlan0`, so turning Wi-Fi off ends the session. After a Wi-Fi off/on the tested OD9 rejoined the same network without input and `adb connect` worked again within about half a minute **[OD9]**.

## Where Wi-Fi settings are kept

| Path | Holds | Source |
|---|---|---|
| `/data/misc/wifi/WifiConfigStore.xml` | Saved networks and passwords | **[OD9]** |
| `/data/misc/wifi/hostapd.conf`, `softap.conf` | Hotspot configuration | **[OD9]** |
| `/data/misc/wifi/p2p_supplicant.conf` | Wi-Fi Direct configuration | **[OD9]** |
| `/vendor/etc/wifi/wpa_supplicant*.conf` | Supplicant defaults and overlays | **[JC]** |
| `persist.jancar.wificountrycode` (in `/data/property`) | Country code override | **[OD9]** |

All of these except the vendor files live in `/data`. The stock recovery erases `/data` after every successful install, which removes the saved networks; the patched recovery in [repacking.md](repacking.md) keeps them. Do not copy `WifiConfigStore.xml` or the hotspot files into a repository, because they hold network names and passwords.

## Country code

The unit tells its Wi-Fi driver which country's radio rules to use. On the tested OD9 the code is `CN`, taken from the bootloader command line, and the stock Settings app has no control for it.

### How the code reaches the driver

`WifiInjector` in `wifi-service` reads the property `persist.jancar.wificountrycode` when the Wi-Fi service is created and falls back to `ro.boot.wificountrycode` only when the first is empty. The result becomes the default of `WifiCountryCode`, which sends it to the driver over the nl80211 vendor command `wifi_set_country_code` (`libwifi-hal`), handled by `mtk_cfg80211_vendor_set_country_code` in `wlan_drv_gen2.ko` **[JC]**. `ro.boot.wificountrycode` comes from the kernel command line and cannot be changed from Android, whereas the `persist.` property lives in `/data/property` and survives reboots and the no-wipe recovery install **[OD9]**.

`/proc/net/wlan/country` reads back the code the driver uses. Setting the property to `MY` on the tested OD9 and rebooting changed it from `CN` to `MY`, and `dumpsys wifi` then logged `CountryCode sent to driver MY` **[OD9]**.

Changing the code of a running system works through `WifiManager.setCountryCode(String, boolean)` (hidden API, Binder transaction 26 of `IWifiManager` on V1.1.80R6, caller needs `CONNECTIVITY_INTERNAL`). Its second argument is ignored by this build's `WifiCountryCode`, so the call is not persistent by itself. While `wlan0` is associated to a network, the call is accepted but the driver keeps the old code: `WifiStateMachine` marks `WifiCountryCode` as not ready in `L2ConnectedState.enter` and ready again in `exit`. After a Wi-Fi off/on the driver reported the new code **[OD9]**. No kernel module reload is needed, because `wlan_drv_gen2.ko` has no module parameters and takes the code at run time **[JC]**.

Whether a running hotspot (`ap0`) keeps its channels until it restarts is untested **[?]**, and so is the effect of a code on the 5 GHz channel list.

### Country list

The driver's regulatory table is `arSupportedRegDomains` in `wlan_drv_gen2.ko`: 23 entries, each with a pointer to an array of two-letter codes and a count, 237 codes in all **[JC]**. `tools/re/wlan_countries.py` prints them; the codes `DF`, `FF` and `UD` sit alone in their own entries and are not countries, which leaves 234. The list includes `CN`, `MY`, `US`, `DE`, `JP`, `AU`, `SG` and `GB`. Which channels and power limits each entry allows is not decoded here **[?]**. A code outside the table has no domain, so the picker offers only table codes.

## Wi-Fi screens in Settings

The launcher's Settings icon opens the Jancar Settings app (`com.jancar.settings`, `/system/priv-app/ivi-settings`). Its first entry, Network (WLAN), opens the Wi-Fi screen of the Android Settings app (`com.android.settings/.Settings$WifiSettingsActivity`, `/system/priv-app/MtkSettings`): an On/Off switch, the saved networks under "Credible access points", the others under "Unknown access points", and a ⋮ menu whose only stock entry is Refresh, added by the MediaTek plugin call `IWifiSettingsExt.customRefreshButton` **[OD9]**.

The Jancar app has a second Wi-Fi view, a floating dialog shown by the service `com.jancar.factorysettings.service.WifiSettingService`, with the "使用WLAN" (use WLAN) switch, the connected network, the list of available networks and a "More Settings" link **[OD9]**. `ConnectSettingFragment` starts that service when its Wi-Fi row is tapped **[JC]**; which on-screen menu leads there was not traced **[?]**. `am startservice -n com.jancar.settings/com.jancar.factorysettings.service.WifiSettingService` shows the dialog directly **[OD9]**.

## Country code picker

`recipes/settings-wifi-country/` adds the picker in both places:

- **Settings → Network → ⋮ → Country code.** A "Country code" entry under Refresh opens a "Wi-Fi country code" list of the 234 codes with country names from `java.util.Locale`, as radio buttons with the current code checked and scrolled into view.
- **The Jancar Wi-Fi dialog.** A "Wi-Fi country code" row under the switch shows the active code and opens the same list.

Choosing a code

- writes `persist.jancar.wificountrycode`,
- calls `setCountryCode`, which both apps may do because they run with the system user id, and
- turns Wi-Fi off and on once when it is enabled, so the driver takes the code even while connected. The unit rejoins the same network by itself.

On the tested OD9 both entries opened the list. Choosing `MY` from either changed the property, the driver and the logged code (`setCountryCode uid=1000`), and the unit reconnected **[OD9]**. After choosing `MY` in the Jancar dialog and rebooting, `MY` was still active **[OD9]**. Clearing the property and setting `CN` again restores the stock state.

### How the patch is built

Neither app ships a `classes.dex`: their code exists only as quickened odex/vdex files, so the recipe deodexes each with baksmali against the V1.1.80R6 framework, applies a small smali diff (the menu entry in `WifiSettings`, the row in `WifiSettingService.initView`), adds the new classes, rebuilds `classes.dex`, re-signs the APK with the AOSP platform test key (`tools/ota/sign_apk.py`; the stock apps carry the same certificate), aligns it (`tools/ota/zipalign.py`) and compiles the odex on the unit as in [boot.md](boot.md). Two builds of `ivi-settings` from the stock image gave byte-identical APK and vdex files on the tested OD9, and odex files that differ **[OD9]**. Build steps are in [repacking.md](repacking.md).

The alignment step is needed for `ivi-settings`. The app loads its native libraries straight from the APK, which works only while each library is stored uncompressed on a 4096-byte boundary, and `sign_apk.py` rewrites the archive without that padding. With the padding missing, `com.jancar.settings` crashed several times during boot on the tested OD9, and the aligned APK starts without a crash **[OD9]**.

An odex left in `/data/dalvik-cache` by an earlier `cmd package compile` belongs to the old APK; ART logs `Dex checksum does not match` for it and runs the APK's dex until the app is compiled again, for example with `cmd package compile -m speed -f com.android.settings` **[OD9]**.
