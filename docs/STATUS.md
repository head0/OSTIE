# Status

*Updated 08/12/2026, evening. The history up to 24/11/2026 is in [`../NEXT.md`](../NEXT.md), which is left as it is. Decisions and their reasons: [`DECISIONS.md`](DECISIONS.md). Parked ideas: [`BACKLOG.md`](BACKLOG.md).*

## Phase 1: where each stream stands

Plan: [`PLAN-phase1.md`](PLAN-phase1.md). Core and transport: 160 tests pass on `main` (run on 08/12/2026 after the last merge).

| Stream | State | What was done | How it was verified |
| --- | --- | --- | --- |
| b. MGRS | **Done** (#22) | Our conversion checked against a table of 6,254 points from two reference libraries; zones 1 to 9 now written with two digits; grid lines as geometry, cut at zone edges | Matches all 6,229 points the two references agree on; the 25 others are explained in `tools/mgrs/README.md`; 9 grid-line tests |
| c. Data model | **Done** (#21, #29) | `formats/objects.md`; lines, areas, colour, photo reference; only the creator decides visibility (D-36); taking an object back reaches the others (D-35) | A test fails if a field is not documented; one test for each of 17 sharing situations |
| d. Session log | **Done** (#23, #28) | `formats/session-log.md`; readable lines; 8-hour pieces, nine kept, nothing dropped before the user chooses (D-37) | Exact expected text; a simulated full day is 3 pieces and 3.6 MB (budget 5 MB) |
| e. Protocol | **Done** (#24, #27) | `protocol/README.md`, `ostie.proto`, `vectors.json`; the signature names the group (D-39) | Vectors remade byte for byte by their script in CI; opened by Google Tink in a JVM test; 20 tampered cases fail as named; every live message fits 172 bytes |
| a. Map pipeline, base map | **Done** (OSTIE-Maps #3, #25) | BD TOPO converted with Planetiler into the style's layers; schema check; offline viewer page; the four published regions build as before | The Schengen area drawn from BD TOPO and from OpenStreetMap with the same style, screenshots compared; the new check workflow passed on GitHub |
| a. Elevation and contours | **Running** | LiDAR, RGE ALTI and Copernicus sources; contours file | — |
| a. Reproducible builds | Not started | Waits for elevation and contours | — |

Nothing of phase 1 is wired into the Android app: showing the grid, the contours and the log, and the private/shared switch, are app work.

## Not verified

- The iOS build of the core (CI runs it on demand only).
- Anything on a real phone: the Galaxy S7 budgets, the navigation arrow against a compass, the memory taken by nine log pieces (about 11 MB at the busiest).
- BD TOPO beyond one département; no BD TOPO region is published.
- The protocol on iOS (CryptoKit): only Python and Tink agree so far. An independent review is still required before the first group release (D-20).

## Known limits to settle before the features that hit them

- **Import of a backup (F-18):** the creator of an object is the device's identity, and a new install gets a new one, so a backup restored there would hide its private objects. The identity must travel with the backup, or the rule must name a person rather than a device.
- **Sharing rules hold against honest phones only** until events are signed (group mode).
- **The others keep what they received:** a point taken back is hidden on their phones, not erased from their storage. The guide must say so when sharing gets a screen.
- **BD TOPO maps:** commune limits drawn twice, fewer place names, nothing across the border.

## Open questions for Hugo

- Deleting a shared object: today any member can, for everyone. Proposed: only its creator or the leader.
- The four-button rule against today's eight bound actions.
- D-16 rejects elevation profile and line of sight; both shipped in pull request #14. Which one gives way?
- The Galaxy S7 is to be replaced as the reference phone (`NEXT.md`); D-18 still names it.

## Next

1. Finish elevation and contours, then reproducible builds (a6).
2. Then solo-mode app work can pick these up: MGRS grid on the map, contours on the map, the session log screen, private/shared switch, lines and areas.

## What existed before phase 1 (audit of 08/12/2026)

Docs and 29 decisions; a Kotlin Multiplatform core (journal, sessions, MGRS, map catalogue, relief, search); a transport interface with no real channel; crypto interfaces with no implementation; an Android app with offline map, position, navigation, points, search, measure, track, relief and a Maps screen (pull requests #2 to #19); an OpenStreetMap-only map pipeline in `OSTIE-Maps`.
