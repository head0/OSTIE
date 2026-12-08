# Phase 1 plan

**Status:** accepted by Hugo · 08/12/2026 · the ADRs it depends on are in [`adr/`](adr/README.md).

Phase 1 is everything that needs no device. Much of it exists; this plan only lists the gaps. No app screen is touched: wiring a result into the Android app is phase 2.

## Before the workstreams (one small pull request)

| Task | Acceptance test |
| --- | --- |
| **0.1 Tests run where the work is done.** Today Gradle cannot start in the cloud session (Google's Maven host is blocked), so tests only run in CI. Allow that host in the session's environment, or add a core-only build entry that needs no Android plugin. | `:core` and `:transport` tests run and pass in the session, same count as CI. |
| **0.2 CI for docs-and-tools branches.** A job for the Python tools (vectors, pipeline checks) next to the Gradle one. | A deliberately failing check turns the job red. |

## Workstreams

Five streams, independent after step 0. Each is one branch and one pull request (stream **a** is several, in `OSTIE-Maps`), with the brief and acceptance tests below written into the pull request before any code.

### a. Offline map pipeline — depends on ADR 0001 and 0002

| Task | Acceptance test |
| --- | --- |
| a1. Spike: one small area (Schengen, where Luxembourg, France and Germany meet) built from BD TOPO into the style's schema. | The file passes `pmtiles verify`; a script lists the layers `style.json` reads and finds features in each; build time and size reported. Decides between options A and B of ADR 0001. |
| a2. Viewer page: static HTML that opens a map package with the app's own `style.json`. | Hugo opens one file in a browser and sees the map; CI attaches a screenshot of the fixture area. |
| a3. `regions.json` gains `base` and `elevation`; the four existing regions build unchanged. | Catalogue of a fixture build is identical to today's apart from sizes and checksums; `MapCatalogueTest` passes on it. |
| a4. Elevation from LiDAR (Luxembourg), RGE ALTI (France), Copernicus (elsewhere) into the unchanged relief file. | Altitude at Kneiff (560 m) within 2 m from LiDAR; a French summit within 2 m from RGE ALTI; `ReliefTest` reads the fixture file. |
| a5. Contours file per region and its catalogue key; contour layers in `style.json`. | Every `ele` is a multiple of 10; index lines every 50 m; shown in the viewer; Luxembourg file size reported (target under 30 MB). |
| a6. Reproducibility. | Two builds from the same dated inputs give files with the same SHA-256, or the differing bytes are explained and documented. |

Order: a1 and a2 first, in parallel; then a3; then a4 and a5 in parallel; a6 last.

### b. MGRS — no ADR (D-22 stands unless Hugo says otherwise)

| Task | Acceptance test |
| --- | --- |
| b1. Published reference values. Today's 12 values come from one library. Add a committed table from two independent sources: the NGA GEOTRANS engine (through the `mgrs` package) and GeographicLib, a few thousand points with fixed seeds, weighted to the hard places: zone edges (6° E runs through Luxembourg), the Norway and Svalbard exceptions, band limits, the equator, both hemispheres; plus the worked examples of the NGA standard as cited rows. | Conversion both ways matches every row to the metre; any row where the two sources disagree is listed and explained, not dropped. |
| b2. Grid lines as geometry: for a view (bounding box and level), the 100 km, 10 km and 1 km lines, cut at zone edges, with their labels. Pure core code; drawing is phase 2. | Every line vertex converts back to a round MGRS value; a view across 6° E returns two sets of lines that stop at the meridian; a fixed view returns a known number of lines. |

### c. Data model of points and sharing — no ADR

The model exists (`Event`, `SessionState`, `Visibility`, `formats/session-file.md`) and is tested. Gaps:

| Task | Acceptance test |
| --- | --- |
| c1. One format page for objects: every kind, every field, what private and shared mean and what each transition sends. | Every field name used in code appears in the page (checked by a test reading both). |
| c2. Lines and areas (F-20) and a point's photo reference (F-03) as fields, no screen. A photo is a file beside the session, named by its hash; the journal only holds the hash. | `F20_…` tests: a 4-point area survives save and reload; `F03_…`: a point with type, text and photo reference survives; `F17_…`: a private object's photo reference is never in an export. |
| c3. Sharing state transitions, stated as a table and tested as a table: private → shared sends the whole history, shared → private sends nothing more, deletion of a shared object propagates. | One test per row of the table (two exist today). |

### d. Session log — no ADR (F-22 is the requirement)

| Task | Acceptance test |
| --- | --- |
| d1. Format page: one text line per entry, readable without OSTIE; edits rendered as before → after from the journal; packets as direction, channel, type, size, sender. | A golden file: a fixed journal produces exactly the expected text. |
| d2. Core code for the log and its size cap: a warning before it is full, then one of two explicit choices, keep rolling (oldest lines dropped) or save and start fresh. | Reaching the threshold raises the warning once; nothing is dropped before a choice is made; rolling keeps the size under the cap; save-and-fresh returns every line; clearing the log leaves the session's state identical (F-22). |
| d3. Size budget. | A simulated full day (one edit a minute, one position every ten seconds from four members) stays under 5 MB. |

### e. Encrypted protocol — depends on ADR 0003 and 0004

Spec and vectors only. Nothing is sent anywhere.

| Task | Acceptance test |
| --- | --- |
| e1. `docs/protocol/`: the spec (envelope, key derivation, message types, sizes, what a listener learns) and `ostie.proto`. | Reviewed against D-20 line by line; each claim of D-20 points to a section. |
| e2. `vectors.json` and the script that makes it. | Running the script again reproduces the file byte for byte. |
| e3. Independent check in CI with Tink on the JVM. | Every positive vector opens to the expected message and signature; every negative vector fails; each live message is within the packet limits. |

## What runs in parallel

> **Changed by D-41 (08/12/2026):** nothing runs in parallel any more. The diagram below still gives the order inside each stream; the streams themselves are taken one at a time, one task per session, without a sub-agent per stream. The paragraph under the diagram is kept as history.

```
step 0 ──┬── a1, a2 ── a3 ──┬── a4 ──┬── a6
         │                  └── a5 ──┘
         ├── b1 ── b2
         ├── c1, c2, c3
         ├── d1 ── d2, d3
         └── e1 ── e2 ── e3
```

Streams a, b, c, d, e run at the same time, one sub-agent each, each on its own branch. c and d both live in `core` but in different packages; d only reads the event model. Each pull request is reviewed against its acceptance tests before merge; `STATUS.md` is updated at each merge.

## Not in this plan

Any app screen; drawing the grid or the contours on the phone; any transport, radio or network code; the iPhone app.
