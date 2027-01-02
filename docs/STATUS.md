# Project status

One page, honest. This file replaces the retired `docs/reports/` campaign
tree (3,500+ per-round audit reports); the durable conclusions live here,
the full history lives in git history.

## What works

- **Converter** (`converter/`, Gradle `:converter`) — parses CSS
  declarations (JSON envelope in) into the typed IR and emits it as JSON
  (`--to ir`, the only output target today).
- **Three runtime style engines** render that IR live:
  `runtimes/web` (React → DOM/CSS), `runtimes/compose` (Jetpack Compose),
  `runtimes/swiftui` (SwiftUI). Every property ships as a
  Config/Extractor/Applier triplet at the same canonical path on all three.
- **Visual harness** — `./test-all.sh` renders any fixture on all three
  platforms and compares captures with SSIM;
  `BASELINE=1` gates against the committed baseline PNGs in
  `tools/visual/baseline/` — **408** (136 components × 3 platforms).
  History behind that number: this line read 363 until the retro; PR #126
  added 63 control-fixture baselines (426), and the retro deleted the 36
  orphaned `AR_*` captures (12 per platform) whose fixture no longer
  exists. Derive it, don't trust it:
  `git ls-files tools/visual/baseline | grep -c '\.png$'`.
- **Wire contract** — the converter emits IR v2 by default (the flat-list
  slot/placement wire); the JSON is machine-checked against
  `schema/ir-v2.schema.json` (`schema/ir-v1.schema.json` is the deprecated
  legacy contract for the `--emit-ir v1` compat wire) + the normative spec
  in [`schema/spec/`](../schema/spec/); 52 golden fixtures (12 v1 + 40 v2)
  are decoded by conformance tests on all four codebases
  (`node schema/conformance/run.mjs`).

## Coverage — three numbers, all true

| claim | number | source of truth |
|---|---|---|
| Registration coverage — triplet exists + claims the IR type (a string-presence facade; not native rendering) | **575 / 575 per platform** (Android 575 / 575 · iOS 575 / 575 · Web 575 / 575) | `node tools/visual/coverage-audit.mjs` (`registered:`) → `tools/visual/COVERAGE.md` |
| Real-applier floor — a dedicated `<Name>Applier` file exists (under-counts grouped appliers) | **Android 16 / 575 · iOS 70 / 575 · Web 517 / 575** | `coverage-audit.mjs` (`real:` line) |
| Verified rendering coverage — SSIM ≥ 0.95, every variant, every platform pair | **91 / 550 (~17%)** | converged audit campaign, round 40 (below) |

"Registered" is only a string-presence facade — a triplet exists and
claims the IR type; it does NOT mean a dedicated applier renders the
property natively. The stricter real-applier floor counts a dedicated
`<Name>Applier.<ext>` file per property; it under-counts grouped appliers
(one file — e.g. Compose `LayoutApplier.kt`, iOS `FlexboxApplier.swift`,
web `PaddingApplier.ts` — renders many properties but its basename
matches at most one IR name, so the raw dedicated-applier file counts
Android 45 · iOS 94 · Web 522 sit above the per-property floor). Some
registered appliers are intentional no-op + TODO where no mobile analogue
exists (speech/, regions/, print/, …).

### The verified-coverage headline (audit campaign, converged round 40)

A 70-round auditor-driven campaign drove the per-property tracker from a
dishonest "548/548 passing" (~85% degenerate fixtures — empty boxes
matching empty boxes) to a substantively honest classification:

| | Start (round 0) | Converged (round 40) |
|---|---|---|
| Total rows | 548 | 550 |
| Passing | 548 (100%) | **91 (16.5%)** |
| Blocked-platform | 0 | 419 |
| Failing | 0 | 3 |
| Exhausted | 0 | 37 |
| **Honest meaningful coverage** | **unstated** | **~91/550 (~17%)** |

- **Passing (91)** — SSIM ≥ 0.95 on every value variant on every
  platform pair against committed baselines.
- **Blocked-platform (419)** — cannot manifest in static-mobile
  fixtures: needs animation state, scroll context, real tables/lists,
  aural rendering, paged media, cursor/input state, etc. Each row
  carried a root-cause note.
- **Exhausted (37)** — no meaningful visual test exists.
- **Failing (3)** — known real cross-platform divergences. (The example
  this bullet used to give — Android `Modifier.scale()` clipping to parent
  bounds at scale ≥ 1.5 — was refuted by fresh device pixels in wave 6,
  see below; a divergence that IS still open is Android clipping a
  transformed child's paint to its layout slot, ledgered in
  `fixtures/combinations/nested-transforms.json` and tracked as
  BACKLOG queue #6(b).)

The 91 / 419 / 37 / 3 split is the **round-40 record**: the per-property
tracker that produced it was retired at round 40 and the counts have not
been re-derived since, so read them as a dated classification, not a
live gauge (retro finding A2#14).

The campaign also produced 31 gold-standard fixture rewrites and 4 real
renderer fixes (iOS mask-image:none short-circuit, Android
gradient-brush size, iOS FilterApplier .thinMaterial removal, a
test-all.sh octal-arithmetic crash).

## Testing-tier record

Where each testing axis landed when the campaign closed. Tiers whose
bespoke drivers were retired in the repo prune keep their last verified
result here as the historical record.

| # | axis | status |
|---|---|---|
| 1 | Variant depth (every parser branch) | partial — the 91/419/37/3 classification above |
| 2 | Category-pair combos (33×33) | partial — 526/561 cells passed, but ~99 used no-op defaults (shallow); needs combo-fixture redesign |
| 3 | Realistic components | partial — 8/15 passing; 6 share an Android flex+text+border-radius root cause, 1 iOS font-metrics |
| 4 | Keyframe snapshots (t=0/50/100%) | partial — 14/15 passing; scale keyframe blocked on the Android clip-to-parent gap |
| 5 | Interaction states (:hover/:focus/:active) | web slice done — 90/90 captures via `tools/visual/interaction-states.mjs`; captures browser-default state changes only (at round 40 the IR had no pseudo-class support); iOS/Android harnesses were stubs — **round-40 record, since superseded**: the v2 wire carries `selectors` buckets (`schema/spec/06-dynamic-styling.md`) and all three harnesses implement `forceState` (`docs/DYNAMIC_CAPTURE.md` §1) |
| 6 | Layout under constraint changes | complete (5/5) |
| 7 | Parser fuzz (malformed CSS never panics) | complete (15/15) |
| 8 | SSIM history tracking | retired — history tool pruned; BASELINE=1 regression gating supersedes it |
| 9 | Real-page conversion | retired — best result: twitter 73%, tailwind 41% (0 deep failures, mean SSIM 0.952); adapter + scraped CSS dumps pruned |
| 10 | Performance benchmarks | retired — web capture batching fix landed (test-all.sh keeps it); bench driver pruned |
| 11 | Accessibility (WCAG 2.1 AA) | web color-contrast slice done — 15/15 fixtures scored via `tools/visual/a11y-audit.mjs`, 2 real AA contrast failures found; 7 other criteria blocked on missing IR semantics (at round 40: no IRRole/IRAriaLabel/IRAlt) — **round-40 record, partly superseded**: `meta.role` exists since wave 7 (only `body-root` is emitted) and the wave-20 `meta.attrs` allowlist carries `alt`; aria-label is still absent |
| 12 | OS-version snapshot matrix | retired — last result: 109/109 fixtures byte-identical across iOS 26.0 ↔ 26.2; driver pruned |

Still-live harnesses: `tools/visual/smoke.sh` (unit tests + Tier 5 +
Tier 11 + BASELINE=1 + baseline classifier), `tools/titan/` (WPT-corpus
pipeline), and the full `./test-all.sh` visual pipeline.

### WPT fidelity — composed 3-platform corpus

The `tools/titan/` pipeline diffs each WPT test rendered on all three
runtimes against the **same** upstream Chromium browser-ref (composed
per-test capture, SSIM). Two committed, hand-pinned snapshots (the run
dirs + WPT corpus are gitignored):

- `tools/titan/results/smoke-latest.json` — 33-test gated smoke: web 0.935
  (16/33 ≥ 0.95), iOS 0.916 (13/33), Android 0.918 (14/33).
- `tools/titan/results/corpus-v1.json` — first real **multi-section**
  corpus (7 sections × 12 bucket-A tests = 84, via `section-runner.sh
  --all-platforms`): web 0.915 (40/82 ≥ 0.95), iOS 0.895 (29/82), Android
  0.892 (28/75). `corpus-v2.json` re-measures the same corpus after
  applier-campaign waves 1–3: web/iOS byte-identical (the sampled tests
  don't exercise the fixed properties — and capture determinism holds to
  4 decimals), Android 0.898 (32/81, +4 passing and +6 measurable via the
  feeder cascade-recovery). The applier campaign's own axis is tracked in
  `tools/visual/reverify-wave{0,4}.json`: deep divergences 33 → 21,
  16 properties improved / 0 lost (BackgroundRepeat +0.29, Position
  +0.28, MaskImage +0.19, border-image family resurrected). Wave 5
  (`tools/visual/wave5-solo-gate.json`) mined the deep-19 typography set
  and found a bug farm behind the "font wall": ~20 real renderer bugs
  fixed across the three platforms (Compose skipped text-transform on
  real text and rendered word-spacing as letter-spacing; iOS never
  rendered word-spacing, dropped line-through to an underscore-token
  miss, used push-out line breaking against Chromium/Compose's greedy
  breaks, and rounded font weights down at 600/800; both natives dropped
  em/rem spacing and currentColor; even the web reference dropped em/rem/%
  font-size and the slice-`fill` keyword). Both natives now OWN their
  decoration lines at Chromium-measured 2px geometry. Solo device mins
  moved: word-spacing 0.763→0.868, text-decoration 0.763→0.864 (Triple
  0.737→0.893), font-weight 0.785→0.870, font-size 0.786→0.860 (9/17
  variants now ≥0.95 on every pair; em/rem fixed outright), slice-fill
  0.866→0.986. What remains on these fixtures is the measured Android-web
  ~0.87 rasterization wall (edgeSsim 1.0, identical glyph extents — AA
  and stem-weight divergence only, content-dependent). Honest holes it surfaced: `css-break` background-images
  don't render in fragmentation contexts (SSIM 0.16–0.38), `css-flexbox`
  mobile hits 0/12 ≥ 0.95, and one `css-transforms` fixture
  (`3d-rendering-context-and-z-ordering-003`) wedges the Android composed
  capture. (That last one made `css-transforms` Android read 5/12 in this
  snapshot: the wedge cascade-timed-out the 6 fixtures queued behind it —
  since fixed by restart-on-timeout recovery in the native feeders, so a
  re-feed now yields 11/12.) Full 10,944-test bucket-A remains the
  long-horizon target; this is a stratified sample. Wave 6
  (`tools/visual/reverify-wave5.json` + `wave6-solo-gate.json`) re-measured
  the full 94-set (bands 72/3/19 → 73/5/16), then broke four walls: CSS2
  §8.3.1 margin-collapse emulated in both natives' block paths under a
  unified cross-native-pinned gate contract (margin-trim 0.832 → **1.0000
  flat** vs Chromium); much of the "Android glyph wall" fell — the drift
  was hinting-quantized glyph advances (Compose `TextMotion.Static`), not
  antialiasing, and fractional advances lift typography to 0.96–0.99
  (initial-letter 0.911→0.9907, font-style 0.822→0.964 incl. new
  oblique-angle support + a converter grad/rad suffix-order fix); iOS
  gained a real background-blend-mode compositor (0.934→0.983+); and the
  z-ordering-003 Android composed-capture wedge is FIXED — a negative
  multicol column width (css-multicol §3.4 used-value clamp; the fixture
  now captures in ~1s). The stale Scale "failing" record was refuted with
  fresh device pixels (0.994+). Wave-7 residue: iOS line-height
  rem/unitless (0.876/0.907), TextAlign_Center 0.937 iOS-Android. Wave 7
  (`tools/visual/wave7-gate.json` + `tools/titan/results/corpus-v3.json`)
  measured the TextMotion harvest — 13 of 18 typography rows moved to
  hold ≥0.95 (LetterSpacing/WordSpacing +0.105, TextDecorationLine
  +0.102, FontWeight +0.101, LineSnap +0.099, …) — and closed
  line-height: a THIRD wire generation (nested length, no top-level px)
  was silently dropped (iOS: all lengths; Compose: nested plain-px);
  unwrapped with em resolving against the element's OWN font size
  (css-values-4 §6.1), plus a cross-native (L−natural)/2 placement
  compensation for sub-natural line-heights — 0.876 → **0.9927 flat**
  across all nine variants. corpus-v3: **Android measured 82/82 for the
  first time** (z-ordering-003 on the board; css-transforms Android
  0.973, 10/12). Remaining below-bar typography: FontFamily_Cursive
  0.819 (blocked — platform cursive stacks), FontSize keyword-fractional
  0.864 (wall — identical extents), TextOrientation_Upright 0.869
  (capability tier), TextAlign_Center 0.937 (run-width divergence under
  centering — wave-8 queue). Wave 8 (`tools/visual/wave8-gate.json`)
  repaired the WPT harness itself: `extract-fixture.mjs` gained the child
  combinator (seven flexbox fixtures had shipped styleless placeholder
  children) and inlines WPT support/ rasters as percent-encoded data URIs
  (three css-break tests had 404ed on every platform — web now paints the
  ref's ink volume, exposing the true fragmentainer-background gap
  beneath); the converter preserves url() payload case in four parsers
  (base64 data URIs survive byte-exact); TextAlign_Center closed 0.937 →
  **0.9857** by modeling Android's DRAW-path even-truncation (the report
  API uses a different formula — the wave-7 probe read the wrong oracle);
  iOS positioned descendants now paint above their ancestor's border
  (CSS2 Appendix E) via a StyleBuilder box-decoration/group-effects
  split, byte-identical for plain renders; fallback-justify-content
  passes on all three platforms (web 0.724 → 0.983). Wave-9 seam:
  percentage Width/Height (px:null wire) dropped on abspos children by
  every runtime including web; native tiled-url() backgrounds;
  fragmentainer background geometry. Wave 9 (`tools/visual/wave9-gate.json`)
  then overturned half its own premise: the abspos overlay WAS painting
  on web and Android — the flat 0.899 was **SSIM color-blindness** (a
  full red→green repaint moves SSIM by 0.0001; labDeltaE/histogramKL
  carry the color signal). The real bugs: iOS percent *heights* were
  unconditionally skipped (a containingBlockHeight channel now exists,
  gated on a definite basis; the % basis moved to the css-position-3
  padding box); a wave-8 interaction bug made Compose percent sizing a
  no-op under the unbounded abspos measure (pre-resolved against the
  containing block — regression prevented before reaching devices);
  Android url() backgrounds were a silent no-op with a dead zero-call
  renderer (now tiled through the shared decode + BackgroundTileMath);
  the BackgroundPosition *shorthand* wire was consumed by no runtime
  including web (all three extractors now parse it); and iOS gained a
  multicol-aware WPT auto-width fill. Operational discovery: pool
  feeders run --skip-install against the provisioned app — every native
  section capture since provisioning used a stale binary; reprovision
  before section runs that must reflect renderer changes. Wave 10
  (`tools/titan/results/corpus-v4.json`) shipped the WHITE-CANVAS
  boundary: WPT captures now render on a white canvas on all four
  surfaces (refs cache under a /white segment; v4 is NOT comparable to
  v1–v3), a color-aware reftest signal (colorComposite + colorDivergent
  — raw SSIM moved 0.0001 on a full red→green repaint), native multicol
  child fragmentation (css-break-3 §4 clip+translate, shared S-table
  pinned identically on both natives), the abspos safe-alignment
  fallback on both natives, and the composed-mode maxWidth clamp fix
  that was the real web fragmentainer mechanism. corpus-v4: web mean
  0.9593 (61/78 ≥ 0.95, **css-break web 12/12**), Android 46 passing
  (was 33), iOS 36 (was 29); score-exclusions are delivery gaps only. Wave 11 (`tools/titan/results/corpus-v4-1.json`) completed the
  typographic contract: default prose ink flipped to spec BLACK (v4.0's
  default-ink text tests matched *vacuously* — neither side showed the
  text), the ref pins the harness Inter stack (with a fonts.ready await
  — the un-awaited load raced the screenshot and collapsed the first
  run), and line-height:1.25 is pinned on all four surfaces (proven
  ref-vs-web SSIM 1.0000 on the calibration test). Plus: CSS comments
  are token separators in the extractor (hsla comment variants), leading
  anonymous body text becomes a component, WPT-mode content-box default
  and the css-grid-1 §9 abspos partition on both natives, and the
  multicol fragmentation gate now fires in the real tree. corpus-v4.1 —
  the first fully-real snapshot: css-color web 11/iOS 11/Android 10 of
  11 (means 0.986–0.996), **iOS total 36 → 56 passing**, css-transforms
  iOS 12/12, css-grid Android 4 → 8. Widest remaining native gap:
  Android 16px prose rhythm (css-flexbox Android 1/12) — the wave-12
  seam. Wave 12 (`tools/titan/results/corpus-v4-2.json`) refuted that
  seam with sub-pixel measurement (Android 16px advances match the ref
  to ≤0.27px — TextMotion holds) and found the real bugs: the ONE
  surface the ink flip missed (the web composed canvas — inheriting
  prose was invisible), Android RTL relative-position mirroring (CSS
  insets are physical; the named applier had zero live callers — the
  legacy chain was fixed), Android explicit-width clamping, the iOS
  containing-block box-sizing axis (fragmentainer sliced at 118 not
  120; the abspos child 70×80 not 100×100), WritingMode never inherited
  (the vertical bail could not fire), and the extractor's inline-run
  fragmentation (`<strong>` runs became block components — now merged
  into parent `_text`, marked lossy). corpus-v4.2: **web 0.9787 mean,
  71/78 — css-grid 1.000/12 perfect, css-break 0.999/12**; Android
  46 → 58; iOS 56 → 59. Remaining: the css-ui form-control wall, the
  native float-layout wall, vertical writing modes, and the
  out-of-contract multi-child multicol family — all classified. Wave 13
  (`tools/visual/reverify-wave12.json`) re-measured the full 94-set:
  **90/94 properties hold ≥ 0.95** (wave-5: 73; wave-0: 11), zero
  regressions — the property axis is essentially complete within
  current capability tiers; the 4 remaining rows are all named walls
  (SVG-source blocked variant, cursive stacks, keyword-fractional
  sizes, vertical text). iOS gained Android-parity greedy multi-child
  multicol distribution (the shared loop extracted pure and pinned
  identically on both platforms). Metrology follow-ups queued from the
  residue audit: the browser-ref semanticPresence pass-gate (blank
  captures can currently "pass" against tiny-widget refs — a
  corpus-version decision), the static @keyframes t-sampler for
  negative-delay animation tests, and delivery-aware score-exclusions
  (three css-backgrounds exclusions are stale post-inliner). Wave 14
  (`tools/titan/results/corpus-v4-3.json`) shipped all three as the
  HONEST-SCORING boundary: the semanticPresence pass gate (calibrated on
  246 pairs with 3× margins — the vacuous passes flip; css-ui honestly
  reads 3/10, matching the audit prediction), delivery-aware exclusions
  (denominator restored), the static @keyframes t-sampler (negative-delay
  animation tests bake their sampled values and score real), the
  nativeParity metric, and a bonus fix (composed-mode cross-platform
  pairs were silently null). Two new sections joined: **css-text lands
  at a uniform 8/12 on all three platforms** — the typographic contract
  holding on virgin tests — and css-position (~0.91, 4–5/12) is the
  next mineable seam. Honest totals: **web 84/106 · iOS 71 · Android
  68** (not comparable to raw-SSIM v4.2 counts). Wave 15
  (`tools/titan/results/corpus-v4-4.json`) extended the boundary with
  the extraction-wall exclusion (script execution has no delivery
  record by construction — css-position honestly reads as an EMPTY
  eligible set; the widened top-layer rule catches popover/dialog
  APIs), decoded character references and the `dir` attribute in the
  extractor (bidi tests carried literal `&#9;` strings), made text
  collapse white-space-aware, and fixed the native composed-canvas
  alpha bug (a sampled `rgba(0,0,0,0)` body painted VERBATIM — iOS
  scored 0.000; both natives now composite over the white canvas):
  css-backgrounds natives recovered to 0.970 means (Android 9, iOS 10
  of 12). Queued: the Android window-bound composed capture
  (scroll-and-stitch), body-root height sibling-stacking, the
  non-Latin shaping wall. Wave 16 (`tools/titan/results/corpus-v4-5.json`)
  built the strategic capability: **post-load state extraction** — the
  pipeline loads the test page in Chromium under the exact ref canvas
  contract, snapshots a 34-property computed set per element, and bakes
  the post-script state into the fixture (honest bails for
  timers/scroll/structural mutation; top-layer declined). Proven on
  device: css-position went from an empty eligible set to **6 scored
  tests, web 6/6 passing** (three at a perfect 1.000) — script
  mutations land as typed IR and render correctly; the natives' 3/6 at
  ~0.95 gives the next wave newly-visible real targets. The Android
  composed capture is no longer window-bound (offscreen full-height
  route; the 5132px tall-doc test captures fully — css-backgrounds
  Android 10/12). Wave 17 (`tools/titan/results/corpus-v4-6.json`)
  landed the out-of-flow contract on the natives: both runtimes had
  positioned `fixed` elements *parent*-relatively (Compose's viewport
  wrapper was dead code; iOS merged fixed into absolute) and anchored
  `absolute` at flow-slot + offset. The canvas-root hoist implements
  css-position-3 identically on both — fixed always hoists to the
  unpadded canvas origin, out-of-flow boxes reserve no flow space —
  gated so the 327 dark-stage corpus is structurally untouched.
  **css-position: 6/6 on all three platforms** (natives at three
  perfect 1.000s), the first section in campaign history where every
  platform passes every scored test — on post-load-extracted dynamic
  tests. Wave 18 (`tools/titan/results/corpus-v4-7.json`) broadened the
  corpus to **12 sections**: css-sizing, css-display and css-overflow
  first-captured under the mature instrument — and web passed **all 35
  scored new-section tests on first capture** (css-sizing a perfect
  1.000 mean). The native residue diagnosed to six mechanisms, fixed in
  one round: the wave-17 hoist made inset-aware (no-inset absolute
  renders at its static position, css-position-3 §3.1, with css-position
  6/6 regression-guarded), abspos inset-stretch sizing with aspect-ratio
  inline-priority, percent-padding basis (real containing block;
  indefinite → 0), the `ch` unit resolved from font metrics (Android had
  collapsed ch to width 0 — an entirely blank canvas), axis-selective
  overflow clip, and real `display:contents` unboxing (children spliced
  into grid/flex item collection) plus the iOS `all:initial`
  sole-override port. Cross-native skeptic probes (a 247-component
  classifier diff; a 22-expression calc table run through both real
  evaluators) caught four more divergences pre-gate — iOS gained a
  line-for-line port of Compose's calc evaluator, last-write-wins
  logical-overflow resolution, and outline-outside-own-clip ordering.
  The wave-15 body-root defect fixed by child-slotting (an
  explicit-height body nests its children in the IR instead of
  sibling-stacking them below a 4000px block); its css-backgrounds
  target flipped to pass on Android, web at 1.000. **css-sizing: 12/12
  on all three platforms** — the second-ever perfect section (from
  Android 6/12, iOS 8/12 at first capture); css-display web+iOS 12/12;
  zero regressions across all 12 sections; 327-net clean. Corpus
  totals: web 119/134, iOS 107/134, Android 103/134. Wave 19
  (`tools/titan/results/corpus-v4-8.json`) extended the static-position
  rule to flex and grid formatting contexts — **css-flexbox and
  css-display now 12/12 on all three platforms**, joining css-position
  and css-sizing at four perfect sections. Landed (byte-parallel twins
  on both natives): the full flex static-position resolver (one
  axis-mapping table over flex-direction × writing-mode × direction,
  main axis via justify-content-as-sole-item, cross via align-self);
  grid content-distribution offsets (justify-content on tracks + rtl —
  the skeptic caught a SwiftUI double-RTL-flip, fixed by solving in
  logical space); a narrow float row-packing contract (CSS2.1 §9.5) on
  all three engines, including the web engine's own br/clear
  segmentation bug (justify-self-001 recovered on every platform);
  border/outline `currentColor` resolving to WPT black ink — css-break
  background-image-000 hit a literal 1.000 on both natives; the harness
  root-stack margin fold collapsing through zero-flow-space out-of-flow
  roots (§8.3.1); post-load extraction engagement for style-mutation
  tests; and the iOS line-clamp chain (unread `count` wire key + an
  inner `.lineLimit(nil)` clobbering the cap — block-ellipsis-001
  converged onto Android at 0.925/0.924, a shared wrap-point metric
  residual). Zero regressions, 327-net clean. Corpus totals: **web
  120/134, iOS 115/134, Android 114/134**. Named walls this wave:
  vertical-writing-mode multicol layout transposition (css-break
  background-image-001/002) and Compose ancestor-3D matrix propagation
  (backface-visibility). Wave 20 (`tools/titan/results/corpus-v4-9.json`)
  attacked the css-ui widget wall and gave the instrument its second
  strategic capability: **post-load STRUCTURE extraction** — when a
  script mutates DOM structure, the settled live DOM is serialized and
  re-fed through the same extraction pipeline, so created nodes become
  first-class components (css-position grew to **7/7 on all three
  platforms**). Widget identity now flows end-to-end: the extractor
  emits `meta.attrs` (10-key allowlist, XHTML-namespace-gated) through a
  converter passthrough + v2 schema extension; the web harness renders
  REAL form controls in WPT mode (pixel-identical to the ref's Chromium
  by construction); both natives gained UAWidgets replica modules
  (shared Chromium-lookalike geometry tables), inline-atom row flow, and
  right-float run packing — **css-grid 12/12 on all three platforms**,
  the fifth perfect section. accent-color-visited, the non-widget test,
  and the createElementNS namespace test all pass everywhere. Residual:
  the five appearance-alias tests (one shared ref) sit at web 0.827 /
  natives ~0.876 — the natives now beat web there, and since web paints
  real Chromium widgets with ref-matching rows, the divergence points at
  a ref-vs-harness capture contract difference (form-control theming),
  queued. Zero regressions; 327-net clean. Corpus totals: **web
  124/136, iOS 121/136, Android 119/136**.
  Wave 21 (`tools/titan/results/corpus-v4-10.json`) broadened the corpus
  to **15 sections** (css-images, css-multicol, css-text-decor) and
  self-corrected the instrument twice more. The capture-contract
  diagnosis found the harness's own universal CSS reset stripping UA
  form-control padding — one `revert` rule took **all five
  appearance-alias tests to exactly 1.000 on web**. Extraction fixes: a
  silent head-unwrap catastrophe (all body content destroyed for
  `<head>`-no-`<body>` docs, marked lossy:false), bare-`<br>` phantom
  boxes replaced by a line-context rule, dropped body-level text,
  `sibling-index()` baked at extract time, reorder honesty flags. The
  gradient parser family was overhauled (double-position stops, length
  centers, interpolation-method peel, mask degraded-twin deleted) and
  the web engine had **never applied any gradient center** (a
  `pos`-vs-`position` field mismatch, corpus-wide). `cross-fade()`
  implemented end-to-end on all three engines with premultiplied math.
  Native text-decoration style/thickness painting (Blink-matched dotted
  rhythm), multicol spanner semantics + intrinsic sizing, the Android
  nested-multicol wedge (a snapshot write during measure), and a
  headless composed-page paint divergence worked around via isolated
  re-capture. **Honest-frame SSIM** replaced union-frame scoring (white
  padding had inflated wrong renders above honest ones — zero pass
  flips). Bucketer: 295 mismatch-only reftests moved to C, 71 .sub.html
  tagged requires-wpt-server. Result: css-flexbox/grid/display/sizing/
  position all perfect on all three platforms, css-multicol web+iOS
  12/12, css-images 12/11/11, zero pass-regressions, 327-net clean.
  Corpus totals: **web 163/174, iOS 148/174, Android 146/174**.
  Wave 22 (`tools/titan/results/corpus-v4-11.json`): **css-ui 12/12 on
  all three platforms** — the sixth perfect section, from 2/9 when the
  widget wall was first hit — and **css-multicol joins at 12/12** (the
  seventh). The native widget band was precision-diffed against the
  pixel-exact web oracle: UA-metric label fonts, the range atom's
  missing Blink UA margin, ref-probed ink constants, `:not()` selector
  support in the extractor (menulist-button web 0.554→1.000), and
  intrinsic-widget empty bags — every alias test now 0.994/0.995 on the
  natives. Compose's bottom/right inset anchoring bug fixed
  (`bottom:0;right:0` resolved to the top-left corner). The decorations
  seam landed end-to-end (extractor → converter meta hop → schema →
  native decoders → per-line-color painters → web nested spans), with
  the full 148-name CSS color table now shared by both natives —
  including CSS-correct gray/darkgray/lightgray (Compose had mapped
  them to its built-in constants). The `font:` shorthand emits its
  line-height reset; em margins statically resolve; 52 fixture stem
  collisions disambiguated; post-load extraction folds
  collapsed-wrapper records. Zero pass-regressions; 327-net clean.
  Corpus totals: **web 165/174, Android 156/174, iOS 155/174**.
  Wave 23 (`tools/titan/results/corpus-v4-12.json`) broke the bidi wall
  with the instrument's third bake: Chromium's own visual text geometry
  (per-character client rects grouped into level runs by geometric
  adjacency — never a UAX#9 reimplementation) re-expressed as ordinary
  absolutely-positioned single-level text components every engine
  renders without new machinery. bidi-tab-001 passes on all three
  platforms; bidi-lines-001 web 1.000/iOS 0.993; the native residual
  (~0.93) is now isolated to pure Hebrew glyph ink — the standing
  non-Latin shaping wall. The bake's ink-band verifier independently
  caught Chromium diverging from css-text-3's neutral-paragraph rule.
  The iOS decoration insets cleared exactly as the skeptic's calibrated
  proxy predicted (a line-box cap identity, not the overlay). Three new
  sections joined: **css-masking and css-lists both 10/12 on every
  platform at first capture**; css-gaps exposes the unimplemented
  css-gaps-1 gap-decoration spec on all three engines (the queued
  feature brief). 18 sections, 210 scored tests; zero pass-regressions;
  327-net clean. Corpus totals: **web 190/210, iOS 186/210, Android
  180/210**.
  Wave 24 (`tools/titan/results/corpus-v4-13.json`) landed the
  css-gaps-1 **gap-decorations feature** end-to-end: eight new IR
  properties (the row-rule family, breaks, insets, rule-overlap — the
  catalogue grew 550 → 558), parsers whose skeptic caught
  thin/medium/thick being claimed as named *colors* in both rule
  shorthands, web pass-through emission (capture Chromium implements
  css-gaps natively), and pure segment-geometry painters on both
  natives (the SwiftUI lane's cross-line merge model was refuted by a
  Chrome probe and rewritten to the one-run-per-line truth).
  flex-gap-decorations-002 passes on all three; on-device geometry
  calibration is the named residual. The ref cache key now folds in the
  browser version (grandfathered-claim migration). Canvas-pad
  resolvers on all three composed canvases: clip-path-circle-007 web
  1.000 / iOS 0.995 / Android 0.952 all pass; filter-effects web 5 →
  8/11. Placeholder container guard + list-style bake:
  change-list-style-position web 0.994. Native markers read the
  child's own list-style; Compose's list-form font resolver walks the
  list. Two new sections at first capture: filter-effects
  (backdrop-filter — natives 1/11, the named native feature gap) and
  css-values (the attr() family, the queued bake). 20 sections, 233
  scored; 327-net clean. The wave claimed zero pass-regressions, but the
  snapshot's own section counts show css-gaps iOS 6/12 → 4/12 (−2 vs
  v4.12) — at least two established cells lost; the run dir is gone, so
  they cannot be named (retro finding A1#1). Corpus totals: **web
  207/233, iOS 192/233, Android 188/233**.
  Wave 25 (`tools/titan/results/corpus-v5-0.json`) is the **image-pad
  boundary** — the most consequential instrument correction since the
  white canvas. The ref contract itself was broken: `:where(body)
  {padding:16px}` cannot move `position:absolute` overlays in ref pages,
  so any ref using abs-positioned expected-result bars was internally
  misaligned by (−16,−16) — painting *correctly* was penalized (92–100%
  of every css-gaps mismatch). Refs now render unpadded at 358×568 and
  the 16px frame is added in image space; the out-of-flow contract
  migrated on all three platforms (css-position 7/7 held); both bake
  paths share one injection factory with the ref pipeline. Scoring
  gained the colorDivergent+ΔE≥2.3 hard fail and the coverage-ratio
  gate — 57 predicted dishonest passes flipped, zero true passes lost.
  With the fixed ref, the wave-24 gap painters were vindicated:
  **css-gaps web 12/12, natives 11/12** (from 2–6/12), alongside three
  general flex fixes (wrapping main-axis gap, shrink-0 overflow,
  cross-axis stretch). The **attr() bake** (the fourth) took css-values
  to 11/12 everywhere. UA block margins extended to block descendants.
  Corpus totals under the strictest contract yet: **web 202/233, iOS
  188/233, Android 183/233** — down ~5 per platform in exchange for
  honesty. Six sections perfect on all three platforms; 327-net clean.
  Wave 26 (`tools/titan/results/corpus-v5-1.json`) landed
  **backdrop-filter** on both natives — a two-pass controlled-canvas
  model (pass A renders the composed canvas with backdrop elements'
  paint suppressed; pass B samples, filters, clips to the border box,
  and paints under the element) with a skeptic-arbitrated unified
  contract (one blur edge model, all-or-nothing chains, foreground
  filters outside the backplate, element opacity attenuating it). iOS
  validates the model (basic 0.966, box-shadow 0.978, opacity twins
  0.999 — 3/11 → 5/11); web's inter-inline-block whitespace fix took
  clip-rect-2 to exactly 1.000; Android's backplate paints but carries
  an accuracy gap (0.881 vs iOS 0.966) — the named follow-up — and one
  per-section −1 this paragraph omitted until the retro: filter-effects
  Android 3→2/11 (the `_note` declares it as the backdrop trade, "Android
  3/11 to 2/11"; S6's per-section scan of v5-0 → v5-1 re-derived it on
  2026-09-05; the wave-26 run dir is gone, so the lost cell cannot be
  named). And the
  headline: after a full worktree recycle, ref-cache rebuild, and
  emulator-pool swap, **18 of 20 sections byte-matched the v5.0
  snapshot** — the instrument's determinism is now measured, not
  asserted. Totals: **web 203/233, iOS 190/233, Android 182/233**;
  327-net clean.
  Wave 27 (`tools/titan/results/corpus-v5-2.json`) grew the corpus to
  **22 sections** and landed **the fifth bake**. css-contain: web
  3→11/12 via the canvas containment gate (a contained body leaves the
  background-propagation path), the body-root pseudo-element leak fix
  (~32 corpus files), and the non-animatable keyframe set.
  css-counter-styles: web 4→11/12 via counter-style-bake.mjs (the §6
  predefined table + five systems + `ol@start`; the skeptic killed
  `<ol reversed>` baking forward, negative-ordinal empty markers, and
  shorthand silent-decimal). css-lists web 12/12 — a new perfect web
  section. The Android backdrop gap was **one term**: the backdrop
  draw node sat outer of `absoluteOffset`, sampling a pixel-perfect
  filter of the wrong rectangle (both alternate suspects disproven
  with device evidence) — filter-effects Android 2→4/11. Five more
  Dependabot PRs merged through the CI gate. Totals: **web 226/257,
  iOS 202/257, Android 194/257**; 327-net clean.
  Wave 28 (`tools/titan/results/corpus-v5-3.json`) resolved the
  contain-dir known-divergent passes on the natives (**css-contain
  7→11/12 on both** — the body-root `::before` box now places per
  inline-start semantics under rtl), fixed the inside-marker model
  (css-lists-3 §3.5: the marker is the item's first inline box, not a
  displacing sibling — plus Compose's alignByBaseline extent bug),
  landed Compose nested end-inset anchoring (two skeptic-caught
  regressions fixed pre-gate), and merged the spun-off shadow-offset
  session's PR (filter-effects Android 4→5/11). Two new sections at
  first capture: css-pseudo (the active-selection family — wall-or-bake
  candidate) and css-anchor-position (the anchored-geometry post-load
  eligibility extension is the queued cheap path). 24 sections, 277
  scored; zero regressions; 327-net clean. Totals: **web 231/277, iOS
  212/277, Android 204/277**.
  Wave 29 (`tools/titan/results/corpus-v5-4.json`) was the honesty
  triad. **css-pseudo web 4→7/7 (perfect)**: docs with an *unclosed*
  `<body ...>` start tag fell through `locateBodyContent` and rendered
  as a phantom 100×100 box — fixed with a guarded step 1.5 (non-markup
  masking + before-body prefix check), plus `&NewLine;`/`&Tab;` named
  references and a post-load `_pseudo`-bag re-derivation through the
  same extractFixture round-trip (class-only mutations now land).
  The four `active-selection-051..054` tests joined the new
  `REF_UNACHIEVABLE_TAGS` family (Rule 42 `browser-ref-divergent`):
  Chromium itself fails those reftests, so no runtime score against the
  ref is meaningful — unconditional exclusion, no stamp re-admits.
  css-anchor-position honest at 2/3 ×3: a crux probe proved Chromium
  never folds the anchor-center alignment shift into serialized insets
  (up to 50px), so the bake *cannot* deliver that family — the new
  `anchorInsetMismatch` guard bails (`anchor-inset-undeliverable`)
  rather than minting dishonest geometry; `calc(anchor())` cases do
  serialize as used offsets and pass. Android marker-row pitch fixed
  on-device (34→31px, matching web/iOS). selectors joined at first
  capture: 6/6/5 of 12, every failure a 0.95–0.999 near-miss veto (the
  `:dir()` family is queued diagnosis material). 25 sections, 279
  scored; zero regressions; 327-net clean. Totals: **web 241/279, iOS
  220/279, Android 213/279**. Seven web-perfect sections; six perfect
  on all three platforms.
  Wave 30 (`tools/titan/results/corpus-v5-5.json`) was the selector
  engine wave. **selectors: natives PERFECT 12/12 both, web 11/12**
  (from 6/6/5): the extractor gained `:dir()` (the HTML §3.2.6.4
  directionality ladder, including the document element) and the
  `+`/`~` sibling combinators; the post-load gate widened to a second
  route (any rule dropped as unsupported earns the computed-style bake
  — 4.9% corpus fire rate, measured); root-scope inherited properties
  bake down onto top-level body children (value-only,
  `body-inherited-baked` — the first cut slotted them under an unsized
  body-root, which both natives mis-rendered identically at 0.816;
  caught at the gate, reworked, re-gated clean). UA link styling bakes
  `#0000EE`+underline with per-property suppression when a dropped
  rule could target links (52 wrong bakes repaired, skeptic-found).
  The ref contract moved to `…-imgpad-htmlpins`: the `:where(body)`
  inherited pins clobbered refs declaring color/font/line-height at
  `:root` (29 refs, 23 moved; child-indexed-no-parent web now 1.0000
  pixel-exact). iOS line-box calibration pins composed text boxes to
  N × declared line box (device A/B over 300 docs: 117 improved,
  3 micro-regressions, paragraph pitch exactly 36.0). Native markers:
  `display:list-item` leading-line-box model (position-003
  0.93→0.995/0.993 both natives), Compose accumulated-position row
  rounding, direction-aware UA 40px list padding, bullet shapes at
  0.35em. A **fourth, per-platform exclusion family** landed:
  `requires-non-latin-font-parity` (Rule 43, css-counter-styles-3 §6
  table, author-shadow guard) excludes android/ios diffs only — web
  stays scored; css-counter-styles' native denominator honestly drops
  to 0/0 pending the font-boundary wave (bundle Noto faces in all four
  pipelines, then delete the rule). css-tables joined at first
  capture: web 10/11, iOS 7/11, Android 6/11 — the abspos-table head
  degrades gracefully without native table layout, exactly as the
  recon probe predicted. 26 sections; zero regressions elsewhere;
  327-net clean. Totals: **web 256/290, iOS 229/277, Android
  222/277**.
  Wave 31 (`tools/titan/results/corpus-v5-6.json`) brought CSS2 into
  the corpus and made **selectors the seventh all-three-perfect
  section (12/12 × 3)**. Span-tag forwarding: `<span>` left the
  generic-wrapper set, so a surviving span stamps its tag and web
  renders a real inline span instead of a block placeholder that
  split the line box — 377 fixtures gained the tag with zero property
  drift (deep-diffed), native inertness device-proven (41/41 Android
  captures byte-identical); it recovered dir-selector-change-001 on
  web. The inline-run reorder was measured NOT bounded (1,203
  components across 472 fixtures) — honest hard bail shipped; the v3
  `_runs` wire design is written into the extractor banner. **CSS2
  first capture: web 11/12, iOS 9/12, Android 5/12** — the same-wave
  §10.3.7 auto-margin work (AbsposAutoMargin twins; the skeptic
  Chromium-probed two spec bugs pre-gate — declared opposite margins
  dropped from free space, percent margins deleted opposite auto —
  both fixed to 14/14 Chromium parity) beat the recon's native
  ceiling on iOS, and lifted css-tables Android 6→8/11. The font
  boundary was **attempted and honestly declined**: measurement
  showed ref-only Noto pinning regresses iOS (Chromium-macOS and iOS
  resolve Arabic to the same face today — pinning the ref destroys
  accidental parity), the Armenian counter gap is one wrap point (not
  glyph ink), and neither native has per-character font-fallback
  machinery (Compose's is API 29 vs minSdk 24); Rule 43 stays intact
  with the real closing move specified in its banner. filter-effects
  web 5→6/11. 27 sections; zero regressions; 327-net clean. Totals:
  **web 269/302, iOS 238/289, Android 229/289** (the web denominator
  read 317 here from wave 39 to the retro — a backfill typo; the snapshot
  and the wave-31 commit both say 302).
  Wave 32 (`tools/titan/results/corpus-v5-7.json`) landed the **v3
  `meta.runs` wire** — the inline anonymous-run box deferred since
  wave 21. An ordered `[{text}|{child}]` list rides the same meta hop
  as `_decorations` (schema + spec §4.1 with seven frozen rules + a
  new conformance golden decoded by all four codebases); the extractor
  emits it exactly where the old `inline-run-reordered` bail fired
  (1,138 components across 456 files; 69 keep the honest bail), web
  renders text runs as bare text nodes, and the natives consume run
  ORDER in plain block containers (order, not inline layout — scoped,
  null-fallback pinned). CSS2 static-inside-inline-001/-003 went
  0.956→0.999 on web with the green square byte-exact on the ref box,
  and **CSS2 Android jumped 5→9/12, level with iOS** — helped by the
  Compose table-model fix: TABLE_CELL/TABLE_CAPTION are block
  containers per css-tables-3 §2.1 (the cell re-entry had erased
  childless children into placeholders), implied-tbody splicing, the
  positioned-`<td>` containing-block mirror repair, and a fabricated
  8dp cell padding removed. iOS gained the zero-is-definite
  containing-block clamp (absolute-tables-015 0.904→0.997). css-tables
  now Android 9/11, iOS 8/11. absolute-tables-010 was **reclassified
  by evidence**: all three engines faithfully render an IR in which
  the extractor flattened the wrapper nesting — an extractor-structure
  item, not an engine defect. Post-load gained wedged-Chromium
  recovery. Operational contract: pre-`_runs` harness builds hard-fail
  the new meta key, so gates force fresh installs. 27 sections; zero
  regressions; 327-net clean. Totals: **web 269/302, iOS 239/289,
  Android 234/289** (web denominator corrected 317 → 302, see wave 31).
  Wave 33 (`tools/titan/results/corpus-v5-8.json`): **css-tables
  perfect on web (11/11) and Android (11/11), iOS 10/11**. The
  extractor's wrapper-nesting fix — an unclosed tag whose depth
  counter consumed the closer left the `-100px` wrapper childless, so
  the abspos table emitted as its sibling and no engine could compute
  the §10.3.7 static position; a conservative adoption gate (measured
  against the HTML-spec blunt rule, which loses content via the
  depth-5 recursion cap) re-parents it, and absolute-tables-010
  flipped on **all three platforms** with zero engine changes (corpus
  drift: 9 of 10,681 fixtures, no violations). The containing-block
  used-height channel landed on both natives (`AbsposCbUsedHeight`
  twins, CSS 2.2 §10.6.3 behind a 7-gate refusal table, abspos-only)
  plus a Compose CSS 2.1 Appendix-E paint-order fix —
  absolute-tables-007 flipped on both natives. The inline-block atom
  family joined the wave-20 inline flow (author `display:inline-block`
  boxes feed the pinned §9.4.2 packer): backdrop-filter-boundary
  +0.28 on both natives. The **inline-FC ROI was measured before
  building**: the native line-box gap is worth 4 cells, not 40 — of
  105 failing native cells, 4 are stacking-recoverable, 18 are
  common-mode with web (extractor-side splits behind the font wall),
  77 have no stacking term; the campaign will NOT build a native
  inline formatting context. One harness item queued from that
  diagnosis: composed-canvas document ROOTS stack in the harness's own
  Column. 27 sections; zero regressions; 327-net clean. Totals:
  **web 270/302, iOS 241/289, Android 236/289** (web denominator
  corrected 317 → 302, see wave 31). Eight web-perfect sections.
  Wave 34 (`tools/titan/results/corpus-v5-9.json`) was the maximum
  wave — nine builder lanes. **css-tables is perfect on all three
  platforms** (the iOS separated-borders track model with the §17.6.1
  2px UA band, arithmetically cross-checked against the converter's
  own serialized geometry; dynamic-001 iOS 0.9489→1.0000). The
  harness learned root row-flow (consecutive inline-level document
  roots pack per §9.4.2 instead of stacking in the canvas Column):
  static-inside-inline-block and clip-rect-2 flipped on both natives,
  each landing at its probe ceiling exactly — CSS2 natives 10/12,
  filter-effects natives 6/11. The backdrop edge model was corrected
  against browser ground truth (Chrome mirrors at the sample edge;
  the wave-26 grow-by-3σ decision had never checked a browser) — the
  lime-bleed signature now matches Chrome to 0.2. The font boundary
  shipped honestly asymmetric: per-script run-split fallback + five
  checksummed Noto faces on both natives, enabled on Android
  (measured +0.14), disabled on iOS (measured −0.31 — its system
  faces are already metrically Noto); the '10+' family does not
  converge, so Rule 43 stays intact and no ref-rev was bumped. The
  `meta.fontFaces` wire landed end-to-end (schema + golden × 4
  codebases + the web /wpt-font/ route); the section-pipeline hop is
  the named next step. `_runs` generalized to every text+child
  interleave (935 files, addition-only proven); `:has()` went static.
  Two sections joined: **css-cascade 10/10/10** and
  **css-writing-modes with web perfect 12/12** at first capture.
  Depth honesty, measured web-only: at --max-tests 24 the seven
  perfect sections hold 67/82 in the tail — only css-position stays
  perfect; the gate is NOT expanded until natives are measured at
  depth. The transforms premise was refuted (the real gap is
  css-transforms-1 §3 transform-as-containing-block, designed for
  wave 35), and the two natives' out-of-flow rule tables were found
  to have diverged (parity item). 29 sections; zero regressions;
  327-net clean. Totals: **web 292/326, iOS 262/313, Android
  254/313**. Nine web-perfect sections.
  Wave 35 (`tools/titan/results/corpus-v6-0.json`) was the 20× wave,
  and it changed what a wave is. **The corpus boundary moved to
  depth-48**: 29 sections × 48 bucket-A tests on all three platforms
  (v5.x sampled 12) — totals **web 1054/1333 (79.1%), iOS 869/1305
  (66.6%), Android 815/1302 (62.6%)**, the honest full-depth numbers
  the wave-34 depth probe predicted. The wave also shipped the
  **first full-corpus web map**
  (`tools/titan/results/webmap-v1.json`): all 65 bucket-A sections,
  10,201 tests scored web-only at full cap — **7,138 pass (70.0%)**
  — with 1,164 of the 3,060 failing cells mechanism-classified
  (`webmap-v1-classification.json`) and the top mining opportunities
  ranked (object-fit 154 cells, grid-lanes 384, size containment 104,
  print/paged 136, gap decorations 76…). Nine builder lanes landed:
  the css-transforms-1 §3 transform-as-containing-block rule
  (**Android css-transforms 10→12/12 device-confirmed**, iOS 12/12),
  the §3 singular-transform rule, the Appendix-E product un-gate,
  fontFaces delivery end-to-end + the font-shorthand root bake
  (boundary-shaping now renders its downloaded serif — and honestly
  scores *lower*: the wall moved from font-not-delivered to real
  shaping divergence), the multicol Android color triad (red→green),
  a software gaussian (per-tile MAE 6.2→0.16), web inline tags (+17
  web passes), vertical-text-flow twins, and depth-tail fixes
  (fieldset/legend +0.20). The 327-net went red once at the gate — a
  placeholder-floor ternary in the web harness flipped by the widened
  Max*/Min* percentage wire — root-caused by live DOM probe, fixed
  size-derived-only with a control run proving the gate, 109/109 web
  captures byte-identical. Known opens recorded: the committed iOS
  baseline for 004_Sizing_MaxWidthPercent carries no box
  (pre-existing), and basic-blur's capture moved deterministically
  under the runtime-wide gaussian fix. Zero regressions elsewhere.
  Wave 36 (`tools/titan/results/corpus-v6-1.json`) mined the map —
  eight lanes on the ranked opportunities. **Object-fit** (#1, 154
  cells): the full image-delivery chain landed (extractor
  `meta.attrs.src` replaced-element lane, the `/wpt-image/` route,
  an `img.decode()` capture gate, schema-additive across all four
  codebases) plus a converter `<position>` grammar rewrite — the old
  parser read tokens positionally, so `top right` reached the
  runtimes axis-swapped in six of every seven boxes across 132
  tests: css-images full-cap 136→266/365. **Shape-outside** was
  never emitted on web — emission + a shaped-float gate: css-shapes
  33→83/102. **Size containment** fixed at the extractor
  (css-contain +45 full-cap); the quote-depth bake landed;
  the widget 0.9782 cluster (progress/meter appearance) fixed; the
  **zoom** property landed on web *and then converged on both
  natives* after the dark-stage net went red exactly as predicted —
  real measure-then-scale zoom triplets, cross-pairs ≥0.99, nine
  Zoom baselines + the iOS 004 divergence repaired (the only
  baseline changes). The print/paged decision was **measured, not
  assumed**: `requires-print-medium` stays scored; the `border="1"`
  presentational-attribute mapping recovered the non-paged print
  failures instead; two deliberate honest cell losses shipped
  (cancelling-error scoring lies repaired). The monospace-quirk
  glyph-advance fix lifted css-overflow natives +6/+9. Grid-lanes
  (384 cells) is confirmed masonry — a feature brief, not a bug
  hunt. Depth-48 gate: net clean; the wave claimed zero regressions, but
  the snapshot's section counts record two web losses — css-tables 42→41
  (the deliberate repair above) and css-text-decor 43→42, never
  declared — plus css-writing-modes Android measured 48→47 with one
  capture missing and no stated reason (retro findings A1#1, A1#7).
  Totals: **web 1079/1333 (81.0%), iOS 880/1305 (67.4%), Android
  835/1301 (64.2%)**. css-grid web perfect 48/48 at depth.
  Wave 37 (`tools/titan/results/corpus-v6-2.json`) answered the
  map's biggest question: **the 384-cell grid-lanes pool is the
  browser's ceiling, not ours** — Chromium-151 itself does not
  implement `display: grid-lanes` (the refs hand-build lanes geometry
  from supported CSS), and a 437-cell ceiling measurement showed our
  captures sit at the Chromium ceiling with a median gap of 0.0008.
  The exclusion was **refused** on precision (0.842, would cost 48–54
  passing cells) — Rule 44 ships informational,
  denominator-neutrality proven by A/B replay over 11,534 frozen
  cells. The view-transitions exclusion was refused the same way
  (0.74), with the closing move designed (a VT capture mode). What
  did land: the near-miss sweep (+27 depth-48 web cells, 0 lost —
  and the cascade counter/at-rule machinery reached the natives:
  **css-cascade +11/+11/+10 on all three**), `line-clamp: auto`,
  gradient hue-interpolation (css-images web +11 at the head),
  clip-path `at <position>` + fill-rule (converter 258→317 tests),
  the **lang wire** end-to-end, vertical-rl root propagation on web
  (wm-propagation 0.808→0.897), and device-verified iOS
  overflow-wrap rules — after correcting the wave-36 hyphens
  taxonomy, which had the direction backwards. Known artifacts:
  webmap-v1 is a stale-refs baseline for css-shapes (45/102 ref inks
  changed under htmlpins); the 22-cell image-set residue is a corpus
  sparse-checkout gap, not code. Depth-48 gate: net clean; the wave
  claimed zero regressions, but css-overflow iOS went 32→31 (−1,
  undeclared; the run dir is gone so the cell cannot be named), and the
  wave-36 missing css-writing-modes Android capture came back
  unremarked (measured 47→48) (retro findings A1#1, A1#7). Totals:
  **web 1120/1333 (84.0%), iOS 890/1305 (68.2%), Android 847/1302
  (65.1%)**.
  Wave 38 (`tools/titan/results/corpus-v6-3.json`) was the native
  wave — eight lanes on the web-native gap, and the corpus grew to
  **30 sections**: css-view-transitions joined via the **sixth bake**
  (`view-transition-bake.mjs` drives each transition to its frozen
  state in the ref browser and serializes the settled
  `::view-transition` pseudo tree as ordinary boxes; measured
  +21/−1 web, 50→70/192, then pinned into section-runner per the
  engagement-never-ambient principle). **iOS gained +45**: css-tables
  25→36 (the UA display channel + shrink-to-fit + separated-tracks
  completion, device-verified twice independently with zero losses),
  css-sizing +8, css-ui/css-values/text-decor singles. **Android went
  red first, then finished +27**: the unverified Compose table fold
  had lost 13 cells on a false premise (the extractor never emits an
  implied `<tbody>`; the table path is a rewrite only total for
  canonical trees) — the fix landed the structural precondition,
  stopped folding orphan rows, and removed a fabricated 1dp demo
  cell border with no CSS basis; all 13 restored plus a masked
  css-backgrounds loss the fix lane found itself. Six lanes died on
  API disconnects mid-wave and were recovered by the
  assess-and-finish pattern with zero work lost; the scoring harness
  itself was hardened when a fix lane caught its local pass rule
  skipping the veto predicates. Quick wins: the `/images/`
  sparse-checkout gap closed (69 stale refs recaptured with assets),
  conditional `@import`, the PositionParser migration, native lang
  locales. Depth-48 gate: zero regressions, net clean. Totals:
  **web 1143/1379 (82.9%), iOS 935/1351 (69.2%), Android 874/1347
  (64.9%)**.
  Wave 39 (`tools/titan/results/corpus-v6-4.json`) was the Android
  wave, and it **closed the Android–iOS gap to 0.4 points** (was
  4.3). The centerpiece: the 1px half-leading cluster's root cause is
  a *rounding-tie asymmetry* — Blink rounds the positive ascent
  magnitude (`floor(a+0.5)`) while Android's Paint rounds the
  negative scalar (`= ceil(a−0.5)`); the two differ only at exact .5
  ties, and Inter's ascent (1984/2048) lands on a half-integer
  exactly at 16px, the corpus body size. `HalfLeadingBaseline`
  corrects the draw-time delta behind a ±2px refusal guard;
  the predicted +59 flips verified at the gate across 16 sections
  (css-tables +10, css-ui +8, overflow +5…). The wave also survived
  two instrument events, both resolved with evidence: a pool-emulator
  flake killed two Android section feeds (re-fed clean), and nine
  multicol captures vanished — root-caused **from disassembled
  bytecode** (SubcomposeLayout's measure policy throws on all
  intrinsic queries; a new flex auto-min mechanism probed them), and
  the offending mechanism was gated off after an isolation A/B
  proved it had won zero cells (its apparent gains were the
  half-leading uplift — a false attribution the two-APK experiment
  corrected). Also landed: the native image hop (feeder asset bundle
  + img rendering through the object-fit appliers; SVG stays the
  honest wall), the css-overflow one-defect fix (+5, the monospace
  hypothesis refuted by measurement), css-values web 37→42, the
  direction body-root minting, and honest-flat VT mining (four real
  defects fixed; three vacuous passes traded for three earned ones).
  Depth-48 gate: net clean; the wave claimed zero regressions, but the
  snapshot's section counts record css-values iOS 31→30 (−1,
  undeclared) and css-view-transitions −1 on all three (23→22, 21→20,
  21→20) — the three deleted visible-drift crops ARE depth-48 gate
  losses, deliberate but losses (retro finding A1#1). Totals: **web
  1151/1379 (83.5%), iOS 939/1351 (69.5%), Android 931/1347
  (69.1%)**.
  Wave 40 (`tools/titan/results/corpus-v6-5.json`) was the ICB wave.
  The centerpiece is a **15-wave-old harness bug**: the composed
  capture canvas ICB was a plain block, so root-level margins
  collapsed *through* it and transformed/filtered roots painted
  against a shifted origin; one line — `display: flow-root` on the
  composed ICB — makes it a formatting-context root exactly like the
  WPT harness viewport. css-transforms web 33→47 (+14), filter-effects
  31→40 (+9), one declared −1 corpus-wide (css-sizing Android
  abspos-016, below) and no other section moved, pinned by a dedicated
  harness test. Also landed: the will-change list-wire rewrite (every
  `will-change` had been silently dropped), `transform: inherit`,
  gradient angle strictness (css-images +3 web, +1/+1 native),
  `hyphens: auto` switched on for both natives (Minikin dictionary
  hyphenation on Android, soft-hyphen insertion on iOS; css-text iOS
  +3), the two-colour view-transition bake (css-view-transitions +1 on
  all three), and iOS UA-element font + border-box floor rules. The
  standing multicol hang premise was **refuted** — IntrinsicChannel
  (PR #111) already guards it, 48/48 captures clean — and the SVG
  pre-raster hop was built but ships **default-OFF**: it would add 8
  vacuous passes (honesty finding). One honest −1: css-sizing Android
  `aspect-ratio/abspos-016` (0.997→0.9525, reproducible AA drift on
  the API-36.1 emulator image, not a code regression). The gate itself
  consumed ~30 hours before its root cause fell: **on API-36.1
  emulator images, shell-created dirs under the app's external files
  are invisible to the app's FUSE view** — the screenshot dir fails
  the app's own `canWrite` probe and a shell-created inbox cannot be
  *listed*, so the app polls forever and every fixture times out with
  zero PNGs. The feeder now lets the app create its own dirs first and
  waits (loudly, bounded) for the app-created inbox before pushing;
  fonts/images subtrees remain shell-created — a known residual hazard
  on such images. Lesson pinned: verify *capture counts*, never
  process liveness. Depth-48 gate: one declared −1 (css-sizing Android
  abspos-016), no other section moved; net clean (the "zero regressions"
  this paragraph claimed twice until the retro was the A1#1 defect class
  — S6 re-derived the per-section deltas v6-4 → v6-5 on 2026-09-05).
  Totals: **web 1180/1379 (85.6%), iOS 946/1351 (70.0%), Android
  936/1350 (69.3%)**.
  Wave 41 (`tools/titan/results/corpus-v6-6.json`) was the skeptic
  wave: seven builder lanes, then six adversarial skeptics who had to
  *execute* their refutations. The web gain is all view-transitions —
  measuring wave-40's two-colour extension at full cap (+3) exposed
  the **frame-ring defect**: fifteen tests failed on nothing but the
  16px pad ring because the bake never delivered the settled
  `::view-transition` background to the body-root channel all three
  composed canvases pad from; the stamp (byte-identical for white
  rings, skeptic-verified) plus two VT2 guards took full-cap web from
  70 to **90/192** and the gate sample from 23 to 30. Android +12:
  css-overflow +5 (the cross-component line-clamp cap — a skeptic
  reproduced its geometry from the real code and simulated all 15
  fire-cases before the gate ran), css-text +3, view-transitions +4,
  and the wave-40 `abspos-016` loss recovered by the instrument fix.
  iOS +7: the pre-break was blind to in-word break opportunities
  (soft and literal hyphens), sizing boxes to fewer lines than
  TextKit then rendered. The instrument work proved the API-36.1
  shell-dir invisibility extends to **direct-path opens** on the
  fonts/images channels (uid evidence; the app now creates all asset
  roots itself and the feeder refuses to push until they exist), and
  the SVG pre-raster A/B verdict came back: **default stays OFF** —
  it costs 7-8 passes per platform until replaced boxes learn CSS2
  §10.4 constraint sizing. Skeptics found one real missed fix (the
  positionOffset resolve gate lacked the new color-matrix consumer),
  the gradle filtered-run-state hazard (a plain suite run after a
  `--tests` run silently re-runs only the filtered class), and one
  honest −1 shipped knowingly: counter-styles `broken-symbols`
  Android (0.9527→0.9481), named at-risk pre-gate — markers now
  inherit the document's 16px Inter per css-lists-3 §3.1.1 instead of
  an off-spec 14sp, and the old pass was metric-lucky. Depth-48 gate:
  all capture columns full, zero watchdogs, 327-net clean. Totals:
  **web 1187/1379 (86.1%), iOS 953/1351 (70.5%), Android 948/1350
  (70.2%)**.
  Wave 42 (`tools/titan/results/corpus-v6-7.json`) was the dead-wire
  wave — nine builder lanes, six executed-repro skeptics, four fix
  lanes. The headline: ordinary-element `::before`/`::after` baked
  text was **dead code on the v2 wire in both native core renderers**
  (Compose read a channel no v2 document emits — its own TODO said
  so; iOS had no seam at all). Wiring it delivered css-lists Android
  +9 / iOS +11 and counter-styles +1/+1. `calc-size()` went from
  Generic-unmapped (Android collapsed flex items to nothing) to a
  typed wire evaluated on all three platforms: css-values iOS +8,
  Android +2. CSS2 §9.5.2 float clearance landed as byte-parallel
  twins (identity unless every simulated position is exact): CSS2
  +5/+4. Plus the line-clamp two-value grammar, the Android
  border-radius self-paint split (`Modifier.clip` clips children;
  §4.3 doesn't), abspos shrink-to-fit, and the WOFF→TTF host hop — a
  deliberate zero-flip fidelity fix that ends the sans-serif
  fallback for every corpus font. The skeptics earned their keep:
  one **ship-stopper caught pre-gate** (a multicol intrinsic probe
  width 3.8× over Compose's Constraints packing limit — the wave-39
  capture-death class), the §10.4 row-9 mis-transcription in both
  twins, a pseudo `display:none` that would have painted the word
  FAIL on a WPT test while the metric said PASS, the padded-float
  clearance hole, and a WOFF cache that would have shipped a
  truncated font forever after one interrupted run. The SVG
  pre-raster A/B re-ran post-§10.4: default stays OFF — the blocker
  moved to inline-atom flow not admitting replaced images. One
  instrument flake at the gate (the known adb-pull truncation,
  single-fixture refeed recovered it at 0.9967). Depth-48 gate: zero
  watchdogs, all columns full, audited baseline refresh (18 radius
  captures moved toward the ref under self-paint) + 327-net clean.
  Totals: **web 1187/1379 (86.1%), iOS 977/1351 (72.3%), Android
  970/1350 (71.9%)**.
  Wave 43 (`tools/titan/results/corpus-v6-8.json`) was the hardening
  wave, and its corpus delta is **zero flips — stated plainly**. What
  moved sub-threshold: the discard-multicol family gained +0.02–0.03
  on both natives (the `lh` unit now resolves against the used
  line-height instead of a hardcoded 1.2, and iOS finally threads
  `continue: discard`); `<ol start>`/`<li value>` ordinals are live
  and capture-verified on both natives (the residual is the `reversed`
  attribute, which the producer never puts on the wire). The converter
  inherit fix reached the gate IR but pixels stayed flat — exposing
  **the inline-run stacking wall** (`meta.runs` inline content renders
  as stacked blocks on both natives) as the single recurring residual
  behind inherit-computed, before-as-flex, the hyphens-manual-inline
  family, and iOS raw-text multicol: the named wave-44 headline
  target. Correctness and instrument work that carries no score claim:
  CSS opacity no longer clips on Android (the `Modifier.alpha`
  clip=true physics, bytecode-proven, replaced with an unbounded
  save-layer group), styled pseudo text (em-based sizes, colors; the
  iOS refusal doctrine relaxed only for spec-dead declarations),
  per-test fontFaces scoping (a face-parse crash can no longer poison
  sibling tests), the UA-styled-tag scope on the inherit drop (on
  web, absence ≠ inherit when the UA sheet is an origin), a
  negative-ordinal crash guard, and the reversed-anchor comments
  inverted to the truth — a skeptic adjudicated the code
  spec-correct per css-lists-3 §4.4.2 and the comments claiming
  "ref-pinned, not spec" were the defect. The replaced-image
  inline-atom predicate shipped dormant after the wave-42 layer
  diagnosis was corrected (the box-sizing images are document roots),
  and the SVG pre-raster A/B re-ran: still OFF. Depth-48 gate: zero
  watchdogs, all columns full under a tightened per-section capture
  check, 327-net clean. Totals: unchanged — **web 1187/1379 (86.1%),
  iOS 977/1351 (72.3%), Android 970/1350 (71.9%)**.
  Wave 44 (`tools/titan/results/corpus-v6-9.json`) was the inline-fold
  wave. The **SVG pre-raster flipped ON** — after the root-facade
  replaced-image wiring and the §10.8.1 margin-baseline math landed,
  the A/B measured on-device said arm B stopped costing passes
  (Android 15/19 vs 8/19; a skeptic independently reproduced the
  numbers from the captures) — and the gate delivered exactly the
  measured css-ui gains: **Android +7, iOS +8**. The inline-run wall
  half-fell: the Compose fold (a 298-host simulation proved exactly
  the five failing victims fold) flipped two css-text cells and moved
  inherit-computed +0.06; the iOS fold engaged partially — its gate
  list is stricter, wave-45 widens it to parity. Two cells were lost
  **honestly**: align-items-007's passes on both natives were vacuous
  (absent image + white-canvas slack); the now-delivered raster
  reveals a real color divergence the flip's skeptic had flagged
  pre-gate. One web cell is the known view-transition settle flake.
  Reversed lists now count down end-to-end (wire, both decoders,
  schema, and the counter bake's spec-walk replacing a wave-37
  reference-fitted formula). The float strip improved all eight
  Android floats-multicol cells without flipping any — wave 45 has
  capture evidence where wave 44 had hand geometry. Skeptics caught
  and fixes closed pre-gate: a post-load truth-regression (class
  *removals* baked stale styles), a double-measure crash, and a batch
  of comment-truth corrections. Operationally the gate hit a full
  disk mid-run (the wave-38 lesson unapplied) — recovered and the
  df preflight is now part of the gate template. Rerun gate: zero
  watchdogs, all columns full, 327-net clean. Totals: **web
  1186/1379 (86.0%), iOS 984/1351 (72.8%), Android 978/1350
  (72.4%)**.
  Wave 45 (`tools/titan/results/corpus-v6-10.json`) was the
  convergence wave. Two lanes independently measured the same +16px
  composed-canvas offset behind two failing families — the harness
  em-margin resolver bailed on any root margin in `em` without its
  own font size, emitting the UA gap *and* the full declared margin.
  One four-rung resolution ladder on both harness stackers flipped
  the floats-multicol family (**CSS2 Android 31→39**) and, with the
  em-basis and iOS discard threading, the discard-multicol family
  (**css-overflow +4/+4**). The iOS inline fold reached Compose
  parity (css-text iOS +1), the Compose atom ring landed, and the VT
  flake hardening — root-caused as *two* mechanisms and verified by
  fault injection — paid immediately (web +1, the settle cell
  recovered at this very gate). The Noto pilot answered the
  three-wave-old Rule-43 question by measurement: **net zero** new
  passes from bundling fonts — the exclusion is vindicated, and the
  real constraints are named (Compose line-pitch drift ~1px/row, CJK
  wrap divergence). Operationally the gate exposed a provisioning
  wedge (reinstall without `pm clear` breaks the app's external dir
  on API-36.1 — the first seven sections produced zero Android
  captures with the feeder's loud-fail working exactly as designed);
  the provision script now clears app data after every install, and
  the refeed recipe learned it must carry `--wpt-dir`. Totals: **web
  1187/1379 (86.1%), iOS 990/1351 (73.3%), Android 991/1350
  (73.5%)** — both natives cross 73%.
  Wave 46 (`tools/titan/results/corpus-v6-11.json`) was the
  clean-sweep wave: **zero regressions anywhere**, and every lane's
  projection landed within a cell. The clip-path reference box
  (css-masking-1 §5.1 geometry-box forms, ignored on both natives —
  Android rendered such elements *unclipped*) delivered css-masking
  **+5 / +11** exactly as projected, after a skeptic caught a
  regression-grade defect pre-gate (the clip read its collapsed
  margin through a `composed` modifier that materialises inside the
  provider nulling it — three ellipse tests would have rendered
  empty). The iOS line-clamp twin shipped with a line-box census the
  Compose model lacks (css-overflow iOS +5, the 005/006/007 trio
  protected); iOS gradient machinery landed repeating periods and
  hue-arc interpolation (css-images +2/+4); clone decoration closed
  four css-break cells, and the catastrophic 0.14 pair was
  reclassified as the vertical-writing-mode transposition wall.
  inherit-computed-001 finally flipped on both natives — the UA
  paragraph margin resolving `1em` against 16px instead of the
  element's own 19.2px was the entire residual. The Android abspos
  static-position fix (consecutive abspos siblings were stacking)
  paid across five sections, including the three filter-effects
  cells the wave-41 backdrop work had waited on — and moved the
  ring-fenced `backdrop-filter-basic-blur` render by generic
  mechanism (0.915→0.899, still failing; reported plainly, no
  carve-out). The line-pitch drift was fixed where it exists but
  honestly found *not* to be the non-Latin family's constraint; the
  monospace font-metric wall was measured (nine face-only cells) and
  its pilot ships OFF pending two named seams. First fully clean
  gate in four waves. Totals: **web 1187/1379 (86.1%), iOS
  1013/1351 (75.0%), Android 1008/1350 (74.7%)** — iOS crosses 75%,
  Android crosses 1000 passes.
  Wave 47 (`tools/titan/results/corpus-v6-12.json`) was the pin wave.
  The **monospace font pin earned its default flip** — both measurement
  seams closed (`ch`, the pre-break, and the line grid all measure the
  registered document face now) and the on-device A/B delivered
  exactly: css-text iOS +8, css-overflow +6/+3. The flex lane
  *revised its own brief*: the real defect was `align-self: auto`
  never resolving to stretch (css-align-3 §6.4) — the prescribed fix
  would have broken 13 passers and was measured out; the correct one
  fired on exactly nine cells (css-values Android +7). css-gaps
  +3/+8 came from layout distribution (per-line justify/align-content
  and a sizeThatFits starvation bug), the Android gradient pipeline
  landed byte-parallel with wave-46's iOS twins (+3, both natives
  pinned against the same frozen Chromium pixels), and the Rule-43
  mechanism was **named and fixed**: a baseline-claim channel split
  between the marker's direct Text and the item's wrapper-folded
  half-leading translation. A skeptic caught the vertical seam firing
  on four passing select-appearance cells pre-gate (text-only children
  carry no Display wire); the guard landed and all four held. The
  gate's own crash — the Constraints packing family again, fed by
  transposed vertical sizes into an Infinity band — is fixed and
  pinned in IntrinsicChannel; two fixtures still wedge post-fix
  (a layout hang and a corrupt-encoder render) and ship unmeasured as
  the named wave-48 item. The iOS view-transitions column was lost to
  sim-pool exhaustion and recovered by section refeed. Totals: **web
  1187/1379 (86.1%), iOS 1038/1351 (76.8%), Android 1029/1349
  (76.3%)**.

## Known-broken: iOS harness cold build

`xcodebuild -target StyleConverterTest -sdk iphonesimulator -arch arm64` fails
from a COLD build directory with a swift-frontend crash (Swift 6.3.3):

```
While evaluating ASTLoweringRequest (Lowering AST to SIL for StyleConverterRuntime)
While silgen emitFunction for 'styledContent(now:)'
  at runtimes/swiftui/Sources/StyleConverterRuntime/Renderer/ComponentRenderer.swift:835:13
```

Release config (`-O -enable-default-cmo`); the stack dump shows a very deep
nested `struct_type` chain of Applier types — the SwiftUI modifier-chain type
blowup tipping the optimizer over.

It is **pre-existing** (reproduces at ba92a4e3 with no local changes) and it
is **configuration-specific, not warmth-specific**. Corrected 2026-08-27 —
the earlier note here said warm incremental builds were why local runs
survived. They are not: `test-all.sh` does `rm -rf StyleConverterTest.xcodeproj
build` at the top of every iOS phase, so every harness run is already COLD.

What actually separates the two is the optimiser. Measured on Swift 6.3.3,
both from a cold `build/` and a cold generated project:

| invocation | flags | result |
|---|---|---|
| `xcodebuild -target StyleConverterTest -sdk iphonesimulator -arch arm64` | `-O -enable-default-cmo` (Release, the default) | swift-frontend crash |
| the same plus `-configuration Debug` (what `test-all.sh` passes) | `-Onone -disable-cmo` | builds, ~20 s |

So the capture pipeline is not blocked by this, and never was; a CI runner
hits it only if it builds Release. The crash is real and still unfixed — the
deep nested `struct_type` chain of Applier types tips the optimizer over — but
scope it as "Release builds of the runtime are broken", not "the harness
cannot be built".

## Fixed: iOS rendered out-of-range filters into Display P3

**Fixed 2026-08-27** in `runtimes/swiftui/.../Renderer/CaptureColorSpace.swift`;
the history below is kept because the negative result at the end is still
load-bearing.

The colour-space tripwire added in the measurement campaign fired on its
first large run. Of 359 iOS captures, exactly ONE carried colour chunks:

```
088_Filter_Brightness.png  ->  iCCP "kCGColorSpaceDisplayP3" + cICP(primaries=12)
```

All 358 others are bare IHDR/IDAT/IEND. The trigger is narrow and specific:
`filter: brightness(1.5)`. Blur, grayscale, sepia and contrast+saturate all
stay sRGB — only the filter whose result exceeds 1.0 promotes the render to an
extended-range wide-gamut context, which ImageIO then tags.

This matters because nothing downstream is colour-managed: pngjs discards
profile chunks without applying them, so those pixels would have been compared
as sRGB. `normalize-pngs.mjs` now REFUSES the file instead of silently
stripping the tag, and the comparator exits 3.

**It does NOT explain the Filter_Brightness divergence.** Converting the iOS
capture P3 -> sRGB before scoring moves deltaE95 only 18.697 -> 17.385, while
Android-vs-web on the same component is 0.373 mean / 0.000 p95. So iOS is the
lone outlier on the filter maths itself; the P3 tag is a separate, smaller
defect that happens to share a trigger. Both are real; neither is the other.
**The filter-arithmetic half was FIXED the same day (2026-08-28)** — the
root cause was exactly the one suspected: SwiftUI's `.brightness(_:)` is an
additive shift where CSS `brightness()` is multiplicative
(filter-effects-1, the `brightness()` filter function — a linear
multiplier on every channel), and `StyleEngine/effects/filter/FilterApplier.swift` mapped `pct`
to `(pct - 100) / 100`. It now applies `.colorMultiply(white: pct/100)`
(`brightnessFactor(_:) = max(0, pct/100)`, pinned by `FilterBrightnessTests`);
the ΔE section below records the corrected capture matching Android/web and
the spec to 1 LSB, and the sepia section measured `brightness(1.5)` landing
exactly on the CSS value on all three platforms. (This paragraph said
"remains open … still unverified" until the retro — finding A2#13.)

### The fix

`ImageRenderer.uiImage` chooses its destination colour space from the
CONTENT: sRGB while the render stays inside [0,1], and a wide-gamut
extended-range space once it does not (Display P3 on the simulator,
extended sRGB under Mac Catalyst). `CaptureColorSpace.capture` now checks
that choice — `isWideGamutRGB` — and re-renders through an explicit sRGB
`CGContext` only when the framework promoted.

The gate is narrow on purpose. Re-rendering EVERY capture through a
constructed sRGB context also satisfies the tripwire, but it is a different
rasterisation: measured on this fixture it moved **355 of 359** captures,
mostly 1-2 LSB on antialiased edges but up to 202/255 on gradients, shadows
and blends, and it shortened five captures by 1 px (its context rounded to
nearest where `uiImage` ceils). The harness is byte-deterministic — two runs
of identical code gave 359/359 pixel-identical captures — so that drift would
have been a real regression against every committed baseline.

Measured result of the shipped fix on `fixtures/visual-test-controls.json`:
**358 of 359 captures byte-identical** to the pre-fix run, the 359th being
`088_Filter_Brightness.png` itself, which now encodes as
`IHDR sRGB eXIf pHYs iDOT IDAT IEND` like every other capture and scores
SSIM 0.96 / 0.95 / 0.97 across the three pairs. Pinned by
`CaptureColorSpaceTests` in the swiftui runtime suite (6 tests; the two
defect tests fail against the pre-fix code).

One correction to the original report: the `eXIf` and `iDOT` chunks are NOT
specific to the offending capture — every iOS capture carries them before
normalization. Only `iCCP`/`cICP` were ever the signal.

## Control-fixture findings (3-platform, 2026-08-27)

`tools/visual/gen-control-fixture.mjs` derives `X__no_<decl>` controls from
`fixtures/visual-test.json` — each is X with exactly one declaration removed,
so case and control differ if and only if that declaration has a visible
effect on the platform that rendered them. **Zero difference is the finding.**
359 components captured on all three platforms; numbers below are differing
pixels, case vs its own control, within one platform.

### Runtime gaps

| declaration | iOS | Android | web | reading |
|---|---:|---:|---:|---|
| `backdrop-filter: blur(10px)` (Glass_Effect) | 0 | 0 | 264 | NOT a gap — capture-mode gated, see below |
| `perspective: 500px` (Perspective_Rotate) | 2209 | ~~**0**~~ **1802** | 2097 | FIXED 2026-08-28 — was dropped on Android |
| `transform: rotateY(30deg)` (same component) | 3082 | 2709 | 2840 | applied everywhere |

**CORRECTED 2026-08-28.** `backdrop-filter` is NOT dropped. It is implemented on
both natives (wave 26 above: two-pass controlled-canvas model, iOS validated
against browser refs at 0.966 / 0.978 / 0.999). What the control measured is a
CAPTURE-MODE gate: the two-pass path arms only on the COMPOSED capture path and
is deliberately disarmed on the per-component path these runs used, to keep the
committed 327-pair baselines byte-identical. Android gates on
`composedMode && documentDeclaresBackdropFilter` (ScreenshotCaptureScreen.kt:309);
iOS says so outright in ScreenshotCaptureView.

The real gap is in the HARNESS, not the runtimes: composition-test.json was
authored precisely so backdrop-filter has a non-uniform backdrop, and test-all.sh
has no way to arm composed capture — so the ordinary fixture pipeline cannot
exercise the property on either native. Worth closing, but it is a capture-path
gap, not a missing applier.

Also worth keeping: this is the second finding this campaign that looked like a
native gap and was not (the other being the under-size trio, which is placeholder
scaffolding). A control proves a property had NO VISIBLE EFFECT on a platform; it
does not prove WHY, and the why has been different every time.

`perspective` is FIXED. Android applied the rotation but ignored the
perspective, so 3D transforms rendered flat. `applyTransformFunctions` --
the branch taken whenever a transform list is present -- sourced perspective
only from the `transform: perspective()` FUNCTION and never read the
standalone property; the branch that did read it only runs when there are no
transform functions, i.e. exactly when perspective cannot matter.

Worth keeping for the pattern: the extractor was already unit-tested and
green (`Perspective {px:500}` -> `config.perspective == 500f`), and the
cross-platform gate never flagged the component -- it scores SSIM 0.9558 /
0.9979 / 0.9563 and was above threshold before the fix too. A passing unit
test plus a passing similarity gate, and only the control saw it.

### A divergence in the other direction

`vertical-align: sub` / `super` is set on a BLOCK-level component. Per CSS it
applies to inline-level and table-cell boxes, so it should do nothing. web does
nothing. Both natives grow the box, and disagree about how much:

    Typography_Subscript    iOS 390x81  ·  Android 390x85  ·  control 390x77
    Typography_Superscript  iOS 390x81  ·  Android 390x83  ·  control 390x77

web is correct; both natives apply it, by different amounts.

### Fixture weaknesses, now measured rather than asserted

`overflow` / `text-overflow` / `white-space` on TextOverflow_Ellipsis are 0 on
ALL three — the text does not overflow its 150px box, so none of the three
declarations can do anything. `z-index: 10` sits on a lone component with no
sibling to stack against. 6 of 24 `font-size` declarations set 16px, the
initial value. `border-top-right-radius: 0` and `border-bottom-left-radius: 0`
are likewise the initial value. `font-stretch` is inert on all three by
design — its web applier is an explicit parity no-op.

Run control fixtures with `NO_CROSS_PLATFORM_GATE=1`: case and control are
*supposed* to differ, so scoring their cross-platform pairs against the
conformance ledger asks the wrong question.

### The three Android under-size components are a floor bug, not a box-model bug

`Button_Outline`, `Input_Field` and `Edge_DeepNesting` render 2x(border-width)
shorter on Android than on iOS/web. First recorded as an under-size bug; two
measurements narrow it considerably.

With real text pinned (the control fixture), removing the border changes the
Android box by EXACTLY twice its width — Input_Field 54 -> 52 at 1px,
Edge_DeepNesting 52 -> 48 at 2px. So the border box is computed correctly
whenever CONTENT determines the size. And Input_Field's explicit
`width: 200px` is exact on all three platforms; only its unconstrained,
floor-driven height is short.

The defect is therefore in `StyleApplier.placeholderFloorMinSize` /
`borderBoxFloorMins`, which converts web's border-box `minHeight: 30px` into a
Compose content-box `defaultMinSize` by subtracting padding and the border
band. That floor exists ONLY because `fixtures/visual-test.json` has no text —
it is harness scaffolding matching web's scaffolding, not product behaviour.
Components with borders but no floor-driven height (Border_Solid 3px,
Border_Dashed 2px, Border_Mixed per-side, Button_Primary) are all exact.

Handle with care: the same arithmetic produced +2px regressions twice before,
in wave 1 (Input_Field / Glass_Effect) and wave 4 (every Decorated row). Change
it with a measured before/after, not by reasoning about the model.

## The harness's A/A noise floor is zero (2026-08-28)

Every threshold in the visual pipeline — SSIM ≥ 0.95, Δpx ≤ 2% — was
picked by eye, and both gates that use them carried the same caveat in
their source: the harness's own run-to-run variance had never been
measured. That caveat was load-bearing. It was the stated reason the
cross-platform gate reported stale expectations as *warnings* rather
than failing on them.

`tools/visual/noise-floor.sh` measures it. The method is an A/A study:
run the same code against the same fixture more than once and compare
the runs. Anything that differs is pure harness noise, because nothing
else changed. Each run is a full `test-all.sh` — fresh convert, fresh
iOS build (it `rm -rf`s the xcodeproj and build dir), fresh emulator
boot (`-no-snapshot`), fresh install, fresh capture — so the
independence matches what a human re-running the suite actually gets.

Result:

| fixture | captures | runs | outcome |
|---|---:|---:|---|
| `fixtures/visual-test.json` | 327 | 2 (web 3) | byte-identical |
| `fixtures/composition-test.json` | 96 | 2 | byte-identical |

**423 captures, bit-for-bit identical across independent runs, on all
three platforms.** Not "small noise" — zero. SSIM = 1.0000, Δpx = 0.00%,
ΔE = 0 between any two runs, by construction.

### What it licenses, and what it does not

It licenses promoting stale expectations from warning to failure
(exit 5, `EXIT_STALE_EXPECTATION`). The fear was that a pair sitting at
0.9499 would flap across the line run-to-run and a stale failure would be
indistinguishable from a real fix. A metric computed from identical bytes
is identical, so that flapping is not rare here — it is impossible.

It does **not** license loosening anything, and it does not mean the
metrics are well-calibrated. Two separate limits stand:

- **Scope is same-machine.** Cross-machine variance — a different
  runner, Xcode version, or emulator image — is unmeasured. Device-level
  visual jobs are local-only today (see CLAUDE.md), so same-machine is
  currently the whole population. Re-run `noise-floor.sh` before those
  jobs move to CI; if captures stop being byte-identical there, the
  stale-fails-the-build promotion is the first thing to revisit.
- **A zero floor makes the *tolerances* harder to justify, not easier.**
  With no noise to absorb, every point of slack below SSIM 1.0 is pure
  tolerance for real change. The baseline gate is in effect an
  exact-match check spelled as a similarity threshold, and a regression
  that shifts many pixels slightly — a 1px baseline move, a small
  uniform colour shift — still sails through at SSIM 0.999. That is the
  same degenerate-pass family already recorded elsewhere in this file,
  and the noise-floor result removes the last excuse for it. Tightening
  is follow-up work, deliberately not bundled with the promotion.

### Reproducing

```bash
bash tools/visual/noise-floor.sh                          # visual-test, 2 runs (~6 min)
bash tools/visual/noise-floor.sh fixtures/composition-test.json 3
```

Exits 0 when captures are byte-identical. When they are not, it scores
each platform's run-1-vs-run-2 captures through the *shipping* metric
code (by mapping the two runs onto two of the comparator's platform
slots) and prints the spread, so the number is directly comparable to
the thresholds it is meant to justify.

The script excludes any platform that wrote no captures during a run,
via an mtime guard against a reference file stamped before the run. That
guard is not incidental: without it a `SKIP_IOS=1` run would copy the
*previous* run's stale iOS PNGs, compare them against themselves, and
report a perfect noise floor for a platform that never executed — a
study that cannot fail is worth nothing.

## ΔE was computed on every pair and gated nothing (2026-08-28)

Both gates — per-platform-vs-baseline and cross-platform — tested only
SSIM and pixel-mismatch percentage. CIEDE2000 ΔE was computed on every
pair, printed in the report, and recorded in every ledger row, but never
appeared in a pass/fail expression. Neither gating metric sees colour
the way a person does:

- **pixelmatch** at `threshold: 0.25` cannot fire on a uniform lightness
  shift below **66/255** (pixelmatch 7 figure; the setting is 0.23 and the
  range 54–65 since version 8. Measured then: black vs mid-grey scores as
  IDENTICAL), so Δpx routinely reads 0.00% on a blatant recolour.
- **SSIM** is structural. Repaint a shape in the wrong colour without
  moving an edge and it barely moves.

That is not hypothetical. Passing the SSIM+pixel gate at the moment ΔE
was added:

| row | ΔE95 | SSIM | Δpx |
|---|---:|---:|---:|
| `035_Filter_Sepia` · iOS-Android | 23.35 | 0.9573 | 0.57% |
| `035_Filter_Sepia` · iOS-web | 23.35 | 0.9814 | 0.16% |
| `009_Backdrop_Saturate_OverStripes` · iOS-web | 24.92 | 0.9778 | **0.00%** |
| `009_Backdrop_Saturate_OverStripes` · Android-web | 24.92 | 0.9783 | **0.00%** |

The divergence classifier had already labelled the sepia iOS-web pair
`color-drift`. The report knew; the gate did not.

ΔE95 now gates at **5.0** — not a fresh guess, but the boundary the
classifier already calls "clearly different" (ΔE ≈ 1 is the
just-noticeable difference, 2–3 noticeable in context, >5 simply wrong).
Both gates delegate to the same `pairRegressed`, so they cannot drift
apart in meaning. Override with `--delta-e-threshold`.

### What it found immediately

**A real iOS bug.** `filter: sepia(80%)` over `#3498db` = (52,152,219):
the CSS matrix (filter-effects-1 §6.1, interpolated toward identity by
the amount) gives **(153,158,143)**. Android and web both render exactly
that. iOS renders **(74,110,113)** — same 1954-px box, wrong colour, and
*cool* where sepia must be warm. `FilterApplier.swift` implements it as
an eyeballed approximation, `saturation(1 - pct/200)` then
`colorMultiply` by a warm colour *at `pct/100` alpha*; multiplying by an
80%-alpha colour darkens everything, which is most of the error. The
file header admits the approximation.

The exact fix is non-trivial, so it is ledgered rather than bundled. The
sepia matrix is rank-1 — `M(a)·c = (1-a)·c + a·(w·c)·t` with
`w = (0.393, 0.769, 0.189)` and `t = (1, 0.888, 0.692)` — so it needs
luminance in sepia's *own* basis. SwiftUI's `.grayscale` is Rec.709 and
cannot express it, and iOS 16 (the package target) has no `.colorEffect`
shader, so a correct implementation needs a CoreImage colour-matrix path
in the inline filter chain.

**A hole in the ledger, not just the runtimes.**
`Backdrop_Saturate_OverStripes` has the same root cause as
`Backdrop_Blur_OverStripes` (the two-pass backdrop path is deliberately
disarmed on the per-component capture path) — but only the blur variant
was listed. Its saturate sibling passed silently at ΔE95 24.92 / Δpx
0.00% because no gating metric could see it.

**A stale baseline hiding a landed fix.** With ΔE in the baseline gate,
`BASELINE=1` immediately failed on `033_Filter_Brightness`: the
committed iOS baseline still held **(191,253,241)**, the *old additive*
brightness result from before that bug was fixed earlier the same day,
while the current capture is the corrected **(69,255,169)** matching
Android/web and the spec to 1 LSB. The old gate had passed that stale
baseline without complaint. The stale capture even carried the
Display-P3-promoted ground (26,26,**45**) that the fix also removed.

Ledger 24 → 30 (`035_Filter_Sepia` ×2, `098_Neumorphic_Light` ×2,
`Backdrop_Saturate_OverStripes` ×2). `098_Neumorphic_Light` is the
weakest of the six and is flagged as such in its own entry: iOS's
box-shadow penumbra falloff diverges from Android and web (which agree),
5159/31980 px concentrated in the shadow rows above and below the card
while the card face and page ground are byte-identical — the known
CoreGraphics-vs-Skia blur-sigma convention difference, landing just over
the line at ΔE95 5.34/5.59.

### Baseline refresh

Six baselines changed, each accounted for rather than accepted:

| baseline | cause |
|---|---|
| `iOS__033_Filter_Brightness` | the brightness fix; **the gate caught this one** |
| `iOS__014/015_Opacity_*` | the `compositingGroup` fix, via edge-AA compositing (71 px, sub-threshold) |
| `Android__046_Perspective_Rotate` | the perspective fix |
| `Android__014/015_Opacity_*` | **inherited stale from the base branch** — last written in `ea142784`, and provably not caused by any commit here: the only compose change that could touch a leaf is an additive `\|\| config.effects.blendMode.hasBlendMode` on an OR chain, which is false for a component with no blend mode |

The last row is worth keeping: those two baselines were stale by 1 LSB
plus ~80 antialiasing pixels — under every threshold, so nothing ever
flagged them. A byte-level refresh surfaces that class; a threshold gate
never will.

## Animation: the seek worked, nothing used it (2026-08-28)

Every piece of the deterministic animation-capture contract already
existed and worked. `CAPTURE_ANIMATION_TIME` seizes the clock on all
three platforms (`schema/spec/07-animations.md` §5); each platform
verifies its own seize loudly; `fixtures/fidelity/motion/*` is
purpose-built for it, with every duration at 1s so one clock value is
mid-run for the whole surface.

What did not exist was anything that *used* it. No automated run ever
set the variable, so an animation divergence could not be caught by the
pipeline. `tools/visual/animation-sweep.sh` closes that.

```bash
bash tools/visual/animation-sweep.sh                                  # keyframes, t=0…1
bash tools/visual/animation-sweep.sh fixtures/fidelity/motion/transitions.json "0,0.5"
CAPTURE_FORCE_STATE=hover bash tools/visual/animation-sweep.sh …      # transitions
```

It runs the cross-platform gate at each sampled time **and** asks a
second question the 3-way comparison structurally cannot: for each
platform and component, did the pixels change across the sweep? A static
capture is the easiest thing in the world for three runtimes to agree
on — a runtime that rendered the t=0 frame regardless of the requested
time would pass every gate perfectly.

First run, `motion/keyframes-basic.json` at t ∈ {0, 0.5, 1}: **all three
gates clean and all 24 platform-component series moved** — the first
automated evidence that the runtimes agree on *animated* frames, not
just static ones. Per-component motion percentages match across
platforms to the digit (18.46% / 20.07% / 26.11%).

### Why a sweep, not two points

`MK_FillBoth` (`animation-delay: 0.5s`, `duration: 1s`,
`fill-mode: both`, opacity 0→1) is byte-identical at t=0 and t=0.5 on
all three platforms — and that is **correct**: at t=0 it backwards-fills
at opacity 0, and at t=0.5 the animation is just starting, also 0. At
t=1.0 it moves 22.22% on all three. A two-point check would have called
a spec-correct render a dead animation.

### `CAPTURE_FORCE_STATE` was silently ignored on iOS

Found by the sweep. Android and web honoured it; iOS ran base-state.
Measured on `motion/transitions.json` with `CAPTURE_FORCE_STATE=hover`:
Android and web captures both differed from their base-state run, iOS's
was **byte-identical to base**. The cross-platform gate then reported
`000_MT_BgFade` diverging on iOS-Android and iOS-web (SSIM 0.974,
Δpx 21.11%, ΔE95 35.23) while Android-web agreed — a pure harness
artefact that reads exactly like an iOS styling bug.

**The trap is the name.** iOS reads the env `FORCE_STATE`
(`CaptureOverrides.swift`: `knob(argument: "forceState", env:
"FORCE_STATE")`), so the transport is `SIMCTL_CHILD_FORCE_STATE` — *not*
`SIMCTL_CHILD_CAPTURE_FORCE_STATE`, which is the name the animationTime
knob's symmetry leads you to write. (I wrote the wrong one first; the
new gate caught me.)

Why it survived: Android's forceState has had a "silently ran
base-state" check since wave 8, and iOS had one for `animationTime` —
but not for `forceState`. The asymmetry *was* the hiding place.
`test-all.sh` now verifies iOS forceState against the same
`capture-config.json` marker, with an error that names the correct
variable. With the transport fixed, the gate is clean at every sampled
time.

### Transitions now actually run (fixed 2026-08-28)

For the record: this was **not** an undiscovered bug. `DYNAMIC_CAPTURE.md`
§4 described it precisely — "the forced-state class is applied at first
paint, so the element mounts already IN the forced state and no
transition runs… wiring that post-paint flip is platform-lane work on all
three platforms" — and Android's `TransitionDriver` bailed out explicitly,
citing that note. The animation sweep re-measured a documented, deliberate
deferral. What it added was the *number*: all 12 series byte-identical at
every sampled t, on all three platforms.

It is still worth stating as the correlated-failure mode in its purest
form: **the cross-platform gate was clean — all three runtimes agreed
perfectly — while the property under test was entirely unexercised.** No
3-way comparison can see that; only a temporal check can.

**The reframe that made it small.** iOS *re-mounts per capture*:
`ImageRenderer` is one synchronous layout+draw over a freshly built view
graph per component, so `@State` re-initialises and `.onChange` can never
fire. A real flip there is not hard, it is unrepresentable. So the
contract is not "all three flip" but:

> All three must **present the transition's value at pinned t**, with
> timeline zero at the base→forced flip. How each gets there is platform
> business.

| platform | mechanism |
|---|---|
| web | **real DOM flip** — the renderer defers the force class when a clock is pinned; `capture-screenshots.mjs` adds it post-paint between two forced reflows (a style *change event*, the only thing that creates a `CSSTransition`), then the existing seize seeks it |
| Android | **real recomposition flip** — `CaptureCanvas` mounts in base state and writes the forced set after `withFrameNanos {}`; `TransitionDriver` presents the blend at the pinned t |
| iOS | **declared flip** — the renderer computes the pre-flip list as `effective(for:)` minus the forced set (`StateResolver` is pure, so it is exactly reproducible) and blends at t |

**Engages only when both knobs are set.** With `CAPTURE_FORCE_STATE` but
no clock, the state still applies at mount — so `interaction-states.mjs`,
which captures forced states as a *settled* appearance, keeps doing
exactly that instead of grabbing a mid-flight frame at a racy wall-clock
instant. That also makes the whole static corpus inert by construction.

**The hazard that would have produced silent garbage.** Android's capture
loop renders every component through **one composition slot** (no `key(`
anywhere in the file), while `TransitionDriver`'s `flights`/`committed`
were unkeyed `remember`s. Harmless only while the driver bailed under
capture; the moment transitions present, component *N* would start
flights from component *N−1*'s committed values — `MT_WidthGrow`
animating from `MT_BgFade`'s background colour. Fixed inside the driver
(`remember(componentId)`) rather than by wrapping the call site in
`key()`, which would change composition identity for the whole
327-baseline corpus and so would not be inert.

### Verification

| check | result |
|---|---|
| `MT_BgFade` at t=0.4s — spec lerp `#7f8c8d`→`#c0392b` | **(153,107,102) exact on all three** (was (192,57,43), the endpoint, at every t) |
| `MT_WidthGrow` at t=0.5s — geometric, rounding-free | **exactly 120px on all three** (base 80, target 160 — a width no static state produces) |
| `MT_Delayed` at t=0.25s with `delay: 0.5s` | **base `#f1c40f` on all three** — delay counts inside t |
| bucket scoping — the 3 components without an `:active` bucket, in an `active` run | **byte-identical to their unforced captures**, all 9 |
| inertness — `BASELINE=1` visual-test | no regressions (327 comparisons) |
| inertness — composition-test, keyframes sweep | gates clean, all 24 series still move |

Sample times are deliberately **tie-free**. t=0.5 on `MT_BgFade` lands on
(159.5, 98.5, 92.0) — two exact .5 ties, precisely where three
independent float→byte roundings are entitled to disagree by 1 and
manufacture a fake cross-platform divergence.

**Honest limit:** on iOS the declared fold exercises the *blend*, not the
live flip-*detection* path (`.onChange` / `transitionSnapshot`). Recorded
here and in `DYNAMIC_CAPTURE.md` rather than left for a green row to
imply otherwise.

## iOS sepia() was an eyeballed approximation (2026-08-28)

Found by the ΔE gate the same day it was added — it scored ΔE95 23.35
while SSIM 0.957 and Δpx 0.57% both passed, and the divergence classifier
had already labelled the iOS-web pair `color-drift`. The report knew; the
gate did not.

`filter: sepia(80%)` over `#3498db` = (52,152,219): filter-effects-1 §6.1
gives **(153,158,143)**, which Android and web both render exactly. iOS
rendered **(74,110,113)** — RGB distance 97, and *cool* where sepia must
be warm. The cause was an approximation the file admitted to in its own
header: `saturation(1 - pct/200)` followed by a `colorMultiply` by a warm
colour **at `pct/100` alpha**; multiplying by an 80%-alpha colour darkens
everything, which was most of the error.

Scope check first: sepia was the **only** broken filter. Measured against
the spec on the same corpus, `grayscale(100%)`, `brightness(1.5)` and
`contrast(1.2) saturate(1.5)` all land exactly on the CSS value on all
three platforms.

### The fix, and why not a real colour matrix

SwiftUI has no *public view-level* colour-matrix modifier — a distinction
worth stating precisely, because the alternatives exist and were declined
rather than being unavailable:

- `View._colorMatrix(_:)` is SPI (underscored); nothing else in the
  runtime depends on underscored SwiftUI API.
- `GraphicsContext.Filter.colorMatrix` is public (iOS 15) but lives inside
  `Canvas`, so it means rasterising the subtree.
- `.colorEffect` (Metal) is iOS 17+, above the package's iOS 16 floor —
  **and not buildable here at all**: the Metal toolchain is a separately
  downloaded Xcode component, absent on this machine, so adding a `.metal`
  source would break every iOS build including CI.

Instead, the spec matrix `S` is *nearly* rank-1, so
`M(a)·c ≈ (1-a)·c + a·(w·c)·t` — a blend of the original with a tinted
luminance. The luminance needs sepia's own weights, and `.grayscale(1)`
sums with Rec.709. The lever is that a channel **reweight** before the
grayscale changes the basis: `grayscale(colorMultiply(c, k)) = Σ w709ᵢ·kᵢ·cᵢ`,
so `kᵢ = wᵢ/w709ᵢ` makes it sum in sepia's basis. `t` is least-squares
fitted rather than read off an arbitrary column (worst-case gamut residual
0.83 → 0.42 per 255).

### Two platform facts, pinned by fixtures rather than asserted

Both are undocumented, so both now have fixtures anyone can re-measure:

- **`fixtures/properties/effects/filter-grayscale-basis.json`** puts pure
  primaries through `grayscale(100%)`, reading the basis off directly. It
  *discriminates* rather than merely agreeing: Rec.709-gamma predicts
  54/182/18/75, Rec.601 predicts 76/150/29/79, linear-space predicts
  127/220/76/82. Measured on all three platforms: **54/182/18/75.**
- **`fixtures/properties/effects/filter-sepia-amounts.json`** covers the
  amount range plus the two cases the old corpus could not see — an
  extended-range case (the reweight drives blue ×2.618, so a clamp before
  the grayscale would show here) and a translucent one.

### The alpha bug the first attempt shipped

The obvious construction — draw the sepia layer over the original at
`.opacity(a)` with ordinary source-over — is **wrong for anything not
fully opaque**, and the first version of this fix had it that way. Source-over
multiplies the top layer's alpha, so coverage α comes out as
`α·a + (1-α·a)·α`, not α. For `rgba(52,152,219,0.5)` under `sepia(80%)`:

| | result | out_alpha |
|---|---|---|
| spec / web / Android | (90, 92, 95) | 0.50 |
| src-over ZStack | (95,117,129) | 0.70 |
| shipped (additive) | (89, 92, 95) | 0.50 |

That is every translucent background, every `opacity` on a filtered
element, every antialiased edge — and **no fixture in the repo could see
it**, because every sepia fixture was an opaque box. The same
degenerate-corpus pattern recorded elsewhere in this file.

The fix uses complementary opacities with `.plusLighter` inside a
`.compositingGroup()`, since `(1-a)·α·c + a·α·s` carries alpha
`(1-a)·α + a·α = α`. `CrossFadeApplier` already documents this exact trap
for weighted image layers ("sequential src-over stacking would give
1−0.9⁶ ≈ 0.47 — wrong"); the idiom is reused rather than reinvented.

### Result

All 8 sepia cases and all 4 grayscale cases pass on all three platforms,
gate clean. Worst channel distance from the CSS value: **iOS 1, Android 0,
web 0** — five of eight exact on iOS. The fixture pair's ΔE95 went
23.35 → 0.69, the two ledger entries went stale, and the gate promoted
earlier that day reported them with `EXIT_STALE_EXPECTATION`. Ledger
30 → 28.

The residual 1 is not the matrix: it is per-layer 8-bit quantisation in
the additive composite. For the fixture's green,
`round(0.2×152) + round(0.8×round(159.26)) = 30 + 127 = 157` against an
unquantised 157.81. Both candidate tints render 157, so the
least-squares fit's benefit here is analytic, not visible — recorded that
way rather than as a pixel win it did not deliver.

## The sweep's motion check is state-aware (2026-08-28)

`animation-sweep.sh`'s motion check asks "did the pixels change across the
sweep?" — the question a 3-way comparison structurally cannot ask. Pointed
at a *transition* fixture it would have been wrong in a way that destroys
the detector.

With `CAPTURE_FORCE_STATE=active`, only `MT_WidthGrow` carries an
`:active` bucket. A state-blind check flags the other **9 of 12 series as
dead while everything works perfectly** — and the natural response to a
wrong red is to weaken the check.

So the expected set is **derived from the fixture** rather than
hand-maintained: a component may move if it declares a selector bucket for
the forced state, *or* declares a keyframe animation (those move
regardless — `keyframes-basic.json` has no selectors at all, so a
state-only rule would report all 8 components as ineligible while all 8
correctly animate: 24 false "leak" rows, the same wrong-red in the other
direction).

The derivation buys the **inverse assertion** for free, and it is the
stronger half: a component *without* a bucket for the forced state must be
byte-identical across the whole sweep. If one moves, the forced state is
leaking past the selector fold — a bug no "did anything animate?" check
could ever see.

The rule lives in `tools/visual/animation-eligibility.mjs` (9 unit tests)
rather than inline in the shell script, for the same reason `pad-canvas`
and `cross-platform-gate` were extracted: it is small, entirely made of
ways to be wrong, and both of its failure modes were measured rather than
imagined.

Verified in all four combinations: transitions + `active` (1 of 4 eligible,
clean), keyframes + `hover` (8 of 8 eligible, clean), keyframes unforced
(no restriction, clean), and the failing arm — keyframes + `hover` at only
t={0, 0.5}, where `MK_FillBoth`'s 0.5s delay means it correctly cannot
move yet and the check reports it, exactly as the two-point caveat in the
script header says it should.

## Which metric actually catches things (2026-08-28)

The SSIM caveat in `compare-screenshots.mjs` ended with a recommendation:
*"the fix is to stop gating on SSIM."* Measuring what each metric
contributes shows that advice is backwards, and following it would have
blinded the gate to its largest catch class.

Over the 327 visual-test pairs, 26 fail at least one threshold. Counting
the **unique** catches — failures no other metric sees:

| metric | fails | catches nothing else does |
|---|---:|---:|
| SSIM < 0.95 | 22 | **14** |
| ΔE95 > 5 | 10 | 4 |
| Δpx > 2% | 8 | **0** |

The 14 SSIM-only rows are `BorderRadius_Uniform`, `BorderRadius_Pill`,
`BorderRadius_Mixed`, `Edge_VeryLargeRadius`, `Edge_MultiTransform`,
`Edge_InsetRoundShadow` — **antialiased curve divergence**, where ΔE95
reads 0.00 (the 95th-percentile pixel is identical; only a thin AA band
differs) and Δpx reads under 1.4%. SSIM is the only metric that sees
structure.

`pixelmatch` contributes **no unique signal at all** on this corpus — and
it is separately blind to any uniform lightness shift below 66/255. It is
kept (it costs nothing and may catch more on taller composed captures),
but it is not what is holding the gate up.

### The caveat that motivated the bad advice fires on one component

Captures are 390 wide, so `min(W,H)` is the height, and `ssim.js`
downsamples only when `f = round(min(W,H)/256) > 1` — i.e. a component
≥ ~384px tall. Across **all 399 committed baselines at the time
(2026-08-28) exactly three were downsampled**: the three platforms of
`003_AR_Half` at 390×432. (Those three no longer exist — the retro
deleted the orphaned `AR_*` baselines, leaving 390 PNGs, none over
~384px tall, so nothing in the committed set is downsampled today.)
Every other capture (visual-test heights are 32–132) is already scored at 1×.

And on that one component it changes nothing measurable: scoring at 1×
moves iOS-Android from 0.9978 to 0.9969, with **zero verdict flips** on
any of its three pairs. Control: two non-downsampled rows score
identically both ways (0.9406 → 0.9406), confirming the flag does what it
claims rather than being silently ignored.

So the caveat is real, narrow, and inert. It is not grounds for removing
the metric doing most of the work. The source comment now carries these
numbers and the recipe to re-derive them.

## Correction: pixelmatch's blind spot is 66/255, not 132 — and blue is 198 (2026-08-28)

A number this file has repeated, and used as a load-bearing argument, was
wrong by exactly 2×. Found by an independent audit, then reproduced here
before propagating.

`pixelmatch` counts a pixel when its YIQ delta exceeds
`maxDelta = 35215 · threshold²` = 2200.94 at the shipped `threshold: 0.25`.
For a **uniform** shift the two chroma rows cancel, leaving
`0.5053·d² > 2200.94`, i.e. `d > 66.0`.

Measured directly on opaque 8×8 fields with the production option set:

| shift | silent up to | fires at |
|---|---:|---:|
| uniform grey | 65 | 66 |
| red only | 117 | 118 |
| green only | 93 | 94 |
| **blue only** | **197** | **198** |

**The worked example was also wrong.** This file claimed black (0,0,0) vs
mid-grey (130,130,130) "scores 8539.6 → reported IDENTICAL". It does not:
black vs (128,128,128) scores **64 of 64 pixels different**.

How the wrong figure was almost certainly produced: `colorDelta`'s
alpha-blend branch computes `dr = (r1·a1 − r2·a2 − rb·da)/255`, so with
`a1 = a2 = 0` every term vanishes and *any* colour pair scores zero.
Reproduced: the same black-vs-grey comparison at **alpha 0** does score
0/64. The original probe was built on transparent pixels.

**The conclusion is unchanged and now better supported.** pixelmatch is
still blind to blatant recolours — and worse than recorded, since a pure
blue shift of 197/255 is invisible where the old figure implied 132. What
changes is that the number in the argument is now the one that reproduces.

## Open backlog from the 2026-08-28 audit sweep

Two parallel agent sweeps (6 improvement lanes + 8 bug-hunt lenses, every
candidate put through an independent refuter) produced **22 findings that
survived verification, 0 refuted**. Four runtime bugs and three
degenerate passes were fixed the same day (see the sections above). The
rest are recorded here with enough detail to act on without re-deriving.

Each was checked against `docs/`, the source comments and
`cross-platform-expectations.json` before being reported — the sweep's
refuters were explicitly instructed that a documented deliberate decision
refutes a finding.

**This section is a dated record, not a queue.** The live queue is
`docs/BACKLOG.md` (its contract: the single source of truth for wave
work); rows below that are still open are marked `tracked: BACKLOG #n`
and the struck-through rows name the fix. The retro (2026-09-04,
findings A2#10/#12, A10#11, A11#9) struck six rows that had been fixed
in the tree for days or weeks while this table still presented them as
open.

### High

| finding | where |
|---|---|
| ~~Compose perspective conversion wrong~~ **FIXED** — the real defect was not the cameraDistance scale but `depthScaleFactor` computing `1 + z/P`, the first-order Taylor expansion of `1/(1 − z/P)`. See "perspective + translateZ was wrong on both natives" above. | `runtimes/compose/…/transforms/` |
| ~~iOS composes transforms in reverse order~~ **FIXED** — see "transform order" below. | `runtimes/swiftui/…/transforms/` |
| ~~Compose does not compose the transform list at all~~ **FIXED (wave 48)** — it accumulated each kind into a separate scalar and handed them to `graphicsLayer`'s fixed scale→rotate→translate order, so `scale(2) translate(30px)` rendered identically to `translate(30px) scale(2)`. Wave 48 built `TransformListComposer` (ordered css-transforms-1 §8 product, origin conjugation, exact-or-refuse R·S decomposition; shear residue rides ordered canvas ops) and deleted both `Transform_Combined` ledger lines under the exit-5 contract. The recorded `decomposeMatrix2D` route was NOT taken — that helper mishandles reflections (pinned); skew-bearing lists still accumulate (deferred). | `runtimes/compose/…/transforms/TransformListComposer.kt` |
| ~~iOS applies `mix-blend-mode` **inside** the opacity compositing group, so declaring `opacity` neutralises the blend entirely~~ **FIXED (#126, 45164b0d)** — `Renderer/StyleBuilder.swift` now orders `.engineIsolation → .engineOpacity → .engineBlendMode` with blend OUTERMOST (compositing-1 §5.1: the group's opacity mixes the blended result), measured on multiply over #3498db at opacity 0.5. `fixtures/combinations/opacity-blend.json` passes on all three (iOS fills (179,184,0) / (117,92,163), the spec values; gate 18/0/0, oracle 15 checks / 0 violations). | `runtimes/swiftui/…/Renderer/StyleBuilder.swift` |
| ~~`border` shorthand drops colour functions / loses `<line-width>` forms~~ **BOTH FIXED** — and the fix uncovered a third defect: a duplicated implementation meant fixing the shared function reached only 1 of the 5 shorthands. See "the border shorthand had two implementations" below. | converter shorthand expander |

### Medium

| finding | where |
|---|---|
| ~~**NEW (spec-oracle first contact, 2026-08-29): Android clips a transformed child's paint vertically.**~~ **WRONG MECHANISM — it was never a clip.** The measurements stand (the no-parent-transform control measures 55×47 against the 57×57 diamond; nested rows lose 10–30px), but the cause is pivot, not clipping: `StyleApplier.applyConfig` chained the transform OUTER to the abspos offset, so the pivot was the child's local centre expressed in the PARENT frame. Fixed in the retro (`TransformPivot` conjugates the pivot by `PositionApplier.resolvedOffset`); the `nested-transforms.json` waivers are the red test the gate deletes. **tracked: BACKLOG queue #6(b)** | `runtimes/compose/…` child transform path |
| ~~iOS drops translateZ~~ **FIXED** in the same pass — iOS applied no depth response at all under a perspective; see the section above. | `runtimes/swiftui/…/transforms/` |
| ~~iOS drops negative box-shadow spread~~ **FIXED 2026-08-28** — the spread-path guard was `> 0`; `.inset(by:)` contracts for both signs. iOS now matches web exactly on a 4-case probe (bottom shadow rows 93/101/109/90). | `runtimes/swiftui/…/effects/shadow/` |
| ~~**NEW: Android over-blurs box-shadow by ~2.4×**~~ **STRUCK wave 50 (lane B8, verified by skeptic S6)** — the row's file attribution was wrong and its magnitude does not reproduce. `MultipleShadowApplier.kt` had ZERO call sites since the initial import (deleted in wave 50); the live path has converted blur radius → σ through `ShadowApplier.blurMaskRadius` since wave 2, including at `07f75ec9`, the probe commit itself. On the committed baselines the fitted Gaussian σ is web 7.32 / Android 7.50 / iOS 7.30 against a 7.5 target (`024_Shadow_Colored`) and web 6.18 / Android 5.44 / iOS 5.26 against 5.0 (`023_Shadow_Simple`) — `tools/titan/results/wave50-B8/shadow-sigma-baselines.json`. What stays OPEN is the REACH question (123/131/131/120 rows vs web's 93/101/109/90 on the 2026-08-28 probe): that probe clipped at the canvas edge and its fixture was never committed, so it must be re-authored and re-run at a device gate (BACKLOG queue 6(c), reduced to that). | `runtimes/compose/…/effects/shadow/ShadowApplier.kt` |
| ~~In the skew path the perspective scale is inverted — `d/(d + tz)` instead of `d/(d − tz)` — so `translateZ` toward the viewer *shrinks* the element~~ **FIXED in the retro** — every legacy Compose route now reads `TransformMatrixComposer.depthScale` = P/(P − z) (css-transforms-2 §16's perspective matrix: w = 1 − z/P — the same section `TransformMatrixComposer.depthScale` cites). **tracked: BACKLOG queue #0(h)** | `runtimes/compose/…/transforms/` |
| iOS applies the overflow clip **outside** the transform, so a rotated or skewed element is clipped by its un-transformed axis-aligned frame — confirmed structurally: `StyleBuilder.swift` `.engineTransforms` is wrapped by `.engineVisibility`, the overflow-clip carrier. **tracked: BACKLOG queue #6(d)** | `runtimes/swiftui/…/` |
| ~~`hwb()` / `lch()` / `oklch()` hue still uses a `[\d.]+(?:deg)?` pattern, so angle units, negative hues, `none` and uppercase make the whole declaration fail~~ **FIXED (#47, bbef3b9d)** — `ColorParser.kt` defines one `HUE` group (`[+-]?(?:\d+\.?\d*|\.\d+)(?:[eE][+-]?\d+)?(?:deg\|grad\|rad\|turn)?`, `\|none`) shared by hsl/hwb/lch/oklch; its comment records the old pattern as the bug. | converter primitive parsers |
| ~~`flex: <number>` does not reset `flex-basis` to 0%, and `flex: .5` is misrouted onto `flex-basis` and then dropped~~ **FIXED (#126, 45164b0d)** — `FlexExpander.kt` emits `flex: <number>` ≡ `<number> 1 0%` (css-flexbox-1 §7.1.1) and its `NUMBER` pattern accepts `.5`. | converter shorthand expander |
| ~~`computeEdgeSsim` is dead~~ **FIXED 2026-08-29** — replaced the sharp Sobel (whose `scale` defaulted to the zero kernel-sum: divide-by-zero, all-zero buffer, eternal 1.0) with a pure-JS both-axis Sobel; sharp's documented `scale`/`offset` semantics turned out not to be implemented by libvips at all (measured: scale 8 + offset 128 returned all-255). Acceptance matrix now discriminates: edge-vs-flat 0.82, 1px-shift 0.84, 8px-shift 0.68, identity exactly 1.0, both axes. 0.5 ms per 390×132 image. | `tools/visual/compare-screenshots-metrics.mjs` |
| ~~`SkepticFontShorthandLh`'s `font: inherit` case asserts only `not.toBe('normal')` — a total drop satisfies it, and a total drop is what the engine does~~ **FIXED in the retro** — the test now pins the ABSENCE the live wire produces (`'lineHeight' in buildStyles([])` is `false`: a CSS-wide keyword is runtime-dependent, so the converter emits no LineHeight). **tracked: BACKLOG queue #9(c)** | web runtime tests |

### Low

| finding | where |
|---|---|
| `visibility: collapse` removes layout space on non-table elements; CSS 2.2 §11.2 requires it to behave exactly like `hidden` there. **tracked: BACKLOG queue #9(a)** | `runtimes/swiftui/…/` |
| `visibility: hidden` is implemented as `opacity(0)` on both natives, so a descendant's `visibility: visible` cannot re-show itself. **tracked: BACKLOG queue #9(a)** | both native runtimes |
| ~~The HTML report headline counts rows with no cross-platform pair as "identical", so a one-platform run reads N/N identical~~ **FIXED (#126, 45164b0d)** — `compare-screenshots-html.mjs` puts rows with nothing to compare in their own headline bucket (the vacuously-true `.every()` over an empty array is documented in-file as the bug). | `tools/visual/compare-screenshots-html.mjs` |
| ~~The `protocolTimeout` regression-prevention check is satisfied by a code *comment*, so deleting the fix it guards leaves it green~~ **FIXED (#126, 45164b0d)** — `doc-staleness-check.sh` delegates to `tools/visual/check-protocol-timeout.mjs`, which parses the `puppeteer.launch` call rather than grepping for the word (mutation-verified). | `tools/visual/check-protocol-timeout.mjs` |

### One meta-finding worth keeping

Three of the confirmed defects were **mine, shipped the same day** — the
dropped `--delta-e-threshold`, and zero-comparison success paths in both
`noise-floor.sh` and `animation-sweep.sh`. The tools built to find checks
that cannot fail contained two fresh ones. That is the argument for an
independent adversarial pass over one's own work, not just over inherited
code.

## perspective + translateZ was wrong on both natives (2026-08-28)

Two of the audit backlog's transform findings, diagnosed by measurement
and fixed. `perspective(P) translateZ(z)` is a pure uniform scale of
`P/(P − z)` (css-transforms-2 §3) — arithmetic-clean, so it reads
straight off a bounding box.

Measured on a 60×20 box under `perspective(500px)`, with web exact on
every row:

| translateZ | correct | iOS before | Android before | both after |
|---|---|---|---|---|
| 100px | 74×24 | **60×20** | 74×24* | 74×24 |
| 166px | 90×30 | **60×20** | 80×26 | 90×30 |
| 250px | 120×40 | **60×20** | 90×30 | 120×40 |
| −500px | 30×10 | **60×20** | **6×2** | 30×10 |

\* Android's error was small at low z and grew; see below.

**iOS applied no depth response at all** — 60×20 for every z. The Z
component was discarded with the comment "SwiftUI has no Z-translate on a
non-3D view; documented limitation". True of a *general* 3D translate,
and beside the point for the case that occurs: under a perspective,
translateZ is not a translation but a uniform scale, which
`.scaleEffect` expresses exactly. The scale is applied only when a
perspective is in scope — without one CSS projects orthographically and
translateZ genuinely does nothing, which is also what keeps every 2D
baseline byte-identical.

**Compose computed `1 + z/P`** — the first-order Taylor expansion of
`1/(1 − z/P)`. The two agree for small `z/P` and diverge fast: 1.50 where
2.00 was wanted at z/P = 0.5. The −500 row is the clearest tell — the
expansion evaluates to exactly 0 there and was rescued only by a
`coerceIn(0.1f, 10f)` clamp, so an element pushed one perspective-length
away rendered at a *tenth* of its size instead of half.

After: **5 of 5 rows byte-identical across all three platforms.**

Both were found by the audit sweep's cross-runtime lens. Neither was in
the ledger, and neither was reachable by the existing corpus — no fixture
combined `perspective()` with `translateZ`, which is exactly why a
platform rendering no depth at all went unnoticed.

## Transform order (2026-08-28)

css-transforms-1 §8: `transform: A B` is the matrix product A·B, so **B
maps the point first**. SwiftUI composes the other way — in
`v.modA().modB()`, modB wraps modA, so modA reaches the content first and
the result is B·A·p. Emitting the CSS list front-to-back therefore
rendered every multi-function transform reversed.

Measured on a 40×40 box, centroid, base at (96,96):

| transform | spec / web | iOS before | Android |
|---|---|---|---|
| `translate(60px,0) rotate(45deg)` | (155, 96) | **(137,138)** | (155, 96) ✓ |
| `rotate(45deg) translate(60px,0)` | (137,138) | **(155, 96)** | **(155, 96)** |
| `scale(2) translate(30px,0)` | (155, 96) | **(125, 96)** | **(125, 96)** |
| `translate(30px,0) scale(2)` | (125, 96) | **(155, 96)** | (125, 96) ✓ |

**iOS returned exactly the swapped answer in all four** — the signature of
a reversed composition rather than an arithmetic slip. Fixed by resolving
each function's governing perspective front-to-back (a `perspective()`
primes the rotation that *follows* it) and then emitting the pairs in
reverse. The individual `translate`/`rotate`/`scale` longhands had the
same inversion and were reordered too. iOS now matches web on 5 of 5.

**Android returns the SAME answer for both orderings in each pair.** That
is a different bug: Compose does not compose the list at all. It is
ledgered rather than fixed in the same pass — `TransformApplier` is
load-bearing for the whole 327-pair corpus, and a botched decomposition
would move far more than the one row.

The fix resolved **three** ledgered divergences (`Transform_Combined`
iOS-web, `Edge_MultiTransform` iOS-web and iOS-Android) and created one
(`Transform_Combined` iOS-Android, now that iOS is right and Android is
not). Two baselines moved, both iOS multi-function transforms.
*(Update, wave 48: the created line — and its Android-web sibling — were
deleted again when Compose gained its own ordered composition;
see `TransformListComposer.kt` and the wave-48 entry above.)*

## The border shorthand had two implementations (2026-08-28)

Two audit findings, and a third defect found while fixing them.

**Colour functions were dropped.** The classifier was
`startsWith("#") || startsWith("rgb") || startsWith("hsl") || ^[a-zA-Z]+$`,
so every CSS Color 4/5 function matched nothing — and `parseBorderValue`'s
`when` had no `else`, so the token silently vanished and the border
rendered with no colour. Measured through the converter: `oklch()`,
`lab()`, `lch()`, `oklab()`, `hwb()`, `color()` and `color-mix()` all
produced no `border-*-color` at all.

**`<line-width>` forms were dropped, and the keywords mis-filed.** The
length pattern had no `IGNORE_CASE`, required a leading digit, and omitted
units, so `2PX`, `.5px` and `3Q` vanished. Worse, `thin|medium|thick` are
bare idents, so they matched the *colour* test — `border: thin solid`
produced no width and a colour of `"thin"`.

### The third defect: fixing the shared function reached 1 of 5 shorthands

`BorderTopExpander` and its three siblings all call
`BorderExpander.parseBorderValue(...)`. That member was `private`, and a
file-level **extension function of the same name** sat at the bottom of
the file — added with the comment *"make parseBorderValue and tokenizer
accessible to side expanders"* — carrying a second, older copy of the
classification logic. Because the member was private, every call from the
four side objects resolved to the **extension**.

So after fixing the member, `border:` was correct and `border-top:`,
`-right:`, `-bottom:`, `-left:` were still broken, with nothing to say so.
It only surfaced because the per-side path was probed separately.

The duplicate is deleted and the member is `internal`. That is enforced by
the compiler rather than by a test: with the duplicate gone, making the
member `private` again **fails to compile** at all four call sites, so the
shadowing cannot silently return.

All five shorthands now produce complete width/style/colour triples, with
correct values — `oklch(0.7 0.15 200)` → sRGB (0, 0.724, 0.764),
`hwb(200 20% 10%)` → (0.2, 0.667, 0.9), `thin` → 1px, `thick` → 5px,
`.5px` → 0.5px, `2PX` → 2px. The longhand parsers always handled these;
only the shorthand's tokenizer was discarding them.

An unrecognised component now logs instead of vanishing — the silent
fallthrough is what let both bugs live.

## The threshold flip landed (2026-08-29)

The derivation study's proposal is now the shipped configuration:
pixelmatch `threshold: 0.02` with AA detection ON (`includeAA: false` —
the flag's sense is inverted in pixelmatch's API). The old pair
(0.25 / detection off) had the two knobs compensating for each other:
the loose threshold was the only thing absorbing cross-rasteriser AA,
at the price of a colour blind spot of 66/255 uniform (198/255 pure
blue) — the hole the blur bug shipped through at Δpx 0.00%.

New blind spot: ~6/255 uniform, ~17/255 pure blue (pixelmatch 7 figures —
see the next section for version 8). The AA detector now
absorbs the antialiasing the loose threshold used to.

Cost, exactly as the derivation predicted: **three newly-failing pairs**,
all in the flat/smooth-region population, each ledgered with its reason —
`Filter_Blur` iOS-Android and Android-web (the post-fix falloff-band
texture: fills exact, ΔE95 ≤ 0.83, but the three rasterisers quantise a
small-radius Gaussian differently across ~60px of gradient), and
`Edge_InsetRoundShadow` Android-web (the "ledgered sibling, unledgered
twin" the study called out — its other two pairs were already ledgered
for the same shadow-falloff cause). Ledger 28 → 31.

The baseline gate is untouched **by construction**: the zero A/A noise
floor means byte-identical baseline pairs score 0 mismatches at any
threshold — verified, `BASELINE=1` clean on all 327.

Residual risk, carried forward honestly: pixelmatch's AA detector can
also suppress a genuine 1px hairline shift. SSIM remains the backstop
for that class — it is SSIM's largest unique-catch category.

## pixelmatch 8: both thresholds re-set (2026-12-24)

pixelmatch 8 replaced its colour-difference formula, so the old threshold
numbers no longer meant the same thing. Both were re-set **downwards**
(stricter), from measurements under both versions:

| setting | threshold | smallest grey shift counted |
|---|---|---|
| cross-platform and baseline gates (AA detection on) | 0.02 → **0.019** | 6 → 2–6 of 255, depending on the grey |
| WPT triage labels, study's "shipping" row (AA detection off) | 0.25 → **0.23** | 66 → 54–65 of 255, depending on the grey |

On the 408 committed baseline pairs: 0 verdicts changed, 0 triage labels
changed. The 2% pixel limit, SSIM 0.95, ΔE95 5.0, the ledger and the
baselines are untouched. **Pixel percentages recorded in this file before
this date are version 7 readings and are not comparable with new ones.**

Not fully recoverable: changes to a single colour channel on a bright
saturated colour (extra red on cyan, extra blue on yellow) now need a much
larger shift to count, at any usable threshold. No other gate catches those:
ΔE2000 also rates them barely visible (1–2, against a limit of 5). Method, full tables and what is unmeasured:
[`tools/visual/pixelmatch-8-recalibration.md`](../tools/visual/pixelmatch-8-recalibration.md).

## Wave 48 (2026-08-30) — first lane wave on the new instrument

Opened with the mandated calibration gate (`corpus-v6-13-cal`: zero lane
changes on the merged overhaul tree — web/iOS exactly flat, Android −3
near-threshold cells, all three adjudicated pure instrument effects; the
one real shift, clip-path-blending-offset, traced to PR #126's correct
saveLayer-bounds fix un-hiding a pre-existing ancestor-clip gap, now a
wave-49 obligation). Then eight builder lanes, six skeptics (three
resumed on opus after a session limit), five fix lanes, and a clean
device gate. **Net vs v6.13-cal: web 1187→1201 (+14, 87.1%), iOS
1038→1066 (+28, 78.0%), Android 1026→1045 (+19, 76.5%) — 61 cells
gained, zero lost** (`corpus-v6-14.json` carries the full story).
Headlines: the iOS multicol float slice-replay closed seam 2 (all 8
CSS2 cells 0.92→0.99); the Rule-43 blanket exclusion narrowed to a
measured 13-key refusal list (+15 scored cells per native, surfacing a
real Android blank-paint bug on counter-cjk-decimal); the web tail
finally moved after six flat waves (contain-body writing-mode
suppression ×8, lch/oklch percentage parsing, image() notation,
contain-intrinsic bridge); both wave-47 vertical wedges cleared
(background-image-006 now scores PASS on all three — the crash was a
gradient §3.4.3 (css-images-4 §3.5.3) all-outside `!!` — but only the web render is a real
pass: both native captures still paint the WPT red FAIL square (Android
~2/3 of the 100px square red, 3.03% red pixels; iOS a red right column
plus a red stripe below, 2.36%; ref 0.0%) at SSIM 0.9966 / 0.9712, so
the two native cells are red-square degenerate passes in the wave-49
census class, not conformance wins — they belong to the red-square fix
queue, BACKLOG queue #1(a) (retro finding A1#0); direction-upright-002 captures
honestly at ~0.58 via explicit MeasurePolicies + atomic PNG
publication); Compose transforms compose in CSS order
(TransformListComposer — corpus blast radius provably zero, both
Transform_Combined ledger lines deleted under the exit-5 contract, the
one predicted baseline refreshed, TLO fixture device-verified 18/18);
css-gaps column-wrap landed on both natives. Prediction misses stated
plainly: subelements-002 improved 0.10 without flipping and
inset-005/006 dipped ~0.01 — the underline-inset wall dominates the
UA-styled inline ring's correct-but-insufficient fold. The skeptic
phase caught a DegenerateCalcRewriter url()-payload corruption before
it shipped (scoped + byte-verbatim pins), pinned the ok-space lightness
wire convention (`schema/spec/02-values.md`), and forced twin parity on
Swift gradient monotonicity and image() precedence. Harness lesson: the
327-net once passed with its whole Android column silently skipped
(post-watchdog reprovision left two emulators; adb ambiguity + an app
crash) — re-run full; a column-presence check is queued.

**Wave 49 (2026-08-30) — the red-square hole.** corpus-v6.15: web
1205/1379 87.4%, iOS 1081/1366 79.1%, Android 1058/1366 77.5%; **32
cells gained, ZERO lost** over 4111 scored cells with exact column
parity. 24 of 25 predicted flips hit, plus 8 unpredicted. The wave's
headline is a MEASUREMENT, not a fix: the colour veto is gated on
`colorDivergent` = whole-canvas per-channel histogram KL, which is
coverage-weighted and so cannot see a total hue swap confined to a
small area. **179 currently-passing cells paint WPT's red FAIL square
where the reference has none** (web 26, iOS 67, Android 86, over 102
tests); 89 failing cells share the signature. Canonical instance
`css-view-transitions/hit-test-unrelated-element`: ssim 1.0000,
wptPass TRUE, yet fuzzyDifferingPixels 10000 at maxChannelDelta 255.
Lane I1 reproduced the census independently with zero set difference
and corrected the orchestrator's honest-fail count 101→89 (12 rows are
scoreExcluded). Its novel-ink veto **ships DISARMED** behind
`TITAN_NOVEL_INK_VETO=1`: the decision rule was fixed before measuring
and recall MISSED it (66.7% on the census-selected set, 16.7% on an
unbiased sample, against a 95% bar), so the check was not tuned until
it looked good. Larger side finding: **27 of 78 randomly-sampled
PASSING cells (35%) are visibly wrong renders** — the red-square class
is one slice of a wider degeneracy no colour check reaches. Fixes:
clip-path on the document element went 0.5367 → **byte-identical to
the reference** on all three platforms (verified by ink geometry —
7500 px, bbox [66,66]-[165,165] — because a bounding-box clip would
have passed at 0.9838 while being wrong); **obligation #3 discharged**
(clip-path-blending-offset Android 0.9566→1.0000, PR #126's bounds fix
verified NOT reverted); currentcolor + static color-mix claimed 2
cells and moved 8; the image() candidate chain fixed 6; invalid
declarations are now dropped rather than emitted as a raw passthrough
(full-corpus differential 1432 identical / 3 changed, 440 non-WPT
fixtures byte-identical). **SSIM is blind to this whole class in both
directions** — repairs landed with the metric frozen, and one
(before-as-flex-container iOS) went 0.9990→0.9986 while flipping fail
→ PASS. The one prediction miss is diagnosed and is A7 being right:
Compose's PercentInsetResolve declines when the ancestor publishes no
containing block, unable to distinguish CSS-indefinite from a channel
gap. Skeptics caught a GATE-CRITICAL composition crash that would have
killed the css-masking Android column, an INERT lane whose module had
no call site, converter false positives dropping valid CSS, and 300
wrong spec citations including two fabricated quotes. Harness lesson
closed: the wave-48 column-presence gap is now checked in two places
(`assertPlatformColumns` + a gate-script guard), and both were
exercised for real when the first wave-49 attempt lost its Android
column to host-disk exhaustion and was caught after ONE section.

**Retrospective (2026-09-04 → 2026-09-05) — the audit of waves 1–49.**
Twelve audit lanes (A1–A12) executed their evidence over every wave,
snapshot and doc: 195 findings — 28 must-fix, 114 should-fix, 53 notes —
then 13 fix lanes (R1–R13) and five sweeps (P2a–P2e), an integrator, six
executed-repro skeptics on the integrated tree (S1–S6: 49 defects, 3
must-fix) and a second fix round. **No gate snapshot ships with the retro**: the device gate did not
complete on this host in 17 attempts (2026-09-05 → 09-07) — one cause,
memory starvation (15 GB used, ≤230 MB free, 5–6 GB compressed, load
13–25 with browsers open) — surfacing as adb-server wedges, a false
`adb install` success, feeder timeouts, a 20-minute vite dependency
re-optimisation and a 50-minute watchdog overrun; the one section that
completed at host load 9 was clean (48/48/48). Current stays
corpus-v6.15; wave 50 opens with the full gate on a quiet host and scores
it first as the retro's measurement (corpus-v6.16). `docs/BACKLOG.md`
obligation #1 carries the gate-watch record of what is EXPECTED to move:
exit 5 on the 12 pre-marked ledger lines, exit 1 on five iOS radius
baselines whose label now spills like web, Android dark-stage movers from
the effects lane. Nine harness defects found by the attempts are fixed in
the same PR (BACKLOG → "Gate on a quiet host").
What shipped, by lane: **R1** Compose transforms — the abspos pivot is
conjugated by the position offset (`TransformPivot`; the "clip" of
nested-transforms was never a clip), one depth-scale owner P/(P−z) replaces
the Taylor `1 + z/P`, the 1000px default perspective is gone
(css-transforms-2 §4.1), an exact 4×4 canvas route draws an element's own
`perspective()`/matrix3d/rotate3d lists (`TransformMatrixPathApplier`),
individual transforms compose in §6 order, two-keyword `transform-origin`
resolves per axis, `perspective: 0` is the 1px clamp. **R2** Compose
flex/sizing — percent `flex-basis` on the bare-number wire, `align-self:
stretch` for width-less column-flex children in every capture mode, one
layout-time percent-then-clamp step with min winning, the `BorderBoxFloor`
twin (css-ui-3 §3.1). **R3** Compose typography — `font-size-adjust`
ported (css-fonts-4 §2.6; the registry had claimed it as "parse-only" over a
silent drop), the line-clamp `ellipsis` marker read by one shared
`LineClampWire`, percentage `font-size` resolved before it becomes the em
basis. **R4** iOS — `BorderRadiusApplier` no longer clips in-flow
descendants unconditionally (self-paint vs legacy clip by
`clipsDescendants`, css-backgrounds-3 §4.3 / css-overflow-3 §3.1),
width-only borders paint no band, `drop-shadow()` without a colour takes
`currentColor` at alpha 1 (filter-effects-1 §6.1). **R5** iOS —
`animation-name: none` keeps its timing slot, `clip-path: none` constructs
`ClipShape.none`, the font-family-only fallback size is CSS `medium` 16px,
two-keyword `transform-origin`, groove/ridge/inset/outset outlines get the
two-tone bevel (`OutlineShadedRing`), the radial gradient shape key is
read. **R6** Compose effects — `filter: blur()` keeps ink that overflows the
node (`BlurLayerNode`), the outset box-shadow paints under the border box
and inside the element's opacity group (`OutsetShadowPainter`,
css-backgrounds-3 §6.1.1 / css-color-4 §3.3), shadow ink defaults to
`currentColor`, single-keyword `border-image-repeat` and `overscroll-behavior`
wires mirror, `background-clip: text` suppresses the solid fill, one Blink
`Color::Dark()` palette for borders and outlines (`BlinkBorderShade`, with
the iOS twin landed by seam patch — a render change on iOS for dark 3D
borders). **R8a/R8b** harness — `test-all.sh` exit 7 and
`compare-screenshots.mjs` partial/absent-column failure, `section-runner.sh`
`NATIVE_SHORT` + `TITAN_REQUIRE_ALL_COLUMNS` with per-test column parity,
the disk preflight and <8G watchdog as code, feeders that refuse to run
without `--wpt-dir`, truncated captures deleted rather than compared,
simulator-pool reuse, bounded adb calls, `validateLedger`, `--gate-set`
over `tools/visual/gate-fixtures.txt`, seize-only motion fixtures, the
committed `red-square-census.mjs`, the TITAN README as a runbook. **R9**
converter — logical/physical alias pairs collapse by cascade order
(css-logical-1 §4), `--from compose|swiftui` is a usage error instead of a
silent success, `font: inherit` expands to real longhands, the dead
`KeywordParser` is gone. **R10** — 13 tests that could not fail now assert
values on byte-verbatim vendored per-test IR
(`tools/titan/fixtures/per-test-ir/wave49-final/`), the claimed-but-absent
`ComposedRootInlineFlowTests` written, 10 never-emitted-shape pins relabelled
as tolerances beside a live-shape case. **R11/R12/R13** — documentation
truth (below), the BACKLOG/skill rewrite (R12: BACKLOG 355 → 873 lines at its hand-over, ~1,200 after round 2; SKILL 188 → 278, 288 after round 2),
and the ledger rewritten end to end: 14 "corner AA" reasons were really an
iOS CLIP asymmetry, every owner is a mechanism handle, every `observed`
block a 2026-09-04 re-measurement, 36 orphan `AR_*` baseline PNGs removed
(390 remain), three non-font defects taken off the Rule-43 refusal list
(13 → 10), eight exclusion-rule descriptions rewritten as tier statements.
Honesty corrections, all measured: wave 48's headline "background-image-006
PASSES on all three" is a red-square degenerate pass on both natives (Android
3.03% / iOS 2.36% red where the ref has 0%); four waves (24, 36, 37, 39)
claimed "zero regressions" over per-section drops their own snapshots show,
and round 2 found two more (wave 40's paragraph claimed it twice beside its
own declared −1; wave 26 had an undeclared −1) — the rule now is the
per-cell diff of two run dirs, never totals; the wave-49 red-square census
(179/89) did not reproduce and the committed predicate says 179/87; the
web denominator 317 for waves 31–33 was 302; "+17" was +12; "363
baselines" is 390 with the arithmetic shown; 886 citation-only line
changes across 359 files renumbered the tree's spec citations onto one
scheme (the drafts.csswg.org ED) in P2d, after the audit found ~60 wrong
section numbers and the sweep found the rest — S6's tree-wide re-validation leaves 27 residual (spec,§)
combinations and seven new ones from the comment sweep for round 2; the
tech-stack table was years stale; six STATUS "Open backlog" rows were fixed
but presented as open (struck through above); 87 `Status: Empty` README
stubs sat in folders holding 10–154 implementation files (deleted); the
real-applier floor moved 20/74/516 → **15/70/516** and dedicated applier
files 60/119/530 → **45/94/520** because facades that rendered nothing were
deleted, not because coverage was lost. Two instrument holes closed for
good: **column presence** (the 327-net once passed with its whole Android
column silently skipped; a missing or short platform column is now exit 7
in `test-all.sh`, a regression per skipped baseline in
`compare-screenshots.mjs`, `NATIVE_SHORT` in the section runner and a
per-test parity check in `assertPlatformColumns` — proven by mutation in
`test-all-guards.test.mjs` / `column-presence-e2e.test.mjs`) and **the
oracle before the gate** (the `_expect` spec oracle and its waivers were
unreachable behind the cross-platform gate's early exit and lived in
fixtures no gate ran; both blocks now report first and one enforcement
block fires the exits in documented order, and `--gate-set` runs every
fixture in `gate-fixtures.txt` so a waiver CAN go stale). Dead code: 215
tracked deletions in the retro tree — 92 source/test files (Compose 32,
SwiftUI 27, web 30, converter 3: zero-reference applier facades, the
unwired `CollapsedBorderConflict` on both natives, web's 10 phantom
registry names with their 30 unreachable triplet files, the converter's
reader stubs and `KeywordParser`), 87 README stubs and 36 orphan PNGs —
plus, inside live files, 31 Swift declarations and a 65-line
`containerDecision`, 333 dead web type exports and a 249 → 107-line
`core/` module, 19 converter declarations and ~40 byte-identical tokenizer
clones folded into `TokenizationUtils` behind a clone guard, and two Compose
test classes (20 tests) that pinned deleted code; the measured tail — 187
nested zero-reference Compose declarations (~1,319 lines) — is committed
at `tools/titan/results/retro-2026-09-04/p2a-compose-dead-remaining.json`.
Standing rules added to BACKLOG: an evidence pointer is a tracked path, a
gate cell or a snapshot field, never a session scratchpad, and every lane
artifact a later wave acts on is committed under
`tools/titan/results/<wave>-<lane>/`; "zero lost" is a per-cell diff;
every "PASSES on all three" gets a PNG check; the fixture net runs at every
gate; the snapshot's `artifact`/`reproduce` equal the gate run-id;
calibration runs carry a capture-hash check; suite sweeps are single-writer
and include the harness suites; `node_modules` is never committed; and,
from round 2, every "landed"/"not landed" sentence and every `path:LINE`
pointer in BACKLOG is re-checked against the FINAL tree at ship time (six
stale facts and 12 drifted pointers survived lane-time verification).
Suites on the integrated tree, single writer: converter 511 · web 1337 ·
compose 3121 · android-harness 116 · swiftui 1978 · web-harness 276 ·
tooling 1964, all 0 failures; `doc-staleness-check.sh` exit 0.

**Wave 50 (2026-09-14 → 15) — the device-free wave, measured on device.**
corpus-v6.16: web 1215/1379 88.1%, iOS 1089/1369 79.5%, Android 1077/1369
78.7%; **40 cells gained, 3 lost, 6 newly measured** (the retro-R13
unexclusions — denominator changes by the standing rule) over 4117 scored
cells with exact column parity, 30/30 sections at 48/48/48 on the first
attempt. The gate (`wave50-final`, 90 minutes on a quiet host) is the FIRST
device measurement since wave 49: the retrospective (PR #137, 17 failed
attempts on the starved host) and every wave-50 lane shipped without one,
so the per-cell diff attributes both at once, by mechanism. Twelve builder
lanes worked BACKLOG queue 0(a)/0(b)/0(d), 1(b)/1(c), 2(a)/2(b)/2(d),
3(a)/3(b), 4(b–d), 5(a)/5(g)/5(h), 6(b–d), 7(a)/7(e), 9(a)/9(b)/9(f) and
obligations #3/#4 with JVM/Catalyst/vitest pins on verbatim corpus IR,
corpus-simulated blast radii and PNG arithmetic on the frozen wave49-final
captures; eleven seam patches were applied (extractor: the declaration-
VALIDITY oracle, omitted-end-tag auto-close, the UA `<hr>` separator box,
root-scope html/body conflicts, the `<col>` placeholder drop; Compose: the
::after text fold, the §10.3.9 shrink-to-fit predicate, the element-level
containing block, the cross-block line-clamp census, the placeholder-floor
band; iOS: overflow clip INSIDE the transform; web harness: UA boxless
displays; scorer: the displacement-aware degenerate probe, DISARMED) and
three parked with reasons (br-clear fold, Compose text-shadow σ, ref
body-background instrument). Seven skeptic lanes re-derived every claim
with executed repros — 138 repros, 57 defects, 11 must-fix — and found
what device-free building hides: the Compose suite RED on one source-scan
pin a seam had broken; B2's 9-test blast radius was 22 tests; B7's "+3" was
+1 certain / +2 conditional on a baked rule painting (shift-only replays
0.9491/0.9495); B7's table patch byte-for-byte subsumed by B4's; a 176-line
Compose file with zero callers (deleted); a gate-set oracle waiver left
STALE by the iOS clip fix; a seam-S2 census that missed its second carrier;
three lane directories with no narrative. Six fix lanes over two rounds
applied every prescription, writing the measurement where a briefed number
did not survive it. **On device, every skeptic-replayed prediction landed
except one**: angle-units-001 ×3, gradient-hue-direction ×3 (the `<hr>`
rule PAINTS on both natives — 0.62 → 1.000 / 0.997 / 0.9973),
contain-html-overflow-002 ×3 at the -001 sibling's exact scores, the table
duplication class +7, broken-symbols +2, descriptor-suffix +3
(unpredicted), position-relative-006, clip-path-contentBox-1d/-1e,
line-clamp-006/-007 and all five ::after cells on Android; the retro's own
R1/R2/R3/R6 gains (currentcolor-001/-002, box-sizing-026,
css3-transform-scale-002, the rotate3d family) confirmed. The miss:
block-ellipsis-032 Android 0.9451 → 0.9397, still f. **The 3 losses** —
css-tables percentage-sizing-of-table-cell-children-003/-004/-006 Android,
the green `overflow-y:auto; height:100%; min-height:100px` table-cell child
now 0-tall — were bisected on device in four runs down to "not the retro's
Compose code, not wave 50's, not the IR, not the harness source", a
conclusion **wave 51 overturned**: the cause is retro R2's percent clamp
dropping the min-height floor in Compose's intrinsic pass (the row-height
query saw 0), fixed and proven on device with the installed APK's sha1
verified against the build; the wave-50 A/B runs had recorded no install
evidence (BACKLOG 0(z), `lost-cells-bisection.json` `_wave51_correction`).
Fixture net: exactly the pre-announced
exits — 17 stale ledger lines and 3 stale nested-transforms waivers
deleted, radius-overflow-transform passing on iOS — plus two iOS exit-4s:
blend-isolation 003_wrapper (0.9492) was a real defect, FIXED — SwiftUI's
`.blendMode` propagates to every leaf so a `mix-blend-mode` box blended its
own glyphs against its own background; `BlendModeApplier.swift` now
composites the group first (compositing-1 §3.1/§5.1), pinned on a Catalyst
raster byte-identical to the simulator's; Sepia_Translucent (0.9931 / Δpx
17 %) was NOT a render change — the live iOS raster is (95,117,129), the
src-over composite the 2026-08-28 ledger already recorded, and the retro
had deleted its two ledger lines after re-scoring a committed iOS PNG that
never matched the live render; both lines are restored with live numbers
and iOS__006 re-baselined to what the code declares (fix open, BACKLOG
6(x²)); 35 visual-test baselines refreshed after measuring
each against its committed version and the web render and inspecting the
crops (30 of 33 native PNGs moved TOWARD web; 046_Perspective_Rotate moved
on all three from a trapezoid to the spec-correct rectangle — `perspective`
is the element's OWN property and applies to children, so the old three-way
agreement was a degenerate pass). Instrument findings that outlive the
wave: the pass column is **35/100 degenerate** by a committed, seeded,
hand-verified sample (Wilson [0.264, 0.448],
`tools/titan/results/wave50-B12/handverdicts.json`); the displacement-aware
veto measures precision 0.93 / recall 0.37 on it and ships disarmed — the
campaign stops pursuing a scalar veto over the pass column; 42 captures are
a single uniform colour against an inked reference and still score as
renders (up to 0.9959), so the blank-capture guard is re-keyed on uniform
colour; text-decoration-inset-025 Android's "9470 px canvas" is a fully
transparent BLANK capture, the only one in the corpus; the "Android
over-blurs box-shadow 2.4×" row attributed a dead file and does not
reproduce (struck above). Gate tooling is code now:
`tools/titan/gate-driver.sh` and `tools/titan/score-gate.mjs` (per-cell diff,
pinned; reproduces corpus-v6.15's +32/0 from history). Suites on the
integrated tree, single writer: converter 526 · web 1337 · compose 3228 ·
android-harness 116 · swiftui 2008 · web-harness 282 · tooling 2040 (4
skipped) · IR conformance green; `doc-staleness-check.sh` exit 0.

**Wave 51, PR 1 (2026-09-15 → 16) — the lost cells were runtime code
after all.** corpus-v6.17: web 1215/1379 88.1%, iOS 1089/1369 79.5%,
Android 1080/1369 78.9%; **3 cells gained, 0 lost, 0 movers** against
wave50-final — exactly the three css-tables cells wave 50 lost, back at
their wave-49 score. The wave opened with the full gate on the unmodified
wave-50 tree (`wave51-open`, quiet host, 30/30 at 48/48/48 first attempt,
fixture net exit 0 on all 8): **0 gained / 0 lost / 0 movers over 4117
cells**, so the pipeline is deterministic run-to-run on this host, wave
50's post-gate ledger and baseline edits and its iOS blend fix are
confirmed on device, and the three lost cells reproduced byte-for-byte.
Cause, read from the code and then proven: retro R2's `PercentSizeClamp`
routes a percent axis carrying a min/max through one `Modifier.layout {}`
block, and Compose answers an intrinsic query for such a block with the
child's raw intrinsic, so `TableApplier`'s row-height query saw 0 for the
content-less `overflow-y:auto; height:100%; min-height:100px` cell child
where the pre-R2 `heightIn(min = 100)` SizeNode answered 100. The min/max
SizeNode is now chained inside the clamp on both axes (inert at measure
time, the floor at intrinsic time), pinned by mutation. Verified on device
BEFORE the gate with the installed `base.apk` sha1 checked against the
build — control renders the wave-50 red, the fix renders the wave-49 green
byte-for-byte, the R2 gain (pairs-01 PW_Background_Sizing_04, 300×80) is
kept — and then by the full `wave51-fix` gate (30/30 at 48/48/48, fixture
net exit 0 ×8). **The wave-50 bisection that "excluded" runtime code was
wrong**: its four A/B runs recorded scores only, no install evidence, and
two contradicted the code; the record carries a correction and BACKLOG a
new standing constraint (a device A/B records the installed APK's sha1).
Suites on the PR-1 tree, single writer: compose 3232 · android-harness
116 (the converter, web, swiftui, web-harness and tooling suites are
untouched by this PR and run in CI); `doc-staleness-check.sh` exit 0.

**Wave 51, PR 2 (2026-09-16) — `align-items` stops moving a non-flex
block's content on Android (BACKLOG 9(g)).** The block-flow fallback Box
mapped `align-items` onto its `contentAlignment`, so `end` placed a block's
content bottom-right and `center` centred it, where CSS gives the property
no effect outside flex and grid; the Box is TopStart unconditionally and
the callerless mapping is deleted. Landed as its own PR before the label
chrome PR so the gate records a runtime fix, not a side effect. Measured
on device on `fixtures/fidelity/layout.combos.json`, three platforms,
before → after: Layout_C01_AlignContent iOS-Android 0.9018 → 1.0000,
Layout_TextBlock iOS-Android 0.8911 → 1.0000 and Android-web 0.8912 →
1.0000; no other component moved. C01's remaining Android-web 0.9067 is
web's label spill, the label PR's half. Pin `BlockBoxAlignItemsTest`,
mutation-proven; compose 3232 · android-harness 116 on the PR tree;
`doc-staleness-check.sh` exit 0.

**Wave 51, PR 3 (2026-09-16 → 22) — the harness label is capture-frame
chrome on all three platforms.** The debug label every capture carries
used to be composited INSIDE the styled component, so the element's
blend, opacity, clip, transform, filter and alignment moved or recoloured
it and the three platforms disagreed about a mark that is not CSS (14
web-label-spill fidelity rows, iOS truncating it at the box edge, Android
clipping it under filters and truncating it at the content width). It is
now drawn by each capture app as a sibling layer over the capture root at
(8,6) in the pad band, the plain component name truncated to the frame
width, gated by the existing WPT/composed flags, and its composited byte
is (174,174,180) on all three — the natives at alpha 179/255, web at CSS
alpha 0.706 because Chromium rounds alpha to 8 bits (the 179/255 spelling
composited one LSB dark; a puppeteer raster test pins the byte). The
runtimes render no label. Built by four disjoint-ownership lanes,
reviewed by three per-platform skeptics with executed repros (the web
colour parity was found vacuous and fixed), polished, then measured:
the refresh's measure run returned exactly the predicted exits (exit 5
naming two `Edge_GradientWithRadius` ledger lines, deleted, 12 → 10; then
relocation regressions), 390 review sheets were inspected (385 clean, 5
flagged and adjudicated as pre-existing Android capture resampling on
blurred-shadow stems and a re-anti-aliased rotated edge), all 390
baselines were refreshed, the gate set is exit 0 on all 8 fixtures and the
positional tripwire over the committed PNGs is 136/136 (6/136 before the
refresh). Fidelity, measured on 18 combos/pairwise fixtures: all 14
spill rows to ≥ 0.997 on both web pairs, 38 rows moved on some pair,
none down. Corpus impact zero by construction (TITAN captures run under
the flags that suppress the chrome). Design, reviews, lane reports,
skeptic verdicts and the refresh record are in
`tools/titan/results/wave51-A/`.

**Wave 52 (2026-09-25 → 10-06) — twelve lanes, and a ship that stopped
itself.** corpus-v6.18 (`tools/titan/results/corpus-v6-18.json`): web
1229/1372 89.6%, iOS 1119/1362 82.2%, Android 1111/1362 81.6% (corpus-v6.17:
1215/1379 · 1089/1369 · 1080/1369); **102 cells gained, 8 lost, 0 newly
measured, 21 unmeasured-now** against wave51-fix over 4096 scored cells
(`wave52-ship`, commit aaf676c5). The wave opened with the full gate on the
unmodified wave-51 tree (`wave52-open`, quiet host, 30/30 at 48/48/48 first
attempt, fixture net exit 0 ×8): **0 gained / 0 lost / 0 movers over 4117
cells**, the third deterministic gate in a row. Twelve builder lanes (PLAN:
`tools/titan/results/wave52-plan/PLAN.md` §1–§2), each followed by an
executed-repro skeptic and a fix pass, ran on the opus model as file-driven,
resumable workflows after three fan-outs died on the usage limit — and the
resumed starts found real defects in the killed starts' uncommitted code (L2
had applied the body margin twice). The two must-fix findings still open at
compile time were closed first (L6's two-line border band mirrored the inner
line; L11's gate-list hunk would have landed a red pair), then 35 seam
patches and cross-lane hunks went in in one ordered pass
(`integrate-seams.sh`, c565d2e3). By lane: **L1** the converter resolves
`display-p3-linear` / `a98-rgb-linear` / `rec2020-linear` (no transfer
decode, css-color-4 §10.2) and the view-transition bake stamps a frame ring
on fractional boxes; **L2** composed canvases — inline-axis overflow cropped
at the viewport instead of painting into the 16 px frame (Fix A), one owner
for the body margin, the root-stack fold, the UA margin of hoisted roots;
**L3** failure-indicator ink — `display: contents` unboxes floats, the
baked-layout guard reads the real signature instead of any authored width +
height, a spanner's abspos descendant finds its containing block on iOS;
**L4** backface culling under `preserve-3d`, Compose `transform: inherit`,
the containing-block-level port of percent margin/padding (its four
`abspos-auto-sizing-fit-content-percentage` Android captures byte-identical
to the opening gate, as required); **L5** the extractor's cascade —
importance, the declaration splitter, the layered path, Selectors-4
specificity in the merge, invalid values no longer shadowing valid ones,
scientific-notation angles; **L6** the Compose korean counter-style twin,
the Compose far-edge border band of a too-short multicol float box painted
inside the box (paint-clamped; the box stays 3–5 px short), author
`@counter-style` resolved by the bake, the outside-marker hang,
armenian-008's natives back on the
font-parity refusal list; **L7** static position (Android grid §9.2
alignment — 16 cells to 1.0000 as predicted — iOS flex, last-baseline);
**L8** `ch` in the face the label paints and along the upright inline axis,
the upright run's §7.3.1 budget, `<col width>` harvested, a zero used box
paints no UA widget; **L9** the hanging-punctuation fold (F1, CSS-correct
for a non-hanging UA, not hanging punctuation itself; its one carrier
fell, below), the Swift glyphless ring, a
drawn ellipsis on soft-wrapped clamps, clamp-aware line breaking, the
soft-hyphen pre-break; **L10** iOS percent `flex-basis` on the nowrap path,
negative main-axis margins in the flex line's outer sizes, fractional
gap-decoration band shares snapped as Chromium snaps them; **L11** `all`
keeps the declarations written after it, on all three runtimes, and
post-load extraction can introduce `color`; **L12** the instrument. L6's
request to tag seven valid cssom tests not-applicable was deferred — up to
21 scored cells (13 passing) could have left the denominator, or moved on
re-extracted fixtures, in the same gate as the cssom work (BACKLOG,
Instrument decisions pending). **The instrument change was calibrated
before any render change was scored**: an absence-only stamp (a pass that an inkless capture
would also receive, because the reference is nearly blank, leaves the
denominator — 19 cells, 7 tests) and a CANVAS_REV re-freeze (canvas
background on `:where(html)` only; the UA body margin when the test declares
one and the reference does not — 1412 references cloned byte-identical, 23
re-rendered, 8 of them off the plan's list), scored on IDENTICAL captures
(`wave52-calib` = the opening gate's 4305 PNGs re-scored, 88 moved cells all
attributed): 13 gained, 8 lost, 19 unmeasured. All of it was pre-registered
in PLAN §10 before the closing gate, including the six losses PLAN §1 had
not foreseen (its "lost must be exactly 2" named only the two
`flex-gap-decorations-033` natives, and did not survive the calibration):
`display-contents-root-background` ×3 (P ≈1.0 → f 0.534–0.5355) and
`column-span-during-transition-doesnt-skip` ×3 (P 0.9879 → f) — the old references were erased or degenerate, the new ones
show what Chrome paints and the runtimes do not (BACKLOG 0(ac), 0(ad)).
**The first closing attempt stopped the ship.** `wave52-final` (308d11f0;
30/30, every column full, fixture net exit 0 ×9) scored 99 gained / 13 lost
— five outside the pre-registered eight (`counter-reset-reversed-nested`
ios/android, `hyphens-manual-011` / `-012` / `-manual-inline-011` android
0.9811 / 0.9811 / 0.9739 → 0.8925 / 0.8983 / 0.8842), so the adjudication
failed and nothing shipped. Both causes were older defects the lanes had exposed, fixed at the root (aaf676c5;
`wave52-gate/_note.md` §2): Android measured `ch` as a rasteriser's number —
a hinted `Paint()` through `measureText`, which ceils the run, so 19 instead
of 19.2 at 32 px monospace; the `10ch` box held nine glyphs and L9's
soft-hyphen pre-break, correct for the box it was given, broke one
opportunity early; `ch` is now the font's advance (`getRunAdvance`, linear
sub-pixel metrics) — and both natives drew a list marker on an `<li>` the
author made `display: block` (css-lists-3 §3.1: the marker follows the box)
— L6's hang had only moved that stray marker from ink columns 57–65 to
38–49. Three section probes, each under a byte-identity control that reports
0 changed on identical captures and 747 leaks across the lanes' own changes
(web 0 of 336 captures changed, iOS only the five `<li>`-display documents,
Android only carriers), settled how the now-exact `ch` box meets the pixel
grid: the first caught Compose's round-to-nearest putting `32ch` = 655.2
device px at 655 and wrapping `block-ellipsis-023/-024` android early; the
second caught the over-correction — a strictly-above snap grew an exact 315
px to 316 and cost `ch-units-vrl-003/-004` android their pass; the shipped
rule rounds a `ch`-derived length up only when it is off the grid (third
probe against `wave52-final`: f → P 6, P → f 0). Nine mutations, each killed
by exactly its named pins (`wave52-gate/closing-fixes-mutations.log`). **The
gate of record**, `wave52-ship` (installed APK and `.app` hashes equal to
the third probe's): gained 102 = 13 instrument-only + 89 render (web 18 ·
iOS 35 · Android 36, against PLAN §10's HIGH + MED-HIGH estimate of roughly
+19 / +27 / +26); lost 8, exactly the pre-registered eight; unmeasured-now
21 = the 19 stamps + armenian-008's two natives; scored against the
calibration run, the render lanes lose 0. **Every flipped cell was looked
at** against its reference (six reviewers, 26 cells to a second adversarial
reader, two verdicts overturned, one in each direction;
`wave52-gate/cell-review.json`): **91 faithful gains, 11 degenerate, 8
honest fails** (no suspect reference). The 11 pass on a wrong picture and
are recorded, never claimed: `anchor-position-multicol-007` android (the
forbidden red anchor still drawn) and `contain-inline-size-bfc-floats-001`
×2 (the bar below the third float), both pre-labelled by L2;
`counter-suffix` ×2 (the `dir=rtl` lists have no markers);
`hyphens-out-of-flow-001/-002` and `hyphens-span-001` android (hyphens
missing and the word broken at a character — only `-002`'s boxes 1, 2 and 7
hyphenate — while the box width now matches the reference; `-001` / `-002`
already passed in the first attempt, `hyphens-span-001` flipped with
aaf676c5);
`s-11-1-1b-006` ×2 (the square 5 px high — reviewers' guess: a
`display: table` body laid out as blocks); and the ring-fenced `filter-effects/backdrop-filter-basic-blur`
ios, f 0.9469 → P 0.9526 through L2's generic frame crop while its filter
boxes sit 24 px right of the reference (web P 0.9943 → 1, Android f 0.899 →
0.904) — reported as measured. `counter-reset-reversed-nested` ×3 still
passes at 0.9506–0.9509 on a flat list with wrong counter values. Tripwires
(first attempt and gate of record alike): frame-ink overrun-right 208 → 0
and overrun-left 84 → 1 (one pixel, cell unchanged at P 0.9981), the frame
ring on exactly the four fractional-box tests, blank captures 45 → 43 (L4
un-blanked the two `composited-under-rotateY-180deg-preserve-3d` natives).
Prediction misses,
read from the gate's watchlist block against
`wave52-plan/ORCHESTRATOR-TODO.md` §5: `block-ellipsis-032` android (L9,
MED-LOW) rose 0.9397 → 0.9457 and stayed f — the cell wave 50 also missed;
`ch-units-vrl-005/-006` (L8, iOS MED-LOW, Android LOW) rose to 0.942 /
0.9347 and stayed f; `hanging-punctuation-inline-001` ios, where L9's F1
replay predicted a dip to 0.9685 with no flip, fell 0.9756 → 0.9555 — nearly
three times the predicted drop, 0.0055 above the line (Android landed on its
prediction, 0.9452 for 0.9454); L10's `flex-gap-decorations-046` android,
predicted to rise, fell P 0.996 → P 0.9947; L10's snap movers
(`flex-gap-decorations-024/029/030/034–037/050`), predicted ≤ 0.0014, moved
+0.0037 … +0.013 (all upward, not separable from L2's Fix A on the same
tests); L2's frame-ink tripwire, predicted 0 / 0, measured 0 / 1 (above);
L2's DEGENERATE pre-label on
`flex-gap-decorations-034` ×3 was wrong in the honest direction
(pixel-identical to the reference); `s-11-1-1b-006` ×2 (L2, MED) and
`counter-suffix` ios (L6, MED, with an unpredicted Android twin) flipped as
predicted and landed degenerate. Unpredicted faithful gains:
`collapsed-border-{sideways-rl,vertical-lr,vertical}-rtl-overflow` web ×3
0.8733 / 0.8741 / 0.8733 → 1.0 (L2; the table had sat 60 px left),
`cross-fade-target-alpha`
android (Fix A's crop), `hyphens-auto-last-word-001` ios (f 0.9032 → P
0.9991, on L8's M-A mover list), and
`hyphens-auto-010` / `hyphens-punctuation-001` android from the closing `ch`
fix. Three device A/B exclude arms ran after the gate (23:28 → 23:58 UTC,
each built, its installed `base.apk` sha1 / `.app` digest matched against
the build, the tree restored; `tools/titan/results/wave52-gate/ab-{t5,ma,f1}.txt`)
and decided what the include arm could not: L6 T5's outside-marker hang
is what flipped `counter-suffix` on both natives (degenerate — the RTL
lists still have no marker) and moved 18 more list cells up, 2 down, none
across the bar; L8 M-A's measuring face is what flipped
`hyphens-auto-last-word-001` ios (f 0.9032 → P 0.9991) and, with the
closing `ch` fix in both arms, the four Android hyphens cells, at the price
of −0.010 on `hyphens-manual-inline-012` android and −0.003 on
`ch-units-vrl-003` / `-004` (still P); L9 F1's fold is confined to its one
carrier and is what moved `hanging-punctuation-inline-001` (ios P 0.9756 →
P 0.9555, android f 0.9495 → f 0.9452) — kept, as the CSS-correct fold with
no flip either way, against the lane's own "drop it if the arm confirms
the drop" (docs/BACKLOG.md 4(f) records the decision and the thin iOS
pass). Harness: the capture and gate scripts no
longer kill emulators, test browsers or web-port listeners they did not
start — a developer's own server was
listening on the default web port :3000, which `test-all.sh` and
`section-runner.sh` freed with `kill -9` and a gate would have killed
(308d11f0, `web-port-guard.sh`: a foreign holder is named and left alone,
the default port moves to 3300–3399, an explicit one exits 2), and
`gate-driver.sh` had stopped every emulator and test browser on the host
(20acb531, `own-processes.sh`: only recorded pids and browsers whose cwd is
inside the checkout). Two host-wide stops remain in the gate path —
`./gradlew --stop` and the adb-timeout `pkill -9 -x adb` (BACKLOG
Known-broken). Suites on the shipped tree: converter 551 · web
runtime 1361 · web-harness 321 · compose 3393 · android-harness 159 ·
swiftui 2147 · tooling 2266 · IR conformance valid; the ios-harness XCTest
scheme (30 tests) could not run under Xcode 26.6 and, under the Xcode 27.0
the host moved to the next day, runs with 17 passing and 13 blocked by a
simulator file-permission denial on `~/Documents` (BACKLOG Known-broken). Lessons that
outlive the wave: a pre-registered lost list is what made five real cells
visible among thirteen; a correct change that exposes an older defect is
fixed at the older root, not reverted; a probe licenses an assembled result
only under a control that has been seen to fail; a pixel snap is a choice
between two failures, and the probes measured both; and a score is still not
a look — 11 of 102 gains are degenerate. Gate record and every artifact:
`tools/titan/results/wave52-gate/`; open items: `docs/BACKLOG.md`.


**Wave 53 (2026-10-06 → 10-07) — verification-first on a new toolchain,
five lanes, two pre-registered reverts.** corpus-v6.19
(`tools/titan/results/corpus-v6-19.json`): web 1232/1372 89.8%, iOS
1125/1362 82.6%, Android 1115/1362 81.9% (corpus-v6.18: 1229 · 1119 · 1111);
**13 cells gained, 0 lost, 0 newly measured, 0 unmeasured-now** against
`wave53-open` over 4096 scored cells (`wave53-final`, tree 77fe41e8; 13
movers ≥ 0.005, 365/365 must-not-move cells within 0.002, the adjudicator's
R1–R5 hold, the union control holds with 0 leaks). The wave opened by
re-measuring the shipped tree on the host's new macOS 27.0.1 / Xcode 27.0 /
iOS 26 stack: `wave53-open` = 0 gained / 0 lost / 0 movers / 0 newly
measured / 0 unmeasured-now against `wave52-ship` and fixture net exit 0 ×9
— native captures and the per-test IR byte-identical, web captures
pixel-changed by small glyph-AA deltas (the OS rasterizer), 22 cells moved
by ±0.0001. Then five lanes on the shared tree (disjoint ownership, 13 seam
hunks, 11 unit commits landed in a pre-registered order): L1 — the extractor
keeps a nested `<ol>` inside an `<li>` and counter-bake walks it
(`counter-reset-reversed-nested` ×3 P 0.95 → 1 / 0.9989 / 0.9852, the list
now 3 / 2 / 11 / 9 / 8 / 1 as the reference); L2 — a space-less run carrying
U+00AD is a soft-wrap opportunity on both natives and an out-of-flow member
inside a word no longer splits the fold (`hyphens-span-001` /
`hyphens-out-of-flow-001` iOS f → P 0.9968 / 0.9971; the three Android
hyphens cells DEGENERATE → faithful, "high-/way" in every box); L3 — a
`display: contents` root's background-image layers reach the canvas on all
three platforms (`display-contents-root-background` ×3 f 0.53 → P ≥ 0.9989,
`background-attachment-margin-root-001` / `-002` ×3 f 0.34–0.45 → P ≥
0.9994) and the `display: table` body gets the CSS 2.1 §17.2.1 anonymous-cell
fixup on the web and SwiftUI canvases (`s-11-1-1b-006` web P 0.9941 → 1, iOS
→ 0.9992, square at y56–75); L4 — a flow-root beside floats takes the gap
the floats leave on both natives (`contain-inline-size-bfc-floats-002` f →
P 0.9985 / 0.9974; `-001` and `display-flow-root-002` DEGENERATE →
faithful); L5 — the gate path stops only its own Gradle daemons and adb
server, `smoke.sh` follows the port guard and builds the Tier-5/11 fixture
JSONs it had never built, and the ios-harness XCTest reads its files as
bundle resources (30/30 under Xcode 27, was 17/30). **The probe reverted two
units under the plan's own rules** (`wave53-probe`, 20 sections): L3's
Compose table-body fixup (its pre-declared probe row: a 40-px square — an
extra empty cell) and L1's RTL-marker bake (the geometry row
`counter-suffix android` printed WRONG — the baked markers on the wrong rows
in the picture — while SSIM rose 0.9547 → 0.9793; the unit's bidi-lines
gains went with it). Both decisions were pre-registered for the closing
gate (predictions withdrawn, cells held to must-not-move, carriers
withdrawn) and shown to fail on the probe tree itself. Every flipped or
moved cell was looked at: 13 gains FAITHFUL, 11 movers FAITHFUL, 2 movers
still failing as pre-registered (`hyphenate-character-001` / `-003`
android: right breaks, wrong hyphen glyph). Fixture net exit 0 on all 9 gate fixtures. The all-then-color baselines seeded for that net were WITHDRAWN before the ship: the label-chrome tripwire (`tools/visual/label-chrome-tripwire.test.mjs`) found three of its six canvases without the harness label on ANY platform (437 / 369 / 293 glyph px ground, one count per stem name). Wave 54 (L7) traced the cause to the ORACLE, not the chrome: the three canvases are containers / a text root, which the capture contract (`docs/DYNAMIC_CAPTURE.md` §5) labels with NO chrome; the `all` reset never reaches the chrome on any platform. The tripwire learned the contract's "iff" and the baselines were seeded in wave 54 (c941633e); the wave-54 closing gate compared the fixture against them. Suites on
the shipped tree: converter 551 · web runtime 1369 · web-harness 330 ·
compose 3428 · android-harness 168 · swiftui 2192 · tooling 2291 ·
ios-harness XCTest 30/30 · IR conformance valid. Lessons that outlive the
wave: a replay composited onto the web picture cannot predict native row
assignment — an upstream bake that positions runs needs a device probe
with a geometry gate before the closing gate; a section-wide component-id
counter gives every bake a wire shadow over the rest of its section
(the control now names it as "renumbered"); a hygiene probe on a shared tree
measures the union of the lanes, and is read with the union carrier set.
Gate record and every artifact: `tools/titan/results/wave53-gate/`; open
items: `docs/BACKLOG.md`.

**Wave 54 (2026-10-08 → 10-09) — seven lanes, probe-then-ship in two stages,
one geometry revert, three A/B arms.** corpus-v6.20
(`tools/titan/results/corpus-v6-20.json`): web 1243/1372 90.6%, iOS
1131/1362 83.0%, Android 1128/1362 82.8% (corpus-v6.19: 1232 · 1125 · 1115);
**30 cells gained (web 11 · iOS 6 · Android 13), 0 lost, 0 newly measured, 0
unmeasured-now** against `wave54-open` over 4096 scored cells
(`wave54-final`, tree ef20c977, 30/30 sections on attempt 1 — css-cascade
43/43/43, every other section 48/48/48; 51 movers ≥ 0.005, none downward;
669/669 must-not-move cells unmoved, 27 gating predictions missed 0, the
adjudicator's R1–R5 hold, the union control holds with 0 leaks). The wave
opened on an unchanged host: `wave54-open` = 0 gained / 0 lost / 0 movers
(none even at |Δ| ≥ 0.00005) / 0 newly measured / 0 unmeasured-now against
`wave53-final`, every capture on all three platforms and every wire document
byte-identical (1435/1435 each), fixture net exit 0 ×9. Then seven lanes on
the shared tree (17 revert units and 8 seam hunks landed in PLAN §4's
pre-registered order, a combined-tree skeptic's fix pass on four of them,
L7's seed after the probe): L1 — the bidi bake emits a padded bake root with
`padding: 0`, so Compose, which anchors absolute runs at the content box,
stops shifting every baked run by the padding (P, CSS 2.1 §10.1), and RTL
list markers are baked as runs owned by the bake ROOT, so on Compose they
take the root's absolute mount instead of the `<li>`'s Column cursor (M′:
`counter-suffix` android P 0.9547 → 0.989, web 0.9818 → 1, iOS 0.9802 →
0.9873, "foo .1 / bar .2 / foo .א / bar .ב" as the reference where wave 53's
item-owned runs landed one run height (20 px) low; `bidi-lines-001`
android f 0.8934 → P 0.9629); L2 — the anonymous table forest of a
`display: table` body paints
no fabricated cell stroke on Compose and each cell hugs its column's
max-intrinsic width (TB-android, CSS 2.1 §17.2.1 / §17.5.2: `s-11-1-1b-006`
android P 0.9944 → 0.9983, one square at x24–43 rows 56–75 where wave 53's
reverted fixup drew an extra empty cell); L3 — `hyphenate-character` on
three platforms: the reader keeps `""` and decodes css-syntax-3 escapes (U1,
a value change inside the existing string variant, no freeze event),
Compose's pre-break fold and SwiftUI's line breaker paint the declared
string (U2-android / U2-ios; SwiftUI also stops re-wrapping a line that
overflows only by its own hyphen), the extractor's `<br>` that ends an
interleaved text line is 0 px, not a 20-px blank line (U3, 54 brs in 18
documents, CSS 2.1 §9.5), and a line-start `<br>` takes its host's declared
line box (U3b, §10.8) — eight hyphenate-character gains (`-001` web / iOS /
Android f 0.935 / 0.9287 / 0.9301 → P 0.985 / 0.9611 / 0.9802, `-003` f
0.8812 / 0.9337 / 0.9292 → P 0.9825 / 0.957 / 0.9792, `-004` web / Android f
0.9249 / 0.905 → P 0.9832 / 0.9774), each retired from
degenerateByConstruction by adjudicate R6 on "→ GEOMETRY OK", while U3's
blank-line removal flipped `clip-path-filter-order` ×3 (f 0.8586 / 0.8578 /
0.8406 → P 1 / 0.9978 / 0.9548), `balance-grid-container` web (f 0.9207 →
P 1) and `backdrop-filter-clip-rect` / `-edge-clipping` / `-paint-order`
android (f 0.9315 / 0.929 / 0.929 → P 0.9559 / 0.9533 / 0.9533) and lifted
the four `block-ellipsis` web cells (P 0.9735–0.9868 → 0.998–1); L4 — a pure
containing-block rule table (contain layout / paint / strict / content, a
non-empty filter or backdrop-filter, will-change of those) OR-ed into the
hoist's one choke point on Compose (`CanvasRootHoist`) and SwiftUI
(`FixedHoist`), a fixed box hoisting to the canvas only with an inset
(OOF-android / OOF-ios, CSS Positioned Layout 3 §3.1: `contain-content-003`
android f 0.9405 → P 0.9967, `backdrop-filter-containing-block` iOS /
Android f 0.7955 / 0.7506 → P 0.9987 / 0.9977, and eight passing cells
DEGENERATE → faithful, the red square beside or under the green one gone —
`position-relative-003` / `-004` and
`change-insets-inside-strict-containment-nested` iOS / Android P 0.9594 /
0.9589 → 0.9974 / 0.9967, `static-fixed-inside-abspos` P 0.9841 / 0.9835 →
0.9974 / 0.9967), and a zero-extent flex gap keeps its position so its
column-rule segments paint (GAP-android / GAP-ios, css-gaps-1:
`flex-gap-decorations-033` iOS / Android f 0.94 → P 0.9993 / 1); L5 — the UA
heading face on Compose, the twin of the Swift rule (`UAElementFontRule`:
h1…h6 and sub / sup applied before `DynamicValueResolver`, so `em` / `ch`
resolve against the UA face; GO-SMALL, U2-ios held:
`block-in-inline-015-print` android f 0.9489 → P 0.9986); L6 — the web
runtime moves a paint-inert out-of-flow member that splits a word under
`hyphens: auto` after the re-joined word (W1, css-text-3 §5.1:
`hyphens-out-of-flow-002` web f 0.9411 → P 1, every box "high-/way") and the
web harness's composed canvas puts one collapsed space between the
inline-level roots the extractor stamped `ws-after` (RS, CSS Text 3 §4.1:
`box-sizing-007` / `-008` / `-022` web f 0.9036 / 0.8943 / 0.9442 → P 0.9854
/ 0.9741 / 0.9725, thirteen more box-sizing web cells P 0.9538–0.9713 →
0.9725–0.9843, two boxes side by side where the open capture had one wide
box); L7 — the label-chrome tripwire learns the capture contract's "iff"
(`docs/DYNAMIC_CAPTURE.md` §5: containers and text roots carry no harness
label; a structurally verified exempt manifest,
`tools/visual/label-chrome-exempt.json`) and the all-then-color fixture's 18
baselines are seeded, byte-identical to the wave-53 capture (390 → 408
baselines, tripwire 154/154). **Probe-then-ship in two stages.** Stage 1
(`wave54-pre`: CSS2, css-counter-styles, css-tables, css-text) measured the
three units that re-do wave 53's reverts — P, M′, TB-android — first: rules
1–3 fired 0, 0 leaks, gating geometry 9/9 PASS, all three KEPT. Stage 2
(`wave54-probe`, 26 sections: 31 gained, 0 lost, 0 downward movers) took
three decisions with their pictures looked at (PLAN §10 item 7):
**CBB-android REVERTED under rule 4** (8deddc19) — content-box out-of-flow
percentages sized against the content band (CSS 2.1 §10.2) improved
`backdrop-filter-nested-border-radius-clip-3` android (f 0.9574 at open, P
0.9668 at the probe) but its gating row printed GEOMETRY WRONG, green
(36,36,215,115) vs ref (36,36,235,135), so the pass would have been exactly
the degenerate one the geometry gate exists to refuse; L3's two iOS floors
RESTATED, the units kept (rule 3 fired on `hyphenate-character-001` / `-003`
iOS at P 0.9611 / 0.957 vs a 0.965 floor — replay magnitudes missed by ~0.02
on faithful pictures; re-gated on P with GEOMETRY OK, a 0.95 floor and
must-not-fall vs the probe, which the closing gate held to four decimals);
and the `block-ellipsis-002` android control, pinned on the base picture's
wrong line, restated to the measured one. The closing gate's instruments:
geometry gating 30/30 PASS, control 112/112 PASS, report 27/36 (the 9 FAILs
pre-registered "expected WRONG until the target is fixed"), CBB-android's 7
withdrawn keys FAIL as they must; probe-readout rules 1–3 fired 0, leak
signals 0; control web 1395/1435 identical + 40 carriers, iOS 1416 + 19,
Android 1404 + 31, wire 23 content-changed + 15 renumbered, 0 outside the
carriers; the probe → final differential is exactly the eight CBB-android
carriers back toward base (nested-clip-3 android P 0.9668 → f 0.9574 the
taken-back flip) and nothing else; red-square census PASSING red 156 (web 22
/ iOS 62 / Android 72) over 86 tests and FAILING red 59, from wave53-final's
164 / 62; installed builds MATCH on both platforms at the corpus launch, the
iOS .app digest byte-identical to the probe's (no Swift change since). Every
gained and moved cell was looked at, then an adversarial second reader
re-read 29 of them (`final/cell-review.json`): gains **FAITHFUL 26 ·
DEGENERATE 4**, all four pre-registered and not counted as earned
(`scope-pseudo-element` web f 0.9353 → P 0.9629, bullets for the `::marker`
"M" and the B/Foo wrap; `contain-content-011` android f 0.9284 → P 0.9849,
"25" for "17"; `position-absolute-semi-replaced-stretch-other` web f 0.941 →
P 0.9965, "abel"; `hyphenate-character-002` iOS f 0.9261 → P 0.9534,
TextKit's emergency breaks); movers **FAITHFUL 36** (the review's eight
DEGENERATE → faithful among them are the L4 cells, a floor: `expectations.json`
also registered the thirteen box-sizing web movers and `-stretch-input` web
DEGENERATE at open), **DEGENERATE 4** (pre-registered: `counter-suffix`
android rows 5–6 and iOS rows 3–6, `block-ellipsis-002` iOS P 0.9813 →
0.9928, `bidi-lines-002` android P 0.9534 → 0.9818), **HONEST_FAIL 11**
(still f, none moved down; four Android ones now carry the bold UA heading:
`counter-list-item` 0.7307 → 0.785, `text-decoration-color` 0.6164 → 0.672,
`backdrop-filter-border-radius-change` 0.5977 → 0.6397,
`-corner-shape-change` 0.4904 → 0.5296). The readers agreed on 28 of 29; the
one disagreement, `hyphenate-character-004` iOS f 0.9134 → 0.9477, is a
FAITHFUL picture under a failing score (every break and "/-/" string as the
ref; the iOS monospace U+002D glyph is narrower) and a prediction MISS (the
plan said P ≈0.979). Reader corrections folded into the review:
`counter-list-item` android fails on spacing, not numbering;
`bidi-lines-001` android's open rows were already right (its faults were
horizontal); `box-sizing-022` web has no width residue;
`backdrop-filter-clip-rect` android carries a 416-px red-under-blue
paint-order residual outside the test's condition; `clip-path-filter-order`
android's pass does not exercise the clip / filter order (the gain was the
text block). **Three pre-registered A/B arms**, one section each, read
arm-first so Δ = final − arm is the dropped unit's share (`final/ab-*.txt`):
drop-W1 — 1 of 48 css-text web cells differs, `hyphens-out-of-flow-002` web
f 0.9411 → P 1 is W1's alone; drop-M′ — 3 of 122 differ, the three
`counter-suffix` cells (web P 0.9818 → 1, iOS 0.9802 → 0.9873, Android
0.9815 → 0.989: the Android arm value is the plan's "≈0.9815 with P alone"
exactly); drop-U3b — 12 of 144 differ, all hyphenate-character: U3b earns
`-004` android f 0.9456 → P 0.9774, ~+0.02 on web / Android `-001` /
`-003` and +0.03 on `-004` web (P 0.9534 → 0.9832), and costs every iOS cell
0.016–0.027 (`-001` 0.9778 → 0.9611, `-003` 0.9758 → 0.957, `-002` 0.9692 →
0.9534, `-004` P 0.9742 → f 0.9477) — the gate's one hyphenate-character
prediction miss is U3b's, its iOS pictures still faithful with lines 1–2 px
up. Every arm printed built == installed MATCH on both platforms, but the
runner appended its records on the arm branch and the tree restore discarded
them; `build-hashes.txt` carries a RECONSTRUCTED block that says what
survived. Recovering it showed the apk sha1 is not build-reproducible (the
same Compose sources gave 3e6173df… and 62384c7e…): built == installed MATCH
is the evidence, apk sha1 equality across launches is not a check, and the
iOS .app digest (38ea8fdc… on both probes, the gate and all three arms) is
reproducible. Fixture net exit 0 on all 9 gate fixtures: visual-test "no
regressions vs baseline (327 platform-comparisons ran)",
filter-sepia-amounts against its baselines (24 comparisons; oracle 24
checks, 2 waived, 0 violations), composition-test through the cross-platform
gate (96 pairs, 4 known divergences, 0 unexpected), the five gate-only
combination fixtures with 0 oracle violations (12 / 12 / 12 / 9 / 15
checks), and **all-then-color against its committed baselines for the first
time at a closing gate** — "no regressions vs baseline (18
platform-comparisons ran)", 12 oracle checks, 0 violations: the BACKLOG
obligation 0(e) discharged on device. The net launch's installed-build read
showed the pre-registered race (Android MATCH on the same apk; the iOS built
digest MISSING because test-all had already rebuilt the .app) and is
annotated; the record of value is the corpus launch's block. Suites on the
gate tree (the sweep on 2d068100): converter 562 · web runtime 1381 ·
web-harness 344 · compose 3486 · android-harness 169 (re-run with
`--rerun-tasks`) · swiftui 2212 · tooling 2340 (2336 pass, 4 env-gated
skips) · ios-harness XCTest 30/30 · IR conformance valid. Lessons that
outlive the wave: a floor on a geometry-gated row is the pass threshold, not
a replay magnitude — the geometry row is the picture-correctness gate, and
rule 3 read literally would have reverted the units behind two
picture-correct flips; a probe decision that reverts a unit withdraws its
carriers into must-not-move, so the re-read of the probe that still had the
unit fails on them (CBB-android's 11 leak signals) and the closing gate
reads 0 there; on an unchanged host the pipeline is byte-deterministic on
all three platforms, not only web; an A/B runner that switches branches
writes its records after the tree is restored; the apk sha1 is not
build-reproducible, the iOS .app digest is. Gate record and every artifact:
`tools/titan/results/wave54-gate/`; open items: `docs/BACKLOG.md`.

**Wave 55 (2026-10-11 → 10-13): seven lanes, probe-then-ship in two stages,
five stage-1 reverts, one process hole closed.** corpus-v6.21
(`tools/titan/results/corpus-v6-21.json`): web 1243/1372 90.6%, iOS 1131/1362
83.0%, Android 1130/1362 83.0% (corpus-v6.20: 1243 · 1131 · 1128); **2 cells
gained (web 0 · iOS 0 · Android 2), 0 lost, 0 newly measured, 0
unmeasured-now** against `wave55-open` over 4096 scored cells (`wave55-final`,
gate tree 26cd6610, a records-only commit on the launch tree 5a4ab5d4; 30/30
sections on attempt 1, css-cascade 43/43/43 and every other section 48/48/48;
14 movers ≥ 0.005, none downward; the adjudicator's R1–R5 hold, 27 gating
predictions missed 0 and 4084 must-not-move cells moved 0:
`tools/titan/results/wave55-gate/score-final.txt`,
`tools/titan/results/wave55-gate/final/adjudicate-final.txt`). The opening
gate reproduced `wave54-final` byte for byte on this host: `wave55-open` = 0
gained / 0 lost / 0 movers (none at any Δ) / 0 newly measured / 0
unmeasured-now against `wave54-final`, every
capture on all three platforms and every wire document byte-identical
(1435/1435 each; `tools/titan/results/wave55-gate/score-open.txt`,
`tools/titan/results/wave55-gate/control-open.txt`), so the post-gate regex
rewrite in `InertOutOfFlowWordJoin.ts` moved no pixel; fixture net exit 0 ×9.
The opening hash read corrected wave 54's lesson that the apk sha1 is not
build-reproducible: the apk embeds one asset, `assets/tmpOutput.json`, the IR
of the last fixture a `test-all.sh` run converted (its sync step copies it
there, `test-all.sh:460`), so wave 54's two digests differ by that asset (the
fixture net rewrote it between the builds), and with unchanged
sources and the same asset Gradle reuses the apk byte for byte; built ==
installed MATCH stays the check of record
(`tools/titan/results/wave55-gate/_note.md`, opening gate). Then seven lanes
on the shared tree, landed as the records commit fb94a502 and 27 unit commits
through 5bbc2a41 in PLAN §4's pre-registered order and read CLAIM-HOLDS by a
combined-tree skeptic (`tools/titan/results/corpus-v6-21.json` `_note`). What
the final tree carries: L2 (Compose) re-lands CBB-android, which wave 54
reverted under rule 4. Under WPT capture a content-box box publishes its
declared size to its children's containing block (`ContainingBlockBands`, CSS
2.1 §10.1–§10.2), and an in-flow percentage of a content-box box gets its
containing block's content band at layout time (`PercentContentBoxBand`,
§10.2). Both clip-3 geometry scripts read PASS (wave 54's gating row printed
GEOMETRY WRONG): `backdrop-filter-nested-border-radius-clip-3` android f
0.9574 → P 0.9999 (the green rounded rect clipped at the box's right and
bottom, no pink); `-clip` / `-clip-2` / `-clip-4` android P 0.9649 / 0.9689 /
0.977 → 1 / 1 / 0.9999 (the pink (255,127,255) strip gone);
`abspos-autopos-htb-ltr` / `-vlr-ltr` / `-vrl-ltr` android P 0.9966 → 0.9967,
pre-registered DEGENERATE → faithful (the red L-frame `wave55-open` drew
around a 70×80 green block is gone; the score barely moves because red and
green have almost the same luma). The three `-rtl` rows keep a 10×100 red
strip, the iOS line the plan predicted (`-htb-rtl` P 0.9869 → 0.9966), and the
three `position-absolute-semi-replaced-stretch-*` android carriers rose and
still fail (the green inset now fills its frame; the control is still drawn at
intrinsic size). L3 (Compose): a positioned parent's flow slot mounts under
composed capture for LTR parents (`PositionedParentSlotGate`) and, on the
gate's RTL branch, takes its physical-left origin
(`PositionedParentRtlOrigin`): `selectors/dir-style-02a` android f 0.9425 → P
0.9854 (every row left-aligned with its leading period, the rtl rows no longer
mirrored or cut at the right edge), `bidi-tab-001` android P 0.9805 → 0.9929
(all eight lines as the ref's, where `wave55-open` stranded a '0' outside the
box), `dynamic-offset-rtl-001` / `dynamic-offset-vrl-rtl-001` android P 0.9952
→ 1 (`-rtl-001` pixel-identical to the ref), and
`anchor-position-multicol-nested-001` android f 0.9573 → f 0.9688, moved
toward the ref and still failing, as predicted. L5 (both natives): a list
marker whose natural direction differs from its item's is bidi-isolated on
SwiftUI (`ListMarkerBidi`, css-lists-3 §3.1.1, UAX #9); a U+3001-suffixed
outside marker hangs with no stand-in gap, and an inside marker takes the same
gap, on both natives (`ListMarkerSuffixGap`, css-counter-styles-3 §6); and a
SwiftUI label run takes `font-variant-numeric: tabular-nums` as
`Font.monospacedDigit()`.
`counter-suffix` android P 0.989 → 0.9924 (the CJK rows' extra gap gone) and
iOS P 0.9873 → 0.992 (the Hebrew rows read `א.` / `ב.` with the period after
the letter, and the CJK rows start at the ref's x); `css3-counter-styles-005`
iOS P 0.993 → 0.9971 and Android P 0.9759 → 0.9741 (the pre-registered
−0.0018). L6 (Compose): a self-painted border band paints behind its content
(`BehindContentBorder`, CSS 2.1 Appendix E), and the legacy border sides move
inner of the background and paint behind content (`BorderSideApplier`,
`BordersFacade`; a clipping box keeps the base chain), with the
filter-then-clip order pinned by a test:
`flex-abspos-staticpos-align-self-safe-001` / `-002` android P 0.9619 / 0.9635
→ 0.9943 / 0.9932 (the yellow abspos box over the container border),
`descendant-static-position-001` android P 0.9892 → 0.9991 (the grid's band
under its children; a looked-at may-move cell, never claimed) and
`backdrop-filter-clip-rect` android P 0.9559 → 0.9574 (416 overlap px blue →
red, the ref's paint order). L7: the gate-flag wire differential that can fail
(`tools/titan/wire-differential.sh`, `tools/titan/wire-differential.mjs`), the
A/B arm runner that writes its records after the tree is restored
(`tools/titan/results/wave55-gate/ab-arms55.sh`), the renderer-latitude
paragraph of spec 03 §4.1 with its web citations, the pins C1–C7 / S1–S6 /
W1–W6 / T1–T2 on wave-54 Compose / SwiftUI / web / tooling code (tests only),
and the marker paint decline that lists maskImage / mixBlendMode
(wire-identical: before the landing the six-section wire differential read
identical 288, content-changed 0, renumbered 0, one-sided 0, and failed on
demand with exit 5; PLAN §10 item 1). **Probe-then-ship in two stages; five
units reverted at stage 1**
(`tools/titan/results/wave55-plan/probe-decisions/reverted.json`; PLAN §10
items 13–14 in `tools/titan/results/wave55-plan/PLAN.md`; the reverts
22c51ee9, 131cd6e1, adc05081, db7b2417 and 2b0e0b2b are on the final tree).
Stage 1 (`wave55-pre`: 9 sections on the landed tree, 0fd26479) read the
landed units' device keys before the closing gate. **L1 NB-ios REVERTED under
rule 1**, a lost carrier: it laid a declared-normal WPT run on iOS out on
Blink's rounded line box (`NormalLineBox`, CSS 2.1 §10.8.1), and `wave55-pre
css-text/hyphens/hyphenate-character-002 ios f 0.9165` fell from P 0.9534 (Δ
−0.0369; predicted P ≈0.969). 002 is the no-visible-hyphen host: the rounded
line box on breaks that carry no hyphen glyph tightens the line pitch the ref
keeps, and the lane's replay, which composited the right glyphs at the right
x, could not see the pitch. Its three gating rows read LINEBOX OK and 001 /
003 / 004 iOS had moved toward the ref (0.978 / 0.9759 / 0.975, 004 a flip);
those gains went with the unit, and the R1 signature was absent, so the
contingency NB-ios-b was not landed. **All four L4 units REVERTED under rules
3 and 4**: the UA .67em-family block margin of an out-of-flow heading (U1) and
the held folded-host heading face (U2), on both natives, left
`text-decoration-inset-005` / `-006` below the 0.95 floor (iOS f 0.93 /
0.9284, Android f 0.9147 ×2; predicted P ≈0.966 / 0.967) with their `[M]` keys
GEOMETRY WRONG. U2's 2em face is present, but the whole heading sits 5 px high
(`the` cap top y138 vs the ref's y143 on both natives; on Android the super- /
subscript offsets are off by +8 / −8 and the line does not wrap), so the
margin U1 applies is 5 px short of the ref's at that face. The pre-registered
probe-time arm `drop-L4-U2`, run before any revert
(`tools/titan/results/wave55-gate/final/ab-drop-L4-U2.txt`; arm tree 45473b32,
MATCH / MATCH), read U1 alone at the expectation's arm M to the third decimal
(`text-decoration-inset-014` iOS 0.9337 / Android 0.9328 against ≈0.9336 /
≈0.9328 pre-registered): the face is U2's, the margin U1's. The 014 f → P
flips on both natives (0.9936 / 0.9867) were withdrawn with the units and
never claimed: their face-ink reads were WRONG (iOS 1757 dark px vs the ref's
1907; Android 15 glyph components vs 17). The regeneration withdrew the
reverted units' carriers and predictions into must-not-move, and their gating
keys and arms; L2, L3, L5 and L6 were kept after recorded looks on their
residual-only and cross-rasterizer lines (the instrument events below). Stage
2 (`wave55-probe`, 26 sections, tree aaf51b1b): no rule fired, every
prediction met, the 28 withdrawn L1 / L4 carriers read decoded-pixel identical
to `wave55-open`, and the three L6 may-move stems beyond the 0.002 band
(`descendant-static-position-001` / `-002`, `break-inside-avoid-child`
android) showed the pre-registered picture "a band now under its child" (400 /
800 / 300 px of black become the child's colour), so L6 U2 was kept (PLAN §10
item 16). **The closing gate's instruments** (read-out
`tools/titan/results/wave55-gate/final/final55-analysis.out.txt`: FINAL
READ-OUT HOLDS): the hash of record android ecafaf0d and iOS ff158a4e built ==
installed MATCH, asset 05118ad1, the same digests as `wave55-probe`'s, so no
runtime source changed between the probe and the gate
(`tools/titan/results/wave55-gate/build-hashes.txt`); geometry gating 28/28
PASS, control 160/160, residual 31/31 OK, the 15 withdrawn L1 / L4 keys FAIL
and gate nothing (`tools/titan/results/wave55-gate/geometry-final.out.txt`);
union control web 1435/1435 identical, iOS 1431 identical and 4 changed (the
four L5 carriers), Android 1353 identical and 82 changed (49 carriers, 32
may-move, 1 ring-fenced), wire 1435 documents with 0 content-changed and 0
renumbered (`tools/titan/results/wave55-gate/final/control-final-union.txt`);
the probe → final differential rc 0 (nothing reverted after the probe);
probe-readout rules 1–3 fired 0 with 0 leak signals; red-square census PASSING
red 150 (web 22 / iOS 62 / Android 66) over 80 tests and FAILING red 58 over
34 tests, from `wave54-final`'s 156 (22 / 62 / 72) and 59
(`tools/titan/results/wave55-gate/final/red-square-census.txt`,
`tools/titan/results/wave54-gate/final/red-square-census.txt`). **Every gained
and moved cell and every kept-lane prediction-row cell was read on the PNGs**
(57 cells: the 0.005 record's 2 gained and 14 movers plus 41 prediction-row
cells; 12 first readers, then 51 adversarial second reads;
`tools/titan/results/wave55-gate/final/cell-review.json`,
`tools/titan/results/wave55-gate/final/cell-review.second-reader.json`; the
withdrawn L1 / L4 rows were byte-identical to `wave55-open` and not re-read):
**FAITHFUL 21 · DEGENERATE 25 · HONEST_FAIL 11**. Both gains are FAITHFUL, as
are the movers that carry the wave's claims (clip / -2 / -4, safe-001 / -002
and bidi-tab-001 android), the three abspos-autopos `-ltr` rows, the
dynamic-offset `-001` rows, counter-suffix android, css3-counter-styles-005 on
both natives, backdrop-filter-clip-rect android and the looked-at may-move
cell descendant-static-position-001 android; an adversarial second reader
confirmed each of these except the two gains and
descendant-static-position-001, which the second-reader record does not hold
(PLAN §10 item 18 says the gains were FAITHFUL on both reads). No DEGENERATE
cell is claimed; each is a picture the plan already declined to claim: the
three abspos-autopos `-rtl` rows' red strip and anchor-position-multicol-004
android's unchanged red (`stayDegenerateEvenIfPass`), the two dynamic-offset
`-002` rows (their ref is post-script; they land on web's picture as
predicted, and web's picture is not the ref's), the L6 grid / flex abspos rows
whose children sit off the ref's positions (paint order, not position, was the
claim), and descendant-static-position-002 and break-inside-avoid-child
android, the looked-at may-move cells kept as never claimed: the first keeps a
pre-existing 3-px red sliver, and in the second the band now sits under the
child as the ref's does, but the child box still runs to the canvas bottom
where the ref keeps a 16-px white band (as at open). The one second-reader
label change is `counter-suffix` iOS P 0.9873 → 0.992, FAITHFUL → DEGENERATE:
the rows the plan's tally claims (3–6 and 9–12) read as the ref's, but row 1's
"1." keeps the proportional glyph, the `[L]` report row pre-registered WRONG
on both natives. HONEST_FAIL 11: the f → f movers (the three stretch-*
carriers, anchor-position-multicol-nested-001),
grid-abspos-staticpos-align-self-safe-001 android (only its paint order moved;
the four boxes still stack in one column) and the flat gradient,
flex-gap-decorations-006, hyphenate-character-005 and disclosure-styles rows.
The second readers agreed on 40 of 51; ten of the eleven disagreements correct
a description only. **The closing arm `drop-L6-U2`**
(`tools/titan/results/wave55-gate/final/ab-drop-L6-U2.txt`; refused once at
load1 6.11 while the review's readers loaded the host, then run): 7/7 sections
with full columns, arm tree 8de866d8, android MATCH / iOS MATCH; read
arm-first, so Δ = final − arm is U2's share, 5 of 309 Android cells differ:
safe-001 +0.0324, safe-002 +0.0297, descendant-static-position-002 +0.0123,
-001 +0.0099, and the ring-fenced `backdrop-filter-basic-blur` android f 0.904
→ f 0.9076 (+0.0036, U2's band move; reported, never a target). Every other U2
carrier sits within 0.002 (their claim is the paint order the `[X]` / `[PO]`
keys read, score-flat as predicted); no P → f was revealed;
break-inside-avoid-child lies outside the arm's seven sections and is
attributed by the may-move rule. **Fixture net (R8)**: refused once at load1
6.25 on the corpus run's own teardown (never `--force`;
`tools/titan/results/wave55-gate/final/net-launch.refused.driver.txt`);
attempt 1 exit 7, composition-test's Android column empty (0 of 32 captured,
"app may have crashed"; iOS and web 32;
`tools/titan/results/wave55-gate/final/fixture-net.attempt1.txt`); attempt 2,
with a logcat tap on the pool emulator, exit 0 on all 9 gate fixtures
(visual-test "no regressions vs baseline (327 platform-comparisons ran)",
filter-sepia-amounts 24 and all-then-color 18 comparisons against their
baselines, composition-test 32/32/32, the five gate-only combinations exit 0)
and no harness crash in the logcat, so attempt 1 is recorded as a transient
(`tools/titan/results/wave55-gate/final/fixture-net.attempt2.txt`). The
net-launch hash blocks are annotated, never of record (the race by design).
Suites on the last code change (the single-writer sweep on 2b0e0b2b, after the
five reverts; later commits touch records, the plan's readers and the doc
tables' suite-count stamps only (CLAUDE.md, README.md and docs/STATUS.md in
00201165; the apps/android-harness, runtimes/compose and runtimes/swiftui
READMEs in 821eb727); `tools/titan/results/wave55-gate/sweep-stage1.txt`, the
tooling tests / skipped split as
`tools/titan/results/wave55-gate/sweep-landed.txt` read it on 5bbc2a41 (the
five reverts touch no tooling; PLAN §10 item 15)): converter
562 · web runtime 1390 · web-harness 344 · compose 3550 · android-harness 169
· swiftui 2241 · tooling 2351 (2347 pass, 4 skipped) · ios-harness XCTest
30/30 · IR conformance valid; the landed tree before the reverts read compose
3574 and swiftui 2273 (`tools/titan/results/wave55-gate/sweep-landed.txt`).
**Instrument events.** PLAN §10 item 10: L3's `[S] bidi-tab-001 android
rtl-rows` read counted each band's components against the BASE capture, whose
band y106 was itself the defect (`wave55-open`'s '0' stranded at x210–219
outside the box reads 3 components, the fixed '0' touching its square 2); the
look decided the device picture right, and the read now also accepts the
decided device picture as an additive second reference (`INK_RUN_DEFAULT =
'wave55-pre'`; blobs on the band, a doubled or dotless '0' and the run 2 px
right still read WRONG). Item 11: L5's `[T]` ios read failed only on its
pre-registered twin-ink line (the twin run re-pinned to `wave55-pre`), and its
`[H]` ios letter-profile read correlated the device's letters with Chromium's
(0.80 own vs 0.88 other on the right picture), a cross-font read; it now also
reads the device's own decided letters, with a same-capture duplicate read for
the case the additive rule leaves open. Item 12: five decided device pictures
became residual-window sources, recorded so that `fix-r6.zones.py --check`
re-derives with them; inside a recorded window a pixel equal to the decided
picture is accepted at tolerance 0 (the safe cells' dotted-outline corners are
three-colour blends no class rule names); the `[K]` ios zone starts at x137,
because U3-ios's period anti-aliasing fringe reaches x136, 1 px outside the
run boxes measured on Catalyst. Every stage-1 edit was proven able to fail on
the device pictures
(`tools/titan/results/wave55-plan/stage1-mutations.out.txt`: every fake
rejected, every unfaked picture OK, 0 violations) and on the standing fake
sets (`tools/titan/results/wave55-plan/probes-selfcheck.txt`: HOLDS, 28 gating
keys able to fail 28), and the readers' own records were regenerated or
adapted after the stage-1 regeneration
(`tools/titan/results/wave55-gate/readers-calibration.txt`: every calibration
as required). Item 17, a process hole closed rather than a tolerance: the
first closing read-out FAILED adjudicate R5 (must-not-move cells 4087, 3
moved) on exactly the three looked-at L6 may-move cells, because adjudicate
reads the complement and had no may-move class, so the rule "stops the ship
until its picture shows one of three pre-registered pictures" had no
mechanical reading.
`tools/titan/results/wave55-plan/probe-decisions/looks.json` (append-only) now
turns each looked-at stem into a non-gating, undirected L6 prediction row out
of the complement (3352 → 3349; regeneration e65366b6 → 77a06f67);
`probe-readout.mjs` prints it as LOOKED, the same closing record read with the
pre-looks expectations keeps the three leak signals
(`tools/titan/results/wave55-gate/final/probe-readout.looks-proof.txt`), and
the band stays 0.002 for every other may-move cell (212 read, 9 moved within
it). The instrument claim stays bounded as PLAN §0 and §10 item 9 write it:
every gating and tally key rejects the standing fake set and any paint outside
its declared zone in a colour that is not the cell's declared class; the
round-7 classes MF1–MF7 and the 2-px floor are named, not closed
(`tools/titan/results/wave55-plan/ship-notes.md` §1 item 2 and §2), and a
picture-correct count does not certify their absence. Lessons that outlive the
wave: a structure read whose reference is the base capture reads the base's
defect as the rule, so it needs the base right in the band it reads or the
decided device picture as a second reference; a glyph-identity read against
Chromium's rasterization is a cross-font read, so a native read takes
same-font references only; a carve-out measured on Catalyst can be 1 px short
on the device; a replay that composites glyph crops cannot see a line pitch
(NB-ios's replay said +0.016 on 002, the device read −0.0369); a rule that
stops the ship on a picture needs a recorded decision its reader can read; the
apk sha1 tracks the asset it embeds. Gate record and every artifact:
`tools/titan/results/wave55-gate/`; the plan, the probes and the decisions:
`tools/titan/results/wave55-plan/`; open items: `docs/BACKLOG.md`.

**Wave 56 (2026-12-25): 19 fix lanes and one repair lane, 94 fixes, four repairs
after the first full device run.** corpus-v6.22
(`tools/titan/results/corpus-v6-22.json`): web 1326/1373 96.6%, iOS 1252/1362
91.9%, Android 1248/1362 91.6% (corpus-v6.21: 1243 · 1131 · 1130); **320 cells
gained (web 83 · iOS 120 · Android 117), 1 lost, 3 newly measured (all pass), 2
no longer measured** against `wave56-open`. Run of record `wave56-final`, code
tree 1a670f2e (launched at 20493320, a records-only commit): 30/30 sections on
the first attempt, css-cascade 43/43/43 and every other section 48/48/48;
the fixture net exits 0 on all nine
fixtures (369 baseline comparisons, none worse). The plan's rules hold: 129 gating predictions, 0 missed; 3317 cells
that must not move, 0 moved.
**What the score hides.** A gained cell is not always a right picture. Two
readers looked at every gained picture: 264 are faithful, 45 pass although
something visible is still wrong, 11 should not count as won
(`tools/titan/results/wave56-gate/final/cell-review.json`; causes in
`tools/titan/results/wave56-plan/ship/false-passes.md`).
**The loss.** `backface-visibility-hidden-003` web, P 0.9508 → f 0.9479: the page
top is now cropped where Chrome crops it (a015b8d8), and the old pass was a false
one, 0.0008 above the line. Accepted before the first full run in PLAN.md section
9 (D6).
**Predictions.** 283 cells were predicted to pass before any builder started; 277
do. The 6 misses: `change-list-style-type-001` android, `bidi/empty-span-001`
ios, `text-decoration-inset-005` and `-006` ios stay just under the line;
`animation-name-ua-prefix` on both natives is no longer scored. 43 more cells
pass that no lane had forecast.
**What changed.** Extraction: byte order mark, named character references, proven
`@media` blocks, stray end tags, script-changed text, shadow trees, settled view
transitions. Converter: `3e2px` lengths, em border widths, colour-first
`background`, wide-gamut gradient stops, `writing-mode: initial`. Lists: string
markers and Chromium's marker sizes. Web harness: real `<label>`, `<bdo>`, ruby
and tables, the body's own width. Natives: clip-path corners, matrix and
backface transforms, sizes of absolute boxes, margin collapse, floated roots,
collapsed table borders, inline runs, vertical writing, multi-column slicing,
heading margins and fonts, replaced elements and carets.
**How the wave ran.** Each lane worked in its own tree and made one commit per
fix. A second model checked the combined tree and found four gaps between lanes.
The first full device run (`wave56-probe`) scored 317 gains; looking at all 542
changed pictures found six that had become worse, some with a higher score.
Three repairs fixed those with a known cause, the wider Arabic font of
`boundary-shaping-009` android was accepted, and `wave56-probe2` confirmed that
only the pictures the repairs name had changed. In `wave56-final` 24 sections are
byte-identical to `wave56-probe` and the six repaired ones to `wave56-probe2`.
Test runs no longer open a browser tab on the screen (0f3147d4). Gate record:
`tools/titan/results/wave56-gate/`; plan and decisions:
`tools/titan/results/wave56-plan/`; open items: `docs/BACKLOG.md`.

**Wave 57 (2026-12-26): 81 fixes in 15 lanes and 4 changes to the tools,
then 31 repair commits after the first full device run.** corpus-v6.23
(`tools/titan/results/corpus-v6-23.json`): web 1344/1373 97.9%, iOS 1310/1362
96.2%, Android 1295/1362 95.1% (corpus-v6.22: 1326 · 1252 · 1248); **123 cells
gained (web 18 · iOS 58 · Android 47), 0 lost, 0 newly measured, 0 no longer
measured** against `wave57-open`, which was identical to `wave56-final` in every
picture. Run of record `wave57-final`, code tree c75e53a1 (launched at 9310feb8,
a records-only commit): 30/30 sections on the first attempt, css-cascade 43/43/43
and every other section 48/48/48; the fixture net exits 0 on
all nine fixtures (369 baseline comparisons, none worse). The plan's rules, as restated for
three forecasts after the first full run, hold: 45 gating predictions, 0 missed;
3153 cells that must not move, 0 moved.
**What the score hides.** Two readers looked at all 667 pictures that the first
full run had changed. Of the gained cells 116 are faithful, 3 pass although
something visible differs, 4 should not count as won
(`tools/titan/results/wave57-gate/final/cell-review.json`). Three pictures are
worse than before the wave, none across the pass line:
`anchor-position-multicol-002` on both natives and `-nested-001` on Android. More of their boxes reach the document now, and the natives cannot lay
out columns inside columns (docs/BACKLOG.md 58.13).
**Predictions.** 118 failing cells were predicted to pass before any builder
started; 109 do. The 9 misses: `block-end-aligned-abspos-with-overflow`,
`text-decoration-color`,
`column-balancing-with-span-and-oof-001`, `calc-height-table-1` (both natives),
`display-contents-dynamic-fieldset-legend-001`, `background-attachment-350` (both
natives), `anchor-function-chain-pseudo-elements` (Android unless noted). 14 more
cells pass without such a forecast.
**What changed.** Extraction: the body down to twelve levels, first letters and
first lines as elements, loose texts joined into one line, closed shadow roots,
gradients set by scripts, underline ranges with their own inset and thickness.
Converter: `column-height` and `column-wrap`, rule longhands, `none` in gradient
stops, Oklab as the default for modern colours, `rem` border widths. Web: real
captions, safe alignment (the latter on all three platforms). Both native
runtimes: columns cut from one painted strip, vertical lines, vertical
tables and flex boxes, tables with captions and spans, fieldset frames with the
legend cut in, form controls that fill their box, positioned `::before` and
`::after` boxes, ruby, `hyphenate-limit-chars` and
dictionary breaks, no word space between boxes that touch in the source, margins
of headings and nested lists.
**How the wave ran.** Each lane worked in its own tree and made one commit per
fix; a second model checked the lanes, the combined tree and every repair. The
first full device run (`wave57-probe`) scored the same 123 gains. Its changed
pictures showed 11 that were worse and 11 gained ones with a fault; the repairs
fixed most of them. `wave57-probe2` found one repair that did nothing on the
device, because Android measures lines in whole pixels; it was corrected.
`wave57-final` differs from `wave57-probe` in exactly the 28 pictures the repairs
were meant to change. Gate record: `tools/titan/results/wave57-gate/`; plan and
decisions: `tools/titan/results/wave57-plan/`; open items: `docs/BACKLOG.md`.

**Wave 58 (2026-12-26): 270 planned fixes in 44 lanes, one commit each, then
repairs.** corpus-v6.24 (`tools/titan/results/corpus-v6-24.json`): web 1394/1421
98.1%, iOS 1374/1410 97.4%, Android 1363/1410 96.7% (corpus-v6.23: 1344/1373 ·
1310/1362 · 1295/1362); **39 cells gained (web 2 · iOS 16 · Android 21), 1 lost,
144 newly measured (48 pages on three platforms, all pass), 0 no longer
measured** against `wave57-final`. The newly measured pages could not be read
whole before; their scripts, live values and generated boxes now reach the
document. They raise totals and denominators together and are not counted as
gained. There was no opening run: `wave57-final` measured the same code. Run of
record `wave58-final`, code tree da9ea7f3: 30/30 sections, css-cascade 43/43/43
and every other section 48/48/48; the fixture net exits 0 on all nine fixtures.
**The loss, and a rule that does not hold.** `css3-counter-styles-158` Android
fell from 0.9605 to 0.9481: its list markers now have the word space and digits
of the list rule, and the reference uses another cut of the Khmer digits. It was
known from the trial and accepted, but not written into the plan, so the
adjudicator's rule R1 fails. Rules R2 to R5 hold.
**What the score hides.** This wave aimed at wrong pictures on passing tests. An
audit of every test on every platform (`tools/titan/results/wave58-audit/`) had
found 1172 wrong pictures, 858 of them on passing tests, from 307 causes. Passing
pictures with a red error mark fell from 106 to 23. Two models read all 183
gained or newly measured cells: 177 are right, 6 pass with something visibly
wrong (`tools/titan/results/wave58-gate/final/cell-review.json`). Seven iOS pages
that pass are a few pixels further from their reference than before: list markers
now have the fixed-width digits of the browser's list rule, and these references
are plain text.
**Predictions.** The plan's cell list was written after the trial drawings, so it
shows that the closing run equals the trial and is no forecast: 38 of 39 listed
cells pass; `between-float-and-text` Android does not.
**What changed.** Reading pages: scripts and live values, `display: contents`,
closed parents, bold and slanted words inside a sentence, text decorations set by
scripts. Converter: decimal column counts, `all`, values that were refused. All
three platforms: `corner-shape`. Both native runtimes: columns inside columns,
vertical lines and vertical tables, collapsed table borders, text beside floats
and floats that clear, boxes lifted above the page, clamped text with its
ellipsis, first letters, underlines, form controls, perspective, fractional
edges, right-to-left boxes, `calc-size`. A review of the code with documents
the tests do not contain found 38 defects, among them crashes, endless loops and
text drawn over text; 37 are fixed and one is fixed on Android only.
**How the wave ran.** Opus, Fable, Sonnet and Haiku built, and every lane was
checked by another model than its builder. The joined tree was drawn in full
without a quiet machine first (web harness, SwiftUI on the Mac, a hidden
emulator), and every changed picture was looked at. The closing web and Android
pictures are identical to the reviewed ones. In its first launch the web server
of the harness reloaded pages in the middle of a run, because macOS delivered
file events late; captures now run without a file watcher (a8848b0e). Gate
record: `tools/titan/results/wave58-gate/`; plan: `tools/titan/results/wave58-plan/`;
open items: `docs/BACKLOG.md`.

**Wave 59 (2026-12-26): 59 fixes in nine lanes, one commit each, then 44
repairs.** corpus-v6.25 (`tools/titan/results/corpus-v6-25.json`): web 1396/1422
98.2%, iOS 1387/1411 98.3%, Android 1375/1411 97.4% (corpus-v6.24: 1394/1421 ·
1374/1410 · 1363/1410); **24 cells gained (web 1 · iOS 12 · Android 11), 0 lost,
3 newly measured (one page on three platforms, all pass), 0 no longer measured**
against `wave58-final`. There was no opening run: `wave58-final` measured the
same code. Run of record `wave59-final`, code tree da0853230: 30/30 sections on
the first attempt, css-cascade 43/43/43 and every other section 48/48/48.
**What the score hides.** Two models read 126 pictures of the closing run: every
gained or newly measured cell and every other changed picture of the web and of
the iPhone simulator (`tools/titan/results/wave59-gate/final/cell-review.json`).
Neither called a picture worse than before. Of the 24 gained cells 20 are right
and 4 pass with something visibly wrong (text-decoration-color on both natives,
block-max-height-004 and disclosure-styles on Android; the last passes by
0.0008). anchor-position-multicol-004 iOS passes and shows no green box.
Passing pictures with a red error mark fell from 23 to 1. Of the 86 cells that
still fail, 77 are walls or faults of the reference, the harness or Chrome, one
is set aside for another session, and 8 are open work.
**Predictions.** Written before any builder started: 14 of 15 came true.
`boundary-shaping-009` Android fell from 0.7685 to 0.7475 although its Arabic
letters join now; the face of Android is wider. 10 more cells passed.
**What changed.** Both native runtimes: boxes, absolute boxes and grid rows cut at
column edges, placed by a planner (test pages only so far); inline boxes with a
border, padding or background over several lines; backdrop filters in their
right root; 3D sorting by depth; vertical boxes with markers; automatic margins
in flex boxes; absolute children of grids; tables that share column widths;
text below floats; hanging punctuation; exact font sizes and base lines. iOS:
several outer shadows on one box (the second was cast by the box together with
the first) and `sepia()` on translucent content. Android: inset shadows with
round corners. Reading pages: closed `<details>` boxes,
generated boxes with `inset`, Arabic words joined across elements, broken
images. Converter: `background-position` with three and four values.
**How the wave ran.** Opus built, Fable checked every lane, the joined tree and
the late repairs. The Mac ran out of memory while nine agents built and drew at
once; since then two agents build at a time and one heavy job runs. No commit
was lost. The joined tree was drawn in full before the closing run; drawing the
repairs on small pages beside Chrome found three faults that tests and readers
had passed. The fixture net reported six ledger lines and one waiver as stale,
because their faults are repaired; they were deleted, 21 baselines were
refreshed after a look, and the second pass exits 0 on all ten
fixtures. Gate
record: `tools/titan/results/wave59-gate/`; plan: `tools/titan/results/wave59-plan/`;
open items: `docs/BACKLOG.md`.


**Wave 60 (2026-12-28): ordinary web pages, 322 commits in three lanes.**
corpus-v6.26 (`tools/titan/results/corpus-v6-26.json`): web 1396/1422 98.2%, iOS
1387/1411 98.3%, Android 1376/1411 97.5% (corpus-v6.25: 1396/1422 · 1387/1411 ·
1375/1411); **1 cell gained (Android), 0 lost, 0 newly measured, 0 no longer
measured** against `wave59-final`. No opening run: one Swift file differed, and
all 1435 documents drawn with both commits gave 0 different pictures. Run of
record `wave60-final`, code tree f0f32551e: 30/30 sections on the first attempt,
css-cascade 43/43/43 and every other section 48/48/48. Two files of the page
reader changed after it (a shorthand that lost three of its sides); every scored
page was read again and 0 bytes differed.
**Why the score hardly moved.** The work was measured on material that is not
scored: 30 invented ordinary pages and 430 small samples of CSS properties, drawn
beside Chrome (`tools/titan/results/wave60-ordinary-pages/`). Of
the 417 samples that a picture can judge, right at the start of the wave and now:
web 353 and 410, iPhone 224 and 412, Android 233 and 405. These are the samples the
work was done with. Of 141 more, written afterwards without sight of the first and
with other values, right at the start and now: web 109 and 133 (94 %), iPhone 60 and
107 (76 %), Android 56 and 115 (82 %)
(`tools/titan/results/wave60-ordinary-pages/unseen/`). The largest known group among
their failures is lengths in `em` (queue item 61.76). One model judged, a second
checked every verdict.
Of the 30 pages the web draws all without one clearly different pixel; on the
iPhone the share of clearly different pixels fell from 19.2 to 3.6 %, on Android
from 17.6 to 9.4 % (`tools/titan/results/wave60-gate/report/pages-final.txt`).
What is left on Android is mostly its own letters, which are wider or narrower, so
lines break at another word.
**What changed.** Page reader: custom properties, linked sheets in page order,
broken HTML as the browser repairs it, inline SVG as a picture, form widgets,
drop caps, right-to-left pages. Both phones: `StylePage`, a public view that shows
a whole page in an app (background, margins, scrolling, pinned boxes, dark or
light, borders on device pixels); text that flows round floated boxes; lines with
bold, code, icons, chips and controls; buttons and fields; tables, grids, flex
rows and columns; several background layers. Web: list markers, floats in per
cent, a line break that stands where it is needed.
**What the score hides.** Fable read the 32 pictures whose score moved by 0.002 or more
(`tools/titan/results/wave60-gate/final/cell-review.json`): 22 are nearer to
Chrome, most of them by one pixel, 9 look the same, 1 is a little worse (text 1
to 2 px lower on iOS). The gained cell passes by 0.0013 and its Hebrew lines
still stick out of the box. Of the 85 cells that still fail, 76 are walls
or faults of the reference, the harness or Chrome, one is set aside for another
session, and 8 are open work.
**How the wave ran.** Opus built, Fable checked each round (nine checks, two more
on the last repair), Sonnet read the property pictures. The first launch of the
closing run lost 21 web cells: a `<br>` had become a real line break everywhere,
and the drawing of the whole corpus before the run had left out web. It was
repaired, all 1435 web pages were drawn again, and the run was repeated from the
start. The rule "nothing moves outside the plan" is recorded as failed: six
web pictures moved that the plan had not named, five of them to identical, by the
same change of `<br>`. The fixture net exits 0 on all ten fixtures. Gate
record: `tools/titan/results/wave60-gate/`; plan: `tools/titan/results/wave60-plan/`;
open items: `docs/BACKLOG.md`.

**Wave 61 (2026-12-30): sizes in `em`, `rem`, `calc()` and the other relative units.**
corpus-v6.27 (`tools/titan/results/corpus-v6-27.json`): web 1396/1422 98.2%, iOS
1387/1411 98.3%, Android 1376/1411 97.5% (corpus-v6.26: the same three numbers);
**0 cells gained, 0 lost, 0 newly measured, 0 no longer measured** against
`wave60-final`. No opening run: no drawing file differed. Run of record
`wave61-final`, code tree cabbce787: 30/30 sections on the first attempt, css-cascade
43/43/43 and every other section 48/48/48.
**Why the score did not move.** The scored tests hardly use these units: of 1435
documents 5 have another IR than before and 0 of those another picture. The work was
measured on samples that are drawn twice, once with the relative size and once with the
same size in px; right means the same picture. At the start and now, of about 155
samples per spelling: `em` web 150 and 153, iPhone 91 and 150, Android 129 and 153;
`calc()` web 59 and 159, iPhone 24 and 159, Android 21 and 159.
Of 120 samples written by a model that did not know the code, opened once and after the
last repair, right beside Chrome before the wave and now: web 104 and 120, iPhone 54
and 113, Android 61 and 116
(`tools/titan/results/wave61-unseen/`). One of the faults is a unit (`rlh`); the others
are the same in px. Of the 141 unseen samples of wave 60, right then and now: web 133
and 136, iPhone 107 and 124, Android 115 and 125; the 417 property samples stand at 410,
412 and 405 as before.
**What changed.** Converter: every math function stays on the wire as `{"expr":…}`
wherever px has a length (golden `math-lengths.json`). Both phones: one
pass turns every length of every property into pixels of the font that is painted; one
evaluator counts a share and a length together (`calc(100% - 2em)`), for box sizes,
insets, radii, gradients, tracks and gaps, from the right box; the four small-capital
values on fonts that have none; tab stops, hanging indents, tables and grid areas that
counted from the wrong size. Web: the browser gets the written value.
**What the score hides.** Three Android pictures moved, the three the plan named
(discard-multicol-001, -002, -004), each about 0.002 down and still passing.
The 30 ordinary pages stand as before but for two: the share of clearly different
pixels of restaurant-menu on Android went from 9.7 to 15.2 %, because its small
capitals have the right height now and the title fits on one line; magazine-feature on
the iPhone went from 4.4 to 3.5 % (`tools/titan/results/wave61-unseen/pages-final.txt`).
Of the 85 cells that still fail, 77 are walls or
faults of the reference, the harness or Chrome.
**How the wave ran.** Opus built in five lanes, Fable checked each round and judged the
unseen samples. Before the run both phones drew all 1435 documents, so the plan could
name each picture that would move; nothing else did.
After the run Fable read the whole change and found one fault: on Android
`padding-left: max(16px, env(safe-area-inset-left))` had become 0. Both phones read
`env()` now, and `cqw` to `cqmax` without a container count from the page. None of the
1435 scored documents holds either, so the run stands.
The fixture net exits 0 on all ten fixtures. Gate record: `tools/titan/results/wave61-gate/`; plan:
`tools/titan/results/wave61-plan/`; open items: `docs/BACKLOG.md`.

**Wave 62 (2026-12-31): absolute boxes in plain wrappers.**
corpus-v6.28 (`tools/titan/results/corpus-v6-28.json`): web 1396/1422 98.2%, iOS
1387/1411 98.3%, Android 1377/1411 97.6% (corpus-v6.27: 1396, 1387, 1376); **0 cells
lost, 0 newly measured, 0 no longer measured** against `wave61-final`, and one that
passes now and is not counted as a gain (below). No opening run: no drawing file differed
in a way a scored page can show. Run of record `wave62-final`, code tree 24cd2768d: 30/30
sections on the first attempt, css-cascade 43/43/43 and every other section 48/48/48.
**What changed.** A box with `position: absolute` is placed and sized from its nearest
positioned ancestor. On both phones that was always its direct parent, so a badge or menu
inside a plain wrapper stood in the wrong corner with the wrong size. One pass over the
document now hands such a box to its positioned ancestor, with the font, colour and other
values it inherits from the wrappers between (`AncestorLift`, both twins); a box without
insets stands where it would have stood in its wrapper; the order in which boxes cover each
other follows the page, also with `z-index`; the same holds under media rules, `:hover`,
animations and in whole pages. Repaired on the way: `min-` and `max-width`, percentages
and negative or `auto` margins of absolute boxes, menus without insets below a paragraph
or a button, and blocks in an `inline-block` box, which stood in a row and now stand
below each other. The converter and the web renderer do not change.
**How it was measured.** The scored tests hardly hold such boxes: 33 of 1435 documents. Of
120 samples written by a model that did not know the code, drawn before the first repair
and after the planned work, right beside Chrome before and after: web 120 and 120, iPhone 42
and 109, Android 18 and 101 (`tools/titan/results/wave62-unseen/`; two readers who did not
know which set was new). The common faults they showed were repaired afterwards, so that is
the last honest count. Of the 430 property samples none got worse. The 30 ordinary pages
are unchanged: on average 3.55 % clearly different pixels on the iPhone and 9.58 % on
Android.
**The one page that moved.** `filter-effects/backdrop-filter-basic-blur` on Android went
from 0.9076 to 0.9958 and passes. It is ring-fenced: no code names it, and it is not
counted. Its three boxes have negative side margins and stood 100 px too far right; the
general repair of such margins puts them where Chrome has them.
**What is left.** Of the 84 cells that still fail, 76 are walls or faults of the reference,
the harness or Chrome. Of the boxes themselves, small faults are open (items 62.106 to
62.114 in `docs/BACKLOG.md`), among them menus in some `inline-block` boxes and a box on a
motion path in a padded parent on Android.
**How the wave ran.** Opus built, Fable checked each round and judged the unseen samples.
A complete drawing of all 1435 documents after the late repairs showed one scored page that
had got worse on both phones; it was repaired before the closing run.
The fixture net exits 0 on all ten fixtures at the first pass, no baseline was refreshed.
Gate record: `tools/titan/results/wave62-gate/`; plan:
`tools/titan/results/wave62-plan/`; open items: `docs/BACKLOG.md`.

**Wave 63 (2027-01-01): `position: sticky` on both phones.**
corpus-v6.29 (`tools/titan/results/corpus-v6-29.json`): web 1396/1422 98.2%, iOS
1387/1411 98.3%, Android 1377/1411 97.6%, as in corpus-v6.28; **0 cells gained, 0 lost,
0 newly measured, 0 no longer measured** against `wave62-final`. No opening run: the
drawing files differed in comments only. Run of record `wave63-final`, code tree 82d5b9eec:
30/30 sections on the first attempt, css-cascade 43/43/43 and every other section 48/48/48.
Of 4305 pictures two changed, both named before the run and hardly visible.
**What changed.** A page header, a table head or
a side list with `position: sticky` scrolled away with the page on the iPhone and on
Android. In `StylePage` such a box now stops at the edge that its insets name and stays there
until its containing block ends, at every scroll position, in both directions, also inside
another sticky box, a table, a flex or grid box, a transformed box or an absolute panel
(`StickyShift`, both twins). The drawn box is moved by its layer and the page is not laid
out again. What covers what follows the page. Repaired on the way: a `drop-shadow()` is cast
by the whole box, cells with an effect are one box, numbers of lists with
`list-style-position: inside`, margins at the top of a page, and the values of `html` and
`body` in the page reader. Right-to-left blocks that hold a sticky box are no longer baked
to fixed places. The converter does not change.
**How it was measured.** The scored tests are photographed at rest and say little about
sticky. The tools can now scroll a page before the picture, on all platforms. Of 120 samples
written by a model that did not know the code, drawn at several scroll positions, right
beside Chrome before the wave and at the first look after the planned work: iPhone 8 and
115, Android 8 and 114. A second set of 60 samples for other kinds of pages, written after
the repairs from the first: iPhone 0 and 51, Android 0 and 50
(`tools/titan/results/wave63-unseen/`; two readers who did not know which version was new).
Later repairs used the same samples; of the 180, 176 are right on the iPhone and 177 on
Android in the pictures of the last code. None of the older property samples got worse. Of the
30 ordinary pages none changed visibly (on two, the columns of a table moved by a pixel); on
average 3.54 % clearly different pixels on the iPhone and 9.58 % on Android.
**What is left.** Items 63.1 to 63.10 in `docs/BACKLOG.md`: sticky boxes in columns and
under vertical writing, absolute boxes in a sticky table row, scroll areas inside a page
(they do not scroll on the phones), and boxes side by side at the top of a page. Nobody has
tried it on a real phone. iOS 16 and 17 were not run.
**How the wave ran.** Opus built, Fable checked each round and judged the unseen samples. The
first launch of the closing run was stopped after two sections because the iPhone simulator
was not booted; the second ran through.
The fixture net exits 0 on all ten fixtures at the first pass, no baseline was refreshed.
Gate record: `tools/titan/results/wave63-gate/`; plan:
`tools/titan/results/wave63-plan/`; open items: `docs/BACKLOG.md`.

**Wave 64 (2027-01-02): what `html` and `body` lay out themselves, on all three platforms.**
corpus-v6.30 (`tools/titan/results/corpus-v6-30.json`): web 1396/1422 98.2%, iOS
1387/1411 98.3%, Android 1377/1411 97.6%, as in corpus-v6.29; **0 cells gained, 0 lost,
0 newly measured, 0 no longer measured** against
`wave63-final`. No opening run: the drawing files were those of `wave63-final`. Run of record
`wave64-ship`, code tree 20cefab72: 30/30 sections on the first attempt, css-cascade
43/43/43 and every other section 48/48/48. Of 4305 pictures one changed, a page that is
blank on Android before and after. The control that compares the run with the plan fails: two of the 50 changed
page descriptions and that picture had not been named (their pictures are the same; gate note).
**A first closing run was thrown away.** It lost three cells (`css-ui/box-sizing-007` and `-008`
on Android, `CSS2/floats-clear/adjoining-float-new-fc` on the iPhone), although the drawings before
it had shown nothing: the script that drew the Android pages took the last wave's descriptions
when it found no new ones. The script now stops, the faults are repaired, and all 172 scored
pages that could move were drawn again (`tools/titan/results/wave64-gate/_note.md`).
**What changed.** A page with `body { display: flex }` or `grid`, with a `max-width` and
automatic margins, with a height, a border or columns of its own was drawn as a plain stack at
the left edge. The page reader now gives such a page a box that holds the content and carries
those styles (`tools/titan/body-layout.mjs`); all three platforms draw it like any other box. A page
whose `html` and `body` are as high as the window fills it. Buttons, pictures and `inline-block`
boxes directly in the body stand side by side on the phones. Repaired on the way, on the phones:
floats that hang out of a plain block, padding in per cent, `minmax()` rows, equal text columns,
labels after a `<legend>`, margins of table cells, and negative side margins in a line. The
converter does not change.
**How it was measured.** Of 120 samples written by a model that did not know the code, right beside
Chrome before the wave and at the first look after the planned work: iPhone 32 and 100,
Android 31 and 101. A second set of 60: iPhone 17 and 48, Android 16 and 47
(`tools/titan/results/wave64-unseen/`; two readers who did not know which version was new). Later
repairs used the same samples; of the 180, 175 are right on the iPhone and 170 on Android in
the pictures of the last code. On web, samples without a clearly different pixel: 53 before, 176 now. The
30 ordinary pages and 196 older property samples look as before on the iPhone. On Android the news article
breaks its lines more like Chrome, and some gaps are 1 px narrower.
**What is left.** Items 63.7, 63.10 and 64.2 to 64.4 in `docs/BACKLOG.md`: a float in the middle of a
paragraph, `em` sizes under a `calc()` font size of the body, and small faults. Areas that
scroll inside a page still do not scroll on the phones (62.33, 63.1). Nobody has tried it on a
real phone.
**How the wave ran.** Opus built, Fable checked each round, the late repairs too, and judged the unseen
samples. Its last reading, after the device run, found three small faults: turned boxes with negative margins (Android), a page that
did not scroll to the end of a block that is fixed on other screens only, and a height of `html` in a word. They are repaired;
the run was not repeated, because no scored page has any of the three (gate note). The fixture net exits 0 on all ten
fixtures at the first pass, no baseline was refreshed.
Gate record: `tools/titan/results/wave64-gate/`; plan:
`tools/titan/results/wave64-plan/`; open items: `docs/BACKLOG.md`.

## Test suites

| suite | command | tests |
|---|---|---:|
| converter (Kotlin) | `./gradlew :converter:test` | 712 |
| web runtime (vitest) | `npm -w runtimes/web run test` | 1630 |
| compose runtime (JUnit) | `(cd apps/android-harness && ./gradlew :runtime:testDebugUnitTest)` | 5443 |
| android-harness app (JUnit) | `(cd apps/android-harness && ./gradlew :app:testDebugUnitTest)` | 56 |
| swiftui runtime (XCTest) | `xcodebuild test -scheme StyleConverterRuntime -destination 'platform=macOS,variant=Mac Catalyst,arch=arm64'` | 3881 |
| web-harness (vitest) | `npm -w apps/web-harness run test` | 384 |
| tooling (node --test) | `node --test tools/visual/*.test.mjs tools/titan/*.test.mjs` | 3683 |
| ios-harness app (XCTest — needs a simulator, so it is outside the device-less sweep) | `(cd apps/ios-harness && xcodebuild test -project StyleConverterTest.xcodeproj -scheme StyleConverterTestTests -destination 'platform=iOS Simulator,name=<a booted device>')` | 12 |
| IR conformance | `node schema/conformance/run.mjs --emit` | 52 goldens (12 v1 + 40 v2) × 4 codebases |

## Roadmap

Static code **writers** (Compose / SwiftUI / Tailwind source from IR); a
future leaf-strictness revision closing the still-permissive per-property
`data` leaves; retiring the deprecated `--emit-ir v1` path after its
one-release deprecation window; IR semantic model (roles/labels) to
unblock the accessibility criteria above. The **flat-IR v2** wire already
shipped (PR #30) — it is the current default, with the slot/placement
children contract frozen in `schema/spec/03-children.md` +
`05-versioning.md` and the known v1 wire defects repaired at that freeze.

## Deriving the thresholds: 0.95 / 2% / 5.0 were eyeballed — here is what the data says (2026-08-29)

The three gate thresholds were picked by eye, and the zero A/A noise floor
(see 2026-08-28) removed the last excuse for that: with no run-to-run
noise to absorb, every point of slack is pure tolerance for real change.
`tools/visual/threshold-derivation.mjs` is the derivation, as a rerunnable
study (`node tools/visual/threshold-derivation.mjs`, ~3 min;
`threshold-derivation.test.mjs` pins its maths on hand-computable synthetic
controls). It scores two measured populations with the *shipping* metric
code — same `padToCanvas`, same `computeLabDeltaE` stride, same pixelmatch
options — plus one new variant:

- **HEALTHY** — all 399 formable pairs of the committed baselines at
  the time (2026-08-29: 133 components × 3 pairs; the committed set is
  130 components today — +63 control baselines from PR #126, −36
  orphaned `AR_*` deleted in the retro), minus the 24 pairs the expectation ledger
  excuses (4 of the 28 ledger entries reference composition-test captures
  that have no committed baselines). 375 pairs, all passing today.
- **BUGGY** — the calibration set: this session's real bugs *at the moment
  they were alive*, reconstructed byte-exactly from the pre-fix baselines
  still in git (`git show <fix-commit>^:tools/visual/baseline/…`), and
  verified against the numbers recorded in STATUS/commit messages before
  being used. Sepia reproduces to the digit (ΔE95 23.35, SSIM 0.9573,
  Δpx 0.57%); brightness to 18.697 vs the recorded 18.7; blur within 0.08
  ΔE of the recorded live-run readings. One recorded number did NOT
  reproduce and is flagged rather than reused: the brightness pair's
  "SSIM 0.9419" — the committed pre-fix bytes score 0.9887, so 0.9419
  evidently described some other reading; the load-bearing number (ΔE95
  18.7) reproduces exactly.
- **dpxStrict** — the pixelmatch variant the pixelmatch lane motivated:
  `threshold: 0.02` with AA detection ON (`includeAA: false` — the flag
  means "skip detection"). The inverse trade of the shipping options:
  a ~5/255 colour budget instead of 66/255, with rasterizer edge pixels
  excused by structure instead of by a colour budget wide enough to hide
  a recolour.

### The healthy envelope vs the shipped thresholds

375 unledgered pairs (min / p95 / p99 / max):

| metric | healthy envelope | shipped gate | dead slack |
|---|---|---|---|
| SSIM | 0.9510 / 1.0 / 1.0 / 1.0 (min) | ≥ 0.95 | **0.001** — accidentally correct |
| Δpx (shipping) | 0 / 0.60 / 0.73 / **0.855**% | ≤ 2% | 1.14 points |
| ΔE95 | 0 / 0.34 / 0.77 / **1.093** | ≤ 5.0 | **3.9 points** |
| dpxStrict | 0 / 0.92 / 1.38 / **2.927**% | not gated | — |

The healthy ΔE95 max (1.093, `Edge_InsetRoundShadow` Android-web) and the
weakest live-bug pair that must fire (blur iOS-Android at 2.287) do not
overlap: **the gap (1.09, 2.29) is a clean separation the 5.0 threshold
threw away.** Same shape on dpxStrict: healthy max 2.927 vs buggy minima
5.25 (blur), 7.5 (sepia), 7.6 (brightness) — gap (2.93, 5.25).

### Catch/cost table

Bug caught = at least one of its live pairs fails. Cost = healthy pairs
newly failing (each one was individually inspected via the edge/flat split
of its strict diff mask — edge-dominated ≥ 0.8 means rasterizer AA).

| candidate | thresholds (SSIM / Δpx / ΔE95 / dpxStrict) | catches | new healthy fails |
|---|---|---|---:|
| C0 current | .95 / 2 / 5 / — | sepia · brightness · transform ×2 · neumorphic · backdrop-sat | 0 |
| C1 | .95 / 2 / **2** / — | + **blur (all 3 pairs)** | **0** |
| C2 | .95 / 2 / 3 / — | + blur (2 of 3 pairs) | 0 |
| C3 | .95 / **1** / 2 / — | same as C1 | 0 |
| **C4 proposal** | .95 / 1 / 2 / **3.5** | same as C1, blur caught by two independent metrics | **0** |
| C5 | **.96** / 1 / 2 / 3.5 | same as C4 | 15 (all edge-class AA) |

The C5 row is the demonstrator for why SSIM stays at 0.95: the healthy
population reaches down to 0.9510 (filters, buttons, blend modes,
perspective — all edge-class AA divergence), so even 0.96 buys 15 false
reds and still catches nothing new.

### PROPOSAL (not flipped here — every recorded number moves)

**SSIM ≥ 0.95 (keep) · Δpx ≤ 1% (from 2) · ΔE95 ≤ 2.0 (from 5) ·
dpxStrict ≤ 3.5% (new fourth gate).** Margins: ΔE95 has 45% headroom
above the healthy max and fires on all three blur pairs (2.29/3.27/3.89);
dpxStrict has 16% headroom above healthy max and 33% below the weakest
bug reading. Cost on the current corpus: **zero new failures, zero stale
entries** (tightening cannot make a failing ledgered pair pass). Anything
in ΔE95 1.5–3.0 and dpxStrict 3.0–4.0 is defensible on today's data; 2.0
and 3.5 sit mid-gap. The blur acid test passes: replaying the pre-fix
blur bytes under C4 fails 3 pairs on ΔE95 and all 3 on dpxStrict, where
the shipped gate passed all three. The parent flips the defaults after a
device run confirms the committed baselines equal live captures
(noise-floor says they must, but the flip is the wrong moment to lean on
"must").

Risk band to watch after the flip — the healthy pairs nearest each new
boundary, all inspected: `Edge_InsetRoundShadow` Android-web (ΔE95 1.093,
dpxStrict 2.927 — penumbra falloff, flat-class, sibling pairs already
ledgered), the fixed `Filter_Blur` iOS-Android / Android-web (dpxStrict
2.34/2.43 — residual soft-halo, flat-class), `Sizing_AspectRatio`
iOS-Android/iOS-web (Δpx 0.855 — label AA). A future healthy component in
these families could land in the gap; the answer is a ledger entry with a
reason, not a wider gate.

### What no threshold can catch (measured, not conjectured)

1. **Sub-AA geometric drift.** The pre-fix perspective-drop bug
   (`046_Perspective_Rotate` Android-web: perspective foreshortening
   entirely absent) read SSIM 0.9884 / Δpx 0.16% / ΔE95 0 / dpxStrict
   0.862% — every reading *inside* the healthy envelope, and its diff is
   100% edge-class. Catching it by SSIM needs ≥ 0.99, which fails 55
   healthy pairs. The fixed component's own iOS-Android AA (dpxStrict
   1.375) is larger than the bug's signal was. Only a spec oracle
   (predicted geometry) sees this class.
2. **Small-element divergence — the dilution floor.** ΔE95 is structurally
   zero whenever < 5% of sampled pixels differ, and every %-metric is
   diluted by the identical page ground (the component box is a minority
   of the 390×H canvas). Live demonstration: the ledgered
   `Sepia_Translucent` iOS divergence — a real, documented wrong-alpha
   composite — reads ΔE95 0.574 / SSIM 0.9986 / Δpx 0 / dpxStrict 0.858
   on the committed bytes. **No candidate threshold set fails it**, which
   also means the gate should currently report those two ledger entries
   as STALE on a `filter-sepia-amounts.json` run (exit 5) — worth a
   device-run check (retro 2026-09-05: adjudicated without waiting for a
   device — R13's re-measure put the pair inside every threshold, so both
   lines were DELETED under the exit-5 contract, ledger 29 → 27; BACKLOG
   obligations #1/#7); if confirmed, the honest fix is content-cropped
   metrics (crop to the union bounding box of non-ground pixels before
   scoring), which would raise every metric's sensitivity ~3–5× and is
   the natural follow-up to this study.
3. **Correlated wrongness.** All-three-agree-while-wrong: a converter bug
   renders identically wrong on every platform (pairwise readings all
   perfect); the transitions case (2026-08-28) was byte-identical across
   platforms while the property never ran; a capture-mode gap disarmed on
   all platforms is invisible the same way. Pairwise comparison is
   structurally blind here — blur was one platform away from being this
   class. Spec/temporal oracles only.

The one-line summary: **tightening ΔE95 5→2 and adding dpxStrict ≤ 3.5 is
free on this corpus and catches the blur class twice over; the remaining
misses are not threshold problems at all** — they need the spec oracle
(class 1, 3) and content-cropped metrics (class 2).
