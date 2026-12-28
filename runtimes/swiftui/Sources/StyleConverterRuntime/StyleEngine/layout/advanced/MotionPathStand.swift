//
//  MotionPathStand.swift
//  StyleEngine/layout/advanced — wave 60, round 8.
//
//  A box that stands on an `offset-path: path(…)` (motion-1 §2.1). The point of the path at `offset-distance` (a
//  length, or a percentage of the length of the path) takes the anchor point of the box; the box turns to the
//  direction of the path there, plus or instead of it the angle of `offset-rotate`. The coordinates of path() count
//  from the place the box has without the path, as Chrome draws them.
//
//  Twin: MotionPath.kt on Compose.
//

import SwiftUI

struct MotionPathStand: Equatable {
    /// A point of the path in css px and the direction there, in degrees clockwise.
    struct Stand: Equatable {
        let point: CGPoint
        let direction: CGFloat
    }

    let stand: Stand
    let rotate: MotionRotate
    let anchorX: MotionAxis
    let anchorY: MotionAxis

    static func of(_ properties: [IRProperty]) -> MotionPathStand? {
        guard case .object(let o)? = properties.last(where: { $0.type == "OffsetPath" })?.data,
              o["type"]?.stringValue != "ray", let said = o["path"]?.stringValue ?? o["d"]?.stringValue,
              let path = SvgPathParser.parse(said) else { return nil }
        let line = corners(path)
        let steps = zip(line, line.dropFirst()).map { hypot($1.x - $0.x, $1.y - $0.y) }
        let length = steps.reduce(0, +)
        guard length > 0 else { return nil }
        let distance = properties.last { $0.type == "OffsetDistance" }?.data
        let share = distance?["type"]?.stringValue == "percentage" ? distance?["value"]?.doubleValue : nil
        let declared = share.map { CGFloat($0) / 100 * length } ?? distance.flatMap { ValueExtractors.extractPx($0) } ?? 0
        let isClosed = said.trimmingCharacters(in: .whitespaces).lowercased().hasSuffix("z")
        guard let stand = stand(at: along(declared, length: length, isClosed: isClosed), line, steps) else { return nil }
        let turned = MotionOffsetExtractor.rotation(properties)
        let anchor = properties.last { $0.type == "OffsetAnchor" }?.data
        return MotionPathStand(stand: stand, rotate: turned,
                               anchorX: MotionOffsetExtractor.axis(anchor?["x"]) ?? .center,
                               anchorY: MotionOffsetExtractor.axis(anchor?["y"]) ?? .center)
    }

    /// Within an open path, going round a closed one (motion-1 §2.2).
    static func along(_ distance: CGFloat, length: CGFloat, isClosed: Bool) -> CGFloat {
        guard isClosed else { return min(max(distance, 0), length) }
        let rest = distance.truncatingRemainder(dividingBy: length)
        return rest < 0 ? rest + length : rest
    }

    private static func stand(at distance: CGFloat, _ line: [CGPoint], _ steps: [CGFloat]) -> Stand? {
        var left = distance
        let last = steps.lastIndex { $0 > 0 }
        for (i, step) in steps.enumerated() where step > 0 {
            if left <= step || i == last {
                let from = line[i], to = line[i + 1], t = left / step
                let point = CGPoint(x: from.x + (to.x - from.x) * t, y: from.y + (to.y - from.y) * t)
                return Stand(point: point, direction: atan2(to.y - from.y, to.x - from.x) * 180 / .pi)
            }
            left -= step
        }
        return nil
    }

    /// The path as short straight lines: a curve in 64 of them.
    private static func corners(_ path: Path) -> [CGPoint] {
        var out: [CGPoint] = [], start = CGPoint.zero
        func curve(_ at: (CGFloat) -> CGPoint) { for i in 1...64 { out.append(at(CGFloat(i) / 64)) } }
        path.forEach { element in
            let from = out.last ?? .zero
            switch element {
            case .move(let to): start = to; out.append(to)
            case .line(let to): out.append(to)
            case .quadCurve(let to, let c):
                curve { t in
                    let a = (1 - t) * (1 - t), b = 2 * t * (1 - t), d = t * t
                    return CGPoint(x: a * from.x + b * c.x + d * to.x, y: a * from.y + b * c.y + d * to.y)
                }
            case .curve(let to, let c1, let c2):
                curve { t in
                    let u = 1 - t
                    let a = u * u * u, b = 3 * u * u * t, c = 3 * u * t * t, d = t * t * t
                    let x = a * from.x + b * c1.x + c * c2.x + d * to.x
                    return CGPoint(x: x, y: a * from.y + b * c1.y + c * c2.y + d * to.y)
                }
            case .closeSubpath: out.append(start)
            }
        }
        return out
    }
}

/// Moves the drawn box, not its place: what follows it stays (motion-1 §2).
struct MotionPathEffect: GeometryEffect {
    let on: MotionPathStand

    func effectValue(size: CGSize) -> ProjectionTransform {
        let anchor = CGPoint(x: MotionOffsetMath.resolve(on.anchorX, extent: size.width),
                             y: MotionOffsetMath.resolve(on.anchorY, extent: size.height))
        let degrees: CGFloat
        switch on.rotate {
        case .auto: degrees = on.stand.direction
        case .reverse: degrees = on.stand.direction + 180
        case .fixed(let fixed): degrees = fixed
        }
        let turned = CGAffineTransform(translationX: -anchor.x, y: -anchor.y)
            .concatenating(CGAffineTransform(rotationAngle: degrees * .pi / 180))
            .concatenating(CGAffineTransform(translationX: on.stand.point.x, y: on.stand.point.y))
        return ProjectionTransform(turned)
    }
}

extension View {
    @ViewBuilder func engineMotionPath(_ on: MotionPathStand?) -> some View {
        if let on { modifier(MotionPathEffect(on: on)) } else { self }
    }
}
