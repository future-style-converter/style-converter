import XCTest
@testable import StyleConverterRuntime

/// Wave 62 — `font` on `::before` and `::after` (css-fonts-4 §2.7). The document carries its text; nothing read it, so a
/// large quote mark was drawn in the font of its element.
final class GeneratedFontShorthandTests: XCTestCase {

    /// The element with one generated box, the way the composer leaves it.
    private func document(_ css: String, role: String = "before") -> String {
        #"{"id":"h","name":"h","properties":[{"type":"Position","data":"RELATIVE"},{"type":"Width","data":{"type":"length","px":100}},"#
            + #"{"type":"Height","data":{"type":"length","px":80}},{"type":"FontSize","data":{"px":13}},{"type":"FontFamily","data":["Arial"]}],"#
            + #""text":"Less","pseudos":{"\#(role)":{"properties":{\#(css)}}}}"#
    }

    /// The declarations of the box once their lengths are pixels.
    private func read(_ font: String, _ more: String = "") throws -> [String: String] {
        let css = ##""content":"'x'","font":"\##(font)"\##(more)"##
        let written = try JSONDecoder().decode(IRComponent.self, from: Data(document(css).utf8))
        let bases = LengthText.Bases(em: 13)
        let host = ComputedLengthsOfStates.resolved(written, written: [], bases, bases) { _ in bases }
        guard case .object(let roles)? = host.pseudos, case .object(let role)? = roles["before"],
              case .object(let written)? = role["properties"] else { return [:] }
        return written.compactMapValues(\.stringValue)
    }

    func testEveryPieceIsSet() throws {
        let all = try read("italic 600 2em/1.5 Georgia, serif")
        XCTAssertNil(all["font"])
        XCTAssertEqual([all["font-style"], all["font-weight"], all["font-size"], all["line-height"], all["font-family"]],
                       ["italic", "600", "26px", "1.5", "Georgia, serif"])
        // What the shorthand does not name goes back to its first value.
        let short = try read("22px Arial")
        XCTAssertEqual([short["font-style"], short["font-weight"], short["line-height"]], ["normal", "normal", "normal"])
        XCTAssertEqual(try read("bold 48px / 1 Arial")["line-height"], "1")
    }

    func testALonghandBesideItStays() throws {
        XCTAssertEqual(try read("bold 48px Arial", #","font-size":"20px""#)["font-size"], "20px")
    }

    /// `inherit` leaves the font of the element, and so does what is no `font` at all.
    func testWordsAndNonsense() throws {
        for font in ["inherit", "unset", "bold", "bold 20px", "frob 20px Arial"] {
            let out = try read(font)
            XCTAssertNil(out["font"], font)
            XCTAssertNil(out["font-size"], font)
        }
    }

    @MainActor
    func testTheQuoteMarkIsLarge() throws {
        let css = ##""content":"'x'","position":"absolute","left":"4px","top":"0","color":"#00f","font":"bold 48px/48px Arial""##
        let ink = try VerticalDocRaster.box(document(css), VerticalDocRaster.isBlue)
        XCTAssertEqual(ink.height, 25, accuracy: 2)
        XCTAssertEqual(ink.maxY, 41, accuracy: 2)
    }
}
