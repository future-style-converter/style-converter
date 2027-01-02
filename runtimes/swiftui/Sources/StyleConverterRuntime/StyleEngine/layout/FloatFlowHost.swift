//
//  FloatFlowHost.swift
//  StyleEngine/layout — wave 60 (floats, step S4).
//
//  Finds the blocks whose text goes around floats (CSS 2.1 §9.5) and gives them
//  the children block layout knows: floats, blocks, and an anonymous block around
//  every line of text and inline boxes (§9.2.1.1). A float inside an inline element
//  (the drop cap in `<span class="lead"><span class="cap">`) comes out of it.
//
//  Runs once on the composed tree. A block it takes is marked; the renderer lays a
//  marked block out with FloatFlowLayout and nothing else asks for its floats.
//  A block it refuses keeps its old path, and the reason is logged.
//
//  Twin: layout/FloatFlowHost.kt on Compose.
//

import Foundation

enum FloatFlowHost {

    enum Answer { case claimed(IRComponent), refused(String) }

    static func applied(_ root: IRComponent) -> IRComponent { walk(root, inherited: [], marker: false, blocked: false) }

    /// `blocked`: a block above keeps its old layout although it holds floats, and this one is in its
    /// formatting context: it cannot know them.
    private static func walk(_ box: IRComponent, inherited: [IRProperty], marker: Bool, blocked: Bool) -> IRComponent {
        guard let children = box.children, !children.isEmpty else { return box }
        let merged = InheritedText.merge(own: box.properties, inherited: inherited)
        let down = InheritedText.inheritable(from: merged)
        func inside(_ blocked: Bool) -> IRComponent {
            box.withChildren(children.map {
                let apart = MarginCollapse.childIsFloated($0) || FloatFlowItems.isBox($0)
                return walk($0, inherited: down, marker: FloatFlowItems.showsMarker($0, in: box, inherited: down),
                            blocked: blocked && !apart)
            })
        }
        let out = inside(blocked)
        guard holdsFloat(out) else { return blocked ? out : FloatHangs.marked(out, merged: merged) }
        let answer = blocked ? .refused("blocked-ancestor") : claim(out, merged: merged, marker: marker)
        switch answer {
        case .claimed(let host): return host
        case .refused(let reason):
            _ = PropertyTracker.logOnce(key: "float-flow:\(reason):\(box.id)",
                                        message: "text beside a float: \(reason) — the block keeps its old layout")
            return blocked ? out : inside(true)
        }
    }

    /// A float among the children, or as the first content of an inline one.
    private static func holdsFloat(_ box: IRComponent) -> Bool {
        (box.children ?? []).contains { MarginCollapse.childIsFloated($0) || leadingFloat($0) != nil }
    }

    /// The block with its new children, or why it stays as it is.
    static func claim(_ box: IRComponent, merged: [IRProperty], marker: Bool = false) -> Answer {
        if let reason = refusal(box, merged) { return .refused(reason) }
        if marker, !FloatMarker.standsOutside(box, merged) || DirectionExtractor.extract(from: merged)?.direction == .rightToLeft {
            return .refused("marker-host")
        }
        // Shapes with a proven layout of their own keep it.
        if FloatAvoidPlan.shape(box, containerProperties: merged) != nil || FloatClearance.resolve(box) != nil {
            return .refused("other-plan")
        }
        let down = InheritedText.inheritable(from: merged)
        // A placed child is drawn over the box from its insets, whatever the lines do.
        let placed = (box.children ?? []).filter(ComponentRenderer.isOutOfFlow)
        guard let children = blocks(box, inherited: down) else { return .refused("line") }
        for child in children {
            if let reason = FloatFlowItems.refusal(child, inherited: down) { return .refused(reason) }
        }
        guard let first = children.firstIndex(where: MarginCollapse.childIsFloated) else { return .refused("no-float") }
        guard children.dropFirst(first).contains(where: { !MarginCollapse.childIsFloated($0) }) else {
            // Nothing but floats: the rows are the calculator's when they need more than one line (§9.5.1 rule 7).
            // An inline-block without a width is as wide as they are together.
            let hugs = MarginCollapse.rawDisplayKeyword(box) == "INLINE_BLOCK" && !box.properties.contains { $0.type == "Width" }
            // Wave 64: also below a heading. One float there needs no rows.
            guard children.count - first > 1, !hugs else { return .refused("only-floats") }
            // Words before them stand in a line made here, which only a host draws.
            let own = Set((box.children ?? []).map(\.id))
            guard !children.allSatisfy({ own.contains($0.id) }) else {
                return .claimed(box.withMeta { ($0.floatFlow, $0.floatsCleared) = (.onlyFloats, box.pseudos != nil) })
            }
            return .claimed(hosted(box, children + placed))
        }
        return .claimed(hosted(box, children + placed))
    }

    /// `box` with the blocks and lines made here in place of its own content.
    private static func hosted(_ box: IRComponent, _ children: [IRComponent]) -> IRComponent {
        let host = IRComponent(id: box.id, name: box.name, properties: box.properties, selectors: box.selectors,
                               media: box.media, children: children, slot: box.slot, text: nil,
                               pseudos: FloatClearfix.dropped(box.pseudos), meta: (box.meta ?? IRMeta()).with {
                                   ($0.runs, $0.textStyles, $0.floatFlow, $0.floatsCleared) = (nil, nil, .host, box.pseudos != nil)
                               }, variables: box.variables)
        return host
    }

    static func refusal(_ box: IRComponent, _ merged: [IRProperty]) -> String? {
        let display = MarginCollapse.rawDisplayKeyword(box) ?? "BLOCK"
        guard ["BLOCK", "FLOW_ROOT", "LIST_ITEM", "INLINE_BLOCK", "TABLE_CELL"].contains(display),
              !InlineTagShrinkToFit.isInlineLevel(box) || display != "BLOCK" else { return "display" }
        let word = { (type: String) in ValueExtractors.normalize(ValueExtractors.extractKeyword(merged.last { $0.type == type }?.data)) }
        if !["", "HORIZONTAL_TB"].contains(word("WritingMode")) { return "vertical" }
        // Wave 60 (round 7): a right-to-left block is the same picture seen in a mirror (FloatMirror).
        let cuts: Set<String> = ["ColumnCount", "ColumnWidth", "TextOverflow", "LineClamp", "MaxLines"]
        if let cut = box.properties.first(where: { cuts.contains($0.type) }) { return cut.type }
        if box.selectors?.isEmpty == false || box.media?.isEmpty == false { return "selectors" }
        if FloatClearfix.dropped(box.pseudos) != nil { return "pseudo-content" }
        // Its place would be in a line that is not made yet.
        if (box.children ?? []).contains(where: { ComponentRenderer.isOutOfFlow($0) && !LineFold.hasInset($0) }) { return "absolute-child" }
        return nil
    }

    // MARK: - Children

    /// Floats and blocks as they are, and an anonymous block around each line; nil when a line cannot be made.
    private static func blocks(_ box: IRComponent, inherited: [IRProperty]) -> [IRComponent]? {
        let children = box.children ?? []
        var runs = box.meta?.runs ?? []
        if runs.isEmpty {
            guard (box.text ?? "").allSatisfy(\.isWhitespace) else { return nil }        // its place is not known
            runs = AnonymousLine.runs(children)
        }
        var out: [IRComponent] = [], line: [IRRun] = [], members: [IRComponent] = [], next = 0
        func close() -> Bool {
            defer { (line, members) = ([], []) }
            let kept = AnonymousLineCut.trimmed(line)
            guard !kept.isEmpty else { return true }
            guard let made = self.line(box, kept, members, index: out.count, inherited: inherited) else { return false }
            out.append(made)
            return true
        }
        for run in runs {
            guard let key = run.child else { line.append(run); continue }
            guard next < children.count, children[next].name == key || children[next].id == key else { return nil }
            var child = children[next]
            next += 1
            if ComponentRenderer.isOutOfFlow(child) { continue }
            if AnonymousLine.isBreak(child), let clear = child.properties.last(where: { $0.type == "Clear" }), !FloatClear.extract([clear]).isEmpty {
                // `<br clear="all">`: the line ends, and the next one starts below the floats (§9.5.2).
                let alone = AnonymousLineCut.trimmed(line).isEmpty
                guard close() else { return nil }
                // On a line of its own it is as high as an empty line.
                if alone { out.append(block(box, emptyLine(inherited), index: out.count)) }
                out.append(block(box, clear, index: out.count))
                continue
            }
            if MarginCollapse.childIsFloated(child), !AnonymousLineCut.trimmed(line).isEmpty {
                // A float behind words of its line stands on that line (§9.5.1 rule 8): in front of the block, with its place.
                guard let behind = letters(line, members, inherited: inherited, lang: box.meta?.lang) else { return nil }
                out.append(child.withMeta { $0.floatBehind = behind })
                continue
            }
            if MarginCollapse.childIsFloated(child) || !BlockMarginRun.isInline(child, MarginCollapse.rawDisplayKeyword(child)) {
                guard close() else { return nil }
                out.append(child)
                continue
            }
            if let (float, rest) = leadingFloat(child) {
                guard AnonymousLineCut.trimmed(line).isEmpty, close() else { return nil }
                out.append(float)
                child = rest
            }
            line.append(run)
            members.append(child)
        }
        return close() && next == children.count ? out : nil
    }

    /// How many letters of the folded line stand before a float; the space that ends them is not one.
    private static func letters(_ line: [IRRun], _ members: [IRComponent], inherited: [IRProperty], lang: String?) -> Int? {
        let runs = AnonymousLineCut.trimmed(line)
        guard !members.isEmpty else { return runs.compactMap(\.text).joined().count }
        if let fold = InlineRunFlow.fold(runs: runs, children: members, totalChildCount: members.count,
                                         containerProperties: inherited, containerLang: lang) { return fold.text.count }
        return LineFold.fold(AnonymousLine.line(members[0], children: members, text: nil, runs: runs, lang: lang),
                             children: members, properties: inherited, font: .asked)?.text.count
    }

    /// What a `<br clear>` leaves: an empty block that only clears, or an empty line.
    private static func block(_ box: IRComponent, _ property: IRProperty, index: Int) -> IRComponent {
        IRComponent(id: "\(box.id)#clear\(index)", name: "\(box.name)#clear\(index)",
                    properties: [IRProperty(type: "Display", data: .string("BLOCK")), property], selectors: nil, media: nil,
                    children: nil, slot: nil, text: nil, pseudos: nil, meta: IRMeta(sourceTag: "div"))
    }

    /// The height of a line without letters (CSS 2.1 §10.8.1, the strut).
    private static func emptyLine(_ inherited: [IRProperty]) -> IRProperty {
        let text = StyleBuilder.build(from: inherited).text
        let size = text.fontSize ?? 16
        let height = ComponentRenderer.effectiveLineHeight(declared: text.lineHeight, declaredNormal: text.lineHeightIsNormal,
                                                           fontSizePx: size, wptCaptureMode: true)
            ?? LineBoxMetrics.contentHeight(fontSizePx: size, design: text.fontDesign, faceName: text.fontFaceName)
        return IRProperty(type: "Height", data: .object(["px": .double(Double(height))]))
    }

    /// The anonymous block around one line. `text-indent` is for the first line of the box (css-text-3 §7.1).
    private static func line(_ box: IRComponent, _ runs: [IRRun], _ members: [IRComponent], index: Int,
                             inherited: [IRProperty]) -> IRComponent? {
        let named = IRComponent(id: "\(box.id)#float\(index)", name: "\(box.name)#float\(index)", properties: [], selectors: nil, media: nil,
                                children: nil, slot: nil, text: nil, pseudos: nil, meta: nil)
        let lang = box.meta?.lang, styled = box.meta?.textStyles?.isEmpty == false
        guard members.isEmpty else {
            if styled { return nil }                          // the ranges count letters of the whole text
            if AnonymousLine.folds(members, runs, inherited, lang) {
                return AnonymousLine.line(named, children: members, text: nil, runs: runs, lang: lang)
            }
            guard runs.allSatisfy({ $0.child != nil || $0.text?.allSatisfy(\.isWhitespace) == true }),
                  BoxLine.groups(members) != nil else { return nil }
            return AnonymousLine.line(named, children: members, text: nil, runs: nil, lang: lang)
        }
        let text = runs.compactMap(\.text).joined()
        let line = AnonymousLine.line(named, children: nil, text: text, runs: nil, lang: lang)
        guard styled || box.meta?.decorations?.isEmpty == false else { return line }
        guard let whole = box.text, whole.hasPrefix(text) || whole == text else { return styled ? nil : line }
        let ranged = TextRanges.taken(line.meta, from: box)
        return IRComponent(id: line.id, name: line.name, properties: line.properties, selectors: nil, media: nil, children: nil,
                           slot: nil, text: text, pseudos: nil, meta: TextRanges.cut(ranged, to: text.utf16.count))
    }

    /// A float that is the first content of an inline element, and the element without it.
    private static func leadingFloat(_ box: IRComponent) -> (IRComponent, IRComponent)? {
        // An inline-block keeps its floats to itself (§9.4.1).
        guard BlockMarginRun.isInline(box, MarginCollapse.rawDisplayKeyword(box)), !FloatFlowItems.isInlineBlock(box), let first = box.children?.first, box.pseudos == nil,
              box.meta?.textStyles?.isEmpty != false else { return nil }
        var runs = box.meta?.runs ?? []
        if let at = runs.firstIndex(where: { $0.child != nil || $0.text?.allSatisfy(\.isWhitespace) != true }) {
            guard runs[at].child == first.name || runs[at].child == first.id else { return nil }
            runs.removeSubrange(0...at)
        } else if !(box.text ?? "").allSatisfy(\.isWhitespace) { return nil }
        guard MarginCollapse.childIsFloated(first) else { return nil }
        let rest = Array((box.children ?? []).dropFirst())
        // What the element hands down goes with the float.
        let own = Set(first.properties.map(\.type))
        let handed = InheritedText.inheritable(from: box.properties).filter { !own.contains($0.type) }
        let text = rest.isEmpty && !runs.isEmpty ? runs.compactMap(\.text).joined() : box.text
        return (first.withProperties(handed + first.properties),
                box.withContent(text: text, children: rest.isEmpty ? nil : rest, runs: rest.isEmpty || runs.isEmpty ? nil : runs))
    }
}

/// The empty generated box behind the floats of a container (`::after { content: ""; clear: both }`): a host
/// of FloatFlowLayout holds its floats without it.
enum FloatClearfix {

    static func dropped(_ pseudos: IRValue?) -> IRValue? {
        guard let bag = pseudos?.objectValue else { return pseudos }
        let kept = bag.filter { _, entry in !isClearfix(entry) }
        return kept.isEmpty ? nil : .object(kept)
    }

    private static func isClearfix(_ entry: IRValue) -> Bool {
        let raw = entry.objectValue
        let rules = raw?["properties"]?.objectValue ?? raw ?? [:]
        let word = { (key: String) in rules[key]?.stringValue?.lowercased().trimmingCharacters(in: .whitespaces) ?? "" }
        let content = word("content").trimmingCharacters(in: CharacterSet(charactersIn: "\"' "))
        // `content: "."` with no height, the form older pages use.
        let hidden = word("visibility") == "hidden" && ["0", "0px"].contains(word("height"))
        return ["both", "left", "right"].contains(word("clear")) && ["block", "table"].contains(word("display"))
            && (content.isEmpty || hidden)
    }
}
