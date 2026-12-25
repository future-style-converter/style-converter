# tools/titan/fixtures — vendored TITAN wire, for pins that must run everywhere

`tools/titan/runs/` is a gitignored run artifact: every gate rewrites it and
old runs are pruned. Unit tests that pinned a claim against "the live
per-test IR" of a pruned run (wave20-final, wave21-gate, wave42-final,
wave43-final) skip-guarded on the run directory — and once the directory
was gone they skipped on EVERY sweep, on every machine, forever
(retrospective finding A8#3). The files here are the byte-verbatim
per-test / combined IR those pins need, committed so the pins execute on a
hermetic checkout and on CI.

Rules:

- **Verbatim.** Every component is byte-identical to the run it was copied
  from (the copy step diffed each file against wave48-final as well: all
  THIRTEEN per-test files are identical across wave47/48/49-final —
  re-verified 2026-09-05 by `shasum -a 256` for the css-grid addition). Do
  not hand-edit; re-vendor from a newer run and update the pin's numbers.
- **Provenance in the path.** `per-test-ir/<run>/<section>/<file>.json`
  mirrors `tools/titan/runs/<run>/sections/<section>/per-test-ir/`.
- **Subsets are labelled.** `combined-ir/css-text.wave49-final.12-doc-
  subset.json` is the wave49-final css-text `out/tmpOutput.json` (48 tests,
  687 KB) filtered — with `split-combined-ir.mjs`'s own `testKeyOf` — to 12
  tests: the 8 `boundary-shaping-001..008` face carriers plus 4 undeclared
  controls (`hyphens-none-shy-on-2nd-line-001` and `hyphens-auto-001`: no
  FontFamily at all; `hyphens-manual-013`: generic `monospace`;
  `boundary-shaping-010`: generic `sans-serif`, same WPT directory as the
  carriers). The envelope (`irVersion`, `minReaderVersion`, `fontFaces`) is
  unchanged.

Consumers. Each loads by a repo-root-relative path with no build-system
resource wiring — except the ios-harness XCTest bundle, which runs inside
the iOS simulator, a process refused any read of the host checkout under
`~/Documents` (NSCocoaErrorDomain 257 on 2026-10-06). Its two documents are
therefore listed in `apps/ios-harness/project.yml` (test target `sources:`
with `buildPhase: resources`) and read through `Bundle(for:)` (wave 53,
harness-hygiene T1-a). Keep those `project.yml` paths in step with any
re-vendoring here:

| fixture | pin |
|---|---|
| `per-test-ir/wave49-final/css-ui/wpt__css-ui__appearance-auto-001.json` | `runtimes/swiftui/Tests/…/InlineAtomFlowTests.swift` (fix-3 fold guard + 4/4/7/1 row partition) |
| `per-test-ir/wave49-final/css-grid/wpt__css-grid__abspos__descendant-static-position-002.json` | `runtimes/swiftui/Tests/…/FloatRowPackingTests.swift` (the wave-20 fix-6 RTL double-mirror pin). Its stem carries the WPT `abspos/` subdirectory, which the wave-20 spelling (`wpt__css-grid__descendant-static-position-002`) did not — that rename is why finding A8#3 recorded the document as unrecoverable. |
| `per-test-ir/wave49-final/css-cascade/wpt__css-cascade__scope-pseudo-element.json` | `apps/android-harness/app/src/test/…/ComposedRootInlineFlowTest.kt` and `apps/ios-harness/StyleConverterTestTests/ComposedRootInlineFlowTests.swift` (B8 pass-preservation; the iOS read is a bundle resource via `project.yml`) |
| `per-test-ir/wave49-final/CSS2/wpt__CSS2__abspos__static-inside-inline-block.json` | `apps/ios-harness/StyleConverterTestTests/ComposedRootInlineFlowTests.swift` (the wave-34 target document; a bundle resource via `project.yml`) |
| `per-test-ir/wave49-final/css-multicol/*.json` (9 files: the 7 spanner+abspos tests the wave49-final section flags, plus 2 non-prone controls) | `tools/visual/capture-divergence.test.mjs` |
| `per-test-ir/wave56-open/{selectors,css-writing-modes,css-flexbox}/*.json` (3 files; the wave-56 opening run) | `runtimes/swiftui/Tests/…/PositionedRtlOriginTests.swift` (`left`/`right` inside an RTL box) |
| `combined-ir/css-text.wave49-final.12-doc-subset.json` | `tools/titan/split-combined-ir.test.mjs` (face scoping) |
| `per-test-ir/wave55-final/css-ui/wpt__css-ui__appearance-checkbox-001.json` (19 components: every form-widget tag; byte-identical in wave54-final and wave55-final) | `apps/web-harness/tests/sdui/ComponentRenderer.widgets.test.tsx` (the WPT-mode widget passthrough on the live wire; read `tools/titan/runs/wave19-final/` behind an early `return` — a vacuous PASS once that run was pruned — until wave 56) |
| `per-test-ir/wave55-final/css-color/wpt__css-color__currentcolor-002.json` and `…__color-mix-currentcolor-001.json` (the two `background-color: inherit` carriers; byte-identical in wave54-final and wave55-final) | `runtimes/swiftui/Tests/…/IRDecodeSeamTests.swift` (the decode seam on the real documents; read `tools/titan/runs/wave48-final/` until that run was pruned on 2026-11-17, vendored in wave 56) |

`bidi-walks/*.walk.json` are not IR: each is the record the bidi bake's
in-page walker (`tools/titan/bidi-bake.mjs`, `inPageBidiWalker`) returned from
Chromium for one WPT file, saved whole in wave 56 so the pure planner can be
tested on real geometry without a browser. Consumers:
`tools/titan/bidi-{bake-newline,spent-margin,one-line-inline,inline-root}.test.mjs`.

The composition-test convert used by `tools/visual/expected-captures.test.mjs`
lives beside that test's other inputs at
`tools/visual/fixtures/composition-test.ir.json` (a fresh
`:converter:run` of `fixtures/composition-test.json`, 42 components).

## Shared gate toolkit fixtures

One folder per tool of the shared gate toolkit (`tools/titan/GATE-TOOLKIT.md`).
These folders mix VERBATIM copies (of a tracked per-wave record, a run, or an
untracked campaign file, with its sha256 and copy date in `goldens.json`) and
SYNTHETIC inputs; each folder's own `README.md` says which file is which.
Every `goldens.json` has the keys `"runs"` (the local gate runs a test needs;
it skips where no gate run exists and FAILS where other runs exist but this one
was pruned) and `"commits"`. A committed fixture is generated from fixture
inputs only, never from a live file of the tree.

| fixture | pin |
|---|---|
| `ab/` — ab-diff / ab-arms goldens: `goldens.json` (runs wave55-open, wave55-final), two vendored outputs of the frozen wave52 ab-diff.mjs (local differential oracles), wave 55's 7-line code pathspec. See `ab/README.md` | `tools/titan/ab-diff.test.mjs`, `tools/titan/ab-arms.test.mjs` |
| `adjudicate/` — goldens.json (runs [], commits [], the two record digests + argv, the frozen differential oracle's blob); no vendored inputs — the wave-54/55 score, geometry and plan files are read in place | `tools/titan/adjudicate.test.mjs` |
| `build-hash/` — wave-55 code pathspecs for the differential; everything else is built at test time | `tools/titan/build-hash.test.mjs` |
| `watchlist-check/` — the pinned 746-line wave-55 watchlist (input of `wave55-plan/watchlist-check.wave54-final.out.txt`; readout reads it here) | `tools/titan/watchlist-check.test.mjs`, `tools/titan/readout.test.mjs` |
| `cells/` — goldens.json (local-run ids + TSV pin), wave-55 lookup terms, vendored wave-56 cells.mjs + summary | `tools/titan/cells.test.mjs` |
| `corpus-snapshot/` — back-filled wave-54/55 snapshot args + notes extracted from corpus-v6-20/21 | `tools/titan/corpus-snapshot.test.mjs` |
| `census/` — goldens.json, the wave-55 brief-cells table (from the frozen ROWS) and a 25 KB slice of wave54-final manifests | `tools/titan/cell-census.test.mjs`, `tools/titan/doc-audit.test.mjs` |
| `control-check/` — goldens.json (run ids, records, frozen oracles), `wave56/` verbatim copies of the untracked wave-56 control-check.mjs (.txt) and its calibration record (sha256 + copy date in goldens.json) | `tools/titan/control-check.test.mjs` |
| `geometry/` — goldens.json (runs wave54-final, wave55-final, wave55-open; frozen paths + blob shas; the named projection), `wave55_residual_specs.py` (verbatim residual-read.py:82-151 under a header) | `tools/titan/geometry.test.mjs` |
| `land-units/` — `wave55.landing.tables` (wave 55's tables, constants and manifest literals, moved verbatim out of the frozen script) and the goldens; file-by-file provenance in `land-units/README.md` | `tools/titan/land-units.test.mjs` |
| `lanekit/` — goldens.json (run wave54-final), `ported/*.txt`: the three wave-55 censuses re-written on the kit (code stored as .txt) | `tools/titan/lanekit.test.mjs` |
| `plan/` — wave-55 plan data (verbatim split of `wave55-plan/plan-build.py`, blob 50772ae0), the `wave54-final` capture listing + one IR document (CI golden), a synthetic wave-97 plan, and `synthetic/landing.tables` (the hand-off test); see `plan/README.md` | `tools/titan/plan.test.mjs` |
| `plan-prose/` — wave-55 prose data, the regen allowlist, the wave-55 --check record, and a synthetic wave-97 plan (see its README) | `tools/titan/plan-prose.test.mjs` |
| `probe-readout/` — `goldens.json` (the golden table; runs `wave55-open`, `wave55-final`; plan commits `55dd4cd9`, `00201165`). Nothing is vendored; the inputs are tracked per-wave records read in place | `tools/titan/probe-readout.test.mjs` |
| `readout/` — probe97/ (the plan plan-build.py writes for fixtures/plan/synthetic, generatedWith replaced; the probe differential's plan); goldens.json (runs wave54-final/wave55-open/wave55-final, commits [], the frozen-table markers, the local goldens' record lists, provenance of the vendored open56-readout.sh.txt); wave55.readout.json (wave-55 read-out data, shared readers) and wave55.frozen.readout.json (the same plus the per-wave tools table, print-only); wave56/open56-readout.sh.txt verbatim (untracked source, provenance only); synthetic runs built in os.tmpdir() | `tools/titan/readout.test.mjs` |
| `review-sheets/` — goldens.json (runs wave55-open/wave55-final for the local tier, commits [], the frozen oracle's blob, and the table of the 18 committed *-index.txt records with the score JSON + run ids that made each); nothing vendored, all synthetic PNGs are built in os.tmpdir() | `tools/titan/review-sheets.test.mjs` |
| `wave-workflow/` — wave55.lanes.json (wave 55's lanes data, back-filled from wave55-plan/build-workflow.js), the committed wave-55 render (.txt), the Workflow stub harness, goldens.json (runs [], commits []) | `tools/titan/wave-workflow.test.mjs` |
