# Builder's note: the forward check

What it is and how to run it: `../README.md`, "The forward check, step by step". This note says what was built, what was
decided, what was run, and what is not done.

## Files

New: `tools/titan/target-picker-forward.mjs` (the rule and the three commands), `target-picker-forward-print.mjs` (the words),
`target-picker-forward.test.mjs` (16 tests), `fixtures/target-picker/forward/` (made-up data), `notes/forward-example/`.
Changed: `target-picker.mjs` (one dispatch line, the usage line, one import), two lines in `code-paths.txt`, the picker part of
`GATE-TOOLKIT.md`, `README.md` beside this folder.

## The wave-55 example stopped at step 1

Rule b says that `to` is "P ..." or "f ...". Three rows of `results/wave55-plan/expectations.json` are neither, all in lane
`L6-android-paint-order`, all with `from` "f ..." and `to` "+0.0002-0.0003 (replay), stays f":

| row | cell |
|---:|---|
| 24 | `css-images/gradient/gradient-powerless-hue-hsl.html android` |
| 25 | `css-images/gradient/gradient-powerless-hue-hwb.html android` |
| 26 | `css-images/gradient/gradient-powerless-hue-lch.html android` |

The command refuses the plan. The rule was not bent and the plan was not edited, so there are no wave-55 classes, wins or
verdict. Counting the same way, wave 53's plan has 8 such rows of 38, wave 54's 66 of 121. Wave 52 has no expectations.json.
Instead of the three real outputs, `forward-example/` holds the refusal and the three tables on made-up data.

## Decisions to look at

1. **"Not tested" exits 2.** `map/toolkit-rules.md` section 1: 1 is the tool's own verdict, 2 is "anything that stopped it judging".
   Too few lanes is exactly that. The table and the verdict sentence are on stdout; the one stderr line starts with
   `NOT TESTED`, not `REFUSED`, so the two can be told apart.
2. **Rows with kind `non-corpus` and "-" in both fields are left out and counted**, not refused. That is the plan tool's own mark
   for a row that is not about a scored cell (`plan/plan_engine.py:595`). Wave 55 has 11. "-" without that kind is refused.
3. **A third wave is refused when the first two (by wave number) already have enough lanes.** The rule allows it only "if the counts fall
   short"; otherwise it would be a second try at the verdict.
4. **One wave is accepted**, with a loud line, because the command is defined for one or more files. With 6 and 3 lanes in one wave
   it would exit 0 or 1. If the orchestrator wants one wave refused, it is one line in `verdict`.
5. **The same cell as a target of two lanes counts in both** (the rule counts per lane) and is printed. Twice in one lane is refused.
6. **Lost cells.** The ranking holds failing cells only, so "lost" and "had no score then" cannot be told apart. The line says so.
7. **Also refused:** a class or a count that does not follow from the target cells in its file (edited by hand); a closing run that is a
   copy of the ranking's run under another name (same manifest moment). A closing run older than the ranking's is only flagged.
8. **`--replace`** is the "unless told" of the brief. It works for `close` too. Writing the same content again is no conflict.
9. The plan in the wave-55 folder is the one after its device probe. `class` prints a line when a plan already holds reverts,
   because classes belong to planning time.

## Tests, and proof that each can fail

Each line: the change made to a copy of the tool in a scratch folder, and the tests that turned red. All 43 did; the unchanged
copy passes 16 of 16.

- rank limit 20 -> 21: F1, F2, F6
- rank limit 20 -> 19: F1, F2, F6, F7, F8, F9
- half counts as picker: F1, F2, F6, F7, F8, F9, F10
- lane without target is "other": F1, F2, F3, F6, F7, F8, F9, F11
- plan "from" decides what fails, not the ranking: F1, F3, F6
- rows predicting f are targets too: F1, F3, F6
- cell in no group not named: F1, F3, F6
- text rule: any P or f start: F4
- text rule: "f -> P" accepted: F4
- unreadable row skipped instead of refused: F4
- dash row without the plan mark skipped: F4
- same cell twice in a lane accepted: F4
- schema not checked: F5
- partial ranking accepted: F5
- failing count not checked: F5
- no lanes accepted: F5
- overwrites other content: F6
- output may be an input (class): F6
- --json not required: F6
- unscored target counts as won: F7
- won counts all targets: F7, F8, F16
- lane without a win (reverted) dropped at close: F7, F8, F9
- gain outside not printed: F7
- lost cell not printed: F7
- ranking run accepted as closing run: F9
- copy of the ranking run accepted: F9
- incomplete closing run accepted: F9
- edited class accepted: F10
- edited won count accepted: F10
- 5 picker lanes enough: F11, F14
- 2 other lanes enough: F11
- 3.5 exactly is enough: F12
- bar lowered to 3: F12
- equal averages keep: F12
- totals compared, not per lane: F12
- bar alone decides: F12
- not tested exits 0: F11, F14
- drop exits 0: F13
- same wave twice accepted: F14
- four waves accepted: F14
- unneeded third wave accepted: F14
- notice missing at close: F7
- forbidden word in the verdict: F16

## Runs

| environment | tests | picker tests: pass / fail / skipped | whole tooling suite: tests, pass / fail / skipped |
|---|---:|---|---|
| 1, saved runs | 93 | 93 / 0 / 0 | 2968, 2925 / 0 / 43 |
| 2, no runs, no Python | 93 | 92 / 0 / 1 | 2968, 2712 / 0 / 256 |
| 2b, plain Python | 93 | 92 / 0 / 1 | 2968, 2880 / 0 / 88 |
| 3, copy of the campaign tree | 93 | 93 / 0 / 0 | not asked for |

The suite had 2952 tests before; the 16 new ones make 2968. **The counts in the docs were not changed.**

Also run by hand, as a check of the reader on real files and not as evidence: a made-up two-lane plan against the ranking of
`wave55-open`, closed on `wave55-final`. It gave the known facts of that wave: `dir-style-02a` android passes,
`text-decoration-inset-005` ios does not, `backdrop-filter-nested-border-radius-clip-3` android is the only other gain, nothing lost.
`wave55-open` as closing run and the incomplete `wave56-open` were refused.

Unchanged: `target-picker-lib.mjs` (sha256 923f7d684d5d9f4900973dc07e7e41ed26e8c1f3eab7a1ddae6094b7273dab09), `target-picker-backtest.mjs`,
`history.json`, `goldens.json`, `tried-v1.tsv`.

Not run: Linux, CI, `doc-staleness-check.sh` (it will complain until the counts are restamped).

## Requests for files I do not own

- `README.md`, `docs/STATUS.md`, `CLAUDE.md`: tooling test count 2952 to 2968. `CLAUDE.md` needs the user's own yes.
- `target-picker.test.mjs` lines 161 and 248 pin the texts `no subcommand (rank | backtest)` and
  `unknown subcommand "pick" (rank | backtest)`. I left both messages as they are; the usage line above them does name `forward`. To
  complete them, change the texts in `target-picker.mjs` and those two lines together to `(rank | backtest | forward)`.
- The wave instructions: the four steps, and "every prediction row starts `from` and `to` with P or f". `plan/plan_engine.py`
  could refuse other rows itself; today only `forward class` notices.
- `DESIGN-AMENDMENTS.md`: section I (text handed over with this note).

STATUS: PARTIAL — the wave-55 example could not be made (3 rows the rule cannot read); everything else is done.
