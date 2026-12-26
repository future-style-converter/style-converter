//
//  UABrokenImage.swift
//  StyleEngine/widgets — wave 58 (lane L29).
//
//  The icon a browser shows where a picture is missing. An `<input type=image>`
//  without a picture is drawn as this 16x16 icon followed by its alternative
//  text (HTML §4.10.5.1.19 and §15.4.2). The drawing below is our own
//  low-colour version of it: a grey frame with a folded corner, sky, a cloud, a
//  hill, and a cut across the lower right corner that lets the page show
//  through. Twin: UABrokenImage.kt, same rows.
//

import CoreGraphics

enum UABrokenImage {

    /// One letter per pixel; a dot is transparent.
    private static let rows: [String] = [
        "FFFFFFFFFFFf....",
        "FPPPPPPPPPfFf...",
        "FSsssssssPffff..",
        "FSssPWWssPffWPf.",
        "FSsPWWWWssfFFFFF",
        "FSPWWWWWssSPPPPF",
        "FSsSSSSSSSssssPF",
        "FSsSSSSSSSSSSsPF",
        "FSSSSSSSSSSSSsP.",
        "FSSSSSSggSSSSs..",
        "FSSSgGGGGggSP...",
        "FSSgGGGGGGGl..PF",
        "FSgGGGGGGGl..PSF",
        "FSgGGGGGGl..lgSF",
        "FgGGGGGGP..lGGgF",
        "FFFFFFFP..fFFFFF",
    ]

    private static func color(_ c: Character) -> UInt32? {
        switch c {
        case "F": return 0xFF949494  // frame
        case "f": return 0xFFBDBEC0  // fold
        case "W": return 0xFFFFFFFF  // cloud
        case "P": return 0xFFEEF3FC  // light edge
        case "s": return 0xFFD6E3F9  // upper sky
        case "S": return 0xFFC8D7F2  // lower sky
        case "g": return 0xFF8CBE97  // hill against the sky
        case "G": return 0xFF58AE39  // hill
        case "l": return 0xFFC4E1B9  // hill against the cut
        default: return nil
        }
    }

    /// The icon at the box origin: one fill per run of equal pixels in a row.
    static let ops: [UAWidgetOp] = {
        var out: [UAWidgetOp] = []
        for (y, line) in rows.enumerated() {
            let row = Array(line)
            var x = 0
            while x < row.count {
                var end = x
                while end < row.count, row[end] == row[x] { end += 1 }
                if let c = color(row[x]) {
                    out.append(.fillRect(x: CGFloat(x), y: CGFloat(y), w: CGFloat(end - x), h: 1, color: c))
                }
                x = end
            }
        }
        return out
    }()
}
