# Status

*Updated 09/12/2026, blocks C4 (map style) and M3 (its copy in `OSTIE-Maps`) merged, C2a next; block 1 of phase 2 merged on 08/12/2026. The history up to 24/11/2026 is in [`../NEXT.md`](../NEXT.md), which is left as it is. Decisions and their reasons: [`DECISIONS.md`](DECISIONS.md). Parked ideas: [`BACKLOG.md`](BACKLOG.md).*

## Phase 1: where each stream stands

Plan: [`PLAN-phase1.md`](PLAN-phase1.md). Core and transport: 170 tests pass (run on 08/12/2026 with phase 2 task 1, #37; CI green).

| Stream | State | What was done | How it was verified |
| --- | --- | --- | --- |
| b. MGRS | **Done** (#22) | Our conversion checked against a table of 6,254 points from two reference libraries; zones 1 to 9 now written with two digits; grid lines as geometry, cut at zone edges | Matches all 6,229 points the two references agree on; the 25 others are explained in `tools/mgrs/README.md`; 9 grid-line tests |
| c. Data model | **Done** (#21, #29) | `formats/objects.md`; lines, areas, colour, photo reference; only the creator decides visibility (D-36); taking an object back reaches the others (D-35) | A test fails if a field is not documented; one test for each of 17 sharing situations |
| d. Session log | **Done** (#23, #28) | `formats/session-log.md`; readable lines; 8-hour pieces, nine kept, nothing dropped before the user chooses (D-37) | Exact expected text; a simulated full day is 3 pieces and 3.6 MB (budget 5 MB) |
| e. Protocol | **Done** (#24, #27) | `protocol/README.md`, `ostie.proto`, `vectors.json`; the signature names the group (D-39) | Vectors remade byte for byte by their script in CI; opened by Google Tink in a JVM test; 20 tampered cases fail as named; every live message fits 172 bytes |
| a. Map pipeline, base map | **Done** (OSTIE-Maps #3, #25) | BD TOPO converted with Planetiler into the style's layers; schema check; offline viewer page; the four published regions build as before | The Schengen area drawn from BD TOPO and from OpenStreetMap with the same style, screenshots compared; the new check workflow passed on GitHub |
| a. Elevation and contours | **Done** (OSTIE-Maps #4, #33) | Elevation grid from the Luxembourg LiDAR, IGN RGE ALTI or Copernicus; a contours file per region (10 m lines, index every 50 m); `formats/contours-file.md`; the `luxembourg` region now builds from LiDAR | Kneiff reads 558.0 m from LiDAR (published 560; the data never goes above 558.9), Hohneck 1362.3 m from RGE ALTI (published 1363); whole Luxembourg built on a GitHub runner, contours 17 MB; contours drawn in the viewer and looked at |
| a. Reproducible builds | **Done** (OSTIE-Maps #5) | Every product of the fixtures built twice in CI and compared; inputs and tools pinned or recorded | Identical SHA-256 for every file, also between two GitHub runners; one real difference found and fixed (the names file carried the build day) |

**Phase 1 is complete.** Nothing of phase 1 is wired into the Android app: showing the grid, the contours and the log, and the private/shared switch, are app work.

## Phase 2: solo mode in the app

| Task | State | What was done | How it was verified |
| --- | --- | --- | --- |
| 1. Contours on the map | **Done** (#37) | The catalogue's `contours` file is downloaded with the region and stored as `<map>.contours`; drawn by default, no switch, just above the hillshade and under the water; the size shown in **Y · Maps** now counts every file of the region. Only Luxembourg has contours (the only region with an elevation source) | Catalogue and style tests (layer order, nothing without the file); *Publish maps* run by hand: release `maps-20261208-2001` has `luxembourg.contours.pmtiles` (17 MB), its checksum matches the catalogue, its header says vector tiles, zooms 11 to 14. **Seen by Hugo on a Galaxy S7 on 08/12/2026:** the lines are clean and the map runs well |
| M1. Release clean-up (`OSTIE-Maps` #6) | **Done** | *Publish maps* keeps the two releases published last | A CI test on three releases whose commit order and publication order differ |
| M2. Contours every 5 m (`OSTIE-Maps` #7, D-49) | **Done**, published | A line every 5 m in the zoom-14 tiles for LiDAR and RGE ALTI regions; contours file version 2; zooms 11 to 13 and Copernicus regions unchanged | Format checks in CI; whole Luxembourg built: 25.5 MB (17.2 MB before), largest tile 26 kB; zooms 11 to 13 byte-identical to the files built before |
| M3. Style copy (`OSTIE-Maps` #9) | **Done** | The copy of the app's style in `OSTIE-Maps` (`viewer/style`, `schema.json`) follows block C4 (OSTIE commit c75b1b9); `highways-casing` may be empty in the BD TOPO checks | The three copied files have the same SHA-256 as the app's (`style.json`, `contours-layers.json`, `map-tiles.json`); the check workflow built the OpenStreetMap and BD TOPO fixtures and passed. The viewer was not opened by anyone; no map was published |
| 1. Grid, menu, hillshade (F-15, D-44, D-48, D-49) | **Done** (#44); seen by Hugo on the Galaxy S7 on 09/12/2026, before the junction line and the new place of the numbers were added | MGRS grid drawn when the map stops, under the points: 10 km lines, then 1 km squares, then each square in nine (100 km lines from 250 km of width, none beyond 1,500 km). A menu line hides it, kept after a restart. The menu, now in two columns, also has My position, Go there / Stop navigating, Search, Maps and Drop a point. Hillshade exaggeration 0.6 | Tests for the step at each zoom, the cut at 6° E, the numbers against the short reference, the keypad lines, a menu line for every bound action, the hidden grid after a restart. On an emulator set to the S7 screen size, with an old small map: the four zoom levels, the 6° E limit, the menu with buttons, hide, restart, show, search opened from the menu |

## Not verified

- The iOS build of the core (CI runs it on demand only).
- On a real phone only the contours were looked at (Galaxy S7, 08/12/2026). Not measured: the Galaxy S7 budgets, the navigation arrow against a compass, the memory taken by nine log pieces (about 11 MB at the busiest).
- Block 1, what was added after Hugo's test of 09/12/2026: the thick line at the junction of two UTM zones and the numbers near the screen edges were tried on the emulator only. Hugo has not said whether the hillshade at 0.6 is right.
- BD TOPO beyond one département. The first BD TOPO region, Thionville – Metz (Moselle only), was published on 09/12/2026 and seen by Hugo on the Galaxy S7 the same day (smooth enough; he keeps BD TOPO, D-52): 33 MB of map, 2.4 MB of names, 2.8 MB of relief, 3.4 MB of contours, built in 5 min 27 s on a GitHub runner. Seen on viewer screenshots: more place names in town than the OpenStreetMap map, but the name of Metz itself is small and off-centre and a minor place is written large; the north-east corner (Germany, Luxembourg) and the western edge (Meurthe-et-Moselle) are empty; the credit line of the viewer still says OpenStreetMap.
- Contours every 5 m (D-49): published on 08/12/2026 in release `maps-20261208-2148` (25.5 MB for Luxembourg, checksum equal to the catalogue's, metadata version 2 and interval 5). Not yet confirmed by Hugo on the Galaxy S7: the map must be downloaded again.
- RGE ALTI on a region larger than Thionville – Metz (45 km by 50 km, which built without a code change on 09/12/2026; the altitude of a known summit was not checked there), and on sharp crests (the 5 m grid read up to 7 m low on two limestone crests).
- The protocol on iOS (CryptoKit): only Python and Tink agree so far. An independent review is still required before the first group release (D-20).

- Style of block C4 (09/12/2026): checked on the emulator at five framings (before and after pictures), with the GPU of the PC (the software GPU draws neither text nor dashes). **Seen by Hugo on the Galaxy S7 on 09/12/2026: he likes it and asks for no change** (the buildings turning grey when zooming in, the colours, the magenta grid that stands out). He did not speak of the speed with 4 more layers, nor of legibility in sunlight. No tree pattern, no bold font, no long/short dashes (backlog: they need an icon sheet, a font or a new tile attribute).

## Known limits to settle before the features that hit them

- **Import of a backup (F-18):** the creator of an object is the device's identity, and a new install gets a new one, so a backup restored there would hide its private objects. The identity must travel with the backup, or the rule must name a person rather than a device.
- **Sharing rules hold against honest phones only** until events are signed (group mode).
- **The others keep what they received:** a point taken back is hidden on their phones, not erased from their storage. The guide must say so when sharing gets a screen.
- **BD TOPO maps:** commune limits drawn twice, fewer place names, nothing across the border.
- **A region can end up without its contours** (or names, or relief): on 09/12/2026 Hugo left his Wi-Fi while a region was downloading; after a restart the map had no contours. The four files are fetched one after the other and a missing one is not reported (backlog). Downloading the region again brings them back.
- **The Galaxy S7 froze twice** on 09/12/2026 (about 10:43 and 11:00): black screen, the first time still showing the clock, the second time nothing, keys lit and vibrating; forced restart needed both times. The first was in a pocket around that same download. Afterwards Hugo ran it with OSTIE closed, then with OSTIE open, without a freeze. What the phone recorded for the second freeze (crash records and battery history, read over USB the same day): OSTIE was in front and a region download had just ended; the screen went off on its timer at 10:58 and the phone went to sleep; at 10:59:40 the Home key woke it and Android counted the screen as on, but nothing showed; at 11:01:13 Android noted that OSTIE had no window to receive the keys. OSTIE itself was idle, no thread blocked and 7 MB of memory in use: this is not a memory leak. Nothing was recorded for the first freeze, and the system log of both was lost at the restart, so the cause is still unknown: the phone's wake-up, or the way OSTIE's map window comes back after sleep. To try: OSTIE in front, screen off for two minutes or more away from the charger, then wake it, with the log being recorded.
- **Copernicus contours** follow treetops, so woods look like plateaus: a fallback only.
- **A monthly map release cannot be rebuilt later:** Protomaps keeps its daily builds about a week. It can only be checked against its catalogue checksums.
- **Map files differ by a few header bytes between Python 3.12 and 3.13**, and names files between SQLite versions, for the same content (`digest.py` in `OSTIE-Maps` compares the content).

- **The release clean-up of *Publish maps*** sorted by the date of the commit and removed the wrong release (the 03/12 one, then the 17/11 13:38 one). Fixed in `OSTIE-Maps` #6: it sorts by date of publication, with a test in CI. Seen on the publication of 08/12/2026: the two releases published last were kept.

## Open questions for Hugo

- Is 0.6 the right hillshade? (D-49: tuned on the phone.)
- One's own maps and imagery (D-54, proposed; [ADR 0005](adr/0005-maps-from-outside.md)): may the guide name the open addresses of aerial photos (IGN, Luxembourg) as examples of sources? No imagery in the catalogue for now? An MBTiles file and an ATAK source file as the two ways in?

- The floor device: D-18 names the Galaxy S7, which is to be replaced (`NEXT.md`). Not chosen on 08/12/2026 (D-46): the phase-2 blocks are tested on Hugo's Galaxy S7, and the budgets of D-18 stay unmeasured.

Settled on 08/12/2026: profile and line of sight stay (D-43); four commands reach everything (D-44); no "area around me" at first launch (D-45); order of phase 2 and a real phone after every block (D-46); export split into giving and backup (D-47).

Settled on 09/12/2026: the maps come first, by whole regions with relief, and no map tool of our own (D-50); the first launch asks solo or team, team mode stays easy to find, and an expert switch holds the advanced map settings (D-51). BD TOPO is the base map in France and the style moves towards the 1:25,000 map (D-52). Several maps on the phone: the last one goes on top and the user can change the order, updates are announced and never fetched alone (D-53). Two maps can be superposed, in expert mode: an image map seen through, a drawn map as lines only (D-55). In expert mode, a setting keeps OSTIE usable over the lock screen (D-56).

## Next

The plan is [`PLAN-phase2.md`](PLAN-phase2.md): one block per session, in its order (D-46). Next blocks:

1. Hugo downloads Luxembourg again and looks at the 5 m contours and at the junction line of the grid (APK of `main`).
2. The maps chapter (D-50), before block 2. C1 (Thionville – Metz from BD TOPO) is done and seen on the Galaxy S7. Block C4 (the style towards the 1:25,000 map, D-52) is merged (#51): black buildings while small and medium grey when seen close, bold black dashes for paths on a pale halo above the roads, pale roads with a thin grey edge, plain light green woods, blue water, black place names with a white halo, bistre contours, a discreet commune limit, an almost white ground, and a magenta MGRS grid so that it cannot be mistaken for a path. Installed on the Galaxy S7 over USB on 09/12/2026 and approved by Hugo there the same day, with no change asked. M3 is done (`OSTIE-Maps` #9): the copy of the style in `OSTIE-Maps` matches the app again. **Next blocks: C2a, then C2b, several maps on the phone at once** (D-53). The other blocks of the chapter are a draft in the plan.
3. Block 2: the track is recorded with the screen off (F-02).

On 09/12/2026 Hugo put the maps first (D-50): every region with hillshade and contours, which replaces his choice of 08/12/2026 to keep Luxembourg alone.

## What existed before phase 1 (audit of 08/12/2026)

Docs and 29 decisions; a Kotlin Multiplatform core (journal, sessions, MGRS, map catalogue, relief, search); a transport interface with no real channel; crypto interfaces with no implementation; an Android app with offline map, position, navigation, points, search, measure, track, relief and a Maps screen (pull requests #2 to #19); an OpenStreetMap-only map pipeline in `OSTIE-Maps`.
