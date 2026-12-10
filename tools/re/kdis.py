#!/usr/bin/env python3
"""Disassemble named functions of a decompressed 32-bit ARM kernel.

usage: kdis.py <Image> <Image.syms> <function> [<function> ...]

Image is the decompressed kernel (load address 0xc0008000). Image.syms is `nm -n`
output (address, type, name), e.g. from an ELF made with vmlinux-to-elf. Branch
targets are annotated with symbol names, and PC-relative literal loads with the
value and the string or symbol it points to.
Needs capstone (`pip install capstone`).
"""
import bisect
import struct
import sys

import capstone

LOAD_ADDR = 0xc0008000


def load_symbols(path):
    syms = []
    for line in open(path):
        parts = line.split()
        if len(parts) == 3:
            syms.append((int(parts[0], 16), parts[2]))
    syms.sort()
    return syms


def main(image_path, syms_path, wanted):
    image = open(image_path, "rb").read()
    syms = load_symbols(syms_path)
    addrs = [a for a, _ in syms]

    def read(va, n):
        off = va - LOAD_ADDR
        return image[off:off + n] if 0 <= off < len(image) else None

    def symbolize(addr):
        i = bisect.bisect_right(addrs, addr) - 1
        if i < 0:
            return hex(addr)
        base, name = syms[i]
        return name if addr == base else "%s+0x%x" % (name, addr - base)

    def c_string(addr):
        raw = read(addr, 80)
        if not raw:
            return None
        s = raw.split(b"\0")[0]
        if len(s) >= 3 and all(32 <= c < 127 or c in (9, 10) for c in s):
            return s.decode("latin1")
        return None

    md = capstone.Cs(capstone.CS_ARCH_ARM, capstone.CS_MODE_ARM)
    for want in wanted:
        for idx, (start, name) in enumerate(syms):
            if name != want:
                continue
            end = syms[idx + 1][0]
            print("=== %s @ %x (%d bytes)" % (name, start, end - start))
            for ins in md.disasm(read(start, end - start), start):
                note = ""
                if ins.mnemonic in ("bl", "b", "blx") and ins.op_str.startswith("#"):
                    note = " ; " + symbolize(int(ins.op_str[1:], 16))
                elif ins.mnemonic == "ldr" and "[pc" in ins.op_str:
                    try:
                        off = int(ins.op_str.split("#")[1].rstrip("]"), 16) if "#" in ins.op_str else 0
                    except ValueError:
                        off = 0
                    raw = read(ins.address + 8 + off, 4)
                    if raw:
                        value = struct.unpack("<I", raw)[0]
                        s = c_string(value)
                        if s:
                            target = repr(s)
                        elif 0xc0000000 <= value < 0xd0000000:
                            target = symbolize(value)
                        else:
                            target = ""
                        note = " ; =0x%x %s" % (value, target)
                print("  %x: %-7s %s%s" % (ins.address, ins.mnemonic, ins.op_str, note))


if __name__ == "__main__":
    if len(sys.argv) < 4:
        sys.exit(__doc__)
    main(sys.argv[1], sys.argv[2], sys.argv[3:])
