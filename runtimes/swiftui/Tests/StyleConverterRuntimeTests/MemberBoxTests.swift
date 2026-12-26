// Wave 59 (lane L3) — the box an inline member paints (MemberBox) and the
// browser's own declarations for phrase tags (PhraseMember). The documents are
// converter output: css-overflow/line-clamp/block-ellipsis-004 and -005, and a
// page of ordinary sentences with <code> and <mark>. Twin: MemberBoxTest.kt.
import SwiftUI
import XCTest
@testable import StyleConverterRuntime

final class MemberBoxTests: XCTestCase {

    private func host(_ doc: String) throws -> IRComponent {
        try JSONDecoder().decode(IRDocument.self, from: Data(doc.utf8)).components[0]
    }

    private func fold(_ h: IRComponent, extra: [IRProperty] = [],
                      children: [IRComponent]? = nil) throws -> InlineRunFlow.Folded {
        let kids = children ?? h.children ?? []
        return try XCTUnwrap(InlineRunFlow.fold(
            runs: h.meta?.runs, children: kids, totalChildCount: kids.count,
            containerProperties: h.properties + extra, containerLang: h.meta?.lang))
    }

    /// The letters a box stands around.
    private func inside(_ box: MemberBox, _ f: InlineRunFlow.Folded) -> String {
        String(Array(f.text)[box.start..<box.end])
    }

    func testABorderedWordHasABoxWithFourSides() throws {
        let f = try fold(host(blockEllipsis005))
        XCTAssertEqual(f.boxes.count, 1)
        let box = f.boxes[0]
        XCTAssertEqual(inside(box, f), "Line 3")
        // 24px bold Inter: 23 + 6 rows, and 2px of border above and below.
        XCTAssertEqual(box.heightPx(ascent: 23, descent: 6), 33)
        XCTAssertEqual(box.leadPx, 2)
        XCTAssertEqual(box.trailPx, 2)
    }

    func testAMemberWithABreakInsideIsOneBoxInTwoPieces() throws {
        let f = try fold(host(blockEllipsis004))
        let box = f.boxes[0]
        XCTAssertEqual(inside(box, f), "Line 3\nLine 4")
        let first = MemberBox.Fragment(left: 2, right: 80.4, baseline: 60, isFirst: true, isLast: false)
        let last = MemberBox.Fragment(left: 0, right: 81, baseline: 90, isFirst: false, isLast: true)
        // The left border stands before the first piece only, the right one behind the last.
        XCTAssertEqual(box.pieces([first, last], ascent: 23), [
            MemberBox.Piece(left: 0, top: 35, width: 80, cut: 0),
            MemberBox.Piece(left: 0, top: 65, width: 83, cut: 80),
        ])
    }

    func testCodeWithABorderFoldsIntoItsSentence() throws {
        let h = try host(code)
        let f = try fold(h)
        XCTAssertEqual(f.text, "Run npm install first, then npm test in the folder of the project.")
        XCTAssertEqual(f.boxes.map { inside($0, f) }, ["npm install", "npm test"])
        let box = f.boxes[0]
        XCTAssertEqual([box.leadPx, box.trailPx, box.padTopPx, box.padBottomPx], [6, 6, 2, 2])
        XCTAssertTrue(box.radius.hasAny)
        // The range itself paints no second background.
        XCTAssertTrue(f.spans.allSatisfy { $0.style.background == nil && $0.style.mono })
        // 13px in a 16px line, as Chrome computes it; none of a 24px line's size is taken away.
        XCTAssertEqual(f.spans[0].style.fontSizeEm, 13.0 / 16.0)
        let original: IRValue = .object(["type": .string("length"), "px": .double(24)])
        let size = IRProperty(type: "FontSize", data: .object(["px": .double(24), "original": original]))
        XCTAssertNil(try fold(h, extra: [size]).spans[0].style.fontSizeEm)
    }

    func testMarkBringsItsYellow() throws {
        let f = try fold(host(mark))
        XCTAssertEqual(f.boxes[0].background, Color(.sRGB, red: 1, green: 1, blue: 0, opacity: 1))
    }

    func testABackgroundAloneNeedsNoBox() throws {
        let h = try host(code)
        let kids = (h.children ?? []).map { kid in
            kid.with(properties: kid.properties.filter { $0.type == "BackgroundColor" }, children: nil)
        }
        let f = try fold(h, children: kids)
        XCTAssertTrue(f.boxes.isEmpty)
        XCTAssertTrue(f.spans.allSatisfy { $0.style.background != nil })
    }

    func testTheStripsCountInTheLine() throws {
        // Ten points a letter; the box of "bb" adds 6 before it and 4 behind it.
        let measurer = DecorationRunMeasurer(
            drawn: "a bb c", pieces: [], strips: [(at: 2, lead: 6, trail: 0), (at: 4, lead: 0, trail: 4)],
            base: { CGFloat($0.count) * 10 })
        XCTAssertEqual(measurer.x(0, 2), 26)
        XCTAssertEqual(measurer.advance(2, 4), 20)
        XCTAssertEqual(measurer.x(0, 4), 50)
        XCTAssertEqual(measurer.lineWidth(0, 6), 70)
    }

    func testCodeInAMediumLineTakesTheRegularFace() {
        for weight in [nil, 300, 400, 500] { XCTAssertTrue(PhraseMember.takesRegularFace(weight: weight)) }
        for weight in [600, 700, 900] { XCTAssertFalse(PhraseMember.takesRegularFace(weight: weight)) }
    }

    @MainActor
    private func width(_ text: Text) -> CGFloat {
        UIHostingController(rootView: text.fixedSize()).sizeThatFits(in: CGSize(width: 900, height: 900)).width
    }

    @MainActor
    func testAStripKeepsItsWidthInALetterSpacedLine() {
        // "Wide <span style="border:2px solid; padding:0 4px">box</span>" at `letter-spacing: 3px`.
        for spacing in [CGFloat(0), 3, -1] {
            let bare = width((Text("Wide ") + Text("box")).tracking(spacing))
            let spaced = width((Text("Wide ") + MemberSideSpace.text(6) + Text("box")).tracking(spacing))
            XCTAssertEqual(spaced - bare, 6, accuracy: 0.51, "letter-spacing \(spacing)")
        }
    }

    func testThePreBreakCountsTheStrips() throws {
        let f = try fold(host(code))
        let marks = try XCTUnwrap(FaceMarks(text: f.text, original: f.text, spans: f.spans))
        XCTAssertEqual(FaceMarks.unmark(marks.text), f.text)
        XCTAssertEqual(marks.pieces(marks.text).map(\.extra).reduce(0, +), 24)
    }

    func testThePreBreakMeasuresSpacesAndSignsOfCodeInItsOwnFace() throws {
        // Seen on fixtures/properties/typography/inline-code-and-mark: two spaces
        // in the paragraph's narrower face made a line fit that TextKit then broke.
        let f = try fold(host(code.replacingOccurrences(of: "npm test", with: "x.run(1) -v")))
        let marks = try XCTUnwrap(FaceMarks(text: f.text, original: f.text, spans: f.spans))
        let mono = marks.pieces(marks.text).filter { $0.face?.mono == true }.map(\.text).joined()
        XCTAssertEqual(mono, "npm installx.run(1) -v")
        // The fold still sees every place where a line may break.
        XCTAssertEqual(marks.text.filter { $0 == " " }.count, f.text.filter { $0 == " " }.count)
        XCTAssertTrue(marks.text.contains("-"))
    }

    private let blockEllipsis004 = ##"""
{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-overflow__line-clamp__block-ellipsis-004__0-061","name":"wpt__css-overflow__line-clamp__block-ellipsis-004__0","properties":[{"type":"LineClamp","data":{"type":"lines","count":3}},{"type":"Color","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0.5019607843137255},"original":"teal"}}],"text":"Line 1 Line 2","meta":{"runs":[{"text":"Line 1"},{"child":"line-clamp__block-ellipsis-004__0__0"},{"text":" Line 2"},{"child":"line-clamp__block-ellipsis-004__0__1"},{"text":" "},{"child":"line-clamp__block-ellipsis-004__0__2"}]}},{"id":"line-clamp__block-ellipsis-004__0__0-062","name":"line-clamp__block-ellipsis-004__0__0","properties":[{"type":"Width","data":{"type":"length","px":0}},{"type":"Height","data":{"type":"length","px":0}}],"slot":{"parent":"wpt__css-overflow__line-clamp__block-ellipsis-004__0-061"},"meta":{"sourceTag":"br","role":"line-break"}},{"id":"line-clamp__block-ellipsis-004__0__1-063","name":"line-clamp__block-ellipsis-004__0__1","properties":[{"type":"Width","data":{"type":"length","px":0}},{"type":"Height","data":{"type":"length","px":0}}],"slot":{"parent":"wpt__css-overflow__line-clamp__block-ellipsis-004__0-061"},"meta":{"sourceTag":"br","role":"line-break"}},{"id":"line-clamp__block-ellipsis-004__0__2-064","name":"line-clamp__block-ellipsis-004__0__2","properties":[{"type":"Color","data":{"srgb":{"r":0.5019607843137255,"g":0,"b":0.5019607843137255},"original":"purple"}},{"type":"FontWeight","data":{"weight":700,"original":"bold"}},{"type":"FontStyle","data":"italic"},{"type":"FontSize","data":{"original":{"type":"length","original":{"v":1.5,"u":"EM"}}}},{"type":"BorderTopWidth","data":{"px":2}},{"type":"BorderRightWidth","data":{"px":2}},{"type":"BorderBottomWidth","data":{"px":2}},{"type":"BorderLeftWidth","data":{"px":2}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":1},"original":"blue"}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":1},"original":"blue"}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":1},"original":"blue"}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":1},"original":"blue"}}],"slot":{"parent":"wpt__css-overflow__line-clamp__block-ellipsis-004__0-061"},"text":"Line 3 Line 4","meta":{"sourceTag":"span","runs":[{"text":"Line 3"},{"child":"line-clamp__block-ellipsis-004__0__2__0"},{"text":" Line 4"}]}},{"id":"line-clamp__block-ellipsis-004__0__2__0-065","name":"line-clamp__block-ellipsis-004__0__2__0","properties":[{"type":"Width","data":{"type":"length","px":0}},{"type":"Height","data":{"type":"length","px":0}}],"slot":{"parent":"line-clamp__block-ellipsis-004__0__2-064"},"meta":{"sourceTag":"br","role":"line-break"}}]}
"""##
    private let blockEllipsis005 = ##"""
{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-overflow__line-clamp__block-ellipsis-005__0-066","name":"wpt__css-overflow__line-clamp__block-ellipsis-005__0","properties":[{"type":"LineClamp","data":{"type":"lines","count":3}},{"type":"Color","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0.5019607843137255},"original":"teal"}}],"text":"Line 1 Line 2 Line 4","meta":{"runs":[{"text":"Line 1"},{"child":"line-clamp__block-ellipsis-005__0__0"},{"text":" Line 2"},{"child":"line-clamp__block-ellipsis-005__0__1"},{"text":" "},{"child":"line-clamp__block-ellipsis-005__0__2"},{"child":"line-clamp__block-ellipsis-005__0__3"},{"text":" Line 4"}]}},{"id":"line-clamp__block-ellipsis-005__0__0-067","name":"line-clamp__block-ellipsis-005__0__0","properties":[{"type":"Width","data":{"type":"length","px":0}},{"type":"Height","data":{"type":"length","px":0}}],"slot":{"parent":"wpt__css-overflow__line-clamp__block-ellipsis-005__0-066"},"meta":{"sourceTag":"br","role":"line-break"}},{"id":"line-clamp__block-ellipsis-005__0__1-068","name":"line-clamp__block-ellipsis-005__0__1","properties":[{"type":"Width","data":{"type":"length","px":0}},{"type":"Height","data":{"type":"length","px":0}}],"slot":{"parent":"wpt__css-overflow__line-clamp__block-ellipsis-005__0-066"},"meta":{"sourceTag":"br","role":"line-break"}},{"id":"line-clamp__block-ellipsis-005__0__2-069","name":"line-clamp__block-ellipsis-005__0__2","properties":[{"type":"Color","data":{"srgb":{"r":0.5019607843137255,"g":0,"b":0.5019607843137255},"original":"purple"}},{"type":"FontWeight","data":{"weight":700,"original":"bold"}},{"type":"FontStyle","data":"italic"},{"type":"FontSize","data":{"original":{"type":"length","original":{"v":1.5,"u":"EM"}}}},{"type":"BorderTopWidth","data":{"px":2}},{"type":"BorderRightWidth","data":{"px":2}},{"type":"BorderBottomWidth","data":{"px":2}},{"type":"BorderLeftWidth","data":{"px":2}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":1},"original":"blue"}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":1},"original":"blue"}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":1},"original":"blue"}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":1},"original":"blue"}}],"slot":{"parent":"wpt__css-overflow__line-clamp__block-ellipsis-005__0-066"},"text":"Line 3","meta":{"sourceTag":"span"}},{"id":"line-clamp__block-ellipsis-005__0__3-070","name":"line-clamp__block-ellipsis-005__0__3","properties":[{"type":"Width","data":{"type":"length","px":0}},{"type":"Height","data":{"type":"length","px":0}}],"slot":{"parent":"wpt__css-overflow__line-clamp__block-ellipsis-005__0-066"},"meta":{"sourceTag":"br","role":"line-break"}}]}
"""##
    private let code = ##"""
{"irVersion":2,"minReaderVersion":2,"components":[{"id":"inline-box-tags__0-018","name":"inline-box-tags__0","properties":[],"text":"Run first, then in the folder of the project.","meta":{"sourceTag":"p","role":"ws-after","runs":[{"text":"Run "},{"child":"inline-box-tags__0__0"},{"text":" first, then "},{"child":"inline-box-tags__0__1"},{"text":" in the folder of the project."}]}},{"id":"inline-box-tags__0__0-019","name":"inline-box-tags__0__0","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0.9333333333333333,"g":0.9333333333333333,"b":0.9333333333333333},"original":"#eee"}},{"type":"BorderTopWidth","data":{"px":1.0}},{"type":"BorderRightWidth","data":{"px":1.0}},{"type":"BorderBottomWidth","data":{"px":1.0}},{"type":"BorderLeftWidth","data":{"px":1.0}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0.7333333333333333,"g":0.7333333333333333,"b":0.7333333333333333},"original":"#bbb"}},{"type":"BorderRightColor","data":{"srgb":{"r":0.7333333333333333,"g":0.7333333333333333,"b":0.7333333333333333},"original":"#bbb"}},{"type":"BorderBottomColor","data":{"srgb":{"r":0.7333333333333333,"g":0.7333333333333333,"b":0.7333333333333333},"original":"#bbb"}},{"type":"BorderLeftColor","data":{"srgb":{"r":0.7333333333333333,"g":0.7333333333333333,"b":0.7333333333333333},"original":"#bbb"}},{"type":"PaddingTop","data":{"px":2.0}},{"type":"PaddingRight","data":{"px":5.0}},{"type":"PaddingBottom","data":{"px":2.0}},{"type":"PaddingLeft","data":{"px":5.0}},{"type":"BorderTopLeftRadius","data":{"px":4.0}},{"type":"BorderTopRightRadius","data":{"px":4.0}},{"type":"BorderBottomRightRadius","data":{"px":4.0}},{"type":"BorderBottomLeftRadius","data":{"px":4.0}}],"slot":{"parent":"inline-box-tags__0-018"},"text":"npm install","meta":{"sourceTag":"code","role":"ws-after"}},{"id":"inline-box-tags__0__1-020","name":"inline-box-tags__0__1","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0.9333333333333333,"g":0.9333333333333333,"b":0.9333333333333333},"original":"#eee"}},{"type":"BorderTopWidth","data":{"px":1.0}},{"type":"BorderRightWidth","data":{"px":1.0}},{"type":"BorderBottomWidth","data":{"px":1.0}},{"type":"BorderLeftWidth","data":{"px":1.0}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0.7333333333333333,"g":0.7333333333333333,"b":0.7333333333333333},"original":"#bbb"}},{"type":"BorderRightColor","data":{"srgb":{"r":0.7333333333333333,"g":0.7333333333333333,"b":0.7333333333333333},"original":"#bbb"}},{"type":"BorderBottomColor","data":{"srgb":{"r":0.7333333333333333,"g":0.7333333333333333,"b":0.7333333333333333},"original":"#bbb"}},{"type":"BorderLeftColor","data":{"srgb":{"r":0.7333333333333333,"g":0.7333333333333333,"b":0.7333333333333333},"original":"#bbb"}},{"type":"PaddingTop","data":{"px":2.0}},{"type":"PaddingRight","data":{"px":5.0}},{"type":"PaddingBottom","data":{"px":2.0}},{"type":"PaddingLeft","data":{"px":5.0}},{"type":"BorderTopLeftRadius","data":{"px":4.0}},{"type":"BorderTopRightRadius","data":{"px":4.0}},{"type":"BorderBottomRightRadius","data":{"px":4.0}},{"type":"BorderBottomLeftRadius","data":{"px":4.0}}],"slot":{"parent":"inline-box-tags__0-018"},"text":"npm test","meta":{"sourceTag":"code"}}]}
"""##
    private let mark = ##"""
{"irVersion":2,"minReaderVersion":2,"components":[{"id":"inline-box-tags__1-021","name":"inline-box-tags__1","properties":[],"text":"The of this sentence, and a of text.","meta":{"sourceTag":"p","role":"ws-after","runs":[{"text":"The "},{"child":"inline-box-tags__1__0"},{"text":" of this sentence, and a "},{"child":"inline-box-tags__1__1"},{"text":" of text."}]}},{"id":"inline-box-tags__1__0-022","name":"inline-box-tags__1__0","properties":[{"type":"PaddingTop","data":{"px":0.0}},{"type":"PaddingRight","data":{"px":4.0}},{"type":"PaddingBottom","data":{"px":0.0}},{"type":"PaddingLeft","data":{"px":4.0}},{"type":"BorderTopWidth","data":{"px":1.0}},{"type":"BorderRightWidth","data":{"px":1.0}},{"type":"BorderBottomWidth","data":{"px":1.0}},{"type":"BorderLeftWidth","data":{"px":1.0}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":1.0,"g":0.6470588235294118,"b":0.0},"original":"orange"}},{"type":"BorderRightColor","data":{"srgb":{"r":1.0,"g":0.6470588235294118,"b":0.0},"original":"orange"}},{"type":"BorderBottomColor","data":{"srgb":{"r":1.0,"g":0.6470588235294118,"b":0.0},"original":"orange"}},{"type":"BorderLeftColor","data":{"srgb":{"r":1.0,"g":0.6470588235294118,"b":0.0},"original":"orange"}}],"slot":{"parent":"inline-box-tags__1-021"},"text":"important words","meta":{"sourceTag":"mark","role":"ws-after"}},{"id":"inline-box-tags__1__1-023","name":"inline-box-tags__1__1","properties":[{"type":"PaddingTop","data":{"px":0.0}},{"type":"PaddingRight","data":{"px":4.0}},{"type":"PaddingBottom","data":{"px":0.0}},{"type":"PaddingLeft","data":{"px":4.0}},{"type":"BorderTopWidth","data":{"px":1.0}},{"type":"BorderRightWidth","data":{"px":1.0}},{"type":"BorderBottomWidth","data":{"px":1.0}},{"type":"BorderLeftWidth","data":{"px":1.0}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":1.0,"g":0.6470588235294118,"b":0.0},"original":"orange"}},{"type":"BorderRightColor","data":{"srgb":{"r":1.0,"g":0.6470588235294118,"b":0.0},"original":"orange"}},{"type":"BorderBottomColor","data":{"srgb":{"r":1.0,"g":0.6470588235294118,"b":0.0},"original":"orange"}},{"type":"BorderLeftColor","data":{"srgb":{"r":1.0,"g":0.6470588235294118,"b":0.0},"original":"orange"}}],"slot":{"parent":"inline-box-tags__1-021"},"text":"second mark that is long enough to need two lines","meta":{"sourceTag":"mark"}}]}
"""##
}
