//
//  UprightSpansTests.swift
//  Wave 59 (L5 U2) — `text-orientation: upright` spans in a line, on the first
//  box of each row of css-writing-modes/direction-upright-001
//  (tools/titan/runs/wave58-final, frame declarations left out).
//  Compose twin: UprightSpansTest.kt.
//

import SwiftUI
import XCTest
@testable import StyleConverterRuntime

final class UprightSpansTests: XCTestCase {

    private func box(_ wire: String) throws -> IRComponent {
        let doc = try JSONDecoder().decode(IRDocument.self, from: Data(
            #"{"irVersion":2,"minReaderVersion":2,"components":[\#(wire)]}"#.utf8))
        return try XCTUnwrap(doc.components.first)
    }

    private func turned(_ c: IRComponent, _ mode: String) -> IRComponent {
        let rest = c.properties.filter { $0.type != "WritingMode" }
        return c.withProperties(rest + [IRProperty(type: "WritingMode", data: .string(mode))])
    }

    func testAHorizontalAndASidewaysLineHoldTheirSpansAsText() throws {
        for mode in ["HORIZONTAL_TB", "SIDEWAYS_RL", "SIDEWAYS_LR"] {
            let line = try XCTUnwrap(UprightSpans.resolve(turned(try box(Self.first), mode), inherited: []))
            XCTAssertEqual(line.text, "\u{05D0} \u{05D1} \u{05D2} \u{05D3} \u{05D4} \u{05D5} \u{05D6}\n"
                + "\u{0661} \u{0662} \u{0663} \u{0664} \u{0665} \u{0666} \u{0667}")
            XCTAssertNil(line.children)
            XCTAssertNil(line.meta?.runs)
            // `right` is where an rtl line starts.
            XCTAssertEqual(line.properties.last { $0.type == "TextAlign" }?.data.stringValue, "START")
        }
        // A no-break space at the end of a line is no white space to drop.
        let held = turned(try box(Self.first), "HORIZONTAL_TB")
        let stiff = held.meta?.runs?.map { run in
            IRRun(text: run.text?.replacingOccurrences(of: "\u{05D0}", with: "\u{A0}\u{05D0}"), child: run.child)
        }
        let kept = UprightSpans.resolve(held.withContent(text: held.text, children: held.children, runs: stiff), inherited: [])
        XCTAssertEqual(kept?.text?.hasPrefix("\u{A0}\u{05D0}"), true)
        // A line break without a span: only the sideways line needs it as text.
        let whole = try box(Self.first)
        let breaks = (whole.children ?? []).filter { $0.meta?.sourceTag == "br" }
        let runs = whole.meta?.runs?.filter { $0.child == nil || $0.child == breaks.first?.name }
        let br = whole.withContent(text: whole.text, children: breaks, runs: runs)
        let side = UprightSpans.resolve(turned(br, "SIDEWAYS_RL"), inherited: [])
        XCTAssertEqual(side?.text?.components(separatedBy: "\n").count, 2)
        XCTAssertNil(UprightSpans.resolve(turned(br, "HORIZONTAL_TB"), inherited: []))
        // A `<bdo>` keeps the order of its letters: every line says so itself.
        let flat = turned(try box(Self.second), "HORIZONTAL_TB")
        let bdo = try XCTUnwrap(UprightSpans.resolve(flat, inherited: []))
        XCTAssertEqual(bdo.text, "\u{202D}\u{05D6} \u{05D2} \u{05D3} \u{05D4} \u{05D5} \u{05D1} \u{05D0}\u{202C}\n"
            + "\u{202D}\u{0667} \u{0663} \u{0664} \u{0665} \u{0666} \u{0662} \u{0661}\u{202C}")
        XCTAssertNil(bdo.children)
    }

    /// Every word as "text x y", the right column first and each from the top.
    private func words(_ box: IRComponent) throws -> [String] {
        let whole = UprightSpans.resolve(box, inherited: []) ?? box
        let line = try XCTUnwrap(VerticalBoxLine.rewrite(whole, effective: whole.properties))
        let atoms = try XCTUnwrap(VerticalBoxLine.plan(line))
        let texts = (line.children ?? []).prefix(atoms.count).map { $0.text ?? "" }
        // An upright span of three glyphs is 72 px long, a turned letter 12.
        let sizes = texts.map { CGSize(width: 20, height: $0.count > 1 ? 72 : 12) }
        let at = VerticalBoxLine.place(atoms, sizes: sizes, space: 5, limit: nil, rightToLeft: true)
        let placed = zip(texts, at.origins).sorted { ($1.1.x, $0.1.y) < ($0.1.x, $1.1.y) }
        return placed.map { "\($0.0) \(Int($0.1.x)) \(Int($0.1.y))" }
    }

    func testAVerticalRtlLineStartsAtTheBottomAndItsUprightSpansReadDown() throws {
        let first = try words(try box(Self.first))
        XCTAssertEqual(first, [
            "\u{05D6} 20 0", "\u{05D2} \u{05D3} 20 17", "\u{05D4} \u{05D5} 20 94", "\u{05D1} 20 171", "\u{05D0} 20 188",
            // Arabic digits stand like letters.
            "\u{0667} 0 0", "\u{0663} \u{0664} 0 17", "\u{0665} \u{0666} 0 94", "\u{0662} 0 171", "\u{0661} 0 188",
        ])
        // The override lets the letters of the second row read down as written.
        XCTAssertEqual(try words(try box(Self.second)), first)
    }

    func testTheOverrideOfAVerticalLineReachesTheLettersOfItsWords() throws {
        // The page has words of one letter; here the first has three and the last two.
        func longer(_ text: String?) -> String? {
            text?.replacingOccurrences(of: "\u{05D6}", with: "\u{05D6}\u{05D7}\u{05D8}")
                .replacingOccurrences(of: "\u{05D1} \u{05D0}", with: "ab \u{05D1}\u{AD}\u{05D1}\u{05D0}")
        }
        let whole = try box(Self.second)
        let bdo = try XCTUnwrap(whole.children?.first)
        let runs = bdo.meta?.runs?.map { IRRun(text: longer($0.text), child: $0.child) }
        let words = whole.withChildren([bdo.withContent(text: longer(bdo.text), children: bdo.children, runs: runs)])
        let line = try XCTUnwrap(UprightSpans.resolve(words, inherited: []))
        let effective = line.properties.filter { $0.type != "TextAlign" }
        let leaves = try XCTUnwrap(VerticalBoxLine.rewrite(line, effective: effective)?.children)
        // Its letters read down in the order they are written in; a soft hyphen
        // cuts a word in two, and each part says it for itself.
        XCTAssertEqual(leaves.prefix(7).map(\.text), [
            "\u{202D}\u{05D6}\u{05D7}\u{05D8}\u{202C}", "\u{05D2} \u{05D3}", "\u{05D4} \u{05D5}", "ab",
            "\u{05D1}", "\u{2010}", "\u{202D}\u{05D1}\u{05D0}\u{202C}",
        ])
        // An rtl override is not modelled in a vertical line: the box keeps its children.
        let right = [IRProperty(type: "Direction", data: .string("RTL"))]
        let rtl = words.withChildren([try XCTUnwrap(words.children?.first).withProperties(right)])
        XCTAssertNil(UprightSpans.resolve(rtl.withProperties(rtl.properties + right), inherited: []))
    }

    func testAnEndAlignedColumnStandsAtTheBottom() throws {
        let whole = try XCTUnwrap(UprightSpans.resolve(try box(Self.second), inherited: []))
        let line = try XCTUnwrap(VerticalBoxLine.rewrite(whole, effective: whole.properties))
        let atoms = try XCTUnwrap(VerticalBoxLine.plan(line))
        XCTAssertTrue(atoms.allSatisfy { $0.leftToRight == true })
        // The second line 20 px shorter than the first: it starts 20 px lower.
        let sizes = atoms.indices.map { CGSize(width: 20, height: $0 == 6 ? 52 : 72) }
        let at = VerticalBoxLine.place(atoms, sizes: sizes, space: 5, limit: nil, rightToLeft: true)
        XCTAssertEqual(at.origins[0].y, 0)
        XCTAssertEqual(at.origins[5].y, 20)
    }

    func testAnyOtherLineKeepsItsChildren() throws {
        let first = turned(try box(Self.first), "HORIZONTAL_TB")
        // A span that also says something the line cannot say for it.
        let red = first.withContent(text: first.text, children: first.children?.map {
            $0.withProperties($0.properties + [IRProperty(type: "Color", data: .string("red"))])
        }, runs: first.meta?.runs)
        XCTAssertNil(UprightSpans.resolve(red, inherited: []))
        XCTAssertFalse(UprightSpans.fillsBox(red, used: red.properties))
        let second = try box(Self.second)
        XCTAssertTrue(UprightSpans.fillsBox(second, used: second.properties))
    }

    private static let first = #"""
        {"id":"r__1-509","name":"r__1","properties":[{"type":"Float","data":"LEFT"},{"type":"TextAlign","data":"RIGHT"},{"type":"FontSize","data":{"px":20,"original":{"type":"length","px":20}}},{"type":"LineHeight","data":{"multiplier":1,"original":{"type":"number","value":1}}},{"type":"FontFamily","data":["sans-serif"]},{"type":"WritingMode","data":"VERTICAL_RL"},{"type":"Direction","data":"RTL"}],"text":"\u05d0 \u05d1 \u05d6 \u0661 \u0662 \u0667","meta":{"role":"ws-after","runs":[{"text":"\u05d0 \u05d1 "},{"child":"d__1__0"},{"text":" "},{"child":"d__1__1"},{"text":" \u05d6"},{"child":"d__1__2"},{"text":" \u0661 \u0662 "},{"child":"d__1__3"},{"text":" "},{"child":"d__1__4"},{"text":" \u0667"}]}},
        {"id":"d__1__0-510","name":"d__1__0","properties":[{"type":"TextOrientation","data":"UPRIGHT"}],"slot":{"parent":"r__1-509"},"text":"\u05d2 \u05d3","meta":{"sourceTag":"span","role":"ws-after"}},
        {"id":"d__1__1-511","name":"d__1__1","properties":[{"type":"TextOrientation","data":"UPRIGHT"}],"slot":{"parent":"r__1-509"},"text":"\u05d4 \u05d5","meta":{"sourceTag":"span","role":"ws-after"}},
        {"id":"d__1__2-512","name":"d__1__2","properties":[{"type":"Width","data":{"type":"length","px":0}},{"type":"Height","data":{"type":"length","px":0}}],"slot":{"parent":"r__1-509"},"meta":{"sourceTag":"br","role":"line-break"}},
        {"id":"d__1__3-513","name":"d__1__3","properties":[{"type":"TextOrientation","data":"UPRIGHT"}],"slot":{"parent":"r__1-509"},"text":"\u0663 \u0664","meta":{"sourceTag":"span","role":"ws-after"}},
        {"id":"d__1__4-514","name":"d__1__4","properties":[{"type":"TextOrientation","data":"UPRIGHT"}],"slot":{"parent":"r__1-509"},"text":"\u0665 \u0666","meta":{"sourceTag":"span"}}
        """#
    private static let second = #"""
        {"id":"r__7-540","name":"r__7","properties":[{"type":"Float","data":"LEFT"},{"type":"TextAlign","data":"RIGHT"},{"type":"FontSize","data":{"px":20,"original":{"type":"length","px":20}}},{"type":"LineHeight","data":{"multiplier":1,"original":{"type":"number","value":1}}},{"type":"FontFamily","data":["sans-serif"]},{"type":"WritingMode","data":"VERTICAL_RL"}],"meta":{"role":"ws-after"}},
        {"id":"d__7__0-541","name":"d__7__0","properties":[{"type":"Direction","data":"LTR"}],"slot":{"parent":"r__7-540"},"text":"\u05d6 \u05d1 \u05d0 \u0667 \u0662 \u0661","meta":{"sourceTag":"bdo","runs":[{"text":"\u05d6 "},{"child":"d__7__0__0"},{"text":" "},{"child":"d__7__0__1"},{"text":" \u05d1 \u05d0"},{"child":"d__7__0__2"},{"text":" \u0667 "},{"child":"d__7__0__3"},{"text":" "},{"child":"d__7__0__4"},{"text":" \u0662 \u0661"}]}},
        {"id":"d__7__0__0-542","name":"d__7__0__0","properties":[{"type":"TextOrientation","data":"UPRIGHT"}],"slot":{"parent":"d__7__0-541"},"text":"\u05d2 \u05d3","meta":{"sourceTag":"span","role":"ws-after"}},
        {"id":"d__7__0__1-543","name":"d__7__0__1","properties":[{"type":"TextOrientation","data":"UPRIGHT"}],"slot":{"parent":"d__7__0-541"},"text":"\u05d4 \u05d5","meta":{"sourceTag":"span","role":"ws-after"}},
        {"id":"d__7__0__2-544","name":"d__7__0__2","properties":[{"type":"Width","data":{"type":"length","px":0}},{"type":"Height","data":{"type":"length","px":0}}],"slot":{"parent":"d__7__0-541"},"meta":{"sourceTag":"br","role":"line-break"}},
        {"id":"d__7__0__3-545","name":"d__7__0__3","properties":[{"type":"TextOrientation","data":"UPRIGHT"}],"slot":{"parent":"d__7__0-541"},"text":"\u0663 \u0664","meta":{"sourceTag":"span","role":"ws-after"}},
        {"id":"d__7__0__4-546","name":"d__7__0__4","properties":[{"type":"TextOrientation","data":"UPRIGHT"}],"slot":{"parent":"d__7__0-541"},"text":"\u0665 \u0666","meta":{"sourceTag":"span"}}
        """#
}
