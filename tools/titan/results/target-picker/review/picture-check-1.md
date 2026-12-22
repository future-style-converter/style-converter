# Picture check 1: groups 1 to 5 with two or more tests (run wave55-final)

Reader built nothing. Rule used: DESIGN-AMENDMENTS.md section D (more than half of the tests, and at least two,
show one same fault on one same platform where they fail).

How looked: the pictures were pasted side by side, unscaled, into montages in a scratch folder (reference, web,
iOS, Android per test; passing cells labelled PASS) and the montages opened with Read. 100 source pictures.

Result: 4 of these 5 groups hold. Group 1 does not.

## 1. css-break/borders (6 tests): DOES NOT HOLD
- borders-002, iOS: box not split over columns; one tall narrow box in the second column.
- borders-003, 004, 005, web, iOS, Android: box cut into two short side-by-side column pieces where the reference
  shows one tall box; lower part and bottom border missing.
- borders-006, 007, Android: paragraph wraps to more lines, so all boxes sit one line (20 px) lower.
- Count: the largest shared fault is 003 to 005, 3 of 6 on any one platform. That is half, not more than half.
  Note: DESIGN.md 9.2 said "at least half", under which it would hold; the amendment wins.

## 2. css-break/block-max-height +1 (9 tests): HOLDS
Tests: block-max-height 001, 001b, 002, 002b, 003, 003b and block-min-height 001, 001b (8), plus block-max-height-004.
- The 8, iOS: no columns; blocks stacked down the left in one narrow strip, AFTER mostly lost.
- The 8, Android: content only in the middle column, BEFORE and AFTER pushed to the two sides.
- The 8, web: column fills about 20 px wider than the reference; the overflow fourth column at the right edge missing.
- 004, Android only: the purple bars are missing and a stray small bordered piece appears (different fault).
- Count: 8 of 9 on each platform.

## 3. css-view-transitions/auto-name-from-id-shadow +2 (3 tests): HOLDS
- All three, all platforms: white page instead of purple, squares at the untransitioned place (top left, stacked
  diagonally, not side by side). The shadow test also has no yellow square.
- Count: 3 of 3.

## 4. css-position/position-absolute-root-element-flex +3 (4 tests): HOLDS
- All four, web and iOS: text stays at the page corner, outside the dashed border, which crosses it (reference has
  the text inside the border). The two "absolute" tests also have a box ending about 35 px higher.
- All four, Android: box collapsed to a single dashed line across the text.
- Count: 4 of 4.

## 5. css-counter-styles/cssom/cssom-negative-setter +2 (3 tests): HOLDS
- negative-setter, iOS and Android: "-3. -2. -1." instead of "(3). (2). (1)." (web passes, same picture by eye).
- pad-setter, all three: "1. 2. 3." instead of "001. 002. 003.".
- prefix-suffix-setter, all three: "1. 2. 3." instead of "(A) (B) (C)".
- One kind of error: the counter style the script sets is not applied, default numbers shown. 3 of 3 on iOS and Android.

## Side observation (not part of the rule)
In group 5 the web capture of negative-setter passes although it shows "-3." where the reference shows "(3).".
