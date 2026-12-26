//
//  RatioUsedSizeTests.swift
//  Wave 58 (lane L30, U1) — the ratio of a padded box and the automatic
//  minimum size. Documents: css-sizing/aspect-ratio of the wave57-final run,
//  the `<p>` left out. Reference: a green 100x100 square in all of them; the
//  boxes of 004 … 007 stand two together, 50 px high each.
//
//  MUST FAIL without the fix: with `filling` returning its input, no box
//  has the missing axis. Same tables as Compose RatioUsedSizeTest.
//

import XCTest
@testable import StyleConverterRuntime

final class RatioUsedSizeTests: XCTestCase {

    private func roots(_ json: String) throws -> [IRComponent] {
        // Decoding a document composes its tree already.
        try JSONDecoder().decode(IRDocument.self, from: Data(json.utf8)).components
    }

    /// The capture's style of one box: undeclared box-sizing is content-box.
    private func style(_ c: IRComponent) -> ComponentStyle {
        var s = StyleBuilder.build(from: c.properties)
        s.size.boxSizing = SizeApplierMath.effectiveBoxSizing(declared: s.size.boxSizing, wptCaptureMode: true)
        return s
    }

    private func px(_ v: LengthValue?) -> Double {
        if case .exact(let n)? = v { return Double(n) }
        return -1
    }

    /// The declared-coordinate sizes of every root of a document.
    private func sizes(_ json: String) throws -> [[Double]] {
        try roots(json).map { c in
            let size = RatioUsedSize.filling(style(c), component: c)
            return [px(size.width), px(size.height)]
        }
    }

    /// The ratio works on the box that box-sizing names, an `auto` ratio on the content box.
    func testPaddedBoxes() throws {
        XCTAssertEqual(try sizes(Self.borderBoxWidth), [[100, 50], [100, 50]])
        // Content-box sizes: 50 px of padding come on top of the width.
        XCTAssertEqual(try sizes(Self.contentBoxWidth), [[50, 50], [50, 50]])
        XCTAssertEqual(try sizes(Self.borderBoxHeight), [[100, 50], [100, 50]])
        XCTAssertEqual(try sizes(Self.contentBoxHeight), [[100, 25], [100, 25]])
    }

    func testContentLargerThanTheRatioSizeGrowsTheBox() throws {
        for json in [Self.tallChild, Self.verticalWideChild, Self.wideChild,
                     Self.absoluteTallChild, Self.absoluteWideChild] {
            XCTAssertEqual(try sizes(json), [[100, 100]])
        }
    }

    /// Every other box keeps its size bag.
    func testRefusals() throws {
        // block-aspect-ratio-013: the child is smaller than the ratio size.
        XCTAssertEqual(try sizes(Self.shortChild), [[100, -1]])
        let c = try roots(Self.tallChild)[0]
        func height(_ extra: [IRProperty], tag: String? = nil, text: String? = nil) -> Double {
            let changed = IRComponent(id: c.id, name: c.name, properties: c.properties + extra, selectors: nil,
                                      media: nil, children: c.children, slot: nil, text: text, pseudos: nil,
                                      meta: tag.map { IRMeta(sourceTag: $0, role: nil) })
            return px(RatioUsedSize.filling(style(changed), component: changed).height)
        }
        let zero = IRValue.object(["type": .string("length"), "px": .double(0)])
        XCTAssertEqual(height([IRProperty(type: "MinHeight", data: zero)]), -1)             // the author's minimum
        XCTAssertEqual(height([IRProperty(type: "OverflowX", data: .string("HIDDEN"))]), -1) // a box that clips
        XCTAssertEqual(height([IRProperty(type: "Height", data: zero)]), 0)                 // both axes known
        XCTAssertEqual(height([], text: "x"), -1)
        XCTAssertEqual(height([], tag: "img"), -1)
    }

    func testArithmetic() {
        func r(_ auto: Bool, _ border: Bool, _ content: Double?, max: Double? = nil) -> Double {
            RatioUsedSize.missingAxis(known: 100, factor: 0.5, autoRatio: auto, borderBox: border,
                                      bandKnown: 50, bandMissing: 20, content: content, max: max)
        }
        XCTAssertEqual(r(false, true, nil), 50)
        XCTAssertEqual(r(true, true, nil), 45)              // (100-50)/2 + 20
        XCTAssertEqual(r(true, false, nil), 50)
        XCTAssertEqual(r(false, true, 60), 80)              // 60 + 20 of band
        XCTAssertEqual(r(false, true, 60, max: 60), 60)
        XCTAssertEqual(r(false, true, 60, max: 10), 50)
    }

    /// wave57-final per-test IR, verbatim.
    private static let borderBoxWidth = #"""
    {"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-sizing__aspect-ratio__block-aspect-ratio-004__1-131","name":"wpt__css-sizing__aspect-ratio__block-aspect-ratio-004__1","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"Width","data":{"type":"length","px":100}},{"type":"AspectRatio","data":{"ratio":{"w":2,"h":1},"normalizedRatio":2}},{"type":"BoxSizing","data":"BORDER_BOX"},{"type":"PaddingLeft","data":{"px":50}}],"meta":{"role":"ws-after"}},{"id":"wpt__css-sizing__aspect-ratio__block-aspect-ratio-004__2-132","name":"wpt__css-sizing__aspect-ratio__block-aspect-ratio-004__2","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"Width","data":{"type":"length","px":100}},{"type":"AspectRatio","data":{"ratio":{"auto":true,"w":1,"h":1},"normalizedRatio":1}},{"type":"BoxSizing","data":"BORDER_BOX"},{"type":"PaddingLeft","data":{"px":50}}]}]}
    """#
    private static let contentBoxWidth = #"""
    {"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-sizing__aspect-ratio__block-aspect-ratio-005__1-134","name":"wpt__css-sizing__aspect-ratio__block-aspect-ratio-005__1","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"Width","data":{"type":"length","px":50}},{"type":"AspectRatio","data":{"ratio":{"w":1,"h":1},"normalizedRatio":1}},{"type":"PaddingLeft","data":{"px":50}}],"meta":{"role":"ws-after"}},{"id":"wpt__css-sizing__aspect-ratio__block-aspect-ratio-005__2-135","name":"wpt__css-sizing__aspect-ratio__block-aspect-ratio-005__2","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"Width","data":{"type":"length","px":50}},{"type":"AspectRatio","data":{"ratio":{"auto":true,"w":1,"h":1},"normalizedRatio":1}},{"type":"PaddingLeft","data":{"px":50}}]}]}
    """#
    private static let borderBoxHeight = #"""
    {"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-sizing__aspect-ratio__block-aspect-ratio-006__1-137","name":"wpt__css-sizing__aspect-ratio__block-aspect-ratio-006__1","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"Height","data":{"type":"length","px":50}},{"type":"AspectRatio","data":{"ratio":{"w":2,"h":1},"normalizedRatio":2}},{"type":"BoxSizing","data":"BORDER_BOX"},{"type":"PaddingTop","data":{"px":25}}],"meta":{"role":"ws-after"}},{"id":"wpt__css-sizing__aspect-ratio__block-aspect-ratio-006__2-138","name":"wpt__css-sizing__aspect-ratio__block-aspect-ratio-006__2","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"Height","data":{"type":"length","px":50}},{"type":"AspectRatio","data":{"ratio":{"auto":true,"w":4,"h":1},"normalizedRatio":4}},{"type":"BoxSizing","data":"BORDER_BOX"},{"type":"PaddingTop","data":{"px":25}}]}]}
    """#
    private static let contentBoxHeight = #"""
    {"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-sizing__aspect-ratio__block-aspect-ratio-007__1-140","name":"wpt__css-sizing__aspect-ratio__block-aspect-ratio-007__1","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"Height","data":{"type":"length","px":25}},{"type":"AspectRatio","data":{"ratio":{"w":4,"h":1},"normalizedRatio":4}},{"type":"PaddingTop","data":{"px":25}}],"meta":{"role":"ws-after"}},{"id":"wpt__css-sizing__aspect-ratio__block-aspect-ratio-007__2-141","name":"wpt__css-sizing__aspect-ratio__block-aspect-ratio-007__2","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"Height","data":{"type":"length","px":25}},{"type":"AspectRatio","data":{"ratio":{"auto":true,"w":4,"h":1},"normalizedRatio":4}},{"type":"PaddingTop","data":{"px":25}}]}]}
    """#
    private static let tallChild = #"""
    {"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-sizing__aspect-ratio__block-aspect-ratio-009__1-146","name":"wpt__css-sizing__aspect-ratio__block-aspect-ratio-009__1","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"Width","data":{"type":"length","px":100}},{"type":"AspectRatio","data":{"ratio":{"w":2,"h":1},"normalizedRatio":2}}]},{"id":"aspect-ratio__block-aspect-ratio-009__1__0-147","name":"aspect-ratio__block-aspect-ratio-009__1__0","properties":[{"type":"Height","data":{"type":"length","px":100}}],"slot":{"parent":"wpt__css-sizing__aspect-ratio__block-aspect-ratio-009__1-146"}}]}
    """#
    private static let verticalWideChild = #"""
    {"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-sizing__aspect-ratio__block-aspect-ratio-014__1-164","name":"wpt__css-sizing__aspect-ratio__block-aspect-ratio-014__1","properties":[{"type":"WritingMode","data":"VERTICAL_LR"},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"Height","data":{"type":"length","px":100}},{"type":"AspectRatio","data":{"ratio":{"w":1,"h":2},"normalizedRatio":0.5}}]},{"id":"aspect-ratio__block-aspect-ratio-014__1__0-165","name":"aspect-ratio__block-aspect-ratio-014__1__0","properties":[{"type":"Width","data":{"type":"length","px":100}}],"slot":{"parent":"wpt__css-sizing__aspect-ratio__block-aspect-ratio-014__1-164"}}]}
    """#
    private static let wideChild = #"""
    {"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-sizing__aspect-ratio__block-aspect-ratio-015__1-167","name":"wpt__css-sizing__aspect-ratio__block-aspect-ratio-015__1","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"Height","data":{"type":"length","px":100}},{"type":"AspectRatio","data":{"ratio":{"w":1,"h":2},"normalizedRatio":0.5}}]},{"id":"aspect-ratio__block-aspect-ratio-015__1__0-168","name":"aspect-ratio__block-aspect-ratio-015__1__0","properties":[{"type":"Width","data":{"type":"length","px":100}}],"slot":{"parent":"wpt__css-sizing__aspect-ratio__block-aspect-ratio-015__1-167"}}]}
    """#
    private static let absoluteTallChild = #"""
    {"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-sizing__aspect-ratio__abspos-012__1-087","name":"wpt__css-sizing__aspect-ratio__abspos-012__1","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"Width","data":{"type":"length","px":100}},{"type":"AspectRatio","data":{"ratio":{"w":2,"h":1},"normalizedRatio":2}},{"type":"Position","data":"ABSOLUTE"}]},{"id":"aspect-ratio__abspos-012__1__0-088","name":"aspect-ratio__abspos-012__1__0","properties":[{"type":"Height","data":{"type":"length","px":100}}],"slot":{"parent":"wpt__css-sizing__aspect-ratio__abspos-012__1-087"}}]}
    """#
    private static let absoluteWideChild = #"""
    {"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-sizing__aspect-ratio__abspos-013__1-090","name":"wpt__css-sizing__aspect-ratio__abspos-013__1","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"Height","data":{"type":"length","px":100}},{"type":"AspectRatio","data":{"ratio":{"w":1,"h":2},"normalizedRatio":0.5}},{"type":"Position","data":"ABSOLUTE"}]},{"id":"aspect-ratio__abspos-013__1__0-091","name":"aspect-ratio__abspos-013__1__0","properties":[{"type":"Width","data":{"type":"length","px":100}}],"slot":{"parent":"wpt__css-sizing__aspect-ratio__abspos-013__1-090"}}]}
    """#
    private static let shortChild = #"""
    {"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-sizing__aspect-ratio__block-aspect-ratio-013__1-161","name":"wpt__css-sizing__aspect-ratio__block-aspect-ratio-013__1","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"Width","data":{"type":"length","px":100}},{"type":"AspectRatio","data":{"ratio":{"w":1,"h":1},"normalizedRatio":1}}]},{"id":"aspect-ratio__block-aspect-ratio-013__1__0-162","name":"aspect-ratio__block-aspect-ratio-013__1__0","properties":[{"type":"Height","data":{"type":"length","px":50}}],"slot":{"parent":"wpt__css-sizing__aspect-ratio__block-aspect-ratio-013__1-161"}}]}
    """#
}
