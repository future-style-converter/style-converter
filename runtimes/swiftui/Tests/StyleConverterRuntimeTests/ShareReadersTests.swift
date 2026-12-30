//
//  ShareReadersTests.swift — wave 61 (repair R2)
//
//  A share and a length together in corners, basic shapes and backgrounds: the picture of
//  the pixels. Wires as the converter writes them; twins of RadiusSharesTest,
//  ClipSharesTest and PositionTextTest on Compose.
//

import SwiftUI
import XCTest
@testable import StyleConverterRuntime

final class ShareReadersTests: XCTestCase {

    private func property(_ type: String, _ json: String) throws -> IRProperty {
        IRProperty(type: type, data: try JSONDecoder().decode(IRValue.self, from: Data(json.utf8)))
    }

    private let half = #"{"original":{"v":50.0,"u":"PERCENT"}}"#

    // MARK: corners

    private func corner(_ json: String) throws -> BorderRadiusCorner {
        let cfg = try XCTUnwrap(BorderRadiusExtractor.extract(from: [property("BorderTopLeftRadius", json)]))
        return cfg.topLeft.resolved(in: CGSize(width: 200, height: 100))
    }

    func testTheWidthGivesOneRadiusAndTheHeightTheOther() throws {
        let c = try corner(#"{"expr":"calc(10% + 5px)"}"#)
        XCTAssertEqual(c.x, 25, accuracy: 0.01)
        XCTAssertEqual(c.y, 15, accuracy: 0.01)
        let pair = try corner(#"{"horizontal":{"expr":"min(50%, 24px)"},"vertical":{"px":7.0}}"#)
        XCTAssertEqual(pair.x, 24, accuracy: 0.01)
        XCTAssertEqual(pair.y, 7, accuracy: 0.01)
        XCTAssertEqual(try corner(#"{"expr":"calc(1% - 50px)"}"#).x, 0)
        let unreadable = BorderRadiusExtractor.extract(from: [try property("BorderTopLeftRadius", #"{"expr":"calc(1px * 1px)"}"#)])
        XCTAssertEqual(unreadable?.hasAny, false)
    }

    // MARK: basic shapes

    private func outline(_ wire: String, _ size: CGSize = CGSize(width: 200, height: 100)) throws -> CGRect {
        let cfg = try XCTUnwrap(ClipExtractor.extract(from: [property("ClipPath", wire)]))
        guard case .shares(let held)? = cfg.shape else { XCTFail("not held: \(wire)"); return .null }
        let shape = ClipSharesShape(wire: held, ref: ClipRef(box: cfg.geometryBox, metrics: cfg.box))
        return shape.path(in: CGRect(origin: .zero, size: size)).boundingRect
    }

    private func equal(_ a: CGRect, _ b: CGRect, line: UInt = #line) {
        for (x, y) in [(a.minX, b.minX), (a.minY, b.minY), (a.maxX, b.maxX), (a.maxY, b.maxY)] {
            XCTAssertEqual(x, y, accuracy: 0.05, line: line)
        }
    }

    func testInsetCircleEllipsePolygon() throws {
        let inset = #"{"type":"inset","t":{"expr":"calc(10% + 2px)"},"r":{"expr":"min(50%, 30px)"},"b":{"px":4.0},"l":{"original":{"v":5.0,"u":"PERCENT"}},"round":{"expr":"calc(5% + 4px)"}}"#
        equal(try outline(inset), CGRect(x: 10, y: 12, width: 160, height: 84))
        // Half the diagonal over the root of two, less 4px (css-shapes-1 section 3.1).
        equal(try outline(#"{"type":"circle","expr":"calc(50% - 4px)"}"#), CGRect(x: 24.94, y: -25.06, width: 150.12, height: 150.12))
        let circle = #"{"type":"circle","r":{"expr":"min(50%, 40px)"},"pos":{"x":{"expr":"calc(50% - 8px)"},"y":\#(half)}}"#
        equal(try outline(circle), CGRect(x: 52, y: 10, width: 80, height: 80))
        let ellipse = #"{"type":"ellipse","rx":{"expr":"calc(50% - 20px)"},"ry":{"px":10.0},"pos":{"x":\#(half),"y":\#(half)}}"#
        equal(try outline(ellipse), CGRect(x: 20, y: 40, width: 160, height: 20))
        let polygon = #"{"type":"polygon","points":[{"x":{"px":0.0},"y":{"px":0.0}},{"x":{"expr":"calc(100% - 20px)"},"y":{"px":0.0}},{"x":50.0,"y":100.0}]}"#
        equal(try outline(polygon), CGRect(x: 0, y: 0, width: 180, height: 100))
    }

    func testXywhAndRectTakePercentages() throws {
        let xywh = #"{"type":"xywh","x":{"original":{"v":10.0,"u":"PERCENT"}},"y":{"px":5.0},"w":\#(half),"h":{"expr":"calc(50% - 4px)"},"round":{"px":3.0}}"#
        equal(try outline(xywh), CGRect(x: 20, y: 5, width: 100, height: 46))
        let rect = #"{"type":"rect","t":{"original":{"v":10.0,"u":"PERCENT"}},"r":"auto","b":\#(half),"l":{"px":0.0}}"#
        equal(try outline(rect), CGRect(x: 0, y: 10, width: 200, height: 40))
    }

    func testALengthNobodyCanReadMakesNoClip() throws {
        let wire = #"{"type":"inset","t":{"expr":"calc(1px * 1px)"},"r":{"px":0.0},"b":{"px":0.0},"l":{"px":0.0}}"#
        XCTAssertNil(ClipExtractor.extract(from: [try property("ClipPath", wire)])?.shape)
    }

    // MARK: backgrounds

    private func start(_ type: String, _ wire: String) throws -> CGPoint {
        let cfg = try XCTUnwrap(BackgroundPositionExtractor.extract(from: [property(type, wire)]))
        return BackgroundImageGeometry.origin(tile: CGSize(width: 40, height: 20), box: CGSize(width: 200, height: 100), x: cfg.x, y: cfg.y)
    }

    func testAPositionCountsItsShareFromTheFreeSpace() throws {
        XCTAssertEqual(try start("BackgroundPositionX", #"{"type":"raw","value":"calc(50% + 4px)"}"#).x, 84, accuracy: 0.01)
        XCTAssertEqual(try start("BackgroundPositionY", #"{"type":"raw","value":"bottom calc(10% + 4px)"}"#).y, 68, accuracy: 0.01)
        XCTAssertEqual(try start("BackgroundPositionX", #"{"type":"raw","value":"min(30px, 50%)"}"#).x, 30, accuracy: 0.01)
        let layer = #"[{"type":"two-value","x":{"type":"length","expr":"calc(50% - 10px)"},"y":{"type":"edge-offset","edge":"BOTTOM","offset":{"expr":"calc(10% + 4px)"}}}]"#
        let at = try start("BackgroundPosition", layer)
        XCTAssertEqual(at.x, 70, accuracy: 0.01)
        XCTAssertEqual(at.y, 68, accuracy: 0.01)
    }

    /// The text stands beside the shape's name: the containing block is not its measure.
    func testTheResolverLeavesTheRadiusOfACircleAlone() throws {
        let circle = try property("ClipPath", #"{"type":"circle","expr":"calc(50% - 4px)"}"#)
        var ctx = CalcEvaluator.EvalContext()
        ctx.percentBasisPx = 300
        XCTAssertEqual(DynamicValueResolver.resolve(properties: [circle], variables: .empty, calc: ctx).first?.data, circle.data)
    }

    // MARK: gaps

    func testAGapCountsItsShareFromTheContentBox() throws {
        func gap(_ type: String, _ wire: String, _ width: CGFloat?) throws -> LengthValue? {
            let read = GapExtractor.extract(from: [try property(type, wire)])
            let settled = GapShares.settled(read, width: width, height: 60)
            return type == "RowGap" ? settled?.row : settled?.column
        }
        XCTAssertEqual(try gap("ColumnGap", #"{"type":"raw","value":"calc(9px + 1%)"}"#, 150), .exact(px: 10.5))
        XCTAssertEqual(try gap("ColumnGap", #"{"type":"raw","value":"calc(9px + 1%)"}"#, nil), .exact(px: 9))
        XCTAssertEqual(try gap("ColumnGap", #"{"type":"percentage","value":10}"#, 150), .exact(px: 15))
        XCTAssertEqual(try gap("RowGap", #"{"type":"raw","value":"max(4px, 10%)"}"#, 150), .exact(px: 6))
        XCTAssertEqual(try gap("ColumnGap", #"{"type":"length","px":7}"#, 150), .exact(px: 7))
    }

    /// css-text-3 §8.1: an indent counts from the content box, too.
    func testAnIndentWithAPercentage() throws {
        func indent(_ wire: String) throws -> CGFloat? {
            let read = TextIndentExtractor.extract(from: [try property("TextIndent", wire)])
            XCTAssertNil(read?.px)
            return GapShares.indent(read?.text, of: 150)
        }
        XCTAssertEqual(try indent(#"{"type":"percentage","percentage":10.0}"#), 15)
        XCTAssertEqual(try indent(#"{"type":"length","expr":"calc(10% - 20px)"}"#), -5)
        XCTAssertEqual(TextIndentExtractor.extract(from: [try property("TextIndent", #"{"type":"length","px":7}"#)])?.px, 7)
    }

    /// css-grid-1 §11.6: a track grows to its maximum before a flexible one takes the rest.
    func testATrackGrowsToItsMaximum() {
        func widths(_ tracks: [GridTrack.Kind]) -> [CGFloat] {
            GridTrackMath.columnWidths(tracks: tracks, containerWidth: 150, columnGap: 0, maxContent: [20, 20, 20])
        }
        XCTAssertEqual(widths([.minmax(min: 45, max: 60), .flexible(weight: 1)]), [60, 90])
        XCTAssertEqual(widths([.minmax(min: 45, max: 60), .minmax(min: 20, max: 200)]), [60, 90])
        XCTAssertEqual(widths([.minmax(min: 45, max: 60), .fixed(px: 100)]), [50, 100])
    }

    // MARK: tracks

    private func columns(_ text: String, _ width: CGFloat?, content: CGFloat = 30) throws -> [CGFloat] {
        let written = try property("GridTemplateColumns", "{\"expr\":\"\(text)\"}")
        let typed = WrittenValue.typed(written, LengthText.Bases(em: 16))
        var layout: LayoutAggregate? = LayoutAggregate()
        GridExtractor.contribute([typed.map { IRProperty(type: written.type, data: $0) } ?? written], into: &layout!)
        GridRepeatCount.writeOut(&layout, contentWidth: width, gap: 8, items: 12)
        let kinds = try XCTUnwrap(layout?.gridTemplateColumns).tracks.map(\.kind)
        return GridTrackMath.columnWidths(tracks: kinds, containerWidth: width, columnGap: 8, maxContent: kinds.map { _ in content })
    }

    func testATrackCountsItsShareFromTheGrid() throws {
        XCTAssertEqual(try columns("calc(50% - 4px) calc(50% - 4px)", 200), [96, 96])
        XCTAssertEqual(try columns("min(50%, 60px) 1fr", 200), [60, 132])
        XCTAssertEqual(try columns("minmax(calc(10% + 8px), 20px) 1fr", 200), [28, 164])
        XCTAssertEqual(try columns("repeat(2, calc(25% - 2px)) 1fr", 200), [48, 48, 88])
        XCTAssertEqual(try columns("repeat(auto-fill, calc(25% - 6px))", 200).count, 4)
        XCTAssertEqual(try columns("repeat(auto-fill, minmax(calc(25% - 6px), 1fr))", 200), [44, 44, 44, 44])
        XCTAssertEqual(try columns("calc(50% - 4px) auto", nil), [30, 30])
    }

    func testARowCountsItsShareFromADefiniteHeight() {
        let rows: [GridTrack.Kind] = [.share(min: "calc(50% - 4px)", max: "calc(50% - 4px)"), .automatic]
        XCTAssertEqual(GridTrackMath.rowHeights(template: rows, autoRows: nil, rowCount: 2, items: [], room: 100), [46, 0])
        XCTAssertEqual(GridTrackMath.rowHeights(template: rows, autoRows: nil, rowCount: 2, items: []), [0, 0])
    }

    func testATileOfAShareAndALength() throws {
        let cfg = try XCTUnwrap(BackgroundSizeExtractor.extract(from: [property("BackgroundSize", #"[{"w":{"expr":"calc(50% - 4px)"},"h":{"expr":"min(50%, 30px)"}}]"#)]))
        let tile = BackgroundImageGeometry.gradientTileSize(box: CGSize(width: 200, height: 100), size: cfg.layers.first)
        XCTAssertEqual(tile.width, 96, accuracy: 0.01)
        XCTAssertEqual(tile.height, 30, accuracy: 0.01)
    }
}
