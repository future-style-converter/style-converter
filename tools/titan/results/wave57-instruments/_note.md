TREE: /private/tmp/claude-501/s/101664060237/scratchpad/w57/trees/L16

# L16 instruments

Four commits on wave57/L16, independent of each other. No cell predicted, none carried (`carriers.json` is `{}`).
All four merged cleanly (`git merge-tree`) with every other wave57/* branch as it stood at the end of this lane.

## U1-dropped-properties (25e108dd)

- Was: the converter's drops were only in `gradle-convert.log`, with no test name.
- Now: `tools/titan/dropped-properties.mjs <run> [--since <run>] [--json out]`: tables A (removed by name),
  B (dropped declaration, whole or in part), C (Generic). Refuses (exit 2) a log that does not line up with its document.
  Test ids come from `split-combined-ir.mjs` `testKeyOf`.
- Opening run: it is a documented step (GATE-TOOLKIT.md section (c), after step 8, tool 17). It is NOT wired into
  `readout.mjs open`, so the pinned read-out records stay as they are.
- Proof: `dropped-properties.test.mjs` 6 tests (5 on a committed excerpt of real log lines and components; 1 local
  corpus check that skips without the run of record). Seen failing: keying a drop by component name (2 fail), removing
  the line-up check (1 fail). Real runs: wave57-open lines up on all 30 sections (A 19 rows, B 3, C 46; nothing new or
  gone against wave56-final).
- Follow-up: a dropped declaration whose value has line breaks was left out of table B. Log entries that span lines are put
  back together, one without an end is refused, and a row key is always one line. Now 7 tests. The reports of wave57-open
  and wave56-final are byte-identical to before (19, 3 and 46 rows): no corpus drop has such a value.
- Limit: a document with keyframes, selectors or media buckets would print extra "Parsed" lines and be refused.
  The corpus has none (10776 lines, 10776 components).

## U2-tidy-ups (ed71a097)

- Done: `UAElementFontRule.headingStandsDown` deleted (no caller); comments corrected in ColorApplier (the old text was
  also wrong: side bands of a non-clipping box now fade with it), SizingApplier and ContentBoxRelativeInflationTest
  (the layout-time percentage band exists), ListMarkerOutsideHangTest (inline-START), the three "wave 54" content-box
  comments, the TODO tag in ComposedRootSeparator.ts, "rule 1" -> "rule 2" in wave54-web-tail/_note.md line 77.
- Proof: comments and one unused method, so there is no behaviour to see fail. Compose focused run (UAElementFontRule*,
  color.*, sizing.*, lists.ListMarkerOutsideHangTest, core.variables.*): 39 classes, 385 tests, 0 failures, 2 skipped.
  web-harness `vitest ComposedRootSeparator`: 14 passed. No Swift changed.
- Left out on purpose:
  - gray column rule without a colour (`MultiColumnApplier.kt`): it changes a picture, and this unit must not.
  - `UAElementFontRuleTest.kt` line 12 still says "the replay on headingStandsDown": L3 rewrites the line directly
    above it, so editing it here would conflict at landing. One-line follow-up after L3 lands.
  - the `UAWidgetsResolve` button-default comment: L12 already replaces it. `FixedHoist.swift` parity note: L15's file.
  - the causes of 57.9 and 57.3 in `docs/BACKLOG.md`: for whoever refills the queue.
  - `PercentContentBoxBandTest` (no measured node) and `PositionedParentRtlOriginTest` (reads source): weak tests,
    not stale text; not done. File splits: not in a wave whose lanes edit those files.

## U3-lane-tools (c4c14a65)

- `tools/titan/lane-tree.sh` (was mktree.sh), `web-probe.sh` (was webprobe.sh), `build-queue.sh` (was heavy.sh); folder
  and branch prefix by `--dir/--prefix` or `TITAN_LANE_DIR/TITAN_LANE_PREFIX`; GATE-TOOLKIT.md section (h).
- Changed against the originals: web-probe runs only in a tree lane-tree marked (in its git dir), exits 1 when a section
  fails (the original exited 0), keeps its logs in the run folder; the queue's lock folder is
  `/tmp/titan-build-queue-<uid>` or `TITAN_QUEUE_DIR`.
- Proof: 9 tests; each guard removed once and its test seen failing (lock, dead owner, gate wait, disk floor, copy
  instead of link, bucket restore, lane mark). Real run: lane-tree made a tree from this one, web-probe scored
  css-lists/counter-001 (web-ref PASS 1); trial tree and branch removed afterwards.
- Follow-up: after a probe killed with SIGKILL the next one overwrote the saved full bucket list with the narrowed one.
  web-probe.sh now restores a leftover `wpt-buckets.json.full` first and says so. Now 10 tests; the new one was seen failing.
  The wave's own webprobe.sh still has this fault.
- That one-test trial used the new default queue folder, not this wave's `w57/lock-web`, so it was not serialised
  against other lanes' probes. The wave's own scripts and the tracked ones do not share locks: do not mix them.
- Not run on Linux (CI runs these tests on ubuntu; `cp -cR` falls back to `cp -R`).

## U4-gradle-input (81db21f6)

- `runtimes/compose/build.gradle.kts` declares `tools/titan/corpus-run-of-record.txt` as a test input; the pointer file's
  comment says so. `runs/` is still not an input.
- Proof: a test in `corpus-run.test.mjs` (seen failing with the line commented out). Gradle, focused Compose tests:
  unchanged = UP-TO-DATE; pointer edited = runs; same edit with the declaration removed = UP-TO-DATE.

## For the closing of the wave

- The tooling suite grew by 16 tests (full `node --test tools/visual/*.test.mjs tools/titan/*.test.mjs`: 3165 tests,
  3104 pass, 0 fail, 61 skipped in this tree, which holds no gate runs). `doc-staleness-check.sh` compares the quoted
  tooling count with the live one: update the quoted numbers once, after all lanes have landed.

STATUS: COMPLETE
