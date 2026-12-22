# Picture check 3: groups 11 to 15 of wave55-final (groups with two or more tests)

Reader: did not build the picker. Result: 3 of 5 hold (12, 13, 14); 11 and 15 do not. This is a third of the 15; the overall 9-of-15 verdict needs the other two readers.

How: for all 23 tests, reference, web, iOS and Android captures were placed side by side (scratch composites, 92 pictures) and opened; two crops to check underline ends (005, 006, 014) and test 025. For group 12 the two WPT test sources were also read, to check the single-cause claim. The tall 025 capture was seen scaled down, with only its top 700 rows enlarged. No tool tests, picker runs or devices.

## 11. css-sizing/aspect-ratio/abspos: does not hold (confidence high)

No single fault reaches 3 of 5 on any platform: iOS missing 2 (007, 014) and stretched 1; Android too big 2 (008, 014) and missing 1; web stretched 1.

| test | platform | fault |
|---|---|---|
| css-sizing/aspect-ratio/abspos-007 | ios | green square missing |
| css-sizing/aspect-ratio/abspos-007 | android | green square missing |
| css-sizing/aspect-ratio/abspos-008 | android | green square far too big (fills the width) |
| css-sizing/aspect-ratio/abspos-009 | ios | green box stretched to full width |
| css-sizing/aspect-ratio/abspos-014 | ios | green square missing |
| css-sizing/aspect-ratio/abspos-014 | android | green square far too big |
| css-sizing/aspect-ratio/abspos-016 | web | green box stretched to full width |

## 12. css-view-transitions/clip-path-larger-than-border-box-on-child-of-named-element +1: HOLDS (confidence medium)

2 of 2 on every platform show the page as it was before the view transition, with nothing the transition should paint; one plausible cause (view transitions not run), confirmed by a look at the two test sources.

| test | platform | fault |
|---|---|---|
| css-view-transitions/clip-path-larger-than-border-box-on-child-of-named-element | web | large pink view-transition backdrop missing; blue box and green dot are right |
| css-view-transitions/clip-path-larger-than-border-box-on-child-of-named-element | ios | large pink view-transition backdrop missing; blue box and green dot are right |
| css-view-transitions/clip-path-larger-than-border-box-on-child-of-named-element | android | large pink view-transition backdrop missing; blue box and green dot are right |
| css-view-transitions/element-with-overflow | web | lower light-green box with blue outline (the new view-transition image) missing; a green dot that should be hidden shows |
| css-view-transitions/element-with-overflow | ios | lower light-green box with blue outline (the new view-transition image) missing; a green dot that should be hidden shows |
| css-view-transitions/element-with-overflow | android | lower light-green box with blue outline (the new view-transition image) missing; a green dot that should be hidden shows |

## 13. css-text-decor/text-decoration-inset: HOLDS (confidence medium)

7 of 9 (005-008, 012-014) on both iOS and Android have underline ends not moved as text-decoration-inset asks; caveat: other faults (lost heading size, lost vertical writing, underline over the whole line) are often more visible.

| test | platform | fault |
|---|---|---|
| css-text-decor/text-decoration-inset-005 | ios | heading small and not bold; underline not extended past the phrase |
| css-text-decor/text-decoration-inset-005 | android | same as iOS: small heading, underline not extended |
| css-text-decor/text-decoration-inset-006 | ios | heading small and not bold; underline not trimmed |
| css-text-decor/text-decoration-inset-006 | android | same as iOS: small heading, underline not trimmed |
| css-text-decor/text-decoration-inset-007 | ios | underline runs under the whole line, not shifted 10px |
| css-text-decor/text-decoration-inset-007 | android | underline under the whole line, not shifted |
| css-text-decor/text-decoration-inset-008 | ios | underline under the whole line, not trimmed |
| css-text-decor/text-decoration-inset-008 | android | underline under the whole line, not trimmed |
| css-text-decor/text-decoration-inset-011 | ios | Arabic text tiny and coloured underlines missing |
| css-text-decor/text-decoration-inset-011 | android | Arabic text tiny and coloured underlines missing |
| css-text-decor/text-decoration-inset-012 | web | all text underlined, not just 'brown'; 'fox' wraps to a second column |
| css-text-decor/text-decoration-inset-012 | ios | vertical text drawn horizontally; all text underlined |
| css-text-decor/text-decoration-inset-012 | android | vertical text kept, but underline runs the whole line, not just "brown" shifted |
| css-text-decor/text-decoration-inset-013 | web | all text underlined; 'fox' wraps to a second column |
| css-text-decor/text-decoration-inset-013 | ios | vertical text drawn horizontally; all text underlined |
| css-text-decor/text-decoration-inset-013 | android | underline runs the whole line, not just "brown" shifted |
| css-text-decor/text-decoration-inset-014 | ios | heading small; underline not extended |
| css-text-decor/text-decoration-inset-014 | android | heading small; underline not extended |
| css-text-decor/text-decoration-inset-025 | web | text wraps differently and box layout differs |
| css-text-decor/text-decoration-inset-025 | ios | boxes overlap and text does not wrap as in the reference |
| css-text-decor/text-decoration-inset-025 | android | nothing drawn |

## 14. css-writing-modes/forms/checkbox-appearance-native-vertical-lr-baseline.optional +3: HOLDS (confidence high)

4 of 4 show the identical error on each platform (for example iOS second bar turned horizontal; web and Android control plus misplaced bar).

| test | platform | fault |
|---|---|---|
| css-writing-modes/forms/checkbox-appearance-native-vertical-lr-baseline.optional | web | control drawn that the reference does not show; red bars misplaced, overlapping text |
| css-writing-modes/forms/checkbox-appearance-native-vertical-lr-baseline.optional | ios | second block: red bar lies horizontal with control under it; first bar longer and higher |
| css-writing-modes/forms/checkbox-appearance-native-vertical-lr-baseline.optional | android | control drawn beside red bar; bars misplaced, overlapping text, block spacing off |
| css-writing-modes/forms/checkbox-appearance-native-vertical-rl-baseline.optional | web | control drawn that the reference does not show; red bars misplaced, overlapping text |
| css-writing-modes/forms/checkbox-appearance-native-vertical-rl-baseline.optional | ios | second block: red bar lies horizontal with control under it; first bar longer and higher |
| css-writing-modes/forms/checkbox-appearance-native-vertical-rl-baseline.optional | android | control drawn beside red bar; bars misplaced, overlapping text, block spacing off |
| css-writing-modes/forms/radio-appearance-native-vertical-lr-baseline.optional | web | control drawn that the reference does not show; red bars misplaced, overlapping text |
| css-writing-modes/forms/radio-appearance-native-vertical-lr-baseline.optional | ios | second block: red bar lies horizontal with control under it; first bar longer and higher |
| css-writing-modes/forms/radio-appearance-native-vertical-lr-baseline.optional | android | control drawn beside red bar; bars misplaced, overlapping text, block spacing off |
| css-writing-modes/forms/radio-appearance-native-vertical-rl-baseline.optional | web | control drawn that the reference does not show; red bars misplaced, overlapping text |
| css-writing-modes/forms/radio-appearance-native-vertical-rl-baseline.optional | ios | second block: red bar lies horizontal with control under it; first bar longer and higher |
| css-writing-modes/forms/radio-appearance-native-vertical-rl-baseline.optional | android | control drawn beside red bar; bars misplaced, overlapping text, block spacing off |

## 15. css-contain/contain-content: does not hold (confidence high)

Three visibly different errors (float placement, stripe height, table layout); no fault appears in two tests, though all may involve containment.

| test | platform | fault |
|---|---|---|
| css-contain/contain-content-001 | ios | orange box drops below the blue box instead of sitting beside it |
| css-contain/contain-content-002 | ios | middle green stripe twice as tall, lower stripes pushed down |
| css-contain/contain-content-004 | ios | table broken: large blue fill, red shown, PASS out of place |
| css-contain/contain-content-001 | android | orange box drops below the blue box instead of sitting beside it |
| css-contain/contain-content-002 | android | middle green stripe twice as tall, lower stripes pushed down |
| css-contain/contain-content-004 | android | table broken: large blue fill, red shown, PASS out of place |

