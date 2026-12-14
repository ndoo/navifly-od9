---
description: "Stop Google Play services from using a CPU core on a Navifly OD9 (JCAC10003, AC8227L, Android 8.1) by adding the missing columns to its phenotype.db, by hand or with a boot job."
---

# Play services settings loop

On Android 8.1, Play services 26.48.32 and 26.49.31 retry one failing query against their [Phenotype](../start/glossary.md#phenotype) settings database without end and keep about one of the unit's four cores busy. This page explains the cause, a script that adds the missing columns to the database, and the boot job in `recipes/boot-job/` that applies the same change at every boot.

Tags as in [the index](../index.md#confidence-tags); measurements on the tested OD9 running V1.1.80R6 with Play services 26.49.31.

## Why use it

From boot onward Play services spends about 50 CPU-seconds per minute on the retry loop, a quarter of the CPU of a unit whose boot is already CPU-bound ([Boot time](../software/boot-time.md#where-the-time-goes)). After the fix it uses close to none. Units without Play services, or with a Play services version that does not loop, can skip it **[?]**. The fix needs no package: `tools/unit/gms_phenotype.sh` patches the database over ADB ([below](#patching-the-database)). The boot job is for a database that Play services rebuilds, which brings the loop back.

## Recipe

| Field | Value |
|---|---|
| Recipe directory | `recipes/boot-job/` (shared with [60 Hz panel timing](panel-60hz.md)); manual route `tools/unit/gms_phenotype.sh` |
| Changes | `/system/etc/init/od9-bootjob.rc`, `/system/framework/od9-bootjob.dex`; at each boot the job alters `/data/data/com.google.android.gms/databases/phenotype.db` |
| Partitions written | `ANDROID` by the package (plus your own `BOOTIMG` and `LOGO`, as in every [hybrid package](../start/glossary.md#hybrid-package)); `userdata` by the job on the unit |
| Build inputs | the `apps/dsp` build image (Android SDK); stock V1.1.80R6 `system.img` for the package |
| Needs the unit during build | no |
| Plan file | `bootjob.plan`; its host paths are relative to `recipes/boot-job/` ([Build](panel-60hz.md#build)) |
| Depends on / conflicts with | — / — |
| Unit-side steps | — (the manual route runs `gms_phenotype.sh` instead of a package) |
| Revert | install a package without the two files, then `gms_phenotype.sh <unit-ip> restore` |
| Tested on | V1.1.80R6 with Play services 26.49.31, tested OD9 **[OD9]** |

## The loop

On Android 8.1, Play services 26.48.32 (installed in `/system` with `recipes/debloat-optimize/stage.sh --gms`) and 26.49.31 (installed over it as an update) retry one database query without end. Play services then uses about 50 CPU-seconds per minute, close to one of the four cores, from boot onward. **[OD9]** The log repeats `Committing snapshot for com.google.android.gms.phenotype failed, retrying` from `PhenotypeFlagCommitter`, caused by `SQLiteException: no such column: experiment_state_id` in the query `SELECT EXISTS (SELECT NULL FROM config_packages WHERE name = ?1 AND experiment_state_id IS ?2)`. **[OD9]** Deleting the database stops the loop only until Play services rebuilds and syncs it. **[OD9]** Other Play services versions and the stock V1.1.80R6 copy were not tested. **[?]**

The database is `/data/data/com.google.android.gms/databases/phenotype.db`, which stores Play services' server-set feature flags (Phenotype). Its `config_packages` table on the unit has the older layout, which keeps the current state in `committed_experiment_state_id` and joins `experiment_states` for the rest. **[OD9]** The Play services code carries both this layout and a newer one with the columns `experiment_state_id`, `flags_content`, `experiment_token`, `server_token` and `serving_version`, created with `CREATE TABLE IF NOT EXISTS`, which leaves an existing older table unchanged. The failing query belongs to the newer layout, while the other queries still use the older one. **[OD9]**

## Patching the database

`tools/unit/gms_phenotype.sh` adds the five newer columns to the existing table and copies `committed_experiment_state_id` into `experiment_state_id` (`tools/unit/phenotype_columns.py`). It stops Play services, copies the database to the computer, keeps the original in a backup directory, writes the patched file back with its owner and SELinux label, and starts Play services again. The backup holds the unit's Google account names, so keep it private.

```sh
tools/unit/gms_phenotype.sh <unit-ip> patch                # keeps the original in ./phenotype-backup/
tools/unit/gms_phenotype.sh <unit-ip> restore              # writes ./phenotype-backup/phenotype.db back
```

Results on the tested OD9 with Play services 26.49.31, after each of three reboots: **[OD9]**

- Play services used 0 CPU-seconds in a 60 s window one to two minutes after boot, against about 50 before, and the retry message no longer appears.
- The older-layout queries that join `config_packages` with `experiment_states` now find two columns named `experiment_state_id` and log `ambiguous column name: experiment_state_id` about 35 times in two bursts during start-up, then stop.
- `Retrieving snapshot for com.google.android.gms.phenotype failed` is logged once per boot. That snapshot did not complete before the patch either.

A later Play services update may migrate or rebuild the database and bring the loop back. **[?]** Deleting the database with Play services stopped does bring it back: Play services rebuilt it with the older layout and the loop started again, at about 63 CPU-seconds per minute. **[OD9]**

## At every boot

The boot job in `recipes/boot-job/` applies the same change on the unit at each boot, so a database that Play services rebuilds is fixed again at the next boot. Init starts it at `post-fs-data` through `app_process`, as root in the `shell` domain like the vendor's own boot scripts, which works because SELinux is permissive. It opens the database with Android's own SQLite classes, since the unit has no `sqlite3` binary, and changes it only when `config_packages` has `committed_experiment_state_id` and lacks `experiment_state_id`. It keeps a database in write-ahead-log mode in that mode and gives every file it touches the database's owner, mode and SELinux label back. A missing database or another layout is logged and left alone. The same job writes the panel timing ([The boot job](panel-60hz.md#the-boot-job)), and it is built as described there. It logs under the tag `od9-bootjob`.

Results on the tested OD9 with Play services 26.49.31, starting from a database that Play services had rebuilt with the older layout: **[OD9]**

- On the first boot after the install the job added the five columns 7.9 s after power-on, and the first Play services process started at 20.9 s. No retry message appeared. Play services used 38 CPU-seconds in the window one to two minutes after boot, and 6 CPU-seconds in an earlier install of the same job; this first-boot load was not traced to a cause. **[?]**
- On the next boot the job logged that the table already had `experiment_state_id`. Play services used 0.9 CPU-seconds in the same window, and a later 60 s log showed no retry, `no such column` or `ambiguous column` message.
- The boot was not longer: `boot_progress_enable_screen` came at 18.5–19.1 s and `wm_boot_animation_done` at 19.8–20.4 s, against 20.0 s and 21.3 s on one boot of the same build without the job. The job itself took about 1.5 s when run by hand.
- The audio services and the DSP app started as before, and the crash log stayed empty.

## Checking

To check, read the CPU time of the process, in ticks of 10 ms, a minute apart:

```sh
adb -s <unit-ip>:5555 shell 'p=$(pidof com.google.android.gms); cut -d" " -f14,15 /proc/$p/stat; sleep 60; cut -d" " -f14,15 /proc/$p/stat'
```

The load average stays near 9 with or without the loop, because Linux also counts kernel threads waiting in the uninterruptible `D` state, and about nine vendor kernel threads (`MTZ_Thread`, `hang_detect`, `led_kthread`, `disp_captureovl` and others) wait in that state all the time. `top` shows the CPU idle. **[OD9]**
