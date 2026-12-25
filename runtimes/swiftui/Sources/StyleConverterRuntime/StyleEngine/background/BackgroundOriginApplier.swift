//
//  BackgroundOriginApplier.swift
//  StyleEngine/background — Phase 4.
//
//  Identity on purpose: the origin has to reach the image paint itself (it
//  decides the tile size and anchor), so BackgroundOriginBox.swift applies it
//  through engineBackgroundImage. This link stays so the chain lists every
//  background longhand.
//

import SwiftUI

struct BackgroundOriginApplier: ViewModifier {
    let config: BackgroundOriginConfig?

    func body(content: Content) -> some View {
        // Identity — see file header.
        content
    }
}

extension View {
    func engineBackgroundOrigin(_ config: BackgroundOriginConfig?) -> some View {
        modifier(BackgroundOriginApplier(config: config))
    }
}
