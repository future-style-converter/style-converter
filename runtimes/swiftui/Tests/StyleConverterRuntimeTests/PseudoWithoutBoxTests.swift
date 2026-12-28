//
//  PseudoWithoutBoxTests.swift
//  Wave 60 (lane ios) — css-content-3 §2: `::before` without `content` generates nothing.
//

import SwiftUI
import XCTest
@testable import StyleConverterRuntime

final class PseudoWithoutBoxTests: XCTestCase {

    private func box(_ declarations: [String: IRValue]) -> IRComponent {
        IRComponent(id: "a", name: "a", properties: [], selectors: nil, media: nil, children: nil, slot: nil, text: "x",
                    pseudos: .object(["before": .object(["properties": .object(declarations)])]), meta: nil)
    }

    /// `*, *::before { box-sizing: border-box }`, on nearly every page.
    func testBoxSizingAloneIsDropped() {
        XCTAssertNil(PseudoWithoutBox.dropped(box(["box-sizing": .string("border-box")])).pseudos)
    }

    func testContentKeepsIt() {
        XCTAssertNotNil(PseudoWithoutBox.dropped(box(["box-sizing": .string("border-box"), "content": .string("\"/\"")])).pseudos)
    }
}
