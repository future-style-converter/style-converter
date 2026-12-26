//
//  BorderMiscApplier.swift
//  StyleEngine/borders/sides — Phase 5.
//
//  Identity modifier for the two keyword-only miscellaneous border
//  properties. We capture them in the config so the coverage report
//  stays honest, but iOS has no rendering obligation for either:
//    - `box-decoration-break` has no MODIFIER form — but it is not
//      unrendered: retro P2e replaced "a pagination hint; SwiftUI doesn't
//      fragment elements across pages", which stopped being the whole
//      story in wave 46 (lane Y3). iOS fragments in MULTICOL, and
//      MulticolCloneDecoration reads this very config
//      (`BorderMiscExtractor.extract(...)?.decorationBreak == .clone`) to
//      take ColumnsApplier.fragmentPlan's css-break-3 §5.4 clone branch —
//      re-declaring the child at each fragment's size — instead of the
//      §5.4 `slice` default FragmentGeometry paints. Page/print
//      fragmentation genuinely has no path.
//    - `border-boundary` is proposal-stage; nothing to do even on Web.
//
//  The applier emits a single log line per component so fixtures make
//  the "captured but deferred" status obvious in simulator output.
//

import SwiftUI

struct BorderMiscApplier: ViewModifier {
    let config: BorderMiscConfig?

    func body(content: Content) -> some View {
        // Nil / empty → true identity with no side effect.
        guard let cfg = config, cfg.hasAny else { return AnyView(content) }
        // Logging side-effect: SwiftUI's view body can run many times;
        // keep the log concise and single-line so it doesn't dominate
        // the simulator console.
        #if DEBUG
        print("[BorderMisc] deferred keywords captured: "
              + "decorationBreak=\(cfg.decorationBreak?.rawValue ?? "-") "
              + "borderBoundary=\(cfg.borderBoundary ?? "-")")
        #endif
        return AnyView(content)
    }
}

// View chain helper.
extension View {
    func engineBorderMisc(_ config: BorderMiscConfig?) -> some View {
        modifier(BorderMiscApplier(config: config))
    }
}
