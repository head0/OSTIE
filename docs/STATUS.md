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

Phase 1 ([`PLAN-phase1.md`](PLAN-phase1.md)), one workstream at a time and one task per session (D-41, rules in [`../CLAUDE.md`](../CLAUDE.md)).

Open when the session of 08/12/2026 stopped at the plan limit, to finish first, one at a time:

- Pull request #27, the signature names the group (D-39).
- Pull request #28, session log in 8-hour pieces (F-22, D-37).
- Pull request #29, sharing rules (F-17, D-35, D-36).
- Branch `claude/phase1-contours-style`, no pull request yet.

Not audited here: which tasks of the plan remain after pull requests #21 to #25.

## Settled on 08/12/2026

ADRs 0001 to 0004 and the plan accepted (D-30 to D-34). D-22 stands. The name is *Exchange*. Claude merges after review. Tests run in the cloud session (JDK 17 and Google's Maven host): 89 core and transport tests pass.

## Open questions

- The four-button rule against today's eight bound actions.
- D-16 rejects elevation profile and line of sight; both shipped in pull request #14. Which one gives way?
- The Galaxy S7 is to be replaced as the reference phone (`NEXT.md`); D-18 still names it.
