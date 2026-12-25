# Wave 56 plan

Terms: a *cell* is one test on one platform; it passes at 0.95 or more with no rule against it. A *lane* is one work stream; a *unit* is one fix, landed as one commit so it can be dropped alone.

## 0. Rules every lane follows

- Work only in your own tree and branch `wave56/<lane>` (made by `mktree.sh`). One commit per unit, message `wave56/<Lx> <unit>: <what>`. Never touch the shared tree except your lane folder `tools/titan/results/wave56-<name>/`.
- The brief of record for a unit is the section of `mine-<key>.md` named by the first id. Look at the pictures (our capture beside the reference) before and after.
- No device, simulator or emulator. Browser work only through `webprobe.sh`, builds only through `heavy.sh`.
- Every new test must be shown to fail when its fix is removed. Every file new or edited keeps the house rules: commented lines, no silent fallthrough, files near 200 lines.
- Measure the blast radius: which per-test documents or paths change over the whole corpus, written to `carriers.json` of the lane folder. A passing cell that would get worse means: narrow the gate or drop the unit.
- No scoring rule, threshold, reference or baseline changes. `filter-effects/backdrop-filter-basic-blur` is never a target.
- A unit that does not work out is dropped and written down, not forced.

## 1. Opening run

`wave56-open` against `wave55-final`: 0 gained, 0 lost over 4096 cells after the 2026-12-24 upgrades (web 1243/1372, iOS 1131/1362, Android 1130/1362). Details: `tools/titan/results/wave56-gate/_note.md`.

## 2. Lanes

Class is the target picker's label (`target-picker-class.json`), fixed before building.

| lane | class | chosen from | units | cells predicted to pass (web/iOS/Android) |
|---|---|---|---:|---|
| L1-extract-reads | other | picker ranks 6, 8, 20 | 8 | 15/9/10 |
| L2-shadow-trees | other | backlog queue (shadow DOM) | 1 | 6/6/9 |
| L3-transition-bake | other | picker ranks 3, 11 | 3 | 6/6/6 |
| L4-list-markers | picker | picker ranks 5, 6, 7 | 5 | 5/8/8 |
| L5-bidi-text | other | backlog queue 0(f)/(g) neighbours | 5 | 2/3/3 |
| L6-root-canvas | picker | picker ranks 2, 4 | 3 | 13/5/2 |
| L7-web-small | other | picker rank 13 | 7 | 10/0/0 |
| L8-converter-values | other | mined (singletons) | 7 | 6/6/6 |
| L9-clip-path | other | picker rank 17 | 4 | 3/4/6 |
| L10-transforms | other | picker rank 19 | 8 | 0/9/6 |
| L11-abspos-size | other | picker ranks 10, 24 | 5 | 0/5/6 |
| L12-margin-collapse | other | picker rank 14 | 5 | 0/5/4 |
| L13-roots-floats | other | picker rank 21 | 4 | 1/6/5 |
| L14-tables | other | picker ranks 22, 24 | 4 | 3/5/4 |
| L15-inline-runs | other | picker rank 8, backlog 4(a) | 6 | 0/7/7 |
| L16-vertical | picker | picker ranks 14, 18 | 6 | 4/4/8 |
| L17-multicol | other | picker ranks 1, 22 | 4 | 0/5/4 |
| L18-headings-fonts | picker | backlog 0(f)/(g), picker rank 12 | 3 | 0/6/1 |
| L19-replaced-caret | picker | picker ranks 8, 14 | 3 | 3/5/7 |
| L20-instruments | none | obligations | 2 | 0 (repairs tests; no cell predicted) |

Sum of predictions: 283 (77 web, 104 iOS, 102 Android). This is the sum of the briefs' hopes, not a forecast. Past waves landed between a quarter and a half of such sums and reverted some units; the working expectation is +70 to +140.

### L1 · extract-reads

- **U1-bom**: Strip the UTF-8 byte order mark on html/css reads. Brief: `pseudo-lists-counters#2` (also text-css2#4). Confidence high, effort small.
- **U2-inserted-text**: Deliver script-inserted text nodes in post-load extraction. Brief: `pseudo-lists-counters#4`. Confidence high, effort small.
- **U3-html-text**: Text placed directly under <html> is dropped by the post-load extractor. Brief: `writing-modes#1`. Confidence high, effort small.
- **U4-end-tags**: Stray end tag stops the DOM walk. Brief: `position-anchor-values#2` (also text-css2#5). Confidence high, effort small.
- **U5-meta-head**: meta before html creates a phantom 100x100 box. Brief: `view-transitions#4`. Confidence high, effort small.
- **U6-entities**: Decode the &pound; entity (duplicate of mine-requeued #1). Brief: `pseudo-lists-counters#6` (also requeued#1). Confidence high, effort small.
- **U7-media**: @media blocks never applied by the extractor (and calc() in a media query). Brief: `position-anchor-values#1`. Confidence high, effort small.
- **U8-final-dom**: Final DOM not re-extracted when the test ends without a transition. Brief: `view-transitions#7`. Confidence medium, effort medium.

### L2 · shadow-trees

- **U1-shadow-flatten**: Shadow trees never flattened; shadow styles read as document styles. Brief: `selectors-ui-cascade-contain#9` (also pseudo-lists-counters#5, queue-b#2). Confidence medium, effort large.

### L3 · transition-bake

- **U1-ring-stamp**: Frame-ring colour stamp withheld from two bail classes. Brief: `view-transitions#1`. Confidence high, effort small.
- **U2-ink-overflow**: View-transition bake refuses snapshots whose ink leaves the box. Brief: `view-transitions#5` (also requeued#2). Confidence medium, effort medium.
- **U3-ua-keyframes**: UA view-transition keyframes unknown to the static sampler. Brief: `view-transitions#6`. Confidence medium, effort small.

### L4 · list-markers

- **U1-cssom-setters**: Apply valid CSSOM counter-style setters instead of bailing. Brief: `pseudo-lists-counters#1`. Confidence high, effort small.
- **U2-counter-spans**: Fold counter-only inline spans into the parent text in the bake. Brief: `pseudo-lists-counters#3`. Confidence medium, effort small.
- **U3-marker-none**: Web: stop painting ::marker content none as an 8px box. Brief: `pseudo-lists-counters#7` (also queue-a#1, queue-b#7). Confidence high, effort small.
- **U4-string-markers**: Carry string markers as baked marker text. Brief: `pseudo-lists-counters#8` (also queue-a#2). Confidence medium, effort medium.
- **U5-marker-geometry**: Native marker geometry: symbol width, tabular digits, iOS row height. Brief: `pseudo-lists-counters#9` (also queue-a#5). Confidence medium, effort medium.

### L5 · bidi-text

- **U1-pre-newline**: Bidi bake keeps a source newline inside a white-space:pre run. Brief: `text-css2#2`. Confidence high, effort small.
- **U2-rtl-root**: Inline root with dir=rtl lacks isolation and is aligned to its own direction. Brief: `text-css2#3`. Confidence medium, effort small.
- **U3-inline-margin**: Bidi bake counts the margin of a baked inline box twice. Brief: `text-css2#8`. Confidence high, effort small.
- **U4-nested-span**: Bidi bake gives up on a one-line inline span with nested spans. Brief: `selectors-ui-cascade-contain#3`. Confidence high, effort small.
- **U5-ios-rtl-overlay**: SwiftUI out-of-flow overlay must use physical left under RTL. Brief: `requeued#4`. Confidence high, effort small.

### L6 · root-canvas

- **U1-body-width**: Web composed canvas ignores a declared body width. Brief: `break-multicol#1`. Confidence high, effort small.
- **U2-top-band**: Top 16px frame band of the composed page is not clipped. Brief: `position-anchor-values#4`. Confidence high, effort small.
- **U3-root-box**: Content is not inside the root/body box that has a border. Brief: `position-anchor-values#5` (also writing-modes#4). Confidence medium, effort medium.

### L7 · web-small

- **U1-label**: <label> is rendered as a <div> on web. Brief: `writing-modes#2`. Confidence high, effort small.
- **U2-bdo**: <bdo> loses its bidi override on web. Brief: `writing-modes#8`. Confidence medium, effort small.
- **U3-lang**: Web harness declares lang=en for pages that have no language. Brief: `text-css2#6`. Confidence high, effort small.
- **U4-ratio-auto**: Web: 'auto' dropped from aspect-ratio: auto 10/1. Brief: `tables-display-flex-grid#5` (also queue-a#4, queue-b#8). Confidence high, effort small.
- **U5-currentcolor**: Web: currentColor on inset/outset/ridge/groove borders. Brief: `filter-mask-color-transform#9` (also queue-b#9). Confidence medium, effort small.
- **U6-discard**: Web has no continue:discard for multicol overflow. Brief: `text-css2#14` (also queue-b#11). Confidence medium, effort medium.
- **U8-ruby**: Web: ruby annotation painted at full size. Brief: `text-decor#6`. Confidence low, effort small.

### L8 · converter-values

- **U1-e-notation**: Outside this share: length parser rejects scientific notation. Brief: `break-multicol#15` (also text-css2#1). Confidence high, effort small.
- **U2-limit-chars**: hyphenate-limit-chars with auto tokens dropped. Brief: `text-css2#7`. Confidence high, effort small.
- **U3-border-width**: em border widths become 0 and border-width inherit becomes 3px. Brief: `text-css2#9`. Confidence medium, effort medium.
- **U4-clip-inherit**: background-clip: inherit is lost on all platforms. Brief: `images-backgrounds#2`. Confidence high, effort small.
- **U5-background-hex**: background shorthand starting with a hex colour is swallowed whole. Brief: `images-backgrounds#3` (also images-backgrounds#8). Confidence high, effort small.
- **U6-lch-stops**: LCH gradient stops clipped to sRGB before the polar ramp (natives). Brief: `images-backgrounds#1`. Confidence high, effort small.
- **U7-origin**: No background positioning area (background-origin) on natives. Brief: `images-backgrounds#6`. Confidence medium, effort medium.

### L9 · clip-path

- **U1-path-keyframes**: Interpolate path() keyframes in the static sampler. Brief: `filter-mask-color-transform#1`. Confidence high, effort small.
- **U2-corner-radii**: clip-path closest-corner / farthest-corner radii. Brief: `filter-mask-color-transform#2`. Confidence medium, effort medium.
- **U3-reference-box**: Android: clip reference box uses the clamped node width. Brief: `filter-mask-color-transform#6`. Confidence high, effort small.
- **U4-inset-round**: Multi-value round radii in clip-path inset(). Brief: `filter-mask-color-transform#8`. Confidence medium, effort medium.

### L10 · transforms

- **U1-ios-matrix**: iOS matrix()/matrix3d() ignores transform-origin and drops perspective. Brief: `view-transitions#3`. Confidence high, effort small.
- **U2-ios-labels**: powerless-hue labels on iOS: percent translate dropped and abspos child not centred. Brief: `images-backgrounds#4` (also queue-b#5). Confidence medium, effort medium.
- **U3-android-labels**: powerless-hue labels on Android: percent translate, right inset, list margins. Brief: `images-backgrounds#7`. Confidence medium, effort medium.
- **U4-backface-parent**: Android: accumulate parent 3D rotation in backface culling. Brief: `filter-mask-color-transform#4`. Confidence high, effort small.
- **U5-backface-block**: Android: hidden backface in a 3D context is a containing block. Brief: `filter-mask-color-transform#5`. Confidence medium, effort small.
- **U6-scale-height**: Android: transformed box with only abspos children has the wrong height. Brief: `filter-mask-color-transform#10`. Confidence medium, effort small.
- **U7-ios-filter-order**: iOS: apply the element's filter over its backdrop. Brief: `filter-mask-color-transform#3`. Confidence high, effort small.
- **U8-ios-shadow**: iOS: box-shadow with spread 0 on a transparent box. Brief: `filter-mask-color-transform#7`. Confidence high, effort small.

### L11 · abspos-size

- **U1-ratio**: Natives: abspos box with aspect-ratio is not sized. Brief: `tables-display-flex-grid#1` (also queue-a#3). Confidence medium, effort small.
- **U2-android-floor**: Android: 50px floor on inset-stretched abspos boxes. Brief: `tables-display-flex-grid#3`. Confidence high, effort small.
- **U3-table-insets**: Natives stretch an abspos table with zero insets and auto margins. Brief: `queue-b#4` (also position-anchor-values#6). Confidence high, effort small.
- **U4-button-fill**: Native button fills its stretched abspos box. Brief: `requeued#6` (also position-anchor-values#7). Confidence medium, effort medium.
- **U5-definite-height**: Android clamps a definite height to the parent height. Brief: `view-transitions#9`. Confidence medium, effort small.

### L12 · margin-collapse

- **U1-contain-margins**: Empty child margins stack, and contain does not close margins. Brief: `selectors-ui-cascade-contain#4`. Confidence high, effort small.
- **U2-sibling-p**: p margins dropped when a sibling block has children (bail B11 too broad). Brief: `selectors-ui-cascade-contain#5` (also queue-b#1). Confidence high, effort small.
- **U3-ios-vertical**: iOS vertical container collapses block-end margins as physical bottom margins. Brief: `break-multicol#2`. Confidence high, effort small.
- **U4-ios-auto**: iOS: vertical margin:auto centres an in-flow block. Brief: `tables-display-flex-grid#4`. Confidence high, effort small.
- **U5-android-empty**: Android: trim the space at line start in stacked runs; collapse empty-block margins. Brief: `text-decor#4`. Confidence medium, effort small.

### L13 · roots-floats

- **U1-none-roots**: Natives: display:none roots still push margins into the canvas flow. Brief: `view-transitions#2`. Confidence high, effort small.
- **U2-float-row**: Natives: floated root elements stack instead of packing in a row. Brief: `tables-display-flex-grid#6` (also position-anchor-values#9). Confidence medium, effort small.
- **U3-float-clear**: Float root followed by a clearing descendant in the next root. Brief: `text-css2#10`. Confidence medium, effort medium.
- **U4-flow-root**: display:flow-root: margins, float avoidance, two-keyword value. Brief: `tables-display-flex-grid#10`. Confidence medium, effort medium.

### L14 · tables

- **U1-web-tables**: Web tables lose border-spacing, colspan and an unclosed table. Brief: `tables-display-flex-grid#2` (also queue-b#10). Confidence high, effort small.
- **U2-collapsed**: Natives: collapsed borders do not overlap; iOS lays out <col> boxes. Brief: `tables-display-flex-grid#8`. Confidence medium, effort medium.
- **U3-anonymous**: Natives: no anonymous table around loose rows and cells. Brief: `tables-display-flex-grid#9` (also queue-b#6). Confidence medium, effort medium.
- **U4-hidden-rows**: Android table ignores hidden rows and row backgrounds. Brief: `selectors-ui-cascade-contain#8`. Confidence high, effort small.

### L15 · inline-runs

- **U1-coloured-span**: Coloured inline span fills the full width on natives (T8). Brief: `position-anchor-values#3` (also queue-b#3). Confidence medium, effort small.
- **U2-inert-defaults**: Inline fold refuses spans that carry inert computed defaults. Brief: `selectors-ui-cascade-contain#2`. Confidence high, effort small.
- **U3-row-br**: Compose: fold text and br when an inline span is laid out as a Row. Brief: `pseudo-lists-counters#10`. Confidence medium, effort small.
- **U4-strut**: A line holding only an inline-block has no strut. Brief: `selectors-ui-cascade-contain#10`. Confidence medium, effort medium.
- **U5-flex-text**: Own text in a centred flex container stays at the top (natives). Brief: `images-backgrounds#5`. Confidence high, effort small.
- **U6-column-wrap**: iOS: column-wrap flex measures items at infinite width. Brief: `tables-display-flex-grid#7`. Confidence medium, effort small.

### L16 · vertical

- **U1-grid-start**: Android centres an auto-width grid inside its container. Brief: `writing-modes#3`. Confidence high, effort small.
- **U2-row-mode**: Table row writing-mode, text-orientation and line-height never reach the cell. Brief: `writing-modes#5`. Confidence medium, effort medium.
- **U3-static-side**: Vertical-rl container: box side and static position on natives. Brief: `writing-modes#6` (also requeued#7). Confidence medium, effort medium.
- **U4-android-pad**: Android: drop the leftover 4dp padding on rotated vertical text. Brief: `text-decor#3`. Confidence medium, effort small.
- **U5-ios-rotated**: iOS rotated vertical text, plus the abspos static anchor in vertical blocks. Brief: `text-decor#7`. Confidence low, effort medium.
- **U6-h1-axis**: Extractor bakes the h1 UA margin on the wrong axis in vertical writing modes. Brief: `text-decor#1`. Confidence high, effort small.

### L17 · multicol

- **U1-ios-slices**: iOS does not slice children without a declared height, nor runs of children. Brief: `break-multicol#3`. Confidence medium, effort medium.
- **U2-hyphen-break**: Android does not break a line after a hyphen. Brief: `break-multicol#4`. Confidence medium, effort small.
- **U3-spanner-slices**: Spanner segments place whole children instead of slicing them. Brief: `break-multicol#7`. Confidence medium, effort medium.
- **U4-android-abspos**: Android abspos child of a relative box in a multicol paints nothing. Brief: `break-multicol#5`. Confidence low, effort medium.

### L18 · headings-fonts

- **U1-heading-margin**: Re-land UA heading margin and 2em face, adding line-box growth for sup/sub. Brief: `text-decor#2` (also requeued#3). Confidence medium, effort medium.
- **U2-ios-fonts**: iOS: resolve installed Arial/Times fonts and honour text-underline-offset. Brief: `text-decor#5`. Confidence medium, effort medium.
- **U3-ios-linebox**: iOS rounded normal line box, off for hyphen-less breaks. Brief: `requeued#5` (also text-css2#12). Confidence medium, effort medium.

### L19 · replaced-caret

- **U1-svg-ratio**: SVG with only one intrinsic dimension gets a false aspect ratio on natives. Brief: `selectors-ui-cascade-contain#1`. Confidence high, effort small.
- **U2-caret**: Block caret never painted, and '>' in a quoted meta leaks prose. Brief: `selectors-ui-cascade-contain#6`. Confidence medium, effort medium.
- **U3-size-contain**: Size containment missing on natives. Brief: `selectors-ui-cascade-contain#7`. Confidence medium, effort small.

### L20 · instruments

- **U1-corpus-run**: land the repair of the 12 tests orphaned by the November run prune (local branch `campaign/wave56-corpus-run`).
- **U2-process-docs**: the process edits of `tools/titan/results/shared-toolkit/MIGRATION.md` sections 2 and 3, and the model split (Opus builds, Fable checks, cheaper models for mechanical work).

## 3. Not staffed

Two scoring-instrument findings (D4) and 14 low-confidence or large ones; all stay in `mine-candidates.json` for the backlog.

## 4. Sequence

Build and check lanes; cherry-pick in lane order; full test sweep; add measured carriers and rebuild the plan; device probe of all 29 sections with carriers (`wave56-probe`); drop units by the rules below; closing check of everything (`wave56-final`); picture review of every changed verdict.

## 5. Drop rules

1. A cell that passed at `wave56-open` fails, and the picture is not more correct: the unit goes.
2. A predicted cell falls by 0.002 or more: the unit goes, unless the picture review shows it is more correct.
3. A HIGH-confidence unit none of whose predicted cells passes: the unit goes, unless it is correct and harmless, in which case it stays with the miss recorded.
4. A capture outside the plan's carriers changes: find the unit; keep it only after looking.

## 9. Decisions

| id | conflict | resolution |
|---|---|---|
| D1 | lanes share large files (extract-fixture.mjs, both ComponentRenderers) | each lane works on its own branch wave56/<lane> with one commit per revert unit; the orchestrator cherry-picks the commits in lane order, so git merges separate hunks and a unit can still be reverted alone. land-units.sh (patches against one base) is not used this wave. |
| D2 | the capture carriers of 80+ units cannot all be known before the code exists | the plan pre-registers the predicted cells; after the builders finish, carriers.json adds the measured carriers as non-gating may-move rows and the plan is rebuilt before any probe. Predictions of this first build are never edited. |
| D3 | no geometry probes | every gained, lost and moved cell gets a picture review by a second reader; a pass with a wrong picture is recorded as such. |
| D4 | two findings change the scoring instrument (text-css2#11 second reference, filter-mask-color-transform#11 frame colour) | left out: this wave changes no scoring rule. |
| D5 | the plan tool wants one owner per picture, but 63 pictures can be changed by two or more lanes | the lane with a prediction owns it, else the first lane in order; all sharers are in `shared-carriers.json`, and a moved shared picture is attributed by checking each of them |
| D6 | L6 U2-top-band makes `css-transforms/backface-visibility-hidden-003` web fail (0.9508 to 0.9479) | kept under drop rule 1: the old pass was false, the page top is now cropped where Chrome crops it |

## 10. After the builders

- 20 lanes complete, 96 commits, no unit dropped. L9 and L14 each split one unit in two (`U4b-inline-block-fill`, `U3b-direct-cells`); L16 `U5-ios-rotated` became `U5a-static-anchor` and `U5b-ios-rotation`.
- Measured carriers are in `carriers.json`; the plan was rebuilt with them, the predictions are unchanged.
- `css-view-transitions/animation-name-ua-prefix` on both natives is expected to leave the count: a blank picture of a blank reference is not scored.
- `css-cascade/scope-shadow-sharing` is expected to enter the count on all three platforms (it was not delivered before).

### After the first full device run (`wave56-probe`)

- Read-out: `tools/titan/results/wave56-gate/stage2/wave56-probe/`. 317 cells gained, 1 lost (`backface-visibility-hidden-003` web, accepted as D6). Two readers looked at all 542 changed cells (`review/`): of the 317, 261 are faithful, 45 degenerate, 11 should not count as a pass.
- Rule 1 fired on that one accepted cell. Rule 2 fired on six native cells. `border-conflict-style-107` and `scope-visited` (android, ios) were judged more correct by both readers, so their units stay; the look is recorded in `probe-decisions/restate.json` (the row becomes undirected, its prediction is unchanged). `fragmented-during-transition-skips` (android, ios) was judged "same", which the rule does not excuse, so it was repaired (R4). If the closing run does not show the repair, L1 `U8-final-dom` goes.
- Rule 4 fired once: `block-max-height-004` ios, 4 pixels at a border corner, same score. Looked at and harmless; the trigger is not proven. Added to L6 `U2-top-band`, the likelier of two candidates.
- Six moved pictures were judged worse. Repairs, each checked by a second model, in `tools/titan/results/wave56-repairs/`:
  - R1: text in a 0px-high box is painted on Android; an inside marker stands on the right line (both natives).
  - R2: `writing-mode: initial`; `text-orientation` inherits on both natives; right-to-left lines and lists in vertical boxes.
  - R4: a balanced column run that cannot fit is cut where the column ends (both natives).
  - R3: no change. The gap that closed in `boundary-shaping-009` android was a margin counted twice; the words collide because Android's Arabic font is wider. Accepted.
- Expected falls by score with a better picture: `disclosure-styles` ios (about .670 to .629) and `first-letter-exclude-block-child-marker` (about .84 to .837 on both natives).
- No prediction of the first build was changed and the picker's class file is untouched.
- Second device run (`wave56-probe2`, six sections, code of 1a670f2e): of 864 captures only the ones the repairs name changed; the rest are byte-identical to `wave56-probe`. 3 cells gained (`fragmented-during-transition-skips` android and ios, `text-decoration-inset-orthogonal-block-001` web, all 1.0), none lost. All 19 repaired pictures were opened: each is closer to the reference, including the five that score a little lower (`disclosure-styles` ios, `first-letter-exclude-block-child-marker` ×2, `text-decoration-inset-orthogonal-block-001` ×2). L1 `U8-final-dom` therefore stays. No unit of the wave is dropped.
