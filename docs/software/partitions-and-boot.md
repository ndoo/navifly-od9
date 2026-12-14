# Partitions and boot chain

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

`preloader → LK → kernel (boot.img) → Android`, or `→ recovery`. **[?]** (LibreHU static analysis of LK.) Details are in [boot.md](boot-time.md).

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

The MTK tpd framework tries each driver in turn against the single `cap_touch@5d` node; the one that binds moves the I2C client to its own chip's address (0x68 for the JD9261T). A unit with the JD9261T needs the `V1.1.64R5` kernel for touch; see [updating.md](../guides/updating.md). With that kernel restored, the `jadard_tp2` driver binds and `/proc/jadard_touch/debug` reports `IC ID: JD9261T`. **[OD9]** Check that file on your unit to see which touch IC it has.

Symbol tables for either kernel can be recovered with `vmlinux-to-elf`. Read them with `tools/re/kdis.py` (disassemble a function) and `tools/re/kcallers.py` (list callers).
