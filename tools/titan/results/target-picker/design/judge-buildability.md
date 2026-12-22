# Judge: buildability under the toolkit rules

Lens: can each design be built inside `map/toolkit-rules.md` (the checklist for a new shared tool)? I do not judge whether
the ranking is right. "CI" = the Linux test machine, which has no saved device runs.

## Verdict

| design | score | one line |
|---|---:|---|
| `simplest.md` | 8 | Winner. Three small pure-or-thin files, ranks from `{score, pass}` only, CI backtest reads files already tracked. |
| `evidence.md` | 6 | Buildable, but the CI backtest fixture is undefined, two tests cannot be written as described, files sit at the size cap. |
| `process.md` | 4 | Four subcommands, no backtest command, nothing of the backtest runs on CI. |

## Checklist, rule by rule (rule numbers are the sections of toolkit-rules.md)

| rule | simplest | evidence | process |
|---|---|---|---|
| 0 flat files, pure lib | yes: cli, lib, text | yes: cli, read, lib, backtest, print | yes: cli, groups, rank, records, print |
| 0 fixtures, goldens, size | yes; "small", no number | "under 200 KB", content undefined | under 60 KB, synthetic only |
| 0 no default run or plan; written paths | yes | yes; `checkJsonTarget` only, "over an input" not said | yes |
| 0 no wave literal | yes (names in goldens) | yes (made-up wave 91) | yes (`sources.json`) |
| 1 exit codes 0 and 2, one line | yes | yes | yes |
| 1 symlink launch test | yes (test 11) | yes | yes |
| 2 reuse helpers, scorer not edited | yes | yes | yes |
| 3 CI glob, static tests | top-level test file; static set not stated | two top-level files; same count stated | two top-level files; static set not stated |
| 4 four environments | named, Node only | "same test count" | "run the same tests" |
| 4 Linux | nothing said | nothing said | nothing said |
| 5 stamped counts, code-paths, GATE-TOOLKIT row | yes | yes | yes |
| 6 mutation proof per test | yes, a table, one per test | yes, a table | no: about 7 mutations for more than 12 test bullets (section 7) |
| 7 zero cells, partial runs | yes for runs; **no for cell tables** | yes for runs; tables not addressed | yes (driver log); no cell tables |
| 7 closed stdout | claims exit 2, not deliverable | not addressed | claims exit 2 via `guardStdout`, not deliverable |
| Backtest on CI | yes, 52-54 from tracked tables | planned, undefined | **none** |

## Flaws

### simplest.md

1. **A cell table bypasses every completeness guard** (sections 1 and 5). The "refused" list speaks of sections and
   manifests, which a `cells.json` does not have. `cells.mjs dump` of a stalled run (wave56-open loads as 141 cells,
   `map/noise.md` section 5) would rank with no PARTIAL mark. The table carries `run` and `totals`, but the design never
   checks them, and totals alone would not reveal a truncated run.
2. **"closed stdout" refusal cannot be built** (section 5, last row). I ran it: node 22 on this Mac writing to stdout
   started with `>&-` exits 0, and the stream raises no error event. `guardStdout` (`lanekit.mjs:277-283`) only handles
   error events.
3. **The wave 52 backtest row is not reproducible from the command line** (sections 7 and 8). The wave 52 table is another
   shape (a dictionary of tests keyed `css/...`, 1.26 MB), the CLI refuses other shapes (section 5), and "the test converts
   it". So 89 of the 132 pooled wins are proven only through test-only code.
4. **One test file of about 290 lines for 14 tests** (section 6), including one test that walks every refusal. Likely to pass
   the 300-line target. Split into a CLI file and a library file.
5. The records are passed as `--tried a.json,b.json` rather than `--exp` / `--wave` (section 1). Defensible (several plans
   at once), but it is a new spelling for "read a plan" and should be stated as a deliberate exception.
6. Linux, static test set, and `localRunOrSkip` behaviour in the campaign-copy environment are not discussed beyond one line.

### evidence.md

1. **Two tests cannot work as described** (section 7, "exact ranks and ranges for groups A and B above, from a small copied
   fixture"). Ranks 1 of 177 and 95 of 177 depend on every group of the run, and similarity weights depend on every
   document. A small fixture can reproduce counts and ranges, not those ranks.
2. **The CI backtest fixture is one sentence** (section 7): "test, group features as numbers, scores, win flag". No
   generator file, no format, no size estimate, and it is not one of the inputs the `backtest` command accepts (a run or a
   cell table, section 1), so CI would exercise a private loader. It can probably fit: a crude extraction of type, keyword,
   tag and role traits from all 1,435 documents of wave55-final came to 97 KB as integers, without test names (ran). Three
   waves of scores and names on top may pass 200 KB.
3. **File sizes at the cap** (section 6): lib 270, read 260, main test 300, all estimates, against "at most 300". Similarity,
   merging, classes, ranking, range, backtest and calibration are all in version 1.
4. **The calibration file has no home** (sections 1 and 3). The printed range needs `--calibration`; without it the column
   says `not calibrated`. The only place named is `fixtures/`, which is for tests. The same is true of the tried file.
5. **More surface to prove**: three subcommands, three output paths, five constants, `browser-ref.log` reading. Each needs a
   refusal test and a mutation.
6. `checkJsonTarget` names `--json` in its messages (`lanekit.mjs:233-251`), so `--text` and `--calibration-out` would be
   refused with the wrong flag name.

### process.md

1. **No command reproduces the backtest** (sections 1 and 8.1). `rank` needs a run with documents, `check` needs a saved
   ranking and a later run, and there is no `backtest`. Section 8.2 nevertheless requires the tool to reproduce the table.
2. **Nothing of the backtest runs on CI** (section 7): fixtures are "small synthetic records", and the one real-data test
   uses `localRunOrSkip`. The build contract wants at least one proof row on CI that is a committed-record golden or a
   differential (`results/shared-toolkit/CONTRACT.md` section 0, item 3).
3. **Scope** (sections 1, 4, 5.3): four subcommands, five record adapters including a prose search of `BACKLOG.md`, two
   review schemas, a brief writer. Estimated 1,120 source lines plus 580 test lines; the adapters are the part most likely to
   break on a new wave's file shape.
4. **Data files without a home or an owner** (section 4): `sources.json`, `records.hand.json`, the records output. The
   `lanes` source points at `lane-history.json`, a note from this design phase that is untracked today.
5. **Mutation list is incomplete** (section 7).
6. **Exit 2 on closed stdout via `guardStdout`** (section 6): same as simplest flaw 2.
7. The brief and JSON carry `capture` and `reference` paths (sections 5.2, 5.3) with no statement that they are printed as
   the caller typed the run, not resolved (rule 0).

## Winner: simplest.md

It needs no documents, no pair scores and no calibration, so the part that must be proven is small; its backtest inputs are
already tracked, so CI proves them with no new large fixture; and every test has a named mutation.

## Ideas worth taking from the losers

- evidence: cross-check `wpt.totalTests` in the run's top manifest against the records read (1435 in wave55-final, checked).
  Its section 5.
- process: read `sections=N` from `gate-driver/driver.log` to know how many sections were planned (present in the four runs I
  looked at). When the log is absent, print "completeness unknown".
- evidence: reuse `checkJsonTarget` and `iterDocs` instead of writing new ones; a test that forbids "expected gain" and
  "probability" in output; `--wins-only` / `--attempted` for an honest forward test.
- process: two runs with inputs listed in another order give identical bytes; every number in the table recomputable from the
  JSON rows.

## Must be fixed before anyone builds

1. **Cell tables**: decide what completeness means for them. Simplest option: accept tables in `backtest` only, not in
   `rank`; otherwise check `totals` against the cells, require an expected scored count, and label the ranking "from a table,
   completeness unknown".
2. **Closed stdout**: drop the promise. Promise exit 2 for a write error event, and record the closed-descriptor case as a
   known limit (FOLLOW-UPS W2).
3. **Wave 52 backtest**: either ship a documented converter for the old shape, or commit a reduced table in the `cells.json`
   shape under `fixtures/target-picker/` with its provenance, or drop wave 52 from the CI claim.
4. **Get the user's yes for the `CLAUDE.md` test-count edit**, or the doc-staleness CI job goes red as soon as the tests
   exist (rule 5). An agent cannot grant this.
5. **Split the test file** (CLI and refusals / pure library) and keep every file at or under 300 lines.
6. **State the Linux and determinism rules**: order ties by plain code-unit comparison, not `localeCompare`; the backtest's
   shuffles use a seeded generator written in the tool; no shell tricks in tests; the test set is static.
7. **Say which branch this stacks on**: the helpers come from the shared-toolkit work, whose merge state to `dev` I did not
   check.

## Ran and only read

- Ran: listing of the design and map folders, the tracked cell tables and the saved runs (read only); the run's
  `totalTests`; `driver.log` header lines; the closed-stdout probe in a `mktemp` folder; the trait-size measurement.
- Read: `toolkit-rules.md`, the three designs, `cells.mjs`, `score-gate.mjs` (loader), `lanekit.mjs` (guards),
  `code-paths.txt`, parts of the build contract, `noise.md`, `signal-test.md`, `walls.md`, part of `lane-history.md`.
- Not run: any unit test, any of the four environments, any backtest number in the three designs, anything on Linux.

STATUS: COMPLETE
