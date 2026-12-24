# Picture check, reader 2: groups 6 to 10 (run wave55-final)

Source: `rank.json` groups with two or more tests, in file order, numbers 6-10. Rule: DESIGN-AMENDMENTS.md section D.
How pictures were viewed: for each of the 20 tests, the reference and the failing platforms' captures (web from `screenshots/`)
were pasted side by side, at full size, into one scratch image and opened with Read (20 images holding 71 pictures).
Nothing was run on devices; no tool code was read or changed.

## Result: 5 of 5 hold

### 6. css-lists/counter: HOLDS (high confidence)
| test | web | iOS | Android |
|---|---|---|---|
| counter-001 | whole text about 20 px lower | first counter line broken into one number per line | same as iOS |
| counter-002 | about 20 px lower | one roman numeral per line | same |
| counter-003 | about 20 px lower | both counter lines, one numeral per line | same |
| counter-004 | about 20 px lower | both lines, one Georgian numeral per line | same |

4 of 4 show the one-per-line break on iOS and on Android (and 4 of 4 the 20 px shift on web).

### 7. css-pseudo first-letter / first-line with marker (3 tests): HOLDS (medium confidence)
| test | web | iOS | Android |
|---|---|---|---|
| first-letter-exclude-block-child-marker | "marker" word missing, numbers instead, no green "i", lower half overprinted | "marker" missing, doubled markers, overprinted text, no green "i" | same kind as iOS |
| first-letter-skip-marker | "::marker" text replaced by number/bullet, no green "i" | same | same |
| first-line-and-marker | cyan first-line background missing, third row indented | cyan background missing | cyan background missing |

The two first-letter tests (2 of 3) share, on every platform, custom marker text replaced by the default marker and the green
first letter missing. The third shows a related but different error (first-line background) and was not counted.
The first test also has a large overprinting error that the second does not.

### 8. css-ui/box-sizing: HOLDS (high confidence)
| test | iOS | Android |
|---|---|---|
| box-sizing-012 | passes | second green rectangle too narrow |
| box-sizing-013 | second rectangle far too short | same |
| box-sizing-022 | the two differ: one pushed down/shorter, the other too tall | same |
| box-sizing-023 | the two differ in width (one narrow, one wide) | same |

4 of 4 on Android, 3 of 3 on iOS: the two boxes that must be equal are sized differently. Direction of the error varies by test.

### 9. css-values/attr-style-sharing: HOLDS (high confidence for iOS/Android)
| test | web | iOS | Android |
|---|---|---|---|
| -1 | passes | green background spans the full width; "not green" wraps to line 2 | same |
| -2 | green background and "not green" both missing | same | same |
| -3 | passes | green background spans the full width | same |

2 of 3 show the full-width green background on iOS and on Android. Test -2 is a different error.

### 10. css-writing-modes/ch-units-vrl: HOLDS (high confidence)
| test | web | iOS | Android |
|---|---|---|---|
| -001, -002 | green square is a thin sliver | sliver, shorter; blue and orange moved up | same as iOS |
| -005, -006 | passes | sliver | sliver |
| -007, -008 | green is a tall rectangle (twice the height) | same | same |

4 of 6 show the green box collapsed to a sliver on iOS and on Android. -007/-008 also get the same box's size wrong.
