"""Renders the app icon (same geometry as the Android adaptive icon) to PNGs, no dependencies.

Usage: python make_icons.py <repo>/simple-repeat-alarm
"""
import math
import os
import struct
import sys
import zlib

ACCENT = (0xE4, 0x57, 0x2E)
WHITE = (255, 255, 255)

# Glyph geometry in the 108x108 adaptive-icon space.
CX, CY, R, ARC_HW = 54.0, 54.0, 20.0, 2.5
HANDS = [((54, 43), (54, 54)), ((54, 54), (61, 58))]
HAND_HW = 2.25
TRI = [(74, 44), (80.5, 54.5), (67.5, 54.5)]


def seg_dist(px, py, a, b):
    ax, ay = a
    bx, by = b
    dx, dy = bx - ax, by - ay
    t = max(0.0, min(1.0, ((px - ax) * dx + (py - ay) * dy) / (dx * dx + dy * dy)))
    return math.hypot(px - (ax + t * dx), py - (ay + t * dy))


def arc_dist(px, py):
    dx, dy = px - CX, py - CY
    if dx > 0 and dy < 0:  # the open (top-right) quadrant: distance to the end caps
        return min(math.hypot(dx, dy + R), math.hypot(dx - R, dy))
    return abs(math.hypot(dx, dy) - R)


def tri_sdf(px, py):
    d = -1e9
    n = len(TRI)
    # TRI is clockwise in screen space; outward normals point right of each edge.
    for i in range(n):
        ax, ay = TRI[i]
        bx, by = TRI[(i + 1) % n]
        ex, ey = bx - ax, by - ay
        length = math.hypot(ex, ey)
        nx, ny = ey / length, -ex / length
        d = max(d, (px - ax) * nx + (py - ay) * ny)
    return d


def coverage(gx, gy, px_per_unit):
    aa = 0.5 / px_per_unit  # half a pixel, in glyph units
    def cov(sd):
        return max(0.0, min(1.0, 0.5 - sd / (2 * aa)))
    c = cov(arc_dist(gx, gy) - ARC_HW)
    for a, b in HANDS:
        c = max(c, cov(seg_dist(gx, gy, a, b) - HAND_HW))
    t = tri_sdf(gx, gy)
    # The triangle winding may be either way; inside is where all edge distances share a sign.
    c = max(c, cov(t))
    return c


def render(width, height, glyph_px):
    """glyph_px: how many output pixels one glyph unit spans."""
    rows = []
    for y in range(height):
        row = bytearray([0])
        gy = CY + (y + 0.5 - height / 2) / glyph_px
        for x in range(width):
            gx = CX + (x + 0.5 - width / 2) / glyph_px
            c = 0.0
            if 25 < gx < 85 and 25 < gy < 85:
                c = coverage(gx, gy, glyph_px)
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
    print("wrote", path)


def main(root):
    # Sanity check triangle orientation once: centroid must be inside.
    cx = sum(p[0] for p in TRI) / 3
    cy = sum(p[1] for p in TRI) / 3
    if tri_sdf(cx, cy) > 0:
        TRI.reverse()

    # iOS: the glyph fills ~48% of the icon.
    size = 1024
    write_png(os.path.join(root, "ios/SimpleRepeatAlarm/Assets.xcassets/AppIcon.appiconset/AppIcon-1024.png"),
              size, size, render(size, size, size / 108 * 1.25))
    # Google Play hi-res icon (Play applies its own mask), same proportions as the adaptive icon.
    write_png(os.path.join(root, "store/android/icon-512.png"), 512, 512, render(512, 512, 512 / 108 * 1.25))
    # Google Play feature graphic.
    write_png(os.path.join(root, "store/android/feature-graphic-1024x500.png"), 1024, 500, render(1024, 500, 500 / 108 * 1.6))


if __name__ == "__main__":
    main(sys.argv[1])
