//
//  CornerShapes.swift
//  StyleEngine/borders/radius — wave 58.
//
//  The css-borders-4 `corner-*-shape` of each corner, as its superellipse
//  parameter: 1 is `round` (the initial value), 0 `bevel`, -1 `scoop`,
//  2 `squircle`, ±infinity `square` / `notch`. Twin: CornerShapes.kt.
//

import Foundation

struct CornerShapes: Equatable {
    static let round: Double = 1
    var topLeft = CornerShapes.round
    var topRight = CornerShapes.round
    var bottomRight = CornerShapes.round
    var bottomLeft = CornerShapes.round

    /// Every corner is the plain quarter ellipse: the painters keep their
    /// rounded-rectangle route.
    var isRound: Bool { self == CornerShapes() }

    /// Clockwise from the top left, the order of `border-radius`.
    var clockwise: [Double] { [topLeft, topRight, bottomRight, bottomLeft] }
}

/// Reads the corner shapes of one element; BorderRadiusExtractor stores them
/// beside the radii they bend.
enum CornerShapesExtractor {
    static let propertyNames: [String] = [
        "CornerTopLeftShape", "CornerTopRightShape",
        "CornerBottomRightShape", "CornerBottomLeftShape",
        // Flow-relative corners, mapped as the radii are (LTR).
        "CornerStartStartShape", "CornerStartEndShape",
        "CornerEndEndShape", "CornerEndStartShape",
    ]

    /// The last declaration of a corner wins.
    static func extract(from properties: [IRProperty]) -> CornerShapes {
        var out = CornerShapes()
        for prop in properties where propertyNames.contains(prop.type) {
            guard let k = parameter(prop.data) else {
                #if DEBUG
                print("[CornerShapes] unknown corner shape in \(prop.type)")
                #endif
                continue
            }
            switch prop.type {
            case "CornerTopLeftShape", "CornerStartStartShape": out.topLeft = k
            case "CornerTopRightShape", "CornerStartEndShape": out.topRight = k
            case "CornerBottomRightShape", "CornerEndEndShape": out.bottomRight = k
            case "CornerBottomLeftShape", "CornerEndStartShape": out.bottomLeft = k
            default: break   // unreachable: propertyNames
            }
        }
        return out
    }

    /// A wire keyword (CornerShapeValue.kt) or a bare number; nil for
    /// anything else, which leaves the corner as it was.
    private static func parameter(_ data: IRValue?) -> Double? {
        if let number = data?.doubleValue { return number }
        switch data?.stringValue?.uppercased() {
        case "ROUND": return CornerShapes.round
        case "BEVEL": return 0
        case "SCOOP": return -1
        case "SQUIRCLE": return 2
        case "SQUARE": return .infinity
        case "NOTCH": return -.infinity
        default: return nil
        }
    }
}
