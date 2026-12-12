#!/usr/bin/env python3
"""Add the od9dsp library and effect to an audio_effects.conf (legacy format).

usage: effects_conf.py <in.conf> <out.conf>
"""
import re
import sys

LIB = "  od9dsp {\n    path /system/lib/soundfx/libod9dsp.so\n  }\n"
FX = "  od9dsp {\n    library od9dsp\n    uuid 4d759a99-993b-46ea-8931-94511562ab2b\n  }\n"


def add(text, section, entry):
    m = re.search(r"^%s \{\n" % section, text, re.M)
    if not m:
        sys.exit("no '%s {' section" % section)
    return text[:m.end()] + entry + text[m.end():]


def main():
    src, dst = sys.argv[1:3]
    with open(src, encoding="utf-8") as f:
        text = f.read()
    if "od9dsp" not in text:
        text = add(text, "libraries", LIB)
        text = add(text, "effects", FX)
    with open(dst, "w", encoding="utf-8", newline="\n") as f:
        f.write(text)


if __name__ == "__main__":
    main()
