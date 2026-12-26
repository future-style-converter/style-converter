// typography/inline — wave 59 (lane L3): where SwiftUI puts the baselines of a
// text whose lines hold members of another size, or raised ones.
import CoreGraphics

/// MemberLineRows — `MemberBox` needs the row its letters stand on. SwiftUI makes
/// every line as high as its largest letters and does not know CSS line boxes, so
/// `ShiftedSpanLineGrowth`, which counts what `line-height` adds to the box of the
/// paragraph, is the wrong ruler: in a 24px line a 26px word stands 9.7px lower in
/// the text's own space, not 3px. Compose asks its layout result instead
/// (MemberBoxPaint.kt).
enum MemberLineRows {

    /// How far a face reaches above and below the baseline.
    struct Reach: Equatable {
        var up: CGFloat
        var down: CGFloat
    }

    /// Letters of the drawn string with a face of their own.
    struct Run: Equatable {
        let range: Range<Int>
        let reach: Reach
    }

    /// The baseline of every line, from the top of the text. `lines` are the
    /// letters of each line without the break; `spacing` stands between two lines.
    static func baselines(lines: [Range<Int>], runs: [Run], base: Reach, spacing: CGFloat) -> [CGFloat] {
        var out: [CGFloat] = []
        var y: CGFloat = 0
        for (i, line) in lines.enumerated() {
            let here = runs.map { ($0.range.clamped(to: line), $0.reach) }.filter { !$0.0.isEmpty }
            // The paragraph's own face counts only where a letter has it: a
            // line that is all `<code>` is as high as `<code>`.
            let covered = here.reduce(0) { $0 + $1.0.count }
            var reaches = here.map(\.1)
            if covered < line.count || line.isEmpty { reaches.append(base) }
            let up = reaches.map(\.up).max() ?? base.up
            let down = reaches.map(\.down).max() ?? base.down
            if i > 0 { y += spacing }
            out.append(y + up)
            y += up + down
        }
        return out
    }
}
