//
//  WrittenTransform.swift
//  Renderer — wave 61. One transform function (css-transforms-1 §7, -2 §6) for
//  WrittenValue, in the shape of the converter's TransformFunctionSerializer.
//
//  Twin: core/renderer/WrittenTransform.kt on Compose.
//

import Foundation

enum WrittenTransform {

    static func function(_ name: String, _ args: [String]) -> IRValue? {
        guard let first = args.first else { return nil }
        typealias T = WrittenTokens
        let zero = IRValue.object(["px": .int(0)])
        let number = { (i: Int) -> IRValue? in args.indices.contains(i) ? T.number(args[i]).map { .double($0) } : nil }
        let second = args.count > 1 ? args[1] : nil
        switch name {
        case "translate":   return call("translate", ["x": T.lengthOrShare(first), "y": second.map(T.lengthOrShare) ?? zero])
        case "translatex":  return call("translateX", ["x": T.lengthOrShare(first)])
        case "translatey":  return call("translateY", ["y": T.lengthOrShare(first)])
        case "translatez":  return call("translateZ", ["z": T.length(first)])
        case "translate3d":
            guard args.count == 3 else { return nil }
            return call("translate3d", ["x": T.lengthOrShare(first), "y": T.lengthOrShare(args[1]), "z": T.length(args[2])])
        case "scale":       return call("scale", ["x": number(0), "y": args.count > 1 ? number(1) : number(0)])
        case "scalex":      return call("scaleX", ["x": number(0)])
        case "scaley":      return call("scaleY", ["y": number(0)])
        case "scalez":      return call("scaleZ", ["z": number(0)])
        case "scale3d":     return call("scale3d", ["x": number(0), "y": number(1), "z": number(2)])
        case "rotate":      return call("rotate", ["a": T.angle(first)])
        case "rotatex":     return call("rotateX", ["a": T.angle(first)])
        case "rotatey":     return call("rotateY", ["a": T.angle(first)])
        case "rotatez":     return call("rotateZ", ["a": T.angle(first)])
        case "rotate3d":    return call("rotate3d", ["x": number(0), "y": number(1), "z": number(2), "a": args.count == 4 ? T.angle(args[3]) : nil])
        case "skew":        return call("skew", ["x": T.angle(first), "y": T.angle(second ?? "0")])
        case "skewx":       return call("skewX", ["x": T.angle(first)])
        case "skewy":       return call("skewY", ["y": T.angle(first)])
        case "perspective": return call("perspective", ["l": T.length(first)])
        case "matrix":      return matrix("matrix", args, ["a", "b", "c", "d", "e", "f"])
        case "matrix3d":    return matrix("matrix3d", args, (1...4).flatMap { row in ["a", "b", "c", "d"].map { "\($0)\(row)" } })
        default:            return nil
        }
    }

    private static func call(_ name: String, _ fields: [String: IRValue?]) -> IRValue? {
        var out = fields.compactMapValues { $0 }
        guard out.count == fields.count else { return nil }
        out["fn"] = .string(name)
        return .object(out)
    }

    private static func matrix(_ name: String, _ args: [String], _ keys: [String]) -> IRValue? {
        let numbers = args.compactMap(WrittenTokens.number)
        guard args.count == keys.count, numbers.count == keys.count else { return nil }
        var fields: [String: IRValue?] = [:]
        for (key, n) in zip(keys, numbers) { fields[key] = .double(n) }
        return call(name, fields)
    }
}
