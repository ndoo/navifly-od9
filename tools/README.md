# Tools

These scripts build and check update packages (`tools/ota/`), read firmware and kernel images (`tools/re/`), measure and change settings on a unit over ADB (`tools/unit/`), derive sound curves for the DSP app (`tools/sound/`), and check the repository itself (`tools/ci/`). [Building your own package](../docs/guides/repacking.md) uses the `ota/` scripts in order, and [How the update packages are built](../docs/software/packages.md) explains what each step does.

| tool | what it does | needs |
|---|---|---|
| `ota/apkinfo.py` | Prints an APK's package, version, minSdk, ABIs and signing certificate SHA-256 per scheme (v1, v2, v3), and the signature Android 8.1 checks | python3, openssl |
| `ota/apply_sdat.py` | Replays a block OTA transfer list onto a blank image and compares the result with a reference image | python3, brotli (for `.br` input) |
| `ota/build_hybrid.sh` | Builds a signed block OTA that ships a chosen system image with your unit's own BOOTIMG and LOGO from a dump | bash, python3, e2fsprogs, brotli, zip, unzip, patch, openssl, java with `signapk.jar` |
| `ota/dex2oat_host.sh` | Compiles an APK to odex and vdex on the computer, with the `dex2oat` of a system image run under `qemu-arm` | root in the `od9-tools` container started with `--privileged`, e2fsprogs, qemu-user, python3 |
| `ota/fake_logd.py` | Stands in for `logd` so that `dex2oat_host.sh` can read the messages `dex2oat` logs | python3 |
| `ota/img2sdat.py` | Converts a raw ext4 image into a block OTA pair (`transfer.list` and `new.dat`) | python3 |
| `ota/kernel_has.py` | Counts occurrences of a string in the decompressed kernel of a boot image (MediaTek-wrapped gzip) | python3 |
| `ota/patch_bootimg_ramdisk.py` | Patches bytes of one file inside the gzip/cpio ramdisk of a v0 boot or recovery image | python3 |
| `ota/plan_mount.sh` | Applies a `sysedit.py` plan to an ext4 image by loop-mounting it | root, loop mounts (`--privileged` container), attr (`setfattr`) |
| `ota/sdat2img.py` | Converts a block OTA pair back into a raw image | python3 |
| `ota/sign_apk.py` | Rebuilds an APK with added or replaced entries and signs it with a v1 (JAR) signature, using the openssl CLI | python3, openssl |
| `ota/sign_ota.py` | Signs an OTA zip the way `signapk -w` does, using the openssl CLI | python3, openssl |
| `ota/sysedit.py` | Applies an edit plan (`rm`, `mkdir`, `put`, `tree`) to an ext4 image in place and sets the modification time of each directory it writes into | python3, e2fsprogs (`debugfs`) |
| `ota/verify_ota.py` | Checks an OTA zip's whole-file signature the way Android 8.1 recovery does | python3, the recovery's `res/keys` file |
| `ota/zipalign.py` | Aligns the stored entries of a v1-signed APK as `zipalign -p 4` does: shared libraries to 4096 bytes, other stored entries to 4 bytes | python3 |
| `sound/chart_curve.py` | Reads a frequency response curve off a chart image (PNG) with a logarithmic frequency axis and prints it at twelfth-octave steps | python3 |
| `sound/surrey_mic.py` | Derives a microphone's on-axis response from its impulse response and that of a reference microphone, as in the University of Surrey dataset, at twelfth-octave steps | python3 |
| `re/dexcalls.py` | Lists the strings, literals, types, fields and calls of each method in a DEX carved from an Oreo vdex | python3 |
| `re/wlan_countries.py` | Lists the country codes in the regulatory table of a MediaTek gen2 Wi-Fi driver (`wlan_drv_gen2.ko`) | python3 |
| `re/kcallers.py` | Lists the callers of named functions in a decompressed 32-bit ARM kernel | python3, decompressed `Image`, `nm`-style symbol file |
| `re/kdis.py` | Disassembles named functions of a decompressed 32-bit ARM kernel, with symbol annotations | python3, capstone, decompressed `Image`, symbol file |
| `re/vdex_carve.py` | Carves the standard DEX files out of an Oreo ART vdex | python3 |
| `ci/guards.py` | Fails on tracked binaries, firmware and key files, on matches of the private-data scan in `AGENTS.md`, on wording the style rules exclude, and on links to missing files. The `guards` workflow runs it on every pull request | python3, git |
| `unit/metazone/` | Reads `METAZONE` entries on a unit and writes its panel timing entries (`0x101DA`–`0x101EA`) through the vendor's `AtcMetazone` class; `build.sh` makes `metazone.dex`, run with `app_process` ([60 Hz panel timing](../docs/modifications/panel-60hz.md)) | JDK and Android SDK (the `apps/dsp` image), adb, `su 0` |
| `unit/panel_hz.sh` | Measures a unit's panel refresh rate from the display's per-frame interrupt over a set time | bash, adb, awk |
| `unit/gms_phenotype.sh` | Adds the newer `config_packages` columns to Play services' `phenotype.db` on a unit, keeping the original, or writes the kept copy back ([Play services settings loop](../docs/modifications/play-services-loop.md)) | bash, adb, python3, `su 0` |
| `unit/phenotype_columns.py` | Adds those columns to a copy of `phenotype.db` on the computer; `gms_phenotype.sh` calls it | python3 |
| `unit/collect.sh` | Reads a unit's properties, packages, partitions and MCU values over Wi-Fi ADB into `./unit-capture/` | bash, adb, unit with ADB on TCP 5555 (`su 0` for the by-name listing and touch debug file) |

The same workflow lints the Python files with `ruff check --select E4,E7,E9,F tools` (syntax errors, unused or undefined names, and statement-style checks). Run it locally after `pip install ruff==0.17.6`, the version the workflow uses.

## Environment

The Docker image in `tools/Dockerfile` (Debian bookworm) has every dependency above. [Build environment](../docs/start/build-environment.md) describes how to build it and start a shell in it, and that the image puts a copy of `ota/`, `re/` and `unit/` on `PATH` taken when it is built.

On Debian or Ubuntu, install the same packages on the host:

```sh
sudo apt install adb apksigner attr brotli cpio curl e2fsprogs gzip mkbootimg openssl patch python3 python3-capstone qemu-user signapk unzip xxd zip
```

On Fedora:

```sh
sudo dnf install android-tools brotli e2fsprogs openssl python3 python3-capstone zip unzip cpio vim-common patch java-latest-openjdk-headless
```

Fedora does not package `signapk`, `mkbootimg` or `apksigner`, so the steps that need them run in the container. Three fallback scripts cover part of that work on a Fedora host: `sign_ota.py` signs an OTA zip without signapk, `patch_bootimg_ramdisk.py` edits a boot image without unpacking it with mkbootimg, and `apkinfo.py` reads APK signatures in place of apksigner. `build_hybrid.sh` takes the signing jar path from `SIGNAPK_JAR`.

Run Python tools with `python3 -I` when they read untrusted firmware. The `-I` flag stops Python from importing modules from the current directory or the script's directory, so a file planted in an extracted firmware tree cannot run.
