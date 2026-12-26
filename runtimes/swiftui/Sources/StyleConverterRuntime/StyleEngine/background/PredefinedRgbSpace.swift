//
//  PredefinedRgbSpace.swift
//  StyleEngine/background — wave 57, lane L13 U1.
//
//  The predefined RGB spaces of css-color-4 §10 that a gradient can blend
//  in besides sRGB: display-p3, display-p3-linear, a98-rgb, prophoto-rgb
//  and rec2020. Each one is a transfer curve plus a matrix between its
//  linear light and XYZ. The matrices are the css-color-4 "Sample code for
//  color conversions" constants, written as the spec's own fractions.
//
//  Before this file the runtime did not know these spaces and blended in
//  sRGB, so `linear-gradient(in display-p3, red, lime)` was (128,128,0) in
//  the middle and not (180,150,26).
//
//  Twin of Android PredefinedRgbSpace.kt; keep the constants in step.
//

import Foundation

struct PredefinedRgbSpace {
    typealias Triple = GradientColorMath.Triple
    typealias Matrix = [[Double]]

    /// Linear light of this space → XYZ, and back. Relative to D50 when `d50`.
    let linToXyz: Matrix
    let xyzToLin: Matrix
    /// ProPhoto has a D50 white; the runtime's hub is XYZ D65.
    var d50 = false
    /// Encoded component → linear light, and back, for magnitudes (`each` keeps the sign).
    let decode: (Double) -> Double
    let encode: (Double) -> Double

    /// XYZ D65 → the encoded components a gradient blends.
    func fromXyz(_ xyz: Triple) -> Triple {
        let hub = d50 ? GradientColorMath.mul(GradientColorMath.d65ToD50, xyz) : xyz
        return Self.each(GradientColorMath.mul(xyzToLin, hub), encode)
    }

    /// The encoded components → XYZ D65.
    func toXyz(_ v: Triple) -> Triple {
        let hub = GradientColorMath.mul(linToXyz, Self.each(v, decode))
        return d50 ? GradientColorMath.mul(GradientColorMath.d50ToD65, hub) : hub
    }

    /// Apply a curve per channel, mirrored for negative values as the spec's
    /// sample code does: a colour outside the space must stay continuous
    /// through the round trip.
    private static func each(_ v: Triple, _ f: (Double) -> Double) -> Triple {
        func one(_ c: Double) -> Double { c < 0 ? -f(-c) : f(c) }
        return (one(v.0), one(v.1), one(v.2))
    }

    /// The space behind a gradient's `in <space>`, or nil when it is not one of these.
    static func of(_ space: GradientInterpolation.Space) -> PredefinedRgbSpace? {
        switch space {
        case .displayP3:       return p3
        case .displayP3Linear: return p3Linear
        case .a98Rgb:          return a98
        case .prophotoRgb:     return prophoto
        case .rec2020:         return rec
        default:               return nil
        }
    }

    // MARK: - The five spaces

    /// Display P3 has sRGB's own curve on wider primaries.
    private static let p3 = PredefinedRgbSpace(
        linToXyz: p3ToXyz, xyzToLin: xyzToP3,
        decode: GradientColorMath.srgbToLinear, encode: GradientColorMath.linearToSrgb)
    /// The same primaries without a curve.
    private static let p3Linear = PredefinedRgbSpace(
        linToXyz: p3ToXyz, xyzToLin: xyzToP3, decode: { $0 }, encode: { $0 })
    /// Adobe RGB (1998): a pure power of 563/256.
    private static let a98 = PredefinedRgbSpace(
        linToXyz: a98ToXyz, xyzToLin: xyzToA98,
        decode: { pow($0, 563.0 / 256.0) }, encode: { pow($0, 256.0 / 563.0) })
    /// ProPhoto: a power of 1.8 with a straight piece near black.
    private static let prophoto = PredefinedRgbSpace(
        linToXyz: prophotoToXyzD50, xyzToLin: xyzD50ToProphoto, d50: true,
        decode: { $0 <= 16.0 / 512.0 ? $0 / 16.0 : pow($0, 1.8) },
        encode: { $0 >= 1.0 / 512.0 ? pow($0, 1.0 / 1.8) : $0 * 16.0 })
    private static let rec = PredefinedRgbSpace(
        linToXyz: rec2020ToXyz, xyzToLin: xyzToRec2020, decode: recDecode, encode: recEncode)

    // rec2020 keeps the two-part BT.2020 camera curve: a pure 2.4 power, which
    // newer spec drafts use, gives (197,158,16) where Chrome's reference
    // picture shows (197,160,16).
    private static let recAlpha = 1.09929682680944
    private static let recBeta = 0.018053968510807
    private static func recDecode(_ c: Double) -> Double {
        if c < recBeta * 4.5 { return c / 4.5 }
        return pow((c + recAlpha - 1.0) / recAlpha, 1.0 / 0.45)
    }
    private static func recEncode(_ c: Double) -> Double {
        if c <= recBeta { return c * 4.5 }
        return recAlpha * pow(c, 0.45) - (recAlpha - 1.0)
    }

    // MARK: - Matrices

    /// One row of spec fractions. A call per row keeps every expression small
    /// for the type checker.
    private static func row(_ a: (Double, Double), _ b: (Double, Double), _ c: (Double, Double)) -> [Double] {
        [a.0 / a.1, b.0 / b.1, c.0 / c.1]
    }
    private static let p3ToXyz: Matrix = [
        row((608311, 1250200), (189793, 714400), (198249, 1000160)),
        row((35783, 156275), (247089, 357200), (198249, 2500400)),
        row((0, 1), (32229, 714400), (5220557, 5000800))]
    private static let xyzToP3: Matrix = [
        row((446124, 178915), (-333277, 357830), (-72051, 178915)),
        row((-14852, 17905), (63121, 35810), (423, 17905)),
        row((11844, 330415), (-50337, 660830), (316169, 330415))]
    private static let a98ToXyz: Matrix = [
        row((573536, 994567), (263643, 1420810), (187206, 994567)),
        row((591459, 1989134), (6239551, 9945670), (374412, 4972835)),
        row((53769, 1989134), (351524, 4972835), (4929758, 4972835))]
    private static let xyzToA98: Matrix = [
        row((1829569, 896150), (-506331, 896150), (-308931, 896150)),
        row((-851781, 878810), (1648619, 878810), (36519, 878810)),
        row((16779, 1248040), (-147721, 1248040), (1266979, 1248040))]
    private static let prophotoToXyzD50: Matrix = [
        [0.79776664490064230, 0.13518129740053308, 0.03134773412839220],
        [0.28807482881940130, 0.71183523424187300, 0.00008993693872564],
        [0, 0, 0.82510460251046020]]
    private static let xyzD50ToProphoto: Matrix = [
        [1.34578688164715830, -0.25557208737979464, -0.05110186497554526],
        [-0.54463070512490190, 1.50824774284514680, 0.02052744743642139],
        [0, 0, 1.21196754563894520]]
    private static let rec2020ToXyz: Matrix = [
        row((63426534, 99577255), (20160776, 139408157), (47086771, 278816314)),
        row((26158966, 99577255), (472592308, 697040785), (8267143, 139408157)),
        row((0, 1), (19567812, 697040785), (295819943, 278816314))]
    private static let xyzToRec2020: Matrix = [
        row((30757411, 17917100), (-6372589, 17917100), (-4539589, 17917100)),
        row((-19765991, 29648200), (47925759, 29648200), (467509, 29648200)),
        row((792561, 44930125), (-1921689, 44930125), (42328811, 44930125))]
}
