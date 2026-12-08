# Handoff — picking OSTIE up in Claude Code

*Written 13/11/2026. Read this first, then `NEXT.md`, then `docs/DECISIONS.md` and `docs/specification.md`.*

> **Update 08/12/2026:** the way of working below is replaced by D-34 (`docs/DECISIONS.md`): approved plan, parallel workstreams (since replaced by D-41: one workstream at a time), Claude merges after review. Claude's standing instructions are in `CLAUDE.md`. Start from `docs/BRIEF.md` and `docs/STATUS.md`. The rest of this file is kept as history.

## How Hugo works (non-negotiable)

- **Step by step.** Before each step, explain in plain French (tutoiement) what you intend to do and why, then **wait for Hugo to validate**. No large rewrites, no exploring the whole Android code on your own.
- Hugo does not read Kotlin. He judges by testing the APK and by clear explanations.
- **Code goes through a branch + pull request.** CI (GitHub Actions, *Build and test*) must be green. Hugo installs the APK from the CI run in his emulator (or on a device), then **Hugo merges** ("Squash and merge") and **Hugo deletes the branch**. Do not merge or delete branches yourself.
- **Text-only changes** (docs, decisions, spec) go directly to `main`.
- When updating a document: add, don't erase. Hugo wants to be able to go back.
- Decisions Hugo takes are recorded in `docs/DECISIONS.md` (D-xx) or the spec (F-xx) with "(decided by Hugo)" in the commit message.
- The repo is in English (D-11). Talk to Hugo in casual French.
- The app is used in **landscape about 80 % of the time**: design and test landscape first.

## Where things are

- **Code**: `head0/OSTIE` (private). Kotlin 2.1.0, AGP 8.7.3, Gradle 8.14.3, MapLibre Android 11.8.0, Compose, minSdk 31 (floor device: Galaxy S7 on LineageOS / Android 12).
  - `core/`, `transport/`: Kotlin Multiplatform common code (JVM + iOS), event journal, hybrid clock, map catalogue and PMTiles header parsing. Tests in `commonTest`.
  - `app/`: Android, Compose overlays on a MapLibre `MapView`. Main files: `MainActivity.kt`, `MapScreen.kt`, `MapFiles.kt`, `MapStyle.kt`, and on PR #5 `MapDownloader.kt`, `MapChooser.kt`.
  - `app/src/main/assets/map/style.json` (IGN-like style, Protomaps v4 layers), `assets/fonts/` (Noto Sans, OFL), built-in world map `map/world.pmtiles` (zoom 5, ~15 MB, built by CI).
  - `docs/DECISIONS.md` (D-01 to D-26), `docs/specification.md` (F-01 to F-25), `docs/formats/` (session file, map catalogue).
  - `.github/workflows/build.yml`: ktlint, core + transport tests, world map (cached per month), debug APK as artifact. iOS simulator job only on manual run (Mac runners scarce). `map.yml`: manual Luxembourg map build.
- **Maps**: `head0/OSTIE-Maps` (public, GPL-3.0). `regions.json` (Luxembourg, Metz–Luxembourg strip, Provence triangle Gap–Arles–Toulon, Normandie incl. Cotentin) → `build.sh` (pmtiles extract + `catalogue.json`) → monthly release on the 2nd (`publish.yml`), 2 releases kept. Latest: `maps-20261103-1459` (Lux 132 MB, Metz–Lux 71, Provence 192, Normandie 421, World 15). App reads `https://github.com/head0/OSTIE-Maps/releases/latest/download/catalogue.json`.
- **Tester presentation** (French, for the Normandy friends): Claude doc "OSTIE — présentation pour les testeurs", https://claude.ai/artifact/D8Mjsq7buekSwKaVF2eaVE. It describes the PR #5 APK.

## State on 13/11/2026

- `main` = PRs #1 to #4 merged + text commits up to `13787bb` (F-04 and F-21 spec).
- **PR #5 `map-download` is open, CI green, not yet tested or merged by Hugo.** It adds:
  - the in-app region chooser (Y button / "Cartes" button bottom right, opens by itself when no region map) and download via `DownloadManager` with SHA-256 check;
  - `MapCatalogue` in core (+ tests), `Action CHOOSE_MAP` on button Y;
  - overlays fixed for landscape and camera cut-out (`WindowInsets.safeDrawing`), chooser max 520 dp wide, above the OSM credit;
  - a **fixed debug signing key** (`app/debug.keystore`, password `android`) so future APKs install over old ones. Hugo must uninstall the old app **one last time**.
- **First thing to do**: ask Hugo whether he tested PR #5. His checklist: uninstall, install APK, portrait and landscape, download Metz–Lux and Provence, airplane mode, Volume + point survives restart. Fix what he finds on the same branch, then he merges.
- After the merge: update `NEXT.md` (step 2 done, mention the catalogue and chooser) directly on `main`.
- **Update 13/11/2026, evening:** Hugo tested PR #5 (all checks OK) and merged it; the `map-download` branch is gone and `NEXT.md` is updated. The two points above are done: the next step is search, part 1 (below). The repo is now also cloned on Hugo's Windows PC, where Gradle, `gh` and `adb` work.

## Next steps (agreed order — each one explained and validated before coding)

1. **Search, part 1 (F-21)**: a magnifier 🔎 opens a search that reads typed or pasted coordinates: full MGRS, short reference near the current view ("47 12-7", listing candidates when ambiguous), decimal lat/lon, degrees-minutes-seconds; plus the user's own points. Result centres the map under the crosshair. Offline only.
2. **Search, part 2 (F-21)**: a place-names file per region published by OSTIE-Maps, and offline name search in the app.
3. **Navigation to a point (F-04)**: arrow turning with the phone, **magnetic bearing in degrees only** (Android `GeomagneticField`, offline), straight-line distance. No route calculation (D-16). Height gain/loss later, with relief (D-19). Hugo is not an operator: degrees, hand compass, Cras ruler — no mils.
4. Then V0.1 feature by feature in spec order: GPS position and track (F-02), rich points (F-03), coordinate formats setting (F-23), measure (F-19), draw (F-20), session log (F-22), export/import GPX/KML (F-18), relief (D-19).

## Noted for later

- Measure on the Galaxy S7 and the Tab Active5 (budgets: map < 3 s, ≥ 30 fps, APK < 50 MB; debug APK is ~22 MB).
- Slight hitching on a fast fling in the emulator: if the S7 lags, hide the world-map layers at high zoom.
- Bump GitHub Actions to versions without the Node 20 deprecation warnings (separate, deliberate change).
- Open questions in `NEXT.md` (device clocks, Nostr or Tor, walkie-talkie cable, session storage, QR settings, second maintainer).
- No what3words (D-26).

## Practical notes

- **CI is the build machine.** In the Claude cloud sandbox, Maven Central, Google Maven and the Gradle Plugin Portal are blocked, so `./gradlew` does not run there. Check Kotlin logic with a local `kotlinc` if needed, but rely on CI for the real build. On Hugo's PC (Android Studio, Windows) Gradle works normally.
- ktlint runs in CI (`ktlintCheck`, ktlint 1.5.0, `ktlint_official`, max line 120). Test names `F01_…` are allowed in test dirs.
- `readNBytes` is API 33+: don't use it (floor is API 31).
- Emulator: Android Studio → Device Manager → Android 12 (API 31/32), **AOSP x86_64** image. Pinch = Ctrl + click-drag. To push a map by hand:
  `& "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe" push "$env:USERPROFILE\Downloads\luxembourg.pmtiles" /sdcard/Android/data/ostie.app/files/maps/`
- Commit messages end with Claude attribution as configured by the session.
