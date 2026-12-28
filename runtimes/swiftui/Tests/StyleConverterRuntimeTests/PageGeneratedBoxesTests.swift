//
//  PageGeneratedBoxesTests.swift
//  Wave 60 (lane ios) — `::before` boxes as ordinary pages write them.
//

import SwiftUI
import XCTest
@testable import StyleConverterRuntime

final class PageGeneratedBoxesTests: XCTestCase {

    /// The slash of a breadcrumb is a member of the item's line, with its margin.
    func testSeparatorOfABreadcrumb() throws {
        let item = try PageExcerpts.root(PageExcerpts.crumb)
        XCTAssertNil(item.pseudos)
        XCTAssertEqual(item.children?.first?.text, "/")
        XCTAssertEqual(item.children?.first?.properties.last { $0.type == "MarginRight" }?.data["px"]?.doubleValue, 6)
        XCTAssertEqual(item.meta?.runs?.count, 2)
    }

    /// The circle of a step stands beside its sentence, which has a bold word in it.
    func testNumberInACircle() throws {
        let step = PositionedPseudo.mounted(try PageExcerpts.root(PageExcerpts.step))
        let children = try XCTUnwrap(step.children)
        XCTAssertEqual(children.count, 2)
        let circle = children[0]
        XCTAssertEqual(circle.text, "1")
        XCTAssertEqual(circle.properties.last { $0.type == "BorderTopLeftRadius" }?.data["px"]?.doubleValue, 14)
        XCTAssertEqual(circle.properties.last { $0.type == "TextAlign" }?.data.stringValue, "CENTER")
        XCTAssertEqual(children[1].meta?.runs, try PageExcerpts.root(PageExcerpts.step).meta?.runs)
    }

    /// The knob of a switch (settings-screen).
    func testShadowAndShift() throws {
        let shift = try XCTUnwrap(PseudoBoxStyle.typed("transform", "translateX(20px)", in: [:])?.first)
        XCTAssertEqual(TransformsExtractor.extract(from: [shift])?.translate, .translate(x: 20, y: 0, z: 0))
        XCTAssertEqual(PseudoBoxStyle.typed("box-shadow", "0 2px 5px rgba(0, 0, 0, 0.2)", in: [:])?.first?.type, "BoxShadow")
        XCTAssertNil(PseudoBoxStyle.typed("transform", "rotate(4deg)", in: [:]))
        XCTAssertNil(PseudoBoxStyle.typed("border-radius", "50%", in: ["width": .string("30px"), "height": .string("20px")]))
    }
}
