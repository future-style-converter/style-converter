# Lane build-hash — fourth (final) closing verification (2026-12-20)

Independent check of `_note.md` "ROUND 4" (items G1, G2 from `verify3.md`).
W HEAD 919db670. macOS, bash 3.2.57, node 22. Not run on Linux (no host).

Digests re-hashed before starting; all match the ROUND 4 block of the note:
`build-hash.sh` 9cc1296e… (unchanged since round 3), `build-hash.test.mjs`
0fa27f16… (513 lines), `watchlist-check.mjs` cf82494a… (unchanged),
`watchlist-check.test.mjs` 1b81cefd… (320 lines), the six fixture files as in
FILES. Both tools are byte-unchanged this round, so only the tests could move.

Nothing in W was written except this file. All mutations were applied to a
copy of `tools/titan` under my own `mktemp -d`; the copies were restored
(sha256 before / after recorded per mutant) and are byte-equal to W's at the
end. Every `build-hash.sh` run had `TITAN_DEVICE_POOL_DIR`, `ADB`, `XCRUN`
pointed at scratch stubs. CAMP was only read (camp-sim clones it).

Process note: my first scratch dir was picked up by another agent (I had
written its path into the shared session scratchpad); its `env2.txt` /
`env3.txt` were overwritten with control-check output. I discarded every
result from that dir and redid tests, mutations and goldens in a fresh
private `mktemp -d`. All figures below are from the fresh dir.

## Verdict

| id | verdict | evidence |
|---|---|---|
| G1 (watchlist verdict over stdin / no final newline) | fixed | Reviewer's own C9 repro (perl edit on a copy) now `# pass 7 # fail 1` (was 8/0). On the mirror: C9, C6 (last line dropped), C10 (one 64 KiB readSync) KILLED, each fails test 4 (CLI exit codes). Siblings of my own: stdin drops a partial last line, stdin reads only the first 4000 lines, unmatched ignored past 4000 lines — all KILLED by test 4. The real tool: a 3-line list with two unmatched lines and no final newline, by file and through `-` → UNMATCHED (2), exit 1; a piped `/dev/stdin` list with one unmatched → exit 1. |
| G2 (build-hash half-written block refusal) | fixed | Reviewer's own A2 repro (`! -s`) now `# pass 9 # fail 1` (was 10/0). On the mirror: A2, "ends in one newline" and "size >= 200" KILLED (test 4); my own siblings "at least 3 lines and ends in newline", "half block printed before the refusal" and "refusal exits with the verdict code" KILLED (test 4). The real script under `trap '' XFSZ; ulimit -f 1` with a 900-char label (unlimited block 1281 bytes): exit 2, one REFUSED line, 0 bytes stdout, with and without `--out`; `--out` keeps its bytes. |

## Tests (three environments)

```
                           both files in one run (build-hash 10 + watchlist-check 11)
1 local inputs, run 1      # tests 21 # pass 21 # fail 0 # skipped 0
1 local inputs, run 2      # tests 21 # pass 21 # fail 0 # skipped 0   (same 21 names, same order of results)
2 CI-like                  # tests 21 # pass 18 # fail 0 # skipped 3   (the three local-run goldens)
3 camp-sim                 # tests 21 # pass 21 # fail 0 # skipped 0
per file, CI-like: build-hash 10/10/0/0, watchlist-check 11/8/0/3
```

`# tests` equal (21; 10 and 11) in all three. Registration static (10 and 11
top-level `test(`).

## Goldens

Rows 1–3 re-run (`TITAN_RUNS_ROOT=<CAMP>/tools/titan/runs`, output to
scratch), `cmp` against the tracked records: all IDENTICAL, rc 0, stderr empty,
49886 / 02659fb7…, 49887 / da255158…, 51775 / 3746799b… — same as
`goldens-run.txt`. Rows 4–5 (differentials) are watchlist test 6 and
build-hash test 9: green in all three environments.

## Hygiene

`git status --short --ignored -- tools/titan | grep '^!!'` → empty.
`git status --short -- 'tools/titan/results/wave5*'` → empty. No tracked file
modified; `git status --short | grep -v '^?? tools/titan'` → empty.
`git check-ignore -v --no-index` on the owned files and note files → rc 1
(none ignored). `find <CAMP>/tools/titan/runs <CAMP>/tools/wpt/refs -newermt
<now-1h>` → 0 entries. No symlink at the top of W. `/tmp/titan-device-pool`
exists but dates from 2026-12-17 (not created by any run of mine).
Forward-use grep: the two provenance comment lines only.

## Mutation (mirror copy, CI-like env; 16 mutants)

| id | mutant | result |
|---|---|---|
| V1 | C9: stdin list never unmatched | killed (t4) |
| V2 | C6: last line of the list dropped | killed (t4) |
| V3 | C10: fd 0 read with one 64 KiB readSync | killed (t4) |
| V4 | own: stdin drops a partial last line | killed (t4) |
| V5 | own: unmatched ignored when the list has > 4000 lines | killed (t4) |
| V6 | own: exit 1 only when EXACTLY one line is unmatched | **survived** (also with local inputs) → S-A |
| V7 | own: an unmatched line without a platform token is ignored | **survived** (also with local inputs) → S-A |
| V8 | own: stdin list read only to line 4000 | killed (t4) |
| H1 | A2: temp-file check "not empty" | killed (t4) |
| H2 | ends in one "\n" | killed (t4) |
| H3 | size >= 200 bytes | killed (t4) |
| H4 | own: temp-file check applied only when `--out` is given | **survived** → S-B |
| H5 | own: >= 3 lines and ends in "\n" | killed (t4) |
| H6 | own: half block printed before the refusal | killed (t4) |
| H7 | own: refusal exits with the verdict code (0/1) | killed (t4) |
| H8 | A4: `rc > 1` half dropped | survived — equivalent, already deferred (verify3 m3) |

## Callers (CI-like)

`ab-arms.test.mjs` 12/12, `corpus-snapshot.test.mjs` 22/22,
`gate-common.test.mjs` 18/17/1 skipped, `plan.test.mjs` 12/1/11 skipped,
`readout.test.mjs` 46/42/4 skipped — 0 fail. (Totals differ from the note's
97/84/13 because other lanes' files changed since; this round changed no tool,
so it cannot break a caller.)

## Serious (by the review rule; both are test gaps — both tools give the right answer)

- **S-A — watchlist-check: exit 1 is pinned only for lists with exactly ONE
  unmatched line, and that line always carries a platform token.** No test
  feeds the CLI a list with two or more unmatched lines, or an unmatched line
  with no platform token (every unmatched line in the file is
  `css-z/nothing.html android`; the goldens all print `unmatched 0`). V6
  (`return rep.unmatched.length === 1 ? 1 : 0`) and V7
  (`watches.filter(w => !hits.get(w) && w.includes(' '))`) pass all 11 tests
  in both CI-like and local environments, and on real inputs give a silent
  pass: V6 on `one.html / nope1.html / nope2.html web` prints UNMATCHED (2)
  and exits 0; V7 on `one.html / nope.html` prints `unmatched 0`, exit 0.
  Real wave lists have had many unmatched lines (11 in wave 52), most without
  a platform token. Repro (mirror copy):
  `perl -pi -e 's/return rep\.unmatched\.length \? 1 : 0;/return rep.unmatched.length === 1 ? 1 : 0;/' tools/titan/watchlist-check.mjs; env -u TITAN_RUNS_ROOT -u TITAN_TREE_ROOT node --test tools/titan/watchlist-check.test.mjs` → `# pass 8 # fail 0`.
  Fix: one CLI case with two unmatched lines, one of them without a platform
  token, expecting exit 1 and `UNMATCHED (2)`.
- **S-B — build-hash: the half-written-block refusal is pinned only with
  `--out`.** All three temp-file cases in test 4 (limit 0, 700-char label,
  line-boundary label) pass `--out`. H4 (wrap the check in `[[ -n "$OUT" ]] &&
  { …; }`) passes all 10 tests; with no `--out` under `trap '' XFSZ; ulimit
  -f 1` and a 900-char label it prints a 1024-byte block cut inside the
  android line and exits with the verdict code (1 here, 0 when both sides
  would match) instead of 2. The real script refuses that input (exit 2, 0
  bytes). Fix: run one of the cut cases without `--out`.

## Minor

- **m1** — H8 / verify3 m3 (`rc > 1` half equivalent) still survives; deferred
  in the note, acceptable.
- **m2** — the verify3 minors m1–m8 are listed as FOLLOW-UPS, unchanged; none
  was in this round's scope. Still nothing run on Linux.
