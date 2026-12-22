# Migration proposal: point the wave process at the shared gate toolkit

**This is a PROPOSAL. Nothing in it has been applied.** The files it names (`.claude/skills/wave/SKILL.md`,
`docs/BACKLOG.md`) are orchestrator-owned and were not edited on this branch. Line numbers are those of this branch
(dev `919db670`), checked on 2026-12-21; the campaign tree's copies of both files are byte-identical to them.

Background in one paragraph: a **wave** is one round of the applier campaign, ending in a device **gate** that decides
whether it ships. Until now each wave copied its gate helpers into `tools/titan/results/wave<NN>-gate/` and
`wave<NN>-plan/` and edited them. `tools/titan/GATE-TOOLKIT.md` documents the shared copies that replace them and a
runbook verified end to end on a synthetic wave. This file lists what must change in the two process documents so that
the next wave uses them.

## 1. Order of the switch

> **Correction, 2026-12-22. The text of this section below is superseded where it says that wave 56 is mid-flight.**
> Wave 56 was stopped at the owner's request on 2026-12-12 (campaign worktree, untracked:
> `tools/titan/results/wave56-gate/_note.md`, "STOPPED at the owner's request"). Its opening run `wave56-open` has 1 of
> 30 sections and was never scored. No plan and no lane brief was written; what `wave56-plan/` holds, besides a table
> of the scored cells of `wave55-final`, is unreviewed scratch. So there is no running wave to protect, and the order
> of the switch is the owner's decision again. Two options:
>
> - **Wave 56 restarts on its per-wave copies**, and steps 1 to 5 below apply as written. It needs: the rest of the
>   opening run (`gate-driver.sh wave56-open --skip-fixture-net --resume` continues it, on the same tree only), its
>   per-wave read-out `open56-readout.sh`, a plan made from the start, and the other per-wave tools copied from wave 55
>   as before. Boot the seed simulator first and let the host settle; the installed-build record in
>   `_note.md` holds only if nothing rebuilt the harness apps since. Sections 2 and 3 wait until it is merged; wave 57 is the first wave on the shared tools.
> - **Wave 56 restarts as the first wave on the shared tools.** It needs: this toolkit on dev after a green first Linux
>   run (step 1), then sections 2 and 3 applied as one docs-only PR (step 3) before the wave starts, then step 4 with
>   56 in place of 57, and a complete opening run. The shared tools have so far been run end to end only on a synthetic
>   wave.
>
> With either option: the repair of the twelve tests that lost their saved runs is on the local, unmerged branch
> `campaign/wave56-corpus-run` (STATUS: PARTIAL). Until it lands, three Swift tests (`IRDecodeSeamTests`) fail on this machine.

The current wave (56) is mid-flight in the campaign worktree: its `wave56-gate/` and `wave56-plan/` exist there,
untracked, and its open read-out runs the per-wave `open56-readout.sh`. Nothing below touches it.

1. **Land the toolkit branch on dev**, after its first CI run on ubuntu-latest is green (the toolkit has never run on
   Linux; the doc test-count stamps are restamped by the orchestrator in the same PR). This adds files only; no
   per-wave folder, no running wave and no process document changes.
2. **Let wave 56 finish with its own copies.** Do not swap a tool under a running wave: the plan, the read-outs and
   the records of one wave must come from one set of readers. Wave 56's records stay the record of wave 56.
3. **After wave 56 is squash-merged**, apply sections 2 and 3 below as ONE docs-only PR to dev (no code, no gate).
   Run `bash tools/visual/doc-staleness-check.sh` on it.
4. **Wave 57 is the first wave on the shared tools.** Its Phase 1 writes the data files of section 4 instead of copying
   scripts, and its plan is built with `tools/titan/plan/plan-build.py --wave 57`. Do the first steps of the runbook
   (cells snapshot, plan-build, plan-prose, land-units `--emit-manifest`, render) before any device time, so a
   surprise costs no device window.
5. Outside the repository (user-owned, not editable here): the user memory `lane-fanout-model-and-resume.md` still
   names `wave52-plan/build-workflow-v2.js` as the Workflow template; repoint it to
   `tools/titan/wave-workflow/render.mjs` with a per-wave `lanes.json`. `~/.claude/skills/wave` is a link into the
   campaign worktree, so the SKILL.md edit reaches it at the campaign tree's next resync to dev.

## 2. `.claude/skills/wave/SKILL.md`

> **Note, 2026-12-22.** The line numbers below are those of `SKILL.md` on dev at commit `919db670`, before the target-picker
> blocks were added to it. They no longer match; search for the quoted texts instead.

| where | current text (quoted) | proposed replacement |
|---|---|---|
| `SKILL.md:85-87` (Phase 2) | "One Workflow call, all lanes parallel, each returning the structured schema `{lane, findings, changes[], expectedFlips, suites, risks, deferred}`. The COMMON preamble every lane gets:" | Insert before it: "The Workflow script is generated, never hand-copied: write `tools/titan/results/wave<N>-plan/lanes.json` (format: `tools/titan/wave-workflow/README.md`), then `node tools/titan/wave-workflow/render.mjs --lanes <plan>/lanes.json --wave <N> --out <plan>/build-workflow.gen.js` and commit it; `--check <plan>/build-workflow.gen.js` must match before launch (exit 1 = drift). Lanes with no geometry probe in the plan are told they owe no geometry self-test." Then keep the sentence as is. |
| `SKILL.md:72-81` (Phase 1, end) | "…all other lanes work from the frozen gate captures + refs." | Append: "The plan is DATA: `wave<N>-plan/plan.json`, `lanes.txt`, `expectations.txt`, `decisions.txt`, `probe-decisions/*.json`, `landing.tables`, `lanes.json` (`tools/titan/GATE-TOOLKIT.md` section (d)). Snapshot the run of record with `node tools/titan/cells.mjs dump wave<N-1>-final --json <plan>/cells-wave<N-1>-final.json`, build with `python3 -B tools/titan/plan/plan-build.py --wave <N> --out <plan> > <plan>/plan-build.out.txt`, render PLAN.md with `tools/titan/plan/plan-prose.py --fill` / `--check`. Copy no script into `results/`." |
| `SKILL.md:204-209` (Phase 5, scoring) | "Scoring: full per-section deltas vs the previous snapshot; capture columns verified against tests.list; every skeptic watchlist cell checked by name; …" | Prepend: "The read-outs are one command each, from `tools/titan/results/wave<N>-gate/readout.json`: opening `node tools/titan/readout.mjs open --data <gate>/readout.json --no-plan`; each stage probe `node tools/titan/readout.mjs probe --data <gate>/readout.json --wave <N> --stage 1` (or `2`); closing `node tools/titan/readout.mjs final --data <gate>/readout.json --wave <N>` (exit 0 HOLDS / 1 FAILS / 2 UNFINISHED; `--print` lists the steps first). Each launch's installed-build read is `bash tools/titan/build-hash.sh "<run> corpus launch (<what>, launch 1)" --out <gate>/build-hashes.txt`." Keep the rest. |
| `SKILL.md:219-220` | "the committed proof (`node tools/titan/red-square-census.mjs <run-id>`)" | "the committed proof (`node tools/titan/red-square-census.mjs <run-id>`; the closing read-out writes it to `<gate>/final/red-square-census.txt`, and `node tools/titan/cell-census.mjs red-square <run-id>` takes `--runs-root` / `--tree-root`)" |
| `SKILL.md:252-255` | "…is first exercised in a throwaway worktree: wave 54's `land-units.sh --check` rewound the shared files and wiped a lane's in-tree edits (restored byte-exact from its unit patches)." | Keep the lesson; append: "The shared engine is `bash tools/titan/land-units.sh --tables <plan>/landing.tables --manifest <plan>/landing-manifest.json --exp <plan>/expectations.json --root <throwaway clone> --check`; it refuses a `--root` that shares this tree's git store unless `--live` is given, which only the landing itself passes." |
| `SKILL.md:261-268` (the regeneration rule) | "`plan-build.py` is not the whole chain. After wave 55's stage-1 reverts and re-pins, the generated closing read-out had to be re-rendered (`wave55-gate/final55-analysis.gen.py`, then `--check`: …" | Keep the wave-55 history; add after it: "With the shared tools the chain is: append the decision row; `python3 -B tools/titan/plan/plan-build.py --wave <N> --out <plan> > <plan>/plan-build.out.txt`; `python3 -B tools/titan/plan/json-intended-diff.py <old expectations.json> <plan>/expectations.json "<label>" tools/titan/plan/plan-build.py --appends-only` (it answers NO after every decision because the decision file's own sha256 changes — read the listed paths); `plan-prose.py --fill` then `--check`; `watchlist-check.mjs` unmatched 0. There is no generated read-out to re-render: `readout.mjs` reads the regenerated plan directly. Per-wave readers that pin counts (a calibration, a probe self-check) still need re-running by hand." |
| `SKILL.md:375-378` (Phase 6 step 2) | "Write `tools/titan/results/corpus-v6-<n>.json` (same shape as the previous; …" | "Write `tools/titan/results/corpus-v6-<n>.json` with `node tools/titan/corpus-snapshot.mjs <gate>/score-final.movers0005.json <gate>/snapshot.note.txt tools/titan/results/corpus-v6-<n>.json --args <gate>/snapshot.args.json` (same shape as the previous; …). It refuses without `<gate>/final/cell-review.json` covering every gained cell (no tool writes that file: the review workflow does)." Keep the `artifact` / `reproduce` check that follows. |

## 3. `docs/BACKLOG.md`

| where | current text (quoted) | proposed replacement |
|---|---|---|
| `BACKLOG.md:373-379` (recipe (d), the post-decision regeneration) | "(1) append the row, run `plan-build.py`, commit `expectations.json` with its diff record; (2) `plan-prose.py --fill`, then `--check`; (3) re-render the closing read-out from its generator and check it in sync; (4) re-run the readers' calibration and the probes' self-check …; (5) `fix-r6.zones.py --check` …; (6) `watchlist-check.mjs` unmatched 0;" | "(1) append the row, run `python3 -B tools/titan/plan/plan-build.py --wave <NN> --out <plan> > <plan>/plan-build.out.txt`, commit `expectations.json` with its `tools/titan/plan/json-intended-diff.py` record; (2) `python3 -B tools/titan/plan/plan-prose.py --fill --wave <NN>`, then `--check`; (3) nothing to re-render: `tools/titan/readout.mjs` reads the plan; re-run the stage read-out (`readout.mjs probe … --stage <n>`) if the decision changes what it holds; (4) re-run any per-wave reader that pins counts or keys (a calibration, a probe self-check), adapting cases that name a withdrawn carrier or key; (5) for a wave with residual specs, re-derive them (`fix-r6.zones.py` stays a frozen per-wave tool); (6) `node tools/titan/watchlist-check.mjs --run <run> --watch <plan>/watchlist.txt` unmatched 0;" (keep (7)). |
| `BACKLOG.md:755-760` | "…`tools/titan/results/wave55-gate/adjudicate.mjs`'s header names `hyphenate-character.geometry.py` where the code reads `degenerateRetirementCheck.script` (PLAN §5 hand-offs); and `tools/titan/results/wave55-plan/land-units.sh` ORDER row 30's commit-body note predates the regenerated `[H]` precedence (PLAN §10 item 5) — fix the last two in the next wave's copies." | "…the shared `tools/titan/adjudicate.mjs` reads `degenerateRetirementCheck` and its header names no probe script (the frozen wave-55 copy keeps its stale header as history); the land-units commit-body notes now live in each wave's own `landing.tables`, so the `[H]` note is written fresh by the next wave. There are no next-wave copies." |
| `BACKLOG.md:4259-4264` (the gate script block) | "`node tools/titan/score-gate.mjs wavePP-final waveNN-final --json tools/titan/results/waveNN-gate/score.json --watch tools/titan/results/waveNN-gate/watchlist.txt`" | Keep `gate-driver.sh`; replace the score lines with: "`node tools/titan/readout.mjs final --data tools/titan/results/waveNN-gate/readout.json --wave NN` (writes `score-final.json` at `--movers 0`, `score-final.movers0005.json`, the geometry record, adjudicate, the union control, the sheets and the census under `waveNN-gate/`); the watchlist is the plan's `tools/titan/results/waveNN-plan/watchlist.txt`." |
| `BACKLOG.md:4425-4429` (probe, then ship) | "prove with `tools/titan/results/wave52-gate/control-check.mjs <pre-fix> <probe>` … read the cells with `ab-diff.mjs <pre-fix> <probe>`" | "prove with `node tools/titan/control-check.mjs <pre-fix> <probe> --wave <NN>` (or `--no-plan`) … read the cells with `node tools/titan/ab-diff.mjs <pre-fix> <probe>` — or run both, plus the probe's floors and geometry, as `node tools/titan/readout.mjs probe --data <gate>/readout.json --wave <NN> --stage <n> --run <probe>`". Keep "(wave 52's closing gate, …)" as the history. |
| `BACKLOG.md:4438` | "(wave 52): `tools/titan/results/wave52-gate/adjudicate.mjs` reads three `score-gate.mjs` JSONs" | Keep the wave-52 sentence as history; append: "Since wave 57: `node tools/titan/adjudicate.mjs <gate>/score-final.json --wave <NN> [--geometry <gate>/geometry-final.json]` (one `--movers 0` record; the closing read-out runs it)." |
| `BACKLOG.md:4444` | "`review-sheets.mjs` writes ref \| before \| after contact sheets" | "`node tools/titan/review-sheets.mjs <score.json> <list> <prev> <cur> <outDir>` writes ref \| before \| after contact sheets (the closing read-out writes `final/sheets-{gained,lost,movers}/`)" |
| `BACKLOG.md:4449` | "`cells.mjs '<regex>' <run> …` looks any cell up across runs." | "`node tools/titan/cells.mjs lookup '<terms>' <run> …` looks any cell up across runs (words are ANDed, alternatives need `\|`; `dump <run> --json <out>` writes every scored cell)." |

Left as they are on purpose: the per-wave lessons under "Wave 53/54/55 lessons" and every other `wave5*-*/` path in
BACKLOG that cites a record (they are evidence pointers to history, and the files exist); `tripwires.mjs`,
`integrate-seams.sh`, `device-ab.sh` and doc-audit `pointers` / `anchors`, which the toolkit did not build (their frozen
copies stay the tools of record, run from a scratch mirror).

## 4. What a new wave's folders contain

`tools/titan/results/wave<NN>-plan/` (written by the wave: data only):

- `plan.json` — scalars: `runOfRecord`, `base`, `sharedRoot`, `interpreter`, `planDir`, `gateDir`, `laneTreePrefix`,
  `sectionOrder`, `modules` (optional `tools` table).
- `lanes.txt`, `expectations.txt`, `decisions.txt` — the plan data modules (format and a worked example:
  `tools/titan/fixtures/plan/README.md`, `fixtures/plan/synthetic/`). They must supply the hand-off keys
  (`lanes.<id>.dir`, `scoreOfRecord`, `scoreReadout`, `geometryGate.closingCmd` unless the plan has no geometry key,
  `adjudicate`, `expected.{lost,unmeasuredNow,newlyMeasured}`); plan-build refuses a plan without them.
- `probe-decisions/{reverted,restate,contingency,looks,holds}.json` — append-only, `[]` / `{}` at the start.
- `landing.tables` — format in `tools/titan/fixtures/land-units/README.md`.
- `lanes.json` — format in `tools/titan/wave-workflow/README.md`.
- `PLAN.md` — hand-written sections plus `<!-- gen:… -->` blocks filled by plan-prose.
- Lane-written measurement scripts, only where lanes have them: `<lane>.geometry.py`, `residual_specs.py`.
- Generated: `cells-wave<NN-1>-final.json`, `expectations.json`, `watchlist.txt`, `plan-build.out.txt`,
  `landing-manifest.json`, `build-workflow.gen.js`.

`tools/titan/results/wave<NN>-gate/`: `readout.json`, `snapshot.args.json`, the snapshot note, `arms-final.txt`,
`final/cell-review.json` (written by the review), and the records the tools write (`build-hashes.txt`, `score-*`,
`control-*`, `geometry-final.*`, `stage1/`, `stage2/`, `final/`).

No `*.mjs`, `*.sh` or generator `*.py` copied from an earlier wave. The test for this at review time:
`git diff --name-only <base>.. -- 'tools/titan/results/wave<NN>-*' | grep -E '\.(mjs|js|sh)$'` prints nothing, and
every `*.py` it lists is a lane's geometry probe or residual specs.
