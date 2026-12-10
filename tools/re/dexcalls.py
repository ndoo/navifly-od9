#!/usr/bin/env python3
"""List the readable references in each method of a DEX carved from an Oreo vdex.

jadx drops a whole method when it meets a quickened opcode. This walks the
instruction stream instead and prints strings, literals, types, static fields
and non-quickened calls in order. Quickened field accesses and virtual calls
show as field offsets / vtable indices.

usage: dexcalls.py <class-or-method regex> <file.dex> [<file.dex> ...]
"""
import re
import struct
import sys

# Instruction width in 16-bit units, indexed by opcode.
W = [1] * 256
for lo, hi, n in [
    (0x02, 0x02, 2), (0x03, 0x03, 3), (0x05, 0x05, 2), (0x06, 0x06, 3),
    (0x08, 0x08, 2), (0x09, 0x09, 3), (0x13, 0x13, 2), (0x14, 0x14, 3),
    (0x15, 0x16, 2), (0x17, 0x17, 3), (0x18, 0x18, 5), (0x19, 0x1A, 2),
    (0x1B, 0x1B, 3), (0x1C, 0x1C, 2), (0x1F, 0x20, 2), (0x22, 0x23, 2),
    (0x24, 0x26, 3), (0x29, 0x29, 2), (0x2A, 0x2C, 3), (0x2D, 0x3D, 2),
    (0x44, 0x6D, 2), (0x6E, 0x72, 3), (0x74, 0x78, 3), (0x90, 0xAF, 2),
    (0xD0, 0xE8, 2), (0xE9, 0xEA, 3), (0xEB, 0xF2, 2), (0xFA, 0xFB, 4),
    (0xFC, 0xFD, 3),
]:
    for op in range(lo, hi + 1):
        W[op] = n


def uleb(d, o):
    r = s = 0
    while True:
        b = d[o]
        o += 1
        r |= (b & 0x7F) << s
        if not b & 0x80:
            return r, o
        s += 7


class Dex:
    def __init__(self, path):
        d = self.d = open(path, "rb").read()
        h = struct.unpack_from("<14I", d, 0x38)
        self.strings = []
        for i in range(h[0]):
            _, o = uleb(d, struct.unpack_from("<I", d, h[1] + 4 * i)[0])
            self.strings.append(d[o:d.index(b"\0", o)].decode("utf-8", "replace"))
        self.types = [self.strings[struct.unpack_from("<I", d, h[3] + 4 * i)[0]]
                      for i in range(h[2])]
        def member(off, i):
            return struct.unpack_from("<HHI", d, off + 8 * i)
        self.fields = []
        for i in range(h[6]):
            c, _, n = member(h[7], i)
            self.fields.append(f"{self.short(c)}.{self.strings[n]}")
        self.methods = []
        for i in range(h[8]):
            c, _, n = member(h[9], i)
            self.methods.append((self.types[c], self.strings[n]))
        self.class_defs = (h[10], h[11])

    def short(self, t):
        return self.types[t][1:-1].split("/")[-1]

    def code(self):
        n, off = self.class_defs
        for i in range(n):
            data = struct.unpack_from("<I", self.d, off + 32 * i + 24)[0]
            if not data:
                continue
            o = data
            counts = []
            for _ in range(4):
                v, o = uleb(self.d, o)
                counts.append(v)
            for _ in range(counts[0] + counts[1]):
                _, o = uleb(self.d, o)
                _, o = uleb(self.d, o)
            for group in counts[2:]:
                idx = 0
                for _ in range(group):
                    diff, o = uleb(self.d, o)
                    idx += diff
                    _, o = uleb(self.d, o)
                    code, o = uleb(self.d, o)
                    if code:
                        yield idx, code

    def refs(self, code):
        size = struct.unpack_from("<I", self.d, code + 12)[0]
        u = struct.unpack_from(f"<{size}H", self.d, code + 16)
        pc = 0
        while pc < size:
            op = u[pc] & 0xFF
            if u[pc] in (0x100, 0x200, 0x300):  # switch / array payload
                if u[pc] == 0x100:
                    pc += u[pc + 1] * 2 + 4
                elif u[pc] == 0x200:
                    pc += u[pc + 1] * 4 + 2
                else:
                    count = u[pc + 2] | u[pc + 3] << 16
                    pc += (count * u[pc + 1] + 1) // 2 + 4
                continue
            arg = u[pc + 1] if pc + 1 < size else 0
            if op == 0x1A:
                yield f'"{self.strings[arg]}"'
            elif op == 0x12:
                v = u[pc] >> 12
                yield f"#{v - 16 if v > 7 else v}"
            elif op in (0x13, 0x16):
                yield f"#{arg - 65536 if arg > 32767 else arg}"
            elif op == 0x14:
                yield f"#{hex(arg | u[pc + 2] << 16)}"
            elif op == 0x15:
                yield f"#{hex(arg << 16)}"
            elif op in (0x1C, 0x22):
                yield f"new/class {self.types[arg]}"
            elif 0x60 <= op <= 0x6D:
                yield f"static {self.fields[arg]}"
            elif 0x6E <= op <= 0x72 or 0x74 <= op <= 0x78:
                c, n = self.methods[arg]
                yield f"{c[1:-1].split('/')[-1]}.{n}()"
            elif op in (0xE9, 0xEA):
                yield f"vcall#{arg}"
            pc += W[op]


def main(pattern, paths):
    rx = re.compile(pattern)
    for p in paths:
        dex = Dex(p)
        for idx, code in dex.code():
            cls, name = dex.methods[idx]
            label = f"{cls[1:-1].replace('/', '.')}.{name}"
            if rx.search(label):
                print(f"== {label}")
                print("   " + " | ".join(dex.refs(code)))


if __name__ == "__main__":
    if len(sys.argv) < 3:
        sys.exit(__doc__)
    main(sys.argv[1], sys.argv[2:])
