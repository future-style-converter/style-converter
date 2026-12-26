package com.styleconverter.runtime.borders

// Fidelity wave 3 (applier campaign, lane B) — pinning tests for the
// Android border-style + border-image divergence fixes:
//
//  1. Chromium 3D palette: shade() paints the LIGHT band as the declared
//     color UNCHANGED and the DARK band per Blink Color::Dark()'s
//     subtractive model — RGB × max(0, (v − 0.33)/v), v = max(r,g,b) —
//     which reproduces the measured 155/239 = 0.649 at v = 0.937. (Wave 4
//     generalized the original single-point ×0.65 fit to this model and
//     added the dark-base Color::Light() special case — see
//     BorderFidelityWave4Test; the measured pins below still hold.) The
//     pre-wave-3 0.5 blends toward white/black tinted BOTH bands away
//     from the declared color, so every groove/ridge/inset/outset border
//     diverged from web on every band pixel.
//  2. Per-edge dash fitting: fittedDashIntervals() scales the nominal
//     dashed rhythm so an integer number of dashes spans each edge — the
//     edge starts AND ends on a full dash like Chromium; the fixed
//     [2w, w] rhythm truncated the final dash mid-way at the corners.
//  3. (SUPERSEDED) Border-image extra content inset: the wave-3 fix made
//     BorderImageBox pad max(0, resolvedWidth − computedBorderWidth). The
//     skeptic pass then showed even that partial inset violates
//     css-backgrounds-3 §5 — border-image properties do not affect layout
//     AT ALL; content is inset by border-width only (Chromium: border
//     10px + border-image-width 15px keeps the content inset at 10px).
//     extraContentInset was deleted; its former pins here went with it.
//     The successor pins live in BorderImageSpecFixesTest.

import androidx.compose.ui.graphics.Color
import com.styleconverter.runtime.borders.sides.BorderSideApplier
import org.junit.Assert.assertEquals
import org.junit.Test

class BorderFidelityWave3Test {

    // ── 1. Chromium 3D shade palette ─────────────────────────────────────

    @Test
    fun `light band is lifted by 0_33 of full scale`() {
        // Wave 58 (L7 U5): Chrome 155 lifts the light band of every colour up to
        // the luminance of grey 235; it kept the declared colour before.
        // v = 0.937: multiplier min(1, 1.267)/0.937 = 1.067.
        val light = BorderSideApplier.shade(Color(239 / 255f, 100 / 255f, 50 / 255f, 0.8f), lighten = true)
        assertEquals(255f, light.red * 255f, 1f)
        assertEquals(106.7f, light.green * 255f, 1f)
        assertEquals(53.3f, light.blue * 255f, 1f)
        assertEquals(0.8f, light.alpha, 0.01f)
    }

    @Test
    fun `dark band matches the measured web capture at v of 0_937`() {
        // Measured on the web capture: declared channel 239 → dark band
        // 155 (155/239 = 0.649). Blink Color::Dark() reproduces it:
        // v = 239/255 = 0.937, multiplier (0.937 − 0.33)/0.937 = 0.6479.
        val base = Color(239 / 255f, 100 / 255f, 50 / 255f)
        val dark = BorderSideApplier.shade(base, lighten = false)
        assertEquals(155f, dark.red * 255f, 1f)     // 239 × 0.6479 ≈ 154.9
        assertEquals(65f, dark.green * 255f, 1f)    // 100 × 0.6479 ≈ 64.8
        assertEquals(32.5f, dark.blue * 255f, 1f)   // 50 × 0.6479 ≈ 32.4
    }

    @Test
    fun `dark band preserves alpha`() {
        // Chromium darkens in-gamut without touching transparency.
        val dark = BorderSideApplier.shade(Color(1f, 1f, 1f, 0.4f), lighten = false)
        assertEquals(0.4f, dark.alpha, 0.001f)
    }

    // ── 2. Per-edge dash fitting ─────────────────────────────────────────

    @Test
    fun `an exact-fit edge keeps the nominal thick rhythm`() {
        // 160px edge at w=5: nominal [10, 5]; 11 dashes + 10 gaps = 160
        // exactly (the Chromium-measured fixture shape) — scale 1.0.
        assertEquals(
            listOf(10f, 5f),
            BorderSideApplier.fittedDashIntervals(160f, 5f).toList()
        )
    }

    @Test
    fun `a non-exact edge keeps the dash and stretches only the gap`() {
        // 97px at w=5: 7 dashes of 10 and 6 gaps of 4.5 (Blink SelectBestDashGap).
        val fitted = BorderSideApplier.fittedDashIntervals(97f, 5f)
        assertEquals(10f, fitted[0], 0.001f)
        assertEquals(4.5f, fitted[1], 0.001f)
        assertEquals(97f, 7 * fitted[0] + 6 * fitted[1], 0.001f)
    }

    @Test
    fun `thin widths fit with their own 3w-2w rhythm`() {
        // 218px at w=2: 22 dashes of 6 and 21 gaps of 4.095, the runs Chrome 155 paints.
        val fitted = BorderSideApplier.fittedDashIntervals(218f, 2f)
        assertEquals(6f, fitted[0], 0.001f)
        assertEquals(4.095f, fitted[1], 0.001f)
    }

    @Test
    fun `the 1px frame of inline-box-orthogonal-child-with-margins`() {
        // css-writing-modes: a 1px dashed blue frame, 200px tall — 40 dashes of 3.
        val fitted = BorderSideApplier.fittedDashIntervals(200f, 1f)
        assertEquals(3f, fitted[0], 0.001f)
        assertEquals(2.0513f, fitted[1], 0.001f)
    }

    @Test
    fun `short sides are solid or shrunk, as measured`() {
        // Chrome 155, 40px sides: 10px wide is solid; 8px wide is 16-8-16.
        assertEquals(listOf(40f, 0f), BorderSideApplier.fittedDashIntervals(40f, 10f).toList())
        assertEquals(listOf(16f, 8f), BorderSideApplier.fittedDashIntervals(40f, 8f).toList())
        assertEquals(listOf(12f, 2f), BorderSideApplier.fittedDashIntervals(40f, 6f).toList())
    }

    @Test
    fun `an edge shorter than one dash paints a single full dash`() {
        // 8px edge at w=5: n clamps to 1, the lone dash spans the whole
        // edge (solid) — Chromium's short-edge degenerate outcome.
        val fitted = BorderSideApplier.fittedDashIntervals(8f, 5f)
        assertEquals(8f, fitted[0], 0.001f)
    }

    @Test
    fun `degenerate zero-length edges fall back to the nominal rhythm`() {
        // Nothing to fit against — return dashedIntervals() unchanged so
        // the caller never sees NaN intervals.
        assertEquals(
            BorderSideApplier.dashedIntervals(5f).toList(),
            BorderSideApplier.fittedDashIntervals(0f, 5f).toList()
        )
    }

    // ── 3. Border-image extra content inset — REMOVED ────────────────────
    // See the header: extraContentInset was deleted per css-backgrounds-3
    // §6 (border-image never affects layout); BorderImageSpecFixesTest
    // pins the replacement dest-expansion behaviour.
}
