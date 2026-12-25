//
//  VerticalAlignExtractor.swift
//  StyleEngine/typography/writing — Phase 6.
//

import Foundation

enum VerticalAlignProperty { static let name = "VerticalAlign" }

enum VerticalAlignExtractor {
    static func extract(from properties: [IRProperty]) -> VerticalAlignConfig? {
        var cfg = VerticalAlignConfig()
        var touched = false
        for prop in properties where prop.type == VerticalAlignProperty.name {
            touched = true
            if let kw = ValueExtractors.extractKeyword(prop.data)?.lowercased() {
                // Coarse but conservative mapping — matches most CSS UAs.
                switch kw {
                case "super":    cfg.offsetPx = 4
                case "sub":      cfg.offsetPx = -4
                // CSS 2.1 §10.8.1: these four align the element's BOX with its
                // line box or its parent's text; the glyphs keep their place
                // inside that box. The ±8 px `top`/`bottom` had here went to
                // `.baselineOffset`, which every text inside inherits: each
                // line grew by 8 px and its glyphs sat 4 px high (WPT
                // css-text/bidi/empty-span-001, css-cascade/scope-pseudo-
                // element). 0, not nil, so an ancestor's raise ends here.
                case "top", "bottom", "text-top", "text-bottom", "text_top", "text_bottom":
                    cfg.offsetPx = 0
                case "middle":   cfg.offsetPx = 0
                case "baseline": cfg.offsetPx = 0
                default:         cfg.offsetPx = nil
                }
                continue
            }
            cfg.offsetPx = ValueExtractors.extractPx(prop.data)
        }
        return touched ? cfg : nil
    }
}
