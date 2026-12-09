# Backlog

Parked ideas. Nothing here is decided or coded; an entry leaves this file by becoming a requirement (F-xx) or a decision.

| Idea | Why parked | Source |
| --- | --- | --- |
| Tree pattern on the woods, as on the 1:25,000 map (the style paints the woods in plain light green) | The app has no sprite sheet (icon atlas) for the map style; it needs one made and shipped | D-52, C4, 09/12/2026 |
| Long dashes for tracks and short ones for footpaths | The style reads only `kind` = `path`; telling them apart needs a new `kind_detail` value in `map-tiles.md` and in every mapping file, so a new version of the tile format | D-52, C4, 09/12/2026 |
| A bold font for place names | Only `NotoSans-Regular` and `NotoSans-Italic` glyph files are shipped; a bold stack needs the glyph files of Noto Sans Bold generated and added | D-52, C4, 09/12/2026 |
| Group settings (channels, grid layer) carried in the invitation QR | Team mode is phase 3; the protocol spec only reserves room for them | Spec, open questions; Hugo 08/12/2026 |
| Contour lines computed on the phone from the relief file, so that areas cut by the user (F-25) get them too | No maintained Android library does it; see ADR 0002 | `NEXT.md`, 16/11/2026 |
| MGRS near the poles (UPS, beyond 84° N and 80° S) | No real use for the group OSTIE is made for | `Mgrs.kt` |
| Official Luxembourg topographic base (BD-L-TC, CC0) instead of OpenStreetMap | OpenStreetMap is complete there; the pipeline of ADR 0001 can take it later | ADR 0001 |
| Photos of a point shared over the radio | Too big for LoRa; needs Wi-Fi or a file | F-03 |
| Handing leadership over: the new leader scans a QR code on the leader's unlocked phone, which signs the change; only a phone already in the group can take the role. A deputy named at group creation covers a lost or locked leader phone | Team mode is phase 3 (D-36) | Hugo 08/12/2026 |
| Lake names never show on OpenStreetMap regions: the style's `water-names` layer reads areas, Protomaps puts lake names on points | Needs a style change tested in the app | Map pipeline check, 08/12/2026 |
| The app shows "© OpenStreetMap" for every map; use the catalogue's per-region `attribution` (needed for BD TOPO, Etalab licence) | App work | Map pipeline, 08/12/2026 |
| BD TOPO maps: commune limits drawn twice; one département per region; cut to a rectangle, not the region's polygon; fewer place names | First BD TOPO region not published yet | Map pipeline, 08/12/2026 |
| Photo files: where they are kept beside the session, how one reaches another device, and the rule that the file of a private point never travels | No photo screen yet | Data model, 08/12/2026 |
| The hillshade smears into horizontal bands beyond the edge of a map, in the part of the screen that has no map (seen on the C2a pictures and again on the emulator on 09/12/2026, left and right of a region) | Looks like the relief source being stretched past its last tile; to look at in the style, not urgent | C2b check, 09/12/2026 |
| Export of lines and areas to KML and GPX, with colour names mapped | F-18 not started | Data model, 08/12/2026 |
| A device's author id becomes its key id (16 hex digits) when device keys arrive; today it is a random UUID | Group mode | Protocol spec, 08/12/2026 |
| Shorter ids on the radio (an object takes the id of its create event): 18 more bytes for a point's name | Touches how the core makes ids: a decision | Protocol spec, 08/12/2026 |
| Protocol, not defined in version 1: how keys enter the roster, how a new secret reaches members after a removal, fragmentation, acknowledgements | Group mode | Protocol spec, section 15 |
| Worked examples from the NGA standard as cited MGRS test rows | NGA's site is not reachable from the build session | MGRS, 08/12/2026 |
| Time PBKDF2 (600,000 rounds) on the floor device before freezing the number | Needs the device | ADR 0003 |
| **Blocker for import (F-18):** a backup opened on a new install hides its private objects, because the creator is the device's identity (D-36) | Not reachable until import exists | Sharing rules, 08/12/2026 |
| A sentence in the guide on what taking a point back does and does not do (the others keep the data) | No sharing screen yet | Sharing rules, 08/12/2026 |
| The compact radio encoding needs a case for "taken back" (an update holding only `visibility: private`) | Group mode | Sharing rules, 08/12/2026 |
| Session log: keep only the open piece in memory and the others on disk, if nine pieces (about 11 MB) are too much for the floor device | Needs the device | Session log, 08/12/2026 |
| Hiding someone else's shared point on one's own phone only (a member can no longer delete it, D-42) | No sharing screen yet | Hugo's decision of 08/12/2026 |
| **Before sessions can be received or imported:** the app's "delete point" must check `Session.mayDecide` first, or it crashes on someone else's point (D-42) | Not reachable until import or group mode | Delete rule, 08/12/2026 |
| Session log: a deletion that has no effect (not by the creator) is still worded "deleted" | Only matters in a group | Delete rule, 08/12/2026 |
| Record in each relief, contours and BD TOPO file what it was built from (source date or edition, tool versions) | Needs a metadata key agreed in the format pages | Reproducible builds, 08/12/2026 |
| Keep the source extract of each monthly release, so a release can be rebuilt (Protomaps deletes its daily builds after about a week) | Storage to pay for; today a release is only checked by its checksums | Reproducible builds, 08/12/2026 |
| RGE ALTI from per-département archives for large regions, and its 1 m grid for sharp summits; one grid from two sources for regions across a border (`metz-luxembourg`) | No French region opted in yet | Elevation, 08/12/2026 |
| App: the hillshade credit is hard-coded ("Terrain Tiles: SRTM, EU-DEM"); read it from the relief file | App work | Elevation, 08/12/2026 |
| App: split `MainActivity.kt` (about 860 lines, 62 functions, 19 of 70 commits) the way the Maps screen went to `MapsController` (D-29): position formats, measure and terrain, points and symbols each in their own file | Not in the plan; the app works. Every feature lands in this file, so parallel branches conflict there | Code graph, 08/12/2026 |
| Digits 1 to 9 written in the sub-squares of the grid | The position under the crosshair already gives the digit; add them if finding a spoken "47 12-7" is too slow | Block 1, 08/12/2026 |
| Three actions inside panels need the X button or touch: delete a point, choose the position format shown, forget a map source. Four commands do not reach them (D-44) | Each panel needs a line or a way to select that action | Block 1, 08/12/2026 |
| Map style: seen close on a BD TOPO map, the commune limit comes out as thick black dashes and can be taken for a path | Cosmetic, Hugo merged the style as it is; a thinner or coloured line would do | Block C4, 09/12/2026 |
| Show a map source live before cutting an area from it, as ATAK does | The server would follow every move of the map, and it needs a network (ADR 0005, option D) | Study of 09/12/2026 |
| One key that swaps the map and the imagery | "Put on top" in the Maps screen does it after block C2a; a key if that proves too slow in use (ADR 0005, option E) | Study of 09/12/2026 |
| An imagery file per region in the catalogue, from open aerial photos | About 1 GB for Luxembourg at 1.5 m per pixel; cutting one's own area from the open source is lighter and finer (ADR 0005, option C). Reopen if imagery is wanted without the server seeing the area | Study of 09/12/2026 |
| A wheel menu: hold a button, or a corner of the screen, and a wheel appears; slide or click to choose, then again inside the choice, up to three levels, with a way back. First use: the see-through steps while two maps are superposed. Could replace or complete the two-column menu if the menus grow | An idea of Hugo's, "to note in a corner, then discuss"; the menu was kept simple on purpose (D-44) | Hugo, 09/12/2026 |
| Measure: the grid numbers of the top and left edges slide under the measure panel (top left) and cannot be read while measuring. The panel is also magenta, the colour of the grid since block C4: it takes another colour | Seen by Hugo on the Galaxy S7. A small block: keep the numbers clear of the panel (or the panel clear of them) and choose its colour with Hugo | Hugo, 09/12/2026 |
| Measure: fix the measure. Today it follows the crosshair; Hugo looks for a point by moving the map while reading the distance, the bearing and the profile, and then wants to fix it there (the line and its figures stay, perhaps a point is dropped) | To discuss with Hugo: what fixing keeps, which key. He has not yet tried whether Volume + drops a point while measuring | Hugo, 09/12/2026 |
| A map already on the phone before block C2a has no known region: downloading the same region again adds a second copy next to it, to delete by hand in the Maps screen | One line "this is that region" would fix it, or the first re-download could offer to replace the dated map whose area matches | Block C2a, 09/12/2026 |
| A place spelled differently by BD TOPO and OpenStreetMap is listed twice in the search when two maps overlap | The merge compares names, not places; a looser rule would merge different places | Block C2a, 09/12/2026 |
