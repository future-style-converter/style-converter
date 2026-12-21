# fixtures/corpus-snapshot — inputs for tools/titan/corpus-snapshot.test.mjs

| file | kind | provenance |
|---|---|---|
| `goldens.json` | data | the two committed snapshots the tool reproduces byte for byte, with the score record, note and args file each is built from (no run dir needed: every input is tracked) |
| `wave55.args.json` | back-filled | the per-wave args for `corpus-v6-21.json`: `devSha`, `date`, `snapshot`, `against` read from that record; the paths are the wave-55 defaults of `wave55-gate/make-snapshot55.mjs` (blob f25b6fdb) |
| `wave55.args.json` (round 4) | back-filled | also carries `reproduceAdjudicate` = `node tools/titan/results/wave55-gate/adjudicate.mjs <score.json>` (with a `_reproduceAdjudicate` reason): the record's reproduce line names the per-wave copy, the shared default names `tools/titan/adjudicate.mjs`. Same key in `wave54.args.json`. Neither file needs a review-coverage waiver: both real `final/cell-review.json` files cover exactly their record's gained cells (2 and 30) for the same run pair |
| `wave55.note.txt` | verbatim | `corpus-v6-21.json` `_note` plus a newline (waves 54 and 55 kept the note only inside the snapshot; `wave55-gate/toolkit-proofs.sh` section D extracts it the same way) |
| `wave54.args.json` | back-filled | as above for `corpus-v6-20.json`; the paths are the ones `toolkit-proofs.sh` D1 passed to make-snapshot55 |
| `wave54.note.txt` | verbatim | `corpus-v6-20.json` `_note` plus a newline |

Synthetic gate dirs, plans and score records (the refusal and forward-use tests) are built under `os.tmpdir()` at test time.
