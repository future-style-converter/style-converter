//
//  NestedHoistChainTests.swift
//  Wave 56, lane L12 (U2) — a nested block container refuses the parent's
//  collapse plan only when it has a margin to let out (NestedHoistChain).
//  Twin: compose NestedHoistChainTest.kt. Real wire: the opening run's IR of
//  css-cascade/scope-implicit-005-print, names shortened, nothing else changed.
//

import XCTest
@testable import StyleConverterRuntime

final class NestedHoistChainTests: XCTestCase {

    /// The one composed root of an IR document.
    private func root(_ json: String) throws -> IRComponent {
        try XCTUnwrap(JSONDecoder().decode(IRDocument.self, from: Data(json.utf8)).components.first)
    }

    /// The collapse plan the renderer would use for `c`.
    private func plan(_ c: IRComponent, wpt: Bool = true) -> MarginCollapse.Plan? {
        MarginCollapse.containerPlan(component: c, style: StyleBuilder.build(from: c.properties),
                                     uaBlockMargins: wpt)
    }

    private let scopeImplicit = #"""
        {"irVersion":2,"minReaderVersion":2,"components":[{"id":"r0-101","name":"r0","properties":[]},{"id":"c0__0-102","name":"c0__0","properties":[],"slot":{"parent":"r0-101"},"text":"Test passes if there is a filled green square.","meta":{"sourceTag":"p","role":"ws-after"}},{"id":"c0__1-103","name":"c0__1","properties":[],"slot":{"parent":"r0-101"}},{"id":"c0__1__0-104","name":"c0__1__0","properties":[],"slot":{"parent":"c0__1-103"},"meta":{"sourceTag":"template"}},{"id":"c0__1__0__0-105","name":"c0__1__0__0","properties":[{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"c0__1__0-104"}}]}
        """#

    /// `child` in the place of the corpus document's nested content.
    private func withNested(_ child: String) throws -> IRComponent {
        try root(#"{"irVersion":2,"minReaderVersion":2,"components":[{"id":"r","name":"r","properties":[]},"#
            + #"{"id":"p","name":"p","properties":[],"text":"t","slot":{"parent":"r"},"meta":{"sourceTag":"p"}},"#
            + #"{"id":"n","name":"n","properties":[],"slot":{"parent":"r"}},"# + child + "]}")
    }

    /// The `<p>` keeps its 16px on both sides; the margin-free chain adds 0.
    func testScopeImplicit005KeepsTheParagraphMargins() throws {
        let p = try XCTUnwrap(plan(try root(scopeImplicit)))
        XCTAssertEqual(p.hoistTop, 16)
        XCTAssertEqual(p.hoistBottom, 0)
        XCTAssertEqual(p.overrides, [MarginCollapseOverride(top: 0, bottom: 0),
                                     MarginCollapseOverride(top: 16, bottom: 0)])
    }

    /// Outside WPT capture the bail is untouched (the dark stage is pinned).
    func testWithoutTheCaptureFlagTheOldBailStands() throws {
        XCTAssertNil(plan(try withNested(#"{"id":"x","name":"x","properties":[{"type":"Height","data":{"type":"length","px":9}},{"type":"MarginTop","data":{"px":0}}],"slot":{"parent":"n"}}"#), wpt: false))
    }

    /// A nested paragraph DOES have a margin to let out: since wave 60 it is one set with the
    /// paragraph above, and the nested box does not paint it a second time (BlockMarginRun).
    func testANestedMarginJoinsItsNeighbour() throws {
        let p = try XCTUnwrap(plan(try withNested(#"{"id":"x","name":"x","properties":[],"text":"t","slot":{"parent":"n"},"meta":{"sourceTag":"p"}}"#)))
        XCTAssertEqual(p.overrides, [MarginCollapseOverride(top: 0, bottom: 0),
                                     MarginCollapseOverride(top: 16, bottom: 0, ownsBands: true)])
        XCTAssertEqual(p.hoistTop, 16)
        XCTAssertEqual(p.hoistBottom, 16)
    }

    /// Nothing solid inside: the paragraph's bottom margin collapses through the
    /// empty chain and leaves at the open bottom edge (CSS 2.1 §8.3.1; wave 58, L14).
    func testAnEmptyNestedChainLetsTheParagraphMarginOutAtTheBottom() throws {
        let p = try XCTUnwrap(plan(try withNested(#"{"id":"x","name":"x","properties":[],"slot":{"parent":"n"}}"#)))
        XCTAssertEqual(p.hoistTop, 16)
        XCTAssertEqual(p.hoistBottom, 16)
        XCTAssertEqual(p.overrides.last, MarginCollapseOverride(top: 0, bottom: 0))
    }

    /// A solid first box shields the margin behind it on that edge only.
    func testAMarginBehindASolidBoxDoesNotReachTheEdge() throws {
        XCTAssertNotNil(plan(try withNested(
            #"{"id":"x","name":"x","properties":[{"type":"Height","data":{"type":"length","px":9}}],"slot":{"parent":"n"}},"#
            + #"{"id":"y","name":"y","properties":[{"type":"Height","data":{"type":"length","px":9}},{"type":"MarginTop","data":{"px":5}}],"slot":{"parent":"n"}}"#)))
    }
}
