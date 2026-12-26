# What became of the wave-59 queue

Item by item, 59.1 to 59.61 and 59.23b (`git show 334b8dd7:docs/BACKLOG.md`).
Numbers 60.x are items of the queue for wave 60 in `docs/BACKLOG.md`.

"Done" means: the lane note says so, the check of the lane agrees, and the
picture was judged right. Items without a scored page have no judged picture;
their proof is the check of the lane. "Look" is a judgement by eye from before
the closing run; the pictures of the closing run are in `final/cell-review.json`.

Keys for the proof:

- Note 1 to 9: the lane notes.
  1 `tools/titan/results/wave59-columns-anchor/_note.md`,
  2 `tools/titan/results/wave59-columns-break/_note.md`,
  3 `tools/titan/results/wave59-inline-boxes/_note.md`,
  4 `tools/titan/results/wave59-backdrop-3d/_note.md`,
  5 `tools/titan/results/wave59-vertical/_note.md`,
  6 `tools/titan/results/wave59-page-reader/_note.md`,
  7 `tools/titan/results/wave59-lines-lists/_note.md`,
  8 `tools/titan/results/wave59-floats-grid-tables/_note.md`,
  9 `tools/titan/results/wave59-real-documents/_note.md`.
- Check 1 to 9: the reports
  `tools/titan/results/wave59-gate/checks/report-L1-columns-anchor.md` to
  `tools/titan/results/wave59-gate/checks/report-L9-real-documents.md`.
- Look iOS: `tools/titan/results/wave59-gate/looks/ios-mac-replay.json`. Look
  Android: `tools/titan/results/wave59-gate/looks/android-emulator.json`. There
  is no such file for web. Twelve web pages changed; their proof is the lane
  note and the trial drawing.

| Old | State | What is left, and the proof |
|---|---|---|
| 59.1 | done | Note 6 U1; looks: right on both natives. |
| 59.2 | done for closed boxes | Summaries in right-to-left or vertical text and open boxes: 60.17. Note 6 U3, fix-1, fix-2; looks: right, on iOS one page ALMOST for a grey bullet, which came from the replay (60.41). |
| 59.3 | done | Note 6 U8; looks: right on both. |
| 59.4 | partly | The order of the boxes is right. The yellow strip stays, 50 px instead of 75: 60.49. Note 6 U4; looks: ALMOST on both. |
| 59.5 | done | Two inline-blocks on one line, and empty ones with paint, margin or right-to-left text: 60.31. Note 7 U3; looks: right on both. |
| 59.6 | done | Note 4 U1; looks: right on both. |
| 59.7 | done | A box under the perspective of its parent still turns its backdrop: 60.35. Note 4 U1; looks: right on both. |
| 59.8 | done | The rule differs from Chrome's in 46 of 634 cases: 60.44. A hyphen of the author: 60.11. Note 7 U1; look iOS: right. |
| 59.9 | done | Note 7 U5; look iOS: right. |
| 59.10 | partly | The gap at the end of an item is gone and the lines break right. A gap inside the marker and the digits on web are left: 60.39, 60.18. Note 7 U4; looks: ALMOST on both. |
| 59.11 | done in the picture | Rows go into columns as in Chrome. Both cells still fail by the letter shapes: 60.43. Note 2 U2; looks: right on both. |
| 59.12 | done for its page | Other grids of this kind: 60.14. Note 8 U6 and "After the check"; looks: right on both. |
| 59.13 | done | Note 3 U1; looks: right on both. |
| 59.14 | done | Note 8 U1; looks: right on both. |
| 59.15 | done on web | The natives draw no icon for a broken image: 60.37. Note 6 U13. |
| 59.16 | done on web | The natives have the same fault in vertical text: 60.28. Note 6 U5. |
| 59.17 | partly | The slanted word is right on all three. The 3 px on Android and a bold word beside a `<br>`: 60.40, 60.21. Note 6 U12; looks: ALMOST on both for the lines, not for the word. |
| 59.18 | done | Note 8 U3; look Android: right. |
| 59.19 | done in a box of one line | Wrapping and reversed boxes: 60.19. No scored page. Note 8 U2; check 8. |
| 59.20 | not taken | 60.21. Only the strips of `<code>` and `<mark>` came, with another item (note 3). |
| 59.21 | not taken | 60.22. |
| 59.22 | partly | Done: `background-position` with three or four values, and round corners of an inset shadow on Android. The rest: 60.23. No scored page. Note 9 U1 and U4; check 9. |
| 59.23 | partly | Done: a float in right-to-left text, and the radius of single corners in Android's inset shadow. The rest: 60.24. No scored page. Note 9 U11 and U4; check 9. |
| 59.23b | partly | Done: long text in a collapsed table on iOS, the `nowrap` heading, `text-wrap` above a table, the shadow of a box of zero height, `pre-line` on the body. The rest: 60.25. No scored page. Note 9 U2, U3, U4, U7; check 9. |
| 59.24 | partly | All listed pages are right except two: css-anchor-position/anchor-position-multicol-004 (the reference wraps, 60.50) and css-break/block-max-height-004 (60.37). What the planner refuses: 60.27. Notes 1 and 2; looks. |
| 59.25 | partly | disclosure-styles passes on Android by .0008 in the trial and has small faults (60.38). direction-upright-001 is ALMOST, -002 is WRONG (60.28). Note 5; looks. |
| 59.26 | partly | Three of its four pages are right. filter-effects/backdrop-filter-inline-positioning is WRONG on both: 60.29. Notes 3 and 4; looks. |
| 59.27 | partly | The lines on iOS are right. Android's block-ellipsis-030 and the clamp on web: 60.40. Note 7 U6; look iOS. |
| 59.28 | first piece done | The box now holds its floats; the page is right on both natives. The rest: 60.33. Note 8 U4; looks: right on both. |
| 59.29 | done | Limits: 60.35. Note 4 U3 and the repairs; looks: right on both. |
| 59.30 | partly | display-contents-before-after-003 is right (iOS ALMOST by the font). The vertical member and the refused alignments: 60.31. Note 6 U6; looks. |
| 59.31 | partly | iOS is right. Android fails by the font and has one real fault: 60.34. Note 6 U2; looks: right on iOS, ALMOST on Android. |
| 59.32 | done | Note 8 U1; looks: right on both. |
| 59.33 | not taken | 60.20. |
| 59.34 | first point done | Rows share their columns on Android. The rest: 60.32. No scored page. Note 8 U8; check 8. |
| 59.35 | mostly done | 60.36. No scored page. Note 8 U7; check 8. |
| 59.36 | done | A wrapping column in general: 60.2, 60.3. Note 6 U7, U11, fix-5; looks: right on both, web equal to the reference in the trial. |
| 59.37 | done | The written form `inset` with a side of its own is refused: 60.16. Note 6 U10; looks: right on both. |
| 59.38 | six of ten lines gone | The four backdrop lines need another capture: 60.42. Note 9 U4, U8, U9, U10; `final/fixture-net.attempt1.txt`. |
| 59.39 | done | Note 8 U5; look iOS: right. |
| 59.40 | done | Three cells are measured for the first time. Note 6 U9; looks: right on both. |
| 59.41 | done | Note 7 U2; looks: right on both. |
| 59.42 | partly | Both cells pass in the trial and the lines stand right. Tints and single pixels: 60.40. Note 7 U6, U7, U9, U10; looks: ALMOST on both. |
| 59.43 | partly | hanging-punctuation-block-bound-001 on Android is right. clip-path-borderBox-1e is no fault (Chrome has the same tint). The rest: 60.40. Note 7 U8; look Android. |
| 59.44 | not taken, wall | 60.43. One cell, css-pseudo/first-line-line-height-001 iOS, came right with 59.42 (look iOS). |
| 59.45 | not taken, wall | 60.44. Its iOS half was 59.8. |
| 59.46 | not taken, wall | 60.45. |
| 59.47 | not taken, wall | 60.46. |
| 59.48 | not taken, accepted | 60.47. |
| 59.49 | not taken, owner | 60.48. |
| 59.50 | not taken, owner | 60.49. |
| 59.51 | not taken, owner | 60.50. |
| 59.52 | not taken, owner | 60.51. |
| 59.53 | not taken, owner | 60.52. |
| 59.54 | not taken, owner | 60.53. |
| 59.55 | not taken, owner | 60.54. |
| 59.56 | not taken, owner | 60.55. |
| 59.57 | not taken | 60.56. |
| 59.58 | ring-fenced | 60.57. |
| 59.59 | not taken | 60.58. |
| 59.60 | partly | One queue and a memory guard replace two of its points. The rest: 60.60. |
| 59.61 | not taken | 60.61. |

Closing run: 24 of the 110 failing cells pass, none was lost, one page is
measured for the first time on all three platforms and passes. The plan forecast
15 (`tools/titan/results/wave59-plan/mine-predictions.json`), 14 came true;
css-text/boundary-shaping/boundary-shaping-009 on Android did not (.7685 to
.7475, although its picture is nearer: item 60.34). All 86 cells that still fail
have an item in the new queue.
