//
//  AbsposStaticRehomeTests.swift
//  Wave 58 (lane L30, U3) — css-position/position-absolute-center-001 … 004 of
//  the wave57-final run, the `<p>` left out. Reference: a green 100x100 square
//  and no red.
//
//  MUST FAIL without the fix: with `applied` returning its input the box is
//  no child of the positioned one. Same cases as Compose AbsposStaticRehomeTest.
//

import XCTest
@testable import StyleConverterRuntime

final class AbsposStaticRehomeTests: XCTestCase {

    private func host(_ json: String) throws -> IRComponent {
        try JSONDecoder().decode(IRDocument.self, from: Data(json.utf8)).components[0]
    }

    private func px(_ c: IRComponent, _ type: String) -> Double? {
        guard let data = c.properties.last(where: { $0.type == type })?.data,
              case .exact(let n) = extractLength(data) else { return nil }
        return Double(n)
    }

    /// left, top, width, height of the absolute box, which is now the last child of the host.
    private func box(_ json: String) throws -> [Double?] {
        let c = try XCTUnwrap(host(json).children?.last)
        return ["Left", "Top", "Width", "Height"].map { px(c, $0) }
    }

    func testTheBoxShrinksToTheRoomAroundItsStaticCentre() throws {
        // The growing item is 40 wide and starts at 10: centre at 30, so 60 px of room.
        XCTAssertEqual(try box(Self.center1), [0, 0, 60, 100])
        XCTAssertEqual(try box(Self.center2), [0, 0, 100, 60])
        // The items stand where the flex line put them, in a block now.
        let line = try host(Self.center1)
        let items = try XCTUnwrap(line.children)
        func place(_ c: IRComponent) -> [Double?] { ["Left", "Top", "Width", "Height"].map { px(c, $0) } }
        XCTAssertEqual(place(items[0]), [10, 10, 40, 100])
        XCTAssertEqual(place(items[1]), [60, 0, 40, 100])
        XCTAssertEqual(line.properties.last { $0.type == "Display" }?.data, .string("BLOCK"))
    }

    func testTheMarginsMoveTheCentredBox() throws {
        // (100 - (50 + 10)) / 2 = 20; the margins themselves stay declared.
        XCTAssertEqual(try box(Self.center3), [20, 20, 50, 50])
        XCTAssertEqual(try box(Self.center4), [20, 20, 50, 50])
    }

    func testOtherTreesStayAsTheyAre() throws {
        let composed = try host(Self.center3)
        // Applied already: the second pass finds nothing left to move.
        XCTAssertEqual(AbsposStaticRehome.applied(composed).children?.count, composed.children?.count)
        let boxes = try XCTUnwrap(composed.children)
        func copy(_ c: IRComponent, _ properties: [IRProperty], _ children: [IRComponent]) -> IRComponent {
            IRComponent(id: c.id, name: c.name, properties: properties, selectors: c.selectors, media: c.media,
                        children: children, slot: c.slot, text: c.text, pseudos: c.pseudos, meta: c.meta)
        }
        /// The box back in its flex parent, without the insets, and `extra` on that parent.
        func moves(_ extra: [IRProperty]) -> Bool {
            let inner = copy(boxes[2], boxes[2].properties.filter { $0.type != "Left" && $0.type != "Top" }, [])
            let flex = copy(boxes[1], boxes[1].properties + extra, [inner])
            let tree = copy(composed, composed.properties, [boxes[0], flex])
            return AbsposStaticRehome.applied(tree).children?.count == 3
        }
        XCTAssertTrue(moves([]))
        XCTAssertFalse(moves([IRProperty(type: "Position", data: .string("RELATIVE"))]))
        XCTAssertFalse(moves([IRProperty(type: "AlignContent", data: .string("CENTER"))]))
    }

    /// Wave 58 review: the rewrite runs before media and selector buckets are
    /// folded in, so a box that has one, a generated box, or a size limit keeps
    /// the live layout. MUST FAIL without `fixed` / `sizeLimits` in flexSpans.
    func testAConditionalOrGeneratedBoxOrASizeLimitKeepsTheTreeAsItIs() throws {
        let composed = try host(Self.center3)
        let boxes = try XCTUnwrap(composed.children)
        let none = IRMedia(query: "(max-width: 600px)",
                           properties: [IRProperty(type: "Display", data: .string("NONE"))])
        let hover = IRSelector(condition: ":hover", properties: [IRProperty(type: "Width", data: .string("AUTO"))])
        let limit = IRProperty(type: "MaxWidth", data: .object(["type": .string("percentage"), "value": .double(100)]))
        enum Change { case none, media, selectors, limit }
        func copy(_ c: IRComponent, _ change: Change, _ properties: [IRProperty], _ children: [IRComponent]) -> IRComponent {
            IRComponent(id: c.id, name: c.name, properties: change == .limit ? properties + [limit] : properties,
                        selectors: change == .selectors ? [hover] : c.selectors,
                        media: change == .media ? [none] : c.media,
                        children: children, slot: c.slot, text: c.text, pseudos: c.pseudos, meta: c.meta)
        }
        /// The 003 tree before the rewrite, with one change on the host, the flex box or the badge.
        func moves(host: Change = .none, flex: Change = .none, box: Change = .none) -> Bool {
            let own = boxes[2].properties.filter { $0.type != "Left" && $0.type != "Top" }
            let inner = copy(boxes[2], box, own, [])
            let middle = copy(boxes[1], flex, boxes[1].properties, [inner])
            let tree = copy(composed, host, composed.properties, [boxes[0], middle])
            return AbsposStaticRehome.applied(tree).children?.count == 3
        }
        XCTAssertTrue(moves())                              // control
        // The flex box is hidden by a media bucket: the badge would stay visible beside it.
        XCTAssertFalse(moves(flex: .media))
        XCTAssertFalse(moves(host: .media))
        XCTAssertFalse(moves(flex: .selectors))
        XCTAssertFalse(moves(box: .selectors))
        XCTAssertFalse(moves(box: .media))
        // `width: 100px; max-width: 100%`: the used width is not the declared one.
        XCTAssertFalse(moves(host: .limit))
        let own = boxes[2].properties.filter { $0.type != "Left" && $0.type != "Top" }
        let tree = copy(composed, .none, composed.properties, [boxes[0], copy(boxes[1], .none, boxes[1].properties, [copy(boxes[2], .none, own, [])])])
        let outer = IRComponent(id: "o", name: "o", properties: [IRProperty(type: "Display", data: .string("FLEX"))], selectors: nil, media: nil, children: [tree], slot: nil, text: nil, pseudos: nil, meta: nil)
        XCTAssertEqual(AbsposStaticRehome.applied(outer).children?.first?.children?.count, 2)
    }

    /// wave57-final per-test IR, verbatim.
    private static let center1 = #"""
    {"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-position__position-absolute-center-001__1-040","name":"wpt__css-position__position-absolute-center-001__1","properties":[{"type":"Position","data":"RELATIVE"},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"Display","data":"FLEX"},{"type":"FlexDirection","data":"ROW"}]},{"id":"position-absolute-center-001__1__0-041","name":"position-absolute-center-001__1__0","properties":[{"type":"FlexGrow","data":{"value":{"type":"app.irmodels.properties.layout.flexbox.FlexGrowProperty.FlexGrowValue.Number","value":1},"normalizedValue":1}},{"type":"Display","data":"FLEX"},{"type":"JustifyContent","data":"CENTER"},{"type":"MarginTop","data":{"px":10}},{"type":"MarginRight","data":{"px":10}},{"type":"MarginBottom","data":{"px":10}},{"type":"MarginLeft","data":{"px":10}},{"type":"Height","data":{"type":"length","px":100}}],"slot":{"parent":"wpt__css-position__position-absolute-center-001__1-040"},"meta":{"role":"ws-after"}},{"id":"position-absolute-center-001__1__0__0-042","name":"position-absolute-center-001__1__0__0","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Top","data":{"px":0}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"position-absolute-center-001__1__0-041"}},{"id":"position-absolute-center-001__1__0__0__0-043","name":"position-absolute-center-001__1__0__0__0","properties":[{"type":"Display","data":"INLINE_BLOCK"},{"type":"InlineSize","data":{"px":50}},{"type":"BlockSize","data":{"px":10}}],"slot":{"parent":"position-absolute-center-001__1__0__0-042"},"meta":{"sourceTag":"span","role":"ws-after"}},{"id":"position-absolute-center-001__1__0__0__1-044","name":"position-absolute-center-001__1__0__0__1","properties":[{"type":"Display","data":"INLINE_BLOCK"},{"type":"InlineSize","data":{"px":50}},{"type":"BlockSize","data":{"px":10}}],"slot":{"parent":"position-absolute-center-001__1__0__0-042"},"meta":{"sourceTag":"span"}},{"id":"position-absolute-center-001__1__1-045","name":"position-absolute-center-001__1__1","properties":[{"type":"FlexGrow","data":{"value":{"type":"app.irmodels.properties.layout.flexbox.FlexGrowProperty.FlexGrowValue.Number","value":1},"normalizedValue":1}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"wpt__css-position__position-absolute-center-001__1-040"}}]}
    """#
    private static let center2 = #"""
    {"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-position__position-absolute-center-002__1-047","name":"wpt__css-position__position-absolute-center-002__1","properties":[{"type":"Position","data":"RELATIVE"},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"Display","data":"FLEX"},{"type":"FlexDirection","data":"COLUMN"}]},{"id":"position-absolute-center-002__1__0-048","name":"position-absolute-center-002__1__0","properties":[{"type":"FlexGrow","data":{"value":{"type":"app.irmodels.properties.layout.flexbox.FlexGrowProperty.FlexGrowValue.Number","value":1},"normalizedValue":1}},{"type":"Display","data":"FLEX"},{"type":"AlignItems","data":"CENTER"},{"type":"MarginTop","data":{"px":10}},{"type":"MarginRight","data":{"px":10}},{"type":"MarginBottom","data":{"px":10}},{"type":"MarginLeft","data":{"px":10}},{"type":"Width","data":{"type":"length","px":100}}],"slot":{"parent":"wpt__css-position__position-absolute-center-002__1-047"},"meta":{"role":"ws-after"}},{"id":"position-absolute-center-002__1__0__0-049","name":"position-absolute-center-002__1__0__0","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Left","data":{"px":0}},{"type":"Width","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"WritingMode","data":"VERTICAL_RL"}],"slot":{"parent":"position-absolute-center-002__1__0-048"}},{"id":"position-absolute-center-002__1__0__0__0-050","name":"position-absolute-center-002__1__0__0__0","properties":[{"type":"Display","data":"INLINE_BLOCK"},{"type":"InlineSize","data":{"px":50}},{"type":"BlockSize","data":{"px":10}}],"slot":{"parent":"position-absolute-center-002__1__0__0-049"},"meta":{"sourceTag":"span","role":"ws-after"}},{"id":"position-absolute-center-002__1__0__0__1-051","name":"position-absolute-center-002__1__0__0__1","properties":[{"type":"Display","data":"INLINE_BLOCK"},{"type":"InlineSize","data":{"px":50}},{"type":"BlockSize","data":{"px":10}}],"slot":{"parent":"position-absolute-center-002__1__0__0-049"},"meta":{"sourceTag":"span"}},{"id":"position-absolute-center-002__1__1-052","name":"position-absolute-center-002__1__1","properties":[{"type":"FlexGrow","data":{"value":{"type":"app.irmodels.properties.layout.flexbox.FlexGrowProperty.FlexGrowValue.Number","value":1},"normalizedValue":1}},{"type":"Width","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"wpt__css-position__position-absolute-center-002__1-047"}}]}
    """#
    private static let center3 = #"""
    {"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-position__position-absolute-center-003__1-054","name":"wpt__css-position__position-absolute-center-003__1","properties":[{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BoxSizing","data":"BORDER_BOX"},{"type":"Position","data":"RELATIVE"}]},{"id":"position-absolute-center-003__1__0-055","name":"position-absolute-center-003__1__0","properties":[{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BoxSizing","data":"BORDER_BOX"},{"type":"Position","data":"ABSOLUTE"},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"BorderTopWidth","data":{"px":30}},{"type":"BorderRightWidth","data":{"px":20}},{"type":"BorderBottomWidth","data":{"px":20}},{"type":"BorderLeftWidth","data":{"px":30}}],"slot":{"parent":"wpt__css-position__position-absolute-center-003__1-054"},"meta":{"role":"ws-after"}},{"id":"position-absolute-center-003__1__1-056","name":"position-absolute-center-003__1__1","properties":[{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BoxSizing","data":"BORDER_BOX"},{"type":"Display","data":"FLEX"},{"type":"AlignItems","data":"CENTER"},{"type":"JustifyContent","data":"CENTER"}],"slot":{"parent":"wpt__css-position__position-absolute-center-003__1-054"}},{"id":"position-absolute-center-003__1__1__0-057","name":"position-absolute-center-003__1__1__0","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Width","data":{"type":"length","px":50}},{"type":"Height","data":{"type":"length","px":50}},{"type":"MarginLeft","data":{"px":10}},{"type":"MarginTop","data":{"px":10}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"position-absolute-center-003__1__1-056"}}]}
    """#
    private static let center4 = #"""
    {"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-position__position-absolute-center-004__1-059","name":"wpt__css-position__position-absolute-center-004__1","properties":[{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BoxSizing","data":"BORDER_BOX"},{"type":"Position","data":"RELATIVE"}]},{"id":"position-absolute-center-004__1__0-060","name":"position-absolute-center-004__1__0","properties":[{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BoxSizing","data":"BORDER_BOX"},{"type":"Position","data":"ABSOLUTE"},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"BorderTopWidth","data":{"px":20}},{"type":"BorderRightWidth","data":{"px":30}},{"type":"BorderBottomWidth","data":{"px":30}},{"type":"BorderLeftWidth","data":{"px":20}}],"slot":{"parent":"wpt__css-position__position-absolute-center-004__1-059"},"meta":{"role":"ws-after"}},{"id":"position-absolute-center-004__1__1-061","name":"position-absolute-center-004__1__1","properties":[{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BoxSizing","data":"BORDER_BOX"},{"type":"Display","data":"FLEX"},{"type":"AlignItems","data":"CENTER"},{"type":"JustifyContent","data":"CENTER"}],"slot":{"parent":"wpt__css-position__position-absolute-center-004__1-059"}},{"id":"position-absolute-center-004__1__1__0-062","name":"position-absolute-center-004__1__1__0","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Width","data":{"type":"length","px":50}},{"type":"Height","data":{"type":"length","px":50}},{"type":"MarginRight","data":{"px":10}},{"type":"MarginBottom","data":{"px":10}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"position-absolute-center-004__1__1-061"}}]}
    """#
}
