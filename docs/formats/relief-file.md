# Relief file (`<region>.relief.pmtiles`), version 1

The elevation of one region (D-19). The app draws the hillshade from it and reads altitudes in it: altitude under the crosshair, elevation profile with height gain and loss, line of sight (F-04, F-19). Published next to each region map by the [OSTIE maps](https://github.com/head0/OSTIE-Maps) repository (`relief.py`), listed in the map catalogue (`relief` key), downloaded with the map.

## Content

A [PMTiles version 3](https://github.com/protomaps/PMTiles/blob/main/spec/v3/spec.md) file of raster tiles:

| What | Value |
| --- | --- |
| Tiles | PNG images, 256 × 256 pixels, Web Mercator, not compressed again (tile type 2, tile compression 1). |
| Encoding | "Terrarium": altitude in metres = red × 256 + green + blue / 256 − 32768. |
| Zooms | From 7 up to the most detailed the file has (its header says which). The ready-made regions stop at zoom 12, about 25 m per pixel: the real fineness of the source. A small map cut by the user may go further when the source allows. |
| Rounding | Altitudes are rounded to 0.25 m. |
| Metadata | `encoding` = `terrarium`, `attribution`. |

Any tool that reads PMTiles and terrarium tiles reads this file; MapLibre uses it directly as a `raster-dem` source.

## Reading an altitude

Find the tile holding the place at the file's most detailed zoom, decode the image, and interpolate between the four nearest pixels. For a long line, a lower zoom gives fewer tiles to read for the same result on screen.

## Rules

- Readers ignore metadata keys they do not know; any other change makes a new version number.
- Data: Terrain Tiles on AWS Open Data (SRTM, EU-DEM and others; see the attribution in the file). D-19 asks for finer sources where they exist (Luxembourg LiDAR, IGN RGE ALTI): they can replace this one without changing the format.
- Since D-31 a region can name its elevation source in the maps repository (`elevation` key: Luxembourg LiDAR, IGN RGE ALTI, Copernicus DEM GLO-30). Its relief file is then cut from the same grid as its [contours file](contours-file.md), with that source in `attribution`; the format, the zooms and the 25 m per pixel of the ready-made regions stay the same. At 25 m per pixel a sharp summit reads a few metres low whatever the source: a pixel is the average of the ground it covers.
