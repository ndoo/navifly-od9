---
description: "How hybrid update packages for the Navifly OD9 and other JCAC10003 (AC8227L) head units are built: what the stock recovery checks, signing, editing the system image, replacing a system app, and other install routes."
---

# How the update packages are built

This page is for developers who want to know what the tools behind [Building your own package](../guides/repacking.md) do, change them, or build a package another way. It covers the rules the stock recovery enforces, how the system image is edited and signed, how a vendor app is rebuilt and replaced, and the install routes besides a recovery package.

## The hybrid rule

`tools/ota/build_hybrid.sh` puts your own `BOOTIMG` and `LOGO` in every package and refuses to build unless the kernel contains the touch driver string given as `KERNEL_MUST_HAVE` (default `jd9261t`). **[src]** A plain repack of the stock package would bring back the V1.1.80R6 kernel and `LOGO`, which leave a JD9261T panel without touch and draw a garbled, rotated splash. **[OD9]** `RECOVERY`, `LK`, `TEE1`, `TEE2`, `ARM2`, `ODMDTBO` and `VENDOR` are left as they are on the unit, so every package writes `ANDROID`, `BOOTIMG` and `LOGO` and nothing else. **[src]**

Before it builds, the script checks the dump's `BOOTIMG.img` and `LOGO.img` against the dump's `SHA256SUMS`, which must hold a `sha256sum` line for each of the two files. [Connecting to and dumping the unit](../guides/dumping.md) writes that file. **[src]**

## What the Jancar recovery requires

Besides a valid signature, the stock recovery needs `scatter.txt` in the package root. Without it the recovery logs `Error: Invalid OTA package, missing scatter` and aborts before the `updater-script` runs. It compares the scatter's partition offsets with the eMMC (`Error: Partition table not match`) and reads `product_version.txt`. **[OD9]**

`build_hybrid.sh` therefore copies the stock `scatter.txt`, `type.txt`, `product_version.txt` and `file_contexts.bin` into every package and leaves out zip directory entries, which the stock package does not have. Its `updater-script` keeps the stock device gate (`ro.product.device == "8227L_demo"`), runs `block_image_update` on `ANDROID`, and writes `boot.img` to `BOOTIMG` and `logo.bin` to `LOGO`. **[src]** Recovery can write `BOOTIMG` directly, because the [eMMC write protection](partitions-and-boot.md#emmc-write-protection) applies only to writes from Android. **[OD9]**

## Signing

The stock recovery's `res/keys` is a mincrypt v1 key (RSA-2048, e=3, SHA-1) whose modulus is the AOSP test key's, so any package signed with that public key passes ([Signing keys](keys-and-passwords.md#signing-keys)). **[OD9]**

`build_hybrid.sh` signs with Debian's `signapk.jar -w`. Without it, `tools/ota/sign_ota.py` produces the same kind of whole-file signature with the `openssl` command; on Fedora and RHEL it sets a temporary `OPENSSL_CONF` because the system crypto policy refuses SHA-1 signatures. `tools/ota/verify_ota.py` checks a package the way the recovery's `verify_file` does, and the build runs it against the key list taken from the recovery. **[src]** The package format itself is AOSP's block-based OTA ([AOSP OTA documentation](https://source.android.com/docs/core/ota)).

## Editing the system image

`tools/ota/sysedit.py` edits the ext4 image through `debugfs -w` and needs no root or mount, so it also works on hosts with SELinux enforcing. New directories get mode 0755, new files 0644, owner root and the label `u:object_r:system_file:s0`, as in the stock `/system/app` and `/system/priv-app`. Every written file is read back and compared by hash. `tools/ota/plan_mount.sh` applies the same plan through a loop mount, which needs root on the host and a host where SELinux does not refuse the label write. **[src]**

A plan has one instruction per line, with image paths relative to the partition root and host paths relative to the plan file: **[src]**

| Line | Effect |
|---|---|
| `rm <path>` | Removes a file or directory from the image |
| `mkdir <path>` | Creates a directory |
| `put <host-file> <path>` | Writes a file |
| `tree <host-dir> <path>` | Writes a directory and everything under it |

Each `put` also sets the modification time of the directory it writes into. **[src]** Android keeps a parsed copy of every app under `/data/system/package_cache` and reuses it while the app's directory is older than that copy, and `debugfs` leaves the directory time alone when a file in it is replaced. On the tested OD9, a package that replaced the APK of a platform-signed app in its `/system/priv-app` directory without the new directory time kept the old version code after the install, so an older copy of the app under `/data/app` stayed in use; the same package built with the directory time set made the system copy take over. **[OD9]**

`tools/ota/img2sdat.py` writes a version 4 transfer list that covers every block of the 393216-block `ANDROID` partition (`new` for data, `zero` for all-zero runs), so the result does not depend on what the partition held before. `tools/ota/apply_sdat.py` replays the list against the source image, and fails when a block is left unwritten or written twice or when the result differs from the edited image. **[src]**

## Replacing a system app

Several recipes change a vendor app or the framework: `recipes/debloat-optimize/` patches `services.jar`, `recipes/settings-wifi-country/` patches the two Settings apps, and `recipes/dsp/` patches the `ivi-services` audio service. None of these ships usable dex code. Their code exists only as quickened odex and vdex files compiled with the `speed` filter, and the dex inside a vdex still holds quickened instructions (`invoke-virtual-quick`, `return-void-no-barrier` and others), so a dex carved from it fails verification. **[OD9]** Each recipe therefore takes the same route: **[src]**

1. Read the boot oat and vdex files under `/system/framework/arm/`, the app's odex and vdex, and its APK or stub jar from the stock system image.
2. Deodex with [baksmali](https://github.com/JesusFreke/smali) 2.5.2 against that framework (`baksmali x -a 27 -d fw/arm -b fw/arm/boot.oat <app>.odex`), which resolves every quickened instruction. Version 2.5.2 is the last release with prebuilt jars, and the scripts check the downloads by hash.
3. Apply the recipe's smali diff and reassemble with `smali a -j 1 -a 27`. One thread makes the output byte-reproducible.
4. Put the new `classes.dex` into the APK, or into a jar built from the stub's `META-INF/`.
5. Re-sign an APK with the AOSP platform test key using `tools/ota/sign_apk.py`. The stock apps carry the same certificate, so the app keeps its platform signature and its permissions ([Signing keys](keys-and-passwords.md#signing-keys)).
6. Align the APK with `tools/ota/zipalign.py`, which stores each native library uncompressed on a 4096-byte boundary again after `sign_apk.py` has rewritten the archive without that padding.
7. Compile the odex and vdex on the computer with `tools/ota/dex2oat_host.sh`, which runs the `dex2oat` of the system image under `qemu-arm` with the stock build's flags, taken from the stock odex's `dex2oat-cmdline` (`--compile-pic`, `--abort-on-hard-verifier-error`, `--boot-image=/system/framework/boot.art`, and `speed` or `quicken` as the stock odex of the same kind has), and stop if `dex2oat` logs anything besides timing lines. The odex is tied to the boot image it was compiled against, so the image given to the script must be the one the package is made from. The vdex files of `ivi-services`, MtkSettings and ivi-settings are byte-identical to the ones a unit compiled from the same APKs, and the `services` vdex differs in 121 bytes of its verifier dependencies. The odex files differ in header fields: the image location, the host, the patch delta, the checksum and a build id that `--generate-build-id` draws at random. **[src]**

The plan then ships the APK or jar with its odex and vdex, and removes a stale app image (`.art`) where the stock build has one; the new odex has no app image, because there is no profile to build one from. **[src]**

Three observations on the tested OD9 explain steps that look optional: **[OD9]**

- **Alignment.** `ivi-settings` and `ivi-services` load their native libraries straight from the APK. Without the 4096-byte alignment `com.jancar.settings` crashed several times during boot, and the audio service failed at every start with `UnsatisfiedLinkError`; the aligned APKs start without either error.
- **Reproducibility.** Two builds of `ivi-settings` from the stock image gave byte-identical APK and vdex files and odex files that differ. A `smali` round trip without a diff differs from the deodexed source only in one dropped duplicate, unreachable `NumberFormatException` handler in `AppWidgetServiceImpl`.
- **Stale compiled code.** An odex left in `/data/dalvik-cache` by an earlier `cmd package compile` belongs to the old APK. ART logs `Dex checksum does not match` for it and runs the APK's dex until the app is compiled again, for example with `cmd package compile -m speed -f com.android.settings`.

## Other install routes

A recovery package is the route the guides use. Three others exist:

- **Writing files on a running unit.** `/system` and `/vendor` can be remounted read-write over ADB with the write protection lifted. [Writing to system partitions on a running unit](partitions-and-boot.md#writing-to-system-partitions-on-a-running-unit) describes the commands and what can go wrong.
- **TWRP and Magisk.** The 4pda JCAC10003 FAQ (topic 1080009, posts 64 and 67) reports TWRP 3.4.0-0 and 3.3.1 ports for JCAC10003 in 1/16, 2/16, 1/32 and 2/32 variants (GB of RAM and eMMC), an `ATCUPG+TWRP` package that installs TWRP over a running system, and a Magisk-patched `boot.img` for systemless root. Each variant fits one RAM and eMMC size. **[JC]**
- **USB stick.** The stock [`AutoUpdate/`](../start/glossary.md#autoupdate) installer also runs `ui/update_*` scripts and installs APKs from `apk/`, which adds apps without touching `/system` ([Update mechanism](update-mechanism.md)). **[JC]**

## Not tested

- TWRP and Magisk on the tested OD9. **[?]**
