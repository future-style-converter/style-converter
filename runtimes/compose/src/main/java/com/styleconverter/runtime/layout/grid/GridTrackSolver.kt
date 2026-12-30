package com.styleconverter.runtime.layout.grid

// ── Wave 60 — track sizes of a grid on a page (css-grid-1 §12) ───────────
//
// Base sizes (§12.4), growth up to the maximum (§12.6), flexible tracks (§12.7), then
// `auto` tracks stretched over what is left (§12.8). For columns and for rows. A
// flexible track takes no automatic minimum here (`1fr` counts as `minmax(0, 1fr)`):
// the least width of a picture with `max-width: 100%` cannot be asked for in Compose.

import com.styleconverter.runtime.layout.grid.GridTrack.Bound

internal object GridTrackSolver {

    /**
     * @param room the grid's inner size, null when it is not limited (its content decides).
     * @param least, widest the content sizes of every track; [px] pixels per CSS pixel.
     * @param stretch `justify-content` / `align-content` is `normal` or `stretch`.
     */
    fun sizes(tracks: List<GridTrack>, least: List<Float>, widest: List<Float>, room: Float?, gap: Float,
              px: Float, stretch: Boolean): List<Float> {
        val n = tracks.size
        if (n == 0) return emptyList()
        fun size(b: Bound, i: Int, isMax: Boolean): Float = when (b) {
            is Bound.Px -> b.px * px
            // A share of nothing known is `auto` (§7.2.1).
            is Bound.Share -> room?.let { b.share.size(it, px) } ?: widest[i]
            Bound.MinContent -> least[i]
            Bound.MaxContent -> widest[i]
            Bound.Auto -> if (isMax) widest[i] else least[i]
        }
        val base = FloatArray(n) { size(tracks[it].min, it, isMax = false) }
        val limit = FloatArray(n) { if (tracks[it].fr > 0f) base[it] else maxOf(base[it], size(tracks[it].max, it, isMax = true)) }
        val gaps = gap * (n - 1)
        // §12.6: the same for every track until its maximum is reached.
        var left = if (room == null) Float.POSITIVE_INFINITY else room - gaps - base.sum()
        if (room == null) for (i in 0 until n) base[i] = limit[i]
        while (left > 0.01f && room != null) {
            val open = (0 until n).filter { limit[it] - base[it] > 0.01f }
            if (open.isEmpty()) break
            val step = minOf(left / open.size, open.minOf { limit[it] - base[it] })
            open.forEach { base[it] += step }
            left -= step * open.size
        }
        val flexible = (0 until n).filter { tracks[it].fr > 0f }
        if (flexible.isNotEmpty()) {
            if (room == null) {
                // §12.7.1 without a limit: one fr is what the widest item asks for.
                val fr = flexible.maxOf { maxOf(widest[it], base[it]) / maxOf(1f, tracks[it].fr) }
                flexible.forEach { base[it] = maxOf(base[it], fr * tracks[it].fr) }
                return base.toList()
            }
            // A track whose minimum is above its share leaves the sharing (§12.7.1).
            var sharing = flexible
            while (sharing.isNotEmpty()) {
                val others = (0 until n).filter { it !in sharing }.sumOf { base[it].toDouble() }.toFloat()
                val fr = (room - gaps - others).coerceAtLeast(0f) / maxOf(1f, sharing.sumOf { tracks[it].fr.toDouble() }.toFloat())
                val still = sharing.filter { fr * tracks[it].fr >= base[it] - 0.01f }
                if (still.size == sharing.size) { sharing.forEach { base[it] = fr * tracks[it].fr }; break }
                sharing = still
            }
            return base.toList()
        }
        val autos = (0 until n).filter { tracks[it].max == Bound.Auto }
        val free = if (room == null) 0f else room - gaps - base.sum()
        if (stretch && free > 0f) autos.forEach { base[it] += free / autos.size }
        return base.toList()
    }

    /** §12.5 for an item over several tracks: what is missing goes to its content tracks. */
    fun spanned(sizes: MutableList<Float>, tracks: List<GridTrack>, covered: IntRange, wanted: Float, gap: Float) {
        val open = covered.filter { tracks[it].max == Bound.Auto || tracks[it].max == Bound.MaxContent }
        if (open.isEmpty() || covered.any { tracks[it].fr > 0f }) return
        val missing = wanted - gap * (covered.count() - 1) - covered.sumOf { sizes[it].toDouble() }.toFloat()
        if (missing > 0f) open.forEach { sizes[it] += missing / open.size }
    }
}
