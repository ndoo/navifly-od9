#!/usr/bin/env python3
"""Read a frequency response curve off a maker's chart image.

usage: chart_curve.py <chart.png> <f-left> <f-right> <db-top> <db-bottom> [upper|lower [<f-switch>]]

The chart is a PNG (8-bit grey or RGB, not interlaced) with a logarithmic frequency
axis, a frame whose left and right edges are at f-left and f-right Hz and whose top and
bottom edges are at db-top and db-bottom, and a curve drawn thicker than the grid.
Where several curves share the chart, "upper" or "lower" picks one; with f-switch the
pick is "upper" below that frequency and "lower" above it. Prints "frequency dB" lines
at twelfth-octave steps over the part of the axis the curve covers.
"""
import struct
import sys
import zlib


def read_png(path):
    data = open(path, "rb").read()
    if data[:8] != b"\x89PNG\r\n\x1a\n":
        sys.exit("not a PNG file")
    pos, idat = 8, b""
    while pos < len(data):
        n, kind = struct.unpack(">I4s", data[pos:pos + 8])
        body = data[pos + 8:pos + 8 + n]
        pos += 12 + n
        if kind == b"IHDR":
            w, h, depth, colour, _, _, lace = struct.unpack(">IIBBBBB", body)
        elif kind == b"IDAT":
            idat += body
    if depth != 8 or colour not in (0, 2) or lace:
        sys.exit("unsupported PNG: need 8-bit grey or RGB, not interlaced")
    bpp = 3 if colour == 2 else 1
    raw = zlib.decompress(idat)
    stride = w * bpp
    rows, prev = [], bytearray(stride)
    for y in range(h):
        ft = raw[y * (stride + 1)]
        cur = bytearray(raw[y * (stride + 1) + 1:(y + 1) * (stride + 1)])
        for i in range(stride):
            a = cur[i - bpp] if i >= bpp else 0
            b = prev[i]
            c = prev[i - bpp] if i >= bpp else 0
            if ft == 1:
                cur[i] = (cur[i] + a) & 255
            elif ft == 2:
                cur[i] = (cur[i] + b) & 255
            elif ft == 3:
                cur[i] = (cur[i] + (a + b) // 2) & 255
            elif ft == 4:
                p = a + b - c
                pa, pb, pc = abs(p - a), abs(p - b), abs(p - c)
                cur[i] = (cur[i] + (a if pa <= pb and pa <= pc else b if pb <= pc else c)) & 255
        rows.append(bytes(cur[0::bpp]))
        prev = cur
    return w, h, rows


def runs(flags):
    out, start = [], None
    for i, on in enumerate(list(flags) + [False]):
        if on and start is None:
            start = i
        elif not on and start is not None:
            out.append((start, i - 1))
            start = None
    return out


def main():
    if len(sys.argv) < 6:
        sys.exit(__doc__)
    w, h, rows = read_png(sys.argv[1])
    f0, f1, d0, d1 = (float(v) for v in sys.argv[2:6])
    pick = sys.argv[6] if len(sys.argv) > 6 else "upper"
    switch = float(sys.argv[7]) if len(sys.argv) > 7 else None
    mean = sum(sum(r) for r in rows) / (w * h)
    ink = [[(v > 128) == (mean < 128) for v in r] for r in rows]

    # the frame: the longest horizontal lines, then the vertical lines between them
    row_count = [sum(r) for r in ink]
    long_rows = [y for y, n in enumerate(row_count) if n > 0.8 * max(row_count)]
    top, bottom = long_rows[0], long_rows[-1]
    col_count = [sum(ink[y][x] for y in range(top, bottom + 1)) for x in range(w)]
    long_cols = [x for x, n in enumerate(col_count) if n > 0.8 * (bottom - top)]
    left, right = long_cols[0], long_cols[-1]
    widths = sorted(b - a + 1 for a, b in runs(n > 0.8 * (bottom - top) for n in col_count))
    grid, edge = widths[len(widths) // 2], 3 * widths[-1]

    points = []
    for x in range(left + edge, right - edge):
        if col_count[x] > 0.8 * (bottom - top):
            continue
        f = f0 * (f1 / f0) ** ((x - left) / (right - left))
        thick = [(a + b) / 2 for a, b in runs(ink[y][x] for y in range(top + edge, bottom - edge))
                 if b - a + 1 >= 2.5 * grid]
        if not thick:
            continue
        upper = pick == "upper" if switch is None else f < switch
        y = top + edge + (min(thick) if upper else max(thick))
        points.append((f, d0 + (d1 - d0) * (y - top) / (bottom - top)))
    if not points:
        sys.exit("no curve found")

    step = 2 ** (1 / 12)
    f = points[0][0] * step ** 0.5
    while f * step ** 0.5 <= points[-1][0]:
        near = sorted(d for g, d in points if f / step ** 0.5 <= g < f * step ** 0.5)
        if near:
            print("%.1f %.2f" % (f, near[len(near) // 2]))
        f *= step


main()
