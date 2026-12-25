# Wave 56 — the corpus run of record (instrument unit)

## What broke

`tools/titan/runs/` is gitignored. Twelve tests across four suites read a gate run out of it by a run id each one
spelled for itself. The 2026-11-17 disk cleanup (the wave skill's Phase-0 rule: "keep current + previous gate +
wave35-webmap") removed `wave48-final`, `wave49-final`, `wave52-ship` and `wave53-final`; `wave19-final` had gone long
before. Found at the wave-56 preflight sweep (`tools/titan/results/wave56-gate/_note.md`, "the 2026-11-17 run-dir prune"):

| test | keyed to | what it did once the run was gone |
|---|---|---|
| Swift `IRDecodeSeamTests` ×3 | `wave48-final` | **FAILED** (no guard) |
| tooling `feed-android` asset-hop on the verbatim IR | `wave49-final` | skipped |
| tooling `red-square-census` canonical cell (+ the opt-in FULL pin) | `wave49-final` | skipped |
| tooling `split-combined-ir` live css-text | `wave49-final` | skipped |
| tooling `capture-divergence` live css-multicol | `wave49-final` | skipped |
| Kotlin `FloatAvoidPlanTest` census · Swift `FloatAvoidPlanTests` census | `wave52-ship` | skipped |
| Kotlin `OutOfFlowContainingBlockTest` P3 P4 · Swift `OutOfFlowContainingBlockTests` P3 | `wave53-final` | skipped |
| web-harness `ComponentRenderer.widgets` LIVE WIRE | `wave19-final` | **reported PASS having asserted nothing** (`if (!liveIrReady) return`) — found by this unit's scan, not by the sweep |

Two more (`DynamicValueResolverTest` CBB census, `PercentContentBoxBandTest` P-U2-6) were keyed to `wave54-final`, still
on disk — next in line.

`tools/titan/fixtures/README.md` already records this failure class (retro A8#3, waves 20–43) and its remedy
(vendoring); waves 48–54 re-introduced it for the whole-corpus censuses, which cannot be vendored (1435 documents).

## What changed

- **One tracked pointer**, `tools/titan/corpus-run-of-record.txt` (`wave55-final` when written), with three readers:
  `tools/titan/corpus-run.mjs`, `runtimes/compose/src/test/…/CorpusRun.kt`,
  `runtimes/swiftui/Tests/StyleConverterRuntimeTests/CorpusRun.swift`. Every whole-corpus test reads its run through
  one of them and skips only when that run is absent.
- **Two guards**, `tools/titan/corpus-run.test.mjs` (in the tooling sweep and CI's `test tooling` job):
  the SCAN fails when a test file in any codebase spells a `runs/<run-id>` in code (comments may cite provenance); the
  PRESENCE test fails when gate runs are on the machine but the run of record is not among them, and skips — visibly —
  on a machine with no runs at all (CI, a fresh clone).
- **Vendored, so they run everywhere** (`tools/titan/fixtures/per-test-ir/wave55-final/`): the two css-color
  `background-color: inherit` carriers (`IRDecodeSeamTests`) and css-ui `appearance-checkbox-001` (the web-harness
  LIVE WIRE test, whose early `return` is gone). All three are byte-identical in `wave54-final` and `wave55-final`.
- **The out-of-flow census compares ids without their serials** (`CorpusRun.withoutIdSerials`, both natives). The base
  files stay where they are (`tools/titan/results/wave54-oof-layout/census-{compose,swift}.base.txt`, cut on
  `wave53-final`'s documents). Wave 54's counter bakes shifted the id serials of later css-counter-styles documents:
  `census-renumber-check.out.txt` — 1 (Compose) and 15 (Swift) non-carrier documents differ from the base byte-wise,
  every one equal without serials; 0 structural; the 9 / 6 carriers read exactly as they did after the unit. A wire id
  is `<tree path>-<serial>`; the path names the component, the serial is a per-section counter.
- **The opt-in full red-square census** carries a per-run banner table (`FULL_BANNERS`): `wave49-final` 179 / 87 (the
  module banner, kept as the record) and `wave55-final` **150 passing (web 22 / ios 62 / android 66, 80 tests), 58
  failing (10 / 26 / 22, 34 tests)** over 4096 scored cells, the same committed predicate (unchanged since 747b28e4).
  A run of record without a recorded banner FAILS the pin instead of skipping it.
- **The rule that caused it**: `.claude/skills/wave/SKILL.md` Phase 0 step 3 and a new standing constraint in
  `docs/BACKLOG.md` — keep the run of record, run the guard after any prune.

## Evidence that re-keying is honest

- `wave54-final` → `wave55-final`: 1435 / 1435 per-test IR documents byte-identical (sha over every file, 2026-12-12),
  so the two `wave54-final` censuses read the same bytes.
- The alias experiment of `wave56-gate/_note.md` (the four pruned names symlinked to `wave55-final`, links removed
  after): tooling 4 / 4 un-skipped tests PASS; both float censuses PASS (3 carriers, same ids); `IRDecodeSeamTests`
  3 / 3 PASS; the two OOF censuses red ONLY on the renumbered documents above.

## Verification on the re-keyed tree (2026-12-25, lane L20-instruments of wave 56)

The pointer now names `wave56-open` (30 / 30 sections, 1435 documents), the newest complete run. The figures above
that say `wave55-final` are the December record. The three vendored documents are byte-identical in `wave56-open`.

Green, with the run of record on disk:

- tooling, the five files that read a run plus the guard, `TITAN_CENSUS_FULL=1`: 90 / 90, 0 skipped. The full census
  on `wave56-open` reads the same as on `wave55-final` (4096 cells; 150 passing 22/62/66; 58 failing 10/26/22); its
  line is in `FULL_BANNERS`.
- Compose: `DynamicValueResolverTest` 33, `OutOfFlowContainingBlockTest` 8, `PercentContentBoxBandTest` 8,
  `FloatAvoidPlanTest` 17; 0 skipped, 0 failures.
- SwiftUI (Catalyst): `IRDecodeSeamTests` 3, `FloatAvoidPlanTests` 17, `OutOfFlowContainingBlockTests` 8; 28 / 28.
- web-harness `ComponentRenderer.widgets`: 9 / 9.
- `census-renumber-check.sh` on the two censuses written from `wave56-open`: HOLDS on both natives (1 Compose and 15
  Swift non-carrier documents renumbered only, 0 structural). Output in `census-renumber-check.out.txt`.

Each repaired test was seen to fail. The mutations were made on a private copy of the run and on the vendored files,
then restored:

| mutation | failed |
|---|---|
| a float carrier loses its `Float`s | float census, Compose and SwiftUI |
| a non-carrier document gains a fixed root | out-of-flow census, Compose and SwiftUI (serial-free comparison) |
| the owned percentage 100 -> 99 | percent band census (Compose) |
| a containing-block carrier loses its insets | CBB census (Compose) |
| `fonts` dropped, `ColumnSpan` dropped, half the css-text components dropped | feed-android asset hop, capture-divergence live, split live |
| the canonical red cell renamed in its manifest | canonical cell and FULL census |
| `inherit` -> `initial` in the two vendored documents | `IRDecodeSeamTests` 3 / 3 |
| `select` -> `div` in the vendored widget document | web-harness LIVE WIRE |
| pointer at an absent run | presence guard |
| pointer at a present run with no banner | FULL census ("no recorded banner") |
| a literal run id added to a test | scan |

One change since December: the scan now ignores the ids `wave90`..`wave99`. The toolkit's target-picker guard
(on dev since) builds records naming `wave96` / `wave97` runs that never existed. The exemption is pinned both ways.

STATUS: COMPLETE

## The closing run (2026-12-25)

The run of record moved from `wave56-open` to `wave56-final`. Four census tests went red, two per native. No decision had
changed: on the same code all four were green over `wave56-open` (the sweep after the repairs, 1a670f2e). What changed is
the documents: the wave's extraction fixes gave 107 of the 1435 documents new content (ids ignored).

- Out-of-flow census: 7 documents on Compose and 23 on Swift now differ from the pre-unit base beyond the units' own
  carriers. Every one is among the 107. The lines of the 9 and 6 carriers are equal to the ones recorded after the unit
  (`tools/titan/results/wave54-oof-layout/census-{compose,swift}.after.txt`). The tests name them in `reExtracted`.
- Float census: a fifth carrier, `display-flow-root-list-item-001`, because `flow-root list-item` now reaches the wire as a
  flow root (dd4a5235). Its cells went from f to P on all three platforms. Ids are compared without their serials.
