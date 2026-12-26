import XCTest
@testable import StyleConverterRuntime

/// Wave 58 (L9 U1) — percentages and stretched sides of a generated box count from
/// its element. Buckets as in the per-test IR of the named documents.
/// Twin: PseudoPercentagesTest.kt, same rows.
final class PseudoPercentagesTests: XCTestCase {

    /// The mounted host: `props` and `rest` as wire JSON.
    private func host(_ props: String, _ rest: String) throws -> IRComponent {
        let host = #"{"id":"host","name":"host","properties":[\#(props)],\#(rest)}"#
        let json = #"{"id":"root","name":"root","properties":[],"children":[\#(host)]}"#
        let root = try JSONDecoder().decode(IRComponent.self, from: Data(json.utf8))
        return try XCTUnwrap(PositionedPseudo.mounted(root).children?.first)
    }

    private func data(_ c: IRComponent, _ type: String) -> IRValue? {
        c.properties.last { $0.type == type }?.data
    }
    private func px(_ c: IRComponent, _ type: String) -> CGFloat? {
        ValueExtractors.extractPx(data(c, type))
    }

    // css-anchor-position/anchor-name-multicol-003, the box at 10px / 120px.
    private func anchored(width: Int = 10, position: String = "ABSOLUTE") -> String {
        #"{"type":"Position","data":"\#(position)"},{"type":"Width","data":{"type":"length","px":\#(width)}},{"type":"Height","data":{"type":"length","px":100}}"#
    }
    private func cover(_ place: String) -> String {
        ##""pseudos":{"before":{"properties":{"position":"absolute","background":"green","content":"\"\"",\##(place)}}}"##
    }

    func testAPercentageCountsFromThePositionedHost() throws {
        let c = try host(anchored(), cover(#""width":"100%","height":"50%","top":"50%""#))
        let box = try XCTUnwrap(c.children?.first)
        XCTAssertEqual(px(box, "Width"), 10)
        XCTAssertEqual(px(box, "Height"), 50)
        XCTAssertEqual(px(box, "Top"), 50)
    }

    func testTwoSidesWithoutASizeStretchTheBoxBetweenThem() throws {
        let c = try host(anchored(width: 150), cover(#""left":"50px","right":"50px","height":"25%""#))
        let box = try XCTUnwrap(c.children?.first)
        XCTAssertEqual(px(box, "Left"), 50)
        XCTAssertEqual(px(box, "Width"), 50)
        XCTAssertNil(data(box, "Right"))
    }

    func testWithoutAPositionedHostOfKnownSizeThePercentageStaysRefused() throws {
        let decls = cover(#""width":"100%","height":"50%""#)
        XCTAssertNil(try host(anchored(position: "STATIC"), decls).children)
        XCTAssertNil(try host(#"{"type":"Position","data":"ABSOLUTE"}"#, decls).children)
    }
}
