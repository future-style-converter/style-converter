# fixtures/probe-readout

Inputs for `tools/titan/probe-readout.test.mjs`.

- `goldens.json` — synthetic (hand-written). The golden table: for each record the
  score file, plan (`--wave NN`, or a commit whose `wave55-plan/expectations.json`
  is read with `git show`), extra arguments, the expected record, exit code,
  proof kind and whether it runs on CI. Also the fixed keys `runs` (the two run
  ids the local-run golden reads) and `commits` (the plan commits the
  local-history goldens read), and `mayMoveOwner`, the value every wave-55
  golden passes as `--may-move-owner` (wave 55's reader hard-coded it).

Nothing else is vendored: every score record, plan and expected read-out is a
tracked file under `tools/titan/results/wave54-*/` and `wave55-*/`, read in
place. The synthetic plan and score records for the unit and differential tests
are built inside the test under `os.tmpdir()`.
