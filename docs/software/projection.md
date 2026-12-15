---
description: "How wired and wireless Apple CarPlay and Android Auto work inside the Navifly OD9 and other JCAC10003 (AC8227L) head units: the stacks InterconnectAPP selects, MFi authentication, USB roles, the hotspot and the connection sequences."
---

# CarPlay and Android Auto

This page is for developers who want to know how phone projection works on the OD9: the software involved, the USB ports, and how Bluetooth and the Wi-Fi hotspot hand over to each other. The AutoChips (ATC) CarPlay and Android Auto apps ship in the stock image, and a config value, [`InterconnectAPP`](../start/glossary.md#interconnectapp), decides which projection stack is active, so turning them on is a configuration change. [Using CarPlay and Android Auto](../features/carplay-android-auto.md) has the steps for a driver.

The **[OD9]** readings come from the tested OD9 running the V1.1.80R6 system on its own kernel, and the **[code]** facts from the V1.1.80R6 apps and libraries. No phone was connected during the analysis, so every connection sequence below is **[code]** and has not run against a phone.

## Summary

| | CarPlay | Android Auto |
|---|---|---|
| Front-end app | `ivi-CarPlay` (`com.autochips.carplayapp`) | `ivi-AndroidAuto` (`com.google.android.projection.sink`) |
| Engine | `CarplayService` + `carplaypluginservice` (AutoChips) | inside the app + `libautoreceiver_jni.so` |
| Authentication chip | Apple MFi coprocessor ([MFi](#apple-authentication-mfi)) | none |
| Wired: head unit's USB role | **device** (switches role) | **host** (Android Open Accessory) |
| Wired: usable port | USB controller 0 only | any host port **[?]** |
| Wireless: Bluetooth is used for | iAP2 session, authentication, Wi-Fi credentials | Wi-Fi credentials |
| Wireless: data link | head unit's hotspot (`ap0`) | head unit's hotspot (`ap0`), TCP 9527 |
| Head unit Bluetooth during a session | **powered off** by `com.jancar.services` | stays on; A2DP dropped |

## Which stack is active

`/jancar/config/ivi-customer.ini` has `InterconnectAPP=6` on the tested OD9, labelled "4+0": the AutoChips (ATC) CarPlay + Android Auto stack plus the value-`0` mirroring app. **[OD9]**

The factory settings app turns that value into `persist.jancar.filter_dir`, a list of app directories to leave uninstalled, and `keep_dir` in `jac_config.json` lists the survivors. **[code]** On the tested OD9, `ivi-CarPlay`, `CarplayService`, `ivi-AndroidAuto` and `WeLink` (`com.autoai.car.jlink`) are installed. `SpeedPlay` and `EasyConnection` are in the system image but not installed, so they play no part here. **[OD9]**

CarPlay runs through `CarplayService`, which drives three native daemons and the radio chip:

```mermaid
flowchart TB
    CPA["ivi-CarPlay app<br/>UI, hotspot, auto-connect"] --> CPS["CarplayService<br/>(carplay_manager)"]
    CPA -->|"connect / disconnect"| JS["com.jancar.services<br/>audio, radio, BT power"]
    CPS --> PLUG["carplaypluginservice<br/>AirPlay video and audio"]
    CPS --> IAPD["iapd<br/>iAP2 + MFi"] --> MFI["MFi chip<br/>I²C 3, 0x11"]
    CPS --> USBD["usbdaemon<br/>USB role switch"] --> USB0["USB controller 0<br/>dual role"]
    CPS --> RF["CONSYS<br/>Bluetooth + Wi-Fi"]
```

Android Auto carries its protocol inside the app and talks to the hardware directly:

```mermaid
flowchart TB
    AAA["ivi-AndroidAuto app<br/>UI, BT, hotspot, protocol"] --> RF["CONSYS<br/>Bluetooth + Wi-Fi"]
    AAA --> USB0["USB controller 0<br/>dual role"]
    AAA --> USB1["USB controller 1<br/>host only"]
    AAA -->|"connect / disconnect"| JS["com.jancar.services<br/>audio, radio, BT power"]
```

Boot-time processes: `carplaypluginservice`, `iapd` (`vendor.autochips.hardware.iap@1.0-service`, started by `com.jancar.services` through `jancar.iapd.start=1`), `usbdaemon`, `atc_ipod_core` (iPod media), `mdnsd`, `com.autochips.carplay` and `com.autochips.carplayapp`. `dumpsys carplay_manager` shows CarPlay enabled. **[OD9]**

### Turning CarPlay and Android Auto on

`InterconnectAPP` in `ivi-customer.ini` picks the projection stack:

| Value | Stack |
|---|---|
| 0, 1 | Tmax (`钛马星`, Taimaxing) |
| 2 | EasyConn (`亿联`, Yilian) |
| 3 | SpeedPlay (CarPlay + Android Auto) |
| 4 | ATC CarPlay + Android Auto |
| 5 | ATC Android Auto only |
| 6 | "4+0": ATC CarPlay + Android Auto plus the value-`0` mirroring app |
| 7 | "4+2": the ATC stack plus the value-`2` app (EasyConn) **[?]** |

The names in the table are the stacks the firmware can select: Tmax, EasyConn and SpeedPlay are third-party mirroring and projection apps, and ATC is the AutoChips stack described on this page. The ATC binaries (`ivi-CarPlay`, `CarplayService`, `ivi-AndroidAuto`) ship in the stock image, so no new software is needed. The value changes in the factory settings, whose password is in [Keys and passwords](keys-and-passwords.md#codes-the-keypad-accepts), or by editing `/jancar/config/ivi-customer.ini`. The factory settings app turns the value into the `filter_dir` list described above, which decides which apps stay installed. **[code]** For projection, the Deepcuts package changes only this setting ([Deepcuts: what the package changes](firmware-builds.md#deepcuts-what-the-package-changes)).

## Apple authentication (MFi)

CarPlay requires an Apple authentication coprocessor, and the tested OD9 has a working one: **I²C bus 3, address `0x11`**, device version 5. `iapd` read its 908-byte certificate at start-up. **[OD9]** Only the CarPlay path uses it.

- Bus and address come from METAZONE through `libMFICoprocessor.so`; the factory settings write `0x0310` or `0x0311` to index `0x1005C`. **[code]** Flashing another unit's `metazone.bin` can change this.
- `ivi-CarPlay` refuses to enable CarPlay if METAZONE `0x1019B` reads `0x5A5C5050` (its "genuine chip" check). **[code]**
- The device tree also has an `mfi_encrypt` node at I²C 3 `0x62`. `iapd` talks to `0x11` through `/dev/i2c-3`. **[OD9]**

## Wired

### USB controllers

| Controller | sysfs path | Bus | Roles |
|---|---|---|---|
| 0 | `mt_usb/musb-hdrc.0.auto` | `usb1` | host or device (`dual_role_usb/otg`, `/sys/atc2ctl/mode`) |
| 1 | `mt_usb1/musbh-hdrc.2.auto` | `usb2` | host only |

At idle controller 0 is in host mode (`a_host`) and supplies VBUS. **[OD9]**

The physical connector that belongs to controller 0 was not mapped. **[?]** The OD9 has a front USB, a front Type-C and two rear leads (4-pin and 6-pin). A USB stick plugged into each in turn maps them, because `adb shell ls /sys/bus/usb/devices` then shows a `1-1` entry for controller 0, the one wired CarPlay needs, and `2-1` for controller 1. The factory menu's Device Port switch stays on host for this.

### Wired CarPlay

The iPhone becomes the USB host and the head unit becomes a USB device.

1. The iPhone is plugged into controller 0. `CarplayService` has already told `usbdaemon` to watch for it (`setLinkType`, `enbaleCarplay` as the firmware spells it, `enableCarplayAutoSwitch`).
2. `usbdaemon` asks the kernel to swap roles through `/sys/carplay/role`.
3. `sys.usb.config=carplay` puts the controller in `b_peripheral` mode and presents a gadget with two functions, `iap2` and `ncm` (VID `0x0E8D`, PID `0x2019`).
4. iAP2 runs over `/dev/iAP2Dev`; `iapd` answers the authentication challenge with the MFi chip.
5. The `ncm0` network interface comes up. The CarPlay session (video, audio, touch) runs over its IPv6 link-local address.
6. On unplug, `nocarplay` returns the controller to `a_host`.

The whole sequence is read from `init.ac8227l.usb.rc`, `libusbdservice.so` and `CarplayService`. **[code]** At idle `/sys/carplay/carplayenablestatus` reads `needRoleSwitch`. **[OD9]** If a wireless hotspot is up when a wired session connects, the app shuts the hotspot down. **[code]**

### Wired Android Auto

The head unit stays the USB host, using the standard Android Open Accessory handshake:

1. `AndroidAutoService` sees a device attach and checks its vendor ID against a built-in list of phone makers.
2. It sends the AOA control requests: 51 (protocol version), 52 (identification strings `Android` / `Android Auto`), 53 (start).
3. The phone re-enumerates as `18D1:2D00` or `18D1:2D01`.
4. The Android Auto protocol runs over the two bulk endpoints.

The app goes through Android's `UsbManager` with no port filter, which points to either controller working. **[?]** It ignores the attach if the auto-connect switch is off, another projection session is active, or EasyConnection / WeLink is in the foreground. **[code]**

## Wireless

Both protocols pair over Bluetooth first and then move to a Wi-Fi network that the head unit creates; neither uses Wi-Fi Direct. **[code]**

### The hotspot

| Item | Value |
|---|---|
| Interface | `ap0` (client Wi-Fi is `wlan0`) |
| SSID | `CarAP_` + last 5 characters of the serial number |
| Security | WPA2-PSK, factory password in [Keys and passwords](keys-and-passwords.md#defaults) |
| Stored config | 5 GHz band, channel `0` (`/data/misc/wifi/softap.conf`) |
| Overrides | `[Network] HotspotName` / `HotspotPassword` in `ivi-settings.ini`; `HotspotChannel` in `ivi-customer.ini` |

The SSID, band and stored password were read on the tested OD9 **[OD9]**, and the defaults and overrides come from the apps **[code]**. `HotspotChannel=36` is set in the tested OD9's config, while the stored channel is `0`. The Android Auto code advertises 5 GHz only and lists 5745 MHz (channel 149), and CarPlay has 2.4 GHz disabled (`persist.carplay.wirelessCarPlay_2G=false`). The Wi-Fi country code is `CN`; [Wi-Fi](wifi.md#country-code) explains where it comes from and how to change it.

The apps start the hotspot on demand through Android tethering (`ConnectivityManager.startTethering`). **[code]**

Client Wi-Fi while the hotspot is up was not tested. Stock Android 8.1 disconnects the client side when tethering starts, which would drop a home Wi-Fi connection and any ADB session over it for the length of a wireless session. **[?]**

The hotspot ships with a factory password, and the unit's ADB port is open, so the password is worth changing before relying on wireless projection. [Security note](keys-and-passwords.md#security-note) owns that exposure, and [Wi-Fi, hotspot and Bluetooth](../features/wifi-bluetooth.md) has the steps.

### Wireless CarPlay

```mermaid
sequenceDiagram
    participant P as iPhone
    participant H as Head unit
    H->>P: Bluetooth pair / discover
    H->>H: start hotspot ap0
    H->>P: iAP2 over Bluetooth RFCOMM
    P->>H: authentication challenge
    H->>P: MFi certificate + signature
    P->>H: request Wi-Fi configuration
    H->>P: SSID, password, channel, security
    P->>H: join ap0
    H->>P: CarPlay session over Wi-Fi (mDNS, AirPlay)
    H->>H: Bluetooth powered off
```

1. Five seconds after it starts, `ivi-CarPlay` turns Bluetooth on if needed. With no phone connected it starts discovery; it also retries when an A2DP link appears.
2. An iPhone is recognized by its SDP records: iAP2 `00000000-deca-fade-deca-deafdecacafe` and CarPlay `2D8D2466-E14D-451C-88BC-7301ABEA291A`.
3. iAP2 runs over RFCOMM; the head unit both connects out and listens (`CarPlayAcceptSecure`).
4. The iPhone asks for the Wi-Fi details, which `CarplayService` copies from the current hotspot configuration.
5. Once the phone is on `ap0`, `carplaypluginservice` runs the session. It advertises and finds services over mDNS (`_carplay-ctrl._tcp`, `_airplay._tcp`).
6. The app broadcasts `com.jancar.carplay_connected`. `com.jancar.services` records the phone mode, **powers Bluetooth off** and takes over audio from the radio and local players. Calls then travel over Wi-Fi.
7. On disconnect it powers Bluetooth back on, subject to a system state check.

After two failed connection attempts to the same phone the app closes the hotspot. Step 6 also applies to wired CarPlay. While Bluetooth is off, anything else that uses it, such as a Bluetooth OBD adapter, is disconnected. The sequence and these three points are read from the apps. **[code]**

### Wireless Android Auto

```mermaid
sequenceDiagram
    participant P as Android phone
    participant H as Head unit
    P->>H: Bluetooth pair, connect RFCOMM "AndroidAuto"
    H->>H: start hotspot ap0
    H->>P: Wi-Fi version request (5 GHz only)
    H->>P: start request (ap0 IP, port 9527)
    P->>H: Wi-Fi info request
    H->>P: SSID, password, BSSID, WPA2
    P->>H: join ap0, TCP connect to 9527
    H->>P: Android Auto protocol over TCP
```

1. `AndroidAutoService` starts at boot, on a Bluetooth connection or on a phone-mode change, and listens on RFCOMM UUID `4de17a00-52cb-11e6-bdf4-0800200c9a66`.
2. When the phone connects, the app brings up the hotspot and runs the exchange above.
3. It listens on **TCP 9527** with a 16-second accept timeout.
4. Once projecting, it disconnects Bluetooth A2DP so media travels over Wi-Fi. Bluetooth stays powered, and calls use the hands-free (HFP) link.

The sequence is read from the app. **[code]**

## Arbitration, audio and controls

One phone link runs at a time. The global setting `phoneMode` records the active one (`carplay_wried` as the firmware spells it, `carplay_wireless`, `auto_wired`, `auto_wireless`, `Jlink`, `Carbit`), and each app stands down while it names another. It was empty on the idle unit. Auto-connect is on for both (`CarplayAutoConnectSwitch=1`, `AndroidAutoAutomaticSwitch=1`). **[OD9]**

The three points below are read from the apps: **[code]**

- **Audio:** both apps tell `com.jancar.services` when their audio starts and stops, and it mutes or pauses the radio and local players. CarPlay ducks other audio to 25 % and uses the AutoChips microphone processing (`persist.carplay.mic.algorithm=atc`).
- **Steering-wheel and panel keys:** the phone-link key opens the app that `InterconnectAPP` selects; answer and hang-up codes are forwarded into the session.
- **Location:** `CarplayService` passes the head unit's location to the iPhone over iAP2.

CarPlay is configured for 1280×480 at 60 fps, 203×76 mm, in `/data/system/carplay/carplayaccessoryinfo.xml`. **[OD9]** The app rewrites the size from the panel's own, and the 1280×800 in `ro.atc.carplay.video_*` and in the template under `/system/etc/carplay/` are generic defaults. **[code]** The Android Auto video mode was not determined. **[?]**

## Checking a live session

```sh
adb shell dumpsys carplay_manager
adb shell settings get global phoneMode
adb shell su 0 cat /sys/carplay/carplayconnectstatus /sys/atc2ctl/mode
adb shell su 0 ip addr show          # ap0 = hotspot, ncm0 = wired CarPlay
adb logcat -s CarplayDeviceManager CarplayBluetoothAdapter AndroidAutoService AndroidAutoBluetoothAdapter
```

For wireless tests run ADB over a route that survives the client Wi-Fi dropping ([The hotspot](#the-hotspot)), or expect to lose it for the length of the session.

## Not tested

- A CarPlay or Android Auto session with a phone, wired or wireless. **[?]**
- Which physical USB connector belongs to which controller. **[?]**
- Whether `wlan0` stays connected while `ap0` is up. **[?]**
- Whether a hotspot client can reach ADB. **[?]**
- Which video mode Android Auto uses. **[?]**

## How this was read

`CarplayService`, `ivi-CarPlay` and `MtkBluetooth` ship their `classes.dex` and decompile with [jadx](https://github.com/skylot/jadx). `ivi-AndroidAuto`, `com.jancar.services` and `com.jancar.settings` ship only quickened vdex, where jadx drops most method bodies. For those, `tools/re/vdex_carve.py` extracts the DEX and `tools/re/dexcalls.py` lists each method's strings, constants and direct calls. That shows what a method touches but not always in which order or under which condition, so the Android Auto sequence in [Wireless Android Auto](#wireless-android-auto) is the least certain one.
