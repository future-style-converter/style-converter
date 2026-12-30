package com.styleconverter.runtime.spacing

// ChUnitMetrics — wave-18 lane 2 (pin P1): the CSS `ch` unit basis.
//
// css-values-4 §6.1.1 defines 1ch as the advance measure of the glyph '0' in
// the element's font, "in the inline axis of the element". This helper
// measures that advance with the SAME platform text engine Compose shells
// out to (android.graphics Paint/Typeface), so a `width: 63.1ch` box fits
// exactly 63 characters of the text it will actually render.
//
// Wave 52 lane L8 (vertical-wedges) closed two gaps in that sentence:
//  • M-A — WHICH face. A face-less element (no `font-family`) measured the
//    platform DEFAULT (Roboto) while the label paints the bundled Inter
//    (ComponentRenderer's `?: InterFontFamily` bottom-out). Measured on
//    wave51-fix css-writing-modes/ch-units-vrl-005..008: every 5ch box was
//    55 px against the ref's 63 (Inter '0' = 12.6 px at 20 px). The Inter
//    Typeface needs a Context this static object does not hold, so the
//    renderer BINDS one ([bindInterFace], called from RenderComponent via
//    the lane's seam patch) and that installs the loader
//    ([installDefaultTypeface]); with none installed (JVM tests, a caller
//    outside the renderer) the historical DEFAULT measurement stands and
//    is logged once. ONLY the two families the label paints as Inter take
//    the loader ([paintsInter]): null (no declaration — the `?:` bottom-
//    out) and InterFontFamily itself (a stack naming `Inter`). Every other
//    family keeps the face it paints: `FontFamily.Default` — what
//    CssFontFamilyResolver answers for `system-ui`, `fantasy` or a list
//    of unavailable names like `Arial` — paints the platform default
//    (Roboto), so it measures Typeface.DEFAULT exactly as before wave 52
//    (fix-pass defect: routing it to Inter sized `font-family: Arial;
//    width: 10ch` at 126 px around a ~111 px Roboto run). Only Inter
//    REGULAR is measured — the pre-wave-52 DEFAULT measurement ignored
//    weight too; one corpus carrier is bold (text-decoration-inset-004's
//    h1, `width: 15ch`), and its wrap is unchanged by the 21 px gap.
//  • M-B — WHICH axis. Under `vertical-*` + `text-orientation: upright` the
//    '0' stands up and its inline advance is its VERTICAL advance
//    (round(ascent) + round(descent), Chromium's arithmetic: 19 + 5 = 24 at
//    20 px Inter, so 5ch = 120 — the ref's orange square); every other mode
//    keeps the x-advance. The decision is `VerticalInlineAxis
//    .chAdvanceIsVertical`; callers pass the answer as [measure]'s flag.
//
// JVM unit tests have no Android graphics runtime: android.graphics.Paint is
// an unmocked stub that throws on construction. measure() catches every
// throwable and returns null, which the resolver maps to the spec's own
// 0.5em fallback (§6.1.1: "assumed to be 0.5em wide") — so the pure suite
// exercises the fallback lane deterministically, and pins the upright
// arithmetic through the injectable [verticalMetricsProbe].

import androidx.compose.ui.text.font.FontFamily
import com.styleconverter.runtime.typography.font.DocumentFontTypefaces

object ChUnitMetrics {

    // Measured advances keyed by (family cache name, font size, axis).
    // StyleApplier calls measure() once per applyConfig pass; a component
    // tree re-renders often, so we memoize. The axis is part of the key
    // because the same face at the same size has TWO ch advances (M-B).
    private val cache = HashMap<Triple<String, Float, Boolean>, Float?>()

    /** M-A: how the face-less DEFAULT measurement obtains the Inter Typeface
     *  the label paints. Installed by [bindInterFace] (the renderer owns a
     *  Context — `Resources.getFont(R.font.inter_regular)`); null (before
     *  any render, and every JVM test that does not install one) keeps
     *  the historical platform-DEFAULT measurement. `internal` so the unit
     *  suite can install a stub and restore it in tearDown. */
    @Volatile
    internal var defaultTypefaceLoader: (() -> android.graphics.Typeface?)? = null
    // The loader's answer, memoized once per install (a resource load is I/O).
    private var defaultTypefaceResolved = false
    private var defaultTypeface: android.graphics.Typeface? = null
    // One-shot latch: the DEFAULT-face breadcrumb is said once per process.
    private val defaultFaceLogged = java.util.concurrent.atomic.AtomicBoolean(false)

    /** Install (or, with null, remove) the M-A default-face loader. Clears
     *  the memo: the Inter-painted key changes with the loader ("default" ↔
     *  "inter") and every cached Inter-painted advance with it. */
    fun installDefaultTypeface(loader: (() -> android.graphics.Typeface?)?) {
        synchronized(cache) {
            defaultTypefaceLoader = loader
            defaultTypefaceResolved = false
            defaultTypeface = null
            boundContext = null
            cache.clear()
        }
    }

    // The application Context [bindInterFace] last installed a loader for —
    // the identity check that makes the per-composition call free.
    @Volatile
    private var boundContext: android.content.Context? = null

    /** M-A, the runtime's own install: the renderer hands over its Context
     *  (`LocalContext.current` in ComponentRenderer.RenderComponent — the
     *  lane's seam patch) and this installs a loader for the BUNDLED Inter
     *  Regular the face-less label paints (`InterFontFamily`'s
     *  `R.font.inter_regular`). Idempotent per application Context, so the
     *  renderer may call it on every composition: only the first call per
     *  process (or a new Context) installs, the rest return at the check.
     *  The load itself stays lazy — it runs on the first face-less ch
     *  measurement, never on a composition that measures nothing. */
    fun bindInterFace(context: android.content.Context) {
        // The application Context outlives every Activity: holding it in
        // this process-wide object cannot leak a window.
        val app = context.applicationContext ?: context
        // Same Context as last time → the loader is already installed.
        if (boundContext === app) return
        installDefaultTypeface {
            // Resources.getFont is API 26 (Android O); below it the loader
            // answers null and defaultMeasuringTypeface logs the DEFAULT
            // fallback once — never a crash on minSdk 24.
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O)
                app.resources.getFont(com.styleconverter.runtime.R.font.inter_regular)
            else null
        }
        // Recorded AFTER the install, which clears it (a manual install
        // must forget the bound Context so a later bind re-installs).
        boundContext = app
    }

    /** M-B: the (ascent, descent) probe in px, both positive, for a Typeface
     *  at a size — Paint.FontMetrics on device (ascent is negative there, so
     *  it is negated). Injectable for the JVM, exactly like
     *  DocumentFontTypefaces.typefaceLoader: without it no unit test could
     *  pin the round+round arithmetic. */
    internal var verticalMetricsProbe: (android.graphics.Typeface?, Float) -> Pair<Float, Float>? =
        { typeface, sizePx ->
            val fm = android.graphics.Paint().apply { this.typeface = typeface; textSize = sizePx }.fontMetrics
            (-fm.ascent) to fm.descent
        }

    /**
     * The advance of '0' in px for [fontFamily] at [fontSizePx] along the
     * element's inline axis — the x-advance, or with [inlineAxisUpright]
     * the vertical advance (M-B) — or null when platform metrics are
     * unavailable (pure-JVM tests, or a defensive failure inside the
     * graphics stack). Callers must treat null as "use the 0.5em spec
     * fallback" — never as zero. The flag defaults to false so every
     * pre-wave-52 two-argument caller is byte-identical.
     */
    fun measure(fontFamily: FontFamily?, fontSizePx: Float, inlineAxisUpright: Boolean = false): Float? {
        // Cache key: see [cacheName] — generic singletons by name, document
        // families by generation-stamped file, Inter-painted families
        // (null / InterFontFamily) by installed loader, the rest "default".
        val key = Triple(cacheName(fontFamily), fontSizePx, inlineAxisUpright)
        synchronized(cache) { if (cache.containsKey(key)) return cache[key] }
        val advance = measureUncached(fontFamily, fontSizePx, inlineAxisUpright)
        synchronized(cache) { cache[key] = advance }
        return advance
    }

    /** Stable name for the cache key — see [measure]. Internal (not private)
     *  so the unit suite can pin the keying without a device. */
    internal fun cacheName(fontFamily: FontFamily?): String = when (fontFamily) {
        // The five CSS generic families Compose models as singletons.
        FontFamily.Monospace -> "monospace"
        FontFamily.Serif -> "serif"
        FontFamily.SansSerif -> "sans-serif"
        FontFamily.Cursive -> "cursive"
        else -> {
            // wave-47 lane Z4 (SEAM 1): a registered document family measures
            // ITS OWN face, keyed by file path + registry generation so
            // document N's advance can never answer for document N+1's.
            val face = DocumentFontTypefaces.measuringFace(fontFamily)
            if (face != null) "doc:${DocumentFontTypefaces.generation}:${face.file.path}"
            // M-A: a family the label paints as Inter (null / InterFontFamily)
            // measures the INSTALLED Inter face when the renderer installed
            // one — a different face from "default", so a different key.
            else if (paintsInter(fontFamily) && defaultTypefaceLoader != null) "inter"
            // FontFamily.Default, any other family, or no loader: the
            // platform-DEFAULT measurement — the face those labels paint.
            else "default"
        }
    }

    /**
     * Wave 61: the bundled Inter in numbers, for the time a document is composed: nobody has a Context to read the font
     * file then. Units of the file over its em of 2048; InterMetricsTest reads the files.
     */
    internal object Inter {
        const val X_HEIGHT = 1118 / 2048.0
        const val CAP_HEIGHT = 1490 / 2048.0

        /** The advance of "0" in the face InterFontFamily takes for a weight (css-fonts-4 §5.2). */
        fun zero(weight: Int?): Double = when (weight ?: 400) {
            in 0..400 -> 1292
            in 401..500 -> 1322
            in 501..700 -> 1381
            else -> 1456
        } / 2048.0

        /** Ascent and descent of the face, each a whole number: the line of `normal`, and an upright "0". */
        fun line(px: Double): Double = (Math.round(px * 1984 / 2048) + Math.round(px * 494 / 2048)).toDouble()
    }

    /** M-A: does the label paint this family as the bundled Inter? True for
     *  null (ComponentRenderer's `textStyle.fontFamily ?: InterFontFamily`
     *  bottom-out — no font-family declared) and for InterFontFamily itself
     *  (CssFontFamilyResolver's answer for a stack naming `Inter`). False for
     *  `FontFamily.Default`: css-fonts-4 §5.2's UA default for a list of
     *  unavailable names, which Compose paints as the platform face, never
     *  Inter. Structural `==` so an equal font list counts as Inter too.
     *  Internal so the unit suite pins the split without a device. */
    internal fun paintsInter(fontFamily: FontFamily?): Boolean =
        fontFamily == null || fontFamily == com.styleconverter.runtime.typography.InterFontFamily

    internal fun typefaceOf(fontFamily: FontFamily?): android.graphics.Typeface? = resolveTypeface(fontFamily)

    /** Map the Compose family onto the android.graphics Typeface the text
     *  engine resolves it to (TextStyleApplier maps CSS "monospace" →
     *  FontFamily.Monospace etc.; Typeface mirrors that). */
    private fun resolveTypeface(fontFamily: FontFamily?): android.graphics.Typeface? = when (fontFamily) {
        FontFamily.Monospace -> android.graphics.Typeface.MONOSPACE
        FontFamily.Serif -> android.graphics.Typeface.SERIF
        FontFamily.SansSerif -> android.graphics.Typeface.SANS_SERIF
        // "cursive" has no Typeface constant; create() resolves the system
        // family of that name (falls back to default safely).
        FontFamily.Cursive -> android.graphics.Typeface.create("cursive", android.graphics.Typeface.NORMAL)
        // wave-47 lane Z4 (SEAM 1): a document @font-face family measures
        // THE REGISTERED face — the same file the label paints; null (not a
        // document family) falls through to the face the label paints:
        // Inter (M-A loader) for null / InterFontFamily, the platform
        // DEFAULT for FontFamily.Default and any other family — the
        // pre-wave-52 measurement, which matches what those labels paint.
        else -> DocumentFontTypefaces.typefaceFor(fontFamily)
            ?: if (paintsInter(fontFamily)) defaultMeasuringTypeface() else android.graphics.Typeface.DEFAULT
    }

    /** M-A: the face an Inter-painted element (null / InterFontFamily)
     *  measures against — the installed Inter loader's Typeface, else the
     *  platform DEFAULT with a one-shot breadcrumb (no silent fallthrough:
     *  the label paints Inter, so a DEFAULT measurement is a known
     *  55-vs-63 px gap, not a routine case). */
    private fun defaultMeasuringTypeface(): android.graphics.Typeface? {
        val loader = defaultTypefaceLoader
        if (loader != null) {
            // Memo hit (a cached null too): one resource load per install.
            synchronized(cache) { if (defaultTypefaceResolved) return defaultTypeface ?: platformDefault("Inter loader answered null") }
            // Load OUTSIDE the lock: a resource load is real I/O.
            val loaded = runCatching { loader() }.getOrNull()
            synchronized(cache) { defaultTypeface = loaded; defaultTypefaceResolved = true }
            return loaded ?: platformDefault("Inter loader answered null")
        }
        return platformDefault("no Inter loader installed")
    }

    /** The platform DEFAULT face, with the M-A breadcrumb said once. */
    private fun platformDefault(reason: String): android.graphics.Typeface? {
        // runCatching: android.util.Log is an unmocked stub on the JVM.
        if (defaultFaceLogged.compareAndSet(false, true)) runCatching {
            android.util.Log.i(
                "ChUnitMetrics",
                "ch:default-face — $reason; measuring the platform DEFAULT face, which the label " +
                    "does not paint (it paints Inter): face-less ch boxes may read 55/63 of the ref",
            )
        }
        return android.graphics.Typeface.DEFAULT
    }

    /** The actual platform measurement — isolated so measure() can memoize. */
    private fun measureUncached(fontFamily: FontFamily?, fontSizePx: Float, inlineAxisUpright: Boolean): Float? = try {
        // Face resolution isolated: on the JVM the android.graphics stub
        // throws or answers null here, and the upright probe below must
        // still run (with a null Typeface) so the pure suite can pin it.
        val typeface = runCatching { resolveTypeface(fontFamily) }.getOrNull()
        if (inlineAxisUpright) verticalAdvance(typeface, fontSizePx) else horizontalAdvance(typeface, fontSizePx)
    } catch (_: Throwable) {
        // Pure-JVM tests (unmocked android.graphics) land here → null →
        // spec fallback. Never crash a render path over a metric.
        null
    }

    /**
     * The paint flags [horizontalAdvance] measures under — wave-52 closing
     * gate. css-values-4 §6.1.1's "advance measure" is a FONT metric, and
     * the pre-fix probe answered a rasteriser's instead, twice over: a
     * plain `Paint()` HINTS its advances to whole pixels, and
     * `Paint.measureText` then returns `Math.ceil` of the run. Measured on
     * the wave52-final gate: '0' of the 0.6em monospace face at 32 px
     * answered 19 (font: 19.2), so `width: 10ch` was 190 px around a ref
     * box of 192 (css-text/hyphens/hyphens-manual-011 android: dark bbox
     * 194 px wide against the ref's 197) and an N-ch box held N−1 glyphs;
     * Inter's '0' at 20 px answered 13 (font: 12.6), so every `5ch` box of
     * css-writing-modes/ch-units-vrl-005..008 was 65 px against the ref's
     * 63. LINEAR_TEXT asks for the font's unhinted advance and
     * SUBPIXEL_TEXT keeps its fraction. Internal so the JVM suite can pin
     * the value (android.graphics constants are compile-time ints).
     */
    internal const val ADVANCE_PAINT_FLAGS: Int =
        android.graphics.Paint.LINEAR_TEXT_FLAG or android.graphics.Paint.SUBPIXEL_TEXT_FLAG

    /**
     * Device pixels per runtime px (the display density) — wave-52 closing
     * gate, the basis of [fitSafePx]. Read from the Context the renderer
     * bound ([bindInterFace]); null before any render and on the JVM, where
     * [fitSafePx] is then the identity. Injectable for the unit suite,
     * exactly like [verticalMetricsProbe].
     */
    internal var devicePixelsPerPx: () -> Float? =
        { (boundContext?.resources ?: android.content.res.Resources.getSystem())?.displayMetrics?.density }

    /** Float noise just above a whole device pixel that [fitSafePx] still
     *  reads as that pixel (504.0003 is "504", not "504 and a bit"). */
    private const val SNAP_NOISE = 1e-3f

    /**
     * A `ch`-derived length, rounded UP to a whole DEVICE pixel — wave-52
     * closing gate.
     *
     * `width: Nch` is written to hold exactly N glyphs of a fixed-pitch
     * face, and with the font's own advance ([ADVANCE_PAINT_FLAGS]) the two
     * sides are EQUAL in real numbers: N × advance. Compose then rounds the
     * box to the NEAREST whole device pixel while Minikin compares the
     * unrounded line against it, with no tolerance — so a box that rounds
     * DOWN pushes the last word to the next line. Measured on the
     * wave52-probe run, css-overflow/line-clamp/block-ellipsis-023/-024
     * (`width: 32ch`, 13 px monospace, '0' = 7.8): 249.6 px = 655.2 device
     * px rounded to 655 under a 655.2-px line, and "…are 4 lines" broke
     * after "4" (android P 0.9736 → f 0.9496). Rounding UP instead is the
     * whole fix; the box grows by LESS than one device pixel (0.38 px at
     * the gate's density) — before wave 52 the same boxes were up to 6 px
     * off the reference.
     *
     * A length already ON a device pixel is left exactly there. The first
     * draft added a pixel to those too ("strictly above", against float
     * noise in an exact tie — Chromium's NGLineBreaker fits against
     * `available_width.AddEpsilon()`), and the wave52-probe2 run measured
     * the price: the upright `5ch` = 120 px = 315-device-px squares of
     * css-writing-modes/ch-units-vrl-003/-004 became 316 and both cells
     * fell from P 0.9504 to f 0.9440. KNOWN GAP, therefore: an exact tie
     * (N × advance × density a whole number, e.g. `10ch` at 32 px
     * monospace = 504) has no headroom, and holds only while Minikin's
     * summed advances do not exceed it by float noise. No corpus document
     * is observed to break there (hyphens-manual-011, the 504 tie, fits).
     *
     * Identity for a non-positive / non-finite length (a negative ch margin
     * must not move) and when the density is unknown (JVM tests, a caller
     * outside the renderer): there the pre-snap value stands.
     */
    fun fitSafePx(px: Float): Float {
        // No density → nothing to snap against (see [devicePixelsPerPx]).
        val scale = runCatching { devicePixelsPerPx() }.getOrNull()
            ?.takeIf { it.isFinite() && it > 0f } ?: return px
        // Only a real, positive extent is a box that has to hold glyphs.
        if (!px.isFinite() || px <= 0f) return px
        // ceil(−noise): up to the next device pixel, exact ties stay put.
        return kotlin.math.ceil(px * scale - SNAP_NOISE) / scale
    }

    /** The x-advance of '0' — css-values-4's "advance measure" — in px
     *  because textSize is set in px (the runtime's px==dp space). */
    private fun horizontalAdvance(typeface: android.graphics.Typeface?, sizePx: Float): Float? {
        // Linear, sub-pixel metrics: the font's own advance (see the flags).
        val paint = android.graphics.Paint(ADVANCE_PAINT_FLAGS).apply { this.typeface = typeface; textSize = sizePx }
        // Paint.getRunAdvance (API 23), NOT measureText: measureText rounds
        // the run UP to a whole pixel, which is the second half of the
        // defect above. One glyph, no context, LTR, advance at its end.
        // Non-positive/NaN results mean the stub or a broken font — treat
        // as unavailable so the caller uses the 0.5em spec fallback.
        return paint.getRunAdvance("0", 0, 1, 0, 1, false, 1).takeIf { it.isFinite() && it > 0f }
    }

    /** M-B: the vertical advance of an upright '0' = round(ascent) +
     *  round(descent) — the glyph's em box as Chromium sizes an upright
     *  line (19 + 5 = 24 at 20 px Inter, whose hhea 1984/494 over 2048 give
     *  19.375 / 4.82). Each half rounds separately, as the ref's 24 (not
     *  24.2) shows. Internal so the JVM pin can call it with the stub probe. */
    internal fun verticalAdvance(typeface: android.graphics.Typeface?, sizePx: Float): Float? {
        val (ascent, descent) = verticalMetricsProbe(typeface, sizePx) ?: return null
        // A broken probe (NaN/∞) is "unavailable", never a zero box.
        if (!ascent.isFinite() || !descent.isFinite()) return null
        return (Math.round(ascent) + Math.round(descent)).toFloat().takeIf { it > 0f }
    }
}
