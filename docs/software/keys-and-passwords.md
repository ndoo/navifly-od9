---
description: "Navifly OD9 and JCAC10003 factory codes (1234, 5678, 56789), the iviconfig.zip password, the AOSP test signing keys, vendor servers and default hotspot password, all as shipped in the stock firmware."
---

# Keys and passwords

This page is for developers who need the codes, keys and default credentials that JCAC10003 firmware (the Navifly OD9 and its rebadges) ships with: the factory-menu codes and where to type them, the archive and config passwords, the public signing keys, the vendor server endpoints with their embedded credentials, and the factory defaults (hotspot, OBD pairing, T-Box host). Every value here is identical in each copy of the stock firmware, so it is shared on purpose. The vendor keys protect nothing on the unit, and the open ADB port together with the factory hotspot password exposes the unit until the password is changed ([Security note](#security-note)). Drivers who only want to change the hotspot password find the steps in [Wi-Fi, hotspot and Bluetooth](../features/wifi-bluetooth.md).

On this page **[JC]** means read from the V1.1.80R6 apps and not typed on a screen.

## Security note

ADB listens on TCP 5555 without a key prompt, and `su 0 <command>` from the shell gives root **[OD9]**. The hotspot the unit creates for wireless phone projection uses WPA2 with the factory password `12345678` and an SSID built from the serial number (`CarAP_` plus its last five characters) **[OD9]**. If a client of the hotspot (`ap0`) can reach port 5555, anyone who joins the hotspot can become root on a device that sits on the car's CAN bus; that reachability was not tested **[?]**. On any Wi-Fi network the unit joins as a client (`wlan0`), ADB answers on port 5555 **[OD9]**.

Set a new `HotspotPassword` before using wireless projection (see [Defaults](#defaults)), and keep the unit off networks you do not control. The factory code `1234` and the keys below also give anyone with physical access the factory menus and the means to build a package the unit accepts, so treat the head unit as an unlocked device.

## GUI codes

The numeric keypad that asks for a code belongs to the **Settings** app (`com.jancar.settings`, home-screen label "Settings", entry `com.jancar.settings/.ui.activity.MainActivity`). The checks below were read from `ivi-settings` in V1.1.80R6 **[JC]**; the components resolve on an OD9 running V1.1.80R6 **[OD9]**. Components are exported, so each target can also be started from ADB without the code:

```sh
adb shell am start -n <package>/<activity>
```

### Reaching the keypad

The keypad title is "Please input a password" and it takes up to 8 digits. It appears in one of two forms, depending on the Settings layout; which one an OD9 shows is not checked **[?]**.

- Settings, then the side list entry **Factory Setup**.
- Settings, then **More Settings**, then the **Factory Settings** tile, which opens the keypad as a dialog. The tile label on an OD9 was not read **[?]**.

The keypad screen itself starts from ADB with:

```sh
adb shell am start -n com.jancar.settings/.ui.activity.FactoryPasswordActivity
```

### Codes the keypad accepts

| Code | Opens | App label | Menu path | Component |
|---|---|---|---|---|
| `1234` (value of `Password` in `[Global]` of `ivi-settings.ini`; the ini comment calls it the advanced-settings password) | Factory Setup: touch calibration, key learning, panel, reverse source, CAN, radio region, boot logo, config import/export, device port | Settings (title "Factory Settings") | Keypad (above) | `adb shell am start -n com.jancar.settings/com.jancar.factorysettings.ui.activity.FactorySettingsActivity` |
| `5678` | Stock Android Settings (MediaTek build) | Settings | Keypad | `adb shell am start -n com.android.settings/.Settings` |
| `12345` | Same screen as `5678` on AC8227L | Settings | Keypad | `adb shell am start -n com.android.settings/.Settings` |
| `56789` | "Advanced" page: switches driven by `[Global]` of `ivi-settings.ini` (log, hand-brake mode, rear display, USB ADB, MCU data debug, microphone, sleep, others) | Settings (page title "Advanced") | Keypad | `adb shell am start -n com.jancar.settings/.ui.activity.AdvancedActivity` |
| `112233` | Second factory page ("other settings"); contents not checked **[?]**. Only the side-list keypad takes it, not the dialog form | Settings | Keypad (Factory Setup list entry) | `adb shell am start -n com.jancar.settings/com.jancar.factorysettings.ui.activity.FactoryOtherSettingsActivity` |
| `8765` | Re-opens the Settings app | Settings | Keypad | `adb shell am start -n com.jancar.settings/.ui.activity.MainActivity` |

`1234` is a default: the keypad compares the input with the configured password and falls back to `1234` when none is set. Changing `Password=` in `/jancar/config/ivi-settings.ini` therefore changes the code for the factory page, and the fixed codes in the table stay valid. `1234` and its Device Port switch were used on an OD9 **[OD9]**; the other rows are **[JC]**. The same factory page also holds the "Configuration Import and Export" entry, which writes the `iviconfig.zip` described below.

### Gestures and dial codes

| Code | Opens | App label | Where it is entered | Component |
|---|---|---|---|---|
| Five-finger long press | Touch calibration ("Touch Calibration") | Settings | Any screen. `com.jancar.services` starts it when `TriggerTouchCheck=true` in `[Platform]` of `ivi-config.ini` (set in V1.1.80R6). Whether the OD9 platform class overrides this was not checked **[?]** | `adb shell am start -n com.jancar.settings/com.jancar.factorysettings.ui.activity.TouchCheckActivity` |
| `*#*#0755#*#*` | `x.jancar.go.MainGo`; purpose not checked **[?]** | Settings | A dialer that sends the secret-code broadcast; which dialer on the OD9 does so (for example the Bluetooth phone app) was not checked **[?]** | `adb shell am start -n com.jancar.settings/x.jancar.go.MainGo` |
| `*#*#685564#*#*` | MediaTek logger (`com.mediatek.mtklogger`/`.MainActivity`). The logger package is absent on an OD9, so nothing opens **[?]** | Settings (receiver) | As above | `adb shell am start -n com.mediatek.mtklogger/.MainActivity` |
| `*#*#685564*NN#*#*` (`11`, `01`, `17`, `07`) | Start or stop logging through the logger's `ADB_CMD` broadcast; the meaning of `NN` was not established **[?]** | Settings (receiver) | As above | none (broadcast) |
| `*#*#685564*0000#*#*` | Deletes the `mtklog` folder on the internal storage | Settings (receiver) | As above | none (broadcast) |

The dial codes are handled by `com.jancar.settings.recv.SecretBroadcastReceiver`, which listens for `android.provider.Telephony.SECRET_CODE` with the scheme `android_secret_code`; the manifest on an OD9 lists the hosts `685564`, `685564*11`, `685564*01`, `685564*17`, `685564*07`, `685564*0000` and `0755` **[OD9]**.

A five-finger touch also starts an `ATCUPG` service package from a USB stick; [Update mechanism](update-mechanism.md) describes that route.

### Other codes

| Code | Where | Notes |
|---|---|---|
| `889090` | Launcher password popup (`com.jancar.launcher.page.Page_PopPassword`) | Accepted only when the launcher's customer value is `73`; the OD9 value was not checked (`CustomerId=1` in `ivi-settings.ini`) **[?]**. Creates `/jancar/zlauncher_config.ini` and disables the status-bar drag |
| `333111`, `111333` | Legacy `PvCansetFragment` in `ivi-settings` | Starts `com.xygala.pvcanset`, which is not installed on an OD9 **[?]** |

### Codes that belong to other units

The keypad in V1.1.80R6 compares only against the configured password plus `5678`, `8765`, `12345`, `56789` and `112233`. Codes reported elsewhere (`8888`, `3368`, `1617`, `126`, `000000`, `7890` plus the hour, date-derived codes) belong to other ODMs or other firmware families and do nothing here **[JC]**. On TS/Junsun AC8227L units the codes differ in meaning: `8888` opens the factory menu, `7788` the MediaTek EngineerMode and `5678` a boot-logo window; see `ACCESS-CODES.md` in [ebjerk01/android-headunit-re](https://github.com/ebjerk01/android-headunit-re).

## Archive and config crypto

| What | Value | Where it applies | Notes |
|---|---|---|---|
| ZipCrypto password | `jancar` | `AutoUpdate/config/iviconfig.zip` in update packages, and the same zip the factory page exports | A constant in `ConfigImportExportFragment` and `AutoUpdateUtils` of `ivi-settings` **[JC]**. Extract with `unzip -P jancar iviconfig.zip`. ZipCrypto is the legacy zip cipher, so the password protects nothing. Menu path: Settings, Factory Setup (`1234`), "Configuration Import and Export". Component of the factory page: `adb shell am start -n com.jancar.settings/com.jancar.factorysettings.ui.activity.FactorySettingsActivity` |
| AES key `car20230717key00` | AES-128, `AES/ECB/PKCS5Padding` | `com.jancar.ota.util.AesUtil` (`decryptFile`, `decryptFileBuffer`) in `ivi-OTA` | **[JC]**. Which files the OTA app decrypts with it was not established **[?]** |

## Signing keys

Both keys are part of AOSP and public. Fetch each file from the Oreo MR1 branch with `?format=TEXT` and decode it:

```sh
B=https://android.googlesource.com/platform/build/+/refs/heads/oreo-mr1-release/target/product/security
for f in testkey.pk8 testkey.x509.pem platform.pk8 platform.x509.pem; do
  curl -s "$B/$f?format=TEXT" | base64 -d > "$f"
done
```

| Key | Files | Certificate fingerprint | What it signs on the unit |
|---|---|---|---|
| AOSP test key | [`testkey.pk8`](https://android.googlesource.com/platform/build/+/refs/heads/oreo-mr1-release/target/product/security/testkey.pk8), [`testkey.x509.pem`](https://android.googlesource.com/platform/build/+/refs/heads/oreo-mr1-release/target/product/security/testkey.x509.pem) | SHA-1 `61:ED:37:7E:85:D3:86:A8:DF:EE:6B:86:4B:D8:5B:0B:FA:A5:AF:81`; SHA-256 `A4:0D:A8:0A:59:D1:70:CA:A9:50:CF:15:C1:8C:45:4D:47:A3:9B:26:98:9D:8B:64:0E:CD:74:5B:A7:1B:F5:DC` | The OTA `update.img` (otacert). Recovery installs a repacked package signed with it; a hybrid package built and signed this way installed on an OD9 **[OD9]** |
| AOSP platform key | [`platform.pk8`](https://android.googlesource.com/platform/build/+/refs/heads/oreo-mr1-release/target/product/security/platform.pk8), [`platform.x509.pem`](https://android.googlesource.com/platform/build/+/refs/heads/oreo-mr1-release/target/product/security/platform.x509.pem) | SHA-1 `27:19:6E:38:6B:87:5E:76:AD:F7:00:E7:EA:84:E4:C6:EE:E3:3D:FA`; SHA-256 `c8a2e9bccf597c2fb6dc66bee293fc13f2fc47ec77bc6b2b0d52c11f51192ab8` | The vendor system apps (`ivi-settings`, `ivi-services`, `ivi-OTA`, `ivi-AndroidAuto`, `CarplayService` and others, checked on V1.1.80R6). An APK signed with `platform.pk8` receives the platform signature, and with `sharedUserId="android.uid.system"` runs as the system user **[JC]** |

Both fingerprints above were computed from the files fetched from the URLs shown and match the certificate in the firmware. The media, shared and networkstack keys were not checked **[?]**. How the two keys are used to build a package is in [Building your own package](../guides/repacking.md) and [How the update packages are built](packages.md), and the OTA format and the update flow are in [Update mechanism](update-mechanism.md#updateimg-format).

## Network services and credentials

The firmware has no full-system image URL; the network side updates apps and sub-components. Querying a vendor server sends your `deviceId`, device type and version fields, so probe read-only from a throwaway context and push nothing to them.

### Jancar app OTA

Base host `47.107.34.247` (Aliyun, Shenzhen), plain HTTP. The host is the default in `com.jancar.ota.nohttp.ActionConfig` and is overridden by `HttpIp` under `[Ota]` in `ivi-config.ini`; an empty `HttpIp` disables the check (the Deepcuts package does this) **[JC]**.

| Endpoint | Purpose |
|---|---|
| `http://47.107.34.247/AppUpdate/AppUpdateServlet?keyword=` | List app updates |
| `http://47.107.34.247/AppUpdate/AppUpdateServlet?packageName=<pkg>` | Query one app |
| `http://47.107.34.247/AppUpdate/DownloadServlet?id=<id>` | Download an app package |
| `http://47.107.34.247/AppUpdate/UploadCanLogServlet` | Upload CAN logs |

The request carries `deviceId`, `deviceType`, `mcuType` and `mcuVersion` **[JC]**; whether it also carries a software version field (`softVersion`) was not established **[?]**. No secret or signature constant was found for these servlets, so the requests are plain query parameters **[JC]**. The URL shapes come from the code and have not been run for this page.

### AutoAI (CAN box and ads)

Constants in `com.autoai.domain.ad.ADConstantValues` of `ivi-canbus`, plain `static final` strings **[JC]**:

| Group | App-ID | App secret | Base URL | Ad slot |
|---|---|---|---|---|
| `RELEASE_AD_*` | `q14rp4aa` | `485c6798940b9c8c50269cc18147002da25784a4` | `http://adsapi.dou8.autoai.com/` | `89792924` |
| `RELEASE_TEST_AD_*` | `cjla02wx` | `c04f101c7a52477539422440616dbfe528458b30` | `http://adsapi.dou8.autoai.com/` | `47831850` |
| `TEST_AD_*` | `q14rp4aa` | `485c6798940b9c8c50269cc18147002da25784a4` | `http://adsapi.test-dou8.autoai.com/` | `89792924` |
| Car news (`APP_ID_CAR_NEWS`, `SECRET_CAR_NEWS`) | `qz1o6cx7` | `465a89ce5a5602c0b6bbc4e6fe81e90d5f9aca9d` | none in the constants | `43150825` |
| `DEFAULT_APP_SECRET` | none | `5a13c3d1c0cf7f5ef1a6fbd055a29514a3a49676` | none | none |

The request-signing method that uses these secrets was not traced **[?]**.

### Other endpoints

| Host | Used by | Purpose |
|---|---|---|
| `http://apiota.carbit.com.cn`, `http://apirecord.carbit.com.cn/api/record` | `EasyConnection` (CarBit) | CarPlay/mirroring component OTA and telemetry |
| `https://welink-rs.autoai.com/saic/ap32` | `WeLink` | Resource download |
| `register.txzing.com` | `TXZ*` | Voice-assistant registration |
| `android.bugly.qq.com`, `rqd.uu.qq.com` | `SpeedPlay` | Tencent Bugly crash reporting |

No credentials for these hosts were found in the apps **[?]**. `SpeedPlay` (Bugly) and `EasyConnection` (CarBit) are not installed at `InterconnectAPP=6` **[JC]**.

## Defaults

| Item | Value | Notes |
|---|---|---|
| ADB | TCP 5555, no authentication | Shell is `uid=2000`; `su 0 <command>` runs as root. `ro.adb.secure=1` appears in the vendor props but is bypassed **[OD9]** |
| Hotspot SSID | `CarAP_` + last 5 characters of the serial number | Interface `ap0`, 5 GHz **[OD9]** |
| Hotspot password | `12345678` (WPA2-PSK) | Default in `InitUtil.initHotspotConfig` of `ivi-settings`; overrides are `HotspotName` and `HotspotPassword` in `[Network]` of `/jancar/config/ivi-settings.ini` and `HotspotChannel` in `ivi-customer.ini` (`factory_hotspot_channel_settings`, "5G Channel Settings"). The V1.1.80R6 `ivi-settings.ini` sets none of the first two, and `PortableHotSpotVisible=false` hides the hotspot page, so the ini is the place to change it **[JC]**. Whether the ini replaces a password already stored in `softap.conf` was not tested **[?]** |
| Factory password | `1234` | `Password=` in `[Global]` of `ivi-settings.ini` **[OD9]** |
| OBD adapter | Bluetooth ELM327, PIN `1234` | Paired through the Bluetooth app; `1234` is the usual ELM327 default PIN **[JC]** |
| T-Box host | `192.168.100.1` | `TBoxHost` under `[TBox]` (`DEF_TBOX_HOST` in `IVIConfig`) **[JC]** |
| Vendor OTA host | `47.107.34.247` | `HttpIp` under `[Ota]` in `ivi-config.ini` **[JC]** |

To change the hotspot password, add `HotspotPassword=<8 or more characters>` under `[Network]` in `/jancar/config/ivi-settings.ini` (the unit's config partition `jancar`, or the `ivi-settings.ini` inside `iviconfig.zip` of an `AutoUpdate` package). The Settings strings reject hotspot passwords shorter than 8 characters **[JC]**.

The hotspot's place in the wireless CarPlay and Android Auto flow is in [The hotspot](projection.md#the-hotspot), debug and service access in [Connecting and dumping](../guides/dumping.md), and the file map of `/jancar/config` in [Config files](config-files.md).
