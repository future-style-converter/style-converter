//
//  LastBreak.swift
//  StyleEngine/typography/inline — wave 64.
//
//  A `<br>` ends its line and opens none (css-text-3 §5): `<b>Title</b><br>` before a
//  block is one line. SwiftUI draws an empty line behind a last line feed.
//  Twin: InlineRunFold.kt on Compose, where the merged text is closed.
//

enum LastBreak {

    /// `folded` without the line feed at its end; of two, one stays and is the empty line.
    static func cut(_ folded: InlineRunFlow.Folded) -> InlineRunFlow.Folded {
        guard folded.text.last == "\n", folded.text.count > 1 else { return folded }
        let text = String(folded.text.dropLast())
        let count = text.count
        var spans: [InlineRunFlow.Span] = []
        for span in folded.spans where span.start < count || span.end <= count {
            spans.append(InlineRunFlow.Span(start: span.start, end: min(span.end, count), style: span.style,
                                            statedLossTypes: span.statedLossTypes))
        }
        var boxes: [MemberBox] = []
        for box in folded.boxes {
            var cut = box
            cut.end = min(box.end, count)
            boxes.append(cut)
        }
        return InlineRunFlow.Folded(text: text, adoptedHyphensMode: folded.adoptedHyphensMode,
                                    droppedEmptyMembers: folded.droppedEmptyMembers, spans: spans, lines: folded.lines,
                                    boxes: boxes, cased: folded.cased, items: folded.items)
    }
}
