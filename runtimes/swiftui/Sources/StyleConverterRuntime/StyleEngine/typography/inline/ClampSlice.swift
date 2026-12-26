//
//  ClampSlice.swift — wave 58 (lane L43)
//
//  css-break-3 §5.4 (`box-decoration-break: slice`, the initial value): an inline box that goes on to another line has no
//  margin, border or padding at the edge where it is broken. An element that the clamp cuts in its middle is such a box:
//  the rest of it stands on a line behind the clamp (css-overflow-4 §5 hides that line, it does not close the box). The
//  cut element was drawn with its end edge, and the marker stood behind that edge.
//  Twin of Compose typography/inline/ClampSlice.kt.
//

import Foundation

enum ClampSlice {

    /// The end edge of a left-to-right box, physical and logical longhands.
    private static let endEdge: Set<String> = [
        "MarginRight", "PaddingRight", "BorderRightWidth", "BorderRightStyle", "BorderRightColor",
        "MarginInlineEnd", "PaddingInlineEnd", "BorderInlineEndWidth", "BorderInlineEndStyle", "BorderInlineEndColor",
        // A cut edge has no round corners either.
        "BorderTopRightRadius", "BorderBottomRightRadius",
    ]

    /// `head`, the kept part of the inline element `kid` inside a line that is right-to-left when `rtl`, without its end edge when `rest` (what
    /// the clamp took away from it) holds something that stands on a line: a character that is no space, or a break.
    static func open(_ head: IRComponent, kid: IRComponent, rtl hostIsRtl: Bool, rest: String, breaks: Bool) -> IRComponent {
        // Spaces behind the cut hang or go (css-text-3 §4.1.2): alone they are no second fragment. Preserved spaces
        // behind a newline (`white-space: pre`) are one in Chrome; that shape keeps its edge here.
        let goesOn = breaks || rest.contains { !" \t\n\r".contains($0) }
        // `box-decoration-break: clone` keeps every edge on every fragment.
        let clones = ClampReads.keyword(kid.properties, "BoxDecorationBreak") == "clone"
        if !goesOn || clones { return head }
        let kept = head.properties.filter { !endEdge.contains($0.type) }
        if kept.count == head.properties.count { return head }
        // In a right-to-left line the broken edge is the left one. The caller resolves the direction of the host, an
        // inherited one too: say so and leave the box as it was.
        let rtl = hostIsRtl || ClampReads.keyword(kid.properties, "Direction") == "rtl"
        if rtl {
            _ = PropertyTracker.logOnce(key: "clamp-slice:rtl",
                                        message: "line-clamp: a cut right-to-left inline box keeps its end edge")
            return head
        }
        return head.withProperties(kept)
    }
}
