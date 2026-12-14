# Updating and rolling back

## USB update

Format a USB stick as FAT32 (8 GB or smaller works best), copy the package's `AutoUpdate/` folder to the root, and insert the stick into the rear USB on a running unit. The unit detects it and prompts; accept. It reboots several times, patches system and vendor, writes boot, LK, TEE, logo and DTBO, may flash the MCU, and resets settings. Afterwards check the version string, camera, steering-wheel keys, CarPlay or Android Auto, and audio.

## Known issues

These are the problems found when V1.1.80R6 (the newest package) was installed on an OD9 with a Jadard JD9261T touch controller and a 1280×480 panel. **[OD9]**

The package's `update.img` was installed through recovery (block map from `uncrypt`, `--update_package=@/cache/recovery/block.map`), and the reseller `config/`, apps and systemui from the `AutoUpdate/` folder were not applied, so `/jancar/config` stayed the unit's own. Android booted, and Wi-Fi, ADB and the MCU worked, but two things broke:

- **Touch is dead.** The JD9261T (BOE panel, touch firmware `0x6600`) sits at I2C bus 2, address 0x68. The device tree describes it as `cap_touch@5d` (`mediatek,cap_touch`), and the MTK tpd framework tries gt9xx, jadard, fts and synaptics against that node in turn; the driver that binds moves the client to its own address. The V1.1.80R6 kernel (built 2025-11-18 by `jac0416@jacxp`) has a Jadard driver (`jadard_tp`) that supports only the JD9366T, so no driver binds and the controller is never initialised.
- **The LK splash is garbled and rotated 90°** with the package `LOGO`. The boot animation is correct.

The OD9's own kernel (built 2026-01-06 by `xiezhenhua@jac`) carries `jadard_tp2`, which supports both the JD9366T and the JD9261T, and an `axs_ts` driver for an AXS15260 controller. Both kernels share the same modified gt9xx driver.

After the install:

- `LK`, `ODMDTBO`, `ARM2`, `TEE1` and `TEE2` were byte-identical to the V1.1.64R5 dump;
- `RECOVERY` and `BOOTIMG` had changed;
- the two boot images share the same ramdisk and DTB, and the six WMT kernel modules in `/vendor/lib/modules` are identical between the two versions.

**Fix.** Write your own `LOGO.img` and `BOOTIMG.img` from your dump back over the package's. `BOOTIMG` needs the eMMC write protection lifted (`sw_wp_en`, see Rollback). After a reboot the OD9 runs V1.1.80R6 userspace on its own kernel, Wi-Fi reconnects, `jadard_tp2` binds the controller at 0x68 and reports `IC ID: JD9261T` in `/proc/jadard_touch/debug`, and the touch interrupt (EINT21) is registered. Alternatively, build a hybrid package that keeps your own `BOOTIMG` and `LOGO` from the start; the procedure is in [repacking.md](repacking.md).

**Recovery behaviour.** The stock V1.1.80R6 recovery has two traits that matter for unattended or repeated installs:

- It wipes `/data` and `/cache` after every successful `--update_package` install, with no flag or package file to prevent it. Wi-Fi, Bluetooth pairings, accounts and app data go, while `/jancar/config` survives on its own partition.
- It does not reboot after a failed install. It prints `Please pull out the Update device and reboot!!!` and waits, so the unit stays off the network until someone reboots it at the screen.

[repacking.md](repacking.md) describes a patched recovery that reboots after a failure and keeps `/data` after a success. Any package that carries a `recovery.img`, as every stock package does, replaces the patched recovery with the stock one.

**Camera source.** V1.1.80R6 sets `BackCarVideoSource=1` (AHD); set it back to `0` for a CVBS camera.

## Rollback

The dump of your own unit is the rollback image. To go back after a V1.1.80R6 install, restore the ten partitions the update writes (`ANDROID`, `VENDOR`, `BOOTIMG`, `RECOVERY`, `LK`, `LOGO`, `ARM2`, `ODMDTBO`, `TEE1`, `TEE2`), plus `jancar` if the `AutoUpdate` installer changed `/jancar/config`. There are three ways.

1. **Write the partitions with `dd` over ADB.** With the unit booted and root, write each dumped image back onto its `by-name` partition and reboot. This is the quickest route and needs a system that still boots. It works directly for `LOGO`. For `BOOTIMG` the MSDC driver aborts every write (`[MSDC_WP]the wp partiton BOOTIMG will be write/erase ... force fail`) while `/sys/kernel/debug/mmc0/sw_wp_en` is `1`, its value at every boot. Write `0` there, write the image, then write `1` back. `dd` and `cat` exit 0 even when the write is refused, so re-hash each partition after writing. Other partitions may be on the same protected list. **[OD9]** This route was used for `LOGO`, `BOOTIMG` and `RECOVERY`, each write verified by hash.
2. **Install a repacked package.** Repack the dumped images into an `AutoUpdate/` package (raw `package_extract_file` writes for every partition, signed with the public test key) and install it from USB; see [repacking.md](repacking.md). **[OD9]**
3. **Flash through BROM.** Write the raw images with SP Flash Tool using a scatter built from your unit's partition offsets. This works even when the system no longer boots; see [dumping.md](dumping.md) for the test-point method.

Restoring the MCU to an older version needs the matching `jacmcu.bin` from a package of that era.
