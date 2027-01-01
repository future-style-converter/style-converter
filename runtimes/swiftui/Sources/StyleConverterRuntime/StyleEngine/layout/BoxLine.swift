//
//  BoxLine.swift
//  StyleEngine/layout — wave 60 (lone-or-textless-inline-content-has-no-line).
//
//  The lines of a block container whose inline content holds boxes: a pill in a
//  table cell, a button under a paragraph, a check box beside its label, an
//  image alone in a `<div>`. One such box, or a box beside a `<span>`, was stacked
//  as a block: at the left edge whatever `text-align` says, without the word space
//  before the next one and without the line's own height around it.
//
//  Pure half: which children stand together on lines, and where every box goes
//  (CSS 2.1 §9.4.2, §10.8). BoxLineLayout measures and places.
//
//  Left to others: lines of text only (AnonymousLine, InlineRunFlow), two or more
//  controls or links at the start of the line (InlineAtomBlockLayout), text beside
//  boxes in ONE container (`meta.runs` with a box: the text cannot be cut here).
//
//  Twin: layout/BoxLine.kt on Compose.
//

import CoreGraphics

enum BoxLine {

    /// Children in order: one block, or a group that shares lines.
    struct Group: Equatable { let indices: [Int]; let isLine: Bool }

    enum Align: Equatable { case baseline, middle, top, bottom }

    /// One box of a line: its margin box, the baseline measured from its top.
    struct Box: Equatable {
        var width: CGFloat, height: CGFloat, baseline: CGFloat
        var align = Align.baseline
        var spaceAfter = false
        /// A `<br>`: the line ends here.
        var breaks = false
    }

    struct Placed: Equatable { var x: [CGFloat], y: [CGFloat], width: CGFloat, height: CGFloat }

    /// The line's own text style: what every line holds at least (§10.8.1), a
    /// space, and half the height of an `x` (`vertical-align: middle`).
    struct Strut: Equatable { var up: CGFloat, down: CGFloat, space: CGFloat, halfX: CGFloat }

    static func groups(_ children: [IRComponent]) -> [Group]? {
        var out: [Group] = []
        var streak: [Int] = []
        // A line with a box in it (an inline-block, a control, an image) is this layout's,
        // or a phrase among blocks: `<strong style="display: block">` and a span below it.
        let amongBlocks = children.contains { !isInlineLevel($0) }
        func close() -> Bool {
            defer { streak = [] }
            if streak.allSatisfy({ isBreak(children[$0]) }) {
                // The wire gives a `<br>` alone the height of its empty line.
                out += streak.map { Group(indices: [$0], isLine: false) }
                return true
            }
            out.append(Group(indices: streak, isLine: true))
            return (streak.contains { isAtom(children[$0]) } || amongBlocks && !streak.contains { hasGround(children[$0]) })
                && streak.allSatisfy { isAtom(children[$0]) || AnonymousLine.isMember(children[$0]) }
        }
        for (i, child) in children.enumerated() {
            let display = MarginCollapse.rawDisplayKeyword(child)
            // A removed child has no subview to place; a float has its own rules.
            if display == "NONE" || MarginCollapse.childIsFloated(child) { return nil }
            if BlockMarginRun.isInline(child, display) { streak.append(i) } else {
                guard close() else { return nil }
                out.append(Group(indices: [i], isLine: false))
            }
        }
        guard close() else { return nil }
        // Native controls, each alone on its line, stand right without it.
        let lines = out.filter(\.isLine)
        return lines.contains { $0.indices.count > 1 || !isNativeControl(children[$0.indices[0]]) } ? out : nil
    }

    /// Wave 60 (round 7): do the runs of the older packer hold only a part of a line? A field with a width of its own is
    /// a plain box (PlainControl) and none of its atoms: it stood below the fields beside it.
    static func isTorn(_ groups: [Group], runs: [[Int]]) -> Bool {
        groups.contains { group in group.isLine && group.indices.count > 1 && !runs.contains(group.indices) }
    }

    /// Is `child` as wide as its content? An inline box around a block is not: the
    /// block splits it and is as wide as the container (CSS 2.1 §9.2.1.1).
    static func hugs(_ child: IRComponent) -> Bool {
        let display = MarginCollapse.rawDisplayKeyword(child)
        guard BlockMarginRun.isInline(child, display) else { return false }
        return !(display ?? "INLINE" == "INLINE" && (child.children ?? []).contains(where: TextAmongBlocks.isInFlowBlock))
    }

    /// A row of faces that overlap: with `margin-left: -10px` the margin box is that much narrower than the box
    /// (CSS 2.1 §8.3). MarginApplier moves the box and leaves its frame as wide as it was; with a negative margin on the
    /// right it makes the frame itself narrower.
    static func pull(_ child: IRComponent) -> CGFloat {
        func side(_ type: String) -> CGFloat { ValueExtractors.extractPx(child.properties.last { $0.type == type }?.data) ?? 0 }
        // The sides of a native control are ControlOnLine's.
        return isNativeControl(child) || side("MarginRight") < 0 ? 0 : max(0, -side("MarginLeft"))
    }

    private static func isInlineLevel(_ child: IRComponent) -> Bool {
        BlockMarginRun.isInline(child, MarginCollapse.rawDisplayKeyword(child))
    }

    private static func hasGround(_ child: IRComponent) -> Bool {
        child.properties.contains { $0.type == "BackgroundColor" && !InertInitialValue.holds($0) }
    }

    private static func isBreak(_ child: IRComponent) -> Bool { child.meta?.sourceTag?.lowercased() == "br" }

    private static func isNativeControl(_ child: IRComponent) -> Bool {
        UAWidgetsResolve.resolve(component: child, properties: child.properties) != nil
    }

    static func hasControl(_ children: [IRComponent]) -> Bool { children.contains(where: isNativeControl) }

    static func isAtom(_ child: IRComponent) -> Bool {
        if let display = MarginCollapse.rawDisplayKeyword(child), display.hasPrefix("INLINE_") { return true }
        return ReplacedImageContent.isCandidate(child) || isNativeControl(child)
            || ["svg", "canvas", "video", "button", "input", "select", "textarea", "meter", "progress"]
                .contains(child.meta?.sourceTag?.lowercased() ?? "")
    }

    /// `vertical-align` of a box; a length or another keyword counts as `baseline`.
    static func alignWord(_ child: IRComponent) -> String {
        guard let data = child.properties.last(where: { $0.type == "VerticalAlign" })?.data else { return "BASELINE" }
        let word = data["type"]?.stringValue == "keyword" ? data["value"]?.stringValue : ValueExtractors.extractKeyword(data)
        return ValueExtractors.normalize(word ?? data["type"]?.stringValue ?? "")
    }

    static func align(_ child: IRComponent) -> Align {
        switch alignWord(child) {
        case "MIDDLE": return .middle
        case "TOP": return .top
        case "BOTTOM": return .bottom
        default: return .baseline
        }
    }

    /// The baseline of a box of one text that SwiftUI gives none: a layout of the runtime around the words does not
    /// hand theirs on. The words end above the lower side of the box and the lower part of their line.
    static func lowerSide(_ child: IRComponent, below strut: CGFloat) -> CGFloat? {
        guard !isNativeControl(child), !ReplacedImageContent.isCandidate(child), LineFold.hasText(child) else { return nil }
        // Wave 60: its words are no baseline of the line.
        if isAtom(child), LineAtom.isCut(child) { return 0 }
        // Only words on lines of the parent's kind: a line of its own, or a block inside, is not known here.
        guard !child.properties.contains(where: { ["FontSize", "LineHeight", "Height", "MinHeight", "OverflowX", "OverflowY"].contains($0.type) }),
              (child.children ?? []).allSatisfy({ isInlineLevel($0) && !isAtom($0) }),
              ["INLINE", "INLINE_BLOCK"].contains(MarginCollapse.rawDisplayKeyword(child) ?? "INLINE") else { return nil }
        let inline = (MarginCollapse.rawDisplayKeyword(child) ?? "INLINE") == "INLINE"
        let sides = inline ? 0 : ["PaddingBottom", "BorderBottomWidth", "MarginBottom"].reduce(CGFloat(0)) { sum, type in
            sum + CGFloat(ValueExtractors.extractPx(child.properties.last { $0.type == type }?.data) ?? 0)
        }
        return sides + strut
    }

    /// Greedy lines of `boxes`; `anchor` 0 start, 0.5 centre, 1 end, against `available`. With `white-space: nowrap`
    /// around them they stay on one line, however long (css-text-3 §3).
    static func place(_ boxes: [Box], available: CGFloat, strut: Strut, anchor: CGFloat, breaks: Bool = true) -> Placed {
        var x = [CGFloat](repeating: 0, count: boxes.count)
        var y = x
        var top: CGFloat = 0, widest: CGFloat = 0
        var line: [Int] = []
        var cursor: CGFloat = 0
        func close() {
            guard !line.isEmpty else { return }
            // A box's extent over and under the line's baseline.
            func up(_ i: Int) -> CGFloat {
                boxes[i].align == .middle ? boxes[i].height / 2 + strut.halfX : boxes[i].baseline
            }
            var above = strut.up, below = strut.down
            for i in line where boxes[i].align == .baseline || boxes[i].align == .middle {
                above = max(above, up(i))
                below = max(below, boxes[i].height - up(i))
            }
            // §10.8.1: `top` and `bottom` boxes only make the line higher.
            let tall = line.filter { boxes[$0].align == .top || boxes[$0].align == .bottom }.map { boxes[$0].height }.max() ?? 0
            let height = max(above + below, tall)
            let last = line[line.count - 1]
            let used = x[last] + boxes[last].width
            let shift = available.isFinite ? max(0, available - used) * anchor : 0
            for i in line {
                x[i] += shift
                switch boxes[i].align {
                case .baseline, .middle: y[i] = top + above - up(i)
                case .top: y[i] = top
                case .bottom: y[i] = top + height - boxes[i].height
                }
            }
            widest = max(widest, used)
            top += height
            (line, cursor) = ([], 0)
        }
        for (i, box) in boxes.enumerated() {
            let space = i > 0 && !line.isEmpty && boxes[i - 1].spaceAfter ? strut.space : 0
            // A break only where the source has a space (or beside an atomic box, css-text-3 §5.1).
            if breaks, !line.isEmpty, cursor + space + box.width > available + 0.5 { close() }
            x[i] = line.isEmpty ? 0 : cursor + space
            line.append(i)
            cursor = x[i] + box.width
            if box.breaks { close() }
        }
        close()
        return Placed(x: x, y: y, width: widest, height: top)
    }
}
