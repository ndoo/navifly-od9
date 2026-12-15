---
description: "Stop Google Play services from using a CPU core on a Navifly OD9 (JCAC10003, AC8227L, Android 8.1) by adding the missing columns to its phenotype.db with a script over ADB: steps, check, undo and measurements."
---

# Play services settings loop

This page is for drivers whose unit has Google Play services and feels slow from the moment it boots: on Android 8.1, Play services 26.48.32 and 26.49.31 retry one failing database query without end and keep about one of the unit's four cores busy. A script that adds the missing columns to the database stops the loop, and it needs no package.

## What it changes

From boot onward Play services spends about 50 CPU-seconds per minute on the retry loop, a quarter of the CPU of a unit whose boot is already CPU-bound ([Where the time goes](../software/boot-time.md#where-the-time-goes)). After the fix it uses close to none. **[OD9]**

The script changes one file on the unit, `/data/data/com.google.android.gms/databases/phenotype.db`, which stores the feature flags Google's servers set for Play services ([Phenotype](../start/glossary.md#phenotype)). Nothing in `/system` changes.

## Which units it applies to

The loop was measured on the tested OD9 running V1.1.80R6, with Play services 26.48.32 installed in `/system` by `recipes/debloat-optimize/stage.sh --gms` and 26.49.31 installed over it as an update. **[OD9]** To see whether your unit has it, run the command under [Check the result](#check-the-result) before changing anything: a unit with the loop shows about 50 CPU-seconds per minute. Units without Play services, and units whose Play services do not loop, can skip this page.

## What it needs

- ADB with root on the unit ([Connecting and dumping](../guides/dumping.md)).
- The repository on the computer with `adb` and `python3`, or the `tools/` image ([Build environment](../start/build-environment.md)).

## Build

Nothing is built: `tools/unit/gms_phenotype.sh` runs from the repository. The optional [boot job](boot-job.md), which applies the same change at every boot, is built and installed as a package.

## Install

Run the script with `patch`. It stops Play services, copies the database to the computer, keeps the original in a backup directory, writes the patched file back with its owner and SELinux label, and starts Play services again: **[src]**

```sh
tools/unit/gms_phenotype.sh <unit-ip> patch                # keeps the original in ./phenotype-backup/
```

The backup holds the unit's Google account names, so keep it private.

## Check the result

Read the CPU time of the process, in ticks of 10 ms, a minute apart. With the fix the two readings differ by close to nothing, and with the loop by about 5000 ticks:

```sh
adb -s <unit-ip>:5555 shell 'p=$(pidof com.google.android.gms); cut -d" " -f14,15 /proc/$p/stat; sleep 60; cut -d" " -f14,15 /proc/$p/stat'
```

The load average is no guide here. It stays near 9 with or without the loop, because Linux also counts kernel threads waiting in the uninterruptible `D` state, and about nine vendor kernel threads (`MTZ_Thread`, `hang_detect`, `led_kthread`, `disp_captureovl` and others) wait in that state all the time, while `top` shows the CPU idle. **[OD9]**

## Undo

Write the saved database back:

```sh
tools/unit/gms_phenotype.sh <unit-ip> restore              # writes ./phenotype-backup/phenotype.db back
```

On a unit that runs the [boot job](boot-job.md#undo), remove the job first, or it patches the database again at the next boot.

## Measurements

All results are from the tested OD9 running V1.1.80R6 with Play services 26.49.31. **[OD9]**

With the stock database, Play services used about 50 CPU-seconds per minute, close to one of the four cores, from boot onward. The log repeated `Committing snapshot for com.google.android.gms.phenotype failed, retrying` from `PhenotypeFlagCommitter`, caused by `SQLiteException: no such column: experiment_state_id` in the query `SELECT EXISTS (SELECT NULL FROM config_packages WHERE name = ?1 AND experiment_state_id IS ?2)`.

With the database patched by the script, after each of three reboots:

- Play services used 0 CPU-seconds in a 60 s window one to two minutes after boot, and the retry message was absent from the log.
- The older-layout queries that join `config_packages` with `experiment_states` found two columns named `experiment_state_id` and logged `ambiguous column name: experiment_state_id` about 35 times in two bursts during start-up, then stopped.
- `Retrieving snapshot for com.google.android.gms.phenotype failed` was logged once per boot. With the stock database that snapshot did not complete either.

Deleting the database stops the loop only until Play services rebuilds and syncs it: with Play services stopped and the database deleted, Play services rebuilt it with the older layout and the loop started again, at about 63 CPU-seconds per minute.

With the [boot job](boot-job.md) installed, starting from a database that Play services had rebuilt with the older layout:

- On the first boot after the install the job added the five columns 7.9 s after power-on, and the first Play services process started at 20.9 s. No retry message appeared. Play services used 38 CPU-seconds in the window one to two minutes after boot on one install of the job and 6 CPU-seconds on another.
- On the next boot Play services used 0.9 CPU-seconds in the same window, and a 60 s log taken afterwards showed no retry, `no such column` or `ambiguous column` message.

## Not tested

- Other Play services versions and the stock V1.1.80R6 copy of Play services. **[?]**
- Whether a Play services update migrates or rebuilds the database and brings the loop back. **[?]**
- The cause of the first-boot load of 6 to 38 CPU-seconds with the boot job was not traced. **[?]**

## How it works

The `config_packages` table of the database on the unit has the older layout, which keeps the current state in `committed_experiment_state_id` and joins `experiment_states` for the rest. **[OD9]** The Play services code carries both this layout and a newer one with the columns `experiment_state_id`, `flags_content`, `experiment_token`, `server_token` and `serving_version`, created with `CREATE TABLE IF NOT EXISTS`, which leaves an existing older table unchanged. The failing query belongs to the newer layout, while the other queries still use the older one. **[OD9]**

`tools/unit/gms_phenotype.sh` adds the five newer columns to the existing table and copies `committed_experiment_state_id` into `experiment_state_id`, using `tools/unit/phenotype_columns.py` on the computer. **[src]** The [boot job](boot-job.md#how-it-works) makes the same change on the unit itself.
