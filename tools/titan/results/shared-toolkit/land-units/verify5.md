# land-units: closing check (verify5), 2026-12-21

Owned-file digests at start and end equal the note: engine fc329e6b, self-test a91ad354, test 4e334c37. Host: macOS, bash 3.2.57 only (no bash 5, no GNU userland, no Linux).

| item | status | command that shows it |
|---|---|---|
| 1 S1 `echo \| awk exit` (line 168, 204, 558) | closed | mirror mutant with line 194 `seamfile_of_tok` back to `echo "$SEAM_LINES" \| awk ...exit`: `LU_SELFTEST_ONLY=R land-units.selftest.sh <scratch> <mutant>` fails R103 (106/1). Real engine 107/0. Soak: land-units.test.mjs x20 in env 1 (runs 1-10 plain, 11-20 under 10 `yes` burners I started and killed by pid, test under nice 19): 0 failures, every run 15/15, 0 "write error" lines. |
| 2 stdout breaks after banner, SIGPIPE ignored | closed (fix exists; echo/printf wrappers + WFAIL + exit trap) | `bash -c 'trap "" PIPE; bash land-units.sh --tables fixtures/land-units/wave55.landing.tables --print-order 2>/dev/null \| head -1 >/dev/null; echo ${PIPESTATUS[0]}'` prints 2 (one stderr line). Mutants: wrappers removed fails R91 R92 R93 R96; trap ignoring WFAIL fails R91 R92 R95 R96; exit 0 without DONE fails R104; no WFAIL check before landing fails R93 R94; wstop never stops fails R97 R98. |
| 3 env 5 lsof off PATH | closed | mutant without the /usr/sbin/lsof fallback fails R100; mutant without the neither-source refusal fails R101. Real: R99-R102 green. |

Mutants: 9 applied to mirror copies under mktemp (M1, M2 fallback, M3, M4, M5, M6, M7, M9 refusal): all caught. Note's M10 (refusal with no pid) was not re-run by me.

## Four environments (land-units.test.mjs)
1. `# tests 15 # pass 15 # fail 0 # skipped 0`
2. `# tests 15 # pass 15 # fail 0 # skipped 0`
2b. `# tests 15 # pass 15 # fail 0 # skipped 0`
3. `# tests 15 # pass 13 # fail 0 # skipped 2` (G5/G6 skip: the camp-sim mirror has no .git, commit b4f64963 absent, stated reason)

## Goldens
G1: `--emit-manifest` from wave55.landing.tables is cmp IDENTICAL to results/wave55-plan/landing-manifest.json (sha256 f7050c387f06728c...). G2-G6 ran green inside envs 1, 2, 2b.

## Not checked
bash 5 and Linux/GNU userland (nothing here runs them); a real full-disk or `/dev/full` write (absent on macOS); ENOSPC is covered only through the same builtin-write-failure path as EPIPE. Hygiene: `git status --short | grep -v '^?? tools/titan'` empty, no symlink under tools/titan/fixtures, nothing written under CAMP.

## Minors
None new. FOLLOW-UPS in the note (transient write failure, full disk gives a fail-closed DRIFT verdict) stand.
