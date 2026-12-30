//
//  BoxSizeMathTests.swift
//  Wave 61 — sizes, bases and insets that hold a share and a length together. Twin: BoxSizeMathTest.kt.
//

import XCTest
@testable import StyleConverterRuntime

final class BoxSizeMathTests: XCTestCase {

    private func expr(_ type: String, _ text: String) -> IRProperty { IRProperty(type: type, data: .object(["expr": .string(text)])) }

    private func resolved(_ type: String, _ text: String, _ width: Double?, _ height: Double?) -> IRValue? {
        var ctx = CalcEvaluator.EvalContext()
        ctx.percentBasisPx = width
        return DynamicValueResolver.resolve(properties: [expr(type, text)], variables: .empty, calc: ctx, heightBasisPx: height).first?.data
    }

    private func px(_ v: Double) -> IRValue { .object(["px": .double(v)]) }

    func testAHeightCountsFromTheHeight() {
        XCTAssertEqual(resolved("Height", "calc(100% - 40px)", 150, 100), px(60))
        XCTAssertEqual(resolved("MinHeight", "max(30px, 20%)", 150, 100), px(30))
        XCTAssertEqual(resolved("MaxBlockSize", "clamp(10px, 30%, 25px)", 150, 100), px(25))
        // The insets of the block axis too (css-position-3 §3.1).
        XCTAssertEqual(resolved("Top", "max(18px, 15%)", 150, 200), px(30))
        XCTAssertEqual(resolved("Bottom", "calc(100% - 28px)", 150, 100), px(72))
        XCTAssertEqual(resolved("Left", "min(40px, 50%)", 60, 200), px(30))
    }

    /// CSS 2.1 §10.5 and §10.7: `auto`, `none`, and a minimum without its share.
    func testWithoutAHeightToCountFrom() {
        for type in ["Height", "BlockSize", "MaxHeight", "MaxBlockSize"] {
            XCTAssertNil(resolved(type, "calc(100% - 40px)", 150, nil), type)
        }
        XCTAssertEqual(resolved("MinHeight", "calc(50% + 40px)", 150, nil), px(40))
    }

    /// css-env-1 §3: a page is laid out inside the safe area, so its insets are 0. The usual padding of a page on a phone.
    func testTheSafeAreaOfTheScreen() {
        XCTAssertEqual(resolved("PaddingLeft", "max(16px, env(safe-area-inset-left))", 150, 100)?["px"]?.doubleValue, 16)
        XCTAssertEqual(resolved("PaddingBottom", "calc(12px + env(safe-area-inset-bottom, 20px))", 150, 100)?["px"]?.doubleValue, 12)
        XCTAssertEqual(resolved("Height", "calc(100% - env(safe-area-inset-top))", 150, 100)?["px"]?.doubleValue, 100)
        XCTAssertEqual(resolved("MarginLeft", "env(nobody-knows, 7px)", 150, 100)?["px"]?.doubleValue, 7)
        XCTAssertNil(resolved("MarginLeft", "env(nobody-knows)", 150, 100))
        // Alone, and in the text of a property that no size reader sees.
        XCTAssertEqual(LengthText.inPixels("env(safe-area-inset-top) max(9px, env(safe-area-inset-left))", LengthText.Bases(em: 16)), "0px 9px")
    }

    /// css-contain-3 §5.1: without a container its units count from the page.
    func testContainerUnitsWithoutAContainer() {
        var page = CalcEvaluator.EvalContext()
        page.viewportWidth = 400
        page.viewportHeight = 800
        let texts = ["max(50px, 10cqh)", "calc(10cqw + 0px)", "calc(10cqmin + 0px)", "calc(10cqmax + 0px)"]
        XCTAssertEqual(texts.map { CalcEvaluator.evaluatePx($0, ctx: page) }, [80, 40, 40, 80])
        // Before the size of the page is known they wait.
        page.unknownUnits = ["vw", "vh", "vmin", "vmax"]
        XCTAssertEqual(texts.map { CalcEvaluator.evaluatePx($0, ctx: page) }, [nil, nil, nil, nil])
    }

    func testWhatNobodyReadsIsNoDeclaration() {
        for type in ["Width", "MinHeight", "PaddingLeft", "MarginTop"] { XCTAssertNil(resolved(type, "calc(1foo + 2%)", 150, 100), type) }
    }

    /// css-flexbox-1 §7.2.3.
    func testAFlexBasisCountsFromTheLine() {
        func basis(_ text: String, _ main: CGFloat?) -> CGFloat? {
            var flex = LayoutAggregate()
            FlexboxExtractor.extract(from: [expr("FlexBasis", text)], into: &flex)
            var claim = ItemPlacement.FlexClaim()
            if case .math(let math)? = flex.flexBasis { claim.basisMath = math }
            return CSSFlexMath.percentBasis(claim, available: main)
        }
        XCTAssertEqual(basis("max(70px, 30%)", 150), 70)
        XCTAssertEqual(basis("max(70px, 30%)", 300), 90)
        XCTAssertNil(basis("max(70px, 30%)", nil))
        XCTAssertEqual(basis("calc(50% - 10px)", 150), 65)
        XCTAssertEqual(basis("calc(10% - 100px)", 150), 0)
    }
}
