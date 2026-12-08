# ADR 0002 — Contours and elevation sources

**Status:** accepted by Hugo · 08/12/2026 · would refine D-19 and `formats/relief-file.md`

## Context

Each region already has a relief file: elevation tiles (terrarium PNG, PMTiles) at about 25 m per pixel, from the open Terrain Tiles on AWS. MapLibre draws the hillshade from it and the app reads altitudes in it. Contour lines do not exist yet. D-19 asks for contours "as lightweight vector lines" and for the most precise open elevation data. `NEXT.md` (16/11/2026) notes a lead to check first: drawing contours on the phone from the relief file.

## Options for contours

| | Option | For | Against |
| --- | --- | --- | --- |
| A | **Built in advance**, one vector file per region (`<id>.contours.pmtiles`), downloaded with the map like the names and relief files. | What D-19 says. Built with GDAL (`gdal_contour`), the standard tool. Can use the fine source (LiDAR) while the relief file stays at 25 m. Nothing to compute on the Galaxy S7. | One more file per region. An area cut by the user from a map source (F-25) has no contours. |
| B | Computed on the phone from the relief file. | No extra download; works for cut areas. | The only maintained library (`maplibre-contour`) is for the web version of MapLibre; on Android it would be our own contouring and tile code, against D-12. From a 25 m grid the lines are coarse. Costs CPU on the floor device. |
| C | Contours merged into the base map file. | One file. | The base map can no longer be a plain cut of the Protomaps build; relief cannot be updated on its own. |

## Pick: A

- File: PMTiles, vector tiles, one layer `contours`, attributes `ele` (metres) and `index` (true every fifth line). Interval 10 m, index lines every 50 m. Zooms 11 to 14, over-zoomed beyond.
- Listed in the catalogue under an optional `contours` key, same shape as `names` and `relief`. Readers ignore keys they do not know, so the catalogue stays version 1.
- Option B goes to the backlog for cut areas.

## Elevation sources

| Area | Source | Licence | Native fineness |
| --- | --- | --- | --- |
| Luxembourg | National LiDAR terrain model (cadastre, data.public.lu) | CC0 | under 1 m |
| France | IGN RGE ALTI | Etalab 2.0 | 1 to 5 m |
| Elsewhere | Copernicus DEM GLO-30 | Free, attribution | 30 m |
| Fallback | Terrain Tiles on AWS (today's source) | Mixed, attribution | about 30 m |

- All of them go through GDAL into one intermediate grid per region (resampled to 5 m at most); contours and the relief file are both made from it. The relief file format does not change, and ready-made regions stay at about 25 m per pixel (decided 15/11/2026): the fine source is spent on the contours, which stay small as vectors.
- `regions.json` gains an optional `elevation` key naming the source; default is today's.

## Hillshade

D-19 says "pre-rendered raster tiles"; what is merged draws it on the phone from the relief file, which is needed anyway for altitudes. Proposal: record that as the decision (no second raster file), unless the Galaxy S7 measurements say otherwise.

## How it is verified

- Altitude read from the built relief file at published summits (Kneiff, 560 m, for Luxembourg) within 2 m for LiDAR, 10 m for Copernicus.
- Every `ele` in the contours file is a multiple of 10; the highest contour around the summit is the right one.
- Size of the Luxembourg contours file measured and reported; target under 30 MB.
- Shown in the viewer page of ADR 0001 with the style's new contour layers.
