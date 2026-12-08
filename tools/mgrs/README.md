# MGRS reference values

OSTIE keeps its own MGRS code (D-22). This folder builds the table that code is checked against:
points converted to a 1 m MGRS reference by two independent programs.

| Source | What it is | Version used |
| --- | --- | --- |
| `mgrs` (PyPI) | Python wrapper around the NGA GEOTRANS 3.10 C++ code | 1.6.0 |
| `GeoConvert` | Command-line tool of GeographicLib (C++, Charles Karney) | 2.3 (`geographiclib-tools` 2.3-1build1, Ubuntu 24.04) |

Two notes on the choice:

- The `geographiclib` Python package has no MGRS, so the GeographicLib side is the C++ tool.
- `mgrs` is pinned to 1.6.0 on purpose. From 1.7.0 the package no longer compiles the NGA code: it
  runs a Rust translation of it. 1.6.0 is the last release that runs the NGA C++ source itself.
  (1.7.1 gives the same two files, byte for byte; checked on 08/12/2026.)

## Files

| File | Content |
| --- | --- |
| `make_reference.py` | Draws the points (fixed seed) and asks both programs |
| `core/src/jvmTest/resources/mgrs/reference.csv` | `lat,lon,mgrs,category`: the 6 229 points where both agree |
| `core/src/jvmTest/resources/mgrs/disagreements.csv` | `lat,lon,mgrs_geotrans,mgrs_geographiclib,category`: the 25 points where they differ |

Latitude and longitude are written with seven decimals (about 1 cm); both programs read that same
text. `MgrsReferenceTest` (in `core`, JVM only because it reads files) checks our code against
every row of both files.

The points are weighted to the hard places (`category` column): the 6° E zone edge through
Luxembourg, every other zone edge, the Norway (32V) and Svalbard (31X to 37X) exceptions and their
edges, latitude band limits, the equator, band X, 100 km square edges, plus a uniform set over the
world and dense sets over Luxembourg and France.

UPS (south of 80° S, north of 84° N) is out of scope: no point is drawn there.

## Run it again

```sh
sudo apt-get install geographiclib-tools
python3 -m venv /tmp/mgrs-venv
/tmp/mgrs-venv/bin/pip install -r tools/mgrs/requirements.txt
/tmp/mgrs-venv/bin/python tools/mgrs/make_reference.py
git diff --stat core/src/jvmTest/resources/mgrs   # nothing: the files come out byte for byte the same
```

## Where the two sources disagree

25 points out of 6 254. Two kinds, both understood. None is on a zone edge: at exactly 6° E (or any
other zone meridian, or 56°, 64° and 72° N for the exceptions) both programs put the point in the
zone to the east or north, and so do we.

### 1. Within half a millimetre below a metre edge (21 rows)

Example: `-43.3385098, 28.9211346` has UTM northing 5 199 800.9995 m. GeographicLib truncates and
writes `…99800`. GEOTRANS adds 0.499 mm before it truncates (`EPSILON2 4.99e-4` in its `MGRS.cpp`)
and writes `…99801`. The same thing on a 100 km edge changes the square letter (`23SPV…99999`
against `23SPA…00000`).

Two of these rows are plain bad luck among the uniform points. The other 19 are `square-edge`
points that the script places on a round metre: writing them back to seven decimals lands some of
them a fraction of a millimetre under it.

OSTIE truncates without the extra half millimetre, so it gives the GeographicLib answer. The two
answers name neighbouring 1 m squares and the point is on their shared edge: either is right.

### 2. Exactly 84° N (4 rows)

GEOTRANS still answers in UTM (band X) at exactly 84° N. GeographicLib already switches to UPS
there (`ZGC…`, `YTM…`). OSTIE does not handle UPS, and gives the GEOTRANS answer: band X includes
its northern limit. One centimetre south (83.9999999° N) all three agree.

## Worked examples from the NGA standard

None are included. The NGA documents (the universal grids standard NGA.SIG.0012, and the GEOTRANS user guide)
could not be reached from the machine this table was built on (`earth-info.nga.mil` is not on its
allowed hosts, 08/12/2026), and the GEOTRANS source shipped with `mgrs` carries no documentation.
Rather than copy values from memory or from third-party pages, the rows are left out. To add them
later: put them in a third file with the document, page and example number on each row.
