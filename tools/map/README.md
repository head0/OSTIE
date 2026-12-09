# Offline maps

OSTIE reads its maps as **PMTiles files** (D-09, D-23):

- a **light world map** (zoom 5, about 15 MB) shipped inside the app, so it never opens on an empty screen;
- one **region map** with full detail (zoom 15), that the user gets once and keeps.

## How a map gets onto the phone

- **Open with OSTIE:** tap a `.pmtiles` file in the phone's Downloads (or anywhere) and choose OSTIE. The app checks it is a map, copies it into its own folder and shows it. The new region map replaces the previous one.
- **From the catalogue:** at first launch (or with Y / the *Maps* button), pick a region of the [OSTIE maps](https://github.com/head0/OSTIE-Maps) catalogue and download it in the app (D-23).
- **For testing:** `adb push luxembourg.pmtiles /sdcard/Android/data/ostie.app/files/maps/` still works.

## Build the maps

Without any local tool: *Actions* tab → *Build map* → *Run workflow*. The `luxembourg-map` file is ready a few minutes later in the run's artifacts. The world map is built by the *Build and test* workflow itself, once a month, and packed into the APK.

With `pmtiles` installed locally:

```bash
./build-luxembourg.sh                         # Luxembourg, latest Protomaps build
./build-luxembourg.sh 20261101 out.pmtiles    # a specific build, an output name
./build-world.sh ../../app/src/main/assets/map/world.pmtiles   # world map for a local app build
./extract.sh 5.9,49.4,6.5,50.2 15 my-area.pmtiles             # any area: bbox, max zoom, output
```

A local app build without `world.pmtiles` still works: it just has no world map.

## Roadmap

| Layer | Source | Licence | Status |
| --- | --- | --- | --- |
| Base map | OpenStreetMap via Protomaps | ODbL | Done (world + Luxembourg) |
| Relief | Luxembourg LiDAR, Copernicus DEM elsewhere (hillshade + contours) | Open data | To do |
| France base map | IGN BD TOPO, same style | Etalab 2.0 | Pipeline proven on one small area (08/12/2026: `sources/bdtopo.yml` in the maps repository, schema in `docs/formats/map-tiles.md`); no region published from it yet |
| Place names | Bundled Noto Sans glyphs | SIL OFL | Done |
| Satellite | Map sources added by address (F-24) | Depends on the source | Later |

The style (`app/src/main/assets/map/style.json`) is inspired by the IGN Plan Classique. Names are local (D-25), with Noto Sans fonts bundled in `app/src/main/assets/fonts` to stay 100 % offline.

## Damaged map files (block A2)

`damage.py` makes, from a small good map, the damaged files of the code audit (`docs/AUDIT-2026-12.md`, findings 1 and 2), to check on a phone or an emulator that *Open with OSTIE* refuses them: `python tools/map/damage.py <good.pmtiles> <folder>`. Standard library only.
