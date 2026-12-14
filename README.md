> [!IMPORTANT]
> **This first version of OSTIE is paused.** Nothing new is added here. Development continues in **OSTIE2**: https://github.com/head0/OSTIE2
>
> **Cette première version d'OSTIE est mise en pause.** Rien de nouveau n'est ajouté ici. Le développement continue dans **OSTIE2** : https://github.com/head0/OSTIE2

<div align="center">

# OSTIE

**Open Source Tactical and Informational Exchange**

*The most detailed map we can make, with your own maps, no server, no account and no network.*

[![Build and test](https://github.com/head0/OSTIE/actions/workflows/build.yml/badge.svg)](https://github.com/head0/OSTIE/actions/workflows/build.yml)
![Android 12+](https://img.shields.io/badge/Android-12%2B-3ddc84)
![Works offline](https://img.shields.io/badge/works-offline-2b6cb0)
![Licence GPL-3.0](https://img.shields.io/badge/licence-GPL--3.0-b07a45)

<img src="docs/img/screen-map.png" alt="The OSTIE map: MGRS grid, contour lines, hillshade and a few points" width="820">

</div>

## What it is

You download a region once. After that the phone is a topographic map that works in airplane mode: where you are, where to go, what you marked, how far and how steep. Nothing leaves the device.

Your own maps sit beside the catalogue's: a map made on a computer, a source of another tool, an aerial photo cut from an open source. Team mode (sharing, radios, voice) is shelved since December 2026; its specifications stay in the repository.

Read the [manifesto](MANIFESTO.md) for what OSTIE stands for.

## What works today

Solo mode, on a real phone (tested on a 2016 Galaxy S7). The up-to-date state is always [`docs/STATUS.md`](docs/STATUS.md).

| | |
| --- | --- |
| **Offline map** | A light world map inside the app; detailed regions downloaded from the [OSTIE maps](https://github.com/head0/OSTIE-Maps) catalogue; your own map file; an area cut from any tile server you add |
| **Relief** | Contour lines (every 5 m in the close view), hillshade, altitude under the crosshair |
| **MGRS grid** | Drawn on the map and adapted to the zoom; the position is also given in a short form that is easy to say out loud ("92 99-6") |
| **Points** | One button drops a point; everyday symbols, NATO symbols, or your own |
| **Search** | Places, addresses and coordinates in any format, offline |
| **Go there** | An arrow, the magnetic bearing and the distance |
| **Measure** | Distance, bearing, range rings, elevation profile, climb, line of sight |
| **Track** | Your path, recorded and kept |
| **No touch needed** | Everything is in one menu, driven with a few buttons or a gamepad |

<div align="center">
<img src="docs/img/screen-menu.png" alt="The OSTIE menu, driven with buttons" width="640">
</div>

Next: the track recorded with the screen off, more regions and countries, then routing and places by kind ([plan](docs/PLAN-phase2.md)).

## Try it

1. **The app:** *Actions* tab → latest [*Build and test*](https://github.com/head0/OSTIE/actions/workflows/build.yml) run → `ostie-debug-apk`. Unzip, copy the APK to the phone, open it.
2. **A map:** at first launch the app offers the regions of the catalogue. Pick one, on Wi-Fi. It never expires.
3. **The guide:** [OSTIE for beginners](docs/guide.md) · [OSTIE pour les nuls](docs/guide.fr.md).

## The rules it is built on

- **No server, no account.** Identity is a key pair made on the phone. Nothing to host, nothing to take down.
- **Offline first.** Everything solo works with no network at all.
- **Yours first.** A point is private until you decide to share it.
- **Buttons over fingers.** Usable with gloves on, without looking.
- **Light on old phones.** If it runs well on a 2016 phone, it runs well everywhere.
- **Standards, not inventions.** MGRS, NATO symbols, PMTiles, open map data.

## Controls

Everything is a line of the menu; the other buttons are shortcuts.

| Button | Action |
| --- | --- |
| START | Menu |
| Arrows, A, B | Move in a panel, confirm, close |
| Volume + | Drop a point at the crosshair |
| A | My position |
| B | Go there / stop |
| X | Search |
| Y | Maps |
| SELECT | Position formats |

## Where things are

| | |
| --- | --- |
| [`docs/STATUS.md`](docs/STATUS.md) | What is done, how it was checked, what is next |
| [`docs/PLAN-phase2.md`](docs/PLAN-phase2.md) | The current plan, block by block |
| [`docs/DECISIONS.md`](docs/DECISIONS.md) | Every structural decision and its reason |
| [`docs/specification.md`](docs/specification.md) | The requirements (F-xx) |
| [`docs/formats/`](docs/formats) · [`docs/protocol/`](docs/protocol) | File formats and the encrypted protocol, so that anyone can interoperate |
| [`CONTRIBUTING.md`](CONTRIBUTING.md) | The project rules |

| Folder | Content |
| --- | --- |
| `core/` | Common Kotlin (Kotlin Multiplatform), no Android API: event journal, sessions, MGRS, map files, relief, search, session log. Runs unchanged on iOS |
| `transport/` | The interface of the channels and their router |
| `app/` | The Android app (Jetpack Compose, MapLibre) |
| `tools/` | Reference values and test vectors (MGRS, protocol), map recipes |

## Build and test

Nothing to install: GitHub Actions builds and tests every change. With a local Android SDK:

```bash
./gradlew ktlintCheck                      # formatting
./gradlew :core:build :transport:build     # core tests, without Android
./gradlew :app:assembleDebug               # test APK
```

## Licence and credits

Code: GPL-3.0, like Meshtastic and OpenMANET. See [LICENSE](LICENSE).

Maps: © [OpenStreetMap](https://www.openstreetmap.org/copyright) contributors (ODbL), tiles made with [Protomaps](https://protomaps.com). Elevation of Luxembourg: LiDAR terrain model, Administration du cadastre et de la topographie (CC0). Details in [OSTIE maps](https://github.com/head0/OSTIE-Maps).
