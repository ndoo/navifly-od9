---
description: "What a Navifly OD9 or other JCAC10003 head unit does when ACC is cut and when it returns: the 6 s and 11 s timers, the two passes that stop apps, AutoChips quick boot and its broadcasts, and the delayed power cut by the MCU."
---

# Ignition off and quick boot

This page is for developers who need to know what runs when the ignition (ACC) is cut, which apps survive it, and what happens when ACC returns. Quick boot is AutoChips' name for Android standby: the system goes to sleep with its memory kept and wakes without a reboot. The driver's view is in [Ignition off and standby](../features/ignition.md).

Three parts share the work. `com.jancar.services` follows ACC and decides when to sleep, the Android framework carries AutoChips' quick-boot additions, and the [MCU](../start/glossary.md#mcu) reports ACC and holds the timer for the later power cut. The sequence below was read from the V1.1.80R6 apps and framework, for the platform class the tested OD9 uses (`Platform_AutoChips_8227l_8229B`, see [Service state and IDs](audio.md#service-state-and-ids)). Its times are the constants in that code, and other board IDs select classes with other values.

```{mermaid}
flowchart TB
    A["0 s: MCU reports ACC off<br>mute, backlight off"] --> B{"ACC back<br>within 6 s?"}
    B -- yes --> C["Backlight on, sound back<br>nothing was stopped"]
    B -- no --> D["6 s: long-off<br>radio, media, amplifier off<br>first app-stop pass<br>MCU gets the power-cut time"]
    D --> E["11 s: Android goes to sleep<br>QB_POWEROFF, then SCREEN_OFF<br>Wi-Fi, Bluetooth, GPS off<br>second app-stop pass"]
    E --> F["Standby, memory kept"]
    F -- "ACC returns" --> G["QB_POWERON<br>resume without a reboot"]
    F -- "sleep time runs out" --> H["MCU cuts the power<br>next start is a cold boot"]
```

## When ACC is cut

### 0 s: short-off

The MCU sends its ACC state over the serial port `/dev/ttyMT1` as command `0`, where data `1` means on, and `IVICore.onEventAcc` in `com.jancar.services` handles the change. **[code]** On ACC off it does the following at once: **[code]**

- It sets the global setting `accStatus` to 0 and broadcasts `com.jancar.services.action.acc` with the boolean extra `acc`.
- It remembers the app in the foreground, mutes the sound and switches the backlight off through GPIO 28.
- It starts a 6 s timer.

Apps, the radio, Wi-Fi and Bluetooth keep running during these 6 s. When ACC returns before the timer ends, the service cancels it, switches the backlight on, mutes for 100 ms and resumes media. **[code]**

### 6 s: long-off

When the timer ends, `IVICore.onAccLongOff` shuts the car functions down in this order: **[code]**

1. It powers off audio and media, then the radio and its antenna feed, the external amplifier output and the fast-charge output.
2. It runs the first app-stop pass ([Which apps are stopped](#which-apps-are-stopped)) and tells the projection apps that the ignition is off.
3. It starts a 5 s timer for Android's sleep.
4. It sends the MCU the sleep time as command `0xF1` ([The power cut](#the-power-cut)) and the power-off command `1` with the data `02 00 0D`, and mutes through the MCU.
5. It sets `service.has_enter_acc_long_off` to `1` and broadcasts `com.jancar.services.action.acc_long_off`.

The service also calls `setAirPlanMode(true)` and `setGpsEnable(false)` here, and both methods are empty in this platform class. Wi-Fi, Bluetooth and GPS stay on until the framework's quick-boot step. **[code]**

### 11 s: quick boot

The service calls `PowerManager.goToSleep()`. With `ro.atc_qb_support=1` and `ro.atc.aosp_enhancement=1`, both set on the tested OD9 **[OD9]**, `com.android.server.power.Notifier` adds these steps to Android's own: **[code]**

1. It takes the wake lock `QB_WAKELOCK` and sets `sys.suspend.state` to `2`.
2. It sends the ordered broadcast `autochips.intent.action.QB_POWEROFF`, followed by `SCREEN_OFF`.
3. It releases the wake lock when every receiver of both has finished, after which Android is free to suspend.

The receivers of `QB_POWEROFF` do the remaining work: **[code]**

| Receiver | On `QB_POWEROFF` | On `QB_POWERON` |
|---|---|---|
| `WifiController` | stores whether Wi-Fi was on and takes it down | restores the stored state |
| `BluetoothManagerService` | disables Bluetooth | enables it if it was on before |
| `LocationManagerService` | puts the GNSS provider to sleep and drops its requests | wakes it and applies the requests again |
| `QuickBootManager` | runs the second app-stop pass | starts the remembered app again |
| `CarService` in `com.jancar.services` | | treats the wake as ACC on |

The framework sends these broadcasts for every sleep and wake of Android, whatever caused it. Pressing the Android power key sends `autochips.intent.action.PREQB_POWEROFF` as well, before the sleep, and waits up to 10 s for its receivers; the ACC path does not send it. **[code]** The framework can also drive a GPIO towards the MCU around the sleep, through the service `chg_mcu_val`, when `persist.atc.mcu.qb` is `1`. **[code]** The property is not set on the tested OD9. **[OD9]**

## Which apps are stopped

Two passes force-stop running apps, each with its own list, and an app has to pass both to keep running through a long-off.

| | First pass | Second pass |
|---|---|---|
| When | 6 s after ACC off | 11 s after ACC off, on `QB_POWEROFF` |
| Code | `killThreeApp` in `com.jancar.services` | `doQuickBootPowerOff` in `QuickBootManager` (`com.autochips.quickbootmanager`) |
| Keeps | processes whose name starts with an entry of `accNotKillFilterList` | packages listed as `app_whitelist` in `/system/etc/qb_list.xml`, enabled input methods and the live wallpaper |
| Where the list is | a resource inside `ivi-services.apk` | an XML file in the system image, with no override in `/jancar/config` |

**[code]** The first list keeps names that start with `com.android`, `com.google`, `com.jancar`, `com.autochips`, `com.mediatek`, `com.can` and `system`, together with some projection, voice, navigation and input apps. A second resource, `accKillFilterList`, names three processes that are stopped in spite of a matching prefix: `com.google.android.gms` (Play services), `com.jancar.hicar` and `com.android.soundrecorder`. Each stop is repeated after 1 s. **[code]** The stock `qb_list.xml` holds core Android packages, the Jancar and AutoChips apps and the projection and voice packages. **[JC]**

Both passes use `forceStopPackage`, which spares the processes of persistent apps. An app that was stopped stays stopped until something opens it, because waking from quick boot is no reboot and sends no `BOOT_COMPLETED`. **[code]**

`qb_list.xml` also has `app_yellowlist` entries, five Chinese navigation, news and video apps in the stock file. **[JC]** When one of them is in the foreground, `QuickBootManager` shows the home screen, stops the app, and starts it again 0.5 s after `QB_POWERON`. **[code]** A test broadcast, `autochips.intent.action.KILL_APPS`, runs the second pass alone, and nothing in the V1.1.80R6 system or vendor image outside `QuickBootManager` contains that name. **[code]**

### Keeping your own app running

An app that has to survive the ignition needs one of these: **[code]**

- **Install it as a persistent system app.** Both passes spare it. An update installed with `adb install -r` loses the persistent flag, as [measured with the DSP app](../modifications/dsp/index.md#measurements).
- **Be listed in both places.** An entry in `qb_list.xml` covers the second pass only, so an app whose process name matches no prefix of `accNotKillFilterList` is stopped 5 s earlier by the first.

An app that only has to save its state can listen for `com.jancar.services.action.acc`, which arrives 6 s before the first pass. `QB_POWEROFF` reaches only the apps that passed the first one.

## The power cut

Standby keeps the memory powered from the constant 12 V line (B+). The MCU receives a time after which it cuts the power, and the next start is then a [cold boot](boot-time.md). The time comes from `SmartAccOff` in the `[Global]` section of `ivi-settings.ini`, in minutes, and V1.1.80R6 ships `2880` (two days). **[JC]** The service turns it into a one-byte count of 6-hour steps: **[code]**

| `SmartAccOff` | Choice in Settings → Sleep | Sent to the MCU as `0xF1` |
|---|---|---|
| `1` | Do not sleep | `0`, right after Android's sleep call at 11 s |
| `1440` | 1 day | `4`, at 6 s |
| `2880` | 2 days | `8`, at 6 s |
| `4320` | 3 days | `12`, at 6 s |
| `0` | not offered there; the advanced settings call it "Sleep" | nothing |

The vendor's constant for the value `1` is `POWER_OFF`, so "Do not sleep" means that the unit switches off instead of entering standby. **[code]** The service falls back to the same value when it cannot read the setting. **[code]** The older keys `SmartSleep` and `DeepSleep` in the same file are marked deprecated in the vendor's code, and `com.jancar.services` does not read them. **[code]**

## When ACC returns

A return between 6 s and 11 s cancels the sleep, and the service powers the radio, media and audio up again. **[code]** After 11 s the unit has to wake first:

1. Something wakes Android. The service's own `wakeUp()` only notifies its callbacks and makes no call to the power manager, so the wake comes from outside it. **[code]** Whether the MCU uses the power key, the serial port or another interrupt was not traced. **[?]**
2. `Notifier` sends `autochips.intent.action.PREQB_POWERON`, `SCREEN_ON` and `autochips.intent.action.QB_POWERON`, and sets `sys.suspend.state` to `1` when all three are done. **[code]**
3. `CarService` takes `QB_POWERON` as ACC on and runs `IVICore.onEventAcc`, which clears `service.has_enter_acc_long_off`, lights the screen, tells the MCU that the system is ready, and powers media up. The radio and the sound follow 2.1 s later. **[code]**
4. `Platform.powerOnAudio` initializes the sound chip and applies the saved sound settings ([Audio software](audio.md#service-state-and-ids)). **[JC]**

## Reading the state

Two properties show where a unit is in the sequence:

```sh
adb shell getprop service.has_enter_acc_long_off
adb shell getprop sys.suspend.state
```

The first is `1` from 6 s after ACC off until ACC returns. The second is `0` from boot until the first sleep, `2` after `QB_POWEROFF` and `1` after a wake. **[code]** Both read `0` on the tested OD9 after a boot. **[OD9]** ADB over Wi-Fi ends with the quick-boot step, so reading the later part needs a log that is saved on the unit.

## Not tested

- The sequence and its times on a unit, with a log taken while ACC is cut and returned. **[?]**
- What wakes the SoC when ACC returns. **[?]**
- That the MCU cuts the power after the time it was sent, and what it does when it was sent none. **[?]**
- The current the unit draws from B+ in standby. **[?]**
- Whether the kernel reaches suspend-to-RAM after the wake lock is released, and how long that takes. **[?]**
