# Where we are and what's next

*Updated 2026-11-03. Read this first when picking the project up.*

## State
- Rules, decisions and philosophy are settled: `MANIFESTO.md`, `CONTRIBUTING.md`, `docs/DECISIONS.md` (D-01 to D-20 accepted, D-21 proposed), spec in `docs/specification.md` (F-01 to F-23). Everything is in English (D-11).
- The skeleton follows the rules: core and transport in Kotlin Multiplatform common code (JVM + iOS), kotlinx.serialization, crypto interfaces for D-20, Android UI in Jetpack Compose, ktlint in CI. No new feature was added.
- CI builds and tests everything, including the core on an iPhone simulator (pull requests and `main` only), and a manual *Build map* workflow makes the Luxembourg PMTiles file (126 MB, OpenStreetMap, zoom ≤ 15).
- **First prototype tested on 03/11/2026** in the Android emulator (Pixel 6, Android 12L, AOSP image): the offline map shows in about 0.2 s on a desktop PC, and Volume + drops a point. Not yet measured on the Galaxy S7.

## Known map defects
- Almost every road is drawn orange: the style expects a `medium_road` kind that Protomaps does not have, so the yellow roads of the IGN style never appear and too many roads look major.
- No place names yet: fonts must be bundled first to stay offline.

## Next steps
1. ~~Validate `MANIFESTO.md`~~ (validated 03/11/2026) and D-22 (accepted 03/11/2026). Still to decide: D-21 (single-threaded core).
2. Decide how the map file gets onto a phone without adb (see open questions).
3. Install the APK on the Galaxy S7 (or the Tab Active5) with the Luxembourg map, check the budgets (map < 3 s, ≥ 30 fps, APK < 50 MB).
4. V0.1 feature by feature, in the order of the spec.

## Testing in the emulator
Android Studio → Device Manager → a virtual phone with an **Android 12 (API 31/32), AOSP, x86_64** image. Install the APK from the latest *Build and test* run by dragging it onto the emulator, open OSTIE once, then copy the map from PowerShell:

```
& "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe" push "$env:USERPROFILE\Downloads\luxembourg.pmtiles" /sdcard/Android/data/ostie.app/files/maps/
```

## Open questions
- **Map file without adb:** Android 12 hides `Android/data/` from file managers, so the PMTiles file cannot simply be copied there by hand. Lightest option: OSTIE opens a `.pmtiles` file tapped in the phone's Downloads ("Open with OSTIE") and copies it into its own folder. One tap, still no import menu (F-01).
- **Device clocks:** edits are ordered by a hybrid clock. A phone running behind loses ties between edits made without seeing each other; a phone set far ahead drags everyone's stamps forward (ordering still works, displayed times would be wrong). Options: use GPS time when available; flag stamps more than a day ahead.
- Nostr or Tor for the mobile network · walkie-talkie cable and PTT · session storage (file or SQLite) · group settings in the invitation QR · second maintainer before V1.
- The living spec document (outside the repo) is still in French; `docs/specification.md` is the English copy.

## Notes
- Versions are those proven by the first CI build (Kotlin 2.1.0, AGP 8.7.3, MapLibre 11.8.0) plus the libraries released for that Kotlin version. Updating them is a separate, deliberate change.
- App size budget raised from 20 to 50 MB (02/11/2026): the debug APK is about 22 MB with Compose, because MapLibre ships native code for every CPU type.
