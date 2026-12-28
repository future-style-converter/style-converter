//
//  SelectArrow.swift
//  StyleEngine/widgets — wave 60.
//
//  The arrow of a drop-down with an author background or border. css-ui-4 §7.2 takes
//  the native frame away, not the arrow: Chrome draws it at the end of the box, over the
//  padding, in the colour of the text. StyledControl marks the box; the mark is a
//  declaration of this runtime, no document has it. Twin: widgets/SelectArrow.kt.
//

import SwiftUI

enum SelectArrow {

    /// Room Chrome keeps before the text, and behind it with the arrow, in css px.
    static let before = 4.0
    static let room = 11.0
    /// And above and below its line, unless a height is declared (measured: 18 px of line, 20 of box).
    static let around = 1.0

    private static let type = "RuntimeSelectArrow"
    static let mark = IRProperty(type: type, data: .null)

    static func isMarked(_ properties: [IRProperty]) -> Bool { properties.contains { $0.type == type } }

    /// `drawn`, the select as a plain box, with the room and the mark.
    static func added(to drawn: IRComponent) -> IRComponent {
        let sized = drawn.properties.contains { $0.type == "Height" }
        let more = ["PaddingLeft": before, "PaddingRight": room, "PaddingTop": sized ? 0 : around, "PaddingBottom": sized ? 0 : around]
        var out = drawn.properties.map { p -> IRProperty in
            guard let extra = more[p.type], let px = ValueExtractors.extractPx(p.data) else { return p }
            return IRProperty(type: p.type, data: DevolvedSelect.px(Double(px) + extra))
        }
        if !sized {
            // The drop-down has the line of its font, whatever the author says.
            out.removeAll { $0.type == "LineHeight" }
            out.append(IRProperty(type: "LineHeight", data: .object(["original": .string("normal")])))
        }
        return drawn.withProperties(out + [mark])
    }
}

/// Draws the arrow over the box it is attached to: 8 wide, 4 high, 3 px from the edge.
struct SelectArrowModifier: ViewModifier {
    let shown: Bool
    let ink: Color?

    @ViewBuilder
    func body(content: Content) -> some View {
        if shown {
            content.overlay {
                Canvas { context, size in
                    let end = size.width - 3, middle = size.height / 2
                    var path = Path()
                    path.move(to: CGPoint(x: end - 8, y: middle - 2))
                    path.addLine(to: CGPoint(x: end - 4, y: middle + 2))
                    path.addLine(to: CGPoint(x: end, y: middle - 2))
                    context.stroke(path, with: .color(ink ?? .black), lineWidth: 2)
                }
            }
        } else {
            content
        }
    }
}
