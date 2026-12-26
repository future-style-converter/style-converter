//
//  BackdropRecolour.swift
//  StyleEngine/effects/backdrop — wave 59 (L9).
//
//  The backdrop functions that are one colour matrix: brightness, contrast,
//  grayscale, hue-rotate, saturate and sepia (filter-effects-1 §6.1).
//  `backdrop-filter: blur(20px) saturate(180%)` is the usual frosted bar of a
//  real page; its second half used to refuse the whole chain.
//
//  Twin: BackdropRecolour.kt, which takes the same matrices from the element's
//  own `filter`. SwiftUI's filter modifiers have no matrix to share, so they
//  are written out here.
//

import CoreGraphics
import Foundation

/// Three rows of `r g b offset`, on channels in 0…255.
struct BackdropMatrix: Equatable {
    var rows: [[Double]]
}

enum BackdropRecolour {

    /// The matrix of `fn`, or nil when it is not a colour function (invert keeps its own op).
    static func matrix(_ fn: FilterFn) -> BackdropMatrix? {
        switch fn {
        case .brightness(let pct):
            return scale(max(0, Double(pct) / 100), offset: 0)
        case .contrast(let pct):
            // §6.1: slope c, intercept 0.5 - 0.5c.
            let c = max(0, Double(pct) / 100)
            return scale(c, offset: (0.5 - 0.5 * c) * 255)
        case .grayscale(let pct):
            // The amount caps at 1; what is left of the colour is 1 - amount.
            let left = 1 - min(1, max(0, Double(pct) / 100))
            return blend(toward: [0.2126, 0.7152, 0.0722], keep: left)
        case .saturate(let pct):
            return blend(toward: [0.213, 0.715, 0.072], keep: max(0, Double(pct) / 100))
        case .sepia(let pct):
            return sepia(min(1, max(0, Double(pct) / 100)))
        case .hueRotate(let deg):
            return hueRotate(Double(deg) * .pi / 180)
        case .invert, .blur, .opacity, .dropShadow, .url:
            return nil
        }
    }

    private static func scale(_ s: Double, offset: Double) -> BackdropMatrix {
        BackdropMatrix(rows: [[s, 0, 0, offset], [0, s, 0, offset], [0, 0, s, offset]])
    }

    /// keep · colour + (1 - keep) · luminance.
    private static func blend(toward weights: [Double], keep: Double) -> BackdropMatrix {
        var rows: [[Double]] = []
        for channel in 0..<3 {
            var row = weights.map { $0 * (1 - keep) }
            row[channel] += keep
            row.append(0)
            rows.append(row)
        }
        return BackdropMatrix(rows: rows)
    }

    private static func sepia(_ amount: Double) -> BackdropMatrix {
        let tone: [[Double]] = [[0.393, 0.769, 0.189], [0.349, 0.686, 0.168], [0.272, 0.534, 0.131]]
        var rows: [[Double]] = []
        for channel in 0..<3 {
            var row = tone[channel].map { $0 * amount }
            row[channel] += 1 - amount
            row.append(0)
            rows.append(row)
        }
        return BackdropMatrix(rows: rows)
    }

    /// §6.1 hue-rotate(): luminance + cos · chroma + sin · quadrature.
    private static func hueRotate(_ radians: Double) -> BackdropMatrix {
        let luminance: [Double] = [0.213, 0.715, 0.072]
        let quadrature: [[Double]] = [[-0.213, -0.715, 0.928], [0.143, 0.140, -0.283], [-0.787, 0.715, 0.072]]
        let c = cos(radians), s = sin(radians)
        var rows: [[Double]] = []
        for channel in 0..<3 {
            var row: [Double] = []
            for column in 0..<3 {
                let identity: Double = channel == column ? 1 : 0
                let chroma = c * (identity - luminance[column])
                row.append(luminance[column] + chroma + s * quadrature[channel][column])
            }
            row.append(0)
            rows.append(row)
        }
        return BackdropMatrix(rows: rows)
    }

    /// One pixel. Each function clamps its result (§5), so the next one starts in range.
    /// `alpha`: of a premultiplied pixel, whose full colour is its alpha; an empty pixel stays empty.
    static func recolour(_ rgb: [UInt8], _ matrix: BackdropMatrix, alpha: UInt8 = 255) -> [UInt8] {
        let full = Double(alpha)
        let r = Double(rgb[0]), g = Double(rgb[1]), b = Double(rgb[2])
        return matrix.rows.map { row in
            let sum = row[0] * r + row[1] * g + row[2] * b + row[3] * full / 255
            return UInt8(min(full, max(0, sum.rounded())))
        }
    }

    /// The whole crop, in the working buffer `BackdropImageOps.invert` uses. Not `opaque`: the
    /// picture of a nested backdrop root (BackdropPlate.opaque).
    static func apply(_ matrix: BackdropMatrix, to image: CGImage, opaque: Bool = true) -> CGImage? {
        guard let ctx = BackdropImageOps.workingContext(like: image, opaque: opaque) else { return nil }
        ctx.draw(image, in: CGRect(x: 0, y: 0, width: image.width, height: image.height))
        guard let base = ctx.data else { return nil }
        let bytes = base.bindMemory(to: UInt8.self, capacity: ctx.bytesPerRow * ctx.height)
        for y in 0..<ctx.height {
            for x in 0..<ctx.width {
                let at = y * ctx.bytesPerRow + x * 4
                let alpha: UInt8 = opaque ? 255 : bytes[at + 3]
                let out = recolour([bytes[at], bytes[at + 1], bytes[at + 2]], matrix, alpha: alpha)
                bytes[at] = out[0]
                bytes[at + 1] = out[1]
                bytes[at + 2] = out[2]
            }
        }
        return ctx.makeImage()
    }
}
