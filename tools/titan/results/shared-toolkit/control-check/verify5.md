# verify5 — control-check, closing check (independent, 2026-12-21)

Owned files match the note: CLI 55889e25…, engine e0d3bb22…, test dda3bd8d… (tool files byte-unchanged by the fix).

| item | state | command that shows it |
|---|---|---|
| verify4 SERIOUS: linked `per-test-ir` refusal unpinned (M5) | closed | On a `cp -cR` mirror of tools/titan under mktemp -d: `sed` the engine line 167 `[...Object.values(CAPTURE_DIRS), 'per-test-ir']` to `[...Object.values(CAPTURE_DIRS)]`, run `node --test tools/titan/control-check.test.mjs` (env 2): `not ok 6`, `# pass 17 # fail 1`. Unmutated and restored (cmp equal): `# pass 18 # fail 0 # skipped 3`. |
| reviewer repro (copy whose per-test-ir links to the other run's) | closed | scratch `cp -cR` clones of wave55-open as `open` and `irl2`, link points at the scratch `open`: `control-check.mjs wave55-open irl2 --no-plan --sections css-color --runs-root <scratch>` exits 2, one `REFUSED — css-color/per-test-ir … same directory` line. |

Test 6 builds `irl` as a byte copy of its synthetic pre run, asserts that the copy holds (exit 0), then links its per-test-ir to the pre run's own synthetic dir (nothing points into CAMP) and asserts exit 2 plus the exact stderr line.

## Four environments, `tools/titan/control-check.test.mjs`
- env 1: `# tests 21 # pass 21 # fail 0 # skipped 0`
- env 2: `# tests 21 # pass 18 # fail 0 # skipped 3` (15-17 need gate runs)
- env 2b: `# tests 21 # pass 18 # fail 0 # skipped 3` (same three; the lane has no Python test)
- env 3: `# tests 21 # pass 21 # fail 0 # skipped 0`
"# tests" equal (21).

## Goldens
`proof-goldens.sh.txt` and `proof-differential-wave56.sh.txt` re-run on scratch `cp -cR` clones of wave54-final, wave55-open, wave55-final (the differential script's own `ln -s $R` therefore pointed at scratch, not CAMP). Output equals `goldens.out.txt` and `differential-wave56.out.txt` once `# ` header lines are dropped: G1 txt 14067 B and json 32657 B IDENTICAL; C1/C2 EQUAL; O IDENTICAL (v1-keys); R3 IDENTICAL; D56 IDENTICAL for both pairs (9306/12088 B, 18112/37717 B).

## Hygiene
`git status --short | grep -v '^?? tools/titan'` empty; no symlink under tools/titan/fixtures; nothing newer under CAMP runs/refs; scratch removed.

## Not checked
No flaky-test run (the item is not a flaky test). Verify4 minors 1-4 (M10 `dev` unpinned, "captures" wording for per-test-ir, numbering drift, single linked file reads identical) are outside the item; counted as minor: 4.
