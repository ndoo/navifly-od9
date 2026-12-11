#!/usr/bin/env python3
"""Align the stored entries of an APK the way `zipalign -p 4` does: shared libraries to 4096
bytes and every other stored entry to 4 bytes, by padding the local header's extra field.

Entry contents, and so a v1 (JAR) signature, are unchanged. A v2 signing block would break;
run this on v1-signed output such as sign_apk.py's.

usage: zipalign.py <in.apk> <out.apk>
"""
import struct
import sys
import zipfile


def main(src, dst):
    zin = zipfile.ZipFile(src)
    raw = open(src, "rb").read()
    out = bytearray()
    central = bytearray()
    for info in zin.infolist():
        off = info.header_offset
        sig, ver, flag, meth, mtime, mdate, crc, csize, usize, nlen, elen = struct.unpack_from(
            "<IHHHHHIIIHH", raw, off)
        assert sig == 0x04034B50 and not flag & 0x08, info.filename
        name = raw[off + 30:off + 30 + nlen]
        data = raw[off + 30 + nlen + elen:off + 30 + nlen + elen + csize]
        extra = b""
        if meth == 0:
            align = 4096 if info.filename.endswith(".so") else 4
            start = len(out) + 30 + nlen
            extra = b"\0" * ((-start) % align)
        new_off = len(out)
        out += struct.pack("<IHHHHHIIIHH", sig, ver, flag, meth, mtime, mdate, crc, csize, usize,
                           nlen, len(extra)) + name + extra + data
        central += struct.pack("<IHHHHHHIIIHHHHHII", 0x02014B50, info.create_version | (info.create_system << 8),
                               ver, flag, meth, mtime, mdate, crc, csize, usize, nlen, 0, 0, 0, 0,
                               info.external_attr, new_off) + name
    cd_off = len(out)
    out += central
    n = len(zin.infolist())
    out += struct.pack("<IHHHHIIH", 0x06054B50, 0, 0, n, n, len(central), cd_off, 0)
    open(dst, "wb").write(out)


if __name__ == "__main__":
    if len(sys.argv) != 3:
        raise SystemExit(__doc__)
    main(sys.argv[1], sys.argv[2])
