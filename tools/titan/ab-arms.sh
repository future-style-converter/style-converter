#!/usr/bin/env bash
# tools/titan/ab-arms.sh — the device A/B arm runner (the shared copy of wave55-gate/ab-arms55.sh).
#
# What an arm is: the integrated tree with ONE unit's commits reverted on a throwaway branch, rebuilt and reinstalled, and only
# the gate sections that hold that unit's cells run under the id `wave<NN>-ab-<arm>`; the read-out (ab-diff.mjs) then compares
# that run with the run it is read against. Wave-54 lesson L18: a runner that switches branches must write its records AFTER
# the tree is restored — wave54-gate/ab-arms54.sh ran the hasher on the arm branch, the hasher appended to the TRACKED
# build-hashes.txt, and `git checkout -f` threw the blocks away. So the loop only runs arms and restores; ALL records (the hash
# blocks, the driver outputs, the read-outs) are written once, after the LAST verified restore, then verified. With two or
# more arms a per-arm append would sit in build-hashes.txt while the NEXT arm's checkout -f discards it (self-test M-per-arm).
#
# Why a shared copy: every wave re-forked the runner to change its wave id, its records folder, its hasher and read-out paths
# and the tree it ran in (it defaulted to "the checkout holding this script"). Here all of that is a flag; nothing is derived
# from a wave number baked in the script, and there is NO default tree (CONTRACT.md §2: an omitted root would have been the
# shared build worktree). Provenance: started from tools/titan/results/wave55-gate/ab-arms55.sh, git blob
# 13f84b31cc403443be8704bd2dce607bd737c4fc. Kept byte-for-byte in behaviour: the preconditions and their refusal texts, the
# --against corpus-launch check, the cumulative revert check, the arm loop, the verified restore, the records, the exit codes.
#
# Usage: ab-arms.sh <arms-file> --root <dir> --wave <NN> [--dry-run | --run] [--against <run>] [--gate-dir <dir>]
#          [--hashes <file>] [--code-paths <file>] [--pool-dir <dir>] [--hasher <script>] [--ab-diff <script>] [--live]
#   <arms-file>   one arm per line `<arm> <sections,> <platforms,> <sha…>` (shas child first); `#` comments, blank lines skipped.
#                 Arm names are unique and must not reuse a run dir, a branch, a read-out or a build-hashes label.
#   --root        REQUIRED (alias: env AB_ROOT). The checkout the arms run in. Refused when it shares its git common dir with
#                 the repo holding this script, unless --live (tests never pass --live).
#   --wave <NN>   REQUIRED. Run ids are wave<NN>-ab-<arm>; the defaults below are derived from it.
#   --dry-run     THE DEFAULT. Every precondition is checked and every refusal listed; the gate driver's own --plan is printed;
#                 nothing is written (git reads use --no-optional-locks; the revert check works on a private export).
#                 Exit 0 = --run would start, 2 = refused.
#   --run         run the arms (an orchestrator window: devices, the quiet host, after the run they are read against).
#   --against     the include run of the read-out (default wave<NN>-final), a run ID (a path is refused). Its FIRST `== <against> corpus launch` block in
#                 the hash record names the tree it ran; refused when HEAD differs from it in code, when a corpus-launch block
#                 says "+ uncommitted", names another tree, or reads MISMATCH / MISSING for a platform an arm reads, or when
#                 the run dir exists with no such block. A run not captured yet is only noted.
#   --gate-dir    the records folder (default tools/titan/results/wave<NN>-gate); read-outs go to <gate-dir>/final/.
#   --hashes      the installed-build record the arms append to (default <gate-dir>/build-hashes.txt).
#   --code-paths  the pathspec file of "code a device run builds from" (default code-paths.txt beside this script). The SAME
#                 file is passed on to the hasher, so the tree check and the installed-build read never use different lists.
#   --pool-dir    the device pool whose provisioned-* markers are removed before each arm (alias: env TITAN_DEVICE_POOL_DIR).
#                 --run REQUIRES one explicitly: there is no /tmp/titan-device-pool default.
#   --hasher      the build hasher (default build-hash.sh beside this script), called as
#                 `bash <hasher> "<label>" --out <hashes> --root <root> --code-paths <file>` with TITAN_DEVICE_POOL_DIR=<pool>;
#                 its stdout is the
#                 block that is recorded.
#   --ab-diff     the read-out (default ab-diff.mjs beside this script), called as `node <ab-diff> <arm-run> <against>
#                 --threshold 0.002 --platforms <p> --runs-root <root>/tools/titan/runs --only-runs-root`: both runs are
#                 read from --root's runs/ only (a run missing there is the reader's `no run dir for <id>`, exit 7).
#                 The two readers come from beside this script because an arm checks out other commits in --root, where
#                 they may differ or be absent. gate-driver.sh and own-processes.sh are the tree's instrument: --root's.
#   Relative --gate-dir / --hashes are relative to --root (they name records of that tree) and are printed as typed.
# Environment: AB_POLL_SEC / AB_WAIT_MAX_SEC — how often / how long to wait for `attempt 1 starting` (15 / 1800).
# Per arm (--run): 1 record the hash record's sha256 and size; 2 `git checkout -B wave<NN>-ab-<arm> <BASE>` + `git revert`;
#   3 the driver (`gate-driver.sh <run> --sections … --skip-fixture-net`) with its output in a stage dir outside the tree;
#   4 after `attempt 1 starting`, the hasher with its stdout to the stage dir; 5 wait for the driver, keep its rc;
#   6 RESTORE `git checkout -f <BRANCH>` + `git branch -D`; 7 VERIFY: HEAD == BASE on BRANCH, tracked-clean, the hash record's
#   sha256 == the pre-arm one (an UNTRACKED record that kept the in-arm append is first truncated to its pre-arm size).
# After the last arm: 8 write the records (append the staged blocks to the hash record; final/ab-<arm>.driver.txt;
#   the read-out → final/ab-<arm>.txt, both runs read from <root>/tools/titan/runs only); 9 verify them.
# Exit: 0 every arm OK · 1 an arm's driver rc ≠ 0 or no hash read · 2 refused, nothing touched, or a git read failed (one line
#   on stderr: a failed `git status` is no "clean"; mid --run the stage dir is named) · 3 a revert did not apply
#   (that arm skipped, tree restored) · 6 a restore not verified (records left in the stage dir) · 7 records written but not
#   verified (an ab-diff that exits non-zero, a run missing from --root, or a read-out of 0 cells fails the check too)
#   · 130 interrupted (tree restored; an untracked record truncated to its pre-arm size).
# Self-test: ab-arms.selftest.sh (throwaway `git init` repositories; stubs for the driver, the hasher and the read-out).
# ---- end of help ----
set -uo pipefail

USAGE="usage: ab-arms.sh <arms-file> --root <dir> --wave <NN> [--dry-run | --run] [--against <run>] [--gate-dir <dir>] [--hashes <file>] [--code-paths <file>] [--pool-dir <dir>] [--hasher <script>] [--ab-diff <script>] [--live]"
usage_exit() { echo "$USAGE" >&2; [[ -n "${1:-}" ]] && echo "  REFUSED — $1" >&2; exit 2; }

# The start environment must not move the same-repository guard below (cross/write-safety.md WS-S1; land-units.sh closed
# the same holes): an exported CDPATH makes a relative `cd` PRINT the directory, so "$(cd … && pwd -P)" became two lines
# and the holder lookup failed; git's location variables would point every git call — the guard's and the arms' — at
# another repository than the --root the caller named (GIT_DIR alone makes `git -C <root> checkout -f` write a foreign
# store's commits into <root>'s files); GIT_CEILING_DIRECTORIES above this script hid the holder's repository. --root is
# explicit and required, so none of them may override it; they are cleared for the runner and every child it starts.
unset CDPATH GIT_DIR GIT_WORK_TREE GIT_COMMON_DIR GIT_INDEX_FILE GIT_OBJECT_DIRECTORY GIT_ALTERNATE_OBJECT_DIRECTORIES \
  GIT_NAMESPACE GIT_CEILING_DIRECTORIES GIT_DISCOVERY_ACROSS_FILESYSTEM GIT_PREFIX

# This script's own directory, symlinks resolved (bash 3.2 has no readlink -f): the readers default to the copies beside it,
# and the guard compares its repository with --root's. Seeded from ${BASH_SOURCE[0]}, not $0: started as `bash ab-arms.sh`
# found through PATH, $0 is the bare name and its dirname the cwd (WS-S1 route C); BASH_SOURCE[0] names the file bash
# opened in every way of starting it from a file (path, relative path, PATH lookup, symlink, `source`). It is empty when the
# code did not come from a file (stdin, bash -c: route D) — then HERE stays empty and the guard REFUSES (it cannot judge).
SELF="${BASH_SOURCE[0]:-}"; HERE=""
while [[ -L "$SELF" ]]; do t="$(readlink "$SELF")"; case "$t" in /*) SELF="$t" ;; *) SELF="$(dirname "$SELF")/$t" ;; esac; done
[[ -n "$SELF" && -f "$SELF" ]] && HERE="$(cd "$(dirname "$SELF")" && pwd -P)"

# ── Arguments: a value flag without its value is a usage error, never silently eaten ──
MODE=dry; ROOT_ARG="${AB_ROOT:-}"; WAVE_NO=""; AGAINST=""; GATE_ARG=""; HASHES_ARG=""; LIVE=0; ARMS_FILE=""
CODE_PATHS_FILE="$HERE/code-paths.txt"; POOL="${TITAN_DEVICE_POOL_DIR:-}"; HASHER="$HERE/build-hash.sh"; ABDIFF="$HERE/ab-diff.mjs"
val() { [[ -n "${2:-}" && "${2:-}" != --* ]] || usage_exit "$1 given without a value"; }
while (( $# )); do
  case "$1" in
    --dry-run) MODE=dry; shift ;;
    --run) MODE=run; shift ;;
    --live) LIVE=1; shift ;;
    --root) val "$@"; ROOT_ARG="$2"; shift 2 ;;
    --wave) val "$@"; WAVE_NO="$2"; shift 2 ;;
    --against) val "$@"; AGAINST="$2"; shift 2 ;;
    --gate-dir) val "$@"; GATE_ARG="$2"; shift 2 ;;
    --hashes) val "$@"; HASHES_ARG="$2"; shift 2 ;;
    --code-paths) val "$@"; CODE_PATHS_FILE="$2"; shift 2 ;;
    --pool-dir) val "$@"; POOL="$2"; shift 2 ;;
    --hasher) val "$@"; HASHER="$2"; shift 2 ;;
    --ab-diff) val "$@"; ABDIFF="$2"; shift 2 ;;
    -h|--help) [[ -f "$SELF" ]] || usage_exit "--help reads this script's own header, and it did not come from a file"
      sed -n '2,/^# ---- end of help ----$/p' "$SELF"; exit 0 ;;   # the header up to its sentinel, never a line range
    -*) usage_exit "unknown flag $1" ;;
    *) [[ -z "$ARMS_FILE" ]] || usage_exit "unexpected arg $1"; ARMS_FILE="$1"; shift ;;
  esac
done
[[ -n "$ARMS_FILE" ]] || usage_exit "no arms file"
[[ -f "$ARMS_FILE" ]] || usage_exit "arms file not found: $ARMS_FILE"
[[ -n "$ROOT_ARG" ]] || usage_exit "no --root (there is no default tree: name the checkout the arms run in)"
[[ "$WAVE_NO" =~ ^[0-9]{2,4}$ ]] || usage_exit "--wave wants a wave number such as 57, got '${WAVE_NO}'"
WAVE="wave$WAVE_NO"; PFX="$WAVE-ab-"; [[ -n "$AGAINST" ]] || AGAINST="$WAVE-final"
# A run id, never a path: the tree check below and the read-out look it up under --root's runs/ only (verify N2; the frozen
# runner took a path here, found no run dir under --root, only noted it, and recorded a read-out of another tree's run).
[[ "$AGAINST" =~ ^[A-Za-z0-9][A-Za-z0-9._-]*$ ]] || usage_exit "--against wants a run id (one name under --root's tools/titan/runs/), got '$AGAINST'"
ROOT="$(cd "$ROOT_ARG" 2>/dev/null && pwd -P)" || usage_exit "--root $ROOT_ARG is not a directory"
ARMS_FILE="$(cd "$(dirname "$ARMS_FILE")" && pwd -P)/$(basename "$ARMS_FILE")"
abs_from_cwd() { case "$1" in /*) printf '%s' "$1" ;; *) printf '%s/%s' "$PWD" "$1" ;; esac; }
HASHER="$(abs_from_cwd "$HASHER")"; ABDIFF="$(abs_from_cwd "$ABDIFF")"; CODE_PATHS_FILE="$(abs_from_cwd "$CODE_PATHS_FILE")"
[[ -z "$POOL" ]] || POOL="$(abs_from_cwd "$POOL")"

# The tree guard (CONTRACT.md §2): never run arms in the repository that holds this script unless told to (--live).
# It FAILS CLOSED (WS-S1): the old test `[[ -n ROOT && ROOT == SELF ]]` was simply false when the holder lookup came back
# empty, so every way of starting the script that broke the lookup ran the arms in the holder's repository. Now an empty
# answer counts only when there is no repository there at all; a repository git cannot read is a refusal, never a pass.
# common_dir <dir>: the physical git common dir of the repository holding <dir>; empty when git names none (LC_ALL=C: no
# reader depends on git's wording, but the locale is pinned wherever git's text can reach a line we print).
common_dir() { (cd "$1" 2>/dev/null && d="$(LC_ALL=C git --no-optional-locks rev-parse --git-common-dir 2>/dev/null)" && cd "$d" && pwd -P); }
# repo_shaped <dir>: <dir> or an ancestor carries a repository — a .git entry (dir or file), or a bare store's HEAD +
# objects/ + refs/ — i.e. git SHOULD have named one; checked on the filesystem, not from git's (translated) error text.
repo_shaped() { local d="$1"; while :; do
  [[ -e "$d/.git" || ( -f "$d/HEAD" && -d "$d/objects" && -d "$d/refs" ) ]] && return 0
  [[ -z "$d" || "$d" == / ]] && return 1; d="$(dirname "$d")"; done; }
if [[ "$LIVE" != 1 ]]; then   # --live allows the holder's repository, so who the holder is no longer matters
  [[ -n "$HERE" ]] || usage_exit "cannot locate this script's own file (it did not come from a file: stdin or bash -c), so whether --root is the repository holding it cannot be judged: run it as bash <path>"
  ROOT_COMMON="$(common_dir "$ROOT")"; SELF_COMMON="$(common_dir "$HERE")"
  [[ -n "$SELF_COMMON" ]] || ! repo_shaped "$HERE" || usage_exit "cannot tell which git repository holds this script ($HERE: git rev-parse --git-common-dir failed there), so whether --root shares it cannot be judged"
  [[ -n "$ROOT_COMMON" ]] || ! repo_shaped "$ROOT" || usage_exit "cannot tell which git repository --root $ROOT is (git rev-parse --git-common-dir failed there), so whether it is this script's cannot be judged"
  # compared as FILES (-ef: same device and inode), not strings: a path in another letter case names the same store
  if [[ -n "$ROOT_COMMON" && -n "$SELF_COMMON" && "$ROOT_COMMON" -ef "$SELF_COMMON" ]]; then
    usage_exit "--root $ROOT shares its git repository ($ROOT_COMMON) with this script's: pass --live to run arms there"
  fi
fi

# Records (relative paths are root-relative and printed as typed; the defaults derive from --wave only).
G_DISP="${GATE_ARG:-tools/titan/results/$WAVE-gate}"; case "$G_DISP" in /*) G="$G_DISP" ;; *) G="$ROOT/$G_DISP" ;; esac
OUT="$G/final"
HASHES_DISP="${HASHES_ARG:-$G_DISP/build-hashes.txt}"; case "$HASHES_DISP" in /*) HASHES="$HASHES_DISP" ;; *) HASHES="$ROOT/$HASHES_DISP" ;; esac
DRIVER="$ROOT/tools/titan/gate-driver.sh"
PLATS_OK=" web ios android "
POLL="${AB_POLL_SEC:-15}"; WAIT_MAX="${AB_WAIT_MAX_SEC:-1800}"

# Whole seconds only: a fraction broke the wait loop's arithmetic mid-arm, abandoning it without the restore (verify2 m4).
[[ "$POLL" =~ ^[0-9]+$ && "$WAIT_MAX" =~ ^[0-9]+$ ]] || usage_exit "AB_POLL_SEC / AB_WAIT_MAX_SEC want whole seconds, got '$POLL' / '$WAIT_MAX'"

cd "$ROOT" || exit 2
gitr() { LC_ALL=C git --no-optional-locks -C "$ROOT" "$@"; }       # reads never refresh the index (the tree may be mid-gate)
# Checked git reads (verify2 P1). A git command whose OUTPUT or EXIT is read as a verdict must have run: a failed `git
# status` printed nothing, which read as "clean" (a mistyped magic word in --code-paths → DRY RUN OK on a dirty tree). A
# failed read is no verdict: ONE line on stderr (git's own first line, from a re-run — every caller is a read), exit 2.
# git_read is used as `X="$(git_read …)" || exit 2` (the exit inside $( ) only ends the subshell; the line is already out).
STAGE=""
git_failed() {   # <rc> <git args…>
  local rc="$1" why; shift
  # the first line by expansion, not `| head -1`: under pipefail an early-exit reader can break the writer (cross/linux-ci S1)
  why="$(gitr "$@" 2>&1 >/dev/null)"; why="${why%%$'\n'*}"
  echo "ab-arms.sh: REFUSED — git $1 failed (rc $rc) in $ROOT: ${why:-no message}${STAGE:+ (stopped mid-run: records in $STAGE)}" >&2
  exit 2
}
git_read() { local out rc; out="$(gitr "$@" 2>/dev/null)"; rc=$?; (( rc == 0 )) || git_failed "$rc" "$@"; [[ -z "$out" ]] || printf '%s\n' "$out"; }
git_test() { gitr "$@" >/dev/null 2>&1; local rc=$?; (( rc <= 1 )) || git_failed "$rc" "$@"; return "$rc"; }   # a yes/no: 0 yes, 1 no
sha256() { shasum -a 256 "$1" 2>/dev/null | cut -d' ' -f1; }
fsize() { wc -c < "$1" 2>/dev/null | tr -d ' '; }
tracked_dirty() { git_read status --porcelain --untracked-files=no; }
# The code pathspec: ONE file shared with build-hash.sh and the plan engine; `#` lines and blank lines dropped.
CODE_PATHS=()
if [[ -f "$CODE_PATHS_FILE" ]]; then
  while IFS= read -r l || [[ -n "$l" ]]; do
    l="${l#"${l%%[![:space:]]*}"}"; l="${l%"${l##*[![:space:]]}"}"
    [[ -z "$l" || "$l" == \#* ]] || CODE_PATHS+=("$l")
  done < "$CODE_PATHS_FILE"
fi
code_dirty() { git_read status --porcelain --untracked-files=all -- ${CODE_PATHS[@]+"${CODE_PATHS[@]}"}; }    # untracked code too (round 2, S1)

# ── Preconditions (both modes): every refusal is collected; --run refuses on any, before touching anything ──
REFUSALS=()
refuse() { REFUSALS+=("$*"); }
(( ${#CODE_PATHS[@]} )) || refuse "no code pathspec in $CODE_PATHS_FILE (missing or empty): every tree check needs one"
# These reads fail closed: an empty answer is itself a refusal. The status reads below run only in a work-tree top (outside
# one they cannot judge, and that is already refused here).
IS_TOP=0; [[ "$(gitr rev-parse --show-toplevel 2>/dev/null)" == "$ROOT" ]] && IS_TOP=1 || refuse "--root $ROOT is not the top of a git work tree"
BRANCH="$(gitr symbolic-ref --short -q HEAD)"; [[ -n "$BRANCH" ]] || refuse "detached HEAD: there is no branch to restore to"
BASE="$(gitr rev-parse -q --verify HEAD)"; BASE_S="$(gitr rev-parse --short HEAD 2>/dev/null)"
if (( IS_TOP )); then
  [[ -n "$BASE" ]] || refuse "HEAD names no commit (an unborn branch): there is no tree to restore to"
  DIRTY="$(tracked_dirty)" || exit 2; [[ -z "$DIRTY" ]] || refuse "tracked changes in the tree (git status --porcelain --untracked-files=no): $(tr '\n' ' ' <<<"$DIRTY" | cut -c1-200)"
  if (( ${#CODE_PATHS[@]} )); then   # a mistyped pathspec in --code-paths makes git fail here: exit 2, never "clean" (P1)
    CDIRTY="$(code_dirty)" || exit 2; [[ -z "$CDIRTY" ]] || refuse "code differs from HEAD (tracked, staged or UNTRACKED; results and *.md excepted): $(tr '\n' ' ' <<<"$CDIRTY" | cut -c1-200) — a device run would build it"
  fi
fi
[[ -x "$DRIVER" ]] || refuse "no executable $DRIVER"
[[ -f "$HASHER" ]] || refuse "no $HASHER"
[[ -f "$HASHES" ]] || refuse "no $HASHES (the record the arms append to)"
[[ -f "$ABDIFF" ]] || refuse "no $ABDIFF (the read-out)"
[[ -f "$ROOT/tools/titan/own-processes.sh" ]] || refuse "no tools/titan/own-processes.sh (beforeEveryDeviceRun)"
[[ "$MODE" != run || -n "$POOL" ]] || refuse "--run needs the device pool named explicitly (--pool-dir or TITAN_DEVICE_POOL_DIR): its provisioned-* markers are removed before each arm"
SECTIONS_OK=" $(sed -n 's/^DEFAULT_SECTIONS="\(.*\)"$/\1/p' "$DRIVER" 2>/dev/null) "
[[ "$SECTIONS_OK" != "  " ]] || refuse "could not read DEFAULT_SECTIONS from $DRIVER"

NAMES=(); SECS=(); PLATS=(); SHAS=(); SHAS_OK=()
n=0
while IFS= read -r line || [[ -n "$line" ]]; do
  line="${line%%#*}"; read -r arm secs plats shas <<<"$line"; [[ -n "${arm:-}" ]] || continue
  n=$((n + 1)); run="$PFX$arm"
  [[ "$arm" =~ ^[A-Za-z0-9][A-Za-z0-9._-]*$ ]] || refuse "arm $n: bad name '$arm'"
  for prev in ${NAMES[@]+"${NAMES[@]}"}; do [[ "$prev" != "$arm" ]] || refuse "arm $n: duplicate arm name $arm (its run dir, branch, read-out and hash label would collide)"; done
  [[ -n "${shas:-}" ]] || { refuse "arm $arm: needs <sections,> <platforms,> <sha…>"; NAMES+=("$arm"); SECS+=(""); PLATS+=(""); SHAS+=(""); SHAS_OK+=(0); continue; }
  for s in ${secs//,/ }; do [[ "$SECTIONS_OK" == *" $s "* ]] || refuse "arm $arm: section $s is not one of gate-driver.sh's corpus sections"; done
  for p in ${plats//,/ }; do [[ "$PLATS_OK" == *" $p "* ]] || refuse "arm $arm: platform $p is not web / ios / android"; done
  [[ ! -e "$ROOT/tools/titan/runs/$run" ]] || refuse "arm $arm: tools/titan/runs/$run already exists (never overwrite an arm's capture)"
  git_test show-ref -q --verify "refs/heads/$run" && refuse "arm $arm: branch $run already exists (checkout -B would reset it)"
  for f in "$OUT/ab-$arm.txt" "$OUT/ab-$arm.driver.txt"; do [[ ! -e "$f" ]] || refuse "arm $arm: ${f#$ROOT/} already exists"; done
  [[ -f "$HASHES" ]] && grep -q "^== $run " "$HASHES" && refuse "arm $arm: build-hashes.txt already has a '== $run' block"
  prevsha=""; shok=1
  for s in $shas; do
    full="$(gitr rev-parse -q --verify "$s^{commit}")" || { refuse "arm $arm: $s is not a commit"; shok=0; continue; }
    git_test merge-base --is-ancestor "$full" HEAD || { refuse "arm $arm: $s is not an ancestor of HEAD (nothing to revert on this branch)"; shok=0; }
    gitr rev-parse -q --verify "$full^" >/dev/null || { refuse "arm $arm: $s is a root commit"; shok=0; }
    if [[ -n "$prevsha" ]]; then   # child first: each later sha must be an ancestor of the one before it
      git_test merge-base --is-ancestor "$full" "$prevsha" && [[ "$full" != "$prevsha" ]] || { refuse "arm $arm: $s is not older than the sha before it (list the shas child first)"; shok=0; }
    fi
    prevsha="$full"
  done
  NAMES+=("$arm"); SECS+=("$secs"); PLATS+=("$plats"); SHAS+=("$shas"); SHAS_OK+=("$shok")
done < "$ARMS_FILE"
(( n > 0 )) || refuse "no arm in $ARMS_FILE"

# The --against tree: the read-out's Δ = against − arm is the dropped unit's ONLY if against's CORPUS launch ran this tree's
# code and installed it. Every `== <against> corpus launch` block is read (blocks end at a blank line); the FIRST names the
# tree; the net-launch block (the --skip-corpus launch, a race by design) is never read.
AGAINST_BLOCKS="$(awk -v pfx="== $AGAINST corpus launch" 'index($0, pfx) == 1 { on = 1; n++; print "@@BLOCK " n } on && /^$/ { on = 0 } on { print }' "$HASHES" 2>/dev/null)"
AGAINST_LINE="$(grep -m1 "^== $AGAINST corpus launch" <<<"$AGAINST_BLOCKS")"
AGAINST_HEAD="$(sed -n 's/.* — HEAD \([0-9a-f]\{7,40\}\).*/\1/p' <<<"$AGAINST_LINE")"
ARM_PLATS=" $(tr ',' ' ' <<<"${PLATS[*]:-}") "
if [[ -n "$AGAINST_HEAD" ]]; then
  heads="$(grep "^== $AGAINST corpus launch" <<<"$AGAINST_BLOCKS" | sed -n 's/.* — HEAD \([0-9a-f]\{7,40\}\).*/\1/p' | sort -u | tr '\n' ' ')"
  bad_inst=""
  for p in web ios android; do
    [[ "$ARM_PLATS" == *" $p "* && "$p" != web ]] || continue
    grep -qE "^$p +MISMATCH" <<<"$AGAINST_BLOCKS" && bad_inst+=" $p MISMATCH;"
    # a here-string, not `| grep -q`: the reader quits at its first match, the writer then dies of SIGPIPE, and pipefail
    # turned a MISSING into "fine" once the block outgrew the pipe buffer (cross/linux-ci S1 class; self-test AB5)
    grep -q "=MISSING" <<<"$(grep -E "^$p " <<<"$AGAINST_BLOCKS")" && bad_inst+=" $p MISSING;"
  done
  if [[ "$(wc -w <<<"$heads")" -gt 1 ]]; then refuse "--against $AGAINST: its corpus-launch blocks name different trees ($heads)"
  elif grep -q "+ uncommitted" <<<"$AGAINST_BLOCKS"; then refuse "--against $AGAINST ran with uncommitted code (a corpus-launch block says so): its tree is not a commit"
  elif [[ -n "$bad_inst" ]]; then refuse "--against $AGAINST: its corpus-launch block reads$bad_inst for a platform an arm reads — the installed build was not that tree's build"
  elif ! gitr rev-parse -q --verify "$AGAINST_HEAD^{commit}" >/dev/null; then refuse "--against $AGAINST: its corpus-launch block names HEAD $AGAINST_HEAD, which is not a commit here"
  elif ! git_test diff --quiet "$AGAINST_HEAD" HEAD -- ${CODE_PATHS[@]+"${CODE_PATHS[@]}"}; then   # 1 = differs; a failed diff is no verdict
    refuse "--against $AGAINST ran tree $AGAINST_HEAD, but HEAD differs from it in code ($(gitr diff --shortstat "$AGAINST_HEAD" HEAD -- ${CODE_PATHS[@]+"${CODE_PATHS[@]}"} | tr -s ' ')): the arm's Δ would carry those commits — run the arm before them, or read it against a re-probe of this tree"
  else echo "  against: $AGAINST's corpus launch ran tree $AGAINST_HEAD and installed it (MATCH) — no code difference to HEAD (pathspec: $CODE_PATHS_FILE)"; fi
elif [[ -d "$ROOT/tools/titan/runs/$AGAINST" ]]; then
  refuse "--against $AGAINST: tools/titan/runs/$AGAINST exists but build-hashes.txt has no '== $AGAINST corpus launch …' block naming its HEAD (a run without its hash is a score, not evidence; a net-launch block is the race, never read)"
else echo "  against: $AGAINST has not run yet (no run dir, no block) — its tree is checked once it has"; fi

echo "ab-arms ($MODE) — $WAVE · root $ROOT · branch ${BRANCH:-DETACHED} · BASE ${BASE_S:-?} · arms $n · read against $AGAINST · pool ${POOL:-(none named)}"
# The revert check: the reverse of each arm's commits must apply to the CURRENT tree, writing nothing in it. A first-parent
# chain (each sha the parent of the one before) is checked as one combined patch with `git apply -R --check`; otherwise the
# reverses apply CUMULATIVELY, child first, to a private copy of the touched files in a mktemp dir outside the tree — what
# `git revert <child> … <parent>` does — never one by one against the current tree (a child that rewrites its parent's lines,
# or extends the file its parent created, made the parent's lone reverse fail; wave-55 round 2, process-holes M1).
# It runs for every arm whose shas are valid, whatever else was refused, so a dry run reports every problem at once.
revert_check() {  # <shas…>
  # Its git reads fail CLOSED (verify2 P1 class, checked): every sha was verified as a non-root commit before this runs; a
  # failed diff feeds `git apply` nothing (pipefail) or leaves a touched file uncopied, and either way the check refuses.
  local -a s=("$@"); local i chain=1
  for (( i = 1; i < ${#s[@]}; i++ )); do [[ "$(gitr rev-parse -q --verify "${s[i-1]}^")" == "$(gitr rev-parse -q --verify "${s[i]}")" ]] || chain=0; done
  if (( chain )); then gitr diff --binary "${s[${#s[@]}-1]}^" "${s[0]}" | gitr apply -R --check 2>&1
  else
    local X f c
    X="$(mktemp -d "${TMPDIR:-/tmp}/ab-arms-rc.XXXXXX")" || return 1
    case "$X/" in "$ROOT"/*) echo "the revert-check dir $X is inside the tree"; rm -rf "$X"; return 1 ;; esac
    for c in "${s[@]}"; do
      while IFS= read -r f; do          # every touched path, copied once from the CURRENT tree (absent = created later / deleted)
        [[ -z "$f" || -e "$X/$f" || ! -e "$ROOT/$f" ]] || { mkdir -p "$X/$(dirname "$f")"; cp -p "$ROOT/$f" "$X/$f"; }
      done < <(gitr diff --name-only "$c^" "$c")
    done
    for c in "${s[@]}"; do              # child first: each reverse applies to the copy the previous ones left
      gitr diff --binary "$c^" "$c" | (cd "$X" && LC_ALL=C GIT_CEILING_DIRECTORIES="$X" git apply -R 2>&1) || { rm -rf "$X"; return 1; }
    done
    rm -rf "$X"
  fi
}
for (( i = 0; i < ${#NAMES[@]}; i++ )); do
  (( ${SHAS_OK[i]} )) || continue
  if msg="$(revert_check ${SHAS[i]})"; then echo "  revert check: arm ${NAMES[i]} — the reverse of ${SHAS[i]} applies to the tree at ${BASE_S:-?} (git apply -R --check)"
  else refuse "arm ${NAMES[i]}: the revert of ${SHAS[i]} does not apply to ${BASE_S:-HEAD}: $(tr '\n' ' ' <<<"$msg" | cut -c1-200)"; fi
done

# The hasher is given the pool as TITAN_DEVICE_POOL_DIR (build-hash.sh reads it); the driver and provisioner hard-code theirs.
[[ -z "$POOL" || "$POOL" == /tmp/titan-device-pool ]] || echo "  NOTE: the pool $POOL is honoured by this runner and passed to the hasher (TITAN_DEVICE_POOL_DIR); gate-driver.sh and provision-devices.sh read /tmp/titan-device-pool"
for (( i = 0; i < ${#NAMES[@]}; i++ )); do
  arm="${NAMES[i]}"; run="$PFX$arm"
  echo "  arm $arm: git checkout -B $run $BASE_S; git revert --no-edit ${SHAS[i]}; rm -f ${POOL:-<pool>}/provisioned-*;"
  echo "      tools/titan/gate-driver.sh $run --sections ${SECS[i]} --skip-fixture-net  → \$STAGE/$arm.driver.txt"
  echo "      $(basename "$HASHER") '$run (A/B arm …)' after 'attempt 1 starting' → \$STAGE/$arm.hash.txt; restore + verify;"
  echo "      after the last arm: >> $HASHES_DISP, $G_DISP/final/ab-$arm.driver.txt, $(basename "$ABDIFF") $run $AGAINST --threshold 0.002 --platforms ${PLATS[i]} → $G_DISP/final/ab-$arm.txt"
  if [[ -n "${SECS[i]}" && -x "$DRIVER" ]]; then
    "$DRIVER" "$run" --sections "${SECS[i]}" --skip-fixture-net --plan 2>&1 | sed 's/^/      driver --plan | /' || refuse "arm $arm: gate-driver.sh --plan failed"
  fi
done
if (( ${#REFUSALS[@]} )); then
  echo "REFUSED (${#REFUSALS[@]}):"; printf '  - %s\n' "${REFUSALS[@]}"; exit 2
fi
if [[ "$MODE" == dry ]]; then echo "DRY RUN OK — nothing written; --run would start the $n arm(s) above"; exit 0; fi

# ── --run ───────────────────────────────────────────────────────────────────
STAGE="$(mktemp -d "${TMPDIR:-/tmp}/ab-arms.XXXXXX" 2>/dev/null)" || { echo "REFUSED: cannot create a stage dir"; exit 2; }
case "$STAGE/" in "$ROOT"/*) echo "REFUSED: the stage dir $STAGE is inside the tree"; rmdir "$STAGE"; exit 2 ;; esac
echo "stage dir (records live here until every arm is restored): $STAGE"
export PROJECT_ROOT="$ROOT"; source "$ROOT/tools/titan/own-processes.sh"
RC=0; CUR_RUN=""; CUR_I=""; DPID=""
STATUS=(); DRC=(); PRE_SHA=(); PRE_SIZE=(); ARM_TREE=(); LABEL=(); ADRC=()   # ADRC: each arm's read-out exit code

# An UNTRACKED record (--hashes outside git, or an untracked gate dir) is not put back by `checkout -f`: cut the in-arm
# append off at the pre-arm size. Shared by the restore and the interrupt path (skeptic S3: an interrupt left the block,
# and the re-run then refused the arm as already recorded).
truncate_untracked_record() {   # <arm index>
  # Unchecked on purpose: ls-files exits 1 for an untracked path and 128 for a --hashes OUTSIDE the repository — both mean
  # "checkout -f will not put it back". A tracked record that git failed to classify is cut to its pre-arm size, which after
  # the checkout is its size already (a no-op); the sha256 check of step 7 judges the result either way.
  if ! gitr ls-files --error-unmatch -- "$HASHES" >/dev/null 2>&1 && [[ -n "${PRE_SIZE[$1]:-}" ]]; then
    perl -e 'truncate($ARGV[0], $ARGV[1]) or die "truncate: $!"' "$HASHES" "${PRE_SIZE[$1]}"
  fi
}

on_signal() {   # an interrupt mid-arm: stop the driver, put the tree back (and an untracked record), keep the stage
  echo "INTERRUPTED — stopping the driver and restoring the tree; records stay in $STAGE"
  [[ -n "$DPID" ]] && kill "$DPID" 2>/dev/null
  gitr rev-parse -q --verify REVERT_HEAD >/dev/null && git revert --abort 2>/dev/null
  git checkout -q -f "$BRANCH" && [[ -n "$CUR_RUN" ]] && git branch -q -D "$CUR_RUN" 2>/dev/null
  [[ -z "$CUR_I" ]] || truncate_untracked_record "$CUR_I"
  exit 130
}
trap on_signal INT TERM

run_arm() {   # steps 1-5 for arm index $1
  local i="$1" arm="${NAMES[$1]}" run="$PFX${NAMES[$1]}" waited=0
  local td cdirty; td="$(tracked_dirty)" || exit 2; cdirty="$(code_dirty)" || exit 2               # a failed read is no "clean" (P1)
  [[ "$(gitr rev-parse HEAD)" == "$BASE" && "$(gitr symbolic-ref --short -q HEAD)" == "$BRANCH" && -z "$td" && -z "$cdirty" ]] \
    || { echo "arm $arm: the tree is not at $BASE_S, clean, on $BRANCH before the arm — stopping (records in $STAGE)"; exit 6; }
  PRE_SHA[i]="$(sha256 "$HASHES")"; PRE_SIZE[i]="$(fsize "$HASHES")"; CUR_I="$i"                      # step 1
  echo "=== $arm: revert ${SHAS[i]}, sections ${SECS[i]}, read platforms ${PLATS[i]} ==="
  kill_own_gradle_daemons "$ROOT" >"$STAGE/$arm.gradle-daemons.txt" 2>&1                              # beforeEveryDeviceRun (never ./gradlew --stop)
  CUR_RUN="$run"
  git checkout -q -B "$run" "$BASE" || { STATUS[i]=checkout-failed; return 3; }                        # step 2
  if ! git revert --no-edit ${SHAS[i]} >"$STAGE/$arm.revert.txt" 2>&1; then
    git revert --abort 2>/dev/null; STATUS[i]=revert-failed; echo "arm $arm: revert failed (see $STAGE/$arm.revert.txt)"; return 3
  fi
  ARM_TREE[i]="$(git rev-parse --short HEAD)"
  LABEL[i]="$run (A/B arm of $WAVE: $arm = $BASE_S minus ${SHAS[i]}; sections ${SECS[i]}; arm tree ${ARM_TREE[i]}; read against $AGAINST)"
  echo "arm tree: ${ARM_TREE[i]}  ($(git log --format=%s -1 | cut -c1-80))"
  rm -f "$POOL"/provisioned-*                                                                         # force a rebuild + reinstall
  "$DRIVER" "$run" --sections "${SECS[i]}" --skip-fixture-net >"$STAGE/$arm.driver.txt" 2>&1 & DPID=$!  # step 3
  until grep -q 'attempt 1 starting' "$STAGE/$arm.driver.txt" 2>/dev/null; do                          # step 4
    kill -0 "$DPID" 2>/dev/null || break; (( waited >= WAIT_MAX )) && break; sleep "$POLL"; waited=$((waited + POLL))
  done
  if grep -q 'attempt 1 starting' "$STAGE/$arm.driver.txt"; then
    # The fixed interface with build-hash.sh: label, --out the record (its in-arm append is discarded by the restore, or
    # truncated away when the record is untracked), --root the tree; the block that is RECORDED is the staged stdout. The
    # pool named to THIS runner is the one the hasher reads (skeptic S2: unexported, build-hash.sh read its own default).
    TITAN_DEVICE_POOL_DIR="$POOL" bash "$HASHER" "${LABEL[i]}" --out "$HASHES" --root "$ROOT" --code-paths "$CODE_PATHS_FILE" >"$STAGE/$arm.hash.txt" 2>"$STAGE/$arm.hash.stderr.txt"; echo "installed-build read: rc $? ($(grep -E '^(android|ios) +(MATCH|MISMATCH)' "$STAGE/$arm.hash.txt" | tr -s ' ' | tr '\n' ' '))"
  else echo "driver never reached 'attempt 1 starting' for $arm (waited ${waited}s)"; tail -8 "$STAGE/$arm.driver.txt"; fi
  wait "$DPID"; DRC[i]=$?; DPID=""                                                                     # step 5
  echo "driver rc=${DRC[i]}"; grep -E 'OK|FAIL|short|abort|REFUSED' "$STAGE/$arm.driver.txt" | tail -4 | cut -c1-160
  STATUS[i]=ran; return 0
}

restore_tree() {   # steps 6-7 for arm index $1
  local i="$1" run="$PFX${NAMES[$1]}" bad=""
  git checkout -q -f "$BRANCH" && git branch -q -D "$run" 2>/dev/null                                  # step 6
  CUR_RUN=""
  truncate_untracked_record "$i"; CUR_I=""                                                             # an untracked record kept the append
  [[ "$(gitr rev-parse HEAD)" == "$BASE" ]] || bad+=" HEAD $(gitr rev-parse --short HEAD) != $BASE_S;"   # step 7
  [[ "$(gitr symbolic-ref --short -q HEAD)" == "$BRANCH" ]] || bad+=" not on $BRANCH;"
  local td; td="$(tracked_dirty)" || exit 2                                                            # a failed read is no "clean" (P1)
  [[ -z "$td" ]] || bad+=" tracked changes: $(tr '\n' ' ' <<<"$td");"
  [[ -z "${PRE_SHA[i]:-}" || "$(sha256 "$HASHES")" == "${PRE_SHA[i]}" ]] || bad+=" build-hashes.txt differs from its pre-arm sha256;"
  git_test show-ref -q --verify "refs/heads/$run" && bad+=" branch $run still exists;"
  if [[ -n "$bad" ]]; then echo "RESTORE NOT VERIFIED after ${NAMES[i]}:$bad — nothing written in the tree; the records are in $STAGE"; exit 6; fi
  echo "tree restored to $BASE_S ($BRANCH), verified"
}

write_records() {   # step 8, for every arm that ran — only ever called after the last verified restore
  local i arm run
  mkdir -p "$OUT"
  for (( i = 0; i < ${#NAMES[@]}; i++ )); do
    [[ "${STATUS[i]:-}" == ran ]] || continue
    arm="${NAMES[i]}"; run="$PFX$arm"
    if grep -q "^== $run " "$STAGE/$arm.hash.txt" 2>/dev/null; then cat "$STAGE/$arm.hash.txt" >>"$HASHES"
    else printf '== %s — NOT READ: the driver never reached "attempt 1 starting" (driver rc %s); this arm is a score, not evidence\n\n' "${LABEL[i]}" "${DRC[i]}" >>"$HASHES"; RC=$(( RC > 1 ? RC : 1 )); fi
    cp "$STAGE/$arm.driver.txt" "$OUT/ab-$arm.driver.txt"
    # Both runs are read from --root ONLY (--only-runs-root), as the frozen runner's reader did: it saw its own tree's runs/,
    # which WAS --root's. Without the flag the shared reader falls back to the runs/ of the tree holding it and to
    # $TITAN_RUNS_ROOT, so a same-named run of ANOTHER tree was read and recorded as verified, with the --against tree check
    # never run on it (skeptic S1). A run missing under --root is the reader's `no run dir for <id>`, exit 2 → step 9: exit 7.
    node "$ABDIFF" "$run" "$AGAINST" --threshold 0.002 --platforms "${PLATS[i]}" --runs-root "$ROOT/tools/titan/runs" --only-runs-root >"$OUT/ab-$arm.txt" 2>&1; ADRC[i]=$?   # kept for step 9
    # the first 24 lines through a reader that drains its input (awk, not head): a long read-out made grep print
    # "Broken pipe" on stderr when SIGPIPE is ignored (cross/linux-ci S1 class; self-test T6i)
    echo "read-out ($G_DISP/final/ab-$arm.txt):"; grep -vE '^\s*$' "$OUT/ab-$arm.txt" | awk 'NR <= 24' | cut -c1-170
  done
}

verify_records() {   # step 9
  local i arm run bad=""
  for (( i = 0; i < ${#NAMES[@]}; i++ )); do
    [[ "${STATUS[i]:-}" == ran ]] || continue
    arm="${NAMES[i]}"; run="$PFX$arm"
    [[ "$(grep -c "^== $run " "$HASHES")" == 1 ]] || bad+=" '== $run' block x$(grep -c "^== $run " "$HASHES") in build-hashes.txt (want 1);"
    [[ -s "$OUT/ab-$arm.txt" ]] || bad+=" final/ab-$arm.txt empty;"
    [[ "${ADRC[i]:-0}" == 0 ]] || bad+=" ab-diff.mjs exited ${ADRC[i]} for $arm (final/ab-$arm.txt holds its error, not a read-out);"
    grep -q '^compared 0 cells' "$OUT/ab-$arm.txt" && bad+=" final/ab-$arm.txt compared 0 cells (nothing of the arm was read);"   # skeptic S4
    [[ -s "$OUT/ab-$arm.driver.txt" ]] || bad+=" final/ab-$arm.driver.txt empty;"
  done
  if [[ -n "$bad" ]]; then echo "RECORDS NOT VERIFIED:$bad (stage $STAGE)"; exit 7; fi
  echo "records verified: one block per arm in $HASHES_DISP, read-outs under $G_DISP/final/"
}

for (( i = 0; i < ${#NAMES[@]}; i++ )); do
  run_arm "$i"; arm_rc=$?                                        # STEP-ARM (steps 1-5)
  restore_tree "$i"                                              # STEP-RESTORE (steps 6-7; exit 6 when not verified)
  if (( arm_rc == 3 )); then RC=3
  elif (( ${DRC[i]:-0} != 0 )) && (( RC == 0 )); then RC=1; fi
done
write_records                                                    # STEP-RECORDS (step 8) — after the LAST verified restore
verify_records                                                   # STEP-VERIFY (step 9)
if [[ "$(gitr rev-parse HEAD)" == "$BASE" && "$(gitr symbolic-ref --short -q HEAD)" == "$BRANCH" ]]; then
  echo "ALL ARMS DONE (exit $RC) — tree at $BASE_S on $BRANCH; stage kept at $STAGE"
else echo "TREE NOT AT $BASE_S ON $BRANCH at the end"; exit 6; fi
exit "$RC"
