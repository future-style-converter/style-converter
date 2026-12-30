//
//  ShareOfHeightTests.swift
//  Wave 61: `height: 100%` and `calc(50% - 8px)` in the area of a grid item and in a stretched item of a flex row.
//  The numbers are Chrome's.
//

import XCTest
@testable import StyleConverterRuntime

final class ShareOfHeightTests: XCTestCase {

    private static let blue = (0, 0, 255), red = (255, 0, 0)

    private func box(_ id: String, _ own: String, _ children: [String] = []) -> String {
        // The document is flat: a child names its parent. `$` stands in a box nobody has taken yet.
        let inside = children.map { $0.replacingOccurrences(of: "$", with: #","slot":{"parent":"\#(id)"}"#) }
        return ([#"{"id":"\#(id)","name":"\#(id)","properties":[\#(own)]$}"#] + inside).joined(separator: ",")
    }
    private func whole(_ boxes: String) -> String { #"{"irVersion":2,"minReaderVersion":2,"components":[\#(boxes.replacingOccurrences(of: "$", with: ""))]}"# }
    private func px(_ type: String, _ value: Int) -> String { #"{"type":"\#(type)","data":{"type":"length","px":\#(value)}}"# }
    private func share(_ type: String, _ value: Int) -> String { #"{"type":"\#(type)","data":{"type":"percentage","value":\#(value)}}"# }
    private func calc(_ type: String, _ text: String) -> String { #"{"type":"\#(type)","data":{"type":"expression","expr":"\#(text)"}}"# }
    private func ground(_ colour: (Int, Int, Int)) -> String {
        #"{"type":"BackgroundColor","data":{"srgb":{"r":\#(colour.0 / 255),"g":\#(colour.1 / 255),"b":\#(colour.2 / 255)}}}"#
    }

    private func grid(_ rows: String, _ items: [String]) -> String {
        box("g", #"{"type":"Display","data":"GRID"},{"type":"GridTemplateColumns","data":[{"px":50},{"px":50}]},"# + rows + px("Width", 120), items)
    }

    @MainActor
    func testAShareOfTheRow() throws {
        let rows = #"{"type":"GridTemplateRows","data":[{"px":40},{"px":60}]},"#
        let doc = grid(rows, [box("a", ground(Self.blue) + "," + share("Height", 100)), box("b", ground(Self.red) + "," + calc("Height", "calc(50% - 5px)")),
                              box("c", ground(Self.red) + "," + share("Height", 50)), box("d", ground(Self.blue) + "," + calc("Height", "calc(100% - 10px)"))])
        let left = CGRect(x: 0, y: 0, width: 50, height: 132), right = CGRect(x: 50, y: 0, width: 50, height: 132)
        try assertPlace(whole(doc), Self.blue, (0, 0, 50, 40), in: left, within: 0)
        try assertPlace(whole(doc), Self.red, (50, 0, 100, 15), in: right, within: 0)
        try assertPlace(whole(doc), Self.red, (0, 40, 50, 70), in: left, within: 0)
        try assertPlace(whole(doc), Self.blue, (50, 40, 100, 90), in: right, within: 0)
    }

    /// The limits count from the area, too, and not from the height of the grid.
    @MainActor
    func testTheLimitsAndFlexibleRows() throws {
        let rows = #"{"type":"GridTemplateRows","data":[{"fr":1},{"fr":3}]},"# + px("Height", 80) + ","
        let doc = grid(rows, [box("a", ground(Self.blue) + "," + share("Height", 100)), box("b", ground(Self.red) + "," + share("MaxHeight", 50), [box("t", px("Height", 30))])])
        try assertPlace(whole(doc), Self.blue, (0, 0, 50, 20), within: 0)
        try assertPlace(whole(doc), Self.red, (50, 0, 100, 10), within: 0)
    }

    /// A row as high as its content: known when it is laid out.
    @MainActor
    func testAShareOfAContentRow() throws {
        let doc = grid(#"{"type":"AlignItems","data":"CENTER"},"#, [box("a", px("Height", 60)), box("b", ground(Self.red) + "," + calc("Height", "calc(50% - 10px)"))])
        try assertPlace(whole(doc), Self.red, (50, 20, 100, 40), within: 0)
    }

    /// The padding stands outside of the height of a content box, and a margin takes nothing from what the share counts from.
    @MainActor
    func testEdgesStandOutsideTheShare() throws {
        let half = calc("Height", "calc(50% - 10px)") + #",{"type":"PaddingTop","data":{"px":10}},{"type":"MarginTop","data":{"px":4}},{"type":"MarginBottom","data":{"px":4}}"#
        let doc = box("r", #"{"type":"Display","data":"FLEX"},"# + px("Width", 120),
                      [box("a", px("Width", 50) + "," + px("Height", 80)), box("b", px("Width", 50), [box("c", ground(Self.blue) + "," + half)])])
        try assertPlace(whole(doc), Self.blue, (50, 4, 100, 44), within: 0)
        let item = grid(#"{"type":"AlignItems","data":"START"},"#, [box("a", px("Height", 80)), box("b", ground(Self.blue) + "," + half)])
        try assertPlace(whole(item), Self.blue, (50, 4, 100, 44), within: 0)
    }

    /// A stretched item stops at its `max-height`, and an item with a width in px has its padding outside.
    @MainActor
    func testLimitsAndPaddingOfAnItem() throws {
        let sides = ["Top", "Right", "Bottom", "Left"].map { #"{"type":"Padding\#($0)","data":{"px":5}}"# }.joined(separator: ",")
        let doc = box("r", #"{"type":"Display","data":"FLEX"},"# + px("Width", 150),
                      [box("a", px("Width", 40) + "," + px("Height", 70)), box("b", ground(Self.blue) + "," + px("Width", 50) + "," + px("MaxHeight", 30) + "," + sides)])
        try assertPlace(whole(doc), Self.blue, (40, 0, 100, 40), within: 0)
    }

    @MainActor
    func testAShareOfAStretchedItem() throws {
        func row(_ height: String, _ item: String = "") -> String {
            box("r", #"{"type":"Display","data":"FLEX"},"# + px("Width", 120),
                [box("a", px("Width", 50) + "," + px("Height", 80)), box("b", px("Width", 50) + item, [box("c", ground(Self.blue) + "," + height)])])
        }
        try assertPlace(whole(row(share("Height", 100))), Self.blue, (50, 0, 100, 80), within: 0)
        try assertPlace(whole(row(calc("Height", "calc(50% - 10px)"))), Self.blue, (50, 0, 100, 30), within: 0)
        // Its padding is no part of the height that counts.
        try assertPlace(whole(row(share("Height", 50), #",{"type":"PaddingTop","data":{"px":10}}"#)), Self.blue, (50, 10, 100, 45), within: 0)
    }

    func testRowsWhoseHeightIsKnown() {
        func rows(_ kinds: [GridTrack.Kind], _ height: CGFloat?, stretches: Bool = true) -> [CGFloat?] {
            var layout = LayoutAggregate()
            layout.gridTemplateRows = GridTrackList(tracks: kinds.map { GridTrack(kind: $0) })
            return GridRowAreas.rows(layout, count: 1, gap: 10, height: height, stretches: stretches)
        }
        XCTAssertEqual(rows([.fixed(px: 20), .percent(50)], 100), [20, 50])
        XCTAssertEqual(rows([.fixed(px: 20), .percent(50)], nil), [20, nil])
        XCTAssertEqual(rows([.fixed(px: 20), .flexible(weight: 1), .flexible(weight: 3)], 120), [20, 20, 60])
        XCTAssertEqual(rows([.automatic, .flexible(weight: 1)], 120), [nil, nil])
        XCTAssertEqual(rows([.automatic], 120), [120])
        XCTAssertEqual(rows([.automatic], 120, stretches: false), [nil])
        let spanning = GridCell(col: 0, row: 0, colSpan: 1, rowSpan: 2)
        XCTAssertEqual(GridRowAreas.areas([spanning], rows: [20, 50], gap: 10), [0: 80])
    }
}
