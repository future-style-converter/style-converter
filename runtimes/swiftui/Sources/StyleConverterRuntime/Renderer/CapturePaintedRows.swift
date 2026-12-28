//
//  CapturePaintedRows.swift
//  Renderer — wave 60: where a captured picture ends. The test app cuts the row its renderer makes up under a page of
//  a broken height, and finds an empty picture (a page longer than the largest one) without minutes of looking.
//

import CoreGraphics

public enum CapturePaintedRows {

    /// The number of rows up to the last one with a pixel that is not fully
    /// transparent. Sampled by drawing bands into an RGBA context —
    /// pixel-format independent, unlike poking the data provider, whose
    /// layout varies with the source format.
    public static func count(_ cg: CGImage, band: Int = 256) -> Int {
        let width = cg.width
        var bottom = cg.height
        // The first look is at one row: nearly every picture ends there.
        var rows = 1
        while bottom > 0 {
            rows = min(rows, bottom)
            guard let ctx = CGContext(data: nil, width: width, height: rows,
                                      bitsPerComponent: 8, bytesPerRow: width * 4,
                                      space: CGColorSpaceCreateDeviceRGB(),
                                      bitmapInfo: CGImageAlphaInfo.premultipliedLast.rawValue),
                  let buf = ctx.data?.assumingMemoryBound(to: UInt8.self)
            else { return bottom }                  // cannot sample → do not trim
            // CG origin is bottom-left: this puts the rows that end at
            // `bottom` into the window, the first of them on top in `buf`.
            let below = CGFloat(cg.height - bottom)
            ctx.draw(cg, in: CGRect(x: 0, y: -below, width: CGFloat(width), height: CGFloat(cg.height)))
            ctx.flush()
            for row in stride(from: rows - 1, through: 0, by: -1) {
                let start = row * width * 4
                for x in 0..<width where buf[start + x * 4 + 3] != 0 { return bottom - rows + row + 1 }
            }
            bottom -= rows
            rows = band
        }
        return 0
    }
}
