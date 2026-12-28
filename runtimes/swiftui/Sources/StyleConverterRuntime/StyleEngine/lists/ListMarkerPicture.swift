//
//  ListMarkerPicture.swift
//  StyleEngine/lists — wave 60, round 8.
//
//  `list-style-image` (css-lists-3 §3.3): the marker is the picture, in its natural size. It stands on the baseline of the
//  first line as an inline picture does, so a picture higher than the ascent makes the line taller and the text goes down
//  with it. Chrome leaves 7 px between an outside picture and the item (`kCMarkerPaddingPx`).
//
//  Twin: ListMarkerPicture.kt on Compose.
//

import SwiftUI

enum ListMarkerPicture {

    static let gap: CGFloat = 7

    /// The declared url: of the item, else of its list (it inherits). `none` is no url.
    static func url(_ item: IRComponent, list: [IRProperty]) -> String? {
        let said = item.properties.last { $0.type == "ListStyleImage" } ?? list.last { $0.type == "ListStyleImage" }
        guard let url = said?.data["url"]?.stringValue, !url.isEmpty else { return nil }
        return url
    }

    #if canImport(UIKit)
    /// The picture, or nil when it cannot be read: the marker of `list-style-type` stands then (§3.3).
    static func load(_ url: String) -> UIImage? {
        url.hasPrefix("data:") ? BackgroundURLImageResolver.image(for: url) : DocumentImageRegistry.shared.resolve(url)?.image
    }
    #endif

    #if canImport(UIKit)
    struct Plan { let item: IRComponent, picture: UIImage, start: CGFloat }

    /// The item with room for its picture, and where the picture starts; nil without one that can be read.
    static func plan(_ item: IRComponent, list: [IRProperty], position: ListMarkerPosition?) -> Plan? {
        guard let url = url(item, list: list), let picture = load(url) else { return nil }
        let first = baseline(InheritedText.merge(own: item.properties, inherited: list))
        let lower = lowered(item, drop(height: picture.size.height, baseline: first))
        guard position == .inside else { return Plan(item: lower, picture: picture, start: -picture.size.width - gap) }
        guard let inside = InsideSymbolMarker.plan(lower, advance: picture.size.width + gap, listProperties: list) else { return nil }
        return Plan(item: inside.item, picture: picture, start: inside.start)
    }
    #endif

    /// How far a picture of `height` px pushes the first baseline down, which stands `baseline` px under the line's top.
    static func drop(height: CGFloat, baseline: CGFloat) -> CGFloat { max(0, height - baseline) }

    #if canImport(UIKit)
    /// Where the baseline of the first line stands under its top. A `line-height` in px comes as `{"original": …}`,
    /// which the extractor does not read.
    static func baseline(_ properties: [IRProperty]) -> CGFloat {
        let size: CGFloat = StyleBuilder.build(from: properties.filter { $0.type == "FontSize" }).text.fontSize ?? 16
        let read: [IRProperty] = properties.map { prop in
            guard prop.type == "LineHeight",
                  let px = DynamicValueResolver.resolveLineHeightWire(prop.data, ownFontSizePx: Double(size)) else { return prop }
            return IRProperty(type: prop.type, data: .object(["px": .double(px)]))
        }
        var text = StyleBuilder.build(from: read).text
        InstalledNamedFonts.apply(to: &text, properties: properties, enabled: true)
        let height = ComponentRenderer.effectiveLineHeight(declared: text.lineHeight, declaredNormal: text.lineHeightIsNormal,
                                                           fontSizePx: size, wptCaptureMode: true)
        // Whole px, as the browser's font metrics are.
        let face: UIFont? = UIFont(name: text.fontFaceName ?? "Inter", size: size)
        let ascent: CGFloat = face?.ascender.rounded() ?? CGFloat(ListMarkerSymbolMetrics(fontSize: size).ascent)
        let descent: CGFloat = (-(face?.descender ?? 0)).rounded()
        let half: CGFloat = max(0, ((height ?? 0) - ascent - descent) / 2)
        return half.rounded(.down) + ascent
    }
    #endif

    /// `item` with its text `drop` px further down. A declared height keeps its end: the text hangs out of it.
    static func lowered(_ item: IRComponent, _ drop: CGFloat) -> IRComponent {
        guard drop > 0 else { return item }
        func px(_ type: String) -> CGFloat? { ValueExtractors.extractPx(item.properties.last { $0.type == type }?.data) }
        func length(_ type: String, _ px: CGFloat) -> IRProperty {
            IRProperty(type: type, data: .object(["type": .string("length"), "px": .double(Double(px))]))
        }
        let height = px("Height")
        var kept = item.properties.filter { $0.type != "PaddingTop" && ($0.type != "Height" || height == nil) }
        kept.append(length("PaddingTop", (px("PaddingTop") ?? 0) + drop))
        if let height { kept.append(length("Height", max(0, height - drop))) }
        return item.withProperties(kept)
    }
}
