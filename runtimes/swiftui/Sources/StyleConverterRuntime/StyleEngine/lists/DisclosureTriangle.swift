//
//  DisclosureTriangle.swift
//  StyleEngine/lists — wave 59 (L6): the triangle of a `<summary>`.
//  BYTE-PARALLEL TWIN of Compose's DisclosureTriangle.kt — same rules, same pins.
//
//  A browser paints `disclosure-closed` / `disclosure-open` as a filled shape and
//  not as a letter, so that it looks the same in every font. Measured in Chrome at
//  160px, line-height 1.25 and 2: 105.6px high (.66em), 91px wide (its height
//  times .866), standing on the baseline, and the text starts .4em behind it. The
//  glyph U+25B8 is half as wide and its room is 4px short at 16px.
//
//  The room is white space in front of the text (ListMarkerLinePlacement), so the
//  first line breaks where it should; the shape is laid over it.
//

import SwiftUI

enum DisclosureTriangle {

    /// The two shapes, by the marker text ListMarkerString gives them.
    static let closed = "\u{25B8}\u{00A0}"
    static let open = "\u{25BE}\u{00A0}"

    /// 1.0625em of white space: an en space and two no-break spaces in Inter.
    static let room = "\u{2002}\u{00A0}\u{00A0}"

    /// Side of the shape's box and its depth, in em.
    static let side: CGFloat = 0.66
    static let depth: CGFloat = 0.866

    /// Is `marker` painted as a shape on this line? A right-to-left or a vertical
    /// line turns the shape; those keep the glyph.
    static func isPainted(_ marker: String, properties: [IRProperty]) -> Bool {
        guard marker == closed || marker == open else { return false }
        // An author's own string marker "▸ " is text and stays a glyph.
        let type = properties.last { $0.type == "ListStyleType" }
        guard ValueExtractors.extractKeyword(type?.data)?.lowercased().hasPrefix("disclosure") == true else { return false }
        if ListStyleUaRule.isRtl(properties) { return false }
        let mode = properties.last { $0.type == "WritingMode" }
        let name = ValueExtractors.extractKeyword(mode?.data)?.uppercased() ?? "HORIZONTAL_TB"
        return name.hasPrefix("HORIZONTAL")
    }
}

/// The filled shape, in a box of its own size.
private struct DisclosureShape: Shape {
    let isOpen: Bool

    func path(in rect: CGRect) -> Path {
        var path = Path()
        path.move(to: rect.origin)
        if isOpen {
            path.addLine(to: CGPoint(x: rect.maxX, y: rect.minY))
            path.addLine(to: CGPoint(x: rect.midX, y: rect.maxY))
        } else {
            path.addLine(to: CGPoint(x: rect.maxX, y: rect.midY))
            path.addLine(to: CGPoint(x: rect.minX, y: rect.maxY))
        }
        path.closeSubpath()
        return path
    }
}

/// Lays the shape over the room at the start of the first line; the identity for
/// every component whose text does not start with that room.
struct DisclosureTriangleModifier: ViewModifier {
    /// The own marker of the item and the text the line really starts with.
    let marker: String
    let prefix: String
    let fontSizePx: CGFloat
    let color: Color

    @ViewBuilder
    func body(content: Content) -> some View {
        if prefix == DisclosureTriangle.room {
            let isOpen = marker == DisclosureTriangle.open
            let side = DisclosureTriangle.side * fontSizePx
            let depth = DisclosureTriangle.depth * side
            // A shape has no text: its bottom edge is its baseline.
            content.overlay(alignment: Alignment(horizontal: .leading, vertical: .firstTextBaseline)) {
                DisclosureShape(isOpen: isOpen)
                    .fill(color)
                    .frame(width: isOpen ? side : depth, height: isOpen ? depth : side)
                    .accessibilityHidden(true)
            }
        } else {
            content
        }
    }
}
