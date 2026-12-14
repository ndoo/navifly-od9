# Recovery that keeps your data

### How the recovery patches work

The recovery binary's function names come from its `.gnu_debugdata` section. At the end of `main()` the Jancar recovery branches on the install status **[JC]**:

- **Failed install.** It reboots only if `/udisk/format_hd` exists on a USB stick. Otherwise it prints `Please pull out the Update device and reboot!!!` and calls `loop_pause()`, which sleeps `reboot_delay_time_seconds` and reboots if that is positive. Nothing sets it above 0, so the recovery waits in `pause()` forever. Patch: `sbin/recovery` file offset `0x7ad8` (vaddr `0xfad8`), `3a d1` (`bne` to the pause branch) → `00 bf` (`nop`). A failed install then prints `Please reboot the device and try again!!!`, waits 5 s and boots Android. Tested with a package missing `scatter.txt`: the unit was back in Android 76 s after `reboot recovery` **[OD9]**.
- **Successful install.** Right after `install_package()` returns, `main()` calls `erase_volume("/data")` and `erase_volume("/cache")` unconditionally, which removes Wi-Fi, Bluetooth pairings, accounts and app data (`/jancar/config` is a separate partition and survives). Patch: file offset `0x73e6` (vaddr `0xf3e6`), `5f f8` (start of an `ldr.w`) → `1c e0` (`b 0xf422`), so the success path continues at the status re-check and AOSP's own `wipe_cache` handling. Every install since kept `/data` **[OD9]**.

`recipes/recovery-nowipe/make.sh` applies both with `unpack_bootimg`, `cpio`, `xxd` and `mkbootimg`, checking the old bytes first. Its ramdisk has the same files, contents, owners and modes as the image tested on the unit. `mkbootimg` drops the 256-byte trailer after the last section, a vendor signature over the old contents that LK does not check, and writes 0 for the unused second-stage address. `tools/ota/patch_bootimg_ramdisk.py` is a rootless alternative:

```bash
patch_bootimg_ramdisk.py recovery.img recovery-nowipe.img sbin/recovery 0x7ad8:3ad1:00bf 0x73e6:5ff8:1ce0
```
