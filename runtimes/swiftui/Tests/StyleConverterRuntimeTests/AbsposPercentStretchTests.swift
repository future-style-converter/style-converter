import XCTest
@testable import StyleConverterRuntime

/// Wave 62 — an empty absolute box between two opposite sides, one of them a percentage: the share of the containing
/// block it is (css-position-3 §3.1), so the box has a size (§3.5). It was drawn 0 high.
final class AbsposPercentStretchTests: XCTestCase {

    /// Where a blue absolute box is drawn in a 140x50 box that stands 100px in and 60px down.
    @MainActor
    private func drawn(_ insets: String, host: String = "") throws -> CGRect {
        let page = #"{"id":"p","name":"p","properties":[{"type":"PaddingLeft","data":{"px":100}},{"type":"PaddingTop","data":{"px":60}}]},"#
        let box = #"{"id":"h","name":"h","slot":{"parent":"p"},"properties":[{"type":"Position","data":"RELATIVE"},"#
            + #"{"type":"Width","data":{"type":"length","px":140}},{"type":"Height","data":{"type":"length","px":50}}\#(host)]},"#
        let child = #"{"id":"c","name":"c","slot":{"parent":"h"},"properties":[{"type":"Position","data":"ABSOLUTE"},"#
            + #"{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":1},"original":"blue"}},\#(insets)]}"#
        return try VerticalDocRaster.box(page + box + child, VerticalDocRaster.isBlue)
    }

    private func percent(_ side: String, _ value: Double) -> String { #"{"type":"\#(side)","data":\#(value)}"# }
    private func px(_ side: String, _ value: Double) -> String { #"{"type":"\#(side)","data":{"px":\#(value)}}"# }
    private func size(_ side: String, _ value: Double) -> String { #"{"type":"\#(side)","data":{"type":"length","px":\#(value)}}"# }

    @MainActor
    func testTheAxisIsStretched() throws {
        let across = px("Left", 0) + "," + px("Right", 0)
        XCTAssertEqual(try drawn(percent("Top", 50) + "," + px("Bottom", 0) + "," + across), CGRect(x: 100, y: 85, width: 140, height: 25))
        let bar = [percent("Left", 25), percent("Right", 25), px("Top", 10), size("Height", 6)].joined(separator: ",")
        XCTAssertEqual(try drawn(bar), CGRect(x: 135, y: 70, width: 70, height: 6))
        let all = [percent("Top", 10), percent("Right", 20), percent("Bottom", 30), percent("Left", 40)].joined(separator: ",")
        XCTAssertEqual(try drawn(all), CGRect(x: 156, y: 65, width: 56, height: 30))
    }

    /// `margin: auto` between them: the place holds the percentage already.
    @MainActor
    func testAutoMarginsShareTheRest() throws {
        let sides = ["Top", "Right", "Bottom", "Left"]
        let list = sides.map { percent($0, 10) } + sides.map { #"{"type":"Margin\#($0)","data":"auto"}"# }
        let box = (list + [size("Width", 40), size("Height", 10)]).joined(separator: ",")
        XCTAssertEqual(try drawn(box), CGRect(x: 150, y: 80, width: 40, height: 10))
    }
}
