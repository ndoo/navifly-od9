#!/usr/bin/env python3
"""Rebuild an APK with extra or replaced entries and sign it with a v1 (JAR) signature, using the openssl CLI.

The old META-INF signature files and the v2 signing block are dropped; every other entry
keeps its compression method. Android 8.1 accepts a v1-only signature for an APK whose
certificate matches the installed package, so the platform test key re-signs a system app.

usage: sign_apk.py <in.apk> <out.apk> <cert.x509.pem> <key.pem> [name=path ...]
Each name=path argument adds or replaces the entry `name` with the contents of `path`.
"""
import base64
import hashlib
import os
import subprocess
import sys
import tempfile
import zipfile


def wrap(line):
    b = line.encode()
    out = [b[:70]]
    b = b[70:]
    while b:
        out.append(b" " + b[:69])
        b = b[69:]
    return b"\r\n".join(out) + b"\r\n"


def b64(x):
    return base64.b64encode(hashlib.sha256(x).digest()).decode()


def main(src, dst, cert, key, extra):
    add = dict(a.split("=", 1) for a in extra)
    zin = zipfile.ZipFile(src)
    entries = []  # (ZipInfo template, data)
    seen = set()
    for info in zin.infolist():
        if info.filename.startswith("META-INF/") and info.filename.upper().endswith(
                ("/MANIFEST.MF", ".SF", ".RSA", ".DSA", ".EC")):
            continue
        if info.is_dir():
            entries.append((info, b""))
            continue
        if info.filename in add:
            entries.append((info, open(add.pop(info.filename), "rb").read()))
        else:
            entries.append((info, zin.read(info.filename)))
        seen.add(info.filename)
    for name, path in add.items():
        entries.append((zipfile.ZipInfo(name, (1981, 1, 1, 0, 0, 0)), open(path, "rb").read()))
        entries[-1][0].compress_type = zipfile.ZIP_DEFLATED

    sections = []
    for info, data in entries:
        if info.is_dir():
            continue
        sections.append((info.filename, wrap("Name: " + info.filename) + wrap("SHA-256-Digest: " + b64(data)) + b"\r\n"))
    manifest = b"Manifest-Version: 1.0\r\nCreated-By: 1.0 (Android)\r\n\r\n" + b"".join(s for _, s in sections)
    sf = (b"Signature-Version: 1.0\r\nCreated-By: 1.0 (Android)\r\n" +
          wrap("SHA-256-Digest-Manifest: " + b64(manifest)) + b"\r\n")
    sf += b"".join(wrap("Name: " + n) + wrap("SHA-256-Digest: " + b64(s)) + b"\r\n" for n, s in sections)

    with tempfile.TemporaryDirectory() as tmp:
        sfp, sig = os.path.join(tmp, "CERT.SF"), os.path.join(tmp, "CERT.RSA")
        open(sfp, "wb").write(sf)
        subprocess.run(["openssl", "cms", "-sign", "-binary", "-noattr", "-nosmimecap", "-md", "sha256",
                        "-outform", "DER", "-signer", cert, "-inkey", key, "-in", sfp, "-out", sig],
                       check=True)
        rsa = open(sig, "rb").read()

    with zipfile.ZipFile(dst, "w") as zout:
        for name, data in (("META-INF/MANIFEST.MF", manifest), ("META-INF/CERT.SF", sf), ("META-INF/CERT.RSA", rsa)):
            zi = zipfile.ZipInfo(name, (1981, 1, 1, 0, 0, 0))
            zi.compress_type = zipfile.ZIP_DEFLATED
            zout.writestr(zi, data)
        for info, data in entries:
            zi = zipfile.ZipInfo(info.filename, info.date_time)
            zi.compress_type = info.compress_type
            zi.external_attr = info.external_attr
            zout.writestr(zi, data)


if __name__ == "__main__":
    if len(sys.argv) < 5:
        raise SystemExit(__doc__)
    main(sys.argv[1], sys.argv[2], sys.argv[3], sys.argv[4], sys.argv[5:])
