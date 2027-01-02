package com.styleconverter.runtime.images

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.styleconverter.runtime.borders.sides.BorderSideConfig
import com.styleconverter.runtime.borders.sides.BorderSideExtractor
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.renderer.LocalWptCaptureMode
import com.styleconverter.runtime.core.types.LengthValue
import com.styleconverter.runtime.sizing.BoxSizingKeyword
import com.styleconverter.runtime.sizing.SizingExtractor
import com.styleconverter.runtime.spacing.SpacingContext
import com.styleconverter.runtime.spacing.SpacingExtractor
import com.styleconverter.runtime.spacing.resolveToDp
import kotlinx.serialization.json.JsonElement

/**
 * ReplacedImageContent — the Compose paint half of wave-39 lane A2: a
 * component that IS a replaced element paints its delivered raster instead of
 * the text/placeholder content every other leaf paints.
 *
 * Kept out of ComponentRenderer.kt (already 6 000+ lines) and beside the
 * registry that feeds it, so the whole channel — deliver, decode, size, paint —
 * reads as one folder. The renderer's only involvement is a four-line mount
 * hook next to the UA-widget one, which is the same shape for the same reason:
 * a replaced element's content REPLACES the normal content path.
 */
object ReplacedImageContent {

    /** The `meta.sourceTag` values that carry replaced content, mirroring the
     *  producer's table (tools/titan/extract-fixture.mjs REPLACED_SRC_TAGS)
     *  and the feeder's corroborating copy in feed-lib.mjs.
     *
     *  `<input type=image>` is deliberately absent: `input` is a WIDGET tag
     *  owned by the UA-widget lane, whose mount hook runs first and returns —
     *  so admitting it here could only ever create an ordering dependency
     *  between two hooks that today have none. */
    private val REPLACED_TAGS = setOf("img", "embed", "object", "video")

    /**
     * Does this component paint replaced image content? True only when the
     * wire carries BOTH halves of the identity — a replaced `meta.sourceTag`
     * and a non-blank `meta.attrs.src`.
     *
     * A tag with no src is NOT a candidate: an `<img>` with no source renders
     * as its alt text in a browser, which is the existing text/placeholder
     * path, so claiming it here would paint nothing where something was
     * painted before.
     */
    fun isCandidate(component: IRComponent): Boolean {
        val tag = component._tag?.lowercase() ?: return false
        if (tag !in REPLACED_TAGS) return false
        return !component.attrs?.src.isNullOrBlank()
    }

    /**
     * Paint one replaced element's content inside the box the style chain has
     * already sized, or return false when nothing could be delivered.
     *
     * Returning FALSE rather than painting a placeholder is the contract: the
     * caller then runs its normal content path, which is byte-for-byte the
     * behaviour every capture had before this channel existed. An undelivered
     * asset must look like an undelivered asset, not like a renderer bug.
     *
     * @param widthDefinite  the style chain gave the box a used inline size
     * @param heightDefinite the style chain gave the box a used block size
     */
    @Composable
    fun Paint(
        component: IRComponent,
        widthDefinite: Boolean,
        heightDefinite: Boolean,
    ): Boolean {
        val whole = DocumentImageRegistry.resolve(component.attrs?.src) ?: return false
        // The (type, data) pair list every extractor below consumes — built
        // once so object-fit and the §10.4 bounds read the SAME properties.
        val props = component.properties.map { it.type to it.data }
        val decoded = androidx.compose.runtime.remember(whole, props) {
            ObjectViewBox.of(props, whole.bitmap.width, whole.bitmap.height)?.let { ObjectViewBox.cut(whole, it) } ?: whole }
        // object-fit / object-position, read from the SAME per-property
        // extractor the images/ triplet already ships (wave-8). This is the
        // wiring its own applier header called for: "When a content-image
        // channel lands, route its raster through … with the objectFit keyword
        // mapped". `contentScale` only has an effect once the content box and
        // the raster disagree, i.e. in the FILL_BOTH / ratio modes below.
        val fit = ObjectFitExtractor.extractObjectFitConfig(props)
        // §10.3.2 used-content-size decision (pure, twinned on iOS).
        val mode = ReplacedBoxSizing.mode(widthDefinite, heightDefinite, decoded.aspectRatio)
        // The intrinsic size through §10.4's min/max resolution (wave-42 W6 —
        // identity when no bounds are declared, so every pre-wave-42 capture
        // is byte-identical). Read by the three rows that use an intrinsic
        // dimension. §10.4 bounds live on the SAME wire properties the sizing
        // chain clamps the box with, so box and content stay agreed.
        val used = constrainedAutoContentSize(
            properties = props,
            // The chain's own box-sizing tri-state resolution needs the WPT
            // flag (unset defaults to content-box ONLY there —
            // SizingApplier.effectiveBoxSizing's pinned decision).
            wptCaptureMode = LocalWptCaptureMode.current,
            intrinsicWidthPx = decoded.intrinsicWidthPx.toFloat(),
            intrinsicHeightPx = decoded.intrinsicHeightPx.toFloat(),
            aspectRatio = decoded.aspectRatio,
        )
        // Wave 60: on a page the picture knows its room (ReplacedPageSize).
        val onPage = com.styleconverter.runtime.core.renderer.LocalWptComposedMode.current
        val box = SizingExtractor.extractSizingConfig(props, LocalWptCaptureMode.current)
        // Wave 64: asked for its width, a picture with a height answers with that height times its ratio.
        val byHeight = if (!onPage || mode != ReplacedBoxSizing.Mode.HEIGHT_FILLS_RATIO_WIDTH) null
            else sizeByHeight(props, LocalWptCaptureMode.current, decoded.aspectRatio!!)
        val sizing = when (mode) {
            // Fill the box the chain produced; object-fit maps the raster in.
            ReplacedBoxSizing.Mode.FILL_BOTH -> Modifier.fillMaxSize()
            // One axis declared, the other derived from the intrinsic ratio.
            // `aspectRatio` is Compose's own §10.6.2: it resolves the free
            // axis from the constrained one. matchHeightConstraintsFirst
            // selects WHICH axis is treated as constrained, so the two rows
            // differ only in that flag.
            ReplacedBoxSizing.Mode.WIDTH_FILLS_RATIO_HEIGHT -> if (onPage) Modifier.fillMaxWidth().then(ReplacedPageHeight(
                PagePictures.declaredRatio(props) ?: decoded.aspectRatio!!, (box.minHeight as? LengthValue.Exact)?.px?.toFloat() ?: 0f))
                else Modifier.fillMaxWidth().aspectRatio(decoded.aspectRatio!!, false)
            ReplacedBoxSizing.Mode.HEIGHT_FILLS_RATIO_WIDTH ->
                (byHeight?.let(::ReplacedKnownWidth) ?: Modifier).fillMaxHeight().aspectRatio(decoded.aspectRatio!!, true)
            // One axis declared and no ratio (wave-56 L19 U1): the declared
            // axis fills, the free one is its own (min/max-clamped) intrinsic
            // dimension — with no ratio [used] clamps the axes independently.
            ReplacedBoxSizing.Mode.WIDTH_FILLS_INTRINSIC_HEIGHT ->
                Modifier.fillMaxWidth().height(used.heightPx.dp)
            ReplacedBoxSizing.Mode.HEIGHT_FILLS_INTRINSIC_WIDTH ->
                Modifier.fillMaxHeight().width(used.widthPx.dp)
            // Neither axis declared: the wrapping Box hugs the resolved size.
            // CSS px == dp at the 160 dpi capture density, the identity every
            // geometry constant here assumes.
            ReplacedBoxSizing.Mode.INTRINSIC ->
                if (onPage) ReplacedPageSize(used, ReplacedPageSize.share(box)) else Modifier.size(used.widthPx.dp, used.heightPx.dp)
        }
        Image(
            bitmap = decoded.bitmap,
            contentDescription = description(component),
            contentScale = fit.contentScale,
            filterQuality = ObjectViewBox.quality(props),
            alignment = (fit.alignment as? ObjectOffset)?.copy(density = androidx.compose.ui.platform.LocalDensity.current.density) ?: fit.alignment,
            modifier = (if (onPage && mode != ReplacedBoxSizing.Mode.INTRINSIC && ReplacedPageSize.yields(box))
                ReplacedYieldingWidth(byHeight ?: used) else Modifier).then(sizing).then(corners(props)),
        )
        return true
    }

    /** What a screen reader says: the `alt` text (HTML, the img element). An empty or a missing one says nothing. */
    internal fun description(component: IRComponent): String? = (component.attrs?.alt ?: component._text)?.trim()?.takeIf { it.isNotEmpty() }

    /**
     * Wave-42 W6 — the wire half of §10.4: read the min/max bounds off the
     * component's properties, convert each to CONTENT-BOX px, and hand them to
     * [ReplacedBoxSizing.constrainAutoSize]. Pure (no composition) so the JVM
     * suite pins the border-box band arithmetic without a device.
     *
     * Bound conversion (css-sizing-3 §3, mirroring the sizing chain's own
     * semantics so the box and its content can never disagree):
     *   * effective `content-box` — the declared bound IS the content bound;
     *   * everything else (explicit `border-box`, or unset = the chain's
     *     border-box status quo) — content bound = declared − (padding +
     *     used border) band on that axis, floored at 0 (a bound smaller than
     *     its own bands leaves a zero content box, css-ui-3 §3.1's floor).
     * Only [LengthValue.Exact] bounds participate: `none` means unbounded and
     * a %/em bound has no resolvable px here (documented narrowing — the
     * chain still clamps the BOX by it at layout time).
     */
    internal fun constrainedAutoContentSize(
        properties: List<Pair<String, JsonElement?>>,
        wptCaptureMode: Boolean,
        intrinsicWidthPx: Float,
        intrinsicHeightPx: Float,
        aspectRatio: Float?,
    ): ReplacedBoxSizing.UsedSize {
        // The SAME extractor the sizing chain runs, WPT tri-state included
        // (SizingExtractor resolves effectiveBoxSizing internally), so the
        // keyword this reads is the keyword the chain clamped with.
        val sizing = SizingExtractor.extractSizingConfig(properties, wptCaptureMode)
        // Effective content-box needs no band; border-box (explicit or the
        // unset status quo) subtracts the padding+border band per axis.
        val (bandX, bandY) =
            if (sizing.boxSizing == BoxSizingKeyword.CONTENT_BOX) 0f to 0f
            else paddingAndBorderBands(properties)
        // One declared bound → content-box px, or null when unresolvable.
        fun bound(v: LengthValue?, band: Float): Float? =
            (v as? LengthValue.Exact)?.px?.toFloat()?.minus(band)?.coerceAtLeast(0f)
        // The pure §10.4 table, in content-box px throughout.
        return ReplacedBoxSizing.constrainAutoSize(
            intrinsicWidthPx = intrinsicWidthPx,
            intrinsicHeightPx = intrinsicHeightPx,
            aspectRatio = aspectRatio,
            minWidthPx = bound(sizing.minWidth, bandX),
            maxWidthPx = bound(sizing.maxWidth, bandX),
            minHeightPx = bound(sizing.minHeight, bandY),
            maxHeightPx = bound(sizing.maxHeight, bandY),
        )
    }

    /** §10.3.2 rule 2: the content box of a picture with a height in px and no width, inside its limits; null without such a height. */
    internal fun sizeByHeight(properties: List<Pair<String, JsonElement?>>, wptCaptureMode: Boolean, ratio: Float): ReplacedBoxSizing.UsedSize? {
        val sizing = SizingExtractor.extractSizingConfig(properties, wptCaptureMode)
        val declared = ((sizing.height ?: sizing.blockSize) as? LengthValue.Exact)?.px?.toFloat() ?: return null
        val band = if (sizing.boxSizing == BoxSizingKeyword.CONTENT_BOX) 0f else paddingAndBorderBands(properties).second
        val height = (declared - band).coerceAtLeast(0f)
        return constrainedAutoContentSize(properties, wptCaptureMode, height * ratio, height, ratio)
    }

    /** Wave 60 (U8) — the picture ends at the curve of its content edge (ReplacedCorners). */
    @Composable
    private fun corners(properties: List<Pair<String, JsonElement?>>): Modifier {
        if (!LocalWptCaptureMode.current) return Modifier
        val radius = com.styleconverter.runtime.borders.radius.BorderRadiusExtractor.extractRadiusConfig(properties)
        if (!radius.hasRadius) return Modifier
        val pad = SpacingExtractor.extractPaddingConfig(properties).resolve(isRtl = false)
        val ctx = SpacingContext(percentIndefiniteAsZero = true)
        fun side(v: LengthValue?, s: BorderSideConfig) =
            resolveToDp(v, ctx).value.coerceAtLeast(0f) + if (s.hasBorder) s.width?.value ?: 0f else 0f
        val borders = BorderSideExtractor.extractBorderConfig(properties)
        return Modifier.clip(ReplacedCorners(radius, listOf(side(pad.left, borders.start), side(pad.top, borders.top),
            side(pad.right, borders.end), side(pad.bottom, borders.bottom))))
    }

    /**
     * Per-axis padding + USED border band, px — the amount a border-box bound
     * exceeds its content bound. Mirrors SizingExtractor.contentBoxInflation
     * line for line (that helper is private and gated on content-box, where
     * this caller needs the band for the border-box direction): padding rides
     * SpacingExtractor with the §5.2.1 indefinite-percent-as-zero context,
     * borders ride the [BorderSideConfig.hasBorder] gate so `border-style:
     * none` contributes 0 (CSS 2.1 §8.5.3) — one definition of "band" keeps
     * inflation and deflation from ever drifting.
     */
    private fun paddingAndBorderBands(
        properties: List<Pair<String, JsonElement?>>
    ): Pair<Float, Float> {
        // Padding resolved exactly as PaddingApplier will inset it; the
        // indefinite percent basis contributes zero (css-sizing-3 §5.2.1),
        // matching the sizing chain's static resolution.
        val pad = SpacingExtractor.extractPaddingConfig(properties).resolve(isRtl = false)
        val ctx = SpacingContext(percentIndefiniteAsZero = true)
        fun side(v: LengthValue?): Float = resolveToDp(v, ctx).value.coerceAtLeast(0f)
        // Border band — only sides that actually paint consume space.
        val borders = BorderSideExtractor.extractBorderConfig(properties)
        fun band(s: BorderSideConfig): Float = if (s.hasBorder) s.width?.value ?: 0f else 0f
        return Pair(
            // Inline axis: left + right padding plus start + end borders.
            side(pad.left) + side(pad.right) + band(borders.start) + band(borders.end),
            // Block axis: top + bottom padding plus top + bottom borders.
            side(pad.top) + side(pad.bottom) + band(borders.top) + band(borders.bottom),
        )
    }
}
