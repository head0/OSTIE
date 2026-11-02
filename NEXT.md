# Where we are and what's next

*Updated 2026-11-02. Read this first when picking the project up.*

## State
- Rules, decisions and philosophy are settled: `MANIFESTO.md`, `CONTRIBUTING.md`, `docs/DECISIONS.md` (D-01 to D-20 accepted, D-21 and D-22 proposed), spec in `docs/specification.md` (F-01 to F-22). Everything is in English (D-11).
- The skeleton follows the rules: core and transport in Kotlin Multiplatform common code (JVM + iOS), kotlinx.serialization, crypto interfaces for D-20, Android UI in Jetpack Compose, ktlint in CI. No new feature was added.
- CI builds and tests everything, including the core on an iPhone simulator (pull requests and `main` only), and a manual *Build map* workflow makes the Luxembourg PMTiles file.

## Next steps
1. Validate `MANIFESTO.md` and the proposed decisions D-21 (single-threaded core) and D-22 (keep our MGRS code).
2. Decide how the map file gets onto a phone without adb (see open questions).
3. Install the APK on the Galaxy S7 with the Luxembourg map, check the budgets (map < 3 s, ≥ 30 fps, APK < 20 MB).
4. V0.1 feature by feature, in the order of the spec.

## Open questions
- **Map file without adb:** Android 12 hides `Android/data/` from file managers, so the PMTiles file cannot simply be copied there by hand. Lightest option: OSTIE opens a `.pmtiles` file tapped in the phone's Downloads ("Open with OSTIE") and copies it into its own folder. One tap, still no import menu (F-01).
- Nostr or Tor for the mobile network · walkie-talkie cable and PTT · session storage (file or SQLite) · group settings in the invitation QR · second maintainer before V1.
- The living spec document (outside the repo) is still in French; `docs/specification.md` is the English copy.

## Notes
- Versions are those proven by the first CI build (Kotlin 2.1.0, AGP 8.7.3, MapLibre 11.8.0) plus the libraries released for that Kotlin version. Updating them is a separate, deliberate change.
- The first debug APK weighed about 19 MB zipped, close to the 20 MB budget: MapLibre ships native code for every CPU type. A release build limited to the phones' CPU types (arm64) should be well under.
