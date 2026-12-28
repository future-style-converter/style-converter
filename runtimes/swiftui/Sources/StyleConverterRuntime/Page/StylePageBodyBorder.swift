//
//  StylePageBodyBorder.swift
//  Page — wave 60: the border of the body goes round the page's blocks.
//
//  The body reaches the page as an empty component before its blocks
//  (StylePageOwnedBody), so its border was a flat bar above them. The sheet draws
//  it now, outside the padding (CSS 2.1 §8.1), and the component loses it.
//  A border on one edge without a padding is the same picture as before.
//

import SwiftUI

/// The border the sheet draws round its blocks.
struct StylePageBodyBorder: View {
    let sides: AllBordersConfig
    let radius: BorderRadiusConfig?
    let ink: Color

    var body: some View {
        Color.clear.engineBorderSides(sides, radius: radius, currentColor: ink)
    }

    /// The room the border takes on each side.
    var insets: EdgeInsets {
        func band(_ side: BorderSideConfig) -> CGFloat { side.hasBorder ? side.effectiveWidth ?? 0 : 0 }
        return EdgeInsets(top: band(sides.top), leading: band(sides.start),
                          bottom: band(sides.bottom), trailing: band(sides.end))
    }
}

extension StylePageRoots {

    /// The border of a body that stands for the box round its siblings, nil without one.
    var bodyBorder: StylePageBodyBorder? {
        guard let body = document.components.first(where: { $0.meta?.role == "body-root" }),
              Self.standsForItsSiblings(body),
              let sides = BorderSideExtractor.extract(from: body.properties), sides.hasAny else { return nil }
        let ink = body.properties.last { $0.type == "Color" }.flatMap { ValueExtractors.extractColor($0.data) }
        return StylePageBodyBorder(sides: sides, radius: BorderRadiusExtractor.extract(from: body.properties), ink: ink ?? .black)
    }

    /// The declarations that make the border: gone from the component when the sheet draws it.
    static func isBorder(_ property: IRProperty) -> Bool {
        let type = property.type
        guard type.hasPrefix("Border") else { return false }
        return ["Width", "Style", "Color", "Radius"].contains { type.hasSuffix($0) } && !type.hasPrefix("BorderImage")
    }
}
