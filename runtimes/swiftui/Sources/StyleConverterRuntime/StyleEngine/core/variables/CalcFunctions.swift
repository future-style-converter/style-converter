//
//  CalcFunctions.swift
//  StyleEngine/core/variables — wave 61. The math functions of css-values-4 §10.3
//  to §10.6 beside min, max and clamp, on arguments that CalcEvaluator has read.
//  Not here, so refused: the trigonometric and exponential ones.
//
//  Twin: CalcFunctions in core/expressions/TypedCalc.kt on Compose.
//

import Foundation

enum CalcFunctions {

    static let names = ["round", "mod", "rem", "abs", "sign", "hypot"]
    static let strategies = ["nearest", "up", "down", "to-zero"]

    static func value(_ name: String, _ strategy: String?, _ a: [Double]) -> Double? {
        switch (name, a.count) {
        case ("abs", 1):   return abs(a[0])
        case ("sign", 1):  return a[0] == 0 ? 0 : a[0] < 0 ? -1 : 1
        case ("hypot", _): return a.reduce(0) { $0 + $1 * $1 }.squareRoot()
        // A step of zero has no result (§10.3.1).
        case ("round", 2) where a[1] != 0: return rounded(a[0] / a[1], strategy) * a[1]
        // The sign of the step, and the sign of the value.
        case ("mod", 2) where a[1] != 0:   return a[0] - a[1] * (a[0] / a[1]).rounded(.down)
        case ("rem", 2) where a[1] != 0:   return a[0] - a[1] * (a[0] / a[1]).rounded(.towardZero)
        default: return nil
        }
    }

    /// Halfway goes up (§10.3).
    private static func rounded(_ steps: Double, _ strategy: String?) -> Double {
        switch strategy {
        case "up":      return steps.rounded(.up)
        case "down":    return steps.rounded(.down)
        case "to-zero": return steps.rounded(.towardZero)
        default:        return (steps + 0.5).rounded(.down)
        }
    }
}
