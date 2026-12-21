#!/usr/bin/env bash
# land-units.sh — land a wave's DELIVERED PATCHES as its revert units, one commit each, in the order of a per-wave tables
# file: the lane records first, then one commit per revert unit, each seam patch applied right before its unit's commit.
#
# Why this file exists: waves 53-55 each copied the landing script into tools/titan/results/wave<NN>-plan/ and edited its
# constants by hand (the lane set, the subject prefix, the lane-dir prefix, the seam files, the commit trailer, the
# ORDER / CONSTRAINTS tables). This is ONE shared engine; everything a wave changes lives in its tables file (--tables).
# Provenance: tools/titan/results/wave55-plan/land-units.sh (git blob b1966f33d4f6e434c5315a1f3c15d9fac44a2007), the
# patch-delivery engine. Its tables, constants and manifest literals moved verbatim to
# tools/titan/fixtures/land-units/wave55.landing.tables; given that file, this engine reproduces wave 55's --check
# output, its 28 landed commits (trees and messages) and its landing-manifest.json.
#
# Delivery model: lanes never edit the shared tree. Each delivers, in its lane dir <laneDirPrefix><slug>/:
#   unit-<U>.patch  the unit's owned files (absent for a seam-only unit)
#   seam-<n>.patch  the unit's hunk in ONE registered seam file + its patch-borne test files
#   _note.md        a TREES: line, one `patch: <name> sha256 <64 hex>` line per delivered patch, last STATUS: COMPLETE
#   fix-S1-<U>.patch (optional) the S1 skeptic's fixes for unit U, landed by the orchestrator, never by this script
#
# USAGE
#   land-units.sh --tables <file> --manifest <file> --exp <expectations.json> --root <dir> [--check] [opts]
#   land-units.sh --tables <file> --manifest <file> --exp <file> --root <dir> --contingency <L:U> [--check]
#   land-units.sh --tables <file> --manifest <file> --emit-manifest     (re)write the manifest from the tables
#   land-units.sh --tables <file> --print-order                          print the tables; touches nothing
# MODES (exit 0 ok · 1 a VERDICT: the check found defects, or an ORDER / CONSTRAINTS rule fired · 2 nothing judged,
#        nothing touched: refused, usage error, an input the engine cannot read (an unreadable / empty / CRLF / binary /
#        ill-formed tables file, an unreadable --exp or manifest), a failed child command (node, an --emit-manifest
#        write, a git / find / pgrep scan whose list the engine reads), a stdout that cannot be written, or any error
#        nobody planned for — one stderr line · 3 stopped mid-landing, tree back at the last landed commit · 70 internal
#        guard: a mutating call in --check)
#   --check            READ-ONLY. The order; every expected patch and lane dir; each patch `git apply --check` alone,
#                      then the whole series cumulatively; the seam and ownership rules; every touched path clean at
#                      HEAD; the revert dry-runs in a private EXPORT TREE under $TMPDIR; the manifest in sync; the plan
#                      (--exp) agrees with the ORDER table.
#   (no mode)          THE LANDING. Every --check read first; refuses on a busy tree, a staged index, a lane file younger
#                      than freshSecs, or any error; then the records commit and one commit per unit. A failure mid-unit
#                      reverse-applies that unit's patches (`git apply --index -R`): nothing is rewound with checkout / rm.
# opts: --hold L:U[,L:U]  --only L1[,L4]  --from L:U  --no-revert-dry-runs
#       --live            allow --root to share its git store with the repo holding this script (tests never pass it)
# ENV:  TMPDIR (the export dir; refused inside --root), LAND_FAULT_AT=<L:U> (rehearsal fault knob),
#       LAND_FAULT_EXIT=<n> (rehearsal: exit n right after the banner, as an unplanned error would; the self-test's R50)
#       LAND_LSOF_FALLBACK / LAND_PROC_DIR (rehearsal: replace /usr/sbin/lsof and /proc, the busy scan's cwd sources)
# A report that cannot be written (stdout closed, read-only, a reader gone with SIGPIPE ignored, a full disk) is never a
# verdict: exit 2 before the landing's first commit, exit 3 (stopped between units, resumable) after it.
# Paths are printed as typed; the manifest and plan ok-lines name them by basename (wave-55 records pin that).
set -uo pipefail
export LC_ALL=C
# an exported CDPATH makes a relative `cd` print the directory, which would corrupt every "$(cd … && pwd -P)" below
# (HERE became two lines and the same-git-store refusal was skipped: verify2 m1)
unset CDPATH

USAGE="usage: land-units.sh --tables <file> [--manifest <file>] [--exp <expectations.json>] [--root <dir>] [--check | --contingency L:U | --emit-manifest | --print-order] [--hold L:U,..] [--only L,..] [--from L:U] [--no-revert-dry-runs] [--live]"
# The repo holding this engine is found from the engine's REAL path, seeded from ${BASH_SOURCE[0]}, not $0: started as
# `bash land-units.sh` with bash finding the file through PATH, or sourced, $0 is the bare name or the calling shell, its
# dirname is the cwd, and the same-git-store refusal below would silently never fire. BASH_SOURCE[0] names the file bash
# actually opened in every way of starting it (path, relative path, PATH lookup, symlink, `source`); it is empty only
# when the code did not come from a file (stdin, bash -c), and then HERE stays empty and the refusal fails closed.
# Symlinks are followed with readlink without -f (bash 3.2 / BSD), one hop at a time, relative targets taken against the
# link's own directory.
SELF="${BASH_SOURCE[0]:-}"; HERE=""
while [[ -L "$SELF" ]]; do lt="$(readlink "$SELF")"; [[ "$lt" == /* ]] || lt="$(dirname "$SELF")/$lt"; SELF="$lt"; done
[[ -n "$SELF" && -f "$SELF" ]] && HERE="$(cd "$(dirname "$SELF")" && pwd -P)"
R=tools/titan/results             # only used to shorten printed patch paths (wave-55 records print them so)

ERRS=0; WARNS=0; VERDICT=0; TMPD=""; TMPBASE=""; WFAIL=0; DONE=0; LANDING=0
# Every report line goes through echo / printf, and both are checked here (closing step, verify4 item 2). A write that
# fails without killing the engine — a reader that left while SIGPIPE is ignored, ENOSPC / EIO on a redirected
# transcript — used to be invisible: bash 3.2 kept the failed line in its stdout buffer, the buffer leaked into the next
# command substitution ("root    …" read as an arithmetic operand: `root: unbound variable`), and bash 3.2 then left with
# status 0, so --check said "landable" on a plan it rejects and a landing exited 0 having landed nothing. Now the first
# failed write sets WFAIL (sticky), points fd 1 at /dev/null and flushes the stale buffer there (nothing leaks into a later
# substitution), and keeps bash's own "write error" line off stderr; the exit trap below turns any 0 or 1 into exit 2
# (exit 3 once the landing has committed), and the landing checks WFAIL before its first commit and after each one.
# `printf -v` assigns and writes nothing, so it passes through unchecked. die / usage_die / on_exit write stderr with
# the builtins directly (a failing stderr must not recurse into these wrappers).
_wfail() { WFAIL=1; exec 1>/dev/null; builtin echo 2>/dev/null; return 0; }
echo()   { builtin echo "$@" 2>/dev/null || _wfail; }
printf() { if [[ "${1:-}" == -v ]]; then builtin printf "$@"; else builtin printf "$@" 2>/dev/null || _wfail; fi; }
LOST="cannot write to stdout (closed, not writable, a reader gone with SIGPIPE ignored, or a full disk): the report was lost"
err()  { ERRS=$((ERRS+1));  printf '  ERROR   %s\n' "$*"; }
warn() { WARNS=$((WARNS+1)); printf '  WARN    %s\n' "$*"; }
# die <msg> [code]: ONE stderr line. Code 1 is reserved for a verdict and is marked as one (VERDICT=1) so the exit trap
# below can tell it from a bash error, which also leaves with status 1. A verdict whose report could not be written is
# no verdict: it leaves as exit 2 with the lost-report line instead.
die()  { if [[ "${2:-2}" == 1 ]] && (( WFAIL )); then builtin printf 'land-units: %s — no verdict\n' "$LOST" >&2; exit 2; fi
         builtin printf 'land-units: %s\n' "$1" >&2; [[ "${2:-2}" == 1 ]] && VERDICT=1; exit "${2:-2}"; }
cleanup() { [[ -n "$TMPD" && "$TMPD" == "$TMPBASE"/land-units.* && -d "$TMPD" ]] && rm -rf -- "$TMPD"; }   # the private export dir only
# THE exit-code rule as one top-level trap (verify2 X1): 0 passes only from a planned `DONE=1; exit 0` (bash 3.2 can
# leave with status 0 on an unbound variable, verify4 item 2); 2, 3 and 70 are the engine's own codes and pass; 1 passes
# only as a marked verdict; anything else (an unbound variable under set -u, a builtin's error, a status a child left as
# the script's last status) stopped the engine before it judged, so it becomes exit 2 with one engine line. A 0 or 1
# whose report was lost (WFAIL) is exit 2, or exit 3 once the landing has committed something.
on_exit() { local st=$?; cleanup
  if (( WFAIL )) && [[ "$st" == 0 || "$st" == 1 ]]; then
    if (( LANDING && DONE )) && [[ "$st" == 0 ]]; then builtin printf 'land-units: %s — every selected unit landed (HEAD %s); read the result with git log\n' "$LOST" "$(git rev-parse --short HEAD 2>/dev/null)" >&2; exit 3; fi
    (( LANDING )) || { builtin printf 'land-units: %s — no verdict\n' "$LOST" >&2; exit 2; }; fi
  case "$st" in 0) (( DONE )) && exit 0;; 2|3|70) exit "$st";; 1) (( VERDICT )) && exit 1;; esac
  builtin printf 'land-units: stopped by an unplanned error (status %s) before a verdict — nothing was judged\n' "$st" >&2; exit 2; }
trap on_exit EXIT
usage_die() { builtin printf '%s\n  REFUSED — %s\n' "$USAGE" "$1" >&2; exit 2; }
trim() { local s="$1"; s="${s#"${s%%[![:space:]]*}"}"; s="${s%"${s##*[![:space:]]}"}"; printf '%s' "$s"; }
# sha256 hex of a file: shasum on macOS, sha256sum on GNU (the CI runner) — never a BSD-only flag.
sha256_of() { if command -v shasum >/dev/null 2>&1; then shasum -a 256 "$1" | cut -c1-64; else sha256sum "$1" | cut -c1-64; fi; }
# an absolute path for READING a file the caller named (the engine cd's into --root; the typed form is kept for output)
abspath() { local d; d="$(cd "$(dirname "$1")" 2>/dev/null && pwd -P)" || return 1; printf '%s/%s' "$d" "${1##*/}"; }

# ── arguments (a value flag with no value, or with another flag as its value, is a usage error: exit 2) ───────────────
CHECK=0; CONT=0; CONTU=""; EMIT=0; PRINT=0; HOLD=""; ONLY=""; FROM=""; ROOT=""; NOREV=0; LIVE=0
TABLES_ARG=""; MANIFEST_ARG=""; EXP_ARG=""
val() { [[ $# -ge 2 && -n "$2" && "$2" != --* ]] || usage_die "$1 given without a value"; }
(( $# )) || usage_die "no arguments: --tables is required (there is no default per-wave data)"
while (( $# )); do
  case "$1" in
    --check) CHECK=1;; --emit-manifest) EMIT=1;; --print-order) PRINT=1;; --no-revert-dry-runs) NOREV=1;; --live) LIVE=1;;
    --contingency) val "$@"; CONT=1; CONTU="$2"; shift;;
    --hold) val "$@"; HOLD="$2"; shift;;  --only) val "$@"; ONLY="$2"; shift;;
    --from) val "$@"; FROM="$2"; shift;;  --root) val "$@"; ROOT="$2"; shift;;
    --tables) val "$@"; TABLES_ARG="$2"; shift;; --manifest) val "$@"; MANIFEST_ARG="$2"; shift;;
    --exp) val "$@"; EXP_ARG="$2"; shift;;
    -h|--help) [[ -n "$HERE" ]] || die "-h: cannot locate this engine's own file to print its help (run it as bash <path> -h)"
               { sed -n '2,/^set -uo/p' "$SELF" | sed '$d'; } 2>/dev/null || die "-h: could not print the help (stdout closed or not writable?)"; DONE=1; exit 0;;
    *) usage_die "unknown argument: $1";;
  esac; shift
done
[[ -n "$TABLES_ARG" ]] || usage_die "--tables <file> is required (the per-wave data; nothing resolves next to this script)"
[[ -f "$TABLES_ARG" ]] || usage_die "--tables: no such file: $TABLES_ARG"
# the modes are alternatives (the usage line): --emit-manifest writes and checks nothing, --print-order reads only the
# tables, so neither combines with the other or with --check / --contingency (a "read-only" --check must never write)
(( EMIT + PRINT > 1 || (EMIT + PRINT == 1 && CHECK + CONT > 0) )) && usage_die "--check / --contingency, --emit-manifest and --print-order are alternatives: give one mode"
TABLES="$(abspath "$TABLES_ARG")"
if (( ! PRINT )); then
  [[ -n "$MANIFEST_ARG" ]] || usage_die "--manifest <file> is required"
  [[ -d "$MANIFEST_ARG" ]] && usage_die "--manifest names a directory: $MANIFEST_ARG (give the manifest file's path)"
  MANIFEST="$(abspath "$MANIFEST_ARG")" || usage_die "--manifest: no such directory for $MANIFEST_ARG"
fi
if (( ! PRINT && ! EMIT )); then
  [[ -n "$EXP_ARG" ]] || usage_die "--exp <expectations.json> is required (there is no default plan)"
  [[ -f "$EXP_ARG" ]] || usage_die "--exp: no such file: $EXP_ARG"
  [[ -r "$EXP_ARG" ]] || die "--exp: cannot read $EXP_ARG (permission denied)"
  PLANJSON="$(abspath "$EXP_ARG")"
  [[ -n "$ROOT" ]] || usage_die "--root <dir> is required (there is no default tree)"
fi
# every mode but --print-order runs node (the manifest, the plan agreement, mtimes): its absence is a refusal, not a defect
(( PRINT )) || command -v node >/dev/null 2>&1 || die "node is not on PATH (it generates the manifest and reads the plan) — nothing was read or touched"
# the tables file must be readable text with LF endings before it is parsed: an unreadable file read as nothing became
# "ten missing header keys", a CRLF copy became "unknown header key" noise, a NUL byte is dropped by bash's read
[[ -r "$TABLES" ]] || die "the tables file $TABLES_ARG cannot be read (permission denied) — nothing was read or touched"
[[ -s "$TABLES" ]] || die "the tables file $TABLES_ARG is empty — nothing was read or touched"
TBYTES="$(wc -c < "$TABLES" | tr -d ' ')"
[[ "$(tr -d '\000' < "$TABLES" | wc -c | tr -d ' ')" == "$TBYTES" ]] || die "the tables file $TABLES_ARG holds NUL bytes (a binary file?) — nothing was read or touched"
[[ "$(tr -d '\r' < "$TABLES" | wc -c | tr -d ' ')" == "$TBYTES" ]] || die "the tables file $TABLES_ARG has CRLF line endings — save it with LF endings; nothing was read or touched"

# ── the tables file: `key: value` header lines, then the [ORDER] [OPTIONAL] [CONSTRAINTS] [FORCE_ADD] [MANIFEST] blocks ─
TERR=""   # tables-file defects, reported together on one line (exit 2: an ill-formed input, not a verdict on the landing)
W_WAVE=""; SUBJ_PREFIX=""; LANEDIR_PREFIX=""; LANE_IDS=""; LANDED_BY=""; PLAN_REF=""; CO=""; FRESH_SECS=""
RECORDS_SUBJECT=""; RECORDS_BODY=""; FA_LANE=""; FA_NOTE=""; C12=""; SHARED_OK=""; SEAM_TOKS=""; SEAM_LINES=""
TABLE=""; OPTFILES=""; CONSTRAINTS=""; FORCE_ADD=""; MANIFEST_JSON=""
add() { if [[ -z "${!1}" ]]; then printf -v "$1" '%s' "$2"; else printf -v "$1" '%s\n%s' "${!1}" "$2"; fi; }
SECTION=""
while IFS= read -r line || [[ -n "$line" ]]; do
  case "$line" in
    '[ORDER]'|'[OPTIONAL]'|'[CONSTRAINTS]'|'[FORCE_ADD]'|'[MANIFEST]') SECTION="${line#[}"; SECTION="${SECTION%]}"; continue;;
  esac
  if [[ "$SECTION" == MANIFEST ]]; then add MANIFEST_JSON "$line"; continue; fi
  t="$(trim "$line")"; [[ -z "$t" || "$t" == \#* ]] && continue
  case "$SECTION" in
    ORDER) add TABLE "$line";; OPTIONAL) add OPTFILES "$line";; CONSTRAINTS) add CONSTRAINTS "$line";; FORCE_ADD) add FORCE_ADD "$t";;
    "") k="$(trim "${line%%:*}")"; v="$(trim "${line#*:}")"
        [[ "$line" == *:* ]] || { TERR="$TERR; header line without a key: $t"; continue; }
        case "$k" in
          wave) W_WAVE="$v";; subjectPrefix) SUBJ_PREFIX="$v";; laneDirPrefix) LANEDIR_PREFIX="$v";; laneIds) LANE_IDS="$v";;
          landedBy) LANDED_BY="$v";; planRef) PLAN_REF="$v";; commitTrailer) CO="$v";; freshSecs) FRESH_SECS="$v";;
          recordsSubject) RECORDS_SUBJECT="$v";; recordsBody) RECORDS_BODY="$v";; forceAddLane) FA_LANE="$v";;
          forceAddNote) FA_NOTE="$v";; c12) C12="$v";; sharedOk) SHARED_OK="$v";;
          seam.*) tok="${k#seam.}"; [[ "$tok" =~ ^[A-Za-z0-9]+$ ]] || TERR="$TERR; bad seam token: $k"
                  SEAM_TOKS="$SEAM_TOKS $tok"; add SEAM_LINES "$tok=$v";;
          *) TERR="$TERR; unknown header key: $k";;
        esac;;
  esac
done < "$TABLES"
for k in wave subjectPrefix laneDirPrefix laneIds landedBy planRef commitTrailer freshSecs recordsSubject recordsBody; do
  case "$k" in wave) v="$W_WAVE";; subjectPrefix) v="$SUBJ_PREFIX";; laneDirPrefix) v="$LANEDIR_PREFIX";; laneIds) v="$LANE_IDS";;
    landedBy) v="$LANDED_BY";; planRef) v="$PLAN_REF";; commitTrailer) v="$CO";; freshSecs) v="$FRESH_SECS";;
    recordsSubject) v="$RECORDS_SUBJECT";; recordsBody) v="$RECORDS_BODY";; esac
  [[ -n "$v" ]] || TERR="$TERR; missing header key: $k"
done
[[ -z "$FRESH_SECS" || "$FRESH_SECS" =~ ^[0-9]+$ ]] || TERR="$TERR; freshSecs is not a number: $FRESH_SECS"
[[ -n "$TABLE" ]] || TERR="$TERR; no [ORDER] rows"
[[ -z "$FORCE_ADD" || -n "$FA_LANE" ]] || TERR="$TERR; [FORCE_ADD] needs a forceAddLane header key"
for l in $LANE_IDS; do [[ "$l" =~ ^[A-Za-z0-9]+$ ]] || TERR="$TERR; bad lane id in laneIds: $l"; done
if [[ -n "$TERR" ]]; then die "the tables file $TABLES_ARG is not a well-formed tables file:${TERR#;} — nothing was read or touched"; fi
# the registered seam file of a token (kt / swift / … as the tables name them), or "" for an unknown token
# (a here-string, not `echo | awk …exit`: awk leaves at the first match and the echo then wrote into a closed pipe — a
# stray "echo: write error: Broken pipe" line on stderr whenever SIGPIPE was not fatal; cross/linux-ci.md S1)
seamfile_of_tok() { [[ -n "$1" ]] || return 0; awk -F= -v t="$1" '$1==t {print substr($0, length(t)+2); exit}' <<<"$SEAM_LINES"; }
SEAMS_ALL=""; for tok in $SEAM_TOKS; do SEAMS_ALL="$SEAMS_ALL $(seamfile_of_tok "$tok")"; done; SEAMS_ALL="$(trim "$SEAMS_ALL")"
optfiles_of() { awk -F'|' -v k="$1" '{gsub(/^[ \t]+|[ \t]+$/, "", $1)} $1==k {print $2}' <<<"$OPTFILES"; }
lane_known() { [[ " $LANE_IDS " == *" $1 "* ]]; }

# ── the ORDER table: seq | lane | slug | unit | unit patch | seam patches @tok | needs | revertOrder | kind | group |
#    subject (after "<subjectPrefix> <lane> <unit>: ") | note (into the commit body) ──────────────────────────────────
N=0
while IFS= read -r line; do
  t="$(trim "$line")"; [[ -z "$t" || "$t" == \#* ]] && continue
  IFS='|' read -r f1 f2 f3 f4 f5 f6 f7 f8 f9 f10 f11 f12 <<<"$line"
  SEQ[N]=$(trim "$f1"); LANE[N]=$(trim "$f2"); SLUG[N]=$(trim "$f3"); UNIT[N]=$(trim "$f4"); UPATCH[N]=$(trim "$f5")
  SEAMSPEC[N]=$(trim "$f6"); NEEDS[N]=$(trim "$f7"); REV[N]=$(trim "$f8"); KIND[N]=$(trim "$f9"); GROUP[N]=$(trim "$f10")
  SUBJ[N]="$SUBJ_PREFIX ${LANE[N]} ${UNIT[N]}: $(trim "$f11")"; NOTE[N]=$(trim "${f12:-}")
  N=$((N+1))
done <<<"$TABLE"
idx() { local k; for ((k=0; k<N; k++)); do [[ "${LANE[k]}:${UNIT[k]}" == "$1" ]] && { echo "$k"; return; }; done; echo -1; }
dir_of() { echo "$LANEDIR_PREFIX${SLUG[$1]}"; }
key_of() { echo "${LANE[$1]}:${UNIT[$1]}"; }
csv() { [[ "$1" == "-" ]] && return; echo "$1" | tr ',' '\n'; }
# The patches of unit i in APPLY order: the unit patch, then its seam patch(es). Repo-relative (the engine runs in --root).
patches_of() { local i=$1 d s; d="$(dir_of "$i")"; [[ "${UPATCH[i]}" != "-" ]] && echo "$d/${UPATCH[i]}"
  for s in $(csv "${SEAMSPEC[i]}"); do echo "$d/${s%@*}"; done; }

# ── the table is checked in every mode (a table edit that breaks a rule fails before anything else) ───────────────────
table_check() {
  local i j k a b n s prev=0 bad=0 why
  for ((i=0; i<N; i++)); do
    [[ "${SEQ[i]}" =~ ^[0-9]+$ ]] && (( 10#${SEQ[i]} > prev )) || { echo "  TABLE   seq ${SEQ[i]} is not increasing"; bad=1; }
    [[ "${SEQ[i]}" =~ ^[0-9]+$ ]] && prev=$((10#${SEQ[i]}))
    lane_known "${LANE[i]}" || { echo "  TABLE   $(key_of $i): lane ${LANE[i]} is not in laneIds"; bad=1; }
    [[ "${KIND[i]}" =~ ^(unit|optional|contingency)$ ]] || { echo "  TABLE   $(key_of $i): unknown kind ${KIND[i]}"; bad=1; }
    [[ "$(idx "$(key_of $i)")" == "$i" ]] || { echo "  TABLE   $(key_of $i) appears twice"; bad=1; }
    [[ "${UPATCH[i]}" == "-" || "${UPATCH[i]}" == "unit-${UNIT[i]}.patch" ]] || { echo "  TABLE   $(key_of $i): unit patch must be unit-${UNIT[i]}.patch"; bad=1; }
    [[ "${UPATCH[i]}" != "-" || "${SEAMSPEC[i]}" != "-" ]] || { echo "  TABLE   $(key_of $i) has no patch at all"; bad=1; }
    for s in $(csv "${SEAMSPEC[i]}"); do
      [[ "${s%@*}" =~ ^seam-[0-9]+b?\.patch$ && -n "$(seamfile_of_tok "${s#*@}")" ]] || { echo "  TABLE   $(key_of $i): bad seam spec $s"; bad=1; }
    done
    for n in $(csv "${NEEDS[i]}"); do j=$(idx "${LANE[i]}:$n")
      (( j >= 0 && j < i )) || { echo "  TABLE   $(key_of $i) needs ${LANE[i]}:$n, which does not precede it"; bad=1; }; done
    for n in $(csv "${REV[i]}"); do (( $(idx "${LANE[i]}:$n") >= 0 )) || { echo "  TABLE   $(key_of $i): revertOrder names unknown ${LANE[i]}:$n"; bad=1; }; done
    [[ ",${REV[i]}," == *",${UNIT[i]},"* ]] || { echo "  TABLE   $(key_of $i): its revertOrder does not contain itself"; bad=1; }
  done
  for ((i=0; i<N; i++)); do
    if [[ "${KIND[i]}" == optional ]]; then [[ -n "$(optfiles_of "$(key_of $i)")" ]] || { echo "  TABLE   optional $(key_of $i) has no OPTIONAL-files line"; bad=1; }
    elif [[ -n "$(optfiles_of "$(key_of $i)")" ]]; then echo "  TABLE   $(key_of $i) has an OPTIONAL-files line but is not optional"; bad=1; fi
  done
  # a seam patch name is unique within its lane dir
  for ((i=0; i<N; i++)); do for s in $(csv "${SEAMSPEC[i]}"); do for ((j=i+1; j<N; j++)); do
    [[ "${SLUG[j]}" == "${SLUG[i]}" && ",${SEAMSPEC[j]}," == *",${s%@*}@"* ]] && { echo "  TABLE   ${s%@*} claimed twice in ${SLUG[i]}"; bad=1; }
  done; done; done
  # a group's members are adjacent (nothing lands between them)
  for ((i=1; i<N; i++)); do [[ "${GROUP[i]}" != "-" ]] || continue
    for ((j=0; j<i-1; j++)); do [[ "${GROUP[j]}" == "${GROUP[i]}" ]] && { a=1; for ((k=j+1; k<i; k++)); do [[ "${GROUP[k]}" == "${GROUP[i]}" ]] || a=0; done
      (( a )) || { echo "  TABLE   group ${GROUP[i]} is not contiguous"; bad=1; }; }; done; done
  while IFS= read -r line; do
    t="$(trim "$line")"; [[ -z "$t" ]] && continue
    a="$(trim "${t%%<*}")"; b="${t#*<}"; why="$(trim "${b#*|}")"; b="$(trim "${b%%|*}")"
    i=$(idx "$a"); j=$(idx "$b")
    if (( i < 0 || j < 0 )); then echo "  ORDER   constraint names an unknown unit: $t"; bad=1
    elif (( i >= j )); then echo "  ORDER   VIOLATED: $a must land before $b — $why"; bad=1; fi
  done <<<"$CONSTRAINTS"
  return $bad
}

# stdout: the manifest JSON (indent 1), generated from the tables. The wave's literal fields (about, script, wave, branch,
# sources, forceAddWhy, deliveryContract) come from its [MANIFEST] block; the key order is wave 55's, so its manifest
# regenerates byte for byte. A field the block omits gets a neutral default, never wave 55's literal: branch null,
# sources [], forceAddWhy null, and deliveryContract null, which means "this wave states no delivery contract" — the
# plan-prose renderer reads a null deliveryContract as none (cross/forward-use-chain.md F2).
emit_manifest() {
  LU_TABLE="$TABLE" LU_CONSTRAINTS="$CONSTRAINTS" LU_FORCE="$FORCE_ADD" LU_RECORDS="$RECORDS_SUBJECT" LU_SHARED="$SHARED_OK" \
  LU_SEAMS="$SEAM_LINES" LU_CO="$CO" LU_OPT="$OPTFILES" LU_PREFIX="$SUBJ_PREFIX" LU_DIRP="$LANEDIR_PREFIX" LU_WAVE="$W_WAVE" \
  LU_LANDEDBY="$LANDED_BY" LU_MJSON="$MANIFEST_JSON" LU_TABLES_NAME="${TABLES_ARG##*/}" node - <<'JS'
const e = process.env;
const rows = s => s.split("\n").map(l => l.trim()).filter(l => l && !l.startsWith("#"));
const list = s => (s === "-" ? [] : s.split(",").map(x => x.trim()));
// the [MANIFEST] block: optional; a wave that omits a field gets a neutral default (never wave 55's literal)
let lit = {};
if (e.LU_MJSON.trim()) { try { lit = JSON.parse(e.LU_MJSON); } catch (err) { console.error(`[MANIFEST] is not JSON: ${err.message}`); process.exit(1); } }
const pick = (k, d) => (k in lit ? lit[k] : d);
const seamFile = Object.fromEntries(rows(e.LU_SEAMS).map(l => [l.slice(0, l.indexOf("=")), l.slice(l.indexOf("=") + 1)]));
const units = rows(e.LU_TABLE).map(l => {
  const [seq, lane, slug, unit, up, seams, needs, rev, kind, group, subject, note] = l.split("|").map(x => x.trim());
  const dir = `${e.LU_DIRP}${slug}`;
  const sm = list(seams).map(s => ({patch: `${dir}/${s.split("@")[0]}`, seamFile: seamFile[s.split("@")[1]]}));
  const up2 = up === "-" ? null : `${dir}/${up}`;
  return {seq: Number(seq), lane, laneSlug: slug, dir, unit, kind, unitPatch: up2, seams: sm,
          applyOrder: [...(up2 ? [up2] : []), ...sm.map(s => s.patch)], needs: list(needs), revertOrder: list(rev),
          group: group === "-" ? null : group, subject: `${e.LU_PREFIX} ${lane} ${unit}: ${subject}`, note: note || null};
});
const lanes = [...new Map(units.map(u => [u.lane, u.dir])).entries()].sort((a, b) => a[0].localeCompare(b[0]));
const constraints = rows(e.LU_CONSTRAINTS).map(l => { const [r, why] = l.split("|"); const [before, after] = r.split("<").map(x => x.trim()); return {before, after, why: why.trim()}; });
const opt = Object.fromEntries(rows(e.LU_OPT).map(l => { const [k, v] = l.split("|").map(x => x.trim()); return [k, v.split(/\s+/)]; }));
units.forEach(u => { if (u.kind === "optional") u.trackedAtHeadIfNoPatch = opt[`${u.lane}:${u.unit}`]; });
const groups = {}; units.filter(u => u.group).forEach(u => (groups[u.group] = groups[u.group] || []).push(`${u.lane}:${u.unit}`));
const out = {
  about: pick("about", `GENERATED by tools/titan/land-units.sh --emit-manifest from ${e.LU_TABLES_NAME}; never hand-edited (land-units.sh --check fails on drift)`),
  script: pick("script", e.LU_LANDEDBY), wave: pick("wave", /^[0-9]+$/.test(e.LU_WAVE) ? Number(e.LU_WAVE) : e.LU_WAVE), branch: pick("branch", null),
  sources: pick("sources", []),
  records: {seq: 0, subject: e.LU_RECORDS, laneDirs: Object.fromEntries(lanes), laneNote: "_note.md",
            forceAdd: e.LU_FORCE ? e.LU_FORCE.split("\n") : [], forceAddWhy: pick("forceAddWhy", null)},
  deliveryContract: pick("deliveryContract", null),
  seamFiles: seamFile, sharedPaths: e.LU_SHARED ? e.LU_SHARED.split(" ") : [],
  units, orderConstraints: constraints, groups,
  counts: {revertUnits: units.filter(u => u.kind !== "contingency").length, optional: units.filter(u => u.kind === "optional").map(u => `${u.lane}:${u.unit}`),
           contingency: units.filter(u => u.kind === "contingency").map(u => `${u.lane}:${u.unit}`), records: 1},
  commitTrailer: e.LU_CO,
  exitCodes: {"0": "ok", "1": "check found defects (nothing touched)", "2": "refused (nothing touched)", "3": "stopped mid-landing; the failing unit reverse-applied, tree at the last landed commit", "70": "internal guard: a mutating call in --check mode"}
};
process.stdout.write(JSON.stringify(out, null, 1) + "\n");
JS
}

print_order() {
  local i
  printf '  %-4s %-4s %-12s %-26s %-30s %s\n' seq lane unit "unit patch" "seam patches" "needs / revertOrder / kind / group"
  printf '  %-4s %-4s %-12s %s\n' 00 "L*" records "the selected lane dirs → 1 commit${FORCE_ADD:+ (+ the force-added files with $FA_LANE)}"
  for ((i=0; i<N; i++)); do
    printf '  %-4s %-4s %-12s %-26s %-30s needs[%s] revert[%s] %s%s\n' "${SEQ[i]}" "${LANE[i]}" "${UNIT[i]}" "${UPATCH[i]}" \
      "${SEAMSPEC[i]}" "${NEEDS[i]}" "${REV[i]}" "${KIND[i]}" "$([[ ${GROUP[i]} != - ]] && echo " group:${GROUP[i]}")"
  done
}

contingency_keys() { local k; for ((k=0; k<N; k++)); do [[ "${KIND[k]}" == contingency ]] && printf '%s ' "$(key_of $k)"; done; }
# the contingency key's SHAPE is an argument error, refused before the banner as the per-wave copies did at parse time;
# the lanes come from the tables (laneIds), not a regex; the hint names the table's contingency rows joined by " or ",
# which is the wave-55 wording byte for byte when given its tables
if (( CONT )); then
  [[ "$CONTU" == *:* ]] && lane_known "${CONTU%%:*}" && [[ "${CONTU#*:}" =~ ^[A-Za-z0-9-]+$ ]] || die "--contingency needs ONE unit, L:U ($(contingency_keys | sed 's/ $//; s/ / or /g'))"
fi

BANNER="land-units.sh — wave $W_WAVE ($( ((EMIT)) && echo emit-manifest || { ((PRINT)) && echo print-order; } || { ((CHECK)) && echo 'CHECK: read-only'; } || echo LANDING)$( ((CONT)) && echo ', contingency'))"
# the banner is the first write to stdout in every mode. A stdout that is closed or not writable is no verdict: the
# report would be lost, and the failed write used to leave bash's buffer to leak into the table check's substitution,
# which then read its own rows as bad — exit 1 with "the tables are inconsistent" (cross/verdict-integrity.md S3). The
# write runs in a subshell so a failed write's buffer dies with it (else the next builtin write to stderr flushes it)
( builtin printf '%s\n' "$BANNER" ) 2>/dev/null || die "cannot write to stdout (closed or not writable): the report would be lost — nothing was read or touched"
[[ -n "${LAND_FAULT_EXIT:-}" ]] && exit "$LAND_FAULT_EXIT"   # rehearsal of an unplanned error (the exit trap's proof)
if ! TC="$(table_check)"; then echo "$TC"; die "the ORDER / CONSTRAINTS tables are inconsistent — fix the table, nothing was read or touched" 1; fi
# the manifest is written to a temp file beside it and renamed (never half-written); a failed generation removes the temp.
# A failure is no verdict (exit 2), and the child's own message (node's, or the shell's for an unwritable dir) is folded
# into the ONE engine line instead of standing on a line of its own.
if (( EMIT )); then
  EO="$( { emit_manifest > "$MANIFEST.tmp.$$"; } 2>&1 )" && EO="$(mv -- "$MANIFEST.tmp.$$" "$MANIFEST" 2>&1)" && { echo "wrote $MANIFEST_ARG"; DONE=1; exit 0; }
  rm -f -- "$MANIFEST.tmp.$$"; die "--emit-manifest failed: $MANIFEST_ARG was not written${EO:+ ($(head -1 <<<"$EO"))}"
fi
# the constraint rows are printed by the checked builtin (sed writing stdout itself would fail unseen)
if (( PRINT )); then print_order; echo "constraints:"; while IFS= read -r c; do printf '  %s\n' "$c"; done <<<"$CONSTRAINTS"; DONE=1; exit 0; fi

# ── the work tree: explicit, a work-tree root, and NOT the repo holding this engine unless --live ───────────────────────
ROOT="$(cd "$ROOT" 2>/dev/null && pwd -P)" || die "--root: no such directory"
[[ "$(git -C "$ROOT" rev-parse --show-toplevel 2>/dev/null)" == "$ROOT" ]] || die "$ROOT is not a work-tree root"
common_of() { local c; c="$(git --no-optional-locks -C "$1" rev-parse --git-common-dir 2>/dev/null)" || return 0; (cd "$1" && cd "$c" 2>/dev/null && pwd -P); }
[[ -n "$HERE" ]] || die "cannot locate this engine's own file (it did not come from a file: stdin or bash -c), so the same-git-store refusal cannot be judged — run it as bash <path>"
# the holder's store is looked up with git's discovery env cleared (a GIT_CEILING_DIRECTORIES above the engine hid it),
# and the two stores are compared as FILES (-ef: same device and inode), not as strings — on a case-insensitive volume a
# path typed in another letter case names the same store under a different string (verify2 m1)
HERE_COMMON="$(unset GIT_DIR GIT_WORK_TREE GIT_COMMON_DIR GIT_CEILING_DIRECTORIES; common_of "$HERE")"; ROOT_COMMON="$(common_of "$ROOT")"
if [[ -n "$HERE_COMMON" && -n "$ROOT_COMMON" && "$HERE_COMMON" -ef "$ROOT_COMMON" ]] && (( ! LIVE )); then
  die "--root $ROOT shares its git store with the repo holding this engine ($HERE): refusing without --live (rehearse in a throwaway clone)"; fi
cd "$ROOT" || die "cannot cd to $ROOT"
git rev-parse -q --verify HEAD >/dev/null 2>&1 || die "$ROOT has no commit (HEAD does not resolve) — there is nothing to land on"
TMPBASE="$(cd "${TMPDIR:-/tmp}" && pwd -P)"
[[ "$TMPBASE/" == "$ROOT/"* ]] && die "TMPDIR ($TMPBASE) lies inside the work tree — the export tree must live outside it"
TMPD="$(mktemp -d "$TMPBASE/land-units.XXXXXX")" || die "mktemp failed"
# (the export dir is removed by cleanup(), called from the exit trap set at the top)
# Every mutating git call goes through tree_mut; in --check mode it is a hard stop (exit 70) — the wave-54 lesson as code.
tree_mut() { if (( CHECK )); then echo "INTERNAL: mutating call in --check mode: $*" >&2; exit 70; fi; "$@"; }
# git as a plain patch tool inside the export dir: no repository is discoverable (ceiling = the private dir).
exp_git() { local here; here="$(pwd -P)"; [[ "$here/" == "$TMPD/"* ]] || { echo "INTERNAL: export git outside $TMPD" >&2; exit 70; }
  env -u GIT_DIR -u GIT_WORK_TREE -u GIT_INDEX_FILE -u GIT_OBJECT_DIRECTORY GIT_CEILING_DIRECTORIES="$TMPD" git "$@"; }
HEADSHA="$(git rev-parse --short HEAD 2>/dev/null)" || die "git rev-parse HEAD failed in $ROOT — nothing was judged"; BRANCH="$(git symbolic-ref -q --short HEAD || echo detached)"
echo "root    $ROOT"
echo "HEAD    $HEADSHA ($BRANCH)   export dir (private, removed at exit): $TMPD"

# ── selection: --only / --hold / --from / --contingency / optional-absent ─────────────────────────────────────────────
landed() { # <L> <U>: the unit's commit is in HEAD's history (by its subject prefix) and not reverted after it
  local subj="$SUBJ_PREFIX $1 $2: " log; log="$(git log --format=%s -n 2000 2>"$TMPD/child.err")" || die "git log failed in $ROOT: $(head -1 "$TMPD/child.err") — nothing was judged"
  awk -v p="$subj" 'index($0,p)==1{f=1} END{exit !f}' <<<"$log" || return 1
  ! awk -v p="Revert \"$subj" 'index($0,p)==1{f=1} END{exit !f}' <<<"$log"
}
for h in $(echo "$HOLD" | tr ',' ' '); do (( $(idx "$h") >= 0 )) || die "--hold: unknown unit $h"; done
if (( CONT )); then ci=$(idx "$CONTU"); (( ci >= 0 )) && [[ "${KIND[ci]}" == contingency ]] || die "--contingency $CONTU: not a contingency row of the ORDER table (have: $(contingency_keys))"; fi
# --only lanes are checked against the tables' laneIds here, after the tree lines, where the per-wave copies did it
for l in $(echo "$ONLY" | tr ',' ' '); do lane_known "$l" || die "--only: unknown lane $l"; done
FROMI=-1; if [[ -n "$FROM" ]]; then FROMI=$(idx "$FROM"); (( FROMI >= 0 )) || die "--from: unknown unit $FROM"; fi
(( CONT && FROMI >= 0 )) && die "--contingency and --from do not combine"
NSEL=0
for ((i=0; i<N; i++)); do
  SEL[i]=1; WHY[i]=""
  if [[ -n "$ONLY" && ",$ONLY," != *",${LANE[i]},"* ]]; then SEL[i]=0; WHY[i]="not in --only"
  elif [[ ",$HOLD," == *",$(key_of $i),"* ]]; then SEL[i]=0; WHY[i]="HELD (--hold)"
  elif (( CONT )) && [[ "$(key_of $i)" != "$CONTU" ]]; then SEL[i]=0; WHY[i]="$( [[ "${KIND[i]}" == contingency ]] && echo "another contingency unit (--contingency $CONTU)" || echo "not a contingency unit")"
  elif (( ! CONT )) && [[ "${KIND[i]}" == contingency ]]; then SEL[i]=0; WHY[i]="contingency (lands only by --contingency)"
  elif (( FROMI >= 0 && i < FROMI )); then SEL[i]=0; WHY[i]="before --from (must be landed)"
  elif [[ "${KIND[i]}" == optional && ! -f "$(dir_of $i)/${UPATCH[i]}" ]]; then SEL[i]=0; WHY[i]="optional, no patch delivered (its files must be tracked at HEAD: checked below)"
  fi
  (( SEL[i] )) && NSEL=$((NSEL+1))
done
SELERR=0
for ((i=0; i<N; i++)); do
  if [[ "${WHY[i]}" == "before --from"* ]] && ! landed "${LANE[i]}" "${UNIT[i]}"; then echo "  REFUSE  --from $FROM: $(key_of $i) precedes it but is not in HEAD's history"; SELERR=1; fi
  (( SEL[i] )) || continue
  for n in $(csv "${NEEDS[i]}"); do j=$(idx "${LANE[i]}:$n")
    (( SEL[j] )) || landed "${LANE[i]}" "$n" || { echo "  REFUSE  $(key_of $i) needs ${LANE[i]}:$n, which is neither selected nor landed (${WHY[j]}) — hold $(key_of $i) too"; SELERR=1; }; done
  if [[ "${GROUP[i]}" != "-" ]]; then for ((j=0; j<N; j++)); do
    [[ "${GROUP[j]}" == "${GROUP[i]}" ]] && (( ! SEL[j] )) && [[ "${WHY[j]}" != "before --from"* ]] && { echo "  REFUSE  group ${GROUP[i]}: $(key_of $i) is selected but $(key_of $j) is not (${WHY[j]}) — a group lands or is held whole"; SELERR=1; }
  done; fi
done
(( SELERR )) && die "the selection breaks a dependency — nothing was read further or touched"
SELIDX=(); for ((i=0; i<N; i++)); do (( SEL[i] )) && SELIDX+=("$i"); done
(( NSEL > 0 )) || die "nothing selected"

echo
echo "ORDER ($NSEL unit commits + records; hold: ${HOLD:-none}; only: ${ONLY:-all lanes}${FROM:+; from: $FROM})"
printf '  00   records  %s\n' "$( ((FROMI >= 0)) && echo 'only if the lane dirs hold new files (--from)' || { ((CONT)) && echo 'only if the lane dir holds new files (--contingency)'; } || echo 'the selected lane dirs → 1 commit')"
for ((i=0; i<N; i++)); do
  if (( SEL[i] )); then printf '  %s   %-3s %-12s %s\n' "${SEQ[i]}" "${LANE[i]}" "${UNIT[i]}" "$(patches_of "$i" | sed "s#^$R/##" | tr '\n' ' ')"
  else printf '  %s   %-3s %-12s -- skipped: %s\n' "${SEQ[i]}" "${LANE[i]}" "${UNIT[i]}" "${WHY[i]}"; fi
done

# ── host and manifest ───────────────────────────────────────────────────────────────────────────────────────────────────
echo; echo "HOST, INDEX, MANIFEST"
BUSY=""
# The shared A/B runner is ab-arms.sh; the per-wave copies were ab-arms<NN>.sh — both count as a running arm.
# pgrep: 0 = matches, 1 = none; anything else (2 / 3, or 127 with no pgrep at all) left the busy guard unjudged — a
# landing must never read a failed scan as "no process" (round 4: every child whose list is read is checked)
PIDS="$(pgrep -f 'gate-driver\.sh|section-runner\.sh|test-all\.sh|provision-devices\.sh|ab-arms([0-9]+)?\.sh' 2>"$TMPD/child.err")"; PRC=$?
(( PRC <= 1 )) || die "the busy scan (pgrep) failed (status $PRC): $(head -1 "$TMPD/child.err") — nothing was judged"
# a process's cwd comes from lsof — on PATH, else /usr/sbin/lsof (macOS keeps it there, and a PATH without /usr/sbin
# hid it: every planted pid read as "cwd unknown" = busy; cross/three-env-matrix.md env 5) — else from /proc (a bare
# Linux runner). With neither the guard cannot be judged: refused, but only when there is a pid to judge.
# LAND_LSOF_FALLBACK / LAND_PROC_DIR replace the two fixed paths for the self-test's rehearsal of a host with neither.
LSOF="$(command -v lsof 2>/dev/null)"; LSOF_FB="${LAND_LSOF_FALLBACK:-/usr/sbin/lsof}"; PROCD="${LAND_PROC_DIR:-/proc}"
[[ -z "$LSOF" && -x "$LSOF_FB" ]] && LSOF="$LSOF_FB"
[[ -n "$PIDS" && -z "$LSOF" && ! -d "$PROCD" ]] && die "the busy scan cannot read a process's cwd: no lsof (on PATH or $LSOF_FB) and no $PROCD — nothing was judged"
for pid in $PIDS; do
  cwd=""; [[ -n "$LSOF" ]] && cwd="$("$LSOF" -a -d cwd -p "$pid" -Fn 2>/dev/null | awk '!f && sub(/^n/, "") {print; f=1}')"
  # no lsof (a bare Linux runner): /proc holds the same answer
  [[ -z "$cwd" && -e "$PROCD/$pid/cwd" ]] && cwd="$(cd "$PROCD/$pid/cwd" 2>/dev/null && pwd -P)"
  cmd="$(ps -o command= -p "$pid" 2>/dev/null)"
  # busy = its cwd is in this tree, or its command line names this tree (an unknown cwd counts as busy)
  if [[ -z "$cwd" || "$cwd/" == "$ROOT/"* || "$cmd " == *"$ROOT/"* || "$cmd " == *"$ROOT "* ]]; then BUSY="$BUSY pid $pid (${cmd:0:110}…; cwd ${cwd:-unknown})"
  else echo "  note    pid $pid (${cmd:0:60}…) runs in $cwd and does not name this tree: ignored"; fi
done
if [[ -n "$BUSY" ]]; then echo "  busy    a gate / probe / A/B arm runs in this tree:$BUSY"; else echo "  host    no gate / probe / A/B arm process in this tree"; fi
# diff-index --quiet: 0 = nothing staged, 1 = staged; anything else is a failed check, not "staged" or "clean"
git diff-index --cached --quiet HEAD -- 2>"$TMPD/child.err"; IRC=$?
case "$IRC" in
  0) echo "  index   nothing staged";;
  1) STAGED=1; SN="$(git diff-index --cached --name-only HEAD -- 2>"$TMPD/child.err")" || die "git diff-index (the staged names) failed: $(head -1 "$TMPD/child.err") — nothing was judged"
     echo "  index   HAS STAGED CHANGES: $(head -5 <<<"$SN" | tr '\n' ' ')";;
  *) die "git diff-index (the index check) failed (status $IRC): $(head -1 "$TMPD/child.err") — nothing was judged";;
esac
emit_manifest > "$TMPD/manifest.json" 2> "$TMPD/manifest.err" || die "manifest generation failed (node): $(head -1 "$TMPD/manifest.err")"
[[ ! -e "$MANIFEST" || -r "$MANIFEST" ]] || die "--manifest: cannot read $MANIFEST_ARG (permission denied)"
if [[ ! -f "$MANIFEST" ]]; then err "manifest MISSING: $MANIFEST_ARG — run land-units.sh --emit-manifest"
elif cmp -s "$MANIFEST" "$TMPD/manifest.json"; then echo "  manifest in sync with the tables (${MANIFEST_ARG##*/}, sha256 $(sha256_of "$MANIFEST" | cut -c1-12)…)"
else err "manifest DRIFT: $MANIFEST_ARG differs from the tables — regenerate with --emit-manifest (never hand-edit)"; fi

# ── agreement with the plan of record (--exp; GENERATED by the plan builder) names the same units ──────────────────────
# The plan is read as JSON whatever its file name (require() would pick a loader by extension: a non-.json name gave a
# stack trace, an empty .txt an empty module). Every SELECTED lane must be a lane of the plan: a plan that lacks it (an
# empty object, the manifest, another wave's plan) would otherwise "agree" by walking only its own lanes.
SELLANES=""; for i in "${SELIDX[@]}"; do [[ " $SELLANES " == *" ${LANE[i]} "* ]] || SELLANES="$SELLANES ${LANE[i]}"; done
LU_TABLE="$TABLE" LU_HOLD="$HOLD" LU_DIRP="$LANEDIR_PREFIX" LU_SEL="$SELLANES" LU_EXPNAME="${EXP_ARG##*/}" node - "$PLANJSON" > "$TMPD/plan.txt" 2>&1 <<'JS' || die "the plan agreement (node) failed: $(head -1 "$TMPD/plan.txt") — nothing was judged"
// ONE catch-all: a file that does not parse, or parses to a shape the walk below cannot read (null, a lane that is not an
// object, …), is one ERR line naming --exp, then BAD — never a stack spread over several "could not be read" lines.
try {
const e = JSON.parse(require("fs").readFileSync(process.argv[2], "utf8"));
const planLanes = new Set(Object.keys(e.lanes || {}).map(n => n.split("-")[0]));
let missing = 0;
for (const L of process.env.LU_SEL.split(" ").filter(Boolean)) if (!planLanes.has(L)) { missing++; console.log(`ERR\tthe plan has no lane ${L} (selected from the table) — is --exp this wave's plan?`); }
const held = (process.env.LU_HOLD || "").split(",").filter(Boolean), dirp = process.env.LU_DIRP;
const rows = process.env.LU_TABLE.split("\n").map(l => l.trim()).filter(l => l && !l.startsWith("#")).map(l => l.split("|").map(x => x.trim()));
const mine = rows.map(([, lane, slug, unit, , , , rev, kind]) => ({lane, slug, unit, rev: rev.split(","), kind}));
const cont = new Set(mine.filter(u => u.kind === "contingency").map(u => u.unit));
let bad = missing; const out = (k, s) => { if (k === "ERR") bad++; console.log(`${k}\t${s}`); };
for (const [name, l] of Object.entries(e.lanes || {})) {
  const L = name.split("-")[0], plan = {...(l.revertUnits || {}), ...(l.contingencyUnits || {})};
  // a landed contingency or a held unit (the plan's heldUnits, e.g. --go-small, or --hold) rewrites its partners' revertOrders
  const drop = new Set([...cont, ...Object.keys(l.heldUnits || {}), ...held.filter(h => h.startsWith(L + ":")).map(h => h.split(":")[1])]);
  const strip = a => a.filter(u => !drop.has(u)).join(",");
  for (const [u, spec] of Object.entries(plan)) {
    const m = mine.find(x => x.lane === L && x.unit === u);
    if (!m) { out("ERR", `the plan's ${L} ${u} has no row in the ORDER table`); continue; }
    if (`${dirp}${m.slug}` !== l.dir) out("ERR", `${L}: the plan's lane dir ${l.dir} is not ${`${dirp}${m.slug}`.split("/").pop()}`);
    if (strip(spec.revertOrder || []) !== strip(m.rev)) out("ERR", `${L} ${u}: revertOrder plan [${spec.revertOrder}] vs table [${m.rev}]`);
  }
  for (const u of Object.keys(l.heldUnits || {})) if (!held.includes(`${L}:${u}`)) out("ERR", `the plan HOLDS ${L} ${u} (${String(l.heldUnits[u]).slice(0, 60)}…): land with --hold ${L}:${u}`);
  for (const m of mine.filter(x => x.lane === L)) if (!(m.unit in plan) && !((l.heldUnits || {})[m.unit])) out("ERR", `the table's ${L} ${m.unit} is not a unit of the plan`);
}
const n = Object.values(e.lanes || {}).reduce((a, l) => a + Object.keys(l.revertUnits || {}).length, 0);
out(bad ? "BAD" : "OK", `${n} plan revert units (+ ${Object.values(e.lanes || {}).reduce((a, l) => a + Object.keys(l.contingencyUnits || {}).length, 0)} contingency) agree with the table: lane dirs, unit names, revertOrders`);
} catch (err) { console.log(`ERR\t--exp ${process.env.LU_EXPNAME} is not a JSON plan: ${String(err && err.message).split("\n")[0]}`); console.log("BAD\t-"); }
JS
PV=0   # the agreement ends in exactly one OK or BAD line; without one, node did not finish: no verdict (verify2 m4)
while IFS=$'\t' read -r k msg; do case "$k" in ERR) err "plan: $msg";; OK) PV=1; echo "  plan    $msg (${EXP_ARG##*/})";; BAD) PV=1;; *) err "plan agreement could not be read: $k $msg";; esac; done < "$TMPD/plan.txt"
(( PV )) || die "the plan agreement (node) ended without a verdict line — its output: $( [[ -s "$TMPD/plan.txt" ]] && head -1 "$TMPD/plan.txt" || echo '(empty)')"

# ── records ─────────────────────────────────────────────────────────────────────────────────────────────────────────────
echo; echo "RECORDS (committed first)"
RECDIRS=(); WITH_FA=0
for ((i=0; i<N; i++)); do (( SEL[i] )) || continue; d="$(dir_of $i)"; [[ " ${RECDIRS[*]-} " == *" $d "* ]] || RECDIRS+=("$d"); [[ -n "$FORCE_ADD" && "${LANE[i]}" == "$FA_LANE" ]] && WITH_FA=1; done
NOW=$(date +%s); FRESH=""
# files of a dir written less than freshSecs ago, in find order — mtimes from node (portable; no BSD/GNU stat split).
# Names travel NUL-separated (a newline in a name is one name; it is printed with the newline as \n). A file find listed
# but that is gone by the stat — a writer's temp file renamed away, the very race this guard exists for — counts as
# fresh, as the frozen copy's per-file stat did; any other failure is ONE stderr line and a non-zero status, which the
# caller turns into exit 2: a failed scan once read as "nothing fresh" and the landing went on (verify3 S1).
fresh_in() { find "$1" -type f -print0 | LU_NOW="$NOW" LU_SECS="$FRESH_SECS" node -e '
try {
  const fs = require("fs"); const now = Number(process.env.LU_NOW), secs = Number(process.env.LU_SECS);
  for (const f of fs.readFileSync(0, "utf8").split("\0").filter(Boolean)) {
    let m; try { m = Math.floor(fs.statSync(f).mtimeMs / 1000); } catch (err) { if (err && err.code === "ENOENT") m = now; else throw err; }
    if (now - m < secs) console.log(f.split("\n").join("\\n"));
  }
} catch (err) { console.error(String(err && err.message).split("\n")[0]); process.exit(1); }'; }
for d in "${RECDIRS[@]}"; do
  if [[ ! -d "$d" ]]; then err "lane dir MISSING: $d/"; continue; fi
  nf="$(find "$d" -type f 2>"$TMPD/child.err" | wc -l | tr -d ' ')" || die "cannot list the lane dir $d/ (find): $(head -1 "$TMPD/child.err") — nothing was judged"
  [[ -f "$d/_note.md" ]] || err "lane note MISSING: $d/_note.md (every unit commit's body points at it)"
  [[ ! -f "$d/_note.md" || -r "$d/_note.md" ]] || die "cannot read $d/_note.md (permission denied) — nothing was judged"
  st="$( [[ -f "$d/_note.md" ]] && grep -E '^STATUS:' "$d/_note.md" | tail -1)"
  # a limit-killed or PARTIAL lane never lands — resume it, then re-cut
  [[ "$st" == "STATUS: COMPLETE"* ]] || err "$d/_note.md: ${st:-no STATUS line} — a lane lands only on STATUS: COMPLETE (resume a killed / PARTIAL lane first: PLAN §8 step 3)"
  [[ -f "$d/_note.md" ]] && ! grep -qE '^TREES:' "$d/_note.md" && err "$d/_note.md has no TREES: line (written FIRST: the worktree a resumed lane re-opens, and where beforeEveryDeviceRun stops Gradle)"
  # every delivered patch is named, with its sha256, on a `patch:` line written after the final restore — a stale
  # dead-attempt patch, or a patch re-cut after the note, is refused
  if [[ -f "$d/_note.md" ]]; then
    # fix-S1-<U>.patch for each unit U of the lane is known too (the S1 fixes, landed by the orchestrator after the units)
    PL="$(find "$d" -maxdepth 1 -type f -name '*.patch' 2>"$TMPD/child.err" | sort)" || die "cannot list the patches of $d/ (find): $(head -1 "$TMPD/child.err") — nothing was judged"
    PN="$(grep -E '^patch: ' "$d/_note.md" 2>"$TMPD/child.err")"; (( $? <= 1 )) || die "cannot read the patch: lines of $d/_note.md (grep): $(head -1 "$TMPD/child.err") — nothing was judged"
    known=" $(for ((k=0; k<N; k++)); do [[ "$(dir_of $k)" == "$d" ]] && { [[ "${UPATCH[k]}" != - ]] && printf '%s ' "${UPATCH[k]}"; printf 'fix-S1-%s.patch ' "${UNIT[k]}"; for sp in $(csv "${SEAMSPEC[k]}"); do printf '%s ' "${sp%@*}"; done; }; done)"
    while IFS= read -r pf; do [[ -n "$pf" ]] || continue; b="${pf##*/}"
      [[ "$known" == *" $b "* ]] || err "$pf is not a patch the ORDER table names for this lane (a stale dead-attempt patch? delete it)"
      # the note's line for this patch, matched as a literal prefix (a sed pattern built from the file name would read a
      # regex-special unit name such as U[1] as a pattern), then exactly 64 lowercase hex; the last such line wins
      want="$(LU_P="patch: $b sha256 " awk 'BEGIN{p=ENVIRON["LU_P"]} substr($0,1,length(p))==p {r=substr($0,length(p)+1); if (length(r)==64 && r !~ /[^0-9a-f]/) w=r} END{print w}' "$d/_note.md")"
      have="$(sha256_of "$pf")"
      if [[ -z "$want" ]]; then err "$d/_note.md names no 'patch: $b sha256 <64 hex>' line (write it after the final restore)"
      elif [[ "$want" != "$have" ]]; then err "$pf sha256 $have differs from the note's $want (re-cut after the note, or a stale copy)"; fi
    done <<<"$PL"
    [[ -n "$PN" ]] && while read -r _ b _ _; do [[ -f "$d/$b" ]] || err "$d/_note.md names $b, which is not in the lane dir"; done <<<"$PN"
  fi
  IGN="$(git ls-files --others --ignored --exclude-standard -- "$d" 2>"$TMPD/child.err")" || die "git ls-files (the ignored-files scan of $d/) failed: $(head -1 "$TMPD/child.err") — nothing was judged"
  ign="$(head -20 <<<"$IGN")"
  [[ -n "$ign" ]] && warn "$d holds gitignored files the records commit will NOT carry (lane evidence of record is .txt, or force-added): $(echo "$ign" | tr '\n' ' ')"
  FO="$(fresh_in "$d" 2>"$TMPD/child.err")" || die "the freshness scan of $d/ (find | node) failed: $(head -1 "$TMPD/child.err") — nothing was judged"
  while IFS= read -r f; do [[ -n "$f" ]] && FRESH="$FRESH $f"; done <<<"$FO"
  echo "  ok      $d/  ($nf files)"
done
[[ -n "$FRESH" ]] && warn "written less than ${FRESH_SECS}s ago (an instrument may still be writing; the landing refuses):$FRESH"
if (( WITH_FA && ! CONT )); then while IFS= read -r f; do
  if [[ -f "$f" ]]; then echo "  ok      force-add $f$(git ls-files --error-unmatch -- "$f" >/dev/null 2>&1 && echo ' (already tracked)')"; else err "force-add MISSING: $f (the tables' [FORCE_ADD])"; fi
done <<<"$FORCE_ADD"; fi

# ── optional units that delivered no patch: their files must already be tracked at HEAD (else they would never land) ──
HDR=0
for ((i=0; i<N; i++)); do [[ "${WHY[i]}" == "optional, no patch"* ]] || continue
  (( HDR++ )) || { echo; echo "OPTIONAL UNITS WITH NO PATCH (their files must already be tracked at HEAD)"; }
  for f in $(optfiles_of "$(key_of $i)"); do
    if ! git ls-files --error-unmatch -- "$f" >/dev/null 2>&1; then err "$(key_of $i) delivered no patch and $f is NOT tracked at HEAD — commit it with the plan / gate records before landing, or deliver $(dir_of $i)/${UPATCH[i]} (after removing the loose copy)"
    elif [[ "$(git hash-object -- "$f" 2>/dev/null)" != "$(git rev-parse -q --verify "HEAD:$f")" ]]; then warn "$(key_of $i) delivered no patch but $f differs from HEAD on disk (a re-execution not delivered?)"
    else echo "  ok      $(key_of $i) (optional, no patch): $f tracked at HEAD"; fi
  done
done

# ── patches: presence, the paths each one names, and the delivery rules ────────────────────────────────────────────────
echo; echo "PATCHES (each: present · parsed · its paths · the rules · alone on the current tree)"
TOUCH="$TMPD/touches.tsv"; : > "$TOUCH"      # idx \t patch \t path \t created(1/0) \t kind(unit/seam)
SERIES=(); SERIES_I=(); MISSING=0
for i in "${SELIDX[@]}"; do
  for p in $(patches_of "$i"); do
    if [[ ! -f "$p" ]]; then err "MISSING $p   ($(key_of $i))"; MISSING=$((MISSING+1)); continue; fi
    SERIES+=("$p"); SERIES_I+=("$i")
  done
done
for ((s=0; s<${#SERIES[@]}; s++)); do
  p="${SERIES[s]}"; i="${SERIES_I[s]}"; base="${p##*/}"; pk=unit; [[ "$base" == seam-* ]] && pk=seam
  if ! git apply --numstat "$p" > "$TMPD/numstat" 2>"$TMPD/apply.err" || ! git apply --summary "$p" > "$TMPD/summary" 2>>"$TMPD/apply.err"; then
    err "UNPARSEABLE $p: $(head -2 "$TMPD/apply.err" | tr '\n' ' ')"; continue; fi
  grep -qE '^(rename|copy) (from|to) ' "$p" && err "$p carries a rename / copy — deliver it as a delete + a create"
  [[ -s "$TMPD/numstat" ]] || err "$p is EMPTY (no file changes)"
  sed -n 's/^ create \(mode [0-7]* \)\{0,1\}//p' "$TMPD/summary" > "$TMPD/creates"
  while IFS=$'\t' read -r _a _d path; do
    [[ -n "$path" ]] || continue
    c=0; grep -qxF -- "$path" "$TMPD/creates" && c=1
    printf '%s\t%s\t%s\t%s\t%s\n' "$i" "$p" "$path" "$c" "$pk" >> "$TOUCH"
  done < "$TMPD/numstat"
done
for ((s=0; s<${#SERIES[@]}; s++)); do
  p="${SERIES[s]}"; i="${SERIES_I[s]}"; base="${p##*/}"
  printf '  %-62s %s\n' "${p#$R/}" "($(key_of $i))"
  # the touched paths go out through the checked printf (awk writing stdout itself would fail unseen)
  tp="$(awk -F'\t' -v p="$p" '$2==p {print "            " ($4=="1" ? "+ " : "~ ") $3}' "$TOUCH")"; [[ -n "$tp" ]] && printf '%s\n' "$tp"
  # a seam patch: exactly its registered seam file among the seam files; a unit patch: no seam file at all
  if [[ "$base" == seam-* ]]; then
    tok=""; for sp in $(csv "${SEAMSPEC[i]}"); do [[ "${sp%@*}" == "$base" ]] && tok="${sp#*@}"; done; want="$(seamfile_of_tok "$tok")"
    awk -F'\t' -v p="$p" -v w="$want" '$2==p && $3==w {f=1} END{exit !f}' "$TOUCH" || err "$p does not touch its registered seam file $want"
    for sf in $SEAMS_ALL; do [[ "$sf" == "$want" ]] && continue
      awk -F'\t' -v p="$p" -v w="$sf" '$2==p && $3==w {f=1} END{exit !f}' "$TOUCH" && err "$p touches a second seam file $sf (one seam file per seam patch)"; done
  else
    for sf in $SEAMS_ALL; do awk -F'\t' -v p="$p" -v w="$sf" '$2==p && $3==w {f=1} END{exit !f}' "$TOUCH" && err "$p (a unit patch) edits the seam file $sf — seams travel only as seam-<n>.patch"; done
  fi
  # no patch writes into a lane records dir (those belong to the records commit)
  for sl in "${SLUG[@]}"; do awk -F'\t' -v p="$p" -v d="$LANEDIR_PREFIX$sl/" '$2==p && index($3,d)==1 {print $3; f=1} END{exit !f}' "$TOUCH" > "$TMPD/rec" && err "$p writes into the lane records dir: $(tr '\n' ' ' < "$TMPD/rec")"; done
  [[ -n "$FORCE_ADD" ]] && while IFS= read -r fa; do awk -F'\t' -v p="$p" -v w="$fa" '$2==p && $3==w {f=1} END{exit !f}' "$TOUCH" && err "$p touches $fa, which the records commit force-adds"; done <<<"$FORCE_ADD"
  # stacked: a path an earlier patch of the series also touches (then "alone" may fail by construction)
  stk="$(awk -F'\t' -v p="$p" 'FNR==NR {if ($2==p) mine[$3]=1; next} $2==p {exit} ($3 in mine) {print $3 " (" $1 ")"}' "$TOUCH" "$TOUCH" | sort -u)"
  stacked=""; while IFS= read -r x; do [[ -n "$x" ]] || continue; xi="${x##*(}"; xi="${xi%)}"; stacked="$stacked ${x%% (*} on $(key_of "$xi");"; done <<<"$stk"
  if git apply --check --whitespace=nowarn "$p" 2>"$TMPD/apply.err"; then echo "            alone: applies on the current tree${stacked:+ (stacked:$stacked)}"
  elif [[ -n "$stacked" ]]; then echo "            alone: does not apply on the current tree — STACKED (expected; the cumulative check decides):$stacked"
  else err "$p does NOT apply on the current tree and stacks on nothing: $(head -2 "$TMPD/apply.err" | tr '\n' ' ')"; fi
done
# cross-lane: one path, two lanes — only the registered shared seam / test files
awk -F'\t' 'FNR==NR {lane[$1]=$2; next} {k=$3; l=lane[$1]; if (!(k SUBSEP l in seen)) {seen[k SUBSEP l]=1; n[k]++; who[k]=who[k] " " l}} END {for (k in n) if (n[k]>1) print k "\t" who[k]}' \
  <(for ((i=0; i<N; i++)); do printf '%s\t%s\n' "$i" "${LANE[i]}"; done) "$TOUCH" | sort > "$TMPD/xlane"
while IFS=$'\t' read -r path who; do [[ -n "$path" ]] || continue
  [[ " $SHARED_OK " == *" $path "* ]] && echo "  shared  $path:$who (registered shared file)" || err "two lanes touch $path:$who — not a registered shared file (briefs-audit §1: 0 paths owned by two lanes)"
done < "$TMPD/xlane"
# within one unit: its unit patch and its seam patch never touch one path
awk -F'\t' '{k=$1 SUBSEP $3; if ((k in kind) && kind[k]!=$5) print $1 "\t" $3; kind[k]=$5}' "$TOUCH" | sort -u > "$TMPD/inunit"
while IFS=$'\t' read -r i path; do [[ -n "$path" ]] && err "$(key_of "$i"): its unit patch and its seam patch both touch $path — deliver that path in one of them"; done < "$TMPD/inunit"

# ── every touched path is clean, judged by the FIRST patch that touches it (read-only: hash-object without -w) ─────────
echo; echo "TOUCHED PATHS (clean at HEAD on the current tree; a created path absent)"
DIRTY=0; : > "$TMPD/export.list"
awk -F'\t' '!($3 in s) {s[$3]=1; print $3 "\t" $4}' "$TOUCH" > "$TMPD/first"
while IFS=$'\t' read -r path c; do
  if (( c )); then
    if [[ -e "$path" || -L "$path" ]]; then err "$path exists on disk, but its first patch CREATES it (a lane copied it in? the patch is the record — the landing refuses)"; DIRTY=1
    elif git cat-file -e "HEAD:$path" 2>/dev/null; then err "$path is tracked at HEAD, but its first patch CREATES it (cut on the wrong base)"; DIRTY=1; fi
  else
    hb="$(git rev-parse -q --verify "HEAD:$path" 2>/dev/null)"
    if [[ -z "$hb" ]]; then err "$path is not tracked at HEAD, but its first patch MODIFIES it"; DIRTY=1; continue; fi
    echo "$path" >> "$TMPD/export.list"
    wb="$(git hash-object -- "$path" 2>/dev/null)"; ib="$(git ls-files -s -- "$path" | awk '!f {print $2; f=1}')"
    [[ "$wb" == "$hb" ]] || { err "$path is MODIFIED in the working tree (a lane edited the shared tree? the landing never rewinds it — refuses)"; DIRTY=1; }
    [[ "$ib" == "$hb" ]] || { err "$path is STAGED differently from HEAD"; DIRTY=1; }
  fi
done < "$TMPD/first"
if [[ ! -s "$TMPD/first" ]]; then echo "  n/a     no delivered patch names a path yet"
elif (( ! DIRTY )); then echo "  ok      $(wc -l < "$TMPD/first" | tr -d ' ') paths ($(awk -F'\t' '$2==1' "$TMPD/first" | wc -l | tr -d ' ') created, the rest clean at HEAD $HEADSHA)"; fi

# ── the whole series, cumulatively, on the current tree: ONE concatenated input to `git apply --check` ────────────────
echo; echo "CUMULATIVE (the series in landing order, \`git apply --check\` of one concatenated input on the current tree)"
CUM_OK=0
if (( MISSING )); then echo "  skipped: $MISSING patch(es) missing — the series is incomplete (check a delivered subset with --only / --hold)"
elif (( ${#SERIES[@]} == 0 )); then echo "  nothing to check"
else
  : > "$TMPD/series.patch"; CUM_OK=1
  for ((s=0; s<${#SERIES[@]}; s++)); do
    cat "${SERIES[s]}" >> "$TMPD/series.patch"; [[ -n "$(tail -c1 "${SERIES[s]}")" ]] && echo >> "$TMPD/series.patch"
    if ! git apply --check --whitespace=nowarn "$TMPD/series.patch" 2>"$TMPD/apply.err"; then
      err "the series STOPS at ${SERIES[s]#$R/} ($(key_of "${SERIES_I[s]}")): $(head -2 "$TMPD/apply.err" | tr '\n' ' ') — re-cut it on the tree holding every patch before it"; CUM_OK=0; break; fi
  done
  (( CUM_OK )) && echo "  ok      ${#SERIES[@]} patches apply in order on $HEADSHA (+ the records commit, which touches no patched path)"
fi

# ── revert dry-runs in an EXPORT TREE (copies of the touched files in $TMPD; git apply as a plain patch tool) ─────────
echo; echo "REVERT DRY-RUNS (every selected unit's revertOrder, reverse-applied on the fully landed series; export tree)"
if (( NOREV )); then echo "  skipped (--no-revert-dry-runs)"
elif (( ! CUM_OK )); then echo "  skipped: the forward series is not clean"
else
  EXB="$TMPD/export/landed"; mkdir -p "$EXB"
  if [[ -s "$TMPD/export.list" ]]; then tar -cf - -T "$TMPD/export.list" 2>"$TMPD/child.err" | (cd "$EXB" && tar -xf -) 2>>"$TMPD/child.err" || die "the export-tree copy (tar) failed: $(head -1 "$TMPD/child.err") — nothing was judged"; fi
  FWD=1; for ((s=0; s<${#SERIES[@]}; s++)); do
    (cd "$EXB" && exp_git apply --whitespace=nowarn "$ROOT/${SERIES[s]}") 2>"$TMPD/apply.err" || { err "export replay disagrees with the cumulative check at ${SERIES[s]}: $(head -1 "$TMPD/apply.err")"; FWD=0; break; }
  done
  if (( FWD )); then
    for i in "${SELIDX[@]}"; do
      chain=""; for u in $(csv "${REV[i]}"); do j=$(idx "${LANE[i]}:$u"); (( SEL[j] )) && chain="$chain $j"; done
      W="$TMPD/export/work"; rm -rf -- "$W"; cp -Rp "$EXB" "$W" 2>"$TMPD/child.err" || die "the export-tree copy (cp) failed: $(head -1 "$TMPD/child.err") — nothing was judged"; ok=1; at=""
      for j in $chain; do
        for p in $(patches_of "$j" | sed -n '1!G;h;$p'); do   # reverse: the seam(s) first, the unit patch last
          (cd "$W" && exp_git apply -R --whitespace=nowarn "$ROOT/$p") 2>"$TMPD/apply.err" || { ok=0; at="$(key_of "$j") ${p##*/}: $(head -1 "$TMPD/apply.err")"; break 2; }
        done
      done
      names=""; for j in $chain; do names="$names ${UNIT[j]}"; done
      # the units the tables tag (by lane or by L:U) carry the C12 label wave 55's records print
      c12=""; for tg in $C12; do [[ "$tg" == "${LANE[i]}" || "$tg" == "$(key_of $i)" ]] && c12="  (C12)"; done
      if (( ok )); then printf '  ok      %-15s revert [%s ] reverse-applies on the landed series%s\n' "$(key_of $i)" "$names" "$c12"
      else err "$(key_of $i) revert [$names ] FAILS on the landed series at $at$c12"; fi
    done
  fi
fi

# ── the contingency on top (informational in a normal --check) ─────────────────────────────────────────────────────────
if (( ! CONT )); then echo; echo "CONTINGENCY (not landed by this run)"; nc=0
  for ((i=0; i<N; i++)); do [[ "${KIND[i]}" == contingency ]] || continue
    [[ -z "$ONLY" || ",$ONLY," == *",${LANE[i]},"* ]] || continue; nc=$((nc+1))
    have=1; for p in $(patches_of "$i"); do [[ -f "$p" ]] || have=0; done
    if (( ! have )); then echo "  note    $(key_of $i) (contingency): not delivered — expected until the stage-1 probe prints its trigger"
    elif (( CUM_OK )); then cp "$TMPD/series.patch" "$TMPD/series.cont.patch"
      for p in $(patches_of "$i"); do cat "$p" >> "$TMPD/series.cont.patch"; done
      git apply --check --whitespace=nowarn "$TMPD/series.cont.patch" 2>/dev/null && echo "  ok      $(key_of $i) (contingency) applies on top of the series" \
        || warn "$(key_of $i) (contingency) does NOT apply on top of the landed series — re-cut before --contingency"
    fi
  done
  (( nc )) || echo "  none in the selected lanes"
fi

echo
if (( CHECK )); then
  echo "SUMMARY  $ERRS error(s), $WARNS warning(s) — $( ((ERRS)) && echo 'NOT landable as is' || echo 'landable') (--check touched nothing: no checkout, no rm, no apply on the tree)"
  (( ERRS )) && { VERDICT=1; exit 1; }; DONE=1; exit 0
fi

# ════════════════════════════════════════════════ THE LANDING ════════════════════════════════════════════════════════
(( ERRS )) && die "the preflight found $ERRS error(s) — nothing was touched" 1
[[ -n "$BUSY" ]] && die "a gate / probe / A/B arm runs in this tree — refusing (nothing was touched)"
[[ -n "${STAGED:-}" ]] && die "the index has staged changes — refusing (nothing was touched)"
[[ -n "$FRESH" ]] && die "lane files were written less than ${FRESH_SECS}s ago — refusing (nothing was touched)"
echo "LANDING on $ROOT ($BRANCH $HEADSHA)"
# the landing's report must reach its reader: a lost report before the first commit is a refusal, after one a stop
(( WFAIL )) && die "$LOST — nothing was touched"
# wstop <where it stopped>: stdout broke after a commit — stop between units (each landed unit is whole), exit 3, resumable
wstop() { (( WFAIL )) || return 0; die "$LOST — stopped at: $1 (HEAD $(git rev-parse --short HEAD 2>/dev/null)); the units after it are not landed: resume with --from" 3; }
LANDING=1
n=0
staged_is() { # <expected-paths-file>: the staged set equals it exactly
  git diff-index --cached --name-only HEAD -- | sort > "$TMPD/staged"; sort -u "$1" > "$TMPD/expected"; cmp -s "$TMPD/staged" "$TMPD/expected"; }

# 00 records
tree_mut git add -- "${RECDIRS[@]}" || die "git add of the lane records failed (nothing committed; unstage with: git reset -q -- ${RECDIRS[*]})" 3
(( WITH_FA && ! CONT )) && { tree_mut git add -f -- $(echo "$FORCE_ADD" | tr '\n' ' ') || die "force-add failed (unstage with: git reset -q -- <paths>)" 3; }
if git diff-index --cached --quiet HEAD --; then
  (( FROMI >= 0 || CONT )) && { echo "skip 00  records: the lane dirs hold nothing new"; wstop "records skipped, nothing landed yet"; } || die "the records commit is EMPTY — the lane dirs are already committed (resume with --from <L:U>)" 3
else
  # -z: raw path bytes (the default C-quotes a non-ASCII name, which then never equals its lane dir prefix)
  RECS="$(git diff-index -z --cached --name-only HEAD -- 2>"$TMPD/child.err" | tr '\0' '\n')" || die "git diff-index (the records filter) failed: $(head -1 "$TMPD/child.err") (staged, uncommitted: unstage with git reset -q -- ${RECDIRS[*]})" 3
  bad="$(printf '%s\n' "$RECS" | awk -v dirs="${RECDIRS[*]}" -v force="$(echo "$FORCE_ADD" | tr '\n' ' ')" 'BEGIN{nd=split(dirs,D," "); nf=split(force,F," ")} {ok=0; for(k=1;k<=nd;k++) if (index($0, D[k] "/")==1) ok=1; for(k=1;k<=nf;k++) if ($0==F[k]) ok=1; if(!ok) print}')"
  [[ -z "$bad" ]] || die "the records commit would carry non-record paths: $bad (unstage with: git reset -q -- <paths>)" 3
  tree_mut git commit -q -m "$RECORDS_SUBJECT" -m "$RECORDS_BODY Lane dirs: ${RECDIRS[*]}$( ((WITH_FA && ! CONT)) && printf '%s' "$FA_NOTE")." -m "$CO" \
    || die "git commit of the records failed (staged, uncommitted: unstage with git reset -q -- ${RECDIRS[*]})" 3
  printf 'ok 00  %s  %s\n' "$(git rev-parse --short HEAD)" "$RECORDS_SUBJECT"; wstop "the records commit landed"
fi

# 01..: one commit per unit
restore_unit() { # reverse-apply what this unit applied (LIFO); the tree returns to the last landed commit
  local k p
  for ((k=${#APPLIED[@]}-1; k>=0; k--)); do p="${APPLIED[k]}"
    tree_mut git apply --index -R --whitespace=nowarn "$p" 2>/dev/null || { echo "RESTORE FAILED at $p — restore by hand: git apply --index -R $(printf '%s ' "${APPLIED[@]}" | awk '{for(i=NF;i>0;i--) printf "%s ", $i}')" >&2; exit 3; }
  done
  git diff-index --cached --quiet HEAD -- && echo "restored: the unit's patches reverse-applied; HEAD $(git rev-parse --short HEAD), nothing staged" >&2
}
for i in "${SELIDX[@]}"; do
  APPLIED=(); awk -F'\t' -v i="$i" '$1==i {print $3}' "$TOUCH" > "$TMPD/unit.paths"
  for p in $(patches_of "$i"); do
    git apply --index --check --whitespace=nowarn "$p" 2>"$TMPD/apply.err" || { echo "STOP at $(key_of $i): $p does not apply: $(head -2 "$TMPD/apply.err" | tr '\n' ' ')" >&2; restore_unit; exit 3; }
    tree_mut git apply --index --whitespace=nowarn "$p" || { echo "STOP at $(key_of $i): git apply --index $p failed" >&2; restore_unit; exit 3; }
    APPLIED+=("$p")
  done
  if [[ "${GROUP[i]}" != "-" ]]; then   # the rest of the group must apply on top of this unit before it is committed
    : > "$TMPD/group.patch"; for ((j=i+1; j<N; j++)); do [[ "${GROUP[j]}" == "${GROUP[i]}" ]] || continue; for p in $(patches_of "$j"); do cat "$p" >> "$TMPD/group.patch"; done; done
    if [[ -s "$TMPD/group.patch" ]] && ! git apply --check --whitespace=nowarn "$TMPD/group.patch" 2>/dev/null; then
      echo "STOP at $(key_of $i): the rest of group ${GROUP[i]} does not apply on top of it — never land it alone" >&2; restore_unit; exit 3; fi
  fi
  [[ "${LAND_FAULT_AT:-}" == "$(key_of $i)" ]] && { echo "STOP at $(key_of $i): LAND_FAULT_AT (rehearsal fault knob)" >&2; restore_unit; exit 3; }
  staged_is "$TMPD/unit.paths" || { echo "STOP at $(key_of $i): the staged set differs from the paths its patches name:" >&2; diff "$TMPD/expected" "$TMPD/staged" >&2; restore_unit; exit 3; }
  shas=""; for p in $(patches_of "$i"); do shas="$shas ${p##*/} sha256 $(sha256_of "$p" | cut -c1-16)…;"; done
  body="Revert unit ${LANE[i]}-${UNIT[i]} ($(dir_of $i)/_note.md; $PLAN_REF). revertOrder: [$(echo "${REV[i]}" | sed 's/,/, /g')].${NOTE[i]:+ ${NOTE[i]}}"
  tree_mut git commit -q -m "${SUBJ[i]}" -m "$body" -m "Landed by $LANDED_BY (seq ${SEQ[i]}) from$shas" -m "$CO" \
    || { echo "STOP at $(key_of $i): git commit failed" >&2; restore_unit; exit 3; }
  n=$((n+1)); printf 'ok %s  %s  %s\n' "${SEQ[i]}" "$(git rev-parse --short HEAD)" "${SUBJ[i]}"; wstop "$(key_of $i) landed"
done
echo "landed $n unit commit(s) on $BRANCH: $HEADSHA..$(git rev-parse --short HEAD); working tree now:"
# the listing is informational (its status is not the engine's); it goes out through the checked printf
WT="$(git --no-optional-locks status --short)"; [[ -n "$WT" ]] && printf '%s\n' "$(head -20 <<<"$WT")"
DONE=1; exit 0   # landed (a report lost on these last lines is exit 3 from the trap: everything landed, nothing to resume)
