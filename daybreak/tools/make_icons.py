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

SUN_X, HORIZON, SUN_R, HW = 54.0, 63.0, 15.0, 2.5
LINES = [((30, 63), (78, 63)), ((54, 42), (54, 35)), ((39.15, 48.15), (34.2, 43.2)), ((68.85, 48.15), (73.8, 43.2))]
TRACK = ((41, 72), (67, 72))


def segment_dist(px, py, a, b):
    (ax, ay), (bx, by) = a, b
    dx, dy = bx - ax, by - ay
    t = max(0.0, min(1.0, ((px - ax) * dx + (py - ay) * dy) / (dx * dx + dy * dy)))
    return math.hypot(px - ax - t * dx, py - ay - t * dy)


def sun_dist(px, py):
    disc = math.hypot(px - SUN_X, py - HORIZON) - SUN_R
    return max(disc, py - HORIZON)


def coverage(gx, gy, px_per_unit):
    aa = 0.5 / px_per_unit

    def cov(sd):
        return max(0.0, min(1.0, 0.5 - sd / (2 * aa)))

    solid = min([sun_dist(gx, gy)] + [segment_dist(gx, gy, a, b) - HW for a, b in LINES])
    return max(cov(solid), cov(segment_dist(gx, gy, *TRACK) - HW) * TRACK_ALPHA)


def render(width, height, glyph_px):
    rows = []
    for y in range(height):
        row = bytearray([0])
        gy = 54.0 + (y + 0.5 - height / 2) / glyph_px
        for x in range(width):
            gx = 54.0 + (x + 0.5 - width / 2) / glyph_px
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
    write_png(os.path.join(ROOT, "ios/Daybreak/Assets.xcassets/AppIcon.appiconset/AppIcon-1024.png"),
              size, size, render(size, size, size / 108 * 1.25))
    write_png(os.path.join(ROOT, "store/android/icon-512.png"), 512, 512, render(512, 512, 512 / 108 * 1.25))


if __name__ == "__main__":
    main()
