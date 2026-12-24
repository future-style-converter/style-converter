# Lane readout - closing check (verify5), 2026-12-21

Independent re-run on a mirror under one mktemp -d. Nothing written under CAMP, no symlink in fixtures.

| item | status | command that shows it |
|---|---|---|
| (1) verify4 P1: exit-1-from-a-0-only-reader pinned at both probe call sites | closed | mirror, `mutations.closing.runner.py.txt`: V10 (score stop only on exit 2), V16 (ab-diff note only on exit 2) and V9 (geometry exit 2 passed as 1) all KILLED by test "probe (CI): a step that does not judge"; control (unmutated) passes |
| (2) probe97 fixture built from a live file | closed | `--code-paths fixtures/readout/probe97/code-paths.txt` in the test and in `probe97-regen.mjs.txt`. Mutant F1 (drop the flag at the probe-fixture call, line 1463 only) KILLED (python 3.12). Appending a line to the mirror's `tools/titan/code-paths.txt`: per-test ok/not-ok lists identical, 48 vs 48, in env 1 and in env 2b; code-paths.txt restored, sha ffc585c7 equal to W |
| other fixtures: live-file dependence | none | the only tracked-file read is the frozen wave-55 record (readout.test.mjs:181); `find tools/titan/fixtures -type l` is empty |

## Tests (readout.test.mjs; the lane now has 48 tests after the later no-geometry step)

1 local inputs:  # tests 48 / # pass 48 / # fail 0 / # skipped 0
2 CI-like:       # tests 48 / # pass 43 / # fail 0 / # skipped 5
2b CI-python:    # tests 48 / # pass 45 / # fail 0 / # skipped 3
3 campaign-like: # tests 48 / # pass 48 / # fail 0 / # skipped 0

## Goldens

`goldens-replay.r4.sh.txt` replayed: output equals `goldens.closing.out.txt` apart from the date line (20 IDENTICAL, control-open.* PROJECTION(v1-keys) as recorded, rc 0, stderr 0 bytes).

## Notes

- Runner `mutations.closing.runner.py.txt` now aborts at F1 (anchor appears twice) because the later no-geometry chain test also passes `--code-paths`; I applied F1 by hand to the probe-fixture line only. Minor, runner only.
- Not run: the 20x flake loop (no item here is a flaky test; env 1 was green on every run).
- git status outside tools/titan: empty. Nothing under CAMP newer than 3 hours.
- Scratch dir left for the user to remove: /var/folders/34/h7173byn5kb_lddtbn4hqt9w0000gn/T/tmp.1R1k64hxbe (rm was refused by the safety check).
