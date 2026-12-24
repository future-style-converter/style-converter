# Review: does the forward check follow its fixed rule (b, c, d)?

Reviewer: rule question. Nothing edited but this note. Scratch scripts were in a `mktemp -d` folder.

## Answer

The counting is the rule. My own small implementation of b, c, d agreed with the tool (class, target count, won and verdict per lane)
on 14 made-up cases and on wave 55. What the rule says about WHEN things are fixed and WHICH waves and runs count is mostly not enforced.

## What was compared

Made-up cases: exactly half; rank 20, 21, two groups both ranked 20; cell in no group; lane with no target; 5 picker + 3 other;
6 + 2; average exactly 3.5 (drop); equal averages (drop); keep; one lane wins nothing; cells without a score at close; two waves;
three waves; 6 picker + 10 other (per lane, not in total). No difference.

Wave 55 (ranking `wave54-final`, closing `wave55-final`): `forward class` refuses the real plan (3 rows, L6 rows 24-26). On a scratch
copy with "f " put in front of those three texts: L1 other 0/1, L2 other 1/1, L3 other 1/1, L4 picker 0/6, L5 to L7 none;
verdict "not tested". My implementation gave the same.

## Findings

No finding blocks an honest run that follows the skill's commands.

1. should-fix. Classes can be changed after planning and nothing notices.
   - In `class.json`: emptied L4's targets and set its class to `none`, gave L2's target rank 1 and class `picker`, set the ranking
     sha256 to zeros. `forward close` accepted it and printed the new classes. `checkLanes` only tests that class follows from the
     targets in the same file.
   - In `won.json`: set L4's six targets to `pass`, won 6, `classFile.sha256` to "junk". `forward verdict` accepted it and printed
     6.00 per picker lane.
   - `forward class <other rank.json> <plan> --replace` rewrote a class file after the closing run, without a word about what changed.
   - The stored sha256 values (`ranking.sha256`, `plan.sha256`, `classFile.sha256`) are written and never read again.
   Suggestion: `close` takes or finds the rank JSON and compares its sha256, and rebuilds ranks and membership from it; `verdict`
   takes the class files too (or finds them beside the won files) and compares the digest and the classes. At least print the class
   file's sha256 in `close` and `verdict`, so it can be held against the commit.
2. should-fix. One wave can give "keep" or "drop" (made-up case: 6 picker lanes winning 4, 3 other winning 3, one won file: exit 0,
   "Verdict: keep the order." under "ONE WAVE ONLY"). The check was fixed for the next two planned waves. Suggestion: one file gives
   "not tested" (exit 2).
3. should-fix. The closing run is only refused when it is the ranking's own run. With classes from `wave54-final`,
   `forward close ... wave55-open` (the opening run of the same wave) was accepted with no warning and printed 0 won for every lane.
   An older run than the ranking's gets only a "CHECK THE RUN" line and exit 0. Suggestion: refuse an older run; refuse a run whose
   name is not `wave<N>-...` for the class's wave, or ends in `-open`.
4. minor. `verdict` accepts any waves: wave 55, which predates the rule, or two that are not the next two. The third-wave guard looks
   only at the files given, so the set can be chosen.
5. minor. `outcomeOf`: "f 0.93 -> P 0.97" and "f 0.93, P expected" read as `f` (silently not a target); "P unlikely" and "P 0.5 or f"
   read as `P`.
6. minor. The real wave-55 plan is refused, and `plan/plan_engine.py` does not stop such rows at build time; the plan is generated, so
   "rewrite the row" means changing the generator. The refusal comes at planning time, so it can still be fixed then.
7. minor. A `--no-history` ranking is classed with a note only, though the skill's command always passes `--tried`.
8. minor. The header of `target-picker-forward.mjs` cites "DESIGN-AMENDMENTS.md F9 and I"; the file has no section I.

## Not checked

Linux, CI, the picker's test suite (builder's numbers not re-run), the wording of the README and skill beyond the two passages read.
