# fixtures/target-picker/forward: made-up inputs for the forward check

Nothing here comes from a real run or a real wave. Wave 97 does not exist. Used by `target-picker-forward.test.mjs`
and `target-picker-forward-guard.test.mjs`, which work on copies.

| file | what it is |
|---|---|
| `rank.json` | a ranking as `rank --json` writes it, cut down to the fields the forward check reads. It has a tied rank 20 and nothing at rank 21 |
| `plan.json` | a plan with five lanes: a clear picker lane, one with exactly half its cells in the first 20 groups, one outside them, one without a target cell, and one with rows that name cells the ranking does not list as failing |
| `class.json` | what `forward class rank.json plan.json` writes. The test compares it byte for byte; when a change is intended, copy the other two files into an empty folder, run the command there, and copy the result back. Its last field, `seal`, is a digest of the rest, so an edit by hand is refused |
