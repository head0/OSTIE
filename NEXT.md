# Where we are and what's next

*Updated 2026-11-13 (first written 2026-11-03). Read this first when picking the project up.*

## State
- Rules, decisions and philosophy are settled: `MANIFESTO.md`, `CONTRIBUTING.md`, `docs/DECISIONS.md` (D-01 to D-26 accepted), spec in `docs/specification.md` (F-01 to F-25). Everything is in English (D-11).
- The skeleton follows the rules: core and transport in Kotlin Multiplatform common code (JVM + iOS), kotlinx.serialization, crypto interfaces for D-20, Android UI in Jetpack Compose, ktlint in CI. No new feature was added.
- CI builds and tests everything at every change (the core on an iPhone simulator on demand only: Mac runners are scarce), and a manual *Build map* workflow makes the Luxembourg PMTiles file (126 MB, OpenStreetMap, zoom ≤ 15).
- **First prototype tested on 03/11/2026** in the Android emulator (Pixel 6, Android 12L, AOSP image): the offline map shows in about 0.2 s on a desktop PC, and Volume + drops a point. Not yet measured on the Galaxy S7.
- **Map download tested on 13/11/2026** in the emulator (pull request #5, merged): the region chooser (Y button / "Cartes" button) reads the catalogue published by `OSTIE-Maps`, downloads Metz–Lux and Provence with a SHA-256 check, maps work in airplane mode, portrait and landscape OK, a point survives a restart. Without network the chooser says so and offers Retry / Close. The debug APK is now signed with a fixed key (`app/debug.keystore`), so new APKs install over old ones.

## Known map defects
- None open. Fixed on 03/11/2026: roads now coloured by class (IGN style), river lines no longer filled, local names shown (D-25).

## Next steps
1. ~~Validate `MANIFESTO.md`, D-21 and D-22~~ (done 03/11/2026).
2. Maps (D-23, F-01 revised): "Open with OSTIE" and the built-in world map (#2), map view and crosshair (#3), labels (#4), region catalogue in `OSTIE-Maps` and the in-app download (pull request #5). **Done 13/11/2026.**
3. Install the APK on the Galaxy S7 (or the Tab Active5) with the Luxembourg map, check the budgets (map < 3 s, ≥ 30 fps, APK < 50 MB).
4. Search, part 1 (F-21): a magnifier opens a search for typed or pasted coordinates (full MGRS, short MGRS near the view, decimal lat/lon, DMS) and the user's own points; the result is centred under the crosshair. Offline only.
   - **14/11/2026:** coded in pull request #7 (`search`, stacked on #6 `session-save`), CI green, tried by Claude in the emulator (coordinates, short reference, own points, portrait and landscape, X button and arrows). **Waiting for Hugo's test and merge**; merge #6 first.
5. Search, part 2 (F-21): a place-names file per region published by `OSTIE-Maps`, searched offline in the app.
   - **15/11/2026 (Hugo):** the text search must also find **addresses**, not only place names: "marseille", and "31 route de Peppange a Bettembourg" (house number, street, town), in the downloaded regions, offline. The spec (F-21) only says towns, villages, summits: to be widened. To decide before coding: the file format in `OSTIE-Maps` and its size (streets and house numbers from OpenStreetMap weigh far more than place names).
   - **15/11/2026:** coded in pull request #10 (`names-search`) and in `OSTIE-Maps` pull request #1: one names file per region (SQLite, `docs/formats/names-file.md`: places, streets, house numbers from OpenStreetMap), listed in the catalogue and downloaded with the map. Measured: Luxembourg 4.0 MB, Provence 8.5 MB, so house numbers stay in the same file. CI green, tried by Claude in the emulator with files built locally and pushed with adb. **To do by Hugo, in order:** merge `OSTIE-Maps` #1, run *Publish maps* there, test and merge #10, download a region again to get its names. **Not tried:** the download of the names file from the real catalogue. Limits: a street belongs to the nearest town centre (not the commune boundary); house numbers are sparse in France in OpenStreetMap (the BAN, open licence, would be the complete source).
6. Navigation to a point (F-04): arrow turning with the phone, magnetic bearing in degrees (`GeomagneticField`, offline), straight-line distance. No route (D-16).
   - **15/11/2026:** coded in pull request #8 (`navigation`, stacked on #7), together with my GPS position and A = centre on me (part of F-02). CI green, tried by Claude in the emulator with a simulated GPS: blue dot, orange target, magnetic bearing and distance follow the position, B stops, portrait and landscape. **Not checked: the arrow against a real compass** (needs a real phone held flat; spec asks within 2°). **Waiting for Hugo's test and merge**, after #6 and #7.
7. V0.1 feature by feature, in the order of the spec.
   - **15/11/2026:** coordinate formats (F-23) coded in pull request #9 (`coordinate-formats`, stacked on #8): touching the position (FN on a gamepad) shows it in MGRS, decimal lat/lon and DMS; A copies, X makes it the format shown (remembered). CI green, tried by Claude in the emulator. The same pull request fixes the arrow keys in the map chooser (Compose kept them for its own focus). **Waiting for Hugo's test and merge.** Not done: a "share" sheet, and per-point copy (points have no screen of their own yet).
   - **15/11/2026:** measure (F-19) coded in pull request #11 (`measure`, stacked on #10): START (or the "Measure" button) starts at the crosshair; a line follows to the crosshair with distance and magnetic bearing; range rings at round distances around the start. CI green, tried by Claude in the emulator. **Waiting for Hugo's test and merge**, after #10. Not done: the measure is not saved in the session; rings have no label on the map; not compared to a reference tool. **Buttons are running out** (A, B, X, Y, Select, Start, Volume + are taken): the next actions need a menu.
   - **15/11/2026:** my track (rest of F-02) and a menu coded in pull request #12 (`track`, stacked on #11): START opens a menu (measure, record my track, position formats); a track is drawn in blue and saved in the session in chunks (`path.0`, `path.1`…, see `docs/formats/session-file.md`). CI green, tried by Claude in the emulator with a simulated GPS, track still there after a restart. **Waiting for Hugo's test and merge**, after #11. **Limit: the track records only while OSTIE is on screen**; the next step is a foreground service so it records with the phone in a pocket. No list of tracks yet (rename, hide, delete).
   - **15/11/2026:** points with a symbol (part of F-03, D-14) coded in pull request #13 (`symbols`, stacked on #12): menu → "Point with a symbol…": everyday symbols, NATO ground units (friend/hostile/neutral/unknown × unit/infantry/armour/medical, each with its 2525C code), or a custom emoji / 1 to 3 letters; Volume + repeats the last symbol; with the crosshair on a point, the panel changes or deletes it. The same pull request fixes the first arrow press swallowed after a touch, and adds a beginner's guide (`docs/guide.md`, `docs/guide.fr.md`). CI green, tried by Claude in the emulator. **Waiting for Hugo's test and merge**, after #12. Not done: name, note and photo of a point; labels on the map; the 2525 codes are not checked in ATAK.
   - **15/11/2026 (Hugo):** the name changes: the E becomes an S for *Systems* ("Open Source Tactical and Informational Systems"). **Not done yet:** how far the rename goes (shown name only, or also the package `ostie.app`, the repositories, the `.ostie` file extension and the format names) is to be decided with Hugo first.
   - **15/11/2026 (Hugo), later the same day:** no rename after all. The name stays **OSTIE**, and the E is *Exchange* everywhere ("Open Source Tactical and Informational Exchange"): the README and the spec said *Equipment*, now corrected.
   - **Order to test and merge: #6 (session save), #7 (search), #8 (navigation), #9 (formats).** The APK of #9 contains all four. No JDK 17 on the Windows PC (Android Studio ships Java 25, which Gradle 8.14 / Kotlin 2.1 refuse): the command-line build only runs in CI for now.

## Testing in the emulator
Android Studio → Device Manager → a virtual phone with an **Android 12 (API 31/32), AOSP, x86_64** image. Install the APK from the latest *Build and test* run by dragging it onto the emulator, open OSTIE once, then choose and download a region with the "Cartes" button (needs network in the emulator: if the chooser says there is no connection, turn the emulator's Wi-Fi off and on). To copy a map by hand instead, from PowerShell:

```
& "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe" push "$env:USERPROFILE\Downloads\luxembourg.pmtiles" /sdcard/Android/data/ostie.app/files/maps/
```

## Open questions
- **Device clocks:** edits are ordered by a hybrid clock. A phone running behind loses ties between edits made without seeing each other; a phone set far ahead drags everyone's stamps forward (ordering still works, displayed times would be wrong). Options: use GPS time when available; flag stamps more than a day ahead.
- Nostr or Tor for the mobile network · walkie-talkie cable and PTT · session storage (file or SQLite) · group settings in the invitation QR · second maintainer before V1.
- The living spec document (outside the repo) is still in French; `docs/specification.md` is the English copy.

## Notes
- World map sizes measured on 03/11/2026 (Protomaps build, whole world): zoom 4 = 6 MB, zoom 5 = 15 MB, zoom 6 = 45 MB, zoom 7 = 189 MB.
- Versions are those proven by the first CI build (Kotlin 2.1.0, AGP 8.7.3, MapLibre 11.8.0) plus the libraries released for that Kotlin version. Updating them is a separate, deliberate change.
- App size budget raised from 20 to 50 MB (02/11/2026): the debug APK is about 22 MB with Compose, because MapLibre ships native code for every CPU type.
- Measured on 13/11/2026: the debug APK file from pull request #5 is about 80 MB (36 MB once zipped as a CI artifact), over the 50 MB budget. The 22 MB above was measured on 02/11/2026 and is outdated. To check: the built-in world map (~15 MB) and debug code are in it; the release APK and per-CPU splits should be much smaller.
