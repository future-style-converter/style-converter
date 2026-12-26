//
//  DecorationLineRulesTests.swift
//  Wave 58, lane L12 — the rows Chrome 155 paints under the bundled Inter
//  face, read off its pictures. Row 0 is the first row under the baseline.
//  TWIN: DecorationLineRulesTest.kt, the same tables.
//

import XCTest
@testable import StyleConverterRuntime

final class DecorationLineRulesTests: XCTestCase {

    private typealias Kind = DecorationColorOps.LineKind

    /// Font size, first row of underline, overline and line-through, and the
    /// number of rows each has.
    private let solidRows: [[CGFloat]] = [
        [10, 1, -11, -4, 1], [12, 1, -13, -5, 1], [14, 1, -15, -5, 1], [16, 1, -17, -6, 1],
        [18, 1, -18, -7, 1], [19, 1, -19, -7, 1], [20, 1, -21, -7, 2], [21, 2, -22, -8, 2],
        [22, 2, -23, -8, 2], [24, 2, -25, -9, 2], [26, 2, -27, -10, 2], [28, 2, -29, -10, 2],
        [30, 2, -32, -11, 3], [32, 2, -34, -12, 3], [36, 2, -38, -13, 3], [40, 2, -43, -15, 4],
        [44, 3, -47, -17, 4], [48, 3, -51, -18, 4], [50, 3, -53, -18, 5], [60, 3, -64, -22, 6],
        [64, 4, -68, -24, 6], [80, 4, -86, -30, 8], [92, 5, -98, -34, 9], [100, 5, -107, -37, 10],
    ]

    /// The ops of one line of `size` px text, counted from its baseline.
    private func ops(_ size: CGFloat, _ kind: Kind, _ style: DecorationOps.LineStyle,
                     thickness declared: CGFloat? = nil, offset: CGFloat? = nil) -> [DecorationOps.Op] {
        // Inter's ascent; the label reads it from the face.
        let ascent = size * 0.96875
        let thickness = DecorationMetrics.thickness(fontSizePx: size, explicitPx: declared)
        let top = DecorationMetrics.top(kind: kind, ascentPx: ascent, thickness: thickness, underlineOffsetPx: offset)
        return DecorationOps.styleOps(left: 20, top: top - ascent.rounded(), width: 190,
                                      thicknessPx: thickness, style: style, kind: kind)
    }

    /// First row and number of rows of every band.
    private func rows(_ ops: [DecorationOps.Op]) -> [[CGFloat]] {
        ops.map { op in
            guard case let .band(_, top, _, height) = op else { return [] }
            return [top, height]
        }
    }

    private struct Wave: Equatable { let centerY, period, reach, thickness: CGFloat }

    private func wave(_ size: CGFloat, _ kind: Kind, offset: CGFloat? = nil) throws -> Wave {
        guard case let .wave(left, right, centerY, period, reach, thickness)? =
                ops(size, kind, .wavy, offset: offset).first else { throw XCTSkip("no wave") }
        XCTAssertEqual([left, right], [20, 210])
        return Wave(centerY: centerY, period: period, reach: reach, thickness: thickness)
    }

    func testASolidLineStartsAndEndsWhereChromesDoesAtEverySize() {
        for r in solidRows {
            XCTAssertEqual(rows(ops(r[0], .underline, .solid)), [[r[1], r[4]]], "underline at \(r[0])")
            XCTAssertEqual(rows(ops(r[0], .overline, .solid)), [[r[2], r[4]]], "overline at \(r[0])")
            XCTAssertEqual(rows(ops(r[0], .lineThrough, .solid)), [[r[3], r[4]]], "line-through at \(r[0])")
        }
    }

    func testADeclaredThicknessIsRoundedAnAutomaticOneLosesItsFraction() {
        XCTAssertEqual(rows(ops(32, .underline, .solid, thickness: 1.5)), [[1, 2]])
        XCTAssertEqual(rows(ops(32, .underline, .solid, thickness: 2.7)), [[2, 3]])
        XCTAssertEqual(rows(ops(32, .lineThrough, .solid, thickness: 6)), [[-13, 6]])
        // css-text-decor/text-decoration-dotted-001: 5, 10, 15 px between baseline and dots.
        XCTAssertEqual([10, 20, 30].map(DecorationLineRules.underlineGap), [5, 10, 15])
    }

    func testADoubleLineIsTwoLinesTheSecondAwayFromTheText() {
        func tops(_ size: CGFloat, _ kind: Kind) -> [CGFloat] { rows(ops(size, kind, .double)).map { $0[0] } }
        XCTAssertEqual(tops(16, .underline), [1, 4])
        XCTAssertEqual(tops(24, .underline), [2, 5])
        XCTAssertEqual(tops(50, .underline), [3, 9])
        XCTAssertEqual(tops(16, .overline), [-17, -20])
        XCTAssertEqual(tops(50, .overline), [-53, -59])
        XCTAssertEqual(tops(16, .lineThrough), [-6, -4])
        XCTAssertEqual(tops(24, .lineThrough), [-9, -5])
        XCTAssertEqual(tops(50, .lineThrough), [-18, -12])
    }

    func testAnUnderlineOffsetMovesDoubleAndWavyLinesToo() throws {
        XCTAssertEqual(rows(ops(32, .underline, .double, offset: 5)), [[5, 3], [9, 3]])
        XCTAssertEqual(rows(ops(32, .underline, .double, offset: 8.5)), [[9, 3], [13, 3]])
        // The wave: rows 4 to 14 in Chrome, so its middle is in row 9.
        XCTAssertEqual(try wave(32, .underline, offset: 5).centerY, 9.5)
    }

    func testTheWaveHasBlinksPeriodAndReach() throws {
        // css-text-decor/text-decoration-style-multiple: a green wave through 50 px letters.
        XCTAssertEqual(try wave(50, .lineThrough), Wave(centerY: -17.5, period: 23, reach: 16.5, thickness: 5))
        let sizes: [CGFloat] = [16, 24, 32, 50]
        XCTAssertEqual(try sizes.map { try wave($0, .underline).period }, [9, 11, 15, 23])
        XCTAssertEqual(try sizes.map { try wave($0, .underline).reach }, [5.5, 8.5, 10.5, 16.5])
        XCTAssertEqual(try sizes.map { try wave($0, .underline).centerY }, [4.5, 5.5, 6.5, 9.5])
        XCTAssertEqual(try sizes.map { try wave($0, .overline).centerY }, [-19.5, -27.5, -37.5, -58.5])
        XCTAssertEqual(try sizes.map { try wave($0, .lineThrough).centerY }, [-5.5, -8.5, -11.5, -17.5])
    }

    /// text-decoration-inset-012: 32 px letters in vertical text. Chrome's line
    /// starts 5 px under their baseline, at any thickness.
    func testVerticalTextIsUnderlinedUnderTheEmBox() throws {
        let sizes: [CGFloat] = [16, 22, 32, 50, 64]
        XCTAssertEqual(sizes.map { DecorationLineRules.verticalUnderlineGap(fontSizePx: $0) }, [3, 4, 5, 8, 9])
        func flow(_ declarations: [(String, String)]) throws -> Bool {
            DecorationLineRules.isUnderEmBox(try declarations.map { type, value in
                let json = #"{"type":"\#(type)","data":"\#(value)"}"#
                return try JSONDecoder().decode(IRProperty.self, from: Data(json.utf8))
            })
        }
        XCTAssertTrue(try flow([("WritingMode", "VERTICAL_RL")]))
        XCTAssertFalse(try flow([("WritingMode", "SIDEWAYS_RL")]))
        XCTAssertFalse(try flow([("WritingMode", "VERTICAL_LR"), ("TextOrientation", "SIDEWAYS")]))
        XCTAssertFalse(try flow([]))
    }
}
