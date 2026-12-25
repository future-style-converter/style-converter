//
//  AbsposTableFitContentTests.swift
//  Wave 56 (lane L11, U3-table-insets) — an abspos table with zero insets and
//  auto margins keeps its content size and is centred. Documents:
//  css-position/position-absolute-center-006 and -007 of the opening run,
//  verbatim. Reference: a green 100×100 square, both files.
//
//  SEEN FAILING without the fix: with the `AbsposTableFitContent.filling` call
//  in ComponentRenderer removed, both raster tests find 200px of green.
//

import SwiftUI
import XCTest
@testable import StyleConverterRuntime

final class AbsposTableFitContentTests: XCTestCase {

    /// The containing block drawn at the top
    /// left of a white 400×300 stage in capture mode, and the bounding box of
    /// the pixels of one colour. The block's own margins are dropped so that
    /// it starts at 0,0 and is wholly visible.
    @MainActor
    private func bounds(_ json: String, root index: Int, _ rgb: (Int, Int, Int)) throws -> CGRect? {
        // Decoding a document composes its tree already.
        let r = try JSONDecoder().decode(IRDocument.self, from: Data(json.utf8)).components[index]
        let root = IRComponent(id: r.id, name: r.name,
                               properties: r.properties.filter { !$0.type.hasPrefix("Margin") },
                               selectors: nil, media: nil, children: r.children, slot: nil,
                               text: r.text, pseudos: nil, meta: r.meta)
        let img = try CaptureCanvasMirror.raster(
            ComponentRenderer(component: root)
                .frame(width: 400, height: 300, alignment: .topLeading)
                .background(Color.white)
                .environment(\.wptCaptureMode, true)
                .environment(\.wptBlockFlowFillWidth, 358))
        var box: CGRect?
        for y in 0..<img.h {
            for x in 0..<img.w {
                let i = (y * img.w + x) * 4
                guard abs(Int(img.px[i]) - rgb.0) <= 8, abs(Int(img.px[i + 1]) - rgb.1) <= 8,
                      abs(Int(img.px[i + 2]) - rgb.2) <= 8 else { continue }
                let p = CGRect(x: x, y: y, width: 1, height: 1)
                box = box?.union(p) ?? p
            }
        }
        return box
    }

    private let green = (0, 128, 0)

    @MainActor
    func testCenter007IsCentredOnTheBlockAxis() throws {
        XCTAssertEqual(try bounds(Self.center007, root: 1, green), CGRect(x: 0, y: 50, width: 100, height: 100))
    }

    @MainActor
    func testCenter006IsCentredOnTheInlineAxis() throws {
        XCTAssertEqual(try bounds(Self.center006, root: 1, green), CGRect(x: 50, y: 0, width: 100, height: 100))
    }

    /// The size bag is unchanged as soon as one condition of the rule fails.
    func testOutsideTheRuleNothingChanges() throws {
        let roots = try JSONDecoder().decode(IRDocument.self, from: Data(Self.center007.utf8)).components
        let table = try XCTUnwrap(roots[1].children?.first)
        func filled(without drop: [String]) -> SizeConfig {
            AbsposTableFitContent.filling(SizeConfig(), component: IRComponent(
                id: table.id, name: table.name,
                properties: table.properties.filter { !drop.contains($0.type) },
                selectors: nil, media: nil, children: table.children, slot: nil,
                text: nil, pseudos: nil, meta: nil))
        }
        XCTAssertEqual(filled(without: []).height, .exact(px: 100))
        XCTAssertNil(filled(without: ["Display"]).height)     // a block stretches
        XCTAssertNil(filled(without: ["MarginTop"]).height)   // rule S5 stays
        XCTAssertNil(filled(without: ["Bottom"]).height)      // nothing stretches
        XCTAssertNil(filled(without: []).width)               // no inline insets
    }

    /// wave56-open per-test IR, verbatim.
    private static let center006 = #"""
    {"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-position__position-absolute-center-006__0-063","name":"wpt__css-position__position-absolute-center-006__0","properties":[],"text":"Test passes if there is a filled green square and no red.","meta":{"sourceTag":"p","role":"ws-after"}},{"id":"wpt__css-position__position-absolute-center-006__1-064","name":"wpt__css-position__position-absolute-center-006__1","properties":[{"type":"Position","data":"RELATIVE"},{"type":"Width","data":{"type":"length","px":200}},{"type":"Height","data":{"type":"length","px":100}},{"type":"MarginLeft","data":{"px":-50}}]},{"id":"position-absolute-center-006__1__0-065","name":"position-absolute-center-006__1__0","properties":[{"type":"Display","data":"TABLE"},{"type":"Position","data":"ABSOLUTE"},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"Appearance","data":{"type":"none"}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}},{"type":"BorderTopStyle","data":"NONE"},{"type":"BorderRightStyle","data":"NONE"},{"type":"BorderBottomStyle","data":"NONE"},{"type":"BorderLeftStyle","data":"NONE"},{"type":"Left","data":{"px":0}},{"type":"Right","data":{"px":0}},{"type":"MarginTop","data":"auto"},{"type":"MarginRight","data":"auto"},{"type":"MarginBottom","data":"auto"},{"type":"MarginLeft","data":"auto"},{"type":"Height","data":{"type":"length","px":100}}],"slot":{"parent":"wpt__css-position__position-absolute-center-006__1-064"}},{"id":"position-absolute-center-006__1__0__0-066","name":"position-absolute-center-006__1__0__0","properties":[{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}}],"slot":{"parent":"position-absolute-center-006__1__0-065"}}]}
    """#
    private static let center007 = #"""
    {"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-position__position-absolute-center-007__0-067","name":"wpt__css-position__position-absolute-center-007__0","properties":[],"text":"Test passes if there is a filled green square and no red.","meta":{"sourceTag":"p","role":"ws-after"}},{"id":"wpt__css-position__position-absolute-center-007__1-068","name":"wpt__css-position__position-absolute-center-007__1","properties":[{"type":"Position","data":"RELATIVE"},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":200}},{"type":"MarginTop","data":{"px":-50}}]},{"id":"position-absolute-center-007__1__0-069","name":"position-absolute-center-007__1__0","properties":[{"type":"Display","data":"TABLE"},{"type":"Position","data":"ABSOLUTE"},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"Appearance","data":{"type":"none"}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}},{"type":"BorderTopStyle","data":"NONE"},{"type":"BorderRightStyle","data":"NONE"},{"type":"BorderBottomStyle","data":"NONE"},{"type":"BorderLeftStyle","data":"NONE"},{"type":"Top","data":{"px":0}},{"type":"Bottom","data":{"px":0}},{"type":"MarginTop","data":"auto"},{"type":"MarginRight","data":"auto"},{"type":"MarginBottom","data":"auto"},{"type":"MarginLeft","data":"auto"},{"type":"Width","data":{"type":"length","px":100}}],"slot":{"parent":"wpt__css-position__position-absolute-center-007__1-068"}},{"id":"position-absolute-center-007__1__0__0-070","name":"position-absolute-center-007__1__0__0","properties":[{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}}],"slot":{"parent":"position-absolute-center-007__1__0-069"}}]}
    """#
}
