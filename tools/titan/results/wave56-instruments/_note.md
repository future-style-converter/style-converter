TREE: /private/tmp/claude-501/s/101664060237/scratchpad/w56/trees/L20-instruments

Lane L20-instruments, branch wave56/L20-instruments, two commits on 9e7de932. No cell predicted. carriers.json is {}:
only tests, one tooling reader, three vendored test documents and process documents changed. No runtime, converter or
extractor source changed.

## U1-corpus-run (0eba66d5)

Wrong: twelve tests named gate runs by hand. The 2026-11-17 prune removed four runs. Three tests failed, eight skipped,
one passed without asserting.

Changed: the two commits of campaign/wave56-corpus-run, squashed. Pointer tools/titan/corpus-run-of-record.txt now
names wave56-open. red-square-census.test.mjs has a wave56-open banner. corpus-run.mjs `literalRunReferences` ignores
the reserved synthetic ids wave90..99 (the target-picker guard spells wave96 / wave97). The wave skill also keeps runs
named by fixtures/*/goldens.json.

Proof: tooling 90/90 with the full census (0 skipped); Compose 4 classes 66 tests, 0 skipped; SwiftUI (Catalyst) 28/28;
web-harness widgets 9/9. Every repaired pin was seen to fail; the mutation table is in
tools/titan/results/wave56-corpus-run/_note.md (in the branch).

## U2-process-docs (f7d0ea19)

MIGRATION.md sections 2 and 3 applied, with "wave 57" read as wave 56 (wave 56 restarted on the shared tools). Added
the model split, the no-browser-window rule and the commit-trailer rule. The shared workflow generator runs build,
skeptic, fix and re-verify on ONE model, so the skill says to keep it on Opus and to do the Fable check in Phase 3.
Proof: docs only; no new doc-staleness failure from this commit; no scratchpad path in either file.

## For the orchestrator

- doc-staleness-check.sh FAILS on this branch: tooling count is 2990, the tables say 2982 (8 new guard tests). Not
  restamped here because other lanes add tests too. Restamp in Phase 4.
- The corpus censuses read the run of record with TODAY'S runtime code. A wave-56 lane that changes a float,
  containing-block or percent-size decision can turn one red after integration. Read it, do not just re-pin.
- Gradle does not see the pointer or tools/titan/runs/ as test inputs: run Compose with --rerun-tasks after moving it.
- At ship, move the pointer to the closing run and add that run's line to FULL_BANNERS.
- One local golden fails on this machine with all runs present: geometry.test.mjs "final — PROJECTION
  (drop-wave55-pre-reads)". Ink percentages differ by about 0.1-0.2 from the committed wave-55 record
  (tools/titan/results/wave55-gate/geometry-final.json). Its DIFFERENTIAL twin passes, so the inputs moved, not the
  tool. Likely cause, not verified: references redrawn by Chrome 155. CI has no runs, so it skips there. Not fixed.

## Checker's minor remarks, settled 2026-12-25 (same two commits, fixup + autosquash)

- Trailers: Claude Sonnet 5.6 on both commits is right (decision given to this lane); kept.
- Malformed pointer: CorpusRun.kt `parse`/`id` and CorpusRun.swift `parse`/`skipUnlessPresent` now apply the shape rule of
  corpus-run.mjs and FAIL the asking test. New CorpusRunTest.kt and CorpusRunTests.swift (+1 test each).
  Proof, pointer set to "latest": with the shape check removed, the 4 Compose censuses and the 2 SwiftUI censuses
  SKIP and only the new test fails; with the fix, Compose 5 of 67 fail and SwiftUI fails all 3 selected census/pointer
  tests. Good pointer: Compose 5 classes 67/0 fail/0 skipped; SwiftUI 3 classes 26/0 fail/0 skipped (per-test IR of
  wave56-open copied into the tree for the run, then removed). Tooling corpus-run + smoke-port 17/17.
- Stale comments naming wave55-final as the run of record: reworded (two census comments per runtime pair, the CBB
  census, and the in-branch note). Vendored folder names and historical records keep their run ids.
- Wave skill: the two ScheduleWakeup / wakeup-loop instructions are gone; it now says to wait for task notifications.
- Phase 4 restamp also needs the two new native tests in the doc count tables.

STATUS: COMPLETE
