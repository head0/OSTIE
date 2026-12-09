"""Makes the damaged map files of the code audit (docs/AUDIT-2026-12.md, findings 1 and 2) from a good one.

Used to check block A2 on a phone or an emulator: each file is opened with "Open with OSTIE".
OSTIE must refuse the first six with a message and stay open, and accept the last one.

    python tools/map/damage.py <good map.pmtiles> <output folder>

Standard library only. The good map should be small (a few MB): every file is about its size.
"""

import random
import struct
import sys
from pathlib import Path

HEADER = 127


def swapped(data: bytes, a: int, b: int) -> bytes:
    out = bytearray(data)
    out[a : a + 4], out[b : b + 4] = data[b : b + 4], data[a : a + 4]
    return bytes(out)


def main() -> None:
    good = Path(sys.argv[1]).read_bytes()
    out = Path(sys.argv[2])
    out.mkdir(parents=True, exist_ok=True)
    rng = random.Random(7)
    # Corners at 102 (west), 106 (south), 110 (east), 114 (north), degrees x 10^7, little-endian.
    west, south = struct.unpack_from("<ii", good, 102)
    same = bytearray(good)
    struct.pack_into("<ii", same, 110, west, south)
    files = {
        "a2-1-latitudes-swapped.pmtiles": swapped(good, 106, 114),
        "a2-2-longitudes-swapped.pmtiles": swapped(good, 102, 110),
        "a2-3-header-then-random.pmtiles": good[:HEADER] + rng.randbytes(len(good) - HEADER),
        "a2-4-cut-after-header.pmtiles": good[:HEADER],
        "a2-5-cut-to-a-third.pmtiles": good[: len(good) // 3],
        "a2-6-eight-bytes-then-random.pmtiles": good[:8] + rng.randbytes(300),
        "a2-7-corners-same-point.pmtiles": bytes(same),
    }
    for name, data in files.items():
        (out / name).write_bytes(data)
        print(name, len(data))


if __name__ == "__main__":
    main()
