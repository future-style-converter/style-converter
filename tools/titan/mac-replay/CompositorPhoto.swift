//
//  CompositorPhoto.swift — a picture of a view drawn by the system's compositor.
//
//  `layer.render(in:)` leaves out what only the compositor draws: a blur was
//  missing, and a white card with a shadow came out black. CARenderer is that
//  compositor, drawing into a picture of ours instead of a window, so nothing
//  appears on the screen.
//  Part of mac-replay.sh --view (PageViewReplayTests.swift), 1 pixel per point.
//

import Metal
import QuartzCore
import UIKit

@MainActor
enum CompositorPhoto {
    private static let device = MTLCreateSystemDefaultDevice()
    private static let queue = device?.makeCommandQueue()

    static func picture(of view: UIView) -> UIImage? {
        let (width, height) = (Int(view.bounds.width), Int(view.bounds.height))
        let wish = MTLTextureDescriptor.texture2DDescriptor(pixelFormat: .bgra8Unorm, width: width, height: height, mipmapped: false)
        wish.usage = [.renderTarget, .shaderRead]
        wish.storageMode = .shared
        guard let device, let queue, let space = CGColorSpace(name: CGColorSpace.sRGB),
              let texture = device.makeTexture(descriptor: wish) else { return nil }
        let renderer = CARenderer(mtlTexture: texture, options: [kCARendererColorSpace: space, kCARendererMetalCommandQueue: queue])
        // The first drawing only makes every layer draw its letters and pictures. The compositor counts from the
        // bottom, so in it they stand on their heads in boxes that are right, and drawings that share one sheet
        // change places. Told now that the view counts from the top, it draws all of it upside down alike, and
        // image(_:_:) reads the rows from the last one. Told before, the letters would be drawn anew and be wrong again.
        guard draw(view, by: renderer, into: texture, queue) else { return nil }
        let flipped = view.layer.isGeometryFlipped
        view.layer.isGeometryFlipped = !flipped
        defer { view.layer.isGeometryFlipped = flipped }
        guard draw(view, by: renderer, into: texture, queue) else { return nil }
        return image(texture, space)
    }

    private static func draw(_ view: UIView, by renderer: CARenderer, into texture: MTLTexture, _ queue: MTLCommandQueue) -> Bool {
        let (width, height) = (texture.width, texture.height)
        // White paper: what the page leaves open is seen through.
        texture.replace(region: MTLRegionMake2D(0, 0, width, height), mipmapLevel: 0,
                        withBytes: [UInt8](repeating: 255, count: width * height * 4), bytesPerRow: width * 4)
        renderer.layer = view.layer
        renderer.bounds = view.bounds
        CATransaction.flush()
        renderer.beginFrame(atTime: CACurrentMediaTime(), timeStamp: nil)
        renderer.addUpdate(renderer.bounds)
        renderer.render()
        renderer.endFrame()
        renderer.layer = nil
        // The drawing is done when an empty job behind it in the same queue is.
        guard let last = queue.makeCommandBuffer() else { return false }
        last.commit()
        last.waitUntilCompleted()
        return true
    }

    private static func image(_ texture: MTLTexture, _ space: CGColorSpace) -> UIImage? {
        let (width, height) = (texture.width, texture.height)
        let row = width * 4
        var bytes = [UInt8](repeating: 0, count: row * height)
        bytes.withUnsafeMutableBytes { all in
            guard let start = all.baseAddress else { return }
            for y in 0..<height {
                texture.getBytes(start + (height - 1 - y) * row, bytesPerRow: row,
                                 from: MTLRegionMake2D(0, y, width, 1), mipmapLevel: 0)
            }
        }
        // Without alpha: the paper is opaque.
        let info = CGBitmapInfo.byteOrder32Little.rawValue | CGImageAlphaInfo.noneSkipFirst.rawValue
        guard let data = CGDataProvider(data: Data(bytes) as CFData),
              let picture = CGImage(width: width, height: height, bitsPerComponent: 8, bitsPerPixel: 32, bytesPerRow: row,
                                    space: space, bitmapInfo: CGBitmapInfo(rawValue: info), provider: data,
                                    decode: nil, shouldInterpolate: false, intent: .defaultIntent) else { return nil }
        return UIImage(cgImage: picture)
    }
}
