# Lane `ab` — close-out verification (2026-12-18, after the skeptic round)

Independent re-run of `skeptic.md` S1–S6 against the builder's "SKEPTIC ROUND" claims. Everything below was executed.
Scratch lived under `mktemp -d`; every git command on W was read-only with `GIT_OPTIONAL_LOCKS=0`; no frozen script ran
in place (copies or a `git archive` mirror only); no device; CAMP was only read. I edited no lane file: the sha256 of
all ten owned files and the five `.txt` records beside the note is the same before and after my runs and equals the
note's FILES table.

Result: **S1–S6 all fixed** (none refuted, none deferred). Tests 22 / 22 in both environments. Every GOLDENS row I can
run reproduces byte for byte. Two new minor findings (N1 a test gap on half of the S1 fix, N2 an inherited hole the new
help text denies).

## Verdicts

| id | verdict | what I ran | what it shows now |
|---|---|---|---|
| S1 | fixed | the finding's repro as written; the "second form" (run only under `runs/` beside a copy of the reader, no env); the skeptic's `e2e.sh` in 3 scenarios | repro: `rc=7`, `RECORDS NOT VERIFIED: ab-diff.mjs exited 2 for drop-U`, record = `no run dir for wave97-final`, no `records verified`. Second form: `rc=7`, same record. e2e frozen vs shared: normal `0/0`, no-against `7/7`, no-against + `TITAN_RUNS_ROOT=<other>` `7/7`; build-hashes.txt, 2 read-outs, 2 driver copies SAME in all three, refs/status same. Not hidden: the reader really refuses (`--only-runs-root`), the runner's exit comes from the reader's exit 2. |
| S2 | fixed | the finding's repro as written; a variant with the env var UNSET and a wrapper that records the env the real `build-hash.sh` receives; relative `--pool-dir` from another cwd | repro: block `android  serial=emulator-OF-THE-NAMED-POOL`, NOTE = `… honoured by this runner and passed to the hasher (TITAN_DEVICE_POOL_DIR); gate-driver.sh and provision-devices.sh read /tmp/titan-device-pool`. Env unset: the hasher got `TITAN_DEVICE_POOL_DIR=<the --pool-dir, absolute>` (so `build-hash.sh:132`'s `/tmp/titan-device-pool` default is never taken); relative flag: same absolute pool. |
| S3 | fixed | the finding's repro as written; three variants on a two-arm file: SIGTERM in arm 2 after its in-arm append with an untracked in-tree record, the same with a tracked record, and an early SIGTERM before any append | repro: `rc=130`, tree `main []`, `record unchanged`, the re-run dry run ends `DRY RUN OK`. Variants: all `rc=130`, main, clean, only branch `main`, record byte-identical, dry run OK again. |
| S4 | fixed | the finding's repro as written, plus the include side; frozen-vs-shared on 10 further inputs | `x\|y.html`: `compared 1 cells: 1 differ` + the `flip P→f` row, rc 0. `empty`: `no section in the run dir for empty`, rc 2 (either side). `bad`: `cannot read run bad: …JSON…`, rc 2, no stack trace. Runner: a 0-cell read-out → exit 7 (self-test T6f). Fixing instead of deferring is valid: no record pins these inputs, and shared == frozen still holds on every golden and on 10 extra argument sets (3 wave54-final pairs, threshold 0, missing exclude / include, 4 synthetic). |
| S5 | fixed | the finding's grep; a fixture line dropped on a copy | grep: 3 hits in `ab-arms.test.mjs` (`G.abArms.codePaths` → `AB_CODE_PATHS`, `G.abArms.differentialWave` → `AB_DIFF_WAVE`) and the self-test's required `AB_CODE_PATHS`; the inline `printf 'runtimes…` is gone. Fixture == frozen `CODE_PATHS` (ab-arms55.sh:98). Mutant (line `Package.swift` dropped): check D-1 RED. `forwardWave` is read by `ab-diff.test.mjs:219`. |
| S6 | fixed | the finding's grep | G6c still passes `--live` (selftest line 387), now DEVIATION 4 in the note with its reason (count 4). Confinement checked by reading and by the run: a DRY RUN of a copy of the runner at `<scratch>/rg/bin/`, `--root <scratch>/rg`; neither W nor CAMP is named. Neither `.test.mjs` passes `--live`. |

## Tests

`node --test tools/titan/ab-diff.test.mjs tools/titan/ab-arms.test.mjs`

- with `TITAN_RUNS_ROOT=<CAMP>/tools/titan/runs TITAN_TREE_ROOT=<CAMP>`: `# tests 22` · pass 22 · fail 0 · skipped 0
- `env -u TITAN_RUNS_ROOT -u TITAN_TREE_ROOT TITAN_PYTHON=/nonexistent`: `# tests 22` · pass 20 · fail 0 · skipped 2
  (the two local-run differentials, "no gate runs on this machine")
- `# tests` equal: yes (22 / 22).
- ab-arms file with no global git identity (`HOME=<tmp> GIT_CONFIG_GLOBAL=/dev/null GIT_CONFIG_NOSYSTEM=1`): 12 / 12.

## GOLDENS re-run

| row | result |
|---|---|
| 1 | stderr `cmp`-IDENTICAL to `wave55-gate/final/ab-drop-L6-U2.refused.txt` (sha256 8cf0f8a7c5a23e1a…), rc 2, stdout 0 B; also with the env unset |
| 2 | the CI differential test: green in both environments |
| 3 | frozen (mirror from `git archive HEAD`, blob 13121a32) rc 0, shared rc 0; shared == frozen == vendored, 3110 B, sha256 9890109399b928e8…; also through `--runs-root <CAMP runs> --only-runs-root` with the env unset |
| 4 | same, 3808 B, sha256 28ea03ce35051e61… |
| 5 | by hand (`AB_FROZEN=<copy> AB_DIFF_WAVE=55 AB_CODE_PATHS=<fixture> bash ab-arms.selftest.sh <scratch> ab-arms.sh diff`): rc 0, 9 / 9 as required, 7 / 7 record files byte-identical |
| 5b | the skeptic's `e2e.sh` (extracted from skeptic.md): rc 0/0, 7/7, 7/7; every record SAME — matches `skeptic-e2e.out.txt` |
| 6–11 | NOT REPRODUCIBLE as stated: CAMP runs hold wave35-webmap, wave54-final, wave55-final, wave55-open, wave56-open only (no arm, pre or probe run) |

Frozen blob shas (`git rev-parse HEAD:<path>`) equal goldens.json: 13121a32…, 13f84b31…, cd26ecfa…, 69cb409f….

## Hygiene

- `GIT_OPTIONAL_LOCKS=0 git status --short --ignored -- tools/titan`: 0 `!!` lines.
  `git ls-files --others --ignored --exclude-standard -- <owned paths>`: empty.
- `git status --short -- 'tools/titan/results/wave5*'`: empty. No tracked change anywhere. No `tools/titan/runs` or
  `tools/wpt` in W. No symlink under `fixtures/ab`.
- `grep -nE 'wave[0-9]{2}'`: comment lines only in `ab-diff.mjs` and `ab-arms.sh`. No `runs/wave<digits>-` code line in
  either test. No child `node --test`. `shellcheck -S warning ab-arms.sh`: clean.
- The self-test transcript beside the note holds 109 `as required`, 0 `NOT as required` (= the ten pinned counts).

## Mutations on copies (W untouched; a fresh copy of the lane's files per mutation)

| mutation | guard | result |
|---|---|---|
| runner: `--only-runs-root` not passed | T6d | RED |
| ab-diff: `--only-runs-root` still reads the env root | ab-diff test 10, T6d | RED |
| ab-diff: `--only-runs-root` keeps the reader's own-tree `runs/` fallback (`ownRoot: o.runsRoot` dropped) | — | **GREEN — survives (N1)** |
| runner: pool not given to the hasher | G11 | RED |
| runner: no truncate on interrupt | G12, G12b | RED |
| runner: the 0-cell check removed | T6f | RED |
| fixture: a code-paths line dropped | D-1 | RED |
| ab-diff: split at the first `\|` | ab-diff test 9 | RED |
| ab-diff: the no-section refusal removed | ab-diff test 9 | RED |

Control (no mutation) on the same copies: ab-diff 10 tests (8 pass, 2 skipped), `fail` 8 / 8, `diff` 9 / 9.

## New findings

### N1 (minor) — half of the S1 fix has no test: the reader's own-tree `runs/` fallback under `--only-runs-root`

S1 had two forms: the run found through `$TITAN_RUNS_ROOT`, and the run found in the `runs/` dir of the tree holding the
reader. The code closes both (`ownRoot: o.runsRoot, env: {}`), and I confirmed both by running. Only the env form is
tested (T6d, ab-diff test 10). Dropping `ownRoot: o.runsRoot` leaves all tests green and brings the second form back.
It matters in real use: a runner in one worktree with `--root` another worktree is exactly "the reader's tree has its
own runs/".

```bash
W=/Users/dranak/Documents/Projects/Style-Converter/.claude/worktrees/shared-gate-toolkit
X=$(mktemp -d); T=$X/tools/titan; mkdir -p $T/fixtures $T/results/wave52-gate $T/results/wave55-gate/final
(cd $W/tools/titan && cp ab-diff.mjs ab-diff.test.mjs ab-arms.sh ab-arms.selftest.sh gate-common.mjs gate-testkit.mjs score-gate.mjs $T/ \
  && cp -R fixtures/ab $T/fixtures/ && cp results/wave52-gate/ab-diff.mjs $T/results/wave52-gate/ \
  && cp results/wave55-gate/final/ab-drop-L6-U2.refused.txt $T/results/wave55-gate/final/)
node -e 'const fs=require("fs");const f=process.argv[1];const a="runsRoot: o.runsRoot, ownRoot: o.runsRoot, env: {} }";let s=fs.readFileSync(f,"utf8");if(s.split(a).length!==2)process.exit(3);fs.writeFileSync(f,s.replace(a,"runsRoot: o.runsRoot, env: {} }"))' $T/ab-diff.mjs
env -u TITAN_RUNS_ROOT -u TITAN_TREE_ROOT node --test $T/ab-diff.test.mjs | grep -E '^# (pass|fail)'        # pass 8, fail 0
env -u TITAN_RUNS_ROOT AB_CODE_PATHS=$T/fixtures/ab/wave55.code-paths.txt bash $T/ab-arms.selftest.sh $(mktemp -d)/w $T/ab-arms.sh fail | tail -1   # every check as required
```
Then the S1 prelude (skeptic.md) with the mutant beside a run:
`mkdir -p $T/runs/wave97-final/sections/css-text`, write the 0.1 manifest there, and
`AB_POLL_SEC=1 bash $T/ab-arms.sh "$S/arms.txt" --root "$R" --wave 97 --pool-dir "$S/pool" --code-paths "$CP" --hasher "$S/hasher.sh" --run`
→ `rc=0`, `records verified`, read-out `flip P→f web P 0.9 → f 0.1 Δ-0.8 t.html`. With W's unmutated files the same
command gives `rc=7`, `no run dir for wave97-final`.

Suggested guard: in ab-diff test 10, call `resolveRun`-through-`main` with `--only-runs-root` from a COPY of the tool
that has the run under its own `runs/` (or expose the lookup options from a small pure function and assert `ownRoot`).

### N2 (minor, inherited) — `--against <path>` still records a verified read-out against a run outside `--root`; the new help text says it cannot

`--only-runs-root` keeps "the id as a path" (documented in ab-diff's usage). The runner's `--against` check looks only at
`$ROOT/tools/titan/runs/$AGAINST` and the hash record, so a path-valued `--against` is "not run yet … noted", then read.
The frozen runner does the same (I ran both on byte-identical repos: `frozen rc=0 shared rc=0`, 5 records SAME), so
this is parity, not a regression. But `ab-arms.sh` lines 43–44 and 340–343 now say both runs are read "from --root's
runs/ only (a run missing there is … exit 7)", and FOLLOW-UPS does not list the case.

With the S1 prelude, plus the `$S/other/wave97-final` run of the S1 repro:
```bash
AB_POLL_SEC=1 bash "$W/tools/titan/ab-arms.sh" "$S/arms.txt" --root "$R" --wave 97 --pool-dir "$S/pool" --code-paths "$CP" --hasher "$S/hasher.sh" --against "$S/other/wave97-final" --run; echo "rc=$?"
cat "$R/tools/titan/results/wave97-gate/final/ab-drop-U.txt"
```
→ `rc=0`, `against: <S>/other/wave97-final has not run yet (no run dir, no block)`, `records verified`, read-out
`include=<S>/other/wave97-final … flip P→f web P 0.9 → f 0.1`. Either refuse a `--against` that contains a `/` (a
behaviour change against the frozen runner, so a FOLLOW-UP), or correct the two comments and list it under FOLLOW-UPS.

## Looked at, not findings

- `ab-diff.mjs` alone still prints `compared 0 cells` with rc 0 when the requested platform has no scored cell
  (`ok ok --platforms ios`); that is a true read-out, and the runner's step 9 turns it into exit 7. Documented in the note.
- Truncation in `on_signal` runs only while an arm is in flight (`CUR_I`), so an interrupt during step 8 never cuts
  records already written; a tracked record is left to `checkout -f` (variant run: clean).
- The orphaned `sleep` of a killed stub driver (G12) holds only the stage file, not the test's pipes; the ab-arms file
  ran in 63–67 s three times.
