//
//  BackdropRoot.swift
//  StyleEngine/effects/backdrop — wave 59 (lane L4).
//
//  The BACKDROP ROOT (filter-effects-2 §2.1). A backdrop filter sees the page
//  only up to its nearest ancestor with a filter, an opacity, a mask, a
//  clip-path or a blend mode (or a `will-change` naming one of them). Behind
//  that ancestor's own paint there is nothing: transparent, not the page.
//
//  In pass A such an element hands its finished content, without its own
//  effects, to the collector. The host draws each one alone on an empty canvas,
//  at its place (`capture`), and the backdrop elements below read that picture
//  instead of the page.
//
//  THIS FILE IS A TWIN of effects/backdrop/BackdropRoot.kt (Compose).
//

import SwiftUI

enum BackdropRootRule {

    private static let willChange: Set<String> = [
        "filter", "backdrop-filter", "opacity", "mask", "mask-image",
        "mask-border", "clip-path", "mix-blend-mode",
    ]

    /// Do the declarations make the element a backdrop root? A `backdrop-filter`
    /// does so too in the specification; it is left out here because pass A
    /// leaves the content of such an element away (no page of the corpus nests two).
    static func establishes(_ properties: [IRProperty]) -> Bool {
        properties.contains { p in
            switch p.type {
            case "Opacity":
                guard let alpha = p.data["alpha"]?.doubleValue else { return false }
                return alpha < 1
            case "Filter", "MaskImage":
                guard case .array(let list) = p.data else { return false }
                return !list.isEmpty
            case "ClipPath":
                if case .object(let o) = p.data { return o["type"]?.stringValue != "none" }
                return false
            case "MixBlendMode":
                let mode = p.data.stringValue?.uppercased()
                return mode != nil && mode != "NORMAL"
            case "WillChange":
                guard case .array(let list) = p.data else { return false }
                return list.contains { willChange.contains($0["name"]?.stringValue?.lowercased() ?? "") }
            default:
                return false
            }
        }
    }
}

/// Collects the backdrop roots of one document during pass A.
public final class BackdropRootCollector {
    private struct Entry {
        let view: AnyView
        let environment: EnvironmentValues
        let frame: CGRect
    }
    private var entries: [String: Entry] = [:]

    public init() {}

    /// Called while the pass is laid out; the last layout of an element counts.
    fileprivate func note(_ id: String, view: AnyView, environment: EnvironmentValues, frame: CGRect) {
        entries[id] = Entry(view: view, environment: environment, frame: frame)
    }

    /// One transparent picture per root, on a canvas of the size of the page's.
    @MainActor
    public func capture(canvas: CGSize, scale: CGFloat,
                        render: (AnyView) -> CGImage?) -> [String: BackdropPlate] {
        var plates: [String: BackdropPlate] = [:]
        for (id, entry) in entries {
            var env = entry.environment
            // The roots inside this one have reported themselves already.
            env.backdropRootCollector = nil
            let alone = entry.view
                .environment(\.self, env)
                .frame(width: entry.frame.width, height: entry.frame.height)
                .offset(x: entry.frame.minX, y: entry.frame.minY)
                .frame(width: canvas.width, height: canvas.height, alignment: .topLeading)
                // One inked row below the canvas, cut off again: for a view that draws
                // nothing at all ImageRenderer returns the pixels of an EARLIER picture.
                .padding(.bottom, 1)
                .background(alignment: .bottom) { Color.black.frame(height: 1) }
            let whole = CGRect(x: 0, y: 0, width: canvas.width * scale, height: canvas.height * scale)
            guard let image = render(AnyView(alone))?.cropping(to: whole) else {
                PropertyTracker.logOnce(key: "Backdrop[root-not-captured]",
                                        message: "backdrop root \(id): no picture, its descendants read the page")
                continue
            }
            plates[id] = BackdropPlate(image: image, scale: scale, opaque: false,
                                       origin: entry.frame.origin)
        }
        return plates
    }
}

private struct BackdropRootCollectorKey: EnvironmentKey {
    static let defaultValue: BackdropRootCollector? = nil
}

private struct BackdropRootPlatesKey: EnvironmentKey {
    static let defaultValue: [String: BackdropPlate] = [:]
}

private struct BackdropRootAboveKey: EnvironmentKey {
    static let defaultValue: BackdropPlate? = nil
}

public extension EnvironmentValues {
    /// Set by the host for pass A only.
    var backdropRootCollector: BackdropRootCollector? {
        get { self[BackdropRootCollectorKey.self] }
        set { self[BackdropRootCollectorKey.self] = newValue }
    }
    /// Set by the host for pass B only.
    var backdropRootPlates: [String: BackdropPlate] {
        get { self[BackdropRootPlatesKey.self] }
        set { self[BackdropRootPlatesKey.self] = newValue }
    }
}

extension EnvironmentValues {
    /// Pass B: the picture of the nearest backdrop root above, nil for the page.
    var backdropRootAbove: BackdropPlate? {
        get { self[BackdropRootAboveKey.self] }
        set { self[BackdropRootAboveKey.self] = newValue }
    }
}

/// Attached INSIDE the element's own filter, clip and mask, which are not part
/// of the picture its descendants see.
private struct BackdropRootScope<Content: View>: View {
    let content: Content
    let id: String
    @Environment(\.self) private var environment

    var body: some View {
        if let collector = environment.backdropRootCollector {
            content.background(GeometryReader { geo -> Color in
                collector.note(id, view: AnyView(content), environment: environment,
                               frame: geo.frame(in: .named(BackdropCanvas.spaceName)))
                return Color.clear
            })
        } else if let plate = environment.backdropRootPlates[id] {
            content
                .environment(\.backdropRootAbove, plate)
                .coordinateSpace(name: BackdropCanvas.rootSpaceName)
        } else {
            content
        }
    }
}

extension View {
    /// Identity unless the element is a backdrop root (its cost is one check).
    @ViewBuilder
    func backdropRoot(_ isRoot: Bool, id: String) -> some View {
        if isRoot { BackdropRootScope(content: self, id: id) } else { self }
    }
}
