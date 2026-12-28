//
//  UAFieldSize.swift
//  StyleEngine/widgets — wave 60 (a-field-ignores-its-size-attribute,
//  a-search-row-does-not-grow-its-field).
//
//  Two reasons for a native control to be drawn at another size than its own:
//    - `<input size="8">` is eight letters wide (HTML §15.5.4). Chrome counts 7px a letter
//      in the control font and the 5px its widest letter is wider, and adds 8px of border and
//      padding: 153px for the 20 of a field without the attribute, 69px for 8, 83px for 10;
//    - in a flex row the control has the width the row gave it (css-flexbox-1 §9.7) and, when
//      its line is higher, the line's height (§9.4).
//
//  Twin: widgets/UAFieldSize.kt on Compose.
//

import CoreGraphics
import Foundation

enum UAFieldSize {

    /// The types the attribute counts for (HTML §4.10.5.1): not a number or a date.
    private static let sized: Set<String> = ["", "text", "search", "tel", "url", "email", "password"]

    /// Letters asked for, or nil for the browser's 20.
    static func letters(_ attrs: IRAttrs?) -> Int? {
        guard sized.contains(attrs?.type?.lowercased() ?? ""), let count = attrs?.size.flatMap({ Int($0) }), count > 0 else { return nil }
        return count
    }

    /// The words' room: 7px a letter in the 13.333px control font, and what its widest letter is wider than that.
    static func content(_ letters: Int) -> CGFloat { 7 * CGFloat(letters) + 5 }

    /// The room of a control on a line of controls: a field or a mark of another size than the browser's is measured.
    static func atomSpec(_ spec: UAWidgetIntrinsics.AtomSpec, _ child: IRComponent) -> UAWidgetIntrinsics.AtomSpec {
        let kind = UAWidgetsResolve.resolve(component: child, properties: child.properties)?.kind
        let mark = kind.map { UAWidgetView.markScale($0, child.properties) != 1 } ?? false
        let bar = kind.map(isBar) == true && child.properties.contains { $0.type == "Width" }
        guard mark || bar || (kind == .textfield && letters(child.meta?.attrs) != nil) else { return spec }
        return .init(fixedWpx: nil, fixedHpx: mark ? nil : spec.fixedHpx, descentPx: spec.descentPx,
                     marginStartPx: spec.marginStartPx, marginEndPx: spec.marginEndPx)
    }

    static func width(_ attrs: IRAttrs?) -> CGFloat? {
        letters(attrs).map { content($0) + 8 }
    }

    /// The box of a control the flex row sized: `width` and `height` are what the row handed down.
    /// The three bars stretch with a declared `width` (HTML Rendering §15.5): nothing else in them has a size.
    static func isBar(_ kind: UAWidgetsGeometry.Kind) -> Bool { kind == .range || kind == .progress || kind == .meter }

    /// A bar whose width is a share of its container.
    static func isShare(_ kind: UAWidgetsGeometry.Kind, _ properties: [IRProperty]) -> Bool {
        isBar(kind) && properties.last { $0.type == "Width" }?.data["type"]?.stringValue == "percentage"
    }

    static func itemBox(_ spec: UAWidgetsGeometry.Spec, _ properties: [IRProperty], width: CGFloat?, height: CGFloat?,
                        natural: (w: CGFloat, h: CGFloat)) -> CGSize? {
        func own(_ type: String) -> CGFloat? {
            guard isBar(spec.kind) else { return nil }
            return ValueExtractors.extractPx(properties.last { $0.type == type }?.data).map { CGFloat($0) }
        }
        let width = width ?? own("Width"), height = height ?? own("Height")
        guard width != nil || height != nil, UAControlStretch.handles(spec.kind) else { return nil }
        // A border or padding of the author is painted around the control, which keeps its own size.
        guard !properties.contains(where: { $0.type.hasPrefix("Padding") || $0.type.hasPrefix("Border") }) else { return nil }
        let box = CGSize(width: width ?? natural.w, height: height ?? natural.h)
        return box == CGSize(width: natural.w, height: natural.h) ? nil : box
    }
}
