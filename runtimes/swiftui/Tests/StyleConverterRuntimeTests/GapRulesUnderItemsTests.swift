//
//  GapRulesUnderItemsTests.swift
//  StyleConverterRuntimeTests — wave 58 (lane L26).
//
//  css-gaps-1 §5: gap rules lie below the items. The flex row is
//  css-gaps/flex/flex-gap-decorations-033 with its first three items; the gaps
//  are 0, so each 10-px rule lies under two items that are 20% opaque.
//  Fails with `.overlayPreferenceValue` in GapDecorationsApplier.swift.
//

import XCTest
import SwiftUI
@testable import StyleConverterRuntime

final class GapRulesUnderItemsTests: XCTestCase {

    private let row = #"""
        {"irVersion":2,"minReaderVersion":2,"components":[
        {"id":"wpt__css-gaps__flex__flex-gap-decorations-033__1-242","name":"wpt__css-gaps__flex__flex-gap-decorations-033__1","properties":[{"type":"Display","data":"FLEX"},{"type":"RowRuleStyle","data":"SOLID"},{"type":"RowRuleColor","data":{"srgb":{"r":0,"g":0,"b":1},"original":"blue"}},{"type":"RowRuleWidth","data":{"type":"length","px":10}},{"type":"ColumnRuleStyle","data":"SOLID"},{"type":"ColumnRuleColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"ColumnRuleWidth","data":{"type":"length","px":10}},{"type":"Width","data":{"type":"length","px":150}},{"type":"FlexWrap","data":"WRAP"}]},
        {"id":"flex__flex-gap-decorations-033__0__0-243","name":"flex__flex-gap-decorations-033__0__0","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0.3764705882352941,"g":0.5450980392156862,"b":0.6588235294117647,"a":0.2},"original":{"r":96,"g":139,"b":168,"a":0.2}}},{"type":"Width","data":{"type":"length","px":50}},{"type":"Height","data":{"type":"length","px":50}}],"slot":{"parent":"wpt__css-gaps__flex__flex-gap-decorations-033__1-242"},"meta":{"role":"ws-after"}},
        {"id":"flex__flex-gap-decorations-033__0__1-244","name":"flex__flex-gap-decorations-033__0__1","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0.3764705882352941,"g":0.5450980392156862,"b":0.6588235294117647,"a":0.2},"original":{"r":96,"g":139,"b":168,"a":0.2}}},{"type":"Width","data":{"type":"length","px":50}},{"type":"Height","data":{"type":"length","px":50}}],"slot":{"parent":"wpt__css-gaps__flex__flex-gap-decorations-033__1-242"},"meta":{"role":"ws-after"}},
        {"id":"flex__flex-gap-decorations-033__0__2-245","name":"flex__flex-gap-decorations-033__0__2","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0.3764705882352941,"g":0.5450980392156862,"b":0.6588235294117647,"a":0.2},"original":{"r":96,"g":139,"b":168,"a":0.2}}},{"type":"Width","data":{"type":"length","px":50}},{"type":"Height","data":{"type":"length","px":50}}],"slot":{"parent":"wpt__css-gaps__flex__flex-gap-decorations-033__1-242"},"meta":{"role":"ws-after"}}
        ]}
        """#

    @MainActor func testAnOpaqueFifthOfTheItemLiesOverTheRule() throws {
        let page = try ComposedRaster(try ComposedRaster.roots(row)[0], height: 80)
        // 80% of the red rule + 20% of the item's (96, 139, 168).
        let rule = page.rgb(48, 20)
        XCTAssertEqual(Double(rule[0]), 223, accuracy: 3)
        XCTAssertEqual(Double(rule[1]), 28, accuracy: 3)
        XCTAssertEqual(Double(rule[2]), 34, accuracy: 3)
        // Beside the rule: the item over white.
        XCTAssertEqual(Double(page.rgb(20, 20)[0]), 223, accuracy: 3)
        XCTAssertEqual(Double(page.rgb(20, 20)[1]), 232, accuracy: 3)
    }
}
