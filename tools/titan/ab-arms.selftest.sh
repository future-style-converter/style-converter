#!/usr/bin/env bash
# tools/titan/ab-arms.selftest.sh — the device-free self-test of ab-arms.sh (driven by ab-arms.test.mjs, one section per test).
#
# Why: ab-arms.sh switches branches, reverts commits and deletes pool markers; a defect there loses records (wave-54 L18) or
# reads a unit's Δ off the wrong tree. Every behaviour is therefore exercised for real, but ONLY in throwaway repositories
# made with `git init` inside <scratch> (never a worktree or clone of the enclosing repo; CONTRACT.md §1), with stubs for the
# gate driver and own-processes.sh (inside each repo, where the runner looks for them) and for the hasher and the read-out
# (passed by --hasher / --ab-diff). The wave is 97, a wave that does not exist (forward use; nothing is wave-55 specific).
# Provenance: ported from tools/titan/results/wave55-gate/ab-arms55.selftest.sh (git blob cd26ecfa6dc79f36f408e14f938bf64b2d2a53ba;
# T1-T6 and the mutants M-L18, M-per-arm, M-dry, M-onebyone, M-abdiff), ab-arms55.revert-check-proof.sh (blob 69cb409f…; R1-R6)
# and ab-arms55.against-proof.sh (P1-P5, AB2-AB4, rewritten on synthetic blocks in a git-init repo instead of a worktree of
# the real tree). Dropped: the old T7 (it hashed the ENCLOSING repo's refs / stash and listed the real /tmp/titan-device-pool,
# which CONTRACT.md §2 forbids a self-test to assert on). New: section guard (no default tree, the --live guard, the explicit
# pool for --run, the readers beside the runner, --code-paths, --gate-dir / --hashes) and section diff (a DIFFERENTIAL against
# the frozen ab-arms55.sh run on byte-identical repos).
#
# Usage: AB_CODE_PATHS=<pathspec file> bash ab-arms.selftest.sh <scratch-dir> <runner> <section…>
#   sections: run mL18 mperarm dry refuse fail revert against guard diff
#   AB_CODE_PATHS (required): the --code-paths file every run passes — the driver gives fixtures/ab/wave55.code-paths.txt,
#     so a drift of that fixture turns this red (section diff compares it with the frozen runner's embedded list).
#   diff also needs AB_FROZEN=<copy of ab-arms55.sh> and AB_DIFF_WAVE=<the frozen runner's wave> (goldens.json abArms).
# Writes only under <scratch> (refused when it is inside the repository holding this file); the transcript goes to stdout.
# Exit: the number of checks that were NOT as required (0 = all as required); 2 on a usage error.
set -uo pipefail
# The locale is pinned (verify3 S1): checks read program text (git's own error line folded into a refusal), and a git built
# with translations answers in the session's language. T5b3b separately runs the runner under a French locale to pin the
# RUNNER's own pin (its git calls carry LC_ALL=C).
export LC_ALL=C
unset CDPATH   # the same reason as in the runner: a relative `cd` would print, and "$(cd … && pwd -P)" below would be two lines
HERE="$(cd "$(dirname "$0")" && pwd -P)"
[[ $# -ge 3 ]] || { echo "usage: ab-arms.selftest.sh <scratch-dir> <runner> <section…>" >&2; exit 2; }
mkdir -p "$1" || exit 2; S="$(cd "$1" && pwd -P)"; RUNNER="$(cd "$(dirname "$2")" && pwd -P)/$(basename "$2")"; shift 2
# The enclosing repository (when there is one): the scratch dir and every repo made below must be outside it.
SH="$(git --no-optional-locks -C "$HERE" rev-parse --show-toplevel 2>/dev/null || (cd "$HERE/../.." && pwd -P))"
case "$S/" in "$SH"/*) echo "refusing: the scratch dir $S is inside $SH"; exit 2 ;; esac
[[ -f "$RUNNER" ]] || { echo "refusing: no runner $RUNNER"; exit 2; }
mkdir -p "$S/tmp" "$S/stubs" "$S/mut"; export TMPDIR="$S/tmp/"
unset AB_ROOT TITAN_DEVICE_POOL_DIR
WN=97; PFX="wave$WN-ab-"; GREL="tools/titan/results/wave$WN-gate"
echo "# ab-arms.selftest — runner $RUNNER; sections: $*"
FAILS=0
ok() { echo "  as required  $*"; }
# A failing check prints what the LATEST runner()/runner_e() call captured (cross/contract-audit S1: P6 once failed with
# nothing to read but its own label). Lines are prefixed so none can look like a check line to the driver's count.
LAST_OUT=""; LAST_ERR=""
dump_last() { local f; for f in "$LAST_OUT" "$LAST_ERR"; do [[ -n "$f" && -f "$f" ]] || continue
  echo "     | $(basename "$f") of the latest runner call ($(wc -c <"$f" | tr -d ' ') bytes):"; sed 's/^/     | /' "$f"; done; }
bad() { echo "  !! NOT as required  $*"; FAILS=$((FAILS + 1)); dump_last; }
check() { local label="$1"; shift; if "$@"; then ok "$label"; else bad "$label"; fi; }
repo_state() { local r="$1"; { git -C "$r" for-each-ref --format='%(refname) %(objectname)'; git -C "$r" rev-parse HEAD; git -C "$r" symbolic-ref -q HEAD;
  ( cd "$r" && find . -path ./.git -prune -o -type f -print | LC_ALL=C sort | while IFS= read -r f; do shasum -a 1 "$f"; done ); } | shasum -a 1 | cut -d' ' -f1; }
# mutate <src> <dst> <old> <new> [<old> <new>…] — exact-string replacement; each <old> must occur exactly once (node, not python:
# the self-test needs nothing CI lacks).
mutate() { node -e '
  const fs = require("fs"); const [src, dst, ...pairs] = process.argv.slice(1); let s = fs.readFileSync(src, "utf8");
  for (let i = 0; i < pairs.length; i += 2) { if (s.split(pairs[i]).length !== 2) { console.error("mutation anchor not found once: " + pairs[i]); process.exit(3); } s = s.replace(pairs[i], () => pairs[i + 1]); }
  fs.writeFileSync(dst, s);' "$@"; }

# The code pathspec the tests pass: the vendored fixture (wave 55's seven lines; the runner itself embeds none).
[[ -n "${AB_CODE_PATHS:-}" && -f "$AB_CODE_PATHS" ]] || { echo "refusing: AB_CODE_PATHS=<pathspec file> is required (got '${AB_CODE_PATHS:-}')"; exit 2; }
cp "$AB_CODE_PATHS" "$S/code-paths.txt"
printf '# a pathspec without runtimes (P2b: the file, not an embedded list, decides)\nsrc\n' >"$S/code-paths.src.txt"
# The hasher stub (the build-hash.sh interface: <label> --out <file> --root <dir>): appends its block to --out AND prints it.
cat >"$S/stubs/build-hash.sh" <<'EOF'
#!/usr/bin/env bash
L="$1"; shift; O=""; R=""; C="<none>"
while (( $# )); do case "$1" in --out) O="$2"; shift 2 ;; --root) R="$2"; shift 2 ;; --code-paths) C="$2"; shift 2 ;; *) shift ;; esac; done
[[ -z "${STUB_HASH_CP_NOTE:-}" ]] || echo "$C" >>"$STUB_HASH_CP_NOTE"   # which pathspec file the hasher was given (m8)
B="$(printf '== %s — %s — HEAD %s\nandroid  MATCH (stub)\nios      MATCH (stub)\n' "$L" "$(date -u +%Y-%m-%dT%H:%M:%SZ)" "$(git -C "$R" rev-parse --short HEAD)")"
[[ -z "${STUB_HASH_POOL_NOTE:-}" ]] || echo "${TITAN_DEVICE_POOL_DIR:-<unset>}" >>"$STUB_HASH_POOL_NOTE"   # which pool the hasher was given
printf '%s\n\n' "$B"; [[ -z "$O" ]] || printf '%s\n\n' "$B" >>"$O"
EOF
# The read-out stub: one line naming what it was asked; fails for the arm named by STUB_ABDIFF_FAIL; notes its --runs-root.
cat >"$S/stubs/ab-diff.mjs" <<'EOF'
import fs from 'node:fs';
const a = process.argv.slice(2); const v = f => (a.includes(f) ? a[a.indexOf(f) + 1] : '-');
if ((process.env.STUB_ABDIFF_FAIL ?? '') && a[0].endsWith(process.env.STUB_ABDIFF_FAIL)) { console.error(`no run dir for ${a[0]}`); process.exit(2); }
if (process.env.STUB_ABDIFF_NOTE) fs.appendFileSync(process.env.STUB_ABDIFF_NOTE, `${a[0]} ${v('--runs-root')}\n`);
console.log(`A/B  exclude=${a[0]}  include=${a[1]}  (stub ab-diff) --threshold ${v('--threshold')} --platforms ${v('--platforms')}`);
console.log(`compared ${(process.env.STUB_ABDIFF_ZERO ?? '') && a[0].endsWith(process.env.STUB_ABDIFF_ZERO) ? 0 : 1} cells: 0 differ (stub)`);
for (let i = 0; i < Number(process.env.STUB_ABDIFF_LINES ?? 0); i++) console.log(`mover t${i}.html web 0.9000 → 0.8000 (stub filler)`);   // T6i
EOF

make_repo() {   # <dir> [<wave>] → a fresh repo with the in-tree stubs; sets U V HEADSHA; writes $S/arms.<name>.txt
  local R="$1" w="${2:-$WN}"; rm -rf "$R"; mkdir -p "$R"
  case "$R/" in "$SH"/*) echo "refusing: $R is inside $SH"; exit 2 ;; esac
  git init -q -b main "$R"
  # Before the first commit (the first call that writes history): the repo is the scratch one, outside the enclosing tree.
  [[ "$(git -C "$R" rev-parse --show-toplevel)" == "$R" ]] || { echo "refusing: $R is not its own repository"; exit 2; }
  git -C "$R" config user.name ab-selftest; git -C "$R" config user.email ab-selftest@invalid; git -C "$R" config commit.gpgsign false
  # No repack behind a test (cross/contract-audit S1, root cause measured): git's post-commit auto maintenance (Apple Git
  # 2.54 packed ~7% of these small repos, detached, in the background; Homebrew 2.51 none) left P6's "deleted" tree object
  # readable from a pack. Off for every scratch repo; P6a checks the object is really gone before the runner runs.
  git -C "$R" config gc.auto 0; git -C "$R" config maintenance.auto false; git -C "$R" config gc.autoDetach false
  mkdir -p "$R/tools/titan/results/wave$w-gate" "$R/src"
  printf 'tools/titan/runs/\n' >"$R/.gitignore"
  cat >"$R/tools/titan/gate-driver.sh" <<'EOF'
#!/usr/bin/env bash
# STUB gate driver: the arm protocol only (an attempt-1 line while "devices are up", an OK, an rc).
DEFAULT_SECTIONS="CSS2 css-text css-text-decor"
RUN_ID="$1"; shift; PLAN=0; SECS=""
while (( $# )); do case "$1" in --sections) SECS="$2"; shift 2 ;; --plan) PLAN=1; shift ;; *) shift ;; esac; done
if (( PLAN )); then echo "run-id: $RUN_ID"; echo "sections: ${SECS//,/ }"; exit 0; fi
ROOT="$(cd "$(dirname "$0")/../.." && pwd)"; D="$ROOT/tools/titan/runs/$RUN_ID"; mkdir -p "$D"
{ git -C "$ROOT" rev-parse --abbrev-ref HEAD; cat "$ROOT/src/a.txt" "$ROOT/src/b.txt"; } >"$D/tree.txt"   # which tree the arm ran on
mkdir -p "$D/sections/${SECS%%,*}"   # one scored cell per platform, for the sections that use the real read-out
printf '{"wpt":{"results":{"t.html":{"browserRef":{"diffs":{"web-ref":{"ssim":0.9,"wptPass":true},"ios-ref":{"ssim":0.9,"wptPass":true},"android-ref":{"ssim":0.9,"wptPass":true}}}}}}}\n' >"$D/sections/${SECS%%,*}/manifest.json"
echo "[stub] provision"
[[ "$RUN_ID" == *"${STUB_NO_START:-__none__}" ]] && { echo "[stub] provision wedged"; exit 1; }
[[ "$RUN_ID" == *"${STUB_NO_START_RC0:-__none__}" ]] && { echo "[stub] provision skipped, driver exits 0"; exit 0; }
echo "[stub] ${SECS%%,*}: attempt 1 starting"
[[ "$RUN_ID" == *"${STUB_CORRUPT_INDEX:-__none__}" ]] && printf 'garbage' >"$ROOT/.git/index"   # T6h: git reads fail mid-arm
sleep "${STUB_SLEEP:-1}"
[[ "$RUN_ID" == *"${STUB_FAIL_ARM:-__none__}" ]] && { echo "[stub] ${SECS%%,*}: FAILED(rc=1)"; exit 1; }
echo "[stub] ${SECS%%,*}: OK"; exit 0
EOF
  chmod +x "$R/tools/titan/gate-driver.sh"
  printf 'kill_own_gradle_daemons() { echo "stub: no gradle daemon of this checkout"; }\n' >"$R/tools/titan/own-processes.sh"
  # T6g: sourced by --run after the preconditions and before the first arm — corrupt the index there (opt-in)
  printf '[ -z "${STUB_CORRUPT_INDEX_EARLY:-}" ] || printf garbage >"$PROJECT_ROOT/.git/index"\n' >>"$R/tools/titan/own-processes.sh"
  printf '== wave%s-open (stub opening block)\nandroid  MATCH\nios      MATCH\n\n' "$w" >"$R/tools/titan/results/wave$w-gate/build-hashes.txt"
  printf 'a0\n' >"$R/src/a.txt"; printf 'b0\n' >"$R/src/b.txt"
  git -C "$R" add -A; git -C "$R" commit -q -m base
  printf 'a1\n' >"$R/src/a.txt"; git -C "$R" commit -q -am "U: a0 -> a1"; U="$(git -C "$R" rev-parse --short HEAD)"
  printf 'b1\n' >"$R/src/b.txt"; git -C "$R" commit -q -am "V: b0 -> b1"; V="$(git -C "$R" rev-parse --short HEAD)"
  printf 'c\n' >"$R/src/c.txt"; git -C "$R" add src/c.txt; git -C "$R" commit -q -m head; HEADSHA="$(git -C "$R" rev-parse HEAD)"
  printf '# arm  sections  platforms  shas (child first)\ndrop-U  css-text        web,ios   %s\ndrop-V  css-text-decor  android   %s   # second arm\n' "$U" "$V" >"$S/arms.$(basename "$R").txt"
}
hashes() { printf '%s' "$1/$GREL/build-hashes.txt"; }
blocks() { grep -c "^== $PFX$2 " "$(hashes "$1")"; }
runner() {   # <runner> <repo> <pool> <args…>  → output in $S/<repo>.out, rc in $RRC (stubs for the two readers, wave 97)
  local rn="$1" R="$2" P="$3"; shift 3; LAST_OUT="$S/$(basename "$R").out"; LAST_ERR=""
  AB_POLL_SEC=1 AB_WAIT_MAX_SEC=20 bash "$rn" "$S/arms.$(basename "$R").txt" --root "$R" --wave "$WN" --pool-dir "$P" \
    --code-paths "$S/code-paths.txt" --hasher "$S/stubs/build-hash.sh" --ab-diff "$S/stubs/ab-diff.mjs" "$@" >"$S/$(basename "$R").out" 2>&1; RRC=$?
}
runner_e() {   # as runner, with stderr kept apart in $S/<repo>.err (the one-line rule for a failed git read)
  local rn="$1" R="$2" P="$3"; shift 3; LAST_OUT="$S/$(basename "$R").out"; LAST_ERR="$S/$(basename "$R").err"
  AB_POLL_SEC=1 AB_WAIT_MAX_SEC=20 bash "$rn" "$S/arms.$(basename "$R").txt" --root "$R" --wave "$WN" --pool-dir "$P" \
    --code-paths "${CP_OVERRIDE:-$S/code-paths.txt}" --hasher "$S/stubs/build-hash.sh" --ab-diff "$S/stubs/ab-diff.mjs" "$@" >"$S/$(basename "$R").out" 2>"$S/$(basename "$R").err"; RRC=$?
}
errlines() { wc -l <"$S/$1.err" | tr -d ' '; }
pool() { rm -rf "$1"; mkdir -p "$1"; echo emulator-stub >"$1/provisioned-android"; echo SIM-STUB >"$1/provisioned-ios"; }
t1_checks() {   # <repo> <pool> <rc> → prints the number of failed T1 checks (reused to show each mutant RED)
  local R="$1" P="$2" rc="$3" f=0 G="$1/$GREL"
  [[ "$rc" == 0 ]] || f=$((f + 1))
  [[ "$(git -C "$R" rev-parse HEAD)" == "$HEADSHA" && "$(git -C "$R" symbolic-ref --short HEAD)" == main ]] || f=$((f + 1))
  [[ "$(git -C "$R" for-each-ref refs/heads --format='%(refname:short)')" == main ]] || f=$((f + 1))
  for a in drop-U drop-V; do
    [[ "$(blocks "$R" "$a")" == 1 ]] || f=$((f + 1))
    [[ -s "$G/final/ab-$a.txt" && -s "$G/final/ab-$a.driver.txt" ]] || f=$((f + 1))
  done
  [[ "$(grep -c '^== ' "$G/build-hashes.txt")" == 3 ]] || f=$((f + 1))             # the opening block + one per arm, nothing more
  [[ ! -e "$P/provisioned-android" && ! -e "$P/provisioned-ios" ]] || f=$((f + 1))
  echo "$f"
}

sec_run() {   # T1: --run, two arms; every record exactly once, written after the last verified restore
  echo; echo "## run — T1. --run, two arms (drop-U, drop-V)"
  make_repo "$S/r1"; pool "$S/pool1"; STUB_ABDIFF_NOTE="$S/abdiff-note.txt" runner "$RUNNER" "$S/r1" "$S/pool1" --run
  local G1="$S/r1/$GREL" a
  check "T1 exit 0 (got $RRC)" test "$RRC" = 0
  check "T1 HEAD restored: main at the head commit" test "$(git -C "$S/r1" rev-parse HEAD)-$(git -C "$S/r1" symbolic-ref --short HEAD)" = "$HEADSHA-main"
  check "T1 the arm branches are gone (refs/heads = main)" test "$(git -C "$S/r1" for-each-ref refs/heads --format='%(refname:short)')" = main
  for a in drop-U drop-V; do
    check "T1 '== $PFX$a' block exactly once in build-hashes.txt ($(blocks "$S/r1" $a))" test "$(blocks "$S/r1" $a)" = 1
    check "T1 final/ab-$a.txt and final/ab-$a.driver.txt written" test -s "$G1/final/ab-$a.txt" -a -s "$G1/final/ab-$a.driver.txt"
  done
  check "T1 build-hashes.txt = the opening block + exactly one block per arm ($(grep -c '^== ' "$G1/build-hashes.txt") '== ' lines)" test "$(grep -c '^== ' "$G1/build-hashes.txt")" = 3
  check "T1 drop-U's driver ran on the U-reverted tree (branch ${PFX}drop-U, a0, b1)" test "$(tr '\n' ' ' <"$S/r1/tools/titan/runs/${PFX}drop-U/tree.txt")" = "${PFX}drop-U a0 b1 "
  check "T1 drop-V's driver ran on the V-reverted tree (branch ${PFX}drop-V, a1, b0)" test "$(tr '\n' ' ' <"$S/r1/tools/titan/runs/${PFX}drop-V/tree.txt")" = "${PFX}drop-V a1 b0 "
  check "T1 each hash block was read on its arm tree through --root (HEAD in the block != the head commit)" bash -c "! grep -q 'HEAD $(git -C "$S/r1" rev-parse --short HEAD)\$' '$G1/build-hashes.txt'"
  check "T1 the block label names the wave, the arm and the include run" grep -q "^== ${PFX}drop-U (A/B arm of wave$WN: drop-U = .*; read against wave$WN-final) — " "$G1/build-hashes.txt"
  check "T1 the read-out was asked for arm vs wave$WN-final at 0.002 on the arm's platforms" grep -qx "A/B  exclude=${PFX}drop-V  include=wave$WN-final  (stub ab-diff) --threshold 0.002 --platforms android" "$G1/final/ab-drop-V.txt"
  check "T1 the read-out was pointed at --root's runs dir" test "$(sort "$S/abdiff-note.txt" | tr '\n' ' ')" = "${PFX}drop-U $S/r1/tools/titan/runs ${PFX}drop-V $S/r1/tools/titan/runs "
  check "T1 the stub pool's provisioned-* markers removed" test ! -e "$S/pool1/provisioned-android" -a ! -e "$S/pool1/provisioned-ios"
  check "T1 the only tracked change is build-hashes.txt (the records await the orchestrator's commit)" test "$(git -C "$S/r1" status --porcelain --untracked-files=no)" = " M $GREL/build-hashes.txt"
  check "T1 the records were written after the last restore (runner log order)" bash -c "awk '/tree restored/{r=NR} /read-out \\(/{if(!w)w=NR} END{exit !(w>r && r>0)}' '$S/r1.out'"
  check "T1 the reusable T1 check set reads 0 failures on the real runner" test "$(t1_checks "$S/r1" "$S/pool1" "$RRC")" = 0
}

sec_mL18() {   # T2: the wave-54 order must turn T1 red
  echo; echo "## mL18 — T2. M-L18: the wave-54 order (records on the arm branch, then git checkout -f)"
  mutate "$RUNNER" "$S/mut/M-L18.sh" \
    '  restore_tree "$i"                                              # STEP-RESTORE' '  write_records; restore_tree "$i"   # MUTATION M-L18: records on the arm branch, before the restore' \
    'write_records                                                    # STEP-RECORDS' ':   # MUTATION M-L18: no records after the loop' || { bad "T2 the M-L18 anchors are not in the runner"; return; }
  make_repo "$S/r2"; pool "$S/pool2"; runner "$S/mut/M-L18.sh" "$S/r2" "$S/pool2" --run
  local n; n="$(t1_checks "$S/r2" "$S/pool2" "$RRC")"
  check "T2 M-L18 is RED: $n T1 check(s) fail (exit $RRC; drop-U blocks $(blocks "$S/r2" drop-U), drop-V blocks $(blocks "$S/r2" drop-V))" test "$n" -gt 0 -a "$(blocks "$S/r2" drop-U)" = 0
  check "T2 … and the read-outs survived (untracked), exactly as in wave 54" test -s "$S/r2/$GREL/final/ab-drop-U.txt"
}

sec_mperarm() {   # T3: records after EACH restore must turn T1 red
  echo; echo "## mperarm — T3. M-per-arm: the records after EACH restore, two arms"
  mutate "$RUNNER" "$S/mut/M-per-arm.sh" \
    '  restore_tree "$i"                                              # STEP-RESTORE' '  restore_tree "$i"; write_records   # MUTATION M-per-arm' \
    'write_records                                                    # STEP-RECORDS' ':   # MUTATION M-per-arm' || { bad "T3 the M-per-arm anchors are not in the runner"; return; }
  make_repo "$S/r3"; pool "$S/pool3"; runner "$S/mut/M-per-arm.sh" "$S/r3" "$S/pool3" --run
  local n; n="$(t1_checks "$S/r3" "$S/pool3" "$RRC")"
  check "T3 M-per-arm is RED: $n T1 check(s) fail (exit $RRC; $(grep -m1 -E 'not at|RESTORE NOT VERIFIED' "$S/r3.out" | cut -c1-110))" test "$n" -gt 0 -a "$RRC" != 0
}

sec_dry() {   # T4: the dry run writes nothing; M-dry shows the identity check has teeth
  echo; echo "## dry — T4. default mode and --dry-run leave refs and files byte-identical; M-dry turns that red"
  make_repo "$S/r4"; pool "$S/pool4"; local before; before="$(repo_state "$S/r4")"
  runner "$RUNNER" "$S/r4" "$S/pool4"; local rc_default=$RRC
  check "T4 no mode flag = the dry run: exit 0, 'DRY RUN OK', refs + files identical" test "$rc_default-$(grep -c 'DRY RUN OK' "$S/r4.out")-$(repo_state "$S/r4")" = "0-1-$before"
  runner "$RUNNER" "$S/r4" "$S/pool4" --dry-run
  check "T4 --dry-run: exit 0, refs + files identical, the pool markers untouched" test "$RRC-$(repo_state "$S/r4")-$(ls "$S/pool4" | tr '\n' ,)" = "0-$before-provisioned-android,provisioned-ios,"
  check "T4 the dry run printed the driver's own --plan for both arms" test "$(grep -c "driver --plan | run-id: ${PFX}drop-" "$S/r4.out")" = 2
  check "T4 the dry run names the derived records (gate dir from --wave)" grep -q ">> $GREL/build-hashes.txt, $GREL/final/ab-drop-U.driver.txt" "$S/r4.out"
  check "T4 the dry run left no revert-check export behind" test -z "$(ls "$S/tmp" | grep '^ab-arms-rc' || true)"
  mutate "$RUNNER" "$S/mut/M-dry.sh" '    --dry-run) MODE=dry; shift ;;' '    --dry-run) MODE=run; shift ;;   # MUTATION M-dry' 'MODE=dry; ROOT_ARG=' 'MODE=run; ROOT_ARG=' || { bad "T4 the M-dry anchors are not in the runner"; return; }
  runner "$S/mut/M-dry.sh" "$S/r4" "$S/pool4" --dry-run
  check "T4 M-dry is RED: the identity check sees the changed refs/files (exit $RRC)" test "$(repo_state "$S/r4")" != "$before"
}

refusal() {   # <label> <wanted text> [runner args…] — exit 2, the text listed, the repo untouched
  local label="$1" want="$2"; shift 2; local st; st="$(repo_state "$S/r5")"
  runner "$RUNNER" "$S/r5" "$S/pool5" "$@"
  check "$label — exit $RRC, '$(grep -m1 -F -- "$want" "$S/r5.out" | sed 's/^ *- //' | cut -c1-90)'" test "$RRC" = 2 -a "$(grep -c -F -- "$want" "$S/r5.out")" -ge 1 -a "$(repo_state "$S/r5")" = "$st"
}
sec_refuse() {   # T5: every refusal exits 2 with nothing touched; the cumulative revert check; M-onebyone
  echo; echo "## refuse — T5. refusals: exit 2 and nothing touched"
  make_repo "$S/r5"; pool "$S/pool5"
  printf 'dirty\n' >>"$S/r5/src/c.txt"
  refusal "T5a tracked change, --run" "tracked changes in the tree" --run
  git -C "$S/r5" checkout -q -- src/c.txt
  printf 'untracked\n' >"$S/r5/untracked.txt"
  runner "$RUNNER" "$S/r5" "$S/pool5" --dry-run
  check "T5b an UNTRACKED file outside the code paths does not block — exit $RRC" test "$RRC" = 0
  rm -f "$S/r5/untracked.txt"
  mkdir -p "$S/r5/runtimes"; printf 'stray\n' >"$S/r5/runtimes/StrayLaneFile.kt"
  refusal "T5b2 an UNTRACKED file under a code path (runtimes/) refuses — a device run would build it" "code differs from HEAD" --run
  # T5b3 (verify2 P1): the same tree, a --code-paths file with ONE mistyped magic word. git status dies; its empty stdout was
  # read as "clean" (DRY RUN OK, exit 0). Now: exit 2, one stderr line with git's reason, nothing written.
  sed 's/:(exclude)\*\.md/:(exlude)*.md/' "$S/code-paths.txt" >"$S/code-paths.typo.txt"
  local st5; st5="$(repo_state "$S/r5")"
  CP_OVERRIDE="$S/code-paths.typo.txt" runner_e "$RUNNER" "$S/r5" "$S/pool5" --dry-run
  check "T5b3 a mistyped pathspec magic word in --code-paths over untracked code: exit $RRC (want 2), $(errlines r5) stderr line ('$(cut -c1-60 "$S/r5.err")…'), no DRY RUN OK, repo untouched" \
    test "$RRC-$(errlines r5)-$(grep -c '^ab-arms.sh: REFUSED — git status failed (rc 128) .*Invalid pathspec magic' "$S/r5.err")-$(grep -c 'DRY RUN OK' "$S/r5.out")-$(repo_state "$S/r5")" = "2-1-1-0-$st5"
  # T5b3b (verify3 S1): the same refusal with the caller in a French locale. A git with catalogs (Homebrew's) answers in
  # French unless the runner pins LC_ALL=C on its git calls; where git has no catalog this check cannot fail (CI).
  # The locale must be INSTALLED: where it is not (ubuntu-latest carries C / C.UTF-8 / POSIX only), bash itself prints
  # "setlocale: LC_ALL: cannot change locale" on stderr at every assignment, which is the machine's noise and not the
  # runner's line — and a git that cannot switch locale cannot translate either, so there is nothing to pin. The check
  # is then reported as NOT RUN, by name, never as passed.
  if locale -a 2>/dev/null | grep -qiE '^fr_FR\.utf-?8$'; then
    LC_ALL=fr_FR.UTF-8 LANG=fr_FR.UTF-8 LC_MESSAGES=fr_FR.UTF-8 CP_OVERRIDE="$S/code-paths.typo.txt" runner_e "$RUNNER" "$S/r5" "$S/pool5" --dry-run
    check "T5b3b … under LC_ALL=fr_FR.UTF-8: exit $RRC, the folded git line is still git's untranslated text ('$(cut -c1-60 "$S/r5.err")…')" \
      test "$RRC-$(errlines r5)-$(grep -c '^ab-arms.sh: REFUSED — git status failed (rc 128) .*Invalid pathspec magic' "$S/r5.err")-$(repo_state "$S/r5")" = "2-1-1-$st5"
  else
    ok "T5b3b NOT RUN — the locale fr_FR.UTF-8 is not installed on this machine (locale -a), so no translated git message can exist here"
  fi
  rm -rf "$S/r5/runtimes"
  git -C "$S/r5" checkout -q --detach
  refusal "T5c detached HEAD, --run" "detached HEAD" --run
  git -C "$S/r5" checkout -q main
  cp "$S/arms.r5.txt" "$S/arms.r5.keep"
  git -C "$S/r5" checkout -q -b side "$U"; printf 'side\n' >"$S/r5/src/side.txt"; git -C "$S/r5" add src/side.txt; git -C "$S/r5" commit -q -m side; local SIDE; SIDE="$(git -C "$S/r5" rev-parse --short HEAD)"; git -C "$S/r5" checkout -q main
  printf 'drop-S css-text web %s\n' "$SIDE" >"$S/arms.r5.txt";            refusal "T5d a sha that is not an ancestor of HEAD" "is not an ancestor of HEAD" --run
  printf 'drop-UV css-text web %s %s\n' "$U" "$V" >"$S/arms.r5.txt";      refusal "T5e shas parent first (must be child first)" "list the shas child first" --run
  printf 'drop-U css-text web %s\ndrop-U css-text web %s\n' "$U" "$V" >"$S/arms.r5.txt"; refusal "T5f a duplicate arm name" "duplicate arm name" --run
  printf 'drop-U css-nope web %s\n' "$U" >"$S/arms.r5.txt";               refusal "T5g a section the driver does not know" "is not one of gate-driver.sh's corpus sections" --run
  printf 'drop-U css-text mac %s\n' "$U" >"$S/arms.r5.txt";               refusal "T5h a platform that is not web / ios / android" "is not web / ios / android" --run
  printf 'drop-U css-text web\n' >"$S/arms.r5.txt";                       refusal "T5h2 an arm line without shas" "needs <sections,> <platforms,> <sha…>" --run
  printf '# only a comment\n\n' >"$S/arms.r5.txt";                        refusal "T5h3 an arms file with no arm" "no arm in" --run
  mkdir -p "$S/r5/tools/titan/runs/${PFX}drop-U"; cp "$S/arms.r5.keep" "$S/arms.r5.txt"
  refusal "T5i the arm's run dir already exists (never overwrite a capture)" "already exists (never overwrite" --run
  rm -rf "$S/r5/tools/titan/runs/${PFX}drop-U"
  mkdir -p "$S/r5/$GREL/final"; : >"$S/r5/$GREL/final/ab-drop-U.txt"
  refusal "T5i2 the arm's read-out already exists" "final/ab-drop-U.txt already exists" --run
  rm -rf "$S/r5/$GREL/final"
  printf 'a2\n' >"$S/r5/src/a.txt"; git -C "$S/r5" commit -q -am "W: a1 -> a2"
  printf 'drop-U css-text web %s\n' "$U" >"$S/arms.r5.txt";               refusal "T5j a revert that does not apply to HEAD (W rewrote U's line)" "does not apply to" --run
  git -C "$S/r5" branch -q "${PFX}drop-U"; refusal "T5k a branch with the arm's run name already exists" "already exists (checkout -B would reset it)" --run
  git -C "$S/r5" branch -q -D "${PFX}drop-U"
  local W N B; W="$(git -C "$S/r5" rev-parse --short HEAD)"
  printf 'drop-UW css-text web %s %s\n' "$W" "$U" >"$S/arms.r5.txt"; runner "$RUNNER" "$S/r5" "$S/pool5" --dry-run
  check "T5l 'drop-UW W U' (child first; W rewrites U's line; not a chain) dry-runs exit 0 — $(grep -m1 'revert check' "$S/r5.out" | sed 's/^ *//' | cut -c1-90)" test "$RRC" = 0
  printf 'n0\n' >"$S/r5/src/n.txt"; git -C "$S/r5" add src/n.txt; git -C "$S/r5" commit -q -m "N: creates n.txt"; N="$(git -C "$S/r5" rev-parse --short HEAD)"
  printf 'y\n' >"$S/r5/src/y.txt"; git -C "$S/r5" add src/y.txt; git -C "$S/r5" commit -q -m "Y: unrelated"
  printf 'n1\n' >>"$S/r5/src/n.txt"; git -C "$S/r5" commit -q -am "B: extends n.txt"; B="$(git -C "$S/r5" rev-parse --short HEAD)"
  printf 'drop-NB css-text web %s %s\n' "$B" "$N" >"$S/arms.r5.txt"; runner "$RUNNER" "$S/r5" "$S/pool5" --dry-run
  check "T5m 'drop-NB B N' (N creates n.txt, B extends it; not a chain) dry-runs exit 0" test "$RRC" = 0
  mutate "$RUNNER" "$S/mut/M-onebyone.sh" $'    local X f c\n' $'    for c in "${s[@]}"; do gitr diff --binary "$c^" "$c" | gitr apply -R --check 2>&1 || return 1; done; return 0   # MUTATION M-onebyone (round 1)\n    local X f c\n' || { bad "T5 the M-onebyone anchor is not in the runner"; return; }
  runner "$S/mut/M-onebyone.sh" "$S/r5" "$S/pool5" --dry-run
  check "T5m M-onebyone is RED on 'drop-NB B N' (each reverse alone: N's deletion does not apply over B) — exit $RRC" test "$RRC" = 2
  printf 'drop-UW css-text web %s %s\n' "$W" "$U" >"$S/arms.r5.txt"; runner "$S/mut/M-onebyone.sh" "$S/r5" "$S/pool5" --dry-run
  check "T5l M-onebyone is RED on 'drop-UW W U' — exit $RRC" test "$RRC" = 2
  # T5b4 (last: make_repo resets U / V): a repository whose index cannot be read: the tracked-changes read fails — exit 2, one line, never "clean".
  make_repo "$S/r5i"; pool "$S/pool5i"; printf 'garbage' >"$S/r5i/.git/index"
  runner_e "$RUNNER" "$S/r5i" "$S/pool5i" --run
  check "T5b4 an unreadable index: exit $RRC (want 2), $(errlines r5i) stderr line, no arm started" \
    test "$RRC-$(errlines r5i)-$(grep -c '^ab-arms.sh: REFUSED — git status failed (rc 128) .*index' "$S/r5i.err")-$(grep -c '^===' "$S/r5i.out")" = "2-1-1-0"
}

sec_fail() {   # T6: a failing driver, a driver that never starts, a failing read-out; M-abdiff
  echo; echo "## fail — T6. a failing driver (drop-V rc 1), a driver that never reaches attempt 1 (drop-U), a failing read-out"
  make_repo "$S/r6"; pool "$S/pool6"
  STUB_FAIL_ARM=drop-V runner "$RUNNER" "$S/r6" "$S/pool6" --run
  check "T6a driver rc 1 on drop-V → exit 1, both arms recorded once, tree restored" test "$RRC-$(blocks "$S/r6" drop-U)-$(blocks "$S/r6" drop-V)-$(git -C "$S/r6" rev-parse HEAD)" = "1-1-1-$HEADSHA"
  make_repo "$S/r7"; pool "$S/pool7"
  STUB_NO_START=drop-U runner "$RUNNER" "$S/r7" "$S/pool7" --run
  check "T6b no 'attempt 1 starting' on drop-U → a NOT READ block (once), exit 1, drop-V read normally" test "$RRC-$(grep -c "^== ${PFX}drop-U .*NOT READ" "$(hashes "$S/r7")")-$(blocks "$S/r7" drop-V)" = "1-1-1"
  make_repo "$S/r7b"; pool "$S/pool7b"
  STUB_NO_START_RC0=drop-U runner "$RUNNER" "$S/r7b" "$S/pool7b" --run
  check "T6b2 no 'attempt 1 starting' but driver rc 0 → still a NOT READ block and exit 1 (no hash = a score, not evidence)" test "$RRC-$(grep -c "^== ${PFX}drop-U .*NOT READ.*driver rc 0" "$(hashes "$S/r7b")")" = "1-1"
  make_repo "$S/r8"; pool "$S/pool8"
  STUB_ABDIFF_FAIL=drop-V runner "$RUNNER" "$S/r8" "$S/pool8" --run
  check "T6c the read-out exits 2 on drop-V → exit 7, its failure named, both blocks once, tree restored" test "$RRC-$(grep -c 'ab-diff.mjs exited 2 for drop-V' "$S/r8.out")-$(blocks "$S/r8" drop-U)-$(blocks "$S/r8" drop-V)-$(git -C "$S/r8" rev-parse HEAD)" = "7-1-1-1-$HEADSHA"
  mutate "$RUNNER" "$S/mut/M-abdiff.sh" 'bad+=" ab-diff.mjs exited ${ADRC[i]} for $arm (final/ab-$arm.txt holds its error, not a read-out);"' ':   # MUTATION M-abdiff: the step-9 rc check deleted' || { bad "T6 the M-abdiff anchor is not in the runner"; return; }
  make_repo "$S/r9"; pool "$S/pool9"; STUB_ABDIFF_FAIL=drop-V runner "$S/mut/M-abdiff.sh" "$S/r9" "$S/pool9" --run
  check "T6c M-abdiff is RED: the same failed read-out exits $RRC, not 7" test "$RRC" != 7
  # T6d-T6f use the REAL read-out beside the runner (skeptic S1, S4). T6d: the include run exists only in ANOTHER tree's runs
  # root named by TITAN_RUNS_ROOT; the frozen runner exits 7 with its reader's `no run dir for <against>` — so must this one.
  local REAL_ABDIFF; REAL_ABDIFF="$(dirname "$RUNNER")/ab-diff.mjs"
  local OT="$S/other-runs/wave$WN-final" sec
  for sec in css-text css-text-decor; do mkdir -p "$OT/sections/$sec"
    printf '{"wpt":{"results":{"t.html":{"browserRef":{"diffs":{"web-ref":{"ssim":0.1,"wptPass":false},"ios-ref":{"ssim":0.1,"wptPass":false},"android-ref":{"ssim":0.1,"wptPass":false}}}}}}}\n' >"$OT/sections/$sec/manifest.json"; done
  make_repo "$S/r10"; pool "$S/pool10"
  TITAN_RUNS_ROOT="$S/other-runs" runner "$RUNNER" "$S/r10" "$S/pool10" --run --ab-diff "$REAL_ABDIFF"
  check "T6d an include run that is not under --root (only in \$TITAN_RUNS_ROOT): exit $RRC (want 7); each record is the reader's 'no run dir for wave$WN-final'; the other tree's 0.1 never read" \
    test "$RRC-$(cat "$S/r10/$GREL/final/ab-drop-U.txt")-$(cat "$S/r10/$GREL/final/ab-drop-V.txt")-$(grep -c 'records verified' "$S/r10.out")" = "7-no run dir for wave$WN-final-no run dir for wave$WN-final-0"
  # T6e the positive control: the include run under --root with a corpus-launch block naming HEAD → read for real, exit 0.
  make_repo "$S/r11"; pool "$S/pool11"; mkdir -p "$S/r11/tools/titan/runs"; cp -R "$OT" "$S/r11/tools/titan/runs/wave$WN-final"
  printf '== wave%s-final corpus launch (stub) — 2026-01-01T00:00:00Z — HEAD %s\nandroid  MATCH\nios      MATCH\n\n' "$WN" "$(git -C "$S/r11" rev-parse --short HEAD)" >>"$(hashes "$S/r11")"
  git -C "$S/r11" commit -q -am "the include run's corpus-launch block"; HEADSHA="$(git -C "$S/r11" rev-parse HEAD)"
  TITAN_RUNS_ROOT="$S/nowhere" runner "$RUNNER" "$S/r11" "$S/pool11" --run --ab-diff "$REAL_ABDIFF"
  check "T6e the include run under --root, its tree checked (MATCH): exit $RRC; the real read-outs compare 2 (web,ios) and 1 (android) cells, flips P→f" \
    test "$RRC-$(grep -c '^compared 2 cells: 2 differ' "$S/r11/$GREL/final/ab-drop-U.txt")-$(grep -c '^compared 1 cells: 1 differ' "$S/r11/$GREL/final/ab-drop-V.txt")-$(grep -c 'no code difference to HEAD' "$S/r11.out")" = "0-1-1-1"
  # T6f a read-out that compared 0 cells is not evidence (skeptic S4): exit 7.
  make_repo "$S/r12"; pool "$S/pool12"; STUB_ABDIFF_ZERO=drop-V runner "$RUNNER" "$S/r12" "$S/pool12" --run
  check "T6f a read-out of 0 cells for drop-V → exit $RRC (want 7), named" test "$RRC-$(grep -c 'final/ab-drop-V.txt compared 0 cells' "$S/r12.out")" = "7-1"
  # T6g (verify2 P1, run_arm): git status fails AFTER the preconditions, before the first arm's pre-arm check — exit 2 with
  # one line naming the stage dir; the arm never starts (no arm branch, no capture).
  make_repo "$S/r13"; pool "$S/pool13"; STUB_CORRUPT_INDEX_EARLY=1 runner_e "$RUNNER" "$S/r13" "$S/pool13" --run
  check "T6g git status fails before the first arm: exit $RRC (want 2), $(errlines r13) stderr line, no arm branch, no capture" \
    test "$RRC-$(errlines r13)-$(grep -c '^ab-arms.sh: REFUSED — git status failed .*stopped mid-run: records in ' "$S/r13.err")-$(git -C "$S/r13" for-each-ref refs/heads --format='%(refname:short)' | tr '\n' ,)-$(ls "$S/r13/tools/titan/runs" 2>/dev/null | wc -l | tr -d ' ')" = "2-1-1-main,-0"
  # T6h (restore_tree): the index is corrupted mid-arm, so the restore's checkout and its tracked-changes read fail — exit 2
  # (last stderr line ours), not exit 6 with a "clean" read the tree never had.
  make_repo "$S/r14"; pool "$S/pool14"; STUB_CORRUPT_INDEX=drop-U runner_e "$RUNNER" "$S/r14" "$S/pool14" --run
  check "T6h git status fails during the restore: exit $RRC (want 2), last stderr line '$(tail -1 "$S/r14.err" | cut -c1-50)…'" \
    test "$RRC-$(tail -1 "$S/r14.err" | grep -c '^ab-arms.sh: REFUSED — git status failed .*stopped mid-run: records in ')" = "2-1"
  # T6i (cross/linux-ci S1 class): SIGPIPE ignored by the caller (inherited across exec) and a long read-out — no pipeline
  # of the runner may quit reading early, or its writer prints "Broken pipe" on stderr (the old `| head -24`).
  make_repo "$S/r15"; pool "$S/pool15"
  ( trap '' PIPE; STUB_ABDIFF_LINES=20000 runner_e "$RUNNER" "$S/r15" "$S/pool15" --run; exit "$RRC" ); RRC=$?
  LAST_OUT="$S/r15.out"; LAST_ERR="$S/r15.err"   # runner_e set them in the subshell only
  check "T6i SIGPIPE ignored, a 20000-line read-out: exit $RRC (want 0), stderr empty ($(errlines r15) line: '$(head -c 60 "$S/r15.err")'), 24 read-out lines echoed per arm" \
    test "$RRC-$(errlines r15)-$(grep -c '(stub filler)$' "$S/r15.out")" = "0-0-44"
}

sec_revert() {   # R1-R6: the runner's revert_check, extracted verbatim and fed hand-written diffs by a gitr stub (no git state)
  echo; echo "## revert — R1-R6. revert_check on hand-written commits (base ← U ← X ← W ← N ← Y ← B; the current tree = after B)"
  local P="$S/patches" ROOT="$S/rtree"; rm -rf "$P" "$ROOT"; mkdir -p "$P" "$ROOT/src" "$S/tmp"
  printf 'U base\nX U\nW X\nN W\nY N\nB Y\n' >"$S/parents"
  printf 'diff --git a/src/a.txt b/src/a.txt\n--- a/src/a.txt\n+++ b/src/a.txt\n@@ -1 +1 @@\n-a0\n+a1\n' >"$P/U"
  printf 'diff --git a/src/x.txt b/src/x.txt\nnew file mode 100644\n--- /dev/null\n+++ b/src/x.txt\n@@ -0,0 +1 @@\n+x\n' >"$P/X"
  printf 'diff --git a/src/a.txt b/src/a.txt\n--- a/src/a.txt\n+++ b/src/a.txt\n@@ -1 +1 @@\n-a1\n+a2\n' >"$P/W"
  printf 'diff --git a/src/n.txt b/src/n.txt\nnew file mode 100644\n--- /dev/null\n+++ b/src/n.txt\n@@ -0,0 +1 @@\n+n0\n' >"$P/N"
  printf 'diff --git a/src/y.txt b/src/y.txt\nnew file mode 100644\n--- /dev/null\n+++ b/src/y.txt\n@@ -0,0 +1 @@\n+y\n' >"$P/Y"
  printf 'diff --git a/src/n.txt b/src/n.txt\n--- a/src/n.txt\n+++ b/src/n.txt\n@@ -1 +1,2 @@\n n0\n+n1\n' >"$P/B"
  printf 'a2\n' >"$ROOT/src/a.txt"; printf 'x\n' >"$ROOT/src/x.txt"; printf 'n0\nn1\n' >"$ROOT/src/n.txt"; printf 'y\n' >"$ROOT/src/y.txt"
  # the gitr stub: rev-parse of <c> / <c>^, diff [--binary|--name-only] <c>^ <c>, apply -R --check on the current tree
  gitr() {
    case "$1" in
      rev-parse) local r="${@: -1}"; if [[ "$r" == *^ ]]; then awk -v c="${r%^}" '$1 == c { print $2 }' "$S/parents"; else echo "$r"; fi ;;
      diff) local c="${@: -1}"
            if [[ "$2" == --name-only ]]; then sed -n 's#^diff --git a/\([^ ]*\) b/.*#\1#p' "$P/$c"; else cat "$P/$c"; fi ;;
      apply) (cd "$ROOT" && GIT_CEILING_DIRECTORIES="$ROOT" git apply "${@:2}") ;;
      *) echo "gitr stub: unexpected $*" >&2; return 1 ;;
    esac
  }
  extract() { awk '/^revert_check\(\) \{/ { on = 1 } on { print } on && /^}/ { exit }' "$1"; }
  local fn; fn="$(extract "$RUNNER")"
  check "R0 revert_check() is extractable from the runner" test -n "$fn"
  eval "$fn"
  tree_sha() { (cd "$ROOT" && find . -type f | LC_ALL=C sort | while IFS= read -r f; do shasum -a 1 "$f"; done | shasum -a 1 | cut -c1-12); }
  local BEFORE; BEFORE="$(tree_sha)"
  want() {  # <label> <want rc 0|1> <shas…>
    local label="$1" w="$2"; shift 2; local msg rc; msg="$(revert_check "$@" 2>&1)"; rc=$?; (( rc == 0 )) || rc=1
    check "$label — rc $rc (want $w)$( [[ -n "$msg" ]] && echo ": $(tr '\n' ' ' <<<"$msg" | cut -c1-90)")" test "$rc" = "$w"
  }
  want "R1 'W U' — the arm INCLUDES W (rewrites U's line); not a chain (W^ = X): the cumulative reverse applies" 0 W U
  want "R2 'U' alone with W on the tree: refused (the reverse of U no longer applies)" 1 U
  want "R3 'B N' — N creates n.txt, B extends it (Y between): the cumulative reverse applies" 0 B N
  want "R4 'N' alone with B on the tree: refused" 1 N
  want "R4b 'W U' listed parent first ('U W'): refused" 1 U W
  want "R4c 'Y' alone (a chain of one, applies)" 0 Y
  mutate "$RUNNER" "$S/mut/M-onebyone.rc.sh" $'    local X f c\n' $'    for c in "${s[@]}"; do gitr diff --binary "$c^" "$c" | gitr apply -R --check 2>&1 || return 1; done; return 0   # MUTATION M-onebyone\n    local X f c\n' || { bad "R5 the M-onebyone anchor is not in the runner"; return; }
  eval "$(extract "$S/mut/M-onebyone.rc.sh")"
  want "R5a M-onebyone refuses 'W U' (the round-1 defect)" 1 W U
  want "R5b M-onebyone refuses 'B N' (the round-1 defect)" 1 B N
  check "R6 the current tree is byte-identical after every check ($BEFORE)" test "$(tree_sha)" = "$BEFORE"
  check "R6 no ab-arms-rc.* export dir left behind" test "$(find "$S/tmp" -mindepth 1 -maxdepth 1 -name 'ab-arms-rc.*' | wc -l | tr -d ' ')" = 0
}

sec_against() {   # P1-P5, AB2-AB4: the --against corpus-launch check, on synthetic blocks committed in a git-init repo
  echo; echo "## against — P1-P6, AB2-AB5. the --against tree check (dry runs; each block committed, so the tree stays clean)"
  make_repo "$S/ra"; pool "$S/poola"
  mkdir -p "$S/ra/runtimes"; printf 'k\n' >"$S/ra/runtimes/k.txt"; git -C "$S/ra" add runtimes; git -C "$S/ra" commit -q -m "K: code"
  local OLD; OLD="$(git -C "$S/ra" rev-parse --short HEAD~1)"   # the tree before K: differs from HEAD in code
  printf 'drop-X css-text ios %s\n' "$V" >"$S/arms.ra.txt"
  add_block() { printf "$@" >>"$(hashes "$S/ra")"; git -C "$S/ra" commit -q -am "block"; }
  probe() {  # <label> <against> <text> <want present 1|0> [runner] [extra args…]
    local label="$1" ag="$2" text="$3" w="$4" rn="${5:-$RUNNER}"; shift 4; [[ $# -gt 0 ]] && shift
    runner "$rn" "$S/ra" "$S/poola" --dry-run --against "$ag" "$@"
    local have=0; grep -qF -- "$text" "$S/ra.out" && have=1
    check "$label — '$text' $( [[ $w == 1 ]] && echo present || echo absent) (exit $RRC)" test "$have" = "$w"
  }
  local H; H="$(git -C "$S/ra" rev-parse --short HEAD)"
  add_block '== wave%s-p1 corpus launch (SYNTHETIC) — 2026-01-01T00:00:00Z — HEAD %s\nandroid  MATCH\nios      MATCH\n\n' "$WN" "$H"
  probe "P1 a block naming HEAD (no code difference): the MATCH note" "wave$WN-p1" "no code difference to HEAD" 1
  probe "P1b …and no --against refusal (exit 0)" "wave$WN-p1" "REFUSED" 0
  add_block '== wave%s-p2 corpus launch (SYNTHETIC) — 2026-01-01T00:00:00Z — HEAD %s\nandroid  MATCH\nios      MATCH\n\n' "$WN" "$OLD"
  probe "P2 a block naming the tree before K: refused" "wave$WN-p2" "ran tree $OLD, but HEAD differs from it in code" 1
  probe "P2b the pathspec is the --code-paths file: without runtimes, the same tree passes" "wave$WN-p2" "ran tree $OLD, but HEAD differs" 0 "$RUNNER" --code-paths "$S/code-paths.src.txt"
  add_block '== wave%s-p3 corpus launch (SYNTHETIC) — 2026-01-01T00:00:00Z — HEAD %s + uncommitted code changes (tracked or untracked)\n\n' "$WN" "$H"
  probe "P3 a block saying + uncommitted: refused" "wave$WN-p3" "ran with uncommitted code" 1
  mkdir -p "$S/ra/tools/titan/runs/wave$WN-p4/sections"
  probe "P4 a run directory with no block: refused" "wave$WN-p4" "no '== wave$WN-p4 corpus launch …' block" 1
  probe "P4b a run neither captured nor hashed: only noted" "wave$WN-p9" "has not run yet" 1
  add_block '== wave%s-ab2 corpus launch (SYNTHETIC) — 2026-01-01T00:00:00Z — HEAD %s\nandroid  MATCH\nios      udid=X  built .app digest=MISSING  installed .app digest=38ea8fdc\nios      MISMATCH\n\n' "$WN" "$H"
  probe "AB2 a corpus-launch block naming HEAD with ios MISMATCH / MISSING: refused" "wave$WN-ab2" "reads ios MISMATCH; ios MISSING; for a platform an arm reads" 1
  add_block '== wave%s-ab3 corpus launch (SYNTHETIC) — 2026-01-01T00:00:00Z — HEAD %s\nandroid  MATCH\nios      MATCH\n\n== wave%s-ab3 net launch (SYNTHETIC: the race) — 2026-01-01T01:00:00Z — HEAD %s\nandroid  MATCH\nios      MATCH\n\n' "$WN" "$OLD" "$WN" "$H"
  probe "AB3 a corpus block on the old tree, then a net block naming HEAD: the corpus block is read — refused" "wave$WN-ab3" "ran tree $OLD, but HEAD differs from it in code" 1
  add_block '== wave%s-ab4 corpus launch (launch 1) — 2026-01-01T00:00:00Z — HEAD %s\nios      MATCH\n\n== wave%s-ab4 corpus launch (launch 2) — 2026-01-01T01:00:00Z — HEAD %s\nios      MATCH\n\n' "$WN" "$H" "$WN" "$OLD"
  probe "AB4 two corpus-launch blocks naming different trees: refused" "wave$WN-ab4" "its corpus-launch blocks name different trees" 1
  # AB5 (cross/linux-ci S1 class): the MISSING read must not depend on the block's size — `grep | grep -q` lost it to
  # SIGPIPE + pipefail once the block outgrew the pipe buffer (here: the MISSING line first, then 20000 more ios lines).
  { printf '== wave%s-ab5 corpus launch (SYNTHETIC) — 2026-01-01T00:00:00Z — HEAD %s\nandroid  MATCH\nios      udid=X  built .app digest=MISSING  installed .app digest=38ea8fdc\n' "$WN" "$H"
    awk 'BEGIN { for (i = 1; i <= 20000; i++) printf "ios      udid=X  filler line %d of a long block\n", i }'; printf '\n'; } >>"$(hashes "$S/ra")"
  git -C "$S/ra" commit -q -am "block"
  probe "AB5 a 20000-line corpus-launch block whose first ios line reads =MISSING: refused" "wave$WN-ab5" "reads ios MISSING; for a platform an arm reads" 1
  mutate "$RUNNER" "$S/mut/M-against.sh" 'if [[ -n "$AGAINST_HEAD" ]]; then' 'if false; then   # MUTATION: the --against tree check removed' || { bad "P5 the anchor is not in the runner"; return; }
  probe "P5 MUTATION (the check removed): the old tree passes silently" "wave$WN-p2" "differs from it in code" 0 "$S/mut/M-against.sh"
  # P6 (verify2 P1, a yes/no git read): the block names a commit whose tree cannot be read (a damaged repository: its root
  # tree object deleted). `git diff --quiet` dies (rc 128); that was read as "differs" with an empty reason. Now: exit 2,
  # one stderr line with git's reason, no "differs" refusal. Last in the section: make_repo resets U / V.
  make_repo "$S/rx"; pool "$S/poolx"
  mkdir -p "$S/rx/runtimes"; printf 'k\n' >"$S/rx/runtimes/k.txt"; git -C "$S/rx" add runtimes; git -C "$S/rx" commit -q -m "K: code"
  local XOLD XT; XOLD="$(git -C "$S/rx" rev-parse --short HEAD~1)"; XT="$(git -C "$S/rx" rev-parse "HEAD~1^{tree}")"
  printf '== wave%s-p6 corpus launch (SYNTHETIC) — 2026-01-01T00:00:00Z — HEAD %s\nandroid  MATCH\nios      MATCH\n\n' "$WN" "$XOLD" >>"$(hashes "$S/rx")"
  git -C "$S/rx" commit -q -am "block"
  # P6a: the object is really unreadable BEFORE the runner runs (it once was not: a background repack had packed it). A
  # failure here is the test's, not the runner's — and says which way it broke.
  local XL="$S/rx/.git/objects/${XT:0:2}/${XT:2}" had=no packs; [[ -f "$XL" ]] && had=yes; rm -f "$XL"
  packs="$(find "$S/rx/.git/objects/pack" -name '*.pack' | wc -l | tr -d ' ')"; LAST_OUT=""; LAST_ERR=""
  check "P6a precondition: the tree object $XT was a loose file ($had), is deleted, no pack can hold it ($packs packs), git cat-file -e fails" \
    bash -c '[[ "$1" =~ ^[0-9a-f]{40}$ && "$2" == yes && "$3" == 0 ]] && ! git -C "$4" cat-file -e "$1" 2>/dev/null' _ "$XT" "$had" "$packs" "$S/rx"
  runner_e "$RUNNER" "$S/rx" "$S/poolx" --dry-run --against "wave$WN-p6"
  check "P6 the against tree cannot be read: exit $RRC (want 2), $(errlines rx) stderr line ('$(cut -c1-48 "$S/rx.err")…'), no 'differs' refusal" \
    test "$RRC-$(errlines rx)-$(grep -c '^ab-arms.sh: REFUSED — git diff failed (rc 128) ' "$S/rx.err")-$(grep -c 'differs from it in code' "$S/rx.out")" = "2-1-1-0"
}

sec_guard() {   # the shared runner's own contract: no default tree, the --live guard, an explicit pool for --run, readers beside it
  echo; echo "## guard — G1-G14. no default tree, the same-repository guard, the explicit pool, defaults beside the runner, custom records"
  make_repo "$S/rg"; pool "$S/poolg"; local st A o; st="$(repo_state "$S/rg")"; A="$S/arms.rg.txt"
  o="$(bash "$RUNNER" "$A" --wave "$WN" 2>&1)"; local rc=$?
  check "G1 no --root and no AB_ROOT: exit 2, the usage line, 'no --root' (got $rc)" test "$rc-$(grep -c '^usage: ab-arms.sh ' <<<"$o")-$(grep -c 'no --root' <<<"$o")" = "2-1-1"
  o="$(AB_ROOT="$S/rg" bash "$RUNNER" "$A" --wave "$WN" --code-paths "$S/code-paths.txt" --hasher "$S/stubs/build-hash.sh" --ab-diff "$S/stubs/ab-diff.mjs" 2>&1)"; rc=$?
  check "G2 AB_ROOT is accepted as --root: the dry run passes (exit $rc)" test "$rc-$(grep -c 'DRY RUN OK' <<<"$o")" = "0-1"
  o="$(bash "$RUNNER" "$A" --root "$S/rg" 2>&1)"; rc=$?
  check "G3 no --wave: exit 2 (no wave default)" test "$rc-$(grep -c -- '--wave wants a wave number' <<<"$o")" = "2-1"
  o="$(bash "$RUNNER" "$A" --root "$S/rg" --wave 5x 2>&1)"; rc=$?
  check "G3b --wave 5x: exit 2" test "$rc" = 2
  o="$(AB_POLL_SEC=0.5 bash "$RUNNER" "$A" --root "$S/rg" --wave "$WN" --pool-dir "$S/poolg" --code-paths "$S/code-paths.txt" --hasher "$S/stubs/build-hash.sh" --ab-diff "$S/stubs/ab-diff.mjs" --run 2>&1)"; rc=$?
  check "G3c AB_POLL_SEC=0.5 with --run: exit 2 'want whole seconds' before anything (verify2 m4)" test "$rc-$(grep -c 'want whole seconds' <<<"$o")" = "2-1"
  o="$(bash "$RUNNER" "$A" --root --run --wave "$WN" 2>&1)"; rc=$?
  check "G4 --root followed by a flag: exit 2 'given without a value'" test "$rc-$(grep -c -- '--root given without a value' <<<"$o")" = "2-1"
  o="$(bash "$RUNNER" "$A" --root "$S/rg" --wave "$WN" --against 2>&1)"; rc=$?
  check "G4b a trailing --against: exit 2 'given without a value'" test "$rc-$(grep -c -- '--against given without a value' <<<"$o")" = "2-1"
  o="$(bash "$RUNNER" "$A" --root "$S/rg" --wave "$WN" --against "$S/other/wave$WN-final" 2>&1)"; rc=$?
  check "G4c a path-valued --against: exit 2 'wants a run id' (it would be read off another tree; verify N2)" test "$rc-$(grep -c -- '--against wants a run id' <<<"$o")" = "2-1"
  o="$(bash "$RUNNER" "$A" --root "$S/rg" --wave "$WN" --bogus 2>&1)"; rc=$?
  check "G5 an unknown flag: exit 2" test "$rc-$(grep -c 'unknown flag --bogus' <<<"$o")" = "2-1"
  mkdir -p "$S/rg/bin"; cp "$RUNNER" "$S/rg/bin/ab-arms.sh"
  o="$(bash "$S/rg/bin/ab-arms.sh" "$A" --root "$S/rg" --wave "$WN" --pool-dir "$S/poolg" --code-paths "$S/code-paths.txt" --hasher "$S/stubs/build-hash.sh" --ab-diff "$S/stubs/ab-diff.mjs" --run 2>&1)"; rc=$?
  check "G6 --root in the repository holding the runner: exit 2 before anything ('shares its git repository')" test "$rc-$(grep -c 'shares its git repository' <<<"$o")" = "2-1"
  o="$(bash "$S/rg/bin/ab-arms.sh" "$A" --root "$S/rg/src" --wave "$WN" 2>&1)"; rc=$?
  check "G6b a subdirectory of that repository is the same repository: exit 2" test "$rc-$(grep -c 'shares its git repository' <<<"$o")" = "2-1"
  o="$(bash "$S/rg/bin/ab-arms.sh" "$A" --root "$S/rg" --wave "$WN" --live --code-paths "$S/code-paths.txt" --hasher "$S/stubs/build-hash.sh" --ab-diff "$S/stubs/ab-diff.mjs" 2>&1)"; rc=$?
  check "G6c --live lifts that guard (dry run, exit $rc)" test "$rc-$(grep -c 'DRY RUN OK' <<<"$o")" = "0-1"
  # G6d (verify4 N1): a LINKED WORKTREE of the holder, on its own branch, shares the holder's refs and objects. The guard
  # compares git COMMON dirs (CONTRACT.md §2), so it is the same repository: refused. A guard reading `--git-dir` (the
  # worktree's private dir; mutant X10) ran the arm there, in the holder's repository. --run with working readers and a
  # pool, so a guard that does not fire would revert, run and remove the pool markers.
  git -C "$S/rg" worktree add -q -b side "$S/rg-wt" HEAD
  local stw; stw="$(repo_state "$S/rg-wt")"
  o="$(AB_POLL_SEC=1 AB_WAIT_MAX_SEC=20 bash "$S/rg/bin/ab-arms.sh" "$A" --root "$S/rg-wt" --wave "$WN" --pool-dir "$S/poolg" --code-paths "$S/code-paths.txt" --hasher "$S/stubs/build-hash.sh" --ab-diff "$S/stubs/ab-diff.mjs" --run 2>&1)"; rc=$?
  check "G6d --root a linked worktree of that repository on branch side: exit $rc, 'shares its git repository (<rg's own store>)', the worktree, the shared refs and the pool untouched" \
    test "$rc-$(grep -cF "shares its git repository ($(cd "$S/rg/.git" && pwd -P))" <<<"$o")-$(repo_state "$S/rg-wt")-$(ls "$S/poolg" | tr '\n' ,)" = "2-1-$stw-provisioned-android,provisioned-ios,"
  [[ "$rc" == 2 ]] || printf '%s\n' "$o" | sed 's/^/     | /'
  git -C "$S/rg" worktree remove --force "$S/rg-wt"; git -C "$S/rg" branch -q -D side
  # G13 (cross/write-safety.md WS-S1): the guard must hold however the runner is started. Each case passes working readers
  # and a pool and asks for --run, so a guard that does not fire would revert, run and write in the holder (rg).
  local GR st13 sh13; GR=( "$A" --root "$S/rg" --wave "$WN" --pool-dir "$S/poolg" --code-paths "$S/code-paths.txt" --hasher "$S/stubs/build-hash.sh" --ab-diff "$S/stubs/ab-diff.mjs" --run )
  st13="$(repo_state "$S/rg")"; sh13="shares its git repository ($(cd "$S/rg/.git" && pwd -P))"; mkdir -p "$S/elsewhere" "$S/lnk"
  o="$(GIT_CEILING_DIRECTORIES="$S/rg" AB_POLL_SEC=1 bash "$S/rg/bin/ab-arms.sh" "${GR[@]}" 2>&1)"; rc=$?
  check "G13a GIT_CEILING_DIRECTORIES=<holder>: exit $rc, 'shares its git repository' (route A)" test "$rc-$(grep -cF "$sh13" <<<"$o")" = "2-1"
  o="$(cd "$S/elsewhere" && GIT_CEILING_DIRECTORIES="$S/rg/bin" AB_POLL_SEC=1 bash "$S/rg/bin/ab-arms.sh" "${GR[@]}" 2>&1)"; rc=$?
  check "G13b GIT_CEILING_DIRECTORIES=<the runner's own dir>: exit $rc, refused the same" test "$rc-$(grep -cF "$sh13" <<<"$o")" = "2-1"
  o="$(cd "$S/rg" && export CDPATH=. && AB_POLL_SEC=1 bash bin/ab-arms.sh "${GR[@]}" 2>&1)"; rc=$?
  check "G13c an exported CDPATH=. and a relative runner path: exit $rc, refused the same (route B)" test "$rc-$(grep -cF "$sh13" <<<"$o")" = "2-1"
  o="$(cd "$S/elsewhere" && PATH="$S/rg/bin:$PATH" AB_POLL_SEC=1 bash ab-arms.sh "${GR[@]}" 2>&1)"; rc=$?
  check "G13d the bare name found through PATH from another dir: exit $rc, refused the same (route C)" test "$rc-$(grep -cF "$sh13" <<<"$o")" = "2-1"
  ln -s "$S/rg/bin/ab-arms.sh" "$S/lnk/ab-arms.sh"
  o="$(cd / && PATH="$S/lnk:$PATH" AB_POLL_SEC=1 bash ab-arms.sh "${GR[@]}" 2>&1)"; rc=$?
  check "G13e a symlink named ab-arms.sh found through PATH from /: exit $rc, refused the same" test "$rc-$(grep -cF "$sh13" <<<"$o")" = "2-1"
  git clone -q --bare "$S/rg" "$S/rg-other.git"
  o="$(cd "$S/elsewhere" && GIT_DIR="$S/rg-other.git" AB_POLL_SEC=1 bash "$S/rg/bin/ab-arms.sh" "${GR[@]}" 2>&1)"; rc=$?
  check "G13f GIT_DIR=<another store>: exit $rc, refused naming rg's OWN store (git's location variables do not override --root)" test "$rc-$(grep -cF "$sh13" <<<"$o")" = "2-1"
  o="$(cd "$S/elsewhere" && AB_POLL_SEC=1 bash -s -- "${GR[@]}" <"$S/rg/bin/ab-arms.sh" 2>&1)"; rc=$?
  check "G13g the runner read from stdin: exit $rc, refused 'cannot locate this script's own file' (route D)" test "$rc-$(grep -c "cannot locate this script's own file" <<<"$o")" = "2-1"
  o="$(cd "$S/elsewhere" && AB_POLL_SEC=1 bash -c "$(cat "$S/rg/bin/ab-arms.sh")" ab-arms.sh "${GR[@]}" 2>&1)"; rc=$?
  check "G13h the runner as bash -c text: exit $rc, refused the same as stdin" test "$rc-$(grep -c "cannot locate this script's own file" <<<"$o")" = "2-1"
  check "G13i after G13a-h: rg untouched, both pool markers still there" test "$(repo_state "$S/rg")-$(ls "$S/poolg" | tr '\n' ,)" = "$st13-provisioned-android,provisioned-ios,"
  # G14: a repository git cannot read is no "no repository" — the guard cannot judge, so it refuses (it used to pass).
  git init -q -b main "$S/hz"; mkdir -p "$S/hz/bin"; cp "$RUNNER" "$S/hz/bin/ab-arms.sh"; printf 'garbage\n' >"$S/hz/.git/HEAD"
  o="$(AB_POLL_SEC=1 bash "$S/hz/bin/ab-arms.sh" "${GR[@]}" 2>&1)"; rc=$?
  check "G14a the runner inside a repository whose HEAD is garbage: exit $rc, 'cannot tell which git repository holds this script'" test "$rc-$(grep -c 'cannot tell which git repository holds this script' <<<"$o")" = "2-1"
  mkdir -p "$S/bin14"; cp "$RUNNER" "$S/bin14/ab-arms.sh"; cp -R "$S/rg" "$S/rz"; printf 'garbage\n' >"$S/rz/.git/HEAD"
  o="$(AB_POLL_SEC=1 bash "$S/bin14/ab-arms.sh" "$A" --root "$S/rz" --wave "$WN" --pool-dir "$S/poolg" --code-paths "$S/code-paths.txt" --hasher "$S/stubs/build-hash.sh" --ab-diff "$S/stubs/ab-diff.mjs" --run 2>&1)"; rc=$?
  check "G14b --root a repository whose HEAD is garbage: exit $rc, 'cannot tell which git repository --root'" test "$rc-$(grep -c 'cannot tell which git repository --root' <<<"$o")" = "2-1"
  rm -rf "$S/rg/bin"
  o="$(AB_POLL_SEC=1 bash "$RUNNER" "$A" --root "$S/rg" --wave "$WN" --code-paths "$S/code-paths.txt" --hasher "$S/stubs/build-hash.sh" --ab-diff "$S/stubs/ab-diff.mjs" --run 2>&1)"; rc=$?
  check "G7 --run with no pool named: exit 2 'needs the device pool named explicitly'" test "$rc-$(grep -c 'needs the device pool named explicitly' <<<"$o")" = "2-1"
  check "G1-G7 the repo is untouched by every refusal" test "$(repo_state "$S/rg")" = "$st"
  o="$(TITAN_DEVICE_POOL_DIR="$S/poolg" bash "$RUNNER" "$A" --root "$S/rg" --wave "$WN" --code-paths "$S/code-paths.txt" --hasher "$S/stubs/build-hash.sh" --ab-diff "$S/stubs/ab-diff.mjs" 2>&1)"
  check "G7b TITAN_DEVICE_POOL_DIR names the pool" grep -q "pool $S/poolg" <<<"$o"
  # G8: the readers and the pathspec default to the copies BESIDE the runner, never --root's; decoys at --root must stay cold.
  mkdir -p "$S/bin"; cp "$RUNNER" "$S/bin/ab-arms.sh"
  o="$(bash "$S/bin/ab-arms.sh" "$A" --root "$S/rg" --wave "$WN" 2>&1)"
  check "G8a no code-paths.txt beside the runner: refused 'no code pathspec'" grep -q 'no code pathspec in' <<<"$o"
  cp "$S/code-paths.txt" "$S/bin/code-paths.txt"
  { cat "$S/stubs/build-hash.sh"; printf 'echo beside >>"%s/reached-hasher"\n' "$S"; } >"$S/bin/build-hash.sh"
  { cat "$S/stubs/ab-diff.mjs"; printf 'fs.appendFileSync(%s, "beside\\n");\n' "\"$S/reached-abdiff\""; } >"$S/bin/ab-diff.mjs"
  printf 'echo DECOY >>"%s/reached-decoy"\n' "$S" >"$S/rg/tools/titan/build-hash.sh"
  printf 'import fs from "node:fs";\nfs.appendFileSync(%s, "DECOY\\n");\n' "\"$S/reached-decoy\"" >"$S/rg/tools/titan/ab-diff.mjs"
  git -C "$S/rg" add tools/titan; git -C "$S/rg" commit -q -m "decoy readers in the tree"; HEADSHA="$(git -C "$S/rg" rev-parse HEAD)"
  rm -f "$S/reached-hasher" "$S/reached-abdiff" "$S/reached-decoy"
  rm -f "$S/hash-cp-note"
  STUB_HASH_CP_NOTE="$S/hash-cp-note" AB_POLL_SEC=1 AB_WAIT_MAX_SEC=20 bash "$S/bin/ab-arms.sh" "$A" --root "$S/rg" --wave "$WN" --pool-dir "$S/poolg" --run >"$S/rg.out" 2>&1; rc=$?
  check "G8b --run with no reader flags: exit $rc, the hasher and read-out BESIDE the runner ran once per arm" test "$rc-$(cat "$S/reached-hasher" 2>/dev/null | wc -l | tr -d ' ')-$(cat "$S/reached-abdiff" 2>/dev/null | wc -l | tr -d ' ')" = "0-2-2"
  check "G8c the decoy readers in --root were never reached" test ! -e "$S/reached-decoy"
  check "G8d (m8) with no --code-paths, the hasher was given the default pathspec file beside the runner, for both arms" test "$(tr '\n' ' ' <"$S/hash-cp-note" 2>/dev/null)" = "$S/bin/code-paths.txt $S/bin/code-paths.txt "
  o="$(bash "$RUNNER" --help)"; rc=$?
  check "G9 --help prints the header up to its sentinel (exit $rc)" test "$rc-$(head -1 <<<"$o" | grep -c 'tools/titan/ab-arms.sh')-$(tail -1 <<<"$o")" = "0-1-# ---- end of help ----"
  # G10: --gate-dir / --hashes relative to --root, printed as typed; an UNTRACKED record keeps no in-arm append (truncated).
  make_repo "$S/rh"; pool "$S/poolh"; mkdir -p "$S/rh/rec"; printf '== opening\n\n' >"$S/rh/rec/h.txt"
  AB_POLL_SEC=1 AB_WAIT_MAX_SEC=20 bash "$RUNNER" "$S/arms.rh.txt" --root "$S/rh" --wave "$WN" --pool-dir "$S/poolh" --code-paths "$S/code-paths.txt" \
    --hasher "$S/stubs/build-hash.sh" --ab-diff "$S/stubs/ab-diff.mjs" --gate-dir rec/g --hashes rec/h.txt --run >"$S/rh.out" 2>&1; rc=$?
  check "G10 custom records: exit $rc; rec/h.txt = opening + one block per arm; read-outs under rec/g/final" test "$rc-$(grep -c '^== ' "$S/rh/rec/h.txt")-$(ls "$S/rh/rec/g/final" | tr '\n' ,)" = "0-3-ab-drop-U.driver.txt,ab-drop-U.txt,ab-drop-V.driver.txt,ab-drop-V.txt,"
  check "G10b the records are printed as typed (rec/h.txt, rec/g/final/)" grep -q 'records verified: one block per arm in rec/h.txt, read-outs under rec/g/final/' "$S/rh.out"
  check "G10c the default gate dir was not created" test ! -e "$S/rh/$GREL/final"
  # G11 (skeptic S2): the pool named by --pool-dir is the one the hasher is given, even when the environment names another.
  make_repo "$S/rp"; pool "$S/poolp"; pool "$S/poolq"; rm -f "$S/hash-pool-note"
  rm -f "$S/hash-cp-note"
  TITAN_DEVICE_POOL_DIR="$S/poolq" STUB_HASH_POOL_NOTE="$S/hash-pool-note" STUB_HASH_CP_NOTE="$S/hash-cp-note" runner "$RUNNER" "$S/rp" "$S/poolp" --run
  check "G11 --pool-dir with another pool in the environment: exit $RRC; the hasher was given --pool-dir's pool for both arms" \
    test "$RRC-$(tr '\n' ' ' <"$S/hash-pool-note" 2>/dev/null)" = "0-$S/poolp $S/poolp "
  check "G11c (m8) the --code-paths file named to the runner is the one the hasher was given, for both arms" test "$(tr '\n' ' ' <"$S/hash-cp-note" 2>/dev/null)" = "$S/code-paths.txt $S/code-paths.txt "
  check "G11b the pool NOTE says it is passed to the hasher and names only gate-driver.sh / provision-devices.sh as ignoring it" \
    test "$(grep -c 'passed to the hasher (TITAN_DEVICE_POOL_DIR); gate-driver.sh and provision-devices.sh read /tmp/titan-device-pool' "$S/rp.out")-$(grep -c 'and the hasher read' "$S/rp.out")" = "1-0"
  # G12 (skeptic S3): an interrupt after the in-arm hash append leaves an UNTRACKED record as it was, so the arms can re-run.
  make_repo "$S/ri"; pool "$S/pooli"; mkdir -p "$S/ri/rec"; printf '== opening\n\n' >"$S/ri/rec/h.txt"; cp "$S/ri/rec/h.txt" "$S/ri-h.before"
  local pid waited=0; local -a P_ARGS
  P_ARGS=( "$S/arms.ri.txt" --root "$S/ri" --wave "$WN" --pool-dir "$S/pooli" --code-paths "$S/code-paths.txt" \
    --hasher "$S/stubs/build-hash.sh" --ab-diff "$S/stubs/ab-diff.mjs" --gate-dir rec/g --hashes rec/h.txt )
  STUB_SLEEP=20 AB_POLL_SEC=1 AB_WAIT_MAX_SEC=20 bash "$RUNNER" "${P_ARGS[@]}" --run >"$S/ri.out" 2>&1 & pid=$!
  until grep -q "^== ${PFX}drop-U " "$S/ri/rec/h.txt" || (( waited >= 40 )); do sleep 0.5; waited=$((waited + 1)); done
  kill -TERM "$pid"; wait "$pid"; rc=$?
  check "G12 interrupted after the in-arm append: exit $rc (want 130); main, clean, no arm branch; rec/h.txt byte-identical to before the arm" \
    test "$rc-$(git -C "$S/ri" symbolic-ref --short HEAD)-$(git -C "$S/ri" status --porcelain --untracked-files=no | wc -l | tr -d ' ')-$(git -C "$S/ri" for-each-ref refs/heads --format='%(refname:short)' | tr '\n' ,)-$(cmp -s "$S/ri/rec/h.txt" "$S/ri-h.before" && echo same)" = "130-main-0-main,-same"
  rm -rf "$S/ri/tools/titan/runs"
  o="$(bash "$RUNNER" "${P_ARGS[@]}" --dry-run 2>&1)"; rc=$?
  check "G12b … and the same arms dry-run again (exit $rc, no 'already has a block' refusal)" test "$rc-$(grep -c 'already has a' <<<"$o")" = "0-0"
}

sec_diff() {   # DIFFERENTIAL: the frozen ab-arms55.sh and the shared runner on byte-identical repos, same arms, same stubs
  echo; echo "## diff — DIFFERENTIAL vs the frozen ab-arms55.sh (AB_FROZEN), wave 55 layout, fixed commit dates"
  [[ -n "${AB_FROZEN:-}" && -f "$AB_FROZEN" ]] || { bad "diff needs AB_FROZEN=<a copy of ab-arms55.sh>"; return; }
  local DW="${AB_DIFF_WAVE:-}"; [[ "$DW" =~ ^[0-9]{2,4}$ ]] || { bad "diff needs AB_DIFF_WAVE=<the frozen runner's wave> (got '$DW')"; return; }
  # D-1 the pathspec fixture every section passes IS the frozen runner's embedded list (one per line, same order): the
  # fixture cannot drift with every test green (skeptic S5). The frozen line is a bash array literal, read in a subshell.
  local frozen_paths; frozen_paths="$(bash -c 'eval "$(grep -m1 "^CODE_PATHS=(" "$1")"; printf "%s\n" "${CODE_PATHS[@]}"' _ "$AB_FROZEN")"
  check "D-1 the --code-paths fixture ($(basename "$AB_CODE_PATHS")) equals the frozen runner's embedded CODE_PATHS ($(wc -l <<<"$frozen_paths" | tr -d ' ') lines)" \
    test "$(grep -vE '^[[:space:]]*(#|$)' "$S/code-paths.txt")" = "$frozen_paths"
  export GIT_AUTHOR_DATE="2026-01-01T00:00:00Z" GIT_COMMITTER_DATE="2026-01-01T00:00:00Z"
  local R side
  for R in "$S/df" "$S/ds"; do
    make_repo "$R" "$DW"; mkdir -p "$R/tools/titan/results/wave52-gate"
    # the frozen in-tree stubs: the hasher appends beside itself AND prints (ignores --out/--root); a fixed timestamp
    printf '#!/usr/bin/env bash\nHERE="$(cd "$(dirname "$0")" && pwd)"; ROOT="$(cd "$HERE/../../../.." && pwd)"\n{ echo "== $1 — 2026-01-01T00:00:00Z — HEAD $(git -C "$ROOT" rev-parse --short HEAD)"; echo "android  MATCH (stub)"; echo "ios      MATCH (stub)"; echo; } | tee -a "$HERE/build-hashes.txt"\n' >"$R/tools/titan/results/wave$DW-gate/installed-build-hash.sh"
    # the read-out stub prints what it was asked (exclude, include, threshold, platforms) and ignores other flags
    printf 'const a = process.argv.slice(2); const v = f => a[a.indexOf(f) + 1];\nconsole.log(`A/B  exclude=${a[0]}  include=${a[1]}  (stub) --threshold ${v("--threshold")} --platforms ${v("--platforms")}`);\n' >"$R/tools/titan/results/wave52-gate/ab-diff.mjs"
    git -C "$R" add -A; git -C "$R" commit -q -m "frozen-layout stubs"
    git -C "$R" checkout -q -b side HEAD~2; printf 'side\n' >"$R/src/side.txt"; git -C "$R" add src/side.txt; git -C "$R" commit -q -m side; side="$(git -C "$R" rev-parse --short HEAD)"; git -C "$R" checkout -q main
  done
  check "D0 the two repos are byte-identical histories (same HEAD)" test "$(git -C "$S/df" rev-parse HEAD)" = "$(git -C "$S/ds" rev-parse HEAD)"
  HEADSHA="$(git -C "$S/ds" rev-parse HEAD)"
  frozen() { AB_ROOT="$S/df" TITAN_DEVICE_POOL_DIR="$S/pooldf" AB_POLL_SEC=1 AB_WAIT_MAX_SEC=20 bash "$AB_FROZEN" "$S/arms.df.txt" "$@" >"$S/df.out" 2>&1; FRC=$?; }
  shared() { AB_POLL_SEC=1 AB_WAIT_MAX_SEC=20 bash "$RUNNER" "$S/arms.ds.txt" --root "$S/ds" --wave "$DW" --pool-dir "$S/poolds" --code-paths "$S/code-paths.txt" \
    --hasher "$S/ds/tools/titan/results/wave$DW-gate/installed-build-hash.sh" --ab-diff "$S/ds/tools/titan/results/wave52-gate/ab-diff.mjs" "$@" >"$S/ds.out" 2>&1; SRC=$?; }
  refused() { sed -n '/^REFUSED (/,$p' "$1"; }
  # D1 the refusal list on a dirty tree and a bad arms file (path-free refusals; both runners list every one)
  local keep_f; keep_f="$(cat "$S/arms.df.txt")"
  for R in "$S/df" "$S/ds"; do
    printf 'dirty\n' >>"$R/src/c.txt"; mkdir -p "$R/runtimes"; printf 'x\n' >"$R/runtimes/Stray.kt"
    printf 'drop-U css-text web %s\ndrop-U css-nope mac %s\ndrop-S css-text web %s\ndrop-UV css-text web %s %s\nbad/name css-text web %s\n' "$U" "$V" "$side" "$U" "$V" "$U" >"$S/arms.$(basename "$R").txt"
  done
  frozen --dry-run; shared --dry-run
  check "D1 refusals: both exit 2 and list the same refusals byte for byte ($(refused "$S/ds.out" | awk 'NR == 1'))" test "$FRC-$SRC-$(refused "$S/df.out" | shasum | cut -c1-12)" = "2-2-$(refused "$S/ds.out" | shasum | cut -c1-12)"
  diff <(refused "$S/df.out") <(refused "$S/ds.out") | sed 's/^/     /'
  for R in "$S/df" "$S/ds"; do git -C "$R" checkout -q -- src/c.txt; rm -rf "$R/runtimes"; printf '%s\n' "$keep_f" >"$S/arms.$(basename "$R").txt"; done
  pool "$S/pooldf"; pool "$S/poolds"
  frozen --dry-run; shared --dry-run
  check "D2 the dry run: both exit 0" test "$FRC-$SRC" = "0-0"
  frozen --run; shared --run
  check "D3 --run: the same exit code ($FRC / $SRC)" test "$FRC" = "$SRC"
  check "D3 refs, HEAD and the porcelain status are the same" test "$(git -C "$S/df" for-each-ref; git -C "$S/df" rev-parse HEAD; git -C "$S/df" status --porcelain)" = "$(git -C "$S/ds" for-each-ref; git -C "$S/ds" rev-parse HEAD; git -C "$S/ds" status --porcelain)"
  local f same=0 diffs=""
  for f in tools/titan/results/wave$DW-gate/build-hashes.txt tools/titan/results/wave$DW-gate/final/ab-drop-U.txt tools/titan/results/wave$DW-gate/final/ab-drop-V.txt \
           tools/titan/results/wave$DW-gate/final/ab-drop-U.driver.txt tools/titan/results/wave$DW-gate/final/ab-drop-V.driver.txt \
           tools/titan/runs/wave$DW-ab-drop-U/tree.txt tools/titan/runs/wave$DW-ab-drop-V/tree.txt; do
    if [[ -f "$S/df/$f" ]] && cmp -s "$S/df/$f" "$S/ds/$f"; then same=$((same + 1)); else diffs+=" $f"; fi
  done
  check "D3 every record file is byte-identical (7/7: build-hashes.txt, 2 read-outs, 2 driver copies, 2 tree marks; got $same;$diffs)" test "$same" = 7
  check "D3 the pools were emptied alike" test "$(ls "$S/pooldf" | tr '\n' ,)" = "$(ls "$S/poolds" | tr '\n' ,)"
  check "D3 the runs dirs hold the same arm captures" test "$(ls "$S/df/tools/titan/runs" | tr '\n' ,)" = "$(ls "$S/ds/tools/titan/runs" | tr '\n' ,)"
  unset GIT_AUTHOR_DATE GIT_COMMITTER_DATE
}

for sec in "$@"; do
  case "$sec" in
    run|mL18|mperarm|dry|refuse|fail|revert|against|guard|diff) "sec_$sec" ;;
    *) echo "unknown section $sec"; exit 2 ;;
  esac
done
echo; echo "ab-arms.selftest [$*]: $([ $FAILS -eq 0 ] && echo 'every check as required' || echo "$FAILS check(s) NOT as required")"
exit $FAILS
