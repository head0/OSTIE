# Offline maps

OSTIE reads its map from **one PMTiles file** placed on the phone, with no import menu (F-01).

## Build the Luxembourg map

Without any local tool: *Actions* tab → *Build map* → *Run workflow*. The `luxembourg-map` file is ready a few minutes later in the run's artifacts.

With `pmtiles` installed locally:

```bash
./build-luxembourg.sh                        # latest Protomaps build
./build-luxembourg.sh 20261101               # a specific build
./build-luxembourg.sh 20261101 out.pmtiles   # and an output name
```

The app takes the first `.pmtiles` it finds in `Android/data/ostie.app/files/maps/` on the phone. With a USB cable and debugging on: `adb push luxembourg.pmtiles /sdcard/Android/data/ostie.app/files/maps/`. Without adb, see the open question in [NEXT.md](../../NEXT.md).

## Roadmap

| Layer | Source | Licence | Status |
| --- | --- | --- | --- |
| Base map | OpenStreetMap via Protomaps | ODbL | Script ready |
| Relief | Luxembourg LiDAR, Copernicus DEM elsewhere (hillshade + contours) | Open data | To do |
| Satellite | Luxembourg orthophotos (data.public.lu), IGN BD ORTHO | Open data, Etalab 2.0 | To do |
| France base map | IGN BD TOPO, same style | Etalab 2.0 | To do |
| Place names | Bundled fonts (glyphs) | — | To do |

The style (`app/src/main/assets/map/style.json`) is inspired by the IGN Plan Classique: green forests, blue water, white, yellow and orange roads. It shows no names yet: the fonts must be bundled first to stay 100 % offline.
