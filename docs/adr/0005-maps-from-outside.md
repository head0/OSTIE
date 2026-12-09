# ADR 0005 — Maps from outside the catalogue: imagery, other servers, maps made on a computer

**Status:** proposed by the orchestrator · 09/12/2026 · to be validated by Hugo · would refine D-29 and D-50 (see D-54)

## Context

Hugo, 09/12/2026: push the workflow for one's own maps and for satellite images, and look at adding and keeping maps taken from Google Maps, the way ATAK does.

What the app already does (D-29, F-24, F-25, guide section "A map from another server"):

- **Y · Maps → Add a map source…**: a name and an address with `{z}`, `{x}` and `{y}`.
- **Cut this view**: the tiles of the area on screen are downloaded, with a choice of detail, the number of tiles and the weight announced first, 20,000 tiles at most, and packed into one PMTiles file like any other map.
- One line says that the server sees the area and that keeping its tiles is between the user and the provider.

This is what ATAK does with its map sources. It is not known to Hugo as such, and three things are missing next to ATAK.

## What was checked on 09/12/2026

One tile was asked from each server, from the PC, without any key:

| Source | Address pattern | Answer | Licence |
| --- | --- | --- | --- |
| IGN aerial photos (BD ORTHO, 20 cm), France | `https://data.geopf.fr/wmts?SERVICE=WMTS&REQUEST=GetTile&VERSION=1.0.0&LAYER=ORTHOIMAGERY.ORTHOPHOTOS&STYLE=normal&FORMAT=image/jpeg&TILEMATRIXSET=PM&TILEMATRIX={z}&TILEROW={y}&TILECOL={x}` | JPEG, 23 kB at zoom 14, 16 kB at zoom 18 | Licence Ouverte (open), as the rest of the RGE |
| IGN Plan v2 (the IGN's own drawn map), France | same, with `LAYER=GEOGRAPHICALGRIDSYSTEMS.PLANIGNV2` and `FORMAT=image/png` | PNG, 77 kB at zoom 14 | open |
| IGN SCAN 25 (the paper 1:25,000 map), France | same, with `LAYER=GEOGRAPHICALGRIDSYSTEMS.MAPS` | refused (HTTP 400) without a key | not open |
| Luxembourg aerial photos, latest | `https://wmts1.geoportail.lu/opendata/wmts/ortho_latest/GLOBAL_WEBMERCATOR_4_V3/{z}/{x}/{y}.jpeg` | JPEG, 33 kB at zoom 14, 26 kB at zoom 18, 14 kB at zoom 20 | CC0 (written in the service description) |

Both open addresses have the shape the app accepts today: **satellite images from open data already work in the app, with no code change**, by adding the address as a source and cutting an area.

Weights, from these tile sizes: a 10 km × 10 km area down to zoom 17 (0.8 m per pixel) is about 3,400 tiles and 75 MB; down to zoom 18 (0.4 m per pixel), about 13,600 tiles and 270 MB, under the limit of 20,000 tiles. A whole region is another matter: Luxembourg down to zoom 16 (1.5 m per pixel) is about 40,000 tiles and 1.1 GB, and four times that for each zoom more.

Not checked today: the exact wording of Google's terms (D-29 already records that they forbid keeping its tiles offline; nothing found says otherwise), the list of formats of Mobile Atlas Creator (from memory: it writes MBTiles), other open imagery outside France and Luxembourg.

## Google Maps, and what ATAK really does

ATAK ships no Google address. Its users pass around small XML files, one per source, in the format of Mobile Atlas Creator (`customMapSource`: a name, zooms, and an address with `{$z}`, `{$x}`, `{$y}`, sometimes `{$q}`); packs of them are public, Google included. ATAK then shows the source live and keeps what was seen or what was asked for an area.

For OSTIE:

- Technically a Google address is one more source: it can be added and cut today.
- Google's terms forbid storing its tiles; Google's official tile service needs a paid key and forbids it as well. D-29 stands: OSTIE never ships, names or documents that address. What a user adds is on them, and the app says so.
- So there is **nothing to build for Google itself**. What is worth building is what makes any source easier to add, see below.

## Options

| | Option | For | Against |
| --- | --- | --- | --- |
| A | **Open a source file**: "Open with OSTIE" on a Mobile Atlas Creator / ATAK source file (`.xml`) adds the source, with its zooms. | No address to type on a phone. Every ATAK pack works. OSTIE still ships no address. Small: one parser in the core, with tests. | Only the tile-address kind (`customMapSource`); the WMS kinds of those packs are left out. |
| B | **Open an MBTiles file**: a map made on a computer with Mobile Atlas Creator, QGIS or GDAL is converted on the phone into the usual PMTiles file. | One format, written by every tool: this is what "a map made with an outside tool" (D-50) needs. QGIS can render any project, the 1:25,000 look of geotribu.fr included, and the SCAN 25 for whoever holds a key. The PMTiles writer exists (`PmtilesWriter`). | Reads a SQLite file: app code, not core. A big file takes minutes and twice its size while converting. |
| C | **An imagery file per region in the catalogue**, built in `OSTIE-Maps` from open aerial photos. | Nobody sees the exact area (D-50). One tap. | About 1 GB per small region at 1.5 m per pixel, against 75 MB for one's own 10 km at twice the detail. GitHub refuses release files over 2 GB. Hours of download from IGN at each build. |
| D | **Show a source live before cutting**, as ATAK does. | One sees what one will get. | The server follows every move of the map; needs a network; against the offline habit of the app. |
| E | **A key that swaps map and imagery.** | Quick. | After block C2a, "Put on top" already does it in the Maps screen. |

## Proposal

1. **A and B are built**, behind the expert switch (D-51), as blocks C7a and C7b. They are small, additive, and inside what D-29 and D-50 already decided.
2. **C is not built now.** Imagery comes from the open sources by cutting one's own area. To be reopened if Hugo wants imagery without the server seeing the area.
3. **D and E go to the backlog.**
4. **The how-to (C8)** covers the three routes for one's own maps: a copy of `OSTIE-Maps` with its own regions; QGIS to MBTiles; Mobile Atlas Creator to MBTiles. With Hugo's agreement it also names the open addresses of the table above as examples (D-24 forbids addresses in the code, not in the guide; D-29 says OSTIE ships none: Hugo decides whether a guide counts).
5. **Google:** nothing built, nothing named.

## Questions for Hugo

- May the guide name the open addresses (IGN aerial photos, IGN Plan, Luxembourg aerial photos) as examples of sources?
- Imagery in the catalogue (option C): not now, as proposed?
- MBTiles as the one format for maps made on a computer, and the ATAK source file to add a source: agreed?
