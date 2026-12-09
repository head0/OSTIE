# Maps index (`index.json`)

Which maps are on the phone, and in which order (D-53). One small JSON file in the maps folder of the app (`Android/data/ostie.app/files/maps/index.json`), next to the map files. Written by the app only; a file that cannot be read counts as an empty index, so no map is ever lost to a damaged index.

```json
{
  "version": 1,
  "maps": [
    { "stem": "region-1796820000000", "name": "Thionville – Metz", "regionId": "thionville-metz" },
    { "stem": "region-1796810000000", "name": "Dec 9, 2026, 1:40 PM" }
  ],
  "retired": []
}
```

| Key | Meaning |
| --- | --- |
| `maps` | The installed maps, **the upper one first**. Over its whole rectangle the first map hides every map after it. |
| `maps[].stem` | The name of the map's files in the folder: `<stem>.pmtiles` is the map, `<stem>.names`, `<stem>.relief` and `<stem>.contours` go with it when they exist. Unique for each installation and never reused: MapLibre crashes if a file it draws changes under the same name. |
| `maps[].name` | What the Maps screen shows. The catalogue's name for a region; the date of the installation for a map opened from a file or cut from a tile source. |
| `maps[].regionId` | The catalogue's `id` of the region, when the map is one. Absent otherwise. A region downloaded again replaces the map with the same `regionId`, and only that one. |
| `retired` | Stems whose files are no longer a map but may still be read by the style on screen. The app deletes them once the new style is up, then empties the list. A stem listed here is never taken for an old map. |
| `version` | `1`. |

## Reading the folder with the index

The folder is the truth about files, the index about names and order:

- A map in the index whose `.pmtiles` is gone leaves the list.
- A `.pmtiles` that neither the index nor `retired` knows (a map installed before the index existed, as `region-<time>.pmtiles`) is listed **under the others, newest first**, named after the date of its file, and written to the index at once.
- The maps that come with it (names, relief, contours) are found by the stem; a map can have none of them.

The world map is not in the index: it is part of the app and always under everything.

## What the app does with the order

- **Drawing:** from the lowest map to the upper one. Each map above the first gets a rectangle of the ground colour over its whole area (from the `.pmtiles` header, drawn from the map's first zoom) before its own layers, so nothing of the maps below shows through it. Each map has its own hillshade and contours when it has the files.
- **Search:** every map's names file is read; a place with the same name less than 1 km from another in a lower map is listed once.
- **Altitude:** the uppermost map that covers the point and has relief under it answers; a covering map without relief leaves the point to the next.
