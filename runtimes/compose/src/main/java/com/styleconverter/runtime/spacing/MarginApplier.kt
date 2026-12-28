package com.styleconverter.runtime.spacing

// MarginApplier — converts a MarginConfig into Modifier ops.
//
// Compose has no native margin modifier; the historical approach (used by the
// old SpacingApplier.applyMargin) was `Modifier.offset(x = left-right, y =
// top-bottom)`. That works for positive/negative absolute margins but CANNOT
// express horizontal centering (margin: 0 auto).
//
// Phase 2 upgrade: we replicate the old offset semantics for explicit length
// sides, and add wrapContentWidth(CenterHorizontally) / wrapContentHeight
// (CenterVertically) when `auto` appears on both opposite sides of an axis.
// This matches the most common CSS centering idiom and, importantly, keeps
// byte-identical rendering for px-only inputs (no auto → same code path as
// before).

import androidx.compose.foundation.layout.absolutePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.styleconverter.runtime.core.renderer.LocalWptCaptureMode
import com.styleconverter.runtime.core.variables.LocalContainingBlock
// Wave 52 (b″): the element-level containing-block channel + its breadcrumb.
import com.styleconverter.runtime.layout.position.ElementContainingBlock

/**
 * The four physical margin bands this applier turns into `absolutePadding`,
 * i.e. the amount by which the LAYOUT box of every modifier chained OUTSIDE
 * the margin step exceeds the element's border box.
 *
 * Read by the two-pass backdrop lane (effects run at StyleApplier step 3,
 * OUTER of the margin step 4), which must sample and clip the BORDER box —
 * filter-effects-2 §2 — not the inflated margin box it is actually sized by.
 */
data class MarginInsets(val left: Dp, val top: Dp, val right: Dp, val bottom: Dp) {
    /** True when no side inflates the box — the common case, and a fast out. */
    val isZero: Boolean
        get() = left.value == 0f && top.value == 0f && right.value == 0f && bottom.value == 0f

    companion object {
        /** All-zero insets: border box == margin box. */
        val NONE = MarginInsets(0.dp, 0.dp, 0.dp, 0.dp)
    }
}

object MarginApplier {

    fun apply(
        modifier: Modifier,
        config: MarginConfig,
        ctx: SpacingContext = SpacingContext(),
        isRtl: Boolean = false,
        // CSS2 §8.3.1 margin-collapse override, provided by the parent block
        // container's collapse plan (BlockMarginCollapse.LocalCollapsedMargin
        // → ComponentRenderer → StyleApplier → here). When present it
        // REPLACES the block-axis sides with the post-collapse applied
        // values; inline sides are untouched (vertical-only per §8.3.1).
        collapsed: CollapsedMargin? = null,
    ): Modifier {
        // Substitute the collapsed block-axis margins BEFORE any resolution
        // so the rest of this applier (padding/offset/auto handling) treats
        // them exactly like declared margins. Note the override can INTRODUCE
        // margin on a margin-less child (a sibling's bottom margin carried as
        // this child's applied top), so hasMargin must test the effective
        // config, not the raw one.
        val effective =
            if (collapsed != null) BlockMarginCollapse.applyOverride(config, collapsed)
            else config
        if (!effective.hasMargin) return modifier
        val r = effective.resolve(isRtl = isRtl)

        // Wave-18 lane 2 (pins P10/P11/P12) — containing-block PERCENT
        // margins (CSS 2.1 §8.3: margin-% on every side resolves against
        // the containing block's inline size) need the renderer's channels,
        // which only composition can read. Same tri-state as PaddingApplier:
        // WPT capture uses the containing block's width when definite and
        // 0 when indefinite (css-sizing-3 §5.2.1: a cyclic percentage
        // against an indefinite block contributes 0); non-WPT keeps the
        // legacy viewport fallback byte-identical. Percent-free configs (the
        // whole committed baseline corpus) never enter the composed lane.
        //
        // Wave 52 (lane L4, queue 0(b″)) — WHICH containing block. The
        // wave-18 comment here claimed this lane is "what makes
        // `margin-left: -50%` inside a fit-content abspos box collapse to 0
        // like the browser ref"; it never did. A `composed` factory runs at
        // MATERIALISATION time — inside this element's own
        // `CompositionLocalProvider` (ComponentRenderer.inheritanceWrappedContent)
        // — so `LocalContainingBlock.current` here is the block this element
        // publishes for its CHILDREN, one level too deep (the wave-50 B2
        // defect, ElementContainingBlock's header). On the fit-content
        // carriers (css-sizing/abspos-auto-sizing-fit-content-percentage-
        // 001/002, android P 0.9984) the `.child` is Width 100 × Height 100
        // with `margin-left: -50%` / `margin-right: -50%`, so the child-level
        // read resolved −50 % of its OWN 100 px = −50 px, while the block it
        // is laid out in — the fit-content `.abs` — publishes (null, null)
        // and CSS 2.1 §8.3 + css-sizing-3 §5.2.1 make the used value 0. The
        // picture never showed it: the child paints nothing and has no
        // children, and the −50 px rode `Modifier.offset`, which moves an
        // unpainted box. The element-level channel is read below; the
        // WPT/non-WPT gate and the tri-state are untouched, so outside WPT
        // capture nothing changes and every committed baseline is
        // byte-identical by construction.
        if (usesContainingBlockPercent(
                lengthOf(r.top), lengthOf(r.right), lengthOf(r.bottom), lengthOf(r.left))
        ) {
            return modifier.composed { applyResolved(Modifier, r, percentContext(ctx)) }
        }
        // All-static path — byte-identical to the pre-wave-18 applier.
        return modifier.then(applyResolved(Modifier, r, ctx))
    }

    /**
     * Wave 58 — the NEGATIVE block margins of [config], as the outermost step of
     * the element's chain (StyleApplier, right inside zoom): NegativeBlockMargin
     * moves and shortens the finished box, so a transform, a clip or a shadow
     * further in still measures the border box. [apply] leaves them out.
     */
    fun applyBlockPull(
        modifier: Modifier,
        config: MarginConfig,
        ctx: SpacingContext = SpacingContext(),
        collapsed: CollapsedMargin? = null,
    ): Modifier {
        val effective =
            if (collapsed != null) BlockMarginCollapse.applyOverride(config, collapsed)
            else config
        if (!effective.hasMargin) return modifier
        val r = effective.resolve(isRtl = false)
        fun pull(c: SpacingContext): Modifier = NegativeBlockMargin.modifier(
            top = lengthOrZero(r.top, c).coerceAtMost(0.dp),
            bottom = lengthOrZero(r.bottom, c).coerceAtMost(0.dp),
        )
        // A percentage resolves where [apply] resolves it.
        return if (usesContainingBlockPercent(lengthOf(r.top), lengthOf(r.bottom)))
            modifier.composed { pull(percentContext(ctx)) }
        else modifier.then(pull(ctx))
    }

    /** [ctx] with the percent basis of this element's margins. */
    @androidx.compose.runtime.Composable
    private fun percentContext(ctx: SpacingContext): SpacingContext {
        // Additive reads of the renderer-owned channels. WPT capture
        // only: definite channel base (P10) / indefinite → 0 (P11);
        // outside WPT the unmodified ctx keeps the legacy viewport
        // fallback (P12) — pixel-identical to the old static path.
        // The ELEMENT-level block (CSS 2.1 §10.1 — the block this
        // margin's box is laid out in), with the child-level ambient
        // read kept only as the breadcrumbed fallback for paths the
        // renderer's provider never wraps (ElementContainingBlock).
        val cb = ElementContainingBlock.containingBlockFor(
            element = ElementContainingBlock.LocalElementContainingBlock.current,
            ambient = LocalContainingBlock.current,
            breadcrumb = ElementContainingBlock.SPACING_UNPUBLISHED_BREADCRUMB,
        )
        return if (LocalWptCaptureMode.current) {
            ctx.copy(parentWidthPx = cb.widthPx ?: cb.lineWidthPx, percentIndefiniteAsZero = true)
        } else ctx
    }

    /**
     * The positive margin bands [apply] would chain as `absolutePadding`, as a
     * value — WITHOUT building a Modifier.
     *
     * Deliberately shares [lengthOrZero] and the same `coerceAtLeast(0.dp)`
     * clamp with [applyResolved], so the number the backdrop lane subtracts is
     * literally the number the layout step added. Anything that changed one
     * without the other would put the patch back on the margin box.
     *
     * KNOWN LIMIT, stated rather than hidden: the composed percent lane in
     * [apply] (WPT capture reading `LocalContainingBlock`) cannot be
     * reproduced from a plain function — a `margin: 10%` on a backdrop element
     * under WPT capture resolves here against [ctx]'s viewport fallback, so
     * the border box would be off by the difference. No corpus fixture
     * combines `backdrop-filter` with a percentage margin; if one arrives, the
     * fix is to thread the resolved insets from the composed lane instead.
     *
     * SECOND KNOWN LIMIT (wave-45 lane X4, same shape): StyleApplier's
     * backdrop read calls this with the DEFAULT context while the layout
     * step now threads the element's real one (LayoutFacade → applyMargin),
     * so a preserved em margin (MarginExtractor's prebaked-em shape) on a
     * monospace-quirk element would resolve 16-basis here vs 13-basis in
     * layout. No wave-44 capture combines `backdrop-filter` with a quirk em
     * margin; the fix when one arrives is to hoist buildSpacingContext above
     * StyleApplier's step 3 and pass it into the resolvedInsets read.
     */
    fun resolvedInsets(
        config: MarginConfig,
        ctx: SpacingContext = SpacingContext(),
        isRtl: Boolean = false,
        collapsed: CollapsedMargin? = null,
    ): MarginInsets = signedInsets(config, ctx, isRtl, collapsed).let {
        // Only the POSITIVE component of each side inflates the layout box;
        // the negative remainder translates the node without resizing it
        // (applyResolved, inline axis) or lies outside it (applyBlockPull).
        MarginInsets(it.left.coerceAtLeast(0.dp), it.top.coerceAtLeast(0.dp),
            it.right.coerceAtLeast(0.dp), it.bottom.coerceAtLeast(0.dp))
    }

    /** The applied margins with their sign (`auto` = 0), for a consumer that
     *  needs to know where the border box starts (TransformMarginBox). */
    fun signedInsets(
        config: MarginConfig,
        ctx: SpacingContext = SpacingContext(),
        isRtl: Boolean = false,
        collapsed: CollapsedMargin? = null,
    ): MarginInsets {
        // Same collapse substitution + same "nothing declared" short circuit
        // as apply(), so the two agree on the no-margin fast path too.
        val effective =
            if (collapsed != null) BlockMarginCollapse.applyOverride(config, collapsed)
            else config
        if (!effective.hasMargin) return MarginInsets.NONE
        val r = effective.resolve(isRtl = isRtl)
        return MarginInsets(
            left = lengthOrZero(r.left, ctx),
            top = lengthOrZero(r.top, ctx),
            right = lengthOrZero(r.right, ctx),
            bottom = lengthOrZero(r.bottom, ctx),
        )
    }

    /** The LengthValue behind a MarginValue side, null for Auto/absent. */
    private fun lengthOf(v: MarginValue?): com.styleconverter.runtime.core.types.LengthValue? =
        (v as? MarginValue.Length)?.value

    /**
     * The pre-wave-18 body, shared verbatim by the static and composed
     * lanes so their pixel arithmetic can never diverge — only the
     * SpacingContext (and therefore the percent base) differs.
     */
    private fun applyResolved(
        modifier: Modifier,
        r: MarginConfig.Resolved,
        ctx: SpacingContext,
    ): Modifier {
        // Resolve each side to either a Dp (for lengths) or Auto. We inspect
        // the Auto pairs BEFORE computing offsets so auto sides contribute 0
        // to the offset math and let the centering modifier do the work.
        val topDp = lengthOrZero(r.top, ctx)
        val rightDp = lengthOrZero(r.right, ctx)
        val bottomDp = lengthOrZero(r.bottom, ctx)
        val leftDp = lengthOrZero(r.left, ctx)

        var result = modifier
        // Positive margins use Modifier.absolutePadding which inflates
        // the LAYOUT box (outer = inner + padding). This is the only way
        // sibling children in a Row/Column see the spacing — Compose's
        // Modifier.offset only translates the painted position and does
        // NOT push siblings, so a flex column with `margin-block-end: 8`
        // on child A used to render with A and B touching even though
        // visually shifted. Negative margins keep the offset path because
        // padding can't go negative in Compose.
        val padTop    = topDp.coerceAtLeast(0.dp)
        val padRight  = rightDp.coerceAtLeast(0.dp)
        val padBottom = bottomDp.coerceAtLeast(0.dp)
        val padLeft   = leftDp.coerceAtLeast(0.dp)
        if (padTop.value != 0f || padRight.value != 0f ||
            padBottom.value != 0f || padLeft.value != 0f) {
            // absolutePadding (vs padding) takes physical sides regardless
            // of layout direction — matches CSS top/right/bottom/left.
            result = result.absolutePadding(
                left = padLeft, top = padTop,
                right = padRight, bottom = padBottom
            )
        }
        // Negative-margin remainder: the ABS(positive) component is now
        // covered by padding above; the negative block margins are
        // [applyBlockPull]'s (wave 58). Inline axis: an offset, as before.
        val negX = (leftDp - padLeft) - (rightDp - padRight)
        if (leftDp.value < 0f || rightDp.value < 0f) {
            // Wave 60, round 3: on a page the box gets wider by them (NegativeSideMargin).
            result = result.composed {
                if (com.styleconverter.runtime.core.renderer.LocalWptComposedMode.current) NegativeSideMargin.modifier(leftDp, rightDp)
                else if (negX.value != 0f) Modifier.offset(x = negX) else Modifier
            }
        }

        // Centering: in CSS, `margin-left: auto; margin-right: auto` centers
        // the element horizontally within its parent. In Compose we emulate
        // that with wrapContentWidth(CenterHorizontally) on a
        // fillMaxWidth'd parent. We keep this optional (only when both
        // inline sides are Auto) to avoid hijacking layout for asymmetric
        // auto cases (single-sided auto is CSS left-out-of-scope here).
        val leftAuto = r.left == MarginValue.Auto
        val rightAuto = r.right == MarginValue.Auto
        val topAuto = r.top == MarginValue.Auto
        val bottomAuto = r.bottom == MarginValue.Auto

        if (leftAuto && rightAuto) {
            // wrapContentWidth(unbounded=true) so child's intrinsic width is
            // preserved; Alignment centers it inside the incoming constraints.
            result = result.wrapContentWidth(Alignment.CenterHorizontally)
        } else if (leftAuto && !rightAuto) {
            // Single left auto pushes the element to the right edge.
            // Sides are physical here, whatever the direction of the page.
            result = result.wrapContentWidth(androidx.compose.ui.AbsoluteAlignment.Right)
        } else if (rightAuto && !leftAuto) {
            // Single right auto pushes the element to the left edge.
            result = result.wrapContentWidth(androidx.compose.ui.AbsoluteAlignment.Left)
        }
        if (topAuto && bottomAuto) {
            result = result.wrapContentHeight(Alignment.CenterVertically)
        }

        return result
    }

    /** Return the Dp for a MarginValue.Length, 0.dp for Auto / null. */
    private fun lengthOrZero(v: MarginValue?, ctx: SpacingContext): Dp = when (v) {
        is MarginValue.Length -> resolveToDp(v.value, ctx)
        MarginValue.Auto, null -> 0.dp
    }
}
