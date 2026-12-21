#!/usr/bin/env bash
# land-units.selftest.sh <scratch-dir> [<engine>] — rehearses tools/titan/land-units.sh on SYNTHETIC repositories and
# proves each of its guards can fail.
#
# Why this file exists: the wave-55 self-test (tools/titan/results/wave55-plan/land-units.selftest.sh, git blob
# 3d7d60d13517ec2f9b14aa8cb0addae62379aa65) ran `git worktree add` on the REAL repo, asserted on the shared tree's status
# and depended on live runtime files and wave-55 anchors. This port keeps its sections (A real path, B failure paths,
# C stacked series + revert dry-runs, D optional units + force-add, E note guards, G contingency) and adds R (argument
# refusals of the shared CLI), all on throwaway `git init` repos under <scratch-dir>, driven by the tables of a wave that
# does not exist (wave 97). It never runs git on the repo that holds it, writes nothing beside itself (the transcript
# goes to stdout) and runs the engine with a `pgrep` shim first on PATH that lists only the pids it planted — the busy
# guard counts a process whose cwd it cannot read as busy, and other test files start short-lived gate-driver.sh stubs.
#   LU_SELFTEST_ONLY="A B" runs only those sections. Exit 0 when every check passed, 1 otherwise, 2 on a setup error.
set -uo pipefail
export LC_ALL=C GIT_OPTIONAL_LOCKS=0
S="$(cd "${1:?usage: land-units.selftest.sh <scratch-dir> [<engine>]}" && pwd -P)" || exit 2
SELF="$0"; while [[ -L "$SELF" ]]; do lt="$(readlink "$SELF")"; [[ "$lt" == /* ]] || lt="$(dirname "$SELF")/$lt"; SELF="$lt"; done
HERE="$(cd "$(dirname "$SELF")" && pwd -P)"       # the real path, so HOLDER below is right when run through a link
LU="${2:-$HERE/land-units.sh}"; [[ -f "$LU" ]] || { echo "no engine at $LU" >&2; exit 2; }
HOLDER="$(cd "$HERE/../.." && pwd -P)"           # the repo holding this file: never touched, never a root
[[ "$S/" == "$HOLDER/"* ]] && { echo "scratch dir $S lies inside $HOLDER — refusing" >&2; exit 2; }
ONLY=" ${LU_SELFTEST_ONLY:-A B C D E G R} "; want() { [[ "$ONLY" == *" $1 "* ]]; }
REALGIT="$(command -v git)"; export GIT_CEILING_DIRECTORIES="$S"
mkdir -p "$S/shim" "$S/gitshim" "$S/tmp" "$S/plan"; export TMPDIR="$S/tmp"
# pgrep shim: only the pids this self-test planted ($S/planted, one per line) — never another session's processes —
# and only those whose command line matches the engine's own -f pattern, so a pattern regression still shows (B27)
cat > "$S/shim/pgrep" <<EOF
#!/bin/sh
[ "\$1" = "-f" ] && [ -s "$S/planted" ] || exit 1
st=1
while read -r p; do
  c="\$(ps -o command= -p "\$p" 2>/dev/null)"
  if [ -n "\$c" ] && printf '%s\n' "\$c" | grep -E "\$2" >/dev/null; then echo "\$p"; st=0; fi
done < "$S/planted"
exit \$st
EOF
chmod +x "$S/shim/pgrep"; : > "$S/planted"
export PATH="$S/shim:$PATH"
# a logging git shim (cwd, argv of every call, then the real git) for the read-only proof of --check
printf '#!/bin/sh\nprintf "%%s\\t%%s\\n" "$(pwd -P)" "$*" >> "${GITSHIM_LOG:?}"\nexec "%s" "$@"\n' "$REALGIT" > "$S/gitshim/git"; chmod +x "$S/gitshim/git"
PASS=0; FAIL=0
ok()  { PASS=$((PASS+1)); echo "PASS  $*"; }
bad() { FAIL=$((FAIL+1)); echo "FAIL  $*"; }
rc_is() { [[ "$1" == "$2" ]] && ok "$3 (exit $2)" || bad "$3: want exit $1, got $2"; }
has() { grep -qF -- "$2" "$1" && ok "$3" || bad "$3 — '$2' not in $(basename "$1")"; }
hasnt() { grep -qF -- "$2" "$1" && bad "$3 — '$2' found in $(basename "$1")" || ok "$3"; }
hasre() { grep -qE -- "$2" "$1" && ok "$3" || bad "$3 — /$2/ not in $(basename "$1")"; }
sha() { if command -v shasum >/dev/null 2>&1; then shasum -a 256 "$1" | cut -c1-64; else sha256sum "$1" | cut -c1-64; fi; }
# snap <repo> <out>: HEAD, the sha256 of THAT repo's index file and its status. --git-path prints a path relative to the
# repo (".git/index" for a git-init repo), so it is resolved against <repo>, never against the caller's cwd — else the
# hash would be of nothing, or of the index of whatever repo the self-test was started from.
snap() { local ix; ix="$(cd "$1" && git rev-parse --git-path index)" || exit 2; [[ "$ix" == /* ]] || ix="$1/$ix"
         [[ -f "$ix" ]] || { echo "setup: snap: no index file at $ix" >&2; exit 2; }
         { echo "HEAD $(git -C "$1" rev-parse HEAD)"; echo "index $(sha "$ix")"
           git -C "$1" status --short --untracked-files=all; } > "$2"; }
P=tools/titan/results; A="$P/wave97-alpha"; B="$P/wave97-beta"; G="$P/wave97-gamma"
TAB="$S/plan/wave97.landing.tables"; MAN="$S/plan/landing-manifest.json"; EXP="$S/plan/expectations.json"

# ── the synthetic wave: tables, plan, manifest ─────────────────────────────────────────────────────────────────────────
cat > "$TAB" <<'EOF'
# synthetic tables for a wave that does not exist (land-units self-test)
wave: 97
subjectPrefix: wave97
laneDirPrefix: tools/titan/results/wave97-
laneIds: L1 L2 L3
landedBy: tools/titan/land-units.sh
planRef: tools/titan/results/wave97-plan/PLAN.md §4
commitTrailer: Co-Authored-By: Synthetic Rehearsal <noreply@example.invalid>
freshSecs: 120
recordsSubject: wave97 lane records: synthetic (L1 alpha, L2 beta, L3 gamma)
recordsBody: Records, not code (synthetic rehearsal).
forceAddLane: L3
forceAddNote: ; plus the force-added out/ evidence file
c12: L1
seam.kt: src/Seam.kt
seam.swift: src/Seam.swift
sharedOk: src/Seam.kt src/Seam.swift
[ORDER]
01|L3|gamma|U1|unit-U1.patch|-|-|U1|optional|-|the optional planning file|OPTIONAL: tracked at HEAD when no patch.
02|L3|gamma|U2|unit-U2.patch|-|-|U2|unit|-|a gamma tool|Tooling.
03|L1|alpha|U1|unit-U1.patch|seam-1.patch@kt|-|U2,U1|unit|-|alpha one|revertOrder [U2, U1].
04|L1|alpha|U2|unit-U2.patch|seam-2.patch@kt|U1|U2|unit|-|alpha two|Seam 2 sits on seam 1's context.
05|L2|beta|U1|unit-U1.patch|-|-|U2,U1|unit|pair|beta one|Never without U2.
06|L2|beta|U2|-|seam-1.patch@kt|U1|U2,U1|unit|pair|beta two (seam only)|Never without U1.
07|L1|alpha|U1-b|unit-U1-b.patch|-|U1|U1-b|contingency|-|CONTINGENCY re-cut of U1|Lands only with --contingency L1:U1-b.
[OPTIONAL]
L3:U1 | docs/plan-a.txt
[CONSTRAINTS]
L3:U2 < L1:U1 | gamma tooling first
L1:U1 < L1:U2 | seam 1 then seam 2
L1:U2 < L2:U1 | alpha before beta
L2:U1 < L2:U2 | group pair
L1:U1 < L1:U1-b | the contingency sits on U1
[FORCE_ADD]
records/out/evidence.txt
[MANIFEST]
{"branch": "main", "sources": ["synthetic"]}
EOF
cat > "$EXP" <<'EOF'
{"lanes": {
 "L1-alpha": {"dir": "tools/titan/results/wave97-alpha", "revertUnits": {"U1": {"revertOrder": ["U2", "U1"]}, "U2": {"revertOrder": ["U2"]}}, "contingencyUnits": {"U1-b": {"revertOrder": ["U1-b"]}}},
 "L2-beta": {"dir": "tools/titan/results/wave97-beta", "revertUnits": {"U1": {"revertOrder": ["U2", "U1"]}, "U2": {"revertOrder": ["U2", "U1"]}}},
 "L3-gamma": {"dir": "tools/titan/results/wave97-gamma", "revertUnits": {"U1": {"revertOrder": ["U1"]}, "U2": {"revertOrder": ["U2"]}}}
}}
EOF
bash "$LU" --tables "$TAB" --manifest "$MAN" --emit-manifest > "$S/emit.txt" 2>&1 || { echo "setup: --emit-manifest failed"; cat "$S/emit.txt"; exit 2; }
lu() { bash "$LU" --tables "$TAB" --manifest "$MAN" --exp "$EXP" "$@"; }    # the engine with the synthetic wave's data

# ── throwaway repos: git init under $S, identity in THAT repo's config, never a worktree of the holder ──────────────────
mkrepo() { # <name> → prints the repo path; seeds the base tree and commits it
  local r="$S/$1"; [[ -e "$r" ]] && { echo "exists: $r" >&2; exit 2; }
  git init -q -b main "$r" || exit 2
  [[ "$(git -C "$r" rev-parse --show-toplevel)" == "$r" && "$r/" != "$HOLDER/"* ]] || { echo "not a scratch repo: $r" >&2; exit 2; }
  git -C "$r" config user.name "Selftest"; git -C "$r" config user.email "selftest@example.invalid"; git -C "$r" config commit.gpgsign false
  mkdir -p "$r/src" "$r/docs"
  for f in Seam.kt Seam.swift; do for k in 1 2 3 4 5 6 7 8 9 10 11 12; do echo "// $f line $k"; done > "$r/src/$f"; done
  for k in 1 2 3 4 5 6; do echo "shared line $k"; done > "$r/src/Shared.txt"
  echo "planning file (tracked)" > "$r/docs/plan-a.txt"; printf 'out/\n' > "$r/.gitignore"
  git -C "$r" add -A && git -C "$r" commit -q -m "synthetic base" || exit 2
  echo "$r"; }
model_init() { MODEL="$S/model.$1"; rm -rf "${MODEL:?}"; mkdir -p "$MODEL"; local f; for f in "${@:3}"; do mkdir -p "$MODEL/$(dirname "$f")"; cp "$2/$f" "$MODEL/$f"; done; }
mkpatch() { # <out.patch> <relpath> <anchor-substring | NEW> <line to insert after the first line holding the anchor>
  local out="$1" rel="$2" anchor="$3" text="$4" d="${S:?}/mk.tmp"; rm -rf "${d:?}"; mkdir -p "$d/a/$(dirname "$rel")" "$d/b/$(dirname "$rel")"
  if [[ "$anchor" == NEW ]]; then printf '%s\n' "$text" > "$d/b/$rel"; (cd "$d" && git diff --no-index --no-prefix --full-index /dev/null "b/$rel") >> "$out"
  else cp "$MODEL/$rel" "$d/a/$rel"
    MK_A="$anchor" MK_T="$text" awk 'BEGIN{a=ENVIRON["MK_A"]; t=ENVIRON["MK_T"]} {print} !d && index($0,a) {print t; d=1} END{exit !d}' "$d/a/$rel" > "$d/b/$rel" \
      || { echo "anchor not found: $anchor" >&2; exit 2; }
    (cd "$d" && git diff --no-index --no-prefix --full-index "a/$rel" "b/$rel") >> "$out"; fi
  mkdir -p "$MODEL/$(dirname "$rel")"; cp "$d/b/$rel" "$MODEL/$rel"; rm -rf "${d:?}"; }
backdate() { find "$1" -exec touch -t 202610110000 {} +; }     # the freshness guard reads mtimes
note() { # <lane dir> <title>: a COMPLETE note with its TREES: line and one `patch:` line per delivered patch
  { printf '# synthetic lane note\n\nTREES: %s (synthetic)\n\n## %s\n\n' "$1" "$2"
    for p in "$1"/*.patch; do [[ -f "$p" ]] && printf 'patch: %s sha256 %s\n' "${p##*/}" "$(sha "$p")"; done
    printf '\nSTATUS: COMPLETE\n'; } > "$1/_note.md"; }
build_L1() { # <repo>: alpha U1 (new file + seam 1 in Seam.kt) and U2 (modifies U1's file + seam 2 on seam 1's line)
  local L="$1/$A"; mkdir -p "$L"; model_init L1 "$1" src/Seam.kt
  mkpatch "$L/unit-U1.patch" src/alpha.txt NEW "alpha one (synthetic)"
  mkpatch "$L/seam-1.patch" src/Seam.kt "// Seam.kt line 4" "// SYNTHETIC seam 1 (L1 U1)"
  mkpatch "$L/unit-U2.patch" src/alpha.txt "alpha one (synthetic)" "alpha two (synthetic)"
  mkpatch "$L/seam-2.patch" src/Seam.kt "// SYNTHETIC seam 1 (L1 U1)" "// SYNTHETIC seam 2 (L1 U2)"
  note "$L" "U1 U2"; }
build_L2() { # <repo>: beta U1 (new file) and U2 (seam only, in Seam.kt far from alpha's lines; cut on the model)
  local L="$1/$B"; mkdir -p "$L"; [[ -f "${MODEL:-/nonexistent}/src/Seam.kt" ]] || model_init L2 "$1" src/Seam.kt
  mkpatch "$L/unit-U1.patch" src/beta.txt NEW "beta one (synthetic)"
  mkpatch "$L/seam-1.patch" src/Seam.kt "// Seam.kt line 10" "// SYNTHETIC seam 1 (L2 U2)"
  note "$L" "U1 U2"; }
plant() { # <cwd> <name>: start a short-lived stub named <name> in <cwd>; its pid goes to the pgrep shim
  mkdir -p "$S/busy"; printf '#!/bin/sh\nsleep 30\n' > "$S/busy/$2"
  (cd "$1" && exec /bin/sh "$S/busy/$2") >/dev/null 2>&1 &
  BP=$!; echo "$BP" >> "$S/planted"; }     # not in $(…): a background job there would hold the substitution open
unplant() { kill "$1" 2>/dev/null; wait "$1" 2>/dev/null; : > "$S/planted"; }

echo "land-units.selftest.sh — engine $LU (sha256 $(sha "$LU" | cut -c1-16)…) — scratch $S"

want A && {
# ═══ A: the real path, two stacked units with seams (L1), then the contingency ═════════════════════════════════════
echo; echo "═══ A: the real path (L1 U1 + U2, seams in Seam.kt), the freshness guard, the contingency"
RA="$(mkrepo r-A)" || exit 2; build_L1 "$RA"; BASEA="$(git -C "$RA" rev-parse HEAD)"
snap "$RA" "$S/A.before"; : > "$S/A.gitcalls"
GITSHIM_LOG="$S/A.gitcalls" PATH="$S/gitshim:$PATH" lu --check --only L1 --root "$RA" > "$S/A1.txt" 2>&1; rc=$?
rc_is 0 "$rc" "A1 --check with L1's four patches delivered is clean"
snap "$RA" "$S/A.after"; cmp -s "$S/A.before" "$S/A.after" && ok "A2 --check left HEAD, the index and status byte-identical" || bad "A2 --check changed the repo"
awk -F'\t' -v t="$S/tmp" '{c=$2; sub(/^--no-optional-locks /,"",c); sub(/^-C [^ ]+ /,"",c); split(c,w," "); s=w[1]
  ro = (s=="rev-parse"||s=="symbolic-ref"||s=="log"||s=="cat-file"||s=="ls-files"||s=="hash-object"||(s=="diff-index"&&c~/--cached/)||(s=="apply"&&c~/--(check|numstat|summary)/))
  if (s=="hash-object" && c ~ / -w/) ro=0
  inexp = (index($1, t "/land-units.")==1 && $1 ~ /\/export\//)
  if (!ro && !(s=="apply" && inexp)) {print "MUTATING? " $0; bad=1}} END{exit bad}' "$S/A.gitcalls" > "$S/A.gitcalls.bad"
[[ $? == 0 && -s "$S/A.gitcalls" ]] && ok "A3 every git call of --check was read-only; the only plain applies ran in the private export dir ($(wc -l < "$S/A.gitcalls" | tr -d ' ') calls)" || { bad "A3 a mutating git call in --check"; cat "$S/A.gitcalls.bad"; }
has "$S/A1.txt" "alone: applies on the current tree" "A4 the first patches apply alone on the current tree"
has "$S/A1.txt" "STACKED (expected" "A5 the stacked patches (U2 on U1) are reported as STACKED, not as errors"
has "$S/A1.txt" "4 patches apply in order" "A6 the cumulative series applies"
hasre "$S/A1.txt" "ok +L1:U1 +revert \\[ U2 U1 \\] reverse-applies on the landed series  \\(C12\\)" "A7 U1's revert dry-run [U2 U1] passes in the export tree, tagged C12 by the tables"
has "$S/A1.txt" "land-units.sh — wave 97 (CHECK: read-only)" "A8 the banner names the tables' wave"
has "$S/A1.txt" "  manifest in sync with the tables (landing-manifest.json, sha256" "A9 the manifest is in sync and named by basename"
has "$S/A1.txt" "  plan    6 plan revert units (+ 1 contingency) agree with the table" "A10 the plan (--exp) agrees with the table"
lu --only L1 --root "$RA" > "$S/A11.txt" 2>&1; rc=$?
rc_is 2 "$rc" "A11 the real path REFUSES while lane files are younger than freshSecs"; has "$S/A11.txt" "written less than 120s ago" "A12 …naming the fresh files"
snap "$RA" "$S/A.after2"; cmp -s "$S/A.before" "$S/A.after2" && ok "A13 the refusal touched nothing" || bad "A13 the refusal changed the repo"
backdate "$RA/$A"
lu --only L1 --root "$RA" > "$S/A14.txt" 2>&1; rc=$?; rc_is 0 "$rc" "A14 the real path lands"
git -C "$RA" log --reverse --format=%s "$BASEA..HEAD" | cut -d: -f1 | tr '\n' '|' > "$S/A.order"
[[ "$(cat "$S/A.order")" == "wave97 lane records|wave97 L1 U1|wave97 L1 U2|" ]] && ok "A15 three commits in order: the records, L1 U1, L1 U2" || bad "A15 commit order: $(cat "$S/A.order")"
git -C "$RA" show --name-only --format= HEAD~2 | sort > "$S/A.c0"; (cd "$RA" && find "$A" -type f | sort) > "$S/A.c0.want"
cmp -s "$S/A.c0" "$S/A.c0.want" && ok "A16 the records commit holds exactly the lane dir ($(wc -l < "$S/A.c0" | tr -d ' ') files)" || { bad "A16 records commit paths"; diff "$S/A.c0.want" "$S/A.c0"; }
git -C "$RA" show --name-only --format= HEAD~1 | sort > "$S/A.c1"; printf '%s\n' src/Seam.kt src/alpha.txt > "$S/A.c1.want"
cmp -s "$S/A.c1" "$S/A.c1.want" && ok "A17 the U1 commit holds exactly its two code paths" || { bad "A17 unit commit paths"; diff "$S/A.c1.want" "$S/A.c1"; }
same=1; for f in src/Seam.kt src/alpha.txt; do cmp -s "$RA/$f" "$MODEL/$f" || same=0; git -C "$RA" show "HEAD:$f" | cmp -s - "$MODEL/$f" || same=0; done
(( same )) && ok "A18 the committed and on-disk bytes equal the model's" || bad "A18 landed bytes differ from the model"
[[ -z "$(git -C "$RA" status --short --untracked-files=all)" ]] && ok "A19 the repo is clean after landing" || { bad "A19 not clean"; git -C "$RA" status --short; }
git -C "$RA" show -s --format=%B HEAD~1 > "$S/A.msg"
has "$S/A.msg" "Revert unit L1-U1 ($A/_note.md; tools/titan/results/wave97-plan/PLAN.md §4). revertOrder: [U2, U1]. revertOrder [U2, U1]." "A20 the unit body cites its note and the tables' planRef"
hasre "$S/A.msg" "^Landed by tools/titan/land-units.sh \\(seq 03\\) from unit-U1.patch sha256 [0-9a-f]{16}…; seam-1.patch sha256 [0-9a-f]{16}…;$" "A21 …the tables' landedBy, seq and both patches' sha256"
has "$S/A.msg" "Co-Authored-By: Synthetic Rehearsal <noreply@example.invalid>" "A22 …and the tables' trailer"
HEADA="$(git -C "$RA" rev-parse HEAD)"
lu --contingency L1:U1-b --check --root "$RA" > "$S/A23.txt" 2>&1; rc=$?; rc_is 1 "$rc" "A23 --contingency --check before U1-b is delivered"
has "$S/A23.txt" "MISSING $A/unit-U1-b.patch" "A24 …names its patch MISSING"
mkpatch "$RA/$A/unit-U1-b.patch" src/alpha.txt "alpha two (synthetic)" "alpha one-b (synthetic)"; note "$RA/$A" "U1 U2 U1-b"; backdate "$RA/$A"
lu --contingency L1:U1-b --check --root "$RA" > "$S/A25.txt" 2>&1; rc=$?; rc_is 0 "$rc" "A25 --contingency --check with the patch delivered is clean (needs U1: found in HEAD's history)"
lu --contingency L1:U1-b --root "$RA" > "$S/A26.txt" 2>&1; rc=$?; rc_is 0 "$rc" "A26 --contingency lands"
git -C "$RA" log --reverse --format=%s "$HEADA..HEAD" | cut -d: -f1 | tr '\n' '|' > "$S/A.cont"
[[ "$(cat "$S/A.cont")" == "wave97 lane records|wave97 L1 U1-b|" ]] && ok "A27 …as the new lane records then U1-b" || bad "A27 contingency order: $(cat "$S/A.cont")"
}

want B && {
# ═══ B: failure paths (each guard turned red) ═════════════════════════════════════════════════════════════════════
echo; echo "═══ B: fault knob and restore, --from, dirty path, bad seams, drift, order, exit-70 guard, busy tree, plan, selection, delivery rules"
RB="$(mkrepo r-B)" || exit 2; build_L1 "$RB"; backdate "$RB/$A"; BASEB="$(git -C "$RB" rev-parse HEAD)"
LAND_FAULT_AT=L1:U1 lu --only L1 --root "$RB" > "$S/B1.txt" 2>&1; rc=$?; rc_is 3 "$rc" "B1 a fault after U1's patches are staged stops the landing"
[[ $(git -C "$RB" rev-list --count "$BASEB..HEAD") == 1 && -z "$(git -C "$RB" status --short --untracked-files=all)" ]] \
  && ok "B2 …and reverse-applies U1: HEAD = the records commit, nothing staged, tree clean" || { bad "B2 restore"; git -C "$RB" status --short; }
has "$S/B1.txt" "restored: the unit's patches reverse-applied" "B3 the restore is reported"
lu --only L1 --root "$RB" > "$S/B4.txt" 2>&1; rc=$?; rc_is 3 "$rc" "B4 re-running without --from refuses an EMPTY records commit"
[[ $(git -C "$RB" rev-list --count "$BASEB..HEAD") == 1 && -z "$(git -C "$RB" status --short)" ]] && ok "B5 …and changed nothing" || bad "B5 the refusal changed the tree"
lu --only L1 --from L1:U1 --root "$RB" > "$S/B6.txt" 2>&1; rc=$?; rc_is 0 "$rc" "B6 --from L1:U1 resumes"
[[ "$(git -C "$RB" log --reverse --format=%s "$BASEB..HEAD" | cut -d: -f1 | tr '\n' '|')" == "wave97 lane records|wave97 L1 U1|wave97 L1 U2|" && -z "$(git -C "$RB" status --short --untracked-files=all)" ]] && ok "B7 …landing U1 and U2 on top of the records; tree clean" || bad "B7 resume"

RB="$(mkrepo r-B2)" || exit 2; build_L1 "$RB"; backdate "$RB/$A"; L="$RB/$A"
cp "$RB/src/Seam.kt" "$S/Seam.orig"; echo "// a lane edited the shared tree" >> "$RB/src/Seam.kt"; snap "$RB" "$S/B8.before"
lu --check --only L1 --root "$RB" > "$S/B8.txt" 2>&1; rc=$?; rc_is 1 "$rc" "B8 --check flags a dirty touched path"; has "$S/B8.txt" "src/Seam.kt is MODIFIED in the working tree" "B9 …naming it"
lu --only L1 --root "$RB" > "$S/B10.txt" 2>&1; rc=$?; rc_is 1 "$rc" "B10 the real path lands nothing on a dirty path"
snap "$RB" "$S/B8.after"; cmp -s "$S/B8.before" "$S/B8.after" && ok "B11 …and touched nothing" || bad "B11 touched"
cp "$S/Seam.orig" "$RB/src/Seam.kt"
cp "$L/seam-1.patch" "$S/seam-1.good"; sed 's/^ \/\/ Seam.kt line 3$/ \/\/ Seam.kt line 3 drifted/' "$S/seam-1.good" > "$L/seam-1.patch"; note "$L" drift; backdate "$L"
lu --check --only L1 --root "$RB" > "$S/B12.txt" 2>&1; rc=$?; rc_is 1 "$rc" "B12 --check flags a seam patch cut on the wrong context"
has "$S/B12.txt" "does NOT apply on the current tree and stacks on nothing" "B13 …alone"; has "$S/B12.txt" "the series STOPS at wave97-alpha/seam-1.patch" "B14 …and cumulatively"
cp "$S/seam-1.good" "$L/seam-1.patch"; cp "$L/unit-U1.patch" "$S/unit-U1.good"
cat "$S/seam-1.good" >> "$L/unit-U1.patch"; : > "$L/seam-1.patch"; mkpatch "$L/seam-1.patch" src/Seam.swift NEW "// SYNTHETIC wrong seam"; note "$L" misplaced; backdate "$L"
lu --check --only L1 --root "$RB" > "$S/B15.txt" 2>&1; rc=$?; rc_is 1 "$rc" "B15 --check flags a unit patch that carries the seam hunk"
has "$S/B15.txt" "(a unit patch) edits the seam file src/Seam.kt" "B16 …(a unit patch edits a seam file)"; has "$S/B15.txt" "does not touch its registered seam file src/Seam.kt" "B17 …(the seam patch misses its seam file)"
has "$S/B15.txt" "touches a second seam file src/Seam.swift" "B18 …(the seam patch touches a second seam file)"
cp "$S/unit-U1.good" "$L/unit-U1.patch"; cp "$S/seam-1.good" "$L/seam-1.patch"; note "$L" restored; backdate "$L"
lu --check --only L1 --root "$RB" > "$S/B19.txt" 2>&1; rc=$?; rc_is 0 "$rc" "B19 control: the restored delivery is clean again"
sed 's/^\(04|L1|alpha|U2|.*\)|alpha two|/\1|alpha two hand-edited|/' "$TAB" > "$S/plan/drift.tables"
bash "$LU" --tables "$S/plan/drift.tables" --manifest "$MAN" --exp "$EXP" --check --only L1 --root "$RB" > "$S/B20.txt" 2>&1; rc=$?
rc_is 1 "$rc" "B20 a table edit without --emit-manifest is DRIFT"; has "$S/B20.txt" "manifest DRIFT: $MAN differs from the tables" "B21 …reported as drift, the manifest named as typed"
sed 's/^L1:U1 < L1:U2 | seam 1 then seam 2$/L1:U2 < L1:U1 | reversed/' "$TAB" > "$S/plan/order.tables"
bash "$LU" --tables "$S/plan/order.tables" --manifest "$MAN" --exp "$EXP" --check --only L1 --root "$RB" > "$S/B22.txt" 2>&1; rc=$?
rc_is 1 "$rc" "B22 a constraint the order breaks fails before anything is read"; has "$S/B22.txt" "VIOLATED: L1:U2 must land before L1:U1 — reversed" "B23 …named"
awk '{ if ($0 ~ /^if \(\( CHECK \)\); then$/ && !d) { print "tree_mut git status --short"; d=1 } print }' "$LU" > "$S/lu-planted.sh"
snap "$RB" "$S/B24.before"; bash "$S/lu-planted.sh" --tables "$TAB" --manifest "$MAN" --exp "$EXP" --check --only L1 --root "$RB" > "$S/B24.txt" 2>&1; rc=$?
rc_is 70 "$rc" "B24 a mutating call planted in the --check path trips the guard"; has "$S/B24.txt" "INTERNAL: mutating call in --check mode: git status --short" "B25 …named"
snap "$RB" "$S/B24.after"; cmp -s "$S/B24.before" "$S/B24.after" && ok "B26 …before it ran (tree unchanged)" || bad "B26 the planted call ran"
snap "$RB" "$S/B27.before"; plant "$RB" ab-arms.sh; sleep 1
lu --only L1 --root "$RB" > "$S/B27.txt" 2>&1; rc=$?; unplant "$BP"
rc_is 2 "$rc" "B27 an A/B-arm process (ab-arms.sh) whose cwd is in the tree makes the landing refuse"; has "$S/B27.txt" "busy    a gate / probe / A/B arm runs in this tree: pid $BP (" "B28 …named"; has "$S/B27.txt" "; cwd $RB)" "B28b …for its cwd, which was read (not an unknown cwd)"
snap "$RB" "$S/B27.after"; cmp -s "$S/B27.before" "$S/B27.after" && ok "B29 …and nothing landed" || bad "B29 landed while busy"
plant "$S" gate-driver.sh; sleep 1
lu --check --only L1 --root "$RB" > "$S/B30.txt" 2>&1; rc=$?; unplant "$BP"
rc_is 0 "$rc" "B30 a gate process elsewhere (cwd outside the tree, not naming it) does not block"; has "$S/B30.txt" "  note    pid $BP (" "B31 …and is noted as ignored"
node -e 'const fs=require("fs"), f=process.argv[1], o=process.argv[2], e=JSON.parse(fs.readFileSync(f,"utf8")); e.lanes["L1-alpha"].revertUnits.U2.revertOrder=["U2","U1"]; fs.writeFileSync(o, JSON.stringify(e,null,1))' "$EXP" "$S/plan/exp-rev.json"
bash "$LU" --tables "$TAB" --manifest "$MAN" --exp "$S/plan/exp-rev.json" --check --only L1 --root "$RB" > "$S/B32.txt" 2>&1; rc=$?
rc_is 1 "$rc" "B32 a plan whose L1 U2 revertOrder differs from the table fails"; has "$S/B32.txt" "plan: L1 U2: revertOrder plan [U2,U1] vs table [U2]" "B33 …named"
node -e 'const fs=require("fs"), f=process.argv[1], o=process.argv[2], e=JSON.parse(fs.readFileSync(f,"utf8")), l=e.lanes["L1-alpha"]; delete l.revertUnits.U2; l.revertUnits.U1.revertOrder=["U1"]; l.heldUnits={"U2":"HELD - rehearsal"}; fs.writeFileSync(o, JSON.stringify(e,null,1))' "$EXP" "$S/plan/exp-held.json"
bash "$LU" --tables "$TAB" --manifest "$MAN" --exp "$S/plan/exp-held.json" --check --only L1 --root "$RB" > "$S/B34.txt" 2>&1; rc=$?
rc_is 1 "$rc" "B34 a plan that holds L1 U2, landed without --hold, fails"; has "$S/B34.txt" "the plan HOLDS L1 U2" "B35 …asking for --hold"
bash "$LU" --tables "$TAB" --manifest "$MAN" --exp "$S/plan/exp-held.json" --check --only L1 --hold L1:U2 --root "$RB" > "$S/B36.txt" 2>&1; rc=$?
rc_is 0 "$rc" "B36 …and agrees WITH --hold L1:U2"
# the plan must hold every selected lane: {} and another lane's plan are refused, not "0 units agree" (skeptic S4)
echo '{}' > "$S/plan/exp-empty.json"
echo '{"lanes":{"L3-gamma":{"dir":"tools/titan/results/wave97-gamma","revertUnits":{"U1":{"revertOrder":["U1"]},"U2":{"revertOrder":["U2"]}}}}}' > "$S/plan/exp-other.json"
bash "$LU" --tables "$TAB" --manifest "$MAN" --exp "$S/plan/exp-empty.json" --check --only L1 --root "$RB" > "$S/B48.txt" 2>&1; rc=$?
rc_is 1 "$rc" "B48 an empty plan ({}) does not agree with the selected lane L1"; has "$S/B48.txt" "plan: the plan has no lane L1 (selected from the table)" "B49 …named"
bash "$LU" --tables "$TAB" --manifest "$MAN" --exp "$S/plan/exp-other.json" --check --only L1 --root "$RB" > "$S/B50.txt" 2>&1; rc=$?
rc_is 1 "$rc" "B50 a plan holding only another lane (L3) is refused for --only L1"; has "$S/B50.txt" "plan: the plan has no lane L1" "B51 …named"
# the plan is JSON whatever its file name (skeptic S5): a byte copy named .bak agrees; a zero-byte .txt is not a plan
cp "$EXP" "$S/plan/exp-copy.bak"; : > "$S/plan/exp-empty.txt"
bash "$LU" --tables "$TAB" --manifest "$MAN" --exp "$S/plan/exp-copy.bak" --check --only L1 --root "$RB" > "$S/B52.txt" 2>&1; rc=$?
rc_is 0 "$rc" "B52 a valid plan not named *.json is read as JSON"; has "$S/B52.txt" "  plan    6 plan revert units (+ 1 contingency) agree with the table: lane dirs, unit names, revertOrders (exp-copy.bak)" "B53 …and agrees"
bash "$LU" --tables "$TAB" --manifest "$MAN" --exp "$S/plan/exp-empty.txt" --check --only L1 --root "$RB" > "$S/B54.txt" 2>&1; rc=$?
rc_is 1 "$rc" "B54 a zero-byte --exp is not a plan"; has "$S/B54.txt" "ERROR   plan: --exp exp-empty.txt is not a JSON plan: " "B55 …one clear line"
hasnt "$S/B54.txt" "could not be read" "B56 …with no raw node output"
# a plan that parses but has a shape the walk cannot read (a lane that is null): the same single line (verify N5)
echo '{"lanes":{"L1-alpha":null}}' > "$S/plan/exp-nulllane.json"
bash "$LU" --tables "$TAB" --manifest "$MAN" --exp "$S/plan/exp-nulllane.json" --check --only L1 --root "$RB" > "$S/B57.txt" 2>&1; rc=$?
rc_is 1 "$rc" "B57 a plan whose lane is null is not a plan"; [[ "$(grep -c 'ERROR   plan' "$S/B57.txt")" == 1 ]] && has "$S/B57.txt" "ERROR   plan: --exp exp-nulllane.json is not a JSON plan: " "B58 …one clear line" || bad "B58 want one plan line: $(grep -m3 'ERROR   plan' "$S/B57.txt")"
lu --check --hold L2:U2 --root "$RB" > "$S/B37.txt" 2>&1; rc=$?; rc_is 2 "$rc" "B37 holding L2 U2 without U1 is refused (group pair)"
has "$S/B37.txt" "group pair: L2:U1 is selected but L2:U2 is not" "B38 …named"
lu --check --only L1 --hold L1:U1 --root "$RB" > "$S/B39.txt" 2>&1; rc=$?; rc_is 2 "$rc" "B39 holding L1 U1 but not U2 (which needs it) is refused"
has "$S/B39.txt" "L1:U2 needs L1:U1, which is neither selected nor landed" "B40 …named"
rm -rf "${RB:?}/${A:?}"; mkdir -p "$RB/$A" "$RB/$B"; model_init X "$RB" src/Seam.kt src/Shared.txt
mkpatch "$RB/$A/unit-U1.patch" src/Shared.txt "shared line 2" "alpha's line (synthetic)"
mkpatch "$RB/$A/seam-1.patch" src/Seam.kt "// Seam.kt line 4" "// SYNTHETIC seam 1 (L1 U1)"
mkpatch "$RB/$B/unit-U1.patch" src/Shared.txt "shared line 5" "beta's line (synthetic)"
mkpatch "$RB/$B/seam-1.patch" src/Seam.kt "// Seam.kt line 10" "// SYNTHETIC seam 1 (L2 U2)"
note "$RB/$A" X; note "$RB/$B" X; backdate "$RB/$A"; backdate "$RB/$B"
lu --check --only L1,L2 --hold L1:U2 --root "$RB" > "$S/B41.txt" 2>&1; rc=$?; rc_is 1 "$rc" "B41 two lanes touching one non-shared path is an error"
has "$S/B41.txt" "two lanes touch src/Shared.txt: L1 L2" "B42 …named"; has "$S/B41.txt" "  shared  src/Seam.kt: L1 L2 (registered shared file)" "B43 …while the registered seam file is reported as shared"
rm -rf "${RB:?}/${A:?}" "${RB:?}/${B:?}"; build_L1 "$RB"; mkpatch "$RB/$A/unit-U1.patch" "$A/extra.txt" NEW "SYNTHETIC"; note "$RB/$A" extra; backdate "$RB/$A"
lu --check --only L1 --root "$RB" > "$S/B44.txt" 2>&1; rc=$?; rc_is 1 "$rc" "B44 a unit patch writing into its lane records dir is an error"
has "$S/B44.txt" "writes into the lane records dir: $A/extra.txt" "B45 …named"
rm -rf "${RB:?}/${A:?}"; mkdir -p "$RB/$A"; model_init Y "$RB" src/Seam.kt src/Shared.txt
mkpatch "$RB/$A/unit-U1.patch" src/Shared.txt "shared line 2" "alpha unit line (synthetic)"
mkpatch "$RB/$A/seam-1.patch" src/Seam.kt "// Seam.kt line 4" "// SYNTHETIC seam 1 (L1 U1)"
mkpatch "$RB/$A/seam-1.patch" src/Shared.txt "alpha unit line (synthetic)" "alpha seam line, same path as the unit (synthetic)"
note "$RB/$A" overlap; backdate "$RB/$A"
lu --check --only L1 --hold L1:U2 --root "$RB" > "$S/B46.txt" 2>&1; rc=$?; rc_is 1 "$rc" "B46 a unit patch and its own seam patch on one path is an error"
has "$S/B46.txt" "L1:U1: its unit patch and its seam patch both touch src/Shared.txt" "B47 …named"
}

want C && {
# ═══ C: a stacked series across two lanes and the revert dry-runs ═════════════════════════════════════════════════
echo; echo "═══ C: a stacked series (L1 U1 + U2, the L2 pair) and the revert dry-runs, then a hunk inside another unit's context"
RC="$(mkrepo r-C)" || exit 2; build_L1 "$RC"; build_L2 "$RC"; backdate "$RC/$A"; backdate "$RC/$B"; BASEC="$(git -C "$RC" rev-parse HEAD)"
snap "$RC" "$S/C.before"
lu --check --only L1,L2 --root "$RC" > "$S/C1.txt" 2>&1; rc=$?; rc_is 0 "$rc" "C1 --check on the stacked 4-unit series is clean"
snap "$RC" "$S/C.after"; cmp -s "$S/C.before" "$S/C.after" && ok "C2 …and touched nothing" || bad "C2 touched"
[[ $(grep -c "STACKED (expected" "$S/C1.txt") -ge 2 ]] && ok "C3 the stacked patches fail ALONE by construction ($(grep -c "STACKED (expected" "$S/C1.txt")), reported as STACKED" || bad "C3 stacked reporting"
has "$S/C1.txt" "6 patches apply in order" "C4 the cumulative series applies"
for k in "L1:U1|U2 U1" "L1:U2|U2" "L2:U1|U2 U1" "L2:U2|U2 U1"; do
  hasre "$S/C1.txt" "ok +${k%%|*} +revert \\[ ${k#*|} \\] reverse-applies" "C5 revert dry-run OK on the landed series: ${k%%|*} [${k#*|}]"; done
has "$S/C1.txt" "  shared  src/Seam.kt: L1 L2 (registered shared file)" "C6 Seam.kt, touched by L1 and L2, is the registered shared seam file"
hasnt "$S/C1.txt" "L2:U1           revert [ U2 U1 ] reverse-applies on the landed series  (C12)" "C7 only the tables' c12 lane carries the C12 label"
lu --only L1,L2 --root "$RC" > "$S/C8.txt" 2>&1; rc=$?; rc_is 0 "$rc" "C8 the real path lands the stacked series"
git -C "$RC" log --reverse --format='%s' "$BASEC..HEAD" | cut -d: -f1 | tr '\n' '|' > "$S/C.order"
[[ "$(cat "$S/C.order")" == "wave97 lane records|wave97 L1 U1|wave97 L1 U2|wave97 L2 U1|wave97 L2 U2|" ]] && ok "C9 five commits in the table's order" || bad "C9 order: $(cat "$S/C.order")"
git -C "$RC" show HEAD:src/Seam.kt | cmp -s - "$MODEL/src/Seam.kt" && ok "C10 the stacked seam file lands byte-equal to the model" || bad "C10 stacked bytes"
[[ -z "$(git -C "$RC" status --short --untracked-files=all)" ]] && ok "C11 the repo is clean after landing" || bad "C11 not clean"
RC="$(mkrepo r-C2)" || exit 2; build_L1 "$RC"; mkdir -p "$RC/$B"
mkpatch "$RC/$B/unit-U1.patch" src/beta.txt NEW "beta one (synthetic)"
# the FAKE: L2's seam lands right below L1's seam 2, inside its context — forward it applies; L1 no longer reverts
mkpatch "$RC/$B/seam-1.patch" src/Seam.kt "// SYNTHETIC seam 2 (L1 U2)" "// SYNTHETIC FAKE seam (L2) inside L1's context"
note "$RC/$B" fake; backdate "$RC/$A"; backdate "$RC/$B"
lu --check --only L1,L2 --root "$RC" > "$S/C12.txt" 2>&1; rc=$?; rc_is 1 "$rc" "C12 a later lane's hunk inside an earlier unit's context: --check goes red"
has "$S/C12.txt" "patches apply in order" "C13 …although the forward series applies"
hasre "$S/C12.txt" "L1:U(1|2) revert \\[ (U2 U1|U2) \\] FAILS on the landed series at L1:U2 seam-2.patch" "C14 …because the L1 revert dry-run FAILS (the instrument can fail)"
lu --only L1,L2 --root "$RC" > "$S/C15.txt" 2>&1; rc=$?; rc_is 1 "$rc" "C15 the real path lands nothing when a revert dry-run fails"
[[ "$(git -C "$RC" rev-list --count HEAD)" == 1 ]] && ok "C16 …HEAD unchanged" || bad "C16 landed"
}

want D && {
# ═══ D: optional units and the force-added records file (L3) ══════════════════════════════════════════════════════
echo; echo "═══ D: an optional unit with no patch (tracked / untracked / differing), a creation over a tracked file, the force-add"
RD="$(mkrepo r-D)" || exit 2; G3="$RD/$G"; mkdir -p "$G3" "$RD/records/out"; model_init D "$RD" docs/plan-a.txt
mkpatch "$G3/unit-U2.patch" tools/gamma.sh NEW "# SYNTHETIC gamma tool"; note "$G3" U2; backdate "$G3"
echo "evidence (gitignored, force-added)" > "$RD/records/out/evidence.txt"
lu --check --only L3 --root "$RD" > "$S/D1.txt" 2>&1; rc=$?; rc_is 0 "$rc" "D1 L3 U1 with no patch, its planning file tracked at HEAD: --check clean"
has "$S/D1.txt" "ok      L3:U1 (optional, no patch): docs/plan-a.txt tracked at HEAD" "D2 …the optional file reads 'tracked at HEAD'"
has "$S/D1.txt" "ok      force-add records/out/evidence.txt" "D3 …and the force-add file is present (forceAddLane L3 selected)"
mv "$RD/records/out/evidence.txt" "$S/evidence.txt"
lu --check --only L3 --root "$RD" > "$S/D4.txt" 2>&1; rc=$?; rc_is 1 "$rc" "D4 a missing force-add file is an error"; has "$S/D4.txt" "force-add MISSING: records/out/evidence.txt" "D5 …named"
mv "$S/evidence.txt" "$RD/records/out/evidence.txt"
echo "re-executed, not delivered" >> "$RD/docs/plan-a.txt"
lu --check --only L3 --root "$RD" > "$S/D6.txt" 2>&1; rc=$?; rc_is 0 "$rc" "D6 an optional file that differs on disk only warns"; has "$S/D6.txt" "L3:U1 delivered no patch but docs/plan-a.txt differs from HEAD on disk" "D7 …named"
cp "$MODEL/docs/plan-a.txt" "$RD/docs/plan-a.txt"
sed 's#^L3:U1 | docs/plan-a.txt$#L3:U1 | docs/plan-a.txt docs/loose-untracked.txt#' "$TAB" > "$S/plan/opt.tables"
bash "$LU" --tables "$S/plan/opt.tables" --manifest "$MAN" --exp "$EXP" --check --only L3 --root "$RD" > "$S/D8.txt" 2>&1; rc=$?
rc_is 1 "$rc" "D8 an optional unit whose file is NOT tracked at HEAD is an error"; has "$S/D8.txt" "L3:U1 delivered no patch and docs/loose-untracked.txt is NOT tracked at HEAD" "D9 …named"
mkpatch "$G3/unit-U1.patch" docs/plan-a.txt NEW "a creation over a tracked file"; note "$G3" "U1 U2"; backdate "$G3"
lu --check --only L3 --root "$RD" > "$S/D10.txt" 2>&1; rc=$?; rc_is 1 "$rc" "D10 a delivered optional patch that CREATES a tracked file is refused"
has "$S/D10.txt" "docs/plan-a.txt exists on disk, but its first patch CREATES it" "D11 …named"
rm -f "${G3:?}/unit-U1.patch"; note "$G3" U2; backdate "$G3"; BASED="$(git -C "$RD" rev-parse HEAD)"
lu --only L3 --root "$RD" > "$S/D12.txt" 2>&1; rc=$?; rc_is 0 "$rc" "D12 the real path lands L3 (U1 skipped: no patch)"
git -C "$RD" log --reverse --format=%s "$BASED..HEAD" | cut -d: -f1 | tr '\n' '|' > "$S/D.order"
[[ "$(cat "$S/D.order")" == "wave97 lane records|wave97 L3 U2|" ]] && ok "D13 records then L3 U2" || bad "D13 order: $(cat "$S/D.order")"
git -C "$RD" show --name-only --format= HEAD~1 > "$S/D.rec"; has "$S/D.rec" "records/out/evidence.txt" "D14 the records commit carries the force-added (gitignored) file"
git -C "$RD" show -s --format=%B HEAD~1 > "$S/D.msg"
has "$S/D.msg" "Records, not code (synthetic rehearsal). Lane dirs: $G; plus the force-added out/ evidence file." "D15 the records body is the tables' recordsBody + lane dirs + forceAddNote"
}

want E && {
# ═══ E: a lane note that is not COMPLETE never lands ══════════════════════════════════════════════════════════════
echo; echo "═══ E: note guards (STATUS, TREES, patch sha256 lines, stale patches, S1 fix patches), then names unlike wave 55's"
RE="$(mkrepo r-E)" || exit 2; build_L1 "$RE"; backdate "$RE/$A"; NT="$RE/$A/_note.md"; cp "$NT" "$S/note.good"
ecase() { # <id> <want rc> <expect text|-> <title>
  backdate "$RE/$A"; lu --check --only L1 --root "$RE" > "$S/$1.txt" 2>&1; local r=$?; rc_is "$2" "$r" "$1 $4"
  [[ "$3" == - ]] || has "$S/$1.txt" "$3" "$1 …says: $3"; cp "$S/note.good" "$NT"; }
grep -v '^STATUS:' "$S/note.good" > "$NT"; ecase E1 1 "no STATUS line — a lane lands only on STATUS: COMPLETE" "a note with no STATUS line"
sed 's/^STATUS: COMPLETE$/STATUS: PARTIAL — killed/' "$S/note.good" > "$NT"; ecase E2 1 "STATUS: PARTIAL — killed — a lane lands only" "a PARTIAL note"
{ cat "$S/note.good"; echo "STATUS: PARTIAL — a later line"; } > "$NT"; ecase E3 1 "STATUS: PARTIAL — a later line" "the LAST STATUS line decides (COMPLETE then PARTIAL)"
grep -v '^TREES:' "$S/note.good" > "$NT"; ecase E4 1 "has no TREES: line" "a note with no TREES: line"
sed 's/^\(patch: unit-U2.patch sha256 \).*/\1'"$(printf '0%.0s' $(seq 1 64))"'/' "$S/note.good" > "$NT"; ecase E5 1 "differs from the note's" "a patch whose sha256 differs from the note's"
echo "stale" > "$RE/$A/unit-U7.patch"; ecase E6 1 "unit-U7.patch is not a patch the ORDER table names for this lane" "a stale patch the table does not know"; rm -f "${RE:?}/${A:?}/unit-U7.patch"
{ cat "$S/note.good"; echo "patch: seam-9.patch sha256 $(printf 'a%.0s' $(seq 1 64))"; } > "$NT"; ecase E7 1 "names seam-9.patch, which is not in the lane dir" "a note line naming no file"
printf 'fix\n' > "$RE/$A/fix-S1-U1.patch"
{ cat "$S/note.good"; echo "patch: fix-S1-U1.patch sha256 $(sha "$RE/$A/fix-S1-U1.patch")"; } > "$S/note.fix"; cp "$S/note.fix" "$NT"
backdate "$RE/$A"; lu --check --only L1 --root "$RE" > "$S/E8.txt" 2>&1; rc=$?; rc_is 0 "$rc" "E8 an S1 fix patch named on its patch: line is accepted"; cp "$S/note.good" "$NT"
ecase E9 1 "names no 'patch: fix-S1-U1.patch sha256 <64 hex>' line" "the same fix patch without its line is an error"
mv "$RE/$A/fix-S1-U1.patch" "$RE/$A/fix-S1-U9.patch"; { cat "$S/note.good"; echo "patch: fix-S1-U9.patch sha256 $(sha "$RE/$A/fix-S1-U9.patch")"; } > "$NT"
ecase E10 1 "fix-S1-U9.patch is not a patch the ORDER table names" "a fix patch for a unit the lane does not have is refused"
# names unlike wave 55's (skeptic S9). (a) a lane file with a non-ASCII name: --check and the landing agree (it lands)
RE2="$(mkrepo r-E2)" || exit 2; build_L1 "$RE2"; printf 'x\n' > "$RE2/$A/$(printf '\303\251')-evidence.txt"; backdate "$RE2/$A"
lu --check --only L1 --root "$RE2" > "$S/E11.txt" 2>&1; rc=$?; rc_is 0 "$rc" "E11 a lane dir holding a non-ASCII file name passes --check"
lu --only L1 --root "$RE2" > "$S/E12.txt" 2>&1; rc=$?; rc_is 0 "$rc" "E12 …and the landing carries it (no 'non-record paths' stop)"
git -C "$RE2" -c core.quotepath=off show --name-only --format= HEAD~2 > "$S/E13.paths"
has "$S/E13.paths" "$A/$(printf '\303\251')-evidence.txt" "E13 …in the records commit"
# (b) a unit name with regex-special characters: the note's `patch:` line is matched literally
sed -e 's/^laneIds: .*/laneIds: L1/' -e '/^forceAddLane:/d' -e '/^\[ORDER\]$/q' "$TAB" > "$S/plan/rx.tables"
printf '01|L1|alpha|U[1]|unit-U[1].patch|-|-|U[1]|unit|-|a regex-special unit name|Synthetic.\n' >> "$S/plan/rx.tables"
echo '{"lanes":{"L1-alpha":{"dir":"tools/titan/results/wave97-alpha","revertUnits":{"U[1]":{"revertOrder":["U[1]"]}}}}}' > "$S/plan/rx.json"
bash "$LU" --tables "$S/plan/rx.tables" --manifest "$S/plan/rx.manifest.json" --emit-manifest > /dev/null 2>&1 || bad "E14 setup: rx manifest"
RE3="$(mkrepo r-E3)" || exit 2; mkdir -p "$RE3/$A"; model_init E3 "$RE3" src/Seam.kt
mkpatch "$RE3/$A/unit-U[1].patch" src/rx.txt NEW "regex-special unit (synthetic)"; note "$RE3/$A" rx; backdate "$RE3/$A"
bash "$LU" --tables "$S/plan/rx.tables" --manifest "$S/plan/rx.manifest.json" --exp "$S/plan/rx.json" --check --root "$RE3" > "$S/E14.txt" 2>&1; rc=$?
rc_is 0 "$rc" "E14 a unit named U[1] whose note names its patch with the right sha256 is accepted"
hasnt "$S/E14.txt" "names no 'patch: unit-U[1].patch" "E15 …(its patch: line is found)"
}

want G && {
# ═══ G: --contingency takes ONE pre-registered unit ═══════════════════════════════════════════════════════════════
echo; echo "═══ G: contingency arguments and --print-order"
RG="$(mkrepo r-G)" || exit 2; build_L1 "$RG"; backdate "$RG/$A"
lu --check --contingency --root "$RG" > "$S/G1.txt" 2>&1; rc=$?; rc_is 2 "$rc" "G1 --contingency with no unit is a usage error"; has "$S/G1.txt" "--contingency given without a value" "G2 …named"
lu --check --contingency L1:U1 --root "$RG" > "$S/G3.txt" 2>&1; rc=$?; rc_is 2 "$rc" "G3 a non-contingency unit is refused"; has "$S/G3.txt" "not a contingency row of the ORDER table (have: L1:U1-b )" "G4 …listing the table's contingency rows"
lu --check --contingency L9:X --root "$RG" > "$S/G5.txt" 2>&1; rc=$?; rc_is 2 "$rc" "G5 a lane the tables do not list is refused"; has "$S/G5.txt" "--contingency needs ONE unit, L:U (L1:U1-b)" "G6 …named"
printf 'x\n' > "$RG/$A/unit-U1-b.patch"; note "$RG/$A" cont; backdate "$RG/$A"
lu --check --contingency L1:U1-b --root "$RG" > "$S/G7.txt" 2>&1; rc=$?; rc_is 2 "$rc" "G7 the contingency before the unit it sits on has landed is refused"
has "$S/G7.txt" "L1:U1-b needs L1:U1, which is neither selected nor landed" "G8 …named"
bash "$LU" --tables "$TAB" --print-order > "$S/G9.txt" 2>&1; rc=$?; rc_is 0 "$rc" "G9 --print-order needs only --tables"
hasre "$S/G9.txt" "^  07   L1   U1-b +unit-U1-b.patch .* contingency$" "G10 …and prints the contingency row"
}

want R && {
# ═══ R: refusals of the shared CLI (explicit inputs, no default tree, the holder's own store) ══════════════════════
echo; echo "═══ R: argument refusals, the tables file, the busy pattern"
RR="$(mkrepo r-R)" || exit 2; build_L1 "$RR"; backdate "$RR/$A"
bash "$LU" > "$S/R1.txt" 2>&1; rc=$?; rc_is 2 "$rc" "R1 no arguments is a usage error"; has "$S/R1.txt" "usage: land-units.sh --tables <file>" "R2 …printing the usage line"
bash "$LU" --tables "$TAB" --manifest "$MAN" --exp "$EXP" --check > "$S/R3.txt" 2>&1; rc=$?; rc_is 2 "$rc" "R3 no --root: refused (there is no default tree)"
has "$S/R3.txt" "REFUSED — --root <dir> is required (there is no default tree)" "R3b …by that refusal, not a later one (skeptic S3)"
bash "$LU" --tables "$TAB" --manifest "$MAN" --check --root "$RR" > "$S/R4.txt" 2>&1; rc=$?; rc_is 2 "$rc" "R4 no --exp: refused (there is no default plan)"
bash "$LU" --tables "$TAB" --exp "$EXP" --check --root "$RR" > "$S/R5.txt" 2>&1; rc=$?; rc_is 2 "$rc" "R5 no --manifest: refused"
lu --check --hold --root "$RR" > "$S/R6.txt" 2>&1; rc=$?; rc_is 2 "$rc" "R6 a value flag followed by another flag is a usage error"; has "$S/R6.txt" "--hold given without a value" "R7 …named"
lu --check --only L9 --root "$RR" > "$S/R8.txt" 2>&1; rc=$?; rc_is 2 "$rc" "R8 --only with a lane the tables do not list is refused"
# …after the banner and the tree lines, as the frozen copy did (skeptic S8): the refusal is the line after HEAD (verify N2)
hasre "$S/R8.txt" "^HEAD    .*export dir" "R8b …printed after the tree lines"; [[ "$(tail -1 "$S/R8.txt")" == "land-units: --only: unknown lane L9" ]] && ok "R8c …as the last line" || bad "R8c last line: $(tail -1 "$S/R8.txt")"
lu --check --root "$RR/src" > "$S/R9.txt" 2>&1; rc=$?; rc_is 2 "$rc" "R9 --root that is not a work-tree root is refused"
TMPDIR="$RR/src" lu --check --only L1 --root "$RR" > "$S/R10.txt" 2>&1; rc=$?; rc_is 2 "$rc" "R10 a TMPDIR inside the work tree is refused"
mkdir -p "$RR/tools/titan"; cp "$LU" "$RR/tools/titan/land-units.sh"
bash "$RR/tools/titan/land-units.sh" --tables "$TAB" --manifest "$MAN" --exp "$EXP" --check --only L1 --root "$RR" > "$S/R11.txt" 2>&1; rc=$?
rc_is 2 "$rc" "R11 --root sharing the git store of the repo holding the engine is refused"; has "$S/R11.txt" "shares its git store with the repo holding this engine" "R12 …named"
bash "$RR/tools/titan/land-units.sh" --tables "$TAB" --manifest "$MAN" --exp "$EXP" --check --only L1 --root "$RR" --live > "$S/R13.txt" 2>&1; rc=$?
hasnt "$S/R13.txt" "shares its git store" "R13 …and --live lifts that refusal (--check only, in the scratch repo; exit $rc)"
# the same refusal through a symlink placed OUTSIDE the repo holding the engine (skeptic S1): the holder is found from
# the engine's real path; a landing, not --check, so a missing guard would show as commits
mkdir -p "$S/elsewhere"; ln -s "$RR/tools/titan/land-units.sh" "$S/elsewhere/land-units.sh"; NC="$(git -C "$RR" rev-list --count HEAD)"
bash "$S/elsewhere/land-units.sh" --tables "$TAB" --manifest "$MAN" --exp "$EXP" --only L1 --root "$RR" > "$S/R22.txt" 2>&1; rc=$?
rc_is 2 "$rc" "R22 run through a symlink outside the holder, a landing on the holder's own store is still refused"
has "$S/R22.txt" "shares its git store with the repo holding this engine ($RR/tools/titan)" "R23 …naming the real holder"
[[ "$(git -C "$RR" rev-list --count HEAD)" == "$NC" ]] && ok "R24 …and nothing landed" || bad "R24 the landing ran through the symlink"
# every other way of starting the engine (verify N1): bash finding the bare name through PATH, a symlink found the same
# way, the bare name or a relative path from inside the holder, sourced (by path and by bare name through PATH), and
# code that came from no file (stdin). Each is a LANDING from the given cwd: a skipped guard shows as commits.
ARGS=(--tables "$TAB" --manifest "$MAN" --exp "$EXP" --only L1 --root "$RR"); mkdir -p "$S/nowhere"
SH="shares its git store with the repo holding this engine ($RR/tools/titan)"
guard() { # <id> <what> <expected text> <cwd> <command…>: exit 2, that text, and the holder's commit count unchanged
  local id="$1" what="$2" want="$3" cwd="$4" rc n; shift 4
  (cd "$cwd" && "$@") > "$S/$id.txt" 2>&1; rc=$?; n="$(git -C "$RR" rev-list --count HEAD)"
  if [[ "$rc" == 2 && "$n" == "$NC" ]] && grep -qF -- "$want" "$S/$id.txt"; then ok "$id $what: refused, nothing landed"
  else bad "$id $what: exit $rc, commits $NC -> $n, '$want' $(grep -qF -- "$want" "$S/$id.txt" && echo printed || echo 'not printed')"; fi; }
guard R33 "bare name found through PATH, cwd outside the holder" "$SH" "$S/nowhere" env PATH="$RR/tools/titan:$PATH" bash land-units.sh "${ARGS[@]}"
guard R34 "a symlink found through PATH" "$SH" "$S/nowhere" env PATH="$S/elsewhere:$PATH" bash land-units.sh "${ARGS[@]}"
guard R35 "bare name from the holder's own directory" "$SH" "$RR/tools/titan" bash land-units.sh "${ARGS[@]}"
guard R36 "a relative path" "$SH" "$RR/tools" bash ./titan/land-units.sh "${ARGS[@]}"
guard R37 "sourced by path (\$0 is the calling shell)" "$SH" "$S/nowhere" bash -c 'f="$1"; shift; source "$f" "$@"' sourcer "$RR/tools/titan/land-units.sh" "${ARGS[@]}"
guard R38 "sourced by bare name through PATH" "$SH" "$S/nowhere" env PATH="$RR/tools/titan:$PATH" bash -c 'source land-units.sh "$@"' sourcer "${ARGS[@]}"
guard R39 "read from stdin (no file: fails closed)" "cannot locate this engine's own file" "$S/nowhere" bash -s -- "${ARGS[@]}" < "$RR/tools/titan/land-units.sh"
# the three remaining ways the refusal was silently skipped (verify2 m1): an exported CDPATH with a relative engine path
# (cd printed the dir: HERE was two lines), a GIT_CEILING_DIRECTORIES above the engine (its store was not found), and the
# engine started through a path in another letter case (the two stores compared as strings)
guard R40 "CDPATH exported, a relative engine path" "$SH" "$RR" env CDPATH=. bash tools/titan/land-units.sh "${ARGS[@]}"
guard R41 "GIT_CEILING_DIRECTORIES above the engine" "$SH" "$S/nowhere" env GIT_CEILING_DIRECTORIES="$RR/tools" bash "$RR/tools/titan/land-units.sh" "${ARGS[@]}"
CASED="${RR%/*}/R-R"   # $RR is $S/r-R; the same dir in another case exists only on a case-insensitive volume
if [[ -e "$CASED" && "$CASED" -ef "$RR" ]]; then guard R42 "the engine's path typed in another letter case" "shares its git store with the repo holding this engine" "$S/nowhere" bash "$CASED/tools/titan/land-units.sh" "${ARGS[@]}"
else ok "R42 the engine's path typed in another letter case: not applicable, this volume is case-sensitive"; fi
rm -rf "${RR:?}/tools"
grep -v '^planRef:' "$TAB" > "$S/plan/nokey.tables"
bash "$LU" --tables "$S/plan/nokey.tables" --manifest "$MAN" --exp "$EXP" --check --root "$RR" > "$S/R14.txt" 2>&1; rc=$?
rc_is 2 "$rc" "R14 a tables file without a required header key is ill-formed (no verdict: exit 2)"; has "$S/R14.txt" "missing header key: planRef" "R15 …named"
{ echo "bogusKey: 1"; cat "$TAB"; } > "$S/plan/bogus.tables"
bash "$LU" --tables "$S/plan/bogus.tables" --manifest "$MAN" --exp "$EXP" --check --root "$RR" > "$S/R16.txt" 2>&1; rc=$?
rc_is 2 "$rc" "R16 an unknown header key is ill-formed (no verdict: exit 2)"; has "$S/R16.txt" "unknown header key: bogusKey" "R17 …named"
bash "$LU" --tables "$S/plan/none.tables" --print-order > "$S/R18.txt" 2>&1; rc=$?; rc_is 2 "$rc" "R18 a missing tables file is refused"
# --emit-manifest edge cases (skeptic S7): a failed generation leaves nothing beside the manifest path; a directory is
# not a manifest path; the modes are alternatives
sed '/^\[MANIFEST\]$/q' "$TAB" > "$S/plan/badman.tables"; echo '{not json' >> "$S/plan/badman.tables"; mkdir -p "$S/em1" "$S/em2" "$S/em3"
bash "$LU" --tables "$S/plan/badman.tables" --manifest "$S/em1/m.json" --emit-manifest > "$S/R25.txt" 2>&1; rc=$?
rc_is 2 "$rc" "R25 a [MANIFEST] block that is not JSON fails --emit-manifest (no verdict: exit 2)"; [[ -z "$(ls -A "$S/em1")" ]] && ok "R26 …leaving nothing beside the manifest path" || bad "R26 left: $(ls -A "$S/em1")"
bash "$LU" --tables "$TAB" --manifest "$S/em2" --emit-manifest > "$S/R27.txt" 2>&1; rc=$?
rc_is 2 "$rc" "R27 --manifest naming a directory is refused"; [[ -z "$(ls -A "$S/em2")" ]] && ok "R28 …and nothing was written into it" || bad "R28 wrote: $(ls -A "$S/em2")"
bash "$LU" --tables "$TAB" --print-order --emit-manifest > "$S/R29.txt" 2>&1; rc=$?
rc_is 2 "$rc" "R29 --print-order with --emit-manifest is a usage error"; has "$S/R29.txt" "are alternatives: give one mode" "R30 …named"
bash "$LU" --tables "$TAB" --manifest "$S/em3/m.json" --exp "$EXP" --root "$RR" --check --emit-manifest > "$S/R31.txt" 2>&1; rc=$?
rc_is 2 "$rc" "R31 --check with --emit-manifest is a usage error"; [[ ! -e "$S/em3/m.json" ]] && ok "R32 …and --check wrote no manifest" || bad "R32 --check wrote the manifest"
# ── the exit-code rule (verify2 X1): whatever stops the engine from judging is exit 2 with ONE stderr line ───────────
one() { # <id> <what> <expected text> <command…>: exit 2, exactly one stderr line, holding that text
  local id="$1" what="$2" want="$3" rc nl; shift 3
  "$@" > "$S/$id.out" 2> "$S/$id.err"; rc=$?; nl="$(wc -l < "$S/$id.err" | tr -d ' ')"
  if [[ "$rc" == 2 && "$nl" == 1 ]] && grep -qF -- "$want" "$S/$id.err"; then ok "$id $what: exit 2, one stderr line"
  else bad "$id $what: exit $rc, $nl stderr line(s): $(head -3 "$S/$id.err" | tr '\n' '|')"; fi; }
cp "$TAB" "$S/plan/locked.tables"; chmod 000 "$S/plan/locked.tables"
if [[ -r "$S/plan/locked.tables" ]]; then ok "R43 an unreadable tables file: not applicable, running as root"
else one R43 "an unreadable tables file" "cannot be read (permission denied)" bash "$LU" --tables "$S/plan/locked.tables" --print-order; fi
: > "$S/plan/zero.tables"; one R44 "a zero-byte tables file" "is empty" bash "$LU" --tables "$S/plan/zero.tables" --print-order
sed 's/$/\r/' "$TAB" > "$S/plan/crlf.tables"; one R45 "a CRLF copy of the tables" "has CRLF line endings" bash "$LU" --tables "$S/plan/crlf.tables" --print-order
{ head -3 "$TAB"; printf 'x\000y\n'; tail -n +4 "$TAB"; } > "$S/plan/nul.tables"; one R46 "a tables file holding a NUL byte" "holds NUL bytes" bash "$LU" --tables "$S/plan/nul.tables" --print-order
one R47 "the plan passed as the tables by mistake" "is not a well-formed tables file" bash "$LU" --tables "$EXP" --print-order
mkdir -p "$S/em4"; chmod 555 "$S/em4"
if ( : > "$S/em4/probe" ) 2>/dev/null; then rm -f "$S/em4/probe"; ok "R48 --emit-manifest into a read-only dir: not applicable, running as root"
else one R48 "--emit-manifest into a read-only dir" "--emit-manifest failed: $S/em4/m.json was not written (" bash "$LU" --tables "$TAB" --manifest "$S/em4/m.json" --emit-manifest; fi
chmod 755 "$S/em4"
mkdir -p "$S/nonode"; for c in dirname readlink tr wc; do ln -sf "$(command -v "$c")" "$S/nonode/$c"; done
one R49 "node absent from PATH" "node is not on PATH" env PATH="$S/nonode" "$(command -v bash)" "$LU" --tables "$TAB" --manifest "$S/em1/m.json" --emit-manifest
one R50 "an unplanned status 1 (LAND_FAULT_EXIT=1) is not passed off as a verdict" "stopped by an unplanned error (status 1)" env LAND_FAULT_EXIT=1 bash "$LU" --tables "$TAB" --print-order
one R51 "an unplanned status 127 (LAND_FAULT_EXIT=127)" "stopped by an unplanned error (status 127)" env LAND_FAULT_EXIT=127 bash "$LU" --tables "$TAB" --print-order
one R52 "a [MANIFEST] block that is not JSON under --check (the same code as --emit-manifest)" "manifest generation failed (node): [MANIFEST] is not JSON" bash "$LU" --tables "$S/plan/badman.tables" --manifest "$MAN" --exp "$EXP" --check --only L1 --root "$RR"
cp "$EXP" "$S/plan/locked.json"; chmod 000 "$S/plan/locked.json"
if [[ -r "$S/plan/locked.json" ]]; then ok "R53 an unreadable --exp: not applicable, running as root"
else one R53 "an unreadable --exp" "--exp: cannot read" bash "$LU" --tables "$TAB" --manifest "$MAN" --exp "$S/plan/locked.json" --check --only L1 --root "$RR"; fi
one R54 "-h on code read from stdin (verify2 m2)" "-h: cannot locate this engine's own file" bash -s -- -h < "$LU"
bash "$LU" -h > "$S/R55.txt" 2>&1; rc=$?; [[ "$rc" == 0 ]] && grep -q '^# USAGE' "$S/R55.txt" && ok "R55 control: -h from the file prints the header (exit 0)" || bad "R55 -h: exit $rc"
git init -q -b main "$S/r-nocommit" || exit 2
one R56 "--root a repo with no commit (verify2 m5)" "has no commit (HEAD does not resolve)" lu --check --only L1 --root "$S/r-nocommit"
mkdir -p "$S/planshim"; printf '#!/bin/sh\nif [ "$#" = 2 ] && [ "$1" = - ]; then cat > /dev/null; exit 0; fi\nexec "%s" "$@"\n' "$(command -v node)" > "$S/planshim/node"; chmod +x "$S/planshim/node"
one R57 "a plan agreement that printed nothing (verify2 m4)" "the plan agreement (node) ended without a verdict line — its output: (empty)" env PATH="$S/planshim:$PATH" bash "$LU" --tables "$TAB" --manifest "$MAN" --exp "$EXP" --check --only L1 --root "$RR"
cp "$MAN" "$S/plan/locked.manifest.json"; chmod 000 "$S/plan/locked.manifest.json"
if [[ -r "$S/plan/locked.manifest.json" ]]; then ok "R58 an unreadable --manifest under --check: not applicable, running as root"
else one R58 "an unreadable --manifest under --check" "--manifest: cannot read" bash "$LU" --tables "$TAB" --manifest "$S/plan/locked.manifest.json" --exp "$EXP" --check --only L1 --root "$RR"; fi
chmod 644 "$S/plan/locked.tables" "$S/plan/locked.json" "$S/plan/locked.manifest.json"
# ── round 4: a stdout that cannot be written is no verdict (cross/verdict-integrity.md S3) ───────────────────────────
RF="$(mkrepo r-F)" || exit 2; build_L1 "$RF"; backdate "$RF/$A"; NF="$(git -C "$RF" rev-list --count HEAD)"
shut() { # <id> <what> <closed|ro> <command…>: stdout closed (>&-) or read-only (1</dev/null) → exit 2, ONE stderr line
  local id="$1" what="$2" how="$3" rc nl; shift 3
  if [[ "$how" == closed ]]; then "$@" >&- 2> "$S/$id.err"; else "$@" 1</dev/null 2> "$S/$id.err"; fi; rc=$?
  nl="$(wc -l < "$S/$id.err" | tr -d ' ')"
  if [[ "$rc" == 2 && "$nl" == 1 ]] && grep -qF "cannot write to stdout" "$S/$id.err"; then ok "$id $what: exit 2, one stderr line"
  else bad "$id $what: exit $rc, $nl stderr line(s): $(head -3 "$S/$id.err" | tr '\n' '|')"; fi; }
shut R59 "--print-order with stdout closed" closed bash "$LU" --tables "$TAB" --print-order
shut R60 "--print-order with stdout read-only" ro bash "$LU" --tables "$TAB" --print-order
mkdir -p "$S/em5"; shut R61 "--emit-manifest with stdout closed" closed bash "$LU" --tables "$TAB" --manifest "$S/em5/m.json" --emit-manifest
[[ -z "$(ls -A "$S/em5")" ]] && ok "R62 …and no manifest was written" || bad "R62 wrote: $(ls -A "$S/em5")"
shut R63 "--check with stdout closed" closed lu --check --only L1 --root "$RF"
shut R64 "a landing with stdout closed" closed lu --only L1 --root "$RF"
[[ "$(git -C "$RF" rev-list --count HEAD)" == "$NF" ]] && ok "R65 …and nothing landed" || bad "R65 the landing ran with stdout closed"
bash "$LU" -h >&- 2> "$S/R66.err"; rc=$?
[[ "$rc" == 2 && "$(wc -l < "$S/R66.err" | tr -d ' ')" == 1 ]] && grep -qF -- "-h: could not print the help" "$S/R66.err" && ok "R66 -h with stdout closed: exit 2, one stderr line" || bad "R66 -h with stdout closed: exit $rc, $(head -3 "$S/R66.err" | tr '\n' '|')"
# ── round 4: every child whose output is read as a list or a verdict is checked (verify3 S1) ────────────────────────
REALFIND="$(command -v find)"; REALNODE="$(command -v node)"; mkdir -p "$S/fshim" "$S/nshim" "$S/pgfail" "$S/gfail"
# find: FIND_GONE=1 adds a listed-then-vanished file to the freshness scan (find <dir> -type f -print0), FIND_FAIL=1 fails
# the patch listing (-maxdepth); everything else is the real find
cat > "$S/fshim/find" <<SH
#!/bin/sh
if [ "\${FIND_GONE:-}" = 1 ] && [ "\$#" = 4 ] && [ "\$2\$3\$4" = "-typef-print0" ]; then printf '%s\0' "\$1/.gone.tmp"; fi
case " \$* " in *" -maxdepth "*) [ "\${FIND_FAIL:-}" = 1 ] && { echo "find: simulated failure" >&2; exit 1; };; esac
exec "$REALFIND" "\$@"
SH
printf '#!/bin/sh\n[ "$1" = -e ] && { echo "simulated node failure" >&2; exit 1; }\nexec "%s" "$@"\n' "$REALNODE" > "$S/nshim/node"
printf '#!/bin/sh\necho "pgrep: simulated failure" >&2\nexit 3\n' > "$S/pgfail/pgrep"
# git: fails (status 128) when its argv holds $GIT_FAIL, else the real git
printf '#!/bin/sh\ncase " $* " in *" $GIT_FAIL "*) echo "fatal: simulated failure" >&2; exit 128;; esac\nexec "%s" "$@"\n' "$REALGIT" > "$S/gfail/git"
chmod +x "$S/fshim/find" "$S/nshim/node" "$S/pgfail/pgrep" "$S/gfail/git"
env FIND_GONE=1 PATH="$S/fshim:$PATH" bash "$LU" --tables "$TAB" --manifest "$MAN" --exp "$EXP" --check --only L1 --root "$RF" > "$S/R67.txt" 2>&1; rc=$?
[[ "$rc" == 0 ]] && grep -qF "WARN    written less than 120s ago" "$S/R67.txt" && grep -qF "wave97-alpha/.gone.tmp" "$S/R67.txt" && ok "R67 a file listed then gone by the stat counts as fresh under --check (a warning, exit 0)" || bad "R67 vanished file under --check: exit $rc, $(grep -E 'WARN|SUMMARY|land-units:' "$S/R67.txt" | tr '\n' '|')"
env FIND_GONE=1 PATH="$S/fshim:$PATH" bash "$LU" --tables "$TAB" --manifest "$MAN" --exp "$EXP" --only L1 --root "$RF" > "$S/R68.txt" 2>&1; rc=$?
rc_is 2 "$rc" "R68 the landing refuses on a file listed then gone by the stat"; has "$S/R68.txt" "lane files were written less than 120s ago — refusing" "R69 …as a fresh lane file"
[[ "$(git -C "$RF" rev-list --count HEAD)" == "$NF" ]] && ok "R70 …and nothing landed" || bad "R70 the landing ran past a vanished file"
one R71 "--check with a failing freshness scan (node)" "the freshness scan of $A/ (find | node) failed: simulated node failure" env PATH="$S/nshim:$PATH" bash "$LU" --tables "$TAB" --manifest "$MAN" --exp "$EXP" --check --only L1 --root "$RF"
one R72 "a landing with a failing freshness scan (node)" "the freshness scan of $A/ (find | node) failed" env PATH="$S/nshim:$PATH" bash "$LU" --tables "$TAB" --manifest "$MAN" --exp "$EXP" --only L1 --root "$RF"
[[ "$(git -C "$RF" rev-list --count HEAD)" == "$NF" ]] && ok "R73 …and nothing landed" || bad "R73 the landing ran past a failed freshness scan"
NL="$RF/$A/nl
name.txt"; echo x > "$NL"
lu --check --only L1 --root "$RF" > "$S/R74.txt" 2>&1; rc=$?
# exactly that one file is fresh (the backdated ones are not), printed as one name with its newline as \n
[[ "$rc" == 0 ]] && grep -qxF "  WARN    written less than 120s ago (an instrument may still be writing; the landing refuses): $A/nl\\nname.txt" "$S/R74.txt" && ok "R74 a fresh file with a newline in its name is ONE fresh file (printed with \\n), exit 0" || bad "R74 newline name: exit $rc, $(grep -E 'WARN|SUMMARY|land-units:' "$S/R74.txt" | tr '\n' '|')"
rm -f "$NL"
mkdir -p "$RF/$A/locked"; echo x > "$RF/$A/locked/f"; chmod 000 "$RF/$A/locked"
if ( ls "$RF/$A/locked" ) >/dev/null 2>&1; then ok "R75 an unlistable lane subdir: not applicable, running as root"
else one R75 "an unlistable lane subdir" "cannot list the lane dir $A/ (find)" lu --check --only L1 --root "$RF"; fi
chmod 755 "$RF/$A/locked"; rm -rf "${RF:?}/$A/locked"
one R76 "a failing patch listing (find -maxdepth)" "cannot list the patches of $A/ (find): find: simulated failure" env FIND_FAIL=1 PATH="$S/fshim:$PATH" bash "$LU" --tables "$TAB" --manifest "$MAN" --exp "$EXP" --check --only L1 --root "$RF"
one R77 "a failing busy scan (pgrep status 3)" "the busy scan (pgrep) failed (status 3): pgrep: simulated failure" env PATH="$S/pgfail:$PATH" bash "$LU" --tables "$TAB" --manifest "$MAN" --exp "$EXP" --check --only L1 --root "$RF"
one R78 "a failing index check (git diff-index --quiet)" "git diff-index (the index check) failed (status 128)" env GIT_FAIL="--quiet" PATH="$S/gfail:$PATH" bash "$LU" --tables "$TAB" --manifest "$MAN" --exp "$EXP" --check --only L1 --root "$RF"
one R79 "a failing ignored-files scan (git ls-files)" "git ls-files (the ignored-files scan of $A/) failed: fatal: simulated failure" env GIT_FAIL="--ignored" PATH="$S/gfail:$PATH" bash "$LU" --tables "$TAB" --manifest "$MAN" --exp "$EXP" --check --only L1 --root "$RF"
one R80 "a failing history read (git log, --from)" "git log failed in $RF: fatal: simulated failure" env GIT_FAIL="--format=%s" PATH="$S/gfail:$PATH" bash "$LU" --tables "$TAB" --manifest "$MAN" --exp "$EXP" --check --only L1 --from L1:U2 --root "$RF"
# the plan agreement printed its verdict line, then node failed: no verdict either (its status is checked too)
mkdir -p "$S/pshim"; printf '#!/bin/sh\nif [ "$#" = 2 ] && [ "$1" = - ]; then "%s" "$@"; echo "simulated late failure" >&2; exit 1; fi\nexec "%s" "$@"\n' "$REALNODE" "$REALNODE" > "$S/pshim/node"; chmod +x "$S/pshim/node"
one R83 "a plan agreement whose node failed after its verdict line" "the plan agreement (node) failed" env PATH="$S/pshim:$PATH" bash "$LU" --tables "$TAB" --manifest "$MAN" --exp "$EXP" --check --only L1 --root "$RF"
# the export tree is copied with tar, then cp -Rp per revert dry-run: a failed copy is no verdict (not a red dry-run)
mkdir -p "$S/tshim" "$S/cshim"; printf '#!/bin/sh\necho "tar: simulated failure" >&2\nexit 1\n' > "$S/tshim/tar"
printf '#!/bin/sh\n[ "$1" = -Rp ] && { echo "cp: simulated failure" >&2; exit 1; }\nexec "%s" "$@"\n' "$(command -v cp)" > "$S/cshim/cp"; chmod +x "$S/tshim/tar" "$S/cshim/cp"
one R84 "a failing export-tree copy (tar)" "the export-tree copy (tar) failed: tar: simulated failure" env PATH="$S/tshim:$PATH" bash "$LU" --tables "$TAB" --manifest "$MAN" --exp "$EXP" --check --only L1 --root "$RF"
one R85 "a failing export-tree copy (cp -Rp)" "the export-tree copy (cp) failed: cp: simulated failure" env PATH="$S/cshim:$PATH" bash "$LU" --tables "$TAB" --manifest "$MAN" --exp "$EXP" --check --only L1 --root "$RF"
one R86 "a failing HEAD read (git rev-parse --short)" "git rev-parse HEAD failed in $RF" env GIT_FAIL="--short" PATH="$S/gfail:$PATH" bash "$LU" --tables "$TAB" --manifest "$MAN" --exp "$EXP" --check --only L1 --root "$RF"
cp "$RF/$A/_note.md" "$S/note.keep"; chmod 000 "$RF/$A/_note.md"
if [[ -r "$RF/$A/_note.md" ]]; then ok "R81 an unreadable lane note: not applicable, running as root"
else one R81 "an unreadable lane note" "cannot read $A/_note.md (permission denied)" lu --check --only L1 --root "$RF"; fi
chmod 644 "$RF/$A/_note.md"; backdate "$RF/$A"
# mid-landing (the records are staged): a failing records filter stops with 3 and one line, nothing committed
env GIT_FAIL="-z" PATH="$S/gfail:$PATH" bash "$LU" --tables "$TAB" --manifest "$MAN" --exp "$EXP" --only L1 --root "$RF" > "$S/R87.out" 2> "$S/R87.err"; rc=$?
[[ "$rc" == 3 && "$(wc -l < "$S/R87.err" | tr -d ' ')" == 1 ]] && grep -qF "git diff-index (the records filter) failed: fatal: simulated failure" "$S/R87.err" && ok "R87 a failing records filter mid-landing: exit 3, one stderr line" || bad "R87 records filter: exit $rc, $(head -3 "$S/R87.err" | tr '\n' '|')"
[[ "$(git -C "$RF" rev-list --count HEAD)" == "$NF" ]] && ok "R88 …nothing committed" || bad "R88 a commit was made past a failed records filter"
git -C "$RF" reset -q    # unstage the records (the hint the line gives), in the scratch repo
lu --only L1 --root "$RF" > "$S/R82.txt" 2>&1; rc=$?
rc_is 0 "$rc" "R82 control: with every child healthy and stdout open the same repo lands"
# ── round 4: the [MANIFEST] defaults (cross/forward-use-chain.md F2): an omitted deliveryContract is null = "none" ───
node -e 'const m = JSON.parse(require("fs").readFileSync(process.argv[1], "utf8")); process.exit(m.deliveryContract === null && m.records.forceAddWhy === null && m.branch === "main" ? 0 : 1)' "$MAN" \
  && ok "R89 the wave-97 tables omit deliveryContract / forceAddWhy: the manifest writes both as null (records.forceAddWhy) (the documented neutral default)" || bad "R89 the [MANIFEST] defaults: $(grep -E '"(deliveryContract|forceAddWhy|branch)"' "$MAN" | tr '\n' '|')"
q="'"; PAT="$(grep -o "pgrep -f '[^']*'" "$LU")"; PAT="${PAT%%$'\n'*}"; PAT="${PAT#"pgrep -f $q"}"; PAT="${PAT%"$q"}"
[[ -n "$PAT" ]] && ok "R19 the busy pattern is read from the engine: $PAT" || bad "R19 no busy pattern found in the engine"
m=0; for c in "bash /x/tools/titan/ab-arms.sh --run" "bash /x/results/wave55-gate/ab-arms55.sh" "bash /x/ab-arms123.sh" "bash tools/titan/gate-driver.sh run"; do grep -qE "$PAT" <<<"$c" && m=$((m+1)); done
[[ "$m" == 4 ]] && ok "R20 it matches the shared runner ab-arms.sh, a per-wave ab-arms<NN>.sh and gate-driver.sh" || bad "R20 matched $m of 4"
grep -qE "$PAT" <<<'bash /x/ab-armsX.sh' && bad "R21 ab-armsX.sh matched" || ok "R21 …and not ab-armsX.sh"
# ── closing step: a report that breaks AFTER the banner with no fatal signal (verify4 item 2). SIGPIPE is ignored (the
# engine inherits it) and stdout is a pipe whose reader leaves after the line holding <upto>: bash 3.2 used to leave with
# status 0 — "landable" on a plan the check rejects, "landed" having landed nothing. Now no 0 or 1 stands. ─────────────
RP="$(mkrepo r-P)" || exit 2; build_L1 "$RP"; backdate "$RP/$A"; NP="$(git -C "$RP" rev-list --count HEAD)"
echo '{}' > "$S/plan/exp-empty.json"
gone() { # <id> <what> <exit> <expected text> <upto> <command…>: exit <exit>, exactly one stderr line holding the text
  local id="$1" what="$2" want="$3" text="$4" upto="$5" rc nl; shift 5
  ( trap '' PIPE; "$@" 2> "$S/$id.err" | { while IFS= read -r l; do [[ "$l" == *"$upto"* ]] && break; done; }; exit "${PIPESTATUS[0]}" ); rc=$?
  nl="$(wc -l < "$S/$id.err" | tr -d ' ')"
  if [[ "$rc" == "$want" && "$nl" == 1 ]] && grep -qF -- "$text" "$S/$id.err"; then ok "$id $what: exit $want, one stderr line"
  else bad "$id $what: exit $rc, $nl stderr line(s): $(head -3 "$S/$id.err" | tr '\n' '|')"; fi; }
bash "$LU" --tables "$TAB" --manifest "$MAN" --exp "$S/plan/exp-empty.json" --check --only L1 --root "$RP" > "$S/R90.txt" 2>&1; rc=$?
rc_is 1 "$rc" "R90 control: with stdout open, the {} plan is a verdict (NOT landable)"
gone R91 "the same --check, its reader gone after the banner (SIGPIPE ignored)" 2 "the report was lost — no verdict" "land-units.sh — wave" bash "$LU" --tables "$TAB" --manifest "$MAN" --exp "$S/plan/exp-empty.json" --check --only L1 --root "$RP"
gone R92 "--check on the agreeing plan, reader gone after the banner" 2 "the report was lost — no verdict" "land-units.sh — wave" lu --check --only L1 --root "$RP"
gone R93 "a landing, reader gone after the banner" 2 "the report was lost — nothing was touched" "land-units.sh — wave" lu --only L1 --root "$RP"
[[ "$(git -C "$RP" rev-list --count HEAD)" == "$NP" ]] && ok "R94 …and nothing landed" || bad "R94 the landing ran with its report gone"
gone R95 "--print-order, reader gone after the banner" 2 "the report was lost — no verdict" "land-units.sh — wave" bash "$LU" --tables "$TAB" --print-order
mkdir -p "$S/em6"; gone R96 "--emit-manifest, reader gone after the banner" 2 "the report was lost — no verdict" "land-units.sh — wave" bash "$LU" --tables "$TAB" --manifest "$S/em6/m.json" --emit-manifest
RQ="$(mkrepo r-Q)" || exit 2; build_L1 "$RQ"; backdate "$RQ/$A"; NQ="$(git -C "$RQ" rev-list --count HEAD)"
# the reader leaves after the records commit's line; a git shim makes every `git commit` take 1 s, so the reader is gone
# before the next unit's line: the landing stops between units (exit 3, resumable), the landed units whole
mkdir -p "$S/slowgit"; printf '#!/bin/sh\n[ "$1" = commit ] && sleep 1\nexec "%s" "$@"\n' "$REALGIT" > "$S/slowgit/git"; chmod +x "$S/slowgit/git"
gone R97 "a landing whose reader leaves after the records commit" 3 "the report was lost — stopped at: L1:U1 landed" "ok 00 " env PATH="$S/slowgit:$PATH" bash "$LU" --tables "$TAB" --manifest "$MAN" --exp "$EXP" --only L1 --root "$RQ"
NQ2="$(git -C "$RQ" rev-list --count HEAD)"
(( NQ2 == NQ + 2 )) && [[ -z "$(git -C "$RQ" status --porcelain --untracked-files=no)" ]] && ok "R98 …after the records and L1:U1, both whole (commits $NQ → $NQ2), tree clean; L1:U2 not landed" || bad "R98 commits $NQ → $NQ2, status: $(git -C "$RQ" status --porcelain --untracked-files=no | tr '\n' '|')"
one R104 "an unplanned status 0 (LAND_FAULT_EXIT=0; bash 3.2 leaves with 0 on an unbound variable)" "stopped by an unplanned error (status 0)" env LAND_FAULT_EXIT=0 bash "$LU" --tables "$TAB" --print-order
# ── closing step: the busy scan's cwd source (cross/three-env-matrix.md env 5): lsof on PATH, else /usr/sbin/lsof, else
# /proc; refused only when neither exists and a pid needs judging. PATH = every command of this PATH but lsof. ─────────
mkdir -p "$S/nolsof"; IFS=: read -ra PD <<<"$PATH"
for d in "${PD[@]}"; do [[ -d "$d" ]] || continue
  for f in "$d"/*; do b="${f##*/}"; [[ "$b" == lsof || -e "$S/nolsof/$b" || -L "$S/nolsof/$b" || ! -x "$f" ]] && continue; ln -s "$f" "$S/nolsof/$b"; done; done
if [[ -z "$(PATH="$S/nolsof"; command -v lsof)" ]]; then ok "R99 a PATH without lsof (built from this PATH)"; else bad "R99 lsof is still on the stripped PATH"; fi
plant "$RP" gate-driver.sh; sleep 1
env PATH="$S/nolsof" bash "$LU" --tables "$TAB" --manifest "$MAN" --exp "$EXP" --check --only L1 --root "$RP" > "$S/R100.txt" 2>&1; rc=$?
[[ "$rc" == 0 ]] && grep -qF "; cwd $RP)" "$S/R100.txt" && ok "R100 lsof off PATH: the planted pid's cwd is still read (/usr/sbin/lsof or /proc), exit 0" || bad "R100 lsof off PATH: exit $rc, $(grep -E 'busy|note|land-units:' "$S/R100.txt" | tr '\n' '|')"
one R101 "no lsof anywhere and no /proc, a pid to judge" "the busy scan cannot read a process's cwd: no lsof" env PATH="$S/nolsof" LAND_LSOF_FALLBACK=/nonexistent LAND_PROC_DIR=/nonexistent bash "$LU" --tables "$TAB" --manifest "$MAN" --exp "$EXP" --check --only L1 --root "$RP"
unplant "$BP"
env PATH="$S/nolsof" LAND_LSOF_FALLBACK=/nonexistent LAND_PROC_DIR=/nonexistent bash "$LU" --tables "$TAB" --manifest "$MAN" --exp "$EXP" --check --only L1 --root "$RP" > "$S/R102.txt" 2>&1; rc=$?
rc_is 0 "$rc" "R102 …with no pid to judge, the same host is not refused"
# ── closing step: no builtin writer piped into a reader that leaves early (cross/linux-ci.md S1: `echo | awk …exit` wrote
# into a closed pipe — a stray "echo: write error" line). Static: the race fired once in five runs, never on demand. ────
LINT="$(grep -nE '(echo|printf)[^|]*[|] *(head|grep -q|awk[^|]*exit *[}])' "$LU" | grep -vE '^[0-9]+: *#')"
[[ -z "$LINT" ]] && ok "R103 the engine pipes no echo / printf into head, grep -q or an awk that exits early" || bad "R103 early-exit pipe: $LINT"
}

echo; echo "SUMMARY  $PASS passed / $FAIL failed"
(( FAIL == 0 ))
