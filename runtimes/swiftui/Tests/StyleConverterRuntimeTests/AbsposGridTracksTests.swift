//
//  AbsposGridTracksTests.swift
//  Wave 59 (lane L8, U7): the grid area of an absolute child, drawn from the fixture.
//  Twin: Compose AbsposGridTracksTest.kt.
//

import XCTest
@testable import StyleConverterRuntime

final class AbsposGridTracksTests: XCTestCase {

    /// fixtures/properties/layout/grid-abspos-area.json as converted.
    private let fixture = #"""
    {"irVersion":2,"minReaderVersion":2,"components":[
    {"id":"gaa_fr-001","name":"GAA_Fr","properties":[{"type":"Position","data":"RELATIVE"},{"type":"Width","data":{"type":"length","px":300.0}},{"type":"Height","data":{"type":"length","px":60.0}},{"type":"Display","data":"GRID"},{"type":"GridTemplateColumns","data":[{"px":60.0},{"fr":1.0},{"fr":2.0}]},{"type":"GridTemplateRows","data":[{"px":20.0},{"fr":1.0}]},{"type":"BackgroundColor","data":{"srgb":{"r":0.12156862745098039,"g":0.1607843137254902,"b":0.21568627450980393},"original":"#1f2937"}}]},
    {"id":"a-002","name":"a","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"GridColumnStart","data":{"type":"number","number":2}},{"type":"GridColumnEnd","data":{"type":"number","number":3}},{"type":"Width","data":{"type":"length","px":30.0}},{"type":"Height","data":{"type":"length","px":20.0}},{"type":"BackgroundColor","data":{"srgb":{"r":0.9372549019607843,"g":0.26666666666666666,"b":0.26666666666666666},"original":"#ef4444"}}],"slot":{"parent":"gaa_fr-001"}},
    {"id":"b-003","name":"b","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"GridColumnStart","data":{"type":"number","number":3}},{"type":"GridColumnEnd","data":{"type":"number","number":4}},{"type":"GridRowStart","data":{"type":"number","number":2}},{"type":"GridRowEnd","data":{"type":"number","number":3}},{"type":"JustifySelf","data":{"type":"center"}},{"type":"AlignSelf","data":"END"},{"type":"Width","data":{"type":"length","px":30.0}},{"type":"Height","data":{"type":"length","px":20.0}},{"type":"BackgroundColor","data":{"srgb":{"r":0.06274509803921569,"g":0.7254901960784313,"b":0.5058823529411764},"original":"#10b981"}}],"slot":{"parent":"gaa_fr-001"}},
    {"id":"c-004","name":"c","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"GridColumnStart","data":{"type":"number","number":3}},{"type":"GridColumnEnd","data":{"type":"number","number":4}},{"type":"Left","data":{"px":10.0}},{"type":"Top","data":{"px":0.0}},{"type":"Width","data":{"type":"length","px":30.0}},{"type":"Height","data":{"type":"length","px":10.0}},{"type":"BackgroundColor","data":{"srgb":{"r":0.23137254901960785,"g":0.5098039215686274,"b":0.9647058823529412},"original":"#3b82f6"}}],"slot":{"parent":"gaa_fr-001"}},
    {"id":"gaa_auto-005","name":"GAA_Auto","properties":[{"type":"Position","data":"RELATIVE"},{"type":"Width","data":{"type":"length","px":300.0}},{"type":"Height","data":{"type":"length","px":60.0}},{"type":"Display","data":"GRID"},{"type":"GridTemplateColumns","data":[{"px":100.0},"auto","auto"]},{"type":"GridTemplateRows","data":[{"px":60.0}]},{"type":"BackgroundColor","data":{"srgb":{"r":0.21568627450980393,"g":0.2549019607843137,"b":0.3176470588235294},"original":"#374151"}}]},
    {"id":"a-006","name":"a","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"GridColumnStart","data":{"type":"number","number":2}},{"type":"GridColumnEnd","data":{"type":"number","number":3}},{"type":"Width","data":{"type":"length","px":30.0}},{"type":"Height","data":{"type":"length","px":20.0}},{"type":"BackgroundColor","data":{"srgb":{"r":0.9372549019607843,"g":0.26666666666666666,"b":0.26666666666666666},"original":"#ef4444"}}],"slot":{"parent":"gaa_auto-005"}},
    {"id":"b-007","name":"b","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"GridColumnStart","data":{"type":"number","number":3}},{"type":"GridColumnEnd","data":{"type":"number","number":4}},{"type":"JustifySelf","data":{"type":"end"}},{"type":"Width","data":{"type":"length","px":30.0}},{"type":"Height","data":{"type":"length","px":20.0}},{"type":"BackgroundColor","data":{"srgb":{"r":0.06274509803921569,"g":0.7254901960784313,"b":0.5058823529411764},"original":"#10b981"}}],"slot":{"parent":"gaa_auto-005"}},
    {"id":"gaa_named-008","name":"GAA_Named","properties":[{"type":"Position","data":"RELATIVE"},{"type":"Width","data":{"type":"length","px":300.0}},{"type":"Height","data":{"type":"length","px":60.0}},{"type":"Display","data":"GRID"},{"type":"GridTemplateColumns","data":[{"px":80.0},{"px":220.0}]},{"type":"GridTemplateRows","data":[{"px":30.0},{"px":30.0}]},{"type":"GridTemplateAreas","data":{"type":"areas","rows":[["side","head"],["side","main"]]}},{"type":"BackgroundColor","data":{"srgb":{"r":0.12156862745098039,"g":0.1607843137254902,"b":0.21568627450980393},"original":"#1f2937"}}]},
    {"id":"a-009","name":"a","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"GridRowStart","data":{"type":"name","name":"main"}},{"type":"GridRowEnd","data":{"type":"name","name":"main"}},{"type":"GridColumnStart","data":{"type":"name","name":"main"}},{"type":"GridColumnEnd","data":{"type":"name","name":"main"}},{"type":"Width","data":{"type":"length","px":30.0}},{"type":"Height","data":{"type":"length","px":20.0}},{"type":"BackgroundColor","data":{"srgb":{"r":0.9372549019607843,"g":0.26666666666666666,"b":0.26666666666666666},"original":"#ef4444"}}],"slot":{"parent":"gaa_named-008"}},
    {"id":"b-010","name":"b","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"GridRowStart","data":{"type":"name","name":"side"}},{"type":"GridRowEnd","data":{"type":"name","name":"side"}},{"type":"GridColumnStart","data":{"type":"name","name":"side"}},{"type":"GridColumnEnd","data":{"type":"name","name":"side"}},{"type":"JustifySelf","data":{"type":"center"}},{"type":"AlignSelf","data":"CENTER"},{"type":"Width","data":{"type":"length","px":30.0}},{"type":"Height","data":{"type":"length","px":20.0}},{"type":"BackgroundColor","data":{"srgb":{"r":0.06274509803921569,"g":0.7254901960784313,"b":0.5058823529411764},"original":"#10b981"}}],"slot":{"parent":"gaa_named-008"}}
    ]}
    """#

    private let red = [239, 68, 68], green = [16, 185, 129], blue = [59, 130, 246]

    /// The left and top edge of the first pixel of `color` in the component `name`.
    @MainActor
    private func corner(_ name: String, _ color: [Int]) throws -> [Int]? {
        let root = try XCTUnwrap(ComposedRaster.roots(fixture).first { $0.name == name })
        let img = try ComposedRaster(root, height: 80)
        for y in 0..<80 { for x in 0..<340 where img.rgb(x, y) == color { return [x, y] } }
        return nil
    }

    @MainActor
    func testFrTracksShareWhatThePxTracksLeave() throws {
        // 60, 80 and 160 px wide; the second row is 40 px high.
        XCTAssertEqual(try corner("GAA_Fr", red), [60, 0])
        XCTAssertEqual(try corner("GAA_Fr", green), [205, 40])
        XCTAssertEqual(try corner("GAA_Fr", blue), [150, 0])
    }

    @MainActor
    func testAutoTracksWithoutItemsShareTheRest() throws {
        XCTAssertEqual(try corner("GAA_Auto", red), [100, 0])
        XCTAssertEqual(try corner("GAA_Auto", green), [270, 0])
    }

    @MainActor
    func testANameIsTheFirstAndTheLastLineOfItsArea() throws {
        XCTAssertEqual(try corner("GAA_Named", red), [80, 30])
        XCTAssertEqual(try corner("GAA_Named", green), [25, 20])
    }

    func testItemsMakeAnAutoTrackUnknown() {
        XCTAssertNil(AbsposGridTracks.pixels([.px(10), .auto], size: 100, gap: 0, hasItems: true, stretch: true))
        XCTAssertEqual(AbsposGridTracks.pixels([.px(10), .fr(0.5)], size: 100, gap: 10, hasItems: true, stretch: true), [10, 40])
        XCTAssertEqual(AbsposGridTracks.pixels([.auto], size: 100, gap: 0, hasItems: false, stretch: false), [0])
    }
}
