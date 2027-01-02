//
//  LineAtom.swift
//  StyleEngine/typography/inline — wave 60 (text-and-box-do-not-share-a-line).
//
//  A box that stands on a line of text as one piece: a picture, a control, an
//  inline-block (CSS 2.1 §9.2.2). In the folded paragraph it is one mark character
//  whose span carries the measured box; the label leaves the room and LineAtomLayer
//  puts the child there. The rules are those of BoxLine, which has no text.
//
//  Twin: typography/inline/LineAtom.kt on Compose.
//

import SwiftUI

enum LineAtom {

    /// OBJECT REPLACEMENT CHARACTER: the box in the text.
    static let mark: Character = "\u{FFFC}"

    /// How the box takes part in its line (CSS 2.1 §10.8.1).
    enum Align: Equatable { case line, top, bottom }

    /// The margin box, cut at the line's baseline.
    struct Box: Equatable {
        var width: CGFloat
        var up: CGFloat
        var down: CGFloat
        var align = Align.line
        /// Wave 60: what an inline element paints above and below its place, not counted by the line (InlineOverhang).
        var over: CGFloat = 0, under: CGFloat = 0
        /// How much wider it is drawn than its place: negative side margins take from the place, not from the box.
        var beyond: CGFloat = 0
        var height: CGFloat { up + down }
    }

    /// One child to draw: its place is the mark at `at` of the folded text.
    struct Item: Equatable {
        let component: IRComponent
        /// What the child inherits: a picture in a link stands in the link.
        let inherited: [IRProperty]
        var box: Box
        var at: Int
        static func == (a: Item, b: Item) -> Bool { a.component.id == b.component.id && a.box == b.box && a.at == b.at }
    }

    /// The line's own font, which `vertical-align` counts from.
    struct Font: Equatable {
        var size: CGFloat, ascent: CGFloat, descent: CGFloat, line: CGFloat, halfX: CGFloat
        /// For a caller that only asks whether there is a line.
        static let asked = Font(size: 16, ascent: 15, descent: 4, line: 20, halfX: 4)
    }

    /// Does `child` stand on a line as one piece? Not a picture or a field with `display: block`: the words
    /// behind it start a line of their own (CSS 2.1 §9.2.1.1).
    static func isAtom(_ child: IRComponent) -> Bool {
        let display = MarginCollapse.rawDisplayKeyword(child)
        return BoxLine.isAtom(child) && display.map(MarginCollapse.INLINE_LEVEL_DISPLAY_KEYWORDS.contains) ?? true
    }

    /// A box that scrolls or hides stands on its bottom margin edge (CSS 2.1 §10.8.1). `clip` is no scroller.
    static func isCut(_ child: IRComponent) -> Bool {
        ["OverflowX", "OverflowY"].contains { type in
            guard let p = child.properties.last(where: { $0.type == type }), !InertInitialValue.holds(p) else { return false }
            return ValueExtractors.normalize(ValueExtractors.extractKeyword(p.data)) != "CLIP"
        }
    }

    /// `baseline-source: first` (css-inline-3 §4.2.3): the box stands on the line with its first line, not its last.
    static func standsOnFirstLine(_ child: IRComponent) -> Bool {
        ValueExtractors.normalize(ValueExtractors.extractKeyword(child.properties.last { $0.type == "BaselineSource" }?.data)) == "FIRST"
    }

    /// The box of a child measured as `size`, whose last line of text stands on `baseline` (nil: it has none).
    static func box(_ child: IRComponent, size: CGSize, baseline: CGFloat?, font: Font) -> Box {
        // §10.8.1: without a line box, or with a scroller around it, the bottom margin edge.
        let base = isCut(child) ? size.height : min(baseline ?? size.height, size.height)
        func raised(_ by: CGFloat) -> Box { Box(width: size.width, up: base + by, down: size.height - base - by) }
        let data = child.properties.last { $0.type == "VerticalAlign" }?.data
        switch BoxLine.alignWord(child) {
        case "MIDDLE": return Box(width: size.width, up: size.height / 2 + font.halfX, down: size.height / 2 - font.halfX)
        case "TOP": return Box(width: size.width, up: base, down: size.height - base, align: .top)
        case "BOTTOM": return Box(width: size.width, up: base, down: size.height - base, align: .bottom)
        case "TEXT_TOP": return Box(width: size.width, up: font.ascent, down: size.height - font.ascent)
        case "TEXT_BOTTOM": return Box(width: size.width, up: size.height - font.descent, down: font.descent)
        case "SUPER": return raised(font.size / 3 + 1)
        case "SUB": return raised(-(font.size / 5 + 1))
        default:
            guard let data else { return raised(0) }
            if data["type"]?.stringValue == "percentage", let percent = data["value"]?.doubleValue {
                return raised(font.line * CGFloat(percent) / 100)
            }
            guard let px = ValueExtractors.extractPx(data) else { return raised(0) }
            return raised(CGFloat(px))
        }
    }

    /// A box that hugs its text and holds a placed child gets the width it was measured with, or `right: 0` and
    /// `width: 100%` of that child count from the line (CSS 2.1 §10.1).
    static func pinned(_ child: IRComponent, width: CGFloat) -> IRComponent {
        guard (child.children ?? []).contains(where: ComponentRenderer.isOutOfFlow),
              !child.properties.contains(where: { $0.type == "Width" || $0.type == "InlineSize" }) else { return child }
        let side = { (type: String) in CGFloat(ValueExtractors.extractPx(child.properties.last { $0.type == type }?.data) ?? 0) }
        let used = width - side("MarginLeft") - side("MarginRight")
        let own = child.properties.filter { $0.type != "Display" && $0.type != "BoxSizing" }
        return child.withProperties(own + [
            IRProperty(type: "Display", data: .string("INLINE_BLOCK")),
            IRProperty(type: "BoxSizing", data: .string("BORDER_BOX")),
            IRProperty(type: "Width", data: .object(["type": .string("length"), "px": .double(Double(used))])),
        ])
    }

    // MARK: - The mark in a string whose letters name their face (FaceMarks)

    /// The mark's code inside a block of FaceMarks: no letter has it.
    static let faceCode: UInt32 = 0x0378

    static func isMark(_ scalar: Unicode.Scalar) -> Bool {
        scalar.value == 0xFFFC || FaceMarks.code(scalar) == faceCode
    }

    static func present(in text: String) -> Bool { text.unicodeScalars.contains { $0.value == 0xFFFC } }

    /// May a line end between these two, one of which is an atom (css-text-3 §5.1)? Not beside a no-break space,
    /// not before a closing sign and not after an opening one (UAX 14 LB7, LB12 to LB14).
    static func breaks(between left: Unicode.Scalar, and right: Unicode.Scalar) -> Bool {
        guard isMark(left) || isMark(right) else { return false }
        // A sign of a bold word is marked, too.
        let left = FaceMarks.plain(left), right = FaceMarks.plain(right)
        return !gluedLeft.contains(left) && !gluedRight.contains(right)
    }

    private static let glue: [Unicode.Scalar] = ["\u{A0}", "\u{2060}", "\u{202F}", "\u{2011}"]
    private static let gluedLeft = Set(glue + ["(", "[", "{", "\u{201C}", "\u{2018}", "\u{AB}"])
    private static let gluedRight = Set(glue + [")", "]", "}", ",", ".", ";", ":", "!", "?", "%", "/", "\u{201D}", "\u{2019}", "\u{BB}"])
}

/// Asks a view for its size and its last baseline as a line would (CSS 2.1 §10.3.9: as wide as its content, no wider
/// than the line). SwiftUI gives sizes only while it lays out, and the paragraph has to know them before: so the
/// child is laid out once by itself, off the screen.
enum LineAtomProbe {

    private final class Found { var size = CGSize.zero; var baseline: CGFloat?; var first: CGFloat? }

    private struct Ask: Layout {
        let found: Found
        let available: CGFloat

        func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) -> CGSize {
            guard let child = subviews.first else { return .zero }
            var d = child.dimensions(in: .unspecified)
            if d.width > available { d = child.dimensions(in: ProposedViewSize(width: available, height: nil)) }
            found.size = CGSize(width: d.width, height: d.height)
            // A view without text answers with its height, too.
            found.baseline = d[VerticalAlignment.lastTextBaseline]
            found.first = d[VerticalAlignment.firstTextBaseline]
            return found.size
        }

        func placeSubviews(in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) {
            subviews.first?.place(at: bounds.origin, proposal: ProposedViewSize(bounds.size))
        }
    }

    @MainActor
    static func measure<V: View>(_ view: V, available: CGFloat, first: Bool = false) -> (size: CGSize, baseline: CGFloat?) {
        let found = Found()
        let host = UIHostingController(rootView: Ask(found: found, available: available) { view })
        _ = host.sizeThatFits(in: CGSize(width: 10_000, height: 10_000))
        return (found.size, first ? found.first : found.baseline)
    }
}
