# Where we are and what's next

*Updated 2026-11-02. Read this first when picking the project up.*

## State
- Rules, decisions and philosophy are settled: `MANIFESTO.md`, `CONTRIBUTING.md`, `docs/DECISIONS.md` (D-01 to D-20), spec in `docs/cahier-des-charges.md` (F-01 to F-22).
- The code is a **first skeleton written before those rules**. It works (core: 32 tests, transport: 4 tests, all green) but does not follow them yet: French names and comments, hand-written JSON, Android Views UI, JVM-only APIs in the core. The Android app has never been compiled.

## Next steps
1. Validate `MANIFESTO.md`.
2. Rework the skeleton to the rules, no new features:
   - everything in English (D-11), including `CONTRIBUTING.md` and the spec;
   - core as Kotlin Multiplatform common code (D-17): replace `java.util.UUID`, `System.currentTimeMillis`, `@Synchronized`;
   - kotlinx.serialization instead of `MiniJson` (D-12); keep own MGRS code unless a maintained multiplatform library exists;
   - encryption interface for D-20 (implementation later, Tink / CryptoKit);
   - Android UI in Jetpack Compose (D-13); minSdk 31 (D-18);
   - map-building job in GitHub Actions so no local tools are needed.
3. First build on GitHub Actions, install the APK on the Galaxy S7, check the budgets (map < 3 s, ≥ 30 fps).
4. V0.1 feature by feature, in the order of the spec.

## Open questions
Nostr or Tor for the mobile network · walkie-talkie cable and PTT · session storage (file or SQLite) · group settings in the invitation QR · second maintainer before V1.
