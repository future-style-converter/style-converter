//
//  FontUnits.swift
//  Renderer — wave 61. What `ch`, `ex`, `cap`, `ic` and `lh` come to, and the root's
//  five (css-values-4 §6.1.1): one place for the pass over all lengths and for the
//  readers that see what the pass had to leave.
//
//  They are measured in the face that is painted, not in the first name of the list: a
//  box of `20ch` has to hold twenty of the digits that stand in it. An ideograph is one
//  em in every face that has some, and the fallback where there is none.
//
//  Not known, nil, and the unit stays as it was written: a face that a font file of the
//  document brings (the file is read after the document was composed; DynamicValueResolver
//  asks again when it is there), and a size or a line height that is not known.
//
//  Twin: core/renderer/FontUnits.kt on Compose.
//

import CoreText
import UIKit

final class FontUnits {

    /// Where the box stands.
    struct Host {
        /// A page (StylePageRules): installed families are painted, and text without a line height has the page's.
        /// Nil when the document was decoded without a word about it: units that differ wait for LateLengths.
        var isPage: Bool?
        /// Families with a font file of the document, lower case; nil once DocumentFontRegistry has them.
        var fontFiles: Set<String>? = []
        /// Under this key a decoder says that it reads a page.
        static let pageKey = CodingUserInfoKey(rawValue: "style-page")!
    }

    /// The declarations that say which face and which line; what a box hands to its children.
    static let types: Set<String> = [
        "FontFamily", "FontWeight", "FontStyle", "FontStretch", "LineHeight", "WritingMode", "TextOrientation",
    ]

    /// The font size, nil when it is not known: no unit of the font is then.
    private let size: Double?
    private var px: Double { size ?? .nan }
    private let style: [IRProperty]
    private let host: Host
    /// On `line-height` itself `lh` is the parent's.
    private let around: FontUnits?

    /// - Parameter style: the declarations of `types` that hold here, inherited ones too; others do no harm.
    init(px: Double?, style: [IRProperty] = [], host: Host = Host(), lineOf around: FontUnits? = nil) {
        size = px
        self.style = style
        self.host = host
        self.around = around
    }

    /// The units on `line-height` itself, in a box whose parent has the line of `parent`.
    func onLineHeight(in parent: FontUnits?) -> FontUnits { FontUnits(px: size, style: style, host: host, lineOf: parent) }

    /// The units of a box below with this font size and these declarations of its own.
    func below(px: Double?, _ own: [IRProperty]) -> FontUnits {
        let declared = own.filter { Self.types.contains($0.type) && !Self.keepsParents($0.data) }
        if declared.isEmpty, px == size, !style.contains(where: { $0.type == "LineHeight" }) { return self }
        let names = Set(declared.map(\.type))
        // A number is inherited as it is, a share of the font as the pixels it came to (css-inline-3 §4.2).
        let handed = style.filter { !names.contains($0.type) }.map { prop -> IRProperty in
            guard prop.type == "LineHeight", prop.data["original"]?["type"]?.stringValue == "percentage", let line else { return prop }
            return IRProperty(type: prop.type, data: ComputedLine.wire(px: line))
        }
        return FontUnits(px: px, style: handed + declared, host: host)
    }

    private static func keepsParents(_ data: IRValue) -> Bool {
        let first = data.arrayValue?.count == 1 ? data.arrayValue?.first : data
        return ["inherit", "unset"].contains((first?.stringValue ?? first?["original"]?.stringValue)?.lowercased() ?? "")
    }

    /// Chrome's own font at `medium`: Times, 16px, with a line of 18. The page never styles its root here
    /// (ComputedLengths.rootPx), so these are numbers.
    private static let root: [String: Double] = ["rch": 8, "rex": 7.1796875, "rcap": 10.5859375, "ric": 16, "rlh": 18]

    static func isRoot(_ unit: String) -> Bool { root[unit] != nil }
    static func rootPixels(_ unit: String) -> Double? { root[unit] }

    /// Pixels of one `unit` (lower case), nil when it is no unit of a font or not known.
    func pixels(per unit: String) -> Double? {
        switch unit {
        case "ch":  return isKnown ? zeroAdvance ?? 0.5 * px : nil
        case "ex":  return isKnown ? positive(font.map { Double(CTFontGetXHeight($0)) }) ?? 0.5 * px : nil
        case "cap": return isKnown ? positive(font.map { Double(CTFontGetCapHeight($0)) }) ?? positive(font.map { Double(CTFontGetAscent($0)) }) : nil
        case "ic":  return size
        case "lh":  return (around ?? self).line
        default:    return Self.root[unit]
        }
    }

    private func positive(_ v: Double?) -> Double? { v.flatMap { $0.isFinite && $0 > 0 ? $0 : nil } }

    // MARK: - The face

    /// An installed face by its name, or the design of the system font.
    private struct Face { var name: String? = nil, design: String }

    /// Nil while a font file of the document is not there.
    private lazy var face: Face? = {
        let family = FontFamilyExtractor.extract(from: style)
        let walk = family?.walk ?? []
        let weight = FontWeightExtractor.extract(from: style)?.numeric
        let isOwn = { [host] (name: String) in
            host.fontFiles.map { $0.contains(name.lowercased()) } ?? (DocumentFontRegistry.shared.resolvedName(for: name) != nil)
        }
        let own = walk.firstIndex(where: isOwn)
        if host.isPage != false, let installed = InstalledNamedFonts.faceName(walk: Array(walk[..<(own ?? walk.endIndex)]), weight: weight) {
            if host.isPage == nil { return nil }
            return Face(name: CondensedFace.of(installed, style, weight: weight) ?? installed, design: "default")
        }
        if let own { return host.fontFiles == nil ? Face(name: DocumentFontRegistry.shared.resolvedName(for: walk[own]), design: "default") : nil }
        if family?.hasRounded == true { return Face(design: "rounded") }
        if family?.hasMonospace == true { return Face(design: "monospaced") }
        if family?.hasSerif == true { return Face(design: "serif") }
        // The label asks the bundled face for its weight too.
        return Face(name: weight.flatMap { FontFaceMatcher.faceName(family: "Inter", desiredWeight: $0) }, design: "default")
    }()

    private var isKnown: Bool { size != nil && face != nil }

    private lazy var font: CTFont? = face.flatMap { ChUnitMetrics.resolvedFont(design: $0.design, size: CGFloat(px), documentFaceName: $0.name) }

    private var zeroAdvance: Double? {
        guard let face, px > 0 else { return nil }
        return ChUnitMetrics.zeroAdvancePx(
            rounded: face.design == "rounded", monospaced: face.design == "monospaced", serif: face.design == "serif",
            sizePx: px, documentFaceName: face.name,
            inlineAxisUpright: VerticalInlineAxis.chAdvanceIsVertical(
                writingMode: WritingModeExtractor.extract(from: style)?.mode ?? .horizontalTb,
                textOrientation: TextOrientationExtractor.extract(from: style)?.value ?? .mixed))
    }

    // MARK: - The line

    /// The used line height (css-inline-3 §5.1), nil when it is not known here.
    private lazy var line: Double? = {
        guard size != nil else { return nil }
        let declared = style.last { $0.type == LineHeightProperty.name }?.data
        let config = declared.flatMap { LineHeightExtractor.extract(from: [IRProperty(type: LineHeightProperty.name, data: $0)]) }
        // A page paints `normal` with the metrics of the face; everywhere else a multiple stands for it.
        if host.isPage == nil, config == nil || config?.isNormalKeyword == true { return nil }
        if config?.isNormalKeyword == true, host.isPage == true { return isKnown ? natural : nil }
        if let config { return config.px.map { Double($0) } ?? config.multiplier.map { Double($0) * px } ?? declared?["original"]?["px"]?.doubleValue }
        return (host.isPage == true ? Double(ComponentRenderer.wptRefLineHeightRatio) : 1.2) * px
    }()

    private var natural: Double? {
        guard let font else { return nil }
        let ui = font as UIFont
        return positive(Double(NormalLineBox.blinkLineSpacing(ascender: ui.ascender, descender: ui.descender, leading: ui.leading)))
    }
}
