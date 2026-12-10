#!/usr/bin/env python3
"""Patch bytes of one file inside the gzip/cpio ramdisk of an Android v0 boot/recovery image.

Kernel, second stage and header fields other than the ramdisk size and id are kept. Any
trailer after the last section (a vendor signature over the old contents) is dropped;
the AC8227L LK does not check it. The original bytes at each offset must
match, so a patch never lands on an unexpected build.

usage: patch_bootimg_ramdisk.py <in.img> <out.img> <path-in-ramdisk> <file-offset>:<old-hex>:<new-hex>...
"""
import gzip
import hashlib
import struct
import sys
import zlib


def pages(n, page):
    return (n + page - 1) // page * page


def cpio_find(cpio, path):
    pos = 0
    while pos < len(cpio):
        if cpio[pos:pos + 6] != b"070701":
            raise SystemExit("ramdisk is not newc cpio")
        f = [int(cpio[pos + 6 + 8 * i:pos + 14 + 8 * i], 16) for i in range(13)]
        filesize, namesize = f[6], f[11]
        name = cpio[pos + 110:pos + 110 + namesize - 1].decode()
        data = (pos + 110 + namesize + 3) & ~3
        if name == path:
            return data, filesize
        if name == "TRAILER!!!":
            break
        pos = (data + filesize + 3) & ~3
    raise SystemExit(f"{path} not found in ramdisk")


def main(src, dst, path, *patches):
    img = bytearray(open(src, "rb").read())
    if img[:8] != b"ANDROID!":
        raise SystemExit("not an Android boot image")
    ksize, kaddr, rsize, raddr, ssize, saddr, tags, page = struct.unpack_from("<8I", img, 8)
    k_off = page
    r_off = k_off + pages(ksize, page)
    s_off = r_off + pages(rsize, page)
    kernel = bytes(img[k_off:k_off + ksize])
    second = bytes(img[s_off:s_off + ssize])
    tail = len(img) - (s_off + pages(ssize, page))
    d = zlib.decompressobj(31)
    cpio = bytearray(d.decompress(bytes(img[r_off:r_off + rsize])))
    if not d.eof:
        raise SystemExit("ramdisk gzip stream truncated")

    data, size = cpio_find(cpio, path)
    for p in patches:
        off, old, new = p.split(":")
        off, old, new = int(off, 0), bytes.fromhex(old), bytes.fromhex(new)
        if len(old) != len(new) or off + len(old) > size:
            raise SystemExit(f"bad patch {p}")
        have = bytes(cpio[data + off:data + off + len(old)])
        if have != old:
            raise SystemExit(f"{path}+{off:#x}: expected {old.hex()}, found {have.hex()}")
        cpio[data + off:data + off + len(new)] = new
        print(f"{path}+{off:#x}: {old.hex()} -> {new.hex()}")

    ramdisk = gzip.compress(bytes(cpio), compresslevel=9, mtime=0)
    sha = hashlib.sha1()
    for blob in (kernel, ramdisk, second):
        sha.update(blob)
        sha.update(struct.pack("<I", len(blob)))
    header = bytearray(img[:page])
    struct.pack_into("<I", header, 16, len(ramdisk))
    header[576:608] = sha.digest().ljust(32, b"\0")
    out = bytes(header) + kernel.ljust(pages(ksize, page), b"\0") + \
        ramdisk.ljust(pages(len(ramdisk), page), b"\0") + \
        second.ljust(pages(ssize, page), b"\0")
    open(dst, "wb").write(out)
    print(f"{dst}: ramdisk {rsize} -> {len(ramdisk)} bytes, image {len(img)} -> {len(out)} bytes"
          f", {tail}-byte trailer dropped")


if __name__ == "__main__":
    if len(sys.argv) < 5:
        sys.exit(__doc__)
    main(*sys.argv[1:])
