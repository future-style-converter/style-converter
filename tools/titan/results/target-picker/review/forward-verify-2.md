# Second independent check of the forward check's five closing items

Written 2026-12-22. Every run below used made-up data or read-only copies in a `mktemp -d` scratch folder.
Words: a **wave** is one round of fixes; a **lane** is one fix stream inside it; the **closing run** is the test run that closes a wave.

## The five items and the other checks

| # | what was checked | holds | what was seen |
|---|---|---|---|
| 1 | only `wave<N>-final` is accepted | yes | `wave57-final` exit 0. `-final-probe`, `-finalize`, `-final-abl`, `wave057-final`, `WAVE57-final` and a link to a probe: exit 2 with `REFUSED`. With the test of the whole name loosened to "begins with", G9 went red (25 tests, 1 failed). |
| 2 | README commands from a missing plan folder | yes | Without `mkdir -p`: `REFUSED ... no such directory`. As written: exit 0, JSON written. |
| 3 | statement about `CLAUDE.md` | yes | `git diff CLAUDE.md` is one number, 2875 to 2952. The correction line in `notes/close.md` is there. |
| 4 | `MIGRATION.md` section 2 | yes | The dated note exists. All 7 quoted texts are in `SKILL.md` (line breaks ignored); none missing. |
| 5 | resuming a wave | partly | The ranking commit survives. See findings 3 to 5. `SKILL.md`: 66 lines added, 2 removed. |
| 6 | amendments section I against the tool | no | See findings 1, 2 and 6. All boundary cases of rule d are right. |
| 7 | tests and hygiene | yes | See below. |

Boundary cases that behaved: 21 cells / 6 picker lanes = 3.50 gives "drop"; 22 / 6 gives "keep"; 5.00 against 5.00 gives "drop";
2 target cells with 1 in the first 20 groups gives "other"; one wave alone gives "not tested"; a wave twice, wave 55, four waves and a
third wave when two suffice are refused; a gap is named.

## Findings

### 1. blocks: a wave whose first closing run was thrown away is counted on the wrong run

Section I says "every closing run since wave 47 has had that name" (`wave<N>-final`). That is false:

- `tools/titan/results/corpus-v6-17.json`: wave 51's run of record is `wave51-fix`.
- `tools/titan/results/corpus-v6-18.json`: wave 52's is `wave52-ship`. Its note says the first attempt, `wave52-final`, stopped the ship.

The tool accepts only `wave<N>-final`. In the same situation it refuses the run that shipped and accepts the run that was
thrown away. `SKILL.md` tells the orchestrator to run `forward close ... wave<N>-final`. So wins from code that never shipped would be
counted, with exit 0.

Repro (made-up wave 57, identical copies of one good run): `forward close` on `wave57-ship` gives exit 2, "is not the closing run of
wave 57"; on `wave57-final` exit 0.

Suggestion: take the run of record from the wave's corpus snapshot (`artifact`), or let the orchestrator name it explicitly and record it;
correct the sentence in section I and the README.

### 2. should-fix: `--replace` does not always say which lanes changed

`renderReplaced` (`target-picker-forward-print.mjs`) compares only class, number of target cells and number won.

- `class --replace` with other target cells but the same number: prints "Lanes that differ: none".
- `close --replace` where lane L1 won cell t1 the first time and cell t3 the second: L1 is not listed (only L2).

Suggestion: compare the cells themselves, and in a won file the `now` of each.

### 3. should-fix: after the picker blocks are removed, nothing creates the wave branch

Phase 6 step 5 now says "On `campaign/wave<N>` (created in Phase 1)". The only text that creates it is inside the picker block, which is to be
skipped and removed after the final verdict. The old words "Branch `campaign/wave<N>`" are gone. Found by reading
`.claude/skills/wave/SKILL.md` (lines 73 to 89 and 470).

Suggestion: "On `campaign/wave<N>` (create it if Phase 1 did not)".

### 4. should-fix: the verdict record can be left uncommitted and then wiped

"Step 8's report quotes the `Verdict:` line ... After the final verdict record it in BACKLOG and remove both picker blocks". Step 8 comes after the
squash merge and after step 7's `git checkout -f`. An orchestrator who records it then has uncommitted edits to BACKLOG and `SKILL.md`, and the
next wave's Phase 0 `git checkout -f` discards them. Suggestion: say "record it in step 4, before the commit of step 5".

### 5. minor: resume wording in Phase 0, and ranking twice

- The sentence "If `campaign/wave<N>` already exists ... do not run this checkout again" stands after the command it limits. Scratch git repo: after
  `git checkout -f -B campaign/applier-campaign dev` from `campaign/wave57`, the ranking commit is still on the branch and an untracked file
  survives, but an uncommitted edit to a tracked file is gone (for the picker: rows just added to the tried list). Put the condition first and say
  `git checkout campaign/wave<N>`; the "tip is the last merge and status is empty" check cannot pass on a resume.
- A resumed Phase 1 runs `rank` again, which writes over the committed ranking without a word (repro: exit 0, sha256 changed). Say "if the
  ranking is committed, do not rank again".

### 6. minor: small mismatches in section I and the README

- "A refusal starts with `REFUSED`": the first line on stderr is the usage line; the second is `  REFUSED — ...`.
- The README's "Waves up to 55 are refused" follows a sentence about `class` and `close`; only `verdict` refuses them (`class` on a made-up
  wave 55 plan: exit 0). Section I is right.
- "Written once": `class` with another `--json` name writes a second class file for the same wave without `--replace`, and `close` would take it.
  Only the commits show which came first.

## Tests and hygiene

| environment | tests | pass | fail | skipped |
|---|---:|---:|---:|---:|
| 1 | 102 | 102 | 0 | 0 |
| 2 | 102 | 101 | 0 | 1 |
| 2b | 102 | 101 | 0 | 1 |
| 3 | 102 | 102 | 0 | 0 |

`target-picker-lib.mjs` sha256 is `923f7d684d5d9f4900973dc07e7e41ed26e8c1f3eab7a1ddae6094b7273dab09`. No picker code file is over 300 lines.
`git status` in the work tree shows nothing outside the allowed paths. The campaign tree shows only its two wave56 folders and has no symlink
under `tools/titan/runs`. `doc-staleness-check.sh` exits 1, as expected until the new test count is stamped.

Not checked: Linux, the online checker, devices, a real wave, the whole tooling suite, the pictures page.

STATUS: COMPLETE
