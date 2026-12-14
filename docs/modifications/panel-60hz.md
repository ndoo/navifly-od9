# 60 Hz panel timing

## 4. A 60 Hz timing

On the tested OD9, a DSI clock of **152 MHz** with a vertical front porch of **91** lines refreshes the panel at **60.008 Hz** (36011 frames in 600.1 s). **[OD9]** The setting persists across reboots, and touch reported no errors at 153 MHz. **[OD9]** A second OD9 with the same stock values (`0x101da` 4, `0x101dc` 142, `0x101e4` 240) measured 55.467 Hz with the stock timing (6661 frames in 120.09 s) and 60.008 Hz with 152/91 (7207 frames in 120.10 s), with a normal picture and working touch. **[OD9]**

The PLL takes whole megahertz and the porch takes whole lines, and one line changes the rate by about 0.045 Hz, so no setting gives exactly 60.000 Hz. Each clock was measured over 600 s, and `frequency × vtotal` was taken as constant at that clock to find its best front porch. **[OD9]**

| DSI clock, MHz | Front porch | Measured | Best front porch, predicted |
|---|---|---|---|
| 149 | 67 | 59.853 Hz | 64: 59.985 Hz |
| 150 | 75 | 59.906 Hz | 73: 59.993 Hz |
| 152 | 91 | 60.008 Hz | 91 (measured) |
| 152 | 92 | 59.958 Hz (120 s) | |
| 153 | 101 | 59.975 Hz (120 s) | |
| 154 | 109 | 59.629 Hz | 100: 60.012 Hz |
| 155 | 117 | 59.679 Hz | 109: 60.017 Hz |

The rows marked 120 s were measured over 120 s (±0.008 Hz) and the others over 600 s (±0.002 Hz). The predicted values were not measured. **[?]** 152/91 is the closest measured setting. The predicted 150/73 is about as close but below 60 Hz, where a 60 fps source gets ahead of the panel and frames are eventually dropped. At 60.008 Hz a 60 fps source falls behind by one frame about every 125 s, and the panel then shows one frame twice; this interval is calculated from the measured rate.

## 5. Changing the timing

The timing is written to `METAZONE` with the `tools/unit/metazone/` tool and takes effect at the next boot. Before the first write, take a dump that includes `METAZONE` ([dumping.md](../guides/dumping.md)): it is your only way back if a write goes wrong. A clock or porch that your panel does not accept may leave the screen blank or garbled; ADB over Wi-Fi still works then, so the old values can be written back. **[?]** The Factory Setup panel option may write these entries again. **[?]**

1. Build the tool in the `apps/dsp` image, which has the Android SDK, and copy it to the unit:

   ```sh
   docker build -t od9-dsp-build apps/dsp/
   docker run --rm -v "$PWD":/work -w /work/tools/unit/metazone od9-dsp-build ./build.sh
   adb -s <unit-ip>:5555 push tools/unit/metazone/out/metazone.dex /data/local/tmp/
   ```

2. Read and note your current values. `rc` is the number of bytes read for `get` and 0 for a successful `set`:

   ```sh
   adb -s <unit-ip>:5555 shell su 0 sh -c "'CLASSPATH=/data/local/tmp/metazone.dex app_process /system/bin org.od9.metazone.Metazone get 0x101da 0x101dc 0x101e4'"
   ```

3. Write the clock and the front porch, then reboot. The tool writes only the panel entries `0x101DA`–`0x101EA` and reads each value back:

   ```sh
   M="CLASSPATH=/data/local/tmp/metazone.dex app_process /system/bin org.od9.metazone.Metazone"
   adb -s <unit-ip>:5555 shell su 0 sh -c "'$M set 0x101dc 152; $M set 0x101e4 91'"
   adb -s <unit-ip>:5555 reboot
   ```

4. Measure the refresh rate. `tools/unit/panel_hz.sh` counts the display engine's per-frame interrupt (`disp-color` in `/proc/interrupts`) and times it with the unit's own clock. A 120 s run resolves about ±0.008 Hz and 600 s about ±0.002 Hz:

   ```sh
   tools/unit/panel_hz.sh <unit-ip> 600
   ```

To return to the stock timing of the tested OD9, write `0x101dc 142` and `0x101e4 240` and reboot. On a unit that runs the boot job below, remove the job first, or it writes 152/91 again at the next boot.

### The boot job

`recipes/boot-job/` writes the same two entries at every boot, so the 60 Hz timing comes back after something else, such as the Factory Setup panel option, writes the stock values. **[?]** The job runs at `post-fs-data`, reads `0x101dc` and `0x101e4`, and writes 152 and 91 only where an entry holds its stock value (142 or 240), then flushes and reads both back. It leaves every other combination, such as another panel's timing, unchanged and logs it, and it never writes another entry. It logs under the tag `od9-bootjob`:

```sh
adb -s <unit-ip>:5555 logcat -d -s od9-bootjob
```

The written timing takes effect at the next boot, so the first boot after the install still runs at the old rate. Results on the tested OD9, with the stock values written back by hand before the install: **[OD9]**

- On the first boot the job logged `clock 142 MHz, front porch 240 -> 152 MHz, 91` at 7.6 s after power-on, with both entries read back as written, and the panel measured 55.479 Hz over 120 s.
- On the next boot it logged `left unchanged`, and the panel measured 60.013 Hz (7207 frames in 120.09 s).

To revert, install a package without `/system/etc/init/od9-bootjob.rc` and `/system/framework/od9-bootjob.dex`, then write the stock values as above. Writing the stock values alone does not last: the job changes them back at the next boot.
