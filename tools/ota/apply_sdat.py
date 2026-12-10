#!/usr/bin/env python3
"""Replay a block OTA transfer list onto a fresh image and compare it with a reference.

Handles the commands img2sdat.py emits (new, zero; erase is ignored). Fails if any
partition block is left unwritten or written twice, or if the result differs from
the reference image (padded with zeros to the partition size).

usage: apply_sdat.py <transfer.list> <new.dat[.br]> <reference.img> --partition-blocks N
"""
import argparse
import hashlib
import subprocess

BLOCK = 4096
ZERO = bytes(BLOCK)


def ranges(text):
    nums = [int(n) for n in text.split(",")]
    if nums[0] != len(nums) - 1:
        raise ValueError("bad range set: " + text[:40])
    return [(nums[i], nums[i + 1]) for i in range(1, len(nums), 2)]


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("tlist")
    ap.add_argument("newdat")
    ap.add_argument("reference")
    ap.add_argument("--partition-blocks", type=int, required=True)
    a = ap.parse_args()
    n = a.partition_blocks

    with open(a.tlist) as f:
        lines = f.read().splitlines()
    if lines[0] != "4":
        raise SystemExit("expected transfer list v4")
    writes = {}  # block -> ("new", index in new.dat) | ("zero", None)
    new_idx = 0
    for line in lines[4:]:
        cmd, _, arg = line.partition(" ")
        if cmd == "erase":
            continue
        if cmd not in ("new", "zero"):
            raise SystemExit("unsupported command: " + cmd)
        for s, e in ranges(arg):
            for b in range(s, e):
                if b in writes or b >= n:
                    raise SystemExit(f"block {b} written twice or out of range")
                writes[b] = (cmd, new_idx if cmd == "new" else None)
                if cmd == "new":
                    new_idx += 1
    if len(writes) != n:
        raise SystemExit(f"{n - len(writes)} blocks not covered")

    if a.newdat.endswith(".br"):
        proc = subprocess.Popen(["brotli", "-dc", a.newdat], stdout=subprocess.PIPE)
        dat = proc.stdout
    else:
        proc, dat = None, open(a.newdat, "rb")
    built = hashlib.sha256()
    ref = hashlib.sha256()
    # Recovery consumes new.dat in command order; streaming by block number needs the two to agree.
    order = [b for _, b in sorted((v[1], b) for b, v in writes.items() if v[0] == "new")]
    if order != sorted(order):
        raise SystemExit("new.dat is not in block order; this checker needs it to be")
    with open(a.reference, "rb") as r:
        for b in range(n):
            if writes[b][0] == "new":
                blk = dat.read(BLOCK)
                if len(blk) != BLOCK:
                    raise SystemExit("new.dat shorter than transfer list")
            else:
                blk = ZERO
            built.update(blk)
            rb = r.read(BLOCK) or ZERO
            ref.update(rb.ljust(BLOCK, b"\0"))
    if dat.read(1):
        raise SystemExit("new.dat longer than transfer list")
    if proc and proc.wait() != 0:
        raise SystemExit("brotli failed")
    print(f"built     {built.hexdigest()}")
    print(f"reference {ref.hexdigest()}")
    if built.digest() != ref.digest():
        raise SystemExit("MISMATCH")
    print("OK")


if __name__ == "__main__":
    main()
