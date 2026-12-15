---
description: "A boot job for the Navifly OD9 (JCAC10003, AC8227L) that writes the 60 Hz panel timing and repairs the Play services settings database at every boot: build, install, check and undo."
---

# Boot job

This page is for drivers who use the [60 Hz panel timing](panel-60hz.md) or the [Play services settings loop](play-services-loop.md) fix and want the unit to apply them by itself at every boot. Both fixes can be applied once by hand over ADB; the job in `recipes/boot-job/` brings them back after something undoes them.

## What it changes

At every boot the job does two things: **[src]**

- It writes the panel's DSI clock and front porch for 60 Hz into [METAZONE](../start/glossary.md#metazone), the partition the bootloader and kernel read the panel timing from, where the two entries hold their stock values. The timing therefore comes back after something else, such as the Factory Setup panel option, writes the stock values. **[?]**
- It adds the missing columns to Play services' `phenotype.db` where the table has the older layout, so a database that Play services rebuilds is repaired at the next boot.

The package adds two files to `/system`, `/system/etc/init/od9-bootjob.rc` and `/system/framework/od9-bootjob.dex`, and writes `ANDROID`, plus your own `BOOTIMG` and `LOGO` as every [hybrid package](../start/glossary.md#hybrid-package) does. On the unit the job writes `METAZONE` entries `0x101DC` and `0x101E4` and the file `/data/data/com.google.android.gms/databases/phenotype.db`.

## Which units it applies to

The job was tested on the tested OD9 with V1.1.80R6 and Play services 26.49.31. **[OD9]** Each half acts only on the state it was written for and leaves anything else unchanged and logged: **[src]**

- The panel half writes 152 MHz and 91 lines only where an entry holds the stock value of the tested OD9 (142 or 240). A unit with another panel timing keeps it.
- The database half changes the table only when `config_packages` has `committed_experiment_state_id` and lacks `experiment_state_id`. A unit without Play services, or with another layout, is left alone.

Read your panel's entries before you install the job ([Timing entries in METAZONE](../hardware/display.md#timing-entries-in-metazone)): with the stock values of the tested OD9, the job changes the refresh rate.

## What it needs

- The `apps/dsp` build image, which has the Android SDK ([Build environment](../start/build-environment.md)).
- The stock V1.1.80R6 `system.img` and the rest of the package inputs from [Building your own package](../guides/repacking.md).
- A dump that includes `METAZONE` ([Connecting and dumping](../guides/dumping.md)).

The build runs on the computer alone.

## Build

Build the image once, then compile the job in it. `build.sh` writes `out/od9-bootjob.dex`, and `bootjob.plan`, whose host paths are relative to `recipes/boot-job/`, puts it and the init file into the system image:

```sh
docker build -t od9-dsp-build apps/dsp/
docker run --rm -v "$PWD":/work -w /work/recipes/boot-job od9-dsp-build ./build.sh
```

[Choose modifications](../guides/repacking.md#choose-modifications) in the package guide combines `bootjob.plan` with the plans of other recipes and builds the package.

## Install

Install the package as [Building your own package](../guides/repacking.md) describes. The recipe has no further step on the unit. A timing the job writes takes effect at the following boot, so the first boot after the install still runs at the old refresh rate.

## Check the result

The job logs one line for each half under the tag `od9-bootjob`:

```sh
adb -s <unit-ip>:5555 logcat -d -s od9-bootjob
```

On the tested OD9, with the stock timing written back by hand and a database that Play services had rebuilt with the older layout before the install: **[OD9]**

- On the first boot the job logged `clock 142 MHz, front porch 240 -> 152 MHz, 91` at 7.6 s after power-on, with both entries read back as written, and it added the five database columns at 7.9 s.
- On the next boot it logged `left unchanged` for the timing and that the table already had `experiment_state_id`.

The panel rate and the Play services CPU time are checked as [60 Hz panel timing](panel-60hz.md#check-the-result) and [Play services settings loop](play-services-loop.md#check-the-result) describe.

## Undo

Install a package without `/system/etc/init/od9-bootjob.rc` and `/system/framework/od9-bootjob.dex`. Removing the job removes both fixes' protection at once: the timing and the database stay as the job last left them until something changes them, and neither is repaired at boot after that.

To return to the stock state as well, remove the job first and then follow the Undo section of each page. Writing the stock timing while the job is installed does not last, because the job changes it back at the next boot.

## Measurements

On the tested OD9 running V1.1.80R6 with Play services 26.49.31: **[OD9]**

- The job took about 1.5 s when run by hand.
- With the job, `boot_progress_enable_screen` came at 18.5–19.1 s and `wm_boot_animation_done` at 19.8–20.4 s. One boot of the same build without the job gave 20.0 s and 21.3 s.
- The audio services and the DSP app started as before, and the crash log stayed empty.

These boot times compare one build with and without the job. The page that recorded them does not say which other modifications that build carried, so they are not comparable with the figures in [Debloat and boot-time patch](debloat-optimize.md#measurements). **[?]**

## Not tested

- A panel with other stock values: the job leaves it unchanged by design, and no such unit ran it. **[?]**
- Play services versions other than 26.49.31 with the job installed. **[?]**

## How it works

Init starts the job at `post-fs-data` through `app_process`, as root in the `shell` domain like the vendor's own boot scripts, which works because SELinux is permissive. **[src]**

For the panel, it reads `0x101dc` and `0x101e4`, writes 152 and 91 only where an entry holds its stock value, then flushes and reads both back. It never writes another entry. [Display](../hardware/display.md) describes the entries and the panel link.

For the database, it opens `phenotype.db` with Android's own SQLite classes, since the unit has no `sqlite3` binary. It keeps a database in write-ahead-log mode in that mode and gives every file it touches the database's owner, mode and SELinux label back. A missing database is logged and left alone. [Play services settings loop](play-services-loop.md#how-it-works) explains the columns.
