"""Renders the app icon (same geometry as the Android adaptive icon) to PNGs, no dependencies.

Usage: python tools/make_icons.py
"""
import math
import os
import struct
import zlib

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))

ACCENT = (0x1D, 0x7A, 0x6A)
WHITE = (255, 255, 255)
TRACK_ALPHA = 0.35

CX, CY, R, HW = 54.0, 54.0, 21.0, 3.0


def ring_dist(px, py):
    return abs(math.hypot(px - CX, py - CY) - R)


def arc_dist(px, py):
    dx, dy = px - CX, py - CY
    if dx < 0 and dy < 0:
        return min(math.hypot(dx, dy + R), math.hypot(dx + R, dy))
    return ring_dist(px, py)


def coverage(gx, gy, px_per_unit):
    aa = 0.5 / px_per_unit

    def cov(sd):
        return max(0.0, min(1.0, 0.5 - sd / (2 * aa)))

    track = cov(ring_dist(gx, gy) - HW) * TRACK_ALPHA
    arc = cov(arc_dist(gx, gy) - HW)
    return max(track, arc)


def render(width, height, glyph_px):
    rows = []
    for y in range(height):
        row = bytearray([0])
        gy = CY + (y + 0.5 - height / 2) / glyph_px
        for x in range(width):
            gx = CX + (x + 0.5 - width / 2) / glyph_px
            c = coverage(gx, gy, glyph_px) if 25 < gx < 83 and 25 < gy < 83 else 0.0
            row += bytes(round(ACCENT[i] + (WHITE[i] - ACCENT[i]) * c) for i in range(3))
        rows.append(bytes(row))
    return rows


def write_png(path, width, height, rows):
    def chunk(tag, data):
        return struct.pack(">I", len(data)) + tag + data + struct.pack(">I", zlib.crc32(tag + data) & 0xFFFFFFFF)
    raw = b"".join(rows)
    png = b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", width, height, 8, 2, 0, 0, 0))
    png += chunk(b"IDAT", zlib.compress(raw, 9)) + chunk(b"IEND", b"")
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "wb") as f:
        f.write(png)
    print("wrote", os.path.relpath(path, ROOT))


def main():
    size = 1024
    write_png(os.path.join(ROOT, "ios/PlainFastingTimer/Assets.xcassets/AppIcon.appiconset/AppIcon-1024.png"),
              size, size, render(size, size, size / 108 * 1.25))
    write_png(os.path.join(ROOT, "store/android/icon-512.png"), 512, 512, render(512, 512, 512 / 108 * 1.25))


if __name__ == "__main__":
    main()
