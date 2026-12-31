//
//  LiftedBoxTests.swift — wave 62: what a lifted box keeps of its wrappers, and when
//  it is painted. The rows of LiftedBoxTest.kt.
//

import XCTest
@testable import StyleConverterRuntime

final class LiftedBoxTests: XCTestCase {

    private func box(_ id: String, _ parent: String?, _ props: [(String, String)] = [], more: String = "") -> String {
        #"{"id":"\#(id)","name":"\#(id)","properties":["#
            + props.map { #"{"type":"\#($0.0)","data":\#($0.1)}"# }.joined(separator: ",") + "]"
            + (parent.map { #","slot":{"parent":"\#($0)"}"# } ?? "") + (more.isEmpty ? "" : "," + more) + "}"
    }

    private func tree(_ boxes: String...) throws -> IRComponent {
        let json = #"{"irVersion":2,"minReaderVersion":2,"components":["# + boxes.joined(separator: ",") + "]}"
        return try XCTUnwrap(JSONDecoder().decode(IRDocument.self, from: Data(json.utf8)).components.first)
    }

    private func child(_ c: IRComponent?, _ id: String) throws -> IRComponent { try XCTUnwrap(c?.children?.first { $0.id == id }) }
    private var card: String { box("card", nil, [relative]) }
    private let relative = ("Position", #""RELATIVE""#)
    private let badge = [("Position", #""ABSOLUTE""#), ("Right", #"{"px":8}"#), ("Top", #"{"px":8}"#)]
    private let red = ("BackgroundColor", #"{"srgb":{"r":1,"g":0,"b":0}}"#)

    func testTheWrappersGoAlongAsShells() throws {
        let whole = AncestorLift.resolve(try tree(card,
            box("body", "card", [("FontSize", #"{"px":20}"#), red],
                more: #""meta":{"sourceTag":"h3"},"media":[{"query":"(max-width: 500px)","properties":[{"type":"Display","data":"NONE"}]}]"#),
            box("plain", "body", [red]), box("badge", "plain", badge)))
        let lifted = try child(whole, "badge")
        // The containing block reads the merged list; the box itself keeps its own.
        XCTAssertTrue(lifted.properties.contains { $0.type == "FontSize" })
        let handed = try XCTUnwrap(lifted.meta?.handedDown)
        XCTAssertEqual(handed.own.map(\.type), ["Position", "Right", "Top"])
        // Only the wrapper with something to say, without its paint.
        let shell = handed.around(lifted)
        XCTAssertTrue(HandedDown.isShell(shell))
        XCTAssertEqual(shell.meta?.sourceTag, "h3")
        XCTAssertEqual(shell.properties.map(\.type), ["FontSize"])
        XCTAssertTrue(HandedDown.isGone(try XCTUnwrap(shell.media?.first).properties))
        let inner = try child(shell, "badge")
        XCTAssertNil(inner.meta?.handedDown)
        XCTAssertEqual(inner.properties.count, 3)
    }

    func testAWrapperThatHandsNothingDownLeavesNoShell() throws {
        let whole = AncestorLift.resolve(try tree(card, box("body", "card", [("Display", #""FLEX""#)]), box("badge", "body", badge)))
        XCTAssertNil(try child(whole, "badge").meta?.handedDown)
    }

    func testNothingLeavesTheLevelOfAWrapperThatIsAStackingContext() throws {
        func lifted(_ wrapper: [(String, String)], _ z: Int, host: String? = nil) throws -> Int? {
            guard let whole = AncestorLift.resolve(try tree(host ?? card, box("body", "card", wrapper),
                                                            box("badge", "body", badge + [("ZIndex", #"{"value":\#(z)}"#)]))) else { return nil }
            return ItemPlacementExtractor.extract(from: try child(whole, "badge").properties).paint.zIndex.map { Int($0) } ?? 0
        }
        let isolated = [("Isolation", #""ISOLATE""#)]
        XCTAssertEqual(try lifted([], 5), 5)
        XCTAssertEqual(try lifted(isolated, 5), 0)
        XCTAssertEqual(try lifted([("ZIndex", #"{"value":3}"#)], 5, host: box("card", nil, [relative, ("Display", #""FLEX""#)])), 3)
        // Behind the words but above the ground of the wrapper: it stays.
        XCTAssertNil(try lifted(isolated, -1))
    }

    func testTheseHoldABoxAtAnyDepth() throws {
        // A wrapper drawn as one group; a title over all columns, whose containing block is the multicol box.
        for wrapper in [("MixBlendMode", #""MULTIPLY""#), ("ColumnSpan", #""ALL""#)] {
            XCTAssertNil(AncestorLift.resolve(try tree(card, box("body", "card", [wrapper]), box("plain", "body"), box("badge", "plain", badge))), wrapper.0)
        }
    }

    func testTheShareOfTheBoxBeforeItsStaticPlace() throws {
        func share(_ wrapper: [String: String], _ own: [String: String] = [:]) throws -> [CGFloat] {
            func pairs(_ d: [String: String]) -> [(String, String)] { d.map { ($0.key, "\"\($0.value)\"") } }
            let t = try tree(box("w", nil, pairs(wrapper)), box("b", "w", pairs(own)))
            let s = StaticShare.of(try child(t, "b"), in: t, inherited: [])
            return [s.x, s.y]
        }
        XCTAssertEqual(try share([:]), [0, 0])
        XCTAssertEqual(try share(["Direction": "RTL"]), [1, 0])
        XCTAssertEqual(try share(["Display": "FLEX", "JustifyContent": "CENTER", "AlignItems": "FLEX_END"]), [0.5, 1])
        XCTAssertEqual(try share(["Display": "FLEX", "JustifyContent": "SPACE_BETWEEN", "AlignItems": "FLEX_END"], ["AlignSelf": "CENTER"]), [0, 0.5])
        XCTAssertEqual(try share(["Display": "FLEX", "FlexDirection": "COLUMN_REVERSE", "AlignItems": "CENTER"]), [0.5, 1])
        XCTAssertEqual(try share(["Display": "GRID", "JustifyItems": "END", "AlignItems": "CENTER"]), [1, 0.5])
    }

    func testTheRoomOfABoxWithoutAWidth() {
        func room(_ share: CGFloat) -> CGFloat { StaticAxes(x: true, y: false, share: StaticShare(x: share, y: 0)).room(from: 30, width: 100) }
        XCTAssertEqual([room(0), room(1), room(0.5)], [70, 30, 60])
    }

    func testAPositionedBoxAfterTheShadeIsPaintedAfterIt() throws {
        let whole = try XCTUnwrap(AncestorLift.resolve(try tree(card,
            box("media", "card"), box("early", "media", [relative]),
            box("shade", "media", [("Position", #""ABSOLUTE""#), ("Top", #"{"px":0}"#), ("Left", #"{"px":0}"#)]),
            box("late", "media", [relative]), box("words", "card"),
            box("clip", "card", [("OverflowX", #""HIDDEN""#)]), box("cut", "clip", [relative]),
            box("top", "card", [relative, ("ZIndex", #"{"value":2}"#)]), box("last", "card", [relative]))))
        // Read before the shade left `media`: it stands after `media` now, but `late` still comes later.
        let order = try XCTUnwrap(whole.meta?.paintOrder)
        XCTAssertEqual(PaintedItem.above(order, boxes: ["shade"])?.map(\.id), ["shade", "late", "last", "top"])
        // Without a box of its own nothing changes.
        XCTAssertNil(PaintedItem.above(order, boxes: []))
        XCTAssertNil(PaintedItem.above(PaintedItem.inOrder(try tree(card, box("words", "card"), box("badge", "card", badge))), boxes: ["badge"]))
    }

    // MARK: What holds right now (PlacedInForce)

    private func phone(_ type: String, _ data: String) -> String {
        #""media":[{"query":"(max-width: 600px)","properties":[{"type":"\#(type)","data":\#(data)}]}]"#
    }
    private let narrow = PlacedInForce(surface: .init(surfaceWidthPx: 390))
    private let wide = PlacedInForce(surface: .init(surfaceWidthPx: 900))
    private func leaves(_ whole: IRComponent?) -> Bool { whole?.children?.contains { $0.id == "badge" } == true }

    func testAMediaBlockThatHoldsDecidesWhichBoxContainsIt() throws {
        // Static on a phone: it stays in its wrapper. Without the block in force it leaves.
        let t = try tree(card, box("body", "card"), box("badge", "body", badge, more: phone("Position", #""STATIC""#)))
        XCTAssertFalse(leaves(AncestorLift.resolve(t, narrow)))
        XCTAssertTrue(leaves(AncestorLift.resolve(t, wide)))
        // The wrapper becomes the containing block, or the card does.
        let relative = phone("Position", #""RELATIVE""#)
        XCTAssertFalse(leaves(AncestorLift.resolve(try tree(card, box("body", "card", more: relative), box("badge", "body", badge)), narrow)))
        XCTAssertTrue(leaves(AncestorLift.resolve(try tree(box("card", nil, more: relative), box("body", "card"), box("badge", "body", badge)), narrow)))
    }

    func testTheInsetsOfABlockThatHoldsAndOnceIsEnough() throws {
        let t = try tree(card, box("badge", "card", badge, more: phone("Top", #"{"px":40}"#)))
        let whole = try XCTUnwrap(AncestorLift.resolve(t, narrow))
        let top = try child(whole, "badge").properties
        XCTAssertEqual(top.map(\.type), ["Position", "Right", "Top"])
        XCTAssertEqual(top.last?.data["px"]?.doubleValue, 40)
        XCTAssertNil(AncestorLift.resolve(whole, narrow))
    }

    private let runs = ("AnimationName", #"[{"type":"identifier","name":"in"}]"#)
    private func running(_ type: String, _ data: String) throws -> PlacedInForce {
        PlacedInForce(keyframes: ["in": [IRKeyframeStop(offset: 0, properties: try tree(box("x", nil, [(type, data)])).properties)]])
    }

    func testABoxFadesWithItsWrapper() throws {
        let fading = try running("Opacity", #"{"alpha":0}"#)
        let whole = AncestorLift.resolve(try tree(card, box("body", "card", [("Opacity", #"{"alpha":0}"#), runs]), box("badge", "body", badge)), fading)
        XCTAssertTrue(try child(whole, "badge").properties.contains { $0.type == "AnimationName" })
        // It can run one animation only: with one of its own it stays where the wrapper fades it.
        XCTAssertFalse(leaves(AncestorLift.resolve(try tree(card, box("body", "card", [runs]), box("badge", "body", badge + [runs])), fading)))
    }

    func testABoxInACellStaysThereWhenTheTableContainsIt() throws {
        for (display, goes) in [("TABLE", false), ("TABLE_ROW", false), ("TABLE_CELL", true)] {
            let t = try tree(box("card", nil, [relative, ("Display", "\"\(display)\"")]), box("body", "card"), box("badge", "body", badge))
            XCTAssertEqual(leaves(AncestorLift.resolve(t)), goes, display)
        }
    }

    func testAWrapperThatMovesContainsTheBox() throws {
        let t = try tree(card, box("body", "card", [runs]), box("badge", "body", badge))
        XCTAssertNil(AncestorLift.resolve(t, try running("Translate", #"{"x":{"px":9}}"#)))
        XCTAssertTrue(leaves(AncestorLift.resolve(t)))
    }

    func testAnAbsoluteBoxInAnItemWithALevelIsPaintedAtThatLevel() throws {
        let items = PaintedItem.inOrder(try tree(box("card", nil, [relative, ("Display", #""FLEX""#)]), box("shade", "card", badge),
                                                 box("item", "card", [("ZIndex", #"{"value":1}"#)]), box("badge", "item", badge)))
        XCTAssertEqual(items, [.init(id: "shade", level: 0, flow: false), .init(id: "item", level: 1, flow: true), .init(id: "badge", level: 1, flow: false)])
    }

    func testABoxInColumnsOrBehindPaintContainmentIsNotDrawnElsewhere() throws {
        // `contain: paint` makes a stacking context, which is painted as one box (css-contain-2 §3.5).
        for (edge, ids) in [(("ColumnCount", #"{"count":2}"#), ["shade"]), (("Contain", #"["PAINT"]"#), ["shade", "body"])] {
            XCTAssertEqual(PaintedItem.inOrder(try tree(card, box("shade", "card", badge), box("body", "card", [edge]),
                                                        box("text", "body", [relative]))).map(\.id), ids, edge.0)
        }
    }

    func testTheSideAStaticPlaceStartsOnComesFromTheContainingBlockToo() throws {
        let whole = AncestorLift.resolve(try tree(box("card", nil, [relative, ("Direction", #""RTL""#)]), box("body", "card"),
                                                  box("badge", "body", [("Position", #""ABSOLUTE""#), ("Top", #"{"px":8}"#)])))
        XCTAssertEqual(try child(whole, "badge").meta?.staticAxes?.share.x, 1)
    }

    // MARK: Pictures

    private let lime = ("BackgroundColor", #"{"srgb":{"r":0,"g":1,"b":0}}"#)
    private func size(_ width: Int, _ height: Int) -> [(String, String)] {
        [("Width", #"{"type":"length","px":\#(width)}"#), ("Height", #"{"type":"length","px":\#(height)}"#)]
    }
    @MainActor private func draw(_ boxes: String...) throws -> ComposedRaster {
        let json = #"{"irVersion":2,"minReaderVersion":2,"components":["# + boxes.joined(separator: ",") + "]}"
        return try ComposedRaster(try ComposedRaster.roots(json)[0], height: 80)
    }

    /// A menu without a `top` stands under the button in front of it, however deep its wrapper is.
    @MainActor func testABoxWithoutATopStandsUnderTheBlockBeforeIt() throws {
        let menu = [("Position", #""ABSOLUTE""#), ("Left", #"{"px":0}"#), red] + size(20, 10)
        for parent in ["card", "body"] {
            let page = try draw(card, box("body", "card"), box("button", parent, [lime] + size(30, 25)), box("menu", parent, menu))
            XCTAssertNil(page.span(ComposedRaster.red, row: 20), parent)
            XCTAssertNotNil(page.span(ComposedRaster.red, row: 27), parent)
            XCTAssertNil(page.span(ComposedRaster.red, row: 37), parent)
        }
    }

    /// The margin of that block counts, whether the block holds it or it leaves through the edge of the wrapper.
    @MainActor func testABoxWithoutATopStandsBelowTheMarginToo() throws {
        let menu = [("Position", #""ABSOLUTE""#), ("Left", #"{"px":0}"#), red] + size(20, 10)
        for edge in [[], [("PaddingBottom", #"{"px":1}"#)]] {
            for parent in ["card", "body"] {
                let page = try draw(box("card", nil, [relative] + size(60, 60)), box("body", "card", edge),
                                    box("button", parent, [lime, ("MarginBottom", #"{"px":8}"#)] + size(30, 25)), box("menu", parent, menu))
                XCTAssertNil(page.span(ComposedRaster.red, row: 30), "\(parent) \(edge.count)")
                XCTAssertNotNil(page.span(ComposedRaster.red, row: 35), "\(parent) \(edge.count)")
                XCTAssertNil(page.span(ComposedRaster.red, row: 45), "\(parent) \(edge.count)")
            }
        }
    }

    /// Two hosts in one another, both with a shade before the text: it is drawn once, half as red as its ground says.
    @MainActor func testABoxThatIsPaintedLaterIsPaintedOnce() throws {
        let half = ("BackgroundColor", #"{"srgb":{"r":1,"g":0,"b":0,"a":0.5}}"#)
        let late = box("late", "media", [relative, half] + size(40, 20))
        // The marker of a lifted box is none, and a box without any inset stays with the wrapper.
        for shade in [[("Left", #"{"px":45}"#)], []] {
            let page = try draw(box("card", nil, [relative] + size(60, 60)), box("first", "card", badge + size(2, 2)), box("media", "card"),
                                box("shade", "media", [("Position", #""ABSOLUTE""#)] + shade + size(5, 5)), late)
            let once = try draw(box("card", nil, [relative] + size(60, 60)), box("media", "card"), late)
            XCTAssertEqual(page.rgb(20, 10), once.rgb(20, 10), "\(shade.count)")
        }
    }

    func testThePartsOfAFieldsetKeepTheirBoxes() throws {
        let made = try tree(card, box("frame", "card"), box("content", "frame"), box("badge", "content", badge))
        XCTAssertNotNil(AncestorLift.resolve(made))
        let frame = try XCTUnwrap(made.children?.first).withMeta { $0.role = FieldsetBox.frameRole }
        XCTAssertNil(AncestorLift.resolve(made.withChildren([frame])))
    }

    func testABoxThatStayedInItsWrapperCoversWhatComesBeforeIt() throws {
        let still = [("Position", #""ABSOLUTE""#)], text = box("text", "body", [relative])
        func later(_ more: String...) throws -> [String]? {
            let json = #"{"irVersion":2,"minReaderVersion":2,"components":["#
                + ([card, box("new", "card", badge), box("body", "card"), text] + more).joined(separator: ",") + "]}"
            let host = try XCTUnwrap(JSONDecoder().decode(IRDocument.self, from: Data(json.utf8)).components.first)
            return PaintedItem.above(PaintedItem.inOrder(host), boxes: ["new"])?.map(\.id)
        }
        XCTAssertEqual(try later(), ["new", "text"])
        XCTAssertNil(try later(box("menu", "body", still)))
        XCTAssertEqual(try later(box("menu", "body", still), box("last", "body", [relative])), ["new", "last"])
        // The page has taken out its own: a fixed box that is still here is drawn here.
        XCTAssertNil(try later(box("menu", "body", [("Position", #""FIXED""#)])))
        // One before the text covers it by its level only.
        func after(_ level: Double) -> [PaintedItem]? {
            PaintedItem.above([PaintedItem(id: "new", level: 0, flow: false), PaintedItem(id: "menu", level: level, flow: false),
                               PaintedItem(id: "text", level: 0, flow: true)], boxes: ["new"])
        }
        XCTAssertNotNil(after(0))
        XCTAssertNil(after(1))
    }

    func testAStateOfTheBoxKeepsTheShareOfItsWrapper() throws {
        let whole = AncestorLift.resolve(try tree(card, box("body", "card", [("Opacity", #"{"alpha":0.5}"#)]), box("badge", "body", badge,
            more: #""selectors":[{"condition":"active","properties":[{"type":"Opacity","data":{"alpha":0.8}},{"type":"ZIndex","data":{"value":7}},{"type":"Width","data":{"type":"length","px":9}}]}]"#)))
        let state = try XCTUnwrap(child(whole, "badge").selectors?.first).properties
        XCTAssertEqual(try XCTUnwrap(OpacityExtractor.extract(from: state)?.alpha), 0.4, accuracy: 1e-4)
        // The wrapper is a stacking context: the level is its level too.
        XCTAssertEqual(state.map(\.type), ["Opacity", "Width"])
    }

    func testABlockOfTheBoxDoesNotUndoWhatItsWrapperAdds() throws {
        let force = PlacedInForce(surface: .init())
        let whole = try XCTUnwrap(AncestorLift.resolve(try tree(card, box("body", "card", [("Opacity", #"{"alpha":0.5}"#)]),
            box("badge", "body", badge, more: phone("Opacity", #"{"alpha":0.8}"#))), force))
        let lifted = try XCTUnwrap(whole.children?.first { $0.id == "badge" })
        XCTAssertEqual(OpacityExtractor.extract(from: lifted.properties)?.alpha ?? 1, 0.4, accuracy: 1e-6)
        XCTAssertNil(AncestorLift.resolve(whole, force))
    }

    /// A box that is painted later is cut at the round corner of the host like the ones before it.
    @MainActor func testABoxThatIsPaintedLaterIsCutByItsHost() throws {
        let page = try draw(
            box("card", nil, [relative, ("OverflowX", #""HIDDEN""#), ("OverflowY", #""HIDDEN""#)] + size(60, 60)
                + ["BorderTopLeftRadius", "BorderTopRightRadius", "BorderBottomLeftRadius", "BorderBottomRightRadius"].map { ($0, #"{"px":30}"#) }),
            box("shade", "card", badge + size(5, 5)), box("text", "card", [relative, red] + size(60, 60)))
        XCTAssertGreaterThan(page.span(ComposedRaster.red, row: 30)?.count ?? 0, 56)
        XCTAssertLessThan(page.span(ComposedRaster.red, row: 2)?.count ?? 0, 40)
    }
}
