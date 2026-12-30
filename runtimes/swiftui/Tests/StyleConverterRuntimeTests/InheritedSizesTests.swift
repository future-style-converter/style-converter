//
//  InheritedSizesTests.swift
//  Wave 61 — `inherit` on a size, in every form the converter writes. Twin: InheritedSizesTest.kt.
//

import XCTest
@testable import StyleConverterRuntime

final class InheritedSizesTests: XCTestCase {

    private typealias Own = (String, IRValue)

    private func px(_ v: Double) -> IRValue { .object(["px": .double(v)]) }
    private let word = IRValue.string("inherit")
    private let expr = IRValue.object(["expr": .string("inherit")])
    private func generic(_ name: String, _ said: String = "inherit") -> Own {
        ("Generic", .object(["propertyName": .string(name), "rawValue": .string(said), "_unmapped": .bool(true)]))
    }

    private func box(_ own: [Own], _ children: [IRComponent]? = nil) -> IRComponent {
        IRComponent(id: "b", name: "b", properties: own.map { IRProperty(type: $0.0, data: $0.1) },
                    selectors: nil, media: nil, children: children, slot: nil, text: nil, pseudos: nil, meta: nil)
    }

    /// What the child says in the end, after the pass that gives em its pixels.
    private func child(_ parent: [Own], _ own: Own...) -> [IRProperty] {
        InheritedSizes.applied(ComputedLengths.resolved(box(parent, [box(own)]))).children?.first?.properties ?? []
    }

    private func check(_ got: [IRProperty], _ want: [Own], line: UInt = #line) {
        XCTAssertEqual(got.map(\.type), want.map(\.0), line: line)
        XCTAssertEqual(got.map(\.data), want.map(\.1), line: line)
    }

    func testTheParentsValue() {
        let half = IRValue.object(["type": .string("percentage"), "value": .double(50)])
        check(child([("Height", px(100))], ("BlockSize", word)), [("Height", px(100))])
        check(child([("InlineSize", px(60))], generic("width")), [("InlineSize", px(60))])
        check(child([("MaxHeight", half)], generic("max-block-size")), [("MaxHeight", half)])
        check(child([("PaddingLeft", px(7))], ("PaddingInlineStart", word)), [("PaddingInlineStart", px(7))])
        check(child([("InsetBlockStart", px(9))], ("Top", expr)), [("Top", px(9))])
        check(child([("FlexBasis", .double(30))], ("FlexBasis", word)), [("FlexBasis", .double(30))])
        check(child([("BoxSizing", .string("BORDER_BOX"))], generic("box-sizing")), [("BoxSizing", .string("BORDER_BOX"))])
        // The last of two names of one property counts.
        check(child([("Height", px(1)), ("BlockSize", px(2))], ("BlockSize", word)), [("BlockSize", px(2))])
    }

    func testTheSideOfAFlowFromTheRight() {
        let parent: [Own] = [("Direction", .string("RTL")), ("MarginRight", px(5)), ("MarginLeft", px(6))]
        check(child(parent, ("MarginInlineStart", expr)), [("MarginInlineStart", px(5))])
        let upright: [Own] = [("WritingMode", .string("VERTICAL_RL")), ("Width", px(5))]
        check(child(upright, ("BlockSize", word)), [("Width", px(5))])
    }

    func testEmOfTheParentIsPixels() {
        func font(_ v: Double) -> Own {
            ("FontSize", .object(["px": .double(v), "original": .object(["type": .string("length"), "px": .double(v)])]))
        }
        let two = IRValue.object(["original": .object(["v": .double(2), "u": .string("EM")])])
        let own = child([font(20), ("PaddingTop", two)], font(10), ("PaddingTop", word))
        XCTAssertEqual(own.last?.data.objectValue?["px"]?.doubleValue, 40)
    }

    func testAParentWithoutOneHasTheInitialValue() {
        check(child([], ("BlockSize", word), ("Top", expr), generic("max-width")), [])
        check(child([], ("MarginTop", expr), ("PaddingLeft", word)), [("MarginTop", px(0)), ("PaddingLeft", px(0))])
        let parent: [Own] = [("Width", px(1)), ("MarginTop", px(1))]
        check(child(parent, generic("width", "initial"), ("MarginTop", .object(["expr": .string("unset")]))), [("MarginTop", px(0))])
        check(child(parent, generic("width", "revert"), ("MarginTop", .object(["expr": .string("revert-layer")]))), [])
    }

    func testABorderWithoutAStyleHasNoWidth() {
        let own: Own = ("BorderTopWidth", .object(["px": .double(3), "original": .string("inherit")]))
        check(child([("BorderTopWidth", px(8)), ("BorderTopStyle", .string("SOLID"))], own), [("BorderTopWidth", px(8))])
        check(child([("BorderTopWidth", px(8))], own), [("BorderTopWidth", px(0))])
    }

    func testOtherValuesStay() {
        let own: [Own] = [("Color", .object(["original": .string("inherit")])), ("Top", .object(["expr": .string("calc(1px + 2%)")]))]
        check(child([("Top", px(1))], own[0], own[1]), own)
    }
}
