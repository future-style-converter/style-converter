package com.styleconverter.runtime.effects.clip

// Wave 56 (L9 U3) — the border-box WIDTH of a clipped box that is wider than
// the space its parent offers.
//
// css-masking-1 §5.1 resolves clip-path against the border box, and CSS sizes
// that box from its declared width even when it overflows the parent
// (css-overflow-3 §3). ExactWidthOverflow.kt paints it that way on Android but
// REPORTS only the parent's max as the layout size, so a Shape's `size` — all
// that createOutline receives — is too narrow. Measured: WPT
// clip-path-circle-007 (`width: 400px; clip-path: circle(closest-side)`) in the
// 358px canvas centred its circle at 179 instead of 200 (0.9178), and
// clip-path-inset-round-rendering (661px) cut its right edge at 333.

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.styleconverter.runtime.core.types.LengthUnit
import com.styleconverter.runtime.core.types.LengthValue
import com.styleconverter.runtime.effects.EffectsFacade.EffectsConfig
import com.styleconverter.runtime.sizing.SizingApplier
import com.styleconverter.runtime.sizing.SizingConfig
import com.styleconverter.runtime.spacing.SpacingContext
import com.styleconverter.runtime.spacing.resolveToDp

internal object ClipDeclaredWidth {

    /**
     * [effects] with the clip geometry told the width the sizing step will
     * paint. Returned unchanged when nothing clips or no definite width exists.
     * [spacing] is a lambda because building the context measures text for `ch`
     * widths; only clipped elements should pay for it.
     */
    fun attach(effects: EffectsConfig, sizing: SizingConfig, spacing: () -> SpacingContext): EffectsConfig {
        val clip = effects.clipPath
        // The common case: no clip, so no reference box to correct.
        if (!clip.hasClipPath) return effects
        val width = exactBorderBoxWidth(sizing, spacing()) ?: return effects
        return effects.copy(clipPath = clip.copy(box = clip.box.copy(declaredWidth = width)))
    }

    /**
     * The width SizingApplier.applySizing hands to `Modifier.exactWidth` — the
     * one width modifier that paints wider than it reports — or null when the
     * axis takes any other route (auto, %, intrinsic, calc: those report the
     * width they paint). It runs applySizing's own two functions in the same
     * order, so the clip and the box cannot disagree.
     */
    fun exactBorderBoxWidth(sizing: SizingConfig, ctx: SpacingContext): Dp? {
        // A calc-size() floor replaces the exactWidth step (applySizing's
        // minWCalcOwnsAxis), so there is no overflow-painted width to report.
        if (sizing.minWidthCalc != null) return null
        val clamped = SizingApplier.clampLength(
            sizing.width ?: sizing.inlineSize,
            sizing.minWidth ?: sizing.minInlineSize,
            sizing.maxWidth ?: sizing.maxInlineSize, ctx,
        )
        // Content-box widths grow by padding + border to reach the border box.
        val v = SizingApplier.inflateForContentBox(clamped, sizing.boxSizing, sizing.contentBoxInflateX, ctx)
        return when {
            v is LengthValue.Exact -> v.px.toFloat().dp
            // applyWidth sends em/ch/… widths down the exactWidth path only
            // in WPT capture; elsewhere Modifier.width coerces them.
            v is LengthValue.Relative && v.unit != LengthUnit.PERCENT && sizing.wptCaptureMode ->
                resolveToDp(v, ctx)
            else -> null
        }
    }
}
