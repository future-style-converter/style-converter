import XCTest
@testable import StyleConverterRuntime

/// Wave 62 — `clip-path` on `::before` and `::after` (css-masking-1 §5.1): the triangle under a tooltip was a square.
final class PseudoClipTests: XCTestCase {

    /// The element with one generated box, the way the composer leaves it.
    private func document(_ css: String, role: String = "before") -> String {
        #"{"id":"h","name":"h","properties":[{"type":"Position","data":"RELATIVE"},{"type":"Width","data":{"type":"length","px":100}},"#
            + #"{"type":"Height","data":{"type":"length","px":80}},{"type":"FontSize","data":{"px":13}},{"type":"FontFamily","data":["Arial"]}],"#
            + #""text":"Less","pseudos":{"\#(role)":{"properties":{\#(css)}}}}"#
    }

    /// The blue 20px square, 10px in and 40px down, cut to `shape`.
    @MainActor
    private func drawn(_ shape: String) throws -> CGRect {
        let css = ##""content":"''","position":"absolute","left":"10px","top":"40px","width":"20px","height":"20px","background":"#00f","clip-path":"\##(shape)""##
        return try VerticalDocRaster.box(document(css, role: "after"), VerticalDocRaster.isBlue)
    }

    @MainActor
    func testTheShapes() throws {
        XCTAssertEqual(try drawn("none"), CGRect(x: 10, y: 40, width: 20, height: 20))
        XCTAssertEqual(try drawn("inset(2px 25% 10px 4px)"), CGRect(x: 14, y: 42, width: 11, height: 8))
        XCTAssertEqual(try drawn("polygon(0 0, 50% 0, 10px 100%, 0 100%)"), CGRect(x: 10, y: 40, width: 10, height: 20))
        XCTAssertEqual(try drawn("circle(5px at right 10px)").minX, 25, accuracy: 1)
        XCTAssertEqual(try drawn("ellipse(50% 25%)").height, 10, accuracy: 2)
        // Not a shape: no clip, and the rest of the box stays.
        XCTAssertEqual(try drawn("frob(1px)"), CGRect(x: 10, y: 40, width: 20, height: 20))
    }

    @MainActor
    func testATriangleNarrows() throws {
        let css = ##""content":"''","position":"absolute","left":"10px","top":"40px","width":"20px","height":"20px","background":"#00f","clip-path":"polygon(0 0,100% 0,50% 100%)""##
        let row = try VerticalDocRaster.runs(document(css, role: "after"), y: 50, VerticalDocRaster.isBlue)
        XCTAssertEqual(row.first?.count ?? 0, 9, accuracy: 2)
    }
}
