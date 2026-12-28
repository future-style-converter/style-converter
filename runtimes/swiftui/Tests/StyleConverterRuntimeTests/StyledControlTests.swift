//
//  StyledControlTests.swift
//  Wave 60 (lane ios) — css-ui-4 §7: a control with an author background or border is an ordinary box.
//

import SwiftUI
import XCTest
@testable import StyleConverterRuntime

final class StyledControlTests: XCTestCase {
    /// css-ui/appearance-revert-001: `all: revert` gives the native look back.
    func testRevertKeepsTheNativeLook() {
        let red = IRProperty(type: "BackgroundColor", data: .object(["srgb": .object(["r": .double(1), "g": .double(0), "b": .double(0)])]))
        func area(_ more: [IRProperty]) -> IRComponent {
            IRComponent(id: "t", name: "t", properties: [red] + more, selectors: nil, media: nil, children: nil,
                        slot: nil, text: "x", pseudos: nil, meta: IRMeta(sourceTag: "textarea"))
        }
        XCTAssertNotNil(StyledControl.resolve(area([])))
        XCTAssertNil(StyledControl.resolve(area([IRProperty(type: "All", data: .string("REVERT"))])))
    }


    /// The field for a comment, `<textarea rows="4">`: four lines of 15px high, whatever its value has; a longer
    /// value is cut (HTML §15.5.17).
    func testAnAreaHasItsRows() throws {
        let red = IRProperty(type: "BackgroundColor", data: .object(["srgb": .object(["r": .double(1), "g": .double(0), "b": .double(0)])]))
        func height(_ text: String?, _ attrs: IRAttrs?) throws -> Double? {
            let area = IRComponent(id: "t", name: "t", properties: [red], selectors: nil, media: nil, children: nil, slot: nil,
                                   text: text, pseudos: nil, meta: IRMeta(sourceTag: "textarea", attrs: attrs))
            return value(try XCTUnwrap(StyledControl.resolve(area)), "Height")?["px"]?.doubleValue
        }
        XCTAssertEqual(try height(nil, nil), 30)
        XCTAssertEqual(try height(nil, IRAttrs(rows: "4")), 60)
        XCTAssertEqual(try height("one\ntwo\nthree", IRAttrs(rows: "4")), 60)
        XCTAssertEqual(try height("one\ntwo\nthree", IRAttrs(rows: "0")), 30)
    }

    /// css-ui-4 §7.2: the frame goes, the arrow stays, with Chrome's room before and behind the text.
    func testADropDownKeepsItsArrow() throws {
        let box = try PageExcerpts.root(PageControlExcerpts.country)
        XCTAssertEqual(box.text, "Ireland")
        XCTAssertTrue(StyleBuilder.build(from: box.properties).selectArrow)
        XCTAssertEqual(value(box, "PaddingLeft")?["px"]?.doubleValue ?? 0, 12 + 4, accuracy: 0.001)
        XCTAssertEqual(value(box, "PaddingRight")?["px"]?.doubleValue ?? 0, 12 + 11, accuracy: 0.001)
        XCTAssertEqual(value(box, "PaddingTop")?["px"]?.doubleValue ?? 0, 9.6 + 1, accuracy: 0.001)
        XCTAssertTrue(LineHeightNormal.isDeclaredNormal(box.properties))
    }

    /// `textarea { resize: both; overflow: auto }` of the browser's sheet, unless the author says `none`.
    func testAnAreaShowsItsGrip() throws {
        let line = IRProperty(type: "BorderTopWidth", data: .object(["px": .double(1)]))
        func grip(_ more: [IRProperty]) throws -> Bool {
            let area = IRComponent(id: "t", name: "t", properties: [line] + more, selectors: nil, media: nil, children: nil,
                                   slot: nil, text: nil, pseudos: nil, meta: IRMeta(sourceTag: "textarea"))
            return StyleBuilder.build(from: try XCTUnwrap(StyledControl.resolve(area)).properties).resizeGrip
        }
        XCTAssertTrue(try grip([]))
        XCTAssertFalse(try grip([IRProperty(type: "Resize", data: .string("NONE"))]))
    }

    /// `input { width: 100% }` over a sign-up form: its check box keeps the mark's size, in the middle.
    @MainActor
    func testAWideCheckBoxShowsItsMarkInTheMiddle() throws {
        let percent = IRValue.object(["type": .string("percentage"), "value": .double(100)])
        func room(_ kind: UAWidgetsGeometry.Kind, _ width: IRValue) -> CGFloat? {
            UAWidgetView.markRoom(kind, [IRProperty(type: "Width", data: width)])
        }
        XCTAssertEqual(room(.checkbox, percent), .infinity)
        XCTAssertEqual(room(.radio, .object(["px": .double(40)])), .infinity)
        // css-ui/accent-color-visited writes the mark's own width; a text field fills its box itself.
        XCTAssertNil(room(.checkbox, .object(["type": .string("length"), "px": .double(13)])))
        XCTAssertNil(room(.textfield, percent))
        let box = try PageExcerpts.root(PageControlExcerpts.agree)
        let view = ComponentHost(component: box).frame(width: 278, height: 80, alignment: .topLeading).background(Color.white)
            .environment(\.wptCaptureMode, true).environment(\.wptBlockFlowFillWidth, 278)
        let img = try CaptureCanvasMirror.raster(view)
        // The columns of the first 14 rows that hold ink: the mark alone.
        let inked = (0..<img.w).filter { x in (2..<14).contains { y in img.px[(y * img.w + x) * 4] < 200 } }
        XCTAssertEqual(Double((inked.first ?? 0) + (inked.last ?? 0)) / 2, 139, accuracy: 1.5)
    }

    private func value(_ box: IRComponent, _ type: String) -> IRValue? { box.properties.last { $0.type == type }?.data }

    /// The controls of a basket: buttons with a ground, a field with a border.
    func testStepperBecomesThreeBoxes() throws {
        let children = try XCTUnwrap(PageExcerpts.root(PageExcerpts.stepper).children)
        XCTAssertEqual(children.map { $0.meta?.sourceTag }, ["div", "div", "div"])
        XCTAssertEqual(children.map(\.text), ["\u{2212}", "1", "+"])
        XCTAssertEqual(value(children[0], "TextAlign")?.stringValue, "CENTER")
        // The line fills the 30px without the button's own 1px above and below, so the sign stands in the middle.
        XCTAssertEqual(value(children[0], "LineHeight")?["original"]?["px"]?.doubleValue, 28)
        XCTAssertEqual(value(children[0], "BorderTopWidth")?["px"]?.doubleValue, 0)
    }

    /// An empty field shows its placeholder in the browser's gray and inherits what says `inherit`.
    func testPlaceholder() throws {
        let field = try XCTUnwrap(PageExcerpts.root(PageExcerpts.fields).children?.last)
        XCTAssertEqual(field.text, "Last name")
        XCTAssertEqual(value(field, "Color")?["srgb"]?["r"]?.doubleValue ?? 0, 117.0 / 255, accuracy: 0.001)
        XCTAssertNil(value(field, "FontFamily"))
        XCTAssertNil(value(field, "FontSize"))
    }

    /// No background and no border, but a font of its own: the browser's frame around the author's letters
    /// (the drop-down of the product grid; the native drawing knows Arial 13.3px alone).
    func testUnstyledControlKeepsTheBrowsersFrame() throws {
        let menu = try PageExcerpts.root(PageExcerpts.menu)
        XCTAssertEqual(menu.meta?.sourceTag, "div")
        XCTAssertEqual(value(menu, "BorderTopWidth")?["px"]?.doubleValue, 1)
        XCTAssertEqual(value(menu, "BorderTopStyle")?.stringValue, "SOLID")
        XCTAssertEqual(value(menu, "BorderTopColor")?["srgb"]?["r"]?.doubleValue ?? 0, 118.0 / 255, accuracy: 0.001)
    }
}
