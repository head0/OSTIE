# ADR 0001 — Building map files from any source

**Status:** accepted by Hugo · 08/12/2026 · would refine D-09, D-19 and D-23

## Context

Today a region map is cut out of the Protomaps daily world build (OpenStreetMap) by `OSTIE-Maps/build.sh`. D-19 asks for IGN BD TOPO in France with the same style, and the brief of 08/12/2026 asks for a pipeline that does not depend on one source. BD TOPO covers France only; Hugo is in Luxembourg, and a region such as Metz–Luxembourg crosses the border.

The app must not care where a map comes from: it reads one kind of file with one style (`app/src/main/assets/map/style.json`, which reads the Protomaps basemap layers: `earth`, `water`, `landuse`, `roads`, `buildings`, `places`, `boundaries`…).

## Options

| | Option | For | Against |
| --- | --- | --- | --- |
| A | **One schema, one mapping per source.** Every source is converted into the layers and attributes the style already reads. Tool: Planetiler with a declarative mapping file (YAML) per source. | One style, one app code path; the border is invisible (D-19); a new country is a new mapping file, no code. Planetiler reads OpenStreetMap, GeoPackage and shapefiles, writes PMTiles directly, is released monthly (0.11.2 on 08/12/2026) and is one Java file to run in CI. | BD TOPO classes must be mapped by hand to Protomaps `kind` values, and the mapping must follow BD TOPO releases (four a year). |
| B | Same schema, GDAL (`ogr2ogr`) + tippecanoe. | The most used pair for this job; tippecanoe simplifies low zooms best. | Two tools and shell glue per source; tippecanoe has no ready-made binary and is built from source in CI; the mapping lives in SQL strings. |
| C | Take IGN's own ready-made vector tiles ("Plan IGN") and ship IGN's style for France. | No conversion to write. | A second style and a visible border; IGN's schema changes without notice; bulk tile download depends on IGN's terms. Contradicts "one style" (D-19). |
| D | Stay on OpenStreetMap everywhere. | Nothing to build. | Replaces D-19, which stands. |

## Pick: A

- The schema is the Protomaps basemap schema, version 4, **restricted to what `style.json` reads**. That list is written down in `docs/formats/` and checked by a test, so a mapping that forgets a layer fails in CI rather than on the phone.
- `regions.json` gains two optional keys per region: `base` (`osm` by default, or `bdtopo`) and `elevation` (see ADR 0002). Existing regions build as before.
- OpenStreetMap regions keep using the Protomaps extract: it already is the schema, and it is the cheapest build. Planetiler is only used for sources that are not OpenStreetMap.
- A region crossing a border is built from one source for now. Stitching BD TOPO and OpenStreetMap along a border is not attempted until a real map shows it is needed.

## For Luxembourg

- **Base map: OpenStreetMap**, as today. It is complete and current in Luxembourg and D-19 already says "OpenStreetMap elsewhere". The official equivalent of BD TOPO exists (BD-L-TC, published by the Luxembourg cadastre under CC0) and could be added later as one more mapping file; nothing shows it would be better than OpenStreetMap for walking, so it goes to the backlog.
- **Elevation: the national LiDAR terrain model** (CC0), see ADR 0002. This is where Luxembourg has better open data than almost anywhere.

## How it is verified

- CI builds a small fixed area from each source and checks every tile layer the style reads is present with features.
- A static viewer page shows the package with the app's own `style.json`; CI attaches a screenshot.
- The built file passes `pmtiles verify` and the app's own header reader (`MapFileTest`).

## Not verified yet

Planetiler's mapping files against a full BD TOPO département (size, build time on a GitHub runner): the first pipeline task is a spike on one small area before anything else is built on it. Until then option B stays the fallback.
