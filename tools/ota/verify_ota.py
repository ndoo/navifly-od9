#!/usr/bin/env python3
"""Check an OTA zip's whole-file signature the way Android 8.1 recovery's verify_file does.

The key is read from a recovery `res/keys` file in mincrypt format (`{64,0x...,{n},{rr}}`,
optionally prefixed v2/v3/v4/v5); only RSA-2048 with SHA-1 (v1, e=3; v2, e=65537) is handled,
which covers the JCAC10003 recoveries.

usage: verify_ota.py <ota.zip> <res/keys>
"""
import hashlib
import re
import sys

EOCD = b"PK\x05\x06"
SHA1_DIGESTINFO = bytes.fromhex("3021300906052b0e03021a05000414")


def load_key(path):
    text = open(path).read().strip().split("\n")[0]
    m = re.match(r"(v\d)?\s*\{(\d+),\s*(0x[0-9a-fA-F]+),\s*\{([^}]*)\}", text)
    if not m:
        raise SystemExit("unrecognised key format")
    version = m.group(1) or "v1"
    if version not in ("v1", "v2"):
        raise SystemExit(f"key {version} is not RSA-2048/SHA-1; extend this checker")
    words = [int(w) for w in m.group(4).split(",")]
    n = sum(w << (32 * i) for i, w in enumerate(words))
    return n, (3 if version == "v1" else 65537)


def der(buf, pos):
    tag = buf[pos]
    ln = buf[pos + 1]
    pos += 2
    if ln & 0x80:
        k = ln & 0x7F
        ln = int.from_bytes(buf[pos:pos + k], "big")
        pos += k
    return tag, pos, pos + ln


def children(buf, start, end):
    out = []
    while start < end:
        tag, s, e = der(buf, start)
        out.append((tag, s, e))
        start = e
    return out


def rsa_signature(pkcs7):
    _, s, e = der(pkcs7, 0)                       # ContentInfo
    _, oid_end = der(pkcs7, s)[1:]
    _, s, e = der(pkcs7, oid_end)                 # [0] explicit
    _, s, e = der(pkcs7, s)                       # SignedData
    fields = children(pkcs7, s, e)
    signer_infos = fields[-1]
    infos = children(pkcs7, signer_infos[1], signer_infos[2])
    if len(infos) != 1:
        raise SystemExit("expected exactly one SignerInfo")
    si = children(pkcs7, infos[0][1], infos[0][2])
    if any(t == 0xA0 for t, _, _ in si):
        raise SystemExit("signed attributes present; recovery rejects them")
    tag, s, e = si[-1]
    if tag != 0x04:
        raise SystemExit("SignerInfo does not end in an OCTET STRING signature")
    return pkcs7[s:e]


def main(path, keys):
    n, exp = load_key(keys)
    data = open(path, "rb").read()
    footer = data[-6:]
    if footer[2:4] != b"\xff\xff":
        raise SystemExit("FAIL: no signature footer")
    sig_start = footer[0] | footer[1] << 8
    comment_len = footer[4] | footer[5] << 8
    if sig_start > comment_len or sig_start - 6 < 256:
        raise SystemExit("FAIL: footer sizes are inconsistent")
    eocd_len = comment_len + 22
    eocd = data[-eocd_len:]
    if eocd[:4] != EOCD or EOCD in eocd[4:]:
        raise SystemExit("FAIL: EOCD record not found exactly once")
    if int.from_bytes(eocd[20:22], "little") != comment_len:
        raise SystemExit("FAIL: zip comment length disagrees with footer")
    signed_len = len(data) - eocd_len + 22 - 2
    digest = hashlib.sha1(data[:signed_len]).digest()
    sig = rsa_signature(data[len(data) - sig_start:len(data) - 6])
    m = pow(int.from_bytes(sig, "big"), exp, n).to_bytes(256, "big")
    want = b"\x00\x01" + b"\xff" * (256 - 3 - len(SHA1_DIGESTINFO) - 20) + b"\x00" + SHA1_DIGESTINFO + digest
    if m != want:
        raise SystemExit("FAIL: signature does not verify")
    print(f"OK {path}: signed length {signed_len}, sha1 {digest.hex()}")


if __name__ == "__main__":
    if len(sys.argv) != 3:
        sys.exit(__doc__)
    main(*sys.argv[1:])
