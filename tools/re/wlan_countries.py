#!/usr/bin/env python3
"""List the country codes in the regulatory table of a MediaTek gen2 Wi-Fi driver.

usage: wlan_countries.py <wlan_drv_gen2.ko> [--groups]
Reads the ARM32 relocatable object, follows the `arSupportedRegDomains` entries
(a relocated pointer to a u16 country array, a count, then sub-band data) and
prints one code per line, sorted. With --groups, prints each entry's codes on one
line instead, in table order.
"""
import struct
import sys

ENTRY = 44  # bytes per arSupportedRegDomains entry in the gen2 driver
NOT_COUNTRIES = {"DF", "FF", "UD"}  # single-purpose groups, not ISO 3166 codes


def sections(d):
    shoff = struct.unpack_from("<I", d, 0x20)[0]
    shentsize, shnum, shstrndx = struct.unpack_from("<HHH", d, 0x2E)
    secs = [struct.unpack_from("<10I", d, shoff + i * shentsize) for i in range(shnum)]
    names = {}
    for i, s in enumerate(secs):
        o = secs[shstrndx][4] + s[0]
        names[d[o:d.index(b"\0", o)].decode()] = i
    return secs, names


def symbol(d, secs, name):
    symtab = secs[secs_by_type(secs, 2)]
    strtab = secs[symtab[6]]
    for i in range(symtab[5] // 16):
        nm, val, size, info, other, shn = struct.unpack_from("<IIIBBH", d, symtab[4] + 16 * i)
        o = strtab[4] + nm
        if d[o:d.index(b"\0", o)].decode() == name:
            return val, size, shn
    raise SystemExit(f"symbol {name} not found")


def secs_by_type(secs, typ):
    return next(i for i, s in enumerate(secs) if s[1] == typ)


def main(path, groups):
    d = open(path, "rb").read()
    if d[:4] != b"\x7fELF" or d[4] != 1:
        raise SystemExit("not an ELF32 object")
    secs, names = sections(d)
    val, _, shn = symbol(d, secs, "arSupportedRegDomains")
    end, _, _ = symbol(d, secs, "arSupportedRegDomains_Passive")
    data = secs[shn]
    rodata = secs[names[".rodata"]]
    if shn != names[".data"] or end <= val or (end - val) % ENTRY:
        raise SystemExit("unexpected table layout")

    out = []
    for off in range(val, end, ENTRY):
        ptr, count = struct.unpack_from("<II", d, data[4] + off)
        # REL addend is stored in place; the relocation targets .rodata
        codes = []
        for i in range(count):
            w = struct.unpack_from("<H", d, rodata[4] + ptr + 2 * i)[0]
            codes.append(chr(w >> 8) + chr(w & 0xFF))
        out.append(codes)
    if groups:
        for codes in out:
            print(" ".join(codes))
    else:
        for c in sorted({c for codes in out for c in codes} - NOT_COUNTRIES):
            print(c)


if __name__ == "__main__":
    args = [a for a in sys.argv[1:] if not a.startswith("--")]
    if len(args) != 1:
        raise SystemExit(__doc__)
    main(args[0], "--groups" in sys.argv)
