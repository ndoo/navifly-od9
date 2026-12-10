#!/usr/bin/env python3
"""Count occurrences of a string in the decompressed kernel of an Android boot image.

Exits 1 when the count is zero. Handles MediaTek-wrapped, gzip-compressed kernels
such as the AC8227L ones: the gzip stream is found by its magic inside the kernel
section.

usage: kernel_has.py <boot.img> <string>
"""
import struct
import sys
import zlib


def main(path, needle):
    d = open(path, "rb").read()
    if d[:8] != b"ANDROID!":
        raise SystemExit("not an Android boot image")
    ksize, = struct.unpack("<I", d[8:12])
    page, = struct.unpack("<I", d[36:40])
    kernel = d[page:page + ksize]
    i = kernel.find(b"\x1f\x8b\x08")
    image = zlib.decompressobj(31).decompress(kernel[i:]) if i >= 0 else kernel
    n = image.count(needle.encode())
    print(f"{path}: {n} x {needle!r} in {len(image)}-byte kernel")
    sys.exit(0 if n else 1)


if __name__ == "__main__":
    if len(sys.argv) != 3:
        sys.exit(__doc__)
    main(*sys.argv[1:])
