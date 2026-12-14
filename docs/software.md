# Navifly OD9 — Software

The OD9 runs Android 8.1 (API 27) on kernel 3.18.79, and the Android 13/15, 2 GB RAM and 32 GB storage figures it advertises come from config strings in `ivi-customer.ini`. This page covers the OS identity and the spoof, the partition table, the boot chain and kernel builds, the Jancar app and service stack, the config file map, and a Play services database loop. Updating is in [updating.md](updating.md), and keys, passwords and factory codes are in [keys-and-passwords.md](keys-and-passwords.md).

Unless noted, facts come from the unpacked `JCAC10003-OC2-V1.1.80R6-251118_0756` package (files under `reference/firmware/V1.1.80R6/`). Tags:

- **[OD9]** confirmed on an OD9, including what the tested unit (running `V1.1.64R5`) showed over ADB.
- **[JC]** from JCAC10003 firmware or dumps.
- **[AC]** general AC8227L fact.
- **[?]** unverified.

## 1. OS identity and the spoofing

| Property | Value | Meaning |
|---|---|---|
| `ro.build.version.sdk` | **27** | **real OS = Android 8.1 (Oreo)** |
| `ro.build.version.release` | `12` | cosmetic; not the real version |
| `ro.build.id` | `SP1A.210812.016.A1` | cosmetic (an Android 12 id) |
| `ro.build.version.security_patch` | `2021-10-05` | |
| `ro.build.fingerprint` | `alps/full_evb3561sv_w_65_m0/evb3561sv_w_65_m0:6.0/MRA58K/1763423853:user/release-keys` | contains a bogus "6.0" |
| kernel | **`Linux version 3.18.79+ (jac0416@jacxp) gcc 6.3.1 Linaro 2017.05`** | read from `boot.img` |
| `ro.build.type` / tags | `user` / `release-keys` | V1.1.80R6 is a `user` build (older dumps were `userdebug`) |
| `ro.mediatek.version.branch` | `alps-mp-o1.mp5` | MTK Oreo branch |
| `ro.product.device` | `8227L_demo` | the updater's device gate (`pre-device`) |
| `ro.product.version` | `JCAC10003-OC2-20412011210` | fixed across all builds |

**The on-screen Android version / RAM / storage are set in config, not in the OS.** `reference/firmware/V1.1.80R6/config/ivi-customer.ini` holds:

- `CustomAndroidVersion=15` — the version the Settings "About" screen shows.
- `CustomRAM=`, `CustomROM=`, `ORIGIN_RAM_SIZE=`, `ORIGIN_ROM_SIZE=` — RAM/storage shown (blank here ⇒ built-in default spoof). The `/proc/meminfo` RAM inflation seen on older builds is a kernel-level patch.
- `CustomCpuInfo=`, `CustomSystemVersionPrefix=`, `CustomMCUVersionPrefix=`, `SystemVersionCompanyName=` — other cosmetic identity overrides.

So the true machine is **Android 8.1 / kernel 3.18.79 / ~1 GiB RAM**, dressed up as "Android 15 / 2 GB". This matters for app compatibility (API 27) and for security (2021 patch level, test-keys, permissive SELinux). **[JC]**

## 2. Partitions

From `update.img`'s `scatter.txt` (`reference/firmware/V1.1.80R6/scatter.txt`); block device `/dev/block/platform/soc/11230000.mmc/by-name/<NAME>`. The scatter file also lists `preloader` (eMMC boot0), `pgpt` and `sgpt`.

Sizes below are from `/proc/partitions` on the tested OD9 (eMMC `mmcblk0`, 64 GB part). **[OD9]** Everything except `userdata` has a fixed size; `userdata` takes the rest of the eMMC, so it is smaller on a 16 or 32 GB part.

| p | Name | Size | p | Name | Size |
|---|---|---|---|---|---|
| 1 | PRO_INFO | 3 MiB | 14 | LOGO | 3 MiB |
| 2 | NVRAM | 5 MiB | 15 | METAZONE | 1 MiB |
| 3 | PROTECT_F | 10 MiB | 16 | ODMDTBO | 512 KiB |
| 4 | PROTECT_S | 10 MiB | 17 | VENDOR | 512 MiB |
| 5 | SECCFG | 128 KiB | 18 | EXPDB | 10 MiB |
| 6 | LK | 384 KiB | 19 | KB | 1 MiB |
| 7 | TEE1 | 5 MiB | 20 | DKB | 1 MiB |
| 8 | TEE2 | 5 MiB | 21 | FRP | 1 MiB |
| 9 | ARM2 | 4 MiB | 22 | jancar | 512 MiB |
| 10 | BOOTIMG | 16 MiB | 23 | ANDROID (system) | 1536 MiB |
| 11 | RECOVERY | 16 MiB | 24 | CACHE | 256 MiB |
| 12 | SEC_RO | 6 MiB | 25 | userdata | 55.4 GiB on 64 GB |
| 13 | MISC | 512 KiB | | | |

`mmcblk0boot0`, `mmcblk0boot1` and `mmcblk0rpmb` (4 MiB each) are exposed as block devices too. On the tested OD9 boot0 holds the preloader (`EMMC_BOOT` header, `AC8227L_Board`, build stamp `20231025-180340`) and boot1 is all zeros. **[OD9]**

Notable partitions:

- **`jancar`** (ext4, 512 MiB) holds `/jancar/config`, `/jancar/mcu` and `/jancar/res`.
- **`ANDROID`** is system (ext4, 1.5 GiB) and **`VENDOR`** is ext4, 512 MiB.
- **`METAZONE`** holds panel and boot-count config.
- **`ODMDTBO`** is the DTB overlay (audio processor and others).
- **`ARM2`** is the ARM9 coprocessor image.
- **`TEE1`/`TEE2`** are an A/B TEE pair that an OTA swaps.

There is **no dm-verity** on system or vendor. **[JC]**

## 3. Boot chain

`preloader → LK → kernel (boot.img) → Android`, or `→ recovery`. **[?]** (LibreHU static analysis of LK.) Details are in [boot.md](boot.md).

- LK always appends `androidboot.selinux=permissive`, so **SELinux is permissive**.
- LK shows a Vol±-navigated **Recovery / Fastboot / Normal** menu.
- Boot counter in `METAZONE` (`0x101A2`): more than 4 unclean boots make LK force recovery.
- Fastboot supports `flashing unlock` (needs OEM-unlock in developer settings; wipes data).
- LK can run a USB update itself if `jac.upd`/`jac.o2m.upd` + `AC8227L_Android_scatter.txt` are on a stick (triggered by `METAZONE 0x101F2=1` or a GPIO+touch at boot).

`boot.img`: header v0, page 2048, kernel `0x80008000` (zImage + appended DTB), ramdisk `0x84000000`. **[JC]**

Kernel builds seen, all `3.18.79+`, ARMv7, `modversions`, load address `0xc0008000`. The two boot images below share a byte-identical ramdisk and appended DTB, and the vendor WMT modules in `/vendor/lib/modules` load under both. **[OD9]**

| Where | Build | Touch drivers |
|---|---|---|
| BOOTIMG on the tested OD9 (`V1.1.64R5` unit, kernel built 2026-01-06) | `#40`, `xiezhenhua@jac`, 2026-01-06 | gt9xx, `jadard_tp2` (JD9366T + **JD9261T**), `axs_ts` (AXS15260), fts, synaptics |
| V1.1.80R6 package `boot.img` | `#2`, `jac0416@jacxp`, 2025-11-18 | gt9xx, `jadard_tp` (JD9366T only), fts, synaptics |

The MTK tpd framework tries each driver in turn against the single `cap_touch@5d` node; the one that binds moves the I2C client to its own chip's address (0x68 for the JD9261T). A unit with the JD9261T needs the `V1.1.64R5` kernel for touch; see [updating.md](updating.md). With that kernel restored, the `jadard_tp2` driver binds and `/proc/jadard_touch/debug` reports `IC ID: JD9261T`. **[OD9]** Check that file on your unit to see which touch IC it has.

Symbol tables for either kernel can be recovered with `vmlinux-to-elf`. Read them with `tools/re/kdis.py` (disassemble a function) and `tools/re/kcallers.py` (list callers).

## 4. The Jancar app / service stack

Vendor apps (`com.jancar.*`) are odexed, with code in `.vdex`. Carve the DEX with `tools/re/vdex_carve.py` plus a checksum patch, then open it in jadx. **[JC]**

| APK | Package | Role |
|---|---|---|
| `ivi-launcher` | runs as `com.android.launcher3` | home |
| `ivi-services` | `com.jancar.services` | **core**: MCU link, binder services `IMedia/IAudio/IRadio/IVoice/IAVIn/ICar`, media scan |
| `ivi-settings` / `ivi-audio-settings` | `com.jancar.settings` / `.audiosettings` | settings + factory menu + DSP |
| `ivi-bt` / `ivi-btservice` | `com.jancar.bluetooth` / `.btservice` | Bluetooth + A2DP/HFP/phonebook |
| `ivi-radio` | `com.jancar.radio` | FM/AM |
| `ivi-canbus` | `com.can.activity` + `com.autoai.canbus` | CAN box + SWC + radar/HVAC |
| `ivi-car-cameras` | | reverse / AHD camera |
| `ivi-wheelkeystudy` | `com.jancar.steeringwheelkeys` | SWC learning |
| `ivi-OTA` | `com.jancar.ota` | system/app/MCU/CAN updater (USB + network) |
| `ivi-tftdisplay`, `ivi-music`, `ivi-videoplayer`, `ivi-gallery`, `ivi-manual`, `ivi-dabpro`, `ivi-alcohol`, `ivi-filemanager`, `ivi-float-menu` | | misc |

Phone-projection / mirroring stack (selected by `ivi-customer.ini` `InterconnectAPP`, values: 0/1 Tmax, 2 EasyConn, 3 SpeedPlay=CarPlay+Auto, 4 ATC CarPlay+Auto, 5 ATC Auto, 6 "4+0", 7 "4+2"; V1.1.80R6 ships **6**). How CarPlay and Android Auto work end to end, and how to change the value, is in [projection.md](projection.md).

- `ivi-AndroidAuto`, `CarplayService`, `ivi-CarPlay` — the AutoChips Android Auto / CarPlay stack, the one in use at `InterconnectAPP=6`.
- `SpeedPlay` (`com.suding.speedplay`, `sd_carplay`) — a CarPlay/AA engine with native libs (`libCarplayJni.so`, `libAirPlay.so`, …). Not installed at `InterconnectAPP=6`.
- `EasyConnection` (`net.easyconn`) — **CarBit** engine. Not installed at `6`.
- `WeLink` (`com.autoai.car.jlink`) — AutoAI jlink mirroring. `TXZ*` — TXZ voice. `AISpeech` — wake-word voice.
- A2DP is standard MTK Bluetooth (`ro.btstack=blueangel`); CarPlay audio is handled in the projection engine.

Root and debug tools in the image: **`/system/xbin/su`**, `/system/xbin/tcpdump` and `adb-carnet` (ADB on 5555). `ro.adb.secure=1` in the vendor props, but the carnet service bypasses auth. **[JC]** On the tested OD9 (`V1.1.64R5`, a `user` build) the ADB shell is `uid=2000`, `su 0 <command>` gives root, and SELinux is permissive. **[OD9]**

### `jac_config.json` — the debloat guard

`reference/firmware/V1.1.80R6/config/jac_config.json` lists `persist.jancar.keep_dir` (must-keep: `ivi-CarPlay`, `CarplayService`, `ivi-AndroidAuto`, `WeLink`) and `filter_dir` (the full projection/voice set). Check it when deciding what is safe to remove; `recipes/debloat-optimize/apps.plan` applies a debloat. **[JC]**

## 5. MCU / CAN / config file map (`/jancar/config`, packed in `iviconfig.zip`)

Keys and passwords: see [keys-and-passwords.md](keys-and-passwords.md).

Key files:

- `ivi-config.ini` — big platform config: sections `[Environment] [AVIn] [Audio*] [Radio] [Bluetooth] [Voice] [Platform] [Ota] [McuUpdateDate] …`.
- `ivi-customer.ini` — the spoof + feature switches (§1, plus `BackCarVideoSource`, `PanelConfigID`, `InterconnectAPP`, `SpeechWakeUpWord`, backlight, language, TZ).
- `can_config.json` — CAN feature switches, reverse trajectory camera geometry.
- `displayparams.json` + `screen_voltage.json` — panel tuning (AVDD/VCOM/brightness…).
- `ivi-radio-cfg.ini` — per-tuner seek thresholds.
- `ivi-studykey.ini` — SWC + rotary-knob codes.
- `jlink.conf` — AutoAI jlink mirroring (max mirror res 1920×1080, AOA/EAP/wireless).
- per-resolution `pointercal-*.xml` — resistive-touch calibration.

## 6. Update mechanisms

USB local update, `AutoUpdate/` package layout, MCU firmware and the network OTA endpoints are in [updating.md](updating.md).

## 7. Factory / engineering codes

Factory menu, developer settings and engineering menu codes are in [keys-and-passwords.md](keys-and-passwords.md).

## 8. Google Play services settings loop

On Android 8.1, Play services 26.48.32 (installed in `/system` with `recipes/debloat-optimize/stage.sh --gms`) and 26.49.31 (installed over it as an update) retry one database query without end. Play services then uses about 50 CPU-seconds per minute, close to one of the four cores, from boot onward. **[OD9]** The log repeats `Committing snapshot for com.google.android.gms.phenotype failed, retrying` from `PhenotypeFlagCommitter`, caused by `SQLiteException: no such column: experiment_state_id` in the query `SELECT EXISTS (SELECT NULL FROM config_packages WHERE name = ?1 AND experiment_state_id IS ?2)`. **[OD9]** Deleting the database stops the loop only until Play services rebuilds and syncs it. **[OD9]** Other Play services versions and the stock V1.1.80R6 copy were not tested. **[?]**

The database is `/data/data/com.google.android.gms/databases/phenotype.db`, which stores Play services' server-set feature flags (Phenotype). Its `config_packages` table on the unit has the older layout, which keeps the current state in `committed_experiment_state_id` and joins `experiment_states` for the rest. **[OD9]** The Play services code carries both this layout and a newer one with the columns `experiment_state_id`, `flags_content`, `experiment_token`, `server_token` and `serving_version`, created with `CREATE TABLE IF NOT EXISTS`, which leaves an existing older table unchanged. The failing query belongs to the newer layout, while the other queries still use the older one. **[OD9]**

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

### At every boot

The boot job in `recipes/boot-job/` applies the same change on the unit at each boot, so a database that Play services rebuilds is fixed again at the next boot. Init starts it at `post-fs-data` through `app_process`, as root in the `shell` domain like the vendor's own boot scripts, which works because SELinux is permissive. It opens the database with Android's own SQLite classes, since the unit has no `sqlite3` binary, and changes it only when `config_packages` has `committed_experiment_state_id` and lacks `experiment_state_id`. It keeps a database in write-ahead-log mode in that mode and gives every file it touches the database's owner, mode and SELinux label back. A missing database or another layout is logged and left alone. The same job writes the panel timing ([display.md](display.md#the-boot-job)). It logs under the tag `od9-bootjob`.

Results on the tested OD9 with Play services 26.49.31, starting from a database that Play services had rebuilt with the older layout: **[OD9]**

- On the first boot after the install the job added the five columns 7.9 s after power-on, and the first Play services process started at 20.9 s. No retry message appeared. Play services used 38 CPU-seconds in the window one to two minutes after boot, and 6 CPU-seconds in an earlier install of the same job; this first-boot load was not traced to a cause. **[?]**
- On the next boot the job logged that the table already had `experiment_state_id`. Play services used 0.9 CPU-seconds in the same window, and a later 60 s log showed no retry, `no such column` or `ambiguous column` message.
- The boot was not longer: `boot_progress_enable_screen` came at 18.5–19.1 s and `wm_boot_animation_done` at 19.8–20.4 s, against 20.0 s and 21.3 s on one boot of the same build without the job. The job itself took about 1.5 s when run by hand.
- The audio services and the DSP app started as before, and the crash log stayed empty.

To check, read the CPU time of the process, in ticks of 10 ms, a minute apart:

```sh
adb -s <unit-ip>:5555 shell 'p=$(pidof com.google.android.gms); cut -d" " -f14,15 /proc/$p/stat; sleep 60; cut -d" " -f14,15 /proc/$p/stat'
```

The load average stays near 9 with or without the loop, because Linux also counts kernel threads waiting in the uninterruptible `D` state, and about nine vendor kernel threads (`MTZ_Thread`, `hang_detect`, `led_kthread`, `disp_captureovl` and others) wait in that state all the time. `top` shows the CPU idle. **[OD9]**
