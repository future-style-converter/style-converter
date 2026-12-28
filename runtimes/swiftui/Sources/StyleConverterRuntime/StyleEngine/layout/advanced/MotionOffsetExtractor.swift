//
//  MotionOffsetExtractor.swift
//  StyleEngine/layout/advanced — fidelity wave 2.
//
//  IR → MotionOffsetConfig for the CSS Motion Path family. IR shapes
//  (converter parsers under parsing/css/properties/longhands/layout/):
//    OffsetPath      {"type":"ray","deg":45.0} | {"type":"none"} | path/…
//    OffsetPosition  {"type":"position","x":{"type":"left"},"y":{…}}
//    OffsetRotate    {"type":"auto"|"reverse"} | {"type":"angle","deg":N}
//    OffsetDistance  {"px":N} | {"type":"percentage","value":N}
//

import Foundation
import CoreGraphics

enum MotionOffsetExtractor {

    /// Single pass over the property list. Returns nil when no renderable
    /// offset-path arrived (family absent, `none`, or unsupported shape)
    /// so StyleBuilder can skip the applier entirely.
    static func extract(from properties: [IRProperty]) -> MotionOffsetConfig? {
        var cfg = MotionOffsetConfig()
        for prop in properties {
            switch prop.type {
            case "OffsetPath":
                // Only ray() is renderable; path()/shapes/url() log as
                // unsupported by leaving `path` nil (honest no-op).
                if case .object(let o) = prop.data,
                   o["type"]?.stringValue?.lowercased() == "ray",
                   let deg = o["deg"]?.doubleValue {
                    cfg.path = .ray(deg: CGFloat(deg))
                }
            case "OffsetPosition":
                // `<position>` pair — keywords / px / percent per axis.
                if case .object(let o) = prop.data,
                   o["type"]?.stringValue == "position" {
                    if let x = axis(o["x"]) { cfg.positionX = x }
                    if let y = axis(o["y"]) { cfg.positionY = y }
                }
            case "OffsetRotate":
                cfg.rotate = rotation([prop])
            case "OffsetDistance":
                // Absolute px only — percent needs the ray's 100% basis
                // (containing-block corner distance), deferred.
                if let px = ValueExtractors.extractPx(prop.data) {
                    cfg.distancePx = px
                }
            default:
                break // not a motion-path property
            }
        }
        // Renderable only when a supported path shape arrived.
        return cfg.path != nil ? cfg : nil
    }

    /// One `<position>` axis payload → MotionAxis. Mirrors the web
    /// engine's axisToken (_offset_shared.ts) shape handling.
    static func axis(_ v: IRValue?) -> MotionAxis? {
        guard case .object(let o)? = v else { return nil }
        switch o["type"]?.stringValue?.lowercased() {
        case "left", "top":      return .start
        case "right", "bottom":  return .end
        case "center":           return .center
        case "length":
            if let px = o["px"]?.doubleValue { return .px(CGFloat(px)) }
            return nil
        case "percentage":
            if let p = o["value"]?.doubleValue { return .percent(CGFloat(p)) }
            return nil
        default:
            return nil
        }
    }

    /// `offset-rotate`: along the path, against it, or a fixed angle.
    static func rotation(_ properties: [IRProperty]) -> MotionRotate {
        guard case .object(let o)? = properties.last(where: { $0.type == "OffsetRotate" })?.data else { return .auto }
        switch o["type"]?.stringValue?.lowercased() {
        case "reverse": return .reverse
        case "angle": return .fixed(deg: CGFloat(o["deg"]?.doubleValue ?? 0))
        default: return .auto
        }
    }
}
