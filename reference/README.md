# Reference

This directory holds the firmware and unit data the docs quote: build properties, decrypted configuration, the Deepcuts overlay, and a capture from a unit running V1.1.64R5. Use it to check a claim in the docs against the files it came from.

- `firmware/V1.1.80R6/`: build.prop, vendor-build.prop, scatter.txt, product_version.txt and `config/`, the decrypted contents of `iviconfig.zip` (ZipCrypto password `jancar`). `mcu/` holds a README only, because the MCU images are not redistributed. See [mcu/README.md](firmware/V1.1.80R6/mcu/README.md).
- `firmware/V1.1.30R5-deepcuts/`: the Deepcuts package's overlay config, the stock config it replaces, the config diff, the system app list, and the OTA's updater script and metadata. See its [README](firmware/V1.1.30R5-deepcuts/README.md).
- `unit-V1.1.64R5/`: getprop, packages, partitions, MCU properties and kernel version from an OD9 running V1.1.64R5, captured with [tools/unit/collect.sh](../tools/README.md). The serial number, first-boot time, DNS and install-path suffixes are zeroed, and the user apps are removed.

Apart from the READMEs and `config.diff`, the files under `firmware/` were written by the vendor (Jancar) and are included unmodified for interoperability reference. See `REUSE.toml` and `LICENSES/LicenseRef-Vendor.txt` for the licensing terms.
