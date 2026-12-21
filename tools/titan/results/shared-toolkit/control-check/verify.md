# Verification — lane control-check (closing review)

Independent reviewer, 2026-12-18 13:50 CET, W HEAD 919db670, node v22.21.0.
Nothing of the lane's was edited. Every command below was run by me; scratch
lived under `mktemp -d`. Frozen copies were run only from a scratch mirror.

Files as verified (sha256, equal to the note's FILES table):

- `control-check.mjs` `18da5650…bd87e` (114 lines)
- `control-check-lib.mjs` `aa9a48ad…e430c` (269 lines)
- `control-check.test.mjs` `9fa979ab…e9a6a` (539 lines, 20 top-level `test()`)
- vendored wave-56 copy and calibration: equal to the live files in CAMP (`cmp`), blob `e9b45122…`

## 1. Findings

All eight are **fixed**: each original repro was re-run and no longer shows the
defect, and each fix is pinned by a test I could make fail.

| id | verdict | what I ran | result |
|---|---|---|---|
| S1 | fixed | the six mutants, in a scratch mirror, CI env | each: `# pass 16 # fail 1`, failing test 18. Mutant 5's from-string no longer exists (the sort line changed for S3); the same mutation on the new line (drop the `rank` term) also fails test 18. Test 18 also runs both frozen copies on its pair (byte-equal). |
| S2 | fixed | both mutants | each fails test 8 |
| S3 | fixed | the repro under en_US, sv_SE, C, de_DE | CONTROL HOLDS, exit 0, all four. Putting `localeCompare` back fails test 19. All 1435 IR documents of wave54-final, wave55-open, wave55-final are named in tests.list (0 unnamed, 0 non-ASCII), so no record can change. |
| S4 | fixed | the repro | `REFUSED — no section to compare: … (exit 2)`, no CONTROL HOLDS. Removing the refusal fails test 8. |
| S5 | fixed | the repro | 2 / 2 / 2, `flag(s) given more than once: --exp` / `--sections`. Also `--lane` twice, `--json` twice refuse. Removing the check fails test 9. |
| S6 | fixed | the repro, plus `toString`, `__proto__`, `hasOwnProperty`, `valueOf`; plan files `null`, `[]`, `"x"`, `0`, `true`, `1.5`; empty value on all six value flags | all exit 2 with a named reason; no file written for `--json ""`. Three separate mutants (own-key, null-only, array-only) fail tests 2 / 9. |
| S7 | fixed | the repro | corrupt PNG: exit 2, 191 B on stdout (banner + the s1 row), one REFUSED line naming the file. Unwritable `--json`: totals, one REFUSED line, exit 2. Wrong-shaped plan: one REFUSED line, exit 2. Rethrow, exit-1, and no-file-name mutants each fail test 20. See N1 and N3 for what the fix does not cover. |
| S8 | fixed | the repro | no MISSING row, `1 carriers`, CONTROL HOLDS, exit 0; JSON byte-equal to the frozen wave-55 copy's on the same input (only the MISSING stdout line differs). The old condition fails test 7. |

S3, S4 and S8 are deliberate divergences from the frozen copies (listed in the
note's DEVIATIONS). I confirmed on a scratch differential that the frozen
copies still differ exactly there, and that no record is touched (section 3).

## 2. Tests

- with `TITAN_RUNS_ROOT` / `TITAN_TREE_ROOT` set: `# tests 20 # pass 20 # fail 0 # skipped 0`
- `env -u TITAN_RUNS_ROOT -u TITAN_TREE_ROOT TITAN_PYTHON=/nonexistent`: `# tests 20 # pass 17 # fail 0 # skipped 3` (15–17 skip: no gate runs)
- `# tests` equal: yes (20 / 20).

## 3. Goldens (re-run, bytes compared)

| row | result |
|---|---|
| G1 `wave55-open wave55-final --wave 55` | exit 0; txt IDENTICAL (14067 B), json IDENTICAL (32657 B) |
| C1 `wave54-final wave55-open --no-plan` | exit 0 = calibration header; projection EQUAL (5 lines) |
| C2 `wave55-open wave55-final --no-plan` | exit 1 = calibration header; projection EQUAL (6 lines, 86 / 0) |
| C3b / R3 `--no-plan --lane` on the campaign pair | exit 2; stderr equals calibration §3 line 2 |
| O `wave54-final wave55-open --wave 54` | exit 0; txt and json IDENTICAL after PROJECTION(v1-keys) (three `total` lines lose `, 0 may-move, 0 ring-fenced`) |
| D56r vendored wave-56 copy vs shared, `--no-plan`, both pairs | exits 0/0 and 1/1; stdout+stderr IDENTICAL (9306 / 18112 B); json IDENTICAL (12088 / 37717 B) |
| extra: frozen wave-55 copy vs shared on wave55-open → wave55-final: union, `--lane L6-android-paint-order`, `--sections css-text,css-lists`, `--sections css-lists,css-text` | all four: exit, stdout+stderr and json IDENTICAL |

## 4. Tree state

- `GIT_OPTIONAL_LOCKS=0 git status --short --ignored -- tools/titan`: no `!!` line at all.
- No tracked file changed (`git status --short | grep -v '^??'` empty); `git diff --stat HEAD -- 'tools/titan/results/wave5*'` empty; no `wave56-*` path, no `tools/titan/runs`, no `tools/wpt` in W.
- No wave literal on a tool code line; no `runs/wave<NN>-` on a test code line.

## 5. New findings

**N1 (minor) — a reader that closes the pipe early gets exit 1 (the leak code) and a raw stack.**
S7's rule is "any failure part-way is exit 2, never exit 1"; an EPIPE on stdout is
not caught. For a pair with no decoded capture the vendored wave-56 copy exits 0
on the same input (it never yields to the event loop before `process.exit`); for
a pair with decodes the frozen copies also exit 1, so this is mostly inherited.
The first reviewer listed it as a non-finding; it is not in the note.

```
W=…/shared-gate-toolkit; T=$(mktemp -d); mkdir -p $T/a/sections/s/screenshots; echo x > $T/a/sections/s/screenshots/c.png
bash -c "node $W/tools/titan/control-check.mjs $T/a $T/a --no-plan 2>$T/err | true; echo \${PIPESTATUS[0]}; sed -n 5p $T/err"
# → 1 / "Error: write EPIPE"   (the same run without the pipe: exit 0, CONTROL HOLDS)
```

**N2 (minor) — four more wire-rule mutants pass all 20 tests; two of them turn a wire leak into "renumbered".**
The shared tool is right on these inputs (byte-equal to both frozen copies on a
scratch pair for each), but no test pins them: a carrier that LOSES components
(negative running shift), a document whose ids shift by different amounts, and
`components` as an id-keyed map.

```
# mirror m and mutate() as in S1's repro; each prints "# pass 17 # fail 0 # skipped 3" (20 / 0 with the campaign runs)
mutate 'runShift += cb.length - ca.length; ' 'runShift += Math.abs(cb.length - ca.length); '
mutate 'const shift = shifts.size === 1 ? [...shifts][0] : NaN;' 'const shift = shifts.size >= 1 ? [...shifts][0] : NaN;'
mutate '(Array.isArray(d.components) ? d.components : Object.values(d.components ?? {}))' '(d.components)'
mutate "shift \${r.shift >= 0 ? '+' : ''}\${r.shift}" "shift +\${r.shift}"
```

**N3 (minor) — the one-line refusal names the file only for a capture; an IR document that does not parse, or a wrong-shaped plan key, gives a line with no file and no key.**

```
T=$(mktemp -d); for r in a b; do mkdir -p $T/$r/sections/s/screenshots $T/$r/sections/s/per-test-ir; echo x > $T/$r/sections/s/screenshots/c.png; done
echo '{"components":[]}' > $T/a/sections/s/per-test-ir/q.json; echo '{ not json' > $T/b/sections/s/per-test-ir/q.json
node $W/tools/titan/control-check.mjs $T/a $T/b --no-plan 2>&1 | tail -1
# → REFUSED — the control could not finish: Expected property name or '}' in JSON at position 2 (line 1 column 3) (exit 2)
```

**N4 (minor, note only) — two stale figures in `_note.md` DEVIATIONS.**
Lines 170–171 say "17 tests" and "the tool files are 93 and 255 lines"; the files
have 20 tests and 114 / 269 lines (the FILES and TESTS sections are right).

```
grep -n '17 tests\|93 and 255' tools/titan/results/shared-toolkit/control-check/_note.md; wc -l tools/titan/control-check{,-lib}.mjs
```

**N5 (observation) — the S3 divergence from the frozen copies is wider than "locale".**
Code-unit order also differs from `localeCompare` for plain ASCII names under
every locale (upper case before lower case, `-` and `_`, digits). With unnamed
documents `Zeta` (carrier, +1) and `alpha` (+1 shift) the shared tool HOLDS and
both frozen copies FAIL under en_US. Dormant: no recorded run has an unnamed
document. The note's wording ("locale-dependent") undersells it.

## Verdict

S1–S8 fixed; tests 20 / 20 and 17 + 3 skipped with `# tests 20` both ways; every
golden row reproduced; tree clean. Five new items, none blocking: N1–N3 are
follow-up candidates, N4 is a two-line note fix, N5 is a wording point.
