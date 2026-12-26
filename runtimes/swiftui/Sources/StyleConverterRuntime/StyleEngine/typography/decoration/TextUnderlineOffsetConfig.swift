//
//  TextUnderlineOffsetConfig.swift
//  StyleEngine/typography/decoration — Phase 6.
//
//  Gap between baseline and the underline stroke. SwiftUI has no API; the
//  label's owned decoration overlay places its underline row with it.
//

import CoreGraphics

struct TextUnderlineOffsetConfig: Equatable { var px: CGFloat? = nil }
