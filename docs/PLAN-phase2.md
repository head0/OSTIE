# Phase 2 plan: solo mode in the app

*Approved by Hugo on 08/12/2026 (D-46). One block is one session and one pull request, in this order, never two at once (D-41). The prompt of each block is written by the orchestrator session when the block starts; this page is the list.*

## Rules of a block

- It works in its own worktree and branch (`CLAUDE.md`).
- Test first. ktlint, core tests and app tests are green. The pull request carries the `docs/STATUS.md` update and, when the user sees a change, both guides.
- It ends with the CI APK, which Hugo installs on a real phone, and with the check written below. A block is done when Hugo says the check passed.
- Every new action is a menu line (D-44). Landscape first.
- What a block finds and does not do goes to `BACKLOG.md`, not into code.

## Blocks

| # | Repo | Block | What Hugo checks | State |
| --- | --- | --- | --- | --- |
| 0 | OSTIE | Contours on the map | Download Luxembourg again, zoom on the Kneiff: thin lines every 10 m, thicker ones every 50 m with their altitude | Done (#37); seen on the Galaxy S7 on 08/12/2026 |
| M1 | OSTIE-Maps | The release clean-up of *Publish maps* keeps the two most recent releases by date of publication | No phone. The pull request shows, on the real list of releases, which ones the old rule and the new rule would delete | Done (OSTIE-Maps #6) |
| M2 | OSTIE-Maps | Contours every 5 m in the finest tiles (zoom 14) for LiDAR and RGE ALTI regions (D-49); contours file version 2; then one run of *Publish maps*. The orchestrator updates `formats/contours-file.md` | In the viewer, then on the phone after downloading Luxembourg again: lines every 5 m in the close view, nothing changed from zoom 13 down; the size of the file is reported | Done (OSTIE-Maps #7); published in `maps-20261208-2148`, 25.5 MB for Luxembourg; phone check to do |
| 1 | OSTIE | MGRS grid lines on the map (F-15), from `GridLines` and `GridDisplay`. The menu lists every action (D-44): My position, Go to, Search and Maps are added. A stronger hillshade (D-49) | Wide view: 10 km lines. Medium view: 1 km squares, numbered like the short reference. Close view: the nine sub-squares. The numbers agree with the position written under the crosshair. A menu line hides and shows the grid. Every action is reachable from START. The relief stands out more than before, without hiding the map | Done (#44); seen on the Galaxy S7 on 09/12/2026; the junction line, added after, is to check |
| 2 | OSTIE | The track is recorded with the screen off (F-02) | Ten minutes of walking, phone locked in a pocket: the track has no hole. Stopping the track removes the notification | To do |
| 3 | OSTIE | (Moved up: C2a and C2b of the maps chapter.) Several maps on the phone at once: downloading or cutting no longer replaces a map; the Maps screen lists what is on the phone and deletes one map at a time; the map draws every installed region with its names, relief and contours. May take two sessions (the files and the list, then drawing several) | Luxembourg and Metz–Luxembourg both on the phone and both drawn; search finds a place in each; deleting one leaves the other | To do |
| 4 | OSTIE | Private or shared switch on a point (F-17, D-35, D-36), with the sentence on what taking a point back does | A point shows its state; the switch is in the point's panel; the state is still there after the app is killed | To do |
| 5 | OSTIE | Session log screen (F-22, D-37) | Drop, change and delete a point: each appears in the log within a second, in words one can read; the list of 8-hour pieces opens | To do |
| 6 | OSTIE | Lines and areas (F-20) | A 4-point area with a name and a colour, drawn in under 30 s with buttons only; still there after the app is killed | To do |
| 7 | OSTIE | Several sessions (F-16): create, name, open | Two sessions with different points; kill the app and open it again: the same session comes back identical | To do |
| 8 | OSTIE | Giving a session (D-47): the shared objects exported as one `.ostie` file and imported on another install. The delete action checks `Session.mayDecide` first | The file, sent to a second phone or to the emulator, recreates the shared points; the private ones are not in it | To do |
| 9 | OSTIE | GPX, KML and GeoJSON, in and out, lines and areas included (F-18, F-20) | A GPX made by another app shows on the map; an exported KML opens in another viewer | To do |

## Maps chapter (D-50), before block 2

C1, C4 and M3 are done. C2a, then C2b, run next (Hugo, 09/12/2026; D-53). The other blocks and their order are the orchestrator's draft, not yet confirmed by Hugo.

| # | Repo | Block | What Hugo checks | State |
| --- | --- | --- | --- | --- |
| C1 | OSTIE-Maps | Trial: a region Thionville – Metz drawn from BD TOPO (D057), hillshade and contours every 5 m from RGE ALTI | Viewer screenshots next to the same place from OpenStreetMap; after publication, the region on the Galaxy S7 | Done (OSTIE-Maps #8, release `maps-20261209-0905`); seen on the Galaxy S7 on 09/12/2026: smooth enough, Hugo keeps BD TOPO (D-52) |
| M3 | OSTIE-Maps | The copy of the app's style (`viewer/style`, `schema.json`) follows block C4; `highways-casing` may be empty in the BD TOPO checks | No phone. The check workflow is green; the viewer draws with the new style | Done (OSTIE-Maps #9) |
| C2a | OSTIE | Several maps on the phone at once (block 3 above, moved up; D-53). Downloading, opening or cutting a map no longer replaces another. Every installed map is drawn with its relief and contours; where two overlap, the upper one hides the lower one. The Maps screen lists the installed maps in drawing order, with "Put on top" and "Delete". Search and altitude read every installed map | Luxembourg and Thionville – Metz both on the phone and both drawn; at the border one map only, and "Put on top" swaps which; search finds a place in each; deleting one leaves the other; all still there after a restart | Done in code (PR of 09/12/2026), checked on the emulator at the Galaxy S7 screen size; Hugo to check on the phone |
| C2b | OSTIE | The Maps screen shows what an installed region is missing (names, relief, contours) and fetches only that (backlog); it says when the catalogue has a newer version of an installed map and offers to download it again (D-53); the size of each map and the free space | Cut the Wi-Fi during a download: the region says what is missing, one line fetches it. A region published again shows "update available" | Done in code (PR open), Hugo to check on the Galaxy S7 |
| C3 | OSTIE-Maps | Contours and hillshade for Metz – Luxembourg (LiDAR and RGE ALTI in one grid), then Provence; sizes and build times measured; Normandie decided on these figures | Download each region again: contours on both sides of the border | To do |
| C4 | OSTIE | The style towards the 1:25,000 look (D-52), without changing what the tiles hold; runs right after C1, at Hugo's request | Screenshots before and after, then the Galaxy S7 | Done (#51); seen and approved by Hugo on the Galaxy S7 on 09/12/2026, no change asked |
| C5 | OSTIE-Maps, OSTIE | France by regions in the catalogue, drawn from BD TOPO (several départements in one region, D-52); the list of the app grouped by country; the line at download | Pick a French region in the list; it comes with its relief | To do |
| C6 | OSTIE | Expert switch (D-51): off, the Maps screen shows the list of regions only; on, the other ways to get a map | Off by default; the choice is kept after a restart | Done in code (#63), checked on the emulator at the Galaxy S7 screen size; Hugo to check on the phone. Also behind the switch: *Import a map file…*, which D-51 lists as one of the other ways; *Open with OSTIE* works in both modes |
| C6b | OSTIE | In the expert settings, off by default: OSTIE stays usable over the lock screen (D-56). One line next to the setting says that the map is then visible without the password | Setting on, phone locked, screen off for two minutes or more away from the charger: the power key shows OSTIE without the password, and leaving OSTIE asks for it. Setting off: as before. No freeze either way, the log being recorded | Done in code; emulator only, the S7 test is Hugo's |
| C2c | OSTIE | Two maps superposed, in expert mode (D-55): an image map can be see-through (opaque, 60 %, 30 %, and a fourth value set in the settings); a drawn map can be shown as lines only, without ground colours or hillshade. Runs after C6 | An aerial photo cut from an open source and Luxembourg both on the phone: the photo see-through over the map at each step; the map as lines only over the photo, paths, contours and names readable over a forest and over open ground; the choice is kept after a restart | Done in code (#66), checked on the emulator; the values to tune on the Galaxy S7 are in `STATUS.md` |
| 1b | OSTIE | Measure panel (Hugo on the Galaxy S7, 09/12/2026; D-57): the grid numbers stay readable while measuring (today those of the top and left edges slide under the panel), and the panel takes another colour than the magenta of the grid. How (D-58): a number that would fall under a panel is written just past it on its own line, for the position, navigation and measure panels; the measure panel takes the dark translucent grey of the position panel; its line on the map and its content are not touched. Fixing the measure is not in this block (backlog) | Measure on, in landscape and in portrait: every grid number on screen is readable, none under the measure panel or the position panel; the panel cannot be taken for the grid | Done in code; checked on the emulator only, the S7 look is Hugo's (`STATUS.md`) |
| M4 | OSTIE-Maps | The relief tiles are padded flat outside a region's area (`relief.py`), so that the hillshade no longer smears in bands past the edge of a map (cause found in C2c; backlog) | A relief file built locally shows no bands at the edge, in the viewer or on the emulator, same framing before and after; the check workflow is green. Publishing the rebuilt relief files waits for Hugo's explicit agreement; the phones then say *Update available* (D-53) | To do |
| C7a | OSTIE | "Open with OSTIE" on a map source file of Mobile Atlas Creator or ATAK (`customMapSource`, `.xml`) adds the source with its zooms, in expert mode (D-54, ADR 0005) | A source file sent to the phone adds its line in the Maps screen; cutting an area from it works | To do |
| C7b | OSTIE | Open a map made on a computer: an MBTiles file (Mobile Atlas Creator, QGIS, GDAL) is converted on the phone into the usual map file, in expert mode (D-54, ADR 0005) | An MBTiles file made on the PC shows on the phone, offline, beside the other maps | To do |
| C8 | OSTIE-Maps, OSTIE | How-to: your own maps. Three routes: a copy of the repository with its own regions; QGIS to MBTiles; Mobile Atlas Creator to MBTiles. Aerial photos from an open source added by its address (ADR 0005) | Hugo follows it without help | To do |
| C9 | OSTIE-Maps | Other countries with base map and hillshade; study of elevation sources for their contours | A German or Belgian region in the list | To do |

Order after C2c (Hugo, 09/12/2026, D-57; C6, C6b and C2c are done): the measure panel, 1b; then maps from everywhere, M4, C7a, C7b, C8; then the other regions, C3, C5, C9, whose order is still the orchestrator's draft.

## Not in phase 2

- Backup of everything with the device identity (D-47): waits for the crypto envelope in the app.
- Measuring the budgets of D-18: no floor device chosen (D-46).
- A block of its own to split `MainActivity.kt` (backlog): a block that adds much to it moves its own feature out, as the Maps screen did with `MapsController`.
