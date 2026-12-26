//
//  FlexAutoMarginsTests.swift
//  Wave 59 (lane L8, U2): `margin: auto` in a flex line, drawn from the fixture.
//  Twin: Compose FlexAutoMarginsTest.kt.
//

import XCTest
@testable import StyleConverterRuntime

final class FlexAutoMarginsTests: XCTestCase {

    /// fixtures/properties/layout/flex-margin-auto.json as converted.
    private let fixture = #"""
    {"irVersion":2,"minReaderVersion":2,"components":[
    {"id":"fma_row_allsides-001","name":"FMA_Row_AllSides","properties":[{"type":"Width","data":{"type":"length","px":300.0}},{"type":"Height","data":{"type":"length","px":60.0}},{"type":"Display","data":"FLEX"},{"type":"BackgroundColor","data":{"srgb":{"r":0.12156862745098039,"g":0.1607843137254902,"b":0.21568627450980393},"original":"#1f2937"}}]},
    {"id":"a-002","name":"a","properties":[{"type":"Width","data":{"type":"length","px":50.0}},{"type":"Height","data":{"type":"length","px":20.0}},{"type":"MarginTop","data":"auto"},{"type":"MarginRight","data":"auto"},{"type":"MarginBottom","data":"auto"},{"type":"MarginLeft","data":"auto"},{"type":"BackgroundColor","data":{"srgb":{"r":0.9372549019607843,"g":0.26666666666666666,"b":0.26666666666666666},"original":"#ef4444"}}],"slot":{"parent":"fma_row_allsides-001"}},
    {"id":"fma_row_middleleft_gap-003","name":"FMA_Row_MiddleLeft_Gap","properties":[{"type":"Width","data":{"type":"length","px":300.0}},{"type":"Height","data":{"type":"length","px":60.0}},{"type":"Display","data":"FLEX"},{"type":"ColumnGap","data":{"type":"length","px":10.0}},{"type":"JustifyContent","data":"CENTER"},{"type":"BackgroundColor","data":{"srgb":{"r":0.12156862745098039,"g":0.1607843137254902,"b":0.21568627450980393},"original":"#1f2937"}}]},
    {"id":"a-004","name":"a","properties":[{"type":"Width","data":{"type":"length","px":50.0}},{"type":"Height","data":{"type":"length","px":20.0}},{"type":"BackgroundColor","data":{"srgb":{"r":0.9372549019607843,"g":0.26666666666666666,"b":0.26666666666666666},"original":"#ef4444"}}],"slot":{"parent":"fma_row_middleleft_gap-003"}},
    {"id":"b-005","name":"b","properties":[{"type":"Width","data":{"type":"length","px":50.0}},{"type":"Height","data":{"type":"length","px":20.0}},{"type":"MarginLeft","data":"auto"},{"type":"BackgroundColor","data":{"srgb":{"r":0.06274509803921569,"g":0.7254901960784313,"b":0.5058823529411764},"original":"#10b981"}}],"slot":{"parent":"fma_row_middleleft_gap-003"}},
    {"id":"c-006","name":"c","properties":[{"type":"Width","data":{"type":"length","px":50.0}},{"type":"Height","data":{"type":"length","px":20.0}},{"type":"BackgroundColor","data":{"srgb":{"r":0.23137254901960785,"g":0.5098039215686274,"b":0.9647058823529412},"original":"#3b82f6"}}],"slot":{"parent":"fma_row_middleleft_gap-003"}},
    {"id":"fma_row_threeshares-007","name":"FMA_Row_ThreeShares","properties":[{"type":"Width","data":{"type":"length","px":300.0}},{"type":"Height","data":{"type":"length","px":60.0}},{"type":"Display","data":"FLEX"},{"type":"BackgroundColor","data":{"srgb":{"r":0.12156862745098039,"g":0.1607843137254902,"b":0.21568627450980393},"original":"#1f2937"}}]},
    {"id":"a-008","name":"a","properties":[{"type":"Width","data":{"type":"length","px":50.0}},{"type":"Height","data":{"type":"length","px":20.0}},{"type":"MarginLeft","data":"auto"},{"type":"MarginRight","data":"auto"},{"type":"BackgroundColor","data":{"srgb":{"r":0.9372549019607843,"g":0.26666666666666666,"b":0.26666666666666666},"original":"#ef4444"}}],"slot":{"parent":"fma_row_threeshares-007"}},
    {"id":"b-009","name":"b","properties":[{"type":"Width","data":{"type":"length","px":50.0}},{"type":"Height","data":{"type":"length","px":20.0}},{"type":"MarginLeft","data":"auto"},{"type":"BackgroundColor","data":{"srgb":{"r":0.06274509803921569,"g":0.7254901960784313,"b":0.5058823529411764},"original":"#10b981"}}],"slot":{"parent":"fma_row_threeshares-007"}},
    {"id":"fma_row_cross-010","name":"FMA_Row_Cross","properties":[{"type":"Width","data":{"type":"length","px":300.0}},{"type":"Height","data":{"type":"length","px":60.0}},{"type":"Display","data":"FLEX"},{"type":"BackgroundColor","data":{"srgb":{"r":0.12156862745098039,"g":0.1607843137254902,"b":0.21568627450980393},"original":"#1f2937"}}]},
    {"id":"a-011","name":"a","properties":[{"type":"Width","data":{"type":"length","px":50.0}},{"type":"Height","data":{"type":"length","px":20.0}},{"type":"MarginTop","data":"auto"},{"type":"BackgroundColor","data":{"srgb":{"r":0.9372549019607843,"g":0.26666666666666666,"b":0.26666666666666666},"original":"#ef4444"}}],"slot":{"parent":"fma_row_cross-010"}},
    {"id":"b-012","name":"b","properties":[{"type":"Width","data":{"type":"length","px":50.0}},{"type":"Height","data":{"type":"length","px":20.0}},{"type":"MarginTop","data":"auto"},{"type":"MarginBottom","data":"auto"},{"type":"BackgroundColor","data":{"srgb":{"r":0.06274509803921569,"g":0.7254901960784313,"b":0.5058823529411764},"original":"#10b981"}}],"slot":{"parent":"fma_row_cross-010"}},
    {"id":"c-013","name":"c","properties":[{"type":"Width","data":{"type":"length","px":50.0}},{"type":"Height","data":{"type":"length","px":20.0}},{"type":"MarginBottom","data":"auto"},{"type":"AlignSelf","data":"FLEX_END"},{"type":"BackgroundColor","data":{"srgb":{"r":0.23137254901960785,"g":0.5098039215686274,"b":0.9647058823529412},"original":"#3b82f6"}}],"slot":{"parent":"fma_row_cross-010"}},
    {"id":"fma_column-014","name":"FMA_Column","properties":[{"type":"Width","data":{"type":"length","px":160.0}},{"type":"Height","data":{"type":"length","px":120.0}},{"type":"Display","data":"FLEX"},{"type":"FlexDirection","data":"COLUMN"},{"type":"BackgroundColor","data":{"srgb":{"r":0.12156862745098039,"g":0.1607843137254902,"b":0.21568627450980393},"original":"#1f2937"}}]},
    {"id":"a-015","name":"a","properties":[{"type":"Width","data":{"type":"length","px":50.0}},{"type":"Height","data":{"type":"length","px":20.0}},{"type":"MarginLeft","data":"auto"},{"type":"MarginRight","data":"auto"},{"type":"BackgroundColor","data":{"srgb":{"r":0.9372549019607843,"g":0.26666666666666666,"b":0.26666666666666666},"original":"#ef4444"}}],"slot":{"parent":"fma_column-014"}},
    {"id":"b-016","name":"b","properties":[{"type":"Width","data":{"type":"length","px":50.0}},{"type":"Height","data":{"type":"length","px":20.0}},{"type":"MarginLeft","data":"auto"},{"type":"BackgroundColor","data":{"srgb":{"r":0.06274509803921569,"g":0.7254901960784313,"b":0.5058823529411764},"original":"#10b981"}}],"slot":{"parent":"fma_column-014"}},
    {"id":"c-017","name":"c","properties":[{"type":"Width","data":{"type":"length","px":50.0}},{"type":"Height","data":{"type":"length","px":20.0}},{"type":"MarginTop","data":"auto"},{"type":"BackgroundColor","data":{"srgb":{"r":0.23137254901960785,"g":0.5098039215686274,"b":0.9647058823529412},"original":"#3b82f6"}}],"slot":{"parent":"fma_column-014"}}
    ]}
    """#

    private let red = [239, 68, 68], green = [16, 185, 129], blue = [59, 130, 246]

    /// The left and top edge of the first pixel of `color` in the component `name`.
    @MainActor
    private func corner(_ name: String, _ color: [Int]) throws -> [Int]? {
        let root = try XCTUnwrap(ComposedRaster.roots(fixture).first { $0.name == name })
        let img = try ComposedRaster(root, height: 140)
        for y in 0..<140 { for x in 0..<320 where img.rgb(x, y) == color { return [x, y] } }
        return nil
    }

    @MainActor
    func testAutoMarginsAlongTheLineTakeTheFreeSpace() throws {
        XCTAssertEqual(try corner("FMA_Row_AllSides", red), [125, 20])
        XCTAssertEqual(try corner("FMA_Row_MiddleLeft_Gap", red), [0, 0])
        XCTAssertEqual(try corner("FMA_Row_MiddleLeft_Gap", green), [190, 0])
        XCTAssertEqual(try corner("FMA_Row_MiddleLeft_Gap", blue), [250, 0])
        XCTAssertEqual(try corner("FMA_Row_ThreeShares", red), [67, 0])
        XCTAssertEqual(try corner("FMA_Row_ThreeShares", green), [250, 0])
    }

    @MainActor
    func testAutoMarginsAcrossTheLineAlignTheItem() throws {
        XCTAssertEqual(try corner("FMA_Row_Cross", red), [0, 40])
        XCTAssertEqual(try corner("FMA_Row_Cross", green), [50, 20])
        XCTAssertEqual(try corner("FMA_Row_Cross", blue), [100, 0])
        XCTAssertEqual(try corner("FMA_Column", red), [55, 0])
        XCTAssertEqual(try corner("FMA_Column", green), [110, 20])
        XCTAssertEqual(try corner("FMA_Column", blue), [0, 100])
    }

    /// `direction: rtl` or `row-reverse` turns the line round, both together do not.
    func testTheSidesTurnWithTheAxis() {
        let left = FlexAutoSides(left: true)
        XCTAssertEqual(FlexAutoMargins.ends(left, horizontal: true, flipped: false), FlexAutoEnds(start: true))
        XCTAssertEqual(FlexAutoMargins.ends(left, horizontal: true, flipped: true), FlexAutoEnds(end: true))
        XCTAssertEqual(FlexAutoMargins.ends(left, horizontal: false, flipped: false).count, 0)
        XCTAssertNil(FlexAutoMargins.mainOffsets(sizes: [50], outers: [0], ends: [FlexAutoEnds(start: true)], available: 40, gap: 0))
    }
}
