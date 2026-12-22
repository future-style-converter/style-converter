# Review: does the list point at what people chose or missed?

Written 2026-12-22 by a reviewer who built nothing. Run judged: `wave55-final`, all 177 groups, from the JSON.
Words: *cell* = one test on one platform. *Wave* = one round of planned fixes. *Lane* = one builder's share of a wave.
*Dead end* = a cell the project's own records call not winnable as it is scored now.

## Answer

- **Partly checkable.** Wave 56 was stopped about six minutes into looking for targets. It wrote no brief and chose
  nothing. Its record says "treat none of their numbers as findings" (`wave56-gate/_note.md`, "STOPPED"). So this
  compares the list with the *questions* wave 56 asked, not with a choice.
- **First 20 groups:** 5 have no written cause or verdict anywhere I searched, 7 are only named in passing,
  8 have a recorded cause, price or failed attempt.
- **Dead ends:** no group in the first 20 is wholly recorded as not winnable. One (rank 10) holds 6 dead cells the
  history file does not know. One more (rank 5) sits wholly behind a recorded obstacle whose ruling is still open.
- **Would the order have changed what wave 56 looked at? Yes.** Of the shapes it searched for, one group is in the first 20
  as a target (rank 15=). It asked nothing specific about ranks 1 to 10.
- **This does not show that the first groups are good lanes.** It shows they are mostly unexamined.

## How

```
TITAN_RUNS_ROOT=... TITAN_TREE_ROOT=... node tools/titan/target-picker.mjs rank wave55-final \
  --tried tools/titan/target-picker-tried.tsv --json <scratch>/r.json        -> 592 failing, 269 tests, 177 groups
```
Then throwaway scripts: test names from the wave 56 outputs joined to the JSON; each first-20 test searched by name and by
shorthand in `docs/BACKLOG.md`, `docs/STATUS.md` and 310 `.md` files under `tools/titan/results/` (this tool's own folder left out), and
the matching passages read. For some families also in tracked JSON and text files. A name search misses prose that uses
only a nickname, so "nothing found" is not "never thought of". I re-ran no mining script and opened no pictures;
picture remarks come from `picture-check-1.md` or the cited record.

## 1. What wave 56 asked about

| question (file `wave56-plan/mine-*`) | failing tests in it | rank |
|---|---|---|
| right-to-left box with unequal borders (two scripts, same tests); box positions | `abs-pos-border-offset-001/2/3` | **15=** |
| out-of-flow box whose container is the page (`icb-census`) | `contain-content-004` / `backface-visibility-hidden-003` / `anchor-position-005` | **15=** / 84= / 144= |
| container with only out-of-flow children (`phantom-census`) | `text-decoration-inset` x6 / `abspos-016` / `text-decoration-subelements-002` / `backdrop-root-clip-path-2` / `css-scale-of-clip-path` (the defect it was written for) | 13 / 11 / 61= / 130= / 144= |
| vertical flex boxes (`vflex-census`) | `flex-gap-decorations-006` | 130= |
| out-of-flow children in right-to-left parents (`rtl-oof`) | `hyphenate-character-005` / `dir-style-02a` | 26= / 64= |
| list markers, multicol (`inkcols`, `orange`) | `change-list-style-type-001`; the two `floats-clear-multicol` tests pass | 130= |
| `transform`, `filter-clip`, `b4-bail` | none (0 hits) | - |
| fails only on the ink-amount rule (`covratio`) | wide list, 38 groups | 2 to 144= |
| web failures (`webfails`) | wide list; touches ranks 1-7, 8= (`attr-style-sharing`), 10-15=, 18, 20 | 1 to 144= |

The groups at 13 and 11 are side hits of a search for another shape. The two wide lists would have shown most first-20 groups
to a reader, but unranked and with no question attached. They never reached a brief.

## 2. Known and never staffed (wave 52's 15 cells; all 15 still fail)

| item | tests | rank |
|---|---|---|
| T8 inline tag drawn full width | `attr-style-sharing-1`, `-3` (4 cells) | **8=** |
| T10 table fixup | `fixup-dynamic-anonymous-inline-table-001/-002` (4 cells) / `-table-001` (1 cell) | **22=** / 144= |
| T9 LCH gradients | `gradient-decreasing-hue-lch` / `-increasing-` (2 cells each) | 84= / 84= |
| T11 centred table | `position-absolute-center-007` (2 cells) | 84= |

`map/past-mining.md` 4.3 calls this "the best single test for the picker": surface T10 and T9 untold. **T9 is not surfaced, and
T10 falls two places outside the default 20 rows.** T9 is one recorded cause split into two groups of 2, tied at rank 84 with 25 others.
Similarity of the two documents under the tool's rule: 0.4426 (0.6045 without the `+ 40`); joining needs 0.60. Joined, they would count 4 and
stand near rank 22. The rule is frozen by design, so this is a limit to state, not a constant to tune.

## 3. Wave 55's seven lanes

Ranked on `wave55-open` (the run before those lanes) with only history dated before wave 55:

| lane | rank of its failing targets | won |
|---|---|---|
| L1 iOS line box | 26=, 60= | 0, reverted |
| L2 Android percentage boxes | 24=, 129=, 177 (the cell it won: tried in wave 54, so counted 0) | 1 |
| L3 positioned parents | 26=, **28= (the cell it won)**, 129= | 1 |
| L4 heading margins | **10** | 0, reverted |
| L5 list-marker suffixes | 110= | 0, none predicted |
| L6 Android paint order | 19 (side effect only), 84= | 0, none predicted |
| L7 measuring tools | no target cells | 0 |

Both wins were outside the first 20; the one lane whose main target was inside was reverted. That agrees with the backtest line for wave 55
(picker 0 of 2; not judged). Two cells are too few to say more. On `wave55-final`: L1 26=, 59=; L2 24=, 130=; L3 26=, 64=, 84=; L4 13; L5 111=;
L6 19, 84=.

## 4. The first 20: was it ever named, and with what verdict?

| rank | group | record | class |
|---|---|---|---|
| 1 | `css-break/borders` | only `-002`, as a passing cell to watch (`wave52-plan/PLAN.md:136`). 003-007: nothing | new |
| 2 | `block-max-height` +1 | only `-004`, as unaffected (`wave54-oof-layout/skeptic.md:76`) | new |
| 3 | `auto-name...` | no prose. Data rows in `wave37-W5-decisions.json`; its section verdict calls the obstacle real, but it is older than the later view-transition work, so stale | new |
| 4 | `...root-element-flex` +3 | two tests in a "must not move" list (`wave54-plan/oof-containing-block.md:183`) | new |
| 5 | `cssom-...-setter` | the script's change never reaches our document; ruling deferred (`docs/BACKLOG.md:4010`) | cause known |
| 6 | `css-lists/counter` | `-004`: inline-run wall, three gaps must all fall (`BACKLOG:2681`). 001-003: nothing | cause known, 1 of 4 |
| 7 | `first-letter-exclude-block-child-marker` +2 | "marker interactions"; `skip-marker` has a second defect (`wave52-plan/runtime-bugs-and-gaps.md:68`) | in passing |
| 8= | `box-sizing` | web part fixed in wave 54; phone part only "left for the families that own them" (`native-near-misses.md:70`) | in passing |
| 8= | `attr-style-sharing` | T8, never staffed (`BACKLOG:3790`) | cause known |
| 10 | `ch-units-vrl` | 005/006 tried; 001/002 cause known, reach unmeasured; **007/008 "unfixable as scored"** (`BACKLOG:2235`) | cause known, part dead |
| 11 | `aspect-ratio/abspos` | `-016` picture described; `-008`/`-014` "drifted, unattributed" (`BACKLOG:1802`, `:2919`) | in passing |
| 12 | `clip-path-larger...` +1 | "must not move" checks for a wave 52 lane | in passing |
| 13 | `text-decoration-inset` | two failed attempts, already in the tried file | cause known |
| 14 | `checkbox-appearance-native-vertical...` +3 | "movers, no flip claimed" (`wave52-vertical-wedges/_note.md:123`) | in passing |
| 15= | `contain-content` | `-004` worked on in waves 50 and 54, "moves, stays f" predicted; 001/002 no cause | cause known, 1 of 3 |
| 15= | `caret-color-block-shape...` | "caret-*" in one list. "No caret paints in a capture" (`BACKLOG:3096`) names a *different* test | new |
| 15= | `abs-pos-border-offset` | priced; simple fix refused in wave 54; staged for wave 56 (`BACKLOG:1677`) | cause known |
| 18 | `...interpolation-with-zoom` +1 | first test: nothing. Second: "honest fails; no change" (`absence-only-denominator.md:68`) | in passing |
| 19 | `gradient-powerless-hue` | needs a missing gradient mode (`BACKLOG:2969`), never staffed for it | cause known |
| 20 | `first-letter-exclude-inline...` | `-inline-marker` fell a little in wave 52, no cause | in passing |

**New 5** (ranks 1, 2, 3, 4, one of 15=). **In passing 7** (7, one of 8=, 11, 12, 14, 18, 20). **Cause known 8** (5, 6, one of 8=, 10, 13, two of 15=, 19).
The class is my reading. "New" means no recorded cause or verdict, not promising: rank 1 did not hold as one cause in
`picture-check-1.md`, and ranks 1 to 3 need column splitting or view transitions, which the project lists as missing abilities.

## 5. Rows proposed for the tried file (not applied)

`target-picker-tried.tsv` accepts the kind `wall` (recorded as not winnable) but has 0 such rows, because its first
version was filled only from failed attempts. These 12 cells fail now and have a plain "cannot pass as scored" record.
Dates are the commit that first put the statement in `docs/BACKLOG.md` (`git log -S`).

```
css/css-writing-modes/ch-units-vrl-007.html	web	2026-10-07	wall	wave 52 lane L8	docs/BACKLOG.md:2235	unfixable as scored: the reference expects 63 px where the spec and Chromium give 120
css/css-writing-modes/ch-units-vrl-007.html	ios	2026-10-07	wall	wave 52 lane L8	docs/BACKLOG.md:2235	unfixable as scored: the reference expects 63 px where the spec and Chromium give 120
css/css-writing-modes/ch-units-vrl-007.html	android	2026-10-07	wall	wave 52 lane L8	docs/BACKLOG.md:2235	unfixable as scored: the reference expects 63 px where the spec and Chromium give 120
css/css-writing-modes/ch-units-vrl-008.html	web	2026-10-07	wall	wave 52 lane L8	docs/BACKLOG.md:2235	unfixable as scored: the reference expects 63 px where the spec and Chromium give 120
css/css-writing-modes/ch-units-vrl-008.html	ios	2026-10-07	wall	wave 52 lane L8	docs/BACKLOG.md:2235	unfixable as scored: the reference expects 63 px where the spec and Chromium give 120
css/css-writing-modes/ch-units-vrl-008.html	android	2026-10-07	wall	wave 52 lane L8	docs/BACKLOG.md:2235	unfixable as scored: the reference expects 63 px where the spec and Chromium give 120
css/css-images/css-image-fallbacks-and-annotations005.html	web	2026-08-30	wall	wave 48 lane unknown	docs/BACKLOG.md:2966	unpassable as scored: it shares a reference whose words belong to another test
css/css-images/css-image-fallbacks-and-annotations005.html	ios	2026-08-30	wall	wave 48 lane unknown	docs/BACKLOG.md:2966	unpassable as scored: it shares a reference whose words belong to another test
css/css-images/css-image-fallbacks-and-annotations005.html	android	2026-08-30	wall	wave 48 lane unknown	docs/BACKLOG.md:2966	unpassable as scored: it shares a reference whose words belong to another test
css/css-color/at-color-profile-001.html	web	2026-10-07	wall	wave 52 lane L1	docs/BACKLOG.md:3100	unpassable: it needs an ICC colour profile
css/css-color/at-color-profile-001.html	ios	2026-10-07	wall	wave 52 lane L1	docs/BACKLOG.md:3100	unpassable: it needs an ICC colour profile
css/css-color/at-color-profile-001.html	android	2026-10-07	wall	wave 52 lane L1	docs/BACKLOG.md:3100	unpassable: it needs an ICC colour profile
```

The lane is not named beside the statement for the `005` and `at-color-profile` rows; check before adding. Effect, run on a copy with these rows: exit 0;
`ch-units-vrl` goes from rank 10 (counted 6) to 18 (counted 4). Ranks 1 to 9 do not change.

Not proposed as rows, for the user to decide:
- **Rank 5, all 8 failing cells** (`cssom-negative-setter` iOS, Android; `-pad-` and `-prefix-suffix-` on all three). Obstacle recorded, but
  `BACKLOG:4010` says "decide, then execute or Park". If parked, 8 `wall` rows remove rank 5 (tested on a copy) and `fixup-dynamic...` moves to 21=.
- `flex-gap-decorations-006` iOS (130=): "priced and declined" (`BACKLOG:3392`). A price, not a wall.
- `animation-name-ua-prefix` iOS, Android (rank 18): "no change" was that lane's choice, not a wall.

## 6. Not checked

- Whether any first-20 group can be won. No picture opened, no code read for cause.
- Older plans before wave 50 beyond what is in tracked `.md` files. Session records and pull requests were not searched.

STATUS: COMPLETE
