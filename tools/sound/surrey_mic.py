#!/usr/bin/env python3
"""Derive a microphone's on-axis response from two impulse responses.

usage: surrey_mic.py <mic.wav> <reference.wav> [<f-low> [<f-high>]]

Both files are mono PCM impulse responses (16, 24 or 32 bit) taken with the same
source at the same distance, as in the University of Surrey microphone dataset
(doi 10.5281/zenodo.4633508), where the reference is the NTi M2211 measurement
microphone. Prints "frequency dB" lines at twelfth-octave steps from f-low (100 Hz)
to f-high (20 kHz): the microphone's power spectrum divided by the reference's,
averaged over a twelfth of an octave and set to 0 dB at 1 kHz.
"""
import cmath
import math
import struct
import sys

FINE = 48


def read_wav(path):
    data = open(path, "rb").read()
    if data[:4] != b"RIFF" or data[8:12] != b"WAVE":
        sys.exit("%s: not a WAV file" % path)
    pos, fmt, body = 12, None, None
    while pos + 8 <= len(data):
        kind, n = struct.unpack("<4sI", data[pos:pos + 8])
        if kind == b"fmt ":
            fmt = struct.unpack("<HHIIHH", data[pos + 8:pos + 24])
        elif kind == b"data":
            body = data[pos + 8:pos + 8 + n]
        pos += 8 + n + (n & 1)
    if fmt is None or body is None:
        sys.exit("%s: no fmt or data chunk" % path)
    code, channels, rate, _, _, bits = fmt
    if code not in (1, 0xFFFE) or channels != 1 or bits not in (16, 24, 32):
        sys.exit("%s: need mono integer PCM of 16, 24 or 32 bits" % path)
    step = bits // 8
    s = [int.from_bytes(body[i:i + step], "little", signed=True)
         for i in range(0, len(body) - step + 1, step)]
    first = next((i for i, v in enumerate(s) if v), 0)
    last = max((i for i, v in enumerate(s) if v), default=0)
    return rate, s[first:last + 1]


def power(samples, rate, f):
    w = cmath.exp(-2j * math.pi * f / rate)
    acc = 0
    for v in reversed(samples):
        acc = acc * w + v
    return abs(acc) ** 2


def main():
    if len(sys.argv) < 3:
        sys.exit(__doc__.strip())
    lo = float(sys.argv[3]) if len(sys.argv) > 3 else 100.0
    hi = float(sys.argv[4]) if len(sys.argv) > 4 else 20000.0
    rate, mic = read_wav(sys.argv[1])
    rate_ref, ref = read_wav(sys.argv[2])
    if rate != rate_ref:
        sys.exit("sample rates differ")
    half = FINE // 24

    def ratio(k):
        f = 1000.0 * 2 ** (k / FINE)
        return power(mic, rate, f) / power(ref, rate, f)

    k0 = math.ceil(FINE * math.log2(lo / 1000.0) / 4) * 4
    k1 = math.floor(FINE * math.log2(min(hi, rate * 0.45) / 1000.0) / 4) * 4
    fine = {k: ratio(k) for k in range(k0 - half, k1 + half + 1)}

    def mean(k):
        return sum(fine[j] for j in range(k - half, k + half + 1)) / (2 * half + 1)

    zero = mean(0)
    for k in range(k0, k1 + 1, 4):
        f = 1000.0 * 2 ** (k / FINE)
        print("%.1f %.2f" % (f, 10 * math.log10(mean(k) / zero)))


if __name__ == "__main__":
    main()
