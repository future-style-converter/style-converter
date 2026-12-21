#!/usr/bin/env bash
# tools/titan/build-hash.sh <label> [--out <file>] [--root <dir>] [--code-paths <file>]
#
# What: records whether the app INSTALLED on the emulator and the simulator is
# byte for byte the app that was BUILT, as one labelled block:
#   == <label> — <utc iso> — HEAD <short sha>[ + uncommitted code changes (tracked or untracked)]
#      <one line per uncommitted code file, when there are any>
#   android  serial=…  built app-debug.apk sha1=…  installed base.apk sha1=…
#   android  MATCH | MISMATCH
#   ios      udid=…  built .app digest=…  installed .app digest=…
#   ios      MATCH | MISMATCH
#   asset    sha1 ios=… android=…  (…)
#   <blank line>
# The block always goes to stdout; it is appended to --out only when given.
#
# Why: the standing constraint (docs/BACKLOG.md, "A device A/B that claims to
# EXCLUDE a code change records the installed base.apk sha1 against the APK it
# built"): a gate run without this record is a score, not evidence. Run it
# WHILE the run's devices are up (the gate driver tears the emulator down when
# it ends) and before anything rebuilds the harness apps.
#   Android: sha1 of the installed base.apk computed ON the device (one shell
#            command, no pull, so a capture in progress is not disturbed) vs
#            the sha1 of the APK provision-devices.sh built.
#   iOS:     a digest over every file of the installed .app container vs the
#            same digest over the built .app (simctl install copies the bundle).
#   Dirty:   `git status --porcelain --untracked-files=all` over the code
#            paths, so an UNTRACKED source the build compiles is seen (wave-55
#            plan-skeptic S1); the paths come from ONE file, --code-paths.
#   Asset:   both bundles embed the last test-all IR (the apk's
#            assets/tmpOutput.json, the .app's tmpOutput.json), so a digest
#            compares across launches only with the same asset line (S9).
#
# Provenance: tools/titan/results/wave55-gate/installed-build-hash.sh (git blob
# 890be6e9712832d0d9bc20908fcc0e5430370108). The block text is that copy's,
# unchanged. What changed, and why:
#   - The record file was build-hashes.txt BESIDE the script, so the target was
#     chosen by where the copy lived: the reason it was forked every wave. Now
#     --out names it, and without --out nothing is written.
#   - The tree was "four levels above the script"; now --root (default: the
#     repo this script sits in).
#   - The code-path list was embedded; now --code-paths (default: the
#     code-paths.txt beside this script — an A/B arm checks other commits out
#     in --root, where that file may differ or be absent).
#   - The device pool was hard-coded to /tmp/titan-device-pool; now
#     $TITAN_DEVICE_POOL_DIR (that default), and adb / xcrun come from $ADB /
#     $XCRUN so tests can stub both.
#   - Exit code: the per-wave copy computed rc inside `{ …; } | tee`, a
#     subshell, so it always exited 0 whatever it printed. Here a MISMATCH or a
#     missing side really exits 1 (the documented contract). No record pins
#     the old rc (ab-arms55.sh only echoes it).
# Exit: 0 both MATCH; 1 a MISMATCH or a missing side; 2 usage / refusal
# (including a failed git read and an --out that cannot be appended to).
set -uo pipefail

# A stdout that is CLOSED when the script starts (`>&-`) is decided here, once,
# and fd 1 is then pointed at /dev/null. With fd 1 free, the next file this
# shell opens for a redirection can land ON fd 1 (open() hands out the lowest
# free number), and whether the `cat "$BLOCK"` at the end then fails is up to
# the shell: it failed under bash 3.2 (macOS) and exited 0 under bash 5
# (ubuntu-latest, the first CI run of this file). The flag decides instead.
# The check opens no file, so it cannot itself land on fd 1: a forked subshell
# closes ITS stderr (bash's "Bad file descriptor" line dies with it) and asks
# for a copy of fd 1, which dup2 refuses exactly when fd 1 is not open.
# (`: >&1` is no check: bash skips the dup when both numbers are equal.)
STDOUT_CLOSED=0
if ! ( exec 2>&-; exec 8>&1 ); then STDOUT_CLOSED=1; exec 1>/dev/null; fi

USAGE='usage: build-hash.sh <label> [--out <file>] [--root <dir>] [--code-paths <file>]   (env TITAN_DEVICE_POOL_DIR, ADB, XCRUN)'
refuse() { printf '%s\n  REFUSED — %s\n' "$USAGE" "$1" >&2; exit 2; }

# This script's real directory, following symlinks (bash 3.2 has no
# `readlink -f`): the default --root and --code-paths are relative to it.
SRC="${BASH_SOURCE[0]}"
while [[ -L "$SRC" ]]; do
  LINK="$(readlink "$SRC")"
  [[ "$LINK" == /* ]] && SRC="$LINK" || SRC="$(dirname "$SRC")/$LINK"
done
HERE="$(cd "$(dirname "$SRC")" && pwd)"

# Arguments: one positional label, three value flags. A value flag given
# without its value, a value flag given twice (one value would be dropped
# without a word — verify2 M4), an unknown flag and a plan flag are all usage
# errors — never silently eaten (CONTRACT §2 Parameters).
LABEL="" OUT="" ROOT="" CODE_PATHS=""
need_value() { [[ $# -ge 2 && -n "$2" && "$2" != --* ]] || refuse "$1 given without a value"; }
once() { [[ -z "$1" ]] || refuse "$2 given more than once"; }
while [[ $# -gt 0 ]]; do
  case "$1" in
    --out)        need_value "$@"; once "$OUT" "$1"; OUT="$2"; shift 2 ;;
    --root)       need_value "$@"; once "$ROOT" "$1"; ROOT="$2"; shift 2 ;;
    --code-paths) need_value "$@"; once "$CODE_PATHS" "$1"; CODE_PATHS="$2"; shift 2 ;;
    --exp|--wave) refuse "$1 is not accepted: build-hash reads no plan" ;;
    --*)          refuse "unknown flag $1" ;;
    *)            [[ -z "$LABEL" ]] || refuse "unexpected argument $1"; LABEL="$1"; shift ;;
  esac
done
[[ -n "$LABEL" ]] || refuse "no label given"

# The tree whose built apps and git state are read. It must be a git work
# tree's TOP level: the code pathspecs are relative to it, and a subdirectory
# would silently narrow the dirty check.
ROOT="${ROOT:-$HERE/../..}"
[[ -d "$ROOT" ]] || refuse "--root $ROOT is not a directory"
ROOT="$(cd "$ROOT" && pwd -P)"
TOP="$(git -C "$ROOT" --no-optional-locks rev-parse --show-toplevel 2>/dev/null)" || refuse "--root $ROOT is not inside a git work tree"
[[ "$(cd "$TOP" && pwd -P)" == "$ROOT" ]] || refuse "--root $ROOT is not the top of its git work tree ($TOP)"

# The code pathspecs, one per line; '#' comments and blank lines dropped
# (the same reading as gate-common.mjs readCodePaths). The file is opened
# ONCE, for real, on fd 3 (verify2 M2/M3), as --out is probed below: a pipe
# or process substitution is read like a file; a directory and an unreadable
# file are each refused with their own cause, not as "not found" or "has no
# pathspec" after bash's own message.
CODE_PATHS="${CODE_PATHS:-$HERE/code-paths.txt}"
[[ -e "$CODE_PATHS" ]] || refuse "code-paths file not found: $CODE_PATHS"
[[ ! -d "$CODE_PATHS" ]] || refuse "code-paths is a directory, not a file: $CODE_PATHS"
{ exec 3<"$CODE_PATHS"; } 2>/dev/null || refuse "code-paths file cannot be read: $CODE_PATHS"
SPECS=()
while IFS= read -r line <&3 || [[ -n "$line" ]]; do
  line="${line#"${line%%[![:space:]]*}"}"; line="${line%"${line##*[![:space:]]}"}"   # trim both ends
  [[ -z "$line" || "$line" == \#* ]] && continue
  SPECS+=("$line")
done
exec 3<&-
[[ ${#SPECS[@]} -gt 0 ]] || refuse "code-paths file has no pathspec: $CODE_PATHS"

# The git reads, done once and CHECKED before the block (skeptic S1): a failed
# `git status` (a mistyped pathspec magic word in the code-paths file, say)
# prints nothing on stdout, which the block would read as "clean". git's own
# message is kept on stderr; the refusal names the file to fix.
DIRTY="$(git -C "$ROOT" --no-optional-locks status --porcelain --untracked-files=all -- "${SPECS[@]}")" \
  || refuse "git status over the code paths failed (see git's message above): $CODE_PATHS"
HEAD_SHORT="$(git -C "$ROOT" --no-optional-locks rev-parse --short HEAD)" \
  || refuse "--root $ROOT has no HEAD commit"

APK="$ROOT/apps/android-harness/app/build/outputs/apk/debug/app-debug.apk"
APP="$ROOT/apps/ios-harness/build/Build/Products/Debug-iphonesimulator/StyleConverterTest.app"
PKG=com.styleconverter.test
ADB="${ADB:-${ANDROID_HOME:-$HOME/Library/Android/sdk}/platform-tools/adb}"
XCRUN="${XCRUN:-xcrun}"
POOL="${TITAN_DEVICE_POOL_DIR:-/tmp/titan-device-pool}"
# The pool markers provision-devices.sh writes: one serial / one UDID per line.
SERIAL="${ANDROID_SERIAL:-$(head -1 "$POOL/provisioned-android" 2>/dev/null)}"
UDID="$(head -1 "$POOL/provisioned-ios" 2>/dev/null)"
# A bundle's digest: sha1 of the sorted "sha1  relative-path" list of its files.
bundle_digest() { ( cd "$1" && find . -type f -print0 | sort -z | xargs -0 shasum -a 1 | shasum -a 1 | cut -d' ' -f1 ); }

# The block is written to a temp file (a redirect, not a pipe); the subshell
# hands rc back as its exit status, then the block is printed and appended.
rc=0
BLOCK="$(mktemp "${TMPDIR:-/tmp}/build-hash.XXXXXX")" || refuse "cannot create a temp file"
trap 'rm -f "$BLOCK"' EXIT
# The block's own stderr is held in a second temp file and replayed only when
# the block was written whole, so a failed write reports ONE line (M1).
ERRS="$(mktemp "${TMPDIR:-/tmp}/build-hash.XXXXXX")" || refuse "cannot create a temp file"
trap 'rm -f "$BLOCK" "$ERRS"' EXIT
# --out is probed by really opening it for append, once, BEFORE any device
# call: ONE check for every way the append could fail up front (a directory,
# a read-only file or dir, a missing dir, `name/`, a dangling link — skeptic
# S2, verify N2) instead of one predicate per shape. Its directory must
# already exist: a typo must not create a stray tree. An absent file is
# created empty here, as the append would create it.
if [[ -n "$OUT" ]]; then { : >>"$OUT"; } 2>/dev/null || refuse "--out cannot be appended to: $OUT"; fi
emit_block() {
  # DIRTY / HEAD_SHORT were read (and checked) above. Documentation under the
  # build trees (*.md) is excluded by the code-paths file, not here.
  echo "== $LABEL — $(date -u +%Y-%m-%dT%H:%M:%SZ) — HEAD $HEAD_SHORT$( [[ -z "$DIRTY" ]] || echo ' + uncommitted code changes (tracked or untracked)')"
  # Which uncommitted source files the build contains (an exclude arm lists its patch here), untracked ones included.
  [[ -z "$DIRTY" ]] || sed 's/^/   /' <<<"$DIRTY"
  built_apk="$(shasum -a 1 "$APK" 2>/dev/null | cut -d' ' -f1)"
  on_device="$("$ADB" -s "$SERIAL" shell "sha1sum \$(pm path $PKG | head -1 | sed 's/^package://')" 2>/dev/null | cut -d' ' -f1 | tr -d '\r')"
  echo "android  serial=${SERIAL:-none}  built app-debug.apk sha1=${built_apk:-MISSING}  installed base.apk sha1=${on_device:-MISSING}"
  if [[ -n "$built_apk" && "$built_apk" == "$on_device" ]]; then echo "android  MATCH"; else echo "android  MISMATCH"; rc=1; fi
  container="$("$XCRUN" simctl get_app_container "$UDID" "$PKG" app 2>/dev/null)"
  built_app="$( [[ -d "$APP" ]] && bundle_digest "$APP" )"
  on_sim="$( [[ -d "$container" ]] && bundle_digest "$container" )"
  echo "ios      udid=${UDID:-none}  built .app digest=${built_app:-MISSING}  installed .app digest=${on_sim:-MISSING}"
  if [[ -n "$built_app" && "$built_app" == "$on_sim" ]]; then echo "ios      MATCH"; else echo "ios      MISMATCH"; rc=1; fi
  asset_ios="$( [[ -f "$APP/tmpOutput.json" ]] && shasum -a 1 "$APP/tmpOutput.json" | cut -d' ' -f1 )"
  asset_and="$( [[ -f "$APK" ]] && unzip -l "$APK" assets/tmpOutput.json >/dev/null 2>&1 && unzip -p "$APK" assets/tmpOutput.json | shasum -a 1 | cut -d' ' -f1 )"
  echo "asset    sha1 ios=${asset_ios:-MISSING} android=${asset_and:-MISSING}  (the last test-all IR both bundles embed: compare digests only with the same asset line)"
  echo
}
# The block's temp file is checked (verify2 M1): on a full or size-limited
# $TMPDIR every echo fails, and digests compared from a half-written block
# would read as a MISMATCH verdict (exit 1). The block must end in its closing
# blank line — the asset line then "\n\n" — or nothing is printed or
# appended. A SUBSHELL, because bash 3.2 keeps the text of a failed echo
# buffered and flushes it into this shell's next builtin output (the REFUSED
# line below); the stale buffer dies with the subshell.
( emit_block; exit "$rc" ) >"$BLOCK" 2>"$ERRS"; rc=$?
if [[ $rc -gt 1 ]] || [[ "$(tail -c 2 "$BLOCK" 2>/dev/null | od -An -c | tr -d ' ')" != '\n\n' ]]; then
  printf '  REFUSED — could not write the block to its temp file %s (full or limited $TMPDIR?)\n' "$BLOCK" >&2; exit 2
fi
cat "$ERRS" >&2
cat "$BLOCK" 2>/dev/null; printed=$?   # its own EBADF / EPIPE line hidden: ONE REFUSED line below
(( STDOUT_CLOSED )) && printed=1        # closed at the start: the block went to /dev/null, not to the caller
# The append is checked too (S2): the probe above cannot see a full disk or a
# file replaced underneath during the device calls (pinned by a test whose adb
# stub turns --out into a directory). The block is on stdout either way.
if [[ -n "$OUT" ]] && ! cat "$BLOCK" >>"$OUT"; then
  printf '  REFUSED — could not append the block to --out %s\n' "$OUT" >&2; exit 2
fi
# stdout that cannot be written (closed, a full file) is checked AFTER the
# append, so the record is kept; the verdict never reached the caller, so
# this is exit 2, not the 0 / 1 of a verdict (verify2 M4).
if [[ $printed -ne 0 ]]; then
  printf '  REFUSED — could not write the block to stdout%s\n' "${OUT:+ (it was appended to --out $OUT)}" >&2; exit 2
fi
exit $rc
