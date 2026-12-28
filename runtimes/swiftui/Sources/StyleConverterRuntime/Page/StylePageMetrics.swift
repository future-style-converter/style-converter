//
//  StylePageMetrics.swift
//  Page — wave 60 (step 8): the numbers a page takes from the screen it is on.
//
//  The test pictures are compared at one device pixel per CSS px, whatever the
//  screen has: `reference`, the default everywhere, also outside a page. Only
//  `StylePage` asks for `device`. The one number it changes here is the width a
//  border is snapped to (BorderPixelSnap; css-values-4 §6.1.1). The Compose twin
//  also changes the metrics of `system-ui` text; here that font is Apple's own.
//

import SwiftUI

@_spi(Capture) public enum StylePageMetrics: Equatable {
    case reference, device
}

private struct StylePageMetricsKey: EnvironmentKey {
    static let defaultValue = StylePageMetrics.reference
}

extension EnvironmentValues {
    /// Set by StylePageRules from the page's geometry, read by ComponentRenderer.
    var stylePageMetrics: StylePageMetrics {
        get { self[StylePageMetricsKey.self] }
        set { self[StylePageMetricsKey.self] = newValue }
    }
}
