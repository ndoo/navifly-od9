#!/usr/bin/env python3
"""Add DSP to the app whitelist of QuickBootManager's qb_list.xml.

usage: qb_list.py <in.xml> <out.xml>
"""
import re
import sys

PKG = "org.od9.dsp"


def main():
    src, dst = sys.argv[1:3]
    with open(src, encoding="utf-8") as f:
        text = f.read()
    if '"%s"' % PKG not in text:
        last = None
        for last in re.finditer(r"^([ \t]*)<app_whitelist [^\n]*\n", text, re.M):
            pass
        if last is None:
            sys.exit("no <app_whitelist> entry")
        entry = '%s<app_whitelist name="%s" />\n' % (last.group(1), PKG)
        text = text[:last.end()] + entry + text[last.end():]
    with open(dst, "w", encoding="utf-8", newline="\n") as f:
        f.write(text)


if __name__ == "__main__":
    main()
