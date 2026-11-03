# OSTIE

*Open Source Tactical and Informational Equipment*

An Android app so that a small group knows where everyone is, shares points of interest and communicates, **with no server, no account and even no network**. Made for people who are not operators: what ATAK does in 25 minutes, OSTIE should do with one button press.

> **Status: skeleton (V0.1 under construction).** The core (event journal, sessions, MGRS grid, module registry) is written and tested on the JVM and iOS. The Android app is a first map screen.

Read [MANIFESTO.md](MANIFESTO.md) for what OSTIE stands for, and [NEXT.md](NEXT.md) for where the project is.

## The idea

1. **I explore my area and take notes** (V0.1, solo): a session = an area, its offline map, my points, notes and tracks.
2. **I share with my crew** (V0.2): the session becomes a group, the others join it with a QR code.
3. **We work together** (V0.3+): live shared map, chat, PTT, over the first available channel (local Wi-Fi or OpenMANET mesh, mobile network, Meshtastic, walkie-talkie).

Solo is designed as already shared: everything is an event journal, every object has an id, an author and a visibility (private or shared). Sharing means sending the events the other side does not have.

Full specification: [docs/specification.md](docs/specification.md). Decisions: [docs/DECISIONS.md](docs/DECISIONS.md). Rules: [CONTRIBUTING.md](CONTRIBUTING.md).

## Code layout

| Folder | Content |
| --- | --- |
| `core/` | Common Kotlin (Kotlin Multiplatform), no Android or Java: event journal, sessions, `.ostie` files, MGRS grid and short reference, module registry, crypto interfaces. Tested. |
| `transport/` | Common interface of the channels and the router (first available channel, radio silence, SOS on every channel). Tested. |
| `app/` | The Android app (Jetpack Compose): offline MapLibre map, physical buttons and gamepad. |
| `tools/map/` | Building the offline map file (PMTiles). |
| `docs/` | Specification, decisions, file formats. |

## Build and test

Nothing to install: GitHub Actions builds and tests every change.

- **Test APK:** *Actions* tab → latest *Build and test* run → `ostie-debug-apk`.
- **Map file:** *Actions* tab → *Build map* → *Run workflow* → `luxembourg-map`. See [tools/map](tools/map/README.md).

With a local Android SDK:

```bash
./gradlew ktlintCheck                      # formatting
./gradlew :core:build :transport:build     # core tests, without Android
./gradlew :app:assembleDebug               # test APK
```

## Controls (V0.1)

| Button | Action |
| --- | --- |
| Volume + | Drop a point at the centre of the map (private by default) |
| Volume − | Change display mode |
| A (gamepad) | Back to my position |
| Y (gamepad) | Choose a map (also the *Maps* button on screen) |

Bindings come from the module registry and will be adjustable.

## Licence

GPL-3.0, like Meshtastic and OpenMANET. See [LICENSE](LICENSE).
