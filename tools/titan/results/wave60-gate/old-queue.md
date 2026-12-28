# What became of the numbers of the queue for wave 60

One row per old number. "Code" means that the file was read at the end of the
wave, "log" that the commits of the wave were searched for the file or the case,
"note" that a lane note or a check says it. No row rests on the scores of the
closing run `wave60-final`: where a scored picture decides, the row says so.

Counts: 7 done, 10 partly done with a rest in the new queue, 43 open,
1 no longer true. New numbers are those of the queue for wave 61 in `docs/BACKLOG.md`.

| Old | State | What is left, and the proof |
|---|---|---|
| 60.1 | done | 205061927 (still in wave 59). The rest of the family is in 61.48. |
| 60.2 | open | 61.22. `ColumnWrapItemSize` has no commit in wave 60 on either phone (log). |
| 60.3 | open | 61.23. No commit names it (log). |
| 60.4 | open | 61.24. `EmptyInlineBox` has no commit on either phone (log). |
| 60.5 | open, look once | 61.25. iPhone: `runMeasurer` takes the gaps since 304d8b044 (code). Android: lines with boxes are built from pieces, `BoxLine.place(justify)`, 6f26dccdd (code). The fourth check still saw such a line not justified on both phones; no later note says that it was drawn again. |
| 60.6 | done | `right` and `left` in right-to-left text: aaa2be50f, 5929edcb9. `text-align-last`: f25fcdc97, 51ada0df0, 8b3e977dc (code, notes). The last point, a full stop on the iPhone, was not looked at: 61.25. |
| 60.7 | open | 61.26. The reader writes no override for `<bdo>`; `MemberBidi` reads the property on a member now, d0232ab8b, f25fcdc97 (code). |
| 60.8 | done | 2c9d51fed (`tools/titan/kept-phrases.mjs`) and d37f90ee0 (code, reader notes). |
| 60.9 | open | 61.27. `FontSizeOrigin` has no commit; its header still counts `calc()` and keywords as relative (code). |
| 60.10 | open | 61.28. iPhone: only the first line moves since 6ae719853 (`FirstLineIndent.swift`). `tools/titan/root-text-flow.mjs` still leaves the property out (code). |
| 60.11 | open | 61.29. Three commits in `GreedyLineBreaker.swift`, none for a written hyphen (log). |
| 60.12 | done | d9095f241, `FillsItsLine.swift` (code, note of the iPhone basics). |
| 60.13 | done | Android df879abe0, iPhone d5d644a5f: items are stretched, with content too (notes). |
| 60.14 | done | d5d644a5f, 2df6b45ec, df879abe0, ae3ad60ae: the layout itself counts the repetitions (code). |
| 60.15 | open | 61.30. No commit in `MulticolBoxFlow` or `MulticolPlacedBoxes` for it (log). |
| 60.16 | open | 61.31. `insetMeetsSide` still refuses on both phones (code). |
| 60.17 | partly done | Open boxes: 34098c0e7, 3d9177d68. Right-to-left and vertical: 61.32; `tools/titan/closed-details.mjs` does not read the direction (code). |
| 60.18 | open, a decision | 61.33. |
| 60.19 | partly done | Shrinking and large items: aeb8fd072, 5929edcb9. Reversed directions: e8ec308e1, 5f46775a2, right on both in the ninth check. Automatic margins in a wrapping box are not proven: 61.34. |
| 60.20 | open | 61.35. `CalcSizeParser.kt` has no commit (log). |
| 60.21 | partly done | Bold beside `<br>` 852bc7ea3; bold on right-to-left pages 2c9d51fed, d37f90ee0; paragraphs with a member that cannot be folded 6f26dccdd. The other files have no commit: 61.36. |
| 60.22 | partly done | Painted buttons and `<input style="width:80px">`: c42271d04, 67bb7723f. Least heights on the iPhone: 78db4f267. `PaddingBoxOrigin.kt` and `AbsposPaddingOrigin.kt` both still exist (code). Rest: 61.37, controls in 61.12. |
| 60.23 | partly done | Lists of `background-position`: 6ae6f8700, da9a984e1, on Android ff889dc80; the rest of layers and gradient words: 61.7. Blend modes on Android: 79652ddaf, 54e354fbe. Dashed gap rules: eca86647e. Rest: 61.38. |
| 60.24 | partly done | Flow-named margins and corners: d351009f7, fd7eb4d8a. The sticky point is in 61.1, the rest in 61.39. |
| 60.25 | open | 61.40. One sentence is no longer true: `borderStaysOnTop` is used (code). |
| 60.26 | done | Lines go round floats. iPhone 94f5473fb, 392253419, c1a7a57a5, a220f5ccc, 7f468d073; Android 09a3fc8e0, 40e12b18f, 3f223b751, 7859c99ca. What is still refused is the new item 61.4. |
| 60.27 | open | 61.43. No commit for it in the planner files (log). It also works in `StylePage` now. |
| 60.28 | open | 61.44. -002 changed on both phones and is still wrong (notes of the iPhone property round and Android round nine). |
| 60.29 | open, waits for the frame decision | 61.45. |
| 60.30 | partly done | `clone` on the iPhone b1a0e2a03; right-to-left lines ba67fa45d, 6f26dccdd; clamped lines 0468717b6, 8e3dd32a6. `clone` on Android: 61.9. Rest: 61.46. |
| 60.31 | partly done | Inline-blocks with style, `vertical-align` and mixed lines: 304d8b044, 6f26dccdd. The three cells are nearer in the drawings of the lanes (reader round seven). Rest: 61.8. |
| 60.32 | partly done | Right-to-left tables 91c6bec28, e5c787775; heights, captions 7857d1926, 7dda764f1, ae3ad60ae; centred `<th>` 6e1040531. Rest: 61.6. |
| 60.33 | open | 61.41. No commit names it (log). |
| 60.34 | open | 61.47. No commit names it (log). |
| 60.35 | open | 61.48. No commit names it (log). |
| 60.36 | open | 61.42. No commit names it (log). |
| 60.37 | open, read the closing picture | 61.50. Both phones have a drawing of the icon, used for `<input type=image>` only (code). |
| 60.38 | open, read the closing picture | 61.51. |
| 60.39 | open, read the closing picture | 61.52. The markers of the iPhone changed (35bd7b3a4, 0f3c3c9aa). |
| 60.40 | open, read the closing pictures | 61.53. |
| 60.41 | no longer true | Struck in wave 59: the grey came from the Mac replay. |
| 60.42 | open, to 2027-02-28 | 61.54. `tools/visual/cross-platform-expectations.json` was not changed in wave 60 (log). |
| 60.43 | open, a wall | 61.55. |
| 60.44 | open, a wall | 61.56. |
| 60.45 | open, a wall | 61.57. |
| 60.46 | open, a wall | 61.58. |
| 60.47 | open, a wall | 61.59. |
| 60.48 | open, a decision | 61.60. |
| 60.49 | open, a decision | 61.61. |
| 60.50 | open, a decision | 61.62. |
| 60.51 | open, a decision | 61.63. |
| 60.52 | open, a decision | 61.64. |
| 60.53 | open, a decision | 61.65. |
| 60.54 | open, a decision | 61.66. |
| 60.55 | open, a decision | 61.67. |
| 60.56 | open, a fault of Chrome | 61.68. |
| 60.57 | ring-fenced | 61.69. |
| 60.58 | open | 61.73. |
| 60.59 | open | 61.74. No fixture file changed in wave 60 but `fixtures/float-flow/vectors.json` (log). |
| 60.60 | partly done | The drawing scripts are in `tools/titan/results/wave60-ordinary-pages/scripts/` as recipes (8ed2a62bd); a tool is missing: 61.70. `tools/titan/build-queue.sh` has no commit: 61.71. |
| 60.61 | open | 61.75. Six new files are over the size rule. |

## Items that are new in the queue for wave 61

61.1, 61.2, 61.3, 61.4, 61.5, 61.6, 61.7, 61.8, 61.9, 61.10, 61.11, 61.12, 61.13, 61.14, 61.15, 61.16, 61.17, 61.18, 61.19, 61.20, 61.21, 61.49, 61.70, 61.72.

Of these 61.4, 61.6 and 61.8 also carry the rest of 60.26, 60.32 and 60.31.
