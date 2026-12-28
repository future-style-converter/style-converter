package com.styleconverter.runtime.sizing

// Phase 3 SizingExtractor — reads the 13 sizing IR property types into a
// SizingConfig. All length-shaped IR goes through the Phase 1 extractLength()
// primitive, which already handles the following shapes that show up here:
//   {"type":"length","px":N}             — Width/Height absolute
//   {"type":"length","original":{v,u}}   — Width/Height relative (em/vw/…)
//   {"type":"percentage","value":N}      — Width/Height percent
//   {"type":"none"}                      — MinWidth/MaxWidth `none`
//   {"fit-content":<inner>}              — bounded fit-content
//   {"px":N} / bare-number / "auto"…     — SizeValue shape for logical sizes
//
// AspectRatio has its own wire shape, so we dispatch to extractAspectRatio().

import com.styleconverter.runtime.borders.sides.BorderSideConfig
import com.styleconverter.runtime.borders.sides.BorderSideExtractor
import com.styleconverter.runtime.core.types.LengthValue
import com.styleconverter.runtime.core.types.extractLength
import com.styleconverter.runtime.spacing.SpacingContext
import com.styleconverter.runtime.spacing.SpacingExtractor
import com.styleconverter.runtime.spacing.resolveToDp
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

object SizingExtractor {

    /**
     * Property-type strings owned by this extractor. Used by LayoutFacade
     * (isLayoutProperty) to route IR entries to us.
     */
    val PROPERTIES: Set<String> = setOf(
        "Width", "Height",
        "MinWidth", "MaxWidth", "MinHeight", "MaxHeight",
        "BlockSize", "InlineSize",
        "MinBlockSize", "MaxBlockSize", "MinInlineSize", "MaxInlineSize",
        "AspectRatio",
    )

    /**
     * Lane BX — `box-sizing` is CONSUMED here but deliberately NOT added to
     * [PROPERTIES]: that set feeds LayoutFacade.isLayoutProperty routing and
     * the registry claim already held by performance/ (BoxModelConfig keeps
     * extracting it as a no-op for wire-compat). Sizing reads the SAME IR
     * entry independently — extraction in this runtime is scan-everything,
     * not exclusive-dispatch, so double-reading is safe and keeps both the
     * registry ownership and coverage audit untouched.
     */
    private const val BOX_SIZING_TYPE = "BoxSizing"

    /**
     * Fold (type,data) pairs into a SizingConfig. Unknown sizing shapes are
     * dropped (treated as "not specified") so callers don't need to distinguish
     * "IR said Unknown" from "property absent".
     */
    fun extractSizingConfig(
        properties: List<Pair<String, JsonElement?>>,
        // TITAN WPT lane — true ONLY on the LocalWptCaptureMode capture
        // path (threaded from ComponentRenderer through StyleApplier /
        // LayoutFacade, the same plumbing pattern as collapsedMargin).
        // Default false keeps every existing call site — and therefore the
        // whole dark-stage/327-pair baseline corpus — byte-identical.
        wptCaptureMode: Boolean = false,
    ): SizingConfig {
        var cfg = SizingConfig()
        // Wave-47 lane Z2 — the component's used writing mode, read off the
        // SAME (merged, inheritance-resolved) list via the one shared decoder
        // (the read MultiColumnExtractor already uses). Under a VERTICAL
        // mode css-logical-1 §4.1 maps inline-size to the vertical axis and
        // block-size to the horizontal one, so the logical slots below swap
        // their physical targets; horizontal modes (all pre-existing
        // content) keep the identical legacy mapping. Physical Width/Height
        // are untouched — and post-load-extracted WPT wires that bake used
        // physical sizes AFTER the logical entries still win by the
        // last-occurrence rule either way.
        val verticalWm = com.styleconverter.runtime.typography.text.TextExtractor
            .extractWritingModeConfig(properties).isVertical
        // Walk once, dispatch per property. Last occurrence wins (matches CSS
        // cascade for same-specificity rules).
        //
        // Logical properties FOLD INTO the physical slots: css-logical-1 §1.1
        // cascades `inline-size` together with `width` (in the harness's
        // horizontal-tb LTR writing mode they are the same computed
        // property), so whichever is declared LAST must win. The previous
        // per-slot storage plus the applier's `width ?: inlineSize` made
        // physical ALWAYS win — Sizing_BoxModel's later `inline-size: 250px`
        // lost to the earlier `width: 240px`, and `block-size: auto` never
        // overrode `height: 48px` (Android box 240×48 vs web's 250×60).
        // The dedicated logical slots stay null; they remain on the config
        // only as wire-compat for external readers.
        for ((type, data) in properties) {
            if (type !in PROPERTIES && type != BOX_SIZING_TYPE) continue
            // css-values-5 calc-size() (wave 42 lane W3): the typed wire
            // shape {"type":"calc-size",…} routes into its own config slot
            // BEFORE asSize — extractLength does not know the shape and
            // returned Unknown, which dropped the declaration outright
            // (the calc-size-flex family's no-green Android captures).
            // Physical slots only: the converter types the physical
            // longhands today; a calc-size payload on a LOGICAL twin would
            // fall through to asSize's null, the pre-existing drop.
            // Max*/Max* twins decode successfully here too but are NOT
            // carried (see SizingConfig's slot comment): the applier's
            // documented behavior for an unresolvable max is "no
            // constraint", which the undecoded slot already produces —
            // decoding them into dead config would imply support we do
            // not have (calc-size-grid-repeat renders identically either
            // way, PASS at 0.9742).
            val calc = CalcSizeValue.decode(data)
            if (calc != null) {
                cfg = when (type) {
                    "Width" -> cfg.copy(widthCalc = calc)
                    "Height" -> cfg.copy(heightCalc = calc)
                    "MinWidth" -> cfg.copy(minWidthCalc = calc)
                    "MinHeight" -> cfg.copy(minHeightCalc = calc)
                    else -> cfg // Max*/logical: documented no-op (above)
                }
                continue
            }
            // Wave-47 lane Z2 — the logical slots' PHYSICAL target follows
            // the used writing mode (css-logical-1 §4.1): under vertical
            // modes InlineSize sizes the VERTICAL axis (height) and
            // BlockSize the HORIZONTAL one (width) — the exact transposition
            // the css-break background-image wall renders wrong today.
            cfg = when (type) {
                // Physical longhands are axis-fixed by definition.
                "Width" -> cfg.copy(width = asSize(data))
                "MinWidth" -> cfg.copy(minWidth = asSize(data))
                "MaxWidth" -> cfg.copy(maxWidth = asSize(data))
                "Height" -> cfg.copy(height = asSize(data))
                "MinHeight" -> cfg.copy(minHeight = asSize(data))
                "MaxHeight" -> cfg.copy(maxHeight = asSize(data))
                // Inline axis: width in horizontal modes, height in vertical.
                "InlineSize" ->
                    if (verticalWm) cfg.copy(height = asSize(data))
                    else cfg.copy(width = asSize(data))
                "MinInlineSize" ->
                    if (verticalWm) cfg.copy(minHeight = asSize(data))
                    else cfg.copy(minWidth = asSize(data))
                "MaxInlineSize" ->
                    if (verticalWm) cfg.copy(maxHeight = asSize(data))
                    else cfg.copy(maxWidth = asSize(data))
                // Block axis: height in horizontal modes, width in vertical.
                "BlockSize" ->
                    if (verticalWm) cfg.copy(width = asSize(data))
                    else cfg.copy(height = asSize(data))
                "MinBlockSize" ->
                    if (verticalWm) cfg.copy(minWidth = asSize(data))
                    else cfg.copy(minHeight = asSize(data))
                "MaxBlockSize" ->
                    if (verticalWm) cfg.copy(maxWidth = asSize(data))
                    else cfg.copy(maxHeight = asSize(data))
                // AspectRatio uses its own wire shape.
                "AspectRatio" -> cfg.copy(aspectRatio = extractAspectRatio(data))
                // Lane BX — box-sizing tri-state (unset ≠ content-box).
                BOX_SIZING_TYPE -> cfg.copy(boxSizing = asBoxSizing(data))
                else -> cfg
            }
        }
        // TITAN WPT lane — resolve the tri-state BEFORE the band gate below
        // so a WPT-defaulted CONTENT_BOX also gets its inflation bands
        // (frame = content + padding + border needs the resolved px bands;
        // computing them here keeps SizingApplier a pure config→Modifier
        // function). effectiveBoxSizing is identity when wptCaptureMode is
        // false, so the tri-state pin (`absent stays null`) still holds on
        // every non-WPT path.
        cfg = cfg.copy(boxSizing = SizingApplier.effectiveBoxSizing(cfg.boxSizing, wptCaptureMode))
        // Retro R2 (A4#7) — css-ui-3 §3.1 border-box content floor: under an
        // EXPLICIT `box-sizing: border-box` a declared width/height below its
        // own padding+border band floors to the band sum (content cannot be
        // negative). Runs on the resolved tri-state, so a WPT-defaulted
        // CONTENT_BOX (null → content-box above) and the dark-stage null both
        // stay untouched — only a declared BORDER_BOX arms it, exactly like
        // the iOS twin. Bands come from the same helper the content-box
        // inflation uses, so "what counts as a border" has one definition.
        if (cfg.boxSizing == BoxSizingKeyword.BORDER_BOX) {
            val (bandX, bandY) = contentBoxInflation(properties)
            cfg = BorderBoxFloor.apply(cfg, bandX, bandY)
        }
        // RC-B6b — carry the mode on the config so the Applier can route
        // px-resolvable RELATIVE widths (ch/em/…) through the wave-12
        // overflow-aware exactWidth in WPT capture (see SizingConfig doc).
        cfg = cfg.copy(wptCaptureMode = wptCaptureMode)
        // Lane BX — only an EXPLICIT content-box needs the padding+border
        // inflation bands; unset/border-box configs keep 0f so the Applier
        // is a guaranteed no-change on the whole existing fixture corpus.
        if (cfg.boxSizing == BoxSizingKeyword.CONTENT_BOX) {
            val (x, y) = contentBoxInflation(properties)
            cfg = cfg.copy(contentBoxInflateX = x, contentBoxInflateY = y)
        }
        // Wave 60: a percentage counts from the containing block, margins included.
        if (wptCaptureMode && properties.any { it.first.startsWith("Margin") } &&
            !com.styleconverter.runtime.layout.flexbox.FlexFlowItem.fillsItem(properties.lastOrNull { it.first == "Width" }?.second)) {
            val margins = com.styleconverter.runtime.spacing.MarginExtractor.extract(properties).resolve(isRtl = false)
            fun px(m: com.styleconverter.runtime.spacing.MarginValue?) =
                ((m as? com.styleconverter.runtime.spacing.MarginValue.Length)?.value as? LengthValue.Exact)?.px?.toFloat() ?: 0f
            fun share(m: com.styleconverter.runtime.spacing.MarginValue?) =
                ((m as? com.styleconverter.runtime.spacing.MarginValue.Length)?.value as? LengthValue.Relative)
                    ?.takeIf { it.unit == com.styleconverter.runtime.core.types.LengthUnit.PERCENT }?.value?.toFloat()?.div(100f) ?: 0f
            cfg = cfg.copy(marginX = px(margins.left) + px(margins.right),
                marginShare = (share(margins.left) + share(margins.right)).takeIf { it > 0f && it < 1f } ?: 0f)
        }
        return cfg
    }

    /**
     * Lane BX — decode the `box-sizing` wire value. Shape (see
     * BoxSizingPropertyParser.kt → single-field data class, flattened, and
     * the web decoder runtimes/web/src/engine/sizing/BoxSizingExtractor.ts):
     * bare SHOUTY enum string "CONTENT_BOX" | "BORDER_BOX". Anything else is
     * wire drift → null (slot stays UNSET; never guess content-box because
     * that would inflate every frame against the border-box baselines).
     */
    private fun asBoxSizing(data: JsonElement?): BoxSizingKeyword? =
        when ((data as? JsonPrimitive)?.contentOrNull) {
            "CONTENT_BOX" -> BoxSizingKeyword.CONTENT_BOX
            "BORDER_BOX" -> BoxSizingKeyword.BORDER_BOX
            else -> null
        }

    /**
     * Lane BX — resolved (x, y) frame inflation for content-box: the CSS
     * padding band plus the USED border widths per axis, in px (css-sizing-3
     * §3: frame = content + padding + border). Mirrors the resolution lanes
     * the real modifiers use so inflation and inset never disagree:
     *   * padding — SpacingExtractor + resolveToDp with the default
     *     SpacingContext, exactly like StyleApplier.placeholderFloorMinSize;
     *   * border — BorderSideExtractor with the [BorderSideConfig.hasBorder]
     *     gate, so a side with `border-style: none` has used width 0
     *     (CSS 2.1 §8.5.3) and does not inflate, matching web layout.
     */
    internal fun contentBoxInflation(
        properties: List<Pair<String, JsonElement?>>
    ): Pair<Float, Float> {
        // Padding, resolved exactly like PaddingApplier will resolve it —
        // EXCEPT the percent basis (wave-18 lane 2, pin P13): the frame
        // inflation is an INTRINSIC-sizing computation and this extractor
        // runs statically, where no containing-block width is ever known
        // (parentWidthPx stays null). css-sizing-3 §5.2.1 resolves cyclic
        // percentages against ZERO in intrinsic sizing, so an indefinite
        // basis contributes 0 to the frame instead of the legacy viewport
        // fallback — which inflated `width:100px; padding-left:50%` under
        // the WPT content-box default to 100 + 195 = 295px while the
        // browser ref paints 100px (css-sizing abspos-auto-sizing-fit-
        // content-percentage-003/004).
        val pad = SpacingExtractor.extractPaddingConfig(properties).resolve(isRtl = false)
        val ctx = SpacingContext(percentIndefiniteAsZero = true)
        fun side(v: LengthValue?): Float = resolveToDp(v, ctx).value.coerceAtLeast(0f)
        // Border band — only sides that actually paint consume space.
        val borders = BorderSideExtractor.extractBorderConfig(properties)
        fun band(s: BorderSideConfig): Float = if (s.hasBorder) s.width?.value ?: 0f else 0f
        return Pair(
            side(pad.left) + side(pad.right) + band(borders.start) + band(borders.end),
            side(pad.top) + side(pad.bottom) + band(borders.top) + band(borders.bottom),
        )
    }

    /**
     * Run extractLength and swallow Unknown — we want `null` (slot unset) when
     * the IR shape is not one we recognise, so the Applier can distinguish
     * "property absent" from "explicit none/auto".
     */
    private fun asSize(data: JsonElement?): LengthValue? {
        val v = extractLength(data)
        return if (v is LengthValue.Unknown) null else v
    }

    /** Predicate used by LayoutFacade dispatch. */
    fun isSizingProperty(type: String): Boolean = type in PROPERTIES
}
