//
//  GapDecoration3DStyleTests.swift
//  Wave 58 lane L28 (A6.7) - a gap rule with a 3D style has two half bands, and `inset`
//  paints as `ridge`, `outset` as `groove` (css-gaps-1). Fails when the four styles share
//  the solid case. Kotlin twin: GapDecoration3DStyleTest.kt.
//

import XCTest
@testable import StyleConverterRuntime

final class GapDecoration3DStyleTests: XCTestCase {

    /// The 20px row rules of 017 / 018 lie at y 52-72 and 122-142 of a box with a 2px border.
    /// Reference: rgb(255,0,0) and rgb(171,0,0), the light half first for `inset`.
    @MainActor
    private func halves(_ doc: String) throws -> [[Int]] {
        let root = try XCTUnwrap(ComposedRaster.roots(doc).last)
        let img = try ComposedRaster(root, height: 200)
        return [53, 61, 62, 71, 123, 131, 132, 141].map { img.rgb(20, $0) }
    }

    @MainActor
    func testInsetPaintsAsRidge() throws {
        let light = [255, 0, 0], dark = [171, 0, 0]
        try assertClose(halves(Self.INSET), [light, light, dark, dark, light, light, dark, dark])
    }

    @MainActor
    func testOutsetPaintsAsGroove() throws {
        let light = [255, 0, 0], dark = [171, 0, 0]
        try assertClose(halves(Self.OUTSET), [dark, dark, light, light, dark, dark, light, light])
    }

    private func assertClose(_ got: [[Int]], _ want: [[Int]]) {
        for (g, w) in zip(got, want) {
            XCTAssertTrue(zip(g, w).allSatisfy { abs($0 - $1) <= 1 }, "\(got)")
        }
    }

    /// css-gaps/flex/flex-gap-decorations-017 and -018, verbatim from wave57-final.
    static let INSET = #"""
{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-gaps__flex__flex-gap-decorations-017__0-140","name":"wpt__css-gaps__flex__flex-gap-decorations-017__0","properties":[{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}}],"meta":{"role":"body-root"}},{"id":"wpt__css-gaps__flex__flex-gap-decorations-017__1-141","name":"wpt__css-gaps__flex__flex-gap-decorations-017__1","properties":[{"type":"BorderTopWidth","data":{"px":2}},{"type":"BorderRightWidth","data":{"px":2}},{"type":"BorderBottomWidth","data":{"px":2}},{"type":"BorderLeftWidth","data":{"px":2}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0.3764705882352941,"g":0.5450980392156862,"b":0.6588235294117647},"original":{"r":96,"g":139,"b":168}}},{"type":"BorderRightColor","data":{"srgb":{"r":0.3764705882352941,"g":0.5450980392156862,"b":0.6588235294117647},"original":{"r":96,"g":139,"b":168}}},{"type":"BorderBottomColor","data":{"srgb":{"r":0.3764705882352941,"g":0.5450980392156862,"b":0.6588235294117647},"original":{"r":96,"g":139,"b":168}}},{"type":"BorderLeftColor","data":{"srgb":{"r":0.3764705882352941,"g":0.5450980392156862,"b":0.6588235294117647},"original":{"r":96,"g":139,"b":168}}},{"type":"Display","data":"FLEX"},{"type":"RowGap","data":{"type":"length","px":20}},{"type":"Width","data":{"type":"length","px":50}},{"type":"Height","data":{"type":"length","px":190}},{"type":"FlexWrap","data":"WRAP"},{"type":"FlexDirection","data":"COLUMN"},{"type":"RowRuleColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"RowRuleWidth","data":{"type":"length","px":20}},{"type":"RowRuleStyle","data":"INSET"}]},{"id":"flex__flex-gap-decorations-017__0__0-142","name":"flex__flex-gap-decorations-017__0__0","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0.3764705882352941,"g":0.5450980392156862,"b":0.6588235294117647,"a":0.2},"original":{"r":96,"g":139,"b":168,"a":0.2}}},{"type":"FlexShrink","data":{"value":{"type":"app.irmodels.properties.layout.flexbox.FlexShrinkProperty.FlexShrinkValue.Number","value":1},"normalizedValue":1}},{"type":"Width","data":{"type":"length","px":50}},{"type":"Height","data":{"type":"length","px":50}}],"slot":{"parent":"wpt__css-gaps__flex__flex-gap-decorations-017__1-141"},"text":"One","meta":{"role":"ws-after"}},{"id":"flex__flex-gap-decorations-017__0__1-143","name":"flex__flex-gap-decorations-017__0__1","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0.3764705882352941,"g":0.5450980392156862,"b":0.6588235294117647,"a":0.2},"original":{"r":96,"g":139,"b":168,"a":0.2}}},{"type":"FlexShrink","data":{"value":{"type":"app.irmodels.properties.layout.flexbox.FlexShrinkProperty.FlexShrinkValue.Number","value":1},"normalizedValue":1}},{"type":"Width","data":{"type":"length","px":50}},{"type":"Height","data":{"type":"length","px":50}}],"slot":{"parent":"wpt__css-gaps__flex__flex-gap-decorations-017__1-141"},"text":"Two","meta":{"role":"ws-after"}},{"id":"flex__flex-gap-decorations-017__0__2-144","name":"flex__flex-gap-decorations-017__0__2","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0.3764705882352941,"g":0.5450980392156862,"b":0.6588235294117647,"a":0.2},"original":{"r":96,"g":139,"b":168,"a":0.2}}},{"type":"FlexShrink","data":{"value":{"type":"app.irmodels.properties.layout.flexbox.FlexShrinkProperty.FlexShrinkValue.Number","value":1},"normalizedValue":1}},{"type":"Width","data":{"type":"length","px":50}},{"type":"Height","data":{"type":"length","px":50}}],"slot":{"parent":"wpt__css-gaps__flex__flex-gap-decorations-017__1-141"},"text":"Three"}]}
"""#
    static let OUTSET = #"""
{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-gaps__flex__flex-gap-decorations-018__0-145","name":"wpt__css-gaps__flex__flex-gap-decorations-018__0","properties":[{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}}],"meta":{"role":"body-root"}},{"id":"wpt__css-gaps__flex__flex-gap-decorations-018__1-146","name":"wpt__css-gaps__flex__flex-gap-decorations-018__1","properties":[{"type":"BorderTopWidth","data":{"px":2}},{"type":"BorderRightWidth","data":{"px":2}},{"type":"BorderBottomWidth","data":{"px":2}},{"type":"BorderLeftWidth","data":{"px":2}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0.3764705882352941,"g":0.5450980392156862,"b":0.6588235294117647},"original":{"r":96,"g":139,"b":168}}},{"type":"BorderRightColor","data":{"srgb":{"r":0.3764705882352941,"g":0.5450980392156862,"b":0.6588235294117647},"original":{"r":96,"g":139,"b":168}}},{"type":"BorderBottomColor","data":{"srgb":{"r":0.3764705882352941,"g":0.5450980392156862,"b":0.6588235294117647},"original":{"r":96,"g":139,"b":168}}},{"type":"BorderLeftColor","data":{"srgb":{"r":0.3764705882352941,"g":0.5450980392156862,"b":0.6588235294117647},"original":{"r":96,"g":139,"b":168}}},{"type":"Display","data":"FLEX"},{"type":"RowGap","data":{"type":"length","px":20}},{"type":"Width","data":{"type":"length","px":50}},{"type":"Height","data":{"type":"length","px":190}},{"type":"FlexWrap","data":"WRAP"},{"type":"FlexDirection","data":"COLUMN"},{"type":"RowRuleColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"RowRuleWidth","data":{"type":"length","px":20}},{"type":"RowRuleStyle","data":"OUTSET"}]},{"id":"flex__flex-gap-decorations-018__0__0-147","name":"flex__flex-gap-decorations-018__0__0","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0.3764705882352941,"g":0.5450980392156862,"b":0.6588235294117647,"a":0.2},"original":{"r":96,"g":139,"b":168,"a":0.2}}},{"type":"FlexShrink","data":{"value":{"type":"app.irmodels.properties.layout.flexbox.FlexShrinkProperty.FlexShrinkValue.Number","value":1},"normalizedValue":1}},{"type":"Width","data":{"type":"length","px":50}},{"type":"Height","data":{"type":"length","px":50}}],"slot":{"parent":"wpt__css-gaps__flex__flex-gap-decorations-018__1-146"},"text":"One","meta":{"role":"ws-after"}},{"id":"flex__flex-gap-decorations-018__0__1-148","name":"flex__flex-gap-decorations-018__0__1","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0.3764705882352941,"g":0.5450980392156862,"b":0.6588235294117647,"a":0.2},"original":{"r":96,"g":139,"b":168,"a":0.2}}},{"type":"FlexShrink","data":{"value":{"type":"app.irmodels.properties.layout.flexbox.FlexShrinkProperty.FlexShrinkValue.Number","value":1},"normalizedValue":1}},{"type":"Width","data":{"type":"length","px":50}},{"type":"Height","data":{"type":"length","px":50}}],"slot":{"parent":"wpt__css-gaps__flex__flex-gap-decorations-018__1-146"},"text":"Two","meta":{"role":"ws-after"}},{"id":"flex__flex-gap-decorations-018__0__2-149","name":"flex__flex-gap-decorations-018__0__2","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0.3764705882352941,"g":0.5450980392156862,"b":0.6588235294117647,"a":0.2},"original":{"r":96,"g":139,"b":168,"a":0.2}}},{"type":"FlexShrink","data":{"value":{"type":"app.irmodels.properties.layout.flexbox.FlexShrinkProperty.FlexShrinkValue.Number","value":1},"normalizedValue":1}},{"type":"Width","data":{"type":"length","px":50}},{"type":"Height","data":{"type":"length","px":50}}],"slot":{"parent":"wpt__css-gaps__flex__flex-gap-decorations-018__1-146"},"text":"Three"}]}
"""#
}
