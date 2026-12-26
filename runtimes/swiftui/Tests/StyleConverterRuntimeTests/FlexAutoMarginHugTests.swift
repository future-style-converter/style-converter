//
//  FlexAutoMarginHugTests.swift
//  Wave 59 (lane L8, U2): the free space of a flex line with auto margins is real,
//  drawn from the fixture. Twin: Compose FlexAutoMarginHugTest.kt.
//

import XCTest
@testable import StyleConverterRuntime

final class FlexAutoMarginHugTests: XCTestCase {

    /// fixtures/properties/layout/flex-margin-auto-shrink.json as converted.
    private let fixture = #"""
    {"irVersion":2,"minReaderVersion":2,"components":[
    {"id":"fms_float-001","name":"FMS_Float","properties":[{"type":"Width","data":{"type":"length","px":300.0}},{"type":"Height","data":{"type":"length","px":60.0}},{"type":"BackgroundColor","data":{"srgb":{"r":0.8980392156862745,"g":0.9058823529411765,"b":0.9215686274509803},"original":"#e5e7eb"}}]},
    {"id":"box-002","name":"box","properties":[{"type":"Display","data":"FLEX"},{"type":"Height","data":{"type":"length","px":24.0}},{"type":"Float","data":"LEFT"},{"type":"BackgroundColor","data":{"srgb":{"r":0.12156862745098039,"g":0.1607843137254902,"b":0.21568627450980393},"original":"#1f2937"}}],"slot":{"parent":"fms_float-001"}},
    {"id":"a-003","name":"a","properties":[{"type":"Width","data":{"type":"length","px":50.0}},{"type":"Height","data":{"type":"length","px":20.0}},{"type":"BackgroundColor","data":{"srgb":{"r":0.9372549019607843,"g":0.26666666666666666,"b":0.26666666666666666},"original":"#ef4444"}}],"slot":{"parent":"box-002"}},
    {"id":"b-004","name":"b","properties":[{"type":"Width","data":{"type":"length","px":50.0}},{"type":"Height","data":{"type":"length","px":20.0}},{"type":"MarginLeft","data":"auto"},{"type":"BackgroundColor","data":{"srgb":{"r":0.06274509803921569,"g":0.7254901960784313,"b":0.5058823529411764},"original":"#10b981"}}],"slot":{"parent":"box-002"}},
    {"id":"c-005","name":"c","properties":[{"type":"Width","data":{"type":"length","px":50.0}},{"type":"Height","data":{"type":"length","px":20.0}},{"type":"BackgroundColor","data":{"srgb":{"r":0.23137254901960785,"g":0.5098039215686274,"b":0.9647058823529412},"original":"#3b82f6"}}],"slot":{"parent":"box-002"}},
    {"id":"fms_inlineflex-006","name":"FMS_InlineFlex","properties":[{"type":"Width","data":{"type":"length","px":300.0}},{"type":"Height","data":{"type":"length","px":60.0}},{"type":"BackgroundColor","data":{"srgb":{"r":0.8980392156862745,"g":0.9058823529411765,"b":0.9215686274509803},"original":"#e5e7eb"}}]},
    {"id":"box-007","name":"box","properties":[{"type":"Display","data":"INLINE_FLEX"},{"type":"Height","data":{"type":"length","px":24.0}},{"type":"BackgroundColor","data":{"srgb":{"r":0.12156862745098039,"g":0.1607843137254902,"b":0.21568627450980393},"original":"#1f2937"}}],"slot":{"parent":"fms_inlineflex-006"}},
    {"id":"a-008","name":"a","properties":[{"type":"Width","data":{"type":"length","px":50.0}},{"type":"Height","data":{"type":"length","px":20.0}},{"type":"BackgroundColor","data":{"srgb":{"r":0.9372549019607843,"g":0.26666666666666666,"b":0.26666666666666666},"original":"#ef4444"}}],"slot":{"parent":"box-007"}},
    {"id":"b-009","name":"b","properties":[{"type":"Width","data":{"type":"length","px":50.0}},{"type":"Height","data":{"type":"length","px":20.0}},{"type":"MarginLeft","data":"auto"},{"type":"BackgroundColor","data":{"srgb":{"r":0.06274509803921569,"g":0.7254901960784313,"b":0.5058823529411764},"original":"#10b981"}}],"slot":{"parent":"box-007"}},
    {"id":"c-010","name":"c","properties":[{"type":"Width","data":{"type":"length","px":50.0}},{"type":"Height","data":{"type":"length","px":20.0}},{"type":"BackgroundColor","data":{"srgb":{"r":0.23137254901960785,"g":0.5098039215686274,"b":0.9647058823529412},"original":"#3b82f6"}}],"slot":{"parent":"box-007"}},
    {"id":"fms_infloat-011","name":"FMS_InFloat","properties":[{"type":"Width","data":{"type":"length","px":300.0}},{"type":"Height","data":{"type":"length","px":60.0}},{"type":"BackgroundColor","data":{"srgb":{"r":0.8980392156862745,"g":0.9058823529411765,"b":0.9215686274509803},"original":"#e5e7eb"}}]},
    {"id":"box-012","name":"box","properties":[{"type":"Float","data":"LEFT"},{"type":"BackgroundColor","data":{"srgb":{"r":0.5450980392156862,"g":0.3607843137254902,"b":0.9647058823529412},"original":"#8b5cf6"}}],"slot":{"parent":"fms_infloat-011"}},
    {"id":"line-013","name":"line","properties":[{"type":"Display","data":"FLEX"},{"type":"Height","data":{"type":"length","px":24.0}},{"type":"BackgroundColor","data":{"srgb":{"r":0.12156862745098039,"g":0.1607843137254902,"b":0.21568627450980393},"original":"#1f2937"}}],"slot":{"parent":"box-012"}},
    {"id":"a-014","name":"a","properties":[{"type":"Width","data":{"type":"length","px":50.0}},{"type":"Height","data":{"type":"length","px":20.0}},{"type":"BackgroundColor","data":{"srgb":{"r":0.9372549019607843,"g":0.26666666666666666,"b":0.26666666666666666},"original":"#ef4444"}}],"slot":{"parent":"line-013"}},
    {"id":"b-015","name":"b","properties":[{"type":"Width","data":{"type":"length","px":50.0}},{"type":"Height","data":{"type":"length","px":20.0}},{"type":"MarginLeft","data":"auto"},{"type":"BackgroundColor","data":{"srgb":{"r":0.06274509803921569,"g":0.7254901960784313,"b":0.5058823529411764},"original":"#10b981"}}],"slot":{"parent":"line-013"}},
    {"id":"c-016","name":"c","properties":[{"type":"Width","data":{"type":"length","px":50.0}},{"type":"Height","data":{"type":"length","px":20.0}},{"type":"BackgroundColor","data":{"srgb":{"r":0.23137254901960785,"g":0.5098039215686274,"b":0.9647058823529412},"original":"#3b82f6"}}],"slot":{"parent":"line-013"}},
    {"id":"fms_maxwidth-017","name":"FMS_MaxWidth","properties":[{"type":"Width","data":{"type":"length","px":300.0}},{"type":"Height","data":{"type":"length","px":60.0}},{"type":"BackgroundColor","data":{"srgb":{"r":0.8980392156862745,"g":0.9058823529411765,"b":0.9215686274509803},"original":"#e5e7eb"}}]},
    {"id":"box-018","name":"box","properties":[{"type":"Display","data":"FLEX"},{"type":"Height","data":{"type":"length","px":24.0}},{"type":"MaxWidth","data":{"type":"length","px":200.0}},{"type":"BackgroundColor","data":{"srgb":{"r":0.12156862745098039,"g":0.1607843137254902,"b":0.21568627450980393},"original":"#1f2937"}}],"slot":{"parent":"fms_maxwidth-017"}},
    {"id":"a-019","name":"a","properties":[{"type":"Width","data":{"type":"length","px":50.0}},{"type":"Height","data":{"type":"length","px":20.0}},{"type":"BackgroundColor","data":{"srgb":{"r":0.9372549019607843,"g":0.26666666666666666,"b":0.26666666666666666},"original":"#ef4444"}}],"slot":{"parent":"box-018"}},
    {"id":"b-020","name":"b","properties":[{"type":"Width","data":{"type":"length","px":50.0}},{"type":"Height","data":{"type":"length","px":20.0}},{"type":"MarginLeft","data":"auto"},{"type":"BackgroundColor","data":{"srgb":{"r":0.06274509803921569,"g":0.7254901960784313,"b":0.5058823529411764},"original":"#10b981"}}],"slot":{"parent":"box-018"}},
    {"id":"c-021","name":"c","properties":[{"type":"Width","data":{"type":"length","px":50.0}},{"type":"Height","data":{"type":"length","px":20.0}},{"type":"BackgroundColor","data":{"srgb":{"r":0.23137254901960785,"g":0.5098039215686274,"b":0.9647058823529412},"original":"#3b82f6"}}],"slot":{"parent":"box-018"}},
    {"id":"fms_floatminwidth-022","name":"FMS_FloatMinWidth","properties":[{"type":"Width","data":{"type":"length","px":300.0}},{"type":"Height","data":{"type":"length","px":60.0}},{"type":"BackgroundColor","data":{"srgb":{"r":0.8980392156862745,"g":0.9058823529411765,"b":0.9215686274509803},"original":"#e5e7eb"}}]},
    {"id":"box-023","name":"box","properties":[{"type":"Display","data":"FLEX"},{"type":"Height","data":{"type":"length","px":24.0}},{"type":"Float","data":"LEFT"},{"type":"MinWidth","data":{"type":"length","px":200.0}},{"type":"BackgroundColor","data":{"srgb":{"r":0.12156862745098039,"g":0.1607843137254902,"b":0.21568627450980393},"original":"#1f2937"}}],"slot":{"parent":"fms_floatminwidth-022"}},
    {"id":"a-024","name":"a","properties":[{"type":"Width","data":{"type":"length","px":50.0}},{"type":"Height","data":{"type":"length","px":20.0}},{"type":"BackgroundColor","data":{"srgb":{"r":0.9372549019607843,"g":0.26666666666666666,"b":0.26666666666666666},"original":"#ef4444"}}],"slot":{"parent":"box-023"}},
    {"id":"b-025","name":"b","properties":[{"type":"Width","data":{"type":"length","px":50.0}},{"type":"Height","data":{"type":"length","px":20.0}},{"type":"MarginLeft","data":"auto"},{"type":"BackgroundColor","data":{"srgb":{"r":0.06274509803921569,"g":0.7254901960784313,"b":0.5058823529411764},"original":"#10b981"}}],"slot":{"parent":"box-023"}},
    {"id":"c-026","name":"c","properties":[{"type":"Width","data":{"type":"length","px":50.0}},{"type":"Height","data":{"type":"length","px":20.0}},{"type":"BackgroundColor","data":{"srgb":{"r":0.23137254901960785,"g":0.5098039215686274,"b":0.9647058823529412},"original":"#3b82f6"}}],"slot":{"parent":"box-023"}},
    {"id":"fms_fills-027","name":"FMS_Fills","properties":[{"type":"Width","data":{"type":"length","px":300.0}},{"type":"Height","data":{"type":"length","px":60.0}},{"type":"BackgroundColor","data":{"srgb":{"r":0.8980392156862745,"g":0.9058823529411765,"b":0.9215686274509803},"original":"#e5e7eb"}}]},
    {"id":"box-028","name":"box","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0.5450980392156862,"g":0.3607843137254902,"b":0.9647058823529412},"original":"#8b5cf6"}}],"slot":{"parent":"fms_fills-027"}},
    {"id":"line-029","name":"line","properties":[{"type":"Display","data":"FLEX"},{"type":"Height","data":{"type":"length","px":24.0}},{"type":"BackgroundColor","data":{"srgb":{"r":0.12156862745098039,"g":0.1607843137254902,"b":0.21568627450980393},"original":"#1f2937"}}],"slot":{"parent":"box-028"}},
    {"id":"a-030","name":"a","properties":[{"type":"Width","data":{"type":"length","px":50.0}},{"type":"Height","data":{"type":"length","px":20.0}},{"type":"BackgroundColor","data":{"srgb":{"r":0.9372549019607843,"g":0.26666666666666666,"b":0.26666666666666666},"original":"#ef4444"}}],"slot":{"parent":"line-029"}},
    {"id":"b-031","name":"b","properties":[{"type":"Width","data":{"type":"length","px":50.0}},{"type":"Height","data":{"type":"length","px":20.0}},{"type":"MarginLeft","data":"auto"},{"type":"BackgroundColor","data":{"srgb":{"r":0.06274509803921569,"g":0.7254901960784313,"b":0.5058823529411764},"original":"#10b981"}}],"slot":{"parent":"line-029"}},
    {"id":"c-032","name":"c","properties":[{"type":"Width","data":{"type":"length","px":50.0}},{"type":"Height","data":{"type":"length","px":20.0}},{"type":"BackgroundColor","data":{"srgb":{"r":0.23137254901960785,"g":0.5098039215686274,"b":0.9647058823529412},"original":"#3b82f6"}}],"slot":{"parent":"line-029"}},
    {"id":"fms_floatcolumn-033","name":"FMS_FloatColumn","properties":[{"type":"Width","data":{"type":"length","px":300.0}},{"type":"Height","data":{"type":"length","px":60.0}},{"type":"BackgroundColor","data":{"srgb":{"r":0.8980392156862745,"g":0.9058823529411765,"b":0.9215686274509803},"original":"#e5e7eb"}}]},
    {"id":"box-034","name":"box","properties":[{"type":"Display","data":"FLEX"},{"type":"FlexDirection","data":"COLUMN"},{"type":"Float","data":"LEFT"},{"type":"BackgroundColor","data":{"srgb":{"r":0.12156862745098039,"g":0.1607843137254902,"b":0.21568627450980393},"original":"#1f2937"}}],"slot":{"parent":"fms_floatcolumn-033"}},
    {"id":"a-035","name":"a","properties":[{"type":"Width","data":{"type":"length","px":80.0}},{"type":"Height","data":{"type":"length","px":20.0}},{"type":"BackgroundColor","data":{"srgb":{"r":0.9372549019607843,"g":0.26666666666666666,"b":0.26666666666666666},"original":"#ef4444"}}],"slot":{"parent":"box-034"}},
    {"id":"b-036","name":"b","properties":[{"type":"Width","data":{"type":"length","px":50.0}},{"type":"Height","data":{"type":"length","px":20.0}},{"type":"MarginLeft","data":"auto"},{"type":"BackgroundColor","data":{"srgb":{"r":0.06274509803921569,"g":0.7254901960784313,"b":0.5058823529411764},"original":"#10b981"}}],"slot":{"parent":"box-034"}},
    {"id":"fms_columnminheight-037","name":"FMS_ColumnMinHeight","properties":[{"type":"Width","data":{"type":"length","px":300.0}},{"type":"Height","data":{"type":"length","px":60.0}},{"type":"BackgroundColor","data":{"srgb":{"r":0.8980392156862745,"g":0.9058823529411765,"b":0.9215686274509803},"original":"#e5e7eb"}}]},
    {"id":"box-038","name":"box","properties":[{"type":"Display","data":"FLEX"},{"type":"FlexDirection","data":"COLUMN"},{"type":"Width","data":{"type":"length","px":100.0}},{"type":"MinHeight","data":{"type":"length","px":60.0}},{"type":"BackgroundColor","data":{"srgb":{"r":0.12156862745098039,"g":0.1607843137254902,"b":0.21568627450980393},"original":"#1f2937"}}],"slot":{"parent":"fms_columnminheight-037"}},
    {"id":"a-039","name":"a","properties":[{"type":"Width","data":{"type":"length","px":50.0}},{"type":"Height","data":{"type":"length","px":20.0}},{"type":"BackgroundColor","data":{"srgb":{"r":0.9372549019607843,"g":0.26666666666666666,"b":0.26666666666666666},"original":"#ef4444"}}],"slot":{"parent":"box-038"}},
    {"id":"b-040","name":"b","properties":[{"type":"Width","data":{"type":"length","px":50.0}},{"type":"Height","data":{"type":"length","px":20.0}},{"type":"MarginTop","data":"auto"},{"type":"BackgroundColor","data":{"srgb":{"r":0.06274509803921569,"g":0.7254901960784313,"b":0.5058823529411764},"original":"#10b981"}}],"slot":{"parent":"box-038"}}
    ]}
    """#

    private let red = [239, 68, 68], green = [16, 185, 129], blue = [59, 130, 246]

    /// The left and top edge of each color in the component `name`, in the order red, green, blue.
    @MainActor
    private func corners(_ name: String) throws -> [[Int]] {
        let root = try XCTUnwrap(ComposedRaster.roots(fixture).first { $0.name == name })
        let img = try ComposedRaster(root, height: 80)
        return [red, green, blue].compactMap { color in
            for y in 0..<80 { for x in 0..<320 where img.rgb(x, y) == color { return [x, y] } }
            return nil
        }
    }

    /// A box that shrinks to fit has nothing to share out: the items stand side by side.
    @MainActor
    func testABoxThatShrinksToFitHasNoFreeSpace() throws {
        let together = [[0, 0], [50, 0], [100, 0]]
        XCTAssertEqual(try corners("FMS_Float"), together)
        XCTAssertEqual(try corners("FMS_InlineFlex"), together)
        XCTAssertEqual(try corners("FMS_InFloat"), together)
        XCTAssertEqual(try corners("FMS_FloatColumn"), [[0, 0], [30, 20]])
    }

    /// The container's width, a maximum and a minimum give a line real space.
    @MainActor
    func testRealSpaceIsStillShared() throws {
        XCTAssertEqual(try corners("FMS_Fills"), [[0, 0], [200, 0], [250, 0]])
        XCTAssertEqual(try corners("FMS_MaxWidth"), [[0, 0], [100, 0], [150, 0]])
        XCTAssertEqual(try corners("FMS_FloatMinWidth"), [[0, 0], [100, 0], [150, 0]])
        XCTAssertEqual(try corners("FMS_ColumnMinHeight"), [[0, 0], [0, 40]])
    }
}
