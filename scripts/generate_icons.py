#!/usr/bin/env python3
"""Generate simple PNG icons without third-party packages."""
import struct
import zlib
from pathlib import Path


def chunk(tag: bytes, data: bytes) -> bytes:
    return struct.pack(">I", len(data)) + tag + data + struct.pack(">I", zlib.crc32(tag + data) & 0xFFFFFFFF)


def write_png(path: Path, size: int, rgba_at):
    raw = bytearray()
    for y in range(size):
        raw.append(0)
        for x in range(size):
            raw.extend(rgba_at(x, y, size))
    ihdr = struct.pack(">IIBBBBB", size, size, 8, 6, 0, 0, 0)
    png = b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", ihdr) + chunk(b"IDAT", zlib.compress(bytes(raw), 9)) + chunk(b"IEND", b"")
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(png)


def circle_icon(x, y, size, fill, hole=False):
    cx = cy = (size - 1) / 2
    r = size * 0.42
    inner = size * 0.18
    dx = x - cx
    dy = y - cy
    d = (dx * dx + dy * dy) ** 0.5
    if hole and d <= inner:
        return (0, 0, 0, 0)
    if d <= r:
        return fill
    if d <= r + 0.65:
        return (fill[0], fill[1], fill[2], 90)
    return (0, 0, 0, 0)


root = Path(__file__).resolve().parents[1]

# Menu bar: grey idle, blue recording (not template — color must be visible)
for name, size, color in (
    ("trayIdle.png", 16, (140, 140, 140, 255)),
    ("trayIdle@2x.png", 32, (140, 140, 140, 255)),
    ("trayRecording.png", 16, (20, 70, 140, 255)),
    ("trayRecording@2x.png", 32, (20, 70, 140, 255)),
    ("trayTemplate.png", 16, (0, 0, 0, 255)),
    ("trayTemplate@2x.png", 32, (0, 0, 0, 255)),
):
    write_png(
        root / "native-app" / "assets" / name,
        size,
        lambda x, y, s, c=color: circle_icon(x, y, s, c, hole=True),
    )

# Extension icons: blue when recording, grey when idle
for size in (16, 32, 48, 128):
    write_png(
        root / "extension" / "src" / "icons" / f"icon-{size}.png",
        size,
        lambda x, y, s: circle_icon(x, y, s, (20, 70, 140, 255), hole=True),
    )
    write_png(
        root / "extension" / "src" / "icons" / f"icon-grey-{size}.png",
        size,
        lambda x, y, s: circle_icon(x, y, s, (140, 140, 140, 255), hole=True),
    )

print("icons written")
