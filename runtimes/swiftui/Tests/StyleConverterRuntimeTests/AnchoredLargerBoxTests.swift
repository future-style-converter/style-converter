import XCTest
@testable import StyleConverterRuntime

/// Wave 62 — an absolute box larger than its containing block and hung from the right or the bottom keeps to that edge
/// (CSS 2.1 §10.3.7, §10.6.4): a menu under a short button, a tooltip above a word. It started at the left and the top.
final class AnchoredLargerBoxTests: XCTestCase {

    /// Where a blue absolute box is drawn in a 60x20 box that stands 100px in and 60px down.
    @MainActor
    private func drawn(_ insets: String, host: String = "") throws -> CGRect {
        let page = #"{"id":"p","name":"p","properties":[{"type":"PaddingLeft","data":{"px":100}},{"type":"PaddingTop","data":{"px":60}}]},"#
        let box = #"{"id":"h","name":"h","slot":{"parent":"p"},"properties":[{"type":"Position","data":"RELATIVE"},"#
            + #"{"type":"Width","data":{"type":"length","px":60}},{"type":"Height","data":{"type":"length","px":20}}\#(host)]},"#
        let child = #"{"id":"c","name":"c","slot":{"parent":"h"},"properties":[{"type":"Position","data":"ABSOLUTE"},"#
            + #"{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":1},"original":"blue"}},\#(insets)]}"#
        return try VerticalDocRaster.box(page + box + child, VerticalDocRaster.isBlue)
    }

    private func percent(_ side: String, _ value: Double) -> String { #"{"type":"\#(side)","data":\#(value)}"# }
    private func px(_ side: String, _ value: Double) -> String { #"{"type":"\#(side)","data":{"px":\#(value)}}"# }
    private func size(_ side: String, _ value: Double) -> String { #"{"type":"\#(side)","data":{"type":"length","px":\#(value)}}"# }

    @MainActor
    func testAWiderBoxSticksOutOnTheLeft() throws {
        let menu = [px("Right", 0), px("Top", 22), size("Width", 90), size("Height", 10)].joined(separator: ",")
        XCTAssertEqual(try drawn(menu), CGRect(x: 70, y: 82, width: 90, height: 10))
        let moved = [px("Right", 10), px("Top", 22), size("Width", 90), size("Height", 10)].joined(separator: ",")
        XCTAssertEqual(try drawn(moved), CGRect(x: 60, y: 82, width: 90, height: 10))
    }

    /// `bottom: 26px` is what `calc(100% + 6px)` gives here; the box was 6px too low.
    @MainActor
    func testAHigherBoxSticksOutAtTheTop() throws {
        let rtl = #",{"type":"Direction","data":"RTL"}"#
        for host in ["", rtl] {
            let tall = [px("Left", 0), px("Bottom", 0), size("Width", 30), size("Height", 34)].joined(separator: ",")
            XCTAssertEqual(try drawn(tall, host: host), CGRect(x: 100, y: 46, width: 30, height: 34), host)
            let above = [px("Left", 0), px("Bottom", 26), size("Width", 30), size("Height", 26)].joined(separator: ",")
            XCTAssertEqual(try drawn(above, host: host), CGRect(x: 100, y: 28, width: 30, height: 26), host)
        }
    }
}
