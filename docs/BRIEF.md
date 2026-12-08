# OSTIE brief

*One page. Written 08/12/2026 from the repo docs and Hugo's brief of the same day. Where the two disagree, the repo decision is shown and the conflict is listed at the end: nothing here overrides `DECISIONS.md`.*

## What it is

OSTIE (*Open Source Tactical and Informational Exchange*) is an open-source, deliberately simple situational-awareness map app: "ATAK for people who hate ATAK". A small group (4 to 5 people) knows where everyone is, shares points and talks, with no server, no account and no network required. Android first; the core stays portable to iOS (solo mode at least). GPL-3.0.

## Rules that settle trade-offs

1. **KISS.** A ten-year-old can use it. No feature without a real use; budgets of 5 screens and 5 settings in V0.1 (`CONTRIBUTING.md`).
2. **English everywhere** in the repo: code, comments, docs, commits (D-11).
3. **Maintained libraries over home-made code** (D-12), checked for maintenance before adoption. Recorded exception: MGRS (D-22).
4. **Offline first.** Maps are on the device before going out; everything solo works in airplane mode (D-09, D-23, D-29).
5. **MGRS is the only real coordinate system.** The short "47 12-7" grid is a display layer derived from it, never stored (D-10).
6. **Private by default; shared means unreadable without the group key.** AES-256-GCM plus Ed25519 signatures through maintained libraries (D-06, D-20).
7. **The session log is not the session.** A readable record of edits and packets, size-capped, never rolling over silently (F-22). The state lives in the event journal (D-05).
8. **Floor device: Galaxy S7, LineageOS 19.1, no Google services** (D-18). Other targets: Galaxy Tab Active5 for preparation, a Pixel or an iPhone in the field.
9. **Portable core.** Logic that is not UI is common Kotlin with no Android API (D-17, Kotlin Multiplatform).
10. **Internal module registry, no public plugin API** (D-07).

## Scope

| Phase | Content | State |
| --- | --- | --- |
| 1. Now, no device needed | (a) reproducible, source-agnostic map pipeline: base map, contours, hillshade; (b) MGRS conversion and grid against published reference values; (c) data model of points and their sharing state; (d) session log format and its "full" behaviour; (e) encrypted protocol, spec and test vectors only | Open. Much exists already: see `STATUS.md` for the gaps. |
| 2. Next, solo mode | Explore, mark, review, tested on the S7 and the emulator | Not to be started under this brief; a large part is already merged (pull requests #2 to #19). |
| 3. Later, team mode | Positions, push-to-talk, mesh, once two real devices and the Heltec boards are there | No code: what cannot be tested gets rewritten. |

## How we work

- Every task ends in something Hugo can verify: a passing test, a map package that opens in a viewer, a conversion matching reference values. No check, no task.
- Test first, small commits, one module per branch and pull request, CI runs the tests.
- Decisions that are expensive to reverse are written down with options, trade-offs and a pick, and wait for Hugo's OK before any code depends on them.
- Independent workstreams run in parallel, each with a written brief and acceptance tests, each reviewed before merge.
- `docs/STATUS.md`: done, how it was verified, what is next, open questions. `docs/BACKLOG.md`: parked ideas, never in code.

## Where the brief and the repo disagree (Hugo to settle)

| Topic | Repo | Brief of 08/12 |
| --- | --- | --- |
| Name | *Exchange* (decided 15/11/2026) | *Equipment* |
| MGRS and tile code | Own MGRS/UTM code (D-22, accepted); own PMTiles header reader and writer and relief reader in `core/map` | No home-made projections or tile code |
| Phase 2 | Solo features already merged and under test by Hugo | "Don't start it" |
| Way of working | `HANDOFF.md`: one step at a time, each validated by Hugo, who merges; French in conversation | Parallel sub-agents, reviewed before merging, results at the end |
| Where things are written | `DECISIONS.md` (D-xx), `NEXT.md` | `docs/adr/`, `STATUS.md`, `BACKLOG.md` |
| Buttons | Eight actions on buttons plus a menu | A four-button UX |
| Relief tools | D-16 rejects elevation profile and line of sight; both shipped in pull request #14 | (not mentioned) |
