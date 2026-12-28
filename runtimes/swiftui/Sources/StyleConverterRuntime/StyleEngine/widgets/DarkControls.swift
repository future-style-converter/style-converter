//
//  DarkControls.swift
//  StyleEngine/widgets — wave 60, round 8.
//
//  css-color-adjust-1 §2.2: under `color-scheme: dark` the browser draws its own controls dark. The property is inherited;
//  StyledControl hands it to the controls. A list that also has `light` stays light, as the page itself is.
//
//  Twin: DarkControls.kt on Compose.
//

import Foundation

enum DarkControls {

    /// Is the used scheme of a box with these properties dark? Nil when it says nothing and inherits.
    static func isDark(_ properties: [IRProperty]) -> Bool? {
        guard let data = properties.last(where: { $0.type == "ColorScheme" })?.data else { return nil }
        let words = (data.arrayValue ?? [data]).map { ValueExtractors.normalize(ValueExtractors.extractKeyword($0)) }
        return words.contains("DARK") && !words.contains("LIGHT")
    }

    static let mark = IRProperty(type: "ColorScheme", data: .array([.string("DARK")]))

    /// Chrome's dark colour for one that its light controls are painted in; any other stays.
    static func ink(_ color: UInt32) -> UInt32 {
        switch color {
        case UAWidgetsGeometry.WHITE: return 0xFF3B3B3B
        case UAWidgetsGeometry.CHROME: return 0xFF6B6B6B
        case UAWidgetsGeometry.BORDER: return 0xFF858585
        case UAWidgetsGeometry.BLACK: return UAWidgetsGeometry.WHITE
        case UAWidgetsGeometry.ACCENT: return 0xFF99C8FF
        default: return color
        }
    }

    /// The browser's sheet for a control (StyledControl) in the same colours; its grays are written as shares of one.
    static func sheet(_ sheet: [IRProperty]) -> [IRProperty] {
        sheet.map { p in
            guard p.type.hasSuffix("Color"), let light = p.data["srgb"]?["r"]?.doubleValue else { return p }
            let level = UInt32((light * 255).rounded())
            let dark = Double(ink(0xFF000000 | level * 0x010101) & 0xFF) / 255
            let gray: IRValue = .object(["r": .double(dark), "g": .double(dark), "b": .double(dark)])
            return IRProperty(type: p.type, data: .object(["srgb": gray]))
        }
    }
}

extension UAWidgetOp {
    /// The same stroke in another ink.
    func inked(_ ink: (UInt32) -> UInt32) -> UAWidgetOp {
        switch self {
        case let .fillRect(x, y, w, h, c): return .fillRect(x: x, y: y, w: w, h: h, color: ink(c))
        case let .strokeRect(x, y, w, h, c): return .strokeRect(x: x, y: y, w: w, h: h, color: ink(c))
        case let .fillRRect(x, y, w, h, r, c): return .fillRRect(x: x, y: y, w: w, h: h, r: r, color: ink(c))
        case let .strokeRRect(x, y, w, h, r, c): return .strokeRRect(x: x, y: y, w: w, h: h, r: r, color: ink(c))
        case let .fillCircle(cx, cy, r, c): return .fillCircle(cx: cx, cy: cy, r: r, color: ink(c))
        case let .strokeCircle(cx, cy, r, c): return .strokeCircle(cx: cx, cy: cy, r: r, color: ink(c))
        case let .polyline(x1, y1, x2, y2, x3, y3, sw, c):
            return .polyline(x1: x1, y1: y1, x2: x2, y2: y2, x3: x3, y3: y3, sw: sw, color: ink(c))
        case let .label(text, x, baseline, size, mono, c):
            return .label(text: text, x: x, baseline: baseline, size: size, mono: mono, color: ink(c))
        }
    }
}
