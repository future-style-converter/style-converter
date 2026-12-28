//
//  StylePageReset.swift
//  Page — wave 60 (step 7): takes back what the screen round a page hands down.
//
//  A page is a document of its own: a `.font`, a `.lineLimit` or a right-to-left
//  phone round it must not change it. The document says all of that itself
//  (`dir`, `font`, …). Twin: Compose StylePageReset.kt.
//

import SwiftUI

struct StylePageReset: ViewModifier {
    let colorScheme: ColorScheme

    func body(content: Content) -> some View {
        content
            .foregroundColor(.black)      // the page is white, also on a dark phone
            .font(nil)
            .fontWeight(nil)
            .bold(false)
            .italic(false)
            .underline(false)
            .strikethrough(false)
            .kerning(0)
            .tracking(0)
            .baselineOffset(0)
            .modifier(Lines())
            .tint(nil)
            .environment(\.colorScheme, colorScheme)
            // The glyphs would grow with the phone's text size, but line boxes,
            // margins and line breaks are counted in the document's px.
            .dynamicTypeSize(.large)
            .environment(\.layoutDirection, .leftToRight)
    }

    /// Apart, because one long chain is slow to compile.
    private struct Lines: ViewModifier {
        func body(content: Content) -> some View {
            content
                .lineLimit(nil)
                .lineSpacing(0)
                .multilineTextAlignment(.leading)
                .truncationMode(.tail)
                .minimumScaleFactor(1)
                .allowsTightening(false)
                .textCase(nil)
        }
    }
}
