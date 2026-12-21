# build-hash verify5 (closing check, 2026-12-21)

Mirror copy of tools/ (plus results/ for the frozen differentials) under my own mktemp -d, CI-like env, device pool in scratch. Unmutated mirror: 21 tests, 18 pass, 0 fail, 3 skipped. Both tools byte-equal to the note's digests (build-hash.sh 9cc1296e, watchlist-check.mjs cf82494a).

| item | verdict | evidence |
|---|---|---|
| S-A, V6 (exit 1 only for exactly one unmatched line) | closed | mutant applied by perl on the mirror: test 14 (CLI exit 1 on unmatched) fails, 17 pass / 1 fail |
| S-A, V7 (token-less unmatched line ignored) | closed | mutant applied: test 14 fails (two-unmatched.txt), 17 / 1 |
| S-B, H4 (half-block refusal only with --out) | closed | check wrapped in `[[ -n "$OUT" ]] && {...}`: test 4 fails (limit 0 case without --out, exit 0), 17 / 1 |
| SIGPIPE class (linux-ci S1) in build-hash.sh | closed, no instance | every pipeline read (:133, :157, :158, :166, :167, :179): readers are sort, xargs, shasum, cut, tr, od, all read to EOF; both `head -1` read a file; the `pm path | head -1` pipe runs on the device shell. Tool unchanged, correct |

Each mutant restored and the mirror re-run green (21 / 18 / 0 / 3). No flaky item in scope.

Test lines (build-hash 10 + watchlist-check 11, `# tests` equal):
```
1  local inputs  # tests 21 # pass 21 # fail 0 # skipped 0
2  CI-like       # tests 21 # pass 18 # fail 0 # skipped 3
2b CI-python     # tests 21 # pass 18 # fail 0 # skipped 3
3  camp-sim      # tests 21 # pass 21 # fail 0 # skipped 0
```
Goldens: the watchlist golden tests (7-9) compare bytes with the tracked records and are green in 1 and 3; the differentials against the frozen scripts are green in all four. Tools unchanged, so recorded outputs cannot have moved.

Hygiene: `git status --short | grep -v '^?? tools/titan'` prints nothing; no symlink under tools/titan/fixtures; I wrote nothing under CAMP; scratch removed.

Not checked: nothing run on Linux. Minors: none new (H8, the equivalent `rc > 1` half, remains deferred as before).
