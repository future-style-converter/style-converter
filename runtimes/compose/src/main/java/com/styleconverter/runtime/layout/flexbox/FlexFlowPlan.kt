package com.styleconverter.runtime.layout.flexbox

// ── Wave 60 — the arithmetic of a flex container solved while measuring ──
//
// css-flexbox-1 §9.3 (lines), §9.7 (flexing, FlexSizeResolver), §8.1 and §9.5
// (auto margins, justify-content), §9.4 (align-content). No layout API here, so
// that every rule can be tested without a device.

internal object FlexFlowPlan {

    enum class Spread { START, END, CENTER, BETWEEN, AROUND, EVENLY, STRETCH }

    /** The items of each line, by their hypothetical sizes. */
    fun lines(sizes: List<Float>, room: Float?, gap: Float, wraps: Boolean): List<IntRange> {
        if (!wraps || room == null || sizes.size < 2) return listOf(sizes.indices)
        val out = mutableListOf<IntRange>()
        var first = 0
        var used = sizes[0]
        for (i in 1 until sizes.size) {
            // Half a pixel of tolerance: thirds and em sizes do not add up exactly.
            if (used + gap + sizes[i] > room + 0.5f) {
                out += first until i
                first = i
                used = sizes[i]
            } else used += gap + sizes[i]
        }
        return out + listOf(first until sizes.size)
    }

    /** The used main sizes of one line: grown or shrunk to [room]. */
    fun flexed(bases: List<Float>, mins: List<Float>, maxes: List<Float>, grow: List<Float>, shrink: List<Float>,
               room: Float?, gap: Float): List<Float> {
        fun clamped(i: Int) = maxOf(mins[i], minOf(maxes[i], bases[i]))
        if (room == null) return bases.indices.map(::clamped)
        // §9.7 step 1: the hypothetical sizes say whether the line grows or shrinks.
        val items = bases.indices.map { i ->
            FlexSizeResolver.Item(bases[i].toDouble(), grow[i].toDouble(), shrink[i].toDouble(),
                mins[i].toDouble(), maxes[i].toDouble())
        }
        // §9.7 step 4b: factors that add up to less than 1 take only that part of the room.
        val sum = grow.sum()
        val spare = room - bases.sum() - gap * (bases.size - 1)
        val taken = if (spare > 0f && sum > 0f && sum < 1f) room - spare * (1f - sum) else room
        return FlexSizeResolver.resolve(taken.toDouble(), gap.toDouble(), items)?.map { it.toFloat() } ?: bases.indices.map(::clamped)
    }

    /** Where each of [sizes] begins in [room]; [auto] margins take the free space first (§8.1). */
    fun starts(sizes: List<Float>, room: Float, gap: Float, spread: Spread, auto: List<FlexAutoMargins.Ends>? = null): List<Float> {
        val free = room - sizes.sum() - gap * (sizes.size - 1)
        val autos = auto?.sumOf { it.count } ?: 0
        val share = if (autos > 0 && free > 0f) free / autos else 0f
        val n = sizes.size
        var cursor = 0f
        var between = 0f
        if (share == 0f) {
            // A line that is too long stands at the start under the `space-*` words (css-align-3 §5.3).
            val some = maxOf(0f, free)
            when (spread) {
                Spread.START, Spread.STRETCH -> Unit
                Spread.END -> cursor = free
                Spread.CENTER -> cursor = free / 2f
                Spread.BETWEEN -> if (n > 1) between = some / (n - 1)
                Spread.AROUND -> { between = some / n; cursor = between / 2f }
                Spread.EVENLY -> { between = some / (n + 1); cursor = between }
            }
        }
        return sizes.mapIndexed { i, size ->
            if (share > 0f && auto!![i].start) cursor += share
            val at = cursor
            cursor += size + gap + between
            if (share > 0f && auto!![i].end) cursor += share
            at
        }
    }

    /** `align-content: normal | stretch`: what every line gets more of a definite [room] (§9.4 step 9). */
    fun stretchedLines(lines: List<Float>, room: Float?, gap: Float, spread: Spread): List<Float> {
        if (room == null || spread != Spread.STRETCH) return lines
        val free = room - lines.sum() - gap * (lines.size - 1)
        return if (free <= 0f) lines else lines.map { it + free / lines.size }
    }
}
