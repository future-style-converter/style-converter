//
//  StylePageScreen.swift
//  Wave 60: draws a view as a screen shows it, scroller and all. ImageRenderer
//  cannot draw a scroll view, and this test process has no window to put one in:
//  SwiftUI's own test entry draws the hosting view without one.
//

import SwiftUI
import UIKit

@MainActor
final class StylePageScreen {
    let view: _UIHostingView<AnyView>
    private var time = 0.0

    init(_ content: some View, size: CGSize) {
        view = _UIHostingView(rootView: AnyView(content))
        resize(size)
    }

    func show(_ content: some View) {
        view.rootView = AnyView(content)
        settle()
    }

    /// The phone was turned: the same view in another size.
    func resize(_ size: CGSize) {
        view.frame = CGRect(origin: .zero, size: size)
        settle()
    }

    /// The first scroller in the view: the page's own.
    var scroller: UIScrollView? {
        func find(_ view: UIView) -> UIScrollView? {
            (view as? UIScrollView) ?? view.subviews.lazy.compactMap(find).first
        }
        return find(view)
    }

    func scroll(to y: CGFloat) {
        scroller?.contentOffset.y = y
        settle()
    }

    /// Scrolls and draws once: what a wrong or a late place needs a second frame for is seen here.
    func scrollInOneFrame(to y: CGFloat) {
        scroller?.contentOffset.y = y
        view.setNeedsLayout()
        view.layoutIfNeeded()
        time += 0.1
        view._renderForTest(interval: time)
    }

    private func settle() {
        for _ in 0..<4 {
            view.setNeedsLayout()
            view.layoutIfNeeded()
            time += 0.1
            view._renderForTest(interval: time)
            RunLoop.main.run(until: Date().addingTimeInterval(0.01))
        }
    }

    /// Positions, colours and text are those of the screen. What only the compositor
    /// draws is not: a white card with a shadow comes out black, and text between two
    /// pixels is softer. For such a page look at `.host`, drawn by ImageRenderer.
    func picture(scale: CGFloat = 1) -> UIImage {
        let format = UIGraphicsImageRendererFormat()
        format.scale = scale
        format.opaque = true
        format.preferredRange = .standard
        return UIGraphicsImageRenderer(size: view.bounds.size, format: format).image { context in
            UIColor.white.setFill()
            context.fill(view.bounds)
            view.layer.render(in: context.cgContext)
        }
    }
}
