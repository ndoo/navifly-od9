#!/usr/bin/env python3
"""List the callers of named functions in a decompressed 32-bit ARM kernel.

usage: kcallers.py <Image> <Image.syms> <function> [<function> ...]

Scans the kernel text (load address 0xc0008000 up to `_etext`) for ARM-mode BL
instructions whose target is one of the named functions, and prints
`caller -> callee xN`. Thumb code and indirect calls are not found. Image.syms is
`nm -n`-style output (address, type, name).
"""
import bisect
import struct
import sys
from collections import Counter

LOAD_ADDR = 0xc0008000


def main(image_path, syms_path, targets):
    image = open(image_path, "rb").read()
    syms = []
    for line in open(syms_path):
        parts = line.split()
        if len(parts) == 3:
            syms.append((int(parts[0], 16), parts[2]))
    syms.sort()
    addrs = [a for a, _ in syms]
    target_at = {a: name for a, name in syms if name in targets}
    etext = next(a for a, name in syms if name == "_etext")

    calls = Counter()
    for off in range(0, etext - LOAD_ADDR, 4):
        word = struct.unpack_from("<I", image, off)[0]
        # condition 0xF in this encoding is BLX (immediate), a call into Thumb code
        if (word & 0x0f000000) != 0x0b000000 or (word >> 28) == 0xf:
            continue
        imm = word & 0xffffff
        if imm & 0x800000:
            imm -= 0x1000000
        dest = LOAD_ADDR + off + 8 + imm * 4
        if dest in target_at:
            pc = LOAD_ADDR + off
            caller = syms[bisect.bisect_right(addrs, pc) - 1][1]
            calls[(caller, target_at[dest])] += 1
    for (caller, callee), n in sorted(calls.items()):
        print("%s -> %s x%d" % (caller, callee, n))


if __name__ == "__main__":
    if len(sys.argv) < 4:
        sys.exit(__doc__)
    main(sys.argv[1], sys.argv[2], set(sys.argv[3:]))
