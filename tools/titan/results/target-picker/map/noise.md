# How much does the score move when nothing changed?

**Nothing, on an unchanged machine and toolchain.** The one full same-code pair on disk gave 0 pass/fail flips and 0 SSIM changes over 4,096 cells, and all 4,305 screenshots were byte-identical. A toolchain upgrade moved SSIM by at most 0.0001 in the one section measured. The picker does not need a noise filter; it needs an input-completeness check.

Terms: a *cell* is one test on one platform. *SSIM* is the similarity to the browser reference image; the pass line is 0.95. A *veto* fails a cell whatever its SSIM (`tools/titan/inject-wpt-block.mjs:645-673`).

## 1. Which pairs are the same code

The runs' `manifest.json` and `gate-driver/` logs hold no usable commit or build hash. The identities below come from the gate notes and `build-hashes.txt` files (read), checked with `git diff` between the named trees (ran).

| pair | same code? | evidence |
|---|---|---|
| wave54-final / wave55-open | yes, in effect | Trees ef20c977 / 0d0d3a3d. The only runtime-source difference is one regex rewrite in `InertOutOfFlowWordJoin.ts`, recorded as language-equivalent. Same Chrome 151, same iOS digest. The Android apk hash differs only by an embedded fixture file (`wave55-gate/_note.md`, "The apk sha1 question settled"). |
| wave55-final / wave56-open | app source yes, toolchain no | Trees 26cd6610 / 919db670: only build files and lockfiles differ. Chrome 151 to 155, React, Compose and Xcode changed. **The run was stopped: only CSS2 (1 of 30 sections) has a manifest.** |
| wave55-open / wave55-final | no | Wave-55 fixes landed. Used as a contrast. |
| wave35-webmap / wave55-final | no | Twenty waves apart, web only. Context only. |

## 2. Movement per pair (ran, `diffRuns` plus a manifest and PNG comparison)

| pair | platform | cells compared | flips | cells whose SSIM changed | p50 / p90 / p99 / max change |
|---|---|---:|---:|---:|---|
| wave54-final / wave55-open | web | 1372 | 0 | 0 | 0 / 0 / 0 / 0 |
| | iOS | 1362 | 0 | 0 | 0 / 0 / 0 / 0 |
| | Android | 1362 | 0 | 0 | 0 / 0 / 0 / 0 |
| wave55-final / wave56-open (CSS2) | web | 47 | 0 | 0 | 0 / 0 / 0 / 0 |
| | iOS | 47 | 0 | 2 | 0 / 0 / 0.0001 / 0.0001 |
| | Android | 47 | 0 | 5 | 0 / 0.0001 / 0.0001 / 0.0001 |
| contrast: wave55-open / wave55-final | web | 1372 | 0 | 0 | 0 / 0 / 0 / 0 |
| | iOS | 1362 | 0 | 2 | 0 / 0 / 0 / 0.0047 |
| | Android | 1362 | 2 gained | 51 | 0 / 0 / 0.0104 / 0.0438 |

- In the first pair every per-cell diff record is identical, not only the SSIM. All second-run files have later timestamps, so they were re-captured, not copied.
- There are no same-code flips, so there is nothing to concentrate by section or near 0.95.
- In the CSS2 pair all 144 test screenshots are byte-identical. The score moved because **the reference images were re-rendered with Chrome 155** (`browser-ref.log`: "cache" in wave55-final, "rendered" in wave56-open). No veto flag changed.

Earlier same-code pairs, read from committed records (those runs are deleted), also show 0 flips: wave51-fix / wave52-open (4,117 cells), wave53-final / wave54-open (4,096), wave55-probe / wave55-final (3,538). wave52-ship / wave53-open crossed a macOS and Xcode upgrade over 29 sections: 0 flips, 22 web cells moved by 0.0001, none by 0.001 or more (`wave53-gate/_note.md`). `docs/STATUS.md:1318` reports the same zero for a separate study of 423 captures.

## 3. Stable failures

Of the cells failing in wave55-final, **592 of 592 failed in all three complete runs** (web 129, iOS 231, Android 232). None flapped. These are only two distinct code states, so this shows repeatability, not difficulty.

- wave56-open: all 15 failing CSS2 cells failed again. The other 577 were not measured.
- wave35-webmap (web only): 126 of the 129 web failures also failed then; 3 passed.

Two cells changed verdict across the three runs. Both are Android gains from wave-55 fixes, not noise:

| cell | wave54-final | wave55-open | wave55-final |
|---|---|---|---|
| `css/filter-effects/backdrop-filter-nested-border-radius-clip-3.html` | fail 0.9574 | fail 0.9574 | pass 0.9999 |
| `css/selectors/dir-style-02a.html` | fail 0.9425 | fail 0.9425 | pass 0.9854 |

## 4. Safe margin

- **Same machine and toolchain: 0.** Any flip is a real effect of a change. With 0 flips in 4,096 cells, the 95% upper bound is about 0.07% per cell (rule of three; cells are not independent, so treat it as rough).
- **Across a toolchain change: 0.001 below 0.95.** This is a judgement, ten times the largest change seen. The next full gate is this case: it will use Chrome 155 references, and 29 sections are still unmeasured there.
- Three failing cells sit within 0.001 of the line. Two also carry the colour veto, so SSIM alone cannot flip them. That leaves one: `css/css-text-decor/ruby-text-decoration-01.html` web, 0.9491.
- **SSIM distance does not describe vetoed cells.** 108 failing cells already have SSIM of 0.95 or more, and another 170 are below it and vetoed. Only 314 of 592 fail on SSIM alone.

| wave55-final failures | web | iOS | Android |
|---|---:|---:|---:|
| SSIM at or above 0.95, vetoed | 25 | 38 | 45 |
| below 0.95 and vetoed | 31 | 69 | 70 |
| below 0.95, no veto | 73 | 124 | 117 |

Do not confuse this with the uncertainty of an estimate. `docs/BACKLOG.md:4450` records that iOS and Android scores differ by 0.0312 at the 90th percentile, so predicting one from the other is a coin flip when the headroom over 0.95 is below about 0.031. That number belongs in the picker's estimates.

## 5. What can still go wrong

Past trouble was missing or damaged captures rather than score jitter: section timeouts under memory pressure (`wave53-gate/_note.md`), truncated Android file pulls (`docs/STATUS.md:967`), and a web view-transition settling flake said to be fixed in wave 45 (`docs/STATUS.md:1018`, `:1042`). `loadRun` does not reject an incomplete run: wave56-open loads as 141 cells, and 3,955 cells show as "unmeasured now". Also, `score-gate.mjs` does not read `TITAN_RUNS_ROOT` (`:43-47`); pass it full run paths.

## Unknown

- Movement in the 29 other sections under the new toolchain, especially text-heavy ones.
- Movement on a different machine or emulator image.
- Movement of veto metrics near their own thresholds under the new toolchain, beyond CSS2.

STATUS: COMPLETE
