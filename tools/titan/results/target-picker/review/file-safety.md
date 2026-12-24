# Review: can the target picker damage a file?

## Common setup for every reproduction (zsh or bash)

    W=/Users/dranak/Documents/Projects/Style-Converter/.claude/worktrees/target-picker
    C=/Users/dranak/Documents/Projects/Style-Converter/.claude/worktrees/trusting-bohr-bd6fbf
    export TITAN_RUNS_ROOT=$C/tools/titan/runs TITAN_TREE_ROOT=$C
    S=$(mktemp -d); cd $W
    R="node tools/titan/target-picker.mjs rank wave55-final --no-history"

## Findings

1. should-fix. `--json` and `--html` that differ only in letter case are one file on this Mac. Exit 0, the JSON is silently lost.
   `$R --json $S/Same.out --html $S/same.out; ls $S; head -c 30 $S/Same.out` -> one file, `<!DOCTYPE html>`.
   The same happens with the case in a folder name (`$S/d/o` and `$S/D/o`). Cause: `placeOf` compares strings.
   Fix: compare real folder by device+inode and the name after `normalize('NFC').toLowerCase()`.

2. should-fix. A second output ending in `/` passes the checks, the first file is written, then the write fails.
   `$R --json $S/first.json --html $S/newname/; echo $?; ls $S` -> exit 2, `REFUSED - could not finish: ENOENT`, `first.json` left behind, no table.
   Contradicts DESIGN section 7 ("nothing written ... checked before the first write"). `path.resolve` drops the slash in the check only.
   Fix: refuse a path ending in the separator.

3. should-fix. Writes are in place, not temp file + rename: a failed write (full disk, stood in for by `ulimit -f`) truncates an existing file.
   `seq 1 2000 > $S/old.json; bash -c "ulimit -f 100; $R --json $S/old.json >/dev/null"; echo $?; wc -c $S/old.json`
   -> exit 2 `EFBIG`, old.json is 102400 bytes of half a JSON; the old 8893 bytes are gone.
   Fix: write each to `<path>.tmp-<pid>`, rename after all succeeded.

4. minor. `backtest --json` protects only the history file. On a copy of tools/titan, `backtest H --json target-picker-tried.tsv`
   (or `target-picker-note.txt`, `goldens.json`) exits 0 and replaces the file. `rank --json fixtures/target-picker/history.json`,
   `goldens.json` or `target-picker.mjs` does the same. The path is exactly what the user typed, but the tried file is hand-kept history.
   Fix: add the note file and the tried file to backtest's inputs, or refuse an existing file that is not one of the tool's own JSON/HTML.

5. minor. `fixtures/target-picker/make-history.mjs <path>` checks nothing about the path: it replaces any existing file, including
   one inside a run folder (tried on a scratch stand-in's `manifest.json`: exit 0, replaced by history JSON) or the tried file.
   Toolkit rule: never write inside a run. Running it with no argument or `--help` refuses, so it cannot hit the fixture by accident;
   naming the committed `history.json` overwrites it without a word (byte-identical when inputs are unchanged).
   Fix: call `checkJsonTarget`, refuse an existing file.

6. minor. Outputs elsewhere inside the campaign folder are accepted (tried on a scratch stand-in: `tools/titan/results/o.json` written;
   a reference PNG under `tools/wpt/refs/` replaced by JSON). Only run folders and runs roots are refused. The design promises no more.

## Tried and safe

- Refused with exit 2 and nothing written: `--json`/`--html` over the tried file, note file, history file (backtest); inside the run,
  also through a symlinked folder or another letter case; inside a runs root; a directory, `.`, `..`, `/dev/null`, `/dev/stdout`,
  empty string; the same path twice in two spellings (relative); over-long name; trailing slash on an existing file.
  By reading the tests (C3 passes): symlink, hard link, read-only file, missing folder.
- Writes nowhere else: `find -newer` over the worktree, my scratch and the campaign runs/refs showed only the named outputs and my own logs
  (one other file appeared, another reviewer's `review/picture-check-1.md`).
- `| head -1` on rank and backtest: status 0, empty stderr, JSON complete (431539 bytes). `>&-`: status 0 (the documented limit).
  `2>&-` on a refusal: status 2.
- Tests in four environments: 61 tests each, 0 failures (env 1 and 3: 61 pass; env 2 and 2b: 60 pass, 1 skip). Each run had its own
  TMPDIR, left empty; `find -newer` showed nothing written in the worktree.

## Not done

A real full disk; a write error on stdout other than a closed pipe (no `/dev/full` on macOS).
