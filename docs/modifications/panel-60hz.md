---
description: "Run the Navifly OD9 (JCAC10003, AC8227L) MIPI DSI panel at 60 Hz instead of the stock 55.5 Hz by writing two METAZONE entries over ADB: steps, check, undo and the measured rates."
---

# 60 Hz panel timing

This page is for drivers who want smoother video and scrolling: it gives a DSI clock and a front porch that bring the panel of the Navifly OD9 from its stock 55.5 Hz to 60.008 Hz, and the steps to write them over ADB without a package.

## What it changes

Android draws at the panel's rate while apps and CarPlay video are made for 60 frames per second, so at the stock 55.5 Hz ([The stock refresh rate](../hardware/display.md#the-stock-refresh-rate)) such content loses one frame in every 13. At 60.008 Hz a 60 fps source instead repeats one frame about every 125 s.

The change is two entries in [METAZONE](../start/glossary.md#metazone), the partition the bootloader and kernel read the panel timing from: the DSI clock (`0x101DC`) goes from 142 to 152 MHz and the vertical front porch (`0x101E4`) from 240 to 91 lines. The setting persists across reboots. **[OD9]**

## Which units it applies to

The values fit a panel with the same stock timing as the tested OD9: `0x101da` 4, `0x101dc` 142 and `0x101e4` 240. Read your own entries first ([step 2](#install)), and skip this page if they differ. Two OD9s with these stock values, both running V1.1.80R6 with their own V1.1.64R5 kernel, were measured. **[OD9]**

## What it needs

- ADB with root on the unit ([Connecting and dumping](../guides/dumping.md)).
- A dump that includes `METAZONE` ([Full partition dump](../guides/dumping.md#full-partition-dump)), taken before the first write: it is your only way back if a write goes wrong.
- The `apps/dsp` build image, which has the Android SDK ([Build environment](../start/build-environment.md)).

No firmware package is involved. The optional [boot job](boot-job.md) writes the same two entries at every boot and does need a package.

## Build

Build the `metazone` tool in the `apps/dsp` image:

```sh
docker build -t od9-dsp-build apps/dsp/
docker run --rm -v "$PWD":/work -w /work/tools/unit/metazone od9-dsp-build ./build.sh
```

## Install

1. Copy the tool to the unit:

   ```sh
   adb -s <unit-ip>:5555 push tools/unit/metazone/out/metazone.dex /data/local/tmp/
   ```

2. Read and note your current values. `rc` is the number of bytes read for `get` and 0 for a successful `set`:

   ```sh
   adb -s <unit-ip>:5555 shell su 0 sh -c "'CLASSPATH=/data/local/tmp/metazone.dex app_process /system/bin org.od9.metazone.Metazone get 0x101da 0x101dc 0x101e4'"
   ```

3. Write the clock and the front porch, then reboot, because the timing takes effect at the next boot. The tool writes only the panel entries `0x101DA`–`0x101EA` and reads each value back: **[src]**

   ```sh
   M="CLASSPATH=/data/local/tmp/metazone.dex app_process /system/bin org.od9.metazone.Metazone"
   adb -s <unit-ip>:5555 shell su 0 sh -c "'$M set 0x101dc 152; $M set 0x101e4 91'"
   adb -s <unit-ip>:5555 reboot
   ```

After the reboot the picture looks as before and touch works. **[OD9]**

## Check the result

Measure the refresh rate with `tools/unit/panel_hz.sh`, which counts the display engine's per-frame interrupt (`disp-color` in `/proc/interrupts`) and times it with the unit's own clock. A 120 s run resolves about ±0.008 Hz and a 600 s run about ±0.002 Hz, and the tested OD9 gave 60.008 Hz:

```sh
tools/unit/panel_hz.sh <unit-ip> 600
```

## Undo

Write the values you noted in step 2 and reboot; for the stock timing of the tested OD9 that is `0x101dc 142` and `0x101e4 240`. On a unit that runs the [boot job](boot-job.md#undo), remove the job first, or it writes 152 and 91 again at the next boot.

## Measurements

On the tested OD9, a DSI clock of **152 MHz** with a vertical front porch of **91** lines refreshes the panel at **60.008 Hz** (36011 frames in 600.1 s), and touch reported no errors at 153 MHz. **[OD9]** A second OD9 with the same stock values measured 55.467 Hz with the stock timing (6661 frames in 120.09 s) and 60.008 Hz with 152/91 (7207 frames in 120.10 s), with a normal picture and working touch. **[OD9]**

With the boot job installed on the tested OD9 and the stock values written back by hand beforehand, the panel measured 55.479 Hz over 120 s on the first boot, when the job wrote the entries, and 60.013 Hz (7207 frames in 120.09 s) on the next. **[OD9]**

The PLL takes whole megahertz and the porch takes whole lines, and one line changes the rate by about 0.045 Hz, so no setting gives exactly 60.000 Hz. Each clock was measured, and `frequency × vtotal` was taken as constant at that clock to find its best front porch. **[OD9]**

| DSI clock, MHz | Front porch | Measured | Best front porch, predicted |
|---|---|---|---|
| 149 | 67 | 59.853 Hz | 64: 59.985 Hz |
| 150 | 75 | 59.906 Hz | 73: 59.993 Hz |
| 152 | 91 | 60.008 Hz | 91 (measured) |
| 152 | 92 | 59.958 Hz (120 s) | |
| 153 | 101 | 59.975 Hz (120 s) | |
| 154 | 109 | 59.629 Hz | 100: 60.012 Hz |
| 155 | 117 | 59.679 Hz | 109: 60.017 Hz |

The rows marked 120 s were measured over 120 s (±0.008 Hz) and the others over 600 s (±0.002 Hz). 152/91 is the closest measured setting. The predicted 150/73 is about as close but below 60 Hz, where a 60 fps source gets ahead of the panel and frames are dropped. At 60.008 Hz a 60 fps source falls behind by one frame about every 125 s, and the panel then shows one frame twice; this interval is calculated from the measured rate.

## Not tested

- The predicted front porches in the last column of the table were not measured. **[?]**
- A clock or porch that a panel does not accept may leave the screen blank or garbled; ADB over Wi-Fi would still work then, so the old values could be written back. **[?]**
- The Factory Setup panel option may write these entries again, which is the case the boot job is for. **[?]**
- Panels with other stock values. **[?]**

## How it works

[LK](../start/glossary.md#lk) and the kernel read the panel timing from `METAZONE` at boot, which is why a written value applies only after a reboot. [Timing entries in METAZONE](../hardware/display.md#timing-entries-in-metazone) lists the entries and their format, and [Panel link](../hardware/display.md#panel-link) describes the MIPI DSI link the clock belongs to. The `tools/unit/metazone/` tool reads and writes the entries through the platform's `com.autochips.metazone.AtcMetazone` class, run with `app_process`. **[src]**
