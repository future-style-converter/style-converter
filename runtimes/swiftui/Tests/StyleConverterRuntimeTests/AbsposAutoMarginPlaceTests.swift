import XCTest
@testable import StyleConverterRuntime

/// Wave 62 — where an absolute box with auto margins is drawn in a 300 x 100px box (CSS 2.1 §10.3.7, §10.6.4).
/// Every row was held beside Chrome.
final class AbsposAutoMarginPlaceTests: XCTestCase {

    /// The box with `props` ("Left:80px Width:40%"), seen as its blue ground.
    @MainActor
    private func place(_ props: String) throws -> CGRect {
        let list = props.split(separator: " ").map { item -> String in
            let (type, value) = (item.split(separator: ":")[0], item.split(separator: ":")[1])
            if value == "auto" { return #"{"type":"\#(type)","data":"auto"}"# }
            if value.hasSuffix("%") {
                let share = value.dropLast()
                return type.hasSuffix("Width") || type.hasSuffix("Height") ? #"{"type":"\#(type)","data":{"type":"percentage","value":\#(share)}}"# : #"{"type":"\#(type)","data":\#(share).0}"#
            }
            let px = value.dropLast(2)
            return type.hasSuffix("Width") || type.hasSuffix("Height") ? #"{"type":"\#(type)","data":{"type":"length","px":\#(px)}}"# : #"{"type":"\#(type)","data":{"px":\#(px)}}"#
        }
        let host = #"{"id":"h","name":"h","properties":[{"type":"Position","data":"RELATIVE"},{"type":"Width","data":{"type":"length","px":300}},{"type":"Height","data":{"type":"length","px":100}}]},"#
        let box = #"{"id":"c","name":"c","slot":{"parent":"h"},"properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":1},"original":"blue"}},"#
        return try VerticalDocRaster.box(host + box + list.joined(separator: ",") + "]}", VerticalDocRaster.isBlue)
    }

    private let across = "MarginLeft:auto MarginRight:auto"
    private let down = "MarginTop:auto MarginBottom:auto"

    @MainActor
    func testAStretchedBoxStaysBetweenItsInsets() throws {
        let between = CGRect(x: 80, y: 10, width: 200, height: 20)
        XCTAssertEqual(try place("Left:80px Right:20px Top:10px Height:20px \(across)"), between)
        XCTAssertEqual(try place("Left:80px Right:20px Top:10px Height:20px MarginLeft:auto"), between)
        // With a width that leaves nothing it is the same box.
        XCTAssertEqual(try place("Left:80px Right:20px Top:10px Width:200px Height:20px \(across)"), between)
    }

    /// The margins of a stretched box come off its room; a negative one makes it wider.
    @MainActor
    func testAStretchedBoxLeavesRoomForItsMargins() throws {
        let all = "Left:0px Right:0px Top:0px Bottom:0px"
        XCTAssertEqual(try place("\(all) MarginLeft:8px MarginRight:20px MarginTop:10px MarginBottom:30px"), CGRect(x: 8, y: 10, width: 272, height: 60))
        XCTAssertEqual(try place("Left:100px Right:0px Top:10px Height:20px MarginLeft:-40px"), CGRect(x: 60, y: 10, width: 240, height: 20))
        // One auto margin beside a declared one is 0.
        XCTAssertEqual(try place("Left:0px Right:0px Top:10px Height:20px MarginLeft:auto MarginRight:30px"), CGRect(x: 0, y: 10, width: 270, height: 20))
        XCTAssertEqual(try place("\(all) MarginLeft:8px MarginRight:8px PaddingLeft:10px PaddingRight:10px"), CGRect(x: 8, y: 0, width: 284, height: 100))
    }

    @MainActor
    func testATooLargeBox() throws {
        // Across it keeps its left edge; down it hangs out at both ends.
        XCTAssertEqual(try place("Left:20px Right:180px Top:10px Width:140px Height:20px \(across)").minX, 20)
        XCTAssertEqual(try place("Left:20px Top:30px Bottom:30px Width:20px Height:60px \(down)"), CGRect(x: 20, y: 20, width: 20, height: 60))
    }

    @MainActor
    func testASizeInPercentIsCentred() throws {
        XCTAssertEqual(try place("Left:20% Right:10% Top:10% Bottom:10% Width:40% Height:50% \(across) \(down)"),
                       CGRect(x: 105, y: 25, width: 120, height: 50))
    }

    /// The dialog: as wide as the room, but no wider than its limit, and in the middle.
    @MainActor
    func testABoxWithALimitIsCentredAtThatSize() throws {
        let middle = CGRect(x: 100, y: 10, width: 100, height: 20)
        XCTAssertEqual(try place("Left:0px Right:0px Top:10px Height:20px MaxWidth:100px \(across)"), middle)
        XCTAssertEqual(try place("Left:0px Right:0px Top:10px Width:100% Height:20px MaxWidth:100px \(across)"), middle)
        XCTAssertEqual(try place("Left:0px Right:0px Top:10px Width:40px Height:20px MinWidth:100px \(across)"), middle)
        // A limit that does not bind leaves it between its insets.
        XCTAssertEqual(try place("Left:80px Right:20px Top:10px Height:20px MaxWidth:250px \(across)"), CGRect(x: 80, y: 10, width: 200, height: 20))
        XCTAssertEqual(try place("Left:10px Width:20px Top:0px Bottom:0px MaxHeight:40px \(down)"), CGRect(x: 10, y: 30, width: 20, height: 40))
    }

    /// The padding is outside of the width and takes from the free space too.
    @MainActor
    func testAPaddedBoxIsCentredWithItsPadding() throws {
        XCTAssertEqual(try place("Left:80px Right:20px Top:10px Width:60px Height:20px PaddingLeft:10px PaddingRight:10px \(across)"),
                       CGRect(x: 140, y: 10, width: 80, height: 20))
    }
}
