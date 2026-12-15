---
description: "A 0–50 volume scale in single 1.25 dB chip steps for the Navifly OD9 and other JCAC10003 (AC8227L) head units with a TM2313 sound processor, installed with the DSP recipe, and how to convert and restore a unit's saved volumes."
---

# A 0–50 volume scale

This page is for drivers who find the stock volume steps uneven at low levels: it describes the 0–50 volume scale that the [DSP sound app](index.md) recipe installs, how to convert a unit's volume settings when installing it, and how to go back. Developers will find the stock volume table and the service that reads it in [Audio software](../../software/audio.md).

The unit has a PT2313-class sound processor, which the firmware calls TM2313 ([Sound processor](../../hardware/audio.md)). The measurements on this page were taken on the tested OD9 running V1.1.80R6.

## What it changes

The stock scale runs from 0 to 40 and moves in uneven steps of 2.5–5 dB below index 10 ([Audio software](../../software/audio.md)). The recipe gives the master, call and ring volumes, which share one table, a scale from 0 to 50 in which every index above 0 is one 1.25 dB chip step **[src]**:

- Index 0 mutes (volume code 63), and index *n* is code 50 − *n*, from −61.25 dB at 1 to 0 dB at 50.
- A stock index maps to the 0–50 index with the same chip code, and stock index 1 becomes 1. The defaults become 28 for the master and ring volumes and 34 for calls, and the stock maximum 40 becomes 50.
- The stock table's quietest step is code 51, two codes below index 1 of this scale. Codes 52–62 are left out, since the stock table never uses them.

In a car with the tested OD9 every code down to 62 was audible, and the quietest level in practical use was about code 43, which is index 7 on this scale. **[OD9]**

The change has three parts **[src]**:

| Part | Change |
|---|---|
| `ivi-services` (`ivi-services.diff`) | the master, call and ring volume ranges go from 0–40 to 0–50, with their defaults moved to the matching levels |
| `/system/etc/ivi-config.ini` | `BD37534VolumeCurve` in `[Audio]` gets 51 entries; the key is named after another chip because the firmware shares it between the code for both chips |
| `/system/etc/ivi-customer.ini` | `DefaultVolumeMaster`, `MaxSafeVolume`, `MinSafeVolume` and, where present, `DefaultVolumeBluetooth` move to the new scale |

On the unit, the copies of the two ini files in `/jancar/config` and the saved volumes in the service's `Audio.xml` are converted the same way.

## Which units it applies to

It applies to units on V1.1.80R6 whose vendor audio service drives a TM2313, the same units as the [DSP sound app](index.md#which-units-it-applies-to), and it is part of that recipe: `recipes/dsp/dsp.plan` carries the service and the config files together. **[src]** It was installed on the tested OD9 and on a second OD9 in a car. **[OD9]**

## What it needs

It needs what the [DSP sound app](index.md#what-it-needs) needs, and in addition **[src]**:

- `adb`, `python3` and `sha256sum` on the computer, for `recipes/dsp/volume_jancar.sh`;
- a new or empty backup directory, which receives the unit's files before conversion;
- a unit without volume keys in `/jancar/config/config_append/ivi-config-append.txt` or `ivi-customer-append.txt`, because those files override single keys and the script refuses such a unit.

## Build

There is no separate build: `recipes/dsp/stage.sh` edits the two ini files of the system image with `recipes/dsp/volume_conf.py`, and `recipes/dsp/ivi-services.sh` builds the service ([DSP sound app](index.md#build)). **[src]**

`volume_conf.py` has one mode for each file that holds a volume, and each mode expects a file on the stock 0–40 scale **[src]**:

- `config` writes the 51-entry `BD37534VolumeCurve` into `ivi-config.ini`.
- `customer` maps the default, safe and Bluetooth volumes in `ivi-customer.ini`.
- `prefs` maps the saved master, call and ring volumes (keys `10`, `12`, `13`) in the service's `Audio.xml`.

## Install

The package carries the `/etc` copies of the config files. A unit reads its `/jancar/config` copies first, and it keeps its saved volumes in `/data/user_de/0/com.jancar.services/shared_prefs/Audio.xml`, which the running service rewrites from memory on every change. `volume_jancar.sh` therefore converts all three on the unit as the last step of the install. **[src]**

1. Push the package and write `/cache/recovery/command` as [Building your own package](../../guides/repacking.md) describes, and stop before `adb reboot recovery`.
2. Run the conversion in place of that reboot:

   ```sh
   recipes/dsp/volume_jancar.sh <unit-ip> <backup-dir>
   ```

   The script saves the unit's three files to the backup directory and converts each one that is still on the 40-step scale. It pauses the service while it writes and checks them, so that the service cannot save its old values over them, and resumes the service before it reboots into recovery.

3. The unit installs the package and boots with the new scale. Keep the backup directory for the way back.

The service is resumed before the reboot because a unit whose service stayed paused across the reboot was reset by the MCU and did not install the package. **[OD9]**

Two vendor mechanisms can bring the stock files back afterwards: a config import from the factory menu and the USB `AutoUpdate` copy both write files into `/jancar/config`. **[JC]** After either, run `volume_jancar.sh` again without a recovery command: it converts the config files and reboots normally. It leaves the saved volumes alone when the installed service is the 0–50 build, which it recognises by the `classes.dex` hash in `ivi-services.sh`, and it stops without a reboot when no file needs converting. **[src]**

## Check the result

After the install the tested OD9 showed the following **[OD9]**:

- The volume bar ran from 0 to 50, and the volume keys stopped at 50.
- After a cold boot the master volume was 28.
- Each master index from 1 to 50 set its own chip code, one code apart.

## Undo

Going back to the stock service restores the backup in the same step of that install **[src]**:

1. Build and push a package with the stock service and config files, and write the recovery command.
2. In place of `adb reboot recovery`, run:

   ```sh
   recipes/dsp/volume_jancar.sh --restore <unit-ip> <backup-dir>
   ```

The two belong together because each service misreads the other's files. A stock service would read `DefaultVolumeMaster=28` as its own index 28, which is code 8 and 17.5 dB louder than its default, and would find saved values above 40 outside its range. **[?]** In the other direction, a 0–50 service without the curve falls back to the built-in table, whose entries after index 40 are zeros, so indices 41–50 of all three volumes play at full volume. **[JC]**

## Measurements

With the recipe on the tested OD9 **[OD9]**:

- **One code per index.** Each master index from 1 to 50 set its own chip code, one code apart and below 50 − *n* by the source's pre-volume. With the DSP correction loaded, Music sat 13 codes lower, so indices 37–50 gave code 0 for Music, and the radio sat 6 codes lower.
- **Limits.** Indices above 50 were refused, and stepping down to index 0 ramped the chip to `0x3F`.
- **Boot volume.** At index 28 the radio gave `0x10`, as stock index 10 did.
- **In a car** with a second OD9, the steps from 1 to 50 sounded even and the boot volume 28 matched the stock default by ear.
- **Conversion.** `volume_jancar.sh` converted the `/jancar/config` files during an install and stopped without a reboot when run again on the converted unit. On a unit whose patched service still had the 0–40 range it also converted the saved volumes.
- **Paused service.** When the service was still paused at the reboot into recovery, the MCU reset the unit; the package was not installed and `/system` was unchanged.

The vendor's volume screens follow the service **[JC]**:

- The volume pages of the audio settings app and of Settings take each slider's maximum from the service, and their Reset buttons set the service's defaults.
- The boot volume range dialogs in both apps take their maximum from the master volume and write `MinSafeVolume` and `MaxSafeVolume` into `/jancar/config/ivi-customer.ini`, so the values they store are on the scale of the running service.
- The factory menu's master volume adjustment writes `MasterVolumeAdjust` (0–121) into the same file, and no code in the service reads that key.

With a service built for a 0–63 range, the sliders of the volume page and the boot volume range dialog showed 0–63, and Reset set the service's defaults for the master and call volumes. **[OD9]**

## Not tested

- The level during a call. **[?]**
- The conversion of saved volumes on a unit with the stock service. **[?]**
- How a stock service behaves with converted files left in place. **[?]**

## How it works

The vendor service looks each volume index up in a table of chip codes and accepts a replacement table from `ivi-config.ini` when it has exactly one entry per index; [Audio software](../../software/audio.md) describes the table, the override and the pre-volume that is subtracted per source. The recipe widens the range in the service and supplies a 51-entry table. The DSP app reads the range from the service and computes its loudness overlay from code 50 − *n* when the range is 0–50. **[src]**
