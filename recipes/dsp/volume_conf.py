#!/usr/bin/env python3
"""Give the TM2313 volumes a 0-50 scale of single chip steps, for the patched ivi-services
(ivi-services.diff).

usage: volume_conf.py config <ivi-config.ini> <out>
       volume_conf.py customer <ivi-customer.ini> <out>
       volume_conf.py prefs <Audio.xml> <out>

config:   BD37534VolumeCurve in [Audio] becomes index 0 -> mute (TM2313 volume code 63) and
          index n -> code 50 - n, 51 entries.
customer: the default, safe and Bluetooth volumes move to the 0-50 index with the same level.
prefs:    the saved master, call and ring volumes of the service move the same way.
Each mode expects a file on the stock 0-40 scale; run it once per file. See docs/modifications/dsp/internals.md.
"""
import re
import sys

MAX = 50
MUTE = 63
CURVE = ",".join("%d(%d)" % (MAX - n if n else MUTE, n) for n in range(MAX + 1))
# the volume codes of the stock table in libJanCarIVI.so, by index 0-40
STOCK = [63, 51, 48, 44, 41, 37, 33, 30, 27, 24, 22, 19, 19, 18, 17, 16, 15, 15, 14, 14, 13,
         12, 12, 11, 10, 9, 9, 9, 8, 8, 7, 6, 6, 5, 4, 3, 3, 2, 2, 1, 0]
CUSTOMER = ("DefaultVolumeMaster", "MaxSafeVolume", "MinSafeVolume", "DefaultVolumeBluetooth")
PREFS = ("10", "12", "13")


def convert(old):
    """The 0-50 index with the chip code of stock index old; stock 1 (code 51) becomes 1."""
    if not 0 <= old <= 40:
        sys.exit("volume %d is outside the stock 0-40 range: is the file already converted?" % old)
    return 0 if old == 0 else min(MAX, max(1, MAX - STOCK[old]))


def check_curve(value):
    """Parse the value as the service does: split on ',', keep the text before '('."""
    entries = value.split(",")
    if len(entries) != MAX + 1:
        sys.exit("curve has %d entries, the service needs %d" % (len(entries), MAX + 1))
    codes = []
    for n, e in enumerate(entries):
        if "(" not in e:
            sys.exit("curve entry %d has no '(': the service would throw" % n)
        codes.append(int(float(e[:e.index("(")])))
    if codes[0] != MUTE or codes[-1] != 0 or any(a <= b for a, b in zip(codes, codes[1:])):
        sys.exit("curve is not a falling list of codes from 63 to 0")


def set_key(text, key, value, section=None):
    pattern = r"^%s=[^\n]*$" % re.escape(key)
    if section:
        m = re.search(r"^\[%s\][^\n]*\n(.*?)(?=^\[|\Z)" % re.escape(section), text, re.M | re.S)
        if not m:
            sys.exit("no [%s] section" % section)
        body, n = re.subn(pattern, "%s=%s" % (key, value), m.group(1), flags=re.M)
        if n != 1:
            sys.exit("%s appears %d times in [%s]" % (key, n, section))
        return text[:m.start(1)] + body + text[m.end(1):]
    text, n = re.subn(pattern, "%s=%s" % (key, value), text, flags=re.M)
    if n != 1:
        sys.exit("%s appears %d times" % (key, n))
    return text


def map_key(text, key):
    found = re.findall(r"^%s=(\d+)" % re.escape(key), text, re.M)
    if not found:
        return text
    if len(found) != 1:
        sys.exit("%s appears %d times" % (key, len(found)))
    return set_key(text, key, str(convert(int(found[0]))))


def map_pref(text, name):
    pattern = r'(<int name="%s" value=")(\d+)(" />)' % name
    return re.sub(pattern, lambda m: m.group(1) + str(convert(int(m.group(2)))) + m.group(3), text)


def main():
    if len(sys.argv) != 4 or sys.argv[1] not in ("config", "customer", "prefs"):
        sys.exit(__doc__)
    kind, src, dst = sys.argv[1:4]
    with open(src, encoding="utf-8") as f:
        text = f.read()
    if kind == "config":
        check_curve(CURVE)
        text = set_key(text, "BD37534VolumeCurve", CURVE, "Audio")
        check_curve(re.search(r"^BD37534VolumeCurve=([^\n]*)$", text, re.M).group(1))
    elif kind == "customer":
        if not re.search(r"^DefaultVolumeMaster=", text, re.M):
            sys.exit("no DefaultVolumeMaster")
        for k in CUSTOMER:
            text = map_key(text, k)
    else:
        for k in PREFS:
            text = map_pref(text, k)
    with open(dst, "w", encoding="utf-8", newline="\n") as f:
        f.write(text)


if __name__ == "__main__":
    main()
