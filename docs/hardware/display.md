---
description: "How the AC8227L drives the 1280×480 MIPI DSI panel of the Navifly OD9 (JCAC10003), where the panel timing sits in METAZONE, and why the stock timing refreshes at 55.5 Hz."
---

# Display

This page is for developers who work on the display path of the Navifly OD9: how the SoC drives the panel, where the panel timing is stored in [METAZONE](../start/glossary.md#metazone), and why the stock timing refreshes the panel at 55.5 Hz while Android draws for 60 Hz. The same readings give the panel timing of another `JCAC10003` unit. A tested timing that runs the panel at 60 Hz, with the steps to apply and undo it, is in [60 Hz panel timing](../modifications/panel-60hz.md). The measurements were taken on the tested OD9 running V1.1.80R6 with its own V1.1.64R5 kernel.

## Panel link

The panel is driven over **MIPI DSI**, with 4 data lanes in sync-pulse video mode. The DSI controller's registers, printed by `echo reg:dsi > /sys/kernel/debug/mtkfb` as root, hold the live timing: mode `1` (sync-pulse video) at `DSI+0014`, four lanes enabled at `DSI+0018`, 1280 active lines at `DSI+002C` and 1440 bytes (480 pixels × 3) per line at `DSI+0064`. Changing the timing entries in `METAZONE` ([below](#timing-entries-in-metazone)) changes these registers and the refresh rate. **[OD9]**

```mermaid
flowchart TB
    SOC["SoC: AC8227L<br/>timing from METAZONE"]
    PANEL["Panel, 480×1280 portrait<br/>shown as 1280×480"]
    TOUCH["Touch controller JD9261T<br/>I²C bus 2, 0x68"]
    SOC -->|"MIPI DSI, 4 lanes"| PANEL
    TOUCH -->|"I²C + interrupt"| SOC
```

- The device tree's display node is named `ac8227l-disp-lvds` and LK carries a `cpt_1024_lvds` driver, but neither name decides the link on the OD9. **[JC]**
- `ivi-settings.ini` has an `LCDType` key, `显示驱动，（谨慎修改！）0 ：mipi，1 ：LVDS` ("display driver (change with care!) 0: MIPI, 1: LVDS"). **[JC]** The key is empty on the tested OD9. **[OD9]**
- The panel is natively 480×1280 in portrait, and Android turns it with `ro.sf.hwrotation=90`. SurfaceFlinger composes 1280×480 layers through hardware overlays without scaling, so each Android pixel maps to one panel pixel. **[OD9]**

## Timing entries in METAZONE

LK and the kernel read the panel timing from the `METAZONE` partition. Each entry is an index with a 32-bit value; on the flash an entry is a 10-byte record (`00 01` and the value as little-endian u32) at offset `0x400 + (index − 0x10000) × 10`, with a second copy 512 KiB later at `0x80400`. **[OD9]** Apps read and write entries through `com.autochips.metazone.AtcMetazone` (`readval`, `writeval`, `flush`) in the boot framework. **[JC]**

| Index | Meaning | Tested OD9 (stock) |
|---|---|---|
| `0x101DA` | DSI lanes | 4 |
| `0x101DC` | DSI PLL clock, MHz | 142 |
| `0x101DD` / `0x101DE` | Width / height | 480 / 1280 |
| `0x101DF` | Marker | `0x51525354` |
| `0x101E0` | Signal polarity | 3 |
| `0x101E4` / `0x101E5` / `0x101E6` | Vertical front porch / back porch / sync width, lines | 240 / 19 / 2 |
| `0x101E7` / `0x101E8` / `0x101E9` | Horizontal front porch / back porch / sync width, pixels | 20 / 40 / 20 |
| `0x101EA` | LVDS clock | 0 |

Two of the entries behave differently from their names on the tested OD9. **[OD9]**

- The DSI vertical front porch field holds 7 bits, so the stock value 240 is programmed as 112 (`240 & 0x7F`). Values up to 127 are used as written.
- The horizontal front porch (`0x101E7`) is not used on the DSI path: setting it to 19 left the DSI `HFP` register at `0x30`.

## The stock refresh rate

With the stock timing the panel refreshes at **55.5 Hz** (18.0 ms per frame), measured as 55.6 display interrupts per second. **[OD9]** Android assumes 60 Hz: the `mtkfb` driver reports a fixed refresh rate of 60.00 to the composer, which apps read as the display's refresh rate. **[OD9]** The vsync signal that SurfaceFlinger paces frames with comes from the panel, 0.25–1.5 ms after the display engine's per-frame interrupt, so Android draws at the panel's 55.5 Hz. **[OD9]** Content made at 60 frames per second, such as CarPlay video (60 fps, see [Arbitration, audio and controls](../software/projection.md#arbitration-audio-and-controls)), then loses 4.5 frames each second, one in every 13. **[OD9]**

A frame lasts `vtotal` line times, where `vtotal = sync width + back porch + height + front porch = 1301 + front porch` (2 + 19 + 1280 + the programmed front porch). The line time is set by the DSI PLL clock: a higher clock sends each line faster. The stock timing gives `vtotal = 1413`. **[OD9]**

A DSI clock of 152 MHz with a front porch of 91 lines brings the panel to 60.008 Hz; [60 Hz panel timing](../modifications/panel-60hz.md) has the measurements, the units they were taken on and the steps. **[OD9]**
