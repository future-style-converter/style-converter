//
//  TextUnderlineOffsetConfig.swift
//  StyleEngine/typography/decoration — Phase 6.
//
//  Gap between baseline and the underline stroke. SwiftUI has no API; the
//  label's owned decoration overlay places its underline row with it.
//
//  Gap: a `double` / `wavy` underline is still SwiftUI's built-in, so the
//  offset is not applied there (logged once, DecorationMetrics.
//  reportBuiltInUnderline). Compose applies it: it paints them as solid bands.
//

import CoreGraphics

struct TextUnderlineOffsetConfig: Equatable { var px: CGFloat? = nil }
