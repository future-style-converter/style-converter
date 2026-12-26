#!/usr/bin/env bash
#
# test-all.sh — run the cross-platform screenshot comparison pipeline.
#
# 1. Convert CSS → IR using the main Gradle project.
# 2. Sync IR into iOS / Android / web bundles.
# 3. (optional) Build + launch iOS on a headless simulator, capture chromeless PNGs.
# 4. (optional) Launch a headless Android emulator (if none running) + build,
#    capture chromeless PNGs, tear it down.
# 5. (optional) Start vite in capture mode, run headless Puppeteer, capture PNGs.
#
# Focus-stealing rule: NONE of the steps above are allowed to open a GUI
# window on the host Mac (Simulator.app, the emulator window, a Chrome
# window, etc.). TITAN-class runs can last hours; the laptop must remain
# usable for unrelated work throughout. See the per-step comments for how
# each platform achieves headlessness.
# 6. Run tools/visual/compare-screenshots.mjs to generate the HTML report.
#
# Platform steps are auto-skipped (with a warning) when the required tools
# are missing. The comparison report always runs and includes whatever was
# captured.
#
# Usage:
#     ./test-all.sh [input.json]         # default: fixtures/visual-test.json
#     ./test-all.sh --gate-set           # one child run per line of
#                                        #   tools/visual/gate-fixtures.txt (the
#                                        #   BASELINE run set); this env is
#                                        #   inherited by every child, the first
#                                        #   non-zero child exit is re-raised.
#                                        #   GATE_FIXTURES=<file> repoints the list.
#
# Fixture headers honoured (top-level keys the converter ignores):
#     "_capture": {"seizeOnly": true}    a motion fixture whose LIVE-clock capture
#                                        is meaningless (each platform lands on a
#                                        different animation phase → exit 4 that
#                                        says nothing about the runtimes). A bare
#                                        run is refused (exit 2) with a pointer to
#                                        tools/visual/animation-sweep.sh; a run
#                                        that sets CAPTURE_ANIMATION_TIME passes.
#
# Exit codes:
#     0    every non-skipped platform captured its full column, comparator passed
#     1    a stage failed (convert / xcodebuild / hung adb / stale-wipe post-
#          condition), or the comparator found a baseline regression
#     2    refused input (probe fixture; seize-only fixture without
#          CAPTURE_ANIMATION_TIME; >1 adb device and no ANDROID_SERIAL), lock
#          contention, or a comparator IO / ledger-schema / missing-column error
#     3-6  comparator verdicts: non-sRGB capture / unexpected cross-platform
#          divergence / stale ledger line or waiver / spec-oracle violation
#     7    COLUMN PRESENCE (retrospective A9#0, BACKLOG #5's 327-net half): a
#          platform whose SKIP_*=1 was NOT set captured fewer PNGs than the
#          IR's expected count. A missing or short column is a capture
#          FAILURE, not a result — before this the summary printed
#          "– Android: skipped" for a crashed app and the run exited 0.
#
# Environment overrides:
#     SKIP_IOS=1 SKIP_ANDROID=1 SKIP_WEB=1    skip a platform — the ONLY way a
#                                                platform may be absent from the
#                                                run without exit 7 (auto-skips for
#                                                a missing toolchain are not exempt)
#     ANDROID_SERIAL=emulator-5554             pin adb to one device; with >1 device
#                                                attached and this unset the run
#                                                ABORTS (exit 2) instead of letting
#                                                every adb call fail "more than one
#                                                device" into an empty column
#     ADB_TIMEOUT=60                           watchdog bound (s) on every adb call;
#     ADB_PULL_TIMEOUT=120+N                     `pull` gets its own, scaled by the
#                                                component count. A hung adb is
#                                                killed and the run fails (exit 1)
#     NO_CROSS_PLATFORM_GATE=1                 don't gate the 3-way pairs (for
#                                                control fixtures, whose pairs
#                                                are intentionally divergent)
#     UPDATE_BASELINE=1                        copy captures → tools/visual/baseline/
#     BASELINE=1                               compare vs baseline, fail on regression
#     SIM_DEVICE="iPhone 17 Pro"               force a specific iOS simulator (by name)
#     SIM_UDID="0BB986A6-1EAD-..."              force a specific simulator by UDID
#                                                (used by Tier 12 OS-matrix runner
#                                                to disambiguate same-name devices
#                                                across different iOS runtimes)
#     WEB_PORT=3000                            vite dev-server port
#     EMULATOR_AVD="Medium_Phone_API_36.1"     pick a specific Android AVD; otherwise
#                                                we boot the first one `emulator
#                                                -list-avds` returns
#     EMULATOR_KEEP=1                          leave the emulator running after the
#                                                run instead of tearing it down
#                                                (only meaningful when WE booted it)
#     BACKGROUND_MODE=1                        TITAN-mode: suppress every GUI / audio
#                                                hook in this script (no `open` of
#                                                the report, no notifications). The
#                                                emulator/simulator/chrome are
#                                                ALWAYS headless regardless of this
#                                                flag — BACKGROUND_MODE only mutes
#                                                the host-side niceties.
#
set -euo pipefail

# ── Display-sleep guard ──────────────────────────────────────────────────────
# puppeteer 25 / Chrome-for-Testing 150 stalls Page.captureScreenshot when the
# macOS display sleeps mid-run (13 consecutive unattended-run failures on
# 2026-07-09; interactive runs always passed). Re-exec the whole script under
# caffeinate -dimsu so unattended/overnight runs hold display+idle+system
# assertions for exactly the lifetime of this process. No-ops off-macOS.
if [[ "$(uname)" == "Darwin" ]] && command -v caffeinate >/dev/null 2>&1 && [[ -z "${_TESTALL_CAFFEINATED:-}" ]]; then
    export _TESTALL_CAFFEINATED=1
    exec caffeinate -dimsu "$0" "$@"
fi

# ── --gate-set driver (retrospective A12#3) ──────────────────────────────────
# `./test-all.sh --gate-set` runs one CHILD test-all per fixture listed in
# tools/visual/gate-fixtures.txt, each inheriting this process's environment
# (BASELINE=1, SKIP_*, CAPTURE_*, …). Why a list rather than one fixture: the
# exit-5 stale check (a ledger line or an `_expect.waive` whose pair now
# PASSES must be deleted) can only fire on a fixture the gate actually RUNS,
# and the documented gate ran fixtures/visual-test.json alone — so 6 of 29
# ledger lines and every waiver lived in fixtures nothing exercised and
# could never go stale or be validated (the Sepia staleness sat 5 days).
# Placed BEFORE the single-run lock: each child takes and releases the lock
# itself; the driver only sequences, tallies, and re-raises the first
# non-zero exit. bash 3.2 safe (no arrays needed beyond the env override).
_gate_set_fixtures() {   # $1 = list file → one fixture path per line; `#` lines and blanks dropped
    local _fx _rest
    # `read` splits on IFS, so a trailing "# comment" after the path lands in
    # _rest and is discarded; surrounding whitespace is stripped by `read`.
    while read -r _fx _rest || [[ -n "$_fx" ]]; do
        [[ -z "$_fx" || "$_fx" == \#* ]] && continue
        echo "$_fx"
    done < "$1"
}
# 0 when at least one committed PNG under $2 names a component of fixture $1
# (baseline files are `{platform}__{NNN}_{Name}.png`; Name may be a nested
# child, so the fixture's component tree is walked recursively).
_gate_fixture_has_baselines() {   # $1 = fixture path, $2 = baseline dir
    node -e '
      const fs = require("fs");
      const doc = JSON.parse(fs.readFileSync(process.argv[1], "utf8"));
      const names = new Set();
      const walk = (c) => { for (const [k, v] of Object.entries(c ?? {})) { names.add(k); if (v && v.children) walk(v.children); } };
      walk(doc.components);
      const hit = fs.existsSync(process.argv[2]) && fs.readdirSync(process.argv[2]).some((f) => {
        const m = f.match(/^(?:iOS|Android|web)__\d+_(.+)\.png$/); return m && names.has(m[1]);
      });
      process.exit(hit ? 0 : 1);
    ' "$1" "$2" 2>/dev/null
}
if [[ "${1:-}" == "--gate-set" ]]; then
    _gs_root="$(cd "$(dirname "$0")" && pwd)"
    # Children are re-invoked by ABSOLUTE path: `$0` can be a bare relative
    # name (`bash test-all.sh --gate-set`) that an exec would look up on
    # $PATH and miss.
    _gs_self="$_gs_root/$(basename "$0")"
    _gs_list="${GATE_FIXTURES:-$_gs_root/tools/visual/gate-fixtures.txt}"
    if [[ ! -f "$_gs_list" ]]; then
        echo "[test-all] --gate-set: fixture list not found: $_gs_list" >&2
        exit 2
    fi
    _gs_rc=0; _gs_n=0; _gs_summary=""
    for _fx in $(_gate_set_fixtures "$_gs_list"); do
        _gs_n=$(( _gs_n + 1 ))
        _gs_tag=""; _gs_baseline="${BASELINE:-0}"
        # BASELINE=1 on a fixture with NO committed baseline would exit 2 ("0
        # comparisons ran") on every unseeded fixture and make the whole set
        # useless until devices seed them. Downgrade THAT child to gate-only
        # (cross-platform gate + spec oracle still apply) — loudly, and
        # tagged in the summary so the downgrade cannot pass for a result.
        if [[ "$_gs_baseline" == "1" ]] && ! _gate_fixture_has_baselines "$_gs_root/$_fx" "$_gs_root/tools/visual/baseline"; then
            echo "[test-all] --gate-set: $_fx has NO committed baseline under tools/visual/baseline/ — running it WITHOUT --baseline (gate + oracle only); seed with: UPDATE_BASELINE=1 ./test-all.sh $_fx" >&2
            _gs_baseline=0; _gs_tag="   (gate-only: no committed baseline)"
        fi
        echo; echo "━━━ gate set [$_gs_n]: $_fx ━━━"
        _gs_child_rc=0
        BASELINE="$_gs_baseline" "$_gs_self" "$_fx" || _gs_child_rc=$?
        _gs_summary="$_gs_summary
  exit $_gs_child_rc  $_fx$_gs_tag"
        # First non-zero exit wins — the earliest failure is the one the
        # operator should read first; later children still run so one broken
        # fixture does not hide the verdict on the rest.
        [[ "$_gs_child_rc" -ne 0 && "$_gs_rc" -eq 0 ]] && _gs_rc=$_gs_child_rc
    done
    if [[ "$_gs_n" -eq 0 ]]; then
        echo "[test-all] --gate-set: $_gs_list lists no fixtures — a gate set that runs nothing must not pass" >&2
        exit 2
    fi
    echo; echo "━━━ gate set summary — $_gs_n fixture(s), first non-zero exit re-raised ━━━$_gs_summary"
    exit "$_gs_rc"
fi

# ── Single-run lock ──────────────────────────────────────────────────────────
# Two test-all.sh invocations in parallel will race on several shared paths:
#   out/tmpOutput.json, tools/visual/report/, the Android/iOS IR asset bundles,
#   the iOS xcodebuild DerivedData + build.db, the Vite dev server port,
#   and the Android installDebug APK staging area.
# macOS ships without flock(1), so we roll a `mkdir`-based advisory lock.
# `mkdir` is atomic on the local filesystem, so the first caller wins and
# everyone else aborts cleanly with a readable message. A leftover lock from
# a crashed run self-heals in the common case: if the pid recorded inside
# the lock is provably dead we reclaim it (see below). Only a live-pid lock
# — or one whose pid file is missing/garbled, which could be a runner that
# just mkdir'd and hasn't written its pid yet — demands manual `rm -rf`.
# Skip the lock when TESTALL_SKIP_LOCK=1 (used by sub-scripts that already
# hold it, e.g. our own retry loops).
LOCK="/tmp/style-converter-testall.lock"
# Whether THIS process created $LOCK (TESTALL_SKIP_LOCK runs never own it —
# the parent, e.g. run-titan.sh, does). The EXIT handler below must only
# ever remove a lock we own.
LOCK_ACQUIRED=0
if [[ -z "${TESTALL_SKIP_LOCK:-}" ]]; then
  if ! mkdir "$LOCK" 2>/dev/null; then
    other_pid=$(cat "$LOCK/pid" 2>/dev/null || echo "")
    # Stale-lock self-heal: `kill -0` probes process existence without
    # signalling. If the recorded pid is numeric and provably dead, the
    # previous run crashed (or its EXIT handler was killed mid-flight — see
    # the handler comment below for how that happened) and the lock is
    # stale; reclaim it instead of demanding a manual `rm -rf`.
    if [[ "$other_pid" =~ ^[0-9]+$ ]] && ! kill -0 "$other_pid" 2>/dev/null; then
      echo "[test-all] stale lock: pid $other_pid is dead — reclaiming $LOCK" >&2
      rm -rf "$LOCK"
      # Re-acquire atomically — a concurrent invocation may have raced us
      # to the same reclaim; whoever wins mkdir runs, the loser aborts.
      if ! mkdir "$LOCK" 2>/dev/null; then
        echo "[test-all] another run grabbed the lock during reclaim — aborting" >&2
        exit 2
      fi
    else
      echo "[test-all] another run is in progress (pid=${other_pid:-?}, lock=$LOCK)" >&2
      echo "[test-all] remove $LOCK if you know no other run is active" >&2
      exit 2
    fi
  fi
  echo "$$" > "$LOCK/pid"
  LOCK_ACQUIRED=1
fi

# Cleanup handler. Runs on EXIT — the signal traps below route INT/TERM/HUP
# through `exit`, so it fires exactly once on every way out. The vite
# section further down temporarily swaps the EXIT trap for one that chains
# vite cleanup into this handler, then restores it.
_testall_on_exit() {
    # Cleanup must be unkillable-by-error: the handler inherits `set -e`,
    # and any failing command aborts it MID-WAY. That was the stale-lock
    # bug (IR v2 verification, 2026-07-10): after an EMULATOR_KEEP=1 run
    # whose stdout reader had gone away right after the summary, the
    # teardown's log line failed with a broken-pipe write error, `set -e`
    # killed the handler, and the lock release below never ran — every
    # later invocation then aborted against a dead pid.
    set +e
    # Same failure family: a write to a closed pipe/PTY must not
    # SIGPIPE-kill the handler between teardown and lock release.
    trap '' PIPE
    # Teardown BEFORE lock release: the lock guards the emulator/adb
    # singletons, so hold it until the emulator we booted is actually gone.
    # The function is defined further down (bash resolves function calls at
    # runtime, so the forward reference is fine) and no-ops unless WE
    # booted the emulator — it checks EMULATOR_STARTED_BY_US and
    # EMULATOR_KEEP itself.
    if declare -F _teardown_headless_emulator >/dev/null 2>&1; then
        _teardown_headless_emulator
    fi
    # Release the lock we own. TESTALL_SKIP_LOCK runs skip this via the
    # LOCK_ACQUIRED guard so they can't remove the parent's lock.
    if [[ "$LOCK_ACQUIRED" == "1" ]]; then
        rm -rf "$LOCK" 2>/dev/null
    fi
    # The bounded-adb hang marker (defined in the Android section; empty
    # when we exit before reaching it).
    [[ -n "${ADB_HANG_FLAG:-}" ]] && rm -f "$ADB_HANG_FLAG" 2>/dev/null
}
# Installed even when TESTALL_SKIP_LOCK=1: parent-held-lock runs still need
# the emulator teardown on exit (previously they got NO trap at all, so a
# run-titan --all-platforms invocation leaked the headless emulator).
trap _testall_on_exit EXIT
# Fatal signals exit with the conventional 128+signo code, which fires the
# EXIT trap above. Trapping the cleanup function on the signals directly —
# the old scheme — had two bugs: bash RESUMES the script after a trapped
# signal (a Ctrl-C'd run kept running with the lock already released), and
# cleanup then ran a second time at EOF.
trap 'exit 130' INT
trap 'exit 143' TERM
trap 'exit 129' HUP

# ── Configuration ────────────────────────────────────────────────────────────
PROJECT_ROOT="$(cd "$(dirname "$0")" && pwd)"
INPUT_JSON="${1:-fixtures/visual-test.json}"

OUTPUT_DIR="$PROJECT_ROOT/out"
IOS_DIR="$PROJECT_ROOT/apps/ios-harness"
ANDROID_DIR="$PROJECT_ROOT/apps/android-harness"
WEB_DIR="$PROJECT_ROOT/apps/web-harness"
TOOLS_VISUAL_DIR="$PROJECT_ROOT/tools/visual"

IOS_BUNDLE="com.styleconverter.test"
ANDROID_PACKAGE="com.styleconverter.test"
ANDROID_ACTIVITY="$ANDROID_PACKAGE.MainActivity"
# Did the CALLER choose the web port? (wave 52: a foreign program on the
# DEFAULT port makes this run move to a free one; on a caller-chosen port it
# stops and says so — see the vite start below and tools/visual/web-port-guard.sh.)
WEB_PORT_EXPLICIT=0; [[ -n "${WEB_PORT:-}" ]] && WEB_PORT_EXPLICIT=1
WEB_PORT="${WEB_PORT:-3000}"
# The only code allowed to kill a process on that port: it kills a vite dev
# server of THIS checkout and nothing else.
# shellcheck source=tools/visual/web-port-guard.sh
source "$TOOLS_VISUAL_DIR/web-port-guard.sh"

# ── Background-mode flag ─────────────────────────────────────────────────────
# When the orchestrator (TITAN-PREP-B's output) drives long unattended
# capture runs, every GUI/audio side effect of this script must be muted —
# otherwise opening the report, ringing the terminal bell, or playing a
# completion chime steals focus or makes noise on the user's Mac. Setting
# BACKGROUND_MODE=1 implies NO_OPEN=1 (so we don't `open` the HTML report)
# AND exports IS_BACKGROUND=1 for any child tool to consume.
# This flag is a NICETY layer: even with it unset, the emulator/simulator/
# chrome are still launched headlessly per the focus-stealing rule above.
if [[ "${BACKGROUND_MODE:-0}" == "1" ]]; then
    export IS_BACKGROUND=1
    : "${NO_OPEN:=1}"
    export NO_OPEN
fi

# ── Colors ───────────────────────────────────────────────────────────────────
R='\033[0;31m'; G='\033[0;32m'; Y='\033[1;33m'; B='\033[0;34m'; N='\033[0m'
log()   { echo -e "${G}[test-all]${N} $1"; }
warn()  { echo -e "${Y}[test-all]${N} $1"; }
err()   { echo -e "${R}[test-all]${N} $1"; }

# Per-stage timing. `step "Name"` records the current timestamp and prints a
# divider; `step_end` prints "took Ns" for the most recent `step`. Makes it
# obvious which stage is slow when runs drift (e.g. from 40s to 100s).
SCRIPT_START=$(date +%s)
_STAGE_START=0
_STAGE_NAME=""
step() {
    if [[ -n "$_STAGE_NAME" ]]; then
        step_end
    fi
    _STAGE_START=$(date +%s)
    _STAGE_NAME="$1"
    echo -e "\n${B}━━━ $1 ━━━${N}"
}
step_end() {
    if [[ -n "$_STAGE_NAME" ]]; then
        local dur=$(( $(date +%s) - _STAGE_START ))
        echo -e "${G}[test-all]${N} ↳ ${_STAGE_NAME} took ${dur}s"
        _STAGE_NAME=""
    fi
}

# Count files matching a glob, safely under `set -euo pipefail`.
#
# Implementation: split the input into directory + pattern, hand both to
# `find -maxdepth 1 -name`. We avoid `ls $1` because the glob would expand
# at the shell command-line BEFORE invoking ls — and on the Tier 10 perf
# bench that means 10000 PNG paths × ~80 chars = ~800 KB of arguments,
# which exceeds macOS ARG_MAX (~256 KB) and silently fails. The `2>/dev/null`
# wrapper then swallows the error and we'd report 0 captures despite the
# directory having 10000 valid files. (This was the round-46 perf-bench
# follow-up bug: web reported "captured 0" while the comparison report
# went on to find 10000 iOS-web SSIM pairs from the same dir.)
#
# `find` handles arbitrarily large file counts internally without
# building a giant argv. Strip ALL whitespace (incl newlines) from the
# result so caller's `$((COUNT))` arithmetic works.
count_glob() {
    # Usage: count_glob "/path/*.png"
    local dir pattern n
    dir="${1%/*}"
    pattern="${1##*/}"
    n=$(find "$dir" -maxdepth 1 -name "$pattern" -type f 2>/dev/null | wc -l | tr -d '[:space:]' || true)
    echo "${n:-0}"
}

# Track which platforms actually captured so the final message is honest.
# Plain vars (not an associative array) because macOS ships bash 3.2 which
# doesn't support `declare -A` and we can't assume users have `brew install bash`.
CAPTURED_IOS=""
CAPTURED_ANDROID=""
CAPTURED_WEB=""

# ── Probe-fixture exclusion guard (B-EXT spec Section 7 step 4) ──────────────
# Probe fixtures under fixtures/_metric_probes/ are deliberately captured at
# 4× resolution by tools/visual/probe-text-metrics.sh and never enter the
# 1×-pinned 327-pair regression baseline. If someone hand-feeds one to
# test-all.sh they'd otherwise pollute baseline/ on the next BASELINE=1
# run, so refuse the input early with a pointer to the right driver.
if [[ "$INPUT_JSON" == *"_metric_probes/"* ]]; then
  echo "[test-all] $INPUT_JSON is a probe fixture (B8/B9/B10); use tools/visual/probe-text-metrics.sh instead." >&2
  exit 2
fi

# ── Seize-only fixture guard (retrospective A11#16) ──────────────────────────
# A fixture may declare `"_capture": {"seizeOnly": true}` at its TOP level —
# the converter ignores unknown top-level keys (Main.kt parses with
# ignoreUnknownKeys and reads only root["components"]/keyframes/fontFaces), so
# the header never reaches the IR or the devices. Such a fixture is
# meaningless under a live clock: measured on fixtures/fidelity/motion/
# keyframes-basic.json, a bare run put each platform at a different animation
# phase and reported 22/24 pairs as unexpected divergence (SSIM 0.79–0.93) —
# an exit 4 that says nothing about the runtimes. The seized recipe
# (CAPTURE_ANIMATION_TIME + SIMCTL_CHILD_CAPTURE_ANIMATION_TIME, DYNAMIC_
# CAPTURE.md §4) is what tools/visual/animation-sweep.sh drives, so a bare run
# is refused with that pointer; a seized run passes straight through.
_fixture_is_seize_only() {   # $1 = fixture path → 0 iff the header asks for a seized clock
    [[ -f "$1" ]] || return 1                                   # missing input is Step 1's error to report
    node -e '
      const d = JSON.parse(require("fs").readFileSync(process.argv[1], "utf8"));
      process.exit(d && d._capture && d._capture.seizeOnly === true ? 0 : 1);
    ' "$1" 2>/dev/null
}
if [[ -z "${CAPTURE_ANIMATION_TIME:-}" ]] && _fixture_is_seize_only "$PROJECT_ROOT/$INPUT_JSON"; then
    err "$INPUT_JSON declares _capture.seizeOnly — a live-clock capture puts every platform at a different animation phase, so its cross-platform pairs are noise, not a verdict."
    err "run it seized: tools/visual/animation-sweep.sh $INPUT_JSON   (single time point: export CAPTURE_ANIMATION_TIME=<s> SIMCTL_CHILD_CAPTURE_ANIMATION_TIME=<s>)"
    exit 2
fi

# ── Step 1: Convert CSS → IR ─────────────────────────────────────────────────
step "Converting $INPUT_JSON → IR"
[[ -f "$PROJECT_ROOT/$INPUT_JSON" ]] || { err "Input not found: $INPUT_JSON"; exit 1; }
cd "$PROJECT_ROOT"
# When gradle's daemon-client handshake is flaky (macOS ephemeral port
# exhaustion from unrelated background HTTPS traffic — we've seen this
# in Phase 12 audit runs with 16k+ TIME_WAIT sockets), fall back to
# driving the already-built JVM classes directly. Requires a prior
# `./gradlew :converter:build` or `./gradlew :converter:classes` to populate
# converter/build/classes/; we try gradle first and only fall through on
# connection failure.
if ! ./gradlew --no-daemon :converter:run --args="convert --from css --to ir -i $INPUT_JSON -o out" --quiet 2>/tmp/gradle-convert.log; then
  if grep -q "Could not connect to the Gradle daemon\|BindException" /tmp/gradle-convert.log 2>/dev/null && \
     [[ -d "$PROJECT_ROOT/converter/build/classes/kotlin/main" ]]; then
    warn "gradle daemon unreachable (loopback port exhaustion?) — using prebuilt classes"
    CP="$PROJECT_ROOT/converter/build/classes/kotlin/main"
    CP="$CP:$(find "$HOME/.gradle/caches/modules-2" -name '*.jar' 2>/dev/null | tr '\n' ':')"
    java -cp "$CP" app.MainKt convert --from css --to ir -i "$INPUT_JSON" -o out
  else
    cat /tmp/gradle-convert.log >&2
    exit 1
  fi
fi
log "out/tmpOutput.json written"

# `grep -c` exits 1 on zero matches which, combined with `|| echo "?"`,
# would produce a two-line "0\n?" value. Count IDs in the IR safely by
# running grep inside a pipe to `wc -l` and guarding the pipeline so it
# always emits a numeric string, even for empty / malformed input.
# Expected CAPTURE count — NOT the raw component count. The devices flatten
# with suppression (children under a context-creating parent render inside
# the parent only; backdrop-dependent children are suppressed standalone),
# so the old `grep -c '"id"'` over-counted on every nested fixture: the
# poll waited for captures the devices will never produce and finished
# through the stuck-counter branch, 10s late, with a scary "app may have
# crashed" warning on a perfectly healthy run (composition-test: "32 / 42
# captured…" every time). expected-captures.mjs mirrors the device rules;
# the grep stays only as a last-resort fallback if node is unavailable.
COMPONENT_COUNT=$(node "$TOOLS_VISUAL_DIR/expected-captures.mjs" "$OUTPUT_DIR/tmpOutput.json" 2>/dev/null     || grep -o '"id"' "$OUTPUT_DIR/tmpOutput.json" 2>/dev/null | wc -l | tr -d ' ' || echo 0)
log "$COMPONENT_COUNT components"

# ── Step 2: Sync IR into every bundle ────────────────────────────────────────
step "Syncing IR to each platform"
mkdir -p "$IOS_DIR/StyleConverterTest/Resources"
mkdir -p "$ANDROID_DIR/app/src/main/assets"
mkdir -p "$WEB_DIR/public"
cp "$OUTPUT_DIR/tmpOutput.json" "$IOS_DIR/StyleConverterTest/Resources/tmpOutput.json"
cp "$OUTPUT_DIR/tmpOutput.json" "$ANDROID_DIR/app/src/main/assets/tmpOutput.json"
cp "$OUTPUT_DIR/tmpOutput.json" "$WEB_DIR/public/ir-components.json"
log "IR synced"

# Install the tools/visual/ helper deps (pngjs, sharp, pixelmatch, ssim.js) now —
# the iOS post-capture step uses normalize-pngs.mjs which pulls in pngjs.
# tools/ is an npm workspace, so its deps hoist to the repo-root
# node_modules — a single root `npm install` covers every helper script.
if [[ ! -d "$PROJECT_ROOT/node_modules/pngjs" ]]; then
    log "installing tooling deps…"
    ( cd "$PROJECT_ROOT" && npm install --silent )
fi

# ── Step 3: iOS capture ──────────────────────────────────────────────────────
if [[ "${SKIP_IOS:-0}" == "1" ]]; then
    warn "SKIP_IOS=1 → skipping iOS capture"
elif ! command -v xcodebuild &>/dev/null; then
    warn "xcodebuild not available → skipping iOS"
elif ! /usr/bin/xcode-select -p 2>/dev/null | grep -q Xcode.app; then
    warn "xcode-select still points at CommandLineTools; run: sudo xcode-select -s /Applications/Xcode.app/Contents/Developer"
    warn "skipping iOS"
else
    step "iOS capture"
    if ! command -v xcodegen &>/dev/null; then
        if command -v brew &>/dev/null; then
            log "installing xcodegen via brew…"
            brew install xcodegen >/dev/null
        else
            warn "xcodegen missing and no brew available → skipping iOS"
        fi
    fi
    if command -v xcodegen &>/dev/null; then
        (
            cd "$IOS_DIR"
            rm -rf StyleConverterTest.xcodeproj build
            xcodegen generate --quiet
        )

        # Pick a usable iPhone simulator.
        #
        # Selection priority:
        #   1. SIM_UDID env var (Tier 12 OS-matrix sets this to disambiguate
        #      between e.g. iPhone 17 Pro on iOS 26.0 vs iOS 26.2 — same
        #      device name, different runtimes).
        #   2. SIM_DEVICE env var (matches by name; picks first runtime found).
        #   3. Built-in preference list (newest iPhones first).
        SIM_INFO=$(
            xcrun simctl list devices available -j |
            /usr/bin/python3 -c "
import json, sys, os
data = json.load(sys.stdin)
force_udid = os.environ.get('SIM_UDID', '')
force_name = os.environ.get('SIM_DEVICE', '')
preferred = [force_name] if force_name else ['iPhone 17','iPhone 17 Pro','iPhone 16','iPhone 16 Pro','iPhone 15','iPhone 15 Pro']
iphones = []
for rt, devs in data['devices'].items():
    for d in devs:
        if d.get('isAvailable') and d['name'].startswith('iPhone'):
            iphones.append((d['name'], d['udid'], rt))
# UDID match wins outright — that's how Tier 12 forces a specific runtime.
if force_udid:
    for n, u, rt in iphones:
        if u == force_udid:
            print(f'{n}\t{u}\t{rt}'); sys.exit(0)
    sys.exit(1)
for pref in preferred:
    for n, u, rt in iphones:
        if n == pref:
            print(f'{n}\t{u}\t{rt}'); sys.exit(0)
if iphones:
    n, u, rt = iphones[0]; print(f'{n}\t{u}\t{rt}'); sys.exit(0)
sys.exit(1)
" 2>/dev/null || echo "")

        if [[ -z "$SIM_INFO" ]]; then
            warn "no iPhone simulator available → skipping iOS"
        else
            SIM_NAME=$(echo "$SIM_INFO" | cut -f1)
            SIM_UDID=$(echo "$SIM_INFO" | cut -f2)
            log "simulator: $SIM_NAME ($SIM_UDID)"

            # Boot the simulator headlessly. We DO NOT call `open -a Simulator`:
            # the GUI viewport would steal focus from whatever the user is doing
            # on their Mac (TITAN runs can take hours). `xcrun simctl boot`
            # spins up the SimulatorRenderHost daemon which is all that's needed
            # for `xcrun simctl io <UDID> screenshot` and the in-app capture
            # path used here — the visible window is purely a viewer.
            STATE=$(xcrun simctl list devices -j | /usr/bin/python3 -c "
import json, sys
data = json.load(sys.stdin)
u = '$SIM_UDID'
for _, devs in data['devices'].items():
    for d in devs:
        if d['udid'] == u:
            print(d.get('state','Unknown')); sys.exit(0)
print('Unknown')")
            [[ "$STATE" != "Booted" ]] && xcrun simctl boot "$SIM_UDID"
            # NOTE: `open -a Simulator` was intentionally REMOVED here —
            # see the comment block above. If you need to debug visually,
            # run `open -a Simulator` manually in a separate terminal.

            # Build via -target (avoids the Xcode 26.x scheme/platform bug)
            BUILD_PRODUCTS_DIR="$IOS_DIR/build/Build/Products/Debug-iphonesimulator"
            log "building…"
            xcodebuild \
                -project "$IOS_DIR/StyleConverterTest.xcodeproj" \
                -target StyleConverterTest \
                -configuration Debug \
                -sdk iphonesimulator \
                -arch arm64 \
                CONFIGURATION_BUILD_DIR="$BUILD_PRODUCTS_DIR" \
                CODE_SIGNING_ALLOWED=NO \
                build >/tmp/xcodebuild.log 2>&1 || {
                    err "xcodebuild failed — see /tmp/xcodebuild.log"
                    tail -20 /tmp/xcodebuild.log
                    exit 1
                }
            APP_PATH="$BUILD_PRODUCTS_DIR/StyleConverterTest.app"
            log "installed + launching"
            xcrun simctl terminate "$SIM_UDID" "$IOS_BUNDLE" 2>/dev/null || true
            # Wipe the old app so we start from a clean Documents directory —
            # guarantees we only pull screenshots from THIS run.
            xcrun simctl uninstall "$SIM_UDID" "$IOS_BUNDLE" 2>/dev/null || true
            xcrun simctl install "$SIM_UDID" "$APP_PATH"
            xcrun simctl launch "$SIM_UDID" "$IOS_BUNDLE" >/dev/null

            # Poll the simulator's Documents/test_screenshots directory until
            # all captures land (or progress stalls). Much more robust than a
            # fixed sleep — a fixed sleep has to be long enough for the worst
            # case and silently misses captures if the app is slow to launch.
            APP_CONTAINER=""
            log "waiting for per-component capture…"
            IOS_LAST_COUNT=-1
            IOS_STUCK_FOR=0
            IOS_STUCK_LIMIT=10   # 10 × 1 s = 10 s with no progress → give up
            # Ceiling scales with the component count — the Android poll got
            # this fix (a flat ceiling silently truncated a 359-component
            # run at whatever had rendered by timeout and reported success);
            # the iOS poll kept the flat 60 until the pipeline hunt flagged
            # the asymmetry. Exhaustion is reported, never silent.
            IOS_MAX_POLLS=$(( 60 + COMPONENT_COUNT ))
            IOS_POLL_EXHAUSTED=1
            for i in $(seq 1 "$IOS_MAX_POLLS"); do
                # `get_app_container` can race with install; tolerate nulls.
                if [[ -z "$APP_CONTAINER" ]]; then
                    APP_CONTAINER=$(xcrun simctl get_app_container "$SIM_UDID" "$IOS_BUNDLE" data 2>/dev/null || echo "")
                fi
                if [[ -n "$APP_CONTAINER" && -d "$APP_CONTAINER/Documents/test_screenshots" ]]; then
                    COUNT=$(count_glob "$APP_CONTAINER/Documents/test_screenshots/*.png")
                else
                    COUNT=0
                fi
                # Force base-10 to avoid bash treating leading-zero strings as octal
                # (auditor round 14 finding — caused intermittent NORESULTs).
                COUNT=$((10#${COUNT:-0}))
                echo "  $COUNT / $COMPONENT_COUNT captured…"
                if [[ "$COUNT" -ge "$COMPONENT_COUNT" ]]; then
                    IOS_POLL_EXHAUSTED=0
                    break
                fi
                if [[ "$COUNT" == "$IOS_LAST_COUNT" ]]; then
                    IOS_STUCK_FOR=$(( IOS_STUCK_FOR + 1 ))
                    if [[ $IOS_STUCK_FOR -ge $IOS_STUCK_LIMIT ]]; then
                        warn "iOS count stuck at $COUNT for $(( IOS_STUCK_FOR ))s — app may have crashed"
                        IOS_POLL_EXHAUSTED=0   # reported by the stall branch, not a silent timeout
                        break
                    fi
                else
                    IOS_STUCK_FOR=0
                    IOS_LAST_COUNT=$COUNT
                fi
                sleep 1
            done
            if [[ "$IOS_POLL_EXHAUSTED" == "1" ]]; then
                warn "iOS capture poll exhausted after ${IOS_MAX_POLLS}s with progress still being made — captures may be truncated"
            fi

            rm -rf "$IOS_DIR/screenshots"
            mkdir -p "$IOS_DIR/screenshots"
            if [[ -n "$APP_CONTAINER" && -d "$APP_CONTAINER/Documents/test_screenshots" ]]; then
                cp -R "$APP_CONTAINER/Documents/test_screenshots/"*.png "$IOS_DIR/screenshots/" 2>/dev/null || true
                COUNT=$(count_glob "$IOS_DIR/screenshots/*.png")
                log "pulled $COUNT iOS screenshots"

                # Wave 8 — seized-run verification (DYNAMIC_CAPTURE.md §4,
                # the iOS analogue of the Android logcat gate): the app
                # writes its run config beside the captures; if the host
                # asked for CAPTURE_ANIMATION_TIME (via the SIMCTL_CHILD_
                # transport) but the pulled config doesn't carry that t,
                # the capture silently ran live — hard-fail, never diff.
                if [[ -n "${CAPTURE_ANIMATION_TIME:-}" ]]; then
                    IOS_CAPTURE_CONFIG="$APP_CONTAINER/Documents/test_screenshots/capture-config.json"
                    if ! grep -q "\"animationTime\":\"${CAPTURE_ANIMATION_TIME}\"" "$IOS_CAPTURE_CONFIG" 2>/dev/null; then
                        err "CAPTURE_ANIMATION_TIME=${CAPTURE_ANIMATION_TIME} was set but the iOS harness config marker is missing/mismatched ($IOS_CAPTURE_CONFIG) — the capture silently ran live. Export SIMCTL_CHILD_CAPTURE_ANIMATION_TIME=${CAPTURE_ANIMATION_TIME} so simctl forwards it."
                        exit 1
                    fi
                    log "verified: iOS capture ran with animationTime=${CAPTURE_ANIMATION_TIME}"
                fi

                # The same gate for forceState, which did NOT have one --
                # and the asymmetry is exactly why the gap survived.
                # Android's forceState has had a "silently ran base-state"
                # check since wave 8; iOS had one for animationTime only.
                # So CAPTURE_FORCE_STATE was honoured on Android and web
                # and silently ignored on iOS, and nothing said so.
                #
                # MEASURED before this was added, on
                # fixtures/fidelity/motion/transitions.json with
                # CAPTURE_FORCE_STATE=hover: Android and web captures both
                # differed from their base-state run, iOS's was
                # BYTE-IDENTICAL to base. The cross-platform gate then
                # reported 000_MT_BgFade diverging on iOS-Android and
                # iOS-web (SSIM 0.974, Δpx 21.11%, ΔE95 35.23) while
                # Android-web agreed — a pure harness artefact that reads
                # exactly like an iOS styling bug.
                #
                # THE TRAP IS THE NAME. iOS reads `FORCE_STATE`
                # (CaptureOverrides.swift: knob(argument: "forceState",
                # env: "FORCE_STATE")), so the transport variable is
                # SIMCTL_CHILD_FORCE_STATE -- NOT
                # SIMCTL_CHILD_CAPTURE_FORCE_STATE, which is the name the
                # animationTime knob's symmetry would lead you to write.
                # Verified: with SIMCTL_CHILD_FORCE_STATE=hover the iOS
                # capture differs from base, i.e. the state applies.
                # Same silently-ignored-knob gate for width and scheme.
                # The forceState transport bug survived precisely because
                # its knob was RECORDED but never VERIFIED — these two were
                # in the identical state (capture-config.json carries
                # "width" and "scheme"; nothing read them back).
                if [[ -n "${CAPTURE_WIDTH:-}" ]]; then
                    IOS_CAPTURE_CONFIG="$APP_CONTAINER/Documents/test_screenshots/capture-config.json"
                    if ! grep -q "\"width\":${CAPTURE_WIDTH}" "$IOS_CAPTURE_CONFIG" 2>/dev/null; then
                        err "CAPTURE_WIDTH=${CAPTURE_WIDTH} was set but the iOS harness config marker is missing/mismatched — the capture silently ran at the default width. Export SIMCTL_CHILD_CAPTURE_WIDTH=${CAPTURE_WIDTH} so simctl forwards it."
                        exit 1
                    fi
                    log "verified: iOS capture ran with width=${CAPTURE_WIDTH}"
                fi
                if [[ "${CAPTURE_DARK:-0}" == "1" ]]; then
                    IOS_CAPTURE_CONFIG="$APP_CONTAINER/Documents/test_screenshots/capture-config.json"
                    if ! grep -q "\"scheme\":\"dark\"" "$IOS_CAPTURE_CONFIG" 2>/dev/null; then
                        err "CAPTURE_DARK=1 was set but the iOS harness captured in LIGHT scheme. Export SIMCTL_CHILD_CAPTURE_DARK=1 so simctl forwards it."
                        exit 1
                    fi
                    log "verified: iOS capture ran in dark scheme"
                fi
                if [[ -n "${CAPTURE_FORCE_STATE:-}" ]]; then
                    IOS_CAPTURE_CONFIG="$APP_CONTAINER/Documents/test_screenshots/capture-config.json"
                    if ! grep -q "\"forceState\":\"${CAPTURE_FORCE_STATE}\"" "$IOS_CAPTURE_CONFIG" 2>/dev/null; then
                        err "CAPTURE_FORCE_STATE=${CAPTURE_FORCE_STATE} was set but the iOS harness config marker is missing/mismatched ($IOS_CAPTURE_CONFIG) — the capture silently ran BASE state. Export SIMCTL_CHILD_FORCE_STATE=${CAPTURE_FORCE_STATE} (note: FORCE_STATE, not CAPTURE_FORCE_STATE — that is the env name the iOS harness reads) so simctl forwards it."
                        exit 1
                    fi
                    log "verified: iOS capture ran with forceState=${CAPTURE_FORCE_STATE}"
                fi

                # iOS's UIImage.pngData() embeds non-deterministic metadata
                # (timestamps etc.), so pixel-identical runs produce different
                # MD5 hashes. Strip the ancillary chunks so captures are byte-
                # reproducible — makes committed baselines usable in git.
                if [[ -d "$PROJECT_ROOT/node_modules/pngjs" ]] && command -v node &>/dev/null; then
                    ( cd "$TOOLS_VISUAL_DIR" && node normalize-pngs.mjs "$IOS_DIR/screenshots" ) || warn "PNG normalization failed (non-fatal)"
                fi

                CAPTURED_IOS=$COUNT
            else
                warn "no iOS screenshots found in simulator sandbox"
            fi
        fi
    fi
fi

# ── Step 4: Android capture ──────────────────────────────────────────────────
# Use `${X:-}` when probing env vars so `set -u` doesn't abort when a
# user's shell doesn't export ANDROID_HOME / ANDROID_SDK_ROOT.
ADB=""
for c in \
    "$HOME/Library/Android/sdk/platform-tools/adb" \
    "${ANDROID_HOME:-}/platform-tools/adb" \
    "${ANDROID_SDK_ROOT:-}/platform-tools/adb" \
    "$(command -v adb || true)"; do
    [[ -n "$c" && -x "$c" ]] && { ADB="$c"; break; }
done

# Pin the `emulator` binary the same way we pin `adb`. The Android SDK ships
# it under <sdk>/emulator/, which is rarely on PATH on a fresh install. When
# missing entirely we'll skip the auto-launch step but still try to use any
# device the user already has connected.
EMULATOR_BIN=""
for c in \
    "$HOME/Library/Android/sdk/emulator/emulator" \
    "${ANDROID_HOME:-}/emulator/emulator" \
    "${ANDROID_SDK_ROOT:-}/emulator/emulator" \
    "$(command -v emulator || true)"; do
    [[ -n "$c" && -x "$c" ]] && { EMULATOR_BIN="$c"; break; }
done

# ── Bounded adb (retrospective A11#17) + single-device pin (A9#0) ───────────
# EVERY adb call below goes through the `adb` function: a watchdog kills a
# hung client after ADB_TIMEOUT seconds (ADB_PULL_TIMEOUT for `pull`, scaled
# by the fixture) and the run fails LOUDLY instead of sitting there. Measured
# without it: after ~85 consecutive runs a read-only emulator's adb shell
# wedged and `adb shell ls` hung for 898 s until the operator killed the run
# (exit 143, Android/web never ran). Pattern copied from
# tools/titan/provision-devices.sh `_bounded`.
# The optional `-s $ADB_SERIAL` pin (resolved in the Android step once a sole
# device is known, or taken from ANDROID_SERIAL) is what stops "more than one
# device/emulator" from failing every call into a silently empty column: with
# the old bare calls every `2>/dev/null || true` guard swallowed that error
# into COUNT=0 and the summary printed "– Android: skipped" for a broken run.
ADB_TIMEOUT="${ADB_TIMEOUT:-60}"
ADB_PULL_TIMEOUT="${ADB_PULL_TIMEOUT:-$(( 120 + COMPONENT_COUNT ))}"
ADB_SERIAL="${ANDROID_SERIAL:-}"
# The watchdog path runs inside `$(…)` subshells, which cannot set a variable
# in this shell, so "an adb call hung" is recorded as a file that the caller
# checks with _adb_abort_if_hung after every swallowed-error call site.
ADB_HANG_FLAG="/tmp/style-converter-testall-adbhang.$$"
rm -f "$ADB_HANG_FLAG"
_adb_bounded() {   # $1 = seconds, rest = command → run under a SIGKILL watchdog; returns 124 when killed
    local secs="$1"; shift
    "$@" & local pid=$!
    # The watchdog is a subshell that sleeps, then SIGKILLs the client. Both
    # its streams go to /dev/null: it has nothing to say, and a `$(…)` caller
    # (the poll loop) must never find a sleeper holding its pipe open. It
    # traps TERM so that cancelling it (below, once the client has finished)
    # also reaps its own `sleep`: a bare `kill $wd` on the subshell leaves the
    # sleeper running to its full ${secs} as an orphan — and the poll loop
    # makes one adb call per second for minutes, so provision-devices.sh's
    # plain pattern would pile up ~60 stray `sleep 60` processes at a time.
    # `$!` rather than a variable: the fork sets it atomically, so the trap
    # names the sleeper even when TERM lands before any assignment could run
    # (before the fork it still holds the client's pid — already reaped, so
    # the kill is a harmless ESRCH). The `wait` in the trap reaps the killed
    # sleeper quietly — bash otherwise prints "Terminated: 15" for a
    # signal-killed background job. bash semantics: a trapped signal makes
    # `wait` return at once, then the trap runs.
    ( trap 'kill "${!:-}" 2>/dev/null; wait "${!:-}" 2>/dev/null; exit 0' TERM; sleep "$secs" & wait "$!"; kill -KILL "$pid" 2>/dev/null ) >/dev/null 2>&1 & local wd=$!
    local rc=0; wait "$pid" 2>/dev/null || rc=$?
    kill -TERM "$wd" 2>/dev/null; wait "$wd" 2>/dev/null || true
    if [[ "$rc" -eq 137 ]]; then   # 128+SIGKILL — nothing but the watchdog KILLs the client here
        err "adb hung for >${secs}s and was killed: $*"
        err "the device's adb is wedged — reboot/reprovision the emulator (BACKLOG operational recipes) before re-running"
        touch "$ADB_HANG_FLAG" 2>/dev/null || true
        return 124
    fi
    return "$rc"
}
adb() {   # $@ = adb arguments. Never call "$ADB" directly below — this is the bound + pin.
    local secs="$ADB_TIMEOUT"
    [[ "${1:-}" == "pull" ]] && secs="$ADB_PULL_TIMEOUT"      # pulls scale with the fixture
    # "$ADB" (the resolved binary), NEVER the bare word `adb`: _adb_bounded
    # re-invokes its command by name, and a bare `adb` resolves to THIS
    # function again (bash looks functions up before $PATH) — unbounded
    # recursion where a bounded call was promised.
    _adb_bounded "$secs" "$ADB" ${ADB_SERIAL:+-s "$ADB_SERIAL"} "$@"
}
_adb_abort_if_hung() {   # after any adb use whose non-zero exit is otherwise swallowed (`|| true`, `$(…)`)
    if [[ -e "$ADB_HANG_FLAG" ]]; then
        rm -f "$ADB_HANG_FLAG"
        # Self-contained on purpose: most call sites run adb under
        # `2>/dev/null`, which also silences the watchdog's own two lines, so
        # this may be the only message the operator sees.
        err "Android stage aborted: an adb call hung for >${ADB_TIMEOUT}s (pull: >${ADB_PULL_TIMEOUT}s) and was killed by the watchdog. This is not a result — the Android column is unusable; reboot/reprovision the emulator (BACKLOG operational recipes) and re-run."
        exit 1
    fi
}

# Track whether THIS script booted the emulator. If we did, we tear it down
# at the end (unless EMULATOR_KEEP=1). If the user already had one running
# we leave it strictly alone — they may be using it for unrelated work.
EMULATOR_STARTED_BY_US=0
EMULATOR_PID=""

# Headlessly boot an Android emulator if none is connected. Called below only
# when the Android section is going to actually try to capture (gated on
# SKIP_ANDROID, ADB availability, etc.). Returns 0 on success, 1 on failure
# (caller falls through to "no device → skip").
maybe_start_headless_emulator() {
    # Bail if a device/emulator is already attached. `adb devices` lists one
    # line per device; we count those that ended in the literal "device"
    # status (ignoring "offline" / "unauthorized").
    local dev_count
    dev_count=$(adb devices | grep -c "device$" || true)
    if [[ "$dev_count" -gt 0 ]]; then
        log "android: using already-connected device (count=$dev_count)"
        return 0
    fi

    # No device + no emulator binary = nothing we can do. Caller will skip.
    if [[ -z "$EMULATOR_BIN" ]]; then
        warn "no Android device connected and no emulator binary found → skipping Android"
        return 1
    fi

    # Pick an AVD. EMULATOR_AVD env wins, else the first one returned by
    # `emulator -list-avds`. We don't try to be smart about hardware
    # selection — the fixture canvas is 390×844 @ 1px=1dp, which any phone
    # AVD can render.
    local avd avds
    if [[ -n "${EMULATOR_AVD:-}" ]]; then
        avd="$EMULATOR_AVD"
    else
        avds=$("$EMULATOR_BIN" -list-avds 2>/dev/null | head -1 | tr -d '[:space:]')
        if [[ -z "$avds" ]]; then
            warn "no Android AVDs configured (run `avdmanager create avd`) → skipping Android"
            return 1
        fi
        avd="$avds"
    fi
    log "android: launching headless emulator @${avd}"

    # Launch headless. Flag rationale:
    #   -no-window         → no GUI viewport (this is THE focus-stealing fix)
    #   -no-audio          → don't grab the host audio device
    #   -no-boot-anim      → shaves a few seconds off the boot
    #   -no-snapshot       → start clean every run; avoids stale-state surprises
    #   -gpu swiftshader_indirect → software rendering, headless-friendly,
    #                              avoids needing a host GL context
    # nohup + & detaches from this shell so a TERM on test-all.sh doesn't
    # cascade and kill the AVD before we get to the explicit teardown.
    nohup "$EMULATOR_BIN" -avd "$avd" \
        -no-window -no-audio -no-boot-anim -no-snapshot \
        -gpu swiftshader_indirect \
        >/tmp/emulator-headless.log 2>&1 &
    EMULATOR_PID=$!
    EMULATOR_STARTED_BY_US=1
    log "android: emulator pid=$EMULATOR_PID, log=/tmp/emulator-headless.log"

    # Wait up to ~90 s for the device to attach AND finish booting. We do
    # this in two phases:
    #   (a) `adb wait-for-device` blocks until a device shows in `adb
    #       devices`, but it only requires the adb daemon to be up — the
    #       framework may still be starting.
    #   (b) Poll `getprop sys.boot_completed` until "1", which means
    #       SystemServer is up and we can install APKs.
    log "android: waiting for emulator to attach (up to 90s)…"
    # `adb wait-for-device` has no built-in timeout, so wrap it.
    local i
    for i in $(seq 1 90); do
        if adb devices | grep -q "device$"; then
            break
        fi
        # If the emulator process died (bad AVD, missing system image, etc.)
        # there's no point waiting the rest of the budget.
        if ! kill -0 "$EMULATOR_PID" 2>/dev/null; then
            err "android: emulator process died early — see /tmp/emulator-headless.log"
            tail -20 /tmp/emulator-headless.log >&2 || true
            EMULATOR_STARTED_BY_US=0
            EMULATOR_PID=""
            return 1
        fi
        sleep 1
    done
    if ! adb devices | grep -q "device$"; then
        err "android: emulator never attached within 90s — giving up"
        return 1
    fi

    log "android: emulator attached, waiting for boot_completed…"
    for i in $(seq 1 90); do
        # `getprop` returns "1\r\n" on Android — strip CR before comparing.
        local booted
        booted=$(adb shell getprop sys.boot_completed 2>/dev/null | tr -d '[:space:]')
        if [[ "$booted" == "1" ]]; then
            log "android: boot_completed in ${i}s"
            return 0
        fi
        sleep 1
    done
    err "android: boot_completed never reached 1 within 90s — proceeding anyway"
    return 0
}

# Tear down the emulator we booted, IF we booted it AND the user didn't
# pin it open with EMULATOR_KEEP=1. Called from the EXIT trap chain.
_teardown_headless_emulator() {
    if [[ "$EMULATOR_STARTED_BY_US" != "1" ]]; then
        return 0
    fi
    if [[ "${EMULATOR_KEEP:-0}" == "1" ]]; then
        log "android: EMULATOR_KEEP=1 → leaving emulator running (pid=$EMULATOR_PID)"
        return 0
    fi
    log "android: killing headless emulator (pid=$EMULATOR_PID)"
    # `adb emu kill` is the clean shutdown (sends a stop command to the
    # qemu console). Falls back to SIGTERM on the PID for the rare case
    # where adb has already detached.
    adb emu kill 2>/dev/null || true
    if [[ -n "$EMULATOR_PID" ]]; then
        kill -TERM "$EMULATOR_PID" 2>/dev/null || true
        wait "$EMULATOR_PID" 2>/dev/null || true
    fi
    EMULATOR_STARTED_BY_US=0
    EMULATOR_PID=""
}

if [[ "${SKIP_ANDROID:-0}" == "1" ]]; then
    warn "SKIP_ANDROID=1 → skipping Android capture"
elif [[ -z "$ADB" ]]; then
    warn "adb not found → skipping Android"
elif ! maybe_start_headless_emulator; then
    : # warning already printed by the helper; fall through past the else
else
    DEV_COUNT=$(adb devices | grep -c "device$" || true)
    _adb_abort_if_hung
    if [[ "$DEV_COUNT" -eq 0 ]]; then
        warn "no Android device/emulator connected → skipping Android"
    elif [[ -z "$ADB_SERIAL" && "$DEV_COUNT" -gt 1 ]]; then
        # Ambiguity is FATAL, not a skip (retrospective A9#0). With >1 device
        # and no serial, adb answers "more than one device/emulator" to every
        # shell/pull call; the old bare calls swallowed that into COUNT=0 and
        # the summary read "– Android: skipped" for what was a broken capture
        # (corpus-v6-14 _note: "the 327-net first ran Android-less").
        err "$DEV_COUNT Android devices attached and ANDROID_SERIAL is unset — refusing to guess:"
        adb devices | grep "device$" | sed 's/^/    /' >&2 || true
        err "export ANDROID_SERIAL=<serial> (or stop the extra emulator) and re-run"
        exit 2
    else
        # Pin every remaining call to the sole device so a device attaching
        # mid-run (another session's emulator) cannot turn our calls ambiguous.
        [[ -z "$ADB_SERIAL" ]] && ADB_SERIAL=$(adb devices | awk '$2 == "device" { print $1; exit }')
        log "android: adb pinned to ${ADB_SERIAL:-<none>}"
        step "Android capture"

        # Match the shared 390×844 canvas at 1px = 1dp.
        adb shell wm size 390x844 >/dev/null
        adb shell wm density 160 >/dev/null
        log "emulator: 390×844 @ 160dpi"

        # Pick Java 21 for Gradle.
        # `/usr/libexec/java_home` is macOS-only. On Linux CI runners
        # (ubuntu-latest + actions/setup-java) the binary doesn't exist, so
        # guard on `-x` and fall through to the ambient JAVA_HOME the CI
        # workflow already exported. Without the guard this still worked
        # (a failing `if` condition doesn't trip `set -e`), but the intent
        # was invisible — make the Linux path explicit.
        if [[ -x /usr/libexec/java_home ]] && /usr/libexec/java_home -v 21 &>/dev/null; then
            export JAVA_HOME=$(/usr/libexec/java_home -v 21)
        fi

        log "building + installing APK…"
        (
            cd "$ANDROID_DIR"
            JAVA_HOME="${JAVA_HOME:-}" ./gradlew installDebug --quiet
        )

        adb shell am force-stop "$ANDROID_PACKAGE" 2>/dev/null || true
        # Wipe device-side captures from any previous run BEFORE launching.
        # The app is supposed to clear on startup, but if it crashes before
        # clearing — or if a previous run had a larger fixture — we'd see
        # stale PNGs and the poll loop below (count >= COMPONENT_COUNT)
        # would exit instantly without waiting for THIS run's captures.
        SCREENSHOT_DIR_DEVICE="/sdcard/Android/data/$ANDROID_PACKAGE/files/test_screenshots"
        adb shell rm -rf "$SCREENSHOT_DIR_DEVICE" 2>/dev/null || true
        # POST-CONDITION on the wipe: if the rm silently failed (adb hiccup,
        # permission wobble), the poll below would count the PREVIOUS run's
        # PNGs, finish instantly, and pull stale captures as this run's —
        # the documented instant-exit flake. An unverified rm is not a wipe.
        LEFTOVER=$(adb shell ls "$SCREENSHOT_DIR_DEVICE" 2>/dev/null | grep -c png || true)
        _adb_abort_if_hung   # a hung `ls` is the 898-s wedge, not a clean wipe
        LEFTOVER=$((10#${LEFTOVER:-0}))
        if [[ "$LEFTOVER" -ne 0 ]]; then
            err "Android device screenshot dir still holds $LEFTOVER PNG(s) after the wipe — refusing to run against stale captures"
            exit 1
        fi
        # Dynamic-capture hooks (docs/DYNAMIC_CAPTURE.md): the SAME env
        # vars the web capture path reads become intent extras here, so one
        # spelled invocation drives both platforms deterministically.
        #   CAPTURE_ANIMATION_TIME=<s> → --es animationTime <s>  (spec 07 §5)
        #   CAPTURE_FORCE_STATE=<st>   → --es forceState <st>    (spec 06 §6)
        AM_EXTRAS=()
        if [[ -n "${CAPTURE_ANIMATION_TIME:-}" ]]; then
            AM_EXTRAS+=(--es animationTime "$CAPTURE_ANIMATION_TIME")
        fi
        if [[ -n "${CAPTURE_WIDTH:-}" ]]; then
            AM_EXTRAS+=(--ei captureWidth "$CAPTURE_WIDTH")
        fi
        if [[ -n "${CAPTURE_FORCE_STATE:-}" ]]; then
            AM_EXTRAS+=(--es forceState "$CAPTURE_FORCE_STATE")
        fi
        # Clear logcat so the post-capture hook verification below greps
        # THIS run's config marker, not a stale one.
        if [[ ${#AM_EXTRAS[@]} -gt 0 ]]; then
            adb logcat -c 2>/dev/null || true
        fi
        # ${arr[@]+…} guard: macOS bash 3.2 treats expanding an EMPTY
        # array as an unbound variable under `set -u` — the guard expands
        # to nothing when no hook env was set (the historical launch line).
        adb shell am start -n "$ANDROID_PACKAGE/$ANDROID_ACTIVITY" ${AM_EXTRAS[@]+"${AM_EXTRAS[@]}"} >/dev/null

        # Poll sdcard until all captures land, OR until the count has been
        # stuck for 20 s (→ the app likely crashed mid-capture). The plain
        # "wait 120 s then proceed silently" pattern used to hide crashes.
        log "waiting for per-component capture…"
        LAST_COUNT=-1
        STUCK_FOR=0
        STUCK_LIMIT=10   # 10 × 2 s = 20 s with no progress
        # The ceiling SCALES with the fixture. It used to be a flat 60 polls
        # (120 s) regardless of size, which silently truncated any large
        # fixture: measured on the 359-component control fixture, Android was
        # still capturing when the loop ran out and the run pulled 185 of 359
        # with no warning — the loop had no exhaustion branch, so it fell
        # straight through to the pull and reported "pulled 185" as success.
        #
        # A generous ceiling is safe because it is NOT what bounds a hang:
        # STUCK_LIMIT does, at 20 s with no progress. This budget only ever
        # matters while captures are actively landing.
        MAX_POLLS=$(( 60 + COMPONENT_COUNT ))
        POLL_EXHAUSTED=1
        for i in $(seq 1 "$MAX_POLLS"); do
            # Same pipefail guard rationale as count_glob above — adb shell
            # ls of a missing/empty directory exits non-zero under pipefail.
            # Strip ALL whitespace (incl newlines) — `wc -l || echo 0` can
            # produce a multi-line "0\n0" that breaks arithmetic.
            COUNT=$(adb shell ls "$SCREENSHOT_DIR_DEVICE" 2>/dev/null | wc -l | tr -d '[:space:]' || echo 0)
            _adb_abort_if_hung   # a killed `ls` would read as COUNT=0 and look like a stall, not a wedge
            # Force base-10 to avoid bash treating leading-zero strings ("00",
            # "08") as octal — caused NORESULT for InitialLetter/RubyPosition/
            # MaxLines in noop_fix batch (auditor round 14 finding).
            COUNT=$((10#${COUNT:-0}))
            echo "  $COUNT / $COMPONENT_COUNT captured…"
            if [[ "$COUNT" -ge "$COMPONENT_COUNT" ]]; then
                POLL_EXHAUSTED=0
                break
            fi
            if [[ "$COUNT" == "$LAST_COUNT" ]]; then
                STUCK_FOR=$(( STUCK_FOR + 1 ))
                if [[ $STUCK_FOR -ge $STUCK_LIMIT ]]; then
                    warn "Android count has been stuck at $COUNT for $(( STUCK_FOR * 2 ))s"
                    warn "app may have crashed — check: $ADB logcat | grep com.styleconverter.test"
                    POLL_EXHAUSTED=0   # reported by the stall branch, not a silent timeout
                    break
                fi
            else
                STUCK_FOR=0
                LAST_COUNT=$COUNT
            fi
            sleep 2
        done

        # The branch that did not exist: the loop can END while captures are
        # still arriving. Without this, a truncated run is indistinguishable
        # from a complete one — it just pulls fewer PNGs and says "pulled N".
        if [[ "$POLL_EXHAUSTED" == "1" ]]; then
            warn "Android capture poll exhausted after $(( MAX_POLLS * 2 ))s at $COUNT / $COMPONENT_COUNT — the capture was TRUNCATED, not finished"
            warn "every component past $COUNT is missing from this run's Android column"
        fi

        rm -rf "$ANDROID_DIR/screenshots"
        mkdir -p "$ANDROID_DIR/screenshots"
        adb pull "$SCREENSHOT_DIR_DEVICE" "$ANDROID_DIR/screenshots/tmp" >/dev/null 2>&1 || true
        _adb_abort_if_hung   # a killed pull leaves a PARTIAL column — exit 7 would catch it later, but say why now
        if [[ -d "$ANDROID_DIR/screenshots/tmp" ]]; then
            mv "$ANDROID_DIR/screenshots/tmp"/*.png "$ANDROID_DIR/screenshots/" 2>/dev/null || true
            rmdir "$ANDROID_DIR/screenshots/tmp" 2>/dev/null || true
        fi
        COUNT=$(count_glob "$ANDROID_DIR/screenshots/*.png")
        log "pulled $COUNT Android screenshots"
        CAPTURED_ANDROID=$COUNT

        # Seized-run verification (spec 07 §5 / DYNAMIC_CAPTURE §4): when a
        # hook env was set, the harness MUST have logged the matching run
        # config — a hooked run can never silently degrade to a base/live
        # capture (the web pipeline hard-fails the same way via the
        # data-animation-time marker in capture-screenshots.mjs).
        if [[ -n "${CAPTURE_ANIMATION_TIME:-}" ]]; then
            if ! adb logcat -d 2>/dev/null | grep "Capture run config:" | grep -q "animationTime=${CAPTURE_ANIMATION_TIME}"; then
                err "CAPTURE_ANIMATION_TIME=${CAPTURE_ANIMATION_TIME} was set but the Android harness never logged that config — the capture silently ran live"
                exit 1
            fi
            log "verified: Android capture ran with animationTime=${CAPTURE_ANIMATION_TIME}"
        fi
        if [[ -n "${CAPTURE_WIDTH:-}" ]]; then
            if ! adb logcat -d 2>/dev/null | grep "Capture run config:" | grep -q "captureWidth=${CAPTURE_WIDTH}"; then
                err "CAPTURE_WIDTH=${CAPTURE_WIDTH} was set but the Android harness never logged that width — the capture silently ran at the default 390"
                exit 1
            fi
            log "verified: Android capture ran with captureWidth=${CAPTURE_WIDTH}"
        fi
        if [[ -n "${CAPTURE_FORCE_STATE:-}" ]]; then
            if ! adb logcat -d 2>/dev/null | grep "Capture run config:" | grep -q "forceState=${CAPTURE_FORCE_STATE}"; then
                err "CAPTURE_FORCE_STATE=${CAPTURE_FORCE_STATE} was set but the Android harness never logged that config — the capture silently ran base-state"
                exit 1
            fi
            log "verified: Android capture ran with forceState=${CAPTURE_FORCE_STATE}"
        fi
    fi
fi

# ── Step 5: Web capture ──────────────────────────────────────────────────────
if [[ "${SKIP_WEB:-0}" == "1" ]]; then
    warn "SKIP_WEB=1 → skipping web capture"
elif ! command -v node &>/dev/null; then
    warn "node not found → skipping web"
else
    step "Web capture"

    # Ensure web deps are installed. The harness is an npm workspace — deps
    # are hoisted to the repo-root node_modules, so install from the root.
    if [[ ! -d "$PROJECT_ROOT/node_modules/puppeteer" ]]; then
        log "installing web deps…"
        ( cd "$PROJECT_ROOT" && npm install --silent )
    fi

    # Free the port — but ONLY from a stale vite of THIS checkout (wave 52).
    # The old `lsof | xargs kill -9` killed whatever was listening, e.g. a
    # developer's unrelated server on :3000. A foreign holder is never
    # touched: on the default port this run moves to a free port in the
    # 3300..3399 range (clear of section-runner's 3100..3299), on a
    # caller-chosen port it stops with the usage/precondition code.
    if ! wpg_kill_our_vite_on_port "$WEB_PORT"; then
        if [[ "$WEB_PORT_EXPLICIT" == "1" ]]; then
            err "WEB_PORT=$WEB_PORT is in use by another program (named above) — choose a free port"
            exit 2
        fi
        _wpg_new_port="$(wpg_free_port 3300 3399)" || { err "web port $WEB_PORT is in use by another program and no port is free in 3300..3399"; exit 2; }
        warn "web port $WEB_PORT is in use by another program — using $_wpg_new_port for this run"
        WEB_PORT="$_wpg_new_port"
    fi

    # Start vite. `set +m` silences bash's job-control "Terminated" message
    # when we kill the background process below.
    set +m
    # Launch in its own process group so we can kill the whole tree (npx ->
    # node -> vite -> esbuild helpers) in one `kill -TERM -$PID`. Without
    # this, `kill $VITE_PID` only kills the outer subshell and orphans vite.
    ( cd "$WEB_DIR" && HARNESS_NO_WATCH=1 exec npx vite --port "$WEB_PORT" >/tmp/vite.log 2>&1 ) &
    VITE_PID=$!
    # Defensive cleanup on EXIT, SIGINT, SIGTERM, SIGHUP so Ctrl-C or any
    # abnormal termination doesn't leave vite squatting on the port.
    # The guard call is belt-and-suspenders in case the process tree
    # fragmented across PGIDs — and, like the start above, it only ever kills
    # a vite of this checkout (wave 52), never another program on the port.
    _cleanup_vite() {
        if [[ -n "${VITE_PID:-}" ]]; then
            kill -TERM "-$VITE_PID" 2>/dev/null || kill -TERM "$VITE_PID" 2>/dev/null || true
            wait "$VITE_PID" 2>/dev/null || true
        fi
        wpg_kill_our_vite_on_port "$WEB_PORT" >/dev/null 2>&1 || true
    }
    # Chain: vite cleanup + the base cleanup handler (emulator teardown +
    # lock release) installed at script start, so we don't leave a stale
    # lock behind. Only the EXIT trap is swapped — INT/TERM/HUP keep their
    # `exit`-routing traps from script start, which fire this via EXIT.
    _testall_cleanup_all() {
        _cleanup_vite
        _testall_on_exit
    }
    trap _testall_cleanup_all EXIT

    # Poll for vite readiness. Bail fast (a) if the process died — don't
    # wait the full 30s only to have Puppeteer report "connection refused",
    # and (b) with a clear message so the user knows what to look at.
    log "waiting for vite @ :$WEB_PORT…"
    VITE_READY=0
    for i in {1..30}; do
        if curl -s "http://localhost:$WEB_PORT" >/dev/null 2>&1; then
            VITE_READY=1
            break
        fi
        # Has the vite process already died? No point polling further.
        if ! kill -0 "$VITE_PID" 2>/dev/null; then
            break
        fi
        sleep 1
    done

    if [[ $VITE_READY -eq 0 ]]; then
        err "vite failed to start on port $WEB_PORT → skipping web capture"
        err "  vite log tail:"
        tail -20 /tmp/vite.log 2>/dev/null | sed 's/^/    /' >&2 || true
        _cleanup_vite
        # Restore the base cleanup trap (vite cleanup already ran).
        trap _testall_on_exit EXIT
        set -m
    else
        ( cd "$WEB_DIR" && node capture-screenshots.mjs --url "http://localhost:$WEB_PORT" )
        COUNT=$(count_glob "$WEB_DIR/screenshots/*.png")
        log "captured $COUNT web screenshots"
        CAPTURED_WEB=$COUNT

        _cleanup_vite
        # Restore the base cleanup trap (vite cleanup already ran).
        trap _testall_on_exit EXIT
        set -m
    fi
fi

# ── Step 6: Compare ──────────────────────────────────────────────────────────
step "Generating comparison report"
# Tooling deps were installed at step 2 (so normalize-pngs.mjs can run during
# the iOS capture step). If someone deleted node_modules between runs, repair.
if [[ ! -d "$PROJECT_ROOT/node_modules/pngjs" ]]; then
    log "installing tooling deps…"
    ( cd "$PROJECT_ROOT" && npm install --silent )
fi

COMPARE_ARGS=()
# Escape hatch for fixtures whose cross-platform pairs are not a conformance
# question. A control fixture (tools/visual/gen-control-fixture.mjs) is the
# motivating case: case and control are SUPPOSED to differ, so scoring their
# pairs against the ledger reports every intended difference as an unexpected
# divergence. The generated fixture's own header says to use this.
if [[ "${NO_CROSS_PLATFORM_GATE:-0}" == "1" ]]; then
    COMPARE_ARGS+=(--no-cross-platform-gate)
fi
# ── Column presence (retrospective A9#0 — BACKLOG #5's 327-net half) ─────────
# Every platform whose SKIP_*=1 knob was NOT set must have captured exactly
# the IR's expected count (expected-captures.mjs mirrors the devices' flatten
# rules, so the three columns and the count agree on a healthy run: in the
# committed per-run record tools/titan/results/retro-2026-09-04/fidelity-per-
# fixture.csv every completed row — 85 of 86, exit 0 or 4 — has cap_ios ==
# cap_android == cap_web == expected; the one exception is the timeout-killed
# translate.json row (exit 143: iOS 3, Android 0, web 0), exactly the class
# exit 7 is for). Anything less is a capture FAILURE (app crash, adb
# ambiguity, missing simulator, poll exhaustion), not a result: before this,
# CAPTURED_<P>=0/"" printed "– Android: skipped" — byte-identical to a
# deliberate SKIP_ANDROID=1 — and the comparator scored the remaining columns
# to a green exit 0 (executed: iOS+web only → "✓ no regressions vs baseline
# (284 platform-comparisons ran)"; Android 10/142 → the same verdict). Exit 7
# so a caller can tell "a column is missing" from every other failure class.
# Auto-skips (no xcodebuild / no adb / no simulator / no AVD) are NOT exempt:
# an environment that cannot capture a platform must say so with SKIP_<P>=1,
# exactly as .github/workflows/visual.yml already does per job.
_assert_platform_columns() {   # reads COMPONENT_COUNT, CAPTURED_*, SKIP_* → 0 when whole, 7 on any missing/short column
    local _pi _p _rest _skip _n _fail=0
    for _pi in "iOS:${SKIP_IOS:-0}:${CAPTURED_IOS:-0}" "Android:${SKIP_ANDROID:-0}:${CAPTURED_ANDROID:-0}" "web:${SKIP_WEB:-0}:${CAPTURED_WEB:-0}"; do
        _p="${_pi%%:*}"; _rest="${_pi#*:}"; _skip="${_rest%%:*}"; _n="${_rest#*:}"
        [[ "$_skip" == "1" ]] && continue                      # a deliberate skip is a result
        _n=$(( 10#${_n:-0} ))                                  # "" → 0; base-10 guards leading zeros
        if [[ "$_n" -ne "$COMPONENT_COUNT" ]]; then
            err "$_p: captured $_n of $COMPONENT_COUNT components and SKIP_$(echo "$_p" | tr '[:lower:]' '[:upper:]') was not set — a missing/short column is a capture FAILURE, not a result"
            _fail=1
        fi
    done
    [[ "$_fail" == "1" ]] && return 7
    return 0
}
# Defined here — above the comparator — so an UPDATE_BASELINE run can be
# refused BEFORE anything is written; asserted again in the summary below.

if [[ "${UPDATE_BASELINE:-0}" == "1" ]]; then
    # Never refresh committed baselines from a run with a hole in it. The sync
    # is an upsert (compare-screenshots.mjs syncBaseline never deletes), so a
    # short column would leave the missed components' OLD PNGs beside this
    # run's new ones — a baseline set no single run ever produced, and the
    # next BASELINE=1 run would grade against it. Same exit 7 as the summary
    # assertion, raised before the comparator can touch tools/visual/baseline.
    if ! _assert_platform_columns; then
        err "UPDATE_BASELINE=1 refused: a platform column is MISSING or SHORT (see above) — baselines are refreshed only from a whole run (exit 7)"
        exit 7
    fi
    COMPARE_ARGS+=(--update-baseline)
elif [[ "${BASELINE:-0}" == "1" ]]; then
    COMPARE_ARGS+=(--baseline)
fi

# `${X[@]:-}` instead of `${X[@]}` so `set -u` doesn't fire when the array
# is empty (default mode — no baseline flags).
# `--input` threads the IR filename into the HTML report headline so you can
# tell at a glance which test case the report was generated from.
# Capture the exit code instead of letting `set -e` abort here. The
# comparator now has four distinct failure modes (1 baseline regression ·
# 2 IO/empty · 3 non-sRGB capture · 4 unexpected cross-platform divergence),
# and every one of them is easier to act on WITH the summary and the report
# path in front of you. We re-raise the exact code at the very end so
# callers and CI see no change in behaviour.
COMPARE_EXIT=0
# A SKIPPED platform's capture directory still holds whatever the LAST run
# left there — quite possibly a different fixture entirely. The comparator
# unions component names across all three directories, so those stale PNGs
# come back as phantom rows: components that are not in this fixture, with
# only the skipped platforms present.
#
# Measured: `SKIP_IOS=1 SKIP_ANDROID=1 ./test-all.sh visual-test-controls.json`
# produced 397 rows — 359 real (web) plus 38 left over from a previous
# composition-test.json run. The cross-platform gate then evaluated 38 pairs
# belonging to a different fixture and reported 7 "unexpected divergences"
# that were pure cross-fixture contamination.
#
# Fix: point a skipped platform at an empty directory, which is exactly what
# tools/titan/section-runner.sh already does for out-of-scope platforms. This
# uses the same env overrides the comparator already honours, so nothing is
# deleted — the previous captures stay on disk, they just stop being read as
# though they belonged to this run.
# NOTE: deliberately NOT registered with `trap ... EXIT` — this script already
# owns an EXIT trap chain for emulator teardown and lock release (see the top
# of the file), and a second EXIT trap would replace it, leaking the emulator
# and the run lock. Cleaned up inline instead.
# Keyed on CAPTURED_* — "did THIS run produce captures for the platform" —
# rather than on the explicit SKIP_* env. The SKIP_* form left every
# AUTO-skip path uncovered (no simulator found, adb missing, no AVD,
# xcodegen absent, …): the stage warned and moved on, the harness dir
# still held the PREVIOUS run's PNGs, and the comparator read them as this
# run's — the exact cross-fixture contamination this block exists to stop,
# minus the one trigger someone thought of. CAPTURED_* is set by each
# stage after a real pull/copy, so it covers both trigger classes without
# either having to be enumerated.
COMPARE_EMPTY_DIR="$(mktemp -d)"
[[ -z "${CAPTURED_IOS:-}"     ]] && export IOS_SCREENSHOTS_DIR="$COMPARE_EMPTY_DIR"
[[ -z "${CAPTURED_ANDROID:-}" ]] && export ANDROID_SCREENSHOTS_DIR="$COMPARE_EMPTY_DIR"
[[ -z "${CAPTURED_WEB:-}"     ]] && export WEB_SCREENSHOTS_DIR="$COMPARE_EMPTY_DIR"

( cd "$TOOLS_VISUAL_DIR" && node compare-screenshots.mjs --input "$INPUT_JSON" "${COMPARE_ARGS[@]:-}" ) || COMPARE_EXIT=$?
rmdir "$COMPARE_EMPTY_DIR" 2>/dev/null || true

# ── Summary ──────────────────────────────────────────────────────────────────
# Close out whatever stage was running, then print the summary without
# starting a new "stage" (so no step_end is printed for the summary).
step_end
echo -e "\n${B}━━━ Done ━━━${N}"
SCRIPT_TOTAL=$(( $(date +%s) - SCRIPT_START ))
echo
# Capture-count agreement. All three platforms render the SAME IR, so their
# capture counts must match exactly; any difference means a platform's column
# is short and the comparison silently covered less than it appears to.
#
# These counts were already collected and printed — nothing compared them. A
# run that captured 359 on web and 185 on Android printed both numbers side by
# side and said nothing, which is the same shape as every other degenerate pass
# this harness has had: a result that looks like a measurement and is not one.
# Platforms with 0 are excluded, since that is a deliberate SKIP_*.
_counts=""
for _pi in "iOS:$CAPTURED_IOS" "Android:$CAPTURED_ANDROID" "web:$CAPTURED_WEB"; do
    _n="${_pi##*:}"
    [[ -n "$_n" && "$_n" -gt 0 ]] && _counts="$_counts ${_pi}"
done
if [[ -n "$_counts" ]]; then
    _max=0; _min=999999
    for _pi in $_counts; do
        _n="${_pi##*:}"
        (( _n > _max )) && _max=$_n
        (( _n < _min )) && _min=$_n
    done
    if [[ "$_max" -ne "$_min" ]]; then
        echo
        warn "capture counts DISAGREE across platforms:$_counts"
        warn "all platforms render the same IR, so a short column means that capture was TRUNCATED"
        warn "every component the short platform missed is absent from its side of every pair"
    fi
fi


for platform_info in "iOS:${SKIP_IOS:-0}:$CAPTURED_IOS" "Android:${SKIP_ANDROID:-0}:$CAPTURED_ANDROID" "web:${SKIP_WEB:-0}:$CAPTURED_WEB"; do
    p="${platform_info%%:*}"; rest="${platform_info#*:}"
    skipped="${rest%%:*}"; n="${rest#*:}"
    if [[ -n "$n" && "$n" -gt 0 && "$n" -eq "$COMPONENT_COUNT" ]]; then
        echo -e "  ${G}✓${N} $p: $n screenshot(s)"
    elif [[ -n "$n" && "$n" -gt 0 ]]; then
        echo -e "  ${R}✗${N} $p: $n of $COMPONENT_COUNT screenshot(s) — SHORT column (capture truncated)"
    elif [[ "$skipped" == "1" ]]; then
        echo -e "  ${Y}–${N} $p: skipped (SKIP_$(echo "$p" | tr '[:lower:]' '[:upper:]')=1)"
    else
        # The line that used to read "skipped" for a crashed app / missing
        # toolchain — indistinguishable from a deliberate skip.
        echo -e "  ${R}✗${N} $p: MISSING (capture failed — not skipped)"
    fi
done
COLUMNS_EXIT=0
_assert_platform_columns || COLUMNS_EXIT=$?

echo
echo -e "  ${G}total elapsed: ${SCRIPT_TOTAL}s${N}"

REPORT_PATH="$TOOLS_VISUAL_DIR/report/index.html"
# After --update-baseline there's no comparison report, so don't dangle a
# stale "Report: ..." line pointing at the previous run's output.
if [[ "${UPDATE_BASELINE:-0}" != "1" ]] && [[ -f "$REPORT_PATH" ]]; then
    echo
    echo -e "  Report: ${B}$REPORT_PATH${N}"
    # Silent by default: auto-`open`ing the report steals macOS focus, which
    # makes long campaigns (parallel section-runners, overnight sweeps)
    # unusable on a working machine. Opt IN with OPEN_REPORT=1; NO_OPEN=1
    # still force-suppresses (BACKGROUND_MODE sets it), so existing callers
    # keep working unchanged.
    if command -v open &>/dev/null && [[ "${OPEN_REPORT:-0}" == "1" ]] && [[ "${NO_OPEN:-0}" != "1" ]]; then
        open "$REPORT_PATH"
    fi
fi

# Re-raise the comparator's verdict, now that the summary and the report
# path have been printed. Naming the code matters: a bare "exit 4" sends
# people digging through the comparator source. Exit 7 is NOT in this list
# because the comparator never returns it — it is THIS script's own column-
# presence verdict, raised in the block that follows.
if [[ "$COMPARE_EXIT" -ne 0 ]]; then
    echo
    case "$COMPARE_EXIT" in
        1) echo -e "  ${Y}✗ comparison failed: a platform regressed against its committed baseline${N}"
           echo -e "     (or a baseline exists for a component its PARTIAL column did not capture — see the ✗ rows above)" ;;
        2) echo -e "  ${Y}✗ comparison failed: script/IO error, ledger-schema violation, baseline mode ran zero${N}"
           echo -e "  ${Y}  comparisons, or a platform with committed baselines captured NOTHING without SKIP_<P>=1${N}" ;;
        3) echo -e "  ${Y}✗ comparison failed: a capture is not untagged-sRGB — see tools/visual/png-color-space.mjs${N}" ;;
        4) echo -e "  ${Y}✗ comparison failed: unexpected cross-platform divergence${N}"
           echo -e "     Fix it, or record it in ${B}tools/visual/cross-platform-expectations.json${N} with a reason, an owner and an expiry." ;;
        5) echo -e "  ${Y}✗ comparison failed: stale cross-platform expectation(s) or stale oracle waiver(s)${N}"
           echo -e "     A ledger entry / _expect.waive now passes, or names a component that no longer exists."
           echo -e "     Delete the listed lines (ledger: ${B}tools/visual/cross-platform-expectations.json${N}; waiver: the fixture)." ;;
        6) echo -e "  ${Y}✗ comparison failed: spec-oracle violation — a render disagrees with the CSS spec${N}"
           echo -e "     The fixture's ${B}_expect${N} block carries the spec-derived value; the violation lines above"
           echo -e "     print expected vs measured vs Δ. Platforms agreeing with each other does not excuse this." ;;
        *) echo -e "  ${Y}✗ comparison failed with exit $COMPARE_EXIT${N}" ;;
    esac
fi
# Column presence outranks the comparator's verdict: whatever the comparator
# concluded, it concluded over a run with a hole in it, and the message above
# stays on screen so both are read. Exit 7 is documented in the header.
if [[ "$COLUMNS_EXIT" -ne 0 ]]; then
    echo
    echo -e "  ${R}✗ column presence: a platform column is MISSING or SHORT (exit 7)${N}"
    echo -e "     The comparator's verdict covered only the columns that exist. Fix the capture (crash /"
    echo -e "     adb / simulator / poll exhaustion) — or set SKIP_<PLATFORM>=1 if the omission is deliberate."
    exit "$COLUMNS_EXIT"
fi
if [[ "$COMPARE_EXIT" -ne 0 ]]; then
    exit "$COMPARE_EXIT"
fi
