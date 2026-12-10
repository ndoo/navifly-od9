#!/usr/bin/env python3
"""Whole-file sign an OTA zip the way `signapk -w` does, using the openssl CLI.

The zip must have an empty archive comment. The signature (detached CMS, SHA-1/RSA,
no signed attributes, signer cert included) covers the file up to the comment length
field, and is stored in the comment followed by the 6-byte recovery footer.

usage: sign_ota.py <unsigned.zip> <cert.x509.pem> <key.pem> <signed.zip>
"""
import os
import struct
import subprocess
import sys
import tempfile

EOCD = b"PK\x05\x06"
MESSAGE = b"signed by SignApk\0"
SHA1_CONF = """openssl_conf = openssl_init
[openssl_init]
alg_section = evp_properties
[evp_properties]
rh-allow-sha1-signatures = yes
"""


def main(src, cert, key, out):
    data = open(src, "rb").read()
    if data[-22:-18] != EOCD or data[-2:] != b"\0\0":
        raise SystemExit("input must end with an EOCD record and an empty comment")
    signed = data[:-2]
    with tempfile.TemporaryDirectory() as tmp:
        body = os.path.join(tmp, "body")
        sig = os.path.join(tmp, "sig.der")
        open(body, "wb").write(signed)
        cmd = ["openssl", "cms", "-sign", "-binary", "-noattr", "-nosmimecap", "-md", "sha1",
               "-outform", "DER", "-signer", cert, "-inkey", key, "-in", body, "-out", sig]
        if subprocess.run(cmd, stderr=subprocess.DEVNULL).returncode != 0:
            # Fedora/RHEL crypto policy refuses SHA-1 signatures unless this property is set.
            conf = os.path.join(tmp, "openssl.cnf")
            open(conf, "w").write(SHA1_CONF)
            subprocess.run(cmd, check=True, env=dict(os.environ, OPENSSL_CONF=conf))
        signature = open(sig, "rb").read()
    sig_start = len(signature) + 6
    comment_len = len(MESSAGE) + sig_start
    if comment_len > 0xFFFF:
        raise SystemExit("signature too large for a zip comment")
    comment = MESSAGE + signature + struct.pack("<HHH", sig_start, 0xFFFF, comment_len)
    if EOCD in comment:
        raise SystemExit("EOCD marker inside the comment; re-sign")
    with open(out, "wb") as f:
        f.write(signed)
        f.write(struct.pack("<H", comment_len))
        f.write(comment)
    print(f"signed {out}: {len(signature)}-byte signature, comment {comment_len}")


if __name__ == "__main__":
    if len(sys.argv) != 5:
        sys.exit(__doc__)
    main(*sys.argv[1:])
