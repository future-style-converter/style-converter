# Campaign backlog — the single source of truth for wave work

This file is what a wave reads before doing anything and updates before
shipping. It replaces session-memory queues: any agent with this file, the
`/wave` skill (`.claude/skills/wave/SKILL.md`), and `docs/STATUS.md` can run
the next wave with zero conversation context. **There is no second queue**:
STATUS's "Open backlog" tables are a record, not a queue — a row that is
open lives here or nowhere (retro A10#11).

**Contract: every wave PR updates this file** — completed items removed,
new deferred/discovered items added with evidence pointers, the
next-wave obligations section refreshed. A wave PR that does not touch
this file is incomplete.

Corpus history and per-wave findings live in `docs/STATUS.md` (one dated
paragraph per wave) and `tools/titan/results/corpus-v*.json` (one snapshot per
wave, `_note` carries the full story). Current: **corpus-v6.24**
(`tools/titan/results/corpus-v6-24.json`). The run of record is
**`wave58-final`**, the closing run of wave 58 (2026-12-26): web 1394/1421, iOS
1374/1410, Android 1363/1410. Against `wave57-final` 39 cells were gained (web
2, iOS 16, Android 21) and 1 was lost
(css-counter-styles/cambodian/css3-counter-styles-158 on Android, item 59.44).
144 cells were measured for the first time (48 pages on three platforms); all of
them pass. There was no opening run: between the code that `wave57-final`
measured and the start of wave 58 only tests and two tool scripts had changed
(`tools/titan/results/wave58-gate/_note.md`). The snapshot before it is
corpus-v6.23 (`tools/titan/results/corpus-v6-23.json`, run `wave57-final`); its
story is in `docs/STATUS.md` and in the snapshot's `_note`.

This revision is the **wave-58 refill**. Wave 58 looked at every picture first:
an audit found 307 causes of wrong pictures, and most of those pictures are on
tests that pass (`tools/titan/results/wave58-audit/groups.json`). 270 planned
repairs in 44 lanes followed (`tools/titan/results/wave58-plan/PLAN.md`; one
note per lane under `tools/titan/results/wave58-*/_note.md`), then the repairs
of a review. Which lane had which finding is in
`tools/titan/results/wave58-plan/lane-map.json`. The numbers 58.x in those files
are those of the old text (`git show 9a5c2210:docs/BACKLOG.md`). The new items
come from the lane notes, from the audit and from the pictures of the closing
run (`tools/titan/results/wave58-gate/final/cell-review.json`).

How to read a cell: `wave58-final css-lists/counter-001.html web P 1` is run,
test, platform, P (passes) or f (fails), score. A **false pass** is a cell that
passes with a wrong picture. It is never counted as a fix.

Labels in older text: "S6-NN" are the corrections of a wave-50 check
(`tools/titan/results/wave50-S6/backlog-corrections.json`); "retro Rn" and
"A<n>#<m>" are the lanes and findings of the 2026-09-04 look back
(`tools/titan/results/retro-2026-09-04/`). "Obligation 0(x)" and "obligation
#N" mean the obligations section as it stood before the wave-56 refill (`git show
92d7f55f:docs/BACKLOG.md`, the last text on dev before wave 56). The rules in
it that still hold are under
"Rules kept from the old obligations" in Operational recipes.

---

## Standing constraints (never violated, never re-proposed)

- **Never push the branch `claude/jovial-shockley-b4adce`** (the attic —
  contains AiLogs with token-like strings). Recycled worktrees silently
  spawn on it: always `git checkout -f -B campaign/applier-campaign
  neworigin/dev` and verify the tip before any work.
- **Ring-fence**: the WPT test `filter-effects/backdrop-filter-basic-blur`
  belongs to an external session. No test-specific code, ever. Generic
  mechanisms that incidentally move it are reported plainly in the wave
  PR (precedent: waves 46, 47) — never carved out by name.
- **No dev→main promotion** — explicitly declined by the owner; do not
  re-propose. Same for device-visual CI ("Skip #3").
- `gh` default repo resolves to an ARCHIVED legacy repo — every gh command
  needs `-R future-style-converter/style-converter`.
- Squash-merge wave PRs to `dev`; verify `state == MERGED` **before**
  resyncing (violated three times historically).
- Skeptic lanes must produce **executed repros** — a skeptic that only
  reads code has failed.
- A new check must be **proven able to fail** (mutation/negative test)
  before it is trusted.
- **Never prune the corpus run of record, and no test names a gate run of
  its own.** `tools/titan/corpus-run-of-record.txt` holds the one run id the
  local-only corpus tests read (`tools/titan/corpus-run.mjs`, `CorpusRun.kt`,
  `CorpusRun.swift`); `tools/titan/corpus-run.test.mjs` fails when a test
  spells a `runs/<id>` of its own, and when the named run is missing from a
  machine that still carries other runs. A document a pin needs on every
  checkout is VENDORED (`tools/titan/fixtures/README.md`), never read from
  `tools/titan/runs/`. The 2026-11-17 disk cleanup kept "current + previous
  gate" and removed the four runs eleven tests were keyed to: three failed,
  eight skipped, and a twelfth (web-harness, keyed to `wave19-final` behind an
  early `return`) had been reporting a vacuous PASS for months
  (`tools/titan/results/wave56-corpus-run/_note.md`). The pointer moves at
  ship time, to the closing gate's run id, with the corpus tests re-run.
- **Never commit `node_modules` in any form.** PR #126 accidentally
  committed it as an absolute symlink into a sibling worktree, which
  silently served THAT tree's web runtime to every vite capture (wave-48
  W5's GATE-CRITICAL find). Wave 48 removed the tracked entry and
  tightened `.gitignore` (`node_modules`, no trailing slash — the slash
  form only matches directories, which is how the symlink slipped past).
- **Suite runs on a shared mid-wave tree are single-writer**: concurrent
  gradle daemons produced spurious AGP jar-scan failures during wave-48
  skeptics and again during the retro fix lanes. Fix/skeptic lanes run
  focused tests only; the orchestrator runs ONE sequential full sweep
  afterwards — and that sweep INCLUDES the harness suites
  (`:app:testDebugUnitTest` in apps/android-harness, `npm -w
  apps/web-harness run test`): they pin the wave-45 em-margin ladder, the
  wave-40 flow-root rule and the wave-49 root-clip web rule, and were
  outside every documented sweep until the retro (A8#4;
  `doc-staleness-check.sh` now derives both counts).
- **A device A/B that claims to EXCLUDE a code change records the installed
  `base.apk` sha1 against the APK it built** (`adb shell pm path <app>` →
  `adb pull` → `shasum -a 1`, compared with
  `apps/android-harness/app/build/outputs/apk/debug/app-debug.apk`), per run,
  in the committed record — and the iOS twin hashes the installed `.app`
  container. The wave-50 lost-cells bisection recorded scores only; two of
  its four runs contradicted the code, and the mechanism it "excluded"
  (retro R2's percent clamp) was the cause (queue 0(z), wave 51). A run
  without that hash is a score, not evidence.
- **Evidence pointers in this file are repo paths or gate cells — never a
  session scratchpad.** The wave-49 refill pointed obligation #3 and queue
  0(a) at a session-scratchpad `wave49-i1/handverdicts.json` and
  `seam-A1-1.patch`; both were gone with the session before the next wave
  opened, and the campaign's "biggest known problem" lost its per-cell
  evidence (A10#0, A2#1). Grepping this file for the word scratchpad
  followed by a slash must return nothing at every ship. A pointer is one
  of: a tracked path; a
  gate cell written as `<run-id> <section>/<test> <platform> <verdict>
  <score>` (e.g. `wave49-final css-lists/counter-list-item android f
  0.7407`), which the snapshot's `reproduce` recipe regenerates; or a
  `tools/titan/results/corpus-v*.json` field. **Any lane artifact a later
  wave must act on — hand verdicts, classifications, deferred patches,
  census lists — is COMMITTED under `tools/titan/results/<wave>-<lane>/`**
  (precedent: `wave37-W5-decisions.json`, `wave38-N7-native-tails.json`;
  the retro's own artifacts land under `tools/titan/results/retro-2026-09-04/`).
  `_diag*` dirs, "the PR body" and "briefs on file" are not pointers.
- **A "zero lost" / "zero regressions" claim is derived from the per-cell
  diff of two run dirs** (the wave-48/49 method), never from totals or
  per-section pass counts. A1#1 found four waves (24, 36, 37, 39) whose own
  snapshots show per-section drops under a "zero regressions" note.
- **The scorer of record for lost/gained is `tools/titan/score-gate.mjs`**
  (wave 50; validated on history — it reproduces corpus-v6.15's +32 / 0
  from `wave48-final` → `wave49-final` exactly). It is the per-cell diff
  above, made code, and it prints five disjoint lists. **A cell whose
  `scoreExcluded` stamp was REMOVED between the two runs is NEWLY MEASURED,
  never lost**: it was absent from the old denominator and lands in the new
  one, usually as a fail. Wave 50 has two of them by construction
  (`css-counter-styles/counter-suffix` iOS + Android, unexcluded by retro
  R13), and a gate that lets them reach a "zero lost" sentence has reported
  a regression that did not happen.
- **A builder lane's blast radius is re-derived by a skeptic with its OWN
  census before it is believed.** Wave 50: B2's hunk-1 blast radius was
  reported as 9 tests and measured at **22 tests / 23 components** (S3's
  probe through the renderer's real inheritance merge — B2's script
  approximated "vertical writing mode" as "this document mentions one
  anywhere"); B7's `ua-hr` flip claim was "+3 cells" and measured at **+1
  web certain, +2 natives CONDITIONAL** on the baked rule painting (S7
  scored the full frame where B7 had scored only the gradient bands); B7's
  `table-duplicate-text` "+6" was **0 of its own** — byte-for-byte subsumed
  by B4's autoclose (S2 re-extracted all 2870 fixtures both ways and found
  0 changed). A lane's own census under-reporting its radius is the
  dangerous direction, and all three failures were in it.
- **Every "PASSES on all three" headline gets a PNG check** against the
  frozen ref before it is written (A1#0: wave 48's headline mechanism
  `background-image-006` is a red-square degenerate pass on both natives).
  ~35% of PASS cells are visibly wrong renders — a score is not a look.
- **The fixture net runs at every gate**: `BASELINE=1 ./test-all.sh
  --gate-set` iterates `tools/visual/gate-fixtures.txt` (retro R8a, A12#3),
  never `visual-test.json` alone — 6 of the 29 ledger lines at audit time
  (6 of the 10 lines now: the `composition-test.json` four and the two
  `filter-sepia-amounts.json` lines, the Sepia pair, deleted by the retro and
  put back in wave 50 — see obligation #7 and item 59.38) and all 5
  `_expect.waive` blocks lived in fixtures nothing ran, so exit 5 could never
  reach them. The net works: wave 50's iOS overflow-clip fix (queue 6(d)) made the
  `radius-overflow-transform.json` `ROT_SelfRotate_ClippedChild` iOS waiver
  stale and it was DELETED in the same wave, with the three in
  `nested-transforms.json` — 1 waive block remains, in
  `filter-sepia-amounts.json`.
- **The snapshot's `artifact` and `reproduce --run-id` MUST equal the gate
  run-id.** corpus-v6-15.json SAID `wave48-final` for the wave-49 gate
  (A2#0, A1#4 — copy-forward error; following it would have re-run INTO
  the wave-48 dir); retro R11 corrected both fields to `wave49-final`
  (verified in this tree 2026-09-05). Phase 6 of the wave skill checks it.
- **Every "landed by Rn" / "not fixed" / "delivered" sentence in this file
  is re-checked against the FINAL tree at ship time, and every `path:LINE`
  pointer is re-resolved (or cited by symbol).** The retro's own BACKLOG
  refill (R12) verified its claims against a tree that concurrent lanes
  and the integrator then moved: at the round-2 skeptic pass (S6,
  2026-09-05) six landed/not-landed facts were stale (the v6-15 snapshot
  fields, two "red tests" already green, the 29-line ledger figures, an
  iOS twin file that had landed, a seam patch already applied, a counter
  already deleted) and 12 file:line pointers had drifted. Lane-time
  verification is necessary, not sufficient — the ship step (wave skill
  Phase 6 §4) re-runs the sweep on the tree that is actually committed,
  and a path-existence check (the Phase-3 S1 pointer audit resolves every
  backticked repo path against the tree; it strips `:LINE`) only proves
  the FILE exists, not the line — the line is confirmed by reading it.
- **Calibration runs (instrument change, same captures) carry a
  capture-hash check**: sha1 every capture PNG against the previous gate;
  identical bytes → an instrument-only flip, different bytes → a render
  change that must be adjudicated. corpus-v6-13-cal called three Android
  flips "pure instrument" when one (clip-path-blending-offset, 5b7657c1 →
  b1456a34) was PR #126's BlendModeApplier change (A1#2).

- **A ledger line is re-measured against a LIVE capture, never against two
  committed PNGs** (wave 50, the Sepia_Translucent lesson): the retro
  (R13) deleted both `filter-sepia-amounts.json / Sepia_Translucent.png`
  lines because the committed iOS and web baselines scored 0.9979 / 0.9986
  against each other — but the committed iOS PNG (#126, 2026-08-29) never
  matched what iOS renders (the 2026-08-28 ledger text had already
  recorded the live (95,117,129) against the spec's (90,92,95)), and the
  wave-50 device gate measured that same divergence live as exit 4. A
  baseline can be wrong; the ledger's `observed` block must come from a
  capture the gate made (`observedFrom` names the run), and a "now passing"
  verdict that did not come from a live gate is not a deletion warrant.
- **Capture and gate scripts must never stop a process this checkout did
  not start** (wave 52) — a rule, not yet a fact: a port is freed only of a
  vite dev server whose working directory is inside this checkout
  (`tools/visual/web-port-guard.sh`, commit 308d11f0); emulators only by the
  pids `provision-devices.sh` recorded and test browsers only when their
  working directory is inside this checkout (`tools/titan/own-processes.sh`,
  commit 20acb531). A foreign process is named on stderr and left running;
  it counts toward the quiet-host load / memory check, which refuses the
  gate when either crosses its threshold; it is never cleared by a
  host-wide kill. (Two host-wide stops still violate it in the gate path —
  `./gradlew --stop` and the adb-timeout `pkill -9 -x adb`; Known-broken —
  and `provision-devices.sh --restart-fleet`, operator-requested only, still
  pkills every qemu-system.)
- **Nothing a running gate executes or builds from is edited** — no runtime,
  harness, extractor or tool file, no `tools/titan/runs/` content — while a
  gate (or a device A/B) runs on this host. A fix found mid-gate is prepared
  as a patch file and applied when the device is idle (wave 52; Operational
  recipes).
- **A lost cell outside the list pre-registered before the closing gate
  stops the ship** until its cause is found in the picture AND the wire
  document — never ledgered, never excused by a re-run. Wave 52's five
  (`tools/titan/results/wave52-gate/adjudication.txt`) were two older
  defects, fixed at the root in aaf676c5 (queue 1(e), 2(f)).

## Next-wave obligations (wave 59 opens with these)

0. **First decide whether an opening device run is needed.** The closing run
   `wave58-final` measured the code of da9ea7f36; its second launch (css-contain
   only) ran on a8848b0e7, with the same apps installed. Wave 59 opens from the
   squash commit of wave 58 on dev. Compare the two with
   `git diff --stat a8848b0e7 <squash commit>`; the branch `campaign/wave58`
   must still exist for this, so do not delete it before. From da9ea7f36 to
   a8848b0e7 only docs, a gate record, `apps/web-harness/vite.config.ts` and
   four scripts and one test for the file watcher changed. The commit after it
   (861bcc3c3) adds the record of the closing run, the snapshot
   `tools/titan/results/corpus-v6-24.json`, the run pointer
   `tools/titan/corpus-run-of-record.txt`, the new ledger dates, docs
   (`CLAUDE.md`, `README.md`, `docs/STATUS.md`), tests (three Compose test
   files, one Swift test file, two tool tests) and a change in
   `tools/titan/dropped-properties.mjs`, which only reads a finished run. A last
   commit changes `tools/titan/phrase-styles.mjs`, a helper of the extractor: it
   repeats the removal of style and script elements until nothing changes. On all
   47235 WPT pages the second pass removes nothing, so no document changes. All
   of this falls under the skip rule below.
   Skip the run when only docs, tests, gate records and tools that take no part
   in a capture, an extraction or a score differ, and name the files in
   `tools/titan/results/wave59-gate/_note.md`. Wave 58 skipped its opening run
   by this rule. If a runtime, the converter, `tools/titan/extract-fixture.mjs`
   or one of its helpers, a capture script or a scoring rule differs, or if a
   browser, compiler or library was upgraded since, run it:
   Run `tools/titan/gate-driver.sh wave59-open` on a quiet host, in two
   launches: first `--skip-fixture-net`; then
   `rm -f /tmp/titan-device-pool/provisioned-*` and `--skip-corpus`. Give each
   launch `timeout: 7200000`. Boot the seed simulator first and let the load
   settle; do not start right after a test suite. Check `sysctl vm.swapusage` as
   well as the load. Never `--force`.
   After each launch read the installed build:
   `bash tools/titan/build-hash.sh "wave59-open corpus launch (opening gate, launch 1)" --out tools/titan/results/wave59-gate/build-hashes.txt`.
   Score it with
   `node tools/titan/score-gate.mjs wave58-final wave59-open --movers 0 --watch tools/titan/results/wave58-plan/watchlist.txt`,
   and check byte identity with
   `node tools/titan/control-check.mjs wave58-final wave59-open --no-plan`.
   Both, with the watchlist check, run in one command once
   `tools/titan/results/wave59-gate/readout.json` exists (copy wave 57's,
   `tools/titan/results/wave57-gate/readout.json`; `open`: prev `wave58-final`,
   cur `wave59-open`, band `0.005`, watch
   `tools/titan/results/wave58-plan/watchlist.txt`):
   `node tools/titan/readout.mjs open --data tools/titan/results/wave59-gate/readout.json --no-plan`.
   Then list what the converter threw away:
   `node tools/titan/dropped-properties.mjs wave59-open --since wave58-final`.
   Expected: **0 gained, 0 lost, 0 moved (at any difference), 0 newly measured,
   0 no longer measured**, every picture and every wire document byte-identical,
   and the fixture net exits 0. One exception: after an upgrade of a browser,
   compiler or library byte identity is only a guess for that platform. Wave 56
   opened that way: 0 gained and 0 lost, but 28 scores moved by 0.005 or more,
   none across the pass line (`tools/titan/results/wave56-gate/_note.md`).
   Explain each change before any lane starts.
   (a) **Check which builds were measured.** Compare the launch block of
   `wave59-open` with the block `wave58-final corpus launch (launch 1)` in
   `tools/titan/results/wave58-gate/build-hashes.txt`: android apk
   `963802294afc`, iOS app `8b2afe88a073`, asset `05118ad1`; the block of launch
   2 has the same builds. "Built equals installed" on both platforms is the
   check that counts. Compare a digest with this block only when the `asset`
   lines are equal; both apps embed the last document that `test-all.sh` copied
   in. An Android package can differ although the code is the same; then the
   pictures decide. Blocks of the fixture-net launch are not a base.
   (b) **Passes that are never written as fixes.** Gained in wave 58 with a
   wrong picture, settled by two readers:
   `wave58-final css-anchor-position/anchor-position-multicol-nested-001.html android P 0.9956`
   (red strips; item 59.24, iOS the same);
   `wave58-final css-counter-styles/counter-style-at-rule/name-case-sensitivity.html ios P 0.9544`
   and
   `wave58-final css-counter-styles/counter-style-at-rule/name-case-sensitivity.html android P 0.9605`
   (item 59.10);
   `wave58-final css-writing-modes/direction-upright-002.html web P 0.9519`
   (item 59.16);
   `wave58-final filter-effects/backdrop-filter-border-radius-change.html ios P 0.9853`
   and
   `wave58-final filter-effects/backdrop-filter-border-radius-change.html android P 0.9865`
   (item 59.26). Older ones that are left:
   `wave58-final css-break/block-end-aligned-abspos-with-overflow.html ios P 0.9662`
   (item 59.24);
   `wave58-final css-images/gradient/gradient-none-interpolation.html ios P 0.9943`
   and
   `wave58-final css-images/gradient/gradient-none-interpolation.html android P 0.996`
   (item 59.57). Every item below that says "passing cell with a wrong picture"
   names more. Read a picture before you quote it.
   (c) **Only if the wave uses geometry probes again:** first close the seven
   named holes MF1 to MF7 and the 2 px floor
   (`tools/titan/results/wave55-plan/ship-notes.md` section 1). Waves 56, 57 and
   58 used no geometry probes. Two readers looked at the pictures instead.
   (d) **After every probe decision, rebuild the plan and its readers.** This is
   a standing recipe, see "Rules kept from the old obligations".
1. **Rank the failing tests before the lanes are chosen.** The two-wave test of
   the target picker is over; its verdict is **keep the order**
   (`tools/titan/results/wave56-plan/target-picker-won.json`,
   `tools/titan/results/wave57-plan/target-picker-won.json`; do not edit them).
   Run
   `node tools/titan/target-picker.mjs rank <run> --tried tools/titan/target-picker-tried.tsv --json <plan>/target-picker-rank.json`,
   with `<plan>` = `tools/titan/results/wave59-plan` and `<run>` =
   `wave59-open`, or `wave58-final` when the opening run is skipped, and use its
   order next to this queue. The picker sees failing cells only; the larger part
   of this queue is wrong pictures that pass.
   `tools/titan/target-picker-tried.tsv` holds wave 58's rows: its one missed
   forecast
   (`wave58-final CSS2/abspos/between-float-and-text.html android f 0.9541`)
   and the failing cells recorded as walls (parts D and E below).
   Every wave adds its own at ship. The columns are in
   `tools/titan/results/target-picker/README.md`, "Applied". Never edit the
   frozen `tried-v1.tsv`, and do not tune the picker.
2. **At ship, move the run the corpus tests read.** Put the closing run's name
   in `tools/titan/corpus-run-of-record.txt`, add its counts to `FULL_BANNERS`
   in `tools/titan/red-square-census.test.mjs`, and run the corpus tests of all
   three suites. Gradle re-runs the Compose tests when the pointer changes
   (since 66f4a287); `--rerun-tasks` is needed only after a run folder was
   filled again under the same name. Both name `wave58-final` now.
3. **Write a known loss into the plan before the closing run.** Rule R1 of
   `tools/titan/adjudicate.mjs` (no lost cell) failed in wave 58 on a loss that
   the trial pictures had shown and that was accepted. Put such a cell and its
   reason into the expectations of the plan before the run starts; afterwards it
   is only an excuse.
4. **The ten ledger lines are item 59.38.** They were measured again and run to
   2027-02-28. Do not renew them a second time without a repair.

## Decided, and still unstarted

This gets its own PR because it moves every committed web baseline that has
such a child. It is not folded into a rendering wave. ((A), label chrome, and
(C), ledger owners, are done: waves 51 and 50.)

- **(B) Drop the web harness's `width: fit-content` start value for flex and
  grid items whose cross axis is `auto`.** The code is the
  `...(aspectRatioInlineUnconstrained ? {} : { width: 'fit-content' })`
  expression in `apps/web-harness/src/sdui/ComponentRenderer.tsx`. It is
  already skipped for `aspect-ratio` and under `WPT_MODE`. Children without a
  width in a COLUMN flex container should stretch (css-flexbox-1 section 9.4
  step 11). iOS and Compose do so; web draws them as wide as their content.
  Three rows in `fixtures/fidelity/trees/flex-column.json`,
  `fixtures/fidelity/trees/nested-3level.json` and
  `fixtures/fidelity/trees/mixed-direction.json` show it. No failing corpus
  cell does. Re-pin the three trees with the change.

## Ranked queue for wave 59

These items come from the lane notes of wave 58, its audit of 307 findings, and
what is left of the queue for wave 58, one item per cause. Several lanes often
reported the same cause; "Merged" names every number that went into an item
(A1.4 and the like are findings of the audit, in
`tools/titan/results/wave58-audit/groups.json`).

P, f and the scores behind the pages are those of `wave58-final`. Other scores
in the text come from lane pictures and say so. A number of pixels comes from
the lane note named under "Evidence". The counts of cells are upper limits: a
fix often has to meet another fault on the same page. Unless a line says "not
traced", the cause was read in the code. "Read, not run" means that nobody tried
the fix. "Both natives" means iOS and Android. All 110 failing cells of the
closing run have an item.

Order: small repairs with a known cause, larger themes by the number of pages,
what is not traced, walls, then faults that are not ours.

### A. Small, cause known

59.1. **Style containment does not scope counters** (3 passing cells with a
wrong picture)
- Wrong: the text shows 25 where a contained box must not change the counter
  outside it.
- Pages: `wave58-final css-contain/contain-content-011.html web P 0.9873`,
  `wave58-final css-contain/contain-content-011.html ios P 0.9854`,
  `wave58-final css-contain/contain-content-011.html android P 0.9849`.
- Cause: `walk()` in `tools/titan/counter-bake.mjs` lets a `counter-increment`
  below `contain: style`, `content` or `strict` change the outer counter. The
  quote bake already obeys the rule (`declaresStyleContainment` in
  `tools/titan/generated-content-bake.mjs`).
- Fix: when `declaresStyleContainment` answers yes, an increment or a set below
  that box makes a new counter at the box. Saving and restoring the values
  around the subtree was tried on a temporary copy by the audit and gave the
  right number.
- Tried: nothing in wave 58; no lane took it. Risk: low, one page.
- Merged: A4.4; old 58.37 ("Older ones").
- Evidence: `tools/titan/results/wave58-audit/groups.json`.

59.2. **A closed `<details>` shows its content and no triangle** (4 passing
cells with a wrong picture)
- Wrong: all the content is drawn, as if the box were open.
- Pages:
  `wave58-final css-display/display-contents-details-001.html ios P 0.9849`,
  `wave58-final css-display/display-contents-details-001.html android P 0.9851`;
  `wave58-final css-ui/appearance-auto-details-list-item.html ios P 0.9673`,
  `wave58-final css-ui/appearance-auto-details-list-item.html android P 0.9675`.
- Cause: the open or closed state is not on the wire. Chrome hides the content
  of a closed `<details>` and shows its first `<summary>` child, or a default
  one when the summary is not a direct child.
- Fix: in `tools/titan/extract-fixture.mjs`, emit only the summary of a closed
  `<details>`, with its triangle; "Details" when it has none of its own. Read,
  not run. Web is right today and must stay so.
- Tried: nothing; the web half of the second page was built (its summary text).
  Risk: low.
- Merged: A5.11, A13.23; old 58.20 (last bullet).
- Evidence: `tools/titan/results/wave58-audit/groups.json`,
  `tools/titan/results/wave58-web/_note.md`.

59.3. **Page text is closed too early behind an unclosed `<div>`** (3 passing
cells with a wrong picture)
- Wrong: the word stands at the left edge; an empty centred box stands beside
  it.
- Pages:
  `wave58-final css-text/boundary-shaping/boundary-shaping-010.html web P 0.97`,
  `wave58-final css-text/boundary-shaping/boundary-shaping-010.html ios P 0.9706`,
  `wave58-final css-text/boundary-shaping/boundary-shaping-010.html android P 0.9684`.
- Cause: `tools/titan/extract-fixture.mjs` ends the unclosed `<div dir=rtl>` at
  once. `extract.log` says "element count: static 2 vs browser 1".
- Fix: let an unclosed block run to the end of its parent. `endTagIsTheChilds`
  in `tools/titan/unclosed-tags.mjs` does this for an element with fewer end
  tags than start tags; it does not reach this shape.
- Tried: that rule was built for text-decoration-propagation-04 and changed only
  that page. Risk: low; extract all pages again and compare.
- Merged: A12.17; old 58.20.
- Evidence: `tools/titan/results/wave58-audit/groups.json`,
  `tools/titan/results/wave58-underlines/_note.md`.

59.4. **View-transition groups are stacked in document order** (6 passing cells
with a wrong picture)
- Wrong: a yellow box lies over the green one, and a yellow strip shows that the
  reference does not have.
- Pages:
  `wave58-final css-view-transitions/css-tags-paint-order.html web P 0.9791`,
  `wave58-final css-view-transitions/css-tags-paint-order.html ios P 0.9791`,
  `wave58-final css-view-transitions/css-tags-paint-order.html android P 0.9791`;
  `wave58-final css-view-transitions/css-tags-paint-order-with-entry.html web P 0.9791`,
  `wave58-final css-view-transitions/css-tags-paint-order-with-entry.html ios P 0.9791`,
  `wave58-final css-view-transitions/css-tags-paint-order-with-entry.html android P 0.9791`.
- Cause, two parts. (1) `planViewTransitionBake` in
  `tools/titan/view-transition-bake.mjs` sorts the groups by `documentIndex`;
  the spec sorts them by paint order. (2) `tools/titan/capture-browser-ref.mjs`
  gives `html` a white background, so in the reference the pink body covers the
  box with a negative `z-index`.
- Fix: (1) read the order from the browser, as `readGroupNames` in
  `tools/titan/vt-auto-names.mjs` does today for `auto` names only. (2) is a
  decision about the reference, see item 59.50.
- Tried: nothing. Risk: low for (1); score all view-transition pages again.
- Merged: A15.3; old 58.37 ("Older ones").
- Evidence: `tools/titan/results/wave58-audit/groups.json`.

59.5. **An empty inline-block does not make its line taller** (2 passing cells
with a wrong picture)
- Wrong: the 50 px box stands apart from the text; the line keeps its 16 px.
- Pages:
  `wave58-final css-lists/content-property/marker-text-matches-armenian.html ios P 0.9752`,
  `wave58-final css-lists/content-property/marker-text-matches-armenian.html android P 0.9756`.
- Cause: the arm for empty members in `InlineRunFold` (Compose) and in its
  SwiftUI twin does not take `Display`, `Width` and `Height`, so the fold gives
  up (CSS 2.1, 10.8).
- Fix: take an empty, unpainted inline-block with px sizes as a member; it adds
  its width and lifts the baseline to the larger of 16 and its height. The
  marker inside the line must move with it. Read, not run.
- Tried: nothing. Risk: low.
- Merged: A7.8.
- Evidence: `tools/titan/results/wave58-audit/groups.json`.

59.6. **`translate()` in percent is held back under a backdrop filter** (2
passing cells with a wrong picture)
- Wrong: the box is not centred. In the closing run Android shows no blur at the
  right edge, and on iOS the blur runs into the blue on both sides.
- Pages:
  `wave58-final filter-effects/backdrop-filter-image-size-filter-size-mismatch.html ios P 0.984`,
  `wave58-final filter-effects/backdrop-filter-image-size-filter-size-mismatch.html android P 0.9841`.
- Cause: `TranslatePercent` skips a box with a backdrop filter on both natives,
  because `BackdropSampleGeometry` crops from the capture canvas and not from
  the page.
- Fix: correct the crop first, then lift the hold.
- Tried: lifting the hold alone, in wave 57: the score fell from .984 to .9732
  in the iOS replay. Not touched in wave 58. Do it with item 59.7; both need the
  same geometry.
- Merged: A16.9; old 58.39 (second bullet).
- Evidence: `tools/titan/results/wave58-audit/groups.json`.

59.7. **The backdrop of a rotated box is read from an upright rectangle** (2
passing cells with a wrong picture)
- Wrong: iOS turns the picture behind the box with the box; Android paints black
  only. Chrome changes the colours of what is behind and turns nothing. The
  closing run shows both unchanged.
- Pages:
  `wave58-final filter-effects/backdrop-filter-transform.html ios P 0.9676`,
  `wave58-final filter-effects/backdrop-filter-transform.html android P 0.9609`.
- Cause: `backplate` in `BackdropApplier.swift` and `backdropFilterTwoPass` in
  `BackdropModifier.kt` crop the bounding box and know nothing of the transform.
  The comment in the Compose file says so.
- Fix: draw the filtered page picture through the inverse of the box transform
  and clip it to the box. 8 pages have a backdrop together with a transform or a
  zoom.
- Tried: nothing; the 3D lane had it on its list and left it for lack of time.
  Risk: medium for those 8 pages.
- Merged: A16.7.
- Evidence: `tools/titan/results/wave58-3d/_note.md`,
  `tools/titan/results/wave58-audit/groups.json`.

59.8. **iOS looks up the rest of a hyphenated word as a new word** (1 passing
cell with a wrong picture)
- Wrong: the closing run breaks "tati/on" and "atio/n" where Chrome breaks
  "ta/tion" and leaves "ation" whole.
- Pages:
  `wave58-final css-text/hyphens/hyphenate-character-002.html ios P 0.9771`.
- Cause: `split()` in `GreedyLineBreaker.swift` asks the dictionary for the
  remaining piece ("tation"), which has no point; the whole word has four.
- Fix: keep the points of the whole word and move them into the tail, as
  `WordBreakOpportunities.tail` does for soft hyphens. Points checked on this
  Mac by the audit; the change was not run.
- Tried: nothing. Risk: low; score all css-text/hyphens pages. The Android and
  the web half of this page are item 59.45.
- Merged: A12.5; old 58.37 ("Three hyphen dictionaries", iOS half).
- Evidence: `tools/titan/results/wave58-audit/groups.json`,
  `tools/titan/results/wave58-gate/final/cell-review.json` (key `iosRead`).

59.9. **iOS: a list item with a hanging marker is as narrow as its text** (1
passing cell with a wrong picture)
- Wrong: the background ends after the text and not at the page edge (the same
  in the closing run).
- Pages: `wave58-final css-cascade/scope-pseudo-element.html ios P 0.9958`.
- Cause: `wptChildFillWidth` gets nothing for a marker row, so the item takes
  the width of its content.
- Fix, one line in `ComponentRenderer.swift`: do not count a row whose marker
  hangs outside as a marker row for this question. The generated-boxes lane
  wrote the line down and did not run it. Then draw all pages with the Mac
  replay; every list is in reach.
- Risk: medium for its reach, small in code.
- Merged: generated-boxes, lists-text.
- Evidence: `tools/titan/results/wave58-generated-boxes/_note.md`,
  `tools/titan/results/wave58-lists-text/_note.md`.

59.10. **List markers: digits of one width, and the gap after an inside marker**
(11 passing cells with a wrong picture)
- Digits. Since wave 58 every native marker has digits of one width, as Chrome's
  own rule for `::marker` says (`ListMarkerTextStyle.kt`,
  `ListMarkerDigits.swift`). On these pages Chrome's reference and our web draw
  narrow digits, so a "1" makes the native marker up to 4 px too wide:
  `wave58-final css-counter-styles/cssom/cssom-negative-setter.html ios P 0.9963`,
  `wave58-final css-counter-styles/cssom/cssom-negative-setter.html android P 0.9952`;
  `wave58-final css-counter-styles/cssom/cssom-negative-setter-invalid.html ios P 0.9963`,
  `wave58-final css-counter-styles/cssom/cssom-negative-setter-invalid.html android P 0.9952`;
  `wave58-final css-counter-styles/cssom/cssom-pad-setter.html ios P 0.9978`,
  `wave58-final css-counter-styles/cssom/cssom-pad-setter.html android P 0.9968`;
  `wave58-final css-counter-styles/cssom/cssom-pad-setter-invalid.html ios P 0.9978`,
  `wave58-final css-counter-styles/cssom/cssom-pad-setter-invalid.html android P 0.9968`.
  The prefix-suffix pair has letters and no digits; it is right within 1 px
  (`wave58-final css-counter-styles/cssom/cssom-prefix-suffix-setter.html ios P 0.9995`,
  `wave58-final css-counter-styles/cssom/cssom-prefix-suffix-setter.html android P 0.9987`,
  the same for -invalid).
- Why web is narrow there, read in the documents and the code: these list items
  name a counter style of the page (`ListStyleType` "foo"), are `inside`, are
  empty and carry the baked text (`meta.markerText` "(3)."). For exactly that
  shape `bakedMarkerPlan` in
  `runtimes/web/src/engine/lists/ListStyleTypeApplier.ts` writes the marker as
  plain text in front of the item (`list-style-type: none`, `inlineMarkerText`)
  and not as a real `::marker`. Plain text has narrow digits. The rule was made
  because the reference pages spell the marker out as plain text,
  `<div>(3).</div>`.
- The same rule makes web wrong where the reference is a real list: in
  `wave58-final css-counter-styles/counter-style-at-rule/name-case-sensitivity.html web P 0.9928`
  the second line ("001." and "1.") is narrower than Chrome's. So the native
  rule is the browser's, and web follows the plain-text references.
- Do not mix this up with
  css-lists/content-property/marker-text-matches-decimal, -leading-zero and
  css-counter-styles/counter-style-at-rule/descriptor-suffix: there our web
  draws the wide digits too and only the reference is plain text (item 59.52).
- Decide one rule for all three. Correct CSS is wide digits everywhere; web then
  loses a little on the plain-text pages (measured in wave 52 on armenian-008:
  .947 with the real marker, because a row wraps earlier). Do not give the
  natives narrow digits only to match these references.
- Gap.
  `wave58-final css-counter-styles/counter-style-at-rule/name-case-sensitivity.html ios P 0.9544`
  and
  `wave58-final css-counter-styles/counter-style-at-rule/name-case-sensitivity.html android P 0.9605`
  pass now with a wrong picture: the 14 floats stand on two lines, but a space
  is left after each marker of an empty item ("‣. 1." for "‣.1."), so the last
  "あ、" goes to line two. On iOS the counter texts of that page also sit about 2
  px low. Chrome leaves no room at the end of an item that holds only its
  marker. Where the natives add it is not traced.
- Left of old A4.3 (the markers with `、` are repaired: the text wraps under the
  marker, seen on 202): a decimal marker (`1.`) inside a text that wraps still
  keeps the second line behind the marker on both natives, no page fails by it;
  the rows of long lists drift a few pixels off Chrome's on Android;
  css-counter-styles/arabic-indic/css3-counter-styles-102 on Android has every
  row 1 px low and is not traced (not scored there).
- Merged: A4.3 (rest); old 58.17 (name-case-sensitivity), 58.37
  ("Second line after an inside marker"); lists-text, markers, floats.
- Evidence: `tools/titan/results/wave58-lists-text/_note.md`,
  `tools/titan/results/wave58-floats/_note.md`,
  `tools/titan/results/wave58-android-regressions/_note.md`,
  `tools/titan/results/wave58-gate/final/cell-review.json`.

59.11. **A grid in a balanced column container is not split between its rows**
(2 failing cells)
- Wrong: the whole grid stands in the first column.
- Pages: `wave58-final css-multicol/balance-grid-container.html ios f 0.8845`,
  `wave58-final css-multicol/balance-grid-container.html android f 0.8854`.
- Cause: neither column folder has a path for a grid.
- Fix: a patch exists,
  `tools/titan/results/wave58-column-rows/U4-grid-rows.patch`. It makes one grid
  per row and shares the rows over the columns.
- Tried: built and dropped. iOS 7560 -> 5956 pixels unlike the reference, rows
  and tracks where Chrome has them. Android 7260 -> 6576; its `fr` tracks shrank
  to their text. The patch holds the repair (`minWidth` in
  `MulticolGridRows.Render`), but nobody has seen its picture. The cells stay
  under the line with it (about .933 and .941 in the lane), because the font
  wraps "Relevant Countries" elsewhere: an honest picture, no pass.
- Merged: A9.26; old 58.34 (first half).
- Evidence: `tools/titan/results/wave58-column-rows/_note.md`.

59.12. **`repeat(auto-fill, 90px)` is dropped by the natives** (2 passing cells
with a wrong picture)
- Wrong: the grid has one column as wide as its content.
- Pages:
  `wave58-final css-values/calc-size/calc-size-grid-repeat.html ios P 0.9751`,
  `wave58-final css-values/calc-size/calc-size-grid-repeat.html android P 0.9743`.
- Cause: iOS reads a number of repetitions only (`GridExtractor.swift`); Android
  keeps the repeat and does not take the fixed track as its size. The page also
  needs a `calc-size()` maximum width.
- Fix: expand the repeat in `GridRenderer.kt` and `CSSGridLayout.swift`; without
  a width it counts as at least one repetition. Log a repeat of several tracks
  (iOS reads the first only).
- Tried: web is built and exact. Two native edits were made and removed after
  the check, because no picture moved. Risk: low, one page.
- Merged: A14.7; converter, ios-text-calc.
- Evidence: `tools/titan/results/wave58-converter/_note.md`,
  `tools/titan/results/wave58-ios-text-calc/_note.md`.

59.13. **The bordered word in a clamped text: no top and bottom border, and 4 to
5 px too high on Android** (6 passing cells with a wrong picture)
- Wrong: the box around "Line 3" has only its left and right side on both
  natives; on Android the word also stands too high.
- Pages:
  `wave58-final css-overflow/line-clamp/block-ellipsis-004.html ios P 0.9886`,
  `wave58-final css-overflow/line-clamp/block-ellipsis-004.html android P 0.9819`;
  `wave58-final css-overflow/line-clamp/block-ellipsis-005.html ios P 0.9884`,
  `wave58-final css-overflow/line-clamp/block-ellipsis-005.html android P 0.9818`;
  `wave58-final css-overflow/line-clamp/block-ellipsis-006.html ios P 0.9884`,
  `wave58-final css-overflow/line-clamp/block-ellipsis-006.html android P 0.9818`.
  The open right side of -004, where the clamp cuts the box, is right since wave
  58.
- Cause of the border, read and not run: `InlineSpanRing` (both twins) takes the
  word in and logs its border as a loss. `MemberSideSpace` turns only the left
  and right side into strips. The upper and lower side have no painter.
- Fix of the border: a plan is written,
  `tools/titan/results/wave58-inline-borders/_note.md` (a new
  `MemberBorderLines` in both runtimes). Three traps: the fold gives up when a
  line has side strips and member lines; SwiftUI measures x without the strips;
  the painter of lines counts from the baseline and not from the content area.
  Reach: 11 documents (`tools/titan/results/wave58-inline-borders/reach.txt`),
  seven of them must stay as they are.
- Cause of the height: `ClampCut.cut` cuts the text into lines, and
  `ShiftedSpanLineGrowth.layout` then does not know whether the line above has
  letters below the baseline. Fix: hand that fact from the cut to the growth.
  Written as unit U13 of the page-lift lane, not compiled and not seen.
- Risk: the greedy line fold and Android's own can end a line at different
  words. Do the border here first; item 59.26 needs the same painter.
- Merged: A9.12, A9.13; page-lift, clamp-ellipsis, clamp-lines, inline-borders.
- Evidence: `tools/titan/results/wave58-inline-borders/_note.md`,
  `tools/titan/results/wave58-clamp-lines/_note.md`,
  `tools/titan/results/wave58-page-lift/_note.md`.

59.14. **An absolute inline box after a `<br>` stands in the wrong place** (2
passing cells with a wrong picture)
- Wrong: iOS puts it at the corner of the parent, over "Line 1"; Android one
  line too low and 100 px too far right, with the padding of the parent counted
  twice.
- Pages:
  `wave58-final CSS2/abspos/hypothetical-inline-alone-on-second-line.html ios P 0.9922`,
  `wave58-final CSS2/abspos/hypothetical-inline-alone-on-second-line.html android P 0.9852`.
- Cause, partly known: the fold refuses a visible absolute member on purpose
  (`InlineRunFoldTest.kt` pins this page), so the box takes the stacked path.
  The place of the double padding is not traced.
- Fix: when the member before the box is a `<br>`, its place is the left content
  edge, one line down. The two natives fail in different ways and need two
  repairs.
- Tried: the bidi-fonts lane confirmed the pictures and stopped there. Risk:
  low.
- Merged: A1.16.
- Evidence: `tools/titan/results/wave58-bidi-fonts/_note.md`,
  `tools/titan/results/wave58-audit/groups.json`.

59.15. **Web: the broken-image icon is missing** (1 passing cell with a wrong
picture)
- Pages: `wave58-final css-break/block-max-height-004.html web P 0.9995`.
- Cause: `resolveImageSource` in `ComponentRenderer.tsx` leaves an image without
  a source empty under `?wpt=1`. Chrome shows its icon in the reference.
- Fix: give the image a source that cannot load. Tried: the grey test picture
  was removed in wave 58 (.9971 -> .9995 in the web probe); the icon is all that
  is left. Risk: count the images without a source first.
- Merged: A2.16 (rest).
- Evidence: `tools/titan/results/wave58-web/_note.md`.

59.16. **`A <span>B</span>` in a flex container is merged into one text** (1
passing cell with a wrong picture)
- Wrong: the letter B stands about 20 px from Chrome's place in every box, with
  a gap after the A.
- Pages:
  `wave58-final css-writing-modes/direction-upright-002.html web P 0.9519`. It
  passes since wave 58, just over the line; do not count it as repaired.
- Cause: `tools/titan/extract-fixture.mjs` folds the span into the text of its
  parent. In a flex container text and span are two items.
- Fix: do not fold in a flex or grid container. Risk: count the pages with this
  shape first. The two native cells are item 59.25.
- Merged: web (U7), A15.10 (rest).
- Evidence: `tools/titan/results/wave58-web/_note.md`,
  `tools/titan/results/wave58-gate/final/cell-review.json`.

59.17. **A slanted word in a text with a `<br>` stays upright** (3 passing cells
with a wrong picture)
- Pages:
  `wave58-final css-text-decor/text-decoration-skip-spaces-001.html web P 0.9955`,
  `wave58-final css-text-decor/text-decoration-skip-spaces-001.html ios P 0.9829`,
  `wave58-final css-text-decor/text-decoration-skip-spaces-001.html android P 0.9622`.
- Cause: the text goes out in pieces (`meta.runs`), and the ranges for bold and
  slanted words (`tools/titan/phrase-styles.mjs`) are not written for pieces.
- Fix: keep the `<em>` as a child there; five scanners of the extractor must
  then agree. The colours-bold lane judged it not worth it for one passing page.
- Also: the big letters stand 3 px low on Android; not traced.
- Merged: A13.11 (rest).
- Evidence: `tools/titan/results/wave58-colours-bold/_note.md`,
  `tools/titan/results/wave58-underlines/_note.md`.

59.18. **Compose: a table column is 27 px wide for 26.2 px of text** (1 failing
cell)
- Wrong: the table is 2 to 3 px too wide (right edge at x = 85, Chrome 83).
- Pages: `wave58-final css-values/calc-height-table-1.html android f 0.9189`.
- Cause: something rounds the column up in or below `CalcHeightCells`. The place
  is not found.
- Fix: find what sets the column width. Tried: a layout box around the text
  changed nothing and was dropped. The border colours are repaired.
- Merged: A14.13 (rest); old 58.6 (Android rest).
- Evidence: `tools/titan/results/wave58-tables/_note.md`.

59.19. **`margin: auto` across a flex row** (no scored cell)
- Wrong: on iOS the item does not move (row 300 x 60 px, item 50 x 20 px). On
  Android an item with an automatic top or bottom margin is still stretched.
- Pages: none scored; three pages outside the scored list have the shape.
- Cause: SwiftUI, no code reads the automatic cross margin in a row; Compose,
  `FlexCrossStretch` does not look at the margins.
- Fix: css-flexbox-1, 8.1 and 9.4 step 11. Reproduced on iOS in wave 58, not
  built. Add a fixture first.
- Merged: old 58.40 ("Margins", third sentence); margins.
- Evidence: `tools/titan/results/wave58-margins/_note.md`.

59.20. **Small limits of text and lines, no page fails by them** (no scored
cell)
- `text-underline-position: left | right` in vertical text is not read
  (`DecorationLineRules`, both twins).
- The width of an outline (`-webkit-text-stroke`) and the fill colour have no
  type on the wire and do not inherit; iOS draws no outline on a text with
  styled words (`GlyphInk`). The natives paint an underline over the letters,
  Chrome under them.
- `HangingPunctuation.kt`: `first` over several lines is only logged;
  `InlineSpanRing` still logs a loss for `last`, which is drawn now.
- The third value of `hyphenate-limit-chars` and its inheritance; the Swift
  `ScriptRunSegmenter` cuts a word at a zero-width joiner (Compose is repaired).
- Compose: a paragraph in an inline host whose first child cannot be folded
  (`<bdo>`, `all`) takes the whole row and the text behind it is lost. No page
  shows it. Repair it before the converter writes `display: inline` for
  `all: initial`; until then such a block tag stays a block.
- iOS measures the wrap width and the underline of a folded line without the
  strips of its members (`MemberSideSpace.swift`). Compose loses the kerning at
  the edge of a coloured letter.
- A list item with a `display` of its own always counts as 1
  (`OwnOutsideMarker`). `inline list-item` arrives only on pages with a
  first-letter or first-line rule (`tools/titan/first-fragment-marker.mjs`). A
  `prefix` or `suffix` on a counter style that extends a bullet is not read
  (`extendedBulletSymbol` in `tools/titan/counter-style-bake.mjs`).
- `BeforeAsOwnText` does not see an inherited `visibility`. `&quot;` in a
  `url()` is read as it stands (filter-effects/blur-text, not measured).
  `RoundedWidthLine.kt` keeps a text on one line that is 0.5 px too wide. Three
  helpers for vertical flow read the declared direction in upright text.
- Merged: old 58.12, 58.24 ("Also"), 58.40 (Text, Converter); underlines,
  ios-text-calc, inline-members, bidi-fonts, first-letter, lists-text, markers.
- Evidence: `tools/titan/results/wave58-underlines/_note.md`,
  `tools/titan/results/wave58-ios-text-calc/_note.md`,
  `tools/titan/results/wave58-inline-members/_note.md`,
  `tools/titan/results/wave58-bidi-fonts/_note.md`,
  `tools/titan/results/wave58-first-letter/_note.md`,
  `tools/titan/results/wave58-lists-text/_note.md`,
  `tools/titan/results/wave58-markers/_note.md`,
  `tools/titan/results/wave58-guards-text/_note.md`.

59.21. **Small limits of boxes, no page fails by them** (no scored cell)
- `PaddingBoxOrigin.kt` and `AbsposPaddingOrigin.kt` answer the same question
  (absolute child at the padding edge). Two lanes wrote them; check that nothing
  moves twice, then keep one. Neither takes percent or em paddings, two insets,
  or a parent that is absolute, fixed or sticky.
- `AbsposInsetStretch` (both twins): a `fit-content` box larger than its inset
  area grows past it; CSS cuts it to its content.
- A minimum height is read as a border-box size on both natives. A second copy
  of the `calc-size()` code in `SizingApplier.kt` does not know the aspect
  ratio. A flex item with a `calc-size()` minimum that is larger than its
  container is not shrunk on iOS.
- A painted button that holds text keeps the grey box of the browser
  (`UAButtonBox`); no page has one. The children of a button in the flow are not
  centred. The default padding of a fieldset is in em of its own font size only.
- `contain: inline-size` on a grid works for one item of known height.
  `ColumnWrapFillWidth` assumes a space between inline boxes that touch.
  `SoleInlineBlockStrut` misses 4 px around a parent that paints nothing; no
  page can prove a repair.
- An inline box whose parent becomes flex or grid only through a media or hover
  rule is still held back from transforms (`InlineNotTransformable`). A
  `matrix3d()` with depth terms other than a shift is drawn flat and logged.
  `composedRootHoistBand` does not say that the flow is vertical; `hoistAllowed`
  also runs outside capture mode and needs a fixture.
- Merged: old 58.40 (Boxes, Margins); android-boxes, page-lift, converter,
  form-controls, underlines, 3d.
- Evidence: `tools/titan/results/wave58-android-boxes/_note.md`,
  `tools/titan/results/wave58-page-lift/_note.md`,
  `tools/titan/results/wave58-converter/_note.md`,
  `tools/titan/results/wave58-form-controls/_note.md`,
  `tools/titan/results/wave58-3d/_note.md`,
  `tools/titan/results/wave58-ratio-contents/_note.md`.

59.22. **Small limits of borders, backgrounds and shapes, no page fails by
them** (no scored cell)
- Compose draws a background image under the border of a box that does not clip
  (TODO in `ColorApplier.kt`), and it ignores origin, size, position and repeat
  with `background-blend-mode`. A `background-position` of three values stays
  raw.
- Rounded outlines are drawn round when they are solid or dashed
  (`OutlineRoundedRing`, both twins). Ridge, groove, inset and outset stay
  square on both natives.
- Dashed column rules and gap rules on Compose use 10 on, 10 off;
  `BlinkDashRhythm` has Chrome's numbers.
- Corner shapes: no inset shadow and no unequal sides on Compose, no `corner`
  shorthand, no clip-path reference box; two opposite hollow corners at 50% with
  a border leave a patch in the middle (`CornerShapeOverlap`).
- The rows of a table get their clip on web only for a horizontal, untransformed
  table (`TableCaptionClip.ts`). `ThreeDCurrentColor` does not follow a hover
  rule on a parent.
- Not in any scored page: a `none` component in the wide colour spaces
  (`SrgbToGradientSpace`); a fieldset border colour written as a longhand;
  `sampleKeyframesAnimation` with an `animation-timeline`; a `font` shorthand in
  `tools/titan/table-row-inherit-bake.mjs`; view transitions with
  `match-element`.
- Merged: old 58.40 (Backgrounds, Converter, Web, View transitions);
  corner-shape, borders-clips, borders-zoom, web.
- Evidence: `tools/titan/results/wave58-corner-shape/_note.md`,
  `tools/titan/results/wave58-borders-clips/_note.md`,
  `tools/titan/results/wave58-borders-zoom/_note.md`,
  `tools/titan/results/wave58-web/_note.md`,
  `tools/titan/results/wave58-guards-paint/_note.md`.

59.23. **Right-to-left boxes: what is left** (no scored cell)
- A plain `rotate()` on a right-to-left box may be mirrored: write one raster
  test first. The outsets of an iOS border image count leading and trailing, not
  left and right.
- Pages: none known. Logical inline borders are built (`FlowBorderSides`).
- Merged: old 58.40 (Right to left).
- Evidence: `tools/titan/results/wave58-bidi-fonts/_note.md`,
  `tools/titan/results/wave58-vertical-tables/_note.md`.
- Built since (lane L44): relative boxes with logical or doubled insets, rounded
  corners, clip shapes and the absolute `left` child under rtl, both natives.
- Left by that lane, no test page has them: `float` under rtl lands on the wrong
  side on both natives; a relative flex item is painted under its static
  sibling; iOS does not move a sticky box that starts closer than its inset, and
  Android adds the inset without looking at where the box stands; Android's
  inset shadow ignores the radius of single corners; an Android absolute box
  without insets in an rtl block starts at the right edge; `left` beside a
  logical inset gives two answers; flow-relative corners do not turn in
  Android's outer shadow, in `ClipReferenceBox` and in the iOS `InsetBoxShape`.
- Evidence of these: `tools/titan/results/wave58-rtl-boxes/_note.md`.

59.23b. **Left by the last review of wave 58** (no scored cell, no test page has
them)
- iOS: a long sentence in a table with collapsed borders still runs out at the
  right; Compose wraps it since wave 58 (`TableSpanGrid.fitted`). On iOS the
  text is broken at the canvas width before the column is known, and capping the
  column alone broke the lines twice. Give the text of a cell its column width
  before the lines are broken, then mirror the Compose rule.
- iOS: no `box-shadow` is drawn around a box of zero height, and a parent's
  `drop-shadow()` is painted over its child's own shadow.
- Compose: `BackgroundScrollArea.probe` asks each nested scroll box with a local
  background for its height twice, so the cost doubles per level.
  `BorderPixelSnap` holds one screen scale per process, on both natives.
- Compose: the least width of a table cell counts characters
  (`TableLeastWidths`), so a `nowrap` heading in a larger font than the longest
  line beside it can run into the next cell when the room is short.
  `text-wrap: nowrap` above a table is not handed down (`TextWrap` is no
  inherited type). A flex column with `overflow-y: auto` and a very large
  negative margin is measured without a limit.
- Android reads a margin in `em` as 16 px for a hanging marker
  (`ValueExtractors.extractDp`); iOS refuses it and logs. Other Compose readers
  of `ColumnCount` and `ColumnWidth` ask only whether they are declared, so the
  value `auto` can mislead them.
- Loose text directly in `<body style="white-space: pre-line">` loses its line
  breaks (`leadingPreserve` in `tools/titan/extract-fixture.mjs`).
- The Swift test of `AbsposStaticRehome` has no case for pseudo elements, a list
  marker or text runs.
- iOS `ColumnsConfig` does not know `column-height` without `column-count`. The
  call of `borderStaysOnTop` in `ComponentRenderer.swift` looks unused. The
  guard in `FloatClearance` has no test that fails without it.
- Evidence: `tools/titan/results/wave58-guards-layout/_note.md`,
  `tools/titan/results/wave58-guards-text/_note.md`,
  `tools/titan/results/wave58-guards-paint/_note.md`,
  `tools/titan/results/wave58-guards-tables-web/_note.md`,
  `tools/titan/results/wave58-android-regressions/_note.md`.

### B. Larger work, largest themes first

59.24. **Absolute boxes and mixed content in columns** (7 failing cells; 35
passing cells with a wrong picture)
- Wrong: an absolute box stands whole in one column and is not cut at the column
  edge; red shows. Some pages draw nothing where a green box belongs.
- Failing:
  `wave58-final css-anchor-position/anchor-position-multicol-002.html ios f 0.9118`,
  `wave58-final css-anchor-position/anchor-position-multicol-002.html android f 0.9461`
  (a large red block with green pieces around it);
  `wave58-final css-anchor-position/anchor-position-multicol-007.html ios f 0.9414`;
  `wave58-final css-anchor-position/anchor-position-grid-001.html ios f 0.9331`
  (not cut at all);
  `wave58-final css-break/block-in-inline-011.html ios f 0.9355`;
  `wave58-final css-break/block-max-height-004.html android f 0.9655` (columns
  too small, the purple box missing);
  `wave58-final css-break/block-end-aligned-abspos-with-overflow.html android f 0.9761`
  (nothing drawn).
- Passing with red:
  `wave58-final css-anchor-position/anchor-position-multicol-nested-001.html ios P 0.9962`,
  `wave58-final css-anchor-position/anchor-position-multicol-nested-001.html android P 0.9956`
  (three strips of 3 px on both, one small square 3 px low);
  `wave58-final css-anchor-position/anchor-position-multicol-004.html ios P 0.971`
  (bar too low, red edge);
  `wave58-final css-anchor-position/anchor-position-multicol-007.html android P 0.9534`;
  `wave58-final css-anchor-position/anchor-position-multicol-008.html ios P 0.9714`,
  `wave58-final css-anchor-position/anchor-position-multicol-008.html android P 0.9819`;
  `wave58-final css-anchor-position/anchor-position-multicol-012.html ios P 0.9722`,
  `wave58-final css-anchor-position/anchor-position-multicol-012.html android P 0.9713`;
  `wave58-final css-anchor-position/anchor-position-multicol-013.html ios P 0.9778`,
  `wave58-final css-anchor-position/anchor-position-multicol-013.html android P 0.9822`;
  `wave58-final css-anchor-position/anchor-position-multicol-014.html ios P 0.9757`,
  `wave58-final css-anchor-position/anchor-position-multicol-014.html android P 0.9822`;
  `wave58-final css-anchor-position/anchor-position-multicol-015.html ios P 0.9705`,
  `wave58-final css-anchor-position/anchor-position-multicol-015.html android P 0.9886`;
  `wave58-final css-anchor-position/anchor-position-multicol-016.html ios P 0.9705`,
  `wave58-final css-anchor-position/anchor-position-multicol-016.html android P 0.9886`;
  `wave58-final css-anchor-position/anchor-position-multicol-017.html ios P 0.9526`,
  `wave58-final css-anchor-position/anchor-position-multicol-017.html android P 0.9838`;
  `wave58-final css-anchor-position/anchor-position-multicol-colspan-003.html ios P 0.9784`,
  `wave58-final css-anchor-position/anchor-position-multicol-colspan-003.html android P 0.9934`;
  `wave58-final css-anchor-position/anchor-position-grid-001.html android P 0.9842`;
  `wave58-final css-anchor-position/anchor-name-multicol-003.html android P 0.9857`;
  `wave58-final css-anchor-position/anchor-name-multicol-004.html android P 0.9981`;
  `wave58-final css-break/block-in-inline-011.html android P 0.9775`;
  `wave58-final css-break/block-in-inline-000.html ios P 0.9896`,
  `wave58-final css-break/block-in-inline-000.html android P 0.9981` (5000 red
  pixels each, the reference has none; not named before).
- Passing with a wrong picture and no red:
  `wave58-final css-anchor-position/anchor-position-multicol-004.html android P 0.9876`
  (nothing drawn where the green bar belongs);
  `wave58-final css-anchor-position/anchor-name-multicol-003.html ios P 0.992`
  (bar too narrow);
  `wave58-final css-break/block-end-aligned-abspos-with-overflow.html ios P 0.9662`
  (green square elsewhere, pink missing);
  `wave58-final css-break/block-max-height-004.html ios P 0.9653` (all in one
  column); `wave58-final css-break/abspos-in-opacity-001.html ios P 0.9778`
  (blue with a pale strip);
  `wave58-final css-break/abspos-in-opacity-002.html ios P 0.9835`,
  `wave58-final css-break/abspos-in-opacity-003.html ios P 0.9939` (the pale
  overlay in one uncut strip);
  `wave58-final css-break/abspos-in-opacity-002.html android P 0.998`,
  `wave58-final css-break/abspos-in-opacity-003.html android P 0.998` (no pale
  overlay).
- Built in wave 58: rows of columns, cloned borders, `break-inside: avoid`,
  columns in columns (`MulticolBoxFlow`, `MulticolNestedRows`) and the stacking
  of children of a relative box (`PositionedBoxStack.kt`).
  css-anchor-position/anchor-name-multicol-004 on iOS and
  css-break/abspos-in-opacity-001 on Android are right now.
- Cause 1, the bake: `tools/titan/post-load-extract.mjs` writes one rectangle
  per box, and `top` is counted from the wrong edge of a parent that is cut.
  This gives the 3 px strips of nested-001 on both natives. Write one rectangle
  per piece.
- Cause 2, Compose: `MultiColumnDistributionLayout` in `MultiColumnApplier.kt`
  does not cut a child when the container has several children. -002 and -004
  need this. `MulticolBoxTree` also refuses transforms, margins, positioned
  boxes with insets and generated content.
- Cause 3, both natives: `MulticolPositioned` and `MulticolInkExtent` refuse
  `opacity`, a `left` other than 0, percent sizes and `bottom`.
  `MulticolAbsposWidth.kt` gives no width without a px height of the parent.
- Cause 4: `MulticolNestedRows` leaves out a container that is an only child,
  one whose content fits, one under a wrapper with a margin, and column rules.
  `PositionedBoxStack.kt` steps back for a negative `z-index` and for floats
  nobody clears.
- First step: abspos-in-opacity-001 to -003 (one relative child, one absolute
  box of a known height), then the bake.
- Beware: three lanes measured -002 at .9655 to .9736 on their own trees, which
  would pass with red. Count red pixels and look before any of these is called
  repaired.
- Also: css-multicol/balance-break-avoidance-002 needs the browser's search for
  the best break; its picture is right today. Text columns that `widows` or
  `orphans` would move stay in one column (`MulticolTextColumns.swift`).
- Merged: A1.27, A2.1, A2.2, A2.3 (rest); old 58.13, 58.14 (rest), 58.40
  (Columns).
- Evidence: `tools/titan/results/wave58-nested-columns/_note.md`,
  `tools/titan/results/wave58-column-rows/_note.md`,
  `tools/titan/results/wave58-android-boxes/_note.md`,
  `tools/titan/results/wave58-android-heights/_note.md`.

59.25. **Vertical writing: what is left** (6 failing cells)
- Failing:
  `wave58-final css-writing-modes/direction-upright-001.html ios f 0.5536`,
  `wave58-final css-writing-modes/direction-upright-001.html android f 0.5475`;
  `wave58-final css-writing-modes/direction-upright-002.html ios f 0.581`,
  `wave58-final css-writing-modes/direction-upright-002.html android f 0.5789`;
  `wave58-final css-counter-styles/counter-style-at-rule/disclosure-styles.html ios f 0.6853`,
  `wave58-final css-counter-styles/counter-style-at-rule/disclosure-styles.html android f 0.7023`.
- direction-upright: the boxes stand below each other and not side by side, ruby
  letters are full size in the line, the turned boxes are far too wide. It needs
  six things at once: floats with vertical text packed in rows, the letter order
  of a right-to-left vertical line, upright words in a turned line, backgrounds
  of columns and cells, ruby, and markers above the line. No single part turns a
  cell. Start with the floats. Border colours and the pink and purple cells are
  right since wave 58.
- disclosure-styles: the horizontal box is right on Android and about 12 px too
  tall on iOS. The two vertical boxes are wrong on both natives: triangles in
  the wrong place or direction, too big on iOS, labels at the wrong end.
- iOS: letters of 64 px stand up to 3 px low, their underline 1 to 4 px. The
  green box of the available-size pages is 14 px high where Chrome has 12
  (Android 13).
- `VerticalTableGrid` refuses spanning, floated and positioned cells; no page
  has them. Risk: medium.
- Repaired in wave 58 and looked at: the available-size pages without red on
  both natives, css-text/hyphens/hyphens-vertical-001,
  css-text-decor/text-decoration-inset-orthogonal-block-001 (within 1 px).
- Merged: A5.18, A13.7, A15.12; old 58.15, 58.30 (vertical part).
- Evidence: `tools/titan/results/wave58-vertical-line/_note.md`,
  `tools/titan/results/wave58-vertical-tables/_note.md`,
  `tools/titan/results/wave58-generated-boxes/_note.md`,
  `tools/titan/results/wave58-gate/final/cell-review.json`.

59.26. **A padded or bordered inline box has no drawing of its own** (7 failing
cells; 2 passing cells with a wrong picture)
- Wrong: an inline box with padding is laid out as a block; a border over
  several lines is one rectangle.
- Failing:
  `wave58-final filter-effects/backdrop-filter-inline-positioning.html web f 0.8952`,
  `wave58-final filter-effects/backdrop-filter-inline-positioning.html ios f 0.4685`,
  `wave58-final filter-effects/backdrop-filter-inline-positioning.html android f 0.468`;
  `wave58-final filter-effects/backdrop-filter-backdrop-root-clip-path-2.html ios f 0.6698`,
  `wave58-final filter-effects/backdrop-filter-backdrop-root-clip-path-2.html android f 0.6982`;
  `wave58-final css-text/hanging-punctuation/hanging-punctuation-inline-bound-001.html ios f 0.6273`,
  `wave58-final css-text/hanging-punctuation/hanging-punctuation-inline-bound-001.html android f 0.6176`.
- Passing with a wrong picture:
  `wave58-final filter-effects/backdrop-filter-border-radius-change.html ios P 0.9853`,
  `wave58-final filter-effects/backdrop-filter-border-radius-change.html android P 0.9865`:
  circle and rounded box are right now, but the blurred patch over the bold "d"
  beside "Hello" is missing; the "d" stays sharp. The backdrop of the box over
  two lines is not applied outside its opaque green.
- Cause: a lone inline box takes the block path; `InlineBoxFragments` (both
  twins) paints one piece per line only for a box with a radius and an opaque
  colour, without border, padding or backdrop filter.
- Fix: one primitive for both natives: one box per line, start corners on the
  first, end corners on the last; vertical padding and border paint outside the
  line and take no height; the backdrop filter goes on that box. The painter of
  item 59.13 is its first piece.
- backdrop-root-clip-path-2 needs two things. (1) An empty inline box with 100
  px padding must be one line high and not 200 px. (2) Both natives know one
  backdrop root only, the page canvas. In CSS an ancestor with `clip-path`,
  `filter`, `opacity`, a mask or a blend mode is a root of its own, and the
  backdrop is read from inside it. That needs a recorded picture per root.
- hanging-punctuation-inline-bound-001: iOS draws one box with four lines,
  broken in other places than Chrome's; Android one box with four lines, broken
  as on our web picture. The reference has three lines: there the full stop
  hangs, so "ています。" fits on line two, while web and Android end that line
  after "ていま" and take "す。" to line three. Nothing hangs on either
  native. No fold is made (the host has no text of its own), `LoneInlineBox`
  declines a text that wraps, and
  `InlineBoxFragments.of` answers nothing for a box with a border. The web half
  is Chrome's own (item 59.57).
- Tried: traced by four lanes, built by none.
- Limit: inline-positioning also needs the frame decision of item 59.50. Never
  use or change filter-effects/backdrop-filter-basic-blur here; it is
  ring-fenced. Risk: medium, the fold is shared by all lines.
- Merged: A15.19, A16.13; old 58.35.
- Evidence: `tools/titan/results/wave58-inline-members/_note.md`,
  `tools/titan/results/wave58-inline-borders/_note.md`,
  `tools/titan/results/wave58-clamp-lines/_note.md`,
  `tools/titan/results/wave58-margins/_note.md`,
  `tools/titan/results/wave58-ios-text-calc/_note.md`.

59.27. **Clamped lines: single pixels** (4 passing cells with a wrong picture)
- iOS: in css-overflow/line-clamp the lines beside a block child stand 1 px low:
  `wave58-final css-overflow/line-clamp/line-clamp-005.html ios P 0.9894`,
  `wave58-final css-overflow/line-clamp/line-clamp-006.html ios P 0.9829`,
  `wave58-final css-overflow/line-clamp/line-clamp-007.html ios P 0.9829`. Not
  the clamp: without `line-clamp` the same page has the same pixel. SwiftUI
  places an ordinary `white-space: pre` text of several lines with a declared
  line height 1 px lower beside a block child. Compare the path with pinned line
  boxes with the ordinary one on line-clamp-005.
- Android: the last box of
  `wave58-final css-overflow/line-clamp/block-ellipsis-030.html android P 0.994`
  ends 1 px early (rows 119 to 136, Chrome 119 to 137). Older than wave 58, not
  traced.
- The dots of the "…" stand closer together than in Times on both natives
  (font). On web, vertical and right-to-left boxes keep the clamp of the browser
  (`ClampLines.ts`).
- The missing "…" of Android is repaired: looked at on line-clamp-005, -006,
  -007 and block-ellipsis-002, -003, -009 and -022.
- Merged: A9.10 (rest); old 58.24 (clamped text).
- Evidence: `tools/titan/results/wave58-clamp-lines/_note.md`,
  `tools/titan/results/wave58-clamp-ellipsis/_note.md`,
  `tools/titan/results/wave58-web/_note.md`.

59.28. **Floats and clearance: what is left** (3 passing cells with a wrong
picture)
- Wrong: CSS2/floats-clear/adjoining-float-nested-forced-clearance-003 needs
  four things at once: the height of content before the floats, a line shortened
  by a float, a formatting context that encloses an inner float, and on iOS
  absolute children placed from the relative root. Red shows on all three:
  `wave58-final CSS2/floats-clear/adjoining-float-nested-forced-clearance-003.html ios P 0.9605`,
  `wave58-final CSS2/floats-clear/adjoining-float-nested-forced-clearance-003.html android P 0.9828`,
  `wave58-final CSS2/floats-clear/adjoining-float-nested-forced-clearance-003.html web P 0.9906`
  (Chrome is wrong there too, item 59.57).
- First piece to build: a formatting context of automatic height that encloses
  its floats (CSS 2.1, 10.6.7). `FloatClearanceModel` refuses it today.
- Not built: clearance of a line inside a painted box. A float that hangs below
  its parent narrows the next page-level box only where the document proves its
  size (`RootFloatOverhang`). A measured hand-over would replace the proof.
- Tidy: two lanes extended `RootFloatForest` for a row of floats at page level,
  keep one rule; `PositionedBoxStack.kt` and the clearance plan both stack the
  children of a relative box on Android.
- Repaired and looked at: the other clearance pages, the border over a float
  (CSS2/floats-clear pages and css-display/display-flow-root-001) and the four
  floats-clear-multicol pages.
- Merged: A1.5, A1.6, A1.7, A5.20; old 58.16, 58.17 (rest).
- Evidence: `tools/titan/results/wave58-float-clear/_note.md`,
  `tools/titan/results/wave58-floats/_note.md`,
  `tools/titan/results/wave58-margins/_note.md`.

59.29. **No shared 3D space between a parent and its children** (6 passing cells
with a wrong picture)
- Pages:
  `wave58-final css-transforms/3dtransform-and-position-sticky-001.html ios P 0.9891`,
  `wave58-final css-transforms/3dtransform-and-position-sticky-001.html android P 0.9891`;
  `wave58-final css-transforms/3dtransform-and-position-sticky-002.html ios P 0.9891`,
  `wave58-final css-transforms/3dtransform-and-position-sticky-002.html android P 0.9891`
  (the lower half is right since wave 58, in the upper half olive still covers
  aqua);
  `wave58-final css-transforms/css-transform-3d-transform-style.html ios P 0.9754`,
  `wave58-final css-transforms/css-transform-3d-transform-style.html android P 0.9744`
  (the green square stands in the middle, half a square too far right).
- Cause: `ParentPerspective` (both twins) hands down the perspective of the
  parent, but not its matrix, and nothing cuts planes that cross.
- Fix: multiply the 4 x 4 matrix of the parent into the child, order by depth,
  and cut. For transform-style the product alone would paint the whole block
  green; only the cut gives green at the left and blue at the right.
- Android, no scored page: a child under a perspective that has a margin turns
  about the middle of its margin box, so it stands about 6 px too far left. The
  pivot comes from the node size, as in `TransformMatrixPathApplier`. Repair the
  pivot of all transform routes in one unit, not only `ParentPerspective.kt`,
  and add a fixture.
- Risk: medium; only pages with `preserve-3d` or `perspective` are in reach of
  the first part, every transform with a margin of the second.
- Merged: A13.15; old 58.37 ("Page after a view transition"), 58.40 (iOS
  perspective, closed).
- Evidence: `tools/titan/results/wave58-3d/_note.md`,
  `tools/titan/results/wave58-extract-scripts/_note.md`.

59.30. **An inline-block or inline-flex box beside text does not join the line**
(6 passing cells with a wrong picture)
- Pages:
  `wave58-final css-display/display-contents-before-after-003.html web P 0.9712`,
  `wave58-final css-display/display-contents-before-after-003.html ios P 0.9691`,
  `wave58-final css-display/display-contents-before-after-003.html android P 0.9702`;
  `wave58-final css-writing-modes/baseline-with-orthogonal-flow-001.html web P 0.985`,
  `wave58-final css-writing-modes/baseline-with-orthogonal-flow-001.html ios P 0.9824`,
  `wave58-final css-writing-modes/baseline-with-orthogonal-flow-001.html android P 0.9817`.
- Cause: the wire has the word and its neighbours as page-level boxes;
  `wrapBodyRuns` in `tools/titan/body-runs.mjs` does not join them. The natives
  also refuse such members in a line.
- Fix: join them in the extractor first (that should be enough for web), then
  take the member in both folds. The second page has a vertical member, so do
  the first page first.
- Also refused by the folds: `vertical-align: top`, `bottom`, `middle`,
  `text-top`, `text-bottom` and percent (78 members in the corpus,
  `MemberVerticalAlign`); negative, percent and right-to-left side space
  (`MemberSideSpace`); styles spread over two levels (`MemberChain`). No failing
  page is known for them.
- Risk: medium; the fold is shared. iOS counts lines without the strips.
- Merged: A5.12, A15.15; old 58.20 (rest).
- Evidence: `tools/titan/results/wave58-inline-members/_note.md`,
  `tools/titan/results/wave58-extract-dom/_note.md`.

59.31. **Arabic words that touch are baked as separate boxes** (2 failing cells;
2 passing cells with a wrong picture)
- Pages:
  `wave58-final css-text/boundary-shaping/boundary-shaping-009.html web P 0.9726`,
  `wave58-final css-text/boundary-shaping/boundary-shaping-009.html ios f 0.9086`,
  `wave58-final css-text/boundary-shaping/boundary-shaping-009.html android f 0.7685`
  (words lie on each other);
  `wave58-final css-text/bidi/bidi-lines-001.html android P 0.9629` (about a
  word too wide to the right).
- Cause: `tools/titan/bidi-bake.mjs` anchors the box of every word at its left
  edge, so a wider font spills to the right into the next word.
- Fix: say `rtl` for a word that is all Arabic, so that it spills to the left;
  better, one box for words that join. Not started in wave 58.
- Risk: every right-to-left page is in reach; score them all.
- Merged: A12.18; old 58.33.
- Evidence: `tools/titan/results/wave58-bidi-fonts/_note.md`,
  `tools/titan/results/wave58-audit/groups.json`.

59.32. **A float after text, and a positioned box over a float** (2 failing
cells)
- Pages: `wave58-final CSS2/abspos/between-float-and-text.html ios f 0.9237`
  (the green square covers the end of the sentence, 20 px too high, with red
  below),
  `wave58-final CSS2/abspos/between-float-and-text.html android f 0.9541`
  (mostly red). The Android cell is the only one of the 39 cells planned for
  wave 58 that did not come.
- Cause, three gaps in the path for runs of both renderers: a float after text
  starts under the line and not at its top; an absolute block after text takes
  the top of the line and not its bottom; on Android the float paints over the
  positioned box.
- Fix: all three in both runtimes. Not started by the floats lane for lack of
  time. Risk: medium, the path is shared; two cells.
- Merged: A1.17; old 58.34 (second half).
- Evidence: `tools/titan/results/wave58-floats/_note.md`.

59.33. **`calc-size(auto, min(size, 100px))` never reaches the natives** (2
passing cells with a wrong picture)
- Pages:
  `wave58-final css-values/calc-size/calc-size-flex-008.html ios P 0.9816`,
  `wave58-final css-values/calc-size/calc-size-flex-008.html android P 0.9808`.
- Cause: `reduceAffine` in `CalcSizeParser.kt` refuses every bracket, so the
  value goes out raw.
- Fix: a type for a cap or a floor on the wire, and both flex layouts must treat
  the main size as unknown while they make lines. A plain cap at 100 px would
  wrap the column into two lines, which is wrong. The converter lane dropped it
  for that reason.
- Risk: medium; a new wire key needs the schema, the spec and a golden.
- Merged: A14.6.
- Evidence: `tools/titan/results/wave58-converter/_note.md`,
  `tools/titan/results/wave58-ios-text-calc/_note.md`.

59.34. **Compose tables of several rows have no common column widths** (no
scored cell)
- Wrong: rows of automatic width are measured alone; a caption is not centred
  over a narrower table; a row of cells without a row box takes no percent
  height.
- Pages: no page shows it as a fault.
  css-tables/height-distribution/percentage-sizing-of-table-cell-children-006 on
  Android is kept on its old path for this and is right.
- Fix: one column plan for all rows (`TableSpanLayout.kt` has one for tables
  with a span). 7 pages have the shape, two of them must not move.
- Dropped, because no page proves them: the half-border rule for a page-level
  table, the row colour in the gaps, loose table parts between other content.
  css-tables/collapsed-border-positioned-tr-td is 1 px off on Android
  (`wave58-final css-tables/collapsed-border-positioned-tr-td.html android P 0.9866`).
- Merged: old 58.22 (rest), 58.40 (Tables).
- Evidence: `tools/titan/results/wave58-tables/_note.md`,
  `tools/titan/results/wave58-android-heights/_note.md`.

59.35. **Absolute children of a grid with `fr`, automatic or named tracks** (no
scored cell)
- Pages: none known; the whole family of px tracks is right since wave 58.
- Cause: `AbsposGridArea` (both twins) reads px tracks only, and percent sizes
  use the whole container.
- Fix: read the tracks after layout, as `AbsposGridMeasured` does for sizes. Add
  a fixture first. Watch css-anchor-position/anchor-center-safe on Android.
- Merged: old 58.26 (rest).
- Evidence: `tools/titan/results/wave58-ratio-contents/_note.md`,
  `tools/titan/results/wave58-vertical-tables/_note.md`.

### C. Not traced, or only half

59.36. **Column-wrap flex box: the item is half as tall as in the reference** (3
failing cells)
- Pages: `wave58-final css-flexbox/align-self-016.html web f 0.9236`,
  `wave58-final css-flexbox/align-self-016.html ios f 0.9225`,
  `wave58-final css-flexbox/align-self-016.html android f 0.9217`.
- Known: the item holds two floats. No red is left on any platform since wave
  58; all three draw the same half height. Web is wrong too, so Chrome may lay
  out our document in another way than the page.
- First step: run the page and our web picture side by side in Chrome and read
  the boxes.
- Merged: A6.15; old 58.32.
- Evidence: `tools/titan/results/wave58-ratio-contents/_note.md`,
  `tools/titan/results/wave58-audit/groups.json`.

59.37. **The `::before` of a fixed box is not drawn on the natives** (2 passing
cells in reach)
- Pages:
  `wave58-final css-anchor-position/anchor-fixed-pos-descendant.html ios P 0.9994`,
  `wave58-final css-anchor-position/anchor-fixed-pos-descendant.html android P 0.9994`.
- Known: the nested rule `&::before` reaches the wire since wave 58, and web is
  right with it. On the natives the pink child is still missing (200 to 210
  pixels).
- Merged: A1.24 (rest).
- Evidence: `tools/titan/results/wave58-extract-dom/_note.md`,
  `tools/titan/results/wave58-form-controls/_note.md`.

59.38. **The ten known differences between the platforms in the fixture net**
(no scored cell)
- `tools/visual/cross-platform-expectations.json` holds ten lines. Wave 58
  measured each again and renewed it to 2027-02-28 with a note, because the
  difference is still there and its cause is known. A renewed date is not a
  repair. The numbers below are from the `observed` fields of that file.
- Inset shadow with round corners (fixture `Edge_InsetRoundShadow` in
  `fixtures/visual-test.json`, two lines, SSIM .9976 and .9975): CoreGraphics
  and Skia fall off differently at the inner edge of a blur. Outer shadow
  (`Neumorphic_Light`, two lines, .9867 and .9904): the same for a wide blur;
  the label is no longer cut. Fix: draw both shadows on iOS with the falloff of
  Skia and Chrome (a gaussian with sigma = half the blur radius) and measure the
  profile on a plain box first. One of the inset lines is Android against web:
  there both draw with Skia and only the width of the blur is counted
  differently, so check the sigma on Android as well. Not started.
- iOS, a half transparent sepia (`Sepia_Translucent` in
  `fixtures/properties/effects/filter-sepia-amounts.json`, two lines, .9929):
  the sepia branch of `FilterApplier.swift` multiplies the alpha. The opposite
  way, with `plusLighter`, was tried and taken back, because it flattens text.
- Backdrop filters over stripes (`Backdrop_Blur_OverStripes` and
  `Backdrop_Saturate_OverStripes` in `fixtures/composition-test.json`, four
  lines, SSIM .8682 to .9783): both natives draw a backdrop only when the whole
  page is captured in one picture. The fixture net captures one component at a
  time and has no way to ask for the other mode. Fix: a composed capture for
  these fixtures in `test-all.sh`; no renderer change.
- When one is repaired, delete its lines in the same commit; the gate then exits
  5 if one is left.
- Merged: obligation 3 of wave 58.
- Evidence: `tools/visual/cross-platform-expectations.json`,
  `tools/titan/results/wave58-gate/_note.md`,
  `tools/titan/results/wave58-gate/final/fixture-net.txt`.

59.39. **iOS: thin borders of empty grid items are missing** (2 passing cells
with a wrong picture)
- Pages:
  `wave58-final css-grid/abspos/descendant-static-position-002.html ios P 0.9955`;
  `wave58-final css-grid/abspos/descendant-static-position-004.html ios P 0.997`.
  The left border of the item in row three is missing on both in the closing
  run.
- Known: right-to-left items without content and without a width.
  `gridStretchHeight` gives them a height and no width. In -001 and -002 there
  is also an error of 3 px in rows two and three. A guess, not a trace.
- Merged: A6.13; old 58.26 (last cell).
- Evidence: `tools/titan/results/wave58-audit/groups.json`,
  `tools/titan/results/wave58-ratio-contents/_note.md`.

59.40. **Text that a script inserts is missing** (no scored cell)
- Pages: css-display/display-contents-dynamic-pseudo-insertion-001 on all
  platforms (not scored; shows ASS for PASS).
- Known: `tools/titan/post-load-own-text.mjs` refuses the page, so the word
  never reaches the wire. Which of its rules answers is not read.
- Merged: A5.14; old 58.20 ("Also open").
- Evidence: `tools/titan/results/wave58-extract-dom/_note.md`,
  `tools/titan/results/wave58-extract-scripts/_note.md`,
  `tools/titan/results/wave58-audit/groups.json`.

59.41. **iOS: a word with a raised letter** (2 passing cells with a wrong
picture)
- Pages:
  `wave58-final css-text/boundary-shaping/boundary-shaping-002.html ios P 0.9694`
  stands on three lines and not on one.
  `wave58-final css-text/boundary-shaping/boundary-shaping-006.html ios P 0.9832`
  is on one line since wave 58, but the whole word sits 7 px too high (ink from
  row 16, Chrome from row 23).
- Known: on -002 the fold can make one line, but the raised letter is then cut
  at the top, because the line grows for the bundled Inter only. The fold
  refuses the page, so the picture is the old one. The 7 px of -006 look like
  the same missing growth of the line; not traced.
- Tried: `tools/titan/results/wave58-inline-members/u3-ios-length-growth.patch`
  changes no picture. The growth also wants a line height in px and a pinned
  box; neither is set here.
- Android ends -002 3 px early
  (`wave58-final css-text/boundary-shaping/boundary-shaping-002.html android P 0.9892`).
- Merged: A12.15.
- Evidence: `tools/titan/results/wave58-inline-members/_note.md`,
  `tools/titan/results/wave58-gate/final/cell-review.json`.

59.42. **Both natives: the second heading line stands 1 px low** (2 failing
cells)
- Pages: `wave58-final css-text-decor/text-decoration-color.html ios f 0.8733`,
  `wave58-final css-text-decor/text-decoration-color.html android f 0.9091`.
- Known: lines, colours and outlines are right since wave 58. The heading has
  two lines, 24 px apart where Chrome has 23, and the page below moves along.
  Moved up by that pixel the iOS picture scores .9411 (measured in the lane):
  still short; the rest is the strength of the outline (item 59.48).
- First step: read which rounding gives 24.
- Merged: A12.7, A12.8 (rest); old 58.25 (first cause).
- Evidence: `tools/titan/results/wave58-underlines/_note.md`,
  `tools/titan/results/wave58-extract-dom/_note.md`.

59.43. **Small shifts, one page each** (1 failing cell; 6 passing cells in
reach)
- Android:
  `wave58-final css-text/hanging-punctuation/hanging-punctuation-block-bound-001.html android f 0.8454`,
  lines about 6 px low, iOS passes;
  `wave58-final css-text/hyphens/hyphenate-character-005.html android P 0.9672`,
  offset and a wider face;
  css-writing-modes/inline-box-orthogonal-child-with-margins, the dashed box is
  closed at the right page edge where Chrome runs out of the page.
- Android, the hyphen itself. In
  `wave58-final css-text/hyphens/hyphens-auto-control.html android P 0.9731` it
  is 4 px long where Chrome has 7: the page asks for Courier New, which Android
  does not have, so the text is drawn in another typewriter face (item 59.44).
  In `wave58-final css-text/hyphens/hyphens-vertical-001.html android P 0.9899`
  and on iOS its length is right and it stands 1 px lower in the column. The
  bundled typewriter face has Chrome's hyphen since wave 58.
- iOS:
  `wave58-final filter-effects/backdrop-filter-plus-filter-2.html ios P 0.9982`,
  the blur is sharp at the left and top page edge, seen in the simulator only
  (A16.17);
  `wave58-final css-text-decor/line-through-vertical.html ios P 0.9684`, the
  line stands about 2.5 px left of Chrome's, before wave 58 it was within 1 px;
  `wave58-final css-masking/clip-path/clip-path-borderBox-1e.html ios P 1`, a
  faint red tint on the edge of the green circle; the background of an inline
  word is half a pixel low.
- iOS has no `text-align: justify` (`TextAlignExtractor` falls back to the start
  edge); no page fails by it.
- Web: `wave58-final css-text/hyphens/hyphenate-character-002.html web f 0.947`
  see item 59.45.
- Merged: A16.17; old 58.40 (Boxes, last sentence); ios-text-calc, underlines,
  page-lift.
- Evidence: `tools/titan/results/wave58-ios-text-calc/_note.md`,
  `tools/titan/results/wave58-lists-text/_note.md`,
  `tools/titan/results/wave58-android-regressions/_note.md`,
  `tools/titan/results/wave58-markers/_note.md`,
  `tools/titan/results/wave58-gate/final/cell-review.json`.

### D. Walls

59.44. **Fonts: the largest wall** (12 failing cells)
- The natives have no Arial, Times, Lucida Grande or CJK faces like the
  reference; Android also lacks Courier New and draws Khmer, Arabic, Georgian
  and Hebrew in other faces. Words wrap elsewhere and lines get other heights.
- Failing:
  `wave58-final css-text-decor/text-decoration-dotted-001.html android f 0.5459`;
  `wave58-final css-text-decor/text-decoration-dotted-002.html android f 0.5925`;
  `wave58-final css-text-decor/text-decoration-inset-007.html android f 0.8731`;
  `wave58-final css-text-decor/text-decoration-inset-008.html android f 0.8691`;
  `wave58-final css-text-decor/text-decoration-inset-011.html android f 0.6004`;
  `wave58-final css-lists/counter-004.html android f 0.8839`;
  `wave58-final css-writing-modes/available-size-011.html ios f 0.9496`,
  `wave58-final css-writing-modes/available-size-011.html android f 0.9297`;
  `wave58-final css-writing-modes/bidi-plaintext-br-001.html android f 0.9482`;
  `wave58-final css-pseudo/first-line-line-height-001.html ios f 0.9277`,
  `wave58-final css-pseudo/first-line-line-height-001.html android f 0.9275`;
  `wave58-final css-counter-styles/cambodian/css3-counter-styles-158.html android f 0.9481`.
- css3-counter-styles-158 on Android is the one cell that wave 58 lost
  (`wave57-final` .9605). The layout is right: rows and breaks are Chrome's.
  Each row is one word space longer, and the Khmer digits are thinner and in
  another cut than Chrome's. It was seen in the trial and accepted. A bundled
  Khmer face is the only repair.
- first-line-line-height-001: band, lines and breaks are right since wave 58.
  What is left is the shape of the big typewriter letters, which are lighter
  than Menlo.
- The same class, not scored or passing: css3-counter-styles-102, -118, -159 and
  -160, css-pseudo/first-letter-004, css-text/hyphens/hyphens-auto-control
  android and css-counter-styles/cjk-decimal.
- Decision needed: see "Android has no Arial and no Times" under "Instrument
  decisions pending". A lane alone can win nothing here.
- Merged: A4.5, A8.9, A10.18, A10.19, A12.13 (Android), A12.24, A15.13, A15.14,
  A16.20; old 58.24 (first line), 58.36, 58.41 (Fonts on Android).
- Evidence: `tools/titan/results/wave58-bidi-fonts/_note.md`,
  `tools/titan/results/wave58-markers/_note.md`,
  `tools/titan/results/wave58-lists-text/_note.md`,
  `tools/titan/results/wave58-underlines/_note.md`,
  `tools/titan/results/wave58-gate/_note.md`.

59.45. **Hyphenation dictionaries differ** (1 failing cell; 1 passing cell in
reach)
- Pages:
  `wave58-final css-text/hyphens/hyphenate-character-002.html android P 0.9853`:
  no hyphen is painted any more, as `hyphenate-character: ""` asks, but its
  dictionary knows one more point ("a/tion" where Chrome keeps "ation").
  `wave58-final css-text/hyphens/hyphenate-character-002.html web f 0.947`:
  Chrome leaves "tation" whole on our page, while the reference spells its
  breaks out by hand. A picture that breaks exactly as Chrome does would score
  like web, which fails.
- Android could drop a point that Chrome's dictionary does not have
  (`DictionaryCuts.kt`, `MinikinDictionary.kt`); that needs Chrome's word list
  and is not worth it for one page. The iOS half is item 59.8.
- Merged: A12.6; old 58.37 ("Three hyphen dictionaries").
- Evidence: `tools/titan/results/wave58-audit/groups.json`.

59.46. **A page that a script scrolls** (no scored cell)
- css-masking/clip-path/clip-path-on-fixed-position-scroll and
  filter-effects/backdrop-filter-clip-rect-zoom (not scored): the page itself is
  scrolled, and the reference is the scrolled view. Scrolled boxes inside a page
  are built (`tools/titan/scroll-bake.mjs`); the page is not. The reader says
  `scroll-offset-undeliverable`.
- Merged: A8.11, A16.14; old 58.19 (rest).
- Evidence: `tools/titan/results/wave58-extract-scripts/_note.md`.

59.47. **Pages that a still picture cannot show** (15 failing cells)
- `wave58-final css-view-transitions/far-away-capture.html web f 0.2117`,
  `wave58-final css-view-transitions/far-away-capture.html ios f 0.2118`,
  `wave58-final css-view-transitions/far-away-capture.html android f 0.2118` and
  `wave58-final css-view-transitions/element-with-overflow.html web f 0.8497`,
  `wave58-final css-view-transitions/element-with-overflow.html ios f 0.8497`,
  `wave58-final css-view-transitions/element-with-overflow.html android f 0.8497`
  (snapshots with text or several colours, refused by design);
  `wave58-final css-transforms/css-transform-scale-001-manual.html web f 0.9067`,
  `wave58-final css-transforms/css-transform-scale-001-manual.html ios f 0.9053`,
  `wave58-final css-transforms/css-transform-scale-001-manual.html android f 0.9039`
  (needs a mouse);
  `wave58-final css-images/cross-fade-cross-origin-orientation.sub.html web f 0.9717`,
  `wave58-final css-images/cross-fade-cross-origin-orientation.sub.html ios f 0.9698`,
  `wave58-final css-images/cross-fade-cross-origin-orientation.sub.html android f 0.9682`
  (server address in the image);
  `wave58-final css-anchor-position/anchor-position-005-print.html web f 0.8783`,
  `wave58-final css-anchor-position/anchor-position-005-print.html ios f 0.8778`,
  `wave58-final css-anchor-position/anchor-position-005-print.html android f 0.8779`
  (print; the reference loses a spacer).
- Merged: old 58.41.
- Evidence: `tools/titan/results/wave58-extract-scripts/_note.md`,
  `tools/titan/results/wave58-audit/groups.json`.

59.48. **Differences of the drawing system, accepted** (1 failing cell)
- Chrome on the Mac paints a 1 px text outline at about 60 % strength; the
  natives paint it full. Texts of drawn form controls are 1 px off. iOS does not
  say where the letters of a right-to-left line are, so its underline has no
  gaps there. Edges of two clip-path pages differ by single pixels between two
  runs.
- Accepted in wave 56:
  `wave58-final css-transforms/backface-visibility-hidden-003.html web f 0.9479`.
- Merged: old 58.41 ("Accepted").
- Evidence: `tools/titan/results/wave58-underlines/_note.md`,
  `tools/titan/results/wave58-vertical-tables/_note.md`,
  `tools/titan/results/wave58-ratio-contents/_note.md`.

### E. Faults of the reference, the harness or Chrome itself

No runtime change repairs these. They need a decision or a newer Chrome.

59.49. **The reference is laid out in a taller window than ours** (9 failing
cells)
- Pages:
  `wave58-final css-position/position-absolute-root-element-flex.html web f 0.9073`,
  `wave58-final css-position/position-absolute-root-element-flex.html ios f 0.9044`,
  `wave58-final css-position/position-absolute-root-element-flex.html android f 0.9042`;
  `wave58-final css-position/position-absolute-root-element-grid.html web f 0.9073`,
  `wave58-final css-position/position-absolute-root-element-grid.html ios f 0.9044`,
  `wave58-final css-position/position-absolute-root-element-grid.html android f 0.9042`;
  passing with a wrong height:
  css-view-transitions/capture-with-visibility-mixed-descendants,
  css-view-transitions/fragmented-at-start-ignored,
  css-writing-modes/inline-box-border-vlr-001; reference 2132 px high against
  600:
  `wave58-final filter-effects/backdrop-filter-plus-mask-large.html web f 0.606`,
  `wave58-final filter-effects/backdrop-filter-plus-mask-large.html ios f 0.606`,
  `wave58-final filter-effects/backdrop-filter-plus-mask-large.html android f 0.606`.
- Cause: `tools/titan/capture-browser-ref.mjs` lays a page out again when it is
  taller than 600 px. A decision is needed: give our captures the same height.
- Merged: A10.12, A15.24, A16.22; old 58.31.
- Evidence: `tools/titan/results/wave58-audit/groups.json`.

59.50. **Frame, background and colour of the reference picture** (3 failing
cells)
- Pages:
  `wave58-final filter-effects/backdrop-filter-boundary.html web f 0.9184`,
  `wave58-final filter-effects/backdrop-filter-boundary.html ios f 0.9181`,
  `wave58-final filter-effects/backdrop-filter-boundary.html android f 0.9183`;
  filter-effects/backdrop-filters-blur-large;
  css-view-transitions/break-inside-avoid-child (the blue square runs to the
  bottom edge on all three platforms; ink in the 16 px frame is cut in the
  reference only); the yellow strip of item 59.4; a hairline between ring and
  background in css-backgrounds, background-clip pages with a radius.
- Decision needed on the frame colour (`padColorFor`) and on the white `html`.
- Merged: A14.11, A16.21; old 58.41.
- Evidence: `tools/titan/results/wave58-audit/groups.json`,
  `tools/titan/results/wave58-borders-clips/_note.md`.

59.51. **The reference page wraps in our narrow page** (9 failing cells)
- Pages: `wave58-final css-break/borders-003.html web f 0.9042`,
  `wave58-final css-break/borders-003.html ios f 0.9012`,
  `wave58-final css-break/borders-003.html android f 0.8994`;
  `wave58-final css-break/borders-004.html web f 0.9061`,
  `wave58-final css-break/borders-004.html ios f 0.9031`,
  `wave58-final css-break/borders-004.html android f 0.9012`;
  `wave58-final css-break/borders-005.html web f 0.9096`,
  `wave58-final css-break/borders-005.html ios f 0.9066`,
  `wave58-final css-break/borders-005.html android f 0.9047`; passing:
  css-break/borders-002, css-multicol/broken-column-rule-1,
  css-anchor-position/anchor-position-multicol-004 web,
  css-text-decor/text-decoration-inset-016.
- The reference shows one box 290 px high with round ends; the test page, in
  Chrome too, cuts it into columns side by side, so all three platforms fail
  alike (seen on borders-004). Nothing to change in a runtime. Draw these
  references wider, or do not count the pages.
- Merged: A1.28, A3.1, A9.28, A13.5; old 58.41.
- Evidence: `tools/titan/results/wave58-audit/groups.json`,
  `tools/titan/results/wave58-column-rows/_note.md`.

59.52. **The reference shows something else than the test** (12 failing cells)
- Failing: `wave58-final css-writing-modes/ch-units-vrl-007.html web f 0.9409`,
  `wave58-final css-writing-modes/ch-units-vrl-007.html ios f 0.9366`,
  `wave58-final css-writing-modes/ch-units-vrl-007.html android f 0.9323`;
  `wave58-final css-writing-modes/ch-units-vrl-008.html web f 0.9409`,
  `wave58-final css-writing-modes/ch-units-vrl-008.html ios f 0.9366`,
  `wave58-final css-writing-modes/ch-units-vrl-008.html android f 0.9323`;
  `wave58-final css-images/css-image-fallbacks-and-annotations005.html web f 0.9038`,
  `wave58-final css-images/css-image-fallbacks-and-annotations005.html ios f 0.9034`,
  `wave58-final css-images/css-image-fallbacks-and-annotations005.html android f 0.9034`;
  `wave58-final css-text-decor/text-decoration-inset-025.html web f 0.4421`,
  `wave58-final css-text-decor/text-decoration-inset-025.html ios f 0.4332`,
  `wave58-final css-text-decor/text-decoration-inset-025.html android f 0`.
- Lower since wave 58, on purpose: marker digits have one width now, as in
  Chrome and in our web, but these references are plain text and not lists:
  `wave58-final css-counter-styles/counter-style-at-rule/descriptor-suffix.html ios P 0.9707`,
  `wave58-final css-counter-styles/counter-style-at-rule/descriptor-suffix.html android P 0.9696`;
  `wave58-final css-lists/content-property/marker-text-matches-decimal.html ios P 0.9908`,
  `wave58-final css-lists/content-property/marker-text-matches-decimal.html android P 0.9907`;
  `wave58-final css-lists/content-property/marker-text-matches-decimal-leading-zero.html ios P 0.991`,
  `wave58-final css-lists/content-property/marker-text-matches-decimal-leading-zero.html android P 0.9908`.
  The cssom setter pages look alike but are item 59.10.
- The black square of the css21-errata pages: in
  `wave58-final CSS2/css21-errata/s-11-1-1b-003.html ios P 0.9898` and
  `wave58-final CSS2/css21-errata/s-11-1-1b-004.html ios P 0.9898` it stands 25
  px higher than in the reference. That is not a fault of the iPhone: web, iOS
  and Android draw it in the same place, and so does Chrome when it opens the
  test page itself. The reference has a margin of 60 px that the test does not
  have (-002 the same). Before wave 58 only a strip of the square was drawn. Do
  not move it.
- Passing: css-pseudo/before-as-flex-container, css-multicol/column-height-009
  web (rules at fixed places in the reference).
- Merged: A1.11, A1.12, A7.13, A9.29, A10.15, A13.6, A15.16; old 58.41;
  lists-text.
- Evidence: `tools/titan/results/wave58-audit/groups.json`,
  `tools/titan/results/wave58-web/_note.md`,
  `tools/titan/results/wave58-tables/_note.md`,
  `tools/titan/results/wave58-margins/_note.md` (U6),
  `tools/titan/results/wave58-lists-text/_note.md`.

59.53. **The harness shows in the picture** (3 failing cells)
- `wave58-final css-display/display-contents-sharing-001.html web f 0.6815`,
  `wave58-final css-display/display-contents-sharing-001.html ios f 0.6815`,
  `wave58-final css-display/display-contents-sharing-001.html android f 0.6816`:
  the reference shows the style text that our own tool puts into the page.
- Times and not Inter on web after `all: initial`: css-cascade/all-prop-001,
  css-cascade/all-prop-initial-color, css-cascade/all-prop-initial-visited,
  css-display/display-contents-button. The web runtime does what CSS says; Inter
  is only inherited in `apps/web-harness/index.html`. Start Chrome with Inter as
  its standard font.
- Merged: A3.4, A5.6, A5.21; old 58.41.
- Evidence: `tools/titan/results/wave58-audit/groups.json`,
  `tools/titan/results/wave58-colours-bold/_note.md`,
  `tools/titan/results/wave58-bidi-fonts/_note.md`.

59.54. **Only the first allowed reference is used** (2 failing cells)
- `wave58-final css-text/hyphens/hyphens-auto-last-word-001.html web f 0.9458`,
  `wave58-final css-text/hyphens/hyphens-auto-last-word-001.html android f 0.945`.
  `extractRefHref` in `tools/titan/extract-fixture.mjs` returns the first link.
  Capture all and count the best.
- Merged: A12.23; old 58.41.
- Evidence: `tools/titan/results/wave58-audit/groups.json`.

59.55. **The score cannot see red in place of green** (no scored cell)
- `computeSsim` compares brightness, and CSS red (76) and green (75) have the
  same. The audit proposes a veto at 20 or more strong red pixels where the
  reference has none.
- Counted again on `wave58-final`: 23 passing cells have red on more than 0.5%
  of the picture (web 2, iOS 10, Android 11, 13 tests;
  `tools/titan/red-square-census.mjs`); it was 106 in wave57-final. With the
  audit's rule (r > 200, g and b < 60, at least 20 such pixels, none in the
  reference) it would be 39 passing cells (web 9, iOS 13, Android 17), counted
  with a one-off scan over the pictures of the run; no committed tool does this
  count. Most are the pages of item 59.24, the web ones are Chrome's own
  (59.57). Write the rule down first and book its effect apart from the wave.
- Merged: A12.1.
- Evidence: `tools/titan/results/wave58-gate/final/red-square-census.txt`,
  `tools/titan/results/wave58-audit/groups.json`.

59.56. **Counter-style pages that are not scored on the natives** (no scored
cell)
- `tools/titan/inject-wpt-block.mjs` (`NATIVE_FONT_PARITY_REFUSED_TESTS`) leaves
  out eleven tests on both natives as "font-bound": arabic-indic 102, armenian
  007 and 008, bengali 117, cambodian 159, cjk-decimal 001 and 004,
  cjk-earthly-branch 201 and 202, cjk-heavenly-stem 204 and 205 (all
  css-counter-styles/<folder>/css3-counter-styles-<number>). For 201, 202, 204
  and 205
  the failure was missing marker texts and a text that did not wrap under its
  marker. Both are repaired. Their scores in `wave58-final`, not counted: iOS
  201 .9874, 202 .9311, 204 .9903, 205 .9566; Android 201 .9742, 202 .7717, 204
  .9809, 205 .7727. Judge the exclusion again, as a change of the score, not as
  a repair.
- Merged: A4.2 (rest); markers, ios-text-calc.
- Evidence: `tools/titan/results/wave58-markers/_note.md`,
  `tools/titan/results/wave58-ios-text-calc/_note.md`.

59.57. **Chrome itself does not do it** (9 failing cells; 2 passing cells in
reach)
- Unknown to the capture browser: `text-decoration-inset` (16 passing pages on
  web with a wrong underline, css-text-decor/text-decoration-inset-001 to -016
  without -010, and -024),
  `hanging-punctuation`
  (`wave58-final css-text/hanging-punctuation/hanging-punctuation-block-bound-001.html web f 0.8416`;
  `wave58-final css-text/hanging-punctuation/hanging-punctuation-inline-bound-001.html web f 0.8467`;
  css-text/hanging-punctuation/hanging-scrollable-001, some red on all three
  platforms), `@color-profile`
  (`wave58-final css-color/at-color-profile-001.html web f 0.9346`,
  `wave58-final css-color/at-color-profile-001.html ios f 0.9335`,
  `wave58-final css-color/at-color-profile-001.html android f 0.9327`), the
  value in
  `wave58-final css-color/color-layers-no-blend-mode.html web f 0.5189`,
  `wave58-final css-color/color-layers-no-blend-mode.html ios f 0.5189`,
  `wave58-final css-color/color-layers-no-blend-mode.html android f 0.5189`.
- Chrome 155 fails the original page too: CSS2/floats-clear/floats-bfc-003 web,
  CSS2/floats-clear/adjoining-float-nested-forced-clearance-003 web,
  CSS2/abspos/static-inside-inline-002 web, css-lists/counter-list-item-2,
  css-text/bidi/bidi-lines-002, css-writing-modes/available-size-003 and -005,
  -013, -014 web (red),
  `wave58-final css-text-decor/text-decoration-dotted-001.html web f 0.9027`,
  css-pseudo/active-selection-051 to -054,
  css-text-decor/text-decoration-decorating-box-001 web,
  css-counter-styles/counter-style-at-rule/descriptor-suffix web,
  filter-effects/backdrop-filter-nested-border-radius-clip with -3 and -4,
  css-images/gradient/gradient-none-interpolation (the natives follow
  css-color-4, so their fifth bar differs from the reference: do not count and
  do not copy), css-pseudo/first-letter-001 web (a trace of red), and the break
  at a `<wbr>` in block-ellipsis-015.
- `wave58-final CSS2/cascade/inherit-computed-001.html web P 0.9953`,
  `wave58-final CSS2/cascade/inherit-computed-001.html ios P 0.9767`:
  `border: inherit` keeps the colour only (`parseBorderValue` in
  `BorderExpander.kt`). Typing it would add a red bar, because Chrome itself
  computes a red border there. In the closing run web and iOS lack the black bar
  and Android has it. Dropped on purpose.
- Merged: A1.4, A1.8, A3.14, A4.6, A7.14, A8.8, A10.14, A12.9, A12.10, A12.20,
  A12.25, A13.4, A16.3; old 58.37, 58.41.
- Evidence: `tools/titan/results/wave58-audit/groups.json`,
  `tools/titan/results/wave58-web/_note.md`,
  `tools/titan/results/wave58-converter/_note.md`,
  `tools/titan/results/wave58-markers/_note.md`,
  `tools/titan/results/wave58-vertical-line/_note.md`.

59.58. **Ring-fenced: filter-effects/backdrop-filter-basic-blur** (1 failing
cell)
- Cell:
  `wave58-final filter-effects/backdrop-filter-basic-blur.html android f 0.9076`.
  It belongs to another session; no code for it here. The Android cell did
  not move in wave 58 (.9076 in `wave57-final` too). A general iOS repair did
  move the iOS picture (auto margins of absolute boxes that cannot be resolved
  are 0, unit U3 of the lane ios-boxes): 4738 -> 1032 pixels unlike the
  reference in the lane, and in the run
  `wave58-final filter-effects/backdrop-filter-basic-blur.html ios P 0.9977`
  (.9526 in `wave57-final`, a pass there too).
- Merged: old 58.41.
- Evidence: `tools/titan/results/wave58-ios-boxes/_note.md`.

### F. Tools, tests and tidy-ups

59.59. **Tests and pictures of wave 58 that nobody saw** (no scored cell)
- Written and not run by their lanes, or run and never seen failing: classes of
  page-lift, android-heights (U6 to U11), first-letter, tables, generated-boxes,
  margins, ratio-contents, converter, clamp-ellipsis, form-controls and
  colours-bold. Each lane note names the one-line change that must make its test
  fail. The full suites ran at the end of the wave (`docs/STATUS.md` has the
  counts); that a test passes there does not show that it can fail.
- The Android pictures that the lanes had asked for were looked at in the
  closing run and are right, except css-overflow/line-clamp/block-ellipsis-004
  to -006 (59.13), -030 (59.27) and css-writing-modes/direction-upright-002
  (59.25).
- The simulator draws 90 pages visibly differently from the Mac replay that the
  lanes used. 71 of them were read again. A replay is no proof for native form
  controls, system fonts or sideways text.
- Merged: all lanes.
- Evidence: `tools/titan/results/wave58-gate/_note.md`,
  `tools/titan/results/wave58-borders-zoom/_note.md`,
  `tools/titan/results/wave58-page-lift/_note.md`,
  `tools/titan/results/wave58-android-heights/_note.md`,
  `tools/titan/results/wave58-first-letter/_note.md`,
  `tools/titan/results/wave58-generated-boxes/_note.md`,
  `tools/titan/results/wave58-margins/_note.md`,
  `tools/titan/results/wave58-clamp-ellipsis/_note.md`,
  `tools/titan/results/wave58-form-controls/_note.md`.

59.60. **Tools and process** (no scored cell)
- The lab emulators of wave 58 failed again and again: storage full, "Permission
  denied" and "not connected" on the app folder. Several lanes shipped without
  an Android picture. Free the storage and test the feeder before the lanes
  start.
- The shared build queue starved lanes for up to an hour. Give each lane fewer
  and larger jobs.
- Two replays of wave 55 fail in `tools/titan` with and without this wave.
  `LabelChrome.raster` fails now and then on a busy machine.
  `tools/visual/doc-staleness-check.sh` failed in one lane, because the docs did
  not name the new count of 568 properties; run it once on the shipped tree.
- Kept from the old list: read what the converter drops at each opening run
  (`tools/titan/dropped-properties.mjs`); counts in native corpus tests change
  with the code; the browser tests of the shadow and post-load readers do not
  run in CI; the queue tools were not run on Linux; a run folder left in a lane
  tree makes about 31 local tests fail; look at the 52 tests outside the corpus
  that `body-border-slot.mjs` changes before it grows.
- `tools/titan/adjudicate.mjs` said "do not ship" for one loss that was known
  and accepted (59.44), because it was not in the plan before the run. See
  obligation 3.
- Merged: old 58.42; tidy.
- Evidence: `tools/titan/results/wave58-tidy/_note.md`,
  `tools/titan/results/wave58-borders-zoom/_note.md`,
  `tools/titan/results/wave58-markers/_note.md`.

59.61. **Carried tidy-ups** (no scored cell)
- A Swift test leaves Inter registered in a cache at 16 px, which
  `LineBoxPinTests` then measures. The tidy lane checked all 12 files that
  register a font: each unregisters it. Find which test makes the font first.
- Weak tests: `PercentContentBoxBandTest`, `PositionedParentRtlOriginTest`. Six
  fixtures with 44 exempt nodes have no committed baseline.
- From wave 55, still open: L1 U3b-exact; the 71 list items of the CJK family
  without baked markers
  (`tools/titan/results/wave55-plan/counter-suffix-rows.md`; count again, wave
  58 baked two styles); the instrument items SK-X3, L6 note-D3, wave-54 L7 S3
  and X4 / N3; the pin gaps L7 D2, `NormalLineBox.faceMetrics` and heading seam
  4; the two limits in `InertOutOfFlowWordJoin.ts`; a second look at the Compose
  drop shadow, which wave 58 changed.
- Files over the size rule: the eight of the old list (`ComponentRenderer.kt`
  and `.swift`, `tools/titan/extract-fixture.mjs`, `tools/titan/bidi-bake.mjs`,
  `ComposedCaptureGallery.tsx`, `ScreenshotCaptureScreen.kt`,
  `CaptureCanvas.swift`, `GreedyLineBreaker.swift`), and new ones:
  `MulticolBoxTree` (385 lines in Swift, 312 in Kotlin), `MulticolBoxFlow` (291
  and 272), `ParentPerspective.swift` (280). Split each in a
  commit that changes no byte of output.
- The rule `requires-tree-nesting` in `tools/titan/wpt-not-applicable.mjs` is
  stricter than the extractor (six open tags against twelve levels). To change
  it changes the score.
- Merged: old 58.12, 58.40.
- Evidence: `tools/titan/results/wave58-tidy/_note.md`,
  `tools/titan/results/wave58-column-rows/_note.md`,
  `tools/titan/results/wave58-underlines/_note.md`,
  `tools/titan/results/wave58-3d/_note.md`.

### Old numbers that have no item here

58.1, 58.2, 58.3, 58.4, 58.5, 58.7, 58.8, 58.9, 58.10, 58.11, 58.18, 58.21,
58.23, 58.27, 58.28, 58.29 and 58.38 were built, and so was finding A5.1. Of
58.35, 58.36, 58.37 and 58.39 the parts that are not named above were built too.
Every cell of `wave57-final` that failed and is not listed above passes in
`wave58-final`.

Named by a lane as open and struck after the pictures of the closing run were
looked at: the markers with `、` (they wrap under the marker), the missing "…" on
Android, the squeezed child under a short parent on Android
(css-anchor-position/anchor-scroll-chained-001 to -004,
filter-effects/backdrop-filter-edge-behavior,
css-position/containing-block-change-scrollframe), the attachment pages, the
overlay pages, css-overflow/line-clamp/continue-001, the available-size pages on
the natives, filter-effects/backdrop-filter-corner-shape-change,
css-view-transitions/element-stops-grouping-after-animation,
selectors/caret-color-visited-inheritance and
css-display/display-contents-td-001.

## Older ranked queue (waves 51 to 55)

Labels such as 0(j) or 4(b′) point here. Waves 56 and 57 went through it: what they
finished is out or named as done, what they left half done is short, and what
moved up has a pointer. Entries marked DONE, CLOSED or FIXED are history from earlier waves.

0. **Wave-49/50 discoveries, retro corrections and the wave-50 skeptic
   findings, ranked above the older queue:**
   (a) ~~`tools/titan/extract-fixture.mjs` collapses competing declarations
   last-wins with no validity oracle~~ **DONE (wave 50, lane B1 — LANDED IN
   TREE, pending the gate).** `provablyInvalidDeclaration(prop, value)` is a
   deliberately CONSERVATIVE oracle (one rule: a `<dimension-token>` whose
   unit is outside the closed CSS unit tables) and `assignDeclaration`
   refuses an incoming value only when it is provably invalid AND the value
   it would overwrite is not — css-syntax-3 §2.2, "ignored, leaving the
   previously declared value in force". Every refusal is logged on the
   test's `extract.log` line; no silent fallthrough. **Blast radius: ONE
   document of 1435, ONE component of 2870 fixtures** — verified three ways
   (B1's two-runner-dir re-extract+re-convert differential
   `tools/titan/results/wave50-B1/recovert-differential.json`, skeptic S5's
   independent 15 797-declaration sweep, skeptic S2's bisected full-corpus
   differential `tools/titan/results/wave50-S2/changed-documents.json`), all
   three finding the same single test. Predicted flip:
   `wave49-final css-values/angle-units-001` web f 0.9990 cF / iOS f 0.9974
   cF / Android f 0.9966 cF → **P on all three** — skeptic S7 replayed it
   and called it the strongest flip claim in the wave (the repainted web
   capture is PIXEL-IDENTICAL to the already-passing sibling
   `angle-units-002`). Wave-50 fix lane F3 closed three classes of VALID CSS
   the first oracle refused, each found by S5's adversarial probe and each
   pinned + mutation-proved: custom properties (`--x: 3bananas`, which
   css-variables-1 §2 makes un-invalidatable), `unicode-range: U+0-7F` (the
   `<urange>` tail tokenises as number+unit), and `voice-pitch: 2st`
   (css-speech-1 `<semitones>`, which the converter types as `VoicePitch`).
   Population for everything below:
   `tools/titan/results/wave50-B1/duplicate-declaration-census.json` — 4073
   rule blocks scanned, **40 shadow sites in 36 tests**. **Scope, stated so
   nobody over-reads it** (skeptic S5): the oracle mirrors only UNIT
   validity. A value that is syntactically well-formed but wrong for its
   property is invisible to it, by design — "prove it or say nothing" — and
   widening it is a new decision with its own differential, not a tweak.
   (a′) **CLOSED in wave 52 (lane L5 F1).** In-block: importance is compared
   before order and the flag follows the write taken (`collapseDeclaration`
   in `tools/titan/extract-fixture.mjs`). Cross-rule: the `propsForElement`
   gate routes importance carriers through the layered resolver. The "zero
   corpus carriers" claim was the in-block twin only — the cross-rule half
   had TWO static carriers: `css-gaps/flex/flex-gap-decorations-024` (blue
   dotted rule → solid pink) and `css-cascade/revert-val-002` (`display:
   block !important` over a later `display: revert`).
   (a″) **CLOSED in wave 52 (lane L5 F2)**: one css-syntax-3 splitter
   (`splitDeclarations`) at rule bodies, `style=""`, @keyframes and
   @font-face. Zero corpus bytes moved (the css-pseudo first-letter pair's
   bag is dropped before emission).
   (a‴) **CLOSED in wave 52 (lane L5 F3)**: the candidate filter inside
   `resolveOne`; zero corpus movement.
   (a⁗) **What else lane L5 landed (wave 52), and what it left open**
   (`tools/titan/results/wave52-extractor-cascade/_note.md`, its `skeptic.md`
   beside it). F-D: Selectors-4 specificity orders the per-element cascade
   (`selectorSpecificity` / `compareSpecificity`; IR property order
   unchanged). F-C: a `color-mix()` operand percentage outside [0,100] is
   provably invalid (oracle rule R2). F-E: `<li>` / `<summary>` are exempt
   from the 100×100 empty-node placeholder (`LIST_ITEM_TAGS`) — landed in
   the SAME tree as L6's empty-item seams (2(e)), without which it must never
   ship: a replay through the gate's own scorer puts F-E alone at 18 native
   cssom cells P → f on the coverage-ratio veto
   (`tools/titan/results/wave52-extractor-cascade/fe-native-replay.json`).
   Extract+convert differential over all 1435 documents: 22 change, static
   and post-load alike. **Measured — every prediction held**:
   `wave52-ship css-cascade/import-conditional-001` web P 0.999 / ios P
   0.9974 / android P 0.9967 and `-002` the same (+6, all f at wave51-fix;
   FAITHFUL — a solid green square, no red); `wave52-ship
   css-color/color-mix-percents-02 web P 1.0000` / ios P 0.9988 / android P
   0.9981 (+3, FAITHFUL); `flex-gap-decorations-024` ×3 P 0.99 → P 1.0000;
   the 18 native cssom setter cells stay P (0.9916–0.9999); at-risk
   `css-cascade/important-prop` ×3 stays P (0.9966 / 0.995 / 0.9946, −0.002
   each). `revert-val-002` web is unmoved at P 0.999 — its "degenerate →
   honest" is a picture claim no gate review looked at. **Open (skeptic should-fix /
   nits, no corpus carrier):** D2 `selectorSpecificity` throws on a selector
   ending in a lone backslash (`.foo\ { … }` — `readIdent` reads `m[0]` of a
   null match; fix `i += m ? m[0].length : 1` plus a pin); D4 surviving
   mutants need pins — SK1 (R2 with only the SECOND operand out of range),
   SK8 (the splitter's bad-string newline), SK4 (a `:not(#id)` specificity);
   N1 `keepAll` in `resolveLayeredCascade` is dead logic whose comment says
   it is needed; the Android one-band geometry behind the F-E coupling is
   code reading, not a raster. D3 is at (e).
   (b) **Compose percentage insets resolve against the wrong containing
   block LEVEL — FIXED in tree (wave 50, lane B2 + its applied seam),
   pending the gate.**
   **Wave 55 — the CBB-android remainder LANDED** (L2: U1 5ade247e re-lands `ContainingBlockBands`, U2 bc0678b9 adds `PercentContentBoxBand`; obligation 0(e)): `wave55-final filter-effects/backdrop-filter-nested-border-radius-clip-3 android P 0.9999` (from f 0.9574; GEOMETRY OK; FAITHFUL); the px-inset `position-absolute-semi-replaced-stretch-*` android rows moved toward the ref and still fail (obligation 0(j)).
   **Wave 54 — CLOSED, the gate ran (layout scout, `tools/titan/results/wave54-plan/queue-scout-layout.md:104`):** `wave50-final css-position/position-relative-006 android P 0.9967` (from `wave49-final … f 0.9966`), held at `wave54-final … android P 0.9967` (web P 0.999 · ios P 0.9974). The live remainder of this neighbourhood, L4's CBB-android, was reverted at the probe — obligation 0(g). History below.
   The wave-49 diagnosis in this entry AND in
   `tools/titan/results/corpus-v6-15.json`'s `_note` ("`PercentInsetResolve`
   declines by design when the ancestor publishes no containing block on
   either axis … the code is right") **is WRONG and must not be re-derived
   from that snapshot** (S6-12, CONFIRMED). `PercentInsetPositioned` read
   `LocalContainingBlock` from inside a `Modifier.composed { }` factory,
   which materialises inside `ComponentRenderer.RenderComponentContent` —
   already inside the component's own `LocalContainingBlock provides
   childContainingBlock` — so it read the block the element publishes for
   its CHILDREN. On `css-position/position-relative-006` that is the green
   div's own (100, 100) and `top: -10000%` resolves to −10000 px; the
   element's REAL containing block is the parent's (100, null), where the
   same code correctly yields 0 px (CSS-indefinite ⇒ zero). The resolver
   never declined: neither axis is null at the level it was handed. Landed:
   `layout/position/ElementContainingBlock.kt` (the correctly-levelled
   channel, with a `PropertyTracker` breadcrumb —
   `Inset[containing-block-level-unpublished]` — on the fallback leg) + the
   read in `PercentInsetPositioned.kt` + the renderer `provides` line.
   Corpus discriminator (`node tools/titan/results/wave50-B2/census.mjs
   insets`): 7 bare-number inset carriers, the two levels differ on 6, the
   USED inset differs on exactly **1**. Predicted flip: `wave49-final
   css-position/position-relative-006 android f 0.9966 cF` → **P** (S7
   replayed 0.9967 with all vetoes clear; the Android capture is a bare RED
   100×100 square where web, iOS and the ref paint green). **Caveat the gate
   must carry**: the −006 pixel cannot by itself distinguish the two
   hypotheses — −10000% × 100 px equals the legacy number-as-pixels value —
   so the confirmation is the f→P, not the arithmetic.
   (b′) **The containing block of a percentage under an ancestor that is not a
   block container** (CSS 2.1 section 10.1), in
   `DynamicValueResolver.childContainingBlock`. Still open. 8 percentage values
   in 6 tests would get another base, 7 of them `width: 100%` children of a
   `<span>` in css-break/block-in-inline-000 to -004
   (`tools/titan/results/wave52-small-fixes/census.json`, `b1`). **Corrected in
   wave 56:** the iOS failures of -001, -002 and -003 were not caused by this.
   They were missing column cuts and pass since 53dc5577
   (`wave56-final css-break/block-in-inline-001.html ios P 0.9974`). So no
   failing cell is known. Count the
   sizes, not only the insets, before a lane takes it.
   (b″) ~~The SAME level defect in `spacing/MarginApplier.kt` and
   `spacing/PaddingApplier.kt`~~ **PORTED in wave 52 (lane L4), correctness
   only** (`tools/titan/results/wave52-small-fixes/_note.md` § b″): both
   appliers now read `ElementContainingBlock.containingBlockFor(element =
   LocalElementContainingBlock.current, ambient = LocalContainingBlock.current,
   breadcrumb = SPACING_UNPUBLISHED_BREADCRUMB)`; pinned by
   `PercentSpacingContainingBlockLevelTest`. Carriers (skeptic S3,
   `tools/titan/results/wave50-S3/probe-output/percent-spacing-levels.txt`):
   `css-sizing/abspos-auto-sizing-fit-content-percentage-001…004` (margin /
   padding ±50%, all PASSING); the used value moves −50 / +50 px → 0 px on
   boxes that paint nothing and have no children. **Device A/B DONE at the
   closing gate — zero pixel movement, as predicted**: the gate is the
   include arm (installed `base.apk` sha1 recorded against the build,
   `tools/titan/results/wave52-gate/build-hashes.txt`), `wave52-open` the
   exclude (the exclude arm predates the hash record — its side is a score;
   the byte-identity of the four PNGs is what carries the result); the four
   Android PNGs are byte-identical to `wave52-open`
   (tripwire T-L4, measured on the gate of record:
   `tools/titan/results/wave52-gate/tripwires-ship.txt`), `wave52-ship
   css-sizing/abspos-auto-sizing-fit-content-percentage-001…004 android P
   0.9984` ×4 and `css-position/position-relative-002 / -008 android P 0.9967 /
   P 0.9984`, all unchanged.
   (c) **`css-transforms/css-transform-3d-transform-style` (android) passes
   at 0.9577 against iOS's 0.9574 and is FRAGILE.** `OrthographicFlatten`
   still does not read `transform-style`; retro R1 narrowed it (it now
   yields to the exact 4x4 canvas route whenever the element's OWN
   perspective is in effect, `appliesTo(perspectivePx) = perspectivePx <=
   0`) but a perspective inherited from an ANCESTOR's `perspective`
   property is invisible to a Modifier — the renderer-threaded channel is
   the named seam (carriers `filter-effects/backdrop-filter-3d-transform-
   perspective`, `-nested-3d-transform-perspective`). Real preserve-3d
   compositing on Compose is the actual fix; treat the cell as a candidate
   to lose.
   (c′) **Transforms small fixes (wave 52 lane L4;
   `tools/titan/results/wave52-small-fixes/_note.md`).** T5:
   `backface-visibility: hidden` under `transform-style: preserve-3d` culls
   the element's OWN face, not its subtree (css-transforms-2 §10 / §4.1.2) —
   Compose `transforms/BackfaceCull.kt` (`decide` → `NONE | HIDE_SUBTREE |
   CULL_OWN_FACE`, `stripOwnFace`), iOS `BackfaceCulling.decide`; one corpus
   carrier. T7: Compose `transform: inherit` through
   `transforms/TransformInheritance.kt` (`LocalInheritedTransform`, provided
   at every `RenderComponent`; an unprovided channel leaves the keyword in
   place so the extractor's `Transform` breadcrumb fires); one corpus
   carrier. **Measured — every prediction held**: `wave52-ship
   css-transforms/composited-under-rotateY-180deg-preserve-3d ios P 1.0000` /
   `android P 1.0000` (f 0.9565 at wave51-fix — both natives' captures were
   blank; FAITHFUL); `wave52-ship css-transforms/css-transform-inherit-scale
   android P 0.9967` (f 0.9965; FAITHFUL); unmoved:
   `backface-visibility-hidden-animated-001/002` ios P 0.9646 and the 0(c)
   HOLD cells (`css-transform-3d-transform-style` android P 0.9577,
   `backdrop-filter-3d-transform-perspective` android P 0.9868,
   `-nested-3d-transform-perspective` android P 0.9749). Wave 56 judges back
   faces inside the parent's 3D context on Compose
   (`BackfaceAncestry`; 9bc44720, ecc7021c).
   **Open:** iOS keeps a culled preserve-3d element's own
   background / border (its decoration is inner of `TransformsApplier`;
   breadcrumbed `BackfaceVisibility[preserve-3d-own-face-approximated]`, 0
   carriers); the element's own text under `CULL_OWN_FACE` is neither culled
   nor breadcrumbed on either native; the wiring pin
   (`BackfaceCullChainTest` W1) reads `GraphicsLayerElement` only, so the
   block form `graphicsLayer { alpha = 0f }` survives it (skeptic K4 — count
   `BlockGraphicsLayerElement`s too).
   (d) **`clip-path-contentBox-1d/1e` on Android is a WIDTH defect, not a
   clip defect — FIXED in tree (wave 50, lane B2 + its applied seam),
   pending the gate.**
   **Wave 54 — CLOSED, the gate ran (layout scout, `tools/titan/results/wave54-plan/queue-scout-layout.md:110`):** `wave50-final css-masking/clip-path/clip-path-contentBox-1d android P 0.9585` / `-1e android P 0.9695` (from f 0.8775 / 0.8875); after wave 52's UAMARGIN re-freeze (0(l)) `wave54-final … 1d web / ios / android P 1 / 1 / 1`, `1e P 0.9998 / 0.9999 / 0.9997`. History below.
   wave49-final android f 0.8775 / 0.8875 cF cvF; 1d
   web/iOS P 0.9585/0.9585, 1e web/iOS P 0.9696/0.9695. Measured from the
   frozen PNGs: the clip is CORRECT on Android (the 4 px padding band and
   the 4 px darkred border are absent, which is what `clip-path:
   content-box` must do) and the green box is at the same [24,24]-[123,123]
   as web and iOS. What is wrong is that `.clipped` (`display: inline-block`,
   no declared width) is stretched to the full 358 px composed canvas by
   `ComponentRenderer.blockFlowWidth`'s CSS 2.1 §10.3.3 emulation, so its own
   `background-color: red` paints a 24 200 px content box running to the
   canvas edge. §10.3.3 is scoped to BLOCK-LEVEL boxes; §10.3.9 gives an
   atomic inline-level box shrink-to-fit. 1e is the same defect twice —
   what Android draws is a 342×100 red pill with a green left cap, not a
   green circle, and there is no separate radius bug. Landed:
   `layout/position/AtomicInlineShrinkToFit.kt` (declared-display only;
   `inline-table` left to `TableBoxTree`, vertical writing modes left to the
   wave-47 orthogonal branch) + one `&&` clause on `blockFlowWidth`. S7
   replayed both: erasing the red band scores 1d **P 0.9585** (equal to web
   and iOS) and 1e **P 0.9601** (thin — 0.010 over the bar, the residual
   being the right-hand radius cap).
   **BLAST RADIUS — the number to trust is 22 tests / 23 components, not the
   9 the lane first reported** (skeptic S3 measured it through the renderer's
   real inheritance merge; B2's script had swept 13 tests into the frozen
   bucket by treating "this DOCUMENT mentions a vertical writing mode
   anywhere" as the per-component test). Android column only. The canonical
   table is `tools/titan/results/wave50-B2/README.md` and the watchlist is
   `tools/titan/results/wave50-gate/watchlist.txt`. **Eight currently-passing
   Android cells are marked at risk and SEVEN of them are real**:
   `inline-box-orthogonal-child-with-margins` P 0.9709 is the most exposed
   (its carrier declares `border-*-style: dashed`, so its own chrome IS
   painted and WILL move with the used width — lowest at-risk score and the
   only one whose ink is known to change), then
   `display-contents-before-after-003` P 0.9713,
   `baseline-with-orthogonal-flow-001` P 0.9817,
   `backdrop-filter-image-size-filter-size-mismatch` P 0.9841,
   `block-ellipsis-022` P 0.9863, `text-decoration-propagation-02/03` P
   0.9988. The eighth, `css-transforms/backface-visibility-hidden-006` P
   1.0000, is **blank-vs-blank** — its ref and all three captures decode to
   one uniform white with no ink anywhere, so a used-width change keeps a
   blank page blank and a gate that reports it "kept" has measured nothing
   (S6-N1). **`display-contents-before-after-003` is the one cell in the
   corpus carrying TWO wave-50 changes** — this one and lane B3's `::after`
   fold (queue 2(a)) — with 0.0213 of head-room. If it drops below 0.95, A/B the
   two SEPARATELY before blaming either: stub
   `AtomicInlineShrinkToFit.suppressesBlockAutoWidth` to `false`, re-run;
   restore it and stub `PseudoTextFold.resolve` to the identity, re-run.
   Both stubs switch off the MECHANISM — never narrow by test name.
   (e) **CLOSED in wave 52 (lane L5 F4)**: `AngleParser` reads the exponent
   and case-insensitive units; `hsl(1.2e2deg, …)` is green, not red; zero
   corpus carriers (census: 0 sources, 0 wire docs; a converter differential
   over all 1435 per-test IR documents changed 0). Residual (skeptic D3,
   open, no carrier): a non-finite angle is now reachable —
   `rotate(1e999deg)` yields a `_serializationError` (Infinity);
   `AngleParser` should return null when the number or the converted
   degrees are not finite, with a pin and its mutation.
   <!-- spec-cite-ignore-begin: this item QUOTES the wrong section numbers it records; tools/visual/spec-cite-validate.mjs --include-docs skips the block -->
   (f) **Spec-citation sweep — what the retro did and what is left.**
   The wave-49 list of "pre-existing wrong citations" was re-checked
   entry by entry on 2026-09-05 (retro P2d standardised the tree on the
   drafts.csswg.org ED numbering; S6 validated ~130 corrected numbers
   against the cached ED tables of contents): `PseudoBucketExtractor.kt`'s
   two `css-display-3 §2.5` comments for `display:none` suppression (:129
   and :156 after wave 50's B3 seam moved the file — cite them by the
   `css-display-3 §2.5` string, not by line) — §2.5 IS "Box Generation: the
   none and contents keywords" (correct, as A10 suspected);
   `BackgroundImagePropertyParser.kt:21` and `MaskImagePropertyParser.kt:63`
   cite css-images-3 §3.2 (radial gradients — correct under the ED);
   `GradientValueParsers.kt:21,31` and `BackgroundImagePropertyParser.kt:273`
   were CORRECTED by P2d to the dual-numbered "css-images-3 §3.4.3 /
   css-images-4 §3.5.3" (colour stops); `GradientRamp.kt` EXISTS (the
   wave-49 list gave no path — it is `runtimes/compose/.../color/GradientRamp.kt`)
   and P2d renumbered its interpolation cites to css-color-4 §13 /
   §13.3 / §13.4 / §13.5. Still unverified from that list:
   `PseudoTextFold.swift:21` (css-pseudo-4 §2 — that spec was not in the
   validated ToC set). **Residual, measured by S6's tree-wide validation
   of all ~3,300 `<spec> §n` citations against the same EDs: 27 (spec,§)
   combinations still name sections that do not exist under the ED, and
   two specs carry MIXED numbering** — css-backgrounds-3 border-image §5.x
   vs §6.x (×10 wrong) and background-position/-size §3.6/§3.9 (ED §2.6/§2.9);
   css-color-4 opacity §2.1 (×3 vs §3.3 ×20) and named colours §7.4 (§6.1);
   css-masking-1 §4.5/§4.8 (mask-repeat §7.3 / mask-size §7.7); css-ui-4
   §4/§4.2/§4.3 for outline (ED §3.1–3.5; §4 is resize); css-values-4 §3.2
   (case-insensitivity = §4.1) and §8.4 (<angle> = §6.3); css-images-3
   §3.5 (§3.2); css-images-4 §3.4.2 (§3.5.1); css-fonts-4 §3.4/§3.5/§3.7
   (shorthand = §2.7); css-multicol-1 §5.2 (column-rule is §4.x);
   css-lists-3 §5/§5.1 (counters are §4.x); css-position-3 §3.1.4.1
   (static position = §3.5.3); plus css-align-3 §8.1/§8.3 and css-flexbox-1
   §9.2.3/§9.7.4, which are TR numbers / algorithm STEP numbers written as
   sections. P2e's comment-only sweep ADDED seven of these
   (`BorderImageConfig.swift` §6.x for border-image, `BackgroundSizeApplier.swift`
   §3.9). The round-2 citation lane owns the renumbering; whatever it
   leaves is this item. ~~the durable fix is a cite-validate check in the
   doc-staleness job~~ **DONE** — `tools/visual/spec-cite-validate.mjs` is
   in the tree and in the doc-staleness job, and on the wave-50 tree it
   reports **0 unknown sections over 4443 citations** (skeptics S1 and S6
   both ran it independently).
   **What that check does NOT prove — and this is the residual now**
   (S5 defect, S6's own could-not-test list): `tools/visual/spec-sections.json`
   stores section NUMBERS only ("titles are one click away at url"), so the
   validator proves a section EXISTS, never that it is the section the claim
   needs. A wrong-but-real number passes silently. Two concrete re-checks
   for the first pass that has network: `images/ImageCandidateChain.kt` and
   `.swift` (shipped wave 49, not wave 50) cite **css-images-4 §2.5** for
   the `image()` candidate walk, where §2.5 is `cross-fade()` and the walk
   belongs to "Image Fallbacks and Annotations: the `image()` notation"; and
   `PseudoTextFold.swift:21`'s css-pseudo-4 §2, whose spec was never in the
   validated ToC set. The durable fix is to store TITLES beside the numbers
   so the check can be made semantic; until then a citation lane's output is
   "syntactically resolvable", not "right".
   <!-- spec-cite-ignore-end -->
   **The retro's own twin-pointer defect is CLOSED the other way round**:
   R12 recorded `BorderSideApplier.kt:477` as naming "a Swift
   BlinkBorderShade.swift" that nobody wrote — the integrator then LANDED
   R6's seam patch 03, so the file exists:
   `runtimes/swiftui/.../borders/sides/BlinkBorderShade.swift` (full
   `lightBandLifts` contrast gate), `BorderSideApplier.swift:311
   shade(_:light:)` delegates to it, and `BordersTests.swift:529
   testLightBandLiftsBlinkGate` pins (0,0,0) and (0.1,0.1,0.1). That makes
   it a RENDER change on iOS (gate-watch record (iv) in obligation #1:
   every 0 < v ≤ 0.33 groove/ridge/inset/outset base now lifts its light
   band where the old code lifted pure black only — zero corpus carriers,
   PNG-check the dark-3D-border fixture baselines). The Compose-side
   banners that P2e had written against the pre-seam tree ("no Swift file
   of that name exists", "lifts pure black only" — `BlinkBorderShade.kt`,
   `BorderSideApplier.kt`, `runtimes/compose/src/test/.../borders/BorderShadeBlinkGateTest.kt`;
   S3#3, S6#5) were re-trued by round-2 lane F1 and now name the landed
   twin (re-read at ship time 2026-09-05). S3#2's real parity residual is
   CLOSED the same round: the pure functions agreed on all 49 probe rows
   but the LIVE paths did not — Compose's `Color(r,g,b,a)` packs channels
   to 8 bits at construction while Swift's `UIColor(base).getRed` fed raw
   floats, so a raw colour straddling the contrast/early-out boundary got
   light bands up to 84/255 apart (zero carriers: every 3D-border colour in
   corpus and fixtures is k/255-exact hex/rgb()/named). Both twins now
   quantise with the same `pack8` (round-half-up k/255) before the gate —
   `BlinkBorderShade.swift` on its live `shade` path, `BlinkBorderShade.kt`
   as step 0 of `lightBandLifts` — and the flip row is pinned on both
   (`BorderShadeBlinkGateTest.kt`, `BordersTests.swift` the "8-bit-input
   flip row"); the 8-bit-input contract is stated in both banners.
   (g) **Retro finding A4#7 — the two iOS-only wave-40 T7 rules whose
   "DEFERRED Compose twin" banners never became tracked work.**
   **Done in wave 56** (4e46f525): positioned headings have their browser margin
   and 2em face on both natives, and a raised or lowered word makes its line
   taller (`ShiftedSpanLineGrowth`). That was the missing 5 px of wave 55; the
   margin itself had been right. `UAElementFontRule.headingStandsDown` was deleted in wave 57 (0e42492a). What still fails here is
   css-text-decor/text-decoration-color (item 59.42).
   `sizing/BorderBoxFloor.kt` is now PORTED (retro R2): explicit
   `box-sizing: border-box` floors an under-band declared size to its
   padding+border sum (css-ui-3 §3.1), wired in SizingExtractor, pinned by
   `BorderBoxFloorTest` on the verbatim box-sizing-026 IR. Predicted flip:
   `css-ui/box-sizing-026` Android 0.9966 colorFailed → PASS (the 10×10
   green dot over red becomes the 100×100 green square; iOS 0.9974 PASS
   since wave 40; exactly ONE explicit-BORDER_BOX under-band carrier in
   all 1435 wave49-final per-test IR docs, so no other cell moves).
   (h) **Compose transforms after retro R1 (A10#1, A11#6, A11#0, A11#14) —
   what landed and what remains.** Landed, pending the gate: the skew
   route's Taylor `1 + z/P` (and the inverted `P/(P + z)` in its
   `perspective()` branch) is gone — every legacy route reads
   `TransformMatrixComposer.depthScale` = P/(P − z) (STATUS's "Medium:
   skew path" row is thereby closed); the 1000px `DEFAULT_PERSPECTIVE` is
   gone (css-transforms-2 §4.1: no perspective in effect → translateZ is
   invisible; pairs-04 040 drew 184×93 for 180×92); an exact 4x4 canvas
   route (`TransformMatrixPathApplier`, `TransformMatrix4`) draws the
   element's OWN `perspective()`/matrix3d/rotate3d/two-axis lists as the §6
   homography Skia rasterises (Perspective_500px/1000px, all 6
   PerspOrigin_*, Transform_Perspective, Audit_InlinePerspective were
   Android-odd 0.919–0.948 vs iOS≈web); the abspos pivot is conjugated by
   `PositionApplier.resolvedOffset` (`TransformPivot`; see 6b); two-keyword
   `transform-origin` resolves per axis (`TransformOriginKeywords`, iOS twin
   `TransformOriginResolver.swift`); `perspective: 0` is DECIDED as the
   spec's 1px clamp (css-transforms-2 §8 / §12.2 "smaller than 1px must be
   treated as 1px", `MIN_PERSPECTIVE_PX`) — the Perspective_Zero fixture
   will move at the gate and its baseline is refreshed after a PNG look.
   Remaining: (i) no fixture in the tree combines skew + perspective +
   translateZ (STATUS: "no fixture combined perspective() with
   translateZ"; `nested-transforms.json` has no skew member) — author one
   with shown arithmetic; (ii) pure-2D skew lists still take the legacy
   canvas route with its per-kind accumulation (6a); (iii) inherited
   ancestor perspective and preserve-3d hierarchies flatten per element
   (0c); (iv) `decomposeMatrix2D` reflections on the matrix() path
   (pinned; no corpus carrier).
   (i) **Twin-parity holes closed by the retro, with ZERO corpus carriers —
   correctness, not score** (A7#4, A7#3; verified wired in this tree
   2026-09-05, so no gate movement is predicted and none should be claimed):
   `font-size-adjust` was claimed on Compose under "no Compose analogue —
   parse-only" while the iOS twin has applied it since fidelity wave 2 and
   the web reference applies it natively — a FALSE registry claim over a
   silently-dropped property. `typography/FontSizeAdjust.kt` now ports the
   css-fonts-4 §2.6 multiply (`used = computed × number / metricRatio`)
   byte-parallel to the Swift twin, hooked at
   `TextStyleApplier.kt:203-213`, with a `PropertyTracker.markUnhandled`
   breadcrumb when the face is not the bundled Inter whose OS/2 tables
   (sCapHeight 1490 / sxHeight 1118 over unitsPerEm 2048) are the constants
   — no silent fallthrough. Separately, the 3D outline styles: iOS painted
   `groove`/`ridge`/`inset`/`outset` outlines as a flat solid ring
   (`OutlineShadedRing.swift` now draws the two-tone bevel, wired at
   `OutlineApplier.swift:123`), and Compose carried TWO different Blink
   `Color::Dark()` models in one runtime — an HSL lightness transform for
   outlines vs the subtractive max-channel model for borders, so one
   declared colour got two dark bands. `borders/sides/BlinkBorderShade.kt`
   is now the single palette and `OutlineApplier.darken` delegates to
   `BorderSideApplier.shade`. Corpus check that justifies "no movement":
   `OutlineStyle` values present in the corpus are SOLID (16 tests) and NONE
   (2), and zero `FontSizeAdjust` carriers exist in the wave49-final
   per-test IR.
   **(j)–(n) are the top of obligation #3's ranked mechanism table
   (`tools/titan/results/wave50-B12/README.md` §4), which replaces the
   abandoned scalar-veto hunt. They are ranked by measured cell count on the
   100-cell hand sample, so each number is a SAMPLE count — the class is
   larger in the corpus by roughly the sampling factor — and the per-cell
   verdicts naming them are in
   `tools/titan/results/wave50-B12/handverdicts.json`.**
   (j), (j′) **Static position of out-of-flow boxes.** Done in wave 57: boxes inside
   vertical containers and the 10 px error in right-to-left ones (ffb1f30a,
   3b995747), the grid area and an own `normal` or `stretch` (7f2d6504). What the
   grid area leaves out is in item 59.35. The rows of
   floated page boxes are done (30314519). Keep in mind: the wave-52 change of
   `AbsposStaticOffset.swift` needs the renderer's content-box arguments; never
   take back one without the other.
   `fixtures/properties/layout/flex-align-self.json`
   and `fixtures/properties/layout/grid-align-self.json` do not show `normal`,
   `first baseline` or `last baseline`.
   (k) **The test's own "fail" colour is visible although the cell passes.**
   Most
   of this family is done (waves 52, 54 and 56; 104c9507 turned the sideways
   letters of css-multicol/column-fill-balance-orthog-block-001 on iOS). Left:
   F4
   (one column filled after the other, css-break/block-in-inline-009) and F5 (a
   table box that does not clip, CSS2/css21-errata/s-11-1-1b-008); both tests
   pass everywhere. F6 moved to item 59.25.
   css-anchor-position/anchor-position-multicol-017 passes on both natives with
   red in the picture; the comment in `VerticalMulticolBakeGateTests` that calls
   it a right pass is wrong. Carrier counts:
   `tools/titan/results/wave52-plan/failure-ink.md` section 5.
   (l) **The 16 px page-padding overrun — 3 cells, possibly ONE root cause,
   and the cheapest three in the table.**
   **CLOSED in wave 52** (layout scout, `tools/titan/results/wave54-plan/queue-scout-layout.md:135`): Fix A clips at the ICB on all three platforms and the clip/mask pair was the reference (re-frozen under UAMARGIN); no 16-px overrun cell remains in the queue. History below.
   Cells 018 (Android,
   gap-decoration), 026 (Android, line-clamp) and 083 (web, line-clamp) sit
   in two different families but share one visible signature: **the block
   runs exactly 16 px wider than the reference, painting into the page's
   right padding all the way to the canvas edge** (`capInk.x1 == 389` where
   `refInk.x1 == 373`). Two platforms, three sections — check whether it is
   one cause before staffing the families separately. The same table's
   clip/mask reference-box pair (099 web, 028 Android — the mark displaced
   by exactly the 8 px padding on both axes, ink mass identical) is the
   other cheap geometric pair. **Wave 52: ONE cause, harness-side, on all
   three platforms** — the composed canvases clipped at the 390 px canvas,
   not at the ICB, so ink reaching the canvas edge painted into the 16 px
   frame (Fix A, lane L2 — (l′)); and the clip/mask pair was the REFERENCE,
   not the runtime: the test declares a body margin its ref does not, and the
   re-frozen refs (lane L12 UAMARGIN, "Instrument decisions pending") restore
   the UA 8 px — `clip-path-{contentBox,paddingBox}-{1d,1e}` ×12 moved
   0.9585 / 0.9696 → 0.9997–1.0000 in the calibration run `wave52-calib` on
   byte-identical captures (degenerate → honest, no verdict change).
   (l′) **Composed canvases (wave 52 lane L2;
   `tools/titan/results/wave52-composed-canvas/_note.md`).** The ICB clips
   the inline axis on all three platforms (Fix A); a concrete body margin is
   owned by the canvas flow stack, not the body-root box (M1, CSS 2.1 §8.3
   table-internal bodies excluded); the natives' root-stack fold no longer
   joins an RC1 root's margins (T1), collapses through empty text-less
   pseudo-less block roots (T2), paints a content-free, undeclared-z RC1 root
   above later plain in-flow roots (T3 — a declared z-index, a
   content-bearing root or later step-8 content keeps the wave-51 order: the
   wave-52 skeptic caught the first cut lifting `z-index: -1` boxes) and
   gives hoisted UA-tag roots their UA block margin (T6). The lift rule
   (`composedRootsPaintingAboveFlow`, Kotlin `UaBlockMargins.kt` + Swift
   `ComposedRootStack.swift`) fires on 35 roots / 24 docs, not only the T3
   rows; the 14 passing tests outside them are on the watchlist and
   **did not move, as predicted** (`wave52-ship
   css-images/gradient/gradient-single-stop-001…008`,
   `css-sizing/aspect-ratio/abspos-0*`, `background-clip-content-box-001`,
   `clip-path-polygon-003`, `backdrop-filter-edge-pixels-2`: every passing
   cell at its wave51-fix score; the failing `aspect-ratio/abspos-008` /
   `-014` android drifted f 0.653 → f 0.6409, unattributed). **Measured
   against the other predictions — held, with one MISS and one DEGENERATE
   flip**: `wave52-ship css-masking/clip-path/clip-path-ellipse-006/007/008`
   ios P 0.9991 / android P 0.9982 (+6, FAITHFUL);
   `css-text-decor/text-decoration-propagation-shadow` ios P 0.9994 / android
   P 0.9989 (+2, FAITHFUL); `css-flexbox/align-items-007` ios P 0.9974 /
   android P 0.9967 (+2, FAITHFUL — the positioned green box now paints over
   the `<img>`); `css-gaps/flex/flex-gap-decorations-027 web P 1.0000` (+1,
   FAITHFUL); Fix A: `flex-gap-decorations-040 web P 1.0000`,
   `css-overflow/line-clamp/block-ellipsis-028 web P 1.0000`,
   `css-position/position-absolute-semi-replaced-stretch-input web P 0.9596`
   (f 0.9422; FAITHFUL — its second column of small boxes sat 5 px left
   until wave 54's L6 RS: `wave54-final … web P 1`, its
   `web-root-separator.geometry.py` row PASS); no L2 cell lost.
   `CSS2/css21-errata/s-11-1-1b-006` ios/android
   flipped as predicted (+2, MED) but is **DEGENERATE** — 0(l″). Tripwire:
   predicted frame-ink overrun-right + overrun-left 208 + 84 → 0 / 0;
   **measured 0 / 1** — one left-frame pixel on
   `filter-effects/backdrop-filter-clip-rect-2` android, whose cell is
   unchanged at P 0.9981 (`tools/titan/results/wave52-gate/tripwires-ship.txt`,
   method `frame-ink-census.mjs` beside it). The three scorer flips L2
   pre-labelled DEGENERATE all flipped and all ARE degenerate —
   `contain-inline-size-bfc-floats-001` ios/android,
   `anchor-position-multicol-007` android (0(l″)); never fixes.
   `flex-gap-decorations-034` ×3, whose label was disputed, is **FAITHFUL**:
   `wave52-ship … web/ios/android P 1.0000`, pixel-identical to the
   reference — an instrument-only gain (`wave52-calib`) whose overrun strip
   x 374–389 Fix A then blanked (`cell-review.json`). The ring-fenced
   `filter-effects/backdrop-filter-basic-blur`, reported plainly: ios f
   0.9469 → P 0.9526 as predicted from Fix A's frame alone, and the
   reviewers label it DEGENERATE (its three filter boxes sit 24 px right of
   the reference; the score moved only in the x 374–389 strip); web P 0.9943
   → P 1.0000, android f 0.899 → f 0.904 — no code names it, no queue item
   targets it. **Open:**
   nested RC1 z-order (7 tests, census `t3Nested` — needs the renderer seam)
   and true step-8 interleaving (per-descendant z in the runtimes); ref page
   height on body-margin docs (refs 390×720 vs captures 600); `display:
   unset` converts to `Generic` (unset-val-002's span). Skeptic should-fix /
   nits not addressed: `blockMarginsInFold` unpinned on both natives
   (SK-K1/S1); Android `LocalContainingBlock.widthPx` minus the body margin
   unpinned (SK-K2 — moves % geometry on the 8 M1 docs); the negative
   `margin-top` offset unpinned (SK-K3); `isSelfCollapsingRoot` lacks CSS 2.1
   §8.3.1's "does not establish a new BFC" clause and treats `AspectRatio`
   boxes, `<input>` widgets and `<br>` roots as empty (39 roots / 21 tests
   marked transparent, 0 move today); the positive-declared-z exclusion has
   no pin (N1, 2 unscored carriers); the Swift lift rule has no `runs` clause
   and tests `pseudos == nil` where Kotlin tests `isNullOrEmpty()` (N2, 0
   carriers); `composed-canvas.census.mjs` / `png-replay.mjs` overwrite their
   committed JSON on every run (N3). The Compose `clipRect` inside the
   composed `graphicsLayer.record` and the SwiftUI band `.clipShape` under
   `ImageRenderer`, unexecuted at lane time, ran at the closing gate
   (overrun-right 208 → 0 above); they still have no raster pin.
   (l″) **Wrong passes that the wave-52 canvas change let through.** All but one
   were repaired in waves 53 and 54. Left:
   css-anchor-position/anchor-position-multicol-007 on Android
   (item 59.24). The Compose table chrome is gone
   (b0251f42).
   (m) **A computed colour never reaches the text run** — three
   mechanisms, two fixed in wave 52 (lane L11,
   `tools/titan/results/wave52-all-reset-postload-colour/_note.md`): (052)
   the runtimes' order-blind `all` reset (all three; now order-aware —
   css-cascade-4 §6.4/§3.1/§7.3: Compose `global/AllReset.kt`, iOS
   `GlobalExtractor.applyingAllReset(own:inherited:)`, web `applyAllReset`
   with `all` emitted as the FIRST style key), (055) the post-load overlay
   could not INTRODUCE `color` (now: introduce when the computed colour
   differs from the parent's, UA-coloured tags skipped —
   `introducesOverParent` / `UA_COLOURED_TAGS` in
   `tools/titan/post-load-extract.mjs`; 13 tests / 27 components gain a
   colour in the executed 277-test replay). (087), `::first-letter`, is
   done since c6d2864a; its rest was built in wave 58, small limits are in item 59.20. Distinct from the converter-side colour drop closed at
   9(b). The gate-set pin is `fixtures/combinations/all-then-color.json` —
   gate + oracle, and since wave 54 its 18 committed baselines (L7 U2-seed
   c941633e, seeded after a montage look of every canvas; first compared at
   `wave54-final`: no regressions over 18 comparisons — obligation 0(e)).
   **Measured — every
   prediction held**: `wave52-ship selectors/has-visited ios P 0.9571` (f
   0.9469; the skeptic-corrected replay said 0.9573) — FAITHFUL on the parent
   colours the test checks (green / black / yellowgreen, from the post-load
   colour bake), over a picture the inline-run wall still breaks (each link on
   its own line, black where the UA paints purple / blue — 4(a));
   the colour cells stay P (`all-prop-{inherit,initial,revert,unset}-color`
   ×3 at 0.9787–1.0000); at-risk cells unmoved — `css-cascade/all-prop-001`
   ×3 P 0.9689 / 0.9641 / 0.9642 (±0.0001; its PNG was not in the gate
   review, which looked at flipped cells only), `all-prop-initial-visited`
   ×3 P 0.9839 / 0.999 / 0.9995, `display-contents-{button,details,fieldset}`
   web P (±0.0008). **Open (skeptic, not fixed; all corpus-neutral):** S1 the "IR
   order IS cascade order" premise has two known exceptions — the
   extractor's in-place re-assignment keeps a key in its FIRST declaration's
   slot (`.a{all:initial}.b{color:red}.c{all:initial}` → `[All, Color red]`,
   painted red where CSS gives black) and UA bakes are appended after `all`
   (the link bake is now guarded; the table-cell padding bake has the same
   shape) — the general fix (delete + re-insert on re-assignment; UA bakes
   before the author bag) is extractor-seam work, and `AllReset.kt`'s KDoc
   overclaims it; S2 the natives model neither non-inherited INITIAL values
   that differ from their defaults (above all `display: initial` = inline)
   nor REVERT's UA values, and do not log it; N1 no pin exercises the
   seam-1 / seam-2 wiring (the unit tests re-implement the call order); N2
   Compose `ol { all: initial }` now gets the UA `decimal` (iOS parity; CSS:
   `disc` and `display: inline`); RV-S1 `ATC_DirectionSurvives` cannot fail
   on direction — never count it as direction evidence; RV-N1 web F1 filters
   the before-`all` width/height out of `styles`, so `calibrateStyles`'
   trailing min-size floors read nothing for `all`-LAST rows (longtail
   `All_*`, not gate-listed).
   (n) **The absence-only class — a DENOMINATOR problem, ~67 cells, needing
   a decision rather than a fix.** 2 of the 100 sampled passing cells cannot
   fail: 053 is blank-on-blank (the reference paints nothing, the capture
   paints nothing, and a runtime that rendered NOTHING AT ALL would score
   1.0000) and 057's reference paints only the test's prose line, so its
   pass condition IS the absence of a mark. Extrapolated over the 3344
   passing cells that is **~67 cells of the passing column carrying no
   information**. Two neighbouring committed populations sharpen it: the 21
   literal blank-vs-blank PASS cells at ssim 1.0000
   (`tools/titan/results/wave50-S6/blank-vs-blank-passes.json`) and the 42
   uniform-colour captures scored against an INKED reference
   (`tools/titan/results/wave50-S6/blank-capture-vs-inked-ref.json`). The
   decision to take, explicitly, is whether these become `scoreExcluded` —
   which shrinks the denominator and lowers every headline percentage
   honestly — or stay counted with the caveat documented. **Do not decide it
   silently by shipping a guard**: the blank-capture guard under "Instrument
   decisions pending" addresses the 42 (a capture FAILURE), not these 21 (a
   test that cannot discriminate). (Superseded wave 52: Decision B declined
   the capture-failure form — the guard is a triage stamp, 39 rows on
   wave51-fix / 45 re-frozen; see "Instrument decisions pending".)
   **DECIDED AND EXECUTED (wave 52, lane L12-A — Decision A): exclude per
   cell with a named reason.** `inject-wpt-block.mjs` stamps `scoreExcluded
   = 'absence-only'` (`isAbsenceOnly`: `wptPass === true ∧
   semanticPresence.bCoveragePct < WPT_PRESENCE_REF_MIN_PCT` — the pass a
   capture with no ink would also receive) and never overwrites an existing
   stamp; fails on blank refs stay scored, and the three olive
   `background-color-animation-in-body` cells (a positive assertion, in S6's
   21) stay counted. Measured on the unmodified wave-52 captures
   (calibration run `wave52-calib`): **19 cells / 7 tests leave the pass
   column — web 7 / iOS 6 / Android 6**, printed under `score-gate.mjs`'s
   existing UNMEASURED NOW heading (no scorer change; the standing
   NEWLY-MEASURED rule holds). Names:
   `tools/titan/results/wave52-instrument-and-calibration/_note.md` § Census
   (the v6.18 snapshot's `_note` carries them after the closing gate).
   Ratchet cost, stated: a repaired blank-ref FAIL moves to `absence-only`,
   never to P.
   (z) ~~**RANKED FIRST — the wave-50 gate's only losses: 3 Android cells,
   one test family, cause NOT in any runtime code.**~~ **FOUND AND FIXED
   (wave 51, commit 962effa5, measured on device with a VERIFIED install) —
   and the wave-50 bisection that "excluded" runtime code was wrong.**
   `wave50-final` css-tables/height-distribution/percentage-sizing-of-
   table-cell-children-003 / -004 / -006 android **P 0.9954 → f 0.9966**,
   colorFailed + novelInkFailed (10000 novel red px): the green `overflow-y:
   auto; height: 100%; width: 100px; min-height: 100px` child of a `display:
   table-cell; height: 100%` cell rendered 98×98 green at the wave-49 gate
   and 0-tall from wave 50 on, so the sibling `position: absolute; z-index:
   -1` red 100×100 square showed. The wave-51 opening gate (`wave51-open`,
   exit 0, ZERO per-cell diff against wave50-final over 4117 cells)
   reproduced the red byte-for-byte, so the defect was deterministic on
   this host, not timing.
   **Cause** — read from the code, then proven: retro R2's
   `runtimes/compose/…/sizing/PercentSizeClamp.kt` routes a PERCENT axis
   that also carries a min/max through ONE `Modifier.layout {}` block, and
   Compose answers an INTRINSIC query for such a block with the child's raw
   intrinsic (MeasuringIntrinsics / DefaultIntrinsicMeasurable ignores the
   `minHeight` the block passes). `TableApplier` sizes a row with
   `heightAtMinIntrinsic`, so the row asked the content-less green child for
   its min intrinsic height and got 0 — where the pre-R2 `heightIn(min =
   100)` SizeNode answered 100 — and the measure pass then clamped 100 into
   a (0, 0) band. -005 (same child WITHOUT min-height but WITH a 100px
   content child) never moved because its content IS the intrinsic; -007's
   200px child makes it inert too. The clamp file's own banner had named
   these exact three cells as carriers that "cannot move", from measure-pass
   arithmetic alone. **Fix**: the min/max SizeNode (`SizingClamps.minMaxBand`)
   is chained INSIDE the clamp on both axes — inert at measure time (the
   outer band is already tight or already (min, targetMax) and SizeNode
   constrains INTO the incoming band), the floor at intrinsic time; banner
   section "The INTRINSIC pass". Pin: `SizingMinMaxClampTest` §5, proven
   able to fail (dropping the height-axis inner node fails exactly one
   test). **A/B with the installed `base.apk` sha1 verified against the
   build** (one -read-only emulator, the provision flags, `feed-android.mjs
   --composed` over the five carriers, 2026-09-15): CONTROL (8864f33c, APK
   984c4a69…) -003/-004/-006 PNG sha1 19cda0efe724 = the wave-50 red,
   -005 8c0056dd8884, -007 e184684d71ce; FIX (APK fe4ec50a…) -003/-004/-006
   sha1 **8c0056dd8884 = the wave-49 GREEN capture byte-for-byte**, -005/-007
   unchanged; fidelity pairs-01 PW_Background_Sizing_04 still 300×80 on
   Android (the R2 gain kept). **Corpus effect MEASURED** by the full
   `wave51-fix` gate (2026-09-15 21:47 → 23:45 UTC, 30/30 at 48/48/48 first
   attempt, fixture net exit 0 ×8): `score-gate.mjs wave50-final wave51-fix`
   = **3 gained / 0 lost / 0 movers** — exactly these three cells, f 0.9966
   → P 0.9954 (the wave-49 score); Android 1077 → 1080/1369, css-tables
   34 → 37/47; snapshot `tools/titan/results/corpus-v6-17.json`. The
   lane's corpus carriers are exactly these three plus -007, whose 200px
   content child keeps the inner node inert.
   **Why the wave-50 bisection said otherwise.** Its four runs recorded
   SCORES ONLY — no APK sha1, no install evidence
   (`tools/titan/results/wave50-gate/lost-cells-bisection.json`, which now
   carries `_wave51_correction`) — and two of them (A/B 1 "lane disabled",
   A/B 4 "complete wave-49 runtime") contradict the code reading, so their
   rebuilt APKs most likely never reached the device. That is now a
   standing constraint (installed-APK sha1 in every device A/B record). The
   three hypotheses the record left open were each read against the tree
   on 2026-09-15 and none had evidence: every Gradle/npm/toolchain file is
   byte-identical between 5aa92ed6 and 8864f33c and the Gradle cache holds ONE
   version of every Compose/Kotlin/AGP artifact (downloaded before both
   gates); the emulator launch line, AVD config and system image are
   unchanged; the capture settle is a fixed wall-clock delay with no
   host-speed term. What that reading DID show, worth keeping: the
   wave-49 gate captured an UNCOMMITTED tree (5aa92ed6 was squashed after
   the run), so "the wave-49 tree" is reconstructable only as that commit.
   (aa) **Android resamples the capture by a sub-pixel amount on stems with
   a BLURRED box-shadow** (wave 51 PR 3 PNG review,
   `tools/titan/results/wave51-A/refresh/review.md`): on
   023_Shadow_Simple / 024_Shadow_Colored / 025_Shadow_Multiple /
   093_Avatar_Circle the Android capture carries a +1-LSB column
   immediately right of every vertical high-contrast stroke (the new label's
   glyphs; the committed baselines showed the same bleed beside the OLD
   in-box label's strokes) and on 093 the glyph ink itself reads 173 where
   web/iOS read 174 on 46 pixels; absent on 027_Shadow_Spread (spread only,
   no blur) and on every stem without a blurred shadow. Invisible, below
   every gate threshold, and the reason the label tripwire asserts POSITION
   only on glyph-mask stems. Suspect: the elevation/blur path puts the
   component in a hardware layer whose composite into the PixelCopy source
   is sampled at a fractional offset. Owner `android-effects-shadow`; a
   fix is measured by those four stems' band bytes becoming identical ×3.
   (ab) **Relocate the label machinery into the harnesses** (wave 51 PR 3
   design record §7): after (A) the block-font atlas code (`BlockLabel.kt`,
   `BlockLabel.swift`, `BlockFontLabel.ts`, `BlockFont.gen.*` from
   `gen-block-font.mjs`) is harness-only yet still lives in the three
   product runtimes (the iOS chrome view too, for Catalyst testability).
   Nothing blocks moving it (the harnesses already import the runtimes);
   the checksum pins and `HarnessLabelChrome*` tests move with it.
   (ac), (ad) Done: css-display/display-contents-root-background (add9de84, wave
   53) and css-view-transitions/column-span-during-transition-doesnt-skip
   (79be85be, wave 56: the snapshot is measured in place).

1. **Vertical-wedge residuals** (the wave-47 wedges are FIXED as
   mechanisms — W1 wave 48): (a) `css-break/background-image-006` **scores
   PASS on all three** (wave49-final web P 0.9990 · iOS P 0.9712 · Android
   P 0.9966, since wave48-final) **but both native cells are red-square
   degenerate passes** (A1#0: Android's 100px square is ~2/3 red with a
   small green block, iOS has a red right column plus a red stripe below;
   the ref is solid green with "no red"). Passing CORRECTLY needs multicol
   clone re-flow of content-bearing children — the documented
   `MulticolCloneMeasure.kt:102` bail, a mechanism gap with no currently
   FAILING carrier — and the fix will not move the pass column (the
   wave-48 headline "now PASSES on all three" is corrected in STATUS/the
   v6-14 note by the docs lane). (b)
   **`css-writing-modes/direction-upright-002`** still
   fails on both natives (item 59.25); web passes since wave 58 with a wrong
   picture (item 59.16). Web has real
   ruby elements since aa0be864. The two other tests this entry watched are
   settled on web and iOS: CSS2/borders/border-conflict-style-107 passes on web
   (0e1f2363) and since wave 58 on the natives, and
   css-tables/border-collapse-dynamic-col-001 passes everywhere (2e63d545).
   Still true: a rule of the static reader can act on a page that the post-load
   reader normally serves, because that reader sometimes gives up. A count over
   IR documents does not show it. (c)
   **`css-text-decor/text-decoration-inset-025` Android is a BLANK
   CAPTURE, not a tall render** (S6-14, CONFIRMED and widened). The PNG is
   390×9470 RGBA with ONE pixel value, `(0,0,0,0)` over all 3.69 M pixels,
   14 483 bytes — and it is scored like any other row: ssim 0,
   coverageRatioFailed, 99.83% mismatch (wave49-final android f 0.0000 cvF,
   frames [390,9470] vs ref [390,1230]). S6 confirmed it is the **only fully
   transparent capture among all 4305 wave49-final captures** (2870 of them
   RGBA), which is why the alpha-only predicate in
   `tools/titan/results/wave50-B5/blank-captures.json` finds exactly one. The
   boundary is the emulator's ~8192 px GPU render-target limit
   `VerticalRunIntrinsics.kt`'s own banner already records — the 7042 px
   `css-view-transitions/far-away-capture` Android capture directly above it
   is opaque white — and `ScreenshotManager.DEGENERATE_CANVAS_PX` (8192)
   logs the canvas on-device while nothing in `tools/` fails. **The 9470 px
   layout blow-up itself is still undiagnosed and could not be diagnosed
   this wave**: it needs Compose layout and `runtimes/compose` has no
   Robolectric, so the JVM suite can only exercise pure helpers. What is
   known: the container is a `columns: 2` multicol with 12 `inline-size:
   fit-content` children whose `<u>`/`<span>` chain carries unresolved `em`
   padding/margin/border; web lays it out at 750, iOS at 600, the ref at
   1230, and the Android/web height ratio of 12.63× is an outlier (next
   worst in the corpus is 4.67×). **The guard this test motivates is keyed
   on UNIFORM COLOUR, not on alpha** — see "Instrument decisions pending".
   (d) **Upright vertical text.** css-writing-modes/ch-units-vrl-001 to -006
   pass
   on all platforms since wave 56: a table cell now gets its row's writing mode
   and upright lines their own height (8bcc622c), and a turned run has no label
   padding (8cdea568). Examples:
   `wave56-final css-writing-modes/ch-units-vrl-001.html web P 0.9761`,
   `wave56-final css-writing-modes/ch-units-vrl-001.html ios P 0.9705`,
   `wave56-final css-writing-modes/ch-units-vrl-001.html android P 0.9661`;
   `wave56-final css-writing-modes/ch-units-vrl-005.html web P 0.9761`,
   `wave56-final css-writing-modes/ch-units-vrl-005.html ios P 0.97`,
   `wave56-final css-writing-modes/ch-units-vrl-005.html android P 0.9602`. -007
   and -008 cannot pass (item 59.52). `text-orientation` is inherited on both natives since e9167c38;
   that changed one document. `colspan` and `rowspan` are on the wire since
   3615244e, as optional keys of `meta.attrs`; they were not a v3 change.
   The natives read them since d52bc2fb. **Open:** a widget is not sized to a declared px box (it
   would move every passing widget cell; not priced). `ChUnitMetrics.cacheName`
   reads the loader outside the lock, so a font installed at that moment could
   leave one old width in memory. Record of wave 52:
   `tools/titan/results/wave52-vertical-wedges/_note.md`.
   (e) **Android `ch`: one gap left.** Done at the root in aaf676c5: `ch` is the
   font's real advance (`ChUnitMetrics.ADVANCE_PAINT_FLAGS`), and
   `ChUnitMetrics.fitSafePx` rounds up to a whole pixel. Always rounding down
   lost
   a line in css-overflow/line-clamp/block-ellipsis-023; rounding a length that
   already lies on a pixel lost css-writing-modes/ch-units-vrl-003
   (`tools/titan/results/wave52-gate/_note.md` section 3). The gap: a length
   that
   is exactly a whole number of pixels has no room to spare. The cell that
   showed
   it is no longer thin:
   `wave56-final css-writing-modes/ch-units-vrl-003.html android P 0.9661`.
2. **Counter/marker follow-ups from the Rule-43 unexclusion** (W2 wave 48
   unexcluded 15 of 28; the refusal list in `tools/titan/inject-wpt-block.mjs`
   `NATIVE_FONT_PARITY_REFUSED_TESTS` carries per-key measured scores):
   (a) ~~Android blank-paint bug: `counter-cjk-decimal` renders ZERO ink
   from IR~~ **DIAGNOSED AND FIXED in tree (wave 50, lane B3's
   `compose-pseudo-after-textfold.patch`, APPLIED), pending the gate.** It is
   neither a counter bug nor a font bug: Compose composed an ordinary
   element's generated content as a wrapper AROUND the host
   (`ContentApplier.ContentWithPseudoElements` builds `Row { before,
   content, after }`) where CSS 2.1 §12.1 / css-pseudo-4 §4.1 put the
   `::after` box INSIDE the originating element as its last child — which is
   what web does and what iOS's `PseudoTextFold.swift` does. Outside the host
   box the `::after` had to share the line with the host's own block box,
   which in composed-WPT capture takes `fillMaxWidth()`; a Compose `Row`
   measures unweighted children in order, so the host consumed the whole line
   and the `::after` `Text` was measured at `maxWidth = 0` — it still
   occupied the row (wrapping one grapheme per line, which is where the
   canvas growth came from) but **drew nothing**. `counter-cjk-decimal`'s
   components are `::after`-ONLY (17 of them), so the whole 390×696 Android
   PNG is one colour, white, with no ink anywhere — an honest scored fail
   (wave49-final android f 0.9407 cvF, aCoveragePct **0.000** exact, vs iOS
   P 0.9934 and web P 1.0000). Landed as `content/PseudoTextFold.kt` +
   `content/PseudoTextBridge.kt` (the pure declaration gate, byte-parallel
   with the Swift twin; anything outside the gate refuses the whole bucket,
   named through `PropertyTracker`) + an `afterFolded` parameter on
   `PseudoBucketExtractor` so a folded bucket cannot ALSO render through the
   wrapper, + the renderer seam. **`::before` is deliberately NOT folded** —
   it is composed first in the same Row, already lands adjacent to the host's
   content edge and renders correctly today; 55 corpus tests carry a
   before-only bucket and moving them is a device A/B, not a lane change.
   Blast radius, replayed over all 1435 per-test IR documents and
   independently reproduced by skeptic S3: **13 tests / 78 components change
   path**; the 3 remaining `::after`-bearing tests are refused by the
   declaration gate and do not move. **Net prediction +5 Android cells** —
   `counter-cjk-decimal` f 0.9407 → P, `attr-notype-fallback` f 0.9584 → P,
   `attr-style-sharing-4` f 0.9959 → P, `counter-reset-reversed-pseudo-001`
   f 0.9884 → P, `-003` f 0.9961 → P (S7 scored the iOS picture as the
   Android cell for each: 0.9934 / 0.9993 / 1.0000 / 0.9999 / 0.9999, and
   showed the Android canvas height alone is FREE — extending the iOS
   picture with a white tail leaves the score bit-identical, so the taller
   canvas cannot keep them failing). **The thin one is `counter-cjk-decimal`:
   0.0434 of headroom against an iOS→Android raster gap that measures 0.0171
   on one passing sibling in the same directory and 0.0614 on another.**
   Four currently-passing Android cells are at risk, each ≥0.021 above
   threshold and each GAINING ink the reference has
   (`display-contents-before-after-001/-002/-003`,
   `display-contents-dynamic-before-after-001`); `-003` is the
   double-changed cell — see 0(d). Two cells to WATCH rather than predict:
   `css-lists/counter-list-item` improves (the 33 `" N"` runs come back and
   the canvas should collapse 1990 → ≈959) but does not flip, because iOS
   fails the same cell on the bold `<h2>` (queue 0(g)); and
   `display-contents-dynamic-pseudo-insertion-001` is already failing while
   **over-inking 25×**, so adding the `::after` could worsen it.
   (b) `css-lists/counter-004`: the bake now writes a row of counter spans as
   one
   text (b6bca807), and the byte order mark at the start of the file is removed
   (73e95aec). Web and iOS pass. Android is scored and fails (item 59.44); (c)
   ~~adjudicate the three self-declared
   re-label candidates~~ **DECIDED (A12#5, retro R13 — pending in the retro
   PR)**: `armenian/css3-counter-styles-008`, `counter-suffix` and
   `css-lists/counter-004` leave the refusal list — the PNGs show non-font
   defects (armenian-008: both natives print "10000. 10000" on ONE line
   where the ref wraps the §7.1.4 fallback row; counter-suffix: every
   item's text painted twice "foo / foo" + ~~Korean and RTL marker rows
   missing on ALL THREE~~ **NATIVE-ONLY — web renders both correctly, see
   (c³)**; counter-004: ~~the zero-width wrap above~~ **80 spans → 80 line
   boxes, see (b)**). The adjudication itself stands; two of its three
   characterisations were corrected by wave-50 skeptic S6 and the corrected
   text is (c¹)–(c⁶) below. Accept
   the 6 honest native fails (armenian 0.9420/0.9423, counter-suffix
   0.8883/0.8901, counter-004 as in b). The other 10 keys stay
   (cjk-decimal-001 and arabic-indic-102 spot-checked: same glyph rows,
   plausibly face-bound). **Queued from it, as wave 50 re-measured each:**
   (c¹) **natives — armenian fallback-row line breaking** (unchanged: both
   natives print "10000. 10000" on ONE line where the ref wraps the §7.1.4
   fallback row; armenian 0.9420/0.9423). **Wave 52 (lane L6, adjudication
   A): `armenian/css3-counter-styles-008` is BACK on
   `NATIVE_FONT_PARITY_REFUSED_TESTS`** (`inject-wpt-block.mjs`) — its two
   native cells left the denominator at the closing gate as predicted
   (`wave51-fix … ios f 0.942` / `android f 0.9423` → unscored in
   `wave52-ship`; two of v6.18's 21 unmeasured-now); the line-breaking
   defect itself is unchanged and no longer scored. Web: T3 bakes the marker
   as the ref's own inline `<bdi>`-shaped span for an inside, childless item
   (`bakedMarkerPlan`; the `<string>` form wraps row 3 — measured). Held:
   `wave52-ship css-counter-styles/armenian/css3-counter-styles-008 web P
   0.9981` (f 0.9435; FAITHFUL — decimal `10000.` / `10001.` fallbacks,
   rows broken as the reference breaks them).
   (c²) ~~shared — counter-suffix doubled item text~~ **FIXED in tree (wave
   50, lane B4's autoclose patch, APPLIED).** `tools/titan/extract-fixture.mjs`'s
   `scanOwnText` never mirrored `walkChildren`'s `AUTO_CLOSE_TRIGGERS` rule
   (HTML Living Standard §13.2.6.4, optional end tags), so with no literal
   `</li>` the scan resumed INSIDE the child and the child's text was ALSO
   counted as the parent's own — every renderer painted `1. foo` then a bare
   `foo`. The doubling IS shared by all three platforms (20 ink row-bands
   against the ref's 12, so the duplicate is **8 bands, not the 12 the lane
   first estimated** — S7 measured `capBandCount` 20 / `refBandCount` 12 /
   `keptBandCount` 12 on every platform). Full-corpus differential: **10
   tests change, 51 components lose a duplicate `_text`, and the leaf-text
   sequence of all 10 fixtures is BYTE-IDENTICAL before and after** — no
   glyph is lost anywhere, only ancestor copies removed (skeptic S2 checked
   that no character present in any base fixture is absent from the tree
   fixture, over every changed document). Predicted: `counter-suffix` **web
   f 0.8867 → P ~0.98** (an unclaimed flip S7 found), natives → 0.90–0.93
   and still failing, where the reflow row is the OPTIMISTIC bound;
   `broken-symbols` **web P 0.9749 → 1.0000, iOS f 0.9486 → P 0.9713,
   Android f 0.9490 → P 0.9713** (+2 unclaimed, queue 11(c) closes);
   `background-color-animation-with-table1/3/4` **+7 — web + iOS on all
   three tests, plus ANDROID on table4** (Compose's table path suppresses
   the duplicate on table1 and table3 but NOT on table4, whose Android ink
   box is x[16–110] y[20–73] / 300 px against table1/3's 100 px; S7's column
   erasure scores P 0.9945 / 0.9943 / 0.9936 and leaves Android table1/3 at
   0.9998). **Count these cells ONCE**: lane B7's `table-duplicate-text.patch`
   is byte-for-byte subsumed by this one (S2: 0 of 2870 fixtures change when
   it is applied on top), so its "+6 measured-safe, +1–3 likely" is the SAME
   cell set. **DENOMINATOR WARNING**: retro R13 removed `counter-suffix`'s
   `native-font-parity` exclusion, so wave 50 scores two cells wave 49 did
   not — they land as NEW FAILS under `score-gate.mjs`'s NEWLY MEASURED,
   never as losses.
   (c³) **natives — the missing korean and RTL markers, which are NOT
   shared** (S6-07, CONFIRMED-WITH-CORRECTION; the old "all three platforms"
   wording was wrong). **Web paints `일, foo` / `이, bar` exactly as the ref
   and paints all four RTL markers**; both natives fall back to decimal for
   `korean-hangul-formal` and paint no marker on either `dir=rtl` list.
   Web's only residual on the RTL half is visual ORDER (the ref right-aligns
   `foo .1`; web keeps the marker left), not marker loss. **The iOS korean
   arm SHIPPED this wave** (`StyleEngine/lists/KoreanHangulFormal.swift` +
   `ListMarkerStyle.swift` + `ListMarkerText.swift`, `KoreanHangulFormalTests`,
   mutation-proved twice; exactly ONE corpus component declares a `korean-*`
   list-style-type, so exactly one test can move). **The Compose twin does
   not exist** — `grep -rn -i korean runtimes/compose/src/main/java/` returns
   nothing — and it is three edits, named by SYMBOL because the lane's first
   pointer named a file that does not exist (there is no `ListStyleType.kt`;
   skeptic S4 found it, fix lane F2 corrected the banner):
   `lists/ListStyleConfig.kt`'s `ListStyleType` enum (add
   `KOREAN_HANGUL_FORMAL` after `KATAKANA_IROHA`);
   `lists/ListStyleExtractor.kt`'s `typeFromKeyword` `when`, whose key must
   be the UNDERSCORED `"korean_hangul_formal"` because that function
   normalises `rawKeyword.lowercase().replace("-", "_")` before matching —
   the hyphenated wire spelling would never match; and
   `lists/ListStyleApplier.kt`'s `getMarker` `when`, one arm beside
   `KATAKANA_IROHA`. Until then the two natives answer differently for this
   keyword (iOS `일,`, Compose `1.`), which the Swift file's TWIN DIVERGENCE
   banner states rather than leaving silent. **The korean half is CLOSED in
   wave 52 (lane L6 T1)**: Compose `lists/KoreanHangulFormal.kt` (byte-parallel
   with the Swift twin; in-range negatives stated as unmodelled in its banner,
   the (c⁶) shape) plus the three arms above (`KOREAN_HANGUL_FORMAL`,
   `"korean_hangul_formal"`, the `getMarker` arm). The Swift
   `KoreanHangulFormal.swift` banner that still said Compose answers `1.` was
   re-trued in wave 55 (L5 D, 5bbc2a41: "TWIN — closed in wave 52"). The RTL
   markers are painted since wave 54 (M′, (c⁴)).
   (c⁴) **RTL markers are BLOCKED UPSTREAM — do not fix them in the
   **Wave 55 — the out-of-family rows FIXED** (L5: iOS `ListMarkerBidi` 2ca54bc8, `ListMarkerSuffixGap` outside and inside on both natives, iOS `tabular-nums` fc436181; obligation 0(e)): `wave55-final css-counter-styles/counter-suffix android P 0.9924` (FAITHFUL) and `ios P 0.992` — rows 3–6 and 9–12 the ref's, row 1's proportional `1` still DEGENERATE (the `[L]` report row; obligation 0(j)). Never count the iOS cell as fixed. History below.
   **Wave 54 — FIXED in the bake, as this item prescribes (L1 M′ b312c933 + Mprime-S1 d0b1f3e5, with hunk P 9fa9c5a8):** the outside `::marker` runs are owned by the bake ROOT (`tools/titan/bidi-marker-bake.mjs`), measured from its padding-box origin, so no native container sizes them; a re-parent is DECLINED (stamp `marker-not-baked`) when the item → root chain carries a non-initial paint effect. Device-probed before the gate (stage 1), [M] GEOMETRY OK on all three at every read since (`tools/titan/results/wave54-gate/geometry-final.out.txt:7-12`); the pictures read `foo .1 / bar .2 / foo .א / bar .ב`. `wave54-final … counter-suffix web P 1` (FAITHFUL), `ios P 0.9873` / `android P 0.989` — both natives still DEGENERATE on out-of-family rows (obligation 0(j)); the drop-M′ arm reads android P 0.9815 without M′ (`tools/titan/results/wave54-gate/final/ab-drop-Mprime.txt`). Never count the two native cells as fixed. History below.
   **Wave 53 — attempted upstream (L1 U2, a8ffd1c6) and REVERTED at the probe (b0edb788):** the bake was picture-correct on iOS and web but put the markers one row late on Android (`wave53-probe … counter-suffix android P 0.9793`, GEOMETRY WRONG); obligation 0(a)(1) carries the re-do rule (device probe + geometry gate first; hunk P as its own unit). The cells stand at `wave53-final … ios P 0.9802 / android P 0.9547`, both DEGENERATE.
   runtime.** Executed repro (Catalyst): for the verbatim
   `counter-suffix__0__4__0` `<li>`, `ComponentRenderer.isOutOfFlow(li)` is
   true, out-of-flow children go to `overlayChildren` / `positionedChildren`,
   and the marker branch lives only in the IN-FLOW children loop — so
   `meta.markerText` ("1.", present on the wire) is never painted. That half
   is a one-call-site renderer fix. **But painting it there would make the
   cell WORSE**: the same repro reads `Direction: LTR` off the RTL `<ol>`,
   because `tools/titan/bidi-bake.mjs` rewrites the bake root's `direction`
   to `ltr` on purpose ("the reorder is already in the coordinates") and the
   `::marker` is NOT part of the reordered text run — its SIDE is the one
   thing that still depends on `direction`. The ref hangs these markers on
   the RIGHT (ink x 133–145, item box ends at x 128); a renderer reading the
   wire would hang them on the left at x≈60, adding wrong ink while the
   right-hand ink stays missing. **Fix it in the bake**: it already emits
   each item's text as an explicitly positioned box and can measure the live
   geometry, so it should do the same for the item's marker, or preserve a
   marker-side signal. Census: exactly **4** components in the whole corpus
   carry `meta.markerText` together with `position: absolute|fixed`, all
   four in `counter-suffix`. **Now a DEGENERATE PASS on both natives (wave-52
   closing gate):** `wave52-ship css-counter-styles/counter-suffix ios P
   0.9802` / `android P 0.9547` (f 0.9285 / 0.9051) while the two `dir=rtl`
   lists still draw NO marker — a third of what the test asserts; the
   reviewers read the LTR markers now hanging in the padding (2(d)) and, on
   Android, Compose's korean arm (2(c³)) in the picture. MEASURED by arm `t5` (`tools/titan/results/wave52-gate/ab-t5.txt`): the hang is what moved both cells — without it
   ios f 0.9285 / android f 0.9030, with it P 0.9802 / P 0.9547 (obligation 0(a)). The
   reviewers also measured: Android places the RTL
   item text 48 px (one 3em padding) right of the reference; iOS's LTR Hebrew
   markers read `.א` / `.ב` with the period on the left (their guess: the
   marker string takes a first-strong RTL base direction instead of the
   list's) and `一、` carries a trailing space
   (`tools/titan/results/wave52-gate/cell-review.json`). Never count these
   two cells as fixed; obligation 0(b).
   (c⁵) `name-case-sensitivity` moved to item 59.10.
   (c⁶) **Compose `KoreanHangulFormal` negatives are unmodelled, and one pin
   asserts the wrong answer** (skeptic S4; a comment/pin honesty defect, not
   a render defect — unreachable from the marker path, where `index + 1 ≥ 1`,
   and zero corpus carriers). `expand(-1)` returns `"-1"` and `expand(-5)`
   returns `"-5"`, but `range: -9999 9999` INCLUDES those and the style
   declares `negative: "마이너스 "`, so the correct strings are 마이너스 일
   and 마이너스 오. The doc comment calls this "the DECIMAL spelling when the
   value falls outside the declared range" — it is not out of range — and
   `KoreanHangulFormalTests.testExpandCoversTheAdditiveTable` pins
   `expand(-1) == "-1"` as if correct. Model the negative, or say plainly
   that negatives are unmodelled and pin the refusal.
   (d) **Outside markers hang outside the box** (`ListMarkerOutsideHang`, wave
   52)
   and disc, circle and square have Chrome's size, height and spacing (794b3393,
   wave 56). Wave 57 repaired the Android gap (10586f5c), the
   three css-pseudo/first-letter-exclude tests, css-pseudo/first-line-and-marker and
   css-lists/counter-list-item on iOS. Wave 58 did counter-list-item on Android
   and markers of items that are not `<li>`
   (small limits are in item 59.20).
   (e) **Author `@counter-style` in the bake**
   (`tools/titan/counter-style-bake.mjs`,
   `tools/titan/counter-style-author.mjs`).
   Done, wave 56 included: valid setters of a script are applied before the
   markers are written (57f7ac63), and all seven valid setter tests pass on all
   platforms
   (`wave56-final css-counter-styles/cssom/cssom-pad-setter.html web P 1`,
   `wave56-final css-counter-styles/cssom/cssom-pad-setter.html ios P 0.9998`,
   `wave56-final css-counter-styles/cssom/cssom-pad-setter.html android P 0.9994`).
   **Open, no corpus
   carrier:** the Compose wiring of the hanging marker and of the empty item has
   no
   test that would notice its loss; `bakedMarkerListStyleType` does not guard
   against strings and CSS-wide keywords; the Swift
   `ListMarkerOutsideHangLayout` returns zero without a word when its input is
   wrong. The empty-item part and the extractor change F-E (0(a⁗)) belong
   together;
   never take back one alone.
   (f) **`css-lists/counter-reset-reversed-nested` ×3 passes with a WRONG
   **Wave 53 — FIXED on all three (L1 U1, 9df67ae3):** `wave53-final … web P 1 / ios P 0.9989 / android P 0.9852`, the list 3 / 2 / 11 / 9 / 8 / 1 as the reference (`lists-bakes.geometry.py` OK ×3; `wave53-gate/final/cell-review.json`). The extractor defect WAS the optional-end-tag rule: `findImpliedClose` (HTML §13.2.6.4.7) now closes an `<li>` only at a sibling in the same list scope. History below.
   picture on all three platforms** (`wave52-ship … web P 0.9506` / ios P
   0.9508 / android P 0.9509; obligation 0(b)). The test (`li { display:
   block }`, `li::before` counters, `ol { counter-reset: reversed(foo) }`)
   nests a three-item `<ol>` inside the second `<li>`; the per-test IR the
   gate extracted (vendored byte-verbatim at
   `tools/titan/results/wave52-gate/per-test-ir/css-lists/`; sha-256
   identical in the `wave52-final` and `wave52-ship` runs)
   slots the nested list's three `<li>` (Eleven / Nine / Eight) under the
   ROOT `<ol>`, leaves the nested `<ol>` empty, and DROPS the last `<li>`
   ("One") — so the list is flat and its counter values are wrong, where
   the reference reads 3 / 2 / 11 / 9 / 8 / 1 (the painted values were not
   read out). Extractor defect, not
   traced (the HTML optional-end-tag rule `AUTO_CLOSE_TRIGGERS` in
   `tools/titan/extract-fixture.mjs` closes an `<li>` at the next `<li>`
   opener — a first suspect only if it ignores the nesting). Its SECOND
   defect is FIXED: both natives also painted a native `1.`…`5.` marker in
   front of the authored counters — css-lists-3 §3.1 attaches the marker to
   the list-item BOX — and L6's outside hang moved that stray marker, which
   is the whole of the first closing attempt's loss here (`wave52-final …
   ios f 0.9424` / `android f 0.9425`). aaf676c5 gates both natives'
   parent-loop marker paths on `ListItemMarkerGate.displayTakesMarkerAway`
   (an authored `Display` that is not list-item; a baked `meta.markerText`
   still wins; pinned by `ListItemMarkerGateTest` / `ListItemMarkerGateTests`).
   The same gate touched `css-images/gradient/gradient-powerless-hue-*`
   (`li { display: flex }`) — still failing, 5(e).
   (g) **`ListOrdinal` still counts an `<li>` whose display is not
   `list-item`** — the KNOWN GAP in `ListItemMarkerGate.displayTakesMarkerAway`'s
   KDoc (both twins): css-lists-3 §4.6 increments `list-item` only on
   list-item boxes. No corpus list mixes the two kinds, so no ordinal is
   observably wrong today; a fixture mixing `display: block` and list-item
   `<li>` siblings is the pin to write first. Seen from the other side in wave
   56: boxes that are list items but not `<li>` were not counted; on pages with
   a first-letter or first-line rule they are since 5b2111ca, elsewhere not
   (item 59.20).
3. **Multicol float residuals** (W3 wave 48 closed seam 2 — the iOS
   slice-replay renders ref-exact rows):
   (a) **the converter/inline bake drops `<br clear="all">` — and it is an
   ALL-THREE defect worth 12 degenerate-pass cells, not 8 on the natives**
   (S6-04, CONFIRMED-WITH-CORRECTION; the previous entry understated the
   blast radius). Per-test IR for
   `floats-clear-multicol-000/001/balancing-000/001` carries no `Clear`
   wire, so ALL THREE platforms put the orange in column 0 where the ref
   puts it in column 2 — web y131-133 x50-119 (210 px) and y111-115 x50-119
   (350 px); both natives y131-133 x35-134 (300 px) and y111-115 x35-134
   (500 px); ref y161-163 x235-334 (300 px) and y171-175 x235-334 (500 px).
   **Web is additionally the wrong WIDTH** (210/350 against the ref's
   300/500). All 12 cells PASS on float-slice dominance (web 0.9890/0.9870,
   iOS 0.9871/0.9854, Android 0.9857/0.9839) — obligation #3's named
   exemplar, 12 cells. **The bake itself is written, differential-measured
   and PARKED**: `tools/titan/results/wave50-B6/br-clear-fold.patch`
   implements HTML Rendering §15.3's UA rule set for `<br clear>`
   (`[clear=left i]{clear:left}` / `[right i]` / `[all i],[both i]{clear:both}`,
   with `all` FOLDED to `both` because `clear: all` is not CSS and the
   converter degrades it to an untyped `GenericProperty` — verified through
   the converter CLI), in `buildNode`'s presentational-bake slot beside
   `uaLinkProps` / `uaHrProps`, with the same author-wins guard; differential
   4 fixtures of 2870, 0 `__ref` fixtures. **It must NOT be applied alone**:
   the fold puts `Clear: BOTH` on the `<br>` COMPONENT and drops its height
   20px → 0px, while Compose's `MulticolFloatStrip.factsFor` reads `Clear`
   off the strip CHILD's own property list — so a wire on the `<br>`
   grandchild (-000) or on the `<br>` trailing the floats inside
   `.container` (-001) is still ignored and the orange stays in the wrong
   column. Predicted result of applying it alone: the band moves from
   capture rows 131-133 to 111-113 and 111-115 to 91-95 — **ink moved, not
   ink fixed, with 12 passing cells at risk for no gain**. **The missing
   half is a CSS 2.1 §9.5.2 LINE-BOX clearance rung**: the `<br>`'s line is
   pushed to the relevant floats' bottom and the CONTAINING BLOCK'S HEIGHT
   grows to hold it (§10.6.3) — the box top does NOT move, which is why the
   existing `clear`-on-the-box offset jump cannot model it. It needs the
   child measured with a `minHeight` of (clearance line + the box's own
   trailing band − its offset), a `MulticolFloatStripMeasure` change that
   cannot be verified without a device. Worth having: 87 files elsewhere in
   `tools/wpt/css` carry a `<br … clear=…>`.
   (b) **Compose renders the 003/balancing-003 orange band w px too high,
   where w is the band's OWN width — and it is NOT strip-walk rounding**
   (S6-03, CONFIRMED; the previous "measured-height rounding in the Kotlin
   strip walk" is DELETED and would have led to the wrong fix). Measured on
   the wave49-final Android captures against the frozen refs: 003 Android
   y158-160 vs ref y161-163, w=3; balancing-003 Android y166-170 vs ref
   y171-175, w=5; both x235-334, both 300/500 px (wave49-final android P
   0.9881/0.9857; iOS is ref-exact). A strip error would be
   band-width-independent and would move columns 1–2, which are ref-exact,
   and the two siblings that put the border on the cleared box ITSELF
   (-002 / balancing-002, no nested child, no `height:0`) are Android
   ref-exact. **The mechanism is two Compose arms**: the shape is
   `.clear { clear:left; height:0 } > .bar { border-bottom: <w> solid orange }`,
   `SizingApplier`'s `LengthValue.Exact` arm hands the content FIXED 0
   constraints so `.bar` measures 0 tall instead of its CSS border-box w
   (css-overflow-3: `overflow: visible` content is not clamped by its box),
   and then `BorderSideApplier`'s `Side.BOTTOM -> Offset(0f, size.height -
   inset)` (inset = w/2) centres the stroke on −w/2, i.e. the half-open band
   [−w, 0). w = 3 and w = 5 reproduce the measured −3 and −5 exactly. iOS is
   exact because `.frame(height:)` positions and clips without shrinking the
   child. **The item belongs to `sizing/` + `borders/sides/`, not
   `columns/`.** Repair options and blast radius:
   `tools/titan/results/wave50-B6/queue-3b-band-shift.json` — the broad one
   (a declared height must not clamp an overflowing child;
   `wrapContentHeight(Alignment.Top, unbounded = true)` or equivalent) has a
   blast radius of EVERY explicit-height box in the Compose runtime and is
   device-gated; the narrow one (refuse to draw a side band outside the box)
   fixes the paint position but leaves the box 3–5 px short. **Do NOT shift
   `MulticolFloatStripPlan`'s offsets** — `MulticolFloatStripRefRowsTest`
   pins them at the ref's own rows, and skeptic S3 re-scanned both frozen
   refs at x=237 to confirm those pins. **Wave 52 (lane L6 T2): the narrow
   option is LANDED — paint-clamped in `borders/sides/BorderSideApplier.kt`**:
   a far-edge band of a box shorter than its stroke paints inside [0, w)
   (`innerEdgeStrokeCentre` for single strokes; `farEdgeBandCentre` for the
   double / groove / ridge lines, which the first cut MIRRORED — skeptic R1,
   fixed and pinned by `BorderSideTwoLineBandTest`, 0 of 53 wave51-fix
   two-line far-edge carriers in the changed range); the box itself stays
   3–5 px short, and the broad `height(h)` overflow fix stays a device A/B.
   **Tripwire held, no flip, as predicted**: the Android orange now sits at
   rows 161–163 (multicol-003) and 171–175 (balancing-003) — the reference's
   own rows (158–160 / 166–170 at `wave52-open`; T-L6 in
   `tools/titan/results/wave52-gate/tripwires-ship.txt`); `wave52-ship
   CSS2/floats-clear/floats-clear-multicol-003 android P 0.9968` (P 0.9881)
   and `floats-clear-multicol-balancing-003 android P 0.997` (P 0.9857). The
   paint position is fixed; what stays open here is the 3–5 px short box
   (the broad fix, device-gated).
4. **Inline-run wall, corrected map** (wave-48 W4 measured the briefed
   rings as no-ops: the br ring shipped in wave 47; the 75 tagless
   members are correctly-stacked BLOCK boxes. The UA-styled ring —
   i/em/cite/var/dfn + sup/sub with the Blink parent/3+1 / parent/5+1
   shift, twin `InlineSpanRing.shiftPx` helper, pinned both platforms —
   shipped instead). Remaining, in value order: (a) the
   **br-stacked-equivalent wall** — lifting it flips 29 hosts across 27
   tests, ~16 currently passing: needs a device A/B, never a blind lift.
   **Gap 3 is a real fault of its own:** an inline member that has only a
   `::before` text is dropped from a folded line, because `classify` reads
   `member.text` and the text lives in `pseudos.before._text`. Its old carrier,
   css-lists/counter-004, no longer needs the fold: the bake writes one text
   (b6bca807). Wave 57 did it for texts without a box (34e1c3b6) and for
   headings on Android (564368d5);
   (b), (b′) **Underlines.** How a parent's line reaches its children and lines
   under part of a text are done since d5ce1970 and 07c8f9e0; the rest is in
   item 59.42. Wave 56 repaired the
   heading face and margin (4e46f525) and the iOS fonts and offsets (861e8716);
   css-text-decor/text-decoration-subelements-002 passes on Android with it. For
   whoever takes subelements-003: iOS can draw a coloured line under one part
   (`Text` with `underline(true, color:)`), Compose spans cannot, so start with
   iOS;
   (c) **`block-ellipsis-032` on Android** passes since wave 58. Both twins of
   `InlineSpanRing` take white-space-only members with a background since waves
   50
   and 52. iOS and web pass. A pass on Android was predicted and missed in waves
   50
   and 52, and wave 56 left it alone. The reference removes the hanging white
   space
   before it places the "…" (css-overflow-4 section 4); no runtime does;
   (d) **Compose line-clamp-006/007 — the cross-block line-box census
   LANDED and its renderer seam is APPLIED (wave 50, lane B9); CLOSABLE at
   the gate.** `typography/inline/LineBoxCensus.kt` + `LineBoxCensusRuns.kt`
   + `LineBoxChildMetrics.kt` + `LineClampCapResolve.kt`, threaded through
   `StyleApplier.applyProperties`'s new optional `lineClampCapPx` and
   resolved in `ComponentRenderer` beside the existing `collapsedMargin` /
   `wptCaptureModeForSizing` threading. `simulate-lineclamp-census.mjs`
   replays BOTH cap models over all 1435 per-test IR documents (skeptic S3
   reproduced it): 34 carry a fixed-count `line-clamp`, 38 clamp roots,
   **exactly 3 roots change cap** — `line-clamp-005` 96→112 px (android P
   0.9615, stays P, box stops being 16 px short), `line-clamp-006` 160→192
   px (**android f 0.9446 → P**), `line-clamp-007` 96→192 px (**android f
   0.9409 → P**); the other 35 return the byte-identical wave-41 number. S7
   scored the iOS picture as the Android cell for both flips at **P 0.9822**
   — plausible with MODERATE risk, 0.0322 of headroom against an
   iOS→Android gap whose p90 is 0.0312. The seam's guard was a silent
   `runCatching{}.getOrNull()` when the lane shipped it; **fix lane F1
   (skeptic S3) made it breadcrumb** — `LineClamp[census-threw]` on
   `PropertyTracker` plus a `LineClampCap` logcat warning naming the
   component and the throwable, pinned by a `LineBoxCensusTest` case that
   executes a wire which really throws. Retro R3's sibling fix (Compose
   ignored the `ellipsis` marker component; `LineClampWire`,
   `LineClampMarkerSuppressionTest`) stands, zero pixel movers.
   (d′) **The `LineBoxCensus` twin banner understates the divergence — TWO,
   not one, and the second is unmeasured** (S6-15, REFUTED as written; the
   banner in tree now says TWO). (1) the stated `Unprovable` → uniform-cap
   fallback where Swift's `LineClampCensus` returns `.unbounded` (Compose
   maps every non-`Capped` verdict back to the uniform cap because on
   Compose the cap node also carries the block-axis ink clip that makes the
   discarded lines unpaintable, and 24 of the 38 roots land on an unprovable
   run while passing today); and (2) **Compose's `<br>` / `role ==
   "line-break"` arm in `LineBoxCensusRuns.childRun`, which returns a
   zero-line zero-height run, has NO counterpart in the iOS
   `LineClampCensusRuns.childRun`** — which has no tag or role check at all,
   so a `<br>` with the converter's stamped height is budgeted there as a
   monolithic box. Skeptic S3 mutated the arm out and **0 corpus caps
   moved**, so it is latent on this corpus: either port it to Swift or state
   the divergence in BOTH headers — and measure it, because no cell has been
   checked either way; (e) Compose
   baseline-shift is face-ascent-dependent (hard-coded Inter 0.96875) while
   iOS is exact points — watch sup/sub cells on device for the ~2px class
   (named limitation in `InlineSpanContent.kt`); (f) **Inline-run wall
   (wave 52 lane L9; `tools/titan/results/wave52-inline-run-wall/_note.md`).**
   **Wave 54:** the "fired F5 run bakes U+2010 even when `HyphenateCharacter` is on the wire" fallthrough is CLOSED — L3 U2-android (b5b721fd) makes the Compose pre-break fold paint the declared string (`HyphenateCharacterApplier.preBreakString`: `auto` keeps U+2010, a declared string verbatim; `SoftHyphenCuts` walks line boundaries against the U+00AD positions), the iOS twin U2-ios (20b65b57, `SpentHyphen`): `wave54-final css-text/hyphens/hyphenate-character-001 / -003 / -004 android P 0.9802 / 0.9792 / 0.9774` (obligation 0(b), 4(g)). The wave-53 "DEGENERATE by construction" label of those cells lived in `expectations.json` (`degenerateByConstruction`), not here; `adjudicate.mjs` R6 retired 8 cells from it at `wave54-final` on "→ GEOMETRY OK" (`tools/titan/results/wave54-gate/adjudicate-final.txt:135`). Still open: R1–R3, the two block-ellipsis note-only fallthroughs, the unpinned seam wiring (plus wave 54's own: dropping L3's seam-1 argument or seam-2 edits keeps the JVM / Catalyst suites green — `tools/titan/results/wave54-hyphenate-character/_note.md:352`), and `hanging-punctuation-inline-001` ios — still a THIN pass (`wave54-final … ios P 0.9555`, android f 0.9452) whose iOS space-less CJK one-line pin was queued, not done (PLAN §9 D19; radius 14 documents).
   Refuted half of the brief: "Compose never paints a block-ellipsis marker on
   any clamp in the corpus" — `placeholderOverflow` handed a bare
   `line-clamp` back `declared` = Clip. L9 F3 draws it on soft-wrapped runs
   (`DrawnLineClamp.cap`), and F4 bakes it into pre-broken runs on both twins
   (`GreedyLineBreaker.clampLines` / `clampHead` — css-overflow-4 §4.2
   word-level placement at space separators, ZWSP, soft hyphens and dashes;
   UAX #14 ID/SA opportunities DECLINE, logged once); F5: a taken soft hyphen
   fires the Compose pre-break (`PreBreakPipeline.tookSoftHyphenBreak`).
   `css-text/hanging-punctuation/hanging-punctuation-inline-001`: the fold
   (F1) is CSS-correct for a non-hanging UA but the replay predicted a SCORE
   LOSS on both natives (the ref hangs the bracket; android 0.9495 → 0.9454,
   ios 0.9756 → 0.9685). **Measured: the cell fell — Android to 0.9452
   (predicted 0.9454), iOS 2.8× the predicted drop**:
   `wave52-ship … android f 0.9452`; **predicted
   ios 0.9685, measured `wave52-ship … ios P 0.9555`** — still passing, 0.0055
   over the bar. Real
   progress there needs `hanging-punctuation: last` implemented (measure the
   paragraph without the trailing closing bracket; Compose would need a wider
   Text constraint, iOS a fixed-size label), not a fold admission.
   MEASURED by arm `f1` (`tools/titan/results/wave52-gate/ab-f1.txt`, exclude = `drop-F1.patch` applied, hashes in `build-hashes.txt`): F1 is what moved the cell — ios P 0.9756 → P 0.9555, android f 0.9495 → f 0.9452 — and nothing else: the other 94 css-text native cells are identical at |Δ| < 0.002. DECISION (orchestrator, deviating from the lane's rule above): F1 is KEPT — the fold is CSS-correct and the cell still passes on iOS; a score drop with no flip does not outrank picture-correctness here. `tools/titan/results/wave52-inline-run-wall/drop-F1.patch` stays as the reversible arm; `hanging-punctuation-inline-001` ios is a THIN pass (0.9555) on the wave-53 watch list.
   **Measured — the other predictions held**: `wave52-ship
   css-overflow/line-clamp/block-ellipsis-025 ios P 0.9709` (f 0.9495;
   FAITHFUL — four lines, the fourth holding only the ellipsis);
   `wave52-ship css-text/hyphens/hyphens-manual-inline-012 android P 0.9803`
   (f 0.9419; FAITHFUL — `Deoxy-` / `ribonu-` broken at the soft hyphens);
   every Android line-clamp host stays P (the "…" itself was not in the
   gate review, which looked at flipped cells only);
   `block-ellipsis-023` / `-024` android P 0.972 → P 0.9736, the named P → P
   movers (the first closing-gate probe lost them to an unsnapped `ch` —
   1(e)). **Open (skeptic, not fixed; 0 corpus
   reach each):** R1 `PreBreakPipeline.preBreak`'s `source = text` argument
   is unpinned (mutation SKK1 survives — add a rule-B-fired soft-hyphen clamp
   pin); R2 `markedLine`'s first-spelling token map is per display string,
   not per occurrence; R3 two em-dash cases (B2 × B2 treated as an
   opportunity; the break BEFORE an em dash not modelled); seam-1's call-site
   argument and seam-2's wiring (the four `blockEllipsisClamp:` arguments,
   `clamp:` into the pre-break, the `styledSpanText` band rebuild) have no
   unit pin; note-only fallthroughs with no breadcrumb (an author
   `block-ellipsis: "<string>"` is drawn as `…`; `max-lines` +
   `block-ellipsis: auto` answer "no marker"; a fired F5 run baked U+2010
   even when `HyphenateCharacter` was on the wire — closed in wave 54,
   above); the `GreedyLineBreaker`
   split is in 9(m).
   (g) **A soft hyphen in a run with NO space is never taken on Android —
   **Wave 54 — the residue CLOSED:** `wave54-final css-text/hyphens/hyphenate-character-001 android P 0.9802` / `-003 android P 0.9792` (from f 0.9301 / 0.9292 — no glyph / the bullet at every break as the ref; L3 U1 + U2-android + U3 + U3b, `hyphenate-character.geometry.py` PASS) and `hyphens-out-of-flow-002` web P 1 (L6 W1, obligation 0(c)); the wave-53 fixes hold (`hyphens-span-001` / `hyphens-out-of-flow-001` / `-002` android P 0.9937 / 0.9943 / 0.9943, iOS P 0.9968 / 0.9971 / 0.9971). History below.
   **Wave 53 — FIXED on Android (L2 F1 + F2, 205ab295 / 2c6ecea9):** `wave53-final … hyphens-span-001 android P 0.9937 / hyphens-out-of-flow-001 android P 0.9943 / -002 android P 0.9943`, every box "high-/way" (`soft-hyphen.geometry.py` OK; was "highwa/y", "h/ighway", "high/way"); the iOS pair flipped too (`hyphens-span-001` ios f 0.8652 → P 0.9968, `-out-of-flow-001` ios f 0.8935 → P 0.9971). Residue: `hyphenate-character-001` / `-003` android still f (0.9301 / 0.9292 — right breaks, hyphen glyph where the ref paints none / a bullet) and `hyphens-out-of-flow-002` WEB f 0.9411, a pre-existing web-runtime defect (obligation 0(c)). History below.
   three DEGENERATE passes** (obligation 0(b);
   `tools/titan/results/wave52-gate/cell-review.json`). F5's pre-break
   declines a run without a space (`PreBreakPipeline.preBreak`: `if
   (text.indexOf(' ') < 0) return identity`, leaving that case to the
   wave-21 whole-run gate), and Compose maps `hyphens: manual` to
   `Hyphens.None` (`TextWrapApplier`), under which Minikin ignores U+00AD —
   so a `high&shy;way` box in a `6ch` column breaks at a character with no
   hyphen. The scores rose with the box width, and not in one step.
   `hyphens-span-001` android flipped with the closing-gate `ch` fix (1(e),
   aaf676c5): `wave52-final css-text/hyphens/hyphens-span-001 android f
   0.945` → `wave52-ship … P 0.9532` (f 0.9166 at wave51-fix; all nine
   boxes read `highwa` / `y` where the reference reads `high-` / `way`).
   `hyphens-out-of-flow-001` / `-002` android had already flipped in the
   first attempt, before aaf676c5 (`wave52-final … P 0.9619` / `P 0.975`;
   `wave52-ship` P 0.9685 / P 0.982, from f 0.9218 / f 0.9291): in `-001`
   none of the seven boxes shows a hyphen (they break `highwa/y`,
   `h/ighway` or `high/way`); `-002` is `hyphens: auto`, and only boxes 1, 2
   and 7 read `high-/way`. Mechanism guess (reviewer, untraced): an abspos
   span inside the word splits it at the span's position, so the
   dictionary never sees the whole word. MEASURED by arm `ma`
   (`tools/titan/results/wave52-gate/ab-ma.txt`): M-A, with the closing `ch` fix present in both arms, is what moved the out-of-flow pair
   (`-001` android f 0.9218 → P 0.9685, `-002` f 0.9291 → P 0.982) and `hyphens-span-001` (f 0.9166 → P 0.9532) — obligation 0(a); `-001` is an M-A mover in
   `tools/titan/results/wave52-vertical-wedges/watchlist-additions.txt`,
   `-002` an M-A sizing-`ch` carrier on L8's at-risk list
   (`tools/titan/results/wave52-vertical-wedges/_note.md`). Fix directions:
   let a taken soft hyphen fire for a space-less run (or honour U+00AD under `manual` without turning on automatic
   hyphenation), and shape / hyphenate a word with its out-of-flow children
   removed. iOS fails `hyphens-span-001` / `hyphens-out-of-flow-001` (f
   0.8652 / f 0.8935) — check whether it shares the cause before staffing.
5. **Web tail residuals** (W5 wave 48 measured +14 web: contain-body ×8,
   lch/oklch %, degenerate calc, image(), contain-intrinsic bridge):
   The web-only failures listed here are done, all in wave 56:
   css-color/border-color-currentcolor (e5897bc7),
   css-sizing/aspect-ratio/abspos-016 (87b69e70), css-tables/colspan-004
   (3615244e) and css-overflow/line-clamp/discard/discard-multicol-003
   (978b6721).
   (a) ~~`tools/titan/extract-fixture.mjs` stamps 100×100 on `<hr>`~~
   **FIXED in tree (wave 50, lane B7's `ua-hr-separator-box.patch`,
   APPLIED), pending the gate — but the flip claim is +1 CERTAIN, +2
   CONDITIONAL, not the +3 the lane first wrote.** A rule-less `<hr>` matched
   no author rule and no own text, fell through `buildNode`'s "empty node"
   branch and shipped `{width:100px, height:100px}` where the browser paints
   a 2 px rule; `css-images/gradient/gradient-hue-direction` carries three of
   them (capture 390×**894** against the 390×600 ref, i.e. +294 = 3 × (100 −
   2) exactly; web f 0.6241 · iOS f 0.6235 · Android f 0.6230). The fix is a
   UA-origin bake (`UA_HR_PROPS`) in the same slot as the wave-30 UA link
   bake: `display:block; height:0; box-sizing:content-box; border:1px inset
   #eeeeee; margin-block:8px; overflow:hidden`. **The colours are MEASURED
   off the frozen ref, not guessed** — the rule at y=188/189, x16–373 is
   rgb(154,154,154) over rgb(238,238,238) with rgb(196,196,196) mitres,
   exactly `border: 1px inset #EEEEEE` under Blink's two-tone model, and
   skeptic S1 reproduced the `Dark(0xEE)` arithmetic independently to the
   pixel. `box-sizing: content-box` is stated explicitly because Compose only
   inflates a declared size by the padding+border band for an EXPLICIT
   content-box; without it the 0 px would be the frame height on Android and
   the rule would paint nothing. The bake is ATOMIC — any author declaration
   naming any key declines the whole box and stamps
   `ua-hr-separator-declined`, which is what protects
   `css-pseudo/active-selection-057` (the only one of the four `<hr>`
   carriers that passes today: web P 1.0000 · iOS P 0.9994 · Android P
   0.9986; its properties bag comes out byte-identical). Differential 4 tests
   of 1435, converted output validated against `schema/ir-v2.schema.json`,
   zero generic properties. **The re-scoped prediction** (fix lane F3 on
   skeptic S7's replay): removing the three 98 px displacements gives web
   **P 0.9521** but iOS **f 0.9491** and Android **f 0.9495** — the
   shift-only web copy still differs on 2148 px at maxDelta 101, exactly the
   3 × 2 × 358 px of missing separator rule. With the rule painted all three
   pass (1.0000 / 0.9970 / 0.9973), and S7's sensitivity band says ANY
   painted rule suffices (full-width 0.9952/0.9956, flat grey 0.9749/0.9753,
   one row only 0.9960/0.9963, pure black 0.9506/0.9510). **So the two native
   cells hinge ENTIRELY on the baked box actually painting on Compose and
   SwiftUI** — pinned by `UaHrSeparatorBoxTest.kt` and
   `UaHrSeparatorRuleRasterTests.swift`, but the device is the arbiter: at
   the gate, read the capture HEIGHT first (600 with a visible rule = flip;
   600 with no rule = iOS 0.9491 / Android 0.9495 and the wave gains one cell,
   not three). `direction-upright-001/-002` gain a ~2 px rule each; no flip
   claimed. The lane's earlier "zero pixels over 8, maxDelta ≤ 1" proof was
   true only over the gradient BANDS — a reminder that a band statement is
   not a frame statement; (b) and (c) are done
   since c4d37566 and b92500f4; (d) fallbacks-005 is UNPASSABLE AS SCORED (five
   tests share one solid-green ref whose prose is 001's — WPT authoring
   artifact; exclusion-lane decision, never a code carve-out; web honest
   loss 0.9144→0.9038 recorded); (e) done
   in wave 56. The old cause was wrong: the gradients were right and the labels
   stood in the wrong place, because a percentage in `translateX()` was dropped,
   an absolute label was not centred and list margins did not collapse
   (3d964a75,
   dee857a0); (f)
   color-mix in lch needs a static mixer (srgb→lch in ColorConversion);
   (g) css-contain/contain-content-004 on the natives is done since 98849cf5. Left
   from this
   entry: when `html` and `body` both declare a property, `propsForBodyRoot`
   decides by
   family and by document order, not by selector weight. No known carrier; (h)
   ~~native image() carries only the FIRST src~~ **DONE (wave 49,
   `ImageCandidateChain` on both natives; fallbacks-and-annotations
   002/003/004 P on all three — web 1.0000 / iOS 0.9990 / Android 0.9982).
   Re-verified and PNG-checked at wave 50 (S6-01, CONFIRMED)**: every capture
   paints 40 000 px of green at the ref's position with ZERO rgb(255,0,0) —
   honest passes, not red-square degenerates. **On 004 ALL THREE platforms —
   web included — paint the winning gif's (0,127,0) against the ref's
   (0,128,0)**, so that one-step-off GCT is not a native-only residual, as
   this entry and lane B7's note both used to say. No work was done in wave
   50 and none is needed; 005 remains 5(d); (i) **mask-image wire gaps**
   (wave-48 F1/S6 probes): `MaskImageValue.ColorStop` drops
   `positionLength` (every px-positioned mask gradient stop), and
   ImageNotation is absent from `mapToMask` so `mask-image: image(...)`
   drops the whole property; (j) **Wave 52 lane L1
   (`tools/titan/results/wave52-web-tail-colour-vt/_note.md`): F-A and F-B
   shipped.** F-A: `color(display-p3-linear | a98-rgb-linear |
   rec2020-linear …)` resolve to sRGB (`ColorConversion.displayP3LinearToSrgb`
   and twins — the parent space's matrix without the transfer decode — via
   three `ColorParser.kt` arms; 6 tests / 18 cells). F-B: on a solve-class
   view-transition bail with a clean drive, the MEASURED settled frame ring is
   stamped as the body-root canvas colour (`isSolveClassBail` /
   `applyBailFrameRingStamp` in `tools/titan/view-transition-bake.mjs`; the
   bail reason ends `(frame-ring … stamped)` or `(frame-ring null not
   stamped)`); a real headless drive of all 18 solve-class bails, run twice,
   stamps exactly the four `fractional-box-with-{shadow,overflow-children}-{new,old}`
   tests (12 cells). **Measured — every prediction held**: `wave52-ship
   css-color/display-p3-linear-001 / -002 / -003` web P 1.0000, ios P
   0.9989–0.999, android P 0.9981–0.9984 (+9, f 0.7959–0.9484; FAITHFUL);
   `css-view-transitions/fractional-box-with-{shadow,overflow-children}-{new,old}`
   web ×4 P 1.0000 and natives ×8 P 0.9975–1.0000 (+12, f 0.9739–0.9763;
   FAITHFUL); `display-p3-linear-004 / -005 / -006` ×3 P 0.9973–1.0000 (from
   0.9522–0.9568); tripwire T-L1 — the frame ring stamped on exactly the four
   fractional-box tests (`tools/titan/results/wave52-gate/tripwires-ship.txt`).
   **Open:** the
   `prophoto-rgb(-linear)` arm (no matrix; no corpus document); a window that
   knows
   about shadows, so that the fractional-box groups are baked and not refused;
   the
   converter rounds `rgb(100% 100% 100%)` to 254. The rest of the web tail is
   done
   in wave 56: html-becomes-fixed (7d0f2961, by the settled canvas colour; the
   class
   a script sets on `<html>` is still lost), scope-implicit-006-print (f12802d0,
   2db27acb), colspan-004 (3615244e) and the block caret (68d3d8ef). Only
   css-color/at-color-profile-001 is left (item 59.57).
6. **Open runtime bugs from the harness overhaul:** (a) ~~Compose
   transform-list~~ FIXED wave 48 (`TransformListComposer`, ordered §11
   product; exit-5 deletions done). Residuals after retro R1: pure-2D
   skew-bearing lists still accumulate per-kind on the legacy canvas route
   (skew meeting a 3D rotation or matrix3d now takes the exact 4x4 route,
   `takesMatrixPath.skew3D`); `decomposeMatrix2D` mishandles reflections
   on the matrix() path (pinned; no corpus carrier); the extractor's
   largest-axis rotate3d heuristic is superseded on the matrix path by
   `Rotate3dAxis` but remains on the graphicsLayer route. (b) ~~Android
   clips a transformed child's paint to its layout slot~~ **WRONG
   MECHANISM — it was never a clip (A11#0, FIXED retro R1, pending the
   gate)**: `StyleApplier.applyConfig` chains the transform (step 2) OUTER
   to the abspos offset (step 4), so every pivot was the child's local
   centre in the PARENT frame — (20,20) instead of (80,40) for the 40×40
   child at left 60 / top 20 — and the capture canvas edge caught the
   mis-pivoted diamond. Same mechanism on WPT: `css-transform-3d-rotateY-
   positive` Android x 86..205 vs ref 96..215 = left·(1 − cos 60°) = 10px.
   Fix: `TransformPivot` conjugates every route's pivot by
   `PositionApplier.resolvedOffset`; the three `nested-transforms.json`
   waivers now carry the measured mechanism and are the red test the gate
   deletes (exit 5). Known limit inherited from resolvedOffset: a PERCENT
   inset resolves only in the composed lane. The wave-49 obligation #3
   sibling (ancestor clip-path on abspos/blended children) is FIXED wave
   49 — clip-path-blending-offset Android 0.9566→1.0000. **Wave 50
   re-checked and confirms there is NO CODE LEFT TO WRITE here** (lane B8):
   both halves landed in the retro PR `747b28e4`, which is this wave's base
   commit — `transforms/TransformPivot.kt` conjugates every route's pivot by
   `PositionApplier.resolvedOffset` and the three `nested-transforms.json`
   waivers were rewritten to carry the measured mechanism so the gate deletes
   them as stale (exit 5), with `TransformPivotTest.kt` green in the retro's
   own sweep. 6(b) is pending the DEVICE GATE, not pending code. (c) ~~Android box-shadow ~2.4× over-blur (`MultipleShadowApplier.kt`)~~
   **the DIAGNOSIS is STRUCK; 6(c) is reduced to the REACH question, which
   stays OPEN** (wave 50 lane B8, independently re-fitted by skeptic S6 —
   S6-08 CONFIRMED on both halves; the matching `docs/STATUS.md` row is
   struck with the same evidence). The file attribution was wrong:
   `MultipleShadowApplier.kt` had **ZERO call sites since the initial
   import** (954b38e8), is in the retro's own dead-code census, and is
   DELETED in wave 50 — the live path
   (`ShadowApplier.applyFullShadow` → `OutsetShadowPainter` /
   `InsetShadowPainter`) has converted through `ShadowApplier.blurMaskRadius`
   since wave 2, including at `07f75ec9`, the commit whose probe produced the
   2.4× number. The magnitude does not reproduce either: the fitted Gaussian
   σ on the committed baselines is **web 7.32 / Android 7.50 / iOS 7.30
   against a 7.5 target on `024_Shadow_Colored`, with identical reach**, and
   web 6.18 / Android 5.44 / iOS 5.26 against 5.0 on `023_Shadow_Simple`
   (`tools/titan/results/wave50-B8/shadow-sigma-baselines.json`, re-runnable
   as `measure-shadow-sigma.py`; the live map is now pinned by
   `ShadowBlurSigmaParityTest`). **What is STILL OPEN and must not be closed
   as if it were the σ claim**: the 2026-08-28 probe measured an Android
   bottom-most shadow row of 123/131/131/120 against web's 93/101/109/90
   (box rows 30–70, blur 10, offset-y 10, spread −8/0/+8/−1 px). **That probe
   fixture was never committed, so the reach can be neither re-run nor
   refuted from this tree** — re-author it as a COMMITTED fixture and
   re-probe at a device gate before re-opening or closing the item. Two
   mechanisms that do widen an Android shadow's painted extent were repaired
   after that probe and are corpus-UNMEASURED: retro R6's border-box knockout
   + opacity attenuation (6(c′)) and retro round-2 F1's margin-box stripping
   (`ShadowGeometry.borderBoxRect` / `outsetShadowRect`). **Wave 52 (lane
   L10): the probe is RE-AUTHORED and committed** —
   `fixtures/properties/effects/box-shadow-reach.json` (4 × 100×40 boxes,
   `box-shadow: 0 10px 10px {−8,0,+8,−1}px`; its v1 `_expect` pins fill + box,
   and the spec-derived bottom-most shadow rows 56/64/72/63 sit in each
   `_expect.note` because the v1 oracle cannot assert a row position). Never
   rendered, no baselines, not on the gate set: the reach still needs a device
   read, and a v2 position oracle to become a test. (c′) **FIXED
   retro R6, pending the device gate** — the two css-backgrounds-3 §6.1 /
   css-color-4 §3.3 defects PR #95 deferred and never ledgered (A11#2 /
   A10#5): the outset shadow painted UNDER the border box and ESCAPED the
   element's opacity group (Android `*_Decorated` fill (150,110,132) / ring
   (52,152,219) vs iOS+web (139,54,54) / (40,95,141)). The outset path moved
   out of `ShadowApplier` into its own file,
   **`effects/shadow/OutsetShadowPainter.paint`** (verified in this tree
   2026-09-05): every layer now draws under `clipPath(borderBox,
   ClipOp.Difference)` — the css-backgrounds-3 **§6.1.1** knockout of the
   radius-aware border box — and its paint alpha is multiplied by the
   element's `opacity` (css-color-4 §3.3 applies opacity to the element as
   a whole, shadow included), threaded from `EffectsFacade.apply`. Pinned by
   `fixtures/properties/effects/box-shadow-opacity-knockout.json` (shown
   arithmetic) + `ShadowOpacityKnockoutTest`. Expect
   `filter-effects/backdrop-filter-box-shadow` Android (0.9823, PASS) to
   move toward iOS (0.9855). (d) ~~iOS overflow clip applied OUTSIDE the transform~~ **FIXED in tree
   (wave 50, lane B8), pending the gate.** SwiftUI's modifier chain wraps
   later modifiers around earlier ones, so `.engineVisibility` — the
   overflow-clip carrier, whose `VisibilityApplier` turns a clipping used
   value into `.clipped()` / `.clipShape(AxisClipRect)` — was applied AFTER
   `.engineTransforms`, and the clip rectangle was evaluated around the
   already-rotated content in the layout frame the transform never moved.
   CSS orders them the other way (css-overflow-3 §3 clips content to the
   element's own padding box; css-transforms-1 §6 then maps the element's
   whole rendering, clipped content included, into the parent's space). The
   shipped hunk moves `.engineVisibility(style.visibility)` to sit between
   `.engineClipPath` and `.engineTransforms` in `StyleBuilder.applyStyle`,
   and the Phase-8 comment now reads `1. mask · 2. filter · 3. clip-path ·
   4. visibility/overflow · 5. transforms`. Measured defect
   (`css-backgrounds/background-attachment-fixed-inside-transform-1`, whose
   `#outer` is 300×700 with `transform: rotate(45deg); overflow: hidden`):
   the iOS ink strip starts at cols **216–389** against web's 13–389,
   Android's 33–389 and the ref's 16–373 — exactly the element's
   un-transformed left frame edge (margin 200) instead of the rotated
   rectangle's leftmost tip — while its manifest row reads `ios-ref ssim
   0.9843 wptPass true`, a visibly wrong PASS of the A1#0 class. Blast
   radius, re-derived independently by skeptic S4 over all 1435 per-test IR
   documents with the css-overflow-3 §3.1 used-value coercion applied: **25
   tests / 33 components declare a transform AND an overflow; only 5 tests /
   7 components carry a CLIPPING used value**, and S4 RASTERISED every root
   of the four non-target tests under both chain orders and got
   **byte-identical SHA-256** on all of them (`rotateY(180deg)` is an
   involution about the frame's own centre line and `translateX(0px)` is the
   identity, so each maps the clip rect onto itself) — only the 45° target
   moves. Also moved, and worth naming because the comment list does not:
   the WHOLE `.engineVisibility` modifier changed side, so `visibility:
   hidden`'s `.opacity(0)` and `collapse`'s `.frame(0,0).hidden()` did too,
   and `.engineMotionOffset` went from inside the clip to outside it — S4
   censused both co-declarations and found **0** components declaring
   Visibility with a transform and **0** declaring an offset-path property
   with an overflow, so neither can move a cell today. Pinned by
   `OverflowClipTransformOrderTests.swift` (two Catalyst raster tests on
   converter-verbatim IR for the gate-net fixture
   `fixtures/combinations/radius-overflow-transform.json`: the self-rotate
   diamond AND the other half of the rule, that a DESCENDANT's transform
   still happens before the ancestor's clip), mutation-proved by the lane and
   again by S4. **The gate-only oracle it turns green**: that fixture's
   `ROT_SelfRotate_ClippedChild` `_expect.box` is the 99×99 diamond and its
   `_expect.waive.iOS` said in its own text "this waiver is the red test that
   the fix turns stale" — **fix lane F2 DELETED the waiver and rewrote the
   component note to past tense**, so if the gate still reports it stale the
   fixture edit did not land. **Pre-existing residual, named so it is not
   read as a regression**: `.engineFilter` and `.engineClipPath` are still
   INNER of the clip, so a `blur()` / `drop-shadow()` halo on an
   overflow-clipping element is cut at the padding edge although
   filter-effects-1 §8 lets it spill — zero wave49-final components declare
   both, so it is unmeasurable today. (e) **Out-of-flow rule-table parity: iOS
   `FixedHoist.split` deliberately diverges from Compose
   `CanvasRootHoist.shouldHoistToCanvasRoot`** on the nested
   inset-anchored ABSOLUTE clause (wave 34 "parity item", wave 35 B1;
   the "PARITY NOTE — A/B PENDING" block of `FixedHoist.split`'s doc
   comment in `FixedHoist.swift`, pinned EXPECTED-DIVERGENT in
   `FixedHoistTests`). **Its stated blocker is FALSE on the current wire**
   (A10#4, A4#0): the comment says the extractor drops `body > div
   {position: relative}` for css-writing-modes available-size-00x, but the
   wave49-final per-test IR for available-size-001/012 carries `Position`
   ×2 with `relative` (executed grep), and Compose's spec-correct clause
   PASSES both (wave49-final web P 0.9881 · iOS P 0.9771 · android P
   0.9791, flat since wave47-final — not the 0.8998 FAIL the comment
   cites). Chromium anchors the shape at the ICB (css-position-3 §3.1).
   Action: adopt the ICB clause in `FixedHoist.split` behind an A/B on the
   six frozen scan-oof2 carriers (both cells pass today, so this is a
   parity/correctness item, not a flip), correct the stale comment, flip
   the FixedHoistTests parity row from EXPECTED-DIVERGENT to parity — an
   EXPECTED_DIVERGENCE pin must carry a live reason or go.
   (x) **The two iOS exit-4s the wave-50 fixture net surfaced — resolved
   2026-09-15, one by a fix, one by an honest ledger.** (x¹)
   `fixtures/combinations/blend-isolation.json` 003_wrapper iOS-Android /
   iOS-web **SSIM 0.9492 · Δpx 0.60 % · ΔE95 0**: MECHANISM FOUND AND FIXED
   by the post-gate iOS lane — SwiftUI's `.blendMode(_:)` is an attribute
   that propagates to every leaf drawing operation, so a `mix-blend-mode`
   box blended its own label glyphs against its OWN background rect;
   compositing-1 §5.1 makes the element a stacking context whose own paint
   composites into one group first (§3.1) and only the group blends.
   `StyleEngine/effects/blend/BlendModeApplier.swift` now chains
   `.compositingGroup()` before `.blendMode`; pinned by
   `BlendGroupCompositingTests.swift` on a Catalyst raster proven
   byte-identical to the simulator captures it predicts (5/5 opacity-blend
   crops + both committed visual-test blend baselines at 0 px). Measured
   glyph colours: 003_wrapper iOS (97,193,242) vs web/Android (197,227,242),
   75 px; visual-test 087_BlendMode_Multiply iOS (23,8,10) vs web (24,19,33),
   59 px (the 087/088 iOS baselines refreshed this wave were captured
   WITH the fix in the tree and sit at 0 px vs web — the fix is on
   device). (x²)
   `fixtures/properties/effects/filter-sepia-amounts.json`
   006_Sepia_Translucent iOS-Android / iOS-web **0.9931 / 0.9930 · Δpx
   17.09 % · ΔE95 11.5**: NOT a render change — the live iOS raster is
   (95,117,129), the exact src-over composite the 2026-08-28 ledger text
   recorded, against web/Android's spec (90,92,95). The retro (R13) deleted
   the two ledger lines after re-scoring the COMMITTED iOS PNG, which reads
   (89,92,95) and never matched the live render (provenance: #126,
   2026-08-29 — a baseline seeded from a state that did not exist on
   device). Wave 50 RESTORED both lines with the live numbers (owner
   `ios-effects-filter-composite`, expires 2026-11-30) and re-baselined
   iOS__006 to the render the code declares (`FilterApplier.swift`'s
   sepia case: "plain source-over … the translucent case is a KNOWN iOS
   divergence"). THE FIX is still open and its constraint is measured: the
   complementary-opacities `.plusLighter` route fixes translucency and
   un-filters SwiftUI Text (filter-on-text.json pins that), so it needs a
   compositing route that preserves alpha WITHOUT flattening text — e.g. a
   `Canvas`/`GraphicsContext.filter(.colorMatrix)` pass over the element's
   own resolved layer. Lesson recorded in the standing constraints: a
   ledger line is re-measured against a LIVE capture, never against two
   committed PNGs.
7. **css-gaps residuals** (W7 wave 48 built column-wrap on both natives +
   iOS percent flex-basis; gate arbitrates 025/043/045/046 — wave49-final:
   025 P ×3, 043 P ×3, 045 web P 1.0 / natives P 0.9549, 046 P
   1.0/0.9951/0.9908): (a) ~~the gap-decoration line-band painter models
   lines as the UNION of item rects~~ **DONE (wave 50, lane B10, in tree on
   BOTH natives), pending the gate.** The union is the line box only while
   the items fill their line; `align-content: stretch` — the flex initial
   `normal` — grows every line into a definite container cross size
   (css-flexbox-1 §9.4 step 8) and the union then under-reports the line box
   at both ends. Measured, ref vs the wave49-final native captures
   (inclusive runs): 045's red column rule is at ref/web x76-80 and at both
   natives x72-76 — **4 px left**; 045's gold runs are 7–8 px short; 046's
   gold bands are at ref/web y73-77 and y134-138, iOS y70-73 and y131-135,
   **Android y70-73 and y132-135** — say "both natives" only on the first
   band, because their second does not agree (S6-16). The item rectangles
   are NOT in dispute: ref, iOS and Android place them identically to the
   pixel on both fixtures. The fix is a new pure module on each native
   (`columns/GapDecorationBands.kt` / `.swift`) rebuilding the §9.4-step-8
   line boxes from the SAME arithmetic the wrapping layout runs
   (`FlexWrapLines.stretchLines` / `FlexWrapPlan.stretchLines`), with
   `GapDecorationSegments.build` painting against those. **No renderer seam
   was needed** — re-running the shared pure function inside the painter
   reaches the same numbers, so nothing here is deferred behind a patch. What
   is taken on trust, stated plainly: the used cross gap, which cannot be
   cross-checked against the item frames (the identity `container = Σ
   lineSize + (n−1)·gap` holds for every gap once sizes are derived from it),
   so it is read from the same IR the layout reads and is `null` — refusing
   the whole rebuild — whenever the wire left it unresolved; everything else
   IS checked, and bands that do not contain the items they claim to describe
   fall back to the union with a `PropertyTracker` breadcrumb. **Blast
   radius: of the 48 scored css-gaps tests, exactly 2 change** — 045 and 046
   — every other inert BY CONSTRUCTION (nowrap, a positioning
   `align-content`, an auto cross size, or zero §9.4 leftover). Skeptic S4
   confirmed it EMPIRICALLY rather than by inspection, rendering all 48
   per-test IR documents through the real SwiftUI painter and SHA-256ing each
   raster with and without the rebuild: only 045 and 046 differ.
   **Predictions**: 045 natives P 0.9549 → ≥ 0.99 (margin gain, no flip);
   046 natives P 0.9951 / 0.9908 → ≥ 0.995; web unchanged and structurally
   immune (the web engine has no segment model — it emits the CSS longhands
   and the browser paints the rules). **Any movement on a css-gaps cell other
   than 045/046 is a REGRESSION**, not a side effect.
   (a′) **The two new band modules are NOT numerically parallel, and neither
   header says so** (S6-N3 + skeptic S4): Kotlin rounds every line extent,
   the gap and the container cross to `Int` before `FlexWrapLines.stretchLines`
   and distributes an integer share plus `+1` to the first `remainder` lines,
   while Swift stays in `CGFloat` through `FlexWrapPlan.stretchLines` and
   gives `leftover / n` to every line; the band cursor also starts at `0`
   (content-relative) on Swift and at `cross.start` on Kotlin. For 046 that
   is Swift `[0,56.67] [61.67,118.33] [123.33,180]` against Kotlin `[0,57]
   [62,119] [124,180]` — **up to 1 px of band edge on non-integral
   geometry**, which is exactly the Android-only second-band offset above.
   Each side matches its OWN layout, which is the property that matters, but
   the divergence is UNMEASURED on device: a gate lane should diff the two
   natives' 045/046 bands after the wave-50 gate. **CLOSED in tree (wave 52
   lane L10, 7(g))**: the Kotlin share is now the Swift twin's fractional
   `leftover / n` and both natives pixel-snap every rule rect; (b) `background-clip-content-box-002` iOS 0.9992 cF F: a
   decoded `.percent` flex-basis no nowrap path reads — likely free fix
   when CSSFlexLayout honours percent — **LANDED (wave 52 lane L10, 7(g))**; (c) iOS column-wrap stretch
   injection (no corpus carrier yet); (d) wrap-reverse ordering both
   natives (pre-existing TODO, now load-bearing for the routing gates);
   (e) **css-gaps distribution defects — SPLIT into three different
   problems; only one of them is a runtime defect** (wave 50, lane B10;
   S6-09 CONFIRMED the instrument half from the frozen bytes).
   **(e¹) 033 / 034 / 035 are ERASED-REFERENCE victims — do NOT spend a
   runtime lane on them until the ref is re-frozen.**
   **Wave 55 — the row rules' HORIZONTAL extent is now read** by the wave-55 copy of the probe (L7 U1, `tools/titan/results/wave55-plan/flex-zero-gap-rules.geometry.py`: five fakes the wave-54 probe passed read WRONG, `tools/titan/results/wave55-plan/flex-zero-gap-rules.geometry.out.txt`); 033 stays `wave55-final … ios P 0.9993 / android P 1`.
   **Wave 54 — FIXED on both natives (L4 GAP-android 788b6947 / GAP-ios efa97ab8, `GapDecorationSegments`: a zero-extent flex gap keeps its position for column-rule segments, css-gaps-1):** `wave54-final css-gaps/flex/flex-gap-decorations-033 ios P 0.9993` / `android P 1` (from f 0.94 / 0.94; web P 1), `flex-zero-gap-rules.geometry.py` gating rows PASS on both natives (each segment's vertical extent checked; the row rules' horizontal extent is not — obligation 0(m)); 034 / 035 stay P 1 ×3. History below.
   `capture-browser-ref.mjs`
   injects `:where(html, body) { …; background: #FFFFFF }`; canvas
   propagation already paints the page white from the ROOT's background, so
   the BODY half additionally paints an opaque box in the body's own layer,
   and CSS 2.1 Appendix E orders (1) root background, (2) NEGATIVE-z-index
   descendants, (3) in-flow block backgrounds — a reference that draws its
   decoration boxes as `position:absolute; z-index:-1` body children, which
   is exactly how the css-gaps `-ref.html` files after 032 are authored, is
   painted at step 2 and buried at step 3. Executed A/B (puppeteer, the
   repo's own launch args): chromatic pixels live vs the same sheet with the
   body half dropped — 033-ref **0 vs 5200**, 034-ref 0 vs 2500, 035-ref 0 vs
   4050, 036-ref 0 vs 2050, 037-ref 0 vs 2050,
   `hanging-punctuation-block-bound-001-ref` **0 vs 58 184**. Consequences:
   **033's native `P 1.0000` is blank-vs-blank** (S6 decoded the frozen ref
   to exactly two colours — white 211 500 + item fill (223,232,238) 22 500,
   zero rule ink — and both native captures to the SAME two colours at the
   SAME counts; web is the only platform that paints rules, 3000 blue + 2200
   red, and the only one scored f 0.9400); and **034/035 are not render
   defects at all** — all three platforms agree with each other at ≥ 0.995
   and fail the blank ref together (034 f 0.9458/0.9466/0.9466, 035 f
   0.9206/0.9220/0.9220). The instrument fix is a verified patch, deferred as
   a CALIBRATION — see "Instrument decisions pending". **RE-FROZEN (wave 52
   lane L12)**: on byte-identical captures (`wave52-calib`) 034 ×3 and 035 ×3
   go f → P (0.987–0.992) and 033 web f → P, instrument-only; 033 natives
   P → f as pre-registered; 036/037 rise to 0.991–0.996. At the closing gate
   (`wave52-ship`) 034–037 ×3 all reach P 1.0000 (Fix A's frame on top);
   `css-gaps/flex/flex-gap-decorations-033 ios f 0.94` / `android f 0.94` are
   HONEST_FAIL — the re-frozen ref paints the red / blue gap rules, the
   captures paint none (`tools/titan/results/wave52-gate/cell-review.json`) —
   the natives' missing zero-width-gap decorations are now this item's
   runtime work (wave-52 obligation 0(c)).
   **(e²) 006 is a writing-mode flex-axis defect, PRICED and declined.**
   `flex-gap-decorations-006` (passes on both natives since 5acd38b3)
   has a
   `writing-mode: vertical-lr` container, so css-flexbox-1 §4 makes the flex
   main axis the writing mode's INLINE axis — vertical — and the whole layout
   transposes; the refs and web do that, while both natives derive
   `mainHorizontal` from `flex-direction` alone (`FlexAxes.kt`'s
   `axes.mainHorizontal` on Compose, the `.gapDecorations(…, mainHorizontal:)`
   call in the SwiftUI `ComponentRenderer`), so the items lay out
   left-to-right, the red `column-rule`s stand vertically instead of lying
   horizontally, and the blue `row-rule` lies horizontally instead of
   standing. The montage is a clean TRANSPOSE of the ref, not a mis-measured
   band; Android additionally rotates the item TEXT while leaving the boxes
   horizontal, which is the same split from the other side. The fix is a
   writing-mode-aware flex axis — flexbox-wide, not `columns/`. **Priced
   before proposing** (`vertical-flex-census.mjs`, every component declaring
   `display: flex` and a vertical `writing-mode` on the same element): 11
   tests, 33 scored cells, **4 currently failing** — so the upside is AT MOST
   4 cells and the exposure is **27 cells that pass today** (4 `abspos-autopos-*`,
   3 `flex-abspos-staticpos-align-self-safe-*`, 2
   `flex-align-baseline-column-vert-*`, all P ×3, plus
   `css-writing-modes/forms/input-range-zero-inline-size` web P · iOS f
   0.9747 · Android f 0.9743). That trade is not worth taking blind: it
   belongs to a wave that OPENS with a gate.
   **(e³) ~~027 stays open and unexplained~~ CLOSED in wave 52 — the
   mechanism is confirmed on device**: all-three f 0.9012 / 0.9030 / 0.9085
   at wave51-fix → `wave52-ship css-gaps/flex/flex-gap-decorations-027 web P
   1.0000` / ios P 0.9997 / android P 0.9991, FAITHFUL on all three (items
   from x 68, the five column rules at x 118 / 178 / 238 / 298 / 358 as in
   the reference). Two causes, both fixed: the canvases dropped the declared
   body `margin-left` (lane L2 M1, 0(l′)) and both natives advanced past
   negative main-axis margins by inner size (lane L10 M2/M3, 7(g) — the
   Compose `FlexNowrapLine.Line`, unexecuted at lane time, ran here and on
   008); (f) **Compose
   bare-number `FlexBasis` wire read as PERCENT — PORTED retro R2 (A7#0)**:
   the Swift rule (`FlexboxExtractor.swift:238-240`, bare `.double/.int` →
   percent) now has its Compose twin in `ItemPlacementExtractor` +
   `FlexPercentBasisTest`; pending the gate; (g) **css-gaps residuals
   (wave 52 lane L10; `tools/titan/results/wave52-flex-nowrap-gaps/_note.md`):**
   7(b) the iOS nowrap path resolves a percent flex-basis (content-box,
   outer-size §9.7 — `CSSFlexMath.percentBasis` + L10's SwiftUI renderer
   seam) — background-clip-content-box-002; M2 both natives advance by OUTER
   size for negative main-axis margins (iOS `CSSFlexLayout` ungated; Compose
   via the GATED `layout/flexbox/FlexNowrapLine.kt`, 2 carriers: 008 / 027)
   and the gap anchors follow the painted box; M3 Compose overflowing
   shrink-0 lines no longer squeeze (same gate, which refuses an RTL line);
   7(a′) rule rects are pixel-snapped on both natives and the Kotlin band
   share is fractional (045/046). 6(c): `fixtures/properties/effects/box-shadow-reach.json`
   committed — the reach rows still need a device read. Open: 006
   (declined), 6(e), 6(x²), the legacy Compose `FLEX_ROW` route (unpatched;
   no gate carrier reaches it — inferred from the engine decision, not
   traced). **Measured — the flips held; two of the mover predictions
   MISSED**: `wave52-ship css-backgrounds/background-clip-content-box-002 ios
   P 0.9992` (f 0.9992, the colour veto had failed it on 8 900 red px; now a
   solid green square, ZERO red — FAITHFUL); `flex-gap-decorations-027` ios P
   0.9997 / android P 0.9991 (f 0.903 / 0.9085; FAITHFUL — 7(e³));
   `flex-gap-decorations-008 android P 0.999` (P 0.9646, predicted ≈0.9996);
   `-045 ios` P 0.9931 → P 0.9996; no L10 cell lost. **Predicted `-046
   android` to rise; measured P 0.996 → P 0.9947** (still P). **Predicted the
   snap to move 024/029/030/034–037/050 by ≤ 0.0014; measured rises of
   +0.0037 (029/030 natives) to +0.013 (035 natives, 0.987 → 1.0000 against
   `wave52-calib`), 024 ×3 to 1.0000 and 050 ×3 to 0.9997–1.0000** — all
   upward, and not separable here from L2's Fix A, which blanked the x
   374–389 overrun strip on the same tests (034's review).
   **Open (skeptic, not fixed; 0 corpus carriers each):** the RTL refusal's
   wiring has no pin — the seam's and the hook's `LocalLayoutDirection` reads
   can be replaced by `false` with every test green (V6/V7; the pure
   `engages(…, rtl)` refusal IS pinned); iOS reads a bare-number percent
   margin/padding as px (#2); the composable `Line`'s measure body is
   unpinned (#3); only the `shrink` and `trigger` gate clauses are pinned
   individually (#5); the gate's fit test ignores `box-sizing` (#6); non-px
   main-axis margins contribute 0 to the iOS `outer` and to both paint shifts
   with no breadcrumb while `MarginApplier` still paints them (#7); iOS M2
   (ungated) was not examined for RTL; file sizes in 9(m).
8. Vertical mechanism completion: multi-child balancing, clone-under-
   vertical, §8.3.1 horizontal collapse (wave-47 Z2 logged bails). Wave 56:
   iOS no longer plans a top and bottom collapse in vertical flow (11b6cbda); a
   real left and right collapse, and `composedRootHoistBand` for a vertical page
   box, stay open. ~~the
   upright intrinsic Int-overflow at ~2.1e9px summed advances~~ **DONE (wave
   50, lane B5, in tree)**: `core/renderer/VerticalRunIntrinsics.kt` now sums
   through `sumClampedIntrinsic` into `[0, INTRINSIC_SUM_CAP]` (262142 =
   `IntrinsicChannel.packableCap(Constraints.Infinity)`) — two
   `Constraints.Infinity` advances summed to **−2** as an Int and a negative
   intrinsic makes `Constraints` throw, killing the whole capture
   composition. Pinned by `VerticalRunIntrinsicsTest` (9 tests;
   mutation-proved — restoring the pre-fix `values.sum()` turns exactly the
   two new pins red, reproduced independently by skeptic S3). **Zero corpus
   carriers; no cell is predicted to move.**
9. Smaller: (a) **`visibility: collapse|hidden` — the iOS `collapse` half
   is FIXED in tree (wave 50, lane B11); the Compose twin is DELETED as dead
   code and re-queued; the mixed-descendants seam is SPECIFIED, not built.**
   The corpus carries **four** tests that declare `Visibility` and **zero**
   that declare `collapse` (neither in WPT nor in `fixtures/` — the only
   fixture-net `visibility` is `visual-test.json`'s childless
   `Visibility_Hidden` plus two control rows), so everything here is
   correctness and twin parity, not score. **Landed on iOS**:
   `StyleEngine/visibility/VisibilityBoxRules.swift` — the pure rule table
   (declared-vs-inherited resolution, the `collapse` box-type split, and
   `subtreeAlphaEquivalent`, the predicate the seam must consult) — plus the
   live fix, because `VisibilityApplier` used `.frame(width: 0, height:
   0).hidden()` for EVERY collapsed element, so an ordinary `visibility:
   collapse` div lost its layout on iOS while Compose kept it. CSS 2.2 §11.2
   removes only a table row / row group / column / column group; "for other
   elements, `collapse` is treated the same as `hidden`". Skeptic S4 executed
   the rule table through the real extractor on wire-shaped payloads and got
   exactly §11.2, both wire spellings of `table-column-group` accepted, a
   CELL treated as hidden, and the new box-type input provably not setting
   `touched`. **The Compose twin was written and then DELETED** (fix lane F1,
   on skeptic S1's finding that the 176-line `VisibilityBoxRules.kt` had zero
   references anywhere in the repo outside its own test while the Swift one
   IS dispatched). The reason is not tidiness: **Compose has no table-track
   removal path for the rule to dispatch INTO**, so wiring it would produce a
   `treatment` call whose `collapse` and `hidden` arms both end at the same
   `Modifier.alpha(0f)` — a dispatch that cannot render differently. **The
   Compose twin is therefore a queue item under the Compose table renderer**,
   where a real `table-row` / `row-group` / `column` / `column-group` removal
   first becomes expressible; re-deriving it is a 176-line file with a
   committed shape in this wave's git history, and the Swift file is the
   reference. **The mixed-descendants defect is NOT fixed and needs more than
   a call-site swap.** `css-view-transitions/capture-with-visibility-mixed-descendants`
   (passes on all platforms since 79be85be, which bakes its snapshot as flat
   boxes; the fault below now has no corpus carrier) has a `visibility: hidden`
   red 500×500 box whose child declares `visibility: visible` and is a green
   10×10 square that CSS 2.2 §11.2 says must paint: web paints it, **both
   natives do not**, because each hides with ONE subtree layer a descendant
   cannot escape (`interactions/InteractionApplier.applyVisibility` →
   `Modifier.alpha(0f)`; `StyleEngine/visibility/VisibilityApplier` →
   `.opacity(0)`). The manifest proves the square is the only native-vs-web
   difference on that test: `pairs.iOS-web.pixelMismatchedCount` is **exactly
   100** (= 10×10) at ssim 0.9973, while `iOS-Android` is 1.0000 / 0 px. The
   seam needs (1) an inherited-visibility ambient (`CompositionLocal` /
   `Environment`), because the wire does NOT carry a computed `visibility` on
   every component — `extract-fixture.mjs` ships it only through
   `ROOT_INHERITED_TRIGGER_PROPS` — so an undeclared descendant must inherit
   hidden and only a declared `visible` may escape; and (2) **self-ink
   suppression**: when `subtreeAlphaEquivalent` is false the hidden element
   must drop its OWN background / border / shadow / own text /
   `::before`+`::after` and still render children, which is a config-level
   rewrite in `ComponentRenderer` on both platforms, not a modifier. Call
   sites for whoever takes it: Compose `InteractionApplier.applyVisibility`
   (reached from `StyleApplier.applyConfig`) and the child render loop in
   `core/renderer/ComponentRenderer.kt`; iOS `VisibilityApplier`'s
   `.opacity(0)` branch and `Renderer/ComponentRenderer.swift`. No
   cell would move.
   (b) ~~`text-decoration` shorthand colour-function drop~~ **DONE (wave 50,
   lane B6, LANDED in the converter), pending the gate — and its target is a
   DEGENERATE PASS, so record the visible change, not a score delta.**
   `TextDecorationExpander.kt` carried two defects in one `when`: it tested
   only the `#` / `rgb` / `hsl` prefixes, so `text-decoration: underline
   oklch(…)` produced NO colour longhand at all (the identical defect
   `RuleShorthandExpansion` fixed in wave 24 for `column-rule`/`row-rule`);
   and `<'text-decoration-thickness'>`'s keywords were absent from the
   classifier, so `auto` fell through to the legacy "any remaining bare ident
   is a named colour" net and **OVERWROTE an already-parsed colour** —
   `text-decoration: green underline auto` expanded to
   `text-decoration-color: auto`, which every platform resolves back to
   `currentColor` — while `from-font` was dropped in silence (the hyphen
   fails the bare-ident regex). Every token now routes through the ONE
   syntactic classifier `ColorSyntaxClassifier.isColorValue`, and the new
   `else` arm makes the unsupported case loud. Converter suite 514 → 526
   (`TextDecorationShorthandExpansionTest` 8 + `ClearPresentationalHintTest`
   4; skeptic S5 re-ran `:converter:test --rerun-tasks` independently and got
   the same 526). **Blast radius exactly ONE test**, from both the lane's and
   S5's independent censuses over all 1435 per-test IR documents: 70
   `TextDecorationColor` wires, exactly one lacking an `srgb` block
   (`text-decoration-shorthands-001`, `{"original":"auto"}`), and ZERO
   `auto`/`from-font` thickness wires. **That test passes on all three today
   while painting a BLACK underline where it asserts a green one**: the ref
   paints 48 px of rgb(0,128,0)±8 on row 85 and web / iOS / Android each
   paint **0**, at P 0.9998 / 0.9990 / 0.9979 — 48 px of 234 000 sits far
   under the SSIM floor. The sibling `-002` paints 4800 green px on the ref
   and on all three captures, which is the control that says the pipeline CAN
   paint this colour. **So the gate must not read these three cells as
   "unchanged" — it must CONFIRM the 48 green px appear.**
   (b′) **The CSS-wide-keyword hole in that expander is wider than the
   `inherit` pin, and one behaviour changed this wave** (skeptic S5, recorded
   and NOT endorsed; fix lane F4 widened the pin to cover it): `initial` /
   `unset` / `revert` / `revert-layer` mis-expand the same way — they expand
   to a COLOUR longhand only — and `revert-layer` changed behaviour in wave
   50 (previously dropped outright, now `text-decoration-color:
   revert-layer`). Carrier count is honest: exactly **4** `text-decoration:
   inherit` declarations in all of `tools/wpt/css/**` and **none** inside the
   1435-test gate set; zero gate carriers for the other four keywords either.
   One queue line so it is not rediscovered.
   (b″) **`clear`'s invalid-value carriers, from the same lane's converter
   probe**: `left|right|both|none|inline-start` convert to a typed `Clear`;
   `all|up|object|inherit|ALL` fall out as `Generic {_unmapped:true}`
   passthroughs (verified through the converter CLI by B6 and re-verified by
   S5). That is why 3(a)'s bake folds `all` to `both` rather than forwarding
   it, and it is the reason `clear: all` can never be modelled by
   forwarding; (c) ~~the web test
   that cannot fail~~ **FIXED retro R10 (A8#0)**:
   `runtimes/web/tests/typography/SkepticFontShorthandLh.test.ts` pinned
   `font: inherit` with `not.toBe('normal')`, which `undefined` satisfies —
   it could not tell "forwarded" from "dropped" from "wrong". It now pins
   the ABSENCE the live wire actually produces (`'lineHeight' in
   buildStyles([])` is `false` — a CSS-wide keyword is runtime-dependent so
   the converter emits no LineHeight and the inherited `body.wpt-mode`
   line-height keeps applying), with the tolerant branch kept as an
   explicitly-labelled tolerance; (d) flex cross-axis
   auto-margin exemption (TODO in `FlexCrossStretch.kt`); (e) iOS
   `InlineRunFlow.swift` decorations guards carry the []-vs-nil twin
   divergence class the runs guards had (F5 flag; zero corpus impact);
   (f) ~~Android placeholder-floor under-size~~ **the CODE FIX IS APPLIED in
   tree (wave 50, lane B11); what remains is a GATE ACTION, plus a NEW
   width-axis defect found while measuring it.** The arithmetic, derived not
   remembered: `ComponentRenderer` chains `baseModifier` (padding is its
   innermost node), then `placeholderFloorMinSize`, then
   `borderContentInset`, and Compose measures outside-in — so the band is
   already inside the floor node and the padding is added outside it:
   `Android total = padding + max(content + band, minH)` against `web total =
   max(content + band + padding, 30)`. The floor subtracted padding **and**
   the band, i.e. `minH = 30 − padding − band`, giving `30 − band` whenever
   it binds; with `minH = 30 − padding` the two sides are identical. All
   three symbols live in
   `runtimes/compose/src/main/java/com/styleconverter/runtime/StyleApplier.kt`
   and are cited BY SYMBOL because every `path:LINE` in this wave's notes had
   drifted by the round-2 skeptics: `placeholderFloorMinSize` (the modifier
   the chain calls), `placeholderFloorInsets` (the pure inset math — padding
   only, deliberately NO `borderBandInsets` term, and that comment IS the
   fix) and `borderBoxFloorMins` (the pure floor math); the last two are
   `internal` precisely so `PlaceholderFloorBorderBoxTest` can pin them
   without a device. The old model reproduces every committed number
   (`26 = 20 + max(4, 30−24)`, `28 = 24 + max(2, 30−26)`), and the control
   components are exact because their padding alone already consumes the
   30 px floor, which is also why the fix cannot move them. **Exactly 3 of
   the 390 committed baselines change** — obligation #7 carries the ordered
   gate procedure, the expected boxes and the stop condition. **Corpus
   impact: zero** — the titan feeder captures in composed mode
   (`ScreenshotCaptureScreen.kt` provides `LocalWptComposedMode = true`) and
   `ComponentRenderer` skips the floor entirely there.
   (f′) **Residual NOT fixed by that change**: `ComponentRenderer.kt`'s
   `animatedSizeFloor` calls the same `placeholderFloorMinSize` from a chain
   position OUTSIDE `baseModifier`, where padding and band are BOTH already
   inside it — so there the floor should subtract nothing and today subtracts
   the padding, under-clamping an animation-supplied width/height by it. Zero
   fixture carriers, zero corpus carriers. Needs its own call-site-aware
   entry point.
   (f″) ~~**NEW — iOS draws the synthesized placeholder label at HALF the
   width web and Android draw it at**~~ **CLOSED by construction (wave 51
   PR 3)** — no platform draws a placeholder label inside the box any more;
   the harness label is capture-frame chrome truncated against the FRAME
   width on all three (decided-PR (A) above), so the per-component width
   channel that produced the 50×30 iOS ink box is deleted. The record of
   the defect follows. (Original text:) iOS drew the synthesized placeholder
   label at HALF the width web and Android drew it at, and NO ledger line
   named a width divergence (skeptic S7 re-measured the committed baselines from scratch;
   S6-13 CONFIRMED). Ink boxes: `090_Button_Primary` web 115×30 / Android
   115×30 / **iOS 50×30**; `091_Button_Outline` 115×30 / 115×26 (→ 115×30
   after the fix) / **50×30**; `105_Edge_DeepNesting` the same;
   `097_Glass_Effect` 100×42 / 100×42 / **50×42**; control `094_Input_Field`
   200 wide on all three, because the label fits and is not clipped. A **65 px
   width divergence** on three components (35 px on 097): web and Android let
   the label overflow the box, iOS truncates it at the box edge ("BUT" /
   "GLAS"). It is a HARNESS placeholder, not a CSS property, so **every
   cross-platform number read off these four components is measuring the
   label rather than the style** — and it is independent of the height bug
   9(f) fixed. The ledger consequence is in obligation #7; decided-PR (A) is
   its natural home; (g) ~~Android `align-items` applied as Box
   `contentAlignment` on NON-flex containers~~ **DONE (wave 51 PR 2, commit
   e88dec76)** — the block-flow fallback Box in `ComponentRenderer.kt` is
   `Alignment.TopStart` unconditionally and the callerless
   `AlignItems.toBoxAlignment()` is deleted (A11#8: `align-items: end` had
   put Layout_C01_AlignContent's content bottom-right, `center` had centred
   Layout_TextBlock's). Measured on device, `fixtures/fidelity/layout.combos.json`
   on all three platforms, before → after: Layout_C01_AlignContent
   iOS-Android **0.9018 → 1.0000**, Layout_TextBlock iOS-Android **0.8911 →
   1.0000** and Android-web **0.8912 → 1.0000**; no other component moved
   (22 components × 3 pairs). C01's Android-web went 0.9168 → 0.9067 and
   its iOS-web stayed 0.9067: Android now matches iOS pixel-for-pixel and web
   is the odd platform there through its label spill — decided-PR (A)'s
   half, not this one's. Pin `BlockBoxAlignItemsTest` (source scan;
   mutation `TopStart → Center` executed, one test red); (h) **iOS
   `calc(var(--u)*10)` standalone** resolves to 50px where web/Android give
   `auto` (358) — `fixtures/fidelity/tokens/calc-units.json` 008_tokenMath
   (A11#13; align the calc(var()) fallback semantics across twins); (i)
   **iOS `offset-rotate: reverse`** sign — `layout.combos` 013 (`offset-path:
   ray(45deg)`) iOS 0.93 vs Android==web 0.9982 (A11#13); (j) **Compose
   `offset-path` shapes other than `ray()`** are dropped SILENTLY
   (`StyleApplier.kt`, the motion-path block whose `if` tests
   `config.offsetPath.offsetPath is OffsetPathValue.Ray` — :583 after wave
   50's B9 seam moved the file, so cite it by that expression — the block
   guards on
   `config.offsetPath.offsetPath is OffsetPathValue.Ray` and every other
   `offset-path` value falls out of the `if` with no tracker breadcrumb,
   though css-motion-1 **§2.1** admits `<basic-shape>`, `<url>` and
   `<coord-box>` alongside §2.1.1's `ray()`; pairs-05 015
   `polygon(...)`: natives static, web at the path start) — implement or
   log the unsupported variant via
   PropertyTracker per the no-silent-fallthrough rule (A11#10; the
   background-clip:text and min/max-clamp halves of that finding are FIXED
   retro R6/R2: `ColorExtractorBackgroundClipTextTest`,
   `SizingMinMaxClampTest`); (k) **width-less multicol containers fill the
   canvas on both natives** (`MultiColumnApplier.kt:435 fillMaxWidth`;
   `columns.combos` 004_Columns_Decorated natives 390px vs web ~60px, 0.49)
   — shrink-to-fit like every other harness component, or declare the
   convention and pin it; and **native canvas height ignores negative top
   margins** (pairs-01 034 / pairs-05 018 / spacing.combos 003: web canvas
   10–20px shorter with identical box positions) (A11#15); (l) **native
   runtime bugs hidden behind the extraction wall** (A12#6, all
   `scoreExcluded` under requires-script-mutation(+scroll), so no score
   moves): iOS draws SQUARE double rings around the green disc where the ref
   and web have circular ones (border-radius missing on the ring/clip of a
   scroller with `background-attachment: local` — attachment-local-
   clipping-color-1/2/4/5, ios raw 0.836–0.945); Android clips the ring to
   arcs (android raw 0.934–0.946); display-contents-dynamic-pseudo-
   insertion-001 iOS 0.912 / Android 0.945 colour+coverage. Evidence:
   `tools/titan/results/retro-2026-09-04/excl-detail-wave49-final.out` and
   the wave49-final manifests; (m) file-size cleanups
   (`BackgroundImagePropertyParser.kt` 420 lines, `BackgroundImageExtractor.ts`
   593, `TransformApplier.kt` 1008 after R1 — split lane). **Wave 52 adds
   (`wc -l` on the integrated tree, against CLAUDE.md's split-past-~300
   rule):** Compose `borders/sides/BorderSideApplier.kt` **636** after L6's
   T2 + R1 fix — split by value family (single strokes vs the double /
   groove / ridge line plans); L2 `apps/android-harness/…/screenshot/UaBlockMargins.kt`
   669 and Swift `spacing/ComposedRootStack.swift` 674; L3 Swift
   `Renderer/FixedHoist.swift` 538; L9 `GreedyLineBreaker.swift` 566 / `.kt`
   463 (move `Clamp` / `clampLines` / `clampHead` / `markedLine` /
   `drawnClamp` into a `BlockEllipsisClamp` beside the breaker); L8
   `table/TableBoxTree.kt` 533 / `.swift` 318; L10 `CSSFlexLayout.swift` 429
   and `GapDecorationsPainter.swift` 303; L6 web `runtimes/web/src/renderer/NodeRenderer.ts`
   432 and `tools/titan/counter-style-bake.mjs` 447; Compose
   `spacing/ChUnitMetrics.kt` **350** after L8 (270) plus the closing-gate
   fix aaf676c5 — split the horizontal advance probe and `fitSafePx` from the
   vertical-metrics half. Past the ≤ 200 target, under 300: L3
   `ContentsUnboxing.kt` 214 / `.swift` 206 and their tests 228 / 233; L7
   `AbsposStaticAlignment.swift` 279 / `.kt` 209; L8
   `VerticalTextFlowLayout.kt` 236; L10 `GapDecorationHook.kt` 222,
   `GapDecorationBands.kt` 224; L2 `ComposedCanvasMarginTest.kt` 205; the
   closing gate took `lists/ListItemMarkerGate.kt` / `.swift` to 214 / 216
   (from 170 / 176) and `ChUnitMetricsTest.kt` to 264.
10. **Corpus expansion — recommendation DECIDED, execution open** (wave-48
    W8 arithmetic): Option B — add css-shadow (A-pool 106), css-align
    (54), compositing (48) at depth-48 = +144 slots, +10% gate time,
    ~2.0 discriminating web cells per +1% gate vs 0.45 for depth-96;
    each section carries a named open bug (6c over-blur, align-self,
    the PR-#126-disturbed blend/clip area). Budget triage: ~250
    font-parity-tagged docs outside the current sample now arrive
    SCORED (the Rule-43 gate is per-test, decline-on-unknown). Also:
    hanging-punctuation ×2 are impossible passes (Chromium doesn't
    implement it) — exclusion candidates that would remove 2 permanent
    web fails from the honest denominator (wave49-final block-bound-001
    0.7567/0.7440/0.6796, inline-bound-001 0.8467/0.6789/0.6176).
    **Do NOT exclude `hanging-punctuation-block-bound-001` before the
    erased-ref calibration lands**: its reference is one of the six scored
    match-targets the injected body background ERASES (wave 50, lane B10 —
    58 184 chromatic pixels erased, the largest of the six), so its current
    three-platform disagreement at 0.68–0.76 is measured against a blank
    picture. After the ref is re-frozen the three platforms disagree with
    EACH OTHER, which makes it a real render defect and actionable for the
    first time rather than an exclusion candidate. See queue 7(e¹) and
    "Instrument decisions pending". **The calibration landed (wave 52 lane
    L12)**: its ref is re-frozen; the cell stays f and is now actionable (the
    web and Android captures wrap the 。). **Wave 56:** shadow pages are read now
    (f12802d0). Six shadow tests outside the corpus are candidates; one of them
    failed on web in the lane's trial (item 59.60). Chrome has no
    `hanging-punctuation`, so the three tests stay in
    item 59.57.
11. **Untracked native/web fails with named mechanisms** (A10#10 — named
    as deferred in corpus notes or commit bodies, never queued; all
    wave49-final, flat since wave47-final unless noted):
    (a) `css-lists/counter-list-item` is done on iOS since 0f4e0a8b and on Android
    since wave 58; (b)
    ~~`css-flexbox/align-items-007` natives f
    0.9974/0.9966 cF — the red `<img>` painted over the abspos green~~
    **DONE (wave 52 lane L2 T3, 0(l′))**: `wave52-ship
    css-flexbox/align-items-007 ios P 0.9974` / `android P 0.9967`, FAITHFUL
    (the positioned green box paints above the `<img>`, zero red); (c)
    `counter-style-at-rule/broken-symbols` now fails on BOTH natives (iOS
    0.9486, Android 0.9490; wave 41 recorded only the Android −1). **Both
    are predicted to FLIP by lane B4's autoclose (2(c²)) — an unclaimed +2
    the lane did not argue for**: the web capture prints `1. Should have "1."
    as bullet point.` TWICE where the ref prints it once (a degenerate pass
    at P 0.9749), and S7 erased the duplicate line and scored web **P
    1.0000**, iOS **P 0.9713**, Android **P 0.9713**; (d) done
    (978b6721); (e) `hyphens/hyphenate-character-005` is right
    since 5f35add0 and 96adbba7; (f) `css-color/currentcolor-001/-002`
    Android 0.8957 — FontSize `{type:percentage}` was not resolved against
    the inherited size before it became the em basis (A3#0; **retro R3's
    seam patch is APPLIED in this tree — `DynamicValueResolver.kt`'s
    percentage envelope (11 `percentage` sites) +
    `runtimes/compose/src/test/.../core/variables/FontSizePercentageEmBasisTest.kt`
    (4 tests), verified 2026-09-05 — 96×96 → 192×192 box, predicted Android
    flip pending the gate; iOS 0.9990 P / web 1.0000 P must not move; 6
    carriers, the other 4 score-excluded**); (g) the css-gaps cells in 7(e);
    (h) **Wave-52 plan findings: all done in wave 56 but one.** T8 inline tags
    as
    blocks (57cb5e81, 0e1f2363). T9 LCH ramps (c9f7c56b; the natives had cut
    each
    stop to sRGB before the ramp, Compose did have a ramp module,
    `GradientRamp`). T10 anonymous tables (07b5f60e). T11 absolute table
    (5064878e). B `::marker { content: none }` (607caf6d; the "second defect"
    was
    the same one). C shadow trees (f12802d0; the native list still stands about
    16 px
    high). T2-children, an empty child inside a margin collapse, was built in
    wave 58 (css-tables/anonymous-table-cell-margin-collapsing is right on all three).
12. **Feature briefs that exist only in corpus notes** (A10#10): css-logical
    "residual is orthogonal-flow" + the "direction half" of orthogonal flow
    (corpus-v6-1/v6-2, W6 "deferred"); css-ruby / css-inline "briefs on
    file" (v6-1 — the files were session artifacts, gone: re-mine from the
    wave49-final PNGs before staffing). Wave-38 N7's five unrepaired
    classes — C1 margins-in-fill-width, C2 undeclared-display inline box,
    C3 Android flex min-content, C4 the four css-masking clip-path gaps, C5
    selectors text-metric — are recorded only in the surviving pointer
    `tools/titan/results/wave38-N7-native-tails.json` field `notFixed`
    (its `_diag38/N7/classification.json` is gone); re-classify from the
    current gate before acting.

## Instrument decisions pending (decide, then execute or Park — never drift)

- ~~**The successor to the novel-ink veto**~~ **DECIDED AND EXECUTED (wave
  50, lane B12): built, pre-registered, MEASURED, shipped DISARMED — and the
  recommendation recorded is to STOP pursuing a scalar veto over the pass
  column.** `tools/titan/degenerate-veto-probe.mjs` implements obligation
  #4's named displacement-aware denominator: a divergent pixel where the
  capture painted is *explained* when some translation of at most R = 4 px
  carries reference ink OF THE SAME COLOUR onto it, and symmetrically a
  divergent pixel where the reference painted is *dropped* when no such
  translation carries capture ink onto it; the canvas is DERIVED as the
  reference's modal colour, never asserted, so nothing in the module names a
  hue, a channel or a test. R = 4 px is four times the largest rasteriser
  jitter measured in the sample itself. It is wired into
  `tools/titan/inject-wpt-block.mjs` — the block is computed and stored on
  every `<platform>-ref` diff for triage — and it can change a verdict ONLY
  under `TITAN_DEGENERATE_VETO=1`, pinned in both directions in
  `inject-wpt-block.test.mjs` and mutation-proved against `isArmed()` forced
  true. Measured ONCE, on obligation #3's committed 100-cell sample:
  **precision 0.9286 (13 true / 1 false), recall 0.3714 (22 missed)**, FP
  1.5% of the 65 hand-correct cells (2.4% among the 42 that genuinely
  differ). **The pre-registered 95%-recall bar fails conclusively** — the
  UPPER end of the recall interval is 53.7%, so it is not a sample-size
  artifact. Skeptic S6 re-derived the confusion matrix from the PNGs and S5
  recomputed every published figure from the raw blocks; both reproduce
  exactly. The structural reason is the durable finding: of the 22 missed
  defects **15 bind on the FRACTION bar, not the mass bar** — for a typical
  wrong render in this corpus the MAJORITY of the disagreeing pixels are
  explained by a small rigid translation of reference ink. The committed
  post-hoc sweep (reported, explicitly NOT adopted, because a rule chosen
  after seeing the table is not a measurement) shows no operating point of
  the metric family clearing 95% recall at usable precision. **Decision:
  keep it as a triage stamp; do not arm it; do not retune the bars; spend
  the next instrument effort on the mechanism families 0(j)–0(n) and on the
  two denominator problems below.** If a later wave widens or arms it, the
  first optimisation is an early-out once `divergentInkPx` exceeds the
  threshold — the per-cell cost tracks that count almost exactly (6.8 ms
  average over the 144 `css-tables` cells, 35 ms worst there, 985 ms on the
  390×9470 `text-decoration-inset-025` Android capture).
- ~~**The blank-capture guard — DECIDE IT, and key it on UNIFORM COLOUR, not
  on alpha.**~~ **DECIDED AND EXECUTED (wave 52, lane L12-A): a TRIAGE STAMP
  plus a loud listing; scoring UNCHANGED; the exit-7 capture-failure form
  DECLINED, reason recorded.** The predicate is keyed on UNIFORM COLOUR as
  this item required: `inject-wpt-block.mjs` stamps `captureUniform:
  [r,g,b,a] | null` on every `<platform>-ref` diff, computed on the raw
  decoded capture BEFORE `padToCanvas` (so the one fully transparent
  capture, `text-decoration-inset-025` Android, and a solid-white or
  solid-green one are the same class), plus `blankCaptureVsInkedRef`
  (`computeBlankCaptureVsInkedRef`: uniform capture ∧ ref `bCoveragePct ≥
  WPT_PRESENCE_REF_MIN_PCT`), listed in the inject summary as
  `blank-captures=<n>` and mutation-proved against the wave51-fix
  population (`tools/titan/results/wave52-instrument-and-calibration/absence-only-census.wave51-fix.json`
  `blankCaptureVsInkedRef`): 39 rows / 16 tests on the wave51-fix refs — 33
  scored (all already failing via `presenceFailed`), 6 already excluded; a
  uniform capture equal to a uniform full-bleed ref (olive / green
  agreement) is excluded from the class by a third clause, a uniform capture
  of a different colour (overlay-transition-backdrop: white vs green) is
  kept; 45 under the re-frozen refs (+6 calc-in-media-queries red fallback
  vs green) — and 43 at the closing gate, pre-registered as 45: L4's T5
  un-blanked the two `composited-under-rotateY-180deg-preserve-3d` natives
  (now P 1.0000; tripwire T-L12, `tools/titan/results/wave52-gate/tripwires-ship.txt`). (The plan's census,
  `tools/titan/results/wave52-plan/absence-only-denominator.census.json`
  `populations.blankCaptureVsInkedRef`, read 36 rows / 15 tests through an
  unstated "ref not uniform" rule; the scored 33 are the same.)
  `inject-wpt-block.mjs` also stamps `refUniform`. **Why not a CAPTURE
  FAILURE in the exit-7 family:** (1) the sentence "there is no
  blank-capture guard anywhere in `tools/` today" was wrong in substance —
  there is none by that NAME, but every one of the 33 scored
  blank-capture-vs-inked-ref cells ALREADY FAILS via `presenceFailed`
  (`computePresenceFailed` in `inject-wpt-block.mjs`), so scoring is already
  correct on this class; (2) these captures are MEASUREMENTS of runtime
  defects, not pipeline failures — `composited-under-rotateY-180deg-preserve-3d`
  iOS+Android (queue 0(c′), wave-52 lane L4 T5), `counter-cjk-decimal`
  Android (a Compose paint bug fixed in wave 50 and counted as a GAIN) — and
  an exit-7 guard would move them out of the denominator, so a fix prints as
  NEWLY MEASURED instead of GAINED and the gate is permanently red on 33
  known cells in 14 tests, partly undiagnosed (queue 1(c)'s 9470-px blow-up
  among them): the pre-excused shape in reverse. Decision rule going
  forward: uniform-capture cells stay SCORED and FAILING; the stamp is for
  triage and feeds the standing "excluded tests whose platforms disagree"
  report. It does NOT address the blank-vs-blank PASS cells — those are
  0(n), decided separately as the per-cell `absence-only` exclusion
  (Decision A: `wptPass === true ∧ bCoveragePct < WPT_PRESENCE_REF_MIN_PCT`
  → `scoreExcluded = 'absence-only'`; 19 cells / 7 tests in wave51-fix, web
  7 / iOS 6 / Android 6, listed by name in
  `tools/titan/results/wave52-instrument-and-calibration/_note.md` § Census
  and, after the closing gate, in the v6.18 snapshot's `_note`). Evidence:
  `tools/titan/results/wave52-plan/absence-only-denominator.md` §4 and the
  census JSON beside it. **Open (skeptic,
  `tools/titan/results/wave52-instrument-and-calibration/skeptic.md` §9):**
  D1 nothing pins the `refUniform` → `computeBlankCaptureVsInkedRef` wiring
  on either diff path (a regression would print `blank-captures=54` and put
  the flag on three scored PASS cells — triage only); D7 the
  `inject-wpt-block.test.mjs` banner calls the font-gate-order mutation "M7"
  where the lane's `mutations.json` names it M7a.
- ~~**The erased-reference body background — a CALIBRATION, not a render
  change**~~ **EXECUTED (wave 52, lane L12-B;
  `tools/titan/results/wave52-instrument-and-calibration/_note.md`).** The
  mechanism (wave 50 B10, S6-09 / S6-10): `canvasFrameCss()` injected
  `background: #FFFFFF` on `:where(html, body)`, and the BODY half painted an
  opaque box that CSS 2.1 Appendix E puts over every `z-index: -1` body child
  and over an author root canvas. One `CANVAS_REV` bump, to
  `white-black-ink-font-lh-imgpad-htmlpins-rootbg-uamargin`
  (`capture-browser-ref.mjs`; `inject-wpt-block.mjs` `LIVE_CANVAS_REV`, the
  old rev appended to `KNOWN_STALE_CANVAS_REVS`): ROOTBG — B10's patch, the
  canvas `background` on `:where(html)` only; UAMARGIN — page-padding Fix B,
  `UA_BODY_CSS` (`margin: 8px; display: block; min-height: auto`) as a
  separate style tag when the TEST declares a body margin and its REF does
  not (`bodyDeclaresMargin`; 10 pairs fire). No runtime change. **Re-freeze:**
  a byte-exact re-render of the frozen corpus is impossible on this host (994
  of 1435 refs differ by 1–45 glyph-AA pixels under an UNCHANGED contract), so
  the contract effect was measured by a same-session A/B — **23 refs move**:
  B10's 6 erased refs and the 3 all-green refs as predicted, 7 of Fix B's 10
  pairs (`initial-background-color` is in both the all-green and the Fix-B
  sets), `css-tags-paint-order(-with-entry)` not at all, and **8 that the
  plan's list did not name**, same mechanism, re-frozen too —
  `css-display/display-contents-root-background`,
  `css-display/display-contents-sharing-001`,
  `css-position/position-{absolute,fixed}-root-element-{flex,grid}` (4),
  `filter-effects/backdrop-filter-root-element`,
  `css-view-transitions/column-span-during-transition-doesnt-skip` (revert
  recipe in the note). The other 1412 refs were CLONED byte-identical into the
  new slot (set digest `8c55b96b…` old = new; the old tree `617cb0b6…`
  untouched; `tools/titan/results/wave52-instrument-and-calibration/refreeze-apply.post.json`);
  the new tree is gitignored and holds
  only the 30 gate sections' refs. B10's "28 of the 42 rasterise
  differently", which S6 could not re-run, is reproduced
  (`tools/titan/results/wave52-instrument-and-calibration/b10-rerasterise.mjs`).
  **Calibration gate** (`wave52-calib` = the
  `wave52-open` captures re-scored, inject only): 4305/4305 capture PNGs
  byte-identical, 4217 cells unchanged, all 88 moved cells attributed (19
  absence-only stamps + 69 re-frozen refs, 0 unattributed); `score-gate.mjs
  wave52-open wave52-calib` = **13 gained / 8 lost / 0 newly measured / 19
  unmeasured-now**, totals web 1211/1372, iOS 1084/1363, Android 1075/1363
  (`tools/titan/results/wave52-instrument-and-calibration/score-gate.wave52-open.wave52-calib.txt`).
  Gained, each PNG-checked:
  `css-cascade/initial-background-color` ×3, 033 web, 034 ×3 and 035 ×3
  (instrument-only — not L2's or L10's flips), `backdrop-filter-root-element`
  ×3 (not predicted). Lost, all honest: 033 ios/android (pre-registered here),
  `display-contents-root-background` ×3 (0(ac)) and
  `column-span-during-transition-doesnt-skip` ×3 (0(ad)) — neither
  pre-registered. Movers holding their verdict: masking
  `{contentBox,paddingBox}-{1d,1e}` ×12 → 0.9997–1.0000 (degenerate →
  honest); `s-11-1-1b-005` web P 0.9947 → 0.9658 (still P with NO black
  square — a degenerate pass); `s-11-1-1b-006` web 0.9656 → 0.9923; 036/037
  rise to 0.991–0.996; `hanging-punctuation-block-bound-001` stays f, now
  actionable (queue 10). **Any future `CANVAS_REV` bump must clone the
  unmoved refs as this one did**, or it attributes host glyph drift to the
  contract. **Open (skeptic §9, note § Findings):**
  `display-contents-sharing-001`'s ref renders this pipeline's injected
  stylesheet TEXT (base64 fonts included — `* { display: contents }` un-hides
  `<style>`) under both contracts, so its 3 cells (f ≈0.68) are measured
  against a polluted ref — the fix (an id on the injected tag + `display:
  none !important`) is a new instrument change with its own calibration; D2
  the `capture-browser-ref.mjs` comment ("the two TEST-page bake paths …
  snapshot GEOMETRY") omits `view-transition-bake.mjs`, which samples pixels
  (exposure 0 by the skeptic's census); D5 `pageDeclaresBodyMargin` leaves
  root-relative links unpinned and skips scheme hrefs (remote, `data:`)
  silently although its doc comment says they are reported (exposure 0); D6
  about ten bare statements in `pageDeclaresBodyMargin` /
  `bodyDeclaresMargin` miss the every-line-comment rule; D8 the run's
  `calib-logs/_status` lists 29 sections (css-masking ran separately a
  minute earlier), so "30/30 rc 0" cannot be read off it.
- **The reference window grows with the page** (wave 56; 6 cells).
  `tools/titan/capture-browser-ref.mjs` measures the height of the page and
  calls
  `page.setViewport` again with it, and the page lays out a second time in the
  taller window. Our captures never have that window, so a page-level box
  stretched by insets is 635 px in the reference and 600 px in ours
  (item 59.49). Decide whether a reference may be laid out in a window our
  captures never have. If not: take a taller picture without a new layout. That
  changes references, so it needs a count of the references that move, a new
  freeze and its own calibration. Decide the body margin of
  css-view-transitions/element-with-overflow with it.
- **A second allowed reference is ignored** (wave 56, left out by decision D4 of
  `tools/titan/results/wave56-plan/PLAN.md`). `extractRefHref` keeps the first
  `rel=match` link only; WPT accepts any. In
  css-text/hyphens/hyphens-auto-last-word-001 web and Android paint the second
  one exactly (simulated against it: .9979 on Android). Decide whether all
  allowed references are captured and the best one counts. Book such gains apart
  from rendering fixes.
- **Frame colour of a reference whose ink touches the page edge** (wave 56, same
  decision). In filter-effects/backdrop-filter-boundary the reference has a
  white
  16 px frame around a coloured page, the captures have the page colour.
  `padColorFor` reads the border ring of the picture and falls back to white
  when
  a tile touches the edge. Proposal: take the colour from the page background.
  About 2% of the area still differs after that.
- **Android has no Arial and no Times, and another Arabic font** (wave 56).
  Widths
  and line breaks differ from the reference in at least five failing Android
  cells (item 59.44, item 59.31). iOS gained four cells from the installed fonts
  (`InstalledNamedFonts.swift`, 861e8716). Decide whether the Android test app
  may
  carry free fonts with the same widths, as it already carries the documents'
  own
  fonts. That changes the instrument, not the runtime. It is not shown that a
  font
  alone would pass any of them.
- **Coverage ratio on dark ink — a decision, not a fix** (wave-52 brief
  `tools/titan/results/wave52-plan/native-near-misses.md` §3.9; not staffed,
  PLAN §6). Where native and reference line boxes coincide to the pixel, the
  natives carry 5–10 % less ink at threshold 8 (Android glyphs have almost no
  grey AA fringe), and the coverage-ratio veto's 2.0 bar then DECIDES 9
  verdicts where web PASSES the same render (wave 56:
  both examples given here were wrong: `nth-child-of-attr-largedom` on Android
  had a
  real fault and passes since 02214887, and the picture of
  `anchor-position-multicol-nested-001` is wrong, see item 59.24; count the 9 again
  before deciding). Proposal: compute the ratio on ink > 64/channel, or
  dilate both masks by 1 px; either moves those 9 without touching a runtime.
  Obligation #4 applies: pre-register the rule and measure it on the
  committed sample before arming it.
- **Threshold study C4 is half-flipped** (A10#6). `docs/STATUS.md`'s
  heading **"PROPOSAL (not flipped here — every recorded number moves)"**
  (cited by name, not line: STATUS grows every wave) derived SSIM ≥0.95
  (keep) · Δpx ≤1% · **ΔE95 ≤2.0 (from 5) · dpxStrict ≤3.5% (new fourth
  gate)** — margins under it: ΔE95 45% headroom, dpxStrict healthy max
  2.927% vs the 3.5% bar — with
  the blur acid test passing under it; only the pixelmatch half (0.02 +
  AA detection; 0.019 since pixelmatch 8, whose dpxStrict readings on today's
  baselines are healthy max 1.043% / weakest blur pair 6.335%) landed. `tools/visual/cross-platform-gate.mjs:90
  DEFAULT_DELTA_E_THRESHOLD = 5.0` still gates and no dpxStrict gate exists.
  Decision: flip both after one device run confirms committed baselines ==
  live captures (the noise floor says they must; the flip is the wrong
  moment to lean on "must"), then the named follow-up — content-cropped
  metrics (crop to the non-ground bbox before scoring, ~3–5× sensitivity).
  Owner: the wave-50 calibration lane, same PR as (C) above.
- **Extraction-wall re-measure** (A9#2). 13 of the 52 wall-excluded tests
  render the delivered (pre-script) document to a ref match on ALL THREE
  with no veto — two at 1.0000 (overlay-transition-backdrop-entry,
  position-fixed-scroll-nested-fixed), the rest 0.95–0.99 (list:
  `tools/titan/results/retro-2026-09-04/excl-detail-wave49-final.out`; 39
  cells withheld from numerator and denominator). Whether they are real
  passes is decidable by the wave-48 W2 / Rule-42/43 ceiling method:
  render the TEST page post-script in the refs' own headless Chromium under
  `capture-browser-ref.mjs`'s canvas contract, diff against the committed
  ref; where Chromium's own post-script render matches (≥0.95, no veto) the
  pre-script match is a real pass → an `EXTRACTION_WALL_ADMITTED_TESTS` set
  consulted by `applyNaScoreGate` (mirror of the Rule-43 refusal list:
  index-free keys, measured ssim per line, decision rule stated in
  advance, unit-pinned listed-scored / unlisted-not). A12#9's caution
  stands: the ones opened by eye were mostly dilution false-passes, so
  expect few admissions — the value is the ceiling record plus the
  calibration set for obligation #4.
- **Standing report of excluded tests whose platforms disagree by >0.1**
  at every gate (A12#6): exclusion is formally justified when the pipeline
  cannot deliver the ref's input, but three runtimes rendering the SAME
  delivered IR differently is a runtime measurement regardless — the
  Rule-43 pattern hid 9(l) for 30 waves. One `inject-wpt-block.mjs` summary
  line per section; no scoring change.
- ~~**Compose `PropertyRegistry` is test-time theatre** (A6#8)~~ **DECIDED
  (b) and EXECUTED, 2026-09-05.** The finding: `isMigrated`/`ownerOf`/
  `allRegistered` (`PropertyRegistry.kt:77,84,95`) and all 28
  `*Registration` objects are referenced only from tests; a Kotlin
  `object`'s init runs on first touch, so in production none of the
  `migrated()` claims register and no production code consults the
  registry — dispatch is inline in ComponentRenderer/StyleApplier. iOS and
  web DO consult theirs (`StyleBuilder.swift` `PropertyRegistry.migrated`
  at :300-334; `StyleBuilder.ts:14 isLegacyProperty`). The two options were
  (a) a runtime bootstrap that touches every Registration object +
  `coverage-audit.mjs` reading `allRegistered()` from a JVM run, or (b)
  reword CLAUDE.md and delete the dead counters. **(b) is taken and all
  three halves are in the tree**: CLAUDE.md's "Registered, not dispatched
  inline" bullet now says the Compose registry is a TEST/AUDIT artifact
  whose per-category tests are the executable check (P2a docs half, applied
  by the integrator); web's `migratedCount` is deleted (P2c, A6#13 —
  `PropertyRegistry.ts:310` records the removal); iOS's `isLegacy(_:)` and
  `migratedCount` are deleted (round-2 lane F2, from P2a's seam patch —
  `PropertyRegistry.swift:220-229` records it; both had zero references in
  Sources/, Tests/ and apps/ios-harness). The Compose helpers stay, as the
  test/audit artifact CLAUDE.md now describes them to be. Do not re-open
  (a) without a production consumer for the registry.
- **Mechanisms with no production caller** (A6#11) — one DECIDED, the
  rest still open. **`CollapsedBorderConflict`: DECIDED — DELETED on both
  natives 2026-09-05** (P2a Compose, P2b Swift, coordinated): TableBoxTree
  only ever mentioned it in doc comments, the css-tables border-conflict
  cells pass by another path, and its 110 Kotlin + Swift test references
  pinned dead weight. `TableBoxTree.kt:128` / `TableBoxTree.swift:117` and
  `TableUaDisplayTest.kt:80` / `TableUaDisplayTests.swift:63` record the
  deletion; the table trees are now 6 Compose · 4 SwiftUI · 16 web source
  files (`tools/titan/wpt-not-applicable.mjs` `requires-table-layout`
  census corrected to match).
  **Two more were DELETED in wave 50 on the same principle**:
  `effects/shadow/MultipleShadowApplier.kt` (zero call sites since the
  initial import 954b38e8, yet named by queue 6(c) and by a `docs/STATUS.md`
  row as the LIVE over-blur mechanism — both corrected this wave; the live
  map is now pinned by `ShadowBlurSigmaParityTest`), and the Compose
  `visibility/VisibilityBoxRules.kt` twin lane B11 had just written, which
  had zero references outside its own test while the Swift twin IS dispatched
  — deleted because Compose has no table-track removal path for it to
  dispatch INTO, and re-queued under the Compose table renderer (9(a)). Doc
  consequence to carry: the dedicated-`*Applier` file count for Android drops
  45 → **44**, a number `README.md`, `CLAUDE.md`, `docs/STATUS.md` and
  `tools/visual/COVERAGE.md` all quote and only COVERAGE.md is
  machine-checked.
  Remaining, each still needing WIRE-or-DELETE
  with its tests: `background/RepeatingGradientHelper.kt`,
  `scrolling/ViewTimelineExtractor.kt`, the wave-42 multicol helpers
  (`columns/MulticolLineSnap.kt`, `columns/MulticolRunFragment.kt` +
  `MulticolRunFragmentMeasure.kt`, `soleFlowFragmentReplay` in
  `columns/MulticolSpannerFlow.kt`) after W3's slice replay,
  `TextStyleApplier.extractHasOverline`, and `FlexAutoMinSize.MECHANISM_ENABLED
  = false` (`FlexAutoMinSize.kt:113` — see Parked). Tests that pin code
  nothing runs are false assurance and inflate the documented suite counts.
  Beyond these named mechanisms, P2a's measured tail — **187 zero-reference
  declarations (~1,319 body lines) nested inside otherwise-live Compose
  files** — is committed at
  `tools/titan/results/retro-2026-09-04/p2a-compose-dead-remaining.json`
  (identifier-frequency scan, comment-stripped; re-derive before acting,
  and check reflection/serialization by name before deleting any
  `@Serializable` member).

## Parked (decided, do not revisit without new evidence)

- Noto corpus-wide bundling: REJECTED by measurement (wave-45 pilot, net
  zero). Binding constraints named and both since fixed — hence the
  wave-48 Rule-43 re-measure (queue #2 residuals are what remains).
- SVG pre-raster: default ON since wave 44 (earned via A/B;
  `svg-preraster.mjs:364`).
- WOFF→TTF hop: default ON since wave 42 (validated cache).
- Mono pin: default ON since wave 47 (earned via A/B; escape
  `TITAN_MONO_PIN=0`; `mono-pin.mjs:4` banner, `:88` escape hatch — lines
  re-resolved 2026-09-05).
- dev→main promotion + v0.2.0 tagging: declined by owner.
- Cross-machine noise floor: deferred until visual jobs move to CI.
- image() loadable-src-plus-colour precedence: natives resolve
  colour-first (loadability unknowable at extract), web url-stacks so a
  loadable src wins — divergent only for a shape no corpus test
  carries; cross-referenced in all three extractors. Revisit only with
  a fixture (and ledger the divergence the same day).
- **`FlexAutoMinSize` gated off** (`MECHANISM_ENABLED = false`, wave 39):
  the two-APK A/B proved zero cells won and it probed SubcomposeLayout
  intrinsics. DECIDED (retro): DELETE at the P2 dead-code sweep unless a
  carrier appears before it; the tripwire stays until then.
- **`perspective: 0`**: the 1px clamp (css-transforms-2 §8 / §12.2), as
  retro R1 implemented on Compose; web's canvas-filling projection is the
  same semantics at the limit. Ledger any residual pair after the gate,
  never a `none` fallback.
- **Compose text-shadow σ patch — PARKED until a text-carrying text-shadow
  fixture exists.** `tools/titan/results/wave50-B8/compose-text-shadow-sigma.patch`
  (compiled, `TypographyWave2Test` 12/12 green with it applied, NOT applied —
  `typography/` was outside lane B8's ownership). The live text-shadow path
  passes the raw CSS blur radius as Compose `Shadow.blurRadius`
  (`typography/TypographyConfig.kt` `toShadow()` and
  `typography/TextStyleApplier.kt` `extractTextShadow`), Compose hands that
  to `Paint.setShadowLayer`, and Skia reads it as σ = 0.57735·radius + 0.5 —
  so a 4 px CSS blur paints σ 2.81 where css-text-decor-4 §2.6 →
  css-backgrounds-3 §6.1.2 ask for 2.0, and where iOS already divides by two
  and web renders natively. **Why parked and not applied**: the
  Compose→`setShadowLayer`→Skia mapping is READ from the platform sources,
  not measured, and the two committed baselines that would show it
  (`077_TextShadow_Simple`, `078_TextShadow_Glow`) are DEGENERATE — their
  fixture components carry no text, so all three platforms capture the
  harness label only and there is zero glow ink to fit. Un-park it by
  authoring a text-carrying text-shadow fixture with shown arithmetic, then
  applying and measuring; do not apply it blind.
- **`br-clear-fold.patch` — PARKED until the line-box clearance rung
  exists.** `tools/titan/results/wave50-B6/br-clear-fold.patch` is written,
  differential-measured (4 fixtures of 2870) and deliberately NOT applied:
  alone it moves the orange band without fixing it and puts 12 passing cells
  at risk for no gain, because Compose's `MulticolFloatStrip.factsFor` reads
  `Clear` off the strip CHILD's own property list. It ships only together
  with the CSS 2.1 §9.5.2 line-box clearance rung described at queue 3(a).
  Recorded here so no future wave re-derives the bake.

## Known-broken (documented, unfixed, not blocking the pipeline)

- **swiftui runtime Release build crashes swift-frontend** (A10#7; A2#28
  RE-VERIFIED 2026-09-04, exit 65). Repro: `xcodebuild -target
  StyleConverterTest -sdk iphonesimulator -arch arm64` (Release, `-O
  -enable-default-cmo`, Swift 6.3.3) → "While silgen emitFunction for
  'styledContent(now:)'" (`Renderer/ComponentRenderer.swift`
  `styledContent(now:)` — cite by symbol; the line drifts every wave, and
  STATUS still quotes :835) — the deep nested
  `struct_type` chain of Applier types tips the optimizer over.
  Workaround, already what `test-all.sh` passes: `-configuration Debug`
  (`-Onone -disable-cmo`, ~20 s). A CI Release build or a ship would hit
  it cold. Fix direction (STATUS "Known-broken: iOS harness cold build"):
  break the Applier modifier-chain type nesting. Wave 52: lane L2 hit the
  same SILGen crash in `styledContent(now:)` on a Release build of the
  harness target while
  other lanes' seams were transiently applied; Debug builds succeed
  (`tools/titan/results/wave52-composed-canvas/_note.md` §6).
- **`BackgroundImageURLTests.testPercentEncodedDataURIDecodes` is
  load-sensitive** (`runtimes/swiftui/Tests/StyleConverterRuntimeTests/BackgroundImageURLTests.swift`):
  it asserts cache IDENTITY (`BackgroundURLImageResolver.image(for: uri) ===
  img`), and the resolver's cache is an `NSCache`
  (`StyleEngine/background/BackgroundURLImage.swift`), which may evict under
  memory pressure. It failed 1 of 2 full Catalyst runs on 2026-10-05 with
  the host loaded and passed on the immediate re-run (2147 / 2147). Not a
  render defect; a red sweep on a busy host. Fix: assert equality of the
  decoded pixels / size instead of identity, or pin the cache behaviour
  separately with an eviction-free cache in the test.
- **An unnamed Catalyst test flakes about once in fifteen full SwiftUI runs**
  (wave 55 S1, `tools/titan/results/wave55-S1/_note.md` §7 and "What I could
  not check"): one red run in 15 (the sweep, 12 revert-state runs, 2 landed
  re-runs), on a comment-only revert state whose identical Swift bytes passed
  three other times; the failing test's name was lost because the driver
  reused its temp log and the `.xcresult` was pruned. Not a render defect; it
  can redden a single-writer sweep. If it recurs, capture the `.xcresult`
  before re-running, then name the test here.

## Operational recipes (hard-won; read before gating)

- **Fresh-worktree provisioning** (wave-48 additions): beyond
  `local.properties` (root + apps/android-harness) — the WPT mirror
  (`tools/wpt/`, ~600M: move from the old worktree or
  `tools/titan/fetch-wpt.sh`), the iOS xcodeproj
  (`cd apps/ios-harness && xcodegen generate`), and **node_modules**: a
  real DIRECTORY of per-entry symlinks into a sibling store is fine,
  but the three workspace packages (`@style-converter/web`,
  `web-harness`, `style-converter-tools`) MUST link into THIS tree —
  a whole-dir symlink into another worktree serves that tree's web
  runtime to every vite capture (silent, proven wave 48). Clear
  `apps/web-harness/node_modules/.vite*` after repointing. Durable fix:
  a real `npm install` in-tree.
- **Gate script — the whole recipe is now CODE, and it is ONE command.**

  ```bash
  tools/titan/gate-driver.sh waveNN-final          # --resume to continue
  node tools/titan/readout.mjs final \
       --data tools/titan/results/waveNN-gate/readout.json --wave NN
  ```

  The read-out writes `score-final.json` (at `--movers 0`),
  `score-final.movers0005.json`, the geometry record, adjudicate, the union
  control, the sheets and the census under `waveNN-gate/`. The watchlist is
  the plan's `tools/titan/results/waveNN-plan/watchlist.txt`.

  `tools/titan/gate-driver.sh` (wave 50) does everything the prose below
  used to ask a human to remember: the quiet-host refusal
  (`GATE_MAX_LOAD` 6 on the 1-min load, `GATE_MIN_FREE_MB` 2048 on
  free+inactive, exit 2 with the reason rather than a slow death), the
  detached adb server, ONE emulator + one simulator, provisioning, the 30
  sections at `--max-tests 48`, a per-section PROCESS-GROUP watchdog that
  reprovisions and retries once, per-column capture-count verification, and
  finally `BASELINE=1 ./test-all.sh --gate-set`. `tools/titan/score-gate.mjs`
  is the scorer of record (standing constraint above): the standard idiom
  (`typeof x.ssim === 'number' && !x.scoreExcluded`, pass =
  `wptPass === true`) and the per-cell diff of the two run dirs, printing
  `gained` / `lost` / `movers` / **NEWLY MEASURED** / `unmeasured-now` as
  five disjoint lists. **Validated on history: `wave48-final` →
  `wave49-final` reproduces corpus-v6.15's +32 / 0 exactly.**
  **The preconditions are still yours, not the driver's**: of emulators and
  test browsers, the driver stops only those this checkout started
  (`stop_our_processes` → `tools/titan/own-processes.sh`: the recorded pool
  emulators, test browsers whose working directory is inside this checkout)
  and names any other, which stays up and counts toward the quiet-host
  load / memory check (that check refuses the gate only when either crosses
  its threshold); it
  still runs `./gradlew --stop` in both build roots, which is host-wide for
  that Gradle version (Known-broken). Close another session's emulator or
  browser through its owner, never by a host-wide pkill (standing
  constraint); close the browsers, and prune disk (the APFS
  `tmutil thinlocalsnapshots` step, and `xcrun simctl delete unavailable` +
  deleting every Shutdown sim except the seed) — see "Gate on a quiet host"
  below, which is the 17-attempt lesson the driver enforces but cannot
  create. Set `ANDROID_SERIAL` when more than one device is attached.
  What `--gate-set` buys (retro A12#3): one child run per line of
  `tools/visual/gate-fixtures.txt` — visual-test, composition-test,
  filter-sepia-amounts, nested-transforms, radius-overflow-transform,
  transform-abspos-pivot, blend-isolation, opacity-blend, all-then-color
  (nine since wave 52 added `all-then-color`; `transform-abspos-pivot` is
  the retro's) — so every fixture-scoped ledger line and
  every `_expect.waive` is actually exercised and CAN go stale; a fixture
  with no committed baselines runs gate-only until `UPDATE_BASELINE=1
  ./test-all.sh <fixture>` seeds it; the first non-zero child exit is
  re-raised and exit 7 is a missing/short column. **Still human, still
  mandatory**: open the PNG of every LOST cell and every headline GAINED
  cell next to its frozen ref before writing a sentence about it, and
  `UPDATE_BASELINE=1` only after LOOKING at each changed PNG.
- **Shared-file lane protocol** (learned the hard way in wave 50, where B7,
  B1, B4 and B5 all needed `tools/titan/extract-fixture.mjs`):
  - A builder lane that must change a file another lane OWNS develops on a
    **private copy** and delivers a **patch** under
    `tools/titan/results/<wave>-<lane>/`, with the re-anchoring instructions
    in its note (each hunk anchored on a unique stable line, so a rebase is
    mechanical). B7's three patches say exactly where each block goes; that
    is the shape to copy.
  - **Never restore a shared file from a snapshot.** A lane that copies the
    file out, edits, and copies a WHOLE older version back silently reverts
    every other lane's landed work.
  - Skeptic and fix lanes mutate a production file only as
    **cp → sha256 → edit → run → cp-back → sha256 verify**, and record the
    digest in their note (wave 50 did this for `extract-fixture.mjs`
    `adb1e195…`, `StyleBuilder.swift` `7a10196f…`, `UaBoxlessDisplay.ts`
    `209913f5…`, `GapDecorationBands.swift` `3d97a79d…`,
    `degenerate-veto-probe.mjs` `e9af3a8c…`). **No lane runs `git checkout`,
    `git restore` or `git stash` on the shared tree** — the stash stack is
    shared across worktrees and the checkout would take the whole file.
  - **Disjoint build systems per concurrent lane.** One lane owns root
    gradle (`:converter`), one owns `apps/android-harness` gradle, one owns
    Catalyst `xcodebuild`, one owns vitest — concurrent gradle daemons on one
    tree produce spurious AGP jar-scan failures (standing constraint above),
    and a skeptic that needs a count from a build system it does not own asks
    the lane that does.
  - **A patch whose predicate runs on a path your census did not walk is
    unmeasured.** B5's seam-S2 censused wave49-final's per-test IR while the
    predicate runs on the STATIC walker, and missed a second carrier with two
    PASSING cells; post-load bailed 49× and declined 9× in that same run, so
    bail-to-static is live and an IR census is never a safe proxy for a
    static-path change.
- **Seam integration is one ordered, scripted pass** (wave 52). Lanes
  verify a seam patch under a per-file lock directory (`mkdir
  tools/titan/runs/<wave>-lock/<basename>` → sha256 → apply → focused suites
  → `git show HEAD:<path> >` → sha256 equal → `rmdir`; arm the release only
  after your own `mkdir` succeeded — a bare trailing `rmdir` once removed
  another lane's live lock, `tools/titan/results/wave52-failure-ink/_note.md`
  §8). The orchestrator then applies every patch with
  `tools/titan/results/wave52-plan/integrate-seams.sh` (35 patches in the
  plan's landing order; `git apply --check`, then `git apply`, the first
  failure stops the run). `--dry-run` replays in a throwaway worktree and
  proves APPLY, not compile — untracked new files are absent there — so
  build and sweep the integrated tree afterwards.
- **Model split (owner, 2026-12-25)**: Opus plans, builds and fixes; Fable
  only checks finished work for errors (Opus when Fable is at its limit);
  cheaper models or scripts do mechanical work. Details: `/wave` skill, "Who
  does what".
- **Wide lane fan-outs are FILE-DRIVEN, RESUMABLE and run on opus** (wave
  52; this supersedes the "overrides only to dead lanes" clause of
  "Limit-killed workflow lanes" below). Three fan-outs died on the session
  usage limit mid-run. Each lane writes
  `tools/titan/results/<wave>-<lane>/_note.md` ending in a `STATUS:` line
  (`COMPLETE`, or `PARTIAL — <what is missing>`), and a relaunch skips every
  lane whose note says COMPLETE; a resumed lane still opens with `git status`
  / `git diff` on its owned paths. (`.claude/skills/wave/SKILL.md` "Phase 2 —
  builder lanes" states the same rule since the wave-52 ship.)
- **The session scratchpad (under /private/tmp) is purged after about three
  days** — every durable artifact (notes, censuses, replay scripts, seam
  patches, verification logs) goes under `tools/titan/results/<wave>-<lane>/`
  in the repo the moment it exists. Wave 52's L5 lost its whole extractor
  implementation to a purge and rebuilt it from its surviving pins
  (`tools/titan/results/wave52-extractor-cascade/_note.md` § Resume record).
  The scratchpad is also SHARED by every lane of a session: give each lane a
  private subdirectory (L3 collided with another lane's derived-data
  directory under a generic name — `tools/titan/results/wave52-failure-ink/_note.md`
  §8).
- **A red CodeQL summary check on a wave PR is read, not overridden** (wave
  52, PR #151): the four required contexts were green and the bare `CodeQL`
  check failed in 7 s — not the stuck java-kotlin analyzer the `--admin`
  ritual covers, but **11 new alerts in code the PR added** (`gh api
  repos/<r>/code-scanning/alerts?state=open&ref=refs/pull/<N>/head`):
  `js/regex-injection` (a lookup helper built a `RegExp` from its argument —
  `tools/titan/results/wave52-gate/cells.mjs`, and the pre-existing #19 in
  `wave50-S6/cells.mjs`), `js/redos` (`/^wpt__[^_]+(?:-[^_]+)*__/`, whose
  second quantifier was redundant), and `js/bad-tag-filter` /
  `js/incomplete-multi-character-sanitization` / `js/incomplete-sanitization`
  (regex `<script>` / `<!-- -->` stripping in `tools/titan/counter-style-author.mjs`
  and two lane scripts, plus a backslash-style quote escape inside an HTML
  attribute). All eleven fixed in code: an index-based scanner
  (`tools/titan/html-blocks.mjs`, pinned by `html-blocks.test.mjs` — behaviour,
  AND byte-equality with the replaced regexes over every corpus source),
  plain-term matching in the helpers, HTML-entity escaping for attribute
  context. The rule: a CodeQL failure caused by alerts in the PR's own code is
  a finding to fix before merge; `--admin` stays reserved for the wedged
  analyzer with zero new alerts (change-control skill §4.2).
- **The vite port guard: capture scripts never kill a foreign listener on
  their web port** (wave 52; `tools/visual/web-port-guard.sh`, sourced by
  `test-all.sh`, `tools/titan/section-runner.sh` and
  `tools/visual/probe-text-metrics.sh`; pinned by
  `web-port-guard.test.mjs` with real throwaway listeners): only a vite dev
  server whose working directory is inside THIS checkout is killed on a
  port; a foreign holder is named and left alone, and `test-all.sh` moves to
  a free port in 3300–3399 (exit 2 when `WEB_PORT` was set explicitly).
  `smoke.sh` is not port-aware yet — Known-broken. **The gate follows the
  same rule since commit 20acb531**: `tools/titan/gate-driver.sh`
  (`stop_our_processes`, `reprovision_android`, teardown) stops emulators and
  test browsers only through `tools/titan/own-processes.sh` (standing
  constraint); its residual host-wide stops — `./gradlew --stop` and the
  adb-timeout `pkill -9 -x adb` — are Known-broken.
- **A gate launched from a background task needs an explicit 2-hour limit
  and goes in TWO launches** (wave 52): the first `wave52-final` launch
  inherited the background task's default limit and was cut ten minutes in,
  two sections done; `tools/titan/gate-driver.sh <run-id> --resume` ran the
  other 28 on the same installed builds
  (`tools/titan/results/wave52-gate/build-hashes.txt`). The corpus alone
  fills ~90 min on a quiet host, so launch `gate-driver.sh <run-id>
  --skip-fixture-net` (limit 7200000 ms), then `rm -f
  /tmp/titan-device-pool/provisioned-*` and `gate-driver.sh <run-id>
  --skip-corpus` for the fixture net.
- **Nothing a running gate executes or builds from is edited** (standing
  constraint): a fix found while a gate or a device A/B is running is
  written as a patch file (under `tools/titan/results/<wave>-gate/`) and
  applied only when the device is idle — every section re-runs the
  extractor, the converter (`./gradlew :converter:run`, rebuilt from the
  working tree; `tools/titan/section-runner.sh`) and the vite web harness
  from source, so an edit mid-gate silently splits one gate across two
  trees.
- **Probe, then ship** (wave 52's closing gate, `tools/titan/results/wave52-gate/_note.md`
  §3–§4): when a closing gate forces a fix, do NOT spend the full gate on
  it first. Run only the sections that hold the fix's carriers
  (`gate-driver.sh <probe-run> --sections a,b,… --skip-fixture-net`), prove
  with `node tools/titan/control-check.mjs <pre-fix> <probe> --wave <NN>` (or
  `--no-plan`) that every capture outside the fix's carrier set is BYTE-IDENTICAL (it
  knows each fix's reachable wire shape; it reports 0 changed on two
  identical runs and 747 leaks across the lanes' own changes — it can
  fail), read the cells with `node tools/titan/ab-diff.mjs <pre-fix> <probe>`
  (or run both, plus the probe's floors and geometry, as `node
  tools/titan/readout.mjs probe --data <gate>/readout.json --wave <NN>
  --stage <n> --run <probe>`), and only then run the full gate. Wave 52 needed three probes: the first fix lost
  `block-ellipsis-023` / `-024` android, the second lost `ch-units-vrl-003`
  / `-004` android — two thin passes each probe caught in about 15 minutes
  (1(e)). A symlink assembly of the probes over the pre-fix sections
  (`wave52-preview`) is the gate's expected content; the gate of record is
  then verified against it cell by cell.
- **The closing gate is adjudicated by rules written before it ran, in
  code, and every flipped cell is LOOKED AT before a sentence about it is
  written** (wave 52): `tools/titan/results/wave52-gate/adjudicate.mjs`
  reads three `score-gate.mjs` JSONs (record, calibration, render) and
  checks R1 lost ⊆ the pre-registered instrument-only list, R2 render lost
  = 0, R3 / R4 every departure from the denominator named, R5 no missing
  section or short column — exit 1 names the broken rule and every cell
  (`adjudication.txt` is the failing first attempt). Since wave 56: `node
  tools/titan/adjudicate.mjs <gate>/score-final.json --wave <NN> [--geometry
  <gate>/geometry-final.json]` (one `--movers 0` record; the closing read-out
  runs it). Then `node tools/titan/review-sheets.mjs <score.json> <list>
  <prev> <cur> <outDir>` writes ref | before | after contact sheets for every
  gained and lost cell (the closing read-out writes
  `final/sheets-{gained,lost,movers}/`), a reader labels each FAITHFUL / DEGENERATE /
  HONEST_FAIL and every non-plain label plus every sixth plain one goes to a
  second, adversarial reader (wave 52: 26 cells, two verdicts overturned —
  `cell-review.json`), and only a FAITHFUL gain may be written as a fix. `tripwires.mjs` reads the lanes' mechanism checks;
  `node tools/titan/cells.mjs lookup '<terms>' <run> …` looks any cell up
  across runs (words are ANDed, alternatives need `|`; `dump <run> --json
  <out>` writes every scored cell).
- **Twin-picture flip claims have a measured noise floor** (wave-50 skeptic
  S7, over the 1366 wave49-final cells scored on all three platforms). Raw
  SSIM agreement between rasterisers: |iOS − Android| p50 0.0008 / p75
  0.0092 / **p90 0.0312** / p95 0.0479; |web − Android| p50 0.0025 / **p75
  0.0222** / p90 0.0520 / p95 0.1043; |web − iOS| p50 0.0016 / p75 0.0152 /
  p90 0.0494 / p95 0.0884. **Rule of thumb: a "the twin's picture is the
  prediction" flip claim whose headroom over 0.95 is under ~0.031 is a coin
  flip, and under ~0.022 for a web→Android twin.** Every wave-50 claim in
  that band is labelled thin at its queue item; re-run
  `tools/titan/results/wave50-S7/replay-gaps.mjs` to refresh the table after
  a gate.
- **Calibration gate** (mandated after any instrument change — scorer,
  veto, threshold, capture contract): re-run the previous gate's sections
  under the new instrument with a `-cal` run-id, then sha1 every capture
  PNG against the previous gate's (`shasum -a 1
  <run>/sections/*/{android,ios,web}-screenshots/*.png`); a flip whose
  capture bytes are IDENTICAL is instrument-only, a flip whose bytes
  differ is a render change and is adjudicated as such in the `-cal`
  snapshot's `_note` (A1#2 — corpus-v6-13-cal misfiled one). The snapshot's
  `artifact`/`reproduce` name the `-cal` run-id.
- **Single-fixture recovery** (adb-pull truncation, one missing diff):
  `feed-android.mjs --fixtures <one>.json --composed --device <dev>
  --wpt-dir tools/wpt --out <run>/android-screenshots` then re-run
  `inject-wpt-block.mjs` with the gate env
  (`POST_LOAD_EXTRACT=1 BIDI_BAKE=1 VT_BAKE=1`) and the section's
  `--combined fixtures/wpt/_section-<sec>.json`. **Refeeds must carry
  `--wpt-dir`** — and since the retro both feeders REFUSE (exit 2,
  `FATAL: fixtures declare N @font-face src(s) …`, `feed-lib.mjs`) any
  batch that declares assets without it, before the first device call
  (A9#3); a capture that fails to parse twice is now deleted so the cell
  is MISSING (caught by `NATIVE_SHORT`), never a corrupt `{error}` diff
  (A9#4).
- **Column recovery** (whole platform column dead): same recipe with
  `--fixtures <run>/per-test-ir`; for iOS use `feed-ios.mjs --udid
  0BB986A6-1EAD-4916-9276-079235324DA1` (boot it first).
- **Sim-pool exhaustion** (iOS column lost mid-gate to `no free iOS
  simulator`): the wave-47 gate lost its whole css-view-transitions iOS
  column this way (corpus-v6-12 `_note`; STATUS wave 47) and recovered it
  by section refeed — the **Column recovery** recipe above (`feed-ios.mjs
  --composed --wpt-dir tools/wpt --udid <seed>` on the section's
  `per-test-ir`, then re-run `inject-wpt-block.mjs` with the gate env).
  Cause and prevention, both now code: `provision-devices.sh` used to
  `simctl create` a fresh sim on every run that found too few booted ones
  (the 81-sim / 38 GB CoreSimulator incident, obligation #6) and the pool
  filled with Shutdown duplicates; since the retro it boots existing
  Shutdown `titan-pool-*` sims FIRST and creates only the shortfall (R8b,
  A9#6; `tools/titan/README.md` "Simulator pool growth"). Pre-gate: `xcrun
  simctl delete unavailable`, delete every Shutdown sim except the seed
  (the script never deletes devices), then check the pool with `xcrun
  simctl list devices | grep titan-pool`; a mid-run exhaustion is a
  `NATIVE_SHORT` section (exit 1 after the manifest) — refeed the section,
  never `SKIP_IOS=1` it away (exit-7 contract, obligation #2).
- **Phantom-PNG suppression asymmetry** (a device column's poll waits on
  PNGs the device never writes, then every later positional index is
  misaligned): all three device harnesses SUPPRESS the standalone capture
  of a child that depends on its backdrop (`backdrop-filter`, a non-normal
  `mix-blend-mode` — with nothing behind it the capture is meaningless),
  and the feeder must mirror that rule when it flattens the component tree
  or its manifest lists phantoms. The rule lives ONCE, in
  `tools/titan/feed-lib.mjs` (`flattenComponents` + `dependsOnBackdrop`,
  the byte-for-byte mirror of the harnesses' predicate); feed-android used
  it from the start, feed-ios kept a LOCAL flatten without it and shipped
  the round-4 Android bug anew on the iOS path (commit 6e03015c, wave-48
  intake) — fixed by making feed-ios walk with the shared predicate,
  pinned in `tools/titan/feed-ios.test.mjs` ("suppresses backdrop-dependent
  children like the device"). Symptom to recognise: capture count < manifest
  count with the poll waiting on names that never appear, and diffs
  attributed to the WRONG component from the first suppressed child on.
  Fix the mirror (one predicate, never a per-feeder copy); never lengthen
  the poll, never suppress on one platform only.
- **Read-only emulator adb wedge** (A11#17): after ~85 consecutive
  `test-all.sh` runs on one `-read-only` instance the adb shell wedged —
  `adb shell ls` hung 898 s until killed (exit 143), and a rebooted
  instance wedged again within one fixture. `test-all.sh` now bounds EVERY
  adb call (`ADB_TIMEOUT`, default 60 s; `ADB_PULL_TIMEOUT` = 120 s +
  component count; retro R8a) and fails the Android stage loudly (exit 1)
  on a hang. Recipe for long sweeps: reboot + reprovision
  (`tools/titan/provision-devices.sh`) between ~50-run blocks rather than
  waiting for the watchdog to fire.
- **Seize-only motion fixtures** (A11#16): a fixture whose live-clock
  capture is meaningless (each platform at a different animation phase —
  keyframes-basic measured 22/24 pairs "unexpected" at 0.79–0.93) declares
  a top-level `"_capture": {"seizeOnly": true, "recipe": …}` (retro R8a;
  `fixtures/fidelity/motion/keyframes-basic.json`); a bare `test-all.sh`
  run refuses it with exit 2 and the pointer to
  `tools/visual/animation-sweep.sh` (`CAPTURE_ANIMATION_TIME` +
  `SIMCTL_CHILD_CAPTURE_ANIMATION_TIME`, docs/DYNAMIC_CAPTURE.md §4); a
  seized run passes straight through. **Every fidelity fixture is
  GENERATED**: a header hand-added to the committed JSON fails
  `gen-fidelity.test.mjs`'s byte-identity pin (which regenerates all 62
  files and compares) and leaves `fixtures/fidelity/manifest.json`'s
  `bytes` field stale — so the emission belongs in
  `tools/visual/gen-fidelity.mjs`'s builder, and `node
  tools/visual/gen-fidelity.mjs` runs after it. Same rule for any future
  `_capture` declaration.
- **adb's auto-started server inherits your pipeline's fds** (retro gate,
  2026-09-05: a 5-hour silent hang). `adb devices | grep | awk | while read`
  never sees EOF when that `adb devices` call was the one that spawned the
  server daemon — the daemon keeps the pipe's write end open forever, and
  `lsof` shows awk still writing and bash still reading with no other
  child. Recipe: start the server ONCE with detached stdio before any
  pipeline — `nohup adb start-server >/dev/null 2>&1 </dev/null` — and read
  device lists through a function that redirects stdin from /dev/null
  (`adb devices </dev/null | awk '/emulator/ {print $1}'`), never a live
  `while read` over adb output. Any gate script that restarts the adb
  server (the wedge recipe above) MUST do this immediately afterwards.
- **Run the gate with ONE emulator (`WANT_ANDROID=1`)** on this host: in 4 of
  the 5 retro-gate attempts (2026-09-06) the SECOND concurrent `-read-only`
  instance of Medium_Phone_API_36.1 wedged — `adb install` reported success
  while the package never landed (now verified with `pm path`), the app
  vanished after a silent guest restart, or adbd never answered so the
  unbounded `getprop sys.boot_completed` poll hung 30 min (now `_bounded 15`).
  Sections run serially, so a second instance buys nothing at the gate.
- **Gate on a quiet host** (the 17-attempt lesson, 2026-09-05→07): the
  gate itself adds ~10 load (emulator ~4–5 cores of software GPU, vite,
  puppeteer, gradle) and ~4 GB RAM; on a 16 GB Mac with browsers open it
  swaps, and then EVERYTHING times out. Preconditions: our processes off
  (the driver's `stop_our_processes` stops the emulators and test browsers
  this checkout started — `tools/titan/own-processes.sh`; any other is
  named, left running and counted toward the load / memory check, which
  refuses the gate when either crosses its threshold — never a kill; its
  `./gradlew --stop` is still host-wide — Known-broken),
  idle 1-min load < 6, `vm_stat` free+inactive > 2 GB, ONE emulator
  (`--android 1 --ios 1`). Under swap the 50-min section watchdog is too
  tight (vite's per-section dependency re-optimisation alone took 20 min).
  Nine hardening fixes shipped with the retro: adb daemon fd inheritance
  (start the server detached, never `adb devices | while read`); `adb
  install` verified by `pm path` (rc 0 on "Failure"); every `adb devices`
  in provision-devices/section-runner/feeder bounded (`perl -e 'alarm N'` /
  execFileSync timeout) with a detached server restart + retry; the
  feeder's 1 MiB exec buffer → 64 MiB and `logcat -d -t 2000`; ETIMEDOUT
  retried 30→60→120 s; a failed app restart marks the fixture instead of
  FATAL; `WANT_ANDROID`/`WANT_IOS` overridable; a boot poll bounded to 15 s.
  A leftover puppeteer "Chrome for Testing" fleet (19 processes, from lane
  work) can hold GBs — the driver stops the ones whose working directory is
  inside this checkout; a fleet left by another checkout is closed from
  that checkout, never by a host-wide pkill.
  **All three `provision-devices.sh` budget loops are WALL-CLOCK now** (wave
  50; skeptic S1 found the orchestrator had converted one of three and left
  the other two counting sleeps): the emulator boot poll, the `pm path`
  install verification and the iOS boot poll each bound themselves against
  bash's `SECONDS` (240 s / 120 s / 120 s). A counted-sleep budget silently
  becomes a thirty-minute budget the moment the host is slow enough to
  matter — which is exactly when a gate needs its timeout to be real.
- zsh does NOT word-split unquoted vars — write refeeds as explicit
  per-fixture commands, never `set -- $pair` loops.
- **Limit-killed workflow lanes**: resume with
  `Workflow({scriptPath, resumeFromRunId})` — completed lanes replay from
  cache; add per-lane `model:'opus'` overrides only to dead lanes
  (superseded wave 52: every wide fan-out runs on opus — see "Wide lane
  fan-outs are FILE-DRIVEN …" above). A
  resumed lane's first act is `git status`/`git diff` on its OWNED paths:
  the killed attempt may have left partial edits or an un-restored
  mutation (retro R5 found one).
- Kotlin IC-cache corruption (`Storage already registered`, `Page -N`):
  delete `runtimes/compose/build/kotlin`, retry. Gradle filtered-run
  state: final verification always `--rerun-tasks`. Concurrent daemons
  on one tree → AGP jar-scan races: treat as contention first, re-run
  single-writer before diagnosing.
- Suite counts live in doc tables (README/CLAUDE/STATUS + tree READMEs);
  doc-staleness-check enforces them — stamp AFTER the final sweep, and
  re-derive after skeptic/fix lanes add tests. The sweep is: converter,
  web runtime, compose `:runtime:`, **android-harness `:app:testDebugUnitTest`**,
  swiftui (Catalyst), **`npm -w apps/web-harness run test`**, tooling
  (`node --test`, whose count includes skipped tests), IR conformance —
  `doc-staleness-check.sh` derives the two harness counts since the retro
  (A8#4), so the README/CLAUDE/STATUS tables must carry their rows. The
  ios-harness XCTest target (`StyleConverterTestTests`, project.yml) has a
  row in README/CLAUDE/STATUS since wave 52 (30 tests, needs a simulator;
  the bundle compiles, but running it is blocked on this host —
  Known-broken). `doc-staleness-check.sh:194-200` still only WARNS, with a
  now-false "no documented sweep row runs it" message, and never compares
  the count with the tables, so the "30" can drift silently. Next: replace
  the warn with `check_suite_count "ios-harness" "$IOS_HARNESS_DECLS"
  README.md CLAUDE.md docs/STATUS.md` (the count is grep-derived and needs
  no simulator; the row's first cell carries the keyword, so
  `doc_quotes_suite_count` matches it).
- iOS capture knobs travel as `SIMCTL_CHILD_*`; `FORCE_STATE` has **no**
  `CAPTURE_` prefix.
- Fixture authoring: `_expect` with shown arithmetic; solid colours
  ≥3/channel from white and outside ±8/channel of page bg rgb(26,26,46);
  transforms escaping the box need margin; tie-free animation times;
  control fixtures run `NO_CROSS_PLATFORM_GATE=1`; motion fixtures declare
  `_capture.seizeOnly`.
- Wire conventions are PINNED in `schema/spec/02-values.md` (wave 48):
  lab/lch lightness 0..100, **oklab/oklch lightness 0..1**, chroma
  absolute (lch 150 = 100%, oklch 0.4 = 100%). The web typed-original
  re-emission and the converter's percentage scaling are a COUPLED pair
  — reverting either half alone regresses gradient-powerless-hue-oklch.
- **A capture must not watch its own sources.** The file-event service of macOS
  can report a change where there was none. vite then reloads the page in the
  middle of a capture run, and pictures are lost: in wave 58 css-contain came
  back with 1 of 48 web pictures, and css-grid, css-lists, css-pseudo and
  css-tables needed a second attempt. Since a8848b0e7 `HARNESS_NO_WATCH=1`
  switches the watcher off (`apps/web-harness/vite.config.ts`). `test-all.sh`,
  `tools/titan/section-runner.sh`, `tools/visual/probe-text-metrics.sh` and
  `tools/visual/smoke.sh` set it when they start the harness;
  `tools/visual/smoke-port.test.mjs` pins it. A new script that starts the
  harness for a capture sets it too. A plain `npx vite` keeps its live reload
  for work by hand. Sign of the old fault: a section with far too few web
  pictures while both natives are complete.

### Rules kept from the old obligations

Tools and skills still cite these by number. #1
(the wave-50 gate record) is history; read it in the old text named in the
header.

- **#2, exit codes of the fixture net.** 3: a capture is not sRGB. 4: a
  difference that no ledger line explains. 5: a ledger line or waiver is out of
  date; the action is always to DELETE the named line. 6: the spec oracle. 7: a
  platform column is missing or short without its `SKIP_<P>=1`; repair the
  capture, never skip it away. A partial column is exit 1, an absent column with
  committed baselines, or a ledger line without a real owner or a readable
  expiry date, is exit 2.
- **#3, about a third of the passes are wrong pictures.** 35 of 100 passing
  cells drawn at random from `wave49-final` were visibly wrong (95% interval
  0.264 to 0.448; `tools/titan/results/wave50-B12/handverdicts.json`). Look at
  the picture before you call a pass a fix.
- **#4, no single-number check finds them.** Two were built, measured and left
  switched off: `TITAN_NOVEL_INK_VETO=1` (finds 16.7% on an unbiased sample) and
  `TITAN_DEGENERATE_VETO=1` (precision 0.9286, finds 37%). Do not arm one by
  lowering its limit. Keep the stamps for sorting. A new rule is written down
  before it is measured on that committed sample.
- **#5, missing platform columns.** `assertPlatformColumns` in
  `tools/titan/inject-wpt-block.mjs` warns by default and is fatal (exit 3)
  under `TITAN_REQUIRE_ALL_COLUMNS=1`, which `tools/titan/section-runner.sh`
  sets for `--all-platforms`. The fixture net's half is exit 7 of rule #2.
- **#6, disk.** `tools/titan/section-runner.sh` refuses to start below
  `TITAN_MIN_FREE_GB` (10) and aborts below `TITAN_ABORT_FREE_GB` (8). To free
  space: `xcrun simctl delete unavailable`, delete every shut-down simulator
  except the seed, then `tmutil thinlocalsnapshots / 21474836480 4`; `df` barely
  moves before that last step.
- **#7, the ledger** (`tools/visual/cross-platform-expectations.json`) has 10
  lines. Every wave that touches rendering keeps it true. A line has an owner
  and an expiry date. An expired line needs a decision, not a new date. Wave 58
  measured all ten again on `wave58-final`, wrote new numbers and reasons, and
  gave them the date 2027-02-28; none was repaired. The repairs are item 59.38.
- **0(d), after a probe decision** (a row added to a file in
  `<plan>/probe-decisions/`), in the same commit: (1) rebuild with `python3 -B
  tools/titan/plan/plan-build.py --wave <NN> --out <plan>` and record the
  difference with `tools/titan/plan/json-intended-diff.py`; (2) run
  `tools/titan/plan/plan-prose.py --fill --wave <NN>`, then `--check`; (3) run
  `tools/titan/readout.mjs` again if the decision changes what a stage holds;
  (4) run again every reader that pins counts or cells, and adapt cases that
  name a withdrawn carrier or key; (5) in a wave with residual specs, derive
  them again (`fix-r6.zones.py` stays a frozen per-wave tool); (6) run `node
  tools/titan/watchlist-check.mjs --run <run> --watch <plan>/watchlist.txt`,
  which must print `unmatched 0`; (7) write down which records were not run
  again, and why.

### Wave 53 lessons (2026-10-07; records under `tools/titan/results/wave53-gate/`)

- **The wire control has a "renumbered" class.** The extractor numbers a
  section's components with ONE running counter (`<name>-NNN`, `tests.list`
  order), so a carrier that gains components renumbers the ids of every later
  document in the section (U1: +1 over 10 css-lists documents; the reverted
  U2: +6 over 15 cssom documents). `wave53-gate/control-check.mjs` admits a
  byte-different document as "renumbered" only when it is identical once the
  id counter is stripped from `id` / `slot.parent`, every id shifted by the
  same amount, and that amount equals the running component-count delta of
  the content-changed documents before it — the explaining carrier is printed
  per row; anything else is a leak. A census of a bake's wire radius must
  therefore say "N content-changed + its id shadow".
- **An upstream bake that positions runs needs a device probe before the
  gate.** L1's replay composited the measured marker boxes onto the WEB
  picture and predicted counter-suffix android 0.9900; the device gave 0.9793
  with every marker on the wrong row. A replay never runs the native text
  layout; a score cannot see a wrong picture that keeps the ink; the
  pre-registered geometry row did. Rule: one-section `gate-driver.sh <id>
  --sections <sec>` of the lane tree + the family's `*.geometry.py` before
  the closing gate; never label a native cell "picture-correct" from a replay.
- **A hygiene probe on the shared tree measures the union.** `wave53-hh-probe`
  was planned as L5's own control and ran with every lane's unseamed edits in
  the tree; read with the union carrier set it HELD, read per lane it failed
  on the other lanes' carriers. Either run such a probe before the other lanes
  edit, or pre-register that it is read with the union set.
- **Same-host web capture is byte-deterministic; cross-host it is not.** On
  this host two runs minutes apart gave 186/187 and 1430/1435 web captures
  byte-identical (the rest real carriers); across the macOS 26 → 27 change
  every one of 236 sampled web captures differed in PIXELS (glyph AA, ≤ 0.0001
  in score). Controls are same-host pairs; the "re-encoded" class stays unused.
- **The installed-build hash is read right after provisioning, not during the
  fixture net**: `BASELINE=1 ./test-all.sh --gate-set` rebuilds and reinstalls
  the iOS harness per fixture, so a read mid-net can find the built .app
  missing (recorded and re-read in `wave53-gate/build-hashes.txt`).
- **`smoke.sh` builds the Tier-5/11 fixture JSONs itself** (`smoke-fixtures.sh`,
  idempotent): `apps/web-harness/public/fixtures/<Name>.json` is gitignored
  converter output and a fresh worktree has none — before wave 53 both tiers
  failed every probe with `fixture-ready-timeout` on a fresh tree, even with
  vite on the right port.

### Wave 54 lessons (2026-10-09; records under `tools/titan/results/wave54-gate/`)

- **A floor on a geometry-gated row is the pass threshold, not a replay
  magnitude.** Rule 3 fired at the probe on `hyphenate-character-001 ios` f
  0.9287 → P 0.9611 and `-003 ios` f 0.9337 → P 0.957 against 0.965 floors
  taken from the replay (≈0.979 / ≈0.977 = GBd − 0.006;
  `wave54-gate/stage2/probe-readout.txt:15-16`), with both GATING geometry
  keys PASS (`stage2/geometry-all.txt:23,26`) and faithful pictures
  (gained-03 rows 2 / 6) — the ~0.02 miss is TextKit's monospace glyph
  raster against Chromium's, not layout. Read literally, the reader named
  U1, U2-ios, U3 and U3b (`stage2/probe-readout.txt:110-113`); the plan RESTATED
  both rows to P with GEOMETRY OK and floor 0.95 (fd05b661, PLAN §10 item 7
  ¶2). The restatement's second clause, must-not-fall (≥ probe − 0.002),
  lives only in prose and a `wave54-plan/plan-build.py:832` comment —
  `adjudicate.mjs` R5 reads must-not-move cells against the base, never a
  fall against the probe (`wave54-gate/adjudicate.mjs:151-159`) — so it was
  read by hand at the closing gate (0.9611 / 0.957, equal to the probe;
  `wave54-gate/_note.md:150-151`). Rule: floors on geometry-gated rows are
  the WPT pass threshold (0.95); a replay magnitude is the row's `to`, never
  its `floor`, and the geometry key is the picture-correctness gate. Any
  clause a RESTATE adds is encoded in `expectations.json` and read by
  `adjudicate.mjs`, or it is not claimed.
- **A control pinned on the base picture's WRONG line fails loudly on the
  improvement it carries — and the skeptics had said so.** The
  `block-ellipsis-002 android` geometry control expected today's GEOMETRY
  WRONG (2 bands vs ref 3) verbatim although the capture is a U3 carrier;
  plan-skeptic round 2 named it (R2-N2,
  `wave54-plan/plan-skeptic-round-2.md:263`) and both fix passes deferred
  it as a nit (`wave54-plan/PLAN.md:1748`, `:1798`). At the probe it printed
  FAIL on the reference's three lines (`stage2/geometry-all.txt:47-48`; P
  0.9884 → P 0.9896) and cost a stage-2 decision (restated, fd05b661). The
  record's first account — "a plan defect the three skeptic rounds did not
  catch", its picture "movers-02 row 5" (the WEB cell: the Android Δ +0.0012
  is under the sheet threshold) — was corrected in PLAN §10 item 7 ¶3 at
  767cdf21 (`wave54-gate/_note.md:115-117` still lists the web row). Rule: a
  geometry control on a registered carrier pins the TARGET picture (or is
  report-only), never the base picture's wrong line; a skeptic finding
  against a gate instrument is fixed before the probe that reads it,
  whatever its severity label; a restated control cites its own platform's
  capture — sub-threshold movers make no review sheet.
- **A `--check` mode that still runs the real script's `git checkout` /
  `rm` is not a check.** Before 1cde1f48, `land-units.sh --check` redefined
  only `apply` (to `git apply --check`) and ran the L1 replay
  unconditionally — `git checkout -q HEAD -- tools/titan/bidi-bake.mjs
  tools/titan/bidi-bake.test.mjs; rm -f tools/titan/bidi-marker-bake.mjs` —
  which rewound the shared L1 files and wiped the lane's in-tree edits
  (restored byte-exact from the unit patches; the guard is
  `wave54-plan/land-units.sh:67-71`). The landing was then rehearsed in a
  throwaway worktree and landed 18 commits with L1's replay byte-exact
  (`wave54-gate/_note.md:53-57`). Rule: every destructive step of a landing
  or integration script (`git checkout`, `rm`, `git apply`) sits behind the
  mode flag and its dry-run path is first exercised in a throwaway
  worktree; no script that rewinds files runs on the shared tree while a
  lane holds unlanded edits.
- **On a fixture-net launch even "right after provisioning" is a race.**
  `wave54-open`'s net-launch read, seconds after `provision rc=0`, found the
  built iOS .app MISSING — `test-all.sh --gate-set` had already started
  rebuilding it (`wave54-gate/build-hashes.txt:7-12`) — and the post-net
  re-read fired after the driver had torn the emulator down (Android
  installed MISSING, vacuous; `:14-19`); `wave54-final`'s net launch showed
  the same race, pre-registered and annotated (`:39-43`). This refines the
  wave-53 lesson ("read right after provisioning, not during the fixture
  net"), which a net launch cannot satisfy. Rule: the installed-build hash
  of record is read right after `provision rc=0` of the CORPUS launch; a net
  launch's read is annotated, never of record, and a post-net re-read is
  taken while the devices are still up (the wave skill carries it since
  767cdf21).
- **A probe revert must withdraw its carriers into must-not-move, so the
  re-read of the probe that still had the unit fails on them.** The
  `REVERTED` table (`wave54-plan/plan-build.py:821-826`) withdrew
  CBB-android's 14 predictions, 7 geometry keys and 14 Android capture
  carriers into `mustNotMoveAfter`; the restated re-read of `wave54-probe`
  fired no revert rule and reported 11 leak signals, every one "must-not-move
  of probe-revert:CBB-android" (`stage2/probe-readout.restated.txt:94-108`;
  the record first said it reported nothing — corrected in 4967e6ae). Only
  11 of the 14 had moved (`flex-gap-decorations-006` android and
  `abspos-autopos-vlr-rtl` / `-vrl-rtl` android read Δ 0), so the
  proof-by-failure covers 11, and the stage-2 capture control predates the
  decision (score-side proof only). The closing gate read 0 leak signals,
  and its probe → final differential is exactly the eight CBB-android
  carriers that had moved by ≥ 0.002, back toward base
  (`wave54-gate/final/probe-vs-final.txt`). Rule: every REVERTED entry
  withdraws the unit's predictions, geometry keys and capture / wire
  carriers into `mustNotMoveAfter`; the probe is re-read with the
  regenerated expectations on the score side AND with `control-check.mjs`,
  the expected failure count recorded with the carriers that did NOT move
  listed as unproven; the closing gate must read 0 on exactly those cells.
- **Rule 4 reverts a unit that improves a picture but leaves a geometry
  source.** CBB-android erased the fail ink and grew the green box 160×60 →
  180×80 — base (36,36,195,95) with 4360 fail-ink px
  (`wave54-plan/compose-wpt-content-box-cb.geometry.out.txt:36`), probe
  (36,36,215,115) vs ref (36,36,235,135) on its GATING key
  (`stage2/geometry-all.txt:105-106`) — and scored f 0.9574 → P 0.9668 over
  its 0.96 floor (gained-05 row 6): a degenerate pass in waiting. Reverted
  by 8deddc19 (of 5b333c8a); it took back `nested-border-radius-clip` /
  `-2` / `-4` android P 0.9649 / 0.9689 / 0.977 → P 1 / 1 / 0.9999 and six
  Compose tests (3492 → 3486). Rule: GEOMETRY WRONG on a gating key reverts
  the unit even when the score rose and the fail ink vanished; the residue
  is queued with the probe picture (obligation 0(g)) and the unit returns
  only with that key OK.
- **Root-owned marker runs fixed the Compose row assignment that wave 53's
  item-owned runs got wrong.** Wave 53's attempt moved `counter-suffix
  android` P 0.9547 → P 0.9793 with every marker on the wrong row
  (`wave53-probe`); M′'s runs, owned by the bake ROOT, gave P 0.989 at stage
  1 (predicted ≈0.989) with every [M] key PASS
  (`wave54-gate/stage1/geometry-L1L2.txt:7-12`), the pictures looked at on
  all three (`wave54-gate/_note.md:98-104`), and the paint-chain reader
  added after the wire proof shown inert on device first (48/48 per-test IR
  identical, no stamp; `_note.md:91-93`, d0b1f3e5); the drop-M′ arm puts
  M′'s Android share at +0.0075 (P 0.9815 without it;
  `wave54-gate/final/ab-drop-Mprime.txt`). Not fully picture-correct:
  android stays DEGENERATE on rows 5–6, ios on rows 3–6. Rule: a bake that
  re-parents runs makes them owned by the bake ROOT, so no native container
  sizes them; it declines (stamps) when the item → root chain carries a
  paint effect; and it is device-probed with its family geometry key before
  any closing gate — the wave-53 rule held and is what caught the
  item-owned design.
- **`wl3-wire-differential.sh` cannot fail by its exit code.** Its pipeline
  subshell `cd`s into each tree and a failure only prints WARN; the closing
  node classifier prints CONTENT-CHANGED / RENUMBERED / ONE-SIDED and the
  counts but never sets an exit code, though its header calls any other
  changed document a LEAK to stop on
  (`wave54-hyphenate-character/wl3-wire-differential.sh:26`, `:37-43`,
  `:46-64`). The first [W-L3] attempt, mis-invoked with a relative out dir,
  printed `exit 0` with 30 one-sided sections; the absolute-dir re-run gave
  1397 identical · 23 content-changed · 15 renumbered · 0 one-sided
  (`wave54-gate/_note.md:65-79`), and the set equality with
  `unionWireCarriers` was checked programmatically instead
  (`wave54-S1/wl3-setcheck.out.txt`; S1 N2, queued — obligation 0(m)).
  Rule: a differential instrument exits non-zero on any one-sided section,
  any pipeline failure, or any changed set that differs from the
  pre-registered carriers; it resolves every path to absolute before it
  `cd`s; its output is not read as a verdict until its exit code can be red.
- **Every gating geometry probe the plan wrote passed some skeptic's fake
  before it was hardened — four times in one wave.** Round 1 M2:
  `ua-heading-face.geometry.py` never checked band tops (fakes +2 / +3 / +4
  px OK; `wave54-plan/PLAN.md:1687`); round 2 R2-M1: the GAP probe printed
  GEOMETRY OK ×3 on a mis-indexed rule segment at SSIM 0.9919 (`:1721`);
  round 3 R3-S3: the flex-gap probe passed wrong vertical extents
  (`:1767`); S1 should-fix 1: both [M] probes printed GEOMETRY OK on a
  counter-suffix capture with the "." run whitened
  (`wave54-S1/_note.md:336-341`; fixed with the marker-left x134 ±2 rule,
  075059e8). A fifth, R3V-S1 — the same flex-gap probe passes a row-rule
  segment with the wrong HORIZONTAL extent — has no disposition (obligation
  0(m)). Rule: a gating geometry probe ships with its own fake set — the
  target ink removed, each run shifted ±2–3 px, each segment shortened, a
  count-preserving rearrangement — every fake red while the ref and the
  base still print their recorded lines, before the key may gate a unit.
- **The static carrier predicate under-counted CBB-android by three
  captures; the builder's behavioural census found them.** L4's census
  added `position-absolute-semi-replaced-stretch-{button,input,other}`
  android (CBB captures 11 → 14, L4 predictions 26 → 29;
  `wave54-plan/PLAN.md:1626-1629`), and all three moved at the probe (f
  0.9739 → 0.9843, 0.4117 → 0.4555, 0.4396 → 0.4679 — leak signals of the
  withdrawn unit, `stage2/probe-readout.restated.txt:100-102`); unregistered,
  they would have been three false leaks. Rule: a lane's carrier set is its
  behavioural census (the unit's predicate run over the per-test IR it
  changes), not the brief's static predicate; the plan regenerates from the
  census before landing.
- **The plan's prose went stale the moment a hand-off regenerated
  `expectations.json`, and only the machine-read file was right.** 25cbd1c2
  applied the lanes' plan-side hand-offs through `plan-build.py` and its
  generated files, not PLAN.md, which went on saying iOS carriers 27 (24), 19
  revert units (18), ceiling 1134 / 1125 (1131 / 1122), four DEGENERATE
  (8), 26 L4 predictions (29) (S1 should-fix 7,
  `wave54-S1/_note.md:367-381`); §10 item 6 restated them and ruled that it
  and `expectations.json` win (`wave54-plan/PLAN.md:1622-1625`). §10 itself
  now carries two "item 6" and two "item 7" (list items at `:1622` /
  `:1655`, headings at `:1800` / `:1833`; the gate record's "§10 item 7"
  means the `:1833` heading), and its two accounts of the S1 [M] fix
  disagree (x133 ±2 at `:1657-1658`, x134 ±2 at `:1806-1810`; the probes
  read 134). Rule: a commit that regenerates `expectations.json` restates
  every prose number it changes in the same commit, or the prose cites the
  generated file instead of carrying numbers; addendum items are numbered
  once (a later heading continues the list, never reuses an item number).
- **Evidence of record in gitignored `*.log` files does not land.** S1
  found 76 lane `*.log` files cited as the record of value, matching
  `.gitignore:21` (`*.log`) and uncommitted (`wave54-S1/_note.md:342-351`);
  the fix pass force-added 104 `*.log` paths (075059e8 — the larger count
  includes skeptic and fix-pass logs, not reconciled file by file), and six
  gitignored dry-run `out/` files are still untracked (obligation 0(o)).
  Rule: lane evidence is written as `.txt` (or force-added in the records
  commit), and the pointer audit checks `git ls-files` for every file a note
  cites.
- **A count restamp rewrote a dated historical sentence, and the first
  restore fixed only half of it.** c6f796ca changed the tripwire header's
  wave-51 negative-control record (executed 2026-09-16 on 8c4ad393) from
  "130/130 stem tests red" and "all 390 PNGs" to "130/136" and "408";
  2d068100 restored only the 390, 767cdf21 the 130/130
  (`tools/visual/label-chrome-tripwire.test.mjs:37`) — against the L7 note's
  own decision that the dated record stays
  (`wave54-label-chrome/_note.md:50-53`); the instruction list in
  `expectations.json` had carried "tripwire header 130 -> 136 / 390 -> 408"
  without the brief's caveat. Rule: a restamp never edits a dated record
  sentence; live counts live in count-free comments or derived tables, and
  an instruction list copied from a brief keeps the brief's caveats
  verbatim.
- **A scripted multi-file doc edit skipped three of its lines and the
  commit went ahead with a subject that claims them.** c941633e's subject
  lists the fixture's gate / baseline sentences, the tripwire header counts
  and the wave-53 correction, but its diff touches only `docs/STATUS.md` and
  `tools/visual/gate-fixtures.txt` besides the 18 PNGs and the seed records;
  c6f796ca landed "the three lines the seed commit's script skipped"
  (`fixtures/combinations/all-then-color.json`,
  `tools/titan/results/wave53-gate/_note.md`, the tripwire header). Rule: a
  scripted edit asserts each replacement applied and aborts before `git
  commit` on any skip; a commit message names only what its own `git show
  --stat` shows.
- **The android-harness suite came back UP-TO-DATE in ~1 s twice — a
  stamped count from a task that ran no tests.** Sweep 2 printed "BUILD
  SUCCESSFUL in 930ms" while its notes said "task executed"
  (`wave54-gate/sweep-landed.pre-probe-decisions.txt:9,13-15`; re-run with
  `--rerun-tasks`: 169 in 14 s, 9d7f4250), and the final sweep "BUILD
  SUCCESSFUL in 1s" (`sweep-landed.txt:9,13`; re-run: 169, 13 s) — the wave
  skill gave `--rerun-tasks` to converter and compose but not to
  `:app:testDebugUnitTest` (its sweep line carries it since 767cdf21,
  `.claude/skills/wave/SKILL.md:169`). Rule: every Gradle suite in the
  single-writer sweep runs with `--rerun-tasks`; a sweep line with a ~1 s
  wall is re-run before it is stamped, and "executed" is read from the task
  outcome, never written by hand.
- **A broad orchestrator commit captured a running instrument's partial
  output.** c7e37409 committed 379 half-written pre-side [W-L3] per-test-IR
  files and a 0-byte `wl3-diff.out.txt` (S1 N7,
  `wave54-S1/_note.md:400-402`); 8b8bff58 deleted them (net zero after the
  squash), and the trees now live gitignored at
  `tools/titan/runs/wave54-wl3-diff/` (`wave54-gate/_note.md:70`). Rule:
  instruments write bulky intermediates under gitignored
  `tools/titan/runs/<id>/`, and while any instrument is writing,
  orchestrator commits stage named paths only (no directory-wide add).
- **On an unchanged host the whole pipeline is byte-deterministic on all
  three platforms, not only web.** `wave54-open` reproduced `wave53-final`
  1435/1435 on web, iOS, Android and the wire, 0 movers even at |Δ| ≥
  0.00005 (`wave54-gate/control-open.txt:92-97`, `score-open.txt:4`) —
  extending the wave-53 lesson, which measured web only. The iOS .app digest
  is reproducible too: 62d5b2b9… at `wave54-open` equals the wave-53 corpus
  build (`build-hashes.txt:17-19`), and 38ea8fdc… holds at `wave54-pre`,
  `wave54-probe`, `wave54-final` and all three A/B arms with no Swift change
  after 206d71d9 (`:24`, `:30`, `:36`, `:51`). Rule: an opening gate on an
  unchanged host is expected byte-identical on all three platforms and the
  wire — any non-identical capture there is a divergence to explain — and an
  unchanged-Swift tree must reproduce the previous iOS .app digest (the
  Android apk sha1 is no such witness — the apk-sha1 lesson below).
- **An A/B arm runner that switches branches must write its records after
  the tree is restored.** The arm runner appended each arm's
  installed-build block to `build-hashes.txt` on the throwaway arm branch,
  and its `git checkout -f` restore discarded all three; only its stdout
  survived — android MATCH ×3 with the sha1 values lost, the iOS digest
  38ea8fdc… ×3, the corpus launch's (`wave54-gate/build-hashes.txt:45-52`,
  marked RECONSTRUCTED). The three read-outs (`final/ab-drop-W1.txt`,
  `ab-drop-Mprime.txt`, `ab-drop-U3b.txt`) are intact because they were
  written after the restore. Rule: a device-run script that checks out
  another tree writes every record (hash blocks, read-outs) only after `git
  checkout -f` back to the branch of record, or to a path outside the tree
  that it copies in afterwards; the pre-registered arm recipe
  (`expectations.abRead`) gains that clause.
- **The Android apk's sha1 is not build-reproducible, so apk sha1 equality
  ACROSS launches is not a check — built == installed on one launch is.**
  The apk the drop-U3b arm left on the restored tree (a tooling-only revert,
  Compose sources identical to the corpus launch's) reads 62384c7e… against
  the corpus launch's 3e6173df… (`wave54-gate/build-hashes.txt:53-56`,
  `:34`); the iOS digest IS reproducible (above). The gate note's first
  reading of 3e6173df ≠ fa7cd266 as "CBB-android left the tree" was
  corrected at 76da5c27 (`wave54-gate/_note.md:131-134`). Rule: read an
  installed-build record as built == installed on the same launch; never
  attribute an apk sha1 change between launches to a source change without
  a second witness.
- **U3b trades platforms, and its A/B arm had to be read for magnitude, not
  direction.** U3b (d64d4c6e, a line-start `<br>` takes its host's declared
  line box) earns `hyphenate-character-004 android` f 0.9456 → P 0.9774 and
  +0.019–0.023 on web / android `-001` / `-003`, and costs every iOS
  hyphenate-character cell — `-001` / `-002` / `-003` −0.0167 / −0.0158 /
  −0.0188 and `-004 ios` P 0.9742 → f 0.9477, the gate's one
  hyphenate-character prediction miss (`wave54-gate/final/ab-drop-U3b.txt`)
  — with the iOS picture still FAITHFUL, lines 1–2 px up
  (`final/cell-review.second-reader.json`). The plan's `abArms` expectation
  ("iOS unchanged or up when dropped") was right in direction and silent on
  a P → f. Rule: a pre-registered A/B arm whose expectation reads "the other
  platform unchanged or up when dropped" is read for MAGNITUDE at the gate;
  a P → f it reveals is named in the PR and queued (here obligation 0(f)),
  not left inside "unchanged or up".

### Wave 55 lessons (2026-10-13; records under `tools/titan/results/wave55-gate/`)

- **A same-renderer structure read whose reference is the BASE capture reads
  the base's defect as the rule.** L3's `[S] bidi-tab-001 android rtl-rows`
  printed `ink: band y106 2 blue components vs wave55-open 3` on a right
  picture: the ref's band y106 holds the square x124–135 and the '0' x114–122
  (two components); `wave55-open` stranded the '0' at x210–219 outside the box
  (three); `wave55-pre` put it at x115–123 touching its square (two), every
  RTL row `■0` / `0■` as the ref's (`wave55-pre css-text/bidi/bidi-tab-001
  android P 0.9929`, from P 0.9805). The read's premise — the unit moves runs
  and never adds, splits or merges ink — fails when a moved glyph lands
  against its square (PLAN §10 item 10). Encoded: a band is also accepted when
  it equals the decided device picture's same-platform band (`INK_RUN_DEFAULT
  = 'wave55-pre'`, additive like `TWIN_RUN`); 8 device-picture fakes read
  WRONG (`tools/titan/results/wave55-plan/stage1-mutations.out.txt`). Rule: a
  read "vs the base" needs the base's picture to be right in the band it
  reads, or the decided device picture as a second reference
  (`tools/titan/results/wave55-plan/ship-notes.md` §1 item 6).
- **A glyph-identity read against Chromium's raster is a cross-font read.**
  L5's `[H] counter-suffix ios` read `row 3 letter profile 0.80 vs its own ref
  letter, 0.88 vs row 4's` on the RIGHT picture (`א.` / `ב.`, each period
  after its letter); against the device's own letters the margins read 1.00
  own / 0.83 other, and the ok-all replay's Noto glyphs read 0.775 / 0.867
  against the device's — the cross-font profile misjudges in both directions
  (PLAN §10 item 11). Encoded: a native row is also accepted when it is nearer
  its own row's letter in the decided capture (`twin_letters`), and a
  same-capture duplicate read closes the hole that OR opens (`corr(row3, row4)
  < 0.95`); the swapped, duplicated and block-letter fakes read WRONG
  (`stage1-mutations.out.txt`). Rule: glyph identity is read against same-font
  references only — the device's own decided capture (additive) plus a
  same-capture duplicate read.
- **A carve-out measured on Catalyst was 1 px short on the device.** The `[K]
  counter-suffix ios` control read 4 px at x136 on rows 11–12 — the right
  anti-aliasing fringe of U3-ios's `tnum` period glyphs, 1 px outside the run
  boxes x130–135 measured on Catalyst
  (`tools/titan/results/wave55-counter-suffix-rows/fix-r1.u3-boxes.measure.out.txt`).
  The zone now starts at x137 and the column is read by a residual window
  recorded from the device capture (PLAN §10 item 12). Rule: a run box or zone
  measured off-device is re-measured on the first device capture before a key
  that reads it may decide a unit.
- **A residual window recorded from a device picture is read by identity to
  that picture, never by a palette widening.** The corners of L6's safe cells
  hold three-colour blends ((135,15,121), (179,102,77): the dotted outline's
  half-pixel dot over black and yellow) that neither `segment` nor `box` AA
  can name; inside a RECORDED window of a cell with a decided device picture,
  a pixel equal to that picture's pixel is accepted at tolerance 0, and
  outside the windows nothing changes (PLAN §10 item 12). Proof: a pixel at
  x136 outside both windows, a red pixel inside one and a pixel at x140 on row
  11 each FAIL (`stage1-mutations.out.txt`); 46 fixed pictures read 0 / 0 / 0
  (`tools/titan/results/wave55-plan/fix-r6.zones.stage1.out.txt`).
- **A `--check` must re-derive from the sources it was written from.**
  `fix-r6.zones.py --also wave55-pre:<cells> --write` re-recorded five cells'
  windows from the device captures; had the `--also` sources not been
  recorded, every later `--check` would have read the window literal as STALE.
  They are recorded inside the block `--write` rewrites (`residual-read.py`
  `WINDOWS_ALSO`), and `--check` exits 0 (PLAN §10 item 12). Rule: a generated
  literal records every input it was derived from, and its `--check`
  re-derives from those inputs, never from defaults.
- **A replay that composites glyph crops cannot see a device's line pitch —
  the wave-53 rule, on a text run.** L1's replay predicted NB-ios at +0.016 on
  `hyphenate-character-002 ios`; the device read Δ −0.0369, P 0.9534 → f
  0.9165, a lost carrier, with every gating row `→ LINEBOX OK` and the three
  sibling cells up — the rounded line box tightened the pitch of the host
  whose breaks carry no hyphen glyph, which the replay never laid out (PLAN
  §10 item 13;
  `tools/titan/results/wave55-gate/stage1/wave55-pre/sheets-lost/lost-01.png`).
  Rule: a unit that changes a native line box gets its one-section device
  probe with every host family of its radius as a GATING row — `-002` was a
  report key (obligation 0(f)).
- **A pre-registered probe-time arm split a two-unit miss into its causes
  before the reverts.** `drop-L4-U2` ran against `wave55-pre` at 53f11bba,
  before any revert, as pre-registered: U1 alone read the expectation's arm M
  to the third decimal (`-014` ios 0.9337 / android 0.9328;
  `tools/titan/results/wave55-gate/final/ab-drop-L4-U2.txt`, arm tree
  45473b32, android MATCH / ios MATCH), so the face is U2's and right and the
  5-px error is U1's margin (PLAN §10 item 14). Rule: a lane whose units stack
  (margin, then face) pre-registers a probe-time arm and runs it before its
  reverts, so the re-queue names a source, not a lane (obligation 0(g)).
- **Commits cited plan addendum numbers before the list was complete.** The
  five revert commits cite "PLAN §10 item 7 / 8" and the decision commit
  00201165 "items 4-9", written before the nine pre-landing items were
  counted; they are items 13 / 14 and 10–15 (PLAN §10 item 15 "Numbering"; the
  probe comments and the `reverted.json` rows were renumbered in a follow-up
  regeneration). Rule: a commit names a decision by its decision-file row
  (`probe-decisions/reverted.json` row N) or its gate cell, and cites a §10
  item number only once the item is written.
- **A probe decision left the readers' records on the old plan.** The stage-1
  regeneration left `final55-analysis.sh` STALE on b773904f (re-rendered at
  aaf51b1b), `readers-calibration.sh` reading a hard-coded carrier the reverts
  withdrew (84e6d26a) and the probes' self-check wanting verdicts on withdrawn
  keys (07dd8453, 4ce7b2b0); the looks regeneration re-rendered the read-out
  and left the calibration record on e65366b6 (334e2fde;
  `tools/titan/results/wave55-gate/readers-calibration.txt`). Rule: obligation
  0(d)'s recipe runs in the commit of every decision, and the record says
  which reader was not re-run and why.
- **A may-move rule decided by a look had no input the adjudicator reads.**
  The first closing read-out failed `adjudicate.mjs` R5 (must-not-move 4087,
  moved 3) on exactly the three L6 may-move stems whose pictures stage 2 had
  already looked at and recorded as `mayMoveRule`'s first, "a band now under
  its child": the adjudicator reads the complement and has no may-move class,
  and the rule's text — "stops the ship until its picture shows one of three
  pre-registered pictures" — named the decision without a mechanical reading
  (PLAN §10 item 17). Encoded: `probe-decisions/looks.json` (append-only) →
  non-gating, undirected prediction rows that leave the complement (e65366b6 →
  77a06f67); `probe-readout.mjs` prints a recorded look as `LOOKED`; the same
  closing record read with the pre-looks expectations keeps its 3 leak signals
  (`tools/titan/results/wave55-gate/final/probe-readout.looks-proof.txt`).
  Rule: every pre-registered rule whose decision is a look has an append-only
  decision file the generator reads, written before the closing read-out — and
  a look certifies its pre-registered picture class only: two of the three
  looked-at cells are DEGENERATE in the cell review (obligation 0(b)).
- **The fixture net's first closing attempt lost one Android column,
  transiently.** `composition-test.json` came back with 0 of 32 Android
  captures after "Installed on 1 device" ("count stuck at 0 for 20s — app may
  have crashed"; iOS 32, web 32) → exit 7, while the other eight fixtures
  exited 0 (`tools/titan/results/wave55-gate/final/fixture-net.attempt1.txt`).
  Attempt 2, with a detached logcat tap on the pool emulator from `provision
  rc=0` to the driver's exit, captured 32 / 32 / 32 and exited 0 on all nine,
  the logcat showing no harness crash (`final/fixture-net.attempt2.txt`).
  Rule: an exit 7 is re-run with a logcat tap, both attempts are recorded, and
  R8 is read on the attempt that holds — never `SKIP_ANDROID=1`.
- **Two launches were refused by load the session itself made, and both
  refusals were right.** The closing fixture-net launch at load1 6.25, right
  after the corpus run's own teardown
  (`tools/titan/results/wave55-gate/final/net-launch.refused.driver.txt`), and
  the closing arm `drop-L6-U2` at load1 6.11 while the cell review's readers
  loaded the host (`final/ab-drop-L6-U2.refused.driver.txt`); both ran later
  on a quiet host, never `--force`. Rule: a device run waits for the session's
  own agent fan-outs to finish and for a corpus launch's teardown to settle;
  the quiet-host refusal is a schedule signal, not an obstacle.
- **The wave-54 apk-sha1 "irreproducibility" was the embedded asset** (a
  correction to the wave-54 lesson "The Android apk's sha1 is not
  build-reproducible" above). The Android harness apk embeds exactly one
  asset, the tmpOutput.json IR that `test-all.sh` syncs in ("Syncing IR to
  each platform"), and the fixture net rewrites it, so the wave-54
  corpus launch's apk and its arms' apk differed by that asset; at
  `wave55-open` provisioning found `:app:assembleDebug` up to date and the apk
  on disk unchanged since the first wave-54 arm's build
  (`tools/titan/results/wave55-gate/_note.md` "The apk sha1 question
  settled"). Every wave-55 hash block after `wave55-open` carries an `asset`
  line (`tools/titan/results/wave55-gate/build-hashes.txt`). Rule: digests are
  compared across launches only on the same asset line; built == installed on
  one launch stays the check of record (obligation 0(a)).
- **A throwaway `--check` of the landing needs the untracked deliveries copied
  in.** `land-units.sh --check --root <throwaway>` on a clean checkout
  reported 50 "MISSING" errors and touched nothing — the throwaway held none
  of the untracked lane deliveries nor the gitignored force-add files; after
  the seven lane dirs and the six wave-54 `out/` files were rsynced in, it
  printed 0 errors, 0 warnings — landable
  (`tools/titan/results/wave55-gate/_note.md` "Landing"). Rule: a throwaway
  rehearsal copies in every untracked or gitignored input the manifest names,
  or the records commit lands first.
- **The adversarial second reader caught a FAITHFUL label that a
  pre-registered WRONG report row contradicted.** On `counter-suffix ios` the
  first reader found the picture the ref's row for row; the second reader
  measured row 1's `1.` proportional (ink x48–52) where the ref draws the
  footed tabular `1` (x46–53) — the `[L]` report row the plan had
  pre-registered WRONG on both natives — and the label became DEGENERATE
  (`tools/titan/results/wave55-gate/final/cell-review.json`
  `notes.secondReader`; 40 agree, 11 disagree of 51, ten of them
  description-only). Rule: a cell's pre-registered report rows go to its first
  reader with the PNGs.
- **Notes the next wave's instruments start from** (`ship-notes.md` §4,
  obligation 0(o)): L6 XR3 — a bordered box with overflow-x `visible` and
  overflow-y `clip` needs a per-axis band split (0 carriers today);
  `probes-selfcheck.py` §C4 resolves its fake run id with `os.path.relpath`
  and prints MISSING under a symlinked `tools/titan/runs` (one-line fix:
  `realpath`); the L5 score arms model only row 9's `1` for U3-ios, so a
  counter-suffix iOS score prediction stays MED until they are re-grafted.

### Wave 56 lessons (2026-12-25; records under `tools/titan/results/wave56-gate/`)

- **A wide wave works.** 19 builder lanes ran at the same time, each in its own
  tree. Each fix was one commit. The commits were cherry-picked in lane order,
  so a fix can still be taken out alone. 96 commits landed and none was dropped
  (`tools/titan/results/wave56-plan/PLAN.md` section 10).
- **Check the combined tree, not only the lanes.** After all lanes had landed, a
  second model checked them together. It found four gaps between lanes that no
  lane could see (d7954901).
- **Look at every changed picture before the closing run.** After the first full
  device run two readers looked at all 542 changed cells. They found six worse
  pictures that the scores hid. Six repair commits followed
  (`tools/titan/results/wave56-repairs/`). A second run of six sections showed
  that only the named pictures had changed
  (`tools/titan/results/wave56-gate/stage2/wave56-probe2/looked-at.txt`).
- **A score can fall while the picture gets better, and the other way round.**
  Five of the 19 repaired pictures score a little lower and are closer to the
  reference. Write such cells down before the run, and judge the picture.
- **Split the work by model.** Opus builds. Fable only checks finished work.
  Scripts or small models do the mechanical work.
- **Try web changes in a hidden browser first.** Each lane could draw its own
  web
  tests that way before any device run. It saved device time.
- **Run gate steps in bash, not zsh.** In zsh a pattern such as `runs/wave57*`
  that matches nothing stops the whole command.

### Wave 57 lessons (2026-12-25; records under `tools/titan/results/wave57-gate/`)

- **Do not start the gate right after the test suites.** The first opening launch
  was refused at load 6.21. It was started again when the load had settled, and
  not forced (`tools/titan/results/wave57-gate/open-launch.refused.driver.txt`).
- **A missing box that arrives can make the picture worse.** The extractor now
  reads twelve levels, not five. Web became exact, but Android got a large red bar
  in css-anchor-position/anchor-position-multicol-nested-001, because the natives
  cannot lay the new boxes out. The unit was kept. Before such a unit, ask of each
  native whether it can draw what will arrive, and do not predict a pass from the
  document alone (`tools/titan/results/wave57-plan/probe-decisions/restate.json`).
- **A pass can come from the ink check going quiet.** Two of the four passes that
  must not be counted flipped because more ink arrived, in the wrong place, and
  the amount of ink came close enough to the reference for the coverage check to
  stop firing. The score itself fell in one of them.
- **Count red pixels.** A test whose reference has no red and whose picture has
  some is a false pass. A count over the pictures that wave 57 had named found
  native passes with 2000 to 10000 red pixels, most of them in columns. It takes a
  few lines of script and no device.
- **A fix can land and do nothing on one platform.** Two Android pictures are the
  same file as before although their unit was built and tested. The unit tests had
  checked the decision and not the drawn box. After a trial run, list for each
  unit the cells it named whose picture did not change.
- **Android measures lines in whole pixels.** A repair that allowed half a pixel
  had no effect on the device, because the platform had already rounded. The limit
  of a line is the whole pixel that holds its declared width (c75e53a1).
- **A right rule can uncover an older fault.** A capital letter made a word a
  fraction wider and it wrapped; a definite height put a child below the text of
  its box. Repair the older fault and keep the rule.
- **Every changed picture looked at twice is worth it.** 667 pictures, two readers.
  They found 11 worse pictures and 11 gained ones that should not count as they
  were; 31 small commits repaired most of them, and a short run of ten sections
  showed that only the named pictures had changed.
- **A repair is checked as well.** Four repair lanes were each read by a second
  model, which found small gaps in all of them, among them two rules that Android
  and iOS had read differently.
- **Commit hashes in the lane notes are those of the lane branches.** The landed
  commits have other hashes. Find them with `git log --grep "wave57/L8 U1"`.

### Wave 58 lessons (2026-12-26; records under `tools/titan/results/wave58-gate/`)

- **Look at every picture, not only at the failing ones.** The audit read all
  pictures of `wave57-final` before any lane was chosen. It found 1172 wrong
  pictures, 858 of them on passing tests, with 307 causes (`docs/STATUS.md`).
  The red on passing pictures fell from 106 cells to 23, while only 39 cells
  were gained: the pass count shows a small part of such a wave.
- **An opening run can be skipped on evidence.** No code that draws had changed
  since the last closing run, which `git diff --stat` shows in one line. The
  time went into a trial drawing of the joined tree.
- **The Mac replay is not the simulator.** 90 pages look visibly different on
  the simulator from the replay that the lanes and the review had used. 71 of
  them were read again after the closing run. Plan for that reading, or draw the
  joined tree on the simulator once.
- **A right rule can lower a score.** Marker digits have one width now, as in
  Chrome. Pages whose reference spells the marker out as plain text lost a
  little, and web draws one shape of list the other way (item 59.10). Ask
  whether the reference uses the feature or imitates it.
- **A review of the joined tree pays.** It found 38 defects after all lanes had
  landed; 37 were repaired, one on Android only (long text in collapsed tables
  on iOS, item 59.23b).
- **Lanes without a picture are not finished.** Several lanes shipped without an
  Android picture because the lab emulators failed. Their pictures had to be
  judged from the closing run.
- **A lost section is a fault to trace, not to repeat.** css-contain lost its
  web pictures twice in one launch. The third try would have hidden a fault that
  had cost four other sections a second attempt.
- **Commit hashes in the lane notes are those of the lane branches.** Find the
  landed ones with `git log --grep "wave58/L47"` on `campaign/wave58`; dev has
  one squash commit.
