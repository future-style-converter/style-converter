import XCTest
@testable import StyleConverterRuntime

/// Wave 58 (lane L31, U2) — a `nowrap` / `pre` piece of a line is unbreakable
/// text of that line (UnbrokenMembers), so the line folds and a clamp behind
/// the piece gets its marker. Twin of the Kotlin UnbrokenMembersTest: the
/// clamp elements of the wave57-final wire of css-overflow/line-clamp/
/// block-ellipsis-012, -015, -027 and -031, verbatim; widths are counted in cells
/// of the monospace font (8 px here).
///
/// Run green here, not seen failing (lane rule 20). Must fail with UnbrokenMembers.resolve
/// answering nil: the 015, 027 and 031 tests.
final class UnbrokenMembersTests: XCTestCase {

    private let e012 = #"{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-overflow__line-clamp__block-ellipsis-012__0-090","name":"wpt__css-overflow__line-clamp__block-ellipsis-012__0","properties":[{"type":"LineClamp","data":{"type":"lines","count":1}},{"type":"Width","data":{"type":"length","original":{"v":38.1,"u":"CH"}}},{"type":"BorderTopWidth","data":{"px":1}},{"type":"BorderRightWidth","data":{"px":1}},{"type":"BorderBottomWidth","data":{"px":1}},{"type":"BorderLeftWidth","data":{"px":1}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"FontFamily","data":["monospace"]}]},{"id":"line-clamp__block-ellipsis-012__0__0-091","name":"line-clamp__block-ellipsis-012__0__0","properties":[{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}}],"slot":{"parent":"wpt__css-overflow__line-clamp__block-ellipsis-012__0-090"},"text":"This line should have an ellipsis here","meta":{"sourceTag":"p","role":"ws-after"}},{"id":"line-clamp__block-ellipsis-012__0__1-092","name":"line-clamp__block-ellipsis-012__0__1","properties":[{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}}],"slot":{"parent":"wpt__css-overflow__line-clamp__block-ellipsis-012__0-090"},"text":"After all, it is not the last line in the line-clamp container","meta":{"sourceTag":"p"}}]}"#
    private let e015 = #"{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-overflow__line-clamp__block-ellipsis-015.tentative__0-095","name":"wpt__css-overflow__line-clamp__block-ellipsis-015.tentative__0","properties":[{"type":"LineClamp","data":{"type":"lines","count":2}},{"type":"Width","data":{"type":"length","original":{"v":63.1,"u":"CH"}}},{"type":"BorderTopWidth","data":{"px":1}},{"type":"BorderRightWidth","data":{"px":1}},{"type":"BorderBottomWidth","data":{"px":1}},{"type":"BorderLeftWidth","data":{"px":1}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"FontFamily","data":["monospace"]},{"type":"WhiteSpace","data":"PRE"}],"text":"This time, Mark, who had always been the center of attention in\nany social gathering, walked into the room uncharacteristically quietly, barely speaking as he settled into a chair.\n\nWhen asked, he said that he was fine, when he wasn't really fine.","meta":{"runs":[{"text":"This time, Mark, who had always been the center of attention in\nany social gathering, walked into the room uncharacteristi"},{"child":"line-clamp__block-ellipsis-015.tentative__0__0"},{"text":"cally quietly, barely speaking as he settled into a chair.\n\nWhen asked, he said that he was fine, when he wasn't really fine."}]}},{"id":"line-clamp__block-ellipsis-015.tentative__0__0-096","name":"line-clamp__block-ellipsis-015.tentative__0__0","properties":[{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}}],"slot":{"parent":"wpt__css-overflow__line-clamp__block-ellipsis-015.tentative__0-095"},"meta":{"sourceTag":"wbr"}}]}"#
    private let e027 = #"{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-overflow__line-clamp__block-ellipsis-027__1-107","name":"wpt__css-overflow__line-clamp__block-ellipsis-027__1","properties":[{"type":"LineClamp","data":{"type":"lines","count":2}},{"type":"Width","data":{"type":"length","original":{"v":63.1,"u":"CH"}}},{"type":"BorderTopWidth","data":{"px":1}},{"type":"BorderRightWidth","data":{"px":1}},{"type":"BorderBottomWidth","data":{"px":1}},{"type":"BorderLeftWidth","data":{"px":1}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"FontFamily","data":["monospace"]}],"text":"This time, Mark, who had always been the center of attention in any social gathering, walked quietly, barely speaking as he settled into a chair. When asked, he said that he was fine, when he wasn't really fine.","meta":{"runs":[{"text":"This time, Mark, who had always been the center of attention in any social gathering, walked "},{"child":"line-clamp__block-ellipsis-027__1__0"},{"text":" quietly, barely speaking as he settled into a chair. When asked, he said that he was fine, when he wasn't really fine."}]}},{"id":"line-clamp__block-ellipsis-027__1__0-108","name":"line-clamp__block-ellipsis-027__1__0","properties":[{"type":"WhiteSpace","data":"NOWRAP"}],"slot":{"parent":"wpt__css-overflow__line-clamp__block-ellipsis-027__1-107"},"text":"into the room uncharacteristically","meta":{"sourceTag":"span"}}]}"#
    private let e031 = #"{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-overflow__line-clamp__block-ellipsis-031__0-116","name":"wpt__css-overflow__line-clamp__block-ellipsis-031__0","properties":[{"type":"LineClamp","data":{"type":"lines","count":2}},{"type":"Width","data":{"type":"length","original":{"v":63.1,"u":"CH"}}},{"type":"BorderTopWidth","data":{"px":1}},{"type":"BorderRightWidth","data":{"px":1}},{"type":"BorderBottomWidth","data":{"px":1}},{"type":"BorderLeftWidth","data":{"px":1}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"FontFamily","data":["monospace"]}],"text":"This time, Mark, who had always been the center of attention in any social gathering, uncharacteristically quietly, barely speaking as he settled into a chair. When asked, he said that he was fine, when he wasn't really fine.","meta":{"runs":[{"text":"This time, Mark, who had always been the center of attention in any social gathering, "},{"child":"line-clamp__block-ellipsis-031__0__0"},{"text":" uncharacteristically quietly, barely speaking as he settled into a chair. When asked, he said that he was fine, when he wasn't really fine."}]}},{"id":"line-clamp__block-ellipsis-031__0__0-117","name":"line-clamp__block-ellipsis-031__0__0","properties":[{"type":"WhiteSpace","data":"PRE"}],"slot":{"parent":"wpt__css-overflow__line-clamp__block-ellipsis-031__0-116"},"text":"walked into the room  ","meta":{"sourceTag":"span"}}]}"#

    private let cell: CGFloat = 8
    private lazy var mono: (String) -> CGFloat = { [cell] s in CGFloat(s.count) * cell }
    private let marker = GreedyLineBreaker.blockEllipsisMarker

    private func root(_ doc: String) throws -> IRComponent {
        try JSONDecoder().decode(IRDocument.self, from: Data(doc.utf8)).components[0]
    }

    /// The clamp the label of `c` gets (its own declaration, as at the call site).
    private func clamp(_ c: IRComponent) -> GreedyLineBreaker.Clamp? {
        let limit = LineClampExtractor.extract(from: c.properties)?.lines
        return GreedyLineBreaker.drawnClamp(limit: limit, properties: c.properties)
    }
    private let nb = "\u{00A0}"

    /// The lines the host draws: the fold of its pieces, then the clamp.
    private func lines(_ host: IRComponent, ch: CGFloat) throws -> [String] {
        let kids = host.children ?? []
        let folded = try XCTUnwrap(InlineRunFlow.fold(
            runs: host.meta?.runs, children: kids, totalChildCount: kids.count,
            containerProperties: host.properties, containerLang: host.meta?.lang))
        return GreedyLineBreaker.lines(text: folded.text, maxWidth: ch * cell, measure: mono, clamp: clamp(host))
    }

    /// 027: nothing of a nowrap piece stays when the marker has no room behind it.
    func testNothingOfANowrapPieceStaysWhenTheMarkerHasNoRoom() throws {
        let host = try XCTUnwrap(UnbrokenMembers.resolve(try root(e027)))
        let piece = try XCTUnwrap(host.children?.first)
        XCTAssertEqual(piece.text, "into" + nb + "the" + nb + "room" + nb + "uncharacteristically")
        XCTAssertTrue(piece.properties.isEmpty)
        let expected = ["This time, Mark, who had always been the center of attention in",
                        "any social gathering, walked" + marker]
        XCTAssertEqual(try lines(host, ch: 63.1), expected)
    }

    /// 031: a pre piece keeps its spaces in front of the marker.
    func testAPrePieceKeepsItsSpacesInFrontOfTheMarker() throws {
        let host = try XCTUnwrap(UnbrokenMembers.resolve(try root(e031)))
        let kept = "walked" + nb + "into" + nb + "the" + nb + "room" + nb + nb
        XCTAssertEqual(host.children?.first?.text, kept)
        let expected = ["This time, Mark, who had always been the center of attention in",
                        "any social gathering, " + kept + marker]
        XCTAssertEqual(try lines(host, ch: 63.1), expected)
    }

    func testTheEndsOfANowrapPieceStayBreakableAndAPrePieceKeepsAll() {
        XCTAssertEqual(UnbrokenMembers.unbroken("  a  b ", mode: "nowrap"), " a" + nb + "b ")
        XCTAssertEqual(UnbrokenMembers.unbroken("  a  b ", mode: "pre"), nb + nb + "a" + nb + nb + "b" + nb)
    }

    func testAHostWithoutSuchAPieceIsLeftAlone() throws {
        XCTAssertNil(UnbrokenMembers.resolve(try root(e012)))
        // Rewritten once: nothing is left to rewrite (the renderer would loop otherwise).
        let once = try XCTUnwrap(UnbrokenMembers.resolve(try root(e027)))
        XCTAssertNil(UnbrokenMembers.resolve(once))
    }

    /// 027 with a hyphenated word in its nowrap piece: the line could break
    /// after the hyphen once the declaration is gone, so the piece stays.
    func testAPieceThatCanBreakWithoutASpaceIsLeftAlone() throws {
        let doc = e027.replacingOccurrences(of: "uncharacteristically", with: "well-known")
        XCTAssertNil(UnbrokenMembers.resolve(try root(doc)))
    }

    /// The same table as in UnbrokenMembersTest.kt.
    func testTheCharactersALineMayBreakAtWithoutASpace() throws {
        let breaks: [UInt32] = [
            0x2D, 0xAD, 0x058A, 0x200B, 0x2010, 0x2012, 0x2013, 0x2014, 0x0E01, 0x0E81, 0x1000, 0x1780,
            0x1100, 0x3042, 0x4E2D, 0xAC00, 0xF900, 0xFF21, 0x17000, 0x1B000, 0x1F1E6, 0x1F600, 0x1F9D1, 0x1FAE0,
            0x20000, 0x30000,
        ]
        // U+2011 NON-BREAKING HYPHEN and the no-break space are no breaks; nor are
        // the letters beyond the basic plane: Gothic, mathematical bold A, Adlam.
        let none: [UInt32] = [0x20, 0x41, 0xA0, 0x2011, 0x2015, 0x05D0, 0x0DFF, 0x10330, 0x1D400, 0x1E900, 0x1FB00]
        for c in breaks {
            XCTAssertTrue(UnbrokenMembers.breaksWithoutSpace(try XCTUnwrap(Unicode.Scalar(c))), String(c, radix: 16))
        }
        for c in none {
            XCTAssertFalse(UnbrokenMembers.breaksWithoutSpace(try XCTUnwrap(Unicode.Scalar(c))), String(c, radix: 16))
        }
        // A piece with an emoji stays, one with mathematical letters is rewritten.
        let smile = e027.replacingOccurrences(of: "uncharacteristically", with: "smile \u{1F600}")
        XCTAssertNil(UnbrokenMembers.resolve(try root(smile)))
        let bold = e027.replacingOccurrences(of: "uncharacteristically", with: "bold \u{1D400}")
        XCTAssertNotNil(UnbrokenMembers.resolve(try root(bold)))
    }

    /// 015: a wbr in a pre line is nothing, and the text is one run again.
    func testAWbrInAPreLineIsNothingAndTheTextIsOneRunAgain() throws {
        let host = try XCTUnwrap(UnbrokenMembers.resolve(try root(e015)))
        XCTAssertNil(host.meta?.runs)
        XCTAssertNil(host.children)
        let text = try XCTUnwrap(host.text)
        // The two halves of the word are joined; the clamp sees the newlines of one text.
        XCTAssertTrue(text.contains("uncharacteristically quietly"))
        let drawn = ClampedRunLines.hard(text, clamp: try XCTUnwrap(clamp(host)), maxWidth: 63.1 * cell, measure: mono)
        let expected = ["This time, Mark, who had always been the center of attention in", marker]
        XCTAssertEqual(drawn, expected)
        // Rewritten once: nothing is left to rewrite.
        XCTAssertNil(UnbrokenMembers.resolve(host))
    }
}
