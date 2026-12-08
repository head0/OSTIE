#!/usr/bin/env python3
"""Builds the MGRS reference table used by the core tests (see README.md).

Every point is converted to a 1 m MGRS reference by two independent programs:
  - the `mgrs` PyPI package, which wraps the NGA GEOTRANS C code;
  - GeoConvert, the command-line tool of GeographicLib (C++, Charles Karney).
Rows where both agree go to the reference table; the others go to
disagreements.csv with both answers. Nothing is dropped.

The points come from a fixed seed, so running the script again gives the same
files byte for byte (with the versions named in README.md).

Usage: python3 tools/mgrs/make_reference.py
"""

import random
import subprocess
from pathlib import Path

import mgrs

SEED = 20261208
HERE = Path(__file__).resolve().parent
# Both tables sit in the test resources of `core`, where MgrsReferenceTest reads them.
RESOURCES = HERE.parent.parent / "core/src/jvmTest/resources/mgrs"
REFERENCE = RESOURCES / "reference.csv"
DISAGREEMENTS = RESOURCES / "disagreements.csv"

# UTM only: UPS (beyond 80 S and 84 N) is out of scope for OSTIE.
LAT_MIN, LAT_MAX = -80.0, 84.0

# Steps away from an edge, in degrees: on it, then 1 cm, 1 m and 100 m either side.
EDGE_STEPS = [0.0, 1e-7, -1e-7, 1e-5, -1e-5, 1e-3, -1e-3]

# Steps away from a 100 km square edge, in metres.
SQUARE_STEPS = [0.0, 0.3, -0.3, 2.0, -2.0]


def geoconvert(args, lines):
    out = subprocess.run(
        ["GeoConvert", *args], input="\n".join(lines) + "\n", capture_output=True, text=True, check=True
    )
    return out.stdout.splitlines()


def make_points(rng):
    """Returns (category, lat, lon) triples; the order is part of the output."""
    points = []

    def add(category, lat, lon):
        lat = min(max(lat, LAT_MIN), LAT_MAX)
        lon = min(max(lon, -180.0), 180.0)
        points.append((category, lat, lon))

    for _ in range(1000):
        add("uniform", rng.uniform(LAT_MIN, LAT_MAX), rng.uniform(-180, 180))

    for _ in range(500):
        add("luxembourg", rng.uniform(49.40, 50.20), rng.uniform(5.70, 6.60))
    for _ in range(500):
        add("france", rng.uniform(41.0, 51.5), rng.uniform(-5.5, 9.8))

    # The 6 E zone edge where it crosses Luxembourg, then every zone edge anywhere.
    for _ in range(40):
        lat = rng.uniform(49.40, 50.20)
        for step in EDGE_STEPS:
            add("zone-edge-6e", lat, 6.0 + step)
    for _ in range(60):
        lat = rng.uniform(LAT_MIN, LAT_MAX)
        lon = rng.randrange(-180, 181, 6)
        for step in EDGE_STEPS:
            add("zone-edge", lat, lon + step)

    # Norway: zone 32 is widened to 3 E between 56 N and 64 N.
    for _ in range(150):
        add("norway", rng.uniform(55.5, 64.5), rng.uniform(0.0, 13.0))
    for _ in range(15):
        lat = rng.uniform(56.0, 64.0)
        for lon in (3.0, 6.0, 12.0):
            for step in EDGE_STEPS:
                add("norway-edge", lat, lon + step)
    for _ in range(15):
        lon = rng.uniform(0.0, 13.0)
        for lat in (56.0, 64.0):
            for step in EDGE_STEPS:
                add("norway-edge", lat + step, lon)

    # Svalbard: zones 32, 34 and 36 do not exist between 72 N and 84 N.
    for _ in range(200):
        add("svalbard", rng.uniform(71.5, 84.0), rng.uniform(-1.0, 43.0))
    for _ in range(10):
        lat = rng.uniform(72.0, 84.0)
        for lon in (0.0, 6.0, 9.0, 12.0, 18.0, 21.0, 24.0, 30.0, 33.0, 36.0, 42.0):
            for step in EDGE_STEPS:
                add("svalbard-edge", lat, lon + step)
    for _ in range(20):
        lon = rng.uniform(-1.0, 43.0)
        for step in EDGE_STEPS:
            add("svalbard-edge", 72.0 + step, lon)

    for _ in range(300):
        add("band-x", rng.uniform(72.0, 84.0), rng.uniform(-180, 180))

    # Latitude band limits, every 8 degrees, plus 80 N (inside band X) and the two ends.
    for lat in [*range(-80, 73, 8), 80, 84]:
        for _ in range(4):
            lon = rng.uniform(-180, 180)
            for step in EDGE_STEPS:
                add("band-limit", lat + step, lon)

    for _ in range(40):
        lon = rng.uniform(-180, 180)
        for step in EDGE_STEPS:
            add("equator", step, lon)

    # 100 km square edges: take a point, move it onto the nearest 100 km line of its
    # zone (easting or northing), then step a little to either side.
    seeds = [(rng.uniform(-79.0, 83.0), rng.uniform(-180, 180)) for _ in range(120)]
    utm = geoconvert(["-u", "-p", "2"], [f"{lat:.7f} {lon:.7f}" for lat, lon in seeds])
    moved = []
    for i, line in enumerate(utm):
        zone, easting, northing = line.split()
        easting, northing = float(easting), float(northing)
        for step in SQUARE_STEPS:
            if i % 2 == 0:
                moved.append(f"{zone} {round(easting, -5) + step:.2f} {northing:.2f}")
            else:
                moved.append(f"{zone} {easting:.2f} {round(northing, -5) + step:.2f}")
    for line in geoconvert(["-g", "-p", "2"], moved):
        lat, lon = map(float, line.split())
        add("square-edge", lat, lon)

    return points


def text(degrees):
    """Seven decimals, about 1 cm. Both programs read this same text."""
    return f"{degrees:.7f}".replace("-0.0000000", "0.0000000")


def main():
    rng = random.Random(SEED)
    rows = []
    seen = set()
    for category, lat, lon in make_points(rng):
        key = (text(lat), text(lon))
        if key not in seen:
            seen.add(key)
            rows.append((category, *key))

    engine = mgrs.MGRS()
    geotrans = []
    for _, lat, lon in rows:
        try:
            geotrans.append(engine.toMGRS(float(lat), float(lon), MGRSPrecision=5))
        except Exception as error:  # the wrapper raises a plain error carrying the GEOTRANS message
            geotrans.append(f"ERROR {error}".replace(",", ";"))
    geographiclib = geoconvert(["-m", "-p", "0"], [f"{lat} {lon}" for _, lat, lon in rows])
    assert len(geographiclib) == len(rows)

    agreed = 0
    with open(REFERENCE, "w", newline="\n") as ref, open(DISAGREEMENTS, "w", newline="\n") as dis:
        ref.write("lat,lon,mgrs,category\n")
        dis.write("lat,lon,mgrs_geotrans,mgrs_geographiclib,category\n")
        for (category, lat, lon), a, b in zip(rows, geotrans, geographiclib):
            if a == b:
                ref.write(f"{lat},{lon},{a},{category}\n")
                agreed += 1
            else:
                dis.write(f"{lat},{lon},{a},{b},{category}\n")
    print(f"{len(rows)} points: {agreed} agreed, {len(rows) - agreed} disagreed")


if __name__ == "__main__":
    main()
