//
//  RootTile.swift
//  StyleEngine/background — wave 64: the size of a page's background picture.
//  It is painted on the whole sheet, but measured with the box of <html>
//  (css-backgrounds-3 §2.11.2), which is as high as the content. Under a short
//  page that is less than the screen, and a gradient starts again below it.
//  Compose twin: RootTile.kt.
//

import SwiftUI

enum RootTile {
    /// `size` of `image` with its height counted from a root box `high` px high.
    /// A file without a height keeps its own (auto, cover).
    static func size(_ size: BackgroundSizeLayer?, of image: BackgroundImageLayer, high: CGFloat) -> BackgroundSizeLayer? {
        // A gradient has no size of its own: auto, cover and contain all fill the box (css-images-3 §3).
        var fills = true
        if case .url = image { fills = false }
        guard case .explicit(let w, let h)? = size else {
            return fills ? .explicit(w: .percent(100), h: .px(Double(high))) : size
        }
        switch h {
        case .px: return size
        case .percent(let share): return .explicit(w: w, h: .px(Double(high) * share / 100))
        case .text(let text):
            guard let px = LengthShare.px(text, of: high) else { return size }
            return .explicit(w: w, h: .px(Double(max(0, px))))
        case .auto: return fills ? .explicit(w: w, h: .px(Double(high))) : size
        }
    }
}

/// Says how high the page's content is, with the body's margins and paddings. Nothing on a page that does not ask.
struct RootHeightNote: ViewModifier {
    let asks: Bool
    @Binding var height: CGFloat?

    func body(content: Content) -> some View {
        if asks {
            content
                .background(GeometryReader { Color.clear.preference(key: RootHeightKey.self, value: $0.size.height) })
                .onPreferenceChange(RootHeightKey.self) { height = $0 > 0 ? $0 : nil }
        } else {
            content
        }
    }
}

private struct RootHeightKey: PreferenceKey {
    static let defaultValue: CGFloat = 0
    static func reduce(value: inout CGFloat, nextValue: () -> CGFloat) { value = max(value, nextValue()) }
}
