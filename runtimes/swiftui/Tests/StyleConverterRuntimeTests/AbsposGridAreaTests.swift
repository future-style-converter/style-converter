//
//  AbsposGridAreaTests.swift
//  Wave 57 lane L11 (U5) — pins for AbsposGridArea on the layout properties of
//  the wave57-open IR (verbatim) of ten css-grid/abspos/grid-abspos-staticpos
//  pages. The expected positions are those of the reference pictures: a model
//  of css-grid-2 §9 that gives them was matched against the pixels of all 23
//  reference pictures of the family. Same table as the Compose twin,
//  AbsposGridAreaTest.
//

import XCTest
@testable import StyleConverterRuntime

final class AbsposGridAreaTests: XCTestCase {

    /// One container of a page and the marks that stand in it. `marks`:
    /// "KEYWORD x y; …", x and y from the content box's top left corner.
    private struct Page {
        let name: String, container: String, child: String
        let width: Double, height: Double, childWidth: Double, childHeight: Double
        let marks: String
    }

    private let pages: [Page] = [
        Page(name: "align-self-001",
             container: #"[{"type":"Display","data":"GRID"},{"type":"PaddingTop","data":{"px":1}},{"type":"PaddingRight","data":{"px":2}},{"type":"PaddingBottom","data":{"px":1}},{"type":"PaddingLeft","data":{"px":2}},{"type":"AlignItems","data":"CENTER"},{"type":"Position","data":"RELATIVE"},{"type":"Height","data":{"type":"length","px":30}},{"type":"Width","data":{"type":"length","px":22}},{"type":"GridTemplateRows","data":[{"px":2},{"px":20},{"px":2}]},{"type":"GridTemplateColumns","data":[{"px":3},{"px":14},{"px":3}]}]"#,
             child: #"[{"type":"Position","data":"ABSOLUTE"},{"type":"GridRowStart","data":{"type":"number","number":2}},{"type":"GridColumnStart","data":{"type":"number","number":2}},{"type":"GridRowEnd","data":{"type":"number","number":3}},{"type":"GridColumnEnd","data":{"type":"number","number":3}},{"type":"Height","data":{"type":"length","px":6}},{"type":"Width","data":{"type":"length","px":8}}]"#,
             width: 22.0, height: 30.0, childWidth: 8.0, childHeight: 6.0,
             marks: "AUTO 3 9; NORMAL 3 2; STRETCH 3 2; BASELINE 3 2; CENTER 3 9; START 3 2; END 3 16; SELF_START 3 2; SELF_END 3 16; FLEX_START 3 2; FLEX_END 3 16"),
        Page(name: "align-self-001",
             container: #"[{"type":"Display","data":"GRID"},{"type":"PaddingTop","data":{"px":1}},{"type":"PaddingRight","data":{"px":2}},{"type":"PaddingBottom","data":{"px":1}},{"type":"PaddingLeft","data":{"px":2}},{"type":"AlignItems","data":"CENTER"},{"type":"Position","data":"RELATIVE"},{"type":"GridTemplateRows","data":[{"px":0},{"px":2},{"px":0}]},{"type":"GridTemplateColumns","data":[{"px":3},{"px":2},{"px":3}]},{"type":"Height","data":{"type":"length","px":2}},{"type":"Width","data":{"type":"length","px":4}}]"#,
             child: #"[{"type":"Position","data":"ABSOLUTE"},{"type":"GridRowStart","data":{"type":"number","number":2}},{"type":"GridColumnStart","data":{"type":"number","number":2}},{"type":"GridRowEnd","data":{"type":"number","number":3}},{"type":"GridColumnEnd","data":{"type":"number","number":3}},{"type":"Height","data":{"type":"length","px":6}},{"type":"Width","data":{"type":"length","px":8}}]"#,
             width: 4.0, height: 2.0, childWidth: 8.0, childHeight: 6.0,
             marks: "AUTO 3 -2; NORMAL 3 0; STRETCH 3 0; BASELINE 3 0; CENTER 3 -2; START 3 0; END 3 -4; SELF_START 3 0; SELF_END 3 -4; FLEX_START 3 0; FLEX_END 3 -4"),
        Page(name: "align-self-002",
             container: #"[{"type":"Display","data":"GRID"},{"type":"PaddingTop","data":{"px":1}},{"type":"PaddingRight","data":{"px":2}},{"type":"PaddingBottom","data":{"px":1}},{"type":"PaddingLeft","data":{"px":2}},{"type":"AlignItems","data":"CENTER"},{"type":"Height","data":{"type":"length","px":30}},{"type":"Width","data":{"type":"length","px":22}},{"type":"GridTemplateRows","data":[{"px":2},{"px":20},{"px":2}]},{"type":"GridTemplateColumns","data":[{"px":3},{"px":14},{"px":3}]}]"#,
             child: #"[{"type":"Position","data":"ABSOLUTE"},{"type":"GridRowStart","data":{"type":"number","number":2}},{"type":"GridColumnStart","data":{"type":"number","number":2}},{"type":"GridRowEnd","data":{"type":"number","number":3}},{"type":"GridColumnEnd","data":{"type":"number","number":3}},{"type":"Height","data":{"type":"length","px":6}},{"type":"Width","data":{"type":"length","px":8}}]"#,
             width: 22.0, height: 30.0, childWidth: 8.0, childHeight: 6.0,
             marks: "AUTO 0 12; NORMAL 0 0; STRETCH 0 0; BASELINE 0 0; CENTER 0 12; START 0 0; END 0 24; SELF_START 0 0; SELF_END 0 24; FLEX_START 0 0; FLEX_END 0 24"),
        Page(name: "align-self-002",
             container: #"[{"type":"Display","data":"GRID"},{"type":"PaddingTop","data":{"px":1}},{"type":"PaddingRight","data":{"px":2}},{"type":"PaddingBottom","data":{"px":1}},{"type":"PaddingLeft","data":{"px":2}},{"type":"AlignItems","data":"CENTER"},{"type":"GridTemplateRows","data":[{"px":0},{"px":2},{"px":0}]},{"type":"GridTemplateColumns","data":[{"px":3},{"px":2},{"px":3}]},{"type":"Height","data":{"type":"length","px":2}},{"type":"Width","data":{"type":"length","px":4}}]"#,
             child: #"[{"type":"Position","data":"ABSOLUTE"},{"type":"GridRowStart","data":{"type":"number","number":2}},{"type":"GridColumnStart","data":{"type":"number","number":2}},{"type":"GridRowEnd","data":{"type":"number","number":3}},{"type":"GridColumnEnd","data":{"type":"number","number":3}},{"type":"Height","data":{"type":"length","px":6}},{"type":"Width","data":{"type":"length","px":8}}]"#,
             width: 4.0, height: 2.0, childWidth: 8.0, childHeight: 6.0,
             marks: "AUTO 0 -2; NORMAL 0 0; STRETCH 0 0; BASELINE 0 0; CENTER 0 -2; START 0 0; END 0 -4; SELF_START 0 0; SELF_END 0 -4; FLEX_START 0 0; FLEX_END 0 -4"),
        Page(name: "align-self-last-baseline-001",
             container: #"[{"type":"Display","data":"GRID"},{"type":"PaddingTop","data":{"px":1}},{"type":"PaddingRight","data":{"px":2}},{"type":"PaddingBottom","data":{"px":1}},{"type":"PaddingLeft","data":{"px":2}},{"type":"AlignItems","data":"CENTER"},{"type":"Position","data":"RELATIVE"},{"type":"Height","data":{"type":"length","px":30}},{"type":"Width","data":{"type":"length","px":22}},{"type":"GridTemplateRows","data":[{"px":2},{"px":20},{"px":2}]},{"type":"GridTemplateColumns","data":[{"px":3},{"px":14},{"px":3}]}]"#,
             child: #"[{"type":"Position","data":"ABSOLUTE"},{"type":"GridRowStart","data":{"type":"number","number":2}},{"type":"GridColumnStart","data":{"type":"number","number":2}},{"type":"GridRowEnd","data":{"type":"number","number":3}},{"type":"GridColumnEnd","data":{"type":"number","number":3}},{"type":"Height","data":{"type":"length","px":6}},{"type":"Width","data":{"type":"length","px":8}}]"#,
             width: 22.0, height: 30.0, childWidth: 8.0, childHeight: 6.0,
             marks: "LAST_BASELINE 3 16"),
        Page(name: "align-self-last-baseline-001",
             container: #"[{"type":"Display","data":"GRID"},{"type":"PaddingTop","data":{"px":1}},{"type":"PaddingRight","data":{"px":2}},{"type":"PaddingBottom","data":{"px":1}},{"type":"PaddingLeft","data":{"px":2}},{"type":"AlignItems","data":"CENTER"},{"type":"Position","data":"RELATIVE"},{"type":"GridTemplateRows","data":[{"px":0},{"px":2},{"px":0}]},{"type":"GridTemplateColumns","data":[{"px":3},{"px":2},{"px":3}]},{"type":"Height","data":{"type":"length","px":2}},{"type":"Width","data":{"type":"length","px":4}}]"#,
             child: #"[{"type":"Position","data":"ABSOLUTE"},{"type":"GridRowStart","data":{"type":"number","number":2}},{"type":"GridColumnStart","data":{"type":"number","number":2}},{"type":"GridRowEnd","data":{"type":"number","number":3}},{"type":"GridColumnEnd","data":{"type":"number","number":3}},{"type":"Height","data":{"type":"length","px":6}},{"type":"Width","data":{"type":"length","px":8}}]"#,
             width: 4.0, height: 2.0, childWidth: 8.0, childHeight: 6.0,
             marks: "LAST_BASELINE 3 -4"),
        Page(name: "align-self-rtl-001",
             container: #"[{"type":"Display","data":"GRID"},{"type":"Direction","data":"RTL"},{"type":"PaddingTop","data":{"px":1}},{"type":"PaddingRight","data":{"px":2}},{"type":"PaddingBottom","data":{"px":1}},{"type":"PaddingLeft","data":{"px":2}},{"type":"Position","data":"RELATIVE"},{"type":"Height","data":{"type":"length","px":30}},{"type":"Width","data":{"type":"length","px":22}},{"type":"GridTemplateRows","data":[{"px":2},{"px":20},{"px":2}]},{"type":"GridTemplateColumns","data":[{"px":3},{"px":14},{"px":3}]}]"#,
             child: #"[{"type":"Position","data":"ABSOLUTE"},{"type":"GridRowStart","data":{"type":"number","number":2}},{"type":"GridColumnStart","data":{"type":"number","number":2}},{"type":"GridRowEnd","data":{"type":"number","number":3}},{"type":"GridColumnEnd","data":{"type":"number","number":3}},{"type":"Height","data":{"type":"length","px":6}},{"type":"Width","data":{"type":"length","px":8}}]"#,
             width: 22.0, height: 30.0, childWidth: 8.0, childHeight: 6.0,
             marks: "AUTO 11 2; NORMAL 11 2; STRETCH 11 2; BASELINE 11 2; CENTER 11 9; START 11 2; END 11 16; SELF_START 11 2; SELF_END 11 16; FLEX_START 11 2; FLEX_END 11 16; - 11 2; - 11 2"),
        Page(name: "align-self-rtl-001",
             container: #"[{"type":"Display","data":"GRID"},{"type":"Direction","data":"RTL"},{"type":"PaddingTop","data":{"px":1}},{"type":"PaddingRight","data":{"px":2}},{"type":"PaddingBottom","data":{"px":1}},{"type":"PaddingLeft","data":{"px":2}},{"type":"Position","data":"RELATIVE"},{"type":"GridTemplateRows","data":[{"px":0},{"px":2},{"px":0}]},{"type":"GridTemplateColumns","data":[{"px":3},{"px":2},{"px":3}]},{"type":"Height","data":{"type":"length","px":2}},{"type":"Width","data":{"type":"length","px":4}}]"#,
             child: #"[{"type":"Position","data":"ABSOLUTE"},{"type":"GridRowStart","data":{"type":"number","number":2}},{"type":"GridColumnStart","data":{"type":"number","number":2}},{"type":"GridRowEnd","data":{"type":"number","number":3}},{"type":"GridColumnEnd","data":{"type":"number","number":3}},{"type":"Height","data":{"type":"length","px":6}},{"type":"Width","data":{"type":"length","px":8}}]"#,
             width: 4.0, height: 2.0, childWidth: 8.0, childHeight: 6.0,
             marks: "AUTO -7 0; NORMAL -7 0; STRETCH -7 0; BASELINE -7 0; CENTER -7 -2; START -7 0; END -7 -4; SELF_START -7 0; SELF_END -7 -4; FLEX_START -7 0; FLEX_END -7 -4; - -7 0; - -7 0"),
        Page(name: "align-self-rtl-003",
             container: #"[{"type":"Display","data":"GRID"},{"type":"Direction","data":"RTL"},{"type":"PaddingTop","data":{"px":1}},{"type":"PaddingRight","data":{"px":2}},{"type":"PaddingBottom","data":{"px":1}},{"type":"PaddingLeft","data":{"px":2}},{"type":"Height","data":{"type":"length","px":30}},{"type":"Width","data":{"type":"length","px":22}},{"type":"GridTemplateRows","data":[{"px":2},{"px":20},{"px":2}]},{"type":"GridTemplateColumns","data":[{"px":3},{"px":14},{"px":3}]}]"#,
             child: #"[{"type":"Position","data":"ABSOLUTE"},{"type":"GridRowStart","data":{"type":"number","number":2}},{"type":"GridColumnStart","data":{"type":"number","number":2}},{"type":"GridRowEnd","data":{"type":"number","number":3}},{"type":"GridColumnEnd","data":{"type":"number","number":3}},{"type":"Height","data":{"type":"length","px":6}},{"type":"Width","data":{"type":"length","px":8}}]"#,
             width: 22.0, height: 30.0, childWidth: 8.0, childHeight: 6.0,
             marks: "AUTO 14 0; NORMAL 14 0; STRETCH 14 0; BASELINE 14 0; CENTER 14 12; START 14 0; END 14 24; SELF_START 14 0; SELF_END 14 24; FLEX_START 14 0; FLEX_END 14 24; - 14 0; - 14 0"),
        Page(name: "align-self-rtl-003",
             container: #"[{"type":"Display","data":"GRID"},{"type":"Direction","data":"RTL"},{"type":"PaddingTop","data":{"px":1}},{"type":"PaddingRight","data":{"px":2}},{"type":"PaddingBottom","data":{"px":1}},{"type":"PaddingLeft","data":{"px":2}},{"type":"GridTemplateRows","data":[{"px":0},{"px":2},{"px":0}]},{"type":"GridTemplateColumns","data":[{"px":3},{"px":2},{"px":3}]},{"type":"Height","data":{"type":"length","px":2}},{"type":"Width","data":{"type":"length","px":4}}]"#,
             child: #"[{"type":"Position","data":"ABSOLUTE"},{"type":"GridRowStart","data":{"type":"number","number":2}},{"type":"GridColumnStart","data":{"type":"number","number":2}},{"type":"GridRowEnd","data":{"type":"number","number":3}},{"type":"GridColumnEnd","data":{"type":"number","number":3}},{"type":"Height","data":{"type":"length","px":6}},{"type":"Width","data":{"type":"length","px":8}}]"#,
             width: 4.0, height: 2.0, childWidth: 8.0, childHeight: 6.0,
             marks: "AUTO -4 0; NORMAL -4 0; STRETCH -4 0; BASELINE -4 0; CENTER -4 -2; START -4 0; END -4 -4; SELF_START -4 0; SELF_END -4 -4; FLEX_START -4 0; FLEX_END -4 -4; - -4 0; - -4 0"),
        Page(name: "align-self-vertWM-001",
             container: #"[{"type":"Display","data":"GRID"},{"type":"WritingMode","data":"VERTICAL_RL"},{"type":"PaddingTop","data":{"px":2}},{"type":"PaddingRight","data":{"px":1}},{"type":"PaddingBottom","data":{"px":2}},{"type":"PaddingLeft","data":{"px":1}},{"type":"Position","data":"RELATIVE"},{"type":"Width","data":{"type":"length","px":30}},{"type":"Height","data":{"type":"length","px":22}},{"type":"GridTemplateRows","data":[{"px":2},{"px":20},{"px":2}]},{"type":"GridTemplateColumns","data":[{"px":3},{"px":14},{"px":3}]}]"#,
             child: #"[{"type":"Position","data":"ABSOLUTE"},{"type":"GridRowStart","data":{"type":"number","number":2}},{"type":"GridColumnStart","data":{"type":"number","number":2}},{"type":"GridRowEnd","data":{"type":"number","number":3}},{"type":"GridColumnEnd","data":{"type":"number","number":3}},{"type":"Width","data":{"type":"length","px":6}},{"type":"Height","data":{"type":"length","px":8}}]"#,
             width: 30.0, height: 22.0, childWidth: 6.0, childHeight: 8.0,
             marks: "AUTO 22 3; NORMAL 22 3; STRETCH 22 3; BASELINE 22 3; CENTER 15 3; START 22 3; END 8 3; SELF_START 22 3; SELF_END 8 3; FLEX_START 22 3; FLEX_END 8 3; - 22 3; - 22 3"),
        Page(name: "align-self-vertWM-001",
             container: #"[{"type":"Display","data":"GRID"},{"type":"WritingMode","data":"VERTICAL_RL"},{"type":"PaddingTop","data":{"px":2}},{"type":"PaddingRight","data":{"px":1}},{"type":"PaddingBottom","data":{"px":2}},{"type":"PaddingLeft","data":{"px":1}},{"type":"Position","data":"RELATIVE"},{"type":"GridTemplateRows","data":[{"px":0},{"px":2},{"px":0}]},{"type":"GridTemplateColumns","data":[{"px":3},{"px":2},{"px":3}]},{"type":"Width","data":{"type":"length","px":2}},{"type":"Height","data":{"type":"length","px":4}}]"#,
             child: #"[{"type":"Position","data":"ABSOLUTE"},{"type":"GridRowStart","data":{"type":"number","number":2}},{"type":"GridColumnStart","data":{"type":"number","number":2}},{"type":"GridRowEnd","data":{"type":"number","number":3}},{"type":"GridColumnEnd","data":{"type":"number","number":3}},{"type":"Width","data":{"type":"length","px":6}},{"type":"Height","data":{"type":"length","px":8}}]"#,
             width: 2.0, height: 4.0, childWidth: 6.0, childHeight: 8.0,
             marks: "AUTO -4 3; NORMAL -4 3; STRETCH -4 3; BASELINE -4 3; CENTER -2 3; START -4 3; END 0 3; SELF_START -4 3; SELF_END 0 3; FLEX_START -4 3; FLEX_END 0 3; - -4 3; - -4 3"),
        Page(name: "align-self-vertWM-002",
             container: #"[{"type":"Display","data":"GRID"},{"type":"WritingMode","data":"VERTICAL_RL"},{"type":"PaddingTop","data":{"px":2}},{"type":"PaddingRight","data":{"px":1}},{"type":"PaddingBottom","data":{"px":2}},{"type":"PaddingLeft","data":{"px":1}},{"type":"Position","data":"RELATIVE"},{"type":"Width","data":{"type":"length","px":30}},{"type":"Height","data":{"type":"length","px":22}},{"type":"GridTemplateRows","data":[{"px":2},{"px":20},{"px":2}]},{"type":"GridTemplateColumns","data":[{"px":3},{"px":14},{"px":3}]}]"#,
             child: #"[{"type":"Position","data":"ABSOLUTE"},{"type":"WritingMode","data":"HORIZONTAL_TB"},{"type":"GridRowStart","data":{"type":"number","number":2}},{"type":"GridColumnStart","data":{"type":"number","number":2}},{"type":"GridRowEnd","data":{"type":"number","number":3}},{"type":"GridColumnEnd","data":{"type":"number","number":3}},{"type":"Width","data":{"type":"length","px":6}},{"type":"Height","data":{"type":"length","px":8}}]"#,
             width: 30.0, height: 22.0, childWidth: 6.0, childHeight: 8.0,
             marks: "AUTO 22 3; NORMAL 22 3; STRETCH 22 3; BASELINE 22 3; CENTER 15 3; START 22 3; END 8 3; SELF_START 8 3; SELF_END 22 3; FLEX_START 22 3; FLEX_END 8 3; - 22 3; - 22 3"),
        Page(name: "align-self-vertWM-002",
             container: #"[{"type":"Display","data":"GRID"},{"type":"WritingMode","data":"VERTICAL_RL"},{"type":"PaddingTop","data":{"px":2}},{"type":"PaddingRight","data":{"px":1}},{"type":"PaddingBottom","data":{"px":2}},{"type":"PaddingLeft","data":{"px":1}},{"type":"Position","data":"RELATIVE"},{"type":"GridTemplateRows","data":[{"px":0},{"px":2},{"px":0}]},{"type":"GridTemplateColumns","data":[{"px":3},{"px":2},{"px":3}]},{"type":"Width","data":{"type":"length","px":2}},{"type":"Height","data":{"type":"length","px":4}}]"#,
             child: #"[{"type":"Position","data":"ABSOLUTE"},{"type":"WritingMode","data":"HORIZONTAL_TB"},{"type":"GridRowStart","data":{"type":"number","number":2}},{"type":"GridColumnStart","data":{"type":"number","number":2}},{"type":"GridRowEnd","data":{"type":"number","number":3}},{"type":"GridColumnEnd","data":{"type":"number","number":3}},{"type":"Width","data":{"type":"length","px":6}},{"type":"Height","data":{"type":"length","px":8}}]"#,
             width: 2.0, height: 4.0, childWidth: 6.0, childHeight: 8.0,
             marks: "AUTO -4 3; NORMAL -4 3; STRETCH -4 3; BASELINE -4 3; CENTER -2 3; START -4 3; END 0 3; SELF_START 0 3; SELF_END -4 3; FLEX_START -4 3; FLEX_END 0 3; - -4 3; - -4 3"),
        Page(name: "align-self-vertWM-last-baseline-002",
             container: #"[{"type":"Display","data":"GRID"},{"type":"WritingMode","data":"VERTICAL_RL"},{"type":"PaddingTop","data":{"px":2}},{"type":"PaddingRight","data":{"px":1}},{"type":"PaddingBottom","data":{"px":2}},{"type":"PaddingLeft","data":{"px":1}},{"type":"Position","data":"RELATIVE"},{"type":"Width","data":{"type":"length","px":30}},{"type":"Height","data":{"type":"length","px":22}},{"type":"GridTemplateRows","data":[{"px":2},{"px":20},{"px":2}]},{"type":"GridTemplateColumns","data":[{"px":3},{"px":14},{"px":3}]}]"#,
             child: #"[{"type":"Position","data":"ABSOLUTE"},{"type":"WritingMode","data":"HORIZONTAL_TB"},{"type":"GridRowStart","data":{"type":"number","number":2}},{"type":"GridColumnStart","data":{"type":"number","number":2}},{"type":"GridRowEnd","data":{"type":"number","number":3}},{"type":"GridColumnEnd","data":{"type":"number","number":3}},{"type":"Width","data":{"type":"length","px":6}},{"type":"Height","data":{"type":"length","px":8}}]"#,
             width: 30.0, height: 22.0, childWidth: 6.0, childHeight: 8.0,
             marks: "LAST_BASELINE 8 3"),
        Page(name: "align-self-vertWM-last-baseline-002",
             container: #"[{"type":"Display","data":"GRID"},{"type":"WritingMode","data":"VERTICAL_RL"},{"type":"PaddingTop","data":{"px":2}},{"type":"PaddingRight","data":{"px":1}},{"type":"PaddingBottom","data":{"px":2}},{"type":"PaddingLeft","data":{"px":1}},{"type":"Position","data":"RELATIVE"},{"type":"GridTemplateRows","data":[{"px":0},{"px":2},{"px":0}]},{"type":"GridTemplateColumns","data":[{"px":3},{"px":2},{"px":3}]},{"type":"Width","data":{"type":"length","px":2}},{"type":"Height","data":{"type":"length","px":4}}]"#,
             child: #"[{"type":"Position","data":"ABSOLUTE"},{"type":"WritingMode","data":"HORIZONTAL_TB"},{"type":"GridRowStart","data":{"type":"number","number":2}},{"type":"GridColumnStart","data":{"type":"number","number":2}},{"type":"GridRowEnd","data":{"type":"number","number":3}},{"type":"GridColumnEnd","data":{"type":"number","number":3}},{"type":"Width","data":{"type":"length","px":6}},{"type":"Height","data":{"type":"length","px":8}}]"#,
             width: 2.0, height: 4.0, childWidth: 6.0, childHeight: 8.0,
             marks: "LAST_BASELINE 0 3"),
        Page(name: "justify-self-001",
             container: #"[{"type":"Display","data":"GRID"},{"type":"PaddingTop","data":{"px":2}},{"type":"PaddingRight","data":{"px":1}},{"type":"PaddingBottom","data":{"px":2}},{"type":"PaddingLeft","data":{"px":1}},{"type":"JustifyItems","data":"CENTER"},{"type":"Position","data":"RELATIVE"},{"type":"Width","data":{"type":"length","px":30}},{"type":"Height","data":{"type":"length","px":22}},{"type":"GridTemplateRows","data":[{"px":3},{"px":14},{"px":3}]},{"type":"GridTemplateColumns","data":[{"px":2},{"px":20},{"px":2}]}]"#,
             child: #"[{"type":"Position","data":"ABSOLUTE"},{"type":"GridRowStart","data":{"type":"number","number":2}},{"type":"GridColumnStart","data":{"type":"number","number":2}},{"type":"GridRowEnd","data":{"type":"number","number":3}},{"type":"GridColumnEnd","data":{"type":"number","number":3}},{"type":"Width","data":{"type":"length","px":6}},{"type":"Height","data":{"type":"length","px":8}}]"#,
             width: 30.0, height: 22.0, childWidth: 6.0, childHeight: 8.0,
             marks: "auto 9 3; normal 2 3; stretch 2 3; baseline 2 3; center 9 3; start 2 3; end 16 3; self-start 2 3; self-end 16 3; flex-start 2 3; flex-end 16 3; left 2 3; right 16 3"),
        Page(name: "justify-self-001",
             container: #"[{"type":"Display","data":"GRID"},{"type":"PaddingTop","data":{"px":2}},{"type":"PaddingRight","data":{"px":1}},{"type":"PaddingBottom","data":{"px":2}},{"type":"PaddingLeft","data":{"px":1}},{"type":"JustifyItems","data":"CENTER"},{"type":"Position","data":"RELATIVE"},{"type":"GridTemplateRows","data":[{"px":3},{"px":2},{"px":3}]},{"type":"GridTemplateColumns","data":[{"px":0},{"px":2},{"px":0}]},{"type":"Width","data":{"type":"length","px":2}},{"type":"Height","data":{"type":"length","px":4}}]"#,
             child: #"[{"type":"Position","data":"ABSOLUTE"},{"type":"GridRowStart","data":{"type":"number","number":2}},{"type":"GridColumnStart","data":{"type":"number","number":2}},{"type":"GridRowEnd","data":{"type":"number","number":3}},{"type":"GridColumnEnd","data":{"type":"number","number":3}},{"type":"Width","data":{"type":"length","px":6}},{"type":"Height","data":{"type":"length","px":8}}]"#,
             width: 2.0, height: 4.0, childWidth: 6.0, childHeight: 8.0,
             marks: "auto -2 3; normal 0 3; stretch 0 3; baseline 0 3; center -2 3; start 0 3; end -4 3; self-start 0 3; self-end -4 3; flex-start 0 3; flex-end -4 3; left 0 3; right -4 3"),
    ]

    /// align-self-safe-001: `safe center` and `safe end`, fitting and not, in both writing modes.
    private let safePages: [Page] = [
        Page(name: "align-self-safe-001 #1",
             container: #"[{"type":"Display","data":"GRID"},{"type":"PaddingTop","data":{"px":2}},{"type":"PaddingRight","data":{"px":1}},{"type":"PaddingBottom","data":{"px":2}},{"type":"PaddingLeft","data":{"px":1}},{"type":"Position","data":"RELATIVE"},{"type":"Width","data":{"type":"length","px":30}},{"type":"Height","data":{"type":"length","px":25}},{"type":"GridTemplateRows","data":[{"px":3},{"px":14},{"px":3}]},{"type":"GridTemplateColumns","data":[{"px":2},{"px":20},{"px":2}]},{"type":"WritingMode","data":"VERTICAL_RL"}]"#,
             child: #"[{"type":"Position","data":"ABSOLUTE"},{"type":"GridRowStart","data":{"type":"number","number":2}},{"type":"GridColumnStart","data":{"type":"number","number":2}},{"type":"GridRowEnd","data":{"type":"number","number":3}},{"type":"GridColumnEnd","data":{"type":"number","number":3}},{"type":"Width","data":{"type":"length","px":21}},{"type":"Height","data":{"type":"length","px":21}},{"type":"JustifySelf","data":{"type":"raw","value":"safe end"}},{"type":"Generic","data":{"propertyName":"align-self","rawValue":"safe center","_unmapped":true}}]"#,
             width: 30.0, height: 25.0, childWidth: 21.0, childHeight: 21.0,
             marks: "- 6 2"),
        Page(name: "align-self-safe-001 #2",
             container: #"[{"type":"Display","data":"GRID"},{"type":"PaddingTop","data":{"px":2}},{"type":"PaddingRight","data":{"px":1}},{"type":"PaddingBottom","data":{"px":2}},{"type":"PaddingLeft","data":{"px":1}},{"type":"Position","data":"RELATIVE"},{"type":"Width","data":{"type":"length","px":30}},{"type":"Height","data":{"type":"length","px":25}},{"type":"GridTemplateRows","data":[{"px":3},{"px":14},{"px":3}]},{"type":"GridTemplateColumns","data":[{"px":2},{"px":20},{"px":2}]}]"#,
             child: #"[{"type":"Position","data":"ABSOLUTE"},{"type":"GridRowStart","data":{"type":"number","number":2}},{"type":"GridColumnStart","data":{"type":"number","number":2}},{"type":"GridRowEnd","data":{"type":"number","number":3}},{"type":"GridColumnEnd","data":{"type":"number","number":3}},{"type":"Width","data":{"type":"length","px":21}},{"type":"Height","data":{"type":"length","px":21}},{"type":"JustifySelf","data":{"type":"raw","value":"safe end"}},{"type":"Generic","data":{"propertyName":"align-self","rawValue":"safe center","_unmapped":true}}]"#,
             width: 30.0, height: 25.0, childWidth: 21.0, childHeight: 21.0,
             marks: "- 2 3"),
        Page(name: "align-self-safe-001 #3",
             container: #"[{"type":"Display","data":"GRID"},{"type":"PaddingTop","data":{"px":2}},{"type":"PaddingRight","data":{"px":1}},{"type":"PaddingBottom","data":{"px":2}},{"type":"PaddingLeft","data":{"px":1}},{"type":"Position","data":"RELATIVE"},{"type":"Width","data":{"type":"length","px":30}},{"type":"Height","data":{"type":"length","px":25}},{"type":"GridTemplateRows","data":[{"px":3},{"px":14},{"px":3}]},{"type":"GridTemplateColumns","data":[{"px":2},{"px":20},{"px":2}]},{"type":"WritingMode","data":"VERTICAL_RL"}]"#,
             child: #"[{"type":"Position","data":"ABSOLUTE"},{"type":"GridRowStart","data":{"type":"number","number":2}},{"type":"GridColumnStart","data":{"type":"number","number":2}},{"type":"GridRowEnd","data":{"type":"number","number":3}},{"type":"GridColumnEnd","data":{"type":"number","number":3}},{"type":"Width","data":{"type":"length","px":33}},{"type":"Height","data":{"type":"length","px":35}},{"type":"JustifySelf","data":{"type":"raw","value":"safe end"}},{"type":"Generic","data":{"propertyName":"align-self","rawValue":"safe center","_unmapped":true}}]"#,
             width: 30.0, height: 25.0, childWidth: 33.0, childHeight: 35.0,
             marks: "- -6 2"),
        Page(name: "align-self-safe-001 #4",
             container: #"[{"type":"Display","data":"GRID"},{"type":"PaddingTop","data":{"px":2}},{"type":"PaddingRight","data":{"px":1}},{"type":"PaddingBottom","data":{"px":2}},{"type":"PaddingLeft","data":{"px":1}},{"type":"Position","data":"RELATIVE"},{"type":"Width","data":{"type":"length","px":30}},{"type":"Height","data":{"type":"length","px":25}},{"type":"GridTemplateRows","data":[{"px":3},{"px":14},{"px":3}]},{"type":"GridTemplateColumns","data":[{"px":2},{"px":20},{"px":2}]}]"#,
             child: #"[{"type":"Position","data":"ABSOLUTE"},{"type":"GridRowStart","data":{"type":"number","number":2}},{"type":"GridColumnStart","data":{"type":"number","number":2}},{"type":"GridRowEnd","data":{"type":"number","number":3}},{"type":"GridColumnEnd","data":{"type":"number","number":3}},{"type":"Width","data":{"type":"length","px":33}},{"type":"Height","data":{"type":"length","px":35}},{"type":"JustifySelf","data":{"type":"raw","value":"safe end"}},{"type":"Generic","data":{"propertyName":"align-self","rawValue":"safe center","_unmapped":true}}]"#,
             width: 30.0, height: 25.0, childWidth: 33.0, childHeight: 35.0,
             marks: "- 2 3"),
    ]

    private func props(_ json: String) throws -> [IRProperty] {
        try JSONDecoder().decode([IRProperty].self, from: Data(json.utf8))
    }

    private func check(_ name: String, _ p: Page, _ child: [IRProperty], _ x: Double, _ y: Double) throws {
        let plan = AbsposGridArea.plan(container: try props(p.container), child: child, columnGap: 0, rowGap: 0)
        XCTAssertEqual(plan.x.low(child: p.childWidth, content: p.width), x, accuracy: 0.001, name + " x")
        XCTAssertEqual(plan.y.low(child: p.childHeight, content: p.height), y, accuracy: 0.001, name + " y")
    }

    func testEveryMarkStandsWhereTheReferenceHasIt() throws {
        for p in pages {
            for mark in p.marks.components(separatedBy: "; ") {
                let part = mark.components(separatedBy: " ")
                // The wire spells align-self as a bare word and justify-self as {"type":…}.
                var own = "[]"
                if part[0] != "-" {
                    own = p.name.contains("justify")
                        ? #"[{"type":"JustifySelf","data":{"type":"\#(part[0])"}}]"#
                        : #"[{"type":"AlignSelf","data":"\#(part[0])"}]"#
                }
                let child = try props(p.child) + props(own)
                try check(p.name + " " + part[0], p, child, Double(part[1])!, Double(part[2])!)
            }
        }
    }

    func testSafeFallsBackToTheStartOfTheArea() throws {
        for p in safePages {
            let part = p.marks.components(separatedBy: " ")
            try check(p.name, p, props(p.child), Double(part[1])!, Double(part[2])!)
        }
    }

    /// css-anchor-position/anchor-position-grid-001: two 100 px columns, rows 50 and 100, second cell.
    private let anchorGrid = #"[{"type":"Position","data":"RELATIVE"},{"type":"Display","data":"GRID"},{"type":"GridTemplateColumns","data":[{"repeat":2,"tracks":[{"px":100}]}]},{"type":"GridTemplateRows","data":[{"px":50},{"px":100}]},{"type":"Width","data":{"type":"length","px":200}},{"type":"Height","data":{"type":"length","px":150}}]"#
    private let anchorChild = #"[{"type":"GridColumnStart","data":{"type":"number","number":2}},{"type":"GridRowStart","data":{"type":"number","number":2}},{"type":"Position","data":"ABSOLUTE"},{"type":"Width","data":{"type":"length","px":8}},{"type":"Height","data":{"type":"length","px":100}},{"type":"Left","data":{"px":0}},{"type":"Top","data":{"px":10}}]"#

    func testAnInsetCountsFromTheGridArea() throws {
        let grid = try props(anchorGrid), child = try props(anchorChild)
        let shift = AbsposGridStaticPosition.staticOffset(parentStyle: StyleBuilder.build(from: grid),
                                                          containerProperties: grid, childProperties: child)
        // The child's own left 0 / top 10 are added by its PositionApplier.
        XCTAssertEqual(shift, CGSize(width: 100, height: 50))
        // Without lines the anchor is the one it always was.
        let free = child.filter { !$0.type.hasPrefix("Grid") }
        XCTAssertEqual(AbsposGridStaticPosition.staticOffset(parentStyle: StyleBuilder.build(from: grid),
                                                             containerProperties: grid, childProperties: free), .zero)
    }

    /// The whole way through the renderer: the mark of an rtl and of a vertical grid.
    @MainActor
    func testTheRendererDrawsTheMarkInItsArea() throws {
        for name in ["align-self-001", "align-self-rtl-001", "align-self-vertWM-001", "justify-self-001"] {
            let p = try XCTUnwrap(pages.first(where: { $0.name == name }))
            let mark = try XCTUnwrap(p.marks.components(separatedBy: "; ").first(where: { $0.hasPrefix("CENTER") || $0.hasPrefix("center") }))
            let part = mark.components(separatedBy: " ")
            let own = name.contains("justify") ? #"{"type":"JustifySelf","data":{"type":"center"}}"#
                                               : #"{"type":"AlignSelf","data":"CENTER"}"#
            let blue = #"{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":1},"original":"blue"}}"#
            let doc = #"{"id":"g","name":"g","properties":"# + p.container + #"},"#
                + #"{"id":"c","name":"c","slot":{"parent":"g"},"properties":"#
                + p.child.dropLast() + "," + own + "," + blue + "]}"
            let style = StyleBuilder.build(from: try props(p.container))
            let left = AbsposGridStaticPosition.paddingEdge(style, \.left)
            let top = AbsposGridStaticPosition.paddingEdge(style, \.top)
            let expected = CGRect(x: left + CGFloat(Double(part[1])!), y: top + CGFloat(Double(part[2])!),
                                  width: CGFloat(p.childWidth), height: CGFloat(p.childHeight))
            XCTAssertEqual(try VerticalDocRaster.box(doc, VerticalDocRaster.isBlue), expected, name)
        }
    }
}
