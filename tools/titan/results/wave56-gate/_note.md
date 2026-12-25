# Wave 56 — gate record

## Opening environment (2026-12-12; read BEFORE `wave56-open` is scored)

Wave 56 opens two months after `wave55-final` (2026-10-12). The tree the opening gate measures is **not** the tree
`wave55-final` measured plus records: no runtime, harness, converter, schema or tooling SOURCE changed, but the dependency
stack under all three platforms did, and so did the host. So `wave56-open` is a **re-baseline of the stack**, read per
platform, and the obligation's "0 gained / 0 lost / 0 movers, 1435 / 1435 identical" (docs/BACKLOG.md, wave-56 item 0) is the
null hypothesis each platform is tested against — not a result to be assumed.

### What changed between the gated tree and the opening tree

Gated tree: `56595fa7` (the last wave-55 record commit; `wave55-final` ran on `26cd6610`, and no file under `runtimes/`,
`apps/`, `converter/`, `schema/`, `tools/visual/` or the `tools/titan/` scripts changed between the two — BACKLOG 0(a)).
Opening tree: dev `919db670`. `git diff --stat 56595fa7 919db670` outside docs and `tools/titan/results/` touches only build
files, wrappers, `package.json` ×3 and `package-lock.json`; the four CodeQL autofix commits on PR 154's head
(`16f3c717`, `ff5a0f20`, `e8d15407`, `3ee427db`) touched three record scripts under `tools/titan/results/wave55-plan/` only.

| layer | at `wave55-final` | at `wave56-open` | landed by |
|---|---|---|---|
| web: browser | Chrome for Testing 151.0.7922.47 (puppeteer 25.4.0) | **155.0.8059.39** (puppeteer 25.13.0) | #148 |
| web: React / react-dom | 19.2.8 | **19.3.1** | #148, #170 |
| web: vite / plugin-react | 8.2.0 / 6.0.5 | **8.4.1** / 6.3.1 | #148, #170 |
| web: sharp (the control's PNG decoder) | 0.35.3 | 0.35.6 | #148, #170 |
| android: Compose BOM | 2026.06.01 | **2026.09.00** | #150 |
| android: AGP / Kotlin plugins / coil / core-ktx | 9.3.1 / 2.4.10 / 3.5.0 / 1.19.0 | 9.4.1 / 2.4.21 / 3.6.3 / 1.19.1 | #150 |
| android-harness Gradle wrapper | 9.6.1 | 9.8.1 | #150 |
| converter: Kotlin / kotlinx-serialization-json / Gradle | 2.4.10 / 1.11.0 / 9.6.1 | **2.5.0 / 1.13.0** / 9.9.3 | #145, #171 |
| test runners (no capture path) | vitest 4.1.10, JUnit 6.1.2 | vitest 5.1.2, JUnit 6.1.3 | #139, #145, #162 |
| undici / ws / fast-uri | 8.10.0 / 8.21.1 / 3.1.5 | 8.12.3 / 8.23.2 / 3.1.9 | #149, #164, #173, #157 |
| iOS: Xcode / SDK / Swift | Xcode 27.x (the build that shipped the iOS 26.2 runtime; version not recorded) | **Xcode 27.2 (27B52), iOS SDK 27.2, Swift 6.4.2**, CoreSimulator 1174.9.2 → 1174.21 | host update, 2026-12-10 |
| iOS: simulator runtime of the gate device | iOS 26.0.1 (23A8464), seed `0BB986A6…` | unchanged | — |
| android: emulator binary / AVD | 36.3.10.0, `Medium_Phone_API_36.1` | unchanged (binary dated 2026-01-20) | — |
| host | macOS 27.0 | macOS 27.0.1 (26A434) | host update |

Merge order on dev: #133, #139, #145, #148, #149, #150 on 2026-10-21 09:21–09:32 UTC, **before** the wave-55 squash
(`a589df68`, 09:43) and after its gate; #157 right after it; #171, #164, #173, #170, #162 on 2026-12-12 (the user's decision,
taken before this gate so the stack is measured once). Still open, not merged: #163 (pixelmatch 8, a failing check) and #172
(android-harness group incl. Compose BOM 2026.12.00, a failing check).

Evidence for the "at `wave55-final`" column: the optimized deps vite wrote during wave 55 (`node_modules/.vite/deps`, React
19.2.8, hidden-lockfile hash `5ef14dce`, sources under the since-removed `sad-blackwell-a9f002/node_modules`), the lock at
`56595fa7`, and `~/.cache/puppeteer` (151.0.7922.47 the newest build before today's install fetched 155.0.8059.39). The
last gate did not record its toolchain (`gate-driver.sh` / `provision-devices.sh` print no versions) — an instrument gap; the
opening note of every later gate records them.

### What the stack did NOT change (device-less evidence, 2026-12-12, tree `919db670`)

Fresh `npm ci` in this tree (the three workspace packages link into THIS tree; 0 dangling links). Sweep, sequential:
tooling 2351 (2343 pass, 8 skipped), doc-staleness exit 0, web runtime 1390 / 1390 (96 files, vitest 5.1.2), web typecheck 0,
web-harness 344 / 344, converter 562 / 562 (`--rerun-tasks`), IR conformance all valid, compose runtime 3550 (2 skipped),
android-harness app 169, swiftui 2241 (2 skipped, **3 failed**). Both harness apps build with provisioning's own commands
(`:app:assembleDebug`; the `xcodebuild … -sdk iphonesimulator` invocation: BUILD SUCCEEDED, 2 warnings). The fixture asset
both bundles embed is still `05118ad1…` (all-then-color, the wave-55 net's last fixture), so the build digests of this
launch differ from `wave55-final`'s by the stack alone.

### The three failures and the six extra skips are NOT the stack — they are the 2026-11-17 run-dir prune

On 2026-11-17 `tools/titan/runs/` was pruned to `wave55-final`, `wave55-open`, `wave54-final`, `wave35-webmap` (the wave
skill's Phase-0 rule: "keep current + previous gate + wave35-webmap"). Eleven local-only tests key on runs that prune
removed:

| test | keyed run | now |
|---|---|---|
| Swift `IRDecodeSeamTests` ×3 | `wave48-final` css-color per-test IR | **FAIL** (no skip guard) |
| Swift `FloatAvoidPlanTests.testCensusExactlyTheThreeCarriers` · Kotlin `FloatAvoidPlanTest` census | `wave52-ship` | skip |
| Swift `OutOfFlowContainingBlockTests.testP3…` · Kotlin `OutOfFlowContainingBlockTest` P3 P4 | `wave53-final` | skip |
| tooling: assetHopPreflight (feed-android), red-square canonical cell, split-combined-ir live split, keys live subset (capture-divergence) | `wave49-final` | skip (4 of the 8; the other 4 are env-gated by design, as at wave 55) |

Experiment of record (2026-12-12, no tracked file edited): the four run names aliased by symlink to `wave55-final`, the
affected classes re-run, the links removed. Tooling 520 tests, 0 fail, the 4 un-skipped tests PASS on `wave55-final` data.
Kotlin: float census PASS (3 carriers); OOF P3 P4 red with exactly one extra moved document, `counter-suffix`. Swift:
`IRDecodeSeamTests` 3 / 3 PASS; float census PASS (1435 documents, 10675 components, 3 admitted); OOF P3 red with 15 extra
documents (`css-counter-styles/cssom-*` and kin). Against the wave-54 `census-{compose,swift}.after.txt`, today's census
over `wave55-final`'s documents differs on 1 (Compose) and 15 (Swift) lines, and **every one is equal once the `-NNN` id
counters are dropped: 0 structural differences** — the wave-54 / 55 bakes renumbered those documents' ids; no hoist decision
moved. So the tripwires can be re-keyed to the kept run honestly, with the base files re-cut (BACKLOG 0(m)'s own recipe).
That repair is a wave-56 instrument unit (test sources under `runtimes/` are not edited before the opening gate).

Until then the OOF and float-plan corpus tripwires are OFF on this machine: a lane that changes hoisting or the float plan
is not covered by them.

## Opening gate `wave56-open` — launch record (2026-12-12)

**Launch 0 — REFUSED, nothing captured** (13:45:34 UTC). `beforeEveryDeviceRun` exit 0 (tree clean in code, 77 GB free,
load 3.2), then the seed iPhone (`0BB986A6`, iOS 26.0.1) was booted and the driver launched seconds later: `REFUSED: 1-min
load 27.00 >= 6`. The load was the simulator's own first boot under Xcode 27.2 / CoreSimulator 1174.21 (data migration,
`assetsubscriptiond`, Spotlight — load1 peaked at 61.66 one minute later and took about eight minutes to come back under
4). No `--force`: one bounded wait for three consecutive load1 reads under 4.0, then the relaunch. Lesson for the recipe:
boot the seed simulator FIRST and let the host settle before the pre-run check, never between the check and the launch.

**Launch 1 — the corpus** (`tools/titan/gate-driver.sh wave56-open --skip-fixture-net`, 13:54:25 UTC; tree dev `919db670`,
`git status` clean over the code paths — the unfinished test repair was set aside on the local branch
`campaign/wave56-corpus-run` first; `beforeEveryDeviceRun` exit 0; host load1 3.51, free+inactive 2220 MB; disk 77 GB).
`provision rc=0` at 13:57:12, `CSS2: attempt 1 starting` at 13:57:12.

**Installed-build hashes of record** (`build-hashes.txt`, read 13:57:16, right after `attempt 1 starting`): android
`app-debug.apk` built == installed **MATCH** (`c26f19fd`); iOS `.app` built == installed **MATCH** (`d2a25201`); asset
line `05118ad1` on both bundles — the same asset line as the `wave55-final` witness (BACKLOG 0(a): android `ecafaf0d`,
iOS `ff158a4e`). Both digests DIFFER from the witness on that same asset line, so by 0(a) this is an input change to
explain before the score is read. The explanation is the table above and nothing else: `git diff 56595fa7..919db670`
touches build files and lockfiles only (Compose BOM 2026.09.00, AGP 9.4.1, Kotlin plugins 2.4.21, coil 3.6.3, core-ktx
1.19.1 into the apk; Xcode 27.2 / Swift 6.4.2 / iOS SDK 27.2 into the .app), and no file under `runtimes/`, `apps/*/src`,
`converter/src`, `schema/` or the capture scripts. The android digest equals the pre-build of this morning
(`c26f19fd`, "What the stack did NOT change" above), so the apk is reproducible on this stack. This block — not the
wave-55 one — is the witness the wave-56 probes and closing gate are read against.

While the gate runs, nothing it executes or builds from is edited: the planning miners
(`tools/titan/results/wave56-plan/`) are read-only, and the test repair continues in a separate worktree on its own
branch.

## STOPPED at the owner's request ("stop wave", 2026-12-12 ≈ 14:08 UTC) — wave 56 is NOT in progress

Nothing was merged, pushed or opened as a PR in wave 56 beyond the five Dependabot merges recorded above. State left
behind, for whoever resumes:

- **Opening gate `wave56-open`: INCOMPLETE — 1 of 30 corpus sections, no fixture net, never scored.** `CSS2` finished
  `OK attempt=1 web=48/48 android=48/48 ios=48/48` (14:00:43 UTC); `css-anchor-position` was mid-capture when the driver
  was stopped and its directory is partial. No read-out was run (`open56-readout.sh` needs all 30 sections), so the
  per-platform re-baseline against `wave55-final` is still unmeasured. To continue the same run on the same tree:
  `tools/titan/gate-driver.sh wave56-open --skip-fixture-net --resume` (it skips sections marked OK and redoes the
  partial one), after booting the seed simulator and letting the host settle. The installed-build block above stays
  valid only if nothing rebuilds the harness apps in between; otherwise read it again after `attempt 1 starting`.
- **Devices and processes**: the driver tore its emulator down; this checkout's Gradle daemon was stopped
  (`kill_own_gradle_daemons`), the seed simulator shut down again. Nothing that this checkout did not start was touched.
- **Planning** (`tools/titan/results/wave56-plan/`): the nine miners were stopped about six minutes in. NO brief
  (`mine-<key>.md`) was written — only `cells.mjs` + `cells.wave55-final.{tsv,summary.txt}` (the scored-cell table, complete
  and matching corpus-v6-21) and the miners' half-finished census scripts / outputs (`mine-*.{py,mjs,txt}`), which are
  UNREVIEWED scratch: treat none of their numbers as findings. The workflow is resumable only by re-running it.
- **The corpus-run repair** (the twelve tests the 2026-11-17 prune orphaned): on the LOCAL branch
  `campaign/wave56-corpus-run` (two WIP commits on top of dev `919db670`, tip `c3d20ff9`; not pushed). Edits complete,
  record in that branch's `tools/titan/results/wave56-corpus-run/_note.md` (STATUS: PARTIAL): only the tooling tests and
  the guard were run; the Compose / SwiftUI / web-harness runs and every mutation proof are still owed. Until it lands,
  on this machine: 3 Swift `IRDecodeSeamTests` FAIL, the float-plan and out-of-flow corpus censuses skip on both natives,
  4 tooling tests skip, and the web-harness LIVE WIRE test passes without asserting anything.
- **This directory and `wave56-plan/` are untracked** in the working tree (not in any commit).

## RESTARTED 2026-12-25 on the shared tools — opening gate `wave56-open`, complete

The stopped December run above was set aside (`tools/titan/runs/wave56-open.stopped-2026-12-12/`, local only); the run id
was used again from an empty folder. Between the two, the upgrades of pull requests #174, #179, #181 (pixelmatch 8 with
re-set thresholds), #182 (Android / Compose) and #183 (Android build check) landed, so the table above is out of date for
Chrome (155), Kotlin 2.5.0, AGP and the Compose BOM; the tree of this run is `0f3147d4`.

- **Corpus**: 30 of 30 sections, first attempt each, 48/48 per platform (`sections-open.status.txt`), 01:23 to 02:45 UTC.
- **Installed builds of record** (`build-hashes.txt`): Android `962a3698` MATCH, iOS `d2a25201` MATCH, asset `05118ad1`.
- **Score against `wave55-final`** (`score-open.txt`): 0 gained, 0 lost, 0 newly measured, 0 unmeasured over 4096 cells;
  web 1243/1372, iOS 1131/1362, Android 1130/1362. 28 scores moved by 0.005 or more, none across the pass line.
- **Pictures** (`control-open.txt`, exit 1): iOS 1435/1435 byte-identical; Android 8 changed (up to a few hundred pixels
  of text or line edges); web 21 changed (the newer Chrome); one wire document changed
  (`css-display/display-inline-dynamic-001`, one measured width 20.25 to 16.25 px, read from Chrome).
- **Why scores moved on unchanged iOS pictures** (`css-ui/appearance-*`, 0.9948 to 0.9868): the reference pictures were
  drawn again by Chrome 155. They are keyed by browser version, so this is the expected effect of the upgrade.
- **Reading**: the upgrades changed no verdict. `wave56-open`, not `wave55-final`, is the base of every later comparison
  in this wave.
- Watchlist of wave 55: 749 of 749 lines matched.
- The browser no longer opens a window during a run (`0f3147d4`).
- **Fixture net** (`gate-driver.sh wave56-open --skip-corpus`, launched 02:46 UTC after the corpus): exit 0; see the driver log summary of the run.
