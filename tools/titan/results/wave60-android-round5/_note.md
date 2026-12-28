TREE: <scratch>/w60/trees/android

# Android, round 5 (fourth check of the phones)

Commits: 166f8eb0f, 5e97e12fc, c6ebce81f, 8e3dd32a6, ed84c703c, f9b000b33, 668b35de1, 359e4d00c, 8d0f5bcb5, eb4323e7f, fd7eb4d8a, f363f6a07. Each one compiles and passes the page tests by itself.

## Measured
- Nested grids: before 12 and 20 levels no picture (time-out, app wedged); after 0.93 s and 1.11 s. Flex 20 levels 14.3 -> 1.1 s.
- Still slow at depth: inline-block 20 levels 13 s (12: 1.1 s), table 20 levels no picture (12: 2.0 s). Cause traced: `KnownWidth.shrinkToFit`,
  `IntrinsicChannel.widthAtMaxIntrinsic` and `heightAtMinIntrinsic` are plain layout modifiers and ask their content twice for one question; `BoxLineLayout` and
  Compose's own Column are not remembered. Fix: a modifier node that answers through `IntrinsicMemo`, keyed by itself, around these three.
- k4 pages, 192 rows: 44 changed, 38 nearer to Chrome, 6 with a few more unlike pixels and right by eye (words now stand where Chrome has them, in another font).
- 30 ordinary pages: 4 changed (api-reference, shopping-cart nearer to Chrome; portfolio-masonry invisible; curriculum-vitae one pixel, right).
- 1435 scored documents against the new base: none changed.
- Tests: 4928 runtime tests and the app's tests pass; each new test fails with its rule taken out.

## Not Android's
- `quotes: "\\00ab"`: the wire carries the letters 00ab; the escape is lost before the runtime.
- `<i>` in a `pre` and one `<i>` in a sentence carry no FontStyle on the wire.
- Bold Hebrew IS drawn in Noto Sans Hebrew Bold; it is a lighter face than Arial's bold.

## Open
- first-letter-003 one pixel wider: cause not found.
- An inline-block without padding on a line of no height keeps a ground 16px high.
- A field or button that a fixed-height row stretches keeps its text at the top (k4-flex row 35).

STATUS: COMPLETE — all mustFix entries with Android and the smaller ones; three small remainders above.
