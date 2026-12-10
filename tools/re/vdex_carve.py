#!/usr/bin/env python3
"""Carve embedded standard-DEX files out of an ART vdex (Oreo vdex010/019/021).

usage: vdex_carve.py <in.vdex> <out_dir>
Writes <out_dir>/<stem>_<n>.dex for each DEX found, using each DEX header's
own file_size field (offset 0x20) to bound the copy.
"""
import os
import re
import struct
import sys

MAGICS = [b"dex\n035\x00", b"dex\n037\x00", b"dex\n038\x00", b"dex\n039\x00"]


def main(path, outdir):
    data = open(path, "rb").read()
    os.makedirs(outdir, exist_ok=True)
    stem = os.path.splitext(os.path.basename(path))[0]
    offsets = sorted(m.start() for mg in MAGICS for m in re.finditer(re.escape(mg), data))
    n = 0
    for off in offsets:
        size = struct.unpack_from("<I", data, off + 0x20)[0]
        if size < 0x70 or off + size > len(data):
            continue
        out = os.path.join(outdir, f"{stem}_{n}.dex")
        with open(out, "wb") as f:
            f.write(data[off:off + size])
        print(f"{out}  off={off} size={size}")
        n += 1
    if not n:
        sys.exit("no DEX carved from " + path)


if __name__ == "__main__":
    if len(sys.argv) != 3:
        sys.exit(__doc__)
    main(sys.argv[1], sys.argv[2])
