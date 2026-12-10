#!/usr/bin/env python3
"""Print an APK's package, versionCode, versionName, minSdk, native ABIs and the
SHA-256 of its signing certificate per scheme (v1 META-INF/*.RSA, v2, v3), and the
one Android 8.1 checks (v2, else v1).

usage: apkinfo.py <apk>
Exit status 1 if the APK has no v1 or v2 signature.
"""
import hashlib
import struct
import subprocess
import sys
import zipfile

ATTR_IDS = {0x0101021B: "versionCode", 0x0101021C: "versionName", 0x0101020C: "minSdkVersion"}


def string_pool(d, off):
    hsize, = struct.unpack_from("<H", d, off + 2)
    count, _, flags, start = struct.unpack_from("<IIII", d, off + 8)
    utf8 = flags & 0x100
    out = []
    for i in range(count):
        p = off + start + struct.unpack_from("<I", d, off + hsize + 4 * i)[0]
        if utf8:
            p += 2 if d[p] & 0x80 else 1
            n = d[p]
            if n & 0x80:
                n = ((n & 0x7F) << 8) | d[p + 1]
                p += 1
            out.append(d[p + 1:p + 1 + n].decode("utf-8", "replace"))
        else:
            n, = struct.unpack_from("<H", d, p)
            if n & 0x8000:
                n = ((n & 0x7FFF) << 16) | struct.unpack_from("<H", d, p + 2)[0]
                p += 2
            out.append(d[p + 2:p + 2 + 2 * n].decode("utf-16le", "replace"))
    return out


def manifest(d):
    strings, resids, info = [], [], {}
    off = 8
    while off < len(d):
        typ, hsize, size = struct.unpack_from("<HHI", d, off)
        if typ == 0x0001:
            strings = string_pool(d, off)
        elif typ == 0x0180:
            resids = list(struct.unpack_from("<%dI" % ((size - hsize) // 4), d, off + hsize))
        elif typ == 0x0102:
            name, = struct.unpack_from("<I", d, off + 20)
            astart, asize, acount = struct.unpack_from("<HHH", d, off + 24)
            tag = strings[name]
            for i in range(acount):
                a = off + 16 + astart + i * asize
                _, aname, raw, _, _, vtype, data = struct.unpack_from("<IIiHBBI", d, a)
                key = ATTR_IDS.get(resids[aname] if aname < len(resids) else 0, strings[aname])
                val = strings[raw] if raw >= 0 else (data if vtype in (0x10, 0x11) else hex(data))
                if tag == "manifest" and key in ("package", "versionCode", "versionName"):
                    info[key] = val
                elif tag == "uses-sdk" and key == "minSdkVersion":
                    info[key] = val
        off += size
    return info


def u32(d, p):
    return struct.unpack_from("<I", d, p)[0]


def block_cert(apk):
    d = open(apk, "rb").read()
    eocd = d.rfind(b"PK\x05\x06")
    cd = u32(d, eocd + 16)
    if d[cd - 16:cd] != b"APK Sig Block 42":
        return {}
    size, = struct.unpack_from("<Q", d, cd - 24)
    p, end = cd - size - 8 + 8, cd - 24
    pairs = {}
    while p < end:
        n, = struct.unpack_from("<Q", d, p)
        pairs[u32(d, p + 8)] = d[p + 12:p + 8 + n]
        p += 8 + n
    found = {}
    for sid, scheme in ((0x7109871A, "v2"), (0xF05368C0, "v3")):
        v = pairs.get(sid)
        if v is None:
            continue
        signer = v[8:8 + u32(v, 4)]          # first signer of the signers sequence
        sd = signer[4:4 + u32(signer, 0)]    # signed data
        dig_len = u32(sd, 0)
        certs = sd[4 + dig_len + 4:]         # certificates sequence
        found[scheme] = certs[4:4 + u32(certs, 0)]
    return found


def v1_cert(apk, z):
    for n in z.namelist():
        if n.startswith("META-INF/") and n.rsplit(".", 1)[-1] in ("RSA", "DSA", "EC"):
            pem = subprocess.run(["openssl", "pkcs7", "-inform", "DER", "-print_certs"],
                                 input=z.read(n), capture_output=True, check=True).stdout
            der = subprocess.run(["openssl", "x509", "-outform", "DER"],
                                 input=pem, capture_output=True, check=True).stdout
            return der
    return None


def main():
    apk = sys.argv[1]
    z = zipfile.ZipFile(apk)
    info = manifest(z.read("AndroidManifest.xml"))
    abis = sorted({n.split("/")[1] for n in z.namelist() if n.startswith("lib/") and n.count("/") >= 2})
    certs = block_cert(apk)
    v1 = v1_cert(apk, z)
    if v1:
        certs["v1"] = v1
    for k in ("package", "versionCode", "versionName", "minSdkVersion"):
        print("%s=%s" % (k, info.get(k, "")))
    print("abis=%s" % ",".join(abis))
    for scheme in ("v1", "v2", "v3"):
        if scheme in certs:
            print("cert_%s_sha256=%s" % (scheme, hashlib.sha256(certs[scheme]).hexdigest()))
    # Android 8.1 verifies v2 (else v1); v3 is ignored there.
    oreo = certs.get("v2") or certs.get("v1")
    print("cert_oreo_sha256=%s" % (hashlib.sha256(oreo).hexdigest() if oreo else "none"))
    return 0 if oreo else 1


if __name__ == "__main__":
    sys.exit(main())
