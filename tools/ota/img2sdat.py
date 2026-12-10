#!/usr/bin/env python3
"""Convert a raw ext4 image to a v4 block OTA pair: <prefix>.transfer.list + <prefix>.new.dat.

Every block of the partition is covered exactly once: all-zero runs become `zero`
commands, everything else `new`. Blocks past the end of the image (up to
--partition-blocks) count as zero, so the result does not depend on what the
partition held before.

usage: img2sdat.py <image> <out-prefix> --partition-blocks N
"""
import argparse
import os

BLOCK = 4096
NEW_CHUNK = 1024
ZERO = bytes(BLOCK)


def rangeset(pairs):
    flat = [n for p in pairs for n in p]
    return ",".join(str(n) for n in [len(flat)] + flat)


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("image")
    ap.add_argument("prefix")
    ap.add_argument("--partition-blocks", type=int, required=True)
    a = ap.parse_args()

    size = os.path.getsize(a.image)
    if size % BLOCK:
        raise SystemExit(f"{a.image}: size {size} is not a multiple of {BLOCK}")
    img_blocks = size // BLOCK
    if img_blocks > a.partition_blocks:
        raise SystemExit(f"image has {img_blocks} blocks, partition only {a.partition_blocks}")

    runs = []  # (kind, start, end)
    with open(a.image, "rb") as src, open(a.prefix + ".new.dat", "wb") as dat:
        for blk in range(a.partition_blocks):
            data = src.read(BLOCK) if blk < img_blocks else ZERO
            kind = "zero" if data == ZERO else "new"
            if kind == "new":
                dat.write(data)
            if runs and runs[-1][0] == kind and runs[-1][2] == blk and \
                    not (kind == "new" and blk - runs[-1][1] >= NEW_CHUNK):
                runs[-1][2] = blk + 1
            else:
                runs.append([kind, blk, blk + 1])

    total = sum(e - s for _, s, e in runs)
    assert total == a.partition_blocks
    with open(a.prefix + ".transfer.list", "w") as tl:
        tl.write(f"4\n{total}\n0\n0\n")
        for kind, s, e in runs:
            tl.write(f"{kind} {rangeset([(s, e)])}\n")
    with open(a.prefix + ".patch.dat", "wb"):
        pass
    new = sum(e - s for k, s, e in runs if k == "new")
    print(f"{a.image}: {a.partition_blocks} blocks, {new} new, {total - new} zero, {len(runs)} commands")


if __name__ == "__main__":
    main()
