# Lane `ab` — skeptic findings (2026-12-18)

Independent re-run of the lane's claims. Everything below was executed; scratch lived under a `mktemp -d` dir, every git
command on W was read-only with `GIT_OPTIONAL_LOCKS=0`, no frozen script ran in place, no device, CAMP only read.
Owned-file sha256 before and after my runs equal the note's FILES table; `git status --short -- 'tools/titan/results/wave5*'`
is empty; no `!!` line under `tools/titan`.

Result: 1 blocking, 1 major, 4 minor. The tests themselves are sound (22 of my own mutations, on a copy, all turned them red), every
GOLDENS row I could run reproduces, and the two tools agree with the frozen copies on every second input I fed them
EXCEPT the case in S1.

## Findings

### S1 (blocking) — ab-arms.sh records a "verified" read-out against a run that is not in `--root` and whose tree was never checked

The runner checks `--against` only under `$ROOT/tools/titan/runs/` and in the hash record. When neither has it, it prints
`against: <run> has not run yet … its tree is checked once it has` and goes on. At records time it calls the shared
`ab-diff.mjs`, whose `resolveRun` also looks in the runs dir of the tree holding the READER and in `$TITAN_RUNS_ROOT`. So a
run of the same id in another tree is read, exit 0, `records verified`. The frozen runner on the same input exits 7
(`ab-diff.mjs exited 2 … no run dir for wave55-final`). The `--against` tree check (wave-55 process-holes S5) is bypassed
in exactly the setup this toolkit promotes: a tree without runs plus `TITAN_RUNS_ROOT`.

Repro (self-contained; save both files in one dir, `bash repro-S1.sh`):

`repro-prelude.sh`
```bash
# skeptic prelude (source it): one throwaway git-init repo $R under mktemp, stub driver / own-processes inside it, a stub hasher.
W=/Users/dranak/Documents/Projects/Style-Converter/.claude/worktrees/shared-gate-toolkit
S="$(mktemp -d)"; S="$(cd "$S" && pwd -P)"; mkdir -p "$S/tmp" "$S/pool"; export TMPDIR="$S/tmp/"; R="$S/r"
unset AB_ROOT TITAN_DEVICE_POOL_DIR TITAN_RUNS_ROOT TITAN_TREE_ROOT
git init -q -b main "$R"; git -C "$R" config user.name sk; git -C "$R" config user.email sk@invalid; git -C "$R" config commit.gpgsign false
mkdir -p "$R/tools/titan/results/wave97-gate" "$R/src"; printf 'tools/titan/runs/\n' >"$R/.gitignore"
cat >"$R/tools/titan/gate-driver.sh" <<'EOF'
#!/usr/bin/env bash
DEFAULT_SECTIONS="css-text"
RUN_ID="$1"; [[ " $* " == *" --plan "* ]] && { echo "run-id: $RUN_ID"; exit 0; }
D="$(cd "$(dirname "$0")/../.." && pwd)/tools/titan/runs/$RUN_ID/sections/css-text"; mkdir -p "$D"
printf '{"wpt":{"results":{"t.html":{"browserRef":{"diffs":{"web-ref":{"ssim":0.9,"wptPass":true}}}}}}}\n' >"$D/manifest.json"
[[ -z "${STUB_POOL:-}" ]] || echo emulator-OF-THE-NAMED-POOL >"$STUB_POOL/provisioned-android"
echo "attempt 1 starting"; sleep "${STUB_SLEEP:-1}"; echo OK
EOF
chmod +x "$R/tools/titan/gate-driver.sh"
printf 'kill_own_gradle_daemons() { :; }\n' >"$R/tools/titan/own-processes.sh"
printf '== wave97-open\n\n' >"$R/tools/titan/results/wave97-gate/build-hashes.txt"
printf 'a0\n' >"$R/src/a.txt"; git -C "$R" add -A; git -C "$R" commit -q -m base
printf 'a1\n' >"$R/src/a.txt"; git -C "$R" commit -q -am U; U="$(git -C "$R" rev-parse --short HEAD)"
printf 'c\n' >"$R/src/c.txt"; git -C "$R" add -A; git -C "$R" commit -q -m head
printf 'drop-U css-text web %s\n' "$U" >"$S/arms.txt"
cat >"$S/hasher.sh" <<'EOF'
#!/usr/bin/env bash
L="$1"; shift; O=""; while (( $# )); do case "$1" in --out) O="$2"; shift 2 ;; *) shift ;; esac; done
B="$(printf '== %s — T — HEAD stub\nandroid  MATCH\n' "$L")"; printf '%s\n\n' "$B"; [[ -z "$O" ]] || printf '%s\n\n' "$B" >>"$O"
EOF
CP="$W/tools/titan/fixtures/ab/wave55.code-paths.txt"
```
`repro-S1.sh`
```bash
source "$(dirname "$0")/repro-prelude.sh"
# a run named wave97-final that lives in ANOTHER tree's runs root (never captured in --root, no block in --root's hash record)
mkdir -p "$S/other/wave97-final/sections/css-text"
printf '{"wpt":{"results":{"t.html":{"browserRef":{"diffs":{"web-ref":{"ssim":0.1,"wptPass":false}}}}}}}\n' >"$S/other/wave97-final/sections/css-text/manifest.json"
TITAN_RUNS_ROOT="$S/other" AB_POLL_SEC=1 bash "$W/tools/titan/ab-arms.sh" "$S/arms.txt" --root "$R" --wave 97 --pool-dir "$S/pool" --code-paths "$CP" --hasher "$S/hasher.sh" --run >"$S/out.txt" 2>&1; echo "rc=$?"
grep -n 'against:\|RECORDS NOT\|records verified\|ALL ARMS' "$S/out.txt" | cut -c1-150
echo "runs under --root: $(ls "$R/tools/titan/runs" | tr '\n' ' ')"; cat "$R/tools/titan/results/wave97-gate/final/ab-drop-U.txt"
```
Got: `rc=0`, `against: wave97-final has not run yet (no run dir, no block)`, `records verified`, `runs under --root:
wave97-ab-drop-U` only, and `final/ab-drop-U.txt` = `flip P→f web P 0.9 → f 0.1 Δ-0.8 t.html` (the 0.1 is the other
tree's run). Expected: exit 7 / a refusal, as the frozen runner.

Frozen side by side (appendix `e2e.sh`): `bash e2e.sh <scratch> $W noagainst` → env unset: `frozen rc=7 shared rc=7`,
all five records SAME; `TITAN_RUNS_ROOT=<dir holding wave55-final>`: `frozen rc=7 shared rc=0`, both read-outs DIFF.
Second form, also reproduced: the against run only under `runs/` beside a COPY of the reader (no env) → shared rc=0.

### S2 (major) — `--pool-dir` is not the pool the default hasher reads; the NOTE line about it is stale

`ab-arms.sh` keeps the pool in a shell variable and calls `bash "$HASHER" …` without exporting it. The shared
`build-hash.sh` reads `${TITAN_DEVICE_POOL_DIR:-/tmp/titan-device-pool}` (build-hash.sh:115). With the pool named by
the flag (the convention of the lane's own self-test) the hasher reads the environment's pool, or the host-global
`/tmp/titan-device-pool` that CONTRACT §1 says nothing may read. The runner also prints `NOTE: the pool … is honoured by
this runner only; … the hasher read /tmp/titan-device-pool`, which is false for the shared hasher whenever the env var is
set. The self-test cannot see this: it stubs the hasher everywhere.

`repro-pool.sh` (same prelude):
```bash
source "$(dirname "$0")/repro-prelude.sh"
mkdir -p "$S/bin" "$S/poolQ"; printf '#!/usr/bin/env bash\necho "0123456789abcdef0123456789abcdef01234567  base.apk"\n' >"$S/bin/adb"; printf '#!/usr/bin/env bash\nexit 1\n' >"$S/bin/xcrun"; chmod +x "$S/bin/adb" "$S/bin/xcrun"
echo emulator-OF-ANOTHER-POOL >"$S/poolQ/provisioned-android"
# the pool is named by the FLAG ($S/pool); the environment names another one (it stands in for the default /tmp/titan-device-pool, which is not touched)
ADB="$S/bin/adb" XCRUN="$S/bin/xcrun" STUB_POOL="$S/pool" TITAN_DEVICE_POOL_DIR="$S/poolQ" AB_POLL_SEC=1 bash "$W/tools/titan/ab-arms.sh" "$S/arms.txt" --root "$R" --wave 97 --pool-dir "$S/pool" --code-paths "$CP" --ab-diff "$W/tools/titan/ab-diff.mjs" --run >"$S/out.txt" 2>&1; echo "rc=$? (7 expected here: wave97-final does not exist; the hash block is what matters)"
grep -n 'NOTE' "$S/out.txt" | cut -c1-80,140-260; echo "the named pool now holds: $(cat "$S/pool/provisioned-android")"
grep -n 'serial=' "$R/tools/titan/results/wave97-gate/build-hashes.txt" | cut -c1-90
```
Got: the named pool holds `emulator-OF-THE-NAMED-POOL`, the recorded block says
`android  serial=emulator-OF-ANOTHER-POOL …`. Expected: the hasher reads the pool the runner was given
(`TITAN_DEVICE_POOL_DIR="$POOL" bash "$HASHER" …`) and the NOTE names who really ignores it (gate-driver.sh,
provision-devices.sh).

### S3 (minor) — an interrupt leaves the in-arm hash block in an UNTRACKED record; the re-run then refuses

`on_signal` restores the tree but does not truncate the record the way `restore_tree` does. With a tracked record
`checkout -f` discards the hasher's in-arm append; with an untracked one (`--hashes` outside the tree, or a gitignored /
untracked gate dir as wave 56's is in CAMP) the block written on the arm branch stays. Inherited from the frozen runner,
but `--hashes` now makes it a supported path and the note advertises "an UNTRACKED record keeps no in-arm append".

`repro-interrupt.sh` (same prelude):
```bash
source "$(dirname "$0")/repro-prelude.sh"
mkdir -p "$S/rec"; printf '== opening\n\n' >"$S/rec/h.txt"; cp "$S/rec/h.txt" "$S/rec/h.before"
args=( "$S/arms.txt" --root "$R" --wave 97 --pool-dir "$S/pool" --code-paths "$CP" --hasher "$S/hasher.sh" --hashes "$S/rec/h.txt" --gate-dir "$S/rec/g" )
STUB_SLEEP=8 AB_POLL_SEC=1 bash "$W/tools/titan/ab-arms.sh" "${args[@]}" --run >"$S/out.txt" 2>&1 & P=$!; sleep 4; kill -TERM $P; wait $P; echo "rc=$?  tree: $(git -C "$R" symbolic-ref --short HEAD) [$(git -C "$R" status --porcelain)]"
cmp "$S/rec/h.txt" "$S/rec/h.before" && echo "record unchanged"; cat "$S/rec/h.txt"
sleep 6; rm -rf "$R/tools/titan/runs"
bash "$W/tools/titan/ab-arms.sh" "${args[@]}" --dry-run 2>&1 | sed -n '/^REFUSED/,$p' | cut -c1-150
```
Got: `rc=130`, tree back on main and clean, but the record differs from before (`== wave97-ab-drop-U (A/B arm …`
appended), and the next dry run: `REFUSED (1): arm drop-U: build-hashes.txt already has a '== wave97-ab-drop-U' block`.

### S4 (minor) — ab-diff behaviours inherited from the frozen copy that are wrong answers or stack traces, absent from FOLLOW-UPS

Identical in the frozen copy (so byte identity forbids a fix here), but the note does not list them:
```bash
W=/Users/dranak/Documents/Projects/Style-Converter/.claude/worktrees/shared-gate-toolkit
D=$(mktemp -d); mk() { mkdir -p "$D/$1/sections/s"; printf '%s' "$2" > "$D/$1/sections/s/manifest.json"; }
mk a '{"wpt":{"results":{"x|y.html":{"browserRef":{"diffs":{"web-ref":{"ssim":0.9,"wptPass":true}}}}}}}'
mk b '{"wpt":{"results":{"x|y.html":{"browserRef":{"diffs":{"web-ref":{"ssim":0.1,"wptPass":false}}}}}}}'
mkdir -p $D/empty/sections; mk bad '{not json'
cd $D && env -u TITAN_RUNS_ROOT node $W/tools/titan/ab-diff.mjs a b; echo "rc=$?"       # compared 0 cells, rc 0: the P→f flip of x|y.html is dropped (k.split('|'))
env -u TITAN_RUNS_ROOT node $W/tools/titan/ab-diff.mjs empty b; echo "rc=$?"            # sections= (empty), compared 0 cells, rc 0
env -u TITAN_RUNS_ROOT node $W/tools/titan/ab-diff.mjs bad b; echo "rc=$?"              # SyntaxError stack trace, rc 1 (not one of the documented 0 / 2)
```
ab-arms.sh's step 9 accepts any non-empty read-out with rc 0, so "compared 0 cells" passes as a verified record.

### S5 (minor) — `fixtures/ab/wave55.code-paths.txt` and two goldens.json keys are read by nothing

```bash
cd $W && grep -n 'wave55.code-paths\|codePaths\|differentialWave' tools/titan/ab-diff.test.mjs tools/titan/ab-arms.test.mjs tools/titan/ab-arms.selftest.sh tools/titan/ab-arms.sh tools/titan/ab-diff.mjs   # no hit
```
The differential writes its own seven lines (`ab-arms.selftest.sh:47`). CONTRACT §2 says the wave-55 golden passes the
fixture; as built, the fixture can drift from wave 55's list with every test green.

### S6 (minor) — the self-test passes `--live` (CONTRACT §2: "tests never pass --live"), not listed under DEVIATIONS

```bash
cd $W && grep -n -- '--live' tools/titan/ab-arms.selftest.sh   # line 360, check G6c
```
Harmless as written (a dry run in a `git init` repo that holds a copy of the runner), but it is the one place a test
lifts the tree guard, and the note does not declare it.

## Checks run (all executed)

1. Tests, local inputs: `# tests 21 · pass 21 · skipped 0`. `env -u TITAN_RUNS_ROOT -u TITAN_TREE_ROOT
   TITAN_PYTHON=/nonexistent`: `# tests 21 · pass 19 · skipped 2`. ab-arms file with no global git identity
   (`HOME=<tmp> GIT_CONFIG_GLOBAL=/dev/null GIT_CONFIG_NOSYSTEM=1`): 12 / 12.
2. GOLDENS rows 1, 3, 4 re-run with `cmp`: row 1 stderr IDENTICAL to the record (sha256 8cf0f8a7…, rc 2, stdout 0 B, with
   and without the env root); rows 3 and 4 shared == frozen (scratch mirror via `git archive`) == vendored (3110 B,
   3808 B). Rows 2 and 5 are the tests; row 5 re-run by hand (`AB_FROZEN=<copy> bash ab-arms.selftest.sh <scratch> … diff`):
   8 / 8. Frozen blob shas, note digests and line counts match.
3. Second inputs. ab-diff, shared vs frozen (stdout, stderr, rc): 22 argument sets EQUAL — wave54-final ↔ wave55-open,
   wave54-final ↔ wave55-final, wave35-webmap, wave56-open (ad hoc, not in any goldens.json), thresholds 0 / 0.01 / 0.05 /
   1e-3 / -1, platform subsets and bogus platforms, runs as absolute and relative paths, a trailing slash, missing
   exclude / include / both; 13 odd synthetic inputs EQUAL (non-ASCII and regex-special test names, a section without a
   manifest, numeric section names, one-sided cells, empty run, null results). The 6 differing sets are the note's declared
   usage errors (stack-trace paths aside for the two corrupt-manifest inputs). ab-arms, frozen runner + frozen ab-diff vs shared runner + shared ab-diff with REAL read-outs (the
   builder stubbed the read-out): two arms, normal → rc 0 / 0, 5 records SAME; three arms (never started, driver rc 1,
   a 3-commit chain) with a tracked and with a gitignored hash record → rc 1 / 1, 7 records SAME; against run absent →
   S1.
4. `grep -nE 'wave[0-9]{2}'`: comment lines only in ab-diff.mjs and ab-arms.sh. No baked run id, lane id or plan.
5. CLI through `$TMPDIR` symlinks (also a symlink to a symlink and a relative one): no args → exit 2 + usage for both
   tools; every value flag without its value → exit 2 (11 flags of ab-arms, 3 of ab-diff); `--exp`, `--wave`, both →
   exit 2; unknown run → `no run dir for <id>` exit 2 (the recorded line, by contract); bad `--wave`, missing arms file,
   missing root → exit 2 with the reason.
6. Write discipline: ab-diff from a copy leaves tool dir, run dirs and cwd byte-identical; ab-arms `--run` from a copy
   outside any repo with the real ab-diff.mjs and build-hash.sh (ADB / XCRUN stubs) writes only under `--root`
   (hash record, `final/`, runs) and the stage dir in `$TMPDIR`. wave5* status empty.
7. No `!!` line, no symlink under `fixtures/ab`, no `runs/wave<digits>-` code line in either test (also checked with
   wave 56's `literalRunReferences`: 0 hits).
8. Mutations on a COPY (fresh copy per mutation, W untouched): ab-diff 13 / 13 RED (>= to >, no rounding, include checked
   first, one-sided labels swapped, signed sort, --runs-root ignored, env ignored, platform filter dropped, threshold
   echoed raw, bare main guard, Δ sign, header sections from include, refusal exit 1); ab-arms 9 / 9 RED (tree guard
   removed, pool refusal removed, untracked-record truncate removed, default against changed, read-out threshold 0.003,
   AB_ROOT alias dropped, pool markers kept, no-args exit 0, code_dirty refusal dropped).
9. Unlike wave 55: arms file empty / BOM + CRLF / non-ASCII, regex and dash arm names, root not a repo, root a
   subdirectory, a linked worktree of the runner's repo as `--root` (refused, untouched), empty and comment-only
   code-paths, missing readers, a wave with no gate dir, `--hashes` / `--gate-dir` absolute outside the tree, every path
   relative to the caller's cwd, `AB_ROOT` vs `--root`, TMPDIR inside the tree, SIGTERM mid-arm (rc 130, restored; same as
   frozen) → clean exit 2 or correct, except S3.
10. Portability by reading plus `shellcheck -S warning` (ab-arms.sh clean): no `stat`, `readlink -f`, `sed -i`, no child
    `node --test`, no global git identity. Bash 5 / GNU userland were NOT run (none on this host).

## Read, not run (not findings)

- `ab-arms.sh --code-paths <file>` is not forwarded to the hasher (the contract's fixed call has no `--code-paths`), so
  the block's "+ uncommitted" line uses the file beside the hasher while the runner's checks use the flag.
- `--against` is used unescaped in `grep "^== $AGAINST corpus launch"`; inherited from the frozen runner.

## Appendix — `e2e.sh` (both runners, real read-outs, byte-identical repos)

```bash
#!/usr/bin/env bash
# skeptic harness: frozen ab-arms55.sh + frozen ab-diff vs shared ab-arms.sh + shared ab-diff, REAL read-outs, stub driver/hasher.
# usage: e2e.sh <scratch> <W> <scenario: normal|noagainst>
set -uo pipefail
S="$1"; W="$2"; SCN="${3:-normal}"
rm -rf "$S"; mkdir -p "$S/tmp"; S="$(cd "$S" && pwd -P)"; export TMPDIR="$S/tmp/"
case "$S/" in "$W"/*) echo "scratch inside W"; exit 2;; esac
unset AB_ROOT TITAN_DEVICE_POOL_DIR
export GIT_AUTHOR_DATE="2026-01-01T00:00:00Z" GIT_COMMITTER_DATE="2026-01-01T00:00:00Z"
cp "$W/tools/titan/results/wave55-gate/ab-arms55.sh" "$S/frozen-ab-arms55.sh"
make_repo() {
  local R="$1"; mkdir -p "$R"; git init -q -b main "$R"
  [[ "$(git -C "$R" rev-parse --show-toplevel)" == "$R" ]] || { echo "not own repo"; exit 2; }
  git -C "$R" config user.name sk; git -C "$R" config user.email sk@invalid; git -C "$R" config commit.gpgsign false
  mkdir -p "$R/tools/titan/results/wave55-gate" "$R/tools/titan/results/wave52-gate" "$R/src"
  printf 'tools/titan/runs/\n' >"$R/.gitignore"
  cat >"$R/tools/titan/gate-driver.sh" <<'EOF'
#!/usr/bin/env bash
DEFAULT_SECTIONS="CSS2 css-text css-text-decor"
RUN_ID="$1"; shift; PLAN=0; SECS=""
while (( $# )); do case "$1" in --sections) SECS="$2"; shift 2 ;; --plan) PLAN=1; shift ;; *) shift ;; esac; done
if (( PLAN )); then echo "run-id: $RUN_ID"; exit 0; fi
ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
A="$(cat "$ROOT/src/a.txt")"; B="$(cat "$ROOT/src/b.txt")"
for s in ${SECS//,/ }; do
  D="$ROOT/tools/titan/runs/$RUN_ID/sections/$s"; mkdir -p "$D"
  sa=0.9; pa=false; [[ "$A" == a1 ]] && { sa=0.99; pa=true; }
  sb=0.95; [[ "$B" == b1 ]] && sb=0.97
  printf '{"wpt":{"results":{"css/%s/t-a.html":{"browserRef":{"diffs":{"web-ref":{"ssim":%s,"wptPass":%s},"ios-ref":{"ssim":%s,"wptPass":%s},"android-ref":{"ssim":%s,"wptPass":true}}}},"css/%s/t-b.html":{"browserRef":{"diffs":{"web-ref":{"ssim":%s,"wptPass":true},"android-ref":{"ssim":%s,"wptPass":true}}}}}}}\n' "$s" "$sa" "$pa" "$sa" "$pa" "$sb" "$s" "$sb" "$sb" >"$D/manifest.json"
done
echo "[stub] ${SECS%%,*}: attempt 1 starting"; sleep 1; echo "[stub] OK"; exit 0
EOF
  chmod +x "$R/tools/titan/gate-driver.sh"
  printf 'kill_own_gradle_daemons() { echo stub; }\n' >"$R/tools/titan/own-processes.sh"
  cp "$W/tools/titan/score-gate.mjs" "$R/tools/titan/score-gate.mjs"
  cp "$W/tools/titan/results/wave52-gate/ab-diff.mjs" "$R/tools/titan/results/wave52-gate/ab-diff.mjs"
  printf '#!/usr/bin/env bash\nHERE="$(cd "$(dirname "$0")" && pwd)"; ROOT="$(cd "$HERE/../../../.." && pwd)"\n{ echo "== $1 — 2026-01-01T00:00:00Z — HEAD $(git -C "$ROOT" rev-parse --short HEAD)"; echo "android  MATCH (stub)"; echo "ios      MATCH (stub)"; echo; } | tee -a "$HERE/build-hashes.txt"\n' >"$R/tools/titan/results/wave55-gate/installed-build-hash.sh"
  printf '== wave55-open (opening)\n\n' >"$R/tools/titan/results/wave55-gate/build-hashes.txt"
  printf 'a0\n' >"$R/src/a.txt"; printf 'b0\n' >"$R/src/b.txt"
  git -C "$R" add -A; git -C "$R" commit -q -m base
  printf 'a1\n' >"$R/src/a.txt"; git -C "$R" commit -q -am U; U="$(git -C "$R" rev-parse --short HEAD)"
  printf 'b1\n' >"$R/src/b.txt"; git -C "$R" commit -q -am V; V="$(git -C "$R" rev-parse --short HEAD)"
  printf 'c\n' >"$R/src/c.txt"; git -C "$R" add -A; git -C "$R" commit -q -m head
  if [[ "$SCN" == normal ]]; then
    # the against run: the head tree's capture, plus its corpus-launch block (committed; results/ is not a code path)
    (cd "$R" && tools/titan/gate-driver.sh wave55-final --sections css-text,css-text-decor >/dev/null)
    printf '== wave55-final corpus launch (stub) — 2026-01-01T00:00:00Z — HEAD %s\nandroid  MATCH\nios      MATCH\n\n' "$(git -C "$R" rev-parse --short HEAD)" >>"$R/tools/titan/results/wave55-gate/build-hashes.txt"
    git -C "$R" commit -q -am block
  fi
  printf 'drop-U  css-text        web,ios   %s\ndrop-V  css-text-decor  android   %s\n' "$U" "$V" >"$S/arms.$(basename "$R").txt"
  mkdir -p "$S/pool-$(basename "$R")"; : >"$S/pool-$(basename "$R")/provisioned-android"
}
make_repo "$S/df"; make_repo "$S/ds"
echo "same HEAD: $(git -C "$S/df" rev-parse HEAD) $(git -C "$S/ds" rev-parse HEAD)"
( AB_ROOT="$S/df" TITAN_DEVICE_POOL_DIR="$S/pool-df" AB_POLL_SEC=1 AB_WAIT_MAX_SEC=20 bash "$S/frozen-ab-arms55.sh" "$S/arms.df.txt" --run >"$S/df.out" 2>&1 ); FRC=$?
( AB_POLL_SEC=1 AB_WAIT_MAX_SEC=20 bash "$W/tools/titan/ab-arms.sh" "$S/arms.ds.txt" --root "$S/ds" --wave 55 --pool-dir "$S/pool-ds" --code-paths "$W/tools/titan/fixtures/ab/wave55.code-paths.txt" \
    --hasher "$S/ds/tools/titan/results/wave55-gate/installed-build-hash.sh" ${EXTRA:-} --run >"$S/ds.out" 2>&1 ); SRC=$?
echo "frozen rc=$FRC  shared rc=$SRC"
for f in tools/titan/results/wave55-gate/build-hashes.txt tools/titan/results/wave55-gate/final/ab-drop-U.txt tools/titan/results/wave55-gate/final/ab-drop-V.txt tools/titan/results/wave55-gate/final/ab-drop-U.driver.txt tools/titan/results/wave55-gate/final/ab-drop-V.driver.txt; do
  if cmp -s "$S/df/$f" "$S/ds/$f"; then echo "  SAME $f"; else echo "  DIFF $f"; fi
done
echo "refs/status same: $( [[ "$(git -C "$S/df" for-each-ref; git -C "$S/df" rev-parse HEAD; git -C "$S/df" status --porcelain)" == "$(git -C "$S/ds" for-each-ref; git -C "$S/ds" rev-parse HEAD; git -C "$S/ds" status --porcelain)" ]] && echo yes || echo NO)"
```
