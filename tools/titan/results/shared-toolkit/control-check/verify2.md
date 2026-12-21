# Verification 2 — lane control-check (last review round)

Independent reviewer, 2026-12-18 15:00–15:25 CET, W HEAD 919db670, node v22.21.0
(no node 24 on this machine: the CI points below are read from the code, not run).
Nothing of the lane's was edited. Every command was run by me; scratch lived under
`mktemp -d`; mutations and frozen copies ran only in a scratch mirror.

Files as verified (sha256, equal to the note's FILES table, and unchanged after my runs):

- `control-check.mjs` `b3ac29b1…d113` (131 lines)
- `control-check-lib.mjs` `f10fff8e…3efa` (296 lines)
- `control-check.test.mjs` `4f45abaa…13b0` (591 lines, 20 top-level `test()`)
- fixtures: `README.md` `9bf9d437…`, `goldens.json` `66e7a0b3…`, the two vendored wave-56
  files equal to the live files in CAMP (`cmp`), no CR bytes, no `.gitattributes` rule on them.

## 1. Items of verify.md

| id | verdict | what I ran | result |
|---|---|---|---|
| N1 | fixed | the repro as written (`… --no-plan 2>err \| true`), 30 times; the real pair `wave55-open wave55-final --wave 55 --json j \| head -2` under `pipefail`; `2>&1 \| head -1` (both streams closed) | every run: exit 2, stderr exactly one line `REFUSED — could not finish: Error: write EPIPE (exit 2; TITAN_DEBUG=1 prints the stack)`. On the real pair the `--json` written is still byte-equal to the tracked record. Removing the print-once guard, or the `process.exitCode = 2` in `fail`, fails test 20. The catch-all leans on a node default: see M1. |
| N2 | fixed | the four mutants, on mirror copies, CI env (no runs) | each: test 18 fails, nothing else. A fifth of mine (`delta` always printed with `+`) also fails test 18. |
| N3 | fixed | the repro as written | `REFUSED — could not finish: SyntaxError: IR document <a>/…/q.json vs <b>/…/q.json: Expected property name …`, exit 2, after the banner and the `s web` row. Also exit 2 with one line for: an IR document that is a directory, binary garbage, a capture with mode 000, `screenshots` being a file, `tests.list` being a directory, `--json` naming a directory, and five wrong-shaped plan keys (`reverted: {}`, `reverted: [null]`, `unionWireCarriers: {}`, `unionCaptureCarriers.web: "abc"` / `5`) — each names the plan and prints nothing on stdout. Dropping the cause from `naming` fails test 20. |
| N4 | fixed | `grep -n '17 tests\|93 and 255' _note.md`; `wc -l`; `grep -c '^test('` | grep empty; 131 / 296 / 591 lines and 20 tests, as DEVIATIONS now says. |
| N5 | fixed | the `Zeta` (carrier, +1) / `alpha` (+1) pair, shared tool and both frozen copies from a mirror, under `en_US.UTF-8` and `C` | shared: CONTROL HOLDS, exit 0, both locales. Frozen wave-55 and wave-56 copies: CONTROL FAILED (1 wire document), exit 1, both locales. The note's wording now says this. |
| S1–S8 (regression) | fixed | the round rewrote the S7 path, so I checked nothing earlier came loose: both test runs; the note's 51-mutation record carries the current digests on every row (12 × `b3ac29b1`, 39 × `f10fff8e`, 0 survivors); 11 mutants of my own on the round's new lines, CI env (10 caught; the survivor is M4) | no regression. |

## 2. Tests

- with `TITAN_RUNS_ROOT` / `TITAN_TREE_ROOT` set: `# tests 20 # pass 20 # fail 0 # skipped 0`
- `env -u TITAN_RUNS_ROOT -u TITAN_TREE_ROOT TITAN_PYTHON=/nonexistent`: `# tests 20 # pass 17 # fail 0 # skipped 3` (15–17 skip: no gate runs)
- `# tests` equal: yes (20 / 20).
- 24 more CI-env runs, 8 at a time under `nice -n 19` (the EPIPE case is timing-shaped): 24 × exit 0, 24 × `# pass 17 # fail 0`.

## 3. Goldens (re-run, bytes compared)

| row | result |
|---|---|
| G1 `wave55-open wave55-final --wave 55` | exit 0; txt IDENTICAL (14067 B), json IDENTICAL (32657 B) — by the lane's script and by my own `cmp` |
| C1 `wave54-final wave55-open --no-plan` | exit 0 = calibration header; projection EQUAL (5 lines) |
| C2 `wave55-open wave55-final --no-plan` | exit 1 = calibration header; projection EQUAL (6 lines) |
| C3b / R3 `--no-plan --lane` on the campaign pair | exit 2; stderr equals calibration §3 line 2 |
| O `wave54-final wave55-open --wave 54` | exit 0; txt and json IDENTICAL after PROJECTION(v1-keys) |
| D56r vendored wave-56 copy vs shared, `--no-plan`, both pairs | exits 0/0 and 1/1; stdout+stderr IDENTICAL (9306 / 18112 B); json IDENTICAL (12088 / 37717 B) |
| D55 / D56s (tests 11, 12, 18) | pass in the CI-env run |
| extra: frozen wave-55 copy vs shared on wave55-open → wave55-final: union, `--lane L6-android-paint-order`, `--sections css-text,css-lists`, `--sections css-lists,css-text` | all four: exit, stdout+stderr and json IDENTICAL (14067/32657, 16903/35618, 1211/1802, 1211/1802 B) |
| extra: random differential, vendored wave-56 copy vs shared, 90 generated pairs × 5 argument sets (`--no-plan`, plan, `--lane`, `--sections` one, `--sections` reversed) | 450 cases, 0 differences in exit, stdout, stderr or json. Frozen exits: 122 × 0, 290 × 1, 38 × 2. The generator stays off the declared divergences (every document named in tests.list, no size change on a carrier, at least one section). |

The bodies of `goldens.out.txt` and `differential-wave56.out.txt` equal my re-run line for line (headers differ by the time only).

## 4. Tree state

- `GIT_OPTIONAL_LOCKS=0 git status --short --ignored -- tools/titan`: no `!!` line at all; `git check-ignore` matches none of the lane's seven files.
- No tracked file modified (`git status --short | grep -v '^??'` empty); `git status --short -- 'tools/titan/results/wave5*'` and `git diff --stat HEAD -- …` empty; no `wave56-*` path, no `tools/titan/runs`, no `tools/wpt` in W.
- No wave literal on a tool code line; no `runs/wave<NN>-` on a test code line; fixtures 36 KB, no symlink.
- All three real plans in the tree (waves 53, 54, 55; union and every lane, 22 views) go through the new eager `planView` without an error. The wave-56 plan is not in CAMP yet.

## 5. New findings

Nothing serious: no wrong verdict or number, no silent pass under default node, no exit 1 for a non-verdict under default node, no write outside `--json`, no false proof row, no core-verdict test that cannot fail, the same test count both ways, nothing that reads red for this machine or CI.

Six minor items.

**M1 — the one catch-all works only under node's default `--unhandled-rejections=throw`.**
This round deleted the `try/catch` in `main()` and the `.then(…, fail)` on its call, because a
rejected `main()` reaches the `uncaughtException` handler. That holds in `throw` and `strict`
mode only. In the other three a failure part-way no longer exits 2:

```
T=$(mktemp -d); for r in a b; do mkdir -p $T/$r/sections/s/screenshots; done
echo x > $T/a/sections/s/screenshots/c.png; echo y > $T/b/sections/s/screenshots/c.png
for m in warn none warn-with-error-code; do NODE_OPTIONS=--unhandled-rejections=$m node tools/titan/control-check.mjs $T/a $T/b --no-plan >/dev/null 2>&1; echo "$m $?"; done
# → warn 0 / none 0 / warn-with-error-code 1      (default, throw, strict: 2 and the REFUSED line)
```

Exit 0 there comes with no `CONTROL HOLDS` line (stdout stops after the banner), and with `none`
nothing on stderr. Nothing in the repo, in CI or in this machine's shell sets `NODE_OPTIONS`, so
no real wave hits it — which is why it is minor. The fix is one argument:
`main(argv).then((c) => { … }, fail)`. The mutant that removes it is equivalent only in default
mode; pin it by running one test-20 case with `NODE_OPTIONS=--unhandled-rejections=warn`. The
comment at `control-check.mjs:128-129` ("ONE catch-all, not two") should say this.

**M2 — test 20 is red when `TITAN_DEBUG` is set in the caller's environment.**
`run()` hands `process.env` to the CLI, the CLI prints the stack, and the "one line" assertions fail.
CI does not set it; someone debugging with it exported sees a red suite.

```
env -u TITAN_RUNS_ROOT -u TITAN_TREE_ROOT TITAN_DEBUG=1 node --test tools/titan/control-check.test.mjs | grep -E '^not ok|^# (pass|fail)'
# → not ok 20 … / # pass 16 / # fail 1
```

**M3 — the new refusal line prints resolved paths, not what the caller typed** (CONTRACT §2,
"printed as the caller typed it"). `--exp p.json` is reported as `plan /private/var/…/p.json`,
and a capture or IR document under a run given by id as the resolved run dir. stderr only; no
record holds such a line.

```
cd $T && echo '{"unionWireCarriers":{}}' > p.json && node $W/tools/titan/control-check.mjs a b --exp p.json 2>&1 | cut -c1-90
```

**M4 — which side is named first in `IR document <pre> vs <post>` is not pinned.**
Swapping the two paths in the label passes all 20 tests (the regex matches the same basename
twice). Wording only.

```
# in a mirror: 'await naming(`IR document ${fa} vs ${fb}`' → '…${fb} vs ${fa}`'  → # pass 17 # fail 0
```

**M5 — a closed stdout does not stop the work.** After the EPIPE line the control still reads
every remaining capture and writes `--json`, then exits 2. On the real pair that is the whole
run for a reader that left after two lines, and a complete, correct JSON sits beside an exit
code that says "could not finish". Harmless (FOLLOW-UPS already tells JSON readers to check the
exit code); one more sentence there would cover it.

**M6 — wrong-shaped plan keys that do not throw read as empty.** `ringFenced: 7`,
`ringFenced.captures: "x"`, `lanes: []` give no refusal; they can only add leaks, never hide
one. `lanes: {"A": null}` with `--lane A` prints `no lane A in expectations.json (have A)`.
No real plan has these shapes.

## Verdict

N1–N5 fixed, S1–S8 still fixed. Tests 20 / 20 and 17 + 3 skipped with `# tests 20` both ways;
every golden row reproduced byte for byte; tree clean. No serious finding. Six minor items; M1
is the one worth a line of code before the branch lands.
