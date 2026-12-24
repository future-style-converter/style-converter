# plan-prose closing check (verify5)

Mirror: `cp -cR` of tools/titan (no runs) + tools/package.json under mktemp -d; one clone per mutant, one exact-match line edit (asserts the line occurs once); suite in env 2b.

| item | mutant | result on mutant | result on real code | status |
|---|---|---|---|---|
| V1 / P12 | check 3 compares verdict letter only | `not ok 6 - check 3 compares the SSIM of a citation...` (25 / 21 pass / 1 fail / 3 skip) | 25 / 22 / 0 / 3 (mirror has no .git) | closed |
| V2a / P11 | check 6 compares revertOrder[:1] | `not ok 7 - check 6 compares the WHOLE revertOrder...` | same | closed |
| V2b / C3 | check 6 accepts kind:contingency unit the plan lacks | `not ok 8 - check 6 refuses a manifest unit of kind contingency...` | same | closed |

Each mutant fails exactly its own new test.

Test lines (`plan-prose.test.mjs`, digest c9167326...):
- env 1: # tests 25, pass 25, fail 0, skipped 0
- env 2: # tests 25, pass 1, fail 0, skipped 24
- env 2b: # tests 25, pass 25, fail 0, skipped 0
- env 3: # tests 25, pass 22, fail 0, skipped 3 (no .git in the copy)

Goldens: G1 fill IDENTICAL to wave55-plan/PLAN.md; G2 check exit 0, IDENTICAL to wave55.check.expected.txt; local-history and differential goldens ran green in env 1 (0 skipped).
Note: plan-prose.py digest is now 6816e3fe... (changed by the later no-geometry-wave closing step, not by this fix); the goldens still reproduce.

Tree: `git status --short | grep -v '^?? tools/titan'` empty; 0 symlinks under tools/titan/fixtures. CAMP: only untracked wave56-gate/ and wave56-plan/ (another session's, not written by me).
Not checked: flaky-run loop (not an item here); the 20x runs were not requested.
