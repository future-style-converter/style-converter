//
//  RowHostBreaksTests.swift
//  Wave 56 (lane L15, U3) — `<br>` ends a line in an INLINE host too. The
//  document is css-pseudo/first-line-inherited-with-transition's per-test IR
//  from the wave-56 opening run, verbatim: <p><span>Orange on green<br>Black
//  on green</span></p> with the span pinned `display: inline`.
//  Twin: RowHostBreaksTest.kt.
//

import XCTest
import SwiftUI
@testable import StyleConverterRuntime

final class RowHostBreaksTests: XCTestCase {

    /// Decode a captured v2 document (IRDocument composes the slots); its first root.
    private func root(_ doc: String) throws -> IRComponent {
        try JSONDecoder().decode(IRDocument.self, from: Data(doc.utf8)).components[0]
    }

    /// Rasterise at scale 1 in the composed-WPT capture environment on a white 420x200 stage, top-leading.
    @MainActor
    private func render(_ comp: IRComponent) throws -> RasterImage {
        try CaptureCanvasMirror.raster(
            ComponentHost(component: comp)
                .frame(width: 420, height: 200, alignment: .topLeading)
                .background(Color.white)
                .environment(\.wptCaptureMode, true)
                .environment(\.wptBlockFlowFillWidth, 358))
    }

    /// The rows of column x whose pixel satisfies `test`.
    private func rows(_ img: RasterImage, x: Int, _ test: (Int, Int, Int) -> Bool) -> [Int] {
        (0..<img.h).filter { y in
            let i = (y * img.w + x) * 4
            return test(Int(img.px[i]), Int(img.px[i + 1]), Int(img.px[i + 2]))
        }
    }

    /// CSS `green` (0,128,0), antialiasing and colour-space tolerance included.
    private func isGreen(_ r: Int, _ g: Int, _ b: Int) -> Bool { r < 40 && abs(g - 128) < 30 && b < 40 }

    func testBreakOnlyInlineHostFoldsOnlyAsARow() throws {
        let span = try XCTUnwrap(try root(doc).children?.first)
        XCTAssertTrue(RowHostBreaks.folds(span, effective: span.properties))
        // A stacked host keeps the measured refusal: its VStack already shows the two lines.
        XCTAssertNil(InlineRunFlow.fold(runs: span.meta?.runs, children: span.children ?? [], totalChildCount: 1,
                                        containerProperties: span.properties, containerLang: nil))
    }

    func testTheHeadingFaceGateAsksTheRenderersQuestion() throws {
        // The same host as an <h1>: it is drawn as one folded paragraph, so the 2em bold face must not stand down.
        let h1 = try XCTUnwrap(try root(doc.replacingOccurrences(of: #""sourceTag":"span""#, with: #""sourceTag":"h1""#)).children?.first)
        XCTAssertEqual(h1.meta?.sourceTag, "h1")
        let kids = h1.children ?? []
        XCTAssertFalse(UAHeadingFoldGate.standsDown(component: h1, inFlowChildren: kids, mergedPreUA: h1.properties))
        // A block heading with the same runs paints a stack of lines and keeps the old answer.
        XCTAssertTrue(UAHeadingFoldGate.standsDown(component: h1, inFlowChildren: kids,
                                                   mergedPreUA: h1.properties.filter { $0.type != "Display" }))
    }

    /// Wave 63: `x <label>` in an inline-block is a line of a block container; in an inline box it keeps the row.
    func testTextBeforeABoxInAnInlineBlock() throws {
        let doc = #"{"irVersion":2,"minReaderVersion":2,"components":[{"id":"h","name":"h","text":"x","meta":{"sourceTag":"span","runs":[{"text":"x "},{"child":"l"}]},"properties":[{"type":"Display","data":"INLINE_BLOCK"}]},{"id":"l","name":"l","text":"lbl","slot":{"parent":"h"},"meta":{"sourceTag":"span"},"properties":[{"type":"Display","data":"INLINE_BLOCK"}]}]}"#
        let host = try root(doc)
        XCTAssertTrue(RowHostBreaks.folds(host, effective: host.properties))
        XCTAssertFalse(RowHostBreaks.folds(host, effective: [IRProperty(type: "Display", data: .string("INLINE"))]))
    }

    /// Wave 63: a box on the line does not keep the sentence from being cut at the block behind it (CSS 2.1 §9.2.1.1).
    func testALineWithABoxIsCutAtABlock() throws {
        let doc = #"{"irVersion":2,"minReaderVersion":2,"components":[{"id":"h","name":"h","text":"x","meta":{"runs":[{"text":"x "},{"child":"l"},{"child":"b"}]},"properties":[]},{"id":"l","name":"l","text":"two words","slot":{"parent":"h"},"meta":{"sourceTag":"span"},"properties":[{"type":"Display","data":"INLINE_BLOCK"}]},{"id":"b","name":"b","slot":{"parent":"h"},"properties":[{"type":"Height","data":{"type":"length","px":20}}]}]}"#
        // The document is composed with it (AnonymousLine.applied).
        let line = try XCTUnwrap(root(doc).children)
        XCTAssertEqual(line.map(\.id), ["h#0#line", "b"])
        XCTAssertEqual(line.first?.meta?.runs, [IRRun(text: "x "), IRRun(child: "l")])
    }

    func testHostWithAGlyphMemberKeepsTheHStack() throws {
        // Not a break-only host: a child that is no `<br>` leaves the row alone.
        let p = try root(doc)
        XCTAssertFalse(RowHostBreaks.folds(p, effective: p.properties))
    }

    /// Product path: the span's green background is two 20px lines tall, not one.
    @MainActor
    func testTwoLinesPaintStacked() throws {
        let green = rows(try render(try root(doc)), x: 1, isGreen)
        // First to last row: the glyphs' own ink covers some of the rows between.
        XCTAssertEqual(try XCTUnwrap(green.last) - (try XCTUnwrap(green.first)) + 1, 40, "rows: \(green)")
        // One line would end the green halfway down the paragraph's 40px.
        XCTAssertGreaterThan(green.filter { $0 >= (green.first ?? 0) + 20 }.count, 0)
    }

    private let doc = ##"""
{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"wpt__css-pseudo__first-line-inherited-with-transition__0-203","name":"wpt__css-pseudo__first-line-inherited-with-transition__0","properties":[{"type":"Position","data":"STATIC"},{"type":"Width","data":{"type":"length","px":358}},{"type":"Height","data":{"type":"length","px":40}},{"type":"BoxSizing","data":"CONTENT_BOX"},{"type":"MarginTop","data":{"px":16}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":16}},{"type":"MarginLeft","data":{"px":0}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}},{"type":"BorderTopWidth","data":{"px":0}},{"type":"BorderRightWidth","data":{"px":0}},{"type":"BorderBottomWidth","data":{"px":0}},{"type":"BorderLeftWidth","data":{"px":0}},{"type":"BorderTopStyle","data":"NONE"},{"type":"BorderRightStyle","data":"NONE"},{"type":"BorderBottomStyle","data":"NONE"},{"type":"BorderLeftStyle","data":"NONE"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":{"r":0,"g":0,"b":0,"a":0}}},{"type":"Display","data":"BLOCK"},{"type":"OverflowX","data":"VISIBLE"},{"type":"OverflowY","data":"VISIBLE"}],"meta":{"sourceTag":"p"}},
{"id":"first-line-inherited-with-transition__0__0-204","name":"first-line-inherited-with-transition__0__0","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":{"r":0,"g":128,"b":0}}},{"type":"TransitionProperty","data":[{"type":"property-name","name":"background-color"}]},{"type":"TransitionDuration","data":[{"ms":1000000,"original":{"v":1000,"u":"S"}}]},{"type":"TransitionTimingFunction","data":[{"steps":{"n":2,"pos":"start"},"original":{"steps":2,"pos":"start"}}]},{"type":"TransitionDelay","data":[{"ms":0,"original":{"v":0,"u":"S"}}]},{"type":"Position","data":"STATIC"},{"type":"BoxSizing","data":"CONTENT_BOX"},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}},{"type":"BorderTopWidth","data":{"px":0}},{"type":"BorderRightWidth","data":{"px":0}},{"type":"BorderBottomWidth","data":{"px":0}},{"type":"BorderLeftWidth","data":{"px":0}},{"type":"BorderTopStyle","data":"NONE"},{"type":"BorderRightStyle","data":"NONE"},{"type":"BorderBottomStyle","data":"NONE"},{"type":"BorderLeftStyle","data":"NONE"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"Display","data":"INLINE"},{"type":"OverflowX","data":"VISIBLE"},{"type":"OverflowY","data":"VISIBLE"}],"slot":{"parent":"wpt__css-pseudo__first-line-inherited-with-transition__0-203"},"text":"Orange on greenBlack on green","meta":{"sourceTag":"span","runs":[{"text":"Orange on green"},{"child":"first-line-inherited-with-transition__0__0__0"},{"text":"Black on green"}]}},
{"id":"first-line-inherited-with-transition__0__0__0-205","name":"first-line-inherited-with-transition__0__0__0","properties":[{"type":"Position","data":"STATIC"},{"type":"BoxSizing","data":"CONTENT_BOX"},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}},{"type":"BorderTopWidth","data":{"px":0}},{"type":"BorderRightWidth","data":{"px":0}},{"type":"BorderBottomWidth","data":{"px":0}},{"type":"BorderLeftWidth","data":{"px":0}},{"type":"BorderTopStyle","data":"NONE"},{"type":"BorderRightStyle","data":"NONE"},{"type":"BorderBottomStyle","data":"NONE"},{"type":"BorderLeftStyle","data":"NONE"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":{"r":0,"g":0,"b":0,"a":0}}},{"type":"Display","data":"INLINE"},{"type":"OverflowX","data":"VISIBLE"},{"type":"OverflowY","data":"VISIBLE"}],"slot":{"parent":"first-line-inherited-with-transition__0__0-204"},"meta":{"sourceTag":"br","role":"line-break"}}]}
"""##
}
