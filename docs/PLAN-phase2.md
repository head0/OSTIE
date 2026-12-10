# Phase 2 plan: the offline map app

*Approved by Hugo on 08/12/2026 (D-46); rewritten on 10/12/2026 for the course of D-67 (the best offline map app, team mode shelved) and Hugo's answers of the same day (D-68, D-69). One block is one session and one pull request, in this order, never two at once (D-41). The prompt of each block is written by the orchestrator session when the block starts; this page is the list. What each done block did and how it was checked is in [`STATUS.md`](STATUS.md).*

## Rules of a block

- It works in its own worktree and branch (`CLAUDE.md`).
- Test first. ktlint, core tests and app tests are green. The pull request carries the `docs/STATUS.md` update and, when the user sees a change, both guides.
- It ends with the CI APK, which Hugo installs on a real phone, and with the check written below. A block is done when Hugo says the check passed.
- Every new action is reachable with the keys (D-44, D-64). Landscape first; gloves and direction pad.
- What a block finds and does not do goes to `BACKLOG.md`, not into code.
- A block that needs a choice expensive to reverse (an engine, a data source, a file format) starts with a study that ends in an ADR; Hugo picks before any code.

## Next, in this order (D-69)

| # | Repo | Block | What Hugo checks | State |
| --- | --- | --- | --- | --- |
| 2 | OSTIE | The track is recorded with the screen off and the phone in a pocket (F-02); a finished track is kept and can be shown again (a first, plain list of tracks; the screen of D-64, point 8, comes with the interface rethink) | Ten minutes of walking, phone locked in a pocket: the track has no hole. Stopping the track removes the notification. The track is still there after a restart and can be shown | To do, **next** |
| C5 | OSTIE-Maps, OSTIE | France by regions in the catalogue, drawn from BD TOPO (several départements in one region, D-52), with RGE ALTI relief and contours; the list of the app grouped by country (F-27) | Pick a French region outside Moselle in the list; it comes with its relief and contours | To do |
| C3 | OSTIE-Maps | Contours and hillshade for Metz – Luxembourg (LiDAR and RGE ALTI in one grid), then Provence; sizes and build times measured; Normandie decided on these figures (F-27) | Download each region again: contours on both sides of the border | To do |
| C9 | OSTIE-Maps | Other countries from OpenStreetMap in the same style, with base map and hillshade; study of elevation sources for their contours (F-27) | A German or Belgian region in the list, with its relief | To do |
| R0 | OSTIE | Routing study (F-28, D-69): which offline routing engine and which data (from the region files or a file of its own per region), size per region, speed on the Galaxy S7, licence. Ends in an ADR with options and a pick | Hugo reads the ADR and picks | To do |
| R1 | OSTIE, OSTIE-Maps | Routing (F-28), as picked in R0: a route along paths and roads from the position or the crosshair to a chosen point, with its length and climb, followed like *Go there*. May take more than one block; R0 says how many | In airplane mode on the Galaxy S7: a route of about 10 km on paths, in under 10 s, along real paths | After R0 |
| P0 | OSTIE, OSTIE-Maps | Places by kind, study (F-29, D-69): which kinds, from which data (BD TOPO, OpenStreetMap), how the names file carries them | Hugo reads the ADR, picks the kinds | To do |
| P1 | OSTIE-Maps, OSTIE | Places by kind (F-29), as picked in P0 | In airplane mode: the water points within 5 km, with distance and bearing; choosing one centres the map | After P0 |

**Interface rethink (D-62, D-64):** the mock-up (`mockup/index.html`, D-70 to D-72) is validated (D-73, D-74): its blocks run now, before block 2, split by the first of them; lines and areas (F-20) follow them. When he does, its block goes in at the next free place in this order.

## Not in the plan now

**Parked by D-68** (in `BACKLOG.md`; each comes back with a word from Hugo):

| # | Block | Requirement |
| --- | --- | --- |
| 6 | Lines and areas | F-20 |
| 7 | Several sessions: create, name, open | F-16 |
| 8 | Giving a session as one `.ostie` file (D-47) | F-18 |
| 9 | GPX, KML and GeoJSON, in and out | F-18, F-20 |

**Shelved by D-67** (team mode: specs kept, no code; `specification.md`, *Shelved by D-67*):

| # | Block | Requirement |
| --- | --- | --- |
| 4 | Private or shared switch on a point (D-35, D-36) | F-17 |
| 5 | Session log screen (D-37) | F-22 |
| — | Everything of the former phase 3: group, positions, SOS, encryption, chat, transports, push-to-talk, radio silence, walkie-talkie | F-06 to F-14 |

**Also not in phase 2:** backup of everything with the device identity (D-47); measuring the budgets of D-18 (no new floor device chosen, D-46); a block of its own to split `MainActivity.kt` (backlog).

## Done

Detail and checks in [`STATUS.md`](STATUS.md). "Done in code" means CI is green and the emulator check passed; Hugo's check on the Galaxy S7 is listed there when still to do.

| # | Repo | Block | State |
| --- | --- | --- | --- |
| 0 | OSTIE | Contours on the map | Done (#37); seen on the Galaxy S7 |
| M1 | OSTIE-Maps | Release clean-up of *Publish maps* | Done (OSTIE-Maps #6) |
| M2 | OSTIE-Maps | Contours every 5 m (D-49) | Done (OSTIE-Maps #7), published |
| 1 | OSTIE | MGRS grid, menu, hillshade (F-15, D-44, D-48, D-49) | Done (#44); seen on the Galaxy S7 |
| C1 | OSTIE-Maps | Thionville – Metz from BD TOPO | Done (OSTIE-Maps #8); seen on the Galaxy S7 (D-52) |
| C4 | OSTIE | Style towards the 1:25,000 map (D-52) | Done (#51); approved on the Galaxy S7 |
| M3 | OSTIE-Maps | Style copy follows C4 | Done (OSTIE-Maps #9) |
| C2a | OSTIE | Several maps on the phone (D-53; was block 3) | Done in code |
| C2b | OSTIE | What a region is missing, updates, sizes (D-53) | Done in code |
| C6 | OSTIE | Expert switch (D-51) | Done in code (#63) |
| C6b | OSTIE | Usable over the lock screen (D-56) | Done in code |
| C2c | OSTIE | Two maps superposed (D-55) | Done in code (#66) |
| 1b | OSTIE | Measure panel and grid numbers (D-57, D-58) | Done in code |
| 1c | OSTIE | Menu, map buttons, Volume − (D-59) | Done in code (#72) |
| 1d | OSTIE | One look (D-59) | Done in code |
| A1 | OSTIE | Code audit (D-60, D-61) | Done (#76) |
| A2 to A7 | OSTIE | The audit's fixes (D-63) | Done in code |
| 1e | OSTIE | Lines-only edge, cut detail in words (D-62) | Done in code |
| M4 | OSTIE-Maps | Relief padded flat past a region's edge | Done (OSTIE-Maps #10), published |
| C7a | OSTIE | A map source from a file (D-54) | Done in code (#91) |
| C7b | OSTIE | A map made on a computer, MBTiles (D-54, F-26) | Done in code (#92) |
| C8 | OSTIE-Maps, OSTIE | How-to: your own maps | Done (#93); Hugo to follow it |
