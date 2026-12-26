//
//  MulticolBoxFlowTests.swift — wave 58 lane L4.
//
//  Every row is a random page that Chrome 155 laid out; the numbers are its
//  getClientRects(). The same rows stand in MulticolBoxFlowTest.kt.
//
//  `width count gap height column-height rows|- row-gap fill | boxes | pieces
//  of each box, in tree order | container height`. A box is `(height
//  [t|b|l|r]band words children)`; a piece is `x,y,width,height`.
//

import XCTest
@testable import StyleConverterRuntime

final class MulticolBoxFlowTests: XCTestCase {
    typealias Box = MulticolBoxFlow.Box
    typealias Columns = MulticolBoxFlow.Columns

    private let chrome = """
    40 2 0 - 45 rows 5 balance | (10 t5 b5 l2 r3 whole) | 0,0,20,20 | 45
    20 1 0 - - - 0 auto | (20) (60 t15 b10) | 0,0,20,20; 0,20,20,85 | 105
    40 2 0 120 - - 0 auto | (50) (60 b5 clone) | 0,0,20,50; 0,50,20,65 | 120
    110 4 10 - 80 rows 0 auto | (auto (40 avoid)) | 0,0,20,40; 0,0,20,40 | 80
    20 1 10 105 - - 0 auto | (auto t5 clone (80)) | 0,0,20,85; 0,5,20,80 | 105
    60 3 0 - 75 rows 0 balance | (auto (50 whole)) | 0,0,20,50; 0,0,20,50 | 75
    80 4 0 - 60 rows 5 balance | (10 t5 b15 l2 r3 avoid whole) | 0,0,20,30 | 60
    50 2 10 - 25 rows 0 auto | (25 whole) (15 avoid) | 0,0,20,25; 30,0,20,15 | 25
    80 3 10 - 50 rows 0 auto | (20 t10 l2 r3 avoid) (15) | 0,0,20,30; 0,30,20,15 | 50
    20 1 10 95 - rows 0 auto | (auto l2 r3 avoid (40 whole)) | 0,0,20,40; 2,0,15,40 | 95
    80 3 10 40 - - 0 balance | (75 t5) (45 t10) | 0,0,20,40 30,0,20,40; 60,0,20,40 90,0,20,15 | 40
    20 1 0 65 - rows 5 balance | (5 (5)) (auto (15)) | 0,0,20,5; 0,0,20,5; 0,5,20,15; 0,5,20,15 | 65
    20 1 0 - 60 rows 5 balance | (75) (5 span) (40) | 0,0,20,60 0,65,20,15; 0,80,20,5; 0,85,20,40 | 125
    80 4 0 100 65 rows 5 auto | (80 t5 b5 l2 r3 clone) (60) | 0,0,20,65 20,0,20,35; 20,35,20,30 40,0,20,30 | 100
    110 4 10 - 75 rows 10 balance | (60 t10 b5 l2 r3) | 0,0,20,18.75 30,0,20,18.75 60,0,20,18.75 90,0,20,18.75 | 75
    20 1 0 20 80 rows 5 auto | (55 b5 l2 r3 avoid whole) (80 t5 b5 l2 r3 clone) | 0,0,20,60; 0,60,20,20 0,85,20,80 | 20
    80 4 0 65 - rows 0 auto | (auto t5 l2 r3 clone (15)) (25 t5 b5 whole clone) | 0,0,20,20; 2,5,15,15; 0,20,20,35 | 65
    40 2 0 - 35 rows 0 auto | (70) (30 span) (40) | 0,0,20,35 20,0,20,35; 0,35,40,30; 0,65,20,5 20,65,20,5 0,70,20,30 | 105
    110 4 10 35 - - 0 balance | (5 t5 b5) (55) (20) | 0,0,20,15; 0,15,20,7.5 30,0,20,22.5 60,0,20,22.5 90,0,20,2.5; 90,2.5,20,20 | 35
    80 4 0 - 35 rows 0 balance | (auto (10)) (55) | 0,0,20,10; 0,0,20,10; 0,10,20,6.25 20,0,20,16.25 40,0,20,16.25 60,0,20,16.25 | 35
    110 4 10 75 - rows 5 auto | (20 l2 r3) (35 t5 whole clone break) (80 t5 l2 r3) | 0,0,20,20; 30,0,20,40; 30,40,20,35 60,0,20,50 | 75
    40 2 0 50 - rows 0 balance | (auto (25)) (5) (80) | 0,0,20,25; 0,0,20,25; 0,25,20,5; 0,30,20,20 20,0,20,50 0,50,20,5 20,50,20,5 | 50
    110 4 10 - 45 rows 10 auto | (50) (15 span) (5) | 0,0,20,12.5 30,0,20,12.5 60,0,20,12.5 90,0,20,12.5; 0,12.5,110,15; 0,27.5,20,5 | 45
    50 2 10 45 - rows 10 auto | (10) (20 t15 b10 l2 r3 avoid) (80 t10 b10 clone) | 0,0,20,10; 30,0,20,45; 0,55,20,45 30,55,20,45 0,110,20,45 30,110,20,25 | 45
    50 2 10 110 - rows 10 balance | (auto (auto (25) (20)) (auto l2 r3 (10))) (40 whole break) | 0,0,20,55; 0,0,20,45; 0,0,20,25; 0,25,20,20; 0,45,20,10; 2,45,15,10; 30,0,20,40 | 110
    60 3 0 - 55 rows 5 balance | (20) (60 (85 (75) (75)) (20) (55)) (65) | 0,0,20,20; 0,20,20,35 20,0,20,25; 0,20,20,35 20,0,20,50; 0,20,20,35 20,0,20,40; 20,40,20,15 40,0,20,55 0,60,20,5; 20,50,20,5 40,0,20,15; 40,15,20,40 0,60,20,5 20,60,20,5 40,60,20,5; 20,25,20,30 40,0,20,35 | 115
    20 1 10 - 40 rows 5 balance | (auto (auto (10))) (25 span) (35) (30 span) (80) | 0,0,20,10; 0,0,20,10; 0,0,20,10; 0,10,20,25; 0,35,20,5 0,45,20,30; 0,90,20,30; 0,120,20,10 0,135,20,40 0,180,20,30 | 220
    """.split(separator: "\n").map(String.init)
    /// Chrome reports 64ths, and the rows are written with two digits.
    private let tolerance = 0.05

    /// Reads `(height words (child) ...)`; ids count in tree order from 1.
    private struct Reader {
        let tokens: [String]
        var at = 0
        var ids = 0

        init(_ text: String) {
            let spaced = text.replacingOccurrences(of: "(", with: " ( ").replacingOccurrences(of: ")", with: " ) ")
            tokens = spaced.split(separator: " ").map(String.init)
        }

        mutating func boxes() -> [Box] {
            var out: [Box] = []
            while at < tokens.count, tokens[at] == "(" {
                ids += 1
                var box = Box(id: String(ids))
                box.height = Double(tokens[at + 1])
                at += 2
                while tokens[at] != ")" {
                    if tokens[at] == "(" { box.children = boxes(); continue }
                    let word = tokens[at]
                    at += 1
                    switch word {
                    case "avoid": box.avoid = true
                    case "whole": box.whole = true
                    case "clone": box.clone = true
                    case "span": box.spanner = true
                    case "break": box.breakBefore = true
                    default: band(word, &box)
                    }
                }
                at += 1
                out.append(box)
            }
            return out
        }

        private func band(_ word: String, _ box: inout Box) {
            let px = Double(word.dropFirst()) ?? .nan
            switch word.first {
            case "t": box.top = px
            case "b": box.bottom = px
            case "l": box.left = px
            default: box.right = px
            }
        }
    }

    private func columns(_ text: String) -> Columns {
        let v = text.split(separator: " ").map(String.init)
        var c = Columns(widthPx: Double(v[0]) ?? .nan, count: Int(v[1]) ?? 0)
        c.gapPx = Double(v[2]) ?? .nan
        c.heightPx = Double(v[3])
        c.rowHeightPx = Double(v[4])
        c.wraps = v[5] == "rows"
        c.rowGapPx = Double(v[6]) ?? .nan
        c.fillAuto = v[7] == "auto"
        return c
    }

    func testB1EveryRowIsLaidOutAsChromeDoesIt() throws {
        XCTAssertEqual(chrome.count, 27)
        for row in chrome {
            let parts = row.components(separatedBy: " | ")
            var reader = Reader(parts[1])
            let plan = try MulticolBoxFlow.plan(Box(id: "root", children: reader.boxes()), in: columns(parts[0]))
            XCTAssertEqual(plan.heightPx, Double(parts[3]) ?? .nan, accuracy: tolerance, row)
            for (i, pieces) in parts[2].components(separatedBy: ";").enumerated() {
                let expected = pieces.split(separator: " ").map { $0.split(separator: ",").compactMap { Double($0) } }
                let mine = plan.pieces.filter { $0.id == String(i + 1) && $0.height > 0.02 }
                let actual = mine.map { [$0.x, $0.y, $0.width, $0.height] }
                XCTAssertEqual(expected.count, actual.count, "\(row): pieces of box \(i + 1): \(actual)")
                for (e, a) in zip(expected, actual) {
                    for k in 0..<4 { XCTAssertEqual(e[k], a[k], accuracy: tolerance, "\(row): box \(i + 1)") }
                }
            }
        }
    }

    func testB2ALineOfTextIsNeverCut() throws {
        var text = Box(id: "text")
        text.lineCount = 5
        text.linePx = 20
        var two = Columns(widthPx: 100, count: 2)
        two.heightPx = 50
        two.fillAuto = true
        let plan = try MulticolBoxFlow.plan(Box(id: "root", children: [text]), in: two)
        // Two whole lines per 50px column; the third column overflows sideways.
        XCTAssertEqual(plan.pieces.map(\.x), [0, 50, 100])
        XCTAssertEqual(plan.pieces.map(\.height), [50, 50, 20])
        XCTAssertEqual(plan.rows.map(\.filled), [3])
    }

    func testB3ShapesThatNobodyComparedWithABrowserAreRefused() {
        var auto = Columns(widthPx: 100, count: 2)
        auto.heightPx = 50
        auto.fillAuto = true
        var balanced = auto
        balanced.fillAuto = false
        func refused(_ columns: Columns, _ box: Box, line: UInt = #line) {
            XCTAssertThrowsError(try MulticolBoxFlow.plan(Box(id: "root", children: [box]), in: columns), line: line)
        }
        refused(auto, Box(id: "1", height: 60, whole: true))                       // taller than a column
        refused(auto, Box(id: "1", height: 45, bottom: 10))                        // an edge in the closing border
        refused(balanced, Box(id: "1", height: 20, top: 5, clone: true))
        refused(auto, Box(id: "1", children: [Box(id: "2", height: 9, spanner: true)], top: 5))
    }
}
