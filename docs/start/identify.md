# Identify your unit

## Identify your unit first

Collect these facts before you choose a package. Every one of them can make an otherwise matching image unusable on your unit.

- **Version string.** Settings shows the full string. The prefix must be `JCAC10003-…`; a different platform id means a different ODM (see the next section).
- **MCU string.** Settings also shows the MCU version, for example `JCMM30-…`. The package must carry an image for your MCU family, and `JCMM20` and `JCMM30` boards are not interchangeable. **[JC]**
- **Touch controller.** With ADB root, `adb shell su 0 cat /proc/jadard_touch/debug` prints an `IC ID` line when a Jadard driver has bound (the OD9 prints `JD9261T`). `adb shell getevent -i` lists the input devices by name and works for any controller.
- **Panel resolution.** The OD9 panel is 1280×480; the firmware also ships profiles for 1024×768, 1280×720 and 1600×600. Panel timing lives in `METAZONE` and the LK splash in `LOGO`. See [hardware.md](../hardware/overview.md).
- **Audio IC.** The engineering menu "Audio IC" switch shows which processor is set (BD37534, TM2313 or an NXP part); `ivi-config.ini` carries a matching `[Audio_*]` section.
- **Product device.** `adb shell getprop ro.product.device` returns `8227L_demo` on every 8227L_demo build, so it does not tell ODMs apart.

Then check the kernel of the package you want against your touch IC:

```bash
tools/ota/kernel_has.py <boot.img> jd9261t     # replace jd9261t with your touch IC
```

A zero count means that kernel has no driver for your controller, and the package needs your own `BOOTIMG` kept (see [updating.md](../guides/updating.md)).
