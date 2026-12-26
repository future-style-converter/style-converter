TREE: $LAB/trees/L33-float-clear
# Lane L33-float-clear (A1.5, A1.6, A1.7), second round

Branch `wave58/L33-float-clear`: U1 `fd0771043`, U2 `148eb9573`. The patch of the first round is replaced by U1 and removed.

## Why the iOS picture did not move with the first patch
`mac.sh` had built correctly. The relative root was only the first of two refusals. On the way up from the cleared box
`FloatClearance.resolve` gave up at an ancestor that has a margin of its own (19px) while the cleared box's margins are not
zero (25px). U1 joins the two margins when the ancestor's parent holds the result.
Android had one more cause: a relative container laid its children on top of each other in a Box.

## U1-clearance-chain (A1.5, A1.6) - built
- Wrong: floats took room in the flow (green 150 or 170 px high, or red above green).
- Changed, both natives alike: new `FloatClearanceChain` (margin group through floats and self-collapsing boxes; plan without
  clearance; a formatting context at the end of the chain stays beside or below the floats). `FloatClearance.resolve` accepts floats
  inside the cleared box, a joined ancestor margin and "no clearance needed". `FloatClearanceModel.project` accepts a positioned root and
  a px top border on the root. `ClearanceZeroFlow` / Compose `ComponentRenderer`: offset to the right; Compose `ComponentRenderer`: a
  relative box with a plan stacks its children.
- Two refusals added after reading my own diff: a float inside another formatting context, and a formatting-context root of auto height
  whose floats reach below its last block (it would come out too short, CSS 2.1 10.6.7).
- Pixels unlike the reference (382 to 836 is text only): 

  | test | iOS | Android |
  |---|---|---|
  | clear-on-child-with-margins | 8082 -> 382 | 5253 -> 553 |
  | clear-on-parent-with-margins-no-clearance | 5382 -> 382 | 553 -> 553 (was right) |
  | adjoining-float-nested-forced-clearance | 10673 -> 673 | 10836 -> 836 |
  | adjoining-float-nested-forced-clearance-002 | 7382 -> 382 | 7553 -> 553 |

## U2-float-clear-stack (A1.7) - built
- Wrong: floats-bfc-003 showed red bands above and below the green.
- Changed: new `FloatClearedStack.plan`, called where the model refuses a box that floats and clears. It solves px floats with `clear` plus an
  auto-width formatting context; result in `Plan.stacks` / `Plan.wrapRow`, drawn by `FloatAvoidLayout` through `FloatAvoidPlan.Shape.solved`.
- iOS 5673 -> 673, Android 5836 -> 836.
- The web cell of this test shows red too (A1.8, its document equals the source). Not proven whether Chrome fails its own test; not this lane.

## Proof
- iOS `mac.sh ALL` on the final runtime code: 1435 documents, 5 pictures changed, the five above.
- Android `droid.sh` on the final runtime code, 49 documents (all with Float and Clear): 4 changed, the four above. Another 37 documents (same-side
  float runs and the targets) were drawn before the two added refusals: nothing else changed. Android was NOT drawn over the whole corpus.
- Looked at: the sheets of all targets on both natives; coloured copies of -002 and floats-bfc-003, every float and box at its CSS place.
- Kotlin: the whole Compose runtime suite passes (4041 tests). Swift: 66 tests of the float classes, 1 skipped, 0 failures (not the whole suite).
- Seen failing without the fix (Kotlin): U1 (positioned roots and inner floats refused again) 4 of the wire tests; U2 (`plan` returns null) 2 of 3; each added
  refusal taken out: the matching assertion. The Swift twins have the same assertions and were not run against a broken runtime.
- New test classes: FloatClearanceChainWireTest(s), FloatClearedStackTest(s), on real wave57-final documents.
- Old pins changed in FloatClearanceTest(s): "margin past the float: no plan" (now a plan), "float inside the cleared box: no plan" (now: float AFTER it),
  "relative root: no plan" (now: relative cleared box below the root).

## Cells
- Should newly pass: none; the audited cells already pass by score.
- Wrong pictures that are right now: clear-on-child-with-margins (ios, android), clear-on-parent-with-margins-no-clearance (ios),
  adjoining-float-nested-forced-clearance (ios, android), -002 (ios, android), floats-bfc-003 (ios, android).
- Fixture baselines under tools/visual/baseline: not drawn. Only fixtures with both Float and Clear could move.

## Risks
- `RootFloatForest` (lane L8) asks `FloatClearance.resolve(...) != nil`, which accepts more now. No corpus picture moved here; L8's later work was not in my tree.
- `git merge-tree` shows no conflict with any lane branch or with `wave58/join` (at b42f9a152). L24 (`PositionedBoxStack`) and U1 both decide how a relative box stacks its
  children on Android: look at the U1 pictures once on the joined tree.

## Dropped
- adjoining-float-nested-forced-clearance-003 (part of A1.6, both natives, 13673 / 6586, still wrong): needs the height of content before the floats, a line shortened
  by a float (L8's files), a formatting context enclosing an inner float, and on iOS absolute children of a static box placed from the relative root. Web is wrong there too.
- clear-on-parent-and-child: needs nothing from the runtimes. With the document of L18's scroll fix both natives are right (iOS 673, Android 836).
- adjoining-float-nested-forced-clearance-004, Android (4553 here): fixed by lane L2 (its note: 0.9745 -> 0.9984). Not touched.

## Next wave
-003 as above; a formatting context of auto height that encloses floats (10.6.7) is the piece most worth building first.

STATUS: COMPLETE
