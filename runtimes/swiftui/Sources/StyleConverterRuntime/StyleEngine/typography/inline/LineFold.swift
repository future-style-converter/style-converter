//
//  LineFold.swift
//  StyleEngine/typography/inline — wave 60 (text-and-box-do-not-share-a-line,
//  one-refused-member-breaks-the-sentence).
//
//  The second paragraph fold. InlineRunFlow asks whether EVERY member can be drawn
//  exactly and refuses the line else; the line then fell apart into blocks. This one
//  is asked when that one refused: it walks the same runs, at any depth, and always
//  keeps the sentence:
//    - a picture, a control or an inline-block stands on the line as one piece (LineAtom);
//    - a declaration that is not understood is dropped alone (LenientMember);
//    - every level of nested members keeps its own box (MemberBox).
//
//  nil, and the old drawing stays: a vertical line, a float, a block or an unplaced
//  out-of-flow box among the children, a run that names no child, text with
//  only `<br>` (its stack is right), right-to-left letters inside `unicode-bidi`.
//
//  Twin: typography/inline/LineFold.kt on Compose.
//

import SwiftUI

struct LineFold {

    /// The measured box of a child with what it inherits; the caller lays it out.
    typealias Measure = (IRComponent, [IRProperty], LineAtom.Font) -> LineAtom.Box

    /// For a caller that only asks whether there is a line.
    static let unmeasured: Measure = { _, _, _ in LineAtom.Box(width: 1, up: 1, down: 0) }

    private let measure: Measure
    private let font: LineAtom.Font
    private let host: [IRProperty]
    private let rtl: Bool

    private var out = ""
    private var spans: [InlineRunFlow.Span] = []
    private var lines: [DecorationColorOps.DecorationLine] = []
    private var boxes: [MemberBox?] = []
    private var items: [LineAtom.Item] = []
    /// Room before the next piece: the left sides of the members that open there.
    private var lead: CGFloat = 0
    private var glyphMembers = 0
    /// The names of the placed children.
    private var away: Set<String> = []
    /// `white-space: pre` and the like keep every space.
    private var keeps = false

    private init(measure: @escaping Measure, font: LineAtom.Font, host: [IRProperty], rtl: Bool) {
        (self.measure, self.font, self.host, self.rtl) = (measure, font, host, rtl)
    }

    static func fold(_ component: IRComponent, children: [IRComponent], properties: [IRProperty], font: LineAtom.Font,
                     measure: Measure = LineFold.unmeasured) -> InlineRunFlow.Folded? {
        withoutActuallyEscaping(measure) { measure in
            guard let runs = component.meta?.runs, !runs.isEmpty, !children.isEmpty,
                  WritingModeExtractor.extract(from: properties)?.isVertical != true else { return nil }
            // A placed child is drawn over the box; one without an inset would need its place in the line.
            let away = (component.children ?? []).filter(ComponentRenderer.isOutOfFlow)
            guard away.allSatisfy(hasInset) else { return nil }
            var walk = LineFold(measure: measure, font: font, host: properties, rtl: MemberSideSpace.isRightToLeft(properties))
            walk.away = Set(away.flatMap { [$0.name, $0.id] })
            walk.keeps = TextAmongBlocks.preservesSpaces(properties)
            let ok = walk.walk(runs, children, styles: component.meta?.textStyles, own: component.text, style: .init(),
                               inherited: InheritedText.inheritable(from: properties), textCase: .lenient(properties), unbroken: nil)
            guard ok, walk.glyphMembers > 0 || !walk.items.isEmpty else { return nil }
            return walk.finished(properties)
        }
    }

    /// Does a member have something the exact fold loses without a word (its bold and slanted pieces, its emphasis marks)?
    static func isBetter(_ children: [IRComponent]) -> Bool {
        children.contains { $0.meta?.textStyles?.isEmpty == false || EmphasisMark.of($0.properties) != nil }
    }

    /// Text in an inline element of any tag (`<label>`, an inline `<li>`), or of one with a declaration the exact
    /// fold refuses. A `mark` without a colour on the wire keeps its old place: its ink is not known (InheritedInk).
    static func takes(_ child: IRComponent) -> Bool {
        let display = MarginCollapse.rawDisplayKeyword(child)
        guard display == nil || display == "INLINE", BlockMarginRun.isInline(child, display), !LineAtom.isAtom(child),
              !ComponentRenderer.isOutOfFlow(child), !MarginCollapse.childIsFloated(child),
              child.properties.contains(where: { $0.type == "Color" })
                || !InheritedInk.withheld(inheritedOnly: true, wptCapture: true, sourceTag: child.meta?.sourceTag) else { return false }
        // One that holds a placed box (a bar under the active tab) stands on the line as one piece.
        // Wave 60: so does one whose generated box is a placed one, in a row of links that have none.
        return inside(child) != .block && (child.pseudos == nil || PositionedPseudo.holdsOnlyPlaced(child)) && hasText(child)
    }

    static func hasText(_ box: IRComponent) -> Bool {
        box.text?.isEmpty == false || box.meta?.runs?.isEmpty == false || (box.children ?? []).contains(where: hasText)
    }

    static func hasInset(_ child: IRComponent) -> Bool {
        child.properties.contains { ["Top", "Right", "Bottom", "Left", "InsetInlineStart", "InsetInlineEnd"].contains($0.type) }
    }

    private mutating func finished(_ properties: [IRProperty]) -> InlineRunFlow.Folded? {
        while !keeps, out.last == " " { trimLast() }
        // A line break that ends the block makes no line behind it (css-text-3 §4.1.1).
        if keeps, out.last == "\n" { trimLast() }
        guard out.contains(where: { $0 != "\n" }) else { return nil }
        let hyphens = HyphensExtractor.extract(from: properties)?.mode
        return InlineRunFlow.Folded(text: out, adoptedHyphensMode: hyphens, droppedEmptyMembers: 0, spans: spans, lines: lines,
                                    boxes: boxes.compactMap { $0 }, cased: MemberCase.lenient(host) != .asWritten, items: items)
    }

    private mutating func trimLast() {
        out.removeLast()
        spans = spans.compactMap { s in
            guard s.end > out.count else { return s }
            guard s.start < out.count else { return nil }
            return InlineRunFlow.Span(start: s.start, end: out.count, style: s.style, statedLossTypes: s.statedLossTypes)
        }
        let limit = out.count
        boxes = boxes.map { box in
            guard var cut = box else { return nil }
            cut.end = min(cut.end, limit)
            return cut
        }
    }

    // MARK: - The walk

    private mutating func walk(_ runs: [IRRun], _ children: [IRComponent], styles: [IRTextStyle]?, own: String?,
                               style: InlineSpanRing.Style, inherited: [IRProperty], textCase: MemberCase, unbroken: String?) -> Bool {
        var next = 0, claimed = 0
        // `textStyles` counts in the box's own text, of which the text runs are the pieces.
        var offset = 0
        for run in runs {
            if let text = run.text {
                text16(text, from: offset, styles, style, inherited, textCase, unbroken)
                offset += text.utf16.count
                continue
            }
            guard let key = run.child else { return false }
            guard let at = children.indices.first(where: { $0 >= next && (children[$0].name == key || children[$0].id == key) }) else {
                // A placed child stands over the box, not in the line.
                if away.contains(key) { continue }
                return false
            }
            next = at + 1
            claimed += 1
            guard child(children[at], style, inherited, textCase, unbroken) else { return false }
        }
        return claimed == children.count
    }

    /// A text piece, cut where the box's own `textStyles` begin and end.
    private mutating func text16(_ text: String, from offset: Int, _ styles: [IRTextStyle]?, _ style: InlineSpanRing.Style,
                                 _ inherited: [IRProperty], _ textCase: MemberCase, _ unbroken: String?) {
        let units = Array(text.utf16)
        let inside = (styles ?? []).filter { $0.start < offset + units.count && $0.end > offset }
        let cuts = Set([0, units.count] + inside.flatMap { [max(0, $0.start - offset), min(units.count, $0.end - offset)] }).sorted()
        for (a, b) in zip(cuts, cuts.dropFirst()) {
            var piece = style
            for s in inside where s.start - offset <= a && s.end - offset >= b {
                let weight = piece.fontWeight ?? FontWeightExtractor.extract(from: inherited)?.numeric ?? 400
                if s.bolder { piece.fontWeight = PhraseStyles.bolder(weight) }
                if s.italic { piece.italic = true }
            }
            append(String(utf16CodeUnits: Array(units[a..<b]), count: b - a), piece, textCase, unbroken)
        }
    }

    private mutating func append(_ raw: String, _ style: InlineSpanRing.Style, _ textCase: MemberCase, _ unbroken: String?) {
        var text = textCase.apply(raw)
        // css-text-3 §4.1.1: a tab that is not kept is a space.
        if !keeps { text = text.replacingOccurrences(of: "\t", with: " ") }
        if let unbroken { text = UnbrokenMembers.unbroken(text, mode: unbroken) }
        // css-text-3 §4.1.1 and §4.1.2: one space, and none at the start of a line.
        if !keeps, out.isEmpty || out.hasSuffix(" ") || out.hasSuffix("\n") { text = String(text.drop { $0 == " " }) }
        guard !text.isEmpty else { return }
        emit(text, style)
    }

    private mutating func emit(_ text: String, _ style: InlineSpanRing.Style) {
        let start = out.count
        out += text
        var style = style
        (style.leadPx, lead) = (lead, 0)
        // Always a span inside a member: its last piece may get room behind it.
        if !style.isPlain || depth > 0 { spans.append(.init(start: start, end: out.count, style: style, statedLossTypes: [])) }
    }

    private var depth = 0
    /// How many `<q>` are open.
    private var quoteDepth = 0

    private mutating func child(_ child: IRComponent, _ style: InlineSpanRing.Style, _ inherited: [IRProperty],
                                _ textCase: MemberCase, _ unbroken: String?) -> Bool {
        let tag = child.meta?.sourceTag?.lowercased() ?? ""
        if tag == "br" || child.meta?.role == "line-break" {
            while !keeps, out.last == " " { trimLast() }
            out += "\n"
            return true
        }
        let display = MarginCollapse.rawDisplayKeyword(child)
        if display == "NONE" { return true }
        if MarginCollapse.childIsFloated(child) || ComponentRenderer.isOutOfFlow(child) { return false }
        if LineAtom.isAtom(child) { atom(child, style, inherited); return true }
        // `display: contents` has no box, its text is a member's.
        guard BlockMarginRun.isInline(child, display) || display == "CONTENTS" else { return false }
        switch Self.inside(child) {
        case .text: return member(child, style, inherited, textCase, unbroken)
        case .block: return false
        case .whole:
            _ = PropertyTracker.logOnce(key: "inline-member:as-box:\(tag)",
                                        message: "inline member: <\(tag)> holds a placed box; it stands on the line as one piece")
            atom(child, style, inherited)
            return true
        }
    }

    /// css-content-3 §2.4.2: the outer pair of `quotes`, the English one without it.
    /// A quotation in a quotation takes the next pair, and the last one when there are no more.
    private static func quotes(_ inherited: [IRProperty], _ q: IRComponent, depth: Int) -> (open: String, close: String) {
        let pairs = (inherited + q.properties).last { $0.type == "Quotes" }?.data["pairs"]?.arrayValue
        let pair = pairs.flatMap { $0.isEmpty ? nil : $0[min(depth, $0.count - 1)] }
        let usual = depth == 0 ? ("\u{201C}", "\u{201D}") : ("\u{2018}", "\u{2019}")
        return (pair?["open"]?.stringValue ?? usual.0, pair?["close"]?.stringValue ?? usual.1)
    }

    private enum Inside { case text, block, whole }

    /// Can the content of an inline element be taken apart into the line?
    private static func inside(_ box: IRComponent) -> Inside {
        // A generated text the span rewrite did not take (PseudoSpan).
        // Wave 60: one moved by `top: -3px` is moved whole; its place in the line stays (CSS 2.1 §9.4.3).
        var found = box.pseudos == nil && !RelativeMember.moves(box) ? Inside.text : .whole
        for kid in box.children ?? [] {
            let display = MarginCollapse.rawDisplayKeyword(kid)
            if display == "NONE" || LineAtom.isAtom(kid) { continue }
            // A float moves the lines beside it, which nothing here models (a drop cap): the box keeps its old path.
            if MarginCollapse.childIsFloated(kid) { return .block }
            if ComponentRenderer.isOutOfFlow(kid) { found = .whole; continue }
            guard BlockMarginRun.isInline(kid, display) || display == "CONTENTS" else { return .block }
            switch inside(kid) {
            case .block: return .block
            case .whole: found = .whole
            case .text: break
            }
        }
        return found
    }

    private mutating func atom(_ child: IRComponent, _ style: InlineSpanRing.Style, _ inherited: [IRProperty]) {
        let drawn = InlineOverhang.withoutZeroLine(child)
        var box = InlineOverhang.taken(from: measure(drawn ?? child, inherited, font), of: child)
        if drawn != nil { box = InlineOverhang.flat(box) }
        items.append(LineAtom.Item(component: drawn ?? child, inherited: inherited, box: box, at: out.count))
        var own = InlineSpanRing.Style()
        own.atom = box
        // A side of a member that opens before the box stands outside of it.
        (own.leadPx, lead) = (lead, 0)
        spans.append(.init(start: out.count, end: out.count + 1, style: own, statedLossTypes: []))
        out.append(LineAtom.mark)
    }

    private mutating func member(_ child: IRComponent, _ outer: InlineSpanRing.Style, _ inherited: [IRProperty],
                                 _ textCase: MemberCase, _ unbroken: String?) -> Bool {
        let runs = Self.runs(of: child)
        let cleaned = LenientMember.cleaned(child, host: inherited, hostPx: font.size)
        var style = InlineSpanRing.Style()
        if case .admitted(let read, _) = InlineSpanRing.admit(tag: cleaned.tag, properties: cleaned.properties,
                                                             hostProperties: inherited, foldOwned: true) { style = read }
        else { LenientMember.dropped("combination") }
        if let line = cleaned.tallLine { (style.own.line, style.own.tall) = (line, true) }
        if depth > 0 {
            if outer.shift != nil, style.shift != nil { style.shift = nil; LenientMember.dropped("VerticalAlign", "a shift in a shift") }
            style = InlineSpanRing.composeNested(outer: outer, nested: style) ?? style
        }
        let px = style.fontSizePx ?? (style.fontSizeEm ?? 1) * font.size
        if cleaned.middle, style.shift == nil {
            let raise = LenientMember.middleShift(line: font, memberPx: px)
            if raise != 0 { style.shift = .init(up: raise > 0, lengthPx: raise) }
        }
        var sides = MemberSideSpace.Space()
        if case .admitted(let read) = MemberSideSpace.of(cleaned.properties, hostProperties: inherited, fontPx: px) { sides = read }
        var box = rtl ? nil : MemberBox.of(cleaned.properties, style: style, fontPx: px)
        if box == nil, !rtl, style.background != nil {
            // The ground of an inline box is as high as its font, whatever the line is (CSS 2.1 §10.6.1).
            box = MemberBox(leadPx: 0, trailPx: 0, padTopPx: 0, padBottomPx: 0, borders: AllBordersConfig(),
                            background: style.background.map { Color(.sRGB, red: $0.r, green: $0.g, blue: $0.b, opacity: $0.a) },
                            radius: BorderRadiusConfig(), style: style)
        }
        if let mark = EmphasisMark.of(child.properties) {
            var marked = box ?? mark.box(count: 0)
            (marked.style, marked.mark) = (style, mark)
            box = marked
        }
        if box != nil { style.background = nil }
        // Margins stand outside of the box, border and padding inside.
        let margins = (left: sides.leadPx - (box?.leadPx ?? 0), right: sides.trailPx - (box?.trailPx ?? 0))
        let start = out.count, firstSpan = spans.count, before = lead + (box == nil ? 0 : margins.left)
        lead += sides.leadPx
        let boxAt = boxes.count, lineAt = lines.count
        boxes.append(nil)
        depth += 1
        glyphMembers += 1
        let down = InheritedText.inheritable(from: InheritedText.merge(own: cleaned.properties, inherited: inherited))
        let ownCase = MemberCase.lenient(child.properties, over: textCase)
        // `q` has its marks (HTML §15.3.4).
        let quoted = child.meta?.sourceTag?.lowercased() == "q" && child.pseudos == nil
        let marks = Self.quotes(inherited, child, depth: quoteDepth)
        if quoted {
            append(marks.open, style, .asWritten, nil)
            quoteDepth += 1
        }
        let ok = walk(runs, child.children ?? [], styles: child.meta?.textStyles, own: child.text, style: style,
                 inherited: down, textCase: ownCase, unbroken: cleaned.unbroken ?? unbroken)
        if quoted {
            quoteDepth -= 1
            append(marks.close, style, .asWritten, nil)
        }
        depth -= 1
        guard spans.count > firstSpan else {
            // Nothing in it: its sides still take room (CSS 2.1 §9.4.2).
            lead += sides.trailPx
            return ok
        }
        if box != nil {
            box?.start = start
            box?.end = out.count
            let first = spans[firstSpan].style
            // The left edge is counted from the first letter; a box on the line stands before its mark.
            box?.leadPx = first.leadPx + (first.atom?.width ?? 0) - before
            box?.trailPx = spans[spans.count - 1].style.trailPx + sides.trailPx - margins.right
            boxes[boxAt] = box
        }
        spans[spans.count - 1].style.trailPx += sides.trailPx
        var dressed = child.with(properties: cleaned.properties, children: nil)
        if !MemberDecorationLines.isWholeBox(child) {
            LenientMember.dropped("meta.decorations")
            dressed = dressed.withoutDecorations()
        }
        lines.insert(contentsOf: MemberDecorationLines.lines(of: dressed, style: style, start: start, end: out.count), at: lineAt)
        return ok
    }

    /// The member's own line: its runs, or its text, or its children one after the other.
    private static func runs(of member: IRComponent) -> [IRRun] {
        let children = member.children ?? []
        if let runs = member.meta?.runs, !runs.isEmpty { return runs }
        return children.isEmpty ? [IRRun(text: member.text ?? "")] : AnonymousLine.runs(children)
    }
}

private extension IRComponent {
    /// Without the wire's list of lines, whose places count in the member's own text.
    func withoutDecorations() -> IRComponent {
        IRComponent(id: id, name: name, properties: properties, selectors: selectors, media: media, children: children,
                    slot: slot, text: text, pseudos: pseudos, meta: meta?.with { $0.decorations = nil }, variables: variables)
    }
}
