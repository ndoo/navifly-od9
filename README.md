# Navifly OD9 and other JCAC10003 (AutoChips AC8227L) head units

Documentation, reference files and tools for the **Navifly OD9**, a 1-DIN Android car head unit, and the other units built on the same Jancar `JCAC10003` platform (also sold by Mekede and Podofo). The repository exists for four reasons:

1. **Document the platform.** Record the hardware, wiring, partitions, software stack, factory codes and keys, and the way CarPlay and Android Auto are enabled, so that other owners and later projects can build on checked facts.
2. **Identify the unit and its firmware.** Show which JCAC10003 / AC8227L unit you have and which firmware fits it, because the stock recovery installs images meant for other units without verification.
3. **Back up and restore.** Take a read-only dump of your own unit over Wi-Fi ADB before you change anything, and keep a way back.
4. **Modify the unit through its stock recovery.** Provide tested recipes for removing unused apps, updating WebView and Play services, shortening the boot, running the panel at 60 Hz, a parametric equaliser app and keeping your data across installs, together with the tools to build and verify the packages. The packages keep your own kernel and boot splash.

The OD9 is a Jancar design on the AutoChips AC8227L SoC, a rebadged MediaTek MT8127. It is sold as "Android 13" or "Android 15" with 2 GB RAM, but it runs **Android 8.1 (API 27)** on Linux 3.18.79 with about 1 GiB RAM. The firmware is signed with the public AOSP test key, so modified packages install through the stock recovery, and ADB on TCP 5555 gives root with `su 0`.

> **Two different units are sold as "OD9".** This repository covers only the AC8227L one, whose version string starts with `JCAC10003`. The other is an Allwinner F133 unit (version string `F133-…`), and nothing here applies to it.

> **Before you flash anything**, make a full dump of your own unit, check that a package's kernel drives your touch controller, and never flash another unit's preloader or interrupt an MCU update. [Before you flash](docs/start/before-you-flash.md) has the full checklist.

**Full documentation: [ndoo.github.io/navifly-od9](https://ndoo.github.io/navifly-od9/)**, starting with [Identify your unit](https://ndoo.github.io/navifly-od9/start/identify.html). The same pages are in [docs/](docs/index.md) as Markdown.

## Licence and disclaimer

The documentation is dedicated to the public domain under **CC0 1.0** and the code is **MIT**. The vendor's own files under `reference/firmware/` are included unmodified for reference and carry no licence from this repository. [LICENSE](LICENSE) and [REUSE.toml](REUSE.toml) give the details per path.

This project is not affiliated with Navifly, Jancar, AutoChips, MediaTek, Apple or Google. Flashing firmware can make a head unit unusable, and everything here is at your own risk.
