//
//  UAControlStretchTests.swift
//  Wave 57 (lane L12, U3-stretched-controls) — every measured control kind
//  fills the box between its insets. Documents: css-position/
//  position-absolute-semi-replaced-stretch-input and -other of the opening run:
//  the property lists below are theirs verbatim (every container and every
//  control of the two pages carries the same list, only the width differs).
//  The expected strings are the Chromium reference in numbers, and the Compose
//  twin UAControlStretchTest.kt pins the same ones.
//
//  SEEN FAILING without the fix: with `UAControlStretch.handles` reduced to
//  buttons the plan rows and the raster test fail; with the `defaultLabel` or
//  `field` lines removed from UAWidgetsResolve, the label test and the password
//  row fail.
//

import SwiftUI
import XCTest
@testable import StyleConverterRuntime

final class UAControlStretchTests: XCTestCase {

    /// 7px per character, as in the other pin tables.
    private let measure: (String) -> CGFloat = { CGFloat($0.count) * 7 }

    /// One `.cb` container of the pages with its control inside.
    private func page(_ tag: String, _ attrs: String?, _ width: Int, text: String? = nil,
                      option: String? = nil) throws -> IRComponent {
        let attrsJson = attrs.map { #","attrs":\#($0)"# } ?? ""
        let textJson = text.map { #","text":"\#($0)""# } ?? ""
        let kid = option.map {
            #",{"id":"o","name":"o","properties":[],"slot":{"parent":"c"},"text":"\#($0)","meta":{"sourceTag":"option"}}"#
        } ?? ""
        let cb = Self.cb.replacingOccurrences(of: "150", with: "\(width)")
        let head = #"{"irVersion":2,"minReaderVersion":2,"components":[{"id":"cb","name":"cb","properties":\#(cb)},"#
        let meta = #""slot":{"parent":"cb"},"meta":{"sourceTag":"\#(tag)"\#(attrsJson)}"#
        let json = head + #"{"id":"c","name":"c","properties":\#(Self.absList),\#(meta)\#(textJson)}\#(kid)]}"#
        return try XCTUnwrap(JSONDecoder().decode(IRDocument.self, from: Data(json.utf8)).components.first)
    }

    /// The op strings the mount hook paints: resolve, box, plan.
    private func pins(_ cb: IRComponent, _ width: CGFloat) throws -> [String] {
        let c = try XCTUnwrap(cb.children?.first)
        let spec = try XCTUnwrap(UAWidgetsResolve.resolve(component: c, properties: c.properties))
        var size = SizeConfig()                                  // what AbsposInsetStretch writes
        size.width = .exact(px: Double(width) - 6); size.height = .exact(px: 94)
        let box = try XCTUnwrap(UAButtonStretch.usedBox(spec, c.properties, size: size))
        return UAControlStretch.plan(spec, box: box, measure: measure).map(\.pin)
    }

    func testEveryControlFillsItsBox() throws {
        XCTAssertEqual(try pins(page("input", #"{"type":"color"}"#, 150), 150), [
            "fillRRect 0 0 144 94 2 #FFEFEFEF",
            "strokeRRect 0.5 0.5 143 93 2 #FF767676",
            "fillRect 5 6 134 82 #FF767676",
            "fillRect 6 7 132 80 #FF000000",
        ])
        XCTAssertEqual(try pins(page("input", #"{"type":"text","value":"text"}"#, 350), 350), [
            "fillRRect 0 0 344 94 2 #FFFFFFFF",
            "strokeRRect 0.5 0.5 343 93 2 #FF767676",
            "label 'text' 4 52 13.33 ua #FF000000",
        ])
        XCTAssertEqual(try pins(page("input", #"{"type":"password","value":"pass"}"#, 350), 350), [
            "fillRRect 0 0 344 94 2 #FFFFFFFF",
            "strokeRRect 0.5 0.5 343 93 2 #FF767676",
            "fillCircle 6.33 47.25 1.75 #FF000000",
            "fillCircle 11 47.25 1.75 #FF000000",
            "fillCircle 15.67 47.25 1.75 #FF000000",
            "fillCircle 20.33 47.25 1.75 #FF000000",
        ])
        XCTAssertEqual(try pins(page("input", #"{"type":"date","value":"text"}"#, 350), 350), [
            "fillRRect 0 0 344 94 2 #FFFFFFFF",
            "strokeRRect 0.5 0.5 343 93 2 #FF767676",
            "label 'dd' 4 51 13.33 mono #FF000000",
            "label '/' 21 51 13.33 mono #FF000000",
            "label 'mm' 30 51 13.33 mono #FF000000",
            "label '/' 47 51 13.33 mono #FF000000",
            "label 'yyyy' 56 51 13.33 mono #FF000000",
            "fillRect 329 42 9 2 #FF000000",
            "fillRect 329 41 9 1 #FF808080",
            "fillRect 330 40 1 1 #FF808080",
            "fillRect 336 40 1 1 #FF808080",
            "fillRect 328 42 2 9 #FF808080",
            "fillRect 337 42 2 9 #FF808080",
            "fillRect 329 50 9 2 #FF808080",
        ])
        XCTAssertEqual(try pins(page("input", #"{"type":"file"}"#, 350), 350), [
            "fillRRect 0 0 93 21 2 #FFEFEFEF",
            "strokeRRect 0.5 0.5 92 20 2 #FF767676",
            "label 'Choose File' 8 15 13.33 ua #FF000000",
            "label 'No file chosen' 97 15 13.33 ua #FF000000",
        ])
        XCTAssertEqual(try pins(page("input", #"{"type":"range"}"#, 350), 350), [
            "fillRRect 1 43 342 8 4 #FFEFEFEF",
            "fillRRect 1 43 171 8 4 #FF0075FF",
            "strokeRRect 1.5 43.5 341 7 4 #80767676",
            "fillCircle 172 47 8 #FF0075FF",
        ])
        XCTAssertEqual(try pins(page("textarea", nil, 350, text: "textarea"), 350), [
            "fillRRect 0 0 344 94 2 #FFFFFFFF",
            "strokeRRect 0.5 0.5 343 93 2 #FF767676",
            "label 'textarea' 3 15 13.33 mono #FF000000",
            "fillRect 334 90 1 1 #FF666666",
            "fillRect 335 89 1 1 #FF666666",
            "fillRect 336 88 1 1 #FF666666",
            "fillRect 337 87 1 1 #FF666666",
            "fillRect 338 86 1 1 #FF666666",
            "fillRect 339 85 1 1 #FF666666",
            "fillRect 340 84 1 1 #FF666666",
            "fillRect 338 90 1 1 #FF666666",
            "fillRect 339 89 1 1 #FF666666",
            "fillRect 340 88 1 1 #FF666666",
        ])
        XCTAssertEqual(try pins(page("progress", #"{"value":0.4}"#, 350), 350), [
            "fillRRect 0 23.5 344 47 23.5 #FFEFEFEF",
            "fillRRect 0 23.5 47 47 23.5 #FF0075FF",
            "fillRect 23.5 23.5 113.5 47 #FF0075FF",
            "strokeRRect 0.5 24 343 46 23.5 #80767676",
        ])
        XCTAssertEqual(try pins(page("meter", #"{"value":0.4}"#, 350), 350), [
            "fillRRect 0 24 344 47 20 #FFEFEFEF",
            "fillRRect 1 25 38 45 19 #FF107C10",
            "fillRect 20 25 118 45 #FF107C10",
            "strokeRRect 0.5 24.5 343 46 20 #FFCBCBCB",
        ])
        XCTAssertEqual(try pins(page("select", nil, 150, option: "select"), 150), [
            "fillRRect 0 0 144 94 2 #FFFFFFFF",
            "strokeRRect 0.5 0.5 143 93 2 #FF767676",
            "label 'select' 5 52 13.33 ua #FF000000",
            "polyline 133 45 137 49 141 45 2 #FF000000",
        ])
    }

    func testSubmitAndResetShowTheirDefaultLabel() throws {
        func label(_ attrs: String, _ tag: String = "input") throws -> String? {
            let c = try XCTUnwrap(try page(tag, attrs, 150).children?.first)
            return UAWidgetsResolve.resolve(component: c, properties: c.properties)?.label
        }
        XCTAssertEqual(try label(#"{"type":"submit"}"#), "Submit")
        XCTAssertEqual(try label(#"{"type":"reset"}"#), "Reset")
        XCTAssertEqual(try label(#"{"type":"button"}"#), "")                // no default
        XCTAssertEqual(try label(#"{"type":"submit","value":""}"#), "")     // empty is a value
        XCTAssertEqual(try label(#"{"type":"submit"}"#, "button"), "")      // only <input> has one
        XCTAssertEqual(try label(#"{"type":"reset"}"#, "button"), "")
    }

    func testNaturalPasswordShowsDots() {
        func ops(_ field: UAWidgetsGeometry.Field) -> [String] {
            let spec = UAWidgetsGeometry.Spec(kind: .textfield, label: "ab", field: field)
            return UAWidgetsGeometry.plan(spec: spec, measure: measure).dropFirst(2).map(\.pin)
        }
        XCTAssertEqual(ops(.text), ["label 'ab' 4 15 13.33 ua #FF000000"])
        XCTAssertEqual(ops(.password),
                       ["fillCircle 6.33 10.25 1.75 #FF000000", "fillCircle 11 10.25 1.75 #FF000000"])
    }

    func testValidDateShowsItsPartsInReadingOrder() {
        let spec = UAWidgetsGeometry.Spec(kind: .textfield, label: "2024-03-09", field: .date)
        let ops = UAControlStretch.plan(spec, box: CGSize(width: 344, height: 94), measure: measure)
        let text = ops.compactMap { op -> String? in
            if case let .label(t, _, _, _, _, _) = op { return t }
            return nil
        }
        XCTAssertEqual(text.joined(), "09/03/2024")
    }

    func testShortAndFullBarsKeepARoundEnd() {
        func value(_ f: CGFloat) -> [String] {
            let spec = UAWidgetsGeometry.Spec(kind: .progress, fraction: f)
            let ops = UAControlStretch.plan(spec, box: CGSize(width: 100, height: 40), measure: measure)
            return ops.dropFirst().dropLast().map(\.pin)
        }
        XCTAssertEqual(value(0), [])
        XCTAssertEqual(value(0.05), ["fillRRect 0 10 5 20 2.5 #FF0075FF"])
        XCTAssertEqual(value(1), ["fillRRect 0 10 100 20 10 #FF0075FF"])
    }

    /// The nine containers of -stretch-input form seven rows, tops aligned: the
    /// reference has the borders at 21, 137, 253 … and the second one at 191.5
    /// (16px page margin included), and the page is 844px high.
    func testContainersSitSideBySideWithTheirTopsAligned() throws {
        let widths = [150, 150, 150, 150, 350, 350, 350, 350, 350]
        let boxes = try widths.map { w in
            InlineBlockAtom.rootBox(properties: try page("input", nil, w).properties, hasOwnText: false,
                                    hasOwnRuns: false, containerDeclaresLineHeight: false)
        }
        let gaps = widths.map { _ in 0.0 }
        let runs = InlineBlockAtom.rootSegments(boxes: boxes, blockGapsAbovePx: gaps)?.filter(\.isRun)
        XCTAssertEqual(runs?.count, 1)
        let b = boxes.compactMap { $0 }
        XCTAssertEqual(b.count, 9)
        let plan = InlineBlockAtom.rootRowPlan(
            widthsPx: b.map(\.widthPx), heightsPx: b.map(\.heightPx), availableWidthPx: 358,
            gapPx: InlineBlockAtom.rootAtomGapPx, marginTopsPx: b.map(\.marginTopPx),
            marginRightsPx: b.map(\.marginRightPx), marginBottomsPx: b.map(\.marginBottomPx),
            marginLeftsPx: b.map(\.marginLeftPx), alignTop: b.allSatisfy(\.alignTop))
        XCTAssertEqual(plan.yPx.map { $0 + 16 }, [21, 21, 137, 137, 253, 369, 485, 601, 717])
        XCTAssertEqual(plan.xPx[1] + 16, 191.5, accuracy: 0.1)
        XCTAssertEqual(plan.heightPx + 32, 844)
        // A row never mixes the two alignments …
        let plain = InlineBlockAtom.RootBox(widthPx: 156, heightPx: 106, marginTopPx: 5)
        XCTAssertNil(InlineBlockAtom.rootSegments(boxes: [b[0], plain], blockGapsAbovePx: [0, 0]))
        // … but an odd box ends the row, it does not undo it.
        func rows(_ of: [InlineBlockAtom.RootBox]) -> [InlineBlockAtom.RootSegment]? {
            InlineBlockAtom.rootSegments(boxes: of, blockGapsAbovePx: of.map { _ in 0 })
        }
        XCTAssertEqual(rows([plain, plain, b[0]]),
                       [.init(indices: [0, 1], isRun: true), .init(indices: [2], isRun: false)])
        XCTAssertEqual(rows([plain, b[0], b[1]]),
                       [.init(indices: [0], isRun: false), .init(indices: [1, 2], isRun: true)])
        XCTAssertEqual(rows([plain, plain, b[0], b[1]]),
                       [.init(indices: [0, 1], isRun: true), .init(indices: [2, 3], isRun: true)])
    }

    /// Through the real renderer: the meter's green value part starts 1px in
    /// from the left and covers 137×45px in the vertical middle of its box,
    /// which lies 6px into the container (3px border + 3px inset).
    @MainActor
    func testTheRendererPaintsTheUsedBox() throws {
        let cb = try page("meter", #"{"value":0.4}"#, 350)
        let root = IRComponent(id: cb.id, name: cb.name,
                               properties: cb.properties.filter { !$0.type.hasPrefix("Margin") },
                               selectors: nil, media: nil, children: cb.children, slot: nil,
                               text: nil, pseudos: nil, meta: cb.meta)
        let img = try CaptureCanvasMirror.raster(
            ComponentRenderer(component: root)
                .frame(width: 400, height: 120, alignment: .topLeading)
                .background(Color.white)
                .environment(\.wptCaptureMode, true)
                .environment(\.wptBlockFlowFillWidth, 358))
        var box: CGRect?
        for y in 0..<img.h {
            for x in 0..<img.w {
                let i = (y * img.w + x) * 4
                let near = abs(Int(img.px[i]) - 16) <= 8 && abs(Int(img.px[i + 1]) - 124) <= 8
                guard near, abs(Int(img.px[i + 2]) - 16) <= 8 else { continue }
                let p = CGRect(x: x, y: y, width: 1, height: 1)
                box = box?.union(p) ?? p
            }
        }
        XCTAssertEqual(box, CGRect(x: 7, y: 31, width: 137, height: 45))
    }

    /// wave57-open per-test IR, verbatim: `.cb` and `.abs`.
    private static let cb = #"[{"type":"Position","data":"RELATIVE"},{"type":"BorderTopWidth","data":{"px":3}},{"type":"BorderRightWidth","data":{"px":3}},{"type":"BorderBottomWidth","data":{"px":3}},{"type":"BorderLeftWidth","data":{"px":3}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"Height","data":{"type":"length","px":100}},{"type":"Width","data":{"type":"length","px":150}},{"type":"Display","data":"INLINE_BLOCK"},{"type":"VerticalAlign","data":{"type":"keyword","value":"TOP"}},{"type":"MarginTop","data":{"px":5}},{"type":"MarginRight","data":{"px":5}},{"type":"MarginBottom","data":{"px":5}},{"type":"MarginLeft","data":{"px":5}}]"#
    private static let absList = #"[{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"Position","data":"ABSOLUTE"},{"type":"BoxSizing","data":"BORDER_BOX"},{"type":"Top","data":{"px":3}},{"type":"Right","data":{"px":3}},{"type":"Bottom","data":{"px":3}},{"type":"Left","data":{"px":3}},{"type":"OutlineWidth","data":{"type":"length","px":2}},{"type":"OutlineStyle","data":"SOLID"},{"type":"OutlineColor","data":{"srgb":{"r":0,"g":1,"b":0},"original":"lime"}},{"type":"Width","data":"auto"},{"type":"Height","data":"auto"}]"#
}
