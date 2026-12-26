//
//  OnePixelPicture.swift — wave 58 (lane L11, U7)
//
//  A 1×1 picture repeated in both directions (css-backgrounds-3 §3.4, the initial value) paints one colour everywhere.
//  Behind a piece of a folded line, where no picture can be drawn, it is therefore the same as a `background-color`,
//  which the line does draw (css-pseudo/first-letter-background-image: a lime box behind the "A").
//  Twin of Compose typography/inline/OnePixelPicture.kt.
//

import UIKit

enum OnePixelPicture {

    /// Anything that keeps the picture from covering the whole box.
    private static let placed: Set<String> = [
        "BackgroundRepeat", "BackgroundRepeatX", "BackgroundRepeatY", "BackgroundSize", "BackgroundClip",
    ]

    /// The colour of the member's only background picture; nil when it is not such a picture.
    static func ink(_ properties: [IRProperty]) -> InlineSpanRing.Ink? {
        if properties.contains(where: { placed.contains($0.type) }) { return nil }
        guard let layers = properties.last(where: { $0.type == "BackgroundImage" })?.data.arrayValue, layers.count == 1,
              let url = layers[0]["url"]?.stringValue, RootBackgroundUniformity.dataPngIs1x1(url),
              let comma = url.firstIndex(of: ","),
              let data = BackgroundURLImageResolver.dataURIPayload(header: String(url[..<comma]),
                                                           payload: String(url[url.index(after: comma)...])),
              let image = UIImage(data: data)?.cgImage,
              let space = CGColorSpace(name: CGColorSpace.sRGB) else { return nil }
        // One premultiplied RGBA pixel.
        var pixel = [UInt8](repeating: 0, count: 4)
        let drawn = pixel.withUnsafeMutableBytes { bytes -> Bool in
            guard let context = CGContext(data: bytes.baseAddress, width: 1, height: 1, bitsPerComponent: 8,
                                          bytesPerRow: 4, space: space,
                                          bitmapInfo: CGImageAlphaInfo.premultipliedLast.rawValue) else { return false }
            context.draw(image, in: CGRect(x: 0, y: 0, width: 1, height: 1))
            return true
        }
        guard drawn else { return nil }
        let alpha = Double(pixel[3]) / 255
        if alpha == 0 { return InlineSpanRing.Ink(r: 0, g: 0, b: 0, a: 0) }
        let channels = pixel.prefix(3).map { min(1, Double($0) / 255 / alpha) }
        return InlineSpanRing.Ink(r: channels[0], g: channels[1], b: channels[2], a: alpha)
    }
}
