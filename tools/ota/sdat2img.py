#!/usr/bin/env python3
"""Convert an Android block-based OTA pair (X.transfer.list + X.new.dat) to a raw image.

usage: sdat2img.py <transfer.list> <new.dat> <out.img>
"""
import sys

BLOCK = 4096


def ranges(text):
    nums = [int(n) for n in text.split(",")]
    if nums[0] != len(nums) - 1:
        raise ValueError("bad range set: " + text[:40])
    return [(nums[i], nums[i + 1]) for i in range(1, len(nums), 2)]


def main(tlist, newdat, out):
    with open(tlist) as f:
        lines = f.read().splitlines()
    version = int(lines[0])
    total = int(lines[1])
    start = 4 if version >= 2 else 2
    with open(newdat, "rb") as src, open(out, "wb") as dst:
        for line in lines[start:]:
            cmd, _, arg = line.partition(" ")
            if cmd != "new":
                continue
            for begin, end in ranges(arg):
                dst.seek(begin * BLOCK)
                remaining = (end - begin) * BLOCK
                while remaining:
                    chunk = src.read(min(remaining, 1 << 24))
                    if not chunk:
                        raise EOFError("new.dat shorter than transfer list")
                    dst.write(chunk)
                    remaining -= len(chunk)
        dst.truncate(max(dst.tell(), total * BLOCK))
    print(f"v{version}, {total} blocks -> {out}")


if __name__ == "__main__":
    if len(sys.argv) != 4:
        sys.exit(__doc__)
    main(*sys.argv[1:])
