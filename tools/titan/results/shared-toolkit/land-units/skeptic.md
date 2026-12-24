# land-units — skeptic report

Reviewer run, 2026-12-18, macOS (bash 3.2.57, git 2.51.1, node 22.21.0). Everything below was executed; nothing is
taken from the lane note. Engine `tools/titan/land-units.sh` sha256 `c18995ec…f5f8`, self-test `c0968269…497f`, test
`2a941336…f581`, tables `d67a7edd…7139` (equal to the note's FILES; equal again after my runs). Every git-mutating run
happened in a `git init` repo or a `git clone --shared --no-checkout` under `mktemp -d`. Each repro is one pasteable
block that builds what it needs under `mktemp -d`.

Verdict: the proofs hold. All six GOLDENS rows reproduced, and 45 extra frozen-vs-shared comparisons (37 `--check`
runs, 8 landing sequences) are byte-equal except six `--check` outputs: three differ by what the note declares, three
are F8. Four major findings (one guard hole, two tests that cannot fail, one vacuous check), six minor. No blocking
finding.

## What held

- Tests: `# tests 15 / pass 15 / fail 0 / skipped 0` with local inputs, and the same with
  `env -u TITAN_RUNS_ROOT -u TITAN_TREE_ROOT TITAN_PYTHON=/nonexistent`. Also 15/15 with `HOME=<empty dir>
  GIT_CONFIG_GLOBAL=/dev/null GIT_CONFIG_SYSTEM=/dev/null` (no git identity). In a history-less export
  (`git archive HEAD` + the lane's files): 15 / 13 / 2 skipped (G5, G6), as the note says.
- G1 IDENTICAL: `cmp` of `--emit-manifest` output with `wave55-plan/landing-manifest.json` (sha256 f7050c38…acc9).
- G2: ORDER / OPTIONAL / CONSTRAINTS blocks `cmp`-equal to lines 106-135 / 143-144 / 152-178 of the frozen script
  (blob b1966f33, checked with `git rev-parse HEAD:…`).
- G5: my own clone at b4f64963 + lane dirs from fb94a502; `--check` exit 0, empty stderr, 291 lines; after dropping
  lines 2-3, `cmp`-equal to `check-shared.txt` and to `check-throwaway.txt`.
- G6: landing exit 0, 28 commits; `git log --format=%T%n%B b4f64963..HEAD` `cmp`-equal to `b4f64963..5bbc2a41`
  (250 lines); output equal to `land-units.run.txt` after the named projection; 32 lines differ before it.
- G3 / G4: pass; mutated (idle-host line reworded) the G3 test fails.
- Second inputs (frozen copy = the throwaway clone's own `wave55-plan/land-units.sh`, blob b1966f33, vs the shared
  engine, same clone, fixed export-dir name, idle-host `pgrep` shim):
  - `--check`, 19 selections: full, `--only L4`, `L5,L1`, `L7`, `L2,L3`, `--hold` go-small, a held group member, a held
    needed unit, both contingencies, a non-contingency unit, `--no-revert-dry-runs`, `--from`, `--from` + contingency,
    unknown `--hold` / `--from` / `--only`, malformed `--contingency` ×2. 16 byte-equal (stdout, stderr, exit); 3 differ (F8).
  - `--check`, 18 defects planted in a fresh clone each: missing patch, no STATUS, PARTIAL, no TREES, sha mismatch,
    stale patch, dirty seam file, fresh file, staged index, manifest drift, manifest missing, plan revertOrder edited,
    force-add file missing, lane dir missing, note missing, unparseable patch, optional file removed, optional patch
    delivered. 15 byte-equal; 3 differ only by what the note declares (the manifest named as typed instead of
    resolved, and the force-add MISSING wording).
  - landings, a fresh clone per engine at the same path with fixed dates, 8 sequences: `--only L4`; fault at L2:U2 then
    a re-run then `--from`; go-small holds; fresh-file refusal; staged-index refusal; L1 then its contingency (check +
    land); L1-L6 (20 commits); L7 with the force-added files. Output, stderr, exit codes, `git log --format=%H%n%T%n%B`
    and `git status --short` all byte-equal.
- Mutations from the note, redone on copies (`LAND_UNITS_ENGINE` / `LAND_UNITS_TABLES`): freshness refusal disabled →
  selftest A fails (A11, A13, A14); shared-git-store refusal disabled → selftest R fails; idle-host line reworded → G3
  fails; one ORDER note changed → G1 fails. Owned-file digests equal before and after.
- Forward use: `grep -nE 'wave[0-9]{2}' tools/titan/land-units.sh` → lines 8 and 10, both comments. No implicit plan,
  no lane or run id in code. `HERE` is used only by the same-store guard (F1).
- CLI: through a symlink in `$TMPDIR` with no arguments → exit 2 + usage line. Each of `--tables --manifest --exp
  --root --hold --only --from --contingency` without a value, or followed by another flag → exit 2 "given without a
  value". Missing `--tables` / `--exp` file, missing `--root`, `--wave` (unknown argument), non-existent `--root`,
  missing manifest directory → exit 2 with a message naming the path.
- Write discipline: run from a copy, with `--check`, a landing and `--emit-manifest`, the copy's dir, the cwd, the
  tables dir and `$TMPDIR` are unchanged (the export dir is removed); only `--manifest` and `--root` change.
  `git status --short -- 'tools/titan/results/wave5*'` empty before and after everything.
- `git status --short --ignored -- tools/titan`: no `!!` line. No symlink under `fixtures/land-units`. No code line of
  the test spells `runs/wave<digits>-`.
- Odd inputs that end cleanly: a root and TMPDIR with a space (check 0, landing 0); CRLF tables, a header key after a
  block, `freshSecs: 1e3` → exit 1 with the reason; a plan without `probeDecisions` → unaffected; relative `--exp`,
  `--manifest`, `--root .` → fine; unit names `U.1`, `U+1`, a path with a space → fine.

Not run: GNU userland / bash 5 (none on this host; read only — no BSD-only flag, no `stat`, no `sed -i`, no child
`node --test`). The `/proc/<pid>/cwd` and `sha256sum` branches are therefore unexecuted, as the note says.

## Findings

### F1 (major) — the same-git-store guard disappears when the engine is run through a symlink

`HERE="$(cd "$(dirname "$0")" && pwd -P)"` (land-units.sh:41) is the link's directory, not the script's. Run through a
symlink that lives outside the repo, `common_of "$HERE"` is empty and the refusal at :264-266 never fires: the engine
lands, without `--live`, in the repo that holds it. CONTRACT §2 "The git tools have NO default tree … refuse when
`--root` has the same git-common-dir as the repo holding the script unless `--live`".

```bash
bash <<'REPRO'
W=/Users/dranak/Documents/Projects/Style-Converter/.claude/worktrees/shared-gate-toolkit
S=$(mktemp -d); S=$(cd "$S" && pwd -P); mkdir "$S/st" "$S/bin" "$S/else"; cd "$S"
printf '#!/bin/sh\nexit 1\n' > "$S/bin/pgrep"; chmod +x "$S/bin/pgrep"          # an idle host, whatever else runs here
LU_SELFTEST_ONLY=E bash "$W/tools/titan/land-units.selftest.sh" "$S/st" > /dev/null   # leaves a synthetic wave-97 repo, r-E
R="$S/st/r-E"; L="$R/tools/titan/results/wave97-alpha"; rm -f "$L/fix-S1-U9.patch"; find "$L" -exec touch -t 202610110000 {} +
mkdir -p "$R/tools/titan"; cp "$W/tools/titan/land-units.sh" "$R/tools/titan/"   # the throwaway repo now HOLDS the engine
ln -s "$R/tools/titan/land-units.sh" "$S/else/land-units.sh"                     # ...and a symlink to it lives outside
export TMPDIR="$S/st/tmp" PATH="$S/bin:$PATH"
set -- --tables "$S/st/plan/wave97.landing.tables" --manifest "$S/st/plan/landing-manifest.json" --exp "$S/st/plan/expectations.json" --only L1 --root "$R"
bash "$R/tools/titan/land-units.sh" "$@" 2>&1 | tail -1 | cut -c1-120; echo "direct: exit ${PIPESTATUS[0]}, commits $(git -C "$R" rev-list --count HEAD)"
bash "$S/else/land-units.sh" "$@" 2>&1 | grep -E '^(ok|landed) ' | cut -c1-80; echo "via symlink, no --live: exit ${PIPESTATUS[0]}, commits $(git -C "$R" rev-list --count HEAD)"
REPRO
```

Printed: `direct: exit 2, commits 1` (refused, "shares its git store"), then `ok 00 / ok 03 / ok 04 / landed 2 unit
commit(s)` and `via symlink, no --live: exit 0, commits 4`.

### F2 (major) — the self-test's "index unchanged" snapshots never read the scratch repo's index

`snap()` (land-units.selftest.sh:48) hashes `$(git -C "$1" rev-parse --git-path index)`. For a `git init` repo that
prints the RELATIVE path `.git/index`, which `shasum` then opens from the caller's cwd. (The frozen self-test used
linked worktrees, where the path is absolute; the port to `git init` broke it.) So A2, A13, B11, B26, B29 and C2:

- from a plain directory, or from this worktree (its `.git` is a file): `shasum: .git/index: No such file or
  directory`, the line is `index ` on both sides, and an index change cannot be seen;
- from the root of a normal clone — where `node --test` runs on CI — they hash the ENCLOSING repo's index
  (CONTRACT §2 Tests, ported self-test rule (b)), and fail when that index changes during the run.

```bash
bash <<'REPRO'
W=/Users/dranak/Documents/Projects/Style-Converter/.claude/worktrees/shared-gate-toolkit; ST="$W/tools/titan/land-units.selftest.sh"
S=$(mktemp -d); S=$(cd "$S" && pwd -P); mkdir "$S/a" "$S/b" "$S/c" "$S/d" "$S/cwd"
# (a) cwd = a plain dir: the snapshot's index line is empty
(cd "$S/cwd" && LU_SELFTEST_ONLY=A bash "$ST" "$S/a" 2>&1 | grep -m1 'shasum:'); sed -n 2p "$S/a/A.before"
# (b) a refusal that REWRITES the scratch repo's index still passes "A13 the refusal touched nothing"
sed 's/^\[\[ -n "\$FRESH" \]\] && die /[[ -n "$FRESH" ]] \&\& git update-index --index-version 4 \&\& die /' "$W/tools/titan/land-units.sh" > "$S/mut.sh"
(cd "$S/cwd" && LU_SELFTEST_ONLY=A bash "$ST" "$S/b" "$S/mut.sh" 2>&1 | grep -E '^(PASS|FAIL)  A13|^SUMMARY'); echo "index version of the scratch repo after the mutated refusal: $(git -C "$S/b/r-A" update-index --show-index-version) (unmutated: $(git -C "$S/a/r-A" update-index --show-index-version))"
# (c) cwd = the root of an unrelated throwaway repo (the layout of a normal clone or the CI checkout): the snapshot holds THAT repo's index
git init -q -b main "$S/outer"; git -C "$S/outer" config user.name x; git -C "$S/outer" config user.email x@example.invalid; git -C "$S/outer" config commit.gpgsign false
echo o > "$S/outer/o.txt"; git -C "$S/outer" add -A; git -C "$S/outer" commit -q -m outer
(cd "$S/outer" && LU_SELFTEST_ONLY=A bash "$ST" "$S/c" > /dev/null 2>&1); sed -n 2p "$S/c/A.before"; echo "outer repo's index: $(shasum -a 256 "$S/outer/.git/index" | cut -c1-64)"
# (d) ...so the unmutated self-test fails when that repo's index changes meanwhile
(cd "$S/outer" && for i in $(seq 1 300); do echo $i > churn.txt; git add churn.txt; sleep 0.1; done) & CH=$!
(cd "$S/outer" && LU_SELFTEST_ONLY="A C" bash "$ST" "$S/d" 2>&1 | grep -E '^FAIL|^SUMMARY'); kill $CH; wait $CH 2>/dev/null
REPRO
```

Printed: the `shasum:` error and an empty `index ` line; `PASS  A13 the refusal touched nothing` / `SUMMARY  27 passed
/ 0 failed` although the scratch repo's index went from version 2 to 4; the snapshot's hash equal to the outer repo's
index hash; and, with the UNMUTATED engine, `FAIL  A2`, `FAIL  A13`, `FAIL  C2`, `SUMMARY  43 passed / 3 failed`.

### F3 (major) — selftest R3 ("no --root: refused, there is no default tree") cannot fail

R3 asserts exit 2 only. With the refusal at land-units.sh:83 deleted, `cd ""` succeeds and the engine takes the current
directory as its tree; R3 still passes because a later, unrelated refusal also exits 2 ("not a work-tree root" from a
plain cwd; "shares its git store" in the CI layout). The rule the critics raised as blocking (B4, no default tree) is
therefore not mutation-proven. No other test names the "--root <dir> is required" message.

```bash
bash <<'REPRO'
W=/Users/dranak/Documents/Projects/Style-Converter/.claude/worktrees/shared-gate-toolkit
S=$(mktemp -d); S=$(cd "$S" && pwd -P); mkdir "$S/s1" "$S/s2" "$S/cwd"
sed '/--root <dir> is required (there is no default tree)/d' "$W/tools/titan/land-units.sh" > "$S/noroot.sh"; diff "$W/tools/titan/land-units.sh" "$S/noroot.sh" | grep -c '^<'
# (a) the mutated copy, cwd = a plain dir
(cd "$S/cwd" && LU_SELFTEST_ONLY=R bash "$W/tools/titan/land-units.selftest.sh" "$S/s1" "$S/noroot.sh" 2>&1 | grep -E '^(PASS|FAIL)  R3|^SUMMARY'); cat "$S/s1/R3.txt"
# (b) the CI layout in a throwaway repo: mutated engine + self-test at tools/titan/, cwd = that repo's root
git init -q -b main "$S/holder"; mkdir -p "$S/holder/tools/titan"; cp "$S/noroot.sh" "$S/holder/tools/titan/land-units.sh"; cp "$W/tools/titan/land-units.selftest.sh" "$S/holder/tools/titan/"
(cd "$S/holder" && LU_SELFTEST_ONLY=R bash tools/titan/land-units.selftest.sh "$S/s2" 2>&1 | grep -E '^(PASS|FAIL)  R3|^SUMMARY'); cut -c1-150 "$S/s2/R3.txt"
# (c) what the mutated engine does without --root: the current directory becomes the tree
(cd "$S/s1/r-R" && bash "$S/noroot.sh" --tables "$S/s1/plan/wave97.landing.tables" --manifest "$S/s1/plan/landing-manifest.json" --exp "$S/s1/plan/expectations.json" --check --only L1 2>&1 | sed -n 2p)
REPRO
```

Printed: `1` (one line removed); `PASS  R3 …` and `SUMMARY  21 passed / 0 failed` in both layouts, each with the
unrelated refusal text; then `root    …/s1/r-R` — the mutated engine checking the current directory.

### F4 (major) — the plan agreement passes on a plan that does not contain the table's lanes

The node block at land-units.sh:347-369 walks `Object.entries(e.lanes || {})` only. A lane the tables have and the plan
lacks is never looked at, and a file with no `lanes` at all yields `OK 0 plan revert units … agree`. The frozen copy
does the same (I ran it with `{}` and with a one-lane plan: byte-equal, "landable"), so this is inherited — but there
the plan was fixed beside the script, and here `--exp` is a required free argument: the manifest, an empty file or
another wave's plan passes. The note justifies requiring `--exp` with "a silent skip of the plan check would weaken
the gate"; this is that skip. Not listed under FOLLOW-UPS. A fix limited to the selected lanes keeps G3-G6 equal.

```bash
bash <<'REPRO'
W=/Users/dranak/Documents/Projects/Style-Converter/.claude/worktrees/shared-gate-toolkit
S=$(mktemp -d); S=$(cd "$S" && pwd -P); mkdir "$S/st" "$S/bin"; cd "$S"; printf '#!/bin/sh\nexit 1\n' > "$S/bin/pgrep"; chmod +x "$S/bin/pgrep"
LU_SELFTEST_ONLY=C bash "$W/tools/titan/land-units.selftest.sh" "$S/st" > /dev/null    # r-C2: L1 and L2 delivered, nothing landed
R="$S/st/r-C2"; rm -rf "$R/tools/titan/results/wave97-beta"; export TMPDIR="$S/st/tmp" PATH="$S/bin:$PATH"
echo '{}' > "$S/empty.json"; : > "$S/empty.txt"
echo '{"lanes":{"L3-gamma":{"dir":"tools/titan/results/wave97-gamma","revertUnits":{"U1":{"revertOrder":["U1"]},"U2":{"revertOrder":["U2"]}}}}}' > "$S/other-lane.json"
cp "$S/st/plan/expectations.json" "$S/plan.bak"
for exp in "$S/st/plan/expectations.json" "$S/empty.json" "$S/st/plan/landing-manifest.json" "$S/other-lane.json" "$S/empty.txt" "$S/plan.bak"; do
  bash "$W/tools/titan/land-units.sh" --tables "$S/st/plan/wave97.landing.tables" --manifest "$S/st/plan/landing-manifest.json" --exp "$exp" --check --only L1 --root "$R" > "$S/out.txt" 2>&1
  echo "--exp ${exp##*/}: exit $?"; grep -E '^  plan|ERROR   plan|^SUMMARY' "$S/out.txt" | cut -c1-150 | head -4
done
REPRO
```

Printed, all with `--only L1` on a clean L1 delivery: the real plan → `6 plan revert units (+ 1 contingency) agree`;
`empty.json` (`{}`), the manifest, and a zero-byte `empty.txt` → `0 plan revert units (+ 0 contingency) agree …`, exit
0, `landable`; a plan holding only lane L3 → `2 plan revert units … agree`, exit 0, `landable`.

### F5 (minor) — `--exp` is loaded with `require()`, so its file NAME decides how it is read

Same block, last case: a byte-identical copy of the valid plan named `plan.bak` → exit 1 with about ten
`ERROR   plan agreement could not be read: …` lines carrying a node stack (`SyntaxError`, `at wrapSafe …`). A
zero-byte file with a non-`.json` name passes (above). `JSON.parse(fs.readFileSync(…))` behaves the same for any name.

### F6 (minor) — the test file never removes its scratch: about 308 MB per full local run

`scratch()` (land-units.test.mjs:33) makes 13 `lu-*` dirs per run under `os.tmpdir()` and nothing deletes them; the
two local-history tests each leave a 153 MB checkout. Local only (they skip on CI).

```bash
bash <<'REPRO'
W=/Users/dranak/Documents/Projects/Style-Converter/.claude/worktrees/shared-gate-toolkit; cd "$W"
T=$(node -p 'require("os").tmpdir()'); before=$(ls -d "$T"/lu-* 2>/dev/null | wc -l | tr -d ' ')
node --test tools/titan/land-units.test.mjs 2>&1 | grep -E '^# (pass|fail)'
after=$(ls -d "$T"/lu-* | wc -l | tr -d ' '); echo "lu-* dirs in $T: $before -> $after"
ls -dt "$T"/lu-* | head -$((after - before)) | xargs du -shc | tail -1; ls -dt "$T"/lu-h-* | head -2 | xargs du -sh
REPRO
```

Printed: `# pass 15`, `lu-* dirs … 158 -> 171`, `308M total`, `153M …/lu-h-land-…`, `152M …/lu-h-check-…`. Before my
first run this host already held the builder's leftovers; after removing the 79 dirs my own runs made, 92 `lu-*` dirs
(2.1 GB) remain in `$TMPDIR` — not mine, left in place.

### F7 (minor) — `--emit-manifest` edge cases: leftovers, and mode flags that are not exclusive

```bash
bash <<'REPRO'
W=/Users/dranak/Documents/Projects/Style-Converter/.claude/worktrees/shared-gate-toolkit; LU="$W/tools/titan/land-units.sh"; X="$W/tools/titan/fixtures/land-units/wave55.landing.tables"
S=$(mktemp -d); mkdir "$S/a" "$S/b" "$S/dir"; cd "$S"
# (a) a malformed [MANIFEST] block: exit 1, and a temp file is left beside the manifest path
sed '/^\[MANIFEST\]$/q' "$X" > "$S/bad.tables"; echo '{not json' >> "$S/bad.tables"
bash "$LU" --tables "$S/bad.tables" --manifest "$S/a/landing-manifest.json" --emit-manifest; echo "exit $?"; ls "$S/a"
# (b) --manifest names an existing directory: exit 0, "wrote <dir>", the JSON sits inside it under a temp name
bash "$LU" --tables "$X" --manifest "$S/dir" --emit-manifest; echo "exit $?"; ls "$S/dir"
# (c) --print-order with --emit-manifest: a raw bash error, exit 1
bash "$LU" --tables "$X" --print-order --emit-manifest; echo "exit $?"
# (d) --check with --emit-manifest: the "read-only" mode writes the manifest and checks nothing
bash "$LU" --tables "$X" --manifest "$S/b/m.json" --exp "$X" --root "$S" --check --emit-manifest; echo "exit $?"; ls "$S/b"
REPRO
```

Printed: (a) `[MANIFEST] is not JSON …`, exit 1, and `landing-manifest.json.tmp.<pid>` left beside the manifest path
(the note's FOLLOW-UPS mention the missing check, not the leftover); (b) `wrote <dir>`, exit 0, the JSON stranded as
`<dir>/dir.tmp.<pid>`; (c) `line 252: MANIFEST: unbound variable`, exit 1 — a raw bash error where a usage refusal
(exit 2) belongs; (d) `--check --emit-manifest` writes the manifest and checks nothing, exit 0. (a) and (d) are
inherited; (c) is new with the optional `--manifest`.

### F8 (minor) — three refusal outputs differ from the frozen copy and the note does not list them

The note's deviations cover the REFUSED/usage wording, the force-add MISSING text and `--print-order`. Also different:
an unknown `--only` lane is now refused before the `root` / `HEAD` lines (the frozen copy printed them first), and a
malformed `--contingency` now prints the banner first and a reworded message. No record pins these lines.

```bash
bash <<'REPRO'
# needs the wave-55 history (b4f64963) in this clone's object store; the frozen copy runs from the throwaway clone's own checkout
W=/Users/dranak/Documents/Projects/Style-Converter/.claude/worktrees/shared-gate-toolkit; T="$W/tools/titan"; export GIT_OPTIONAL_LOCKS=0
S=$(mktemp -d); S=$(cd "$S" && pwd -P); mkdir "$S/bin" "$S/tmp"; printf '#!/bin/sh\nexit 1\n' > "$S/bin/pgrep"; chmod +x "$S/bin/pgrep"
nice -n 19 git clone -q --shared --no-checkout "$W" "$S/lu"; nice -n 19 git -C "$S/lu" checkout -q -b campaign/applier-campaign b4f64963fd121e5b9038d6b8ea4822ff33138ba0
P="$S/lu/tools/titan/results/wave55-plan"; cd "$S"; export TMPDIR="$S/tmp" PATH="$S/bin:$PATH"
for args in "--check --only L9" "--check --contingency L9:X"; do
  echo "== $args"; echo "-- frozen (blob $(git -C "$S/lu" rev-parse --short HEAD:tools/titan/results/wave55-plan/land-units.sh))"; bash "$P/land-units.sh" $args --root "$S/lu" 2>&1 | cut -c1-90
  echo "-- shared"; bash "$T/land-units.sh" --tables "$T/fixtures/land-units/wave55.landing.tables" --manifest "$P/landing-manifest.json" --exp "$P/expectations.json" $args --root "$S/lu" 2>&1 | cut -c1-90
done
REPRO
```

### F9 (minor) — names unlike wave 55's: `--check` and the landing disagree, and a regex is built from a file name

(a) A file with a non-ASCII name in a lane dir: `--check` says `landable`; the landing then stops at exit 3 with the
records staged, because `git diff-index --name-only` C-quotes the path and the records filter (land-units.sh:581)
compares it raw. (b) A unit whose name holds a regex metacharacter: a correct note is refused, because
`sed -n "s/^patch: $b sha256 …"` (:397) uses the patch file name as a pattern. Both inherited (the frozen copy gives
byte-equal output for (a)); no tracked path in this repo is non-ASCII today.

```bash
bash <<'REPRO'
W=/Users/dranak/Documents/Projects/Style-Converter/.claude/worktrees/shared-gate-toolkit; LU="$W/tools/titan/land-units.sh"
S=$(mktemp -d); S=$(cd "$S" && pwd -P); mkdir "$S/bin"; printf '#!/bin/sh\nexit 1\n' > "$S/bin/pgrep"; chmod +x "$S/bin/pgrep"
mk() { # <dir> <unit>: a one-lane, one-unit synthetic wave in a git-init repo
  local d="$1" U="$2" r="$1/repo" L="$1/repo/rec/w-alpha"; mkdir -p "$d/tmp"; git init -q -b main "$r"
  git -C "$r" config user.name S; git -C "$r" config user.email s@example.invalid; git -C "$r" config commit.gpgsign false
  echo base > "$r/base.txt"; git -C "$r" add -A; git -C "$r" commit -q -m base; mkdir -p "$L"
  printf 'diff --git a/new.txt b/new.txt\nnew file mode 100644\n--- /dev/null\n+++ b/new.txt\n@@ -0,0 +1 @@\n+new\n' > "$L/unit-$U.patch"
  printf 'TREES: x\n\npatch: unit-%s.patch sha256 %s\n\nSTATUS: COMPLETE\n' "$U" "$(shasum -a 256 "$L/unit-$U.patch" | cut -c1-64)" > "$L/_note.md"
  printf 'wave: 98\nsubjectPrefix: w98\nlaneDirPrefix: rec/w-\nlaneIds: L1\nlandedBy: tools/titan/land-units.sh\nplanRef: PLAN\ncommitTrailer: Co-Authored-By: X <x@example.invalid>\nfreshSecs: 120\nrecordsSubject: w98 lane records\nrecordsBody: Records.\n[ORDER]\n01|L1|alpha|%s|unit-%s.patch|-|-|%s|unit|-|subject|note\n' "$U" "$U" "$U" > "$d/t.tables"
  U="$U" node -e 'const u=process.env.U; console.log(JSON.stringify({lanes:{"L1-alpha":{dir:"rec/w-alpha",revertUnits:{[u]:{revertOrder:[u]}}}}}))' > "$d/e.json"
  bash "$LU" --tables "$d/t.tables" --manifest "$d/m.json" --emit-manifest > /dev/null; }
lu() { local d="$1"; shift; find "$d/repo/rec" -exec touch -t 202610110000 {} +; (cd "$S" && TMPDIR="$d/tmp" PATH="$S/bin:$PATH" bash "$LU" --tables "$d/t.tables" --manifest "$d/m.json" --exp "$d/e.json" --root "$d/repo" "$@" 2>&1); }
# (a) a lane evidence file with a non-ASCII name: --check says landable, the landing stops at exit 3 with the records staged
mk "$S/a" U1; printf 'x\n' > "$S/a/repo/rec/w-alpha/é-evidence.txt"
lu "$S/a" --check | tail -1 | cut -c1-60; lu "$S/a" | tail -1 | cut -c1-150; echo "landing exit ${PIPESTATUS[0]}"; git -C "$S/a/repo" status --short
# (b) a unit name with a regex-special character: a correct note is refused (the sed pattern is built from the file name)
mk "$S/b" 'U[1]'; lu "$S/b" --check | grep -E 'ERROR|^SUMMARY' | cut -c1-150
REPRO
```

Printed: `SUMMARY  0 error(s) … landable`; `land-units: the records commit would carry non-record paths:
"rec/w-alpha/\303\251-evidence.txt"`, `landing exit 3`, three staged `A` lines; then
`ERROR   rec/w-alpha/_note.md names no 'patch: unit-U[1].patch sha256 <64 hex>' line`.

### F10 (minor) — three header values of the wave-55 tables are pinned by no CI row

The "verbatim … constants" golden compares ORDER, OPTIONAL, CONSTRAINTS, FORCE_ADD, the trailer, freshSecs, the
records subject and the seam files. `c12`, `forceAddLane` and `forceAddNote` are checked only by the local-history
rows, which skip on CI and stop running once the wave-55 PR refs are pruned.

```bash
bash <<'REPRO'
W=/Users/dranak/Documents/Projects/Style-Converter/.claude/worktrees/shared-gate-toolkit; cd "$W"; S=$(mktemp -d)
sed -e 's/^c12: L4 L5:U1-ios$/c12: L2/' -e 's/^forceAddLane: L7$/forceAddLane: L5/' -e 's/^forceAddNote: .*/forceAddNote: ; mutated/' tools/titan/fixtures/land-units/wave55.landing.tables > "$S/hdr.tables"
LAND_UNITS_TABLES="$S/hdr.tables" node --test --test-name-pattern='^golden: |^differential: ' tools/titan/land-units.test.mjs 2>&1 | grep -E '^# (tests|pass|fail)'
LAND_UNITS_TABLES="$S/hdr.tables" node --test --test-name-pattern='^local-history golden: the wave-55 --check' tools/titan/land-units.test.mjs 2>&1 | grep -E '^# (tests|pass|fail)'
REPRO
```

Printed: `# tests 4 / # pass 4 / # fail 0` for G1-G4 with the three values changed; `# pass 0 / # fail 1` for G5.

## Read, not run (no finding claimed)

- The `(C12)` label and the `L*` cell of `--print-order` are wave-55 names printed for every wave; the note's
  FOLLOW-UPS list the error-text citations but not these two.
- R4, R5, R8, R9, R10, R18 and R13 also assert an exit code (or the absence of one string) without the message. I
  mutated only R3.
- Small repro dirs from the blocks above stay under `$TMPDIR` (each is a `mktemp -d`); I removed the large ones.
