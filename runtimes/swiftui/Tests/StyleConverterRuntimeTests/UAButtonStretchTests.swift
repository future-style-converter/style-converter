//
//  UAButtonStretchTests.swift
//  Wave 56 (lane L11, U4-button-fill) — a button stretched between its insets
//  is painted at the stretched size. Document: css-position/position-absolute-
//  semi-replaced-stretch-button of the opening run, verbatim. Reference: a
//  144×94 button inside a 2px lime outline, label baseline 52px below its top.
//
//  SEEN FAILING without the fix: with the UAButtonStretch branch removed from
//  ComponentRenderer the chrome is 53×21; with the `.auto` half of the stretch
//  guard removed the outline hugs the text.
//

import SwiftUI
import XCTest
@testable import StyleConverterRuntime

final class UAButtonStretchTests: XCTestCase {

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

    /// The chrome (#EFEFEF, corner pixels included) covers the 144×94 box at
    /// (6,6): 3px container border + 3px inset.
    @MainActor
    func testChromeFillsTheUsedBox() throws {
        XCTAssertEqual(try bounds(Self.stretchButton, root: 0, (239, 239, 239)),
                       CGRect(x: 6, y: 6, width: 144, height: 94))
    }

    /// The 2px lime outline lies just outside the 144×94 box.
    @MainActor
    func testOutlineSurroundsTheUsedBox() throws {
        XCTAssertEqual(try bounds(Self.stretchButton, root: 0, (0, 255, 0)),
                       CGRect(x: 4, y: 4, width: 148, height: 98))
    }

    /// Same numbers as the Compose twin.
    func testPlanAndGate() throws {
        let roots = try JSONDecoder().decode(IRDocument.self, from: Data(Self.stretchButton.utf8)).components
        let p = try XCTUnwrap(roots[0].children?.first).properties
        let spec = UAWidgetsGeometry.Spec(kind: .button, label: "button")
        var size = SizeConfig()
        XCTAssertNil(UAButtonStretch.usedBox(spec, p, size: size))          // nothing stretched it
        size.width = .exact(px: 144); size.height = .exact(px: 94)
        let box = try XCTUnwrap(UAButtonStretch.usedBox(spec, p, size: size))
        let ops = UAButtonStretch.plan(spec, box: box, measure: UAWidgetView.measureLabel)
        guard case let .label(text, x, baseline, _, _, _) = ops[2] else { return XCTFail("no label op") }
        XCTAssertEqual(text, "button")
        XCTAssertEqual(x, (144 - UAWidgetView.measureLabel("button")) / 2, accuracy: 0.001)
        XCTAssertEqual(baseline, 52)
        XCTAssertEqual(UAButtonStretch.labelBaseline(boxH: 21), UAWidgetsGeometry.LABEL_BASELINE_Y)
        XCTAssertNil(UAButtonStretch.usedBox(spec, p.filter { $0.type != "Bottom" }, size: size))
        XCTAssertNil(UAButtonStretch.usedBox(spec, p.filter { $0.type != "Position" }, size: size))
        // Wave 57: a text field stretches now (UAControlStretchTests); a checkbox does not.
        XCTAssertNil(UAButtonStretch.usedBox(.init(kind: .checkbox), p, size: size))
    }

    /// wave56-open per-test IR, verbatim.
    private static let stretchButton = #"""
    {"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-position__position-absolute-semi-replaced-stretch-button__0-135","name":"wpt__css-position__position-absolute-semi-replaced-stretch-button__0","properties":[{"type":"Position","data":"RELATIVE"},{"type":"BorderTopWidth","data":{"px":3}},{"type":"BorderRightWidth","data":{"px":3}},{"type":"BorderBottomWidth","data":{"px":3}},{"type":"BorderLeftWidth","data":{"px":3}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"Height","data":{"type":"length","px":100}},{"type":"Width","data":{"type":"length","px":150}},{"type":"Display","data":"INLINE_BLOCK"},{"type":"VerticalAlign","data":{"type":"keyword","value":"TOP"}},{"type":"MarginTop","data":{"px":5}},{"type":"MarginRight","data":{"px":5}},{"type":"MarginBottom","data":{"px":5}},{"type":"MarginLeft","data":{"px":5}}]},{"id":"position-absolute-semi-replaced-stretch-button__0__0-136","name":"position-absolute-semi-replaced-stretch-button__0__0","properties":[{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"Position","data":"ABSOLUTE"},{"type":"BoxSizing","data":"BORDER_BOX"},{"type":"Top","data":{"px":3}},{"type":"Right","data":{"px":3}},{"type":"Bottom","data":{"px":3}},{"type":"Left","data":{"px":3}},{"type":"OutlineWidth","data":{"type":"length","px":2}},{"type":"OutlineStyle","data":"SOLID"},{"type":"OutlineColor","data":{"srgb":{"r":0,"g":1,"b":0},"original":"lime"}},{"type":"Width","data":"auto"},{"type":"Height","data":"auto"}],"slot":{"parent":"wpt__css-position__position-absolute-semi-replaced-stretch-button__0-135"},"text":"button","meta":{"sourceTag":"button"}}]}
    """#
}
