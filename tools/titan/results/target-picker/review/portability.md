# Review: will the target picker pass on the real checker (Linux, node 24)?

Short answer: nothing found that should turn the checker red. Three bounded defects, one test-robustness note.
CodeQL (the code scanner) and real Linux / bash 5 could not be run.

## Test runs (`F` = `tools/titan/target-picker*.test.mjs`, 7 files)

| run | tests / pass / fail / skipped |
|---|---|
| env 1 (saved runs), node 22.21.0 | 61 / 61 / 0 / 0 |
| env 2 (no runs, no python) | 61 / 60 / 0 / 1 (C12, needs saved run wave55-final) |
| env 2b (no runs, bare python) | 61 / 60 / 0 / 1 |
| env 3 (camp-sim.sh) | 61 / 61 / 0 / 0 |
| shallow clone, `env -i`, empty HOME, CI=true, node 24.22.1 | 61 / 60 / 0 / 1 |
| same clone, FULL suite `tools/visual/*.test.mjs tools/titan/*.test.mjs` | 2936 / 2855 / 0 / 81 (2936 = the number stamped in README.md and docs/STATUS.md) |
| case-sensitive APFS volume, folder and TMPDIR with spaces, `#`, `'`, `$`, LANG=C, node 24 | 61 / 60 / 0 / 1 |

- node 24 used: `/Applications/ChatGPT.app/Contents/Resources/cua_node/bin/node` (the only one on this Mac).
- The clone was `git clone --depth 1` of the worktree into scratch, then modified and untracked files copied over;
  node_modules copied with `cp -cR`.
- Repeats, env 2, each file: 10 sequential runs plus 10 rounds of 8 parallel copies (90 runs per file). After
  removing durations, all 90 TAP outputs of every file are byte-identical. TMPDIR was empty afterwards.
- `git status` of the worktree unchanged by all of this (before this note).

## Read and checked, nothing found
- No localeCompare / Intl / toLocale / mtime / platform branch in picker files; every directory listing is sorted.
- The one shell command (C9) is a literal script; paths travel as environment values.
- Regular expressions over outside text are linear (20 MB of spaces through `plannedFromLog`: 3 ms).
- Hostile test names and traits (`< > & " '`, `javascript:alert(1)`, `x"><script>`): no tag or `javascript:` link
  got into the page; link parts are percent-encoded.
- Every history source that already exists in git is tracked; nothing of the picker is gitignored.
- No unused import or name found by a naive scan.

## Findings

### 1. should-fix: `--json` and `--html` differing only in letter case: one output silently lost (macOS)
`placeOf` in target-picker.mjs compares names as text; the Mac disk ignores case.

    node tools/titan/target-picker.mjs rank <run> --no-history --json /tmp/x/Out.txt --html /tmp/x/out.txt

Observed (made-up run): exit 0, empty stderr, one file `Out.txt`, content starts `<!DOCTYPE html>`. The JSON is gone.
Fix: compare the two names lower-cased and NFC-normalised (refusing on Linux too is harmless), or after the first
write compare file identity before the second. Add a C3 case.

### 2. minor: `clean()` lets 8-bit control codes and text-direction overrides through
It only replaces codes below 32 and 127. A test key containing U+009B (one-character form of the terminal escape
prefix) and U+202E reached stdout unchanged. Refusal messages are not passed through `clean` at all: a result key
containing a line break gives a TWO-line `REFUSED` (contract: one line). Repro, run from a copy of tools/titan:

    makeSynthRun(dir, {sections:{'sec-a':{tests:{'css/sec-a/a\nb.html':{web:.5,ios:.5,android:.5,browserRef:{}},
      'css/sec-a/ok.html':{web:.5,ios:.5,android:.5,doc:[{id:'c',properties:[]}]}}, listed:['css/sec-a/ok.html']}}})
    rank dir --no-history   ->  exit 2, stderr REFUSED split over two lines

WPT file names do not contain these, so this is theory-only input.

### 3. minor: the reference link follows `browserRef.path` wherever it points
Set `browserRef.path` to `../secret.txt` in a section manifest, run `rank ... --tree-root <dir> --html p.html`:
the page has `<a href="secret.txt"><img src="secret.txt">`, a file outside the tree root. Local page, own run file,
nothing is copied or fetched. Fix if wanted: treat a path that leaves the tree root as "picture not found".

### 4. minor: C6 fails when the temp folder path contains `%`
C6 bans `%` in the JSON, which holds the path of the temp tried file. With TMPDIR containing `%`: `json says "%"`,
1 fail. The checker's paths have none. Fix: add the temp folder to the strings C6 removes.

## Not a finding
- Grouping grows roughly with the cube of the failing tests: 700 synthetic failing tests with many joins 1.8 s,
  1440 (the whole corpus failing) 24 s. Today's run has 269. Not stated as a limit anywhere I read.
- With stdout closed before start, exit 0: stated clearly in the header of target-picker.mjs.

## Not done
- CodeQL is not installed. Places it could comment on, unverified: check-then-write in `checkOutput` / `rank`
  (file-system race), the tag-stripping replace in test C6, the `script` pattern in test C10.
- No Linux and no bash 5 (docker daemon not running). The one bash line is simple (`PIPESTATUS`, `sleep`, `cat`).
- `tools/visual/doc-staleness-check.sh` itself was not run; only its tooling test count was compared.
- Nothing on devices, no gate.
