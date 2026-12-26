import XCTest
import SwiftUI
@testable import StyleConverterRuntime

/// Wave 47, lane Z6 — the STYLED-SPAN RING's pure pins
/// (StyleEngine/typography/inline/InlineSpanRing.swift): admission
/// (which member styling may ride the fold, which refuses with the
/// property named) and the range alignment through the label's string
/// surgery (soft-hyphen strip + the greedy pre-break's newline / space /
/// hyphen ops). Wire shapes below are the exact payloads wave46-final's
/// victims carry (block-ellipsis-004's span, inset-014's u), plus one
/// synthetic per admission rule. Byte-parallel with the Compose twin's
/// InlineSpanRingTest.kt.
final class InlineSpanRingTests: XCTestCase {

    // MARK: - Wire helpers

    /// The IR sRGB color leaf ({"srgb":{r,g,b[,a]}}).
    private func srgb(_ r: Double, _ g: Double, _ b: Double, _ a: Double? = nil) -> IRValue {
        var o: [String: IRValue] = ["r": .double(r), "g": .double(g), "b": .double(b)]
        if let a { o["a"] = .double(a) }
        return .object(["srgb": .object(o)])
    }

    private func admitted(_ admission: InlineSpanRing.Admission,
                          file: StaticString = #filePath, line: UInt = #line)
        -> (InlineSpanRing.Style, [String])? {
        guard case .admitted(let style, let losses) = admission else {
            XCTFail("expected admission, got \(admission)", file: file, line: line)
            return nil
        }
        return (style, losses)
    }

    private func refusal(_ admission: InlineSpanRing.Admission) -> String? {
        guard case .refused(let reason) = admission else { return nil }
        return reason
    }

    // MARK: - Admission

    func testColorWeightStyleAndEmSizeRideAsOneAttribution() {
        // block-ellipsis-004's span payload, verbatim shapes.
        let admission = InlineSpanRing.admit(
            tag: "span",
            properties: [
                IRProperty(type: "Color", data: srgb(0.5019607843137255, 0, 0.5019607843137255)),
                IRProperty(type: "FontWeight",
                           data: .object(["weight": .int(700), "original": .string("bold")])),
                IRProperty(type: "FontStyle", data: .string("italic")),
                IRProperty(type: "FontSize",
                           data: .object(["original": .object([
                               "type": .string("length"),
                               "original": .object(["v": .double(1.5), "u": .string("EM")]),
                           ])])),
            ],
            hostProperties: [])
        guard let (style, losses) = admitted(admission) else { return }
        XCTAssertEqual(style.fontWeight, 700)
        XCTAssertTrue(style.italic)
        XCTAssertEqual(style.fontSizeEm, 1.5)
        XCTAssertNil(style.fontSizePx)
        XCTAssertEqual(style.ink?.r ?? 0, 0.50196, accuracy: 1e-4)
        // No border longhands → nothing lost, nothing to log.
        XCTAssertTrue(losses.isEmpty)
    }

    func testFontSizeShapesPxPercentageKeywordAndUnresolvable() {
        // A DynamicValueResolver-resolved px wire.
        let px = InlineSpanRing.admit(
            tag: "span",
            properties: [IRProperty(type: "FontSize", data: .object(["px": .double(24)]))],
            hostProperties: [])
        XCTAssertEqual(admitted(px)?.0.fontSizePx, 24)
        // css-fonts-4 §2.5 percentage — a parent-relative factor.
        let pct = InlineSpanRing.admit(
            tag: "span",
            properties: [IRProperty(type: "FontSize",
                                    data: .object(["original": .object([
                                        "type": .string("percentage"),
                                        "value": .double(120)])]))],
            hostProperties: [])
        XCTAssertEqual(admitted(pct)?.0.fontSizeEm ?? 0, 1.2, accuracy: 1e-6)
        // The absolute keyword ladder (x-large = 24px — the shared table).
        let kw = InlineSpanRing.admit(
            tag: "span",
            properties: [IRProperty(type: "FontSize",
                                    data: .object(["original": .object([
                                        "type": .string("absolute"),
                                        "keyword": .string("x-large")])]))],
            hostProperties: [])
        XCTAssertEqual(admitted(kw)?.0.fontSizePx, 24)
        // An unresolvable unit (vw has no static base here) refuses.
        let vw = InlineSpanRing.admit(
            tag: "span",
            properties: [IRProperty(type: "FontSize",
                                    data: .object(["original": .object([
                                        "type": .string("length"),
                                        "original": .object(["v": .double(5), "u": .string("VW")])])]))],
            hostProperties: [])
        XCTAssertEqual(refusal(vw), "member-prop:FontSize-unresolved")
    }

    func testUTagSeedsUnderlineDecorationListAddsLineThroughOverlineRefuses() {
        // HTML rendering §15.3.3: `u { text-decoration: underline }`.
        let u = InlineSpanRing.admit(tag: "u", properties: [], hostProperties: [])
        XCTAssertEqual(admitted(u)?.0.underline, true)
        // A wire list adds line-through (css-text-decor-3 §2.1 ||),
        // in the wire's SHOUTY underscore spelling.
        let strike = InlineSpanRing.admit(
            tag: "span",
            properties: [IRProperty(type: "TextDecorationLine",
                                    data: .array([.string("LINE_THROUGH")]))],
            hostProperties: [])
        XCTAssertEqual(admitted(strike)?.0.lineThrough, true)
        // Wave 57 (L3): the paragraph paints it, so no span API is needed.
        let over = InlineSpanRing.admit(
            tag: "span",
            properties: [IRProperty(type: "TextDecorationLine",
                                    data: .array([.string("overline")]))],
            hostProperties: [])
        XCTAssertNotNil(admitted(over))
    }

    func testALineOfAnyColourStyleThicknessAndOffsetRides() {
        // inset-014's shape: decoration black over host-inherited black —
        // equal, so the segment-colored underline is exact.
        let equal = InlineSpanRing.admit(
            tag: "u",
            properties: [IRProperty(type: "TextDecorationColor", data: srgb(0, 0, 0))],
            hostProperties: [IRProperty(type: "Color", data: srgb(0, 0, 0))])
        XCTAssertNotNil(admitted(equal))
        // inset-011's shape: blue 20 px below black text. Until wave 57 the
        // segment's own underline drew the line, so this refused.
        let diverging = InlineSpanRing.admit(
            tag: "u",
            properties: [
                IRProperty(type: "TextDecorationColor", data: srgb(0, 0, 1)),
                IRProperty(type: "TextUnderlineOffset", data: .object(["px": .double(20)])),
                IRProperty(type: "TextDecorationStyle", data: .string("WAVY")),
                IRProperty(type: "TextDecorationThickness", data: .object(["px": .double(3)])),
            ],
            hostProperties: [IRProperty(type: "Color", data: srgb(0, 0, 0))])
        XCTAssertNotNil(admitted(diverging))
        // A colour the wire could not resolve still refuses by name.
        let unknown = InlineSpanRing.admit(
            tag: "u",
            properties: [IRProperty(type: "TextDecorationColor", data: .object(["original": .string("LinkText")]))],
            hostProperties: [])
        XCTAssertEqual(refusal(unknown), "member-prop:TextDecorationColor-unresolved")
    }

    func testBordersAreAStatedLossStylelessBordersInertUnknownPropsRefuse() {
        // 004's 2px solid blue box: admitted, but REPORTED as a loss so
        // the seam logs the dropped ink (repo no-silent-fallthrough).
        let bordered = InlineSpanRing.admit(
            tag: "span",
            properties: [
                IRProperty(type: "BorderTopStyle", data: .string("SOLID")),
                IRProperty(type: "BorderTopWidth", data: .object(["px": .double(2)])),
                IRProperty(type: "BorderTopColor", data: srgb(0, 0, 1)),
            ],
            hostProperties: [])
        let losses = admitted(bordered)?.1 ?? []
        XCTAssertEqual(losses.count, 1)
        XCTAssertTrue(losses[0].hasPrefix("border-box-ink("))
        // Width without a style paints nothing (css-backgrounds-3 §3.2):
        // no loss to report.
        let styleless = InlineSpanRing.admit(
            tag: "span",
            properties: [
                IRProperty(type: "BorderTopWidth", data: .object(["px": .double(2)])),
                IRProperty(type: "BorderTopColor", data: srgb(0, 0, 1)),
            ],
            hostProperties: [])
        XCTAssertEqual(admitted(styleless)?.1.isEmpty, true)
        // Anything outside the ring refuses with the type named — a
        // GLYPH-BEARING member's `white-space` is still the wall it was
        // (the glyphless arm below is the one exception, wave 52).
        let ws = InlineSpanRing.admit(
            tag: "span",
            properties: [IRProperty(type: "WhiteSpace", data: .string("PRE_WRAP"))],
            hostProperties: [])
        XCTAssertEqual(refusal(ws), "member-prop:WhiteSpace")
    }

    // MARK: - Wave 52 (lane L9): the HANGING-WHITESPACE ring (Compose wave 50 ported)
    //
    // MUTATION PROOF (executed 2026-10-05, lane L9, Catalyst, mutate.py —
    // tools/titan/results/wave52-inline-run-wall/mutations-swift.result
    // .json): S2 — the WhiteSpace arm's `guard glyphless` turned into
    // `guard false` (the arm answering as wave 51 did): the first case
    // below, the collapsing-keyword case and InlineRunFlowTests' 032 wire
    // fold fail; S3 — the parameter defaulted TRUE: the default-relying
    // glyph-member pin in testBordersAreAStatedLossStylelessBordersInert…
    // (`member-prop:WhiteSpace` asserted, an admission returned) fails;
    // S4 — InlineRunFlow's glyphless predicate forced false: the 032 wire
    // fold fails. Restored byte-exact (sha256-verified).

    func testGlyphlessPreWrapMemberAdmitsItsPreservedSpacesAndBand() {
        // block-ellipsis-032's `<span class=hangs>` payload, verbatim
        // shapes: `white-space: pre-wrap` + `background-color: red` over
        // eight U+0020. Glyph-less, so the keyword only governs how that
        // white space is processed (css-text-3 §3 preserves it) and the
        // band is a solid rect over the advance (css-backgrounds-3 §2.1).
        let props = [
            IRProperty(type: "WhiteSpace", data: .string("PRE_WRAP")),
            IRProperty(type: "BackgroundColor", data: srgb(1, 0, 0)),
        ]
        guard let (style, losses) = admitted(InlineSpanRing.admit(
            tag: "span", properties: props, hostProperties: [], glyphless: true)) else { return }
        XCTAssertEqual(style.background, InlineSpanRing.Ink(r: 1, g: 0, b: 0, a: 1))
        // The band member paints no glyphs, so it contributes no ink
        // attribution beyond the background — and no stated loss.
        XCTAssertNil(style.ink)
        XCTAssertFalse(style.isPlain)
        XCTAssertTrue(losses.isEmpty)
        // Every preserving keyword rides the same way (§3: pre, pre-wrap,
        // break-spaces PRESERVE the space run; pre-line collapses it — see
        // the collapsing pin below).
        for kw in ["PRE", "BREAK_SPACES", "pre-wrap"] {
            let one = InlineSpanRing.admit(
                tag: "span",
                properties: [IRProperty(type: "WhiteSpace", data: .string(kw))],
                hostProperties: [], glyphless: true)
            XCTAssertNotNil(admitted(one), kw)
        }
    }

    func testGlyphBearingMemberStillRefusesWhiteSpace() {
        // `white-space` rides only on a glyph-less member: a paragraph lays
        // out under ONE white-space mode. Its background rides since waves
        // 56 / 57 (BlockCaretBandTests, LinkBackgroundTests).
        let ws = InlineSpanRing.admit(
            tag: "span",
            properties: [IRProperty(type: "WhiteSpace", data: .string("PRE_WRAP"))],
            hostProperties: [], glyphless: false)
        XCTAssertEqual(refusal(ws), "member-prop:WhiteSpace")
    }

    func testCollapsingWhiteSpaceKeywordRefusesEvenWhenGlyphless() {
        // `normal` / `nowrap` / `pre-line` collapse a space run to ONE
        // space (css-text-3 §4.1.1 — `pre-line` keeps segment breaks only);
        // the fold appends the member's text verbatim, so admitting them
        // would paint a run CSS collapses away. Twin of InlineRunFoldTest.kt's
        // `a collapsing white-space keyword refuses even on a glyph-less
        // member`. MUTATION PROOF (executed 2026-10-05, lane L9 fix pass,
        // mutations-s3-swift.result.json): with "pre-line" put back into
        // the preserving arm this test fails on PRE_LINE; restored
        // byte-exact (sha256-verified).
        for kw in ["NORMAL", "NOWRAP", "PRE_LINE"] {
            let a = InlineSpanRing.admit(
                tag: "span",
                properties: [IRProperty(type: "WhiteSpace", data: .string(kw))],
                hostProperties: [], glyphless: true)
            XCTAssertEqual(refusal(a), "member-prop:WhiteSpace-collapsing", kw)
        }
    }

    // MARK: - Wave 52 (lane L9): `hanging-punctuation` is an inert member prop
    //
    // MUTATION PROOF (executed 2026-10-05, lane L9, Catalyst, mutate.py S1
    // — mutations-swift.result.json): with the `case "HangingPunctuation":`
    // arm removed, this pin and InlineRunFlowTests' hanging-punctuation-
    // inline-001 wire fold fail (`member-prop:HangingPunctuation` returned
    // / the fold refused). Restored byte-exact (sha256-verified).

    func testHangingPunctuationIsAdmittedInertWithItsKeywordsNamed() {
        // hanging-punctuation-inline-001's `<span>` payload, verbatim shape
        // (`HangingPunctuation=["LAST"]`). css-text-3 §8.3: a line-end
        // behaviour of the glyph, unimplemented on iOS (parse-only), so the
        // member folds PLAIN and the un-hung punctuation is a STATED loss
        // the seam's breadcrumb names.
        let last = InlineSpanRing.admit(
            tag: "span",
            properties: [IRProperty(type: "HangingPunctuation", data: .array([.string("LAST")]))],
            hostProperties: [])
        guard let (style, losses) = admitted(last) else { return }
        XCTAssertTrue(style.isPlain)
        XCTAssertEqual(losses, ["hanging-punctuation(last)"])
        // Multi-keyword and bare-keyword wires name every keyword.
        let both = InlineSpanRing.admit(
            tag: "span",
            properties: [IRProperty(type: "HangingPunctuation",
                                    data: .array([.string("FIRST"), .string("ALLOW_END")]))],
            hostProperties: [])
        XCTAssertEqual(admitted(both)?.1, ["hanging-punctuation(first,allow_end)"])
        let none = InlineSpanRing.admit(
            tag: "span",
            properties: [IRProperty(type: "HangingPunctuation", data: .string("none"))],
            hostProperties: [])
        XCTAssertEqual(admitted(none)?.1, ["hanging-punctuation(none)"])
    }

    // MARK: - Wave 48 (lane W4): the UA-styled tag rings

    func testSupAndSubSeedSmallerAndTheirVerticalShifts() {
        // HTML rendering §15.3.4: `sub, sup { font-size: smaller }` plus
        // the super/sub vertical-align keywords (VerticalShift's banner
        // derives Blink's px rule; parent = the paragraph for a direct
        // member, factor 1).
        guard let (sup, _) = admitted(InlineSpanRing.admit(tag: "sup", properties: [],
                                                           hostProperties: [])) else { return }
        XCTAssertEqual(Double(sup.fontSizeEm ?? 0), 1.0 / 1.2, accuracy: 1e-6)
        XCTAssertEqual(sup.shift, InlineSpanRing.VerticalShift(up: true, parentPx: nil, parentEm: 1))
        XCTAssertFalse(sup.isPlain)
        guard let (sub, _) = admitted(InlineSpanRing.admit(tag: "sub", properties: [],
                                                           hostProperties: [])) else { return }
        XCTAssertEqual(sub.shift, InlineSpanRing.VerticalShift(up: false, parentPx: nil, parentEm: 1))
    }

    func testDeclaredFontSizeBeatsTheSupSmallerSeed() {
        // css-cascade-4 §6.1 origin order: the author's 24px wins over
        // the UA `smaller`; the shift itself still rides.
        guard let (sized, _) = admitted(InlineSpanRing.admit(
            tag: "sup",
            properties: [IRProperty(type: "FontSize",
                                    data: .object(["px": .int(24)]))],
            hostProperties: [])) else { return }
        XCTAssertEqual(sized.fontSizePx, 24)
        XCTAssertNil(sized.fontSizeEm)
        XCTAssertEqual(sized.shift?.up, true)
    }

    func testItalicFamilySeedsTheUASlantAndDeclaredNormalResetsIt() {
        // §15.3.4: `cite, dfn, em, i, var { font-style: italic }`.
        for tag in ["i", "em", "cite", "var", "dfn"] {
            guard let (ua, _) = admitted(InlineSpanRing.admit(tag: tag, properties: [],
                                                              hostProperties: [])) else { return }
            XCTAssertTrue(ua.italic, "\(tag) must seed italic")
        }
        // An author `font-style: normal` beats the UA rule (§6.1) — the
        // member then folds as PLAIN text, exactly like a bare span.
        guard let (reset, _) = admitted(InlineSpanRing.admit(
            tag: "i",
            properties: [IRProperty(type: "FontStyle", data: .string("normal"))],
            hostProperties: [])) else { return }
        XCTAssertTrue(reset.isPlain)
    }

    /// Wave 59 (L9): `strong, b { font-weight: bolder }` (§15.3.4), counted from the host (css-fonts-4 §2.2.1).
    /// It used to refuse the sentence, which then stacked its words. Twin: InlineSpanRingTest.
    func testBoldFamilyCountsFromTheWeightOfTheHost() {
        let light = IRProperty(type: "FontWeight", data: .object(["weight": .double(300)]))
        let heading = IRProperty(type: "FontWeight", data: .object(["weight": .double(700)]))
        // As the fold asks: with what the browser's sheet declares for the tag.
        func ring(_ tag: String, _ own: [IRProperty], _ host: [IRProperty]) -> InlineSpanRing.Admission {
            InlineSpanRing.admit(tag: tag, properties: PhraseMember.declared(tag, own: own, host: host),
                                 hostProperties: host)
        }
        for tag in ["b", "strong"] {
            guard let (plain, _) = admitted(ring(tag, [], [])),
                  let (inLight, _) = admitted(ring(tag, [], [light])),
                  let (inHeading, _) = admitted(ring(tag, [], [heading])),
                  let (own, _) = admitted(ring(tag, [light], []))
            else { return }
            XCTAssertEqual(plain.fontWeight, 700)
            XCTAssertEqual(inLight.fontWeight, 400)
            XCTAssertEqual(inHeading.fontWeight, 900)
            // The page's own declaration beats the browser's sheet.
            XCTAssertEqual(own.fontWeight, 300)
        }
    }

    func testComposeNestedInheritsSlantAndRebasesTheShiftParent() {
        guard let (outer, _) = admitted(InlineSpanRing.admit(tag: "i", properties: [],
                                                             hostProperties: [])),
              let (nested, _) = admitted(InlineSpanRing.admit(tag: "sup", properties: [],
                                                              hostProperties: [])) else { return }
        // Size-less outer: the sup keeps paragraph-relative smaller and
        // its shift parent stays the paragraph (factor 1).
        let composed = InlineSpanRing.composeNested(outer: outer, nested: nested)
        XCTAssertEqual(composed?.italic, true)
        XCTAssertEqual(Double(composed?.fontSizeEm ?? 0), 1.0 / 1.2, accuracy: 1e-6)
        XCTAssertEqual(composed?.shift, InlineSpanRing.VerticalShift(up: true, parentPx: nil, parentEm: 1))
        // A 1.5em outer: factors multiply (css-values-4 §6.1.1 — the
        // sup's parent is the i) and the shift parent rebases to 1.5.
        var bigOuter = outer
        bigOuter.fontSizeEm = 1.5
        let rebased = InlineSpanRing.composeNested(outer: bigOuter, nested: nested)
        XCTAssertEqual(Double(rebased?.fontSizeEm ?? 0), 1.5 / 1.2, accuracy: 1e-5)
        XCTAssertEqual(rebased?.shift, InlineSpanRing.VerticalShift(up: true, parentPx: nil, parentEm: 1.5))
        // A px outer: the nested factor resolves absolute.
        var pxOuter = outer
        pxOuter.fontSizePx = 30
        let absolute = InlineSpanRing.composeNested(outer: pxOuter, nested: nested)
        XCTAssertEqual(Double(absolute?.fontSizePx ?? 0), 25, accuracy: 1e-4)
        XCTAssertEqual(absolute?.shift, InlineSpanRing.VerticalShift(up: true, parentPx: 30, parentEm: 1))
    }

    func testComposeNestedPropagatesDecorationsAndRefusesCompoundShift() {
        // css-text-decor-3 §2.1: an outer underline paints over the
        // nested descendant — the composed piece keeps it.
        guard let (outerU, _) = admitted(InlineSpanRing.admit(tag: "u", properties: [],
                                                              hostProperties: [])),
              let (nestedSup, _) = admitted(InlineSpanRing.admit(tag: "sup", properties: [],
                                                                 hostProperties: [])),
              let (outerSub, _) = admitted(InlineSpanRing.admit(tag: "sub", properties: [],
                                                                hostProperties: [])) else { return }
        XCTAssertEqual(InlineSpanRing.composeNested(outer: outerU, nested: nestedSup)?.underline, true)
        // sup-in-sub (offsets ADD box-by-box) has no flat expression —
        // the named wall answers nil and the fold bails.
        XCTAssertNil(InlineSpanRing.composeNested(outer: outerSub, nested: nestedSup))
    }

    // MARK: - Wave 48 (fix lane F5): the sup/sub PIXEL rule, pinned

    // S5 must-fix 4: the parent/3+1 / −(parent/5+1) resolution had ZERO
    // coverage (mutating /3+1 → /3 passed all 4644 native tests). These
    // rows pin InlineSpanRing.shiftPx — the ONE iOS resolution site,
    // feeding PlaceholderLabel's Text.baselineOffset directly — and the
    // SAME rows are pinned on the Compose twin (InlineSpanRingTest), so
    // the two seams cannot drift apart silently again.

    func testShiftPxSuperRowsPinBlinkParentOverThreePlusOne() {
        // Direct sup members (parent = the paragraph, factor 1) — the
        // S5 probe's exact paragraph sizes and expected px
        // (16/3+1, 32/3+1, 48/3+1, 96/3+1).
        guard let (sup, _) = admitted(InlineSpanRing.admit(tag: "sup", properties: [],
                                                           hostProperties: [])),
              let shift = sup.shift else { return XCTFail("sup must carry a shift") }
        XCTAssertEqual(InlineSpanRing.shiftPx(shift, paragraphFontSizePx: 16), 6.3333, accuracy: 1e-3)
        XCTAssertEqual(InlineSpanRing.shiftPx(shift, paragraphFontSizePx: 32), 11.6667, accuracy: 1e-3)
        XCTAssertEqual(InlineSpanRing.shiftPx(shift, paragraphFontSizePx: 48), 17.0, accuracy: 1e-3)
        XCTAssertEqual(InlineSpanRing.shiftPx(shift, paragraphFontSizePx: 96), 33.0, accuracy: 1e-3)
    }

    func testShiftPxSubRowsPinMinusParentOverFivePlusOne() {
        // Direct sub members — lowering is NEGATIVE points
        // (−(16/5+1), −(32/5+1), −(96/5+1)).
        guard let (sub, _) = admitted(InlineSpanRing.admit(tag: "sub", properties: [],
                                                           hostProperties: [])),
              let shift = sub.shift else { return XCTFail("sub must carry a shift") }
        XCTAssertEqual(InlineSpanRing.shiftPx(shift, paragraphFontSizePx: 16), -4.2, accuracy: 1e-3)
        XCTAssertEqual(InlineSpanRing.shiftPx(shift, paragraphFontSizePx: 32), -7.4, accuracy: 1e-3)
        XCTAssertEqual(InlineSpanRing.shiftPx(shift, paragraphFontSizePx: 96), -20.2, accuracy: 1e-3)
    }

    func testShiftPxNestedSupUnderThirtyPxOuterResolvesOffTheOuterSize() {
        // composeNested rewrites the shift parent to the outer's px
        // encoding (subelements-002's `<i>…<sup>…` shape with a sized
        // outer): parent 30 → 30/3+1 = 11, regardless of the paragraph.
        guard let (outer, _) = admitted(InlineSpanRing.admit(tag: "i", properties: [],
                                                             hostProperties: [])),
              let (nested, _) = admitted(InlineSpanRing.admit(tag: "sup", properties: [],
                                                              hostProperties: [])) else { return }
        var pxOuter = outer
        pxOuter.fontSizePx = 30
        guard let shift = InlineSpanRing.composeNested(outer: pxOuter, nested: nested)?.shift
        else { return XCTFail("composed sup must carry a shift") }
        XCTAssertEqual(InlineSpanRing.shiftPx(shift, paragraphFontSizePx: 16), 11.0, accuracy: 1e-3)
        // The paragraph size is irrelevant once the parent is absolute.
        XCTAssertEqual(InlineSpanRing.shiftPx(shift, paragraphFontSizePx: 96), 11.0, accuracy: 1e-3)
    }

    // MARK: - Alignment

    func testAlignmentIdentityWhenNoSurgeryRan() {
        let map = InlineSpanRing.alignment(original: "Line 1\nLine 2",
                                           transformed: "Line 1\nLine 2")
        XCTAssertEqual(map?[0], 0)
        XCTAssertEqual(map?[7], 7)
        XCTAssertEqual(map?[13], 13)
    }

    func testAlignmentSpaceToNewlineReplacementKeepsRangesExact() {
        // The greedy pre-break rewrites the break space as '\n'.
        let map = InlineSpanRing.alignment(original: "aaa bbb", transformed: "aaa\nbbb")
        XCTAssertEqual(map?[4], 4)
        XCTAssertEqual(map?[7], 7)
    }

    func testAlignmentSoftHyphenDeletionShiftsRangesLeft() {
        // SoftHyphenPolicy (`hyphens: none`) deletes the U+00AD.
        let map = InlineSpanRing.alignment(original: "ab\u{00AD}cd", transformed: "abcd")
        XCTAssertEqual(map?[3], 2)
        XCTAssertEqual(map?[5], 4)
    }

    func testAlignmentHyphenInsertionAndSpaceCollapseBothAlign() {
        // A taken soft-hyphen break: shy deleted, U+2010 + '\n' inserted.
        let hyphen = InlineSpanRing.alignment(original: "high\u{00AD}way",
                                              transformed: "high\u{2010}\nway")
        XCTAssertEqual(hyphen?[5], 6)
        // The breaker's collapse-split drops a doubled space.
        let collapse = InlineSpanRing.alignment(original: "a  b", transformed: "a b")
        XCTAssertEqual(collapse?[3], 2)
    }

    func testAlignmentUnmodeledSurgeryAnswersNil() {
        // A case rewrite is outside the op set — the label then renders
        // the fold un-styled (degraded style, never wrong glyphs).
        XCTAssertNil(InlineSpanRing.alignment(original: "abc", transformed: "ABC"))
    }

    // MARK: - Wave 52 (lane L9, F4/F2): the clamp's hidden tail + the band
    //
    // MUTATION PROOF (executed 2026-10-05, lane L9, Catalyst, mutate.py —
    // mutations-swift.result.json): S5 — `?? clampedAlignment(...)` removed
    // from `alignment`: both clamp-tail tests fail (nil returned); S6 —
    // TypographyApplier.bandedRun's backgroundColor write removed: the band
    // test fails (no backgroundColor on the run). Restored byte-exact,
    // sha256-verified.

    func testClampTrimmed032ParagraphStillAlignsItsMembers() {
        // block-ellipsis-032's fold string (InlineRunFlowTests' 032 pin)
        // against the label's display string once the drawn-marker
        // `line-clamp: 1` bakes its marker at 29ch (GreedyLineBreaker
        // .clampLines): the kept line plus "…". Without the hidden-tail arm
        // the walk answered nil and the green bold member rendered
        // un-styled (the seam's degraded fallback). Twin: InlineRunFoldTest
        // .kt `the clamp-trimmed 032 paragraph still aligns`.
        let original = "This text is left-aligned        Clamped"
        let map = InlineSpanRing.alignment(original: original,
                                           transformed: "This text is left-aligned\u{2026}")
        XCTAssertNotNil(map)
        // The green bold member [13, 25) keeps its exact range.
        XCTAssertEqual(map?[13], 13)
        XCTAssertEqual(map?[25], 25)
        // The red pre-wrap band [25, 33) is hidden with the tail: empty.
        XCTAssertEqual(map?[33], 25)
        // End sentinel stops BEFORE the marker (the block's own inline).
        XCTAssertEqual(map?[original.count], 25)
    }

    func testClampTailComposesWithThePreBreakAndRefusesUnexplainedSurgery() {
        // A multi-line run whose last kept line lost `dd` to the fit test.
        let map = InlineSpanRing.alignment(original: "aa bb cc dd ee",
                                           transformed: "aa bb\ncc\u{2026}")
        XCTAssertEqual(map?[5], 5)   // the space that became the break
        XCTAssertEqual(map?[6], 6)   // `cc` verbatim on line 2
        XCTAssertEqual(map?[8], 8)   // the separator before hidden `dd`
        XCTAssertEqual(map?[11], 8)  // `dd ee` hidden onto the marker
        XCTAssertEqual(map?[14], 8)  // end sentinel = kept prefix length
        // A trailing "…" does not make arbitrary surgery alignable.
        XCTAssertNil(InlineSpanRing.alignment(original: "abc", transformed: "xyz\u{2026}"))
    }

    func testGlyphlessBandRidesTheRunAsABackgroundAttribute() {
        // css-backgrounds-3 §2.1 — the glyph-less member's own band over
        // its advance; 032's `<span class=hangs>` red over eight spaces.
        let spaces = AttributedString("        ")
        let red = InlineSpanRing.Ink(r: 1, g: 0, b: 0, a: 1)
        let banded = TypographyApplier.bandedRun(spaces, band: red)
        XCTAssertEqual(banded.backgroundColor, Color(.sRGB, red: 1, green: 0, blue: 0, opacity: 1))
        // The characters are untouched — only the attribute is added.
        XCTAssertEqual(String(banded.characters), "        ")
        // No band → the run comes back exactly as built.
        XCTAssertEqual(TypographyApplier.bandedRun(spaces, band: nil), spaces)
        XCTAssertNil(TypographyApplier.bandedRun(spaces, band: nil).backgroundColor)
    }
}
