# Status

*Updated 08/12/2026. The history up to 24/11/2026 is in [`../NEXT.md`](../NEXT.md), which is left as it is.*

## What exists (audit of 08/12/2026)

1. **Docs and decisions:** manifesto, project rules, 29 accepted decisions (D-01 to D-29), a specification with 25 numbered requirements, four file formats, a beginner's guide in English and French.
2. **Core** (`core/`, Kotlin Multiplatform, no Android API, about 2,000 lines): event journal, hybrid clock, sessions and their merge rules, private or shared visibility, `.ostie` session file, module registry.
3. **Grid:** own MGRS and UTM code (D-22), the short "47 12-7" reference with its ambiguity rules, three coordinate formats, bearings, range rings. 12 MGRS reference values from one library.
4. **Maps in the core:** catalogue reader, PMTiles header reader and writer, relief reading (altitude, profile, line of sight), offline name and address search.
5. **Transport** (`transport/`): one interface and a router with radio silence, tested with fake channels. No real channel. **Crypto:** three interfaces, no implementation.
6. **Android app** (`app/`, about 4,000 lines, Compose and MapLibre): offline map, position, navigation arrow, points with symbols, search, measure, track, relief, a Maps screen with import, catalogue download and area cutting. Pull requests #2 to #19 merged.
7. **Map pipeline** (`OSTIE-Maps`, public): OpenStreetMap regions cut from the Protomaps build, a names file and a relief file per region, a catalogue, published monthly. No BD TOPO, no contours, elevation from one coarse source.
8. **Tests and CI:** about 80 tests on the core, 3 on the app; ktlint; CI builds the APK. The core runs on an iPhone simulator on demand only.
9. **Not there at all:** session log (F-22), MGRS grid lines on the map, lines and areas (F-20), export and import in the app (F-18), any protocol spec, any encryption.
10. **Not checked on a real device:** the Galaxy S7 budgets, the navigation arrow against a compass.

## Done this session

| What | How it was verified |
| --- | --- |
| Repo and `OSTIE-Maps` read in full | — |
| `BRIEF.md`, `BACKLOG.md`, four ADR proposals, `PLAN-phase1.md` | Text only. Library release dates in the ADRs read from Maven Central and PyPI on 08/12/2026. |

Not run: the test suite. Gradle cannot start in this cloud session (Google's Maven host is blocked); see step 0.1 of the plan.

## Next

Hugo's answers to the open questions, then his OK on the ADRs and the plan. Nothing is coded before.

## Open questions

1. The solo app is largely built, while the brief says not to start it. Freeze the app and do only phase 1, or something else?
2. Which way of working governs: `HANDOFF.md` or the brief of 08/12/2026? In particular: who merges.
3. MGRS and the map file code are our own (D-22). The brief says no home-made projections or tile code. Keep D-22?
4. *Exchange* or *Equipment*?
5. ADRs in `docs/adr/` with a pointer from `DECISIONS.md`, and `STATUS.md` taking over from `NEXT.md`: agreed?

Smaller, noted in `BRIEF.md`: the four-button rule against today's eight bound actions; D-16 rejects elevation profile and line of sight, both shipped in pull request #14; the Galaxy S7 is to be replaced as the reference phone (`NEXT.md`), D-18 still names it.
