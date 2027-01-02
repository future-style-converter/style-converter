package com.styleconverter.runtime.core.renderer

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.graphics.Color
// Wave 30 (lane 3, fix B6): the marker SHAPE needs the glyph's resolved
// ink at composition time (a draw scope cannot read a CompositionLocal),
// and `Color.takeOrElse` is a top-level extension — importable only by name.
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.layout.grid.GridRenderer
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.ValueExtractors
import com.styleconverter.runtime.scrolling.LineClampCap
import com.styleconverter.runtime.typography.inPixels
import com.styleconverter.runtime.typography.inline.resolveCapPx
import com.styleconverter.runtime.StyleApplier
import com.styleconverter.runtime.sizing.openHeightOverflow
import com.styleconverter.runtime.sizing.zeroHeightOverflow
import com.styleconverter.runtime.scrolling.OverflowExtractor
// Wave 25 CAL-RC4 — the unclamped §9.7 main-size pins. Imported (not
// fully-qualified like the rest of the flexbox package) because Kotlin has
// no call syntax for a top-level extension function outside its package.
import com.styleconverter.runtime.layout.flexbox.flexMainWidthPin
import com.styleconverter.runtime.layout.flexbox.flexMainHeightPin
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
// Wave 28 (lane MC): the marker-row geometry decisions — twin of iOS's
// StyleEngine/lists/ListMarkerRow.swift. `markerBaselineClaim` is a
// top-level RowScope extension, so it must be imported by name rather
// than qualified at the call site.
import com.styleconverter.runtime.lists.ListMarkerLineBox
import com.styleconverter.runtime.lists.ListMarkerRow
import com.styleconverter.runtime.lists.markerBaselineClaim
import com.styleconverter.runtime.lists.ListMarkerTextStyle
import com.styleconverter.runtime.lists.ListStyleExtractor
import com.styleconverter.runtime.lists.ListStyleApplier as StyleListApplier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
// Wave 46 (lane Y5): the per-line re-pitch bands (linePitchRepitch).
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
// Draw-time fractional translation for the glyph placement compensation
// (center-align snap + sub-natural line-height) — graphicsLayer does not
// affect layout, so box geometry and the committed baselines stay put.
import androidx.compose.ui.graphics.graphicsLayer
import com.styleconverter.runtime.typography.TextStyleApplier
import com.styleconverter.runtime.typography.TypographyExtractor
import com.styleconverter.runtime.typography.FontVariantApplier
import com.styleconverter.runtime.typography.FontVariantCaps
import com.styleconverter.runtime.typography.TextEmphasisPosition
import com.styleconverter.runtime.typography.TextEmphasisStyle
// (Retro sweep P2a, A6#6) `AnimationExtractor` and `animatedModifier` are
// no longer imported here: the legacy modifier-space animation branch is
// gone (see the A6#6 block by `val modifier = sizedModifier`), and the
// renderer now touches animations only through KeyframeAnimationDriver,
// which is referenced fully-qualified at its overlay call site.
import com.styleconverter.runtime.container.ContainerQueryApplier
import com.styleconverter.runtime.container.ContainerQueryExtractor
import com.styleconverter.runtime.columns.MultiColumnApplier
import com.styleconverter.runtime.columns.MultiColumnExtractor
// Wave-24 gap-decorations draw hook (css-gap-decorations-1) — see the two
// blocks marked "GAP-DECORATIONS" below; both are inert without the props.
import com.styleconverter.runtime.columns.gapDecorations
import com.styleconverter.runtime.columns.gapItemProbe
import com.styleconverter.runtime.columns.rememberGapDecorationSink
import com.styleconverter.runtime.table.TableApplier
import com.styleconverter.runtime.table.TableApplier.TableCell
import com.styleconverter.runtime.table.TableExtractor
import com.styleconverter.runtime.borders.image.BorderImageApplier
import com.styleconverter.runtime.borders.image.BorderImageExtractor
import com.styleconverter.runtime.interactions.forms.FormStylingApplier
import com.styleconverter.runtime.interactions.forms.FormStylingExtractor
import com.styleconverter.runtime.content.ContentApplier
import com.styleconverter.runtime.content.ContentExtractor
import com.styleconverter.runtime.content.CounterStateProvider
import com.styleconverter.runtime.typography.inline.InlineBoxFragments

/**
 * SDUI Component Renderer.
 *
 * Renders IRComponents as Compose UI at runtime.
 *
 * ## Rendering Strategy
 * 1. Extract display type to determine container (Box, Row, Column)
 * 2. Extract flex properties for layout configuration
 * 3. Apply all modifier properties via PropertyApplier
 * 4. Apply text styles via TextStyleApplier
 * 5. Render placeholder content or children
 */
object ComponentRenderer {

    /**
     * Wave 33 (lane C) — the draw order of a `z-index: auto` POSITIONED
     * descendant, CSS 2.1 Appendix E step 8.
     *
     * Fractional on purpose: it must sit strictly ABOVE everything Compose
     * leaves at the implicit 0 (the in-flow, non-positioned siblings of
     * Appendix E step 4, and the negative-z backdrop layer) and strictly
     * BELOW any author-declared positive `z-index` (step 9), which
     * PositionApplier applies as the integer the author wrote. Any value
     * in (0, 1) satisfies both; 0.5 is the midpoint.
     *
     * See [absposPaintOrder] for where it applies and why.
     */
    private const val AUTO_Z_POSITIONED_DESCENDANT = 0.5f

    /**
     * One-shot gate for the multi-line sub-natural line-height log — the
     * honest-limitation notice (line boxes stay uncompressed; only the
     * glyph-run PLACEMENT is compensated) must appear once per process,
     * not once per frame: the emitting site is a graphicsLayer block that
     * re-runs on every layout-state change. See the glyph placement
     * compensation in the placeholder text path.
     */
    private val subNaturalMultiLineLogged =
        java.util.concurrent.atomic.AtomicBoolean(false)

    /** One-shot gate for the `hanging-punctuation: first` log (wave 58), for the same reason. */
    private val hangingFirstMultiLineLogged =
        java.util.concurrent.atomic.AtomicBoolean(false)

    /**
     * CSS-inherited properties (css-cascade-4 / per-property "Inherited:
     * yes" tables) that our IR carries. These — and ONLY these — flow from
     * parent to child when the child doesn't declare them itself.
     * Layout/box properties (Width, Padding, Background*, per-side
     * Border*) are deliberately absent: they never inherit in CSS.
     * TextDecorationLine is also absent — decoration PROPAGATES to inline
     * descendants rather than inheriting, and our leading-text sibling
     * already handles the visible case.
     *
     * Wave 9 (#37): the original 14-property TEXT channel grows to the
     * full inherited set the IR carries, and `Color` — deliberately
     * excluded since wave 1 — now INHERITS. currentColor consumers
     * (BorderSideExtractor / OutlineExtractor / text-emphasis, which read
     * "Color" from the MERGED list) therefore resolve against the
     * ancestor chain exactly like the browser. Leaf PLACEHOLDER glyphs
     * still ignore an inherited-only Color: the web reference placeholder
     * span (`PlaceholderContent` in ComponentRenderer.tsx) always sets an
     * explicit own-`color`-or-contrast-pick that beats DOM inheritance
     * (pixel-sampled on IT_Family: child text paints rgba(237,237,237,.7),
     * NOT the parent's #111). See LocalColorIsInheritedOnly for the gate.
     */
    internal val INHERITED_PROPERTY_TYPES: Set<String> = setOf(
        // The wave-1 text channel (css-fonts-4 / css-text-4 / css-writing-modes).
        "FontFamily", "FontSize", "FontWeight", "FontStyle", "FontStretch",
        // css-fonts-4 §6.6: small capitals inherit too (wave 61).
        "FontVariantCaps",
        "LetterSpacing", "LineHeight", "WordSpacing",
        "TextAlign", "TextTransform", "TextIndent",
        "WhiteSpace", "TabSize", "Direction",
        // css-text-4 §5: `text-wrap` inherits (wave 59, a table under a nowrap box).
        "TextWrap",
        // css-writing-modes-4 §3.2: writing-mode INHERITS ("Inherited: yes").
        // Wave 12 honesty fix: without it the wave-10 multicol
        // vertical-writing bail could NEVER fire — the css-break
        // background-image-001/002 fixtures declare `writing-mode:
        // vertical-rl` on the PARENT .container while the multicol children
        // declare only column properties, so MultiColumnExtractor's
        // WritingMode read (which runs on THIS merged list via
        // mergedComponent) always saw the horizontal default and fragmented
        // along the wrong axis with no breadcrumb. Threading it here makes
        // the documented bail + logFragmentationFallbackOnce actually fire,
        // and gives descendant placeholder glyphs the inherited vertical
        // flow exactly like the browser's cascade.
        "WritingMode",
        // css-writing-modes-4 §5.1: `text-orientation` is Inherited: yes too.
        // Wave 56: without it a box under `text-orientation: upright` read
        // the initial `mixed` and laid its Latin letters on their side.
        "TextOrientation",
        // css-color-4 §3.2: `color` inherits; the currentColor chain hangs
        // off the inherited value (placeholder gate documented above).
        "Color",
        // CSS 2.1 §11.2: visibility inherits (a hidden parent hides
        // children unless a child redeclares `visible`).
        "Visibility",
        // css-ui-4 §5.1.1: cursor inherits. No visual analogue in a static
        // native capture (no-op applier) but carried so the wire value
        // survives the cascade honestly.
        "Cursor",
        // css-lists-3 §4: list-style-* inherit from the list container to
        // every item ("ListStyle" covers a wire doc carrying the
        // unexpanded shorthand — ListStyleExtractor accepts it too).
        "ListStyleType", "ListStylePosition", "ListStyleImage", "ListStyle",
        // css-content-3 §2: quotes inherit (open/close pairs for q-elements).
        "Quotes",
        // css-text-decor-3 §4: text-shadow inherits — leaf placeholder
        // glyphs DO show it on web (the span never resets text-shadow).
        "TextShadow",
        // css-text-4 §5: line-breaking controls all inherit. WordWrap is
        // the legacy alias the parser may emit for `word-wrap`.
        "OverflowWrap", "WordWrap", "WordBreak", "Hyphens",
        // css-text-3 §8.3: Inherited: yes (wave 58).
        "HangingPunctuation",
        // css-text-decor-3 §3: all three text-emphasis longhands inherit
        // (emphasis-color defaults to currentColor — the inherited Color
        // above keeps that chain honest).
        "TextEmphasisStyle", "TextEmphasisColor", "TextEmphasisPosition",
        // css-ruby-1 §4: ruby annotation layout properties inherit.
        "RubyAlign", "RubyPosition", "RubyMerge", "RubyOverhang",
        // CSS 2.1 §17 table model: caption side, border model, spacing
        // and empty-cell painting inherit (table-scoped).
        "CaptionSide", "BorderCollapse", "BorderSpacing", "EmptyCells",
        // CSS 2.1 §13.3.3 fragmentation: print-only, no-op appliers on
        // the mobile runtimes, but the values flow for honest coverage.
        "Orphans", "Widows",
        // css-ui-4 §7.1: accent-color is Inherited: yes — a parent's
        // declaration must reach the form-control descendants (wave-20
        // lane W2: accent-color-parent-currentcolor puts it on the DIV
        // and asserts the checkbox inside turns red). The widget painter
        // reads it off the merged list (UAWidgetsResolve.accentFor).
        "AccentColor"
    )

    /**
     * The inherited-property channel. Compose has no CSS cascade, so we
     * thread the parent's inheritable text declarations down through the
     * composition. RenderComponent merges these UNDER the child's own
     * declarations (own always wins — cascade specificity is irrelevant
     * inside one element) and re-provides the merged set for grandchildren,
     * which reproduces the transitive inheritance chain.
     *
     * Why: the inheritance-typography tree fixtures set font-size /
     * font-family / font-weight / letter-spacing / text-align on the PARENT
     * and expect the child `_text` nodes to render with them, exactly as
     * the browser does. Without this channel every child fell back to the
     * placeholder defaults (Inter 16sp, left) — IT_* parents sat at
     * SSIM 0.784 against web.
     */
    internal val LocalInheritedProperties =
        androidx.compose.runtime.compositionLocalOf<List<IRProperty>> { emptyList() }

    /**
     * True while an ancestor container (flex row/column, grid cell) already
     * consumed this component's self-alignment properties. css-align-3 §6:
     * `justify-self` applies to BLOCK-LEVEL boxes and grid items — flex
     * items ignore it, and our GridRenderer implements it as cell
     * contentAlignment. The block-level branch below (RenderComponent's
     * fillMaxWidth alignment wrapper) must therefore stay OFF inside those
     * containers, or grid cells would double-align and flex items would
     * wrongly honor a property CSS says to ignore.
     */
    internal val LocalSelfAlignmentHandled =
        androidx.compose.runtime.compositionLocalOf { false }

    /**
     * Wave 40 (lane T2) — THE LANG CHANNEL, renderer side.
     *
     * The COMPUTED content language of the component currently composing
     * (`meta.lang`, the wave-37 wire — see [IRComponent.lang]). Provided
     * by [RenderComponent] alongside [LocalInheritedProperties] and read
     * by that component's own [PlaceholderContent], which is where the
     * glyphs are laid out and therefore the only place a language can
     * change a pixel.
     *
     * A CompositionLocal, not a parameter, because the text that needs it
     * arrives through several call sites (leaf `_text`, inline-run
     * entries, list rows, table cells) and threading a fifth optional
     * argument through all of them would be churn with no extra meaning.
     *
     * Provided VERBATIM from the component's own `meta.lang` and NOT
     * OR-ed with the ancestor value on purpose: the producer already
     * resolved the HTML §3.2.6.2 ladder, and HTML's explicit-unknown
     * `lang=""` stops that walk and emits no key — so an absent value
     * means "no language", never "ask my parent". Falling back to
     * `.current` would silently re-inherit across exactly that stop.
     *
     * Sole consumer today: the `hyphens: auto` dictionary gate
     * ([com.styleconverter.runtime.typography.wrapping.AutoHyphenation]).
     */
    internal val LocalContentLanguage =
        androidx.compose.runtime.compositionLocalOf<String?> { null }

    /**
     * True when the nearest RenderComponent's merged list carries a Color
     * that arrived ONLY through the inheritance channel (no own
     * declaration). PlaceholderContent reads it to keep LEAF placeholder
     * glyphs on the web-parity contrast pick: the web placeholder span
     * always sets an explicit color (own-declared or bg-luminance pick),
     * so DOM inheritance never reaches leaf placeholder glyphs on the
     * reference render. Leading `_text` siblings and list markers DO show
     * the inherited color (web renders those through a plain inheriting
     * <span>) — their call sites re-extract from the merged list.
     * In WPT capture it is false except for UA-coloured tags ([InheritedInk]).
     */
    internal val LocalColorIsInheritedOnly =
        androidx.compose.runtime.compositionLocalOf { false }

    /**
     * CSS2 §8.3.1 collapse plan for the CURRENT block container's children,
     * provided by the block branch in RenderComponentContent and consumed by
     * RenderContent's default child loop (index-aligned with the children
     * list). Null everywhere else — flex/grid/table/inline paths and the
     * absolute-overlay branch never collapse (the plan builder gates them
     * out structurally). See BlockMarginCollapse for the mechanism.
     */
    internal val LocalBlockCollapsePlan =
        androidx.compose.runtime.compositionLocalOf<com.styleconverter.runtime.spacing.BlockCollapsePlan?> { null }

    /**
     * Plan-or-fallback result for [blockCollapsePlanFor]: [plan] null means
     * "keep the existing stacking behavior", with [fallbackReason] non-null
     * exactly when an IN-SCOPE-looking container was skipped for a value
     * flavor we don't emulate (house rule: no silent fallthroughs — the
     * composable call site logs it once). Reason stays null for the
     * structurally out-of-scope cases (no children / no margins / list or
     * relative parents) where silence is correct.
     */
    internal data class CollapsePlanResult(
        val plan: com.styleconverter.runtime.spacing.BlockCollapsePlan?,
        val fallbackReason: String?,
    )

    /**
     * Wave 26 (lane RES residual 3a) — the HOIST BAND one composed ROOT will
     * emit, exposed to the harness so its root-stack fold can own that
     * spacing instead of letting it stack on top (see
     * [com.styleconverter.runtime.spacing.BlockMarginCollapse.LocalHoistBandSuppressedFor]
     * for the full double-count argument).
     *
     * PUBLIC because the Android harness is a separate Gradle module and
     * cannot see [blockCollapsePlanFor]'s `internal` visibility; a thin
     * accessor keeps the plan builder itself unexported. Returns (0, 0)
     * whenever no plan exists — a childless root, a bailed container, or a
     * closed edge gate — which is exactly "this root emits no band", so the
     * caller needs no null handling.
     *
     * ## Why this reproduces the renderer's PRE-CONDITIONS, not just its plan
     * The harness SUPPRESSES the renderer's band unconditionally for every
     * composed root, so this accessor must return EXACTLY what the renderer
     * would have painted — under-reporting deletes real spacing just as
     * over-reporting adds phantom spacing. [blockCollapsePlanFor] alone is
     * not that number: the renderer only reaches it through two gates the
     * builder itself does not carry —
     *   1. `ContentsUnboxing.resolve`, which splices `display: contents`
     *      children out before the plan sees the child list, and
     *   2. `displayConfig.type == DisplayType.BLOCK` — §8.3.1 collapsing is
     *      block-flow only, so a `display: flex | grid | inline-block |
     *      table` root, and a `column-count`/`column-width` root (which
     *      extractDisplayConfig maps to MULTI_COLUMN), emit NO band at all.
     * Without gate 2 a `display:flex` root of `<p>` children reported
     * (16, 16) here while the renderer painted nothing, and the harness fold
     * added 16px above and below it. The SwiftUI twin has never had this
     * hole — its `MarginCollapsePlanner.containerPlan` carries the
     * block-only guard INSIDE the planner (GATE 1), so both consumers there
     * read one gated number; this is the Compose alignment.
     *
     * KNOWN residual (recorded, not silent): the renderer derives its
     * `displayConfig` from the BUCKET-RESOLVED property list, while a
     * harness-side static fold can only see the base list. A selector/media
     * bucket that re-declares `Display` on a composed ROOT would therefore
     * still diverge — `Display` is not in [gateAffectingParentBucketType]'s
     * bail set. No corpus fixture declares a bucket `Display` on a root;
     * closing it needs the active-bucket set threaded to the harness fold.
     *
     * @param component the composed ROOT component.
     * @param uaBlockMargins the caller's WPT-capture flag, threaded straight
     *   into the plan builder so the band the harness folds is the SAME
     *   number the renderer would have painted (one decision, two consumers).
     * @param isItem of a flex box or a grid: the children's margins stay in it (wave 63).
     */
    fun composedRootHoistBand(
        component: IRComponent,
        uaBlockMargins: Boolean,
        isItem: Boolean = false,
    ): com.styleconverter.runtime.spacing.CollapsedMargin {
        val none = com.styleconverter.runtime.spacing.CollapsedMargin(0f, 0f)
        // Gate 1 — the renderer plans over the UNBOXED component (RenderComponent
        // resolves `display: contents` before anything reads the child list), so
        // planning over the raw one would see a different first/last child.
        // Identity for the whole contents-free corpus.
        val resolved = ContentsUnboxing.resolve(component)
        // Gate 2 — block flow only, the renderer's own pre-condition at the
        // block branch (`displayConfig.type == DisplayType.BLOCK`). Read through
        // the SAME extractor so the two can never disagree about a keyword.
        val display = try {
            extractDisplayConfig(resolved.properties).type
        } catch (e: Exception) {
            // extractDisplayConfig's own catch-all default (see the renderer).
            DisplayType.BLOCK
        }
        if (display != DisplayType.BLOCK) return none
        // Same builder the block branch runs — never a re-derivation.
        val plan = blockCollapsePlanFor(resolved, uaBlockMargins, isItem = isItem).plan
            ?: return none
        // The band is the plan's parent-edge hoist, top and bottom.
        return com.styleconverter.runtime.spacing.CollapsedMargin(
            topPx = plan.hoistTopPx,
            bottomPx = plan.hoistBottomPx,
        )
    }

    /**
     * Build the §8.3.1 collapse plan for a block container, or decide to
     * fall back. Pure over the IR (JVM-pinnable). Implements the UNIFIED
     * collapse gate contract's container-level bails B1-B10 (shared
     * byte-for-byte with the iOS runtime — divergence between the two
     * implementations is the bug class this contract exists to kill).
     * Scope gates, in order:
     *  - children must exist, and the container must not also carry `_text`,
     *    except in WPT capture, where TextAmongBlocks says between which
     *    children its lines stand;
     *  - `position: relative` parents render children as an absolute-overlay
     *    Box (RenderContent's positioned branch), not a block Column;
     *  - <ol>/<ul> parents route children through the list-marker Row path;
     *  - B6: parent selector/media buckets declaring padding/border/height/
     *    overflow/position longhands bail — an interactive/breakpoint
     *    restyle could flip a hoist gate the static plan already baked;
     *  - B1/B2: display:none children (their margins must not fold into
     *    visible siblings) and inline-level children (§8.3.1 collapses
     *    BLOCK-level margins only) bail;
     *  - B3/B4: every child must be in-flow (§8.3.1 collapses margins "of
     *    boxes in the normal flow"): absolute/fixed or floated children
     *    bail the whole container. For abspos this is DELIBERATE
     *    conservatism: a browser would skip the box and collapse the rest,
     *    but filtering it would break the index-map alignment with the
     *    render loops — BOTH natives bail instead (contract B4);
     *  - B5: children whose selector/media buckets declare a margin
     *    longhand bail (the bucket could restyle the very margin the plan
     *    overrides);
     *  - B9: a self-collapsing candidate child (no _text, no children, no
     *    explicit height/min-height, BOTH vertical margins declared with
     *    either positive) bails — §8.3.1 collapses its own top+bottom
     *    margins with BOTH neighbours into one n-ary max the pairwise
     *    fold cannot reproduce;
     *  - B10: a FIRST or LAST child that is itself an eligible unpadded/
     *    unbordered block container with children bails — the grandchild's
     *    edge margin would collapse THROUGH two levels into one n-ary max;
     *    the single-level emulation is pinned conservative instead;
     *  - B7/B8: every child's block-axis margins must be plain non-negative
     *    px (auto/negative/relative are outside the emulation — see
     *    BlockMarginCollapse.blockMarginsOrNull), as must the parent's own;
     *  - B11 (wave 25, lane UAM — only when [uaBlockMargins] is on): ANY
     *    child that is itself a hoisting block container bails, not just
     *    the first/last of B10. With UA defaults injected, nearly every
     *    prose child carries a block margin, so an INTERIOR nested
     *    container's hoisted band would compound with the sibling gap the
     *    parent's own fold already emits (the browser resolves both into
     *    ONE n-ary max — §8.3.1 adjoining chains are transitive). Bailing
     *    is the same pinned conservatism B10 already applies at the edges;
     *    with UA injection OFF the check is skipped entirely, so every
     *    declared-margin plan (and the 327 corpus) is byte-identical.
     *  - at least one collapsible margin must be non-zero, so margin-less
     *    corpora build no plan and render byte-identically to the frozen
     *    baseline.
     *
     * @param uaBlockMargins wave 25 (lane UAM / BD-RC3): fold each child's
     *   UA DEFAULT block margins (p / h1-h6 / ul / ol / blockquote / pre /
     *   figure — see spacing/UaBlockChildMargins.kt) into the plan on every
     *   edge the IR leaves undeclared, so a `<p>` nested inside another
     *   block gets the 1em the browser-ref's UA sheet gives it. The
     *   renderer passes its ambient `LocalWptCaptureMode`; the default
     *   FALSE is the dark-stage identity branch that keeps the 327
     *   committed baselines (and every pre-wave-25 pin) byte-identical.
     * @param above wave 57 (L9 U2): what [component]'s ancestors contribute to
     *   its UA margins; the default is a page root.
     * @param isItem wave 63: of a flex box or a grid. Read on a page only.
     */
    internal fun blockCollapsePlanFor(
        component: IRComponent,
        uaBlockMargins: Boolean = false,
        above: com.styleconverter.runtime.spacing.UaBlockEdgeContext =
            com.styleconverter.runtime.spacing.UaBlockEdgeContext(),
        isItem: Boolean = false,
    ): CollapsePlanResult {
        // Structural silence cases first (correct to skip, nothing to log).
        val inOrder = component.children
        if (inOrder.isNullOrEmpty()) return CollapsePlanResult(null, null)
        // Own text beside the children: in WPT capture the fold steps around its
        // lines (wave 57, L9 U7); everywhere else such a container has no plan.
        val textAt = if (component._text.isNullOrEmpty()) emptySet()
            else com.styleconverter.runtime.spacing.TextAmongBlocks.takeIf { uaBlockMargins }
                ?.breaks(component) ?: return CollapsePlanResult(null, null)
        // Wave 58 (L24 U8): except a relative box that stacks like any block.
        if (extractPositionType(component.properties) == PositionType.RELATIVE &&
            com.styleconverter.runtime.layout.position.PositionedBoxStack.mode(component, clearanceCovers = false) !=
            com.styleconverter.runtime.layout.position.PositionedBoxStack.Mode.FLOW
        ) {
            return CollapsePlanResult(null, null)
        }
        val tag = component._tag?.lowercase()
        // List containers bail: their children render through
        // RenderListItemMarker, which wraps each item in a marker Row and
        // has nowhere to hand a collapsed block margin. Wave 24 (lane LF)
        // widened marker synthesis from {ol,ul} to the full UA list-container
        // set {ol,ul,menu,dir} (HTML §15.3.7), so this gate MUST read the
        // same predicate or a <menu> would build a plan whose per-child
        // margins the marker branch silently drops. Routing both through
        // uaMarkerDefault makes the two sets un-driftable.
        // Wave 56 (L10 U3): the bail is about the marker Row, so it stands
        // only while some item gets one. A list whose every child is an
        // `<li>` without a marker (`display: flex`) renders as plain blocks and
        // collapses like them; without this css-images/gradient/
        // gradient-powerless-hue-* stacked 10px margins to 72px rows for 62.
        if (drawsMarkerRows(component, uaBlockMargins)) return CollapsePlanResult(null, null)
        // B6: the plan is computed ONCE from base properties, but selector
        // (hover/focus) and media buckets re-style live — a bucket that can
        // touch the parent's padding/border/height/overflow/position could
        // flip a hoist gate after the fact. Bail so the legacy per-frame
        // stacking (which tracks the buckets) stays authoritative.
        if ((component.selectors.asSequence().flatMap { it.properties.asSequence() } +
                component.media.asSequence().flatMap { it.properties.asSequence() })
                .any { gateAffectingParentBucketType(it.type) }
        ) {
            return CollapsePlanResult(null, "parent bucket declares gate-affecting longhand")
        }
        // Per-child bails B1-B5 + B9 (container-level: ONE ineligible child
        // kills the whole plan — partial collapse would render geometry
        // neither engine produces).
        // Wave 60: on a page the plan is made pair by pair (BlockMarginRun); what follows is
        // the plan of a document outside one, as it was.
        if (uaBlockMargins) return pageCollapsePlan(component, textAt, above, isItem)
        val emptyBoxes = com.styleconverter.runtime.spacing.EmptyBlockMargins
        val empty = emptyBoxes.among(inOrder, component, enabled = uaBlockMargins && textAt.isEmpty())
        for ((at, child) in inOrder.withIndex()) {
            // Raw display keyword (underscore- and hyphen-form tolerant,
            // matching extractDisplayConfig's keyword table).
            val display = child.properties.firstOrNull { it.type == "Display" }
                ?.data?.let { ValueExtractors.extractKeyword(it)?.uppercase()?.replace('-', '_') }
            // B1: a display:none child generates NO box (css-display-3 §2.5)
            // — its margins must not participate at all. The legacy path
            // renders it size-0 in place; folding its margins into visible
            // siblings would be WORSE than legacy, so bail.
            if (display == "NONE") {
                return CollapsePlanResult(null, "display:none child")
            }
            // B2: inline-level boxes don't produce block-level margins —
            // §8.3.1 collapses "adjoining margins of block-level boxes"
            // only; an inline/inline-block/inline-flex/inline-grid sibling
            // also changes the whole line-layout the plan can't model.
            if (display in INLINE_LEVEL_DISPLAY_KEYWORDS) {
                return CollapsePlanResult(null, "inline-level child")
            }
            // B4: out-of-flow boxes don't participate in block flow (§8.3.1
            // is normal-flow only). Browsers would skip the box and still
            // collapse the remaining siblings, but filtering it here would
            // desync the plan's index map from the render loops — BOTH
            // natives bail instead (contract-pinned conservatism).
            val pos = extractPositionType(child.properties)
            if (pos == PositionType.ABSOLUTE || pos == PositionType.FIXED) {
                return CollapsePlanResult(null, "out-of-flow child")
            }
            // B3: a float's margins never collapse (§8.3.1: "margins of
            // floating boxes never collapse") — Float keyword != NONE takes
            // the box out of the collapsing flow.
            val floatKeyword = child.properties.firstOrNull { it.type == "Float" }
                ?.data?.let { ValueExtractors.extractKeyword(it)?.uppercase() }
            if (floatKeyword != null && floatKeyword != "NONE") {
                return CollapsePlanResult(null, "floated child")
            }
            // B5: a selector/media bucket that can re-declare any margin
            // longhand invalidates the plan's DECLARED-margin math the
            // moment the bucket applies — bail. MarginTrim is screened out:
            // it is a trimming switch (css-box-4 §4), not a margin longhand.
            if ((child.selectors.asSequence().flatMap { it.properties.asSequence() } +
                    child.media.asSequence().flatMap { it.properties.asSequence() })
                    .any { it.type.startsWith("Margin") && it.type != "MarginTrim" }
            ) {
                return CollapsePlanResult(null, "bucket-declared child margin")
            }
            // B9: a self-collapsing candidate — no content (_text/children),
            // no explicit block-size floor, yet BOTH vertical margins
            // declared (either positive). §8.3.1 collapses such a box's own
            // top and bottom margins with each other AND both neighbours
            // into one n-ary max; the pairwise fold below cannot reproduce
            // that, so bail (pin S12).
            // Wave 58: an empty box among others joins its neighbours below.
            if (isSelfCollapsingCandidate(child) && empty[at] == null) {
                return CollapsePlanResult(null, "self-collapsing child")
            }
        }
        // Wave 57 (L9 U2): the same for the children, one level further in.
        val within = above.inside(component)
        // Wave 58: from here on the boxes that are not empty decide alone.
        val children = inOrder.filterIndexed { i, _ -> empty[i] == null }
        // B10: nested-hoist chain — a FIRST/LAST child that is itself an
        // eligible (unpadded/unbordered, block-flow) container with children
        // would let a grandchild edge margin collapse THROUGH two levels
        // (§8.3.1 adjoining chains are transitive); the single-level
        // emulation composes nested max()s instead of one n-ary max, so
        // bail — pinned conservative on BOTH natives.
        // Wave 56 (lane L12): both bails now ask [chainNeedsBail], which in WPT
        // capture lets a chain through when it provably carries no margin.
        if (chainNeedsBail(children.first(), edgeIsTop = true, uaBlockMargins, within) ||
            chainNeedsBail(children.last(), edgeIsTop = false, uaBlockMargins, within)
        ) {
            return CollapsePlanResult(null, "nested-hoist chain")
        }
        // B11 (lane UAM): with UA defaults injected, an INTERIOR nested
        // hoisting container is as dangerous as an edge one — its own
        // hoisted band would stack on top of the gap this fold emits,
        // where the browser resolves the whole adjoining chain into one
        // max(). Skipped entirely when UA injection is off, so no
        // pre-wave-25 plan changes shape.
        if (uaBlockMargins && children.any {
                chainNeedsBail(it, edgeIsTop = true, uaBlockMargins, within) ||
                    chainNeedsBail(it, edgeIsTop = false, uaBlockMargins, within)
            }
        ) {
            return CollapsePlanResult(null, "nested-hoist chain (ua)")
        }
        // Per-child block-axis margins — all must be plain positive px,
        // then MERGED with the child's UA defaults (lane UAM): author
        // declarations win per edge, undeclared edges take the UA value.
        // With [uaBlockMargins] false the merge is the identity.
        val childMargins = emptyBoxes.merged(inOrder.map { child ->
            within.edges(child, enabled = uaBlockMargins)
                ?: return CollapsePlanResult(null, "auto/negative/relative child margin")
        }, empty)
        // No collapsible margin anywhere → no plan (baseline-identity path).
        if (childMargins.all { it.topPx == 0f && it.bottomPx == 0f }) {
            return CollapsePlanResult(null, null)
        }
        // Parent's own block-axis margins feed the hoist max() composition;
        // out-of-scope parent flavors bail (the hoist math would be wrong).
        val parentPairs = component.properties.map { it.type to it.data }
        // Lane UAM: the parent's OWN margin must carry its UA default too,
        // or the hoist band double-counts. A `<blockquote>` parent's 16px
        // top is painted one level up (its own parent's plan, or the
        // composed root stack), so the band it adds for a `<p>` first
        // child must be max(16, 16) − 16 = 0, not the full 16.
        // Edge gates (§8.3.1 adjoining conditions: padding/border/BFC/height).
        // Wave 57 (L9 U7): a float starts a formatting context of its own, so
        // its children's margins stay inside it (§8.3.1, §9.4.1). WPT capture
        // only, like the plans of text containers, the shape that needs it.
        val floats = uaBlockMargins && component.properties.any {
            it.type == "Float" && ValueExtractors.extractKeyword(it.data)?.uppercase() != "NONE"
        }
        // Wave 58 (L9 U7): an inline-block (css-display-3 §2.4, `inline flow-root`) does too.
        val gates = if (floats || (uaBlockMargins && isInlineBlock(component)))
            com.styleconverter.runtime.spacing.BlockMarginCollapse.HoistGates(false, false)
            else com.styleconverter.runtime.spacing.BlockMarginCollapse.hoistGates(parentPairs)
        // Wave 58 (L9 U6) — read by the hoist bands alone: with both edges closed
        // no child margin meets the parent's, whatever its value is.
        val parentOwn = above.edges(component, enabled = uaBlockMargins)
            ?: com.styleconverter.runtime.spacing.CollapsedMargin(0f, 0f).takeIf { !gates.top && !gates.bottom }
            ?: return CollapsePlanResult(null, "auto/negative/relative parent margin")
        // Pure collapse math — max rule between siblings + edge hoisting.
        return CollapsePlanResult(
            emptyBoxes.around(
                com.styleconverter.runtime.spacing.BlockMarginCollapse
                    .computePlan(childMargins, parentOwn, gates, textAt), empty),
            null
        )
    }

    /** Wave 58 (L9 U7): does [component] declare `display: inline-block`? */
    private fun isInlineBlock(component: IRComponent): Boolean =
        component.properties.lastOrNull { it.type == "Display" }?.data
            ?.let { ValueExtractors.extractKeyword(it)?.uppercase()?.replace('-', '_') } == "INLINE_BLOCK"

    // Inline-level display keywords for bail B2 (css-display-3 §2.1's
    // inline-level outer display values), normalized to underscore form.
    private val INLINE_LEVEL_DISPLAY_KEYWORDS =
        setOf("INLINE", "INLINE_BLOCK", "INLINE_FLEX", "INLINE_GRID")

    /**
     * Bail B6 predicate: a parent bucket (selector/media) property type
     * that could flip a hoist gate when the bucket applies. Families match
     * the gate inputs in BlockMarginCollapse.hoistGates: padding (G1),
     * border (G2 — the whole Border* namespace, conservatively including
     * radius/image since a bucket restyle needs no precision), overflow
     * (G3 — OverflowWrap/OverflowAnchor screened out: text wrapping and
     * scroll anchoring never establish a BFC), position (G4), and the
     * block-size family (G5 — Max* included here even though it doesn't
     * pin the STATIC gate, because a bucket could swap it for a Height).
     */
    private fun gateAffectingParentBucketType(type: String): Boolean =
        type.startsWith("Padding") ||
            type.startsWith("Border") ||
            (type.startsWith("Overflow") &&
                type != "OverflowWrap" && type != "OverflowAnchor") ||
            type == "Position" ||
            type in setOf(
                "Height", "BlockSize", "MinHeight", "MinBlockSize",
                "MaxHeight", "MaxBlockSize", "AspectRatio",
            )

    // Block-size floors that stop a box from self-collapsing (bail B9):
    // CSS2 §8.3.1 requires "min-height of zero, and zero or auto computed
    // height" for a box's own top/bottom margins to be adjoining — any of
    // these declared means the box has (or floors) a height.
    /**
     * Is [component] a formatting context of its own by where it stands, whatever its `overflow` is? A float, an inline-block and a
     * table cell are (CSS 2.1 §9.4.1), and so is an item of a flex box or a grid (css-flexbox-1 §4, css-grid-2 §6): their
     * children's margins stay inside.
     */
    private fun keepsMarginsByPlace(component: IRComponent, isItem: Boolean): Boolean = isItem || isInlineBlock(component) ||
        component.properties.any { it.type == "Float" && ValueExtractors.extractKeyword(it.data)?.uppercase() != "NONE" } ||
        com.styleconverter.runtime.table.TableBoxTree.roleOf(component, useUaTagDefaults = true) == com.styleconverter.runtime.table.TableBoxTree.Role.CELL

    /** Wave 60 — the plan of a container on a page: which edges are open, then BlockMarginRun. */
    private fun pageCollapsePlan(
        component: IRComponent, text: Set<Int>, above: com.styleconverter.runtime.spacing.UaBlockEdgeContext, isItem: Boolean,
    ): CollapsePlanResult {
        // So does, here, a container whose own margin cannot be read.
        val own = above.edges(component, enabled = true)
        val gates = if (keepsMarginsByPlace(component, isItem) || own == null)
            com.styleconverter.runtime.spacing.BlockMarginCollapse.HoistGates(false, false)
            else com.styleconverter.runtime.spacing.BlockMarginCollapse.hoistGates(component.properties.map { it.type to it.data })
        val answer = com.styleconverter.runtime.spacing.BlockMarginRun.plan(component, text,
            own ?: com.styleconverter.runtime.spacing.CollapsedMargin(0f, 0f), gates, above.inside(component))
        return CollapsePlanResult(answer.plan, answer.refusal)
    }

    /** Does a child of the list [component] stand in a marker row? */
    private fun drawsMarkerRows(component: IRComponent, uaBlockMargins: Boolean): Boolean = ListStyleExtractor.uaMarkerDefault(component._tag?.lowercase()) != null &&
        !component.children.orEmpty().all { it._tag?.lowercase() == "li" && (!liKeepsItsMarker(it) || uaBlockMargins && isPlainItem(it, component)) }

    /**
     * Wave 63 — what stands in the content box of the list [component], top and bottom, though it belongs outside of it: a marker
     * row keeps the margins of its item, and the first and the last one leave the list (CSS 2.2 §8.3.1). A sticky item may
     * not go there. [isItem]: of a flex box or a grid, which keeps them. Null for a box that is no such list.
     */
    internal fun marginsLeftInList(component: IRComponent, isItem: Boolean, within: com.styleconverter.runtime.spacing.UaBlockEdgeContext): com.styleconverter.runtime.spacing.CollapsedMargin? {
        if (!drawsMarkerRows(component, uaBlockMargins = true)) return null
        val opens = com.styleconverter.runtime.spacing.BlockMarginCollapse.hoistGates(component.properties.map { it.type to it.data })
        if (keepsMarginsByPlace(component, isItem)) return null
        val edges = component.children.orEmpty().mapNotNull { com.styleconverter.runtime.spacing.BlockMarginRun.sides(it, component, within) }
        return com.styleconverter.runtime.spacing.CollapsedMargin(
            if (opens.top) edges.firstOrNull()?.topPx ?: 0f else 0f, if (opens.bottom) edges.lastOrNull()?.bottomPx ?: 0f else 0f)
    }

    /** Wave 63: tells the page where the content box of [component] is, for the sticky boxes in it. */
    @Composable
    private fun stickyGround(component: IRComponent): Modifier {
        val page = com.styleconverter.runtime.layout.position.StickyPage.Local.current ?: return Modifier
        if (component.id !in page.plan.grounds) return Modifier
        val depth = com.styleconverter.runtime.spacing.UaBlockEdgeContext.LocalListDepth.current
        val isItem = com.styleconverter.runtime.layout.position.AbsoluteLayer.LocalItems.current.isItem
        return page.ground(component.id, androidx.compose.runtime.remember(component, depth, isItem) {
            marginsLeftInList(component, isItem, com.styleconverter.runtime.spacing.UaBlockEdgeContext.above(component, depth).inside(component)) })
    }

    /**
     * Wave 62 — the hoist band of a box that AbsoluteLayer draws. Its flow is laid out inside the ground of the box, so the
     * band would push the content down in it. Same conditions as in the block branch of RenderComponentContent.
     */
    @Composable
    private fun hoistBandOutside(component: IRComponent, displayConfig: DisplayConfig): Modifier {
        if (displayConfig.type != DisplayType.BLOCK) return Modifier
        val clearance = com.styleconverter.runtime.layout.LocalFloatClearancePlan.current
        if (clearance?.scopeIds?.contains(component.id) == true) return Modifier
        if (com.styleconverter.runtime.spacing.EmptyBlockMargins.LocalTaken.current?.ownsBands == true ||
            com.styleconverter.runtime.spacing.BlockMarginCollapse.suppressesHoistBand(
                com.styleconverter.runtime.spacing.BlockMarginCollapse.LocalHoistBandSuppressedFor.current, component.id)) return Modifier
        val plan = blockCollapsePlanFor(component, LocalWptCaptureMode.current, com.styleconverter.runtime.spacing.UaBlockEdgeContext.above(
            component, com.styleconverter.runtime.spacing.UaBlockEdgeContext.LocalListDepth.current),
            com.styleconverter.runtime.layout.position.AbsoluteLayer.LocalItems.current.isItem).plan ?: return Modifier
        return Modifier.padding(top = plan.hoistTopPx.dp, bottom = plan.hoistBottomPx.dp)
    }

    /** Wave 60 — does [box] stack its children as blocks, so that it has a collapse plan? */
    internal fun stacksBlocks(box: IRComponent): Boolean = extractDisplayConfig(box.properties).type == DisplayType.BLOCK

    private val SELF_COLLAPSE_HEIGHT_TYPES =
        setOf("Height", "BlockSize", "MinHeight", "MinBlockSize")

    // Declared vertical-margin type sets for B9's "declares BOTH vertical
    // margins" test (logical block aliases map to top/bottom in the
    // horizontal-tb engine, css-logical-1 §4.2).
    private val TOP_MARGIN_TYPES = setOf("MarginTop", "MarginBlockStart")
    private val BOTTOM_MARGIN_TYPES = setOf("MarginBottom", "MarginBlockEnd")

    /**
     * Bail B9 predicate: a child whose own top and bottom margins would be
     * adjoining (§8.3.1 self-collapsing box) — no `_text`, no children, no
     * explicit height/min-height, and BOTH vertical margins declared with
     * either one positive. The pairwise fold applies prev.bottom vs own.top
     * per gap; a self-collapsing box needs max(prevBottom, top, bottom,
     * nextTop) across ONE combined gap instead — unreproducible, so bail.
     */
    private fun isSelfCollapsingCandidate(child: IRComponent): Boolean {
        // Any content or a block-size floor → the box has extent, its own
        // margins never touch each other, the pairwise fold is exact.
        if (!child._text.isNullOrEmpty()) return false
        if (!child.children.isNullOrEmpty()) return false
        if (child.properties.any { it.type in SELF_COLLAPSE_HEIGHT_TYPES }) return false
        // BOTH vertical margins must be DECLARED (an undeclared side is the
        // initial 0 — a zero-width adjoining margin the fold handles fine).
        val top = child.properties.firstOrNull { it.type in TOP_MARGIN_TYPES }
            ?: return false
        val bottom = child.properties.firstOrNull { it.type in BOTTOM_MARGIN_TYPES }
            ?: return false
        // Either margin positive triggers the bail: two declared ZEROS
        // self-collapse harmlessly (the combined gap is still the plain
        // pairwise max). Unresolvable flavors fall to B7/B8 later anyway;
        // read via the spacing extractor to share one wire decoding.
        val margins = com.styleconverter.runtime.spacing.BlockMarginCollapse
            .blockMarginsOrNull(
                com.styleconverter.runtime.spacing.SpacingExtractor
                    .extractMarginConfig(listOf(top.type to top.data, bottom.type to bottom.data))
            ) ?: return true // non-static declared pair — conservative bail
        return margins.topPx > 0f || margins.bottomPx > 0f
    }

    /**
     * Bail B10 predicate for one edge child: is it an eligible block
     * container (block-flow display, children present, no text sibling)
     * whose OWN hoist gate on the touching edge is open (unpadded/
     * unbordered per hoistGates)? If so, its grandchild edge margin would
     * chain-collapse through it — beyond the single-level emulation.
     */
    private fun isNestedHoistChainChild(child: IRComponent, edgeIsTop: Boolean): Boolean {
        // Leaf children (or text-first containers) cannot hoist anything —
        // their own plan builder structurally skips them.
        if (child.children.isNullOrEmpty()) return false
        if (!child._text.isNullOrEmpty() &&
            com.styleconverter.runtime.spacing.TextAmongBlocks.closesEdge(child, edgeIsTop)) return false
        // Only block-flow containers hoist: an explicit non-block display
        // (flex/grid/table/…) establishes an independent formatting context
        // whose margins never collapse through (css-display-3 §2.1).
        val display = child.properties.firstOrNull { it.type == "Display" }
            ?.data?.let { ValueExtractors.extractKeyword(it)?.uppercase()?.replace('-', '_') }
        if (display != null && display != "BLOCK") return false
        // The chain only forms through the edge that touches THIS parent:
        // the child's top gate for a first child, bottom gate for a last.
        val gates = com.styleconverter.runtime.spacing.BlockMarginCollapse
            .hoistGates(child.properties.map { it.type to it.data })
        return if (edgeIsTop) gates.top else gates.bottom
    }

    /**
     * Bails B10 / B11: is [child] an open-edged nested container whose edge
     * may let a margin out? Outside WPT capture the mere shape bails, exactly
     * as before wave 56, so no committed baseline can move; in WPT capture
     * NestedHoistChain walks the edge and clears provably margin-free chains.
     */
    private fun chainNeedsBail(
        child: IRComponent,
        edgeIsTop: Boolean,
        wpt: Boolean,
        // The context [child] itself sits in (wave 57, L9 U2).
        within: com.styleconverter.runtime.spacing.UaBlockEdgeContext,
    ): Boolean =
        isNestedHoistChainChild(child, edgeIsTop) &&
            (!wpt || com.styleconverter.runtime.spacing.NestedHoistChain
                .edgeCarriesMargin(child, edgeIsTop, within, ::isNestedHoistChainChild))

    // One log line per distinct fallback reason for the whole process —
    // keeps the no-silent-fallthrough contract without flooding logcat on
    // every recomposition. runCatching guards android.util.Log for JVM
    // callers (unit tests exercise the pure plan builder directly).
    private val collapseFallbacksLogged =
        java.util.Collections.synchronizedSet(mutableSetOf<String>())
    private fun logCollapseFallbackOnce(reason: String, componentId: String) {
        if (collapseFallbacksLogged.add(reason)) {
            runCatching {
                android.util.Log.i(
                    "BlockMarginCollapse",
                    "margin-collapse fallback ($reason) — first seen on $componentId; " +
                        "block-axis margins keep the legacy stacking behavior"
                )
            }
        }
    }

    /**
     * True when a Color-typed property's wire value is the `currentColor`
     * keyword. ColorParser emits it srgb-less — the wire is exactly
     * {"original":"currentColor"} (IRColor.ColorRepresentation.CurrentColor
     * serializes as that bare primitive; srgb stays null because the value
     * is context-dependent). A present srgb always means the converter
     * already resolved the color, so it is never re-resolved here. Pure +
     * internal for the JVM pinning suite.
     */
    internal fun isCurrentColorValue(data: kotlinx.serialization.json.JsonElement?): Boolean {
        val obj = data as? JsonObject ?: return false
        if (obj["srgb"] != null) return false
        return (obj["original"] as? JsonPrimitive)?.contentOrNull
            ?.equals("currentColor", ignoreCase = true) == true
    }

    /**
     * The runtime's DEFAULT TEXT COLOR — what glyphs resolve to when the
     * cascade genuinely runs out of `color` declarations. This is the
     * HARNESS STAGE CONTRACT made explicit: the web-harness capture page
     * (apps/web-harness/index.html) declares `body { color: #eee }` on the
     * `#1a1a2e` stage, so on the reference render any text whose `color`
     * chain bottoms out inherits an OPAQUE #eee — rgb(238,238,238), alpha
     * 1. Opaque #eee — NOT the 70%-alpha bg-contrast pick
     * (0xB3EEEEEE), which exists only for the SYNTHESIZED placeholder
     * label (the web placeholder span pins rgba(238,238,238,0.7)
     * explicitly; real inheriting text never blends). iOS's counterpart
     * constant is Color(white: 0.93) == 237/255, within 1/255 of this.
     */
    internal val DEFAULT_TEXT_COLOR = Color(0xFFEEEEEE)

    /**
     * Bottom-out for an own `color: currentColor` declaration
     * (css-color-4 §6.4: currentColor on `color` itself == inherit).
     * With an ancestor Color on the inheritance channel the inherited
     * value wins; with NO ancestor Color the browser's inherit chain ends
     * at the harness body's `color: #eee` — so the honest fallback is
     * [DEFAULT_TEXT_COLOR], the same opaque stage color, NOT the
     * 70%-alpha contrast pick (wave-5 device evidence: web painted
     * 238,238,238 opaque while the contrast-pick path composited to ~171
     * gray over the dark fixture bg — pair 0.856).
     *
     * corpus-v4.1 ink sub-boundary: in WPT capture the inherit chain ends
     * at the ref injection's `:where(body) { color:#000 }` (the UA
     * CanvasText black a real WPT page bottoms out at — see
     * [WPT_DEFAULT_TEXT_INK]), so the WPT-mode bottom-out is BLACK; the
     * dark-stage path keeps the #eee contract above verbatim. The flag is
     * threaded explicitly (no default) so every call site states which
     * side of the mode split it is on. Pure + internal for the JVM
     * pinning suite.
     */
    internal fun resolveCurrentColorBottomOut(
        inheritedColor: Color?,
        wptCaptureMode: Boolean,
    ): Color =
        inheritedColor ?: defaultTextInk(wptCaptureMode, DEFAULT_TEXT_COLOR)

    /**
     * Merge the inherited channel under the component's own declarations.
     * Pure function (JVM-testable): own properties always win; inherited
     * entries only fill types the component didn't declare.
     *
     * Wave-20 (lane W2) refinement — css-cascade-4 §7.3: `unset` on an
     * INHERITED property "acts as inherit", and an explicit `inherit`
     * says so outright. An own `Color: unset|inherit` therefore must NOT
     * shadow the inherited entry (before this fix the keyword blocked
     * the fold, extractColor yielded nothing, and the element fell to
     * the default ink — accent-color-parent-currentcolor's checkbox has
     * `color: unset` and must resolve red through the parent). Wave 60:
     * every inherited property, not the colour alone (`font: inherit` on a
     * link kept the parent's `line-height: 1.5` from it).
     */
    internal fun mergeInherited(
        own: List<IRProperty>,
        inherited: List<IRProperty>
    ): List<IRProperty> {
        if (inherited.isEmpty()) return own
        val effectiveOwn = if (own.none(InheritKeyword::takes)) own else own.filterNot(InheritKeyword::takes)
        val declaredTypes = effectiveOwn.mapTo(HashSet()) { it.type }
        return inherited.filter { it.type !in declaredTypes } + effectiveOwn
    }

    /** The declarations a child inherits from a box with [resolved], which itself inherited [inheritedProperties]. */
    private fun inheritableFrom(resolved: List<IRProperty>, inheritedProperties: List<IRProperty>): List<IRProperty> = resolved.filter {
        it.type in INHERITED_PROPERTY_TYPES
    }.map { p ->
        // css-color-4 §6.4: the COMPUTED value of `color: currentColor`
        // is the inherited color — children must inherit the resolved
        // ancestor color, not the unresolvable keyword (an unresolved
        // currentColor entry would null out every descendant's color
        // extraction). Substitute the inherited entry when available;
        // with no ancestor Color the keyword rides along unchanged and
        // resolves to the same defaults at each level.
        if (p.type == "Color" && isCurrentColorValue(p.data)) {
            inheritedProperties.firstOrNull { it.type == "Color" } ?: p
        } else p
    }

    /**
     * Render a single IR component.
     *
     * @param itemModifier Optional OUTERMOST modifier injected by a layout
     *   parent (currently: grid cells applying css-align-3 `align-self:
     *   stretch` as fillMaxHeight). Prepended so the style-driven size
     *   modifiers still win for children with definite sizes — callers only
     *   pass a stretch when the corresponding axis is auto.
     */
    @OptIn(ExperimentalLayoutApi::class)
    @Composable
    fun RenderComponent(component: IRComponent, itemModifier: Modifier = Modifier) {
        // Wave 58 (L48) — borders snap to this screen's pixels; before anything reads a border width.
        com.styleconverter.runtime.borders.sides.BorderPixelSnap.bind(
            androidx.compose.ui.platform.LocalDensity.current.density, LocalWptCaptureMode.current,
            device = com.styleconverter.runtime.page.LocalStylePageMetrics.current == com.styleconverter.runtime.page.StylePageMetrics.DEVICE)
        // Wave 63 — a sticky box, or one beside it: the page moves it, or it has a level. Outside of all that follows, and once.
        val held = com.styleconverter.runtime.layout.position.StickyPage.slot(component)
        if (held != null) {
            // Wave 64 — outside of the move, where the box stands for the page's end (PageReach).
            val ending = com.styleconverter.runtime.page.PageReach.Local.current?.on(component.id, held::under) ?: Modifier
            com.styleconverter.runtime.layout.position.StickyPage.Held(held) { RenderComponent(component, itemModifier.then(ending).then(held.modifier)) }
            return
        }
        // Wave 62 — painted after an absolute box of its host: what it draws is shown at its turn (PaintedLater).
        val later = com.styleconverter.runtime.layout.position.PaintedLater.Local.current?.of(component.id)
        if (later != null) {
            CompositionLocalProvider(com.styleconverter.runtime.layout.position.PaintedLater.Local provides null) {
                RenderComponent(component, itemModifier.then(later.recording(component.id)))
            }
            return
        }
        // Wave 63 — what is in it and belongs over a sticky box is drawn by this one (StickyTurns).
        val turns = com.styleconverter.runtime.layout.position.StickyTurnsLayer.of(component.id)
        if (turns != null) {
            com.styleconverter.runtime.layout.position.StickyTurnsLayer.Recorded(turns) { RenderComponent(component, itemModifier) }
            return
        }
        // Wave 62 — an absolute box below a plain wrapper belongs to this box
        // (CSS 2.1 §10.1). Before everything that reads the children.
        val place = component.staticPlace
        if (place != null) {
            if (component.id.endsWith(com.styleconverter.runtime.layout.position.AncestorLift.PLACE)) {
                place.Marker(component, itemModifier)
            } else {
                RenderComponent(androidx.compose.runtime.remember(component) { component.copy(staticPlace = null) },
                    itemModifier.then(place.reader()))
            }
            return
        }
        // Wave 64: the floats that hang out of it have their room below it, outside of its margins.
        if (component.hungFloats?.room == true && LocalWptComposedMode.current) {
            RenderComponent(androidx.compose.runtime.remember(component) { component.copy(hungFloats = component.hungFloats.copy(room = false)) },
                itemModifier.then(com.styleconverter.runtime.layout.HungFloats.room))
            return
        }
        // Its old wrappers first: they still say what it inherits.
        if (component.handedDown != null) {
            RenderComponent(androidx.compose.runtime.remember(component) { component.handedDown.around(component) }, itemModifier)
            return
        }
        val surface = com.styleconverter.runtime.core.media.MediaBucketEvaluator.LocalRenderSurfaceWidthPx.current
            ?: androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp.toFloat()
        val dark = androidx.compose.foundation.isSystemInDarkTheme()
        val stops = com.styleconverter.runtime.animations.KeyframeAnimationDriver.LocalDocumentKeyframes.current
        val around = LocalInheritedProperties.current
        val layers = LocalWptComposedMode.current && !LocalVerticalFlowScope.current && !com.styleconverter.runtime.layout.KnownWidth.InColumns.current
        val pageTakesFixed = com.styleconverter.runtime.layout.position.CanvasRootHoist.takesFixed()
        val whole = androidx.compose.runtime.remember(component, surface, dark, stops, around, layers, pageTakesFixed) {
            val force = com.styleconverter.runtime.layout.position.PlacedInForce(stops, around) {
                com.styleconverter.runtime.core.media.MediaBucketEvaluator.evaluate(it, surface, dark) }
            com.styleconverter.runtime.layout.position.AncestorLift.resolvePlaceable(component, force, layers, pageTakesFixed)
        }
        if (whole !== component) {
            // It is the same box: who named it by identity (the page's overlay, a grid's) means this one too.
            val bypass = com.styleconverter.runtime.layout.position.CanvasRootHoist.LocalBypass
            val owner = com.styleconverter.runtime.layout.position.CanvasRootHoist.LocalStaticPositionOwner
            CompositionLocalProvider(bypass provides bypass.current.let { if (it === component) whole else it },
                owner provides owner.current.let { if (it === component) whole else it }) { RenderComponent(whole, itemModifier) }
            return
        }
        // Wave 57 (L12 U2) — HTML §15.3.13: a fieldset is a frame with its
        // legend cut into the top border. FieldsetBox rewrites the element,
        // FieldsetFrame draws the part it generates; all others pass through.
        // First of all, so that the seams below see the rewritten box once.
        if (LocalWptCaptureMode.current) {
            if (com.styleconverter.runtime.borders.FieldsetBox.isFrame(component)) {
                com.styleconverter.runtime.borders.FieldsetFrame.Render(component, itemModifier)
                return
            }
            val fieldset = androidx.compose.runtime.remember(component) {
                com.styleconverter.runtime.borders.FieldsetBox.resolve(
                    ContentsUnboxing.resolve(component),
                    hasBox = !ContentsUnboxing.isDisplayContents(component.properties),
                )
            }
            if (fieldset != null) {
                RenderComponent(fieldset, itemModifier)
                return
            }
            // Wave 58 (L29 U2) — the line space around a control with a baked size.
            val lead = androidx.compose.runtime.remember(component) {
                com.styleconverter.runtime.widgets.UADeclaredControlLead.of(component)
            }
            if (lead != null && !com.styleconverter.runtime.layout.LocalInlineAtomRunMember.current) {
                androidx.compose.runtime.CompositionLocalProvider(
                    com.styleconverter.runtime.layout.LocalInlineAtomRunMember provides true) {
                    RenderComponent(component, itemModifier.padding(
                        start = lead.startPx.dp, top = lead.topPx.dp, bottom = lead.bottomPx.dp))
                }
                return
            }
        }
        // Wave 58 (L9 U5) — a box that is a list item by its own `display` hangs
        // its outside marker before its border edge (OwnOutsideMarker).
        if (RenderWithOwnOutsideMarker(component, itemModifier)) return
        // Wave 61: `height: calc(100% - 8px)` in a height that only the layout knows (LineShare).
        val lineShare = if (LocalWptComposedMode.current && !isOutOfFlowChild(component.properties)) com.styleconverter.runtime.layout.LineShare
            .of(component, com.styleconverter.runtime.core.variables.LocalContainingBlock.current, isItem = LocalSelfAlignmentHandled.current) else null
        if (lineShare != null) {
            RenderComponent(com.styleconverter.runtime.layout.LineShare.filling(component), itemModifier.then(lineShare))
            return
        }
        // ── Wave-17 out-of-flow interception (css-position-3 §2.1) ──────
        // Under a CanvasRootHoist.Host (composed WPT capture only), a box
        // the shared hoist decision marks out-of-flow — FIXED always,
        // ABSOLUTE with no positioned ancestor — composes NOTHING here:
        // an out-of-flow box reserves no space in its parent (pin S5; the
        // diagnosed wave-17 bug rendered it in its flow slot and ADDED the
        // inset on top — flow position + offset — where css-position-3
        // treats insets as absolute anchors). The box itself renders from
        // the host's canvas-root overlay instead (the walk in
        // CanvasRootHoist.collectCanvasHoisted mirrors this decision
        // one-for-one, so nothing is dropped or doubled; LocalBypass marks
        // the overlay's own render so it passes through). Hostless paths —
        // the dark-stage per-component canvas and the whole 327-pair
        // baseline — have LocalActive false and skip this block entirely
        // (frozen-baseline byte-stability). Not a silent fallthrough: the
        // component IS rendered, just from the overlay.
        // Locals read once — the interception, the wave-18 static-position
        // branch below and the ancestry threading all consume the same
        // values, so reading them into vals keeps the three in one frame.
        val hoistHostActive = com.styleconverter.runtime.layout.position.CanvasRootHoist
            .LocalActive.current
        val hoistHasPositionedAncestor = com.styleconverter.runtime.layout.position.CanvasRootHoist
            .LocalHasPositionedAncestor.current
        // Wave 35 (lane B1) — the SECOND ancestry channel (css-transforms-1
        // §3 / css-transforms-2 §8): an ancestor with a used transform is
        // the containing block for fixed AND absolute descendants, so it
        // vetoes the hoist for both. Read next to the positioned flag so the
        // interception below sees one consistent ancestry frame.
        val hoistHasTransformedAncestor = com.styleconverter.runtime.layout.position.CanvasRootHoist
            .LocalHasTransformedAncestor.current
        // Wave 49 (lane A4) — the THIRD ancestry channel (css-masking-1 §5):
        // an ancestor's `clip-path` clips the element AND its descendants
        // with no containing-block escape (contrast CSS 2.1 §11.1.1, which
        // DOES let a positioned descendant escape an `overflow` clip). The
        // canvas-root overlay is a SIBLING of that ancestor in the Compose
        // tree, so hoisting there drops the clip — measured as 10 000 px of
        // unclipped red on WPT css-masking/clip-path/clip-path-blending-
        // offset (android-ref 0.9566 vs web/iOS 1.0000). Read next to the
        // other two so the interception below sees one ancestry frame.
        val hoistHasClippingAncestor = com.styleconverter.runtime.layout.position.CanvasRootHoist
            .LocalHasClippingAncestor.current
        if (com.styleconverter.runtime.layout.position.CanvasRootHoist.interceptsInFlow(
                component,
                hostActive = hoistHostActive,
                hasPositionedAncestor = hoistHasPositionedAncestor,
                bypass = com.styleconverter.runtime.layout.position.CanvasRootHoist
                    .LocalBypass.current,
                hasTransformedAncestor = hoistHasTransformedAncestor,
                hasClippingAncestor = hoistHasClippingAncestor,
            )
        ) {
            return
        }
        // ── Wave-18 RC1: the static-position branch the hoist carved out ──
        // An ABSOLUTE box with NO positioned ancestor and NO inset is NOT
        // hoisted (css-position-3 §3.1 gives it its STATIC position — the
        // canvas-origin hoist painted css-sizing abspos-001/002's square at
        // (0,0) over the paragraph). It renders HERE, in its flow slot, but
        // as an out-of-flow box: the shared zeroFlowAnchor measures it
        // unbounded and reports 0×0 so no sibling moves for it (pin S5) and
        // its ink paints at the slot origin — exactly the static position.
        // Host-gated: hostless paths (dark stage, every committed baseline)
        // keep the byte-identical legacy modifier chain.
        @Suppress("NAME_SHADOWING")
        val itemModifier =
            if (hoistHostActive &&
                com.styleconverter.runtime.layout.position.CanvasRootHoist
                    .rendersInFlowAsStaticPosition(
                        component.properties,
                        hoistHasPositionedAncestor,
                        // Wave 49 (lane A4): the two extra flags let this
                        // branch also claim the box the clip veto pulled
                        // back out of the overlay — it needs the SAME
                        // zero-flow, in-slot mount (an out-of-flow box
                        // reserves no space, css-position-3 §2.1) so its own
                        // PositionApplier offset places it inside the
                        // ancestor's `Modifier.clip`.
                        hoistHasTransformedAncestor,
                        hoistHasClippingAncestor,
                        // Wave 52 (lane L7, T1): the css-grid-1 §9.2 overlay
                        // (GridRenderer) already places THIS instance at its
                        // static position by its real size — a zero-flow
                        // mount here would hand that Box a 0×0 placeable
                        // (ink at factor × content: +25/+50 px on the 16
                        // grid-abspos-staticpos Android cells). Identity, so
                        // nested static-position boxes keep the mount.
                        staticPositionOwned = com.styleconverter.runtime.layout.position
                            .CanvasRootHoist.LocalStaticPositionOwner.current === component,
                    )
            ) {
                // Outermost slot, exactly like the overlay's canvasAnchor.
                // Wave 42 (lane W8): the CSS2 §10.3.7 shrink-to-fit spec
                // rides along — a width:auto static-position box wraps at
                // its flow slot's constraint envelope instead of measuring
                // its text unbounded (the whole decision + pins live in
                // CanvasRootHoist.staticPositionShrinkToFit).
                itemModifier.then(
                    com.styleconverter.runtime.layout.position.CanvasRootHoist.zeroFlowAnchor(
                        shrinkToFit = com.styleconverter.runtime.layout.position.CanvasRootHoist
                            .staticPositionShrinkToFit(component.properties)
                    )
                )
            } else {
                itemModifier
            }
                // ══ GAP-DECORATIONS ITEM PROBE (wave 24) ══ 1 line, and
                // the identity Modifier for every component whose parent
                // is not a gap-decorated flex container: the registry
                // lookup misses and gapItemProbe returns its receiver.
                .gapItemProbe(component.id)
        // ── Wave-18 RC6: display:contents unboxing (css-display-3 §2.5) ──
        // Resolve the component ONCE per instance: an unboxable `contents`
        // component strips to an undecorated pass-through, and every
        // unboxable `contents` CHILD is spliced out of the children list so
        // all downstream layout paths (block, positioned overlay, flex,
        // grid item collection) see the grandchildren as direct children.
        // Identity for the whole contents-free corpus (same instance out),
        // so remember{} keys and frozen baselines are untouched.
        // ── Wave-50 lane B3: the ordinary-element generated-TEXT seam ──
        // CSS 2.1 §12.1 / css-pseudo-4 §4.1 put the `::after` box INSIDE the
        // originating element as its LAST child; ContentApplier's wrapper
        // composes it as a SIBLING in a Row, where the host's stretch-fit
        // block box (blockFlowWidth below, CSS 2.1 §10.3.3) leaves it zero
        // width and it draws nothing — measured BLANK on
        // css-counter-styles/cjk-decimal/counter-cjk-decimal — whose Android
        // capture is a single uniform white 390x696 PNG with no ink at all
        // (android f 0.9407; that row's semantic presence is aCoveragePct
        // 0.000 for the capture against bCoveragePct 0.816 for the ref in its
        // own frame — 0.946 is the web-ref/ios-ref figure, wave-50 skeptic
        // S6-18) — while iOS, which folds the run into the host's text,
        // passes at 0.9934. See
        // PseudoTextFold's banner for the three capture signatures. Computed
        // HERE, in the same remember as the box fold, because the extractor
        // seam further down must know whether the bucket was claimed — and
        // the decision cannot be recomputed there: the fold rewrites the
        // `_text` its own styling gate reads.
        // Wave 59 (L5 U1): read out here, a CompositionLocal is not for the lambda.
        val verticalHost = LocalInheritedProperties.current
        val verticalContent = LocalWptCaptureMode.current
        val pseudoTextFold = androidx.compose.runtime.remember(component, verticalHost) {
            // Wave 58 (L25 U1): a flex or grid box's own text becomes its items.
            val flexItems = com.styleconverter.runtime.layout.flexbox.FlexOwnTextItems
            @Suppress("NAME_SHADOWING")
            val component = VerticalFlowContent.resolve(
                // (U2) `text-orientation: upright` spans are part of their line.
                UprightSpans.resolve(flexItems.withTextItems(component), verticalHost, verticalContent),
                verticalHost, verticalContent)
            com.styleconverter.runtime.content.PseudoTextFold.resolve(
                // Wave 58 (L14 U6) — `overflow: auto` does not apply to a table.
                // (L15 U7) — a painted link around a painted span is one line of text.
                flexItems.blockified(com.styleconverter.runtime.table.TableOverflow.resolve(
                    com.styleconverter.runtime.typography.inline.PaintedInlineHost.asMember(
                        ContentsUnboxing.resolve(component))))
            )
        }
        // Wave 56 (L14) — read outside the remember below: a CompositionLocal
        // read is a composable call and its lambda is not.
        val tableRulesActive = LocalWptCaptureMode.current
        val tableEm = (com.styleconverter.runtime.core.variables.DynamicValueResolver
            .fontSizePxOf(LocalInheritedProperties.current) ?: 16f).toDouble()
        // Wave 58 (L11) — what the clamp and lone-inline rewrites below read.
        val lineInherited = LocalInheritedProperties.current
        val lineWidthPx = com.styleconverter.runtime.core.variables.LocalContainingBlock.current.widthPx
        val treeBox = androidx.compose.runtime.remember(
            pseudoTextFold, tableRulesActive, tableEm, lineInherited, lineWidthPx) {
            // ── Wave-49 lane A2: the ordinary-element generated-BOX seam ──
            // CSS 2.1 §12.1 / css-pseudo-4 §4.1 ("Generated Content
            // Pseudo-elements: ::before and ::after", a TREE-ABIDING
            // pseudo-element per §4) put a `::before` box INSIDE the
            // originating element, as its first child (web spells
            // exactly that — NodeRenderer emits the pseudo span as a
            // positional child). ContentApplier's wrapper composes it
            // OUTSIDE the host's border box instead, where it can never
            // cover the host's own background: measured on WPT
            // css-pseudo/before-as-flex-container, whose green 200x100
            // ::before should hide the div's red background and did not
            // (android-ref 0.9626, wptPass false, colorFailed true).
            // PseudoBoxFold splices a block-level, fully-typeable bucket in
            // as a REAL child component so the host's own layout branch
            // places it and StyleApplier paints it with zero further
            // plumbing. Identity for every component without a claimed
            // bucket — the committed fixture corpus carries no `pseudos` at
            // all, and a replay of the claim rules over all 30 frozen
            // wave48 sections claims exactly ONE component. Runs after
            // unboxing (and after the wave-50 text fold, which refuses
            // every bucket PseudoGeneratedBox.claim takes, so the two are
            // disjoint by construction) so the fold sees the final composed
            // child list.
            com.styleconverter.runtime.content.PseudoBoxFold.resolve(
                pseudoTextFold.component
            // Wave 58 (L7 U6) — first of all, a table gets the rows and cells it lacks.
            ).let { if (tableRulesActive) com.styleconverter.runtime.table.EmptyCellsHide.applied(com.styleconverter.runtime.table.TableContentsFixup.resolve(it)) else it }.let { folded ->
                // Wave 56 (L14 U2) — §17.6.2: half of a collapsing table's own
                // border lies inside its width. Same instance for all others.
                // (L14 U3) — §17.2.1: table parts without a table get one.
                if (!tableRulesActive) folded
                // Wave 57 (L11 U3) — §17.4: a caption stands outside the grid box.
                else com.styleconverter.runtime.table.AnonymousTableFixup.resolve(
                    // (L11 U6) — §17.6.2.1: the winning borders of a table with spans.
                    com.styleconverter.runtime.table.CollapsedBorderConflict.resolve(
                        com.styleconverter.runtime.table.CollapsedTableGeometry.withHalvedOwnBorder(
                            com.styleconverter.runtime.table.TableCaptionWrapper.resolve(folded))))
                    // Wave 58 (L31) — a `nowrap` / `pre` piece of a line is unbreakable text.
                    .let(com.styleconverter.runtime.typography.inline.UnbrokenMembers::resolve)
                    // (L31) — the block that holds a clamp's first lines draws its marker.
                    .let(com.styleconverter.runtime.typography.inline.ClampHandoff::resolve)
                    // Wave 57 (L10 U1) — a fixed table hands its definite box to its cells.
                    .let(com.styleconverter.runtime.table.FixedTableTracks::resolve)
                    // (L10 U5) — a scroller in an auto-height cell is as high as its min-height.
                    .let(com.styleconverter.runtime.table.CellScrollerHeight::resolve)
                    // (L10 U6) — cells of one line under a calc() height.
                    .let(com.styleconverter.runtime.table.CalcHeightCells::resolve)
                    // Wave 58 (L6) — a drop-down without its native look shows one option.
                    .let(com.styleconverter.runtime.widgets.DevolvedSelect::resolve)
                    // … and a text field keeps its frame and its value.
                    .let(com.styleconverter.runtime.widgets.DevolvedTextField::resolve)
                    // Wave 58 (L7 U4) — an absolute table is no wider than its containing block.
                    .let { com.styleconverter.runtime.table.AbsposTableLimit.resolve(it, tableEm) }
                    // Wave 58 (L11 U4) — css-overflow-4 §5: "…" behind line N of a clamped element, nothing after it.
                    .let { com.styleconverter.runtime.typography.inline.ClampCut.resolve(it, lineInherited, lineWidthPx) }
                    // (L11 U5) — CSS 2.1 §10.6.1: a lone inline element is painted around its font, not its line.
                    .let { com.styleconverter.runtime.typography.inline.LoneInlineBox.resolve(it, lineInherited, lineWidthPx) }
                    // Wave 59 (L4) — §9.4.2: an inline box of edges only is one line high.
                    .let { com.styleconverter.runtime.typography.inline.EmptyInlineBox.resolve(it, lineInherited, toPage = { child ->
                        val hoist = com.styleconverter.runtime.layout.position.CanvasRootHoist
                        hoistHostActive && hoist.shouldHoistToCanvasRoot(
                            child.properties,
                            hoistHasPositionedAncestor || hoist.establishesContainingBlock(it.properties),
                            hoistHasTransformedAncestor || hoist.establishesTransformContainingBlock(it.properties))
                    }) }
                    // Wave 58 (L29 U3) — a text run and the checkbox after it.
                    .let(com.styleconverter.runtime.layout.TextControlLine::resolve)
                    // Wave 58 (L29 U5) — the native look, or the box the author styled.
                    .let(com.styleconverter.runtime.widgets.UAButtonBox::resolve)
                    // Wave 59 (L1) — an absolute child of a multicol child belongs to this box.
                    .let(com.styleconverter.runtime.columns.MulticolOverlayLift::resolve)
                    // Wave 59 (L9) — the box's own text behind its floats stands in blocks of its own.
                    .let { com.styleconverter.runtime.layout.FloatLooseText.resolve(it, lineInherited) }
            }
        }
        // ── Wave-7 dynamic-styling resolution (schema/spec/06-dynamic-styling.md)
        // Fold ACTIVE media buckets (§4) then ACTIVE selector buckets (§2)
        // over the base list — array order, whole-value replace per property
        // type, last writer wins (§3: state must beat a width-bucket recolor).
        val hasSelectorBuckets = treeBox.selectors.isNotEmpty()
        val hasMediaBuckets = treeBox.media.isNotEmpty()

        // Forced-state hook (§6): the harness capture screen provides one
        // forced condition per run; production hosts leave the set empty.
        val forcedStates = com.styleconverter.runtime.core.states.DynamicStyleResolver
            .LocalForcedStates.current

        // Efficiency gate: ONLY components whose selector buckets contain a
        // real-input runtime-v1 condition (hover/active/focus) pay for an
        // InteractionSource + input modifiers. disabled/checked have no
        // self-service input source (host/harness supplies them, §2), and
        // bucket-free components skip this branch entirely.
        val needsInteraction = hasSelectorBuckets &&
            com.styleconverter.runtime.core.states.DynamicStyleResolver
                .needsInteractionSource(treeBox.selectors)
        val interactionState: com.styleconverter.runtime.core.states.StateHandler.InteractionState?
        val interactionModifier: Modifier
        if (needsInteraction) {
            // The collect*AsState reads inside make THIS composable restyle
            // on every state flip — same composable identity, no subtree
            // recreation (§5 re-evaluation contract).
            val (source, state) = com.styleconverter.runtime.core.states.StateHandler
                .rememberInteractionState()
            interactionState = state
            // Press/hover/focus feeders (see StateHandler.stateInteractions
            // for the per-condition mapping and the touch-hover no-op).
            interactionModifier = with(com.styleconverter.runtime.core.states.StateHandler) {
                Modifier.stateInteractions(source)
            }
        } else {
            // No real-input buckets: resolution still runs (media buckets /
            // forced disabled/checked) but no input plumbing is composed.
            interactionState = null
            interactionModifier = Modifier
        }

        // Render-surface width (§4): media min/max-width compare against the
        // surface the document renders INTO — the harness capture canvas
        // provides it; absent a host-provided surface the window IS the
        // surface (LocalConfiguration width, the runtime's px==dp space).
        val surfaceWidthPx = com.styleconverter.runtime.core.media.MediaBucketEvaluator
            .LocalRenderSurfaceWidthPx.current
            ?: androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp.toFloat()
        // Platform dark-mode signal — shared by prefers-color-scheme buckets
        // AND light-dark() color values below (§4: one surface, one scheme
        // answer). Maps to configuration uiMode's night mask.
        val isDarkScheme = androidx.compose.foundation.isSystemInDarkTheme()

        // Wave 61: em, ch and lh of this box and below count from the font that a holding block gives it.
        @Suppress("NAME_SHADOWING")
        val component = if (treeBox.written?.around == null) treeBox else androidx.compose.runtime.remember(
            treeBox, interactionState, forcedStates, surfaceWidthPx, isDarkScheme) {
            LengthsInForce.of(treeBox) { box ->
                com.styleconverter.runtime.core.media.MediaBucketEvaluator.activeBuckets(box.media, surfaceWidthPx, isDarkScheme).map { it.properties } +
                    com.styleconverter.runtime.core.states.DynamicStyleResolver
                        .activeSelectorBuckets(box.selectors, interactionState, forcedStates).map { it.properties }
            }
        }

        val mediaProperties = if (!hasSelectorBuckets && !hasMediaBuckets) {
            // Identity-preserving fast path: the static corpus (no buckets)
            // must render byte-identically to the frozen baseline.
            component.properties
        } else {
            androidx.compose.runtime.remember(
                component, interactionState, forcedStates, surfaceWidthPx, isDarkScheme
            ) {
                // Which media buckets hold for this surface (strict
                // runtime-v1 grammar; unsupported ⇒ conservatively inactive).
                val activeMedia = com.styleconverter.runtime.core.media.MediaBucketEvaluator
                    .activeBuckets(component.media, surfaceWidthPx, isDarkScheme)
                // Which selector buckets hold for this state/forced set.
                val activeSelectors = com.styleconverter.runtime.core.states.DynamicStyleResolver
                    .activeSelectorBuckets(component.selectors, interactionState, forcedStates)
                // §3 layering fold: base → media (array order) → selectors
                // (array order), whole-value replace per type.
                com.styleconverter.runtime.core.states.DynamicStyleResolver
                    .resolve(component.properties, activeMedia, activeSelectors)
            }
        }

        if (hasSelectorBuckets) com.styleconverter.runtime.layout.position.StickyPage.states(component) {
            com.styleconverter.runtime.core.states.DynamicStyleResolver
                .activeSelectorBuckets(component.selectors, interactionState, forcedStates).flatMap { it.properties } }

        // light-dark() color values (css-color-5) resolve per-property
        // against the SAME scheme signal (§4 note) — after bucket folding so
        // bucket-supplied light-dark values resolve too. Identity-preserving
        // when no light-dark value is present (the common case).
        val schemeResolvedProperties = androidx.compose.runtime.remember(mediaProperties, isDarkScheme) {
            com.styleconverter.runtime.core.colors.LightDarkResolver
                .resolve(mediaProperties, isDarkScheme)
        }

        // Fold the parent's inheritable text declarations in UNDER the
        // component's own (CSS inheritance — see LocalInheritedProperties).
        // Uses the DYNAMIC-RESOLVED list so bucket overrides and resolved
        // light-dark colors participate in inheritance like any other value.
        val inheritedProperties = LocalInheritedProperties.current
        // Wave 52 (lane L11) — the ORDER-AWARE `all` reset runs FIRST, on the
        // element's OWN list and the inherited channel kept apart: css-cascade-4
        // §6.4 makes declarations AFTER `all` win over it (`all: initial;
        // color: green` computes green — all-prop-initial-color painted black
        // under the old post-merge drop-everything), §3.1 exempts `direction` /
        // `unicode-bidi`, and §7.3 decides the channel per keyword (`initial`
        // drops it, `inherit` / `unset` / `revert*` keep it) — a decision the
        // old post-merge position could not make. Same list instances for
        // every All-free element, so the identity fast paths below hold. See
        // global/AllReset.kt (twin of iOS GlobalExtractor.applyingAllReset).
        val allReset = com.styleconverter.runtime.global.AllReset.apply(
            schemeResolvedProperties,
            inheritedProperties
        )
        // Wave 25 (lane LF follow-up) — the UA `list-style-type` rule runs
        // HERE, the last point that still holds the element's OWN list and
        // the inherited channel separately. On a list container with no own
        // declaration, `ul { list-style-type: disc }` / `ol { … decimal }`
        // (HTML §15.3.7) is a declaration ON the element, so it beats any
        // ancestor value — css-cascade-4 §4.3 consults inheritance only
        // when the cascade produced nothing. Identity (same list instance)
        // for every non-container and every own-declaring container, so no
        // committed capture moves. See ListStyleUaRule for the full
        // argument and the nested-list KNOWN GAP.
        val listUaProperties = com.styleconverter.runtime.lists.ListStyleUaRule.apply(
            component._tag,
            allReset.own,
            mergeInherited(allReset.own, allReset.inherited)
        )
        // Wave 54 (lane L5, U1-android) - the SECOND tag-keyed UA rule, twin
        // of iOS UAElementFontRule at the same cascade step for the same
        // css-cascade-4 §4.3 reason: `h1…h6 { font-size: <n>em; font-weight:
        // bold }` and `sub, sup { font-size: smaller }` (HTML §15.3) beat the
        // inherited body face and lose to the author's own. It runs BEFORE
        // DynamicValueResolver (below) so `em` / `ch` on the heading resolve
        // against the UA face. Wave 55 (lane L4, U2-android): the heading
        // half stands down only for a host whose runs do not FOLD (it would
        // still paint stacked) - UAHeadingFoldGate on this PRE-UA list; a
        // folded host takes the face like a leaf. Same list instance for every
        // untagged component (the 327-pair corpus carries no `_tag`), so no
        // committed capture moves.
        // UAElementFontRuleSeamWiringTest pins this call's exact arguments.
        val rawProperties = com.styleconverter.runtime.typography.UAElementFontRule.apply(
            component._tag,
            allReset.own,
            listUaProperties,
            standsDown = !com.styleconverter.runtime.layout.position.HandedDown.isShell(component) &&
                com.styleconverter.runtime.typography.UAHeadingFoldGate
                    .standsDown(component, listUaProperties, onAPage = LocalWptComposedMode.current),
        )
        // Wave 55 (lane L4, U1-android) - the THIRD tag-keyed UA step: an
        // OUT-OF-FLOW h1…h6 takes its UA `margin-block` (HTML §15.3, .67em
        // for h1) over its UA-cascade face (the PRE-font-step list's em
        // base, so the face gate cannot move it). Neither the §8.3.1 child
        // plan (it bails on an out-of-flow child) nor the harness root stack
        // reaches a NESTED abspos box, and CSS 2.1 §10.6.4 puts its static
        // position at the margin edge - so the two longhands it appends paint
        // like any declared margin. Author edges win (css-cascade-4 §6.1);
        // identity outside WPT capture, so no committed capture moves.
        val uaMarginProperties = com.styleconverter.runtime.spacing.UaPositionedHeadingMargin.apply(
            component._tag,
            allReset.own,
            listUaProperties,
            rawProperties,
            enabled = LocalWptCaptureMode.current,
        )
        // The `all` reset already ran above (AllReset, before the merge); the
        // post-merge drop-everything it replaced is gone.
        // Wave 58 (L28): a table box ignores `overflow: auto | scroll` (CSS 2.1 §11.1.1).
        val unresolvedProperties = uaMarginProperties

        // ── Wave-6 dynamic-value resolution ────────────────────────────
        // Merge this component's custom-property definitions (the decoded
        // v2 `variables` map) ONTO the ambient scope — element scope wins
        // over the slot-parent chain (css-variables-1 §2, spec 02
        // resolution order). The merged scope is re-provided to children
        // below so shadowing composes transitively down the slot tree.
        val parentVarScope = com.styleconverter.runtime.core.variables.LocalCssVariables.current
        val varScope = androidx.compose.runtime.remember(parentVarScope, component.variables) {
            val own = component.variables
            if (own.isNullOrEmpty()) parentVarScope
            else parentVarScope.merge(
                com.styleconverter.runtime.core.variables.CssVariableScope(own)
            )
        }
        // Live evaluation context replacing the resolvers' old constants:
        //  - containing block (% base) from the width channel — provided by
        //    the harness capture root (CaptureCanvas content box) and
        //    re-derived per level from each parent's resolved content box;
        //  - viewport from the host-published [LocalComposedViewport] when a
        //    composed WPT capture provides one (wave 26, lane RES residual 2
        //    — the ref's 358 × 568-or-content RENDER viewport, see
        //    WptComposedGeometry.kt), else LocalConfiguration screen dp (the
        //    runtime's px==dp space, matching every other IR px→dp
        //    conversion) — which is what EVERY non-composed path still gets,
        //    so the 327 dark-stage baselines are untouched;
        //  - parent font size from the inheritance channel (the parent
        //    always publishes RESOLVED px FontSize, see fontSizePxOf);
        //  - root font size: 16px residual constant — fixtures never style
        //    the root element, so the browser-default the web reference
        //    inherits is the honest value (documented in the resolver).
        val containingBlock = com.styleconverter.runtime.core.variables.LocalContainingBlock.current
        val configuration = androidx.compose.ui.platform.LocalConfiguration.current
        // null on every non-composed path → the two elvis fallbacks below are
        // the historical LocalConfiguration basis, verbatim.
        val composedViewport = LocalComposedViewport.current
        val dynCtx = com.styleconverter.runtime.core.variables.DynamicValueResolver.Context(
            keepsRepeatedTracks = LocalWptComposedMode.current,
            isPage = LocalWptCaptureMode.current,
            containingBlockWidthPx = containingBlock.widthPx ?: containingBlock.lineWidthPx,
            // The used height counts for an out-of-flow box (CSS 2.2 §10.6.4), as for its size in per cent below.
            containingBlockHeightPx = containingBlock.heightPx ?: containingBlock.absHeightPx.takeIf { isOutOfFlowChild(component.properties) },
            autoHeight = containingBlock.autoHeight && !isOutOfFlowChild(component.properties),
            viewportWidthPx = composedViewport?.widthPx
                ?: configuration.screenWidthDp.toFloat(),
            viewportHeightPx = composedViewport?.heightPx
                ?: configuration.screenHeightDp.toFloat(),
            parentFontSizePx = com.styleconverter.runtime.core.variables.DynamicValueResolver
                .fontSizePxOf(inheritedProperties)
                ?: com.styleconverter.runtime.core.variables.DynamicValueResolver.DEFAULT_FONT_SIZE_PX,
            parentFontSize = inheritedProperties.firstOrNull { it.type == "FontSize" }?.data,
            rootFontSizePx = com.styleconverter.runtime.core.variables.DynamicValueResolver
                .DEFAULT_FONT_SIZE_PX,
            // Block-context gate for the guaranteed-invalid width emulation
            // (CSS 2.1 §10.3.3 auto-fill — see invalidWidthFallback). The
            // self-alignment channel is true exactly when a flex/grid
            // ancestor owns this component, where auto width is
            // content-based instead.
            blockLevelWidthAuto = !LocalSelfAlignmentHandled.current
        )
        // The pre-resolution pass: var() substituted per §2.3 (guaranteed-
        // invalid ⇒ declaration dropped ⇒ unset), calc()/min()/max()/clamp()
        // evaluated, em/rem/vw/% rewritten to px against the live context.
        // Static lists return the SAME instance — the fixture corpus without
        // dynamic values renders byte-identically to the frozen baseline.
        val dynResolution = androidx.compose.runtime.remember(unresolvedProperties, varScope, dynCtx) {
            com.styleconverter.runtime.core.variables.DynamicValueResolver
                .resolve(unresolvedProperties, varScope.variables, dynCtx)
        }
        // ── Wave-8 motion (schema/spec/07-animations.md) ────────────────
        // 1. Transitions (§4): when the wave-7 bucket fold above changed a
        //    covered property's effective value, animate old → new per
        //    transition-*. Identity-preserving without transition-* props.
        // Wave 59 (L5 U1): `line-height: normal` of `system-ui` is the system font's.
        val transitionedProperties = com.styleconverter.runtime.animations.TransitionDriver
            .apply(com.styleconverter.runtime.typography.SystemUiLine
                .apply(dynResolution.properties, LocalWptCaptureMode.current,
                    com.styleconverter.runtime.typography.SystemUiLine.font()), component.id)
        // 2. Keyframe animations (§1–§3): overlay the interpolated wire-
        //    keyframe values for the current clock (live frame loop, or the
        //    CAPTURE_ANIMATION_TIME forced instant, §5) BEFORE extraction —
        //    an animated frame renders through the SAME extractor/applier
        //    path as the SSIM-verified static corpus, so parity is
        //    inherited rather than re-implemented. Identity-preserving for
        //    keyframe-free documents (the frozen-baseline guarantee).
        val animatedProperties = com.styleconverter.runtime.animations.KeyframeAnimationDriver
            .animate(transitionedProperties)
        // ── Wave-9 abspos percent-size pre-resolution ───────────────────
        // An out-of-flow child renders through absposOverflowMeasure's
        // UNBOUNDED measure (Constraints() = 0..∞, wave 8), under which
        // SizingApplier's percent mapping — fillMaxWidth/fillMaxHeight
        // (fraction) — is a DOCUMENTED no-op (fraction × ∞ is undefined,
        // Compose skips the constraint): percentage-of-parent sizing is
        // structurally dead for abspos children unless resolved to px
        // BEFORE the modifier chain is built. css-values-4 §5.5 (percentages)
        // + css-position-3 §2.1 resolve an abspos percentage against the
        // CONTAINING BLOCK — which is what the LocalContainingBlock
        // channel (read above) carries — so rewrite percent Width/Height
        // wires to exact px here and keep the
        // unbounded measure for the px-specified overflow it was built for.
        // Identity (same list instance) for in-flow components and for
        // percent-free lists — the frozen-baseline byte-stability rule.
        // Wave-18 RC2 rides the same out-of-flow branch: after percents are
        // px, inject the css-position-3 §3.5 INSET-STRETCH sizes (an axis
        // with both opposing insets and no author size sizes to cb − insets,
        // then aspect-ratio resolves inline-first — the abspos-003/004 fix;
        // the unbounded wave-8 measure otherwise collapses such boxes to
        // 0×0). WPT-capture gated: every dark-stage/baseline path keeps the
        // pre-wave-18 list byte-identical (AbsposInsetStretch.inject is
        // additionally identity whenever nothing stretches).
        val wptCaptureModeForStretch = LocalWptCaptureMode.current
        val effectivePropertiesBeforeTransformInherit =
            (if (isOutOfFlowChild(animatedProperties)) {
                // Wave-33 lane C — the ABSPOS view of the containing block.
                // css-position-3 §3.1 makes an out-of-flow box's containing
                // block the positioned ancestor's PADDING box, and CSS 2.2
                // §10.6.4 resolves its percentage height against that box's
                // USED height; §10.5's "compute to auto" degradation
                // explicitly exempts absolutely positioned boxes. So when
                // the declared-size channel had nothing (auto-height
                // ancestor) but the §10.6.3 static evaluation did, the
                // out-of-flow lane — and ONLY the out-of-flow lane — sees
                // the used height in `heightPx`. Identity (same instance)
                // whenever the ancestor's height was already definite or
                // the rule refused (AbsposCbUsedHeight H1–H7), which is
                // every component in the corpus except
                // absolute-tables-007's green table.
                val absposCb = run {
                    if (containingBlock.heightPx == null && containingBlock.absHeightPx != null) {
                        containingBlock.copy(heightPx = containingBlock.absHeightPx)
                    } else containingBlock
                }.let { cb ->
                    // Wave 56 (L17): the same fallback for the width — the used
                    // width of an auto-width multicol child (MulticolAbsposWidth).
                    if (cb.widthPx == null && cb.absWidthPx != null) cb.copy(widthPx = cb.absWidthPx) else cb
                }
                // Wave 56 (U1): a box sized by its aspect-ratio alone gets its
                // shrink-to-fit size here, before the stretch is considered.
                val pctResolved = resolveOutOfFlowPercentSizes(animatedProperties, absposCb).let {
                    if (wptCaptureModeForStretch) com.styleconverter.runtime.layout.position
                        .AbsposRatioShrinkToFit.inject(it, absposCb, component) else it
                }
                if (wptCaptureModeForStretch) {
                    val stretched = com.styleconverter.runtime.layout.position.AbsposInsetStretch
                        // `_tag` (meta.sourceTag) supplies the UA display
                        // for S5's table classification: the live
                        // absolute-tables-008…011 IRs carry `<table>` with
                        // NO Display property, so the declared-keyword
                        // channel alone never sees them.
                        // Wave 56 (U3): a table with auto margins gets its
                        // content size written first, so it is centred, not
                        // stretched.
                        .inject(
                            com.styleconverter.runtime.layout.position.AbsposTableFitContent
                                .inject(pctResolved, component),
                            absposCb, component._tag)
                    // Wave-31 lane T rides the same out-of-flow branch, one
                    // step LATER: with the used size now known, resolve any
                    // `auto` margins per CSS 2.1 §10.3.7 (inline) / §10.6.4
                    // (block) and fold the solved START margin into the
                    // start inset — the absolute-tables-016 fix, where the
                    // block axis was never centred at all (the §10.3.3
                    // `autoMarginAlignment` path below covers the inline
                    // axis only, and only symmetrically). Identity for
                    // every box whose split is 0/0 or whose axis has an
                    // auto inset/size, i.e. everything else in the corpus.
                    com.styleconverter.runtime.layout.position.AbsposAutoMargin
                        .inject(stretched, absposCb)
                } else pctResolved
            } else if (LocalWptComposedMode.current && !LocalSelfAlignmentHandled.current)
                com.styleconverter.runtime.layout.LineWidth.let { it.shareBesideMargins(it.sidesInPx(animatedProperties, containingBlock), containingBlock) }
            else animatedProperties).let {
                // Wave 58 (L30 U1) — a ratio box with padding, or with content
                // larger than its ratio size (css-sizing-4 §4).
                com.styleconverter.runtime.sizing.RatioUsedSize.inject(it, component, wptCaptureModeForStretch)
            }
        // Wave 52 (lane L4, native-near-misses T7) — `transform: inherit`
        // (css-cascade-4 §7.3.2: the child's computed value IS the parent's
        // computed value). The extractor is a pure function of one list and
        // cannot see the parent, so the keyword is substituted HERE, before
        // any extractor runs, from the channel the parent's RenderComponent
        // provided below — the same substitution idiom mergeInherited uses
        // for `color: currentColor`. Identity (same instance) for every
        // list without the keyword: 1434 of the 1435 wave51-fix documents.
        // Sole carrier: css-transforms/css-transform-inherit-scale (android
        // f 0.9965 — the child's own scale(2) was dropped, 100×100 green
        // centred on the 200×200 red instead of covering it).
        val ownTransformProperties =
            if (com.styleconverter.runtime.transforms.TransformInheritance
                    .carriesInherit(effectivePropertiesBeforeTransformInherit)) {
                // Read the channel ONLY on the keyword's carrier: an
                // unconditional read would subscribe EVERY element to its
                // parent's (possibly animating) transform and recompose it
                // each frame for nothing. A null read means UNPROVIDED, and
                // resolve then leaves the keyword for the extractor's
                // PropertyTracker breadcrumb instead of guessing `none`.
                com.styleconverter.runtime.transforms.TransformInheritance.resolve(
                    effectivePropertiesBeforeTransformInherit,
                    com.styleconverter.runtime.transforms.TransformInheritance.LocalInheritedTransform.current,
                )
            } else effectivePropertiesBeforeTransformInherit
        // Wave 61 — a gap or an indent with a percentage counts from this box's own content size. Before the containers read it.
        val declaredProperties = if (!LocalWptCaptureMode.current || !com.styleconverter.runtime.spacing.GapShares.waits(ownTransformProperties)) ownTransformProperties
            else com.styleconverter.runtime.layout.LineWidth.ownContentBox(component, ownTransformProperties, containingBlock, composedViewport?.widthPx,
                composed = LocalWptComposedMode.current && !LocalVerticalFlowScope.current &&
                    !com.styleconverter.runtime.layout.KnownWidth.InColumns.current,
                isItem = LocalSelfAlignmentHandled.current).let { com.styleconverter.runtime.spacing.GapShares.settled(ownTransformProperties, it.widthPx, it.heightPx,
                    line = containingBlock.widthPx ?: containingBlock.lineWidthPx) }
        // Wave 58 (L6) — a vertical table draws its collapsed border as grid lines.
        val keywordInkProperties = if (!LocalWptCaptureMode.current) declaredProperties
            // Its flow-relative borders go to the sides of its writing mode.
            else com.styleconverter.runtime.borders.sides.FlowBorderSides.physical(
                com.styleconverter.runtime.table.VerticalTableFlow.paintedByTheBox(component, declaredProperties))
        // Wave 62 — a wrapper that a lifted box left: only what it hands down counts (HandedDown).
        if (com.styleconverter.runtime.layout.position.HandedDown.isShell(component)) {
            if (com.styleconverter.runtime.layout.position.HandedDown.isGone(keywordInkProperties)) return
            CompositionLocalProvider(
                LocalInheritedProperties provides inheritableFrom(keywordInkProperties, inheritedProperties),
                // A list below a list has no margins of the user agent (HTML §15.3.7).
                com.styleconverter.runtime.spacing.UaBlockEdgeContext.LocalListDepth provides
                    (com.styleconverter.runtime.spacing.UaBlockEdgeContext.LocalListDepth.current +
                        if (com.styleconverter.runtime.spacing.UaBlockEdgeContext.isList(component)) 1 else 0),
                com.styleconverter.runtime.core.variables.LocalCssVariables provides varScope) {
                component.children?.forEach { RenderComponent(it, itemModifier) }
            }
            return
        }
        // Wave 58 (L11) — `currentcolor` in shadows, drop-shadow() and gradients.
        val inkResolvedProperties = com.styleconverter.runtime.color.CurrentColorLayers
            .resolve(keywordInkProperties)
        // Wave 58 (L44) — which inline inset of a relative box counts under rtl.
        // Read before this box provides its own direction: this one is the container's.
        val effectiveProperties = com.styleconverter.runtime.layout.position.RelativeInsetPlacement.resolve(
            inkResolvedProperties,
            ownRtl = TextStyleApplier.extractDirection(inkResolvedProperties) == TextStyleApplier.DirectionMode.RTL,
            containerRtl = LocalLayoutDirection.current == LayoutDirection.Rtl)
            // Wave 64: a share of the parent's height in a block that is not the first there (StackedPercentHeight).
            .let { list -> if (component.id !in com.styleconverter.runtime.sizing.StackedPercentHeight.Local.current.ids) list
                else containingBlock.heightPx?.let { com.styleconverter.runtime.sizing.StackedPercentHeight.inPx(list, it) } ?: list }

        // Extract property pairs for extractors
        val propertyPairs = effectiveProperties.map { it.type to it.data }
        // Wave 57 (L6 U3) — what the flex layouts read: a vertical container's
        // axes turned (VerticalFlexAxes); the same list for everything else.
        val flowProperties = if (LocalWptCaptureMode.current)
            // (Declared: the table layout still has to read the border the box lost.)
            com.styleconverter.runtime.layout.flexbox.VerticalFlexAxes.flowList(component, declaredProperties)
        else effectiveProperties

        // Style-engine layout hook — LIVE, not the no-op short-circuit this
        // comment described (retro P2e, finding A6#15: it read "extractLayoutConfig()
        // returns LayoutConfig.Empty in step 1 … populated in later steps",
        // and the later steps landed). extractLayoutConfig folds the flexbox,
        // grid and position sub-extractors; containerDecision turns that into
        // a Flex / Grid / None kind, which this renderer reads below
        // (`engineDecision.kind`) to choose its container primitive.
        val layoutConfig = com.styleconverter.runtime.layout.LayoutFacade
            .extractLayoutConfig(flowProperties.map { it.type to it.data })
        val engineDecision = com.styleconverter.runtime.layout.LayoutFacade.containerDecision(layoutConfig)
        // ContainerDecision.default still means "defer to the legacy container
        // logic below" — but it is now the FALL-THROUGH, reached only when the
        // component is neither a flex nor a grid container (LayoutApplier's
        // advanced/root branches are the part still unowned).

        // Extract data outside composable scope with error handling.
        // The previous catch silently swallowed exceptions and returned a
        // bare Modifier, which dropped width / height / bg on any element
        // whose IR contained a property that an extractor couldn't parse —
        // collapsing the box to defaultMinSize. Logging the throwable
        // lets logcat reveal which extractor blew up so we can either fix
        // the extractor or normalise the IR shape.
        // CSS2 §8.3.1 margin-collapse override: when THIS component is a
        // child in a parent's collapsing block flow, the parent's plan
        // provides the post-collapse applied block-axis margins here (see
        // BlockMarginCollapse + the block branch in RenderComponentContent).
        // Null on every other path — the style chain is byte-identical then.
        val collapsedMargin = com.styleconverter.runtime.spacing.BlockMarginCollapse
            .LocalCollapsedMargin.current
        // TITAN WPT lane — thread the ambient capture mode into the static
        // style chain (it can't read CompositionLocals itself). In WPT
        // capture the sizing lane defaults an UNDECLARED box-sizing to
        // css-sizing-3 §3's content-box initial value (the UA default the
        // WPT refs assume — twin of the web harness's body.wpt-mode
        // override); false on every dark-stage/baseline path, keeping the
        // 327-pair corpus byte-identical (SizingApplier.effectiveBoxSizing
        // pins the split).
        val wptCaptureModeForSizing = LocalWptCaptureMode.current
        // Wave-50 (lane B9) — the block-level line-clamp cap, decided HERE
        // because the cross-block line-box census needs the component's
        // `runs` + `children`, which no property list carries (css-overflow-4
        // §5.2 counts line boxes, and a block child's are as tall as that
        // child — CSS 2.1 §10.8). Returns null for every component without a
        // fixed-count `line-clamp`, i.e. all but 38 roots in the whole
        // corpus, and returns the wave-41 uniform number for every container
        // the census cannot prove — so the style chain below is byte-stable
        // outside the measured movers (line-clamp-005/-006/-007).
        // Wave-50 lane F1 (skeptic S3): the guard used to be a bare
        // `.getOrNull()` — a SILENT fallthrough. The census walks the
        // component's `runs`/`children` and the root's typography wire, so a
        // shape no extractor expects throws HERE and the box would quietly
        // fall back to the wave-41 uniform cap with nothing in the report to
        // say the census never ran (BACKLOG standing constraint: no silent
        // fallthroughs). The breadcrumb key is bracketed
        // (`LineClamp[census-threw]`) so PropertyTracker's report separates
        // "the census blew up on this document" from the property-level
        // `LineClamp` coverage claim, and logcat carries the component id +
        // the throwable so the offending wire is findable on device.
        // Still `.getOrNull()` at the end: the uniform cap is the correct,
        // calibrated fallback — this makes the fallback LOUD, not different.
        val lineClampCapPx = runCatching {
            LineClampCap.resolveCapPx(component, propertyPairs)
        }.onFailure { e ->
            com.styleconverter.runtime.PropertyTracker.markUnhandled("LineClamp[census-threw]")
            android.util.Log.w(
                "LineClampCap", "resolveCapPx threw for ${component.id}: ${e.message}", e)
        }.getOrNull()
        // Wave 52 lane L8 (M-A) — css-values-4 §6.1.1 measures `ch` "in the
        // font used to render it", and a face-less label paints the bundled
        // Inter (`?: InterFontFamily` in the label paint). The static chain under
        // applyProperties cannot hold a Context, so the renderer binds one
        // for ChUnitMetrics' Inter loader here — idempotent (one install
        // per process), lazy (the font loads on the first face-less ch).
        com.styleconverter.runtime.spacing.ChUnitMetrics.bindInterFace(
            androidx.compose.ui.platform.LocalContext.current)
        // Wave 56 (L10 U4) — the 3D rendering context above, read only by
        // elements that take part in one (see BackfaceAncestry.concerns).
        val backfaceAncestry =
            if (com.styleconverter.runtime.transforms.BackfaceAncestry.concerns(effectiveProperties))
                com.styleconverter.runtime.transforms.BackfaceAncestry.Local.current
            else com.styleconverter.runtime.transforms.BackfaceAncestry.NONE
        // Wave 58 (L32 U1): an inline box is not transformable (css-transforms-1 §2).
        val transformable = com.styleconverter.runtime.transforms.InlineNotTransformable.strip(component, effectiveProperties)
        // Wave 58 (L14 U5) — an inline box's background is painted by its text, line by line.
        val drawnPaint = if (InlineBoxFragments.of(component, LocalWptCaptureMode.current, effectiveProperties) == null) transformable
            else InlineBoxFragments.withoutOwnPaint(transformable)
        // Wave 60 — how this box gets its width on the composed page (KnownWidth).
        val widthKind = com.styleconverter.runtime.layout.KnownWidth.kind(component, effectiveProperties,
            composed = LocalWptComposedMode.current && !LocalVerticalFlowScope.current &&
                !com.styleconverter.runtime.layout.KnownWidth.InColumns.current,
            isItem = LocalSelfAlignmentHandled.current,
            mounted = com.styleconverter.runtime.layout.position.AbsoluteLayer.LocalMounted.current == component.id)
        val fillsLine = widthKind == com.styleconverter.runtime.layout.KnownWidth.Kind.FILLS
        // An `auto` side margin of a block that fills is 0; BlockFillMaxWidth places the box.
        // A table as wide as its content still stands where its `auto` margins say (KnownWidth.tableSide).
        val tableSide = if (widthKind != com.styleconverter.runtime.layout.KnownWidth.Kind.UNKNOWN &&
            !com.styleconverter.runtime.widgets.ButtonContent.hugs(effectiveProperties)) null
            else com.styleconverter.runtime.layout.KnownWidth.tableSide(component, effectiveProperties,
                composed = LocalWptComposedMode.current, isItem = LocalSelfAlignmentHandled.current)
        val ownPaint = if (fillsLine || tableSide != null) com.styleconverter.runtime.layout.KnownWidth.withoutAutoSides(drawnPaint) else drawnPaint
        // Wave 58 (L32 U2) — the parent's `perspective` and what this element
        // gives its own children (css-transforms-2 §8); kept across
        // recompositions because it holds the placed border box.
        val perspectiveAbove = com.styleconverter.runtime.transforms.ParentPerspective.Local.current
        val perspectiveLink = androidx.compose.runtime.remember(effectiveProperties, perspectiveAbove) {
            com.styleconverter.runtime.transforms.ParentPerspective.link(effectiveProperties, perspectiveAbove)
        }
        // Wave 63 — for a sticky box inside of a transform.
        val frame = com.styleconverter.runtime.layout.position.StickyPage.Local.current?.frame(component.id)
        // Wave 63 — a drop-shadow() needs to know where the out-of-flow boxes in it stand (PlacedReach).
        val reachAround = com.styleconverter.runtime.effects.filter.PlacedReach.Local.current
        val reach = if (effectiveProperties.none { it.type == "Filter" }) null
            else androidx.compose.runtime.remember(reachAround) { com.styleconverter.runtime.effects.filter.PlacedReach(reachAround) }
        // Wave 64 — and the page how far down it goes (PageReach).
        val isHeld = com.styleconverter.runtime.layout.position.StickyPage.LocalHeld.current?.id == component.id
        val ending = if (isHeld) null else com.styleconverter.runtime.page.PageReach.Local.current?.on(component.id)
        val placed: ((androidx.compose.ui.unit.Dp) -> Modifier)? =
            if (reachAround == null || !isOutOfFlowChild(effectiveProperties)) ending?.let { { _ -> it } }
            else { ink -> reachAround.on(component.id, ink).then(ending ?: Modifier) }
        val baseModifier = try {
            StyleApplier.applyProperties(
                ownPaint, collapsedMargin, wptCaptureModeForSizing,
                reach, placed, lineClampCapPx,
                backfaceAncestry, perspectiveLink, frame,
            )
        } catch (e: Exception) {
            android.util.Log.w("StyleApplier", "applyProperties threw for ${component.id}: ${e.message}", e)
            Modifier
        }

        // (Retro sweep P2a, finding A6#6) The two AnimationExtractor calls
        // that used to stand here fed ONLY the legacy `animatedModifier`
        // wrapper deleted below; nothing else in this function read them,
        // and the extractor is side-effect-free (no PropertyTracker
        // breadcrumb), so removing the computation changes no output and no
        // report. Animation EXECUTION is KeyframeAnimationDriver.animate,
        // which does its own extraction from the same property list
        // (KeyframeAnimationDriver.kt — spec 07 §3 timing model); transition
        // execution is TransitionDriver, likewise self-extracting.

        // Apply default min dimensions matching web's ComponentRenderer defaults:
        // web: minWidth = styles.width || styles.minWidth || '50px'
        // web: minHeight = styles.height || styles.minHeight || '30px'
        // Wave-47 lane Z2 — the component's USED writing mode, read off the
        // merged pairs (WritingMode inherits, css-writing-modes-4 §3.2, and
        // rides the inherited-property channel). Under a VERTICAL mode the
        // logical size longhands change PHYSICAL axis (css-logical-1 §4.1):
        // InlineSize declares the HEIGHT and BlockSize the WIDTH — exactly
        // the swap SizingExtractor now performs — so the explicitness tests
        // below must count them on the same axis or the block-flow fill
        // would fillMaxWidth() straight over a BlockSize-declared width
        // (tight-constraint coercion made the 122px .mc boxes canvas-wide
        // on the css-break background-image wall).
        val verticalWm = try {
            com.styleconverter.runtime.typography.text.TextExtractor
                .extractWritingModeConfig(propertyPairs).isVertical
        } catch (e: Exception) {
            false
        }
        val hasExplicitWidth = effectiveProperties.any {
            it.type in if (verticalWm) listOf("Width", "MinWidth", "BlockSize", "MinBlockSize")
            else listOf("Width", "MinWidth", "InlineSize", "MinInlineSize")
        }
        val hasExplicitHeight = effectiveProperties.any {
            it.type in if (verticalWm) listOf("Height", "MinHeight", "InlineSize", "MinInlineSize")
            else listOf("Height", "MinHeight", "BlockSize", "MinBlockSize")
        }
        // Web-parity clamp for ANIMATION-SUPPLIED sizes: web's placeholder
        // floor (min-width:50/min-height:30, injected when the BASE styles
        // lack width/height) keeps clamping an @keyframes-animated size —
        // CSS min-width beats width from any origin. On Android the
        // inside-chain floor below is skipped on axes the animated list
        // declares, so a keyframe track that supplies the ONLY width (e.g.
        // motion-steps' 40px at 0% on a width-less component) would render
        // 40 where web renders max(40, 50). Pre-chaining defaultMinSize
        // OUTSIDE the style chain reproduces the clamp: Modifier.width
        // coerces into incoming min constraints (unlike requiredWidth), so
        // max(animated, floor) falls out of constraint propagation.
        // Wave 56 (U2): the axes come from the animation step's OWN output.
        // The final list also carries the stretched size of an out-of-flow
        // box, which is not an animated size and must not be floored.
        val animatedAxes = com.styleconverter.runtime.animations.AnimatedSizeFloor
            .axes(transitionedProperties, animatedProperties, verticalWm)
        val animatedSizeFloor: Modifier =
            if (animatedAxes.any) {
                StyleApplier.placeholderFloorMinSize(
                    effectiveProperties,
                    applyWidthFloor = animatedAxes.width,
                    applyHeightFloor = animatedAxes.height
                )
            } else Modifier // the common path: no animation supplied a size
        // itemModifier (parent-injected stretch) goes OUTERMOST so the grid
        // cell's fillMaxHeight established the constraint the style chain
        // then works within. The interaction feeders (press/hover/focus →
        // selector-bucket restyle) sit just inside it, ahead of the style
        // chain, so the hit/hover/focus target is the component's full
        // laid-out box; Modifier (the no-selector case) chains as a no-op.
        // animatedSizeFloor sits OUTSIDE baseModifier so its min constraint
        // coerces the animated width/height upward (see the comment above);
        // Modifier (the common no-animation case) chains as a no-op.
        // Round-4b (composed WPT block-flow, FIX 2 completion). The native twin
        // of the web harness's WPT_MODE block-flow carve-out
        // (apps/web-harness/src/sdui/ComponentRenderer.tsx: under `?wpt=1` it
        // drops `fit-content` + `minWidth:50px` + `minHeight:30px` so block
        // elements get browser block-flow — width stretches to the containing
        // block, height hugs content). Those 50×30 floors are ESSENTIAL for the
        // 327-pair baseline (Compose hugs its content intrinsically) but break
        // stacked WPT tests: a <p> bar rendered 50dp-wide × 30dp-tall instead of
        // full-width × one-line-box makes the composed page's bars drift off the
        // ref's positions (the "half-a-pitch drift" the web fix calls out) and
        // horizontally miss the ref's full-width bars. Gated on
        // [LocalWptComposedMode] so the 327 baseline AND the per-component inbox
        // path (both leave it false) are byte-identical.
        val composedWpt = LocalWptComposedMode.current
        // Block-level (NOT a flex/grid item — LocalSelfAlignmentHandled false)
        // with no IR-declared width → stretch to the containing block, exactly
        // like a browser block box. Explicit-width components (a98rgb's squares,
        // the border-radius control) keep their declared width (hasExplicitWidth).
        // EXCLUSIONS: an aspect-ratio box derives a DEFINITE width from its
        // height (width = height × ratio), and an absolutely/fixed-positioned
        // box is sized by its own dimensions, not block flow — neither may be
        // stretched. Without these guards abspos-002 (height:100 +
        // aspect-ratio:1/1 + position:absolute — a 100px SQUARE) got filled to
        // the full canvas width, and aspect-ratio then derived a full-canvas
        // height (Android 0.762 vs a 100px green square).
        val hasAspectRatio = effectiveProperties.any { it.type == "AspectRatio" }
        val isOutOfFlow = extractPositionType(effectiveProperties)
            .let { it == PositionType.ABSOLUTE || it == PositionType.FIXED }
        // Wave-38 lane N2 — the css-tables-3 §2.1 role of THIS box, reading
        // the declared `display` first and the HTML UA sheet's tag second
        // (see TableBoxTree.uaRoleOf). Resolved once and reused by the
        // §17.5.2 shrink-to-fit guard below and by the display fold further
        // down, so the width decision and the layout decision can never
        // disagree about what this box is. The UA channel is capture-gated —
        // outside WPT capture the tag is not read at all, so the 327-pair
        // baseline stage is byte-identical by construction.
        val tableRole = com.styleconverter.runtime.table.TableBoxTree.roleOf(
            component, useUaTagDefaults = LocalWptCaptureMode.current
        )
        // CSS 2.1 §17.5.2: a table box with `width: auto` is SHRINK-TO-FIT
        // (the table layout algorithm), never §10.3.3's block-level fill.
        // css-tables/background-clip-001 is a 100×100 table (a 40×40
        // inline-block inside 30px collapsed borders) whose reference paints
        // 10 000 green pixels; the fill made Android paint 35 800 — a
        // 358×100 bar, the full composed-canvas content width. Same picture,
        // same ink counts, on box-shadow-001 and the three
        // height-distribution/extra-height-given-to-all-row-groups tests.
        val isShrinkToFitTable =
            com.styleconverter.runtime.table.TableBoxTree.shrinkToFitBox(tableRole)
        // Wave-47 lane Z2 — the two vertical-fill inputs: does this box
        // DECLARE writing-mode on its own wire (an ORTHOGONAL boundary —
        // horizontal parent — where §7.3.2 sizes an auto inline size to
        // fit-content, never stretch; the merged list keeps exactly one
        // WritingMode entry — the OWN one wins in mergeInherited — so the
        // raw own list is the boundary signal), and is it inside a flow
        // this lane actually MODELS (the seam / vertical multicol scope —
        // see LocalVerticalFlowScope's blast-radius doc)?
        val ownDeclaresWm = component.properties.any { it.type == "WritingMode" }
        val verticalFlowScope = LocalVerticalFlowScope.current
        // Wave 56 (L15 U1) — a painted inline text leaf hugs its glyphs.
        val hugsText = com.styleconverter.runtime.layout.position.InlineTagShrinkToFit
            .hugs(component, effectiveProperties, verticalWm)
        val blockFlowWidth: Modifier =
            if (composedWpt && verticalWm && (ownDeclaresWm || verticalFlowScope)) {
                // VERTICAL writing mode, in a modeled context: the §10.3.3
                // stretch fit applies to the INLINE axis, which is now the
                // HEIGHT (css-writing-modes-4 §7.3); the block axis (width)
                // NEVER stretches — an orthogonal box's auto block size hugs
                // its content. So: fill the height when no explicit inline
                // size (same-flow boxes only — the orthogonal guard), and
                // never fillMaxWidth (which both stretched the 122px-wide
                // css-break .mc boxes canvas-wide AND left their 472px
                // inline extent collapsed). Outside the modeled contexts a
                // vertical box keeps the FROZEN horizontal-tb fill below —
                // the css-writing-modes available-size family passes on it
                // today. Same exclusion guards as the horizontal branch.
                if (verticalFlowScope && !ownDeclaresWm &&
                    !hasExplicitHeight && !hasAspectRatio && !isOutOfFlow &&
                    !isShrinkToFitTable && !LocalSelfAlignmentHandled.current)
                    Modifier.fillMaxHeight()
                else Modifier
            } else if (widthKind == com.styleconverter.runtime.layout.KnownWidth.Kind.SHRINKS) {
                // Wave 60: an item, an inline-block or a control is as wide as its content.
                (if (tableSide != null) com.styleconverter.runtime.layout.KnownWidth.standsAt(tableSide) else Modifier)
                    .then(com.styleconverter.runtime.sizing.BlockFillMaxWidth.share(propertyPairs)).then(com.styleconverter.runtime.layout.KnownWidth.shrinkToFit)
            } else if (fillsLine) {
                com.styleconverter.runtime.sizing.BlockFillMaxWidth
                    .modifier(propertyPairs, com.styleconverter.runtime.layout.KnownWidth.autoSide(effectiveProperties,
                        rtl = if (effectiveProperties.any { it.type == "Direction" }) TextStyleApplier.extractDirection(effectiveProperties) == TextStyleApplier.DirectionMode.RTL
                            else LocalLayoutDirection.current == LayoutDirection.Rtl)).fillMaxWidth()
            } else if (tableSide != null) {
                com.styleconverter.runtime.layout.KnownWidth.standsAt(tableSide)
            } else if (composedWpt && !hasExplicitWidth && !hasAspectRatio && !isOutOfFlow &&
                !isShrinkToFitTable && !LocalSelfAlignmentHandled.current &&
                // Wave-50 lane B2 — CSS 2.1 §10.3.9. The fill above emulates
                // §10.3.3, which is scoped to BLOCK-LEVEL boxes; an atomic
                // inline-level box (declared inline-block / inline-flex /
                // inline-grid) uses SHRINK-TO-FIT instead, which is Compose's
                // wrap-content default. Without this gate the `.clipped`
                // inline-block of css-masking/clip-path-contentBox-1d/1e
                // stretched to the whole 358px canvas and painted 24 200 px
                // of red outside the reference's green square (android f
                // 0.8775 / 0.8875 vs web+iOS P). `inline-table` stays with
                // isShrinkToFitTable above and vertical flows stay with the
                // orthogonal branch — see AtomicInlineShrinkToFit's header
                // for the enumerated nine-test blast radius.
                !com.styleconverter.runtime.layout.position.AtomicInlineShrinkToFit
                    .suppressesBlockAutoWidth(effectiveProperties, verticalWm) &&
                // Wave 57 (L6 U1) — a bare line of vertical text hugs its glyphs.
                !VerticalInlineBox.hugsLine(component, verticalWm) &&
                !hugsText)
                // Wave 59 (L8 U2): the fill stops at `max-width` (CSS 2.1 §10.4).
                com.styleconverter.runtime.sizing.BlockFillMaxWidth.modifier(propertyPairs).fillMaxWidth()
            else if (composedWpt && hugsText && !hasExplicitWidth && !isOutOfFlow &&
                // A flex or grid item is blockified; its container sizes it.
                !LocalSelfAlignmentHandled.current &&
                // Wave 57 (L4 U3) — and keeps their full width in a narrower parent.
                com.styleconverter.runtime.layout.position.UnbreakableInlineOverflow
                    .applies(component, effectiveProperties))
                com.styleconverter.runtime.layout.position.UnbreakableInlineOverflow.modifier
            else Modifier
        // The 50×30 placeholder floor — skipped entirely in composed WPT capture
        // so the box hugs its content height (one line box), matching the ref's
        // <p>. Every other path keeps the floor.
        val placeholderFloor: Modifier =
            if (composedWpt) Modifier
            else StyleApplier.placeholderFloorMinSize(
                effectiveProperties,
                applyWidthFloor = !hasExplicitWidth,
                applyHeightFloor = !hasExplicitHeight
            )
        // Wave 57 (L15 U4): an RTL box wider than its LTR container keeps
        // its left edge. Nested boxes in WPT capture only.
        val rtlOverflowStart = com.styleconverter.runtime.layout.position.RtlOverflowStart
        val overflowStart = rtlOverflowStart.modifier(
            if (LocalWptCaptureMode.current && component.slot != null)
                rtlOverflowStart.widthPx(effectiveProperties,
                    containerRtl = LocalLayoutDirection.current == LayoutDirection.Rtl)
            else null)
        // Wave 63 — a sticky box is told what it draws round its border box.
        com.styleconverter.runtime.layout.position.StickyPage.LocalHeld.current?.takeIf { it.id == component.id }?.let { slot ->
            val drawn = com.styleconverter.runtime.spacing.MarginApplier.signedInsets(
                com.styleconverter.runtime.spacing.MarginExtractor.extract(propertyPairs),
                com.styleconverter.runtime.StyleApplier.run { buildSpacingContext(extractConfig(propertyPairs), wptCaptureMode = true) }
                    .copy(parentWidthPx = containingBlock.widthPx ?: containingBlock.lineWidthPx, percentIndefiniteAsZero = true),
                collapsed = collapsedMargin)
            androidx.compose.runtime.SideEffect { slot.draws = drawn }
        }
        val sizedModifier = itemModifier
            // Wave 58 (L2 U4) — a fractional height fills whole-pixel edges.
            .then(com.styleconverter.runtime.layout.FractionalStack.modifier(
                com.styleconverter.runtime.layout.FractionalStack.LocalSlots.current[component.id]?.height))
            // Wave 57 (L6 U1) — an inline box's side borders stay outside its
            // vertical line (CSS 2.1 §10.8.1); composed WPT capture only.
            .verticalInlineOverhang(
                if (composedWpt) VerticalInlineBox.overhang(component, verticalWm) else null)
            .then(overflowStart).then(interactionModifier).then(animatedSizeFloor)
            // blockFlowWidth sits just OUTSIDE baseModifier so the component's
            // BackgroundColor (applied inside baseModifier) paints across the
            // full stretched width; a no-op (Modifier) on every non-composed
            // path and for explicit-width components.
            .then(blockFlowWidth).then(com.styleconverter.runtime.table.CaptionWidth.modifier(component)).then(baseModifier).then(
            // BORDER-BOX floor: web's 50/30px minimum constrains the whole
            // card (box-sizing: border-box), so the content-box minimum
            // Compose enforces here (inside the padding-last chain) must be
            // 50/30 MINUS the padding + border bands. The previous raw
            // defaultMinSize(50.dp, 30.dp) floored the CONTENT box instead,
            // adding +2px to every default-font placeholder under
            // `padding: 8px+` (all 33 Decorated combo rows: Android canvas
            // 78/86/94/102 vs web 76/84/92/100). See
            // StyleApplier.placeholderFloorMinSize for the exact math.
            placeholderFloor
        ).then(
            // Border-band content inset — INSIDE the 30dp placeholder floor
            // above, so the band participates in the minimum instead of
            // stacking on top of it. Web's floor (`minHeight: 30px`) is a
            // border-box minimum: for a min-bound box the border is absorbed
            // by the 30px, not added to it. Chaining the band before the
            // floor grew every min-bound bordered placeholder by the band
            // (the wave-1 +2px regression: 094_Input_Field 198x52→198x54
            // content box, 097_Glass_Effect 140x70→140x72). See
            // StyleApplier.borderContentInset for the per-side math.
            StyleApplier.borderContentInset(effectiveProperties)
        ).then(
            // Wave-56 L19 U3 — `contain: size | strict` (css-contain-2 §3.1):
            // the content stops sizing the box. Innermost, so padding, border
            // and declared sizes around it still count. The empty Modifier for
            // every component without size containment.
            com.styleconverter.runtime.performance.SizeContainment.contentModifier(component)
        ).then(stickyGround(component)) // Wave 63: its content box, for the sticky boxes in it.

        // (Retro sweep P2a, finding A6#6) The LEGACY modifier-space
        // animation branch that stood here is gone, and with it
        // AnimatedModifier/KeyframeAnimationApplier/KeyframeRegistry.
        //
        // What it did: when a component's animation-name resolved against
        // NO document @keyframes, it looked the name up in a hard-coded
        // DEMO registry (fadeIn, pulse, spin, bounce, shake, zoomIn, …
        // KeyframeRegistry.registerBuiltIns) and, on a hit, wrapped the
        // component in an infinite Compose transition. That is not CSS:
        // schema/spec/07-animations.md §1.3 makes a dangling
        // `animation-name` a DEFINED NO-OP — "the component renders in its
        // base styles, nothing animates" — which is what iOS and web
        // already do (and what CSS does). The registry could
        // only ever fire on a name collision with a demo — a guaranteed
        // cross-platform divergence, never a correctness win.
        //
        // Behaviour delta: NONE for any real document. The branch's own
        // guard required every name to be dangling, and for a dangling name
        // that is not one of the 19 demos `animatedModifier` returned its
        // input unchanged. Corpus-simulated over the frozen wave49-final
        // per-test IR: 10 animation carriers, names `transparent-anim`,
        // `bgcolor`, `override`, `anim`, `bad`,
        // `-ua-view-transition-fade-out` — zero demo collisions, so every
        // corpus cell already took the identity leg.
        //
        // EXECUTION of real @keyframes is unaffected: KeyframeAnimationDriver
        // (spec 07 §2–§5) overlays interpolated values as ordinary typed
        // IRProperties BEFORE StyleApplier runs, several hundred lines
        // above, so animated frames ride the same extractor/applier chain
        // as static styles — including the CAPTURE_ANIMATION_TIME seize
        // (spec 07 §5) whose "no live clock" invariant the deleted branch's
        // second guard existed to protect.
        // Wave 56 (U5), 58 (L2 U3): a block does not clamp higher content to
        // its own height; it overflows. Innermost, so the box keeps its size.
        val zeroHeightOverflow = LocalWptCaptureMode.current &&
            com.styleconverter.runtime.sizing.ZeroHeightOverflow.applies(
                effectiveProperties, component,
                insideMulticol = com.styleconverter.runtime.layout.position.CanvasRootHoist
                    .LocalPositionedAncestorAtMulticol.current != null)
        val stackedShares = if (LocalWptCaptureMode.current) com.styleconverter.runtime.sizing.StackedPercentHeight
            .of(component, effectiveProperties, containingBlock, wptCaptureMode = true) else com.styleconverter.runtime.sizing.StackedPercentHeight.NONE
        val modifier = sizedModifier.then(if (zeroHeightOverflow || stackedShares.overflows) Modifier.zeroHeightOverflow() else Modifier)
            // Wave 57 (L7): the same for a box whose overflow is sliced into columns.
            .then(if (component.id in com.styleconverter.runtime.columns.LocalMulticolOverflowingBoxes.current)
                Modifier.openHeightOverflow() else Modifier)
            // Wave 58 (L24 U9): and for a scroll container, whose clip cuts it.
            .then(if (LocalWptCaptureMode.current && com.styleconverter.runtime.sizing.ScrollBoxContent.applies(
                    effectiveProperties, component,
                    insideMulticol = com.styleconverter.runtime.layout.position.CanvasRootHoist
                        .LocalPositionedAncestorAtMulticol.current != null)
            ) Modifier.openHeightOverflow() else Modifier)

        val onThePage = LocalWptComposedMode.current
        val displayConfig = try {
            extractDisplayConfig(flowProperties, onThePage)
        } catch (e: Exception) {
            DisplayConfig(DisplayType.BLOCK, FlexDirection.ROW, JustifyContent.FLEX_START, AlignItems.STRETCH, AlignContent.STRETCH, FlexWrap.NOWRAP, 0.dp, 0.dp)
        }.let { cfg ->
            // Wave-38 lane N2 — the HTML UA display fold. [extractDisplayConfig]
            // reads the wire's `Display` and nothing else, but the css-tables
            // corpus is HTML markup carrying no author `display` at all: the
            // display its `<table>`/`<tr>` boxes have comes from the HTML
            // Standard's rendering section (§15.3.8 Tables), which the
            // converter does not ship, so `meta.sourceTag` is its only
            // sighting on the wire. Before this fold, 122 of the 171
            // table-internal boxes in the frozen wave37-final css-tables
            // section classified as ordinary blocks and every `<table>`
            // rendered as a vertical Column of cells —
            // `border-collapse-empty-cell`'s 2×2 grid captured as a 1×4
            // stack (Android ssim 0.9073 vs the ref, web 1.0000).
            //
            // Applied ONLY to a box whose display resolved to BLOCK — i.e.
            // the wire declared nothing, or declared something this mapper
            // already folds to BLOCK — so a declared `display` always wins
            // and no box that carried a table keyword changes. Capture-gated
            // through `tableRole`, so the 327-pair baseline stage never reads
            // the tag.
            //
            // ── Wave-38 finish pass, the Android repair. Two narrowings,
            // both measured against the frozen wave37-final Android column:
            //
            //  1. ONLY Role.TABLE folds. The wave-38 first cut also folded
            //     Role.ROW, on the reasoning that "TABLE_ROW" maps to
            //     DisplayType.TABLE in the declared channel too. But a `<tr>`
            //     only ever REACHES this function when it is NOT being
            //     consumed by an enclosing table — `RenderTableContent` calls
            //     `RenderComponent` on CELLS, never on rows — so every `<tr>`
            //     folded here is an orphan row, and DisplayType.TABLE then
            //     re-reads its `<td>` children as ROWS and its grandchildren
            //     as CELLS. That is what put a fabricated full-width bordered
            //     box around the black square of CSS2 s-11-1-1b-001/002/008
            //     once their `<table>` correctly declined the fold.
            //
            //  2. The fold requires a row list `RenderTableContent` can
            //     consume without loss — see TableBoxTree.consumableRowList,
            //     which carries the per-test pixel evidence for the 11 frozen
            //     Android passes the unguarded fold cost. Compose's table path
            //     REWRITES the box tree (children→rows, grandchildren→cells,
            //     the row level itself never rendered); the iOS twin's
            //     `tableTrackPlan` only chooses an arrangement for the same
            //     child array, which is why the guard is Compose-only and the
            //     iOS half of lane N2 needs no change.
            val uaTable = tableRole == com.styleconverter.runtime.table.TableBoxTree.Role.TABLE
            if (uaTable && com.styleconverter.runtime.table.UaTableFold.folds(cfg.type, effectiveProperties, component)
            ) cfg.copy(type = DisplayType.TABLE) else cfg
        }

        // Wave 9 (#37): `Color` rides the inheritance channel now, so the
        // merged list may carry an ancestor's color. The web placeholder
        // span pins its own color (explicit or contrast pick) and NEVER
        // paints a DOM-inherited color on leaf glyphs, so the placeholder
        // textColor stays own-declared-only. currentColor consumers
        // (border / outline / text-emphasis extractors) keep reading the
        // MERGED list and therefore resolve against the inherited color —
        // the exact split the browser implements.
        // Wave 57 (L5 U4): WPT capture DOES paint it — see InheritedInk.
        val colorIsInheritedOnly = InheritedInk.withheld(
            inheritedOnly = inheritedProperties.any { it.type == "Color" } &&
                schemeResolvedProperties.none { it.type == "Color" },
            wptCapture = LocalWptCaptureMode.current,
            sourceTag = component._tag)
        // css-color-4 §6.4: `color: currentColor` on the COLOR property
        // itself is treated as `color: inherit` — it resolves to the
        // INHERITED color, never circularly to the element's own value.
        // The wire ships it srgb-less ({"original":"currentColor"}), so
        // extractTextColor returned null and the placeholder fell back to
        // the bg-contrast pick while web painted the ancestor's color.
        // Resolve through the wave-9 inheritance channel: the inherited
        // Color entry IS the ancestor's computed color. No inherited Color
        // → the browser's inherit chain ends at the harness BODY's
        // `color: #eee` (opaque), so bottom out into DEFAULT_TEXT_COLOR —
        // the earlier null-into-contrast-pick fallback composited the
        // 70%-alpha placeholder pick (~171 gray over a dark bg) while web
        // painted 238,238,238 opaque (wave-5 device evidence, pair 0.856;
        // see resolveCurrentColorBottomOut).
        val ownColorIsCurrentColor = schemeResolvedProperties.any {
            it.type == "Color" && isCurrentColorValue(it.data)
        }
        // Read the ambient WPT flag OUTSIDE the try below — CompositionLocal
        // reads are composable calls, and the Compose compiler forbids
        // composable invocations inside try/catch. The flag feeds the
        // corpus-v4.1 ink split in resolveCurrentColorBottomOut (WPT mode →
        // spec BLACK; dark-stage path → the historical #eee contract).
        val wptCaptureModeForInk = LocalWptCaptureMode.current
        val textColor = if (colorIsInheritedOnly) null else try {
            if (ownColorIsCurrentColor) {
                resolveCurrentColorBottomOut(
                    inheritedProperties.firstOrNull { it.type == "Color" }
                        ?.let { ValueExtractors.extractColor(it.data) },
                    wptCaptureModeForInk,
                )
            } else {
                TextStyleApplier.extractTextColor(effectiveProperties)
            }
        } catch (e: Exception) {
            null
        }

        // Extract text direction for layout
        val direction = TextStyleApplier.extractDirection(effectiveProperties)
        val layoutDirection = when (direction) {
            TextStyleApplier.DirectionMode.RTL -> LayoutDirection.Rtl
            TextStyleApplier.DirectionMode.LTR -> LayoutDirection.Ltr
        }

        // Check if this is a container query container
        val containerConfig = try {
            ContainerQueryExtractor.extractContainerQueryConfig(propertyPairs)
        } catch (e: Exception) {
            null
        }

        // Check for border image
        val borderImageConfig = try {
            BorderImageExtractor.extractBorderImageConfig(propertyPairs)
        } catch (e: Exception) {
            null
        }

        // Extract form styling configuration
        val formStylingConfig = try {
            FormStylingExtractor.extractFormConfig(propertyPairs)
        } catch (e: Exception) {
            null
        }

        // Extract before/after pseudo-element configuration.
        // Wave-42 lane W1 — the v2 `pseudos` bucket is the wire's ONLY
        // channel for an ordinary element's ::before/::after (spec
        // 01-envelope.md; no v2 document emits pseudo selectors), and it
        // was decoded then dropped — the wave-41 dead-wire find (blank
        // Android render vs the ref's baked text on the whole
        // css-counter-styles / css-lists / css-pseudo fail set). The
        // bucket is preferred; the selectors channel below stays as the
        // LEGACY v1/fixture fallback, byte-identical when no bucket
        // resolves. Gated on the engine's display answer because a
        // `display: none` originating element generates NO boxes at all,
        // pseudo boxes included (css-display-3 §2.5) — the suppression
        // inside RenderComponentContent sits INSIDE this wrapper and could
        // not veto it. Body-root buckets stay with RootPseudoBox (the
        // extractor's own role gate — see its banner).
        val beforeAfterConfig = try {
            (if (engineDecision.kind != com.styleconverter.runtime.layout.ContainerKind.None)
                com.styleconverter.runtime.content.PseudoBucketExtractor
                    .extractBeforeAfterConfig(
                        component.pseudos, component.role,
                        // Wave-50 lane B3: an `::after` PseudoTextFold has
                        // already folded into `_text` must not ALSO render
                        // through this wrapper — one claim, two consumers.
                        afterFolded = pseudoTextFold.afterFolded,
                    )
            else null)
                ?: ContentApplier.extractBeforeAfterConfig(component.selectors)
        } catch (e: Exception) {
            null
        }

        // Extract counter configuration for nested content
        val counterConfig = try {
            ContentExtractor.extractCounterConfig(propertyPairs)
        } catch (e: Exception) {
            null
        }

        // Phase 7b: unpack any FlexDecision the style engine produced. When
        // present, RenderComponentContent takes a dedicated flex branch that
        // uses engine-computed Arrangement / Alignment instead of the
        // legacy DisplayConfig path. When absent (null), the legacy path
        // still runs unchanged — preserves zero-behavioural-change for
        // every component that doesn't set display:flex.
        val flexDecision = engineDecision.arrangement
            as? com.styleconverter.runtime.layout.flexbox.FlexDecision

        // Content rendering must see the INHERITED-MERGED property list, not
        // the raw IR one: PlaceholderContent derives its TextStyle from
        // `component.properties`, so a child with EMPTY properties under a
        // `font-size: 22px` parent rendered at the 16sp default (IH_FontSize
        // 0.865, IH_LineHeight 0.702 — web inherits both per css-cascade-4
        // §7.3, our merge channel computed them but only fed the modifier
        // chain). Children are untouched — each re-merges from the
        // composition local when recursed.
        val mergedComponent = component.copy(properties = flowProperties)

        // Wrap content with direction if not default LTR
        val content: @Composable () -> Unit = {
            // Wrap in BorderImageBox if border image is configured
            if (borderImageConfig?.hasBorderImage == true) {
                BorderImageApplier.BorderImageBox(
                    config = borderImageConfig,
                    modifier = modifier
                ) {
                    RenderComponentContent(mergedComponent, Modifier, displayConfig, textColor, engineDecision, flexDecision)
                }
            } else {
                RenderComponentContent(mergedComponent, modifier, displayConfig, textColor, engineDecision, flexDecision)
            }
        }

        // Apply container query wrapper if needed
        // On a page the rules are settled already and nothing reads the container; the wrapper would only
        // take the width from an item its line has sized. Its units are ComputedLengths'.
        val containerWrappedContent: @Composable () -> Unit = if (containerConfig?.hasContainerQuery == true && !LocalWptComposedMode.current) {
            {
                ContainerQueryApplier.QueryContainer(
                    config = containerConfig,
                    modifier = Modifier
                ) {
                    content()
                }
            }
        } else {
            content
        }

        // Apply form styling wrapper if needed
        val formWrappedContent: @Composable () -> Unit = if (formStylingConfig?.hasFormStyling == true) {
            {
                FormStylingApplier.FormStylingProvider(config = formStylingConfig) {
                    containerWrappedContent()
                }
            }
        } else {
            containerWrappedContent
        }

        // Apply counter state wrapper if counters are defined
        val counterWrappedContent: @Composable () -> Unit = if (counterConfig?.hasCounters == true) {
            {
                CounterStateProvider(config = counterConfig) {
                    formWrappedContent()
                }
            }
        } else {
            formWrappedContent
        }

        // Apply before/after pseudo-element wrapper if defined
        val wrappedContent: @Composable () -> Unit = if (beforeAfterConfig?.hasBeforeAfter == true) {
            {
                ContentApplier.ContentWithPseudoElements(
                    config = beforeAfterConfig,
                    beforeOnFirstLine = com.styleconverter.runtime.content.PseudoFirstLine
                        .alignsByBaseline(component, flowProperties, LocalWptCaptureMode.current)
                ) {
                    counterWrappedContent()
                }
            }
        } else {
            counterWrappedContent
        }

        // Re-provide the merged inheritable set for descendants. Because
        // effectiveProperties already contains what THIS component inherited,
        // filtering it reproduces the transitive cascade (grandchildren see
        // grandparent values unless a closer ancestor overrode them).
        // NOTE: filtered from the RESOLVED list, so children inherit the
        // parent's COMPUTED FontSize px (css-cascade-4 §7.3: inherited
        // values are computed values) — a parent `font-size: 1.5em` hands
        // 24px down, never the raw em that would compound per level.
        val inheritableForChildren = inheritableFrom(keywordInkProperties, inheritedProperties)
        // The containing block THIS component establishes for its children:
        // its resolved content box (width channel, CSS 2.1 §10.1). Unknown
        // axes stay null — resolution then leaves child % values untouched.
        val composedForLine = LocalWptComposedMode.current
        val selfAligned = LocalSelfAlignmentHandled.current
        val childContainingBlock = androidx.compose.runtime.remember(
            effectiveProperties, containingBlock, component.children, wptCaptureModeForStretch, widthKind, composedViewport, selfAligned,
        ) {
            // Wave 54 (L4 CBB-android, re-landed in wave 55): under the WPT capture an
            // unset box-sizing is drawn content-box, so the block published
            // for the children is the declared size, bands outside
            // (ContainingBlockBands); the dark stage keeps the subtraction.
            val declared = com.styleconverter.runtime.core.variables.DynamicValueResolver
                .childContainingBlock(effectiveProperties, containingBlock, wptCaptureMode = wptCaptureModeForStretch)
                .let { block ->
                    // Wave 56 (L17): a multicol's column width, for the abspos
                    // boxes of its auto-width children (MulticolAbsposWidth).
                    if (!wptCaptureModeForStretch) block else com.styleconverter.runtime.columns
                        .MulticolAbsposWidth.publish(block, effectiveProperties, containingBlock)
                }
                // Wave 57 (L15 U2): a `ch` size, for the abspos children only.
                .let { block ->
                    if (!wptCaptureModeForStretch) block else com.styleconverter.runtime.layout.position
                        .AbsposChContainingBlock.filling(block, effectiveProperties)
                }
                // Wave 60, round 3: the width of a block that fills, for percentages and calc() below it.
                .let { block -> if (composedForLine) com.styleconverter.runtime.layout.LineWidth
                    .publish(block, component, effectiveProperties, widthKind, containingBlock, composedViewport?.widthPx) else block }
                .let { block -> if (!composedForLine || block.heightPx != null) block else block.copy(autoHeight = com.styleconverter.runtime.core
                    .variables.AutoHeightBlock.of(component, effectiveProperties, isItem = selfAligned), heightInLayout = selfAligned) }
            // Wave-33 lane C — the auto-height ABSPOS fallback. When the
            // declared channel above found no block size (this box's height
            // is `auto`), evaluate CSS 2.2 §10.6.3 statically over the
            // in-flow children and publish the result on the abspos-only
            // side channel; the out-of-flow branch at the top of
            // RenderComponent is its sole reader, so in-flow `%` heights
            // keep degrading per §10.5 exactly as before. WPT-capture
            // gated so all 363 committed dark-stage baselines are
            // byte-identical by construction, matching the
            // AbsposInsetStretch / AbsposAutoMargin precedent.
            if (!wptCaptureModeForStretch || declared.heightPx != null) declared
            else declared.copy(
                absHeightPx = declared.absHeightPx ?: com.styleconverter.runtime.layout.position.AbsposCbUsedHeight
                    .contentHeightPx(
                        ancestor = effectiveProperties,
                        // `_tag` (meta.sourceTag) is the only sighting of a
                        // bare `<table>`: the converter never serializes UA
                        // defaults (same channel AbsposInsetStretch.S5 uses).
                        ancestorTag = component._tag,
                        // Own text / inline runs make the content height a
                        // line-box question no static rule can answer (H4).
                        ancestorHasOwnContent =
                            !component._text.isNullOrEmpty() || !component.runs.isNullOrEmpty(),
                        children = component.children.orEmpty().map { it.properties },
                    )?.toFloat(),
            )
        }
        // Wave-17 positioned-ancestor channel (CSS 2.1 §10.1): descendants
        // of a positioned box (position != static) have a positioned
        // containing-block ancestor, so an ABSOLUTE descendant must NOT
        // hoist to the canvas root (pin S4 — the wave-8/9 machinery anchors
        // it at this ancestor's padding box instead). Computed from the RAW
        // base declarations, deliberately mirroring the pure walk in
        // CanvasRootHoist.collectCanvasHoisted — the two decisions must
        // agree byte-for-byte or a box is dropped from flow with no overlay
        // slot (bucket-flipped Position values are out of scope on BOTH
        // sides, same conservatism as collapse-plan bail B6).
        // Wave-49 (lane A7) — the multicol channel this decision now reads:
        // the positioned-ancestor state that was in force at the nearest
        // MULTI-COLUMN CONTAINER, or null outside one. css-multicol-1 §6.1
        // says each spanner "acts as a block-level box that establishes an
        // independent formatting context" — it is laid out against the
        // multi-column container, not against the boxes it was nested in, so
        // those boxes do not contain it and cannot be its out-of-flow
        // descendants' containing block.
        val positionedAtMulticol =
            com.styleconverter.runtime.layout.position.CanvasRootHoist
                .LocalPositionedAncestorAtMulticol.current
        // The OR-accumulation above now runs through the shared helper, which
        // keeps it byte-identical everywhere except below a spanner. The pure
        // walks in CanvasRootHoist.collectCanvasHoisted / anyOutOfFlowBox call
        // the SAME function, so composition and walk cannot disagree.
        val childHasPositionedAncestor = com.styleconverter.runtime.columns
            .MulticolSpannerContainingBlock.childPositionedAncestor(
                ancestorPositioned = com.styleconverter.runtime.layout.position.CanvasRootHoist
                    .LocalHasPositionedAncestor.current,
                positionedAtMulticol = positionedAtMulticol,
                properties = component.properties,
            )
        // The stamp this component publishes for its own subtree: a multicol
        // container stamps its own chain state, everything else passes the
        // ancestor's stamp through (so a spanner nested several levels down
        // still restarts from its own container).
        val childPositionedAtMulticol = com.styleconverter.runtime.columns
            .MulticolSpannerContainingBlock.childPositionedAtMulticol(
                positionedAtMulticol = positionedAtMulticol,
                childPositionedAncestor = childHasPositionedAncestor,
                properties = component.properties,
            )
        // Wave-35 (lane B1) — the TRANSFORM half of the same channel
        // (css-transforms-1 §3 / css-transforms-2 §8). Kept separate from the
        // positioned flag because the two claim different descendant classes:
        // only a transformed ancestor pulls a FIXED box out of the viewport.
        // Same OR-accumulating rule and the same raw-declaration basis, so it
        // mirrors CanvasRootHoist.collectCanvasHoisted's second flag exactly.
        val childHasTransformedAncestor =
            com.styleconverter.runtime.layout.position.CanvasRootHoist
                .LocalHasTransformedAncestor.current ||
                com.styleconverter.runtime.layout.position.CanvasRootHoist
                    .establishesTransformContainingBlock(component.properties)
        // Wave-49 (lane A4) — the CLIP half of the same channel
        // (css-masking-1 §5). Kept separate from the two flags above because
        // it answers a different question: not "who is the containing block"
        // but "which clip can this subtree not escape". Same OR-accumulating
        // rule (a clip-path never un-clips a subtree) and the same raw-
        // declaration basis, so it mirrors CanvasRootHoist
        // .collectCanvasHoisted's third flag exactly.
        val childHasClippingAncestor =
            com.styleconverter.runtime.layout.position.CanvasRootHoist
                .LocalHasClippingAncestor.current ||
                com.styleconverter.runtime.layout.position.CanvasRootHoist
                    .establishesUnescapableClip(component.properties)
        // Wave 57 (lane L3) — css-text-decor-3 §2.1: the lines of the
        // ancestors that run under this box's text, and what it hands on.
        val receivedDecorations = com.styleconverter.runtime.typography.DecorationPropagation.run {
            if (stops(component._tag, component.properties)) emptyList() else LocalHandedDown.current
        }
        val listDepth = com.styleconverter.runtime.spacing.UaBlockEdgeContext.LocalListDepth.current +
            (if (com.styleconverter.runtime.spacing.UaBlockEdgeContext.isList(component)) 1 else 0)
        // Wave 58 (L5 U1) — §7.3.1: which height limits count for vertical lines.
        val lineLimitScope = VerticalLineLimit.publish(
            effectiveProperties, VerticalLineLimit.LocalScope.current, LocalWptCaptureMode.current)
        val inheritanceWrappedContent: @Composable () -> Unit = {
            CompositionLocalProvider(
                VerticalLineLimit.LocalScope provides lineLimitScope,
                com.styleconverter.runtime.typography.DecorationPropagation.LocalReceived provides
                    receivedDecorations + com.styleconverter.runtime.typography.DecorationPropagation.uaLine(component),
                com.styleconverter.runtime.typography.DecorationPropagation.LocalHandedDown provides
                    com.styleconverter.runtime.typography.DecorationPropagation
                        // The second list holds the resolved text colour.
                        .handedDown(component, effectiveProperties + inheritableForChildren, receivedDecorations),
                LocalInheritedProperties provides inheritableForChildren,
                com.styleconverter.runtime.effects.filter.PlacedReach.Local provides (reach ?: reachAround),
                // Wave 40 (lane T2): THIS component's computed content
                // language (`meta.lang`), verbatim — read by its own
                // PlaceholderContent for the `hyphens: auto` dictionary
                // gate. Null for every fixture-authored document (no
                // `_lang` key on a CSS envelope), which is what keeps the
                // committed baselines byte-identical. See
                // LocalContentLanguage for why it is NOT ?:-chained to the
                // ancestor value.
                LocalContentLanguage provides component.lang,
                // Wave 9: whether THIS component's Color is inherited-only —
                // read by its own PlaceholderContent (leaf-glyph gate); each
                // child RenderComponent re-provides its own value before the
                // child's placeholder composes.
                LocalColorIsInheritedOnly provides colorIsInheritedOnly,
                // Custom-property scope for descendants — element definitions
                // shadow the slot-parent chain (spec 02 resolution order).
                com.styleconverter.runtime.core.variables.LocalCssVariables provides varScope,
                // % base channel for descendants' calc()/bare-% resolution.
                com.styleconverter.runtime.core.variables.LocalContainingBlock provides childContainingBlock,
                com.styleconverter.runtime.sizing.StackedPercentHeight.Local provides stackedShares,
                // Wave-50 lane B2 — the SAME channel at THIS element's own
                // level. The line above deliberately publishes the block this
                // component establishes for its CHILDREN, but the component's
                // own modifier chain materialises INSIDE this provider (the
                // `content` lambda below is RenderComponentContent), so a
                // `Modifier.composed` factory in that chain reads the child
                // value for itself — one level too deep. `containingBlock` is
                // the value LocalContainingBlock had at the TOP of this
                // RenderComponent, i.e. the block this element is laid out in
                // (CSS 2.1 §10.1), and every child re-provides its own on the
                // way down. Read only through
                // ElementContainingBlock.containingBlockFor; null until this
                // line exists, which is why the percentage-inset lane kept its
                // frozen (wrong-level) geometry and
                // css-position/position-relative-006 android stayed f 0.9966
                // through the wave-49 repair.
                com.styleconverter.runtime.layout.position.ElementContainingBlock
                    .LocalElementContainingBlock provides containingBlock,
                // Wave 52 (lane L4, T7) — THIS element's COMPUTED `Transform`
                // wire (resolved above, so a chain of `inherit` carries the
                // same value down — css-cascade-4 §7.3.2 per element), or
                // TransformInheritance.NONE when it declares none (computed
                // `none`, css-transforms-1 §3) — never the unprovided null.
                // Provided at EVERY RenderComponent, so a child's
                // `transform: inherit` under an untransformed parent reads
                // `none` rather than the nearest transformed ancestor. Read
                // only through TransformInheritance.resolve.
                com.styleconverter.runtime.transforms.TransformInheritance
                    .LocalInheritedTransform provides
                    com.styleconverter.runtime.transforms.TransformInheritance.published(effectiveProperties),
                // Wave 56 (L10 U4) — what this element's children's
                // back faces are judged against; NONE below a flat element.
                com.styleconverter.runtime.transforms.BackfaceAncestry.Local provides
                    com.styleconverter.runtime.transforms.BackfaceAncestry
                        .published(effectiveProperties, backfaceAncestry),
                // Wave 58 (L32 U2) — the perspective this element's children
                // are projected through; null below every other element.
                com.styleconverter.runtime.transforms.ParentPerspective.Local provides
                    perspectiveLink.forChildren,
                // Wave 57 (L9 U5): how many lists enclose the content, this
                // element included (UaBlockEdgeContext.above reads it).
                com.styleconverter.runtime.spacing.UaBlockEdgeContext.LocalListDepth provides listDepth,
                // §8.3.1 collapse channels are strictly one-level: THIS
                // component consumed its own override above, and any plan it
                // publishes for its children is provided deeper (inside its
                // block branch). Reset both so grandchildren never see a
                // stale ancestor override/plan.
                com.styleconverter.runtime.spacing.BlockMarginCollapse
                    .LocalCollapsedMargin provides null,
                com.styleconverter.runtime.spacing.EmptyBlockMargins.LocalTaken provides collapsedMargin,
                // Wave 60: only the item itself is sized by its flex or grid container; the
                // blocks inside it fill it (android-item-flag-leaks).
                LocalSelfAlignmentHandled provides (LocalSelfAlignmentHandled.current &&
                    (!LocalWptComposedMode.current || com.styleconverter.runtime.layout.KnownWidth.InColumns.current)),
                com.styleconverter.runtime.layout.KnownWidth.Local provides
                    (widthKind != com.styleconverter.runtime.layout.KnownWidth.Kind.UNKNOWN),
                LocalBlockCollapsePlan provides null,
                // Wave-17: publish the positioned-ancestor flag for the
                // whole subtree (see childHasPositionedAncestor above) so
                // the canvas-hoist interception at each descendant's
                // RenderComponent reads the same ancestry the pure walk
                // computed. Provided unconditionally: outside a host the
                // value is never read past the LocalActive gate, and
                // providing it costs no layout node.
                com.styleconverter.runtime.layout.position.CanvasRootHoist
                    .LocalHasPositionedAncestor provides childHasPositionedAncestor,
                // Wave 62: is this box an item, and are its children?
                com.styleconverter.runtime.layout.position.AbsoluteLayer.LocalItems provides
                    com.styleconverter.runtime.layout.position.AbsoluteLayer.LocalItems.current.below(component),
                // Wave-49 (lane A7): the multicol stamp that the spanner
                // chain-restart above reads. Provided unconditionally for the
                // same reason as its two neighbours — outside a host it is
                // never read past the LocalActive gate, and providing it
                // costs no layout node.
                com.styleconverter.runtime.layout.position.CanvasRootHoist
                    .LocalPositionedAncestorAtMulticol provides childPositionedAtMulticol,
                // Wave-35 (lane B1): the transform-CB twin of the line above.
                // Provided unconditionally for the same reason — outside a
                // host it is never read past the LocalActive gate.
                com.styleconverter.runtime.layout.position.CanvasRootHoist
                    .LocalHasTransformedAncestor provides childHasTransformedAncestor,
                // Wave-49 (lane A4): the unescapable-clip twin of the two
                // lines above. Provided unconditionally for the same reason —
                // outside a host it is never read past the LocalActive gate.
                com.styleconverter.runtime.layout.position.CanvasRootHoist
                    .LocalHasClippingAncestor provides childHasClippingAncestor
            ) {
                wrappedContent()
            }
        }

        // css-align-3 §6.1: `justify-self` on a BLOCK-LEVEL box aligns the
        // box itself within its containing block's inline axis. Web renders
        // Layout_C12_JustifySelf (justify-self: center, width 200) centered
        // in the 358px canvas content box (x=95 on the capture) while
        // Android left-flushed it (SSIM 0.675). Only active when no ancestor
        // flex/grid container already owns self-alignment (see
        // LocalSelfAlignmentHandled) — flex items IGNORE justify-self and
        // grid cells implement it as cell contentAlignment.
        val blockJustifySelf = extractJustifySelf(effectiveProperties)
        // Resolve the block-level inline-axis alignment from either channel:
        //   - justify-self center/end (css-align-3 §6.1, wave-2 fix), or
        //   - auto horizontal margins (CSS 2.1 §10.3.3: definite-width block
        //     box + `margin-left/right: auto` centers in its containing
        //     block; left-only auto pushes the box right). Web centers
        //     B_MarginAuto's child (tree) AND the standalone child capture
        //     (auto margins against the capture canvas); Compose left-pinned
        //     both (0.805 parent / 0.616 child crop). Handling it HERE — not
        //     in the block-Column child loop — makes one implementation
        //     cover both render paths.
        val blockSelfAlignment: Alignment? = when {
            LocalSelfAlignmentHandled.current -> null
            blockJustifySelf == JustifySelf.CENTER -> Alignment.TopCenter
            // Physical right / end / flex-end all collapse to End in the
            // LTR-normalized engine (css-align-3 §5.2).
            blockJustifySelf == JustifySelf.END ||
                blockJustifySelf == JustifySelf.FLEX_END ||
                blockJustifySelf == JustifySelf.RIGHT -> Alignment.TopEnd
            else -> autoMarginAlignment(effectiveProperties, rtl = (if (direction == TextStyleApplier.DirectionMode.RTL) layoutDirection
                    else LocalLayoutDirection.current) == LayoutDirection.Rtl)
                // CSS 2.1 §9.5: `float: right` (and its logical alias
                // `inline-end` in our LTR-normalized engine) shifts the box
                // to the RIGHT edge of its containing block. Compose has no
                // float layout; for the harness's dominant case — a floated
                // box whose siblings' wrap behaviour isn't observable — the
                // end-alignment wrapper reproduces the box position web
                // paints (PW_Borders_Layout_03 green box flush right,
                // A-w 0.406/55% px; PW_Layout_Typography_04 A-w 0.356 —
                // iOS shared the same at-left gap, i-A 0.95). float:left/
                // inline-start is the block default → no wrapper needed.
                // Wave 59 (L9): its own sides in a right-to-left block (FloatSide).
                ?: com.styleconverter.runtime.layout.FloatSide.alignment(effectiveProperties,
                    rtl = (if (direction == TextStyleApplier.DirectionMode.RTL) layoutDirection
                        else LocalLayoutDirection.current) == LayoutDirection.Rtl)
        }
        val selfAlignedContent: @Composable () -> Unit =
            if (blockSelfAlignment != null) {
                {
                    Box(
                        modifier = com.styleconverter.runtime.layout.position.StickyPage.order(component).fillMaxWidth(),
                        contentAlignment = blockSelfAlignment
                    ) {
                        inheritanceWrappedContent()
                    }
                }
            } else {
                inheritanceWrappedContent
            }

        // Wave 57 (L5 U5), 58 (L2 U6): a box that turns an rtl ancestor back to
        // ltr has to say so. WPT capture only.
        val turnsBackToLtr = LocalWptCaptureMode.current &&
            com.styleconverter.runtime.typography.LtrInsideRtl.applies(component,
                ltr = direction == TextStyleApplier.DirectionMode.LTR,
                insideRtl = LocalLayoutDirection.current == LayoutDirection.Rtl)
        if (direction == TextStyleApplier.DirectionMode.RTL || turnsBackToLtr) {
            CompositionLocalProvider(LocalLayoutDirection provides layoutDirection) {
                selfAlignedContent()
            }
        } else {
            selfAlignedContent()
        }
    }

    /**
     * Render the actual component content (separated for direction wrapping).
     */
    @OptIn(ExperimentalLayoutApi::class)
    @Composable
    private fun RenderComponentContent(
        component: IRComponent,
        modifier: Modifier,
        displayConfig: DisplayConfig,
        textColor: Color?,
        engineDecision: com.styleconverter.runtime.layout.ContainerDecision =
            com.styleconverter.runtime.layout.ContainerDecision.default,
        flexDecision: com.styleconverter.runtime.layout.flexbox.FlexDecision? = null
    ) {
        // ══ GAP-DECORATIONS DRAW HOOK (wave 24, css-gap-decorations-1) ══
        // 6 lines. rememberGapDecorationSink returns null — and
        // gapDecorations then returns the receiver untouched — for every
        // component that is not a flex container declaring a painting
        // *-rule-*; see columns/GapDecorationHook.kt for the dark-stage
        // byte-stability argument. Must stay the FIRST statement so the
        // composable call site is unconditional.
        val gapSink = rememberGapDecorationSink(
            component, flexDecision != null,
            flexDecision?.kind == com.styleconverter.runtime.layout.flexbox.FlexContainerKind.Row ||
                flexDecision?.kind == com.styleconverter.runtime.layout.flexbox.FlexContainerKind.FlowRow
        )
        val box = modifier.gapDecorations(gapSink)
        // ══ end GAP-DECORATIONS DRAW HOOK ═══════════════════════════════
        // Phase 7b engine-driven flex branch. Only activates when the
        // style-engine produced a FlexDecision; falls through to the legacy
        // displayConfig switch otherwise.
        if (engineDecision.kind == com.styleconverter.runtime.layout.ContainerKind.None) {
            // display: none — suppress rendering entirely.
            return
        }
        // Wave 60: absolute children stand on the finished box (AbsoluteLayer); the rest is laid out without them.
        val layer = if (!com.styleconverter.runtime.layout.position.AbsoluteLayer.serves(component, LocalWptComposedMode.current,
                known = com.styleconverter.runtime.layout.KnownWidth.Local.current,
                horizontal = !LocalVerticalFlowScope.current && !com.styleconverter.runtime.layout.KnownWidth.InColumns.current)) null
            else com.styleconverter.runtime.layout.position.CanvasRootHoist.takesFixed().let { pageTakesFixed -> androidx.compose.runtime.remember(component, pageTakesFixed) {
                com.styleconverter.runtime.layout.position.AbsoluteLayer.split(component, pageTakesFixed) } }
        if (layer != null) {
            if (layer.above.isEmpty()) {
                RenderComponentContent(layer.flow, box, displayConfig, textColor, engineDecision, flexDecision)
                return
            }
            // The margin that leaves the box through its edge stays outside its ground (CSS 2.1 §8.3.1).
            val leaves = !com.styleconverter.runtime.layout.position.AbsoluteLayer.keepsMargins(component,
                isItem = com.styleconverter.runtime.layout.position.AbsoluteLayer.LocalItems.current.isItem)
            val band = if (leaves) hoistBandOutside(layer.flow, displayConfig) else Modifier
            val outer = com.styleconverter.runtime.layout.position.PaintedLater.Local.current
            val recordings = androidx.compose.runtime.remember(layer, outer) { layer.recordings?.within(outer) }
            com.styleconverter.runtime.layout.position.AbsoluteLayer.Render(layer, band.then(box)) {
                CompositionLocalProvider(com.styleconverter.runtime.layout.position.PaintedLater.Local provides (recordings ?: outer),
                    com.styleconverter.runtime.spacing.BlockMarginCollapse.LocalHoistBandSuppressedFor provides
                        if (leaves) layer.flow.id else com.styleconverter.runtime.spacing.BlockMarginCollapse.LocalHoistBandSuppressedFor.current) {
                    Box(Modifier.onPlaced { layer.ground = it }, propagateMinConstraints = true) {
                        RenderComponentContent(layer.flow, Modifier, displayConfig, textColor, engineDecision, flexDecision)
                    }
                }
                val around = com.styleconverter.runtime.core.variables.LocalContainingBlock
                val paddingBox = layer.paddingBox(around.current)
                layer.above.forEach { mount ->
                    CompositionLocalProvider(com.styleconverter.runtime.layout.position.AbsoluteLayer.LocalMounted provides mount.child.id,
                        // Its least width is the longest word (CSS 2.1 §10.3.7), not one letter of it.
                        com.styleconverter.runtime.typography.inline.LocalWholeWords provides true,
                        around provides paddingBox) {
                        Box(propagateMinConstraints = true) { RenderComponent(mount.drawn, absposPaintOrder(mount.child)) }
                    }
                }
                layer.later.forEach { recordings?.Replay(it) }
            }
            return
        }
        // Wave 60, round 10: what a button holds stands in the middle of its height.
        if (com.styleconverter.runtime.widgets.ButtonContent.isMarked(component)) {
            val content = androidx.compose.runtime.remember(component) { com.styleconverter.runtime.widgets.ButtonContent.unmarked(component) }
            RenderComponentContent(content, box.then(com.styleconverter.runtime.widgets.ButtonContent.around(component)), displayConfig, textColor, engineDecision, flexDecision)
            return
        }
        // Wave 63: what a table cell holds that is drawn as one box stands by its `vertical-align` in the height of the row.
        if (com.styleconverter.runtime.table.CellAsOneBox.isMarked(component)) {
            val content = androidx.compose.runtime.remember(component) { com.styleconverter.runtime.table.CellAsOneBox.unmarked(component) }
            RenderComponentContent(content, box.then(com.styleconverter.runtime.table.CellAsOneBox.around(component)), displayConfig, textColor, engineDecision, flexDecision)
            return
        }
        // Wave 62: what is taller than its box hangs out of it, and is not squeezed into it.
        // Wave 63: and over it what this box draws at its turn; nothing for nearly every box.
        val shown = box.then(com.styleconverter.runtime.layout.position.StickyTurnsLayer.shownBy(component.id))
        @Suppress("NAME_SHADOWING")
        val modifier = if (LocalWptComposedMode.current && com.styleconverter.runtime.layout.OverTallContent.applies(component))
            shown.then(com.styleconverter.runtime.layout.OverTallContent.modifier(component)) else shown
        // Wave 58 (L4): a multicol container whose boxes are known to the pixel
        // is drawn by a fragmentation plan; null for every other component.
        val boxFlow = com.styleconverter.runtime.columns.MulticolBoxFlowLayout
            .rememberTree(component, LocalWptCaptureMode.current)
        if (boxFlow != null) {
            val columnConfig = MultiColumnExtractor.extractMultiColumnConfig(component.properties.map { it.type to it.data })
            com.styleconverter.runtime.columns.MulticolBoxFlowLayout.Render(
                boxFlow, columnConfig, modifier, render = { RenderComponent(it) },
                positioned = { RenderContent(component.copy(children = boxFlow.positioned), textColor, displayConfig) })
            return
        }
        // Wave 59 (L1): absolute boxes in columns, cut with their containing block.
        val placedPlan = com.styleconverter.runtime.columns.MulticolPlacedLayout
            .rememberPlan(component, LocalWptCaptureMode.current)
        if (placedPlan != null) {
            val overlays = component.children.orEmpty().filter {
                com.styleconverter.runtime.columns.MulticolPlacedValues(it.properties).isAbsolute
            }
            com.styleconverter.runtime.columns.MulticolPlacedLayout.Render(
                placedPlan, modifier, render = { RenderComponent(it) },
                positioned = if (overlays.isEmpty()) null else {
                    { RenderContent(component.copy(children = overlays), textColor, displayConfig) }
                })
            return
        }
        // Wave 59 (L2): a grid in balanced columns breaks between its rows.
        val gridRows = com.styleconverter.runtime.columns.MulticolGridRows.remembered(component, LocalWptCaptureMode.current)
        if (gridRows != null) {
            com.styleconverter.runtime.columns.MulticolGridRows.Render(component, modifier) {
                CompositionLocalProvider(com.styleconverter.runtime.layout.KnownWidth.InColumns provides true) {
                    RenderContent(component.copy(children = gridRows), textColor, displayConfig)
                }
            }
            return
        }
        // Empty-container demotion — mirrors the web harness rule in
        // apps/web-harness/src/sdui/ComponentRenderer.tsx ("Render children
        // or placeholder" block): a grid/flex container with ZERO children
        // renders as `display: block`, because grid tracks / flex
        // arrangement make no visual sense for a lone placeholder label.
        // Without this, Compose kept the Row/Column/Grid path alive for
        // empty containers, so `justify-content` / `align-items` / grid
        // track sizing repositioned the placeholder while web pinned it
        // top-left — Flex_JustifyCenter / Flex_AlignCenter / Grid_Simple /
        // Grid_FixedTracks all diverged structurally (SSIM 0.80-0.90 on the
        // visual-test fixture). Box's default contentAlignment is TopStart,
        // matching CSS block flow (align-items is ignored in block layout).
        if (demotesEmptyContainer(displayConfig.type, component.children.isNullOrEmpty(),
                hasText = !component._text.isNullOrEmpty()) ||
            (component.children.isNullOrEmpty() && flexDecision != null &&
                engineDecision.kind == com.styleconverter.runtime.layout.ContainerKind.Flex)
        ) {
            // Wave 56 (L15 U5) — a flex row's OWN text is an anonymous flex item
            // (css-flexbox-1 §4), so align-items places it; WPT capture only.
            val textPlace = if (LocalWptCaptureMode.current)
                com.styleconverter.runtime.layout.flexbox.ChildlessFlexText
                    .crossPlace(component, component.properties) else null
            Box(modifier = modifier, contentAlignment = when (textPlace) {
                com.styleconverter.runtime.layout.flexbox.ChildlessFlexText.CrossPlace.CENTER -> Alignment.CenterStart
                com.styleconverter.runtime.layout.flexbox.ChildlessFlexText.CrossPlace.END -> Alignment.BottomStart
                null -> Alignment.TopStart
            }) {
                RenderContent(component, textColor, displayConfig)
            }
            return
        }
        // Wave 60: a flex container whose size the layout gives (FlexFlowLayout).
        if (com.styleconverter.runtime.layout.flexbox.FlexFlowContainer
                .render(component, modifier, displayConfig.columnGap, displayConfig.rowGap)) return
        if (flexDecision != null &&
            engineDecision.kind == com.styleconverter.runtime.layout.ContainerKind.Flex
        ) {
            // Re-use legacy gap extraction — gap isn't owned by the flex
            // sub-config yet (TODO phase7/step5 folds spacing into LayoutConfig).
            val rowGap = displayConfig.rowGap
            val columnGap = displayConfig.columnGap
            // Wave 25 CAL-RC2: fold both gaps into ALL FOUR arrangements
            // once, here. The wrapping branches below used to read
            // flexDecision.horizontalArrangement / .verticalArrangement —
            // the justify-content-ONLY mapping — so `column-gap` vanished
            // from every wrapping flex row and `row-gap` from every
            // wrapping flex column. Reading axes.* instead means no branch
            // can reach a gap-free main-axis arrangement any more (see
            // layout/flexbox/FlexAxes.kt for the byte-stability argument:
            // with 0dp gaps every field is the same object as before).
            val axes = com.styleconverter.runtime.layout.flexbox
                .FlexAxes.of(flexDecision, rowGap, columnGap)
            when (flexDecision.kind) {
                com.styleconverter.runtime.layout.flexbox.FlexContainerKind.Row -> {
                    // Wave 52 (lane L10, M2/M3) — the GATED nowrap line: a
                    // fixed-size line Row would squeeze (overflow with every
                    // shrink factor 0) or mis-advance (negative main-axis
                    // margin) goes through FlexNowrapLine; every other row
                    // falls through to the Row below unchanged.
                    if (RenderNowrapLine(component, modifier, rowAxis = true, gap = columnGap)) return
                    // Gap + justify-content COMPOSE, they don't compete:
                    // a distributing justify (space-between/around/evenly)
                    // owns the free space — the old `gap > 0 → spacedBy`
                    // override packed FC_SpaceBetween's children at the
                    // top because the fixture also declared `gap: 6px`
                    // (Android-web 0.920). mainAxisArrangement folds the
                    // gap into spacedBy(gap, <align>) only for the
                    // non-distributing keywords, mirroring the legacy
                    // toRowArrangement path. Hoisted so the intrinsic flex
                    // path inside RenderRowContent re-uses the same values.
                    // Wave 59 (L8 U2): auto margins take the free space first (§8.1).
                    val rowArrangement = com.styleconverter.runtime.layout.flexbox.FlexAutoMargins
                        .horizontal(axes.mainHorizontal, sortByOrder(component.children.orEmpty()))
                    // Wave 58 (L25 U3): an auto-height row measures its line for the items to fill.
                    val autoLine = androidx.compose.runtime.remember(component) { autoLineStretch(component) }
                    Row(
                        modifier = autoLine?.lineHeight(modifier) ?: modifier,
                        // Wave 57: out-of-flow children leave the line.
                        horizontalArrangement = com.styleconverter.runtime.layout.flexbox.OutOfFlowInLine
                            .horizontal(rowArrangement, linePlaces(component, rowAxis = true)),
                        verticalAlignment = flexDecision.verticalAlignment
                    ) {
                        RenderRowContent(
                            component, textColor,
                            mainArrangement = rowArrangement,
                            crossAlignment = flexDecision.verticalAlignment,
                            autoLine = autoLine
                        )
                    }
                    return
                }
                com.styleconverter.runtime.layout.flexbox.FlexContainerKind.Column -> {
                    // Wave 52 (lane L10): the Row branch's gated line, on
                    // the block axis (row-gap is the main-axis gap here).
                    if (RenderNowrapLine(component, modifier, rowAxis = false, gap = rowGap)) return
                    // Same gap/justify composition as the Row branch —
                    // hoisted for the intrinsic path too.
                    val columnArrangement = com.styleconverter.runtime.layout.flexbox.FlexAutoMargins
                        .vertical(axes.mainVertical, sortByOrder(component.children.orEmpty()))
                    Column(
                        modifier = modifier,
                        // Wave 57: out-of-flow children leave the line.
                        verticalArrangement = com.styleconverter.runtime.layout.flexbox.OutOfFlowInLine
                            .vertical(columnArrangement, linePlaces(component, rowAxis = false)),
                        horizontalAlignment = flexDecision.horizontalAlignment
                    ) {
                        RenderColumnContent(
                            component, textColor,
                            mainArrangement = columnArrangement,
                            crossAlignment = flexDecision.horizontalAlignment
                        )
                    }
                    return
                }
                com.styleconverter.runtime.layout.flexbox.FlexContainerKind.FlowRow -> {
                    // Wave 25 CAL-RC5: a wrapping row whose items must
                    // stretch to their LINE's cross size (css-flexbox-1
                    // §8.4 + §9.4 step 8) cannot be expressed with
                    // FlowRow — its lines never grow into a definite
                    // container height, which is why css-gaps
                    // flex-gap-decorations-001/002 (width-only children,
                    // auto height) captured EMPTY on Android. The plan is
                    // null whenever no item actually stretches or the
                    // container needs a RenderContent feature the wrap
                    // layout doesn't emit, so every other wrapping row
                    // keeps the frozen FlowRow path.
                    // Wave 47 (lane Z7) — §9.6 POSITIONING keywords
                    // (css-align-3 §5.1): a non-stretch align-content
                    // places the line BLOCK in the free cross space,
                    // which FlowRow cannot express any more than it can
                    // express line stretch. Such a container routes
                    // through FlexWrapRow even when NO item stretches
                    // (WPT flex-gap-decorations-047…049: fixed-size
                    // items, row gaps created purely by distribution).
                    // FLEX_START is left out — it packs exactly like
                    // FlowRow, so routing it would change layout
                    // implementation with zero visual need.
                    val crossDistribution = when (displayConfig.alignContent) {
                        AlignContent.FLEX_END ->
                            com.styleconverter.runtime.layout.flexbox.FlexWrapLines.CrossDistribution.END
                        AlignContent.CENTER ->
                            com.styleconverter.runtime.layout.flexbox.FlexWrapLines.CrossDistribution.CENTER
                        AlignContent.SPACE_BETWEEN ->
                            com.styleconverter.runtime.layout.flexbox.FlexWrapLines.CrossDistribution.SPACE_BETWEEN
                        AlignContent.SPACE_AROUND ->
                            com.styleconverter.runtime.layout.flexbox.FlexWrapLines.CrossDistribution.SPACE_AROUND
                        AlignContent.SPACE_EVENLY ->
                            com.styleconverter.runtime.layout.flexbox.FlexWrapLines.CrossDistribution.SPACE_EVENLY
                        // STRETCH (the normal/absent fold) and FLEX_START
                        // keep the wave-25 stretch-only routing.
                        else -> null
                    }
                    // Wave 48 (lane W7) — §9.4 step 8 moves LINE cross
                    // positions even when no ITEM stretches: a definite
                    // container cross size under `align-content: normal |
                    // stretch` grows the lines, which FlowRow never does
                    // (WPT flex-gap-decorations-046: Chromium's second and
                    // third rows sit at y 61.7/123.3 in the 180px box,
                    // Android packed them at 55/110 — the row rules land
                    // in the wrong gaps). The shared JVM-pinned gate keeps
                    // wrap-reverse on the frozen FlowRow path (no reverse
                    // ordering in FlexWrapRow — its named TODO).
                    val rowLineStretchRoute = com.styleconverter.runtime.layout.flexbox
                        .FlexWrapLines.routesForLineStretch(
                            plainWrap = displayConfig.flexWrap == FlexWrap.WRAP,
                            alignContentStretches =
                                displayConfig.alignContent == AlignContent.STRETCH,
                            // Row container ⇒ the cross axis is BLOCK, so
                            // the definite-cross signal is a px Height.
                            hasDefiniteCross =
                                hasDefiniteSize(component.properties, widthAxis = false)
                        )
                    val stretchPlan = wrapRowStretchPlan(
                        component, displayConfig,
                        // A positioning keyword needs the wrap layout for
                        // its LINES even when no ITEM stretches; the
                        // guard clauses inside still refuse containers
                        // the wrap layout cannot render. Wave 48: the
                        // line-stretch route needs the LINES too, for the
                        // same reason — its containers take the plan even
                        // when every placement is non-stretch.
                        requireStretch = crossDistribution == null && !rowLineStretchRoute
                    )
                    if (stretchPlan != null) {
                        com.styleconverter.runtime.layout.flexbox.FlexWrapRow(
                            modifier = modifier,
                            mainArrangement = axes.mainHorizontal,
                            mainGap = axes.columnGap,
                            crossGap = axes.rowGap,
                            cross = stretchPlan,
                            containerCross = flexDecision.verticalAlignment,
                            // Skeptic wave-25 fix: §9.4 step 8 (grow the
                            // lines into a definite container cross size)
                            // is an `align-content: normal | stretch`
                            // rule. extractDisplayConfig already folds
                            // `normal`/absent into STRETCH, so this reads
                            // false only for an EXPLICIT non-stretch
                            // keyword (flexbox-baseline-multi-line-horiz-
                            // 003/004 declare `align-content: center` with
                            // a 100px height and were being stretched).
                            alignContentStretches =
                                displayConfig.alignContent == AlignContent.STRETCH,
                            // Wave 47: the §9.6 line-block placement the
                            // keyword asks for (null = packed, as ever).
                            crossDistribution = crossDistribution
                        ) {
                            // One measurable per flex item, index-aligned
                            // with the plan — same 1:1 wrapper the
                            // intrinsic row path uses, and the same
                            // `order` sort the non-wrapping flex branches
                            // apply (css-flexbox-1 §5.4).
                            sortByOrder(component.children!!).forEach { child ->
                                Box(com.styleconverter.runtime.layout.position.StickyPage.order(child), propagateMinConstraints = true) {
                                    RenderComponent(child, Modifier)
                                }
                            }
                        }
                        return
                    }
                    FlowRow(
                        modifier = modifier,
                        // CAL-RC2: was flexDecision.horizontalArrangement —
                        // justify-only, so column-gap was dropped.
                        horizontalArrangement = axes.mainHorizontal,
                        verticalArrangement = axes.crossVertical
                    ) {
                        RenderContent(component, textColor, displayConfig)
                    }
                    return
                }
                com.styleconverter.runtime.layout.flexbox.FlexContainerKind.FlowColumn -> {
                    // Wave 48 (lane W7) — the column twin of the FlowRow
                    // branch above: `flex-flow: column wrap` finally gets
                    // real LINE geometry (css-flexbox-1 §9.4 step 8 line
                    // stretch + §9.6 line positioning on the INLINE
                    // axis). FlowColumn never runs step 8, so WPT
                    // flex-gap-decorations-045 (120px container, two
                    // 50px columns, column-gap 5, align-content stretch)
                    // packed its second column at x=55 where Chromium
                    // stretches the lines to 57.5px and places it at
                    // x=62.5 (Android-web 0.9232 at wave48-cal).
                    //
                    // ROUTING mirrors the row branch exactly: an explicit
                    // §9.6 positioning keyword, an item that stretches,
                    // or the shared line-stretch gate (plain wrap +
                    // stretching align-content + definite WIDTH — the
                    // cross axis of a column container is inline).
                    // wrap-reverse stays on FlowColumn below (no reverse
                    // ordering in FlexWrapColumn — its named TODO; both
                    // wave48-cal wrap-reverse column tests pass there).
                    val colCrossDistribution = when (displayConfig.alignContent) {
                        AlignContent.FLEX_END ->
                            com.styleconverter.runtime.layout.flexbox.FlexWrapLines.CrossDistribution.END
                        AlignContent.CENTER ->
                            com.styleconverter.runtime.layout.flexbox.FlexWrapLines.CrossDistribution.CENTER
                        AlignContent.SPACE_BETWEEN ->
                            com.styleconverter.runtime.layout.flexbox.FlexWrapLines.CrossDistribution.SPACE_BETWEEN
                        AlignContent.SPACE_AROUND ->
                            com.styleconverter.runtime.layout.flexbox.FlexWrapLines.CrossDistribution.SPACE_AROUND
                        AlignContent.SPACE_EVENLY ->
                            com.styleconverter.runtime.layout.flexbox.FlexWrapLines.CrossDistribution.SPACE_EVENLY
                        // STRETCH (the normal/absent fold) and FLEX_START
                        // keep the stretch-or-line-stretch routing arms.
                        else -> null
                    }
                    val colLineStretchRoute = com.styleconverter.runtime.layout.flexbox
                        .FlexWrapLines.routesForLineStretch(
                            plainWrap = displayConfig.flexWrap == FlexWrap.WRAP,
                            alignContentStretches =
                                displayConfig.alignContent == AlignContent.STRETCH,
                            // Column container ⇒ the cross axis is INLINE,
                            // so the definite-cross signal is a px Width.
                            hasDefiniteCross =
                                hasDefiniteSize(component.properties, widthAxis = true)
                        )
                    val colStretchPlan =
                        // Plain wrap only (wrap-reverse: frozen FlowColumn
                        // path), and only when the MAIN axis (block) is
                        // definite: with an indefinite height §9.3 has an
                        // unbounded budget, every item lands on ONE line,
                        // and the wrap layout degenerates to the plain
                        // column FlowColumn already renders — both
                        // wave48-cal single-line column-wrap cells
                        // (css-flexbox align-content-wrap-004, css-values
                        // calc-size-flex-008) PASS on that path today, so
                        // routing them would be all risk and no fix.
                        if (displayConfig.flexWrap == FlexWrap.WRAP &&
                            hasDefiniteSize(component.properties, widthAxis = false))
                            wrapColumnStretchPlan(
                                component, displayConfig,
                                requireStretch =
                                    colCrossDistribution == null && !colLineStretchRoute
                            )
                        else null
                    if (colStretchPlan != null) {
                        com.styleconverter.runtime.layout.flexbox.FlexWrapColumn(
                            modifier = modifier,
                            mainArrangement = axes.mainVertical,
                            // Item gap of a column container = row-gap;
                            // line gap = column-gap (css-align-3 §8).
                            mainGap = axes.rowGap,
                            crossGap = axes.columnGap,
                            cross = colStretchPlan,
                            containerCross = flexDecision.horizontalAlignment,
                            // §9.4 step 8 fires only under normal/stretch
                            // (extractDisplayConfig folds normal/absent
                            // into STRETCH) — same gate as the row twin.
                            alignContentStretches =
                                displayConfig.alignContent == AlignContent.STRETCH,
                            crossDistribution = colCrossDistribution,
                            // Wave 58 (L30 U4): the raw keyword; displayConfig folds it to COLUMN.
                            reverse = com.styleconverter.runtime.layout.flexbox.FlexWrapLines
                                .isColumnReverse(component.properties)
                        ) {
                            // One measurable per flex item, index-aligned
                            // with the plan — identical child emission to
                            // the FlexWrapRow branch (the gap-decoration
                            // probes ride each child's own id-keyed
                            // modifier inside RenderComponent, so the
                            // painter keeps working here).
                            sortByOrder(component.children!!).forEach { child ->
                                Box(com.styleconverter.runtime.layout.position.StickyPage.order(child), propagateMinConstraints = true) {
                                    RenderComponent(child, Modifier)
                                }
                            }
                        }
                        return
                    }
                    // Pre-wave-48 rationale for keeping FlowColumn when no
                    // routing arm fires: its cross axis is INLINE, and the
                    // web reference gives every unsized child `width:
                    // fit-content` (apps/web-harness ComponentRenderer.tsx)
                    // — a definite cross size, so §8.3 stretch degrades to
                    // flex-start there too. That is the same rationale
                    // columnCrossPlacements already carries for the
                    // non-wrapping column path.
                    FlowColumn(
                        modifier = modifier,
                        // CAL-RC2: was flexDecision.verticalArrangement —
                        // justify-only, so row-gap was dropped.
                        verticalArrangement = axes.mainVertical,
                        horizontalArrangement = axes.crossHorizontal
                    ) {
                        RenderContent(component, textColor, displayConfig)
                    }
                    return
                }
                // Box / None already handled above (None) or fall through to
                // the legacy switch below (Box).
                else -> Unit
            }
        }
        when (displayConfig.type) {
            DisplayType.NONE -> {
                // Don't render anything
            }
            DisplayType.FLEX_ROW -> {
                // Check for overflow scroll
                val overflowConfig = OverflowExtractor.extractOverflowConfig(
                    component.properties.map { it.type to it.data }
                )

                if (displayConfig.flexWrap == FlexWrap.WRAP || displayConfig.flexWrap == FlexWrap.WRAP_REVERSE) {
                    // Use FlowRow for wrapping flex layouts
                    FlowRow(
                        modifier = modifier,
                        horizontalArrangement = displayConfig.toRowArrangement(),
                        verticalArrangement = Arrangement.spacedBy(displayConfig.rowGap)
                    ) {
                        RenderContent(component, textColor, displayConfig)
                    }
                } else {
                    // Apply horizontal scroll if overflow-x is scroll
                    val rowModifier = if (overflowConfig.isScrollableX) {
                        modifier.horizontalScroll(rememberScrollState())
                    } else {
                        modifier
                    }
                    // Hoisted so the intrinsic flex path shares the exact
                    // arrangement/alignment the Row itself uses.
                    val legacyRowArrangement = com.styleconverter.runtime.layout.flexbox.FlexAutoMargins
                        .horizontal(displayConfig.toRowArrangement(), sortByOrder(component.children.orEmpty()))
                    val legacyRowAlignment = displayConfig.alignItems.toRowAlignment()
                    Row(
                        modifier = rowModifier,
                        horizontalArrangement = com.styleconverter.runtime.layout.flexbox.OutOfFlowInLine
                            .horizontal(legacyRowArrangement, linePlaces(component, rowAxis = true)),
                        verticalAlignment = legacyRowAlignment
                    ) {
                        RenderRowContent(
                            component, textColor,
                            mainArrangement = legacyRowArrangement,
                            crossAlignment = legacyRowAlignment
                        )
                    }
                }
            }
            DisplayType.FLEX_COLUMN -> {
                // Check for overflow scroll
                val overflowConfig = OverflowExtractor.extractOverflowConfig(
                    component.properties.map { it.type to it.data }
                )

                if (displayConfig.flexWrap == FlexWrap.WRAP || displayConfig.flexWrap == FlexWrap.WRAP_REVERSE) {
                    // Use FlowColumn for wrapping flex layouts
                    FlowColumn(
                        modifier = modifier,
                        verticalArrangement = displayConfig.toColumnArrangement(),
                        horizontalArrangement = Arrangement.spacedBy(displayConfig.columnGap)
                    ) {
                        RenderContent(component, textColor, displayConfig)
                    }
                } else {
                    // Apply vertical scroll if overflow-y is scroll
                    val columnModifier = if (overflowConfig.isScrollableY) {
                        modifier.verticalScroll(rememberScrollState())
                    } else {
                        modifier
                    }
                    // Hoisted for the intrinsic flex path, as in the Row twin.
                    val legacyColumnArrangement = com.styleconverter.runtime.layout.flexbox.FlexAutoMargins
                        .vertical(displayConfig.toColumnArrangement(), sortByOrder(component.children.orEmpty()))
                    val legacyColumnAlignment = displayConfig.alignItems.toColumnAlignment()
                    Column(
                        modifier = columnModifier,
                        verticalArrangement = com.styleconverter.runtime.layout.flexbox.OutOfFlowInLine
                            .vertical(legacyColumnArrangement, linePlaces(component, rowAxis = false)),
                        horizontalAlignment = legacyColumnAlignment
                    ) {
                        RenderColumnContent(
                            component, textColor,
                            mainArrangement = legacyColumnArrangement,
                            crossAlignment = legacyColumnAlignment
                        )
                    }
                }
            }
            DisplayType.GRID -> {
                // Grid is rendered by GridRenderer, not by the modifier
                // chain. (Retro sweep P2a: this line used to credit
                // `GridApplier`, a 580-line demo object — LazyGridContainer /
                // SimpleGrid / GridItem — that nothing ever called; it is
                // deleted. GridRenderer + GridLayoutApplier are the real
                // css-grid-1 path.)
                GridRenderer.RenderGrid(
                    component = component,
                    modifier = modifier,
                    displayConfig = displayConfig,
                    textColor = textColor
                )
            }
            DisplayType.TABLE -> {
                // Table layout
                val tableConfig = TableExtractor.extractTableConfig(
                    component.properties.map { it.type to it.data },
                    // Wave-38 lane N2 — the UA `border-spacing` lane wave 34
                    // built and recorded as deferred ("threading
                    // `component._tag` there is what turns the UA lane on for
                    // Android", TableExtractor.extractTableConfig's kdoc):
                    // CSS 2.1 §17.6.1's HTML UA default of 2px is keyed on
                    // the `<table>` ELEMENT, and meta.sourceTag is its only
                    // sighting. Capture-gated with the rest of the tag
                    // channel — outside WPT capture the argument stays null,
                    // which is the pre-wave-34 result byte-for-byte.
                    sourceTag = if (LocalWptCaptureMode.current) component._tag else null
                )
                // Wave 57 (L11 U6) — HTML §4.9.11: a table with spans goes on real
                // tracks; the rows below place each cell after the last one.
                val spans = if (LocalWptCaptureMode.current)
                    com.styleconverter.runtime.table.TableSpanGrid.of(component, LocalInheritedProperties.current) else null
                if (spans != null) {
                    // The skipped table level owes its cells this flag (see RenderTableContent).
                    val hoist = com.styleconverter.runtime.layout.position.CanvasRootHoist
                    val positioned = hoist.LocalHasPositionedAncestor.current ||
                        com.styleconverter.runtime.table.TableBoxTree.establishesContainingBlock(component)
                    // Wave 63 — its sticky cells, rows and groups; null in every other table.
                    val sticky = com.styleconverter.runtime.table.StickyTracks.of(spans,
                        fromRight = com.styleconverter.runtime.layout.KnownFloatContext.keyword(component, "Direction") == "RTL")
                    com.styleconverter.runtime.table.TableSpanLayout.Content(
                        spans,
                        tableConfig.usedSpacing
                            ?: com.styleconverter.runtime.table.TableSeparatedTracks.Spacing.ZERO,
                        modifier,
                        layers = sticky?.cells?.layers ?: com.styleconverter.runtime.table.TableCellLayers.order(spans),
                        sticky = sticky,
                    ) { cell ->
                        CompositionLocalProvider(hoist.LocalHasPositionedAncestor provides positioned) {
                            RenderComponent(cell)
                        }
                    }
                    return
                }
                // Wave 54 (lane L2, TB-android) — the chrome of the table box
                // (table/TableCellHug.kt): TableBodyForest's synthetic
                // ANONYMOUS table paints no demo cell stroke (CSS 2.1
                // §17.2.1, §17.6.1) and sizes its cells at max-content
                // (§17.5.2.2).
                // Wave 57 (lane L11, U1) — no table in WPT capture paints it:
                // no CSS rule asks for the stroke, whichever way the box
                // became a table. Outside capture the demo default stays.
                val chrome = com.styleconverter.runtime.table.TableCellHug.chrome(
                    component, fabricatedDefault = !LocalWptCaptureMode.current)
                // Wave 57 (L6 U4) — a vertical table: rows side by side, cells
                // down (table/VerticalTableFlow.kt). Capture-gated.
                val verticalSides = if (LocalWptCaptureMode.current)
                    com.styleconverter.runtime.typography.text.VerticalFlowSides.of(component.properties)
                else null
                if (verticalSides != null) {
                    // Shared equal borders overlap, as in the horizontal call below.
                    val overlap = com.styleconverter.runtime.table.CollapsedTableGeometry.overlapPx(component).dp
                    com.styleconverter.runtime.table.VerticalTableFlow.Table(
                        component, verticalSides,
                        inlineSpacing = tableConfig.effectiveSpacingHorizontal - overlap,
                        blockSpacing = tableConfig.effectiveSpacingVertical - overlap,
                        modifier = modifier)
                    return
                }
                TableApplier.Table(
                    config = tableConfig,
                    // Wave-38 finish pass — a captured table carries REAL cell
                    // styling on the wire, so the applier's demo default cell
                    // border would be pure fabricated ink over it. See
                    // TableApplier.LocalTableFabricatedCellBorder for the five
                    // Android captures this first recovered.
                    fabricatedCellBorder = chrome.stroke,
                    // Wave 39 (lane A6) — CSS 2.1 §17.5.2 auto table width.
                    // RenderComponent's `isShrinkToFitTable` already keeps
                    // this box out of the composed-WPT block-fill channel;
                    // the applier's own `TableRow.fillMaxWidth` then put the
                    // fill straight back, so the table still stretched to the
                    // canvas (see TableApplier.Table's banner for the six
                    // measured css-tables captures). Same predicate, same
                    // composed-capture gate as `blockFlowWidth`, so the width
                    // decision cannot disagree with itself across the two
                    // files — and every non-composed path (the 327-pair dark
                    // stage, the per-component inbox path) keeps `false`.
                    shrinkToFit = com.styleconverter.runtime.table.TableBoxTree
                        .enforcesAutoTableWidth(
                            role = com.styleconverter.runtime.table.TableBoxTree.roleOf(
                                component,
                                useUaTagDefaults = LocalWptCaptureMode.current
                            ),
                            composedCapture = LocalWptComposedMode.current
                        ),
                    // Wave 54 (lane L2) — §17.5.2.2: the anonymous table's
                    // columns take their max-content widths (TableCellHug).
                    cellsHugContent = chrome.hug,
                    // Wave 56 (L14 U2) — §17.6.2: cells that all have the same
                    // border share it. Capture-gated like every table rule here.
                    collapsedOverlap = if (LocalWptCaptureMode.current)
                        com.styleconverter.runtime.table.CollapsedTableGeometry.overlapPx(component).dp
                    else 0.dp,
                    modifier = modifier
                ) {
                    RenderTableContent(component, textColor)
                }
            }
            DisplayType.MULTI_COLUMN -> {
                // Multi-column layout
                val columnConfig = MultiColumnExtractor.extractMultiColumnConfig(
                    component.properties.map { it.type to it.data }
                )
                // ── Wave-35 lane B3: css-multicol-1 §6.1 DESCENDANT spanner
                // promotion (columns/MulticolDescendantSpanner.kt). A
                // `column-span: all` element one level down was classified as
                // an ordinary column item, and its ink-free wrapper carries
                // the browser's POST-hoist used height of 0 — which Compose's
                // Modifier.height(0.dp) propagates as a hard 0 max-height onto
                // the spanner, collapsing it (ancestor-toggle-spanner-001
                // captured pure RED where every other platform is GREEN).
                // The rewrite lifts the descendant's own ColumnSpan onto the
                // wrapper and drops the clamping sizing declarations; the
                // wrapper STAYS in the tree, so the positioned-ancestor
                // channel CanvasRootHoist mirrors is untouched. IDENTITY for
                // every other container, so the frozen corpus is byte-stable.
                // Resolved ONCE per instance (same remember{} discipline as
                // ContentsUnboxing at RenderComponent's entry) so both the
                // role classification and the content pass see one tree, and
                // capture-gated like the wave-21 hook it feeds: the dark-stage
                // 327-pair corpus never sets LocalWptCaptureMode, so its
                // multicol containers take the identity branch provably.
                val multicolCapture = LocalWptCaptureMode.current
                // Wave 57 (L7): what the columns compose, and what of it overflows.
                val multicolContent = androidx.compose.runtime.remember(component, multicolCapture) {
                    com.styleconverter.runtime.columns.MulticolCaptureContent.of(component, multicolCapture)
                }
                val multicolComponent = multicolContent.component
                // Wave 58 (L3 U3): cut by an outer column edge, the columns come in
                // rows; and this container tells the ones inside where it cuts them.
                val nestedRows = com.styleconverter.runtime.columns.MulticolNestedRows
                // Wave 60, round 3: text and boxes that run down the columns (MulticolLinesDown).
                val composedColumns = LocalWptComposedMode.current && !com.styleconverter.runtime.layout.KnownWidth.InColumns.current
                val linesDown = androidx.compose.runtime.remember(multicolComponent, composedColumns) {
                    if (composedColumns && multicolContent.overflowing.isEmpty()) com.styleconverter.runtime.columns.MulticolLinesDown.flow(multicolComponent) else null }
                CompositionLocalProvider(
                    nestedRows.LocalInput provides
                        nestedRows.inputFor(multicolComponent, nestedRows.LocalCuts.current[component.id]),
                    nestedRows.LocalCuts provides nestedRows.cutsOf(multicolComponent),
                    com.styleconverter.runtime.layout.KnownWidth.InColumns provides (com.styleconverter.runtime.layout.KnownWidth.InColumns.current ||
                        linesDown == null && !com.styleconverter.runtime.columns.MulticolWholeBoxes.holds(multicolComponent.children.orEmpty())),
                ) {
                MultiColumnApplier.MultiColumnLayout(
                    config = com.styleconverter.runtime.columns.MulticolCaptureContent
                        .withNormalGap(columnConfig, component, multicolCapture)
                        // Wave 60 (U12): boxes that may not be cut fill the columns in order.
                        .copy(linesDown = linesDown, wholeBoxes = LocalWptComposedMode.current &&
                            com.styleconverter.runtime.columns.MulticolWholeBoxes.holds(multicolComponent.children.orEmpty())),
                    modifier = modifier,
                    // Wave-21 lane MULTICOL wiring hook (the only renderer
                    // change): per-child spanner/abspos/flow roles plus the
                    // declared-block-size flag, in RenderContent's measurable
                    // order (leading _text first). Null for child-less
                    // containers; the applier gates the plan behind
                    // LocalWptCaptureMode itself.
                    childSpecs = multicolContent.childSpecs
                ) {
                    // Wave-47 lane Z2: a VERTICAL multicol container's
                    // content flows into VERTICALLY-stacked column boxes
                    // (VerticalMulticolMeasure) — a modeled vertical flow,
                    // so its children unlock the inline-axis fill /
                    // width-fill suppression (LocalVerticalFlowScope).
                    // Capture-gated like the pass itself; every horizontal
                    // container provides the inherited value untouched.
                    if (columnConfig.verticalWritingMode && multicolCapture) {
                        CompositionLocalProvider(LocalVerticalFlowScope provides true) {
                            RenderContent(multicolComponent, textColor, displayConfig)
                        }
                    } else if (multicolContent.overflowing.isNotEmpty()) {
                        CompositionLocalProvider(
                            com.styleconverter.runtime.columns.LocalMulticolOverflowingBoxes provides
                                multicolContent.overflowing
                        ) { RenderContent(multicolComponent, textColor, displayConfig) }
                    } else {
                        RenderContent(multicolComponent, textColor, displayConfig)
                    }
                }
                }
            }
            DisplayType.INLINE -> {
                // Wave 58 (L9 U7) — an inline-block's children are block flow
                // with margins (`<ul>` 1em in css-cascade/scope-pseudo-element):
                // when a plan has some to give, it is the block branch's Column.
                // Its edges are closed, so there is no hoist band.
                val inlineBlockPlan = if (LocalWptCaptureMode.current && isInlineBlock(component))
                    blockCollapsePlanFor(component, uaBlockMargins = true,
                        com.styleconverter.runtime.spacing.UaBlockEdgeContext.above(component,
                            com.styleconverter.runtime.spacing.UaBlockEdgeContext.LocalListDepth.current)).plan
                    else null
                if (inlineBlockPlan != null) {
                    Column(modifier = modifier) {
                        CompositionLocalProvider(LocalBlockCollapsePlan provides inlineBlockPlan) {
                            RenderContent(component, textColor, displayConfig)
                        }
                    }
                } else if (LocalWptComposedMode.current && com.styleconverter.runtime.layout.InlineBlockFlow.stacks(component)) {
                    Column(modifier = modifier) { RenderContent(component, textColor, displayConfig) }
                } else Row(
                    modifier = modifier,
                    horizontalArrangement = displayConfig.toRowArrangement()
                ) {
                    RenderContent(component, textColor, displayConfig)
                }
            }
            else -> {
                // CSS block flow stacks children VERTICALLY. Compose Box
                // overlays its children at contentAlignment instead, which
                // superimposed every sibling of a block parent on top of
                // each other — the inheritance-typography IT_* cards drew
                // both `_text` children in the SAME 30px band (garbled
                // double-struck glyphs, card 50px tall vs web's 80px,
                // SSIM 0.784). Use a Column (no spacing — block boxes butt
                // together margin-collapse aside) when real children exist;
                // keep the Box for leaf/placeholder rendering where
                // contentAlignment still matters.
                // Wave 58 (L5 U1) — a vertical line made of words and
                // inline blocks, wrapped at the available inline size.
                val boxLine =
                    if (LocalWptCaptureMode.current) VerticalBoxLine.rewrite(component) else null
                if (boxLine != null) {
                    VerticalBoxLineLayout(
                        VerticalBoxLine.plan(boxLine).orEmpty(),
                        rightToLeft = VerticalBoxLine.startsAtRight(component),
                        ownLimitPx = VerticalLineLimit.contentLimitPx(component.properties),
                        // In a wider box the first line of `vertical-rl` is at the right.
                        modifier = modifier.then(VerticalBoxLine.edge(component)),
                    ) {
                        RenderContent(boxLine, textColor, displayConfig)
                    }
                    return
                }
                // Wave 58 (L5 U7) — text beside block children of a vertical box.
                val textFlow =
                    if (LocalWptCaptureMode.current) VerticalTextAmongBlocks.of(component) else null
                if (textFlow != null) {
                    VerticalBlockFlowLayout(textFlow.blockRtl, modifier, textFlow.fromBottom) {
                        CompositionLocalProvider(LocalVerticalFlowScope provides true) {
                            RenderContent(textFlow.component, textColor, displayConfig)
                        }
                    }
                    return
                }
                if (!component.children.isNullOrEmpty()) {
                    // Wave 57 (L6 U2) — a check box / radio and its label on
                    // one vertical line (VerticalInlineLine owns the shape).
                    val controlLine =
                        if (LocalWptCaptureMode.current) VerticalInlineLine.of(component) else null
                    if (controlLine != null) {
                        VerticalInlineLineLayout(controlLine, modifier) {
                            RenderContent(component, textColor, displayConfig)
                        }
                        return
                    }
                    // ── Wave-47 lane Z2: the VERTICAL block-flow seam ───
                    // css-writing-modes-4 §6: under vertical-rl/-lr the
                    // block-flow direction is HORIZONTAL, so this
                    // container's block-level children stack side-by-side
                    // (right→left for vertical-rl) via
                    // VerticalBlockFlowLayout instead of the Column below.
                    // Gates, each load-bearing:
                    //  * WPT capture only — every wave-19+ block-layout
                    //    emulation's dark-stage protection precedent; the
                    //    327 corpus keeps the Column byte-identically.
                    //  * the container's USED writing mode is vertical
                    //    (WritingMode inherits and `component` here is the
                    //    merged view, so an ancestor's declaration counts).
                    //  * NO inline-level child: inline-LEVEL boxes flow
                    //    along the INLINE axis — vertical, i.e. exactly the
                    //    Column this branch replaces — so a container of
                    //    inline-blocks must keep it (css-position
                    //    position-absolute-center-002's green box: two
                    //    inline-block spans stacking vertically IS the
                    //    reference render).
                    //  * no leading `_text` (a text run's vertical flow is
                    //    the VerticalTextFlowLayout lane's, not this one's).
                    // §8.3.1 margin COLLAPSE along the horizontal block
                    // axis is NOT modeled inside the seam — logged once
                    // honestly; the css-break wall's containers carry
                    // single-sided block margins where the pairwise sum is
                    // exact.
                    val verticalBlockWm = try {
                        com.styleconverter.runtime.typography.text.TextExtractor
                            .extractWritingModeConfig(
                                component.properties.map { it.type to it.data })
                    } catch (e: Exception) {
                        null
                    }
                    val childIsInlineLevel = component.children.orEmpty().any { child ->
                        // The B2 normalization: the wire's Display keyword,
                        // underscored, against the shared inline-level set.
                        val d = child.properties.firstOrNull { it.type == "Display" }
                            ?.let { ValueExtractors.extractKeyword(it.data) }
                            ?.uppercase()?.replace('-', '_')
                        d != null && d in INLINE_LEVEL_DISPLAY_KEYWORDS
                    }
                    // The IN-FLOW children — the boxes the seam would
                    // actually re-stack (out-of-flow boxes take no slot,
                    // css-position-3 §2.1; an abspos-only container keeps
                    // the frozen Column, whose static-position machinery
                    // already models vertical modes — the grid
                    // abspos-staticpos-vertWM family passes on it today).
                    val seamInFlowChildren = component.children.orEmpty().filter { child ->
                        extractPositionType(child.properties)
                            .let { it != PositionType.ABSOLUTE && it != PositionType.FIXED }
                    }
                    // ORTHOGONAL child guard: a child declaring its own
                    // writing-mode sits at a flow boundary whose §7.3
                    // orthogonal sizing this seam does not model — and the
                    // frozen Column passes those tests today
                    // (css-contain contain-body-w-m, float-in-htb-in-vrl).
                    val anyOrthogonalChild = seamInFlowChildren.any { child ->
                        child.properties.any { it.type == "WritingMode" }
                    }
                    // BAKED-LAYOUT guard: post-load-extracted wires carry
                    // the browser's used physical layout on every box —
                    // that layout already encodes vertical flow AND
                    // fragmentation, and the frozen Column render of it
                    // passes today (the anchor-position-multicol family);
                    // re-stacking would break passing cells (the same
                    // protection as ChildSpec.bakedPhysicalSize).
                    // Wave 52 (lane L3, F1): read through the ONE shared
                    // BakedLayoutSignature predicate (Width ∧ Height ∧
                    // BoxSizing ∧ (PaddingTop ∨ BorderTopStyle)) — the
                    // two-property "Width ∧ Height" heuristic it replaces
                    // also matched an authored `.square{width:50px;
                    // height:50px}` and froze the Column on
                    // flexbox_align-items-stretch-writing-modes (the flex
                    // items' squares stacked vertically, ios f 0.999).
                    // Census F1 (this seam reads the USED writing mode):
                    // all 23 baked containers (9 docs) read true.
                    val anyBakedChild = seamInFlowChildren.any { child ->
                        BakedLayoutSignature.bakedPhysicalBox(child.properties)
                    }
                    // TEXT-ONLY-LEAVES guard (wave-47 skeptic S3 D1): a
                    // container whose EVERY in-flow child is a text-only
                    // leaf with no Display wire is an anonymous inline
                    // formatting context (the select-appearance option
                    // list: 5 bare text children) — its children flow on
                    // the INLINE axis, which under vertical modes is the
                    // vertical axis the frozen Column already models; the
                    // seam would re-stack them horizontally and break the
                    // 4 passing select-appearance-none-vertical cells.
                    // Wave 56: list items are block-level, so they are not in it.
                    val allTextOnlyLeaves = seamInFlowChildren.isNotEmpty() &&
                        seamInFlowChildren.all(VerticalInlineLeaf::isInline)
                    if (LocalWptCaptureMode.current &&
                        verticalBlockWm?.isVertical == true &&
                        seamInFlowChildren.isNotEmpty() &&
                        !childIsInlineLevel &&
                        !anyOrthogonalChild &&
                        !anyBakedChild &&
                        !allTextOnlyLeaves &&
                        component._text.isNullOrEmpty()
                    ) {
                        // No-silent-fallthrough: the seam owns this
                        // container, and its one modeled gap is named.
                        logCollapseFallbackOnce(
                            "vertical block flow: horizontal-axis §8.3.1 margin collapse not modeled (single-sided margins render exactly)",
                            component.id)
                        VerticalBlockFlowLayout(
                            // vertical-rl / sideways-rl walk right→left
                            // (css-writing-modes-4 §6.4).
                            blockRtl = verticalBlockWm.writingMode ==
                                com.styleconverter.runtime.typography.text.WritingModeValue.VERTICAL_RL ||
                                verticalBlockWm.writingMode ==
                                com.styleconverter.runtime.typography.text.WritingModeValue.SIDEWAYS_RL,
                            modifier = modifier
                        ) {
                            // The children ARE in a modeled vertical flow:
                            // unlock the inline-axis fill / width-fill
                            // suppression for them (LocalVerticalFlowScope's
                            // blast-radius doc).
                            CompositionLocalProvider(LocalVerticalFlowScope provides true) {
                                RenderContent(component, textColor, displayConfig)
                            }
                        }
                        return
                    }
                    // ── end Wave-47 lane Z2 seam ────────────────────────
                    // CSS2 §8.3.1 margin collapse for the block child loop:
                    // build the container's collapse plan (max() rule between
                    // siblings, edge margins hoisted through a padding-0 /
                    // border-0 parent). Gated to true BLOCK containers — the
                    // else-branch can also catch residual display values, and
                    // §8.3.1 only applies to block flow.
                    // Lane UAM (BD-RC3): in WPT capture the plan ALSO folds
                    // each child's UA default block margins (the browser-ref
                    // renders with its UA sheet intact — a `<p>` child keeps
                    // its 1em). LocalWptCaptureMode is false on every
                    // property-fixture path, so the 327 dark-stage baselines
                    // take the identity branch and stay byte-identical.
                    // Lane W5 (wave 42) — CSS 2.2 §9.5.2 float clearance.
                    // Resolve a scope plan at composed roots / BFC roots
                    // (FloatClearance.resolve's attach gate), or inherit the
                    // ancestor's when this container sits inside an active
                    // scope. Capture-gated like every wave-19+ float path,
                    // so the dark-stage 327 corpus takes the null branch.
                    val inheritedClearance =
                        com.styleconverter.runtime.layout.LocalFloatClearancePlan.current
                    val clearancePlan =
                        if (inheritedClearance != null &&
                            inheritedClearance.scopeIds.contains(component.id)
                        ) inheritedClearance
                        else if (LocalWptCaptureMode.current &&
                            displayConfig.type == DisplayType.BLOCK
                        ) com.styleconverter.runtime.layout.FloatClearance.resolve(component)
                        else null
                    val collapse =
                        // A clearance-covered container SUPPRESSES its §8.3.1
                        // collapse plan: the clearance plan already owns every
                        // absorbed/overridden margin in its scope, and both
                        // emulations moving the same margins would double the
                        // spacing (FloatClearance.kt's suppression contract).
                        if (clearancePlan?.scopeIds?.contains(component.id) == true)
                            CollapsePlanResult(null, null)
                        else if (displayConfig.type == DisplayType.BLOCK)
                            blockCollapsePlanFor(
                                component, LocalWptCaptureMode.current,
                                // Wave 57 (L9 U5): a list inside a list has no UA margins.
                                com.styleconverter.runtime.spacing.UaBlockEdgeContext.above(
                                    component,
                                    com.styleconverter.runtime.spacing.UaBlockEdgeContext.LocalListDepth.current),
                                // Wave 63: this box's own; its content gets that of its children.
                                isItem = com.styleconverter.runtime.layout.position.AbsoluteLayer.LocalItems.current.isItem,
                            )
                        else CollapsePlanResult(null, null)
                    // No-silent-fallthrough: an in-scope-looking container we
                    // skipped for an unemulated value flavor logs once.
                    collapse.fallbackReason?.let { logCollapseFallbackOnce(it, component.id) }
                    val plan = collapse.plan
                    if (plan != null) {
                        // Wave 26 (lane RES residual 3a): a composed ROOT's
                        // band is owned by the harness's root-stack gap fold
                        // (it folds `composedRootHoistBand` into the same
                        // §8.3.1 max() as the root's own margin), so emitting
                        // it here too would ADD where the browser takes ONE
                        // max. The channel names the exact root's id, and the
                        // extractor's ids are hierarchical, so a nested
                        // container never matches and keeps its band
                        // byte-identically without any reset plumbing.
                        val suppressBand = com.styleconverter.runtime.spacing
                            .EmptyBlockMargins.LocalTaken.current?.ownsBands == true ||
                            com.styleconverter.runtime.spacing.BlockMarginCollapse.suppressesHoistBand(
                                com.styleconverter.runtime.spacing.BlockMarginCollapse
                                    .LocalHoistBandSuppressedFor.current,
                                component.id,
                            )
                        // Hoisted edge margins become TRANSPARENT spacing
                        // OUTSIDE the whole style chain (`modifier` carries
                        // the parent's own margin → size → bg): chaining the
                        // padding first means the background modifier inside
                        // paints only below/above it — the browser's
                        // collapse-through geometry where the escaped margin
                        // sits outside the parent's border box.
                        Column(
                            modifier = Modifier
                                .padding(
                                    top = if (suppressBand) 0.dp else plan.hoistTopPx.dp,
                                    bottom = if (suppressBand) 0.dp else plan.hoistBottomPx.dp,
                                )
                                .then(modifier)
                        ) {
                            // Publish the per-child applied margins for
                            // RenderContent's index-aligned child loop. No
                            // suppression reset is needed here — the channel
                            // is identity-keyed (see suppressesHoistBand).
                            CompositionLocalProvider(LocalBlockCollapsePlan provides plan) {
                                RenderContent(component, textColor, displayConfig)
                            }
                        }
                    } else {
                        // No plan (margin-less children, or fallback): the
                        // pre-collapse path, byte-identical to the frozen
                        // baseline.
                        Column(modifier = modifier) {
                            // Lane W5: publish the §9.5.2 scope plan for the
                            // block child loops below. A clearance-covered
                            // container always lands in THIS branch (its
                            // collapse plan is suppressed above), and the
                            // plan is id-keyed so it is inert outside its
                            // scope; null keeps the frozen composition shape.
                            if (clearancePlan != null) {
                                CompositionLocalProvider(
                                    com.styleconverter.runtime.layout
                                        .LocalFloatClearancePlan provides clearancePlan
                                ) {
                                    RenderContent(component, textColor, displayConfig)
                                }
                            } else {
                                RenderContent(component, textColor, displayConfig)
                            }
                        }
                    }
                } else {
                    // Wave 51 (BACKLOG 9(g), retro A11#8): this is the block-flow
                    // fallback for a non-flex, non-grid, non-BLOCK display type
                    // with in-flow content. CSS block flow places that content
                    // at the top-left of the content box, and `align-items`
                    // has NO effect here — css-align-3 ("Self-Alignment")
                    // makes it the default `align-self` of flex/grid ITEMS,
                    // and a block container's children are not items. Web and
                    // iOS ignore it on this path; Compose alone used to map it
                    // through `toBoxAlignment()` (now deleted, sole caller), so
                    // `align-items: end` put a block's content bottom-RIGHT
                    // (layout.combos Layout_C01_AlignContent, three-way-odd
                    // 0.90) and `center` centred it (Layout_TextBlock,
                    // Android-odd 0.89). TopStart is also what the flex/grid
                    // empty-container demotion above already relies on ("Box's
                    // default contentAlignment is TopStart"). Pinned by
                    // BlockBoxAlignItemsTest (source scan; JVM-only module).
                    Box(
                        modifier = modifier,
                        contentAlignment = Alignment.TopStart
                    ) {
                        RenderContent(component, textColor, displayConfig)
                    }
                }
            }
        }
    }

    /**
     * Render table content - rows and cells.
     *
     * ## Wave 32 (lane P) — two corrections, both of which were DROPPING boxes
     *
     * **(1) Row groups are spliced (css-tables-3 §2.1).** HTML parsing
     * inserts an implied `<tbody>`, so the extracted wire is
     * table → TABLE_ROW_GROUP → TABLE_ROW → TABLE_CELL. The pre-wave-32
     * loop read the tbody as a row and the tr as a cell, putting every real
     * `<td>` one level below the code that looks for it.
     * [TableBoxTree.rowsOf] returns `children` UNCHANGED when no group is
     * present, so every table that already hands rows directly (the shape
     * most extracted fixtures carry, e.g. css-tables/absolute-tables-016)
     * is byte-identical to the frozen baseline.
     *
     * **(2) The positioned-ancestor mirror is restored.** This function
     * renders GRANDCHILDREN — `RenderComponent(cellComponent)` — so the
     * intermediate row/cell component's own `RenderComponent` never runs,
     * and neither does the `LocalHasPositionedAncestor` provider it would
     * have installed. `CanvasRootHoist` requires the composition side and
     * the pure walk (`collectCanvasHoisted`, which reads the REAL IR tree)
     * to answer that question identically — its kdoc: "the two MUST mirror
     * each other or a component gets dropped from flow but never overlaid."
     * On css-tables/abspos-container-change-dynamic-001 they disagreed
     * about the `position: relative` `<td>`: the composition side saw no
     * positioned ancestor and hoisted the lime abspos away, while the walk
     * saw one and gave it no overlay slot. Result: Android's capture held
     * 160 non-white pixels (the "A"/"B" glyphs) against the reference's
     * 10 070. Publishing the flag for each synthesized level puts both
     * sides back on the same answer.
     */
    @Composable
    private fun RenderTableContent(component: IRComponent, textColor: Color?) {
        // The table's own row list, with any row group spliced away.
        //
        // Wave-38 lane N2 — the splice reads the HTML UA tag channel under
        // the SAME capture gate the display fold uses: a source-written
        // `<tbody>`/`<thead>`/`<tfoot>` carries no `display` on the wire, so
        // without the UA channel wave 32's splice never fired for real
        // markup and its `<td>`s sat one level below this loop. The same
        // gate drops UA-only `<col>`/`<colgroup>` boxes, which css-tables-3
        // §2.1 says generate no boxes at all.
        //
        // THIS LOOP IS A REWRITE, NOT A DECORATION: children become rows,
        // grandchildren become cells, the row level is never rendered as a
        // component, and a childless row degrades to PlaceholderContent. It
        // is therefore only correct for a canonical `table → row → cell`
        // tree, which is exactly what TableBoxTree.consumableRowList makes
        // the fold above require before routing anything here.
        val rows = com.styleconverter.runtime.table.TableBoxTree.rowsOf(
            component.children, useUaTagDefaults = LocalWptCaptureMode.current
        )
        // Does the TABLE box itself establish the containing block? Read
        // through the hoist's own predicate so this can never drift from
        // the pure walk. OR-ed with whatever the enclosing context already
        // published, exactly as RenderComponent's childHasPositionedAncestor
        // does one level up.
        val tableEstablishes = com.styleconverter.runtime.layout.position.CanvasRootHoist
            .LocalHasPositionedAncestor.current ||
            com.styleconverter.runtime.table.TableBoxTree.establishesContainingBlock(component)
        // Wave 52 lane L8 (M-E) — css-tables-3 §2.1/§3.2: the UA-only
        // `<col>`/`<colgroup>` boxes the splice above drops still carry
        // their column's specified width; it becomes each cell's minimum
        // (wave51-fix ch-units-vrl-003/-004: the green td stayed 6 px wide
        // under a `width: 5ch` upright col, ref 120). Same capture gate as
        // the drop; the table's inheritable set resolves the col's 5ch.
        val columnWidthsPx = if (LocalWptCaptureMode.current)
            com.styleconverter.runtime.table.TableBoxTree.columnWidthsPx(
                component.children, LocalInheritedProperties.current)
        else emptyList()
        if (rows.isNotEmpty()) {
            // Wave 56 (L14 U4) — a `display: none` row has no box; the test above
            // stays on ALL rows, so a fully hidden table draws no placeholder.
            com.styleconverter.runtime.table.TableRowBoxes.boxed(rows).forEach { rowComponent ->
                // Each child is a table row. A row group that was spliced
                // away cannot itself be positioned in this corpus, but the
                // ROW can be — thread it the same way.
                val rowEstablishes = tableEstablishes ||
                    com.styleconverter.runtime.table.TableBoxTree
                        .establishesContainingBlock(rowComponent)
                // Wave 56 (L14 U4) — the row's own background, under its cells.
                TableApplier.TableRow(
                    // Wave 63 — and a sticky row moves with it.
                    modifier = com.styleconverter.runtime.layout.position.StickyPage.row(component, rowComponent)
                        .then(com.styleconverter.runtime.table.TableRowBoxes.paint(rowComponent))
                ) {
                    if (!rowComponent.children.isNullOrEmpty()) {
                        rowComponent.children.forEachIndexed { cellIndex, cellComponent ->
                            // Each grandchild is a table cell. The cell's
                            // OWN RenderComponent runs below and publishes
                            // its own flag for the cell's subtree; what this
                            // provider supplies is the ancestry the skipped
                            // table/row levels owe it.
                            TableCell(modifier = com.styleconverter.runtime.layout.position.StickyPage.order(cellComponent)
                                .then(com.styleconverter.runtime.layout.position.StickyPage.Local.current?.cell(cellComponent) ?: Modifier)) {
                                CompositionLocalProvider(
                                    com.styleconverter.runtime.layout.position.CanvasRootHoist
                                        .LocalHasPositionedAncestor provides rowEstablishes
                                ) {
                                    // M-E: the column's width as the cell's
                                    // floor (prepended, so a cell's own
                                    // definite width still wins); no
                                    // harvested width → the frozen call.
                                    RenderComponent(
                                        cellComponent,
                                        itemModifier = columnWidthsPx.getOrNull(cellIndex)
                                            ?.let { Modifier.widthIn(min = it.dp) } ?: Modifier,
                                    )
                                }
                            }
                        }
                    } else {
                        // Single cell with row content
                        TableCell {
                            PlaceholderContent(rowComponent.name, textColor, rowComponent.properties)
                        }
                    }
                }
            }
        } else {
            // No children - show placeholder
            TableApplier.TableRow {
                TableCell {
                    PlaceholderContent(component.name, textColor, component.properties)
                }
            }
        }
    }

    /**
     * Render content - children or placeholder.
     * Handles position:absolute/fixed children with proper stacking.
     *
     * Bug 1 (mixed content) — see
     * testing/titan/investigations/swarm-002/css-text-decor__text-decoration-decorating-box-thickness-001.json
     * When the parent carries both `_text` AND children, render the text
     * as a leading sibling so the parent's text-decoration / color has a
     * glyph stream to attach to (matches the web hasChildren+hasText
     * branch). Without this fix, mixed-content nodes like
     * <div>abc <span>x</span> def</div> rendered only the child glyph.
     *
     * Bug 2 (list markers) — see
     * testing/titan/investigations/swarm-002/css-counter-styles__css3-counter-styles-101.json
     * When the parent `_tag` is `ol`/`ul` and a child is `li`, prepend a
     * simple-numeric/disc marker via ListStyleApplier.buildMarkedText so
     * Compose-rendered lists show "1. foo / 2. bar / 3. baz" instead of
     * just the body glyphs (Android has no native ::marker pseudo).
     */
    @Composable
    private fun RenderContent(component: IRComponent, textColor: Color?, displayConfig: DisplayConfig? = null) {
        // ── wave-30 lane-3 OWN-DISPLAY marker (fix B1, see
        // lists/ListItemMarkerGate.kt). css-lists-3 §3.1 attaches the
        // ::marker to the BOX, not the tag: a `display: list-item` element
        // that is not an `<li>` under a list container generates one too,
        // and both natives painted nothing for it. Emitted FIRST — ahead of
        // the root ::before below — because CSS orders ::marker before
        // ::before (the same ordering web's NodeRenderer spells out at its
        // `markerNode` positional argument). Null for every component that
        // is not a self-marking `inside` list item, i.e. for the entire
        // 327-pair dark stage and every tagged `<li>` (those keep the
        // parent-loop RenderListItemMarker path).
        RenderOwnListMarker(component, textColor)
        // ── wave-28 lane-PG ROOT-SCOPE generated box (see RootPseudoBox.kt).
        // This function is the ONE content emitter every layout branch calls,
        // so emitting here puts the box FIRST in the container's flow —
        // exactly where web's NodeRenderer puts its ::before span and where
        // SwiftUI's contentOrPlaceholder puts its twin. Null for every
        // component that is not a body-root carrying a paintable `pseudos`
        // bucket, i.e. for the entire 327-pair dark stage and for every
        // ordinary element's ::before (those still ride ContentApplier).
        rootPseudoSpecFor(component, "before")?.let { spec ->
            RootPseudoBox(
                spec = spec,
                // css-contain-1 §2: a contained body does not propagate its
                // direction to the viewport, so the root-owned box keeps the
                // root's own `ltr` and sits physically left.
                pinInlineStart = containmentBlocksDirectionPropagation(containKeywordsOf(component)),
            )
        }
        // (A root-scope `::after` cannot ride this LEADING emitter; the gap
        // is reported once by rootPseudoSpecFor, not silently dropped.)
        // ── Wave-20 lane-W2 UA-widget mount hook (the ONLY renderer entry
        // for widget content). WPT capture only: a form-control component
        // (meta.sourceTag + meta.attrs, css-ui-4 §7 appearance ≠ none)
        // paints its Chromium-lookalike replica INSTEAD of text/children
        // content — painting lives in widgets/UAWidgets*. Dark stage:
        // LocalWptCaptureMode is false on every 327-pair path → no-op.
        if (LocalWptCaptureMode.current) {
            com.styleconverter.runtime.widgets.UAWidgetsResolve.resolve(component)?.let { spec ->
                // Wave 56 (U4) — a button stretched between its insets fills
                // the used box. It is out of flow, so no line box adds a lead.
                com.styleconverter.runtime.widgets.UAButtonStretch
                    .usedBox(spec, component.properties)?.let { box ->
                        com.styleconverter.runtime.widgets.UAWidgets.Render(spec, box)
                        return
                    }
                // Wave 60, round 8: a slider or a bar with a width is drawn in it, not cut at it.
                val ownBox = com.styleconverter.runtime.layout.UAWidgetIntrinsics.ownWidth(atomKindOf(component), component.properties)
                    ?.let { it.toFloat() to com.styleconverter.runtime.widgets.UAWidgetsGeometry.intrinsicSize(spec) { 0f }.second }
                // Wave-38 lane N1 — the BLOCK-context line box. A widget
                // packed into an inline atom RUN is already placed against
                // its row baseline by InlineFlowLayout, so it paints flush;
                // a LONE widget is block-stacked and, before this lane, its
                // wrapper advanced by the bare border-box height (css-ui
                // appearance-revert-001 drifted 33px over 14 rows → 0.821).
                // UAWidgetBlockLine supplies the missing §10.8 leading.
                val lead =
                    if (com.styleconverter.runtime.layout.LocalInlineAtomRunMember.current) null
                    else com.styleconverter.runtime.widgets.UAWidgetsResolve.blockLead(component)
                // Wave 60, round 3: `input { width: 100% }` widens a checkbox's box; the mark stays in its middle.
                val centres = LocalWptComposedMode.current && hasDefiniteSize(component.properties, widthAxis = true) &&
                    (spec.kind == com.styleconverter.runtime.widgets.UAWidgetsGeometry.Kind.CHECKBOX || spec.kind == com.styleconverter.runtime.widgets.UAWidgetsGeometry.Kind.RADIO)
                val scale = com.styleconverter.runtime.widgets.CheckSize.scale(spec.kind, component.properties)
                if (scale != null && LocalWptComposedMode.current) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { com.styleconverter.runtime.widgets.UAWidgets.Render(spec, scale = scale) }
                } else if (LocalWptComposedMode.current && scale == null && component.properties.any { it.type == "FlexGrow" } &&
                    (spec.kind == com.styleconverter.runtime.widgets.UAWidgetsGeometry.Kind.CHECKBOX || spec.kind == com.styleconverter.runtime.widgets.UAWidgetsGeometry.Kind.RADIO)) {
                    // An item that takes the row's room: the box is wide, the mark is not.
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) { com.styleconverter.runtime.widgets.UAWidgets.Render(spec) }
                } else if (centres) {
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) { com.styleconverter.runtime.widgets.UAWidgets.Render(spec) }
                } else if (lead == null) {
                    com.styleconverter.runtime.widgets.UAWidgets.Render(spec, ownBox)
                } else {
                    // Padding OUTSIDE the replica and INSIDE the component
                    // box: the widget's own background/border (which the
                    // modifier chain already painted on the box) keeps its
                    // geometry, while the block advance grows to the line
                    // box height. CSS px == dp at the capture density.
                    Box(Modifier.padding(start = lead.startPx.dp, top = lead.topPx.dp, bottom = lead.bottomPx.dp)) {
                        com.styleconverter.runtime.widgets.UAWidgets.Render(spec, ownBox)
                    }
                }
                return
            }
        }
        // ── Wave-39 lane A2 REPLACED-ELEMENT mount hook (the ONLY renderer
        // entry for image content). Structurally the twin of the widget hook
        // above and placed immediately after it for the same reason: a
        // replaced element's CONTENT replaces the text/children path, so it
        // must claim the leaf before that path runs. Ordering between the two
        // is not load-bearing — the widget lane owns `input`, this one owns
        // img/embed/object/video, and the two tag sets are disjoint by
        // construction (see ReplacedImageContent.REPLACED_TAGS).
        //
        // NOT gated on LocalWptCaptureMode, unlike the widget hook: a
        // `meta.attrs.src` is production wire (schema/spec/04), not a capture
        // affordance, and a real SDUI host pointing DocumentImageRegistry at
        // its own asset directory should paint images too. The dark-stage 327
        // pairs carry no `meta.attrs.src`, so `isCandidate` is false for every
        // one of them and their composition shape is untouched.
        if (com.styleconverter.runtime.images.ReplacedImageContent.isCandidate(component)) {
            // The two axes' definiteness comes from the SAME predicate the
            // sizing chain used, so the content can never disagree with the
            // box about which axis was declared.
            val painted = com.styleconverter.runtime.images.ReplacedImageContent.Paint(
                component = component,
                widthDefinite = hasDefiniteSize(component.properties, widthAxis = true),
                heightDefinite = hasDefiniteSize(component.properties, widthAxis = false),
            )
            // Painted ⇒ the leaf is done. NOT painted ⇒ the asset was declined
            // (logged + counted by the registry) and we deliberately fall
            // through to the normal content path — byte-for-byte the behaviour
            // this component had before the channel existed.
            if (painted) return
        }
        // Wave 57 (L4 U5) — a ruby box, or a block holding only one, is ONE line.
        com.styleconverter.runtime.typography.ruby.RubyPairs.resolve(component)?.let { line ->
            RenderRubyLine(component, line, textColor)
            return
        }
        if (!component.children.isNullOrEmpty()) {
            // Bug 1: leading _text node — wrapped in a Box so it sits as a
            // sibling of the children. PlaceholderContent uses the parent's
            // properties for text colour/font/decoration so the inline run
            // inherits the parent's styling, matching the web <span>
            // fallback.
            val parentText = component._text
            // Wave 9: leading `_text` renders through a PLAIN inheriting
            // <span> on web, so an inherited-only Color DOES reach these
            // glyphs — unlike the leaf placeholder. `textColor` arrives
            // null when Color is inherited-only (RenderComponent's gate),
            // so re-extract from the merged list (component.properties
            // here IS the inheritance-merged list — see mergedComponent).
            val inheritedAwareTextColor = textColor
                ?: runCatching { TextStyleApplier.extractTextColor(component.properties) }.getOrNull()
            // Wave 27 (lane NMARK, B-RC8) — the marker's font, resolved
            // from the SAME inheritance-merged list one line above
            // resolves its colour. Computed here rather than inside
            // RenderListItemMarker so both marker call sites below share
            // one resolution (and one failure mode: a malformed
            // typography payload falls back to the empty TextStyle, which
            // is exactly the pre-wave-27 Material default — no marker
            // ever disappears because of this line).
            //
            // SKEPTIC FIX (wave 27): `inheritedFontSizeSp` is threaded, as
            // it is at EVERY other extractTextStyle call site (line ~3940,
            // ContentApplier). Without it a RELATIVE font-size on the
            // container (`em` / `%` / `larger` — the wire leaves those
            // unresolved by design, CLAUDE.md's "null means
            // runtime-dependent") resolved against the extractor's
            // hard-coded 16sp browser default while the container's OWN
            // text resolved the same declaration against the real
            // inherited base, so marker and item disagreed — exactly the
            // divergence this lane set out to remove.
            val inheritedMarkerTextStyle = lineStyle(component)
            // ── Wave 32 (lane R): the inline anonymous-run box ──────────────
            //
            // `meta.runs` is the component's inline content in DOCUMENT order
            // (spec 03 §4.1) — the shape the single `_text` string cannot
            // express, and the one the CSS2 static-position family is decided
            // by. When a plan resolves it is AUTHORITATIVE: the leading-text
            // box below is suppressed (its string is the concatenation the
            // runs were split FROM, so painting both would double the glyphs)
            // and each referenced child renders AT ITS RUN SLOT.
            //
            // SCOPE, stated rather than silent. The plan is consumed by the
            // PLAIN block loop only. A positioned container (lane P's Box
            // branch) and the two composed-capture packing layouts (float
            // rows, inline atoms) index their subviews against
            // `component.children` and would have to learn a synthetic
            // measurable to host a run — that is a layout-contract change,
            // not an ordering one. For those three, [inlineRunPlan] resolves
            // to null and the container keeps the pre-wave-32 behaviour
            // (leading text, then children) EXACTLY, so nothing is lost or
            // painted twice; what is lost is the ordering fix, and the
            // fixture still carries `_runs` for the platforms that read it.
            // Wave 60: is the whole content of this block one paragraph (U5)?
            val foldsWhole = LocalWptComposedMode.current && !com.styleconverter.runtime.layout.KnownWidth.InColumns.current && !component.runs.isNullOrEmpty() &&
                androidx.compose.runtime.remember(component) {
                    com.styleconverter.runtime.core.ir.AnonymousLine.folds(
                        component.children, component.runs, component.properties, component.lang)
                }
            // Wave 60 (floats): beside a float the lines of this block are FloatFlow's, whatever else could pack them.
            val besideFloats = com.styleconverter.runtime.layout.LocalFloatBand.current?.let { it.id == component.id && it.beside } == true
            // `Filed under [badge] [badge]`: the words and the boxes share lines (LinePieces).
            val wordsAmongBoxes = LocalWptComposedMode.current && !foldsWhole && !component.runs.isNullOrEmpty() &&
                androidx.compose.runtime.remember(component) { com.styleconverter.runtime.typography.inline.LinePieces.holdsWords(component) }
            val inlineRunPlan = run {
                if (component.runs.isNullOrEmpty()) return@run null
                if (besideFloats) InlineRunPlan.resolve(component.runs, component.children)?.let { return@run it }
                // Lane P's branch: subviews are placed by the overlay/z-order
                // walk, not this loop.
                // Wave 60: relative position does not change the lines (CSS 2.1 §9.4.3), so a
                // box that is one paragraph is drawn as one.
                if (holdsPlacedBoxes(component) && !foldsWhole) return@run null
                // The two packing layouts, recomputed here from the SAME pure
                // functions the block branch calls below (both are cheap and
                // side-effect-free), so the suppression decision above and the
                // consumption decision further down can never disagree.
                if (LocalWptCaptureMode.current) {
                    if (blockFloatSegments(component.children, component.properties, com.styleconverter.runtime.layout
                            .LocalFloatClearancePlan.current) != null) return@run null
                    // Wave 60: links that are words of a sentence belong to its paragraph.
                    // So do words with buttons or badges between them: those rows have no place for the text.
                    if (blockInlineAtomSegments(component.children) != null && !foldsWhole &&
                        !wordsAmongBoxes) return@run null
                }
                // Wave 57 (L9 U7): the space between two blocks makes no line.
                InlineRunPlan.resolve(component.runs, component.children)?.let {
                    com.styleconverter.runtime.spacing.TextAmongBlocks.withoutBlockGaps(it, component)
                }
            }
            // Wave 57: a lambda, because a positioned box emits it further down.
            val leadingText: @Composable () -> Unit = {
                if (!parentText.isNullOrEmpty() && inlineRunPlan == null) {
                    PlaceholderContent(
                        name = parentText,
                        textColor = inheritedAwareTextColor,
                        properties = component.properties,
                        rawText = parentText,
                        // Wave 22 (lane DECOR): this run renders the COMPONENT's
                        // own text, so it owns the component's `meta.decorations`
                        // list too — the mixed-content sibling of the leaf site
                        // below. Null for every non-collapsed component.
                        decorations = com.styleconverter.runtime.typography.DecorationWire
                            .toDecorationLines(component.decorations),
                        // Wave 58 — the bold / slanted words of the sentence.
                        inlineSpans = com.styleconverter.runtime.typography.inline.PhraseStyles
                            .spans(component.textStyles, parentText, component.properties)
                    )
                }
            }
            // Wave 57: the text shares the origin of children that are all
            // placed by their insets; exactly one of the two sites emits it.
            val textInPositionedBox = textStandsInPositionedBox(displayConfig?.type, component)
            if (!textInPositionedBox) leadingText()

            // Bug 2 / wave-24 lane LF (B-RC3 parts 1+2): the marker family
            // is no longer derived from the parent's source tag ALONE. The
            // tag only supplies the UA default (HTML §15.3.7); the item's
            // own `list-style-*` declarations — which is where the live
            // wire actually puts them (css-lists change-list-style-type-001
            // carries ListStyleType square/none/upper-roman/decimal on each
            // <li>, ListStylePosition INSIDE on the <ul>) — override it in
            // ListStyleExtractor.resolveMarkerConfig, per child.
            val parentTag = component._tag?.lowercase()
            val isListParent = ListStyleExtractor.uaMarkerDefault(parentTag) != null
            // The parent's list-style declarations, hoisted once (the loop
            // below runs per child). `component.properties` here is the
            // INHERITANCE-MERGED list (mergedComponent — the four
            // list-style types sit in INHERITED_PROPERTY_TYPES), so a
            // declaration made on an ancestor rather than on the <ul>
            // itself still reaches the marker. Empty for non-list parents.
            val parentListPairs: List<Pair<String, kotlinx.serialization.json.JsonElement?>> =
                if (isListParent) {
                    component.properties
                        .filter { ListStyleExtractor.isListStyleProperty(it.type) }
                        .map { it.type to it.data }
                } else emptyList()
            // Wave 43 (lane V4) — the HTML ordinal plan for this container's
            // items, computed ONCE per parent because an item's ordinal
            // depends on its SIBLINGS: `<ol start>` sets the base and
            // `<li value>` resets the running counter (HTML §4.4.5/§4.4.8),
            // neither of which the raw per-child loop index below can see —
            // counter-list-item painted "1. 2. 3." where Chromium paints
            // "30. 31. 32." (android-ref 0.744, wave42-final). Index-aligned
            // with `component.children`; null for non-list parents, so every
            // other container keeps the exact pre-wave-43 index math.
            // Wave 44 (lane U5) closed the wave-43 WIRE GAP: the producer
            // now forwards `<ol reversed>` (extract-fixture.mjs
            // LIST_BOOLEAN_ATTR_KEYS, presence-`true` per HTML §4.4.5's
            // boolean-attribute rule) and the strict decoder admits it
            // (IRDocumentDecoder.ATTR_KEYS / IRAttrs.reversed), so the
            // css-lists-3 §4.4.2 countdown wave 43 implemented and
            // unit-tested finally receives its input — absent attr decodes
            // null, `== true` keeps every unreversed list on the exact
            // pre-wave-44 up-count. MEASURED: wave43-final css-lists/
            // counter-list-item.html's "Reversed ordered lists" column
            // repeated the forward numbering (android-ref 0.741, FAIL).
            val listOrdinals: IntArray? = if (isListParent)
                com.styleconverter.runtime.lists.ListOrdinal.ordinals(
                    startAttr = component.attrs?.start,
                    reversed = component.attrs?.reversed == true,
                    children = component.children
                ) else null

            // Check if this is a positioned container (position: relative)
            // Wave 35 (lane B1) — OR-ed in: a box with a used transform is a
            // containing block for its out-of-flow descendants exactly like a
            // `position: relative` one (css-transforms-1 §3 / css-transforms-2
            // §6), so its abspos children must take the SAME Box + anchored
            // mount instead of stacking as ordinary Column siblings.
            //
            // Measured need — backface-visibility-hidden-001. Its `.card` is a
            // STATIC `transform-style: preserve-3d` box holding two abspos
            // 100×100 faces at top/left 50px. Chromium resolves both against
            // `.card` (probe: _diag35/laneB1/probe-icb-shape.mjs reports
            // cb=card for both faces), i.e. they OVERLAP. Without this clause
            // the wave-35 hoist veto drops them into `.card`'s block Column,
            // where the first face reserves 100px and the second lands 100px
            // lower — strictly worse than the hoist it replaces.
            //
            // Blast radius, enumerated before the change
            // (_diag35/laneB1/scan-tfparent.mjs over all 29 frozen sections):
            // FIVE components in the whole corpus are transform-CB containers
            // with out-of-flow children, and FOUR of them are already
            // `position: relative` — so this OR flips exactly ONE container,
            // backface-visibility-hidden-001's `.card`. Nothing in the
            // dark-stage fixtures carries the shape at all (scan-fixtures.mjs).
            //
            // The `hasOutOfFlowChild` conjunct is what keeps that number at
            // one: this whole branch swaps the block Column for a
            // `Box(fillMaxSize())`, so a transform-CB container with only
            // IN-FLOW children (every `transform:` box in the corpus with
            // kids) must keep its block layout untouched. The out-of-flow
            // child is both the reason the branch exists and its gate.
            // Wave 56 (L10 U5): a hidden-backface child of a preserve-3d
            // parent contains its out-of-flow children the same way.
            val transformCbHostsOutOfFlowChild =
                (com.styleconverter.runtime.layout.position.CanvasRootHoist
                    .establishesTransformContainingBlock(component.properties) ||
                    com.styleconverter.runtime.transforms.BackfaceAncestry.hiddenFaceContainsOutOfFlow(
                        component.properties,
                        com.styleconverter.runtime.transforms.BackfaceAncestry.Local.current,
                    )) &&
                    component.children.any { isOutOfFlowChild(it.properties) }
            // Wave 58 (L24 U8): the in-flow children of a relative block, or of a
            // static one that a transform makes a containing block, stack.
            val stack = if (displayConfig?.type == DisplayType.BLOCK)
                com.styleconverter.runtime.layout.position.PositionedBoxStack.mode(
                    component,
                    clearanceCovers = com.styleconverter.runtime.layout.LocalFloatClearancePlan.current
                        ?.scopeIds?.contains(component.id) == true)
            else com.styleconverter.runtime.layout.position.PositionedBoxStack.Mode.OVERLAY
            val isPositionedContainer = !foldsWhole && !component.flowsAroundFloats && !besideFloats &&
                (holdsPlacedBoxes(component) &&
                    stack != com.styleconverter.runtime.layout.position.PositionedBoxStack.Mode.FLOW) ||
                    !foldsWhole && transformCbHostsOutOfFlowChild

            // Wave 58 (L33 U1): a relative box with a clearance plan has only
            // block children (FloatClearanceModel), so they stack below.
            if (isPositionedContainer && com.styleconverter.runtime.layout.LocalFloatClearancePlan
                    .current?.scopeIds?.contains(component.id) != true) {
                // CSS 2.1 §9.9.1 / Appendix E: a child with NEGATIVE z-index
                // paints BEHIND its stacking context's background. Compose
                // draws the parent's background modifier before any child,
                // so a Modifier.zIndex(-1) child still painted ABOVE it
                // (PL_ZNegative: web hides the teal box behind the parent's
                // opaque bg, Android showed it — A-w 0.931, iOS shared).
                // Emulation: when a positioned child claims z < 0, re-paint
                // the parent's background as a z=0 sibling layer. Ties at
                // z=0 resolve by placement order, so in-flow siblings
                // (placed after the layer) stay on top while negative-z
                // children sink below it — exactly the browser's paint
                // order for an opaque background.
                val negativeZBackdrop: Color? = run {
                    val hasNegativeZChild = component.children.any { child ->
                        extractPositionType(child.properties) != PositionType.STATIC &&
                            (com.styleconverter.runtime.core.placement.ItemPlacementExtractor
                                .zIndex(child.properties) ?: 0) < 0
                    }
                    if (!hasNegativeZChild) null
                    else component.properties.firstOrNull { it.type == "BackgroundColor" }
                        ?.data?.let { ValueExtractors.extractColor(it) }
                        // Only fully-opaque backgrounds can be re-painted
                        // losslessly (a translucent layer would double-blend).
                        ?.takeIf { it.alpha == 1f }
                }
                // Wave 56 (L16 U5a): in a vertical container the inset-free
                // absolute children start at another corner than the top left.
                val verticalFlowStart = if (LocalWptCaptureMode.current)
                    com.styleconverter.runtime.layout.position.VerticalFlowStart.hostCorner(
                        component.properties,
                        inFlowChildren = component.children.count { !isOutOfFlowChild(it.properties) },
                        hasText = !component._text.isNullOrEmpty())
                else null
                // Wave 56 (L16 U3): one in-flow child with its own writing
                // mode stands at the container's block start, at the width of
                // its content.
                val blockStartCorner = if (LocalWptCaptureMode.current)
                    com.styleconverter.runtime.layout.position.VerticalBlockStartChild.corner(
                        component.properties,
                        inFlow = component.children.filterNot { isOutOfFlowChild(it.properties) },
                        hasText = !component._text.isNullOrEmpty())
                else null
                // Wave 57 (L15 U9): a baseline item of a vertical rtl flex
                // column starts at the bottom edge.
                val baselineDrop = if (LocalWptCaptureMode.current)
                    com.styleconverter.runtime.layout.flexbox.VerticalColumnBaseline.dropPx(
                        component.properties,
                        inFlow = component.children.filterNot { isOutOfFlowChild(it.properties) },
                        hasText = !component._text.isNullOrEmpty())
                else null
                // Render with Box to support absolute positioning.
                // Wave 56 (L10 U6), 58 (L2 U2): out-of-flow children give an
                // auto-height box no height, alone or beside in-flow ones.
                val outOfFlowIsFlat = com.styleconverter.runtime.layout.position.OutOfFlowOnlyBox
                    .autoHeight(component.properties)
                val heightModifier: Modifier =
                    if (com.styleconverter.runtime.layout.position.OutOfFlowOnlyBox.collapses(
                            component.properties,
                            hasText = !parentText.isNullOrEmpty(),
                            childrenOutOfFlow = component.children.map { isOutOfFlowChild(it.properties) },
                        )
                    ) com.styleconverter.runtime.layout.position.OutOfFlowOnlyBox.zeroHeight()
                    else Modifier
                Box(modifier = heightModifier.fillMaxSize()) {
                    if (negativeZBackdrop != null) {
                        // The backdrop layer: same paint as the parent bg,
                        // placed FIRST so every z>=0 sibling still wins ties.
                        Box(
                            modifier = Modifier.fillMaxSize()
                                .zIndex(0f)
                                .background(negativeZBackdrop)
                        )
                    }
                    // Wave 57: over the backdrop, under the children.
                    if (textInPositionedBox) leadingText()
                    // Wave 58 (L24 U8): one column holds them all, under the
                    // absolute children, which are drawn above it anyway.
                    val stacked = stack == com.styleconverter.runtime.layout.position
                        .PositionedBoxStack.Mode.COLUMN_AND_OVERLAY
                    if (stacked) {
                        val column = com.styleconverter.runtime.layout.position.PositionedBoxStack.column(component)
                        Column(com.styleconverter.runtime.layout.position.PositionedBoxStack.columnModifier(column)) {
                            RenderContent(column, textColor, displayConfig)
                        }
                    }
                    component.children.forEachIndexed { index, child ->
                        val childPosition = extractPositionType(child.properties)
                        if (stacked && com.styleconverter.runtime.layout.position.PositionedBoxStack.isInFlow(child)) {
                            // Drawn by the column above.
                        } else if (childPosition == PositionType.ABSOLUTE || childPosition == PositionType.FIXED) {
                            // Render absolutely positioned child with offset
                            RenderAbsoluteChild(child, verticalFlowStart, outOfFlowIsFlat, component.properties)
                        } else if (isListParent && child._tag?.lowercase() == "li" && liKeepsItsMarker(child) &&
                        !(LocalWptComposedMode.current && isPlainItem(child, component))) {
                            // Wave 43 (lane V4): the marker numbers from the
                            // HTML ordinal plan, not the raw loop index —
                            // see the listOrdinals hoist above.
                            RenderListItemMarker(
                                child,
                                com.styleconverter.runtime.lists.ListOrdinal
                                    .markerIndex(listOrdinals, index),
                                parentTag, parentListPairs,
                                inheritedAwareTextColor, inheritedMarkerTextStyle)
                        } else if (blockStartCorner != null) {
                            // U3: this rule's own mount; LocalOwner lets the
                            // child's absolute boxes leave its flow.
                            CompositionLocalProvider(
                                com.styleconverter.runtime.layout.position.VerticalBlockStartChild
                                    .LocalOwner provides child.id
                            ) {
                                RenderComponent(child, com.styleconverter.runtime.layout.position
                                    .VerticalBlockStartChild.mount(blockStartCorner,
                                        com.styleconverter.runtime.layout.position.VerticalBlockStartChild
                                            .fillsHeight(child.properties)))
                            }
                        } else if (baselineDrop != null) {
                            RenderComponent(child, Modifier.offset(y = baselineDrop.dp))
                        } else {
                            RenderComponent(child)
                        }
                    }
                }
            } else {
                // §8.3.1 collapse plan published by the block branch above —
                // index-aligned with this exact children list. Null for every
                // non-collapsing container (and always null for list/relative
                // parents, which the plan builder gates out, so the two other
                // branches here never need it).
                val collapsePlan = LocalBlockCollapsePlan.current
                // The per-child block renderer, factored so the wave-19
                // float-run segmentation below can re-use it for SINGLE
                // segments byte-identically (index-aligned with the
                // original children list — collapse plan + list markers
                // keep their indices).
                // Wave 30 (lane 3, fix B3) — the row-pitch residual carrier
                // for this stacking container. `current ?: remember{…}` is
                // the OUTERMOST-owns rule spelled out in ComposedRowPitch:
                // a nested container inherits its ancestor's accumulator, so
                // a row's prefix is every line box stacked above it in the
                // capture, not just within its immediate parent. That is the
                // shape css3-counter-styles-007 needs — its 24 rows are 24
                // separate `<ol>`s under one wrapper, each an only child.
                // Null outside composed WPT capture, where no provider is
                // installed and the isolated per-row rounding stands.
                val rowPitchAccumulator =
                    if (LocalWptComposedMode.current)
                        com.styleconverter.runtime.lists.LocalRowPitchAccumulator.current
                            ?: androidx.compose.runtime.remember {
                                com.styleconverter.runtime.lists.RowPitchAccumulator()
                            }
                    else null
                val renderBlockChild: @Composable (Int, IRComponent) -> Unit = { index, child ->
                    // Provided only when non-null so the dark-stage 327 pairs
                    // and the per-component inbox path keep their exact
                    // composition shape, not merely their pixels.
                    ProvidingRowPitch(rowPitchAccumulator) {
                    if (isListParent && child._tag?.lowercase() == "li" && liKeepsItsMarker(child) &&
                        !(LocalWptComposedMode.current && isPlainItem(child, component))) {
                        // Wave 43 (lane V4): same ordinal bridge as the
                        // positioned-container branch — one plan, two loops.
                        RenderListItemMarker(
                            child,
                            com.styleconverter.runtime.lists.ListOrdinal
                                .markerIndex(listOrdinals, index),
                            parentTag, parentListPairs,
                            inheritedAwareTextColor, inheritedMarkerTextStyle)
                    } else {
                        // Auto-margin centering for block children is handled
                        // inside RenderComponent's self-alignment wrapper (one
                        // implementation covers tree children AND root-level
                        // standalone captures).
                        // Lane W5 (wave 42) — this child's §9.5.2 clearance
                        // adjustment, id-keyed from the scope plan (null for
                        // the entire corpus outside an active clearance
                        // scope — see FloatClearance.kt).
                        val clearanceAdj = com.styleconverter.runtime.layout
                            .LocalFloatClearancePlan.current?.adjustments?.get(child.id)
                        // The §9.5.2 applied margin outranks the container's
                        // §8.3.1 plan (which is suppressed in-scope anyway):
                        // for the cleared box appliedTopPx IS the clearance-
                        // adjusted margin; absorbed chain members carry 0.
                        val collapsed = clearanceAdj?.appliedTopPx?.let { top ->
                            com.styleconverter.runtime.spacing.CollapsedMargin(
                                top.toFloat(),
                                (clearanceAdj.appliedBottomPx ?: 0.0).toFloat(),
                            )
                        } ?: collapsePlan?.override(index)
                            // Wave 56 (lane L12, U1): no plan for this child —
                            // an EMPTY block's own two margins still collapse
                            // with each other. Null for every other child.
                            ?: com.styleconverter.runtime.spacing.EmptyBlockMargins
                                .override(child, component, LocalWptCaptureMode.current,
                                    com.styleconverter.runtime.spacing.EmptyBlockMargins.LocalTaken.current)
                        // ── Wave 46 (lane Y6): the abspos STATIC-POSITION
                        // mount for a child of a `position: absolute |
                        // fixed | sticky` parent — CSS 2.1 §9.3.2 /
                        // §10.6.4: an out-of-flow box reserves NO flow
                        // space, so consecutive abspos siblings share one
                        // static position instead of stacking (the
                        // composited-filters-under-opacity defect: two
                        // `left: 0` / `left: 50px` squares painted 150px
                        // apart). The zero-footprint anchor is the RC1 mount
                        // (CanvasRootHoist.zeroFlowAnchor) applied one level
                        // deeper; the decision table and the documented
                        // limits live in PositionedParentFlowSlot. Wave 55
                        // (lane L3): engaged by PositionedParentSlotGate on the
                        // composed capture itself, not only an ACTIVE canvas
                        // host (a host-inactive capture stacked dir-style-02a's
                        // row-7 dot out of its 20-px row); an RTL parent's
                        // slot is the gate's own case. Hostless paths (dark
                        // stage, every committed baseline) see no composed
                        // capture and keep the identity modifier — and a
                        // `relative`/transform-CB parent never reaches this
                        // loop (its children take the Box branch above).
                        // `parentRtl` is read HERE, in the parent's content
                        // scope, never in the child's measure scope.
                        // Wave 56 (L16 U3): VerticalBlockStartChild's own slot
                        // wins inside the box that rule placed.
                        val outOfFlowSlotMount: Modifier =
                            // Wave 57 (L5 U5): so does the start corner of
                            // an empty sized one, in WPT capture only.
                            (if (LocalWptCaptureMode.current)
                                com.styleconverter.runtime.layout.position.VerticalBlockStartChild.slotFor(
                                    com.styleconverter.runtime.layout.position.VerticalBlockStartChild
                                        .LocalOwner.current, component, child)
                            else null)
                            ?: com.styleconverter.runtime.layout.position.PositionedParentSlotGate
                                .slotModifier(
                                    child.properties,
                                    component.properties,
                                    hostActive = com.styleconverter.runtime.layout.position
                                        .CanvasRootHoist.LocalActive.current,
                                    composedCapture = LocalWptComposedMode.current,
                                    parentRtl = LocalLayoutDirection.current == LayoutDirection.Rtl,
                                )
                                // Wave 62: nor does the child of a plain wrapper take room (CSS 2.1 §9.3.1).
                                .then(com.styleconverter.runtime.layout.position.StaticPlace.withoutRoom(child, component,
                                    LocalWptComposedMode.current && com.styleconverter.runtime.layout.position.CanvasRootHoist
                                        .LocalHasPositionedAncestor.current,
                                    rtl = LocalLayoutDirection.current == LayoutDirection.Rtl))
                        // Wave 58 (L24 U7): insets count from the padding edge.
                        val paddingOrigin: Modifier =
                            if (com.styleconverter.runtime.layout.position.PositionedParentFlowSlot
                                    .applies(child.properties, component.properties)
                            ) com.styleconverter.runtime.layout.position.AbsposPaddingOrigin.modifier(
                                component.properties, child.properties,
                                parentRtl = LocalLayoutDirection.current == LayoutDirection.Rtl)
                            else Modifier
                        // The child's style chain, with the margin override
                        // when one applies (§8.3.1 plan or §9.5.2 clearance —
                        // both ride the same LocalCollapsedMargin channel).
                        val blockChildBody: @Composable () -> Unit = {
                            if (collapsed != null) {
                                // Hand the child its post-collapse applied
                                // block-axis margins; the child's RenderComponent
                                // reads the local and passes it into its style
                                // chain (and resets it for ITS children).
                                CompositionLocalProvider(
                                    com.styleconverter.runtime.spacing.BlockMarginCollapse
                                        .LocalCollapsedMargin provides collapsed
                                ) {
                                    RenderComponent(child, paddingOrigin.then(outOfFlowSlotMount))
                                }
                            } else {
                                RenderComponent(child, paddingOrigin.then(outOfFlowSlotMount))
                            }
                        }
                        // Lane W5 — floats are OUT OF FLOW (CSS 2.1 §9.5): a
                        // plan-marked float paints at its slot but reports
                        // zero height, so following in-flow siblings stack
                        // as if it were not there (the ClearanceZeroFlow
                        // adapter's contract).
                        if (clearanceAdj?.zeroFlowHeight == true) {
                            com.styleconverter.runtime.layout.ClearanceZeroFlow {
                                blockChildBody()
                            }
                        } else if (clearanceAdj != null && clearanceAdj.shiftRightPx != 0.0) {
                            // Wave 58: a formatting context beside a left float.
                            Box(Modifier.offset(x = clearanceAdj.shiftRightPx.dp)) { blockChildBody() }
                        } else {
                            blockChildBody()
                        }
                    }
                    }
                }
                // Wave 60 (floats, S4) — a block that FloatFlowHost took, or a plain block beside its parent's floats.
                if (FloatFlow(component, inheritedMarkerTextStyle, inheritedAwareTextColor, renderBlockChild)) return
                // Wave 53 (lane L4) — CSS 2.1 §9.5 float AVOIDANCE, tried FIRST:
                // k px floats then ONE in-flow BFC root (FloatAvoidPlan's
                // gate G2–G8; G1 = this capture local). The floats place by
                // §9.5.1 and the BFC goes beside them instead of below the
                // stacked floats (contain-inline-size-bfc-floats-001/-002,
                // display-flow-root-002). Mutually exclusive with the float
                // runs below by G5; an active §9.5.2 scope owns its floats,
                // so a container inside one keeps the frozen loop.
                val floatAvoidShape =
                    if (LocalWptCaptureMode.current &&
                        com.styleconverter.runtime.layout.LocalFloatClearancePlan.current
                            ?.scopeIds?.contains(component.id) != true
                    ) com.styleconverter.runtime.layout.LocalFloatClearancePlan.current
                        ?.stacks?.get(component.id)   // wave 58: floats that also clear
                        ?: com.styleconverter.runtime.layout.FloatAvoidPlan.shape(component)
                    else null
                if (floatAvoidShape != null) {
                    com.styleconverter.runtime.layout.FloatAvoidLayout(floatAvoidShape, component.id) {
                        component.children.forEachIndexed { index, child ->
                            if (index < floatAvoidShape.sides.size) {
                                // Floats: the adapter owns placement, so the
                                // right-float TopEnd wrapper must not align
                                // them a second time (the right-run precedent).
                                CompositionLocalProvider(LocalSelfAlignmentHandled provides true) {
                                    RenderComponent(child)
                                }
                            } else {
                                // The BFC keeps the exact per-child path.
                                renderBlockChild(index, child)
                            }
                        }
                    }
                    return
                }
                // Wave-19 lane FLOAT — CSS 2.1 §9.5 float row packing,
                // composed-WPT capture ONLY (pin P8): consecutive
                // left-floating block siblings pack side-by-side instead
                // of stacking in the Column (descendant-static-position-
                // 001 green+grey pair, justify-self-001's 3/2/5/4 rows).
                // The dark-stage 327 corpus never sets the capture local,
                // so its block child loop stays byte-identical.
                val floatSegments =
                    if (LocalWptCaptureMode.current)
                        blockFloatSegments(component.children, component.properties,
                            com.styleconverter.runtime.layout.LocalFloatClearancePlan.current)
                    else null
                // Wave-20 W3 — inline-level atom flow (css-ui widget rows):
                // only consulted when no float plan exists, same capture
                // gate; run-free containers fall through to the frozen loop.
                val inlineSegments =
                    if (LocalWptCaptureMode.current && floatSegments == null && !foldsWhole && !wordsAmongBoxes)
                        blockInlineAtomSegments(component.children, component.properties)
                            // Wave 56 (L15 U4) — a lone empty inline-block
                            // still stands on a §10.8.1 line box.
                            ?: com.styleconverter.runtime.layout.SoleInlineBlockStrut.segments(component)
                    else null
                if (floatSegments != null) {
                    // Segment walk, sibling order preserved: runs render
                    // through the FloatRowLayout adapter (pure packing,
                    // unbounded measure — pins P3-P7), singles keep the
                    // exact per-child path above. Note floats never
                    // margin-collapse (§8.3.1 / collapse-plan bail B3),
                    // so collapsePlan is provably null whenever a run
                    // exists — run children can skip the collapse local.
                    floatSegments.forEach { seg ->
                        if (seg.isRun) {
                            com.styleconverter.runtime.layout.FloatRowLayout(
                                strutted = seg.strutted,
                                // P12/P13 — right runs take the mirrored
                                // packing + right-edge anchoring.
                                rightPacked = seg.rightRun,
                                rights = seg.indices.map { it in seg.rights },
                                // Wave 56 (L13 U2) — the body's own float row
                                // wraps at the body width (§9.5.1 rule 7).
                                wrapAtContainer = com.styleconverter.runtime.layout
                                    .RootFloatForest.isFloatRow(component) ||
                                    com.styleconverter.runtime.layout.LocalFloatClearancePlan
                                        .current?.wrapRow == component.id
                            ) {
                                // Run members render their full style
                                // chains; the adapter owns geometry.
                                // Wave-20 W3: placement is the PACKER's —
                                // suppress the per-child block self-
                                // alignment wrapper (FloatSide's
                                // TopEnd fallback, ~2280 below) for RIGHT
                                // run members so the box is never aligned
                                // twice. Left runs keep the wave-19
                                // composition byte-identically (their
                                // fallback is null anyway).
                                // (Wave 59: not in a right-to-left block, FloatSide.)
                                if (seg.rightRun || seg.rights.isNotEmpty() || LocalLayoutDirection.current == LayoutDirection.Rtl) {
                                    CompositionLocalProvider(
                                        LocalSelfAlignmentHandled provides true
                                    ) {
                                        seg.indices.forEach { i ->
                                            RenderComponent(component.children[i])
                                        }
                                    }
                                } else {
                                    seg.indices.forEach { i ->
                                        RenderComponent(component.children[i])
                                    }
                                }
                            }
                        } else {
                            // Single segment — one child, original index.
                            val i = seg.indices.first()
                            renderBlockChild(i, component.children[i])
                        }
                    }
                } else if (component.runs.isNullOrEmpty() && component._text.isNullOrBlank() &&
                    // Wave 60, round 6: a field that is a box (StyledControl) is in no run of native controls; the line has both.
                    BoxLines(component, displayConfig, inlineSegments != null && inlineSegments.none { it.indices.any { i -> val child = component.children[i]
                        if (it.isRun) com.styleconverter.runtime.layout.BoxLine.hasOwnLetters(component) && com.styleconverter.runtime.layout.BoxLine.control(child) != null ||
                            // The packing of atoms stands on one line of baselines; `top` is a place in the line box (§10.8.1).
                            com.styleconverter.runtime.layout.BoxLine.hasOwnLetters(component) && com.styleconverter.runtime.layout.BoxLine.align(child) == com.styleconverter.runtime.layout.BoxLine.Align.TOP ||
                            com.styleconverter.runtime.table.TableSpanGrid.percentage(child.properties.lastOrNull { p -> p.type == "Width" }) != null
                        else com.styleconverter.runtime.spacing.InlineLevel.holds(child) } },
                        inheritedMarkerTextStyle, renderBlockChild)) {
                    // Wave 60 (U10): lines that hold boxes, drawn by BoxLineLayout.
                } else if (inlineSegments != null) {
                    // Wave-20 W3 — inline atom runs (appearance-auto-001's
                    // widget rows): consecutive inline-level atoms pack
                    // horizontally with width-exhaustion wrapping and
                    // baseline-ish alignment (pins P15-P18); singles keep
                    // the exact per-child path above, original indices.
                    // Two boxes with no whitespace between them touch.
                    val inlineSpaces = com.styleconverter.runtime.layout.InlineAtomSpacing
                        .after(component.children)
                    inlineSegments.forEach { seg ->
                        if (seg.isRun) {
                            // Resolve each member's atom spec ONCE from the
                            // shared UA geometry table (W2 paints inside
                            // the same boxes — UAWidgetIntrinsics is the
                            // coordination point).
                            val specs = seg.indices.map { i ->
                                // Wave-33 C2 — a DECLARED inline-block
                                // carries its geometry on the wire, so its
                                // spec comes from the same predicate that
                                // admitted it to the run; everything else
                                // resolves through the UA table as before.
                                inlineBlockAtomSpec(component.children[i], component.properties)
                                    ?: com.styleconverter.runtime.layout.SoleInlineBlockStrut.spec(component)
                                    ?: atomKindOf(component.children[i]).let { kind ->
                                        val spec = com.styleconverter.runtime.layout.UAWidgetIntrinsics.spec(kind)
                                        com.styleconverter.runtime.layout.UAWidgetIntrinsics.ownWidth(kind, component.children[i].properties)
                                            ?.let { spec.copy(fixedWpx = it) } ?: spec }
                            }
                            com.styleconverter.runtime.layout.InlineFlowLayout(
                                atoms = specs,
                                spaceAfter = seg.indices.map(inlineSpaces::get),
                                unbroken = com.styleconverter.runtime.layout.BoxLine.staysWhole(component.properties, LocalInheritedProperties.current),
                            ) {
                                // Atoms are OPAQUE: their content renders
                                // through the normal chain (W2's widget
                                // painting mounts inside RenderComponent);
                                // this lane owns only their placement.
                                //
                                // Wave 26 (lane RES residual 3b): each member
                                // still gets its §8.3.1 APPLIED margins from
                                // the container's plan, exactly like
                                // renderBlockChild above. The float-run branch
                                // may skip this because a float can never
                                // margin-collapse (bail B3 ⇒ the plan is
                                // provably null whenever a float run exists);
                                // an inline ATOM has no such guarantee — bail
                                // B2 only fires on a DECLARED non-inline
                                // Display, while InlineAtomFlow.isAtom accepts
                                // an undeclared-Display <input>/<select>/
                                // <button>/<a>. So a `<div><p style=
                                // "margin:10px"><button><button></div>` builds
                                // a real plan AND an atom run: dropping the
                                // override rendered each button's own
                                // uncollapsed margins instead of the plan's
                                // max()-folded ones. Providing null is a no-op
                                // (RenderComponent's read is null-tolerant),
                                // so run-with-no-plan is byte-identical.
                                seg.indices.forEach { i ->
                                    CompositionLocalProvider(
                                        com.styleconverter.runtime.spacing
                                            .BlockMarginCollapse.LocalCollapsedMargin
                                            provides collapsePlan?.override(i)
                                    ) {
                                        RenderComponent(component.children[i])
                                    }
                                }
                            }
                        } else {
                            // Single segment — one child, original index
                            // (collapse plan + list markers preserved).
                            val i = seg.indices.first()
                            renderBlockChild(i, component.children[i])
                        }
                    }
                } else if (inlineRunPlan != null) {
                    // ── Wave 44 (lane U1) — the inline-run FOLD ─────────
                    // InlineRunFold collapses a text-and-plain-span member
                    // sequence into ONE paragraph string rendered through
                    // the SAME single-Text pipeline every flat text box
                    // uses (PlaceholderContent), which is real inline flow:
                    // one greedy line-break pass at the host's content
                    // width, one shared baseline per line — with every
                    // calibration that pipeline already owns (rule-B
                    // pre-break, hyphen materialization, line-box snap,
                    // half-leading). Measured victims and the full member
                    // gate live in InlineRunFold's banner; anything the
                    // gate refuses keeps the wave-32 stacked fallback below
                    // BYTE-IDENTICALLY, with the bail reason logged once.
                    val runFold = com.styleconverter.runtime.typography.inline.InlineRunFold.fold(
                        entries = inlineRunPlan.entries,
                        children = component.children,
                        hostProperties = component.properties,
                        // The host's effective content language (its own
                        // meta.lang is already provided into this local at
                        // the RenderComponent seam) — gates `hyphens: auto`
                        // adoption, whose dictionary is language-selected.
                        hostEffectiveLang = LocalContentLanguage.current,
                        // Wave 56 (L15 U3) — an inline host is emitted in a
                        // Row, where unfolded runs sit side by side.
                        hostIsRow = displayConfig?.type == DisplayType.INLINE,
                    )
                    // One breadcrumb per host per outcome (repo rule: no
                    // silent path change and no silent refusal). Keyed via
                    // remember so recomposition does not re-log; runCatching
                    // guards android.util.Log for the JVM suite.
                    val foldLogKey = "${component.id}|${runFold::class.simpleName}"
                    androidx.compose.runtime.remember(foldLogKey) {
                        runCatching {
                            when (runFold) {
                                is com.styleconverter.runtime.typography.inline.InlineRunFold.Outcome.Folded ->
                                    android.util.Log.i(
                                        "ComponentRenderer",
                                        "meta.runs fold: ${inlineRunPlan.entries.size} inline members " +
                                            "render as ONE paragraph (${runFold.text.length} chars" +
                                            (if (runFold.adoptedHyphens) ", member hyphens adopted" else "") +
                                            (if (runFold.droppedEmptyMembers > 0)
                                                ", ${runFold.droppedEmptyMembers} empty member(s) dropped" else "") +
                                            // Wave 53 (lane L2, F2) — a paint-inert OUT-OF-FLOW
                                            // member (abspos/fixed with transparent ink —
                                            // InertOutOfFlowMember) left the mounted tree: the
                                            // count is named here so the removal is never
                                            // silent (its unmodelled static position is the
                                            // stated loss). 0 for every pre-wave-53 fold, so
                                            // those breadcrumbs read byte-identically.
                                            (if (runFold.droppedOutOfFlowMembers > 0)
                                                ", ${runFold.droppedOutOfFlowMembers} out-of-flow member(s) dropped" else "") +
                                            // Wave 47 (lane Z6) — the styled-span ring's
                                            // breadcrumbs: how many member ranges carry
                                            // attribution, and any STATED LOSS (border box
                                            // ink a character-style ring cannot paint —
                                            // InlineSpanRing's banner) named per member so
                                            // a capture can be audited from logcat alone.
                                            (if (runFold.spans.isNotEmpty())
                                                ", ${runFold.spans.size} styled span(s)" else "") +
                                            (runFold.spans.flatMap { it.statedLossTypes }
                                                .takeIf { it.isNotEmpty() }
                                                ?.let { ", STATED LOSS: ${it.joinToString(";")}" } ?: "") +
                                            ") — component ${component.id}"
                                    )
                                is com.styleconverter.runtime.typography.inline.InlineRunFold.Outcome.Bailed ->
                                    android.util.Log.i(
                                        "ComponentRenderer",
                                        "meta.runs fold bail (${runFold.reason}): component " +
                                            "${component.id} keeps the stacked wave-32 order fallback"
                                    )
                            }
                        }
                    }
                    // Wave 60, round 3: larger type makes its line higher; the paragraph cannot.
                    if (com.styleconverter.runtime.typography.inline.LinePieces.raisesLine(component.children, component.properties) &&
                        LinesOfPieces(component, inlineRunPlan, inheritedMarkerTextStyle, inheritedAwareTextColor)) return
                    if (runFold is com.styleconverter.runtime.typography.inline.InlineRunFold.Outcome.Folded) {
                        // The merged paragraph renders exactly like a leaf
                        // `_text` box: host properties (plus any adopted
                        // member Hyphens — appended, never overriding) and
                        // the host's own decoration wire, mirroring the
                        // Entry.Text site below.
                        PlaceholderContent(
                            name = runFold.text,
                            textColor = inheritedAwareTextColor,
                            // Wave 58 (L27): `hanging-punctuation: last` may stand
                            // on the member that ends the text.
                            properties = com.styleconverter.runtime.typography.wrapping.HangingPunctuation
                                .withLastMember(runFold.properties, component),
                            rawText = runFold.text,
                            decorations = com.styleconverter.runtime.typography.DecorationWire
                                .toDecorationLines(component.decorations),
                            // Wave 45 (lane X2) — the fold's ATOM RING: one
                            // painted empty member per U+FFFC marker in the
                            // merged text (marker order). PlaceholderContent
                            // mounts them as InlineTextContent placeholders
                            // sized/painted by InlineAtomContent, with ITS
                            // resolved font size and effective ink (the
                            // currentColor base) — null for every atom-less
                            // fold keeps the call byte-identical to wave 44.
                            inlineAtoms = runFold.atoms.takeIf { it.isNotEmpty() },
                            // Wave 47 (lane Z6) — the STYLED-SPAN ring: the
                            // fold's member ranges over rawText, overlaid as
                            // SpanStyles on the final string inside the label
                            // (InlineSpanContent — the ranges must be mapped
                            // through the label's own string surgery, so the
                            // overlay cannot happen out here). null for every
                            // span-less fold keeps the call byte-identical.
                            inlineSpans = runFold.spans.takeIf { it.isNotEmpty() },
                            // Wave 57 (lane L3) — the members' own underlines.
                            memberDecorations = runFold.lines,
                            memberBoxes = runFold.boxes,
                            memberMarks = runFold.marks,
                        )
                        // Rule 4 — children the runs list did not name still
                        // render after the paragraph, in sibling order
                        // (verbatim twin of the stacked branch's loop).
                        inlineRunPlan.unreferenced.forEach { i ->
                            renderBlockChild(i, component.children[i])
                        }
                        return
                    }
                    // Wave 60, round 3: a line with boxes in it, piece by piece.
                    if (LinesOfPieces(component, inlineRunPlan, inheritedMarkerTextStyle, inheritedAwareTextColor)) return
                    // Wave 32 (lane R) — the ordered inline content. Text runs
                    // and child boxes emit in WIRE order through the SAME
                    // per-child renderer the frozen loop uses (original
                    // indices, so the collapse plan and list markers keep
                    // theirs). A run is an anonymous inline box on the wire;
                    // Compose's Column has no line box, so it lands as a
                    // stacked text box — the same approximation the leading
                    // `_text` box always was, now at the right POSITION. See
                    // InlineRunPlan's "HONEST SCOPE" note.
                    inlineRunPlan.entries.forEachIndexed { position, entry ->
                        when (entry) {
                            is InlineRunPlan.Entry.Text -> PlaceholderContent(
                                name = entry.text,
                                textColor = inheritedAwareTextColor,
                                // Wave 61: only the first line hangs out.
                                properties = com.styleconverter.runtime.typography.inline.StackedRunText
                                    .withIndent(position, inlineRunPlan.entries, component.children, component.properties),
                                // Wave 56 (lane L12, U5): a stacked run that
                                // starts a line paints no leading space.
                                rawText = com.styleconverter.runtime.typography.inline
                                    .StackedRunText.painted(entry.text, position, inlineRunPlan.entries,
                                        component.children, component.properties),
                                // A run belongs to the COMPONENT's own text, so
                                // it carries the component's decoration list —
                                // exactly like the leading-text site above.
                                // (Wave 57: the wire may carry both, as for
                                // `<u>vertical<div>horizontal</div>text</u>` of
                                // text-decoration-inset-orthogonal-block-001.
                                // Each run is a block of its own there, so each
                                // one's line is inset at both ends.)
                                decorations = com.styleconverter.runtime.typography.DecorationWire
                                    .runLines(component.decorations, component.id)
                            )
                            is InlineRunPlan.Entry.Child ->
                                renderBlockChild(entry.index, component.children[entry.index])
                        }
                    }
                    // Rule 4 — children the list did not name still render,
                    // after the runs, in sibling order. Empty for every
                    // fixture the extractor emits (it references every kept
                    // child), so this loop is a no-op in practice and exists
                    // so a partial list can never make a box disappear.
                    inlineRunPlan.unreferenced.forEach { i ->
                        renderBlockChild(i, component.children[i])
                    }
                } else {
                    // No packable run (or dark stage) — the frozen loop.
                    component.children.forEachIndexed { index, child ->
                        renderBlockChild(index, child)
                    }
                }
            }
        } else {
            // Leaf branch — when _text is present render it verbatim
            // instead of the underscore-stripped component name. Matches
            // web PlaceholderContent.text and iOS rawText overrides.
            // Wave 60 (floats): beside a float each line of the text has its own room.
            if (!component._text.isNullOrBlank() && com.styleconverter.runtime.layout.LocalFloatBand.current
                    ?.let { it.id == component.id && it.beside } == true &&
                FloatFlow(component, lineStyle(component), textColor
                    ?: runCatching { TextStyleApplier.extractTextColor(component.properties) }.getOrNull()) { _, _ -> }) return
            // Wave 59 (L6): with the triangle of a <summary> over its first line.
            WithDisclosureTriangle(component, textColor) {
            PlaceholderContent(
                name = component.name,
                textColor = textColor,
                properties = component.properties,
                rawText = component._text,
                // Wave 56 (R1) — a list item's own `inside` marker shares the line.
                leadingMarker = ownMarkerPrefix(component),
                fragments = InlineBoxFragments.of(component, LocalWptCaptureMode.current),
                // Wave 58 — the bold / slanted words of the sentence.
                inlineSpans = com.styleconverter.runtime.typography.inline.PhraseStyles.spans(
                    component.textStyles, component._text, component.properties,
                    shifted = ownMarkerPrefix(component).isNotEmpty()),
                // Wave 22 (lane DECOR): the LEAF site — where a collapsed
                // inline run lands (the extractor flattens the chain to one
                // childless text component). `meta.decorations` reaches the
                // per-line painter from here.
                decorations = com.styleconverter.runtime.typography.DecorationWire
                    .toDecorationLines(component.decorations)
            )
            }
        }
    }

    /** The text style of [component]'s own lines, resolved from the inheritance-merged list. */
    @Composable
    private fun lineStyle(component: IRComponent): TextStyle {
        val inheritedMarkerFontSizeSp =
            com.styleconverter.runtime.core.variables.DynamicValueResolver
                .fontSizePxOf(LocalInheritedProperties.current)
        return runCatching {
            TextStyleApplier.extractTextStyle(
                component.properties, inheritedMarkerFontSizeSp)
        }.getOrDefault(TextStyle()).let { base ->
            // Wave 29 (lane MP) — the marker's LINE BOX, pinned to the
            // same one [PlaceholderContent] gives the item's own text.
            // Extraction leaves `lineHeight` Unspecified whenever no
            // `line-height` was declared, and the marker `Text` was the
            // only run in the runtime that then fell through to the
            // resolved FACE's natural metrics instead of the three-state
            // resolution every other run makes. A Row is as tall as its
            // tallest child, so a marker box taller than the item's
            // pinned box became the ROW's height: measured +2.75px on
            // EVERY row of css3-counter-styles-007 (34px pitch vs web's
            // 31–32 and iOS's 31), accumulating to a 920px capture
            // against web's 885. See ListMarkerLineBox for the
            // on-device isolation. Resolved HERE, beside the
            // colour and the font, so both marker call sites below share
            // one resolution and the CompositionLocals are read once.
            base.copy(lineHeight = ListMarkerLineBox.resolve(
                declaredLineHeight = base.lineHeight,
                fontSize = base.fontSize,
                declaredNormal = com.styleconverter.runtime.typography
                    .LineHeightNormal.isDeclaredNormal(component.properties),
                wptCapture = LocalWptCaptureMode.current,
                composedWpt = LocalWptComposedMode.current))
        }
    }

    /**
     * Wave 60 (floats) — [component] around floats, or false and nothing drawn. A host places its children
     * (FloatFlowLayout); a block beside a float of its parent hands the band on to its own children, or gives each
     * of its lines the room there is.
     */
    @Composable
    private fun FloatFlow(component: IRComponent, style: TextStyle, ink: Color?, listItem: @Composable (Int, IRComponent) -> Unit): Boolean {
        if (!LocalWptComposedMode.current) return false
        val slot = com.styleconverter.runtime.layout.LocalFloatBand.current?.takeIf { it.id == component.id }
        val beside = slot?.beside == true
        if (!component.flowsAroundFloats && !beside) return false
        val children = component.children.orEmpty()
        if (!component.flowsAroundFloats) {
            val runs = com.styleconverter.runtime.layout.FloatFlowItems.lineRuns(component)
            if (children.isEmpty() || runs != null || !component._text.isNullOrBlank()) {
                // The bold and slanted ranges of a plain text become members (TextStyledRuns), as they are in a sentence.
                val line = if (component.textStyles.isNullOrEmpty()) component else androidx.compose.runtime.remember(component) {
                    com.styleconverter.runtime.typography.inline.TextStyledRuns.applied(
                        if (children.isEmpty() && runs == null) component.copy(runs = listOf(com.styleconverter.runtime.core.ir.IRRun(text = component._text))) else component) }
                val plan = InlineRunPlan.resolve(line.runs ?: runs, line.children)
                    ?: if (children.isEmpty()) InlineRunPlan.Plan(listOf(InlineRunPlan.Entry.Text(component._text.orEmpty())), emptyList()) else return false
                return LinesOfPieces(line, plan, style, ink, slot)
            }
        }
        // §8.3.1: the margins are counted as if the floats were not there; what leaves through an edge is this box's already.
        val within = com.styleconverter.runtime.spacing.UaBlockEdgeContext.above(component,
            com.styleconverter.runtime.spacing.UaBlockEdgeContext.LocalListDepth.current).inside(component)
        val hoist = LocalBlockCollapsePlan.current
        val items = androidx.compose.runtime.remember(component, hoist, within) {
            val down = com.styleconverter.runtime.layout.FloatFlowHost.inheritable(component.properties)
            val sides = children.map { com.styleconverter.runtime.spacing.BlockMarginRun.sides(it, component, within) }
            val (first, last) = sides.indexOfFirst { it != null } to sides.indexOfLast { it != null }
            children.mapIndexed { i, child ->
                val kind = com.styleconverter.runtime.layout.FloatFlowItems.kind(child, component, down)
                (kind as? com.styleconverter.runtime.layout.FloatItem.Kind.Below)?.let { com.styleconverter.runtime.PropertyTracker.logOnce(
                    "float-flow:${it.reason}:${child.id}", "a block beside a float stands below it: ${it.reason}") }
                com.styleconverter.runtime.layout.FloatFlowChild(child, kind, rtl = com.styleconverter.runtime.layout.FloatFlowItems.isRtl(down), hangsMarker = com.styleconverter.runtime.layout.FloatFlowItems.showsMarker(child, component, down), margins = sides[i]?.let {
                    it.copy(topPx = if (i == first) hoist?.override(i)?.topPx ?: it.topPx else it.topPx,
                        bottomPx = if (i == last) hoist?.override(i)?.bottomPx ?: it.bottomPx else it.bottomPx) })
            }
        }
        val slots = androidx.compose.runtime.remember(component) {
            val out = items.map { it.kind == com.styleconverter.runtime.layout.FloatItem.Kind.Block && com.styleconverter.runtime.layout.FloatFlowItems.handsOut(it.component) }
            val near = com.styleconverter.runtime.layout.FloatReach.beside(items, out)
            children.mapIndexed { i, child -> com.styleconverter.runtime.layout.FloatBandSlot(child.id, beside || near[i],
                handsOut = out[i], always = out[i] && com.styleconverter.runtime.layout.FloatFlowHost.isLine(child)) }
        }
        com.styleconverter.runtime.layout.FloatFlowLayout(component.id, items, slots, slot,
            fills = com.styleconverter.runtime.layout.KnownWidth.Local.current,
            hangs = slot?.handsOut != true && com.styleconverter.runtime.layout.HungFloats.hangs(component)) { i ->
            val item = items[i]
            Box(com.styleconverter.runtime.layout.position.StickyPage.order(children[i]), propagateMinConstraints = true) {
                val isFloat = item.kind is com.styleconverter.runtime.layout.FloatItem.Kind.Float
                if ((item.kind as? com.styleconverter.runtime.layout.FloatItem.Kind.Below)?.reason == "marker") listItem(i, children[i])
                else CompositionLocalProvider(
                    // A float is as wide as its content, and this layout places it.
                    LocalSelfAlignmentHandled provides isFloat,
                    com.styleconverter.runtime.layout.LocalFloatBand provides slots[i],
                    com.styleconverter.runtime.spacing.BlockMarginCollapse.LocalCollapsedMargin provides
                        item.margins?.let { com.styleconverter.runtime.spacing.CollapsedMargin(0f, 0f, ownsBands = it.ownsBands) },
                ) { if (item.hangsMarker) listItem(i, children[i]) else RenderComponent(children[i]) }
            }
        }
        return true
    }

    /** Wave 60, round 3 — [component]'s text and boxes on shared lines (LinePieces), or false and nothing drawn.
     *  [band]: the floats beside the block, for lines that are shorter than it. */
    @Composable
    private fun LinesOfPieces(component: IRComponent, plan: InlineRunPlan.Plan, style: TextStyle, ink: Color?,
                              band: com.styleconverter.runtime.layout.FloatBandSlot? = null): Boolean {
        if (!LocalWptComposedMode.current || com.styleconverter.runtime.layout.KnownWidth.InColumns.current || plan.unreferenced.isNotEmpty()) return false
        val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
        val lines = com.styleconverter.runtime.typography.inline.LinePieces
        val pieces = androidx.compose.runtime.remember(component, rtl) { lines.of(plan, component.children.orEmpty(), component.properties, rtl, always = band != null) } ?: return false
        val own = lines.wordProperties(component.properties)
        val decorations = com.styleconverter.runtime.typography.DecorationWire.runLines(component.decorations, component.id)
        com.styleconverter.runtime.typography.inline.PieceLines(
            pieces, com.styleconverter.runtime.layout.boxLineStrut(style),
            anchor = com.styleconverter.runtime.layout.BoxLine.anchor(component.properties, rtl),
            indent = (style.textIndent?.firstLine?.let { if (it.isSp) it.value else 0f } ?: 0f) * androidx.compose.ui.platform.LocalDensity.current.density, rtl = rtl,
            justify = ValueExtractors.extractKeyword(component.properties.lastOrNull { it.type == "TextAlign" }?.data)?.uppercase() == "JUSTIFY",
            band = band,
            // Wave 60, round 5: `text-overflow` of a line that does not wrap, and the last line of a clamp.
            ellipsis = if (band != null) null else androidx.compose.runtime.remember(component) {
                com.styleconverter.runtime.typography.inline.LineEllipsis.rule(component.properties) },
            word = { PlaceholderContent(name = it.text, textColor = ink, rawText = it.text, decorations = decorations,
                properties = if ((it.level % 2 == 1) == rtl) own else lines.directed(own, !rtl)) },
        ) { piece ->
            CompositionLocalProvider(LocalSelfAlignmentHandled provides true) {
                val box = piece.box!!
                RenderComponent(if (piece.isAtom) box.copy(properties = lines.shifted(box.properties)) else androidx.compose.runtime.remember(piece) { com.styleconverter.runtime.typography.inline.LinePieceBox.boxed(box, component.properties, component.lang) })
            }
        }
        return true
    }

    /** Wave 60 (U10) — [component]'s children on lines of boxes (BoxLine), or false and
     *  nothing drawn. [packed]: InlineFlowLayout has these boxes, at the start of the line. */
    @Composable
    private fun BoxLines(component: IRComponent, config: DisplayConfig?, packed: Boolean, style: TextStyle,
                         child: @Composable (Int, IRComponent) -> Unit): Boolean {
        val children = component.children.orEmpty()
        if (!LocalWptComposedMode.current || com.styleconverter.runtime.layout.KnownWidth.InColumns.current || (config != null && config.type != DisplayType.BLOCK && config.type != DisplayType.INLINE)) return false
        val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
        val anchor = com.styleconverter.runtime.layout.BoxLine.anchor(component.properties, rtl)
        if (packed && anchor == 0f) return false
        // The words and boxes of a vertical line are placed by VerticalBoxLineLayout.
        if (com.styleconverter.runtime.layout.BoxLine.isVertical(component.properties)) return false
        val groups = androidx.compose.runtime.remember(component) {
            val inFlow = children.indices.filter { !isOutOfFlowChild(children[it].properties) }
            com.styleconverter.runtime.layout.BoxLine.groups(inFlow.map(children::get))
                ?.map { it.copy(indices = it.indices.map(inFlow::get)) }
        } ?: return false
        val spaces = com.styleconverter.runtime.layout.InlineAtomSpacing.after(children)
        val strut = com.styleconverter.runtime.layout.boxLineStrut(style)
        // The line gives a native control its place: no line space of its own (LocalInlineAtomRunMember).
        val controls = androidx.compose.runtime.remember(component) { children.map(com.styleconverter.runtime.layout.BoxLine::control) }
        com.styleconverter.runtime.layout.BoxLineLayout(
            groups = groups,
            marks = children.mapIndexed { i, c -> com.styleconverter.runtime.layout.BoxLineMark(
                com.styleconverter.runtime.layout.BoxLine.align(c), spaces[i],
                com.styleconverter.runtime.layout.BoxLine.isBreak(c), com.styleconverter.runtime.layout.BoxLine.raise(c, strut),
                com.styleconverter.runtime.layout.BoxLine.isTextual(c), controls[i], com.styleconverter.runtime.layout.BoxLine.standsOnEdge(c),
                com.styleconverter.runtime.spacing.NegativeSideMargin.pull(c.properties)) },
            strut = strut,
            anchor = anchor,
            unbroken = com.styleconverter.runtime.layout.BoxLine.staysWhole(component.properties, LocalInheritedProperties.current),
        ) {
            children.forEachIndexed { i, c ->
                val control = controls[i]
                Box(com.styleconverter.runtime.layout.position.StickyPage.order(c).then(if (control == null) Modifier else Modifier.padding(start = control.start.dp, end = control.end.dp))) {
                    CompositionLocalProvider(LocalSelfAlignmentHandled provides com.styleconverter.runtime.layout.BoxLine.hugs(c),
                        com.styleconverter.runtime.layout.LocalInlineAtomRunMember provides
                            (control != null || com.styleconverter.runtime.layout.LocalInlineAtomRunMember.current)) { child(i, c) }
                }
            }
        }
        return true
    }

    /**
     * Install a [com.styleconverter.runtime.lists.RowPitchAccumulator] for
     * [content], or emit [content] verbatim when there is none.
     *
     * Wave 30 (lane 3, fix B3). The null arm is not an optimisation: it
     * keeps the COMPOSITION SHAPE of every non-composed-WPT path
     * byte-identical (no extra provider node per block child), which is
     * the same discipline the collapse-plan provider a few lines above
     * follows.
     */
    @Composable
    private fun ProvidingRowPitch(
        accumulator: com.styleconverter.runtime.lists.RowPitchAccumulator?,
        content: @Composable () -> Unit
    ) {
        if (accumulator == null) content()
        else CompositionLocalProvider(
            com.styleconverter.runtime.lists.LocalRowPitchAccumulator provides accumulator,
            content = content
        )
    }

    /**
     * The `::marker` a box generates from its OWN `display: list-item`
     * (css-lists-3 §3.1) — wave 30, lane 3 (fix B1). Twin of iOS's
     * `ComponentRenderer.ownListMarker`.
     *
     * The gate, the four predicates behind it and the MEASURED reason
     * `outside` is excluded all live in
     * [com.styleconverter.runtime.lists.ListItemMarkerGate]; this function
     * is only the paint.
     *
     * ## Why a LEADING LINE BOX and not a row
     * css-lists-3 §3.1 generates the ::marker as the item's first child and
     * §3.5 (`list-style-position: inside`) makes it the FIRST INLINE
     * BOX. The item's own in-flow content on all three runtimes is
     * BLOCK-level ([PlaceholderContent] for text, a Column of children
     * otherwise), so the marker can never share a line with it and owns a
     * line box of its own at the top of the item's content — which is
     * exactly what the web runtime produces (`1.` on one line, `text` on
     * the next, ink rows 46–65 / 76–82 of the live
     * change-list-style-position-003 web capture). (Wave 56, R1: no longer
     * for an item that holds only text. Its container is a Box, so this line
     * and the text were painted on top of each other; the reference has them
     * on ONE line — ListMarkerLinePlacement.) It is NOT an overlay:
     * an overlay reports zero size and would leave the item's block
     * content 20px too high, which is the current defect. It is NOT a Row
     * either: a Row would put the marker BESIDE the item's content, which
     * neither the browser nor web does for block content.
     *
     * The `Box` is height-pinned to the resolved line box rather than
     * wrapping the glyph, so an item whose marker resolves through a
     * fallback face with a taller natural line cannot stretch its own
     * content down — the same rule [ListMarkerLineBox] imposes on the
     * marker rows.
     */
    /**
     * Wave-52 closing gate — does this `<li>` still generate the marker the
     * parent loop is about to paint? Yes unless its OWN authored `display`
     * is not list-item (css-lists-3 §3.1: the marker follows the box, not
     * the tag — see ListItemMarkerGate.displayTakesMarkerAway for the
     * measured carrier, css-lists/counter-reset-reversed-nested). A BAKED
     * `meta.markerText` keeps the marker regardless: the extractor only
     * bakes one the browser really generated, and RenderListItemMarker
     * lets it win outright (wave 27). Plain function, consulted once per
     * `<li>` child and only under a list container.
     */
    private fun liKeepsItsMarker(child: IRComponent): Boolean =
        child.markerText != null ||
            !com.styleconverter.runtime.lists.ListItemMarkerGate
                .displayTakesMarkerAway(child.properties.map { it.type to it.data })

    /** Wave 60, round 3 — `list-style: none`, the menu of nearly every page: no marker, so its margins collapse like a block's. */
    private fun isPlainItem(item: IRComponent, list: IRComponent): Boolean {
        fun word(type: String) = ValueExtractors.extractKeyword(
            (item.properties.lastOrNull { it.type == type } ?: list.properties.lastOrNull { it.type == type })?.data)?.lowercase()
        return item.markerText == null && word("ListStyleType") == "none" && (word("ListStyleImage") ?: "none") == "none"
    }

    /** Wave 56 (R1) — the own marker a text-only list item paints on its text's line. */
    private fun ownMarkerPrefix(component: IRComponent): String =
        com.styleconverter.runtime.lists.ListMarkerLinePlacement.sameLinePrefix(
            component._tag, component._text, !component.children.isNullOrEmpty(),
            component.properties.map { it.type to it.data })

    /** Wave 59 (L6) — [text], and the triangle of a `<summary>` where the item has one. */
    @Composable
    private fun WithDisclosureTriangle(component: IRComponent, textColor: Color?, text: @Composable () -> Unit) =
        com.styleconverter.runtime.lists.DisclosureTriangle.Line(
            marker = com.styleconverter.runtime.lists.ListItemMarkerGate
                .ownMarkerText(component.properties.map { it.type to it.data }),
            prefix = ownMarkerPrefix(component),
            fontSizePx = com.styleconverter.runtime.core.variables.DynamicValueResolver
                .fontSizePxOf(component.properties) ?: 16f,
            color = textColor
                ?: runCatching { TextStyleApplier.extractTextColor(component.properties) }.getOrNull()
                ?: defaultTextInk(LocalWptCaptureMode.current, DEFAULT_TEXT_COLOR),
            text = text)

    /** Wave 57 (L4 U5) — hands [RubyLine] the renderer's own label for the bases and the readings. */
    @Composable
    private fun RenderRubyLine(
        component: IRComponent,
        line: com.styleconverter.runtime.typography.ruby.RubyPairs.Line,
        textColor: Color?,
    ) {
        val pairs = com.styleconverter.runtime.typography.ruby.RubyPairs
        // The merged list's size is this block's own computed size when it (or
        // an ancestor) declares one, else the 16px default.
        val basePx = com.styleconverter.runtime.core.variables.DynamicValueResolver
            .fontSizePxOf(component.properties) ?: 16f
        val declared = component.properties.any { it.type == "FontSize" }
        val readingPx = pairs.readingSize(basePx, declared)
        val ink = textColor
            ?: runCatching { TextStyleApplier.extractTextColor(component.properties) }.getOrNull()
            // The ink every run without a colour takes; the underline needs it spelled out.
            ?: defaultTextInk(LocalWptCaptureMode.current, DEFAULT_TEXT_COLOR)
        com.styleconverter.runtime.typography.ruby.RubyLine(
            line, basePx, readingPx, ink,
            base = { PlaceholderContent(it, ink, pairs.baseProperties(component.properties), rawText = it) },
            reading = {
                // An ancestor's line stays under the bases: Chrome draws none under a
                // reading (the `rt` entry of DecorationPropagation's atomic tags).
                CompositionLocalProvider(com.styleconverter.runtime.typography
                    .DecorationPropagation.LocalReceived provides emptyList()) {
                    PlaceholderContent(it, ink, pairs.readingProperties(component.properties, readingPx), rawText = it)
                }
            },
        )
    }

    @Composable
    private fun RenderOwnListMarker(component: IRComponent, textColor: Color?) {
        val pairs = component.properties.map { it.type to it.data }
        // Wave 56 (R1) — an `<li>` whose content starts with a block box: the
        // list resolved its marker and handed it down, for this same line.
        val handed = com.styleconverter.runtime.lists.LocalHandedListMarker.current
            ?.takeIf { it.itemId == component.id }
        if (handed == null) {
            if (!com.styleconverter.runtime.lists.ListItemMarkerGate
                    .rendersOwnLeadingMarker(component._tag, pairs)) return
            // Wave 56 (R1) — marker and text are one line: the leaf text paints it.
            if (ownMarkerPrefix(component).isNotEmpty()) return
        }
        val config = handed?.config ?: com.styleconverter.runtime.lists.ListItemMarkerGate
            .ownMarkerConfig(pairs)
        val marker = handed?.text ?: com.styleconverter.runtime.lists.ListItemMarkerGate
            .ownMarkerText(pairs)
        // The marker inherits from its originating element (css-lists-3
        // §3.2) — which HERE is the component itself, not a container, so
        // this is the one marker call site with the exact font the browser
        // would use (the honest-scope gap ListMarkerTextStyle documents for
        // the row path does not apply).
        val inheritedFontSizeSp = com.styleconverter.runtime.core.variables
            .DynamicValueResolver.fontSizePxOf(LocalInheritedProperties.current)
        val baseStyle = runCatching {
            TextStyleApplier.extractTextStyle(component.properties, inheritedFontSizeSp)
        }.getOrDefault(TextStyle())
        val lineBox = ListMarkerLineBox.resolve(
            declaredLineHeight = baseStyle.lineHeight,
            fontSize = baseStyle.fontSize,
            declaredNormal = com.styleconverter.runtime.typography
                .LineHeightNormal.isDeclaredNormal(component.properties),
            wptCapture = LocalWptCaptureMode.current,
            composedWpt = LocalWptComposedMode.current
        )
        val markerStyle = com.styleconverter.runtime.lists.ListMarkerOwnStyle.applied(ListMarkerTextStyle.forItem(
            baseStyle.copy(lineHeight = lineBox),
            textColor ?: runCatching {
                TextStyleApplier.extractTextColor(component.properties)
            }.getOrNull()
        ), component)
        val density = androidx.compose.ui.platform.LocalDensity.current
        val markerFontSizePx = with(density) {
            (if (markerStyle.fontSize != TextUnit.Unspecified) markerStyle.fontSize
            else ListMarkerLineBox.DEFAULT_FONT_SIZE_SP.sp).toPx()
        }
        // Unspecified line box ⇒ no height pin, i.e. the declared-`normal`
        // state where the face's own metrics ARE the CSS answer — the same
        // three-state resolution every other run in the runtime makes.
        val lineBoxModifier =
            if (lineBox != TextUnit.Unspecified)
                Modifier.height(with(density) { lineBox.toDp() })
            else Modifier
        Box(modifier = lineBoxModifier, contentAlignment = Alignment.CenterStart) {
            Text(
                // Wave 34 (lane F1) — the ::marker run is exactly where the
                // non-Latin counter systems paint (css-counter-styles-3 §6
                // `armenian` / `arabic-indic` / `bengali` / `cambodian`), so
                // the per-script fallback spans have to reach THIS Text and
                // not only the item's own content. Identity outside WPT
                // capture and for any Latin/ASCII marker ("1.", "•").
                text = com.styleconverter.runtime.typography.font
                    .ScriptFallbackFonts.annotate(marker, LocalWptCaptureMode.current),
                style = markerStyle,
                // Shrink-to-fit ::marker box (css-lists-3 §3.5) — the same
                // fix B2 puts on the two row call sites.
                softWrap = false,
                modifier = com.styleconverter.runtime.lists.ListMarkerSymbol.paint(
                    type = config.listStyleType,
                    markerText = marker,
                    fontSizePx = markerFontSizePx,
                    color = markerStyle.color.takeOrElse {
                        androidx.compose.material3.LocalContentColor.current
                    }
                )
            )
        }
    }

    /**
     * Wave 58 (L9 U5): renders [component] with its own outside marker and
     * returns true, or returns false when it has none (OwnOutsideMarker). The
     * marker goes through [RenderListItemMarker], the `<li>` path, so the two
     * cannot differ in font, symbol or gap.
     */
    @Composable
    private fun RenderWithOwnOutsideMarker(component: IRComponent, itemModifier: Modifier): Boolean {
        // The item's own render, inside the hang below.
        if (com.styleconverter.runtime.lists.LocalHungOwnMarker.current == component.id) return false
        if (component.properties.none { it.type == "Display" }) return false
        val inherited = LocalInheritedProperties.current
        val merged = mergeInherited(component.properties, inherited)
        val rtl = androidx.compose.ui.platform.LocalLayoutDirection.current ==
            androidx.compose.ui.unit.LayoutDirection.Rtl
        val insets = com.styleconverter.runtime.lists.OwnOutsideMarker
            .insetsFor(component, merged, rtl) ?: return false
        // The marker inherits from its element, which is the item itself.
        val style = runCatching {
            TextStyleApplier.extractTextStyle(merged,
                com.styleconverter.runtime.core.variables.DynamicValueResolver.fontSizePxOf(inherited))
        }.getOrDefault(TextStyle())
        val lineBox = ListMarkerLineBox.resolve(
            declaredLineHeight = style.lineHeight,
            fontSize = style.fontSize,
            declaredNormal = com.styleconverter.runtime.typography.LineHeightNormal.isDeclaredNormal(merged),
            wptCapture = LocalWptCaptureMode.current,
            composedWpt = LocalWptComposedMode.current)
        CompositionLocalProvider(
            com.styleconverter.runtime.lists.LocalHungOwnMarker provides component.id
        ) {
            // `ul` only selects the resolver's disc base, the initial value.
            // TODO: a run of numbered own items restarts at 1 in every item; the
            // wire carries no ordinal for them (none in the corpus has siblings).
            RenderListItemMarker(component, index = 0, parentTag = "ul",
                parentListPairs = inherited.map { it.type to it.data },
                textColor = runCatching { TextStyleApplier.extractTextColor(merged) }.getOrNull(),
                inheritedTextStyle = style.copy(lineHeight = lineBox),
                own = insets, ownModifier = itemModifier)
        }
        return true
    }

    /**
     * Render a `<li>` child with its own synthesised marker. Compose has
     * no `::marker` pseudo, so we emit a Row(Text(marker) +
     * RenderComponent(child)). Marker counter uses the 1-based index from
     * the parent's children list — fine for the basic css-counter-styles
     * tests where the IR matches the source `<li>` ordering verbatim.
     *
     * Wave 24 (lane LF, B-RC3 parts 1+2): the marker family is resolved
     * PER ITEM through [ListStyleExtractor.resolveMarkerConfig] — UA
     * default from [parentTag], then the parent's (inheritance-merged)
     * declarations, then the item's OWN. It routes through
     * [StyleListApplier.getMarker], so the whole counter-style table
     * (decimal-leading-zero, upper-roman, armenian, hebrew, the kana
     * sets, …) is now reachable from the renderer instead of only
     * `•` / `n.`.
     *
     * Wave 28 (lane MC): `list-style-position` now CHANGES the placement
     * instead of only being resolved and carried. An `inside` marker on an
     * item with no in-flow text is painted INSIDE the item's box, through
     * a zero-size overlay that cannot move or resize it — css-lists-3 §3.5
     * makes it the item's first inline box. Everything else keeps the Row.
     *
     * Wave 52 (lane L6, T5): an `outside` marker now HANGS in the item's
     * margin area (css-lists-3 §3.5) through
     * [com.styleconverter.runtime.lists.ListMarkerOutsideHang] — the item
     * is laid out as if it had no marker and the marker is placed at
     * x = −(markerWidth + gap), so the item's content edge no longer moves
     * by `markerWidth + gap` (measured +18 px on counter-suffix /
     * counter-list-item-2). Staged as a device A/B (seam-1.patch).
     *
     * STILL DEFERRED — an `inside` marker on an item that DOES have text
     * still displaces that item's box (the Row below), and the gap is
     * ListMarkerSuffixGap's stand-in (wave 55: 0 after a U+3001 suffix,
     * else [ListMarkerRow.gapDp]) rather than the UA's per-counter-style
     * marker padding.
     */
    @Composable
    private fun RenderListItemMarker(
        child: IRComponent,
        // Wave 43 (lane V4): the 0-based getMarker input, already bridged
        // through ListOrdinal.markerIndex at both call sites — the HTML
        // ordinal minus one (`<ol start>`/`<li value>` aware), NOT the raw
        // child position it was before wave 43.
        index: Int,
        parentTag: String?,
        parentListPairs: List<Pair<String, kotlinx.serialization.json.JsonElement?>>,
        textColor: Color?,
        // Wave 27 (lane NMARK, B-RC8) — the CONTAINER's inheritance-merged
        // text style, resolved by the caller at the same place it resolves
        // `textColor` so the two can never come from different property
        // lists. css-lists-3 §3.1.1: the marker inherits from its originating
        // element, so this is the marker's font. Narrowed to the
        // character-level fields by ListMarkerTextStyle.forItem below.
        inheritedTextStyle: TextStyle,
        // Wave 58 (L9 U5): set when the item is marked by its own `display`.
        own: com.styleconverter.runtime.lists.OwnOutsideMarker.Insets? = null,
        ownModifier: Modifier = Modifier
    ) {
        // Resolve the item's OWN marker config. Null only if the caller's
        // isListParent gate and uaMarkerDefault ever disagreed — render
        // the child bare rather than guess a marker.
        // Wave 63: the marker sticks with its item (css-lists-3 §3.5), so the page moves a box round both.
        val held = com.styleconverter.runtime.layout.position.StickyPage.slot(child)
        if (held != null) {
            com.styleconverter.runtime.layout.position.StickyPage.Held(held) {
                Box((com.styleconverter.runtime.page.PageReach.Local.current?.on(child.id, held::under) ?: Modifier).then(held.modifier), propagateMinConstraints = true) {
                    RenderListItemMarker(child, index, parentTag, parentListPairs, textColor, inheritedTextStyle, own, ownModifier)
                }
            }
            return
        }
        // And so it is drawn with it (StickyTurns).
        val later = if (com.styleconverter.runtime.layout.position.StickyPage.Local.current == null) null
            else com.styleconverter.runtime.layout.position.PaintedLater.Local.current?.of(child.id)
        if (later != null) {
            CompositionLocalProvider(com.styleconverter.runtime.layout.position.PaintedLater.Local provides null) {
                Box(later.recording(child.id), propagateMinConstraints = true) {
                    RenderListItemMarker(child, index, parentTag, parentListPairs, textColor, inheritedTextStyle, own, ownModifier)
                }
            }
            return
        }
        val listConfig = ListStyleExtractor.resolveMarkerConfig(
            parentTag,
            parentListPairs,
            child.properties.map { it.type to it.data }
        )
        // Wave 27 (lane CBAKE): a BAKED marker wins outright. `meta.markerText`
        // is the extractor's full css-counter-styles-3 §6 resolution — the
        // counter style AND the `<ol start>` ordinal, neither of which
        // [ListStyleExtractor.resolveMarkerConfig] can see — so re-deriving
        // it here could only be worse. Absent ⇒ the local table, unchanged.
        val marker = child.markerText
            ?: listConfig?.let { StyleListApplier.getMarker(index, it) } ?: ""
        // Wave 56 (L4 U4): a `<string>` marker carries its own spaces, so neither
        // placement below adds the suffix stand-in gap (ListMarkerSuffixGap).
        val markerIsString = listConfig?.listStyleType ==
            com.styleconverter.runtime.lists.ListStyleType.CUSTOM
        if (marker.isEmpty()) {
            // `list-style-type: none` (and the no-config guard). The
            // browser generates NO marker box at all — css-lists-3 §3.1:
            // "none: the item has no marker" — so the content must start
            // at the item's own content edge. The pre-wave-24 code still
            // emitted Text(" ") + 4dp padding here, shifting every
            // `none` item right by a space-plus-4dp (live fixture:
            // change-list-style-type-001's "square to none" rows).
            RenderComponent(child)
            return
        }
        val sticks = com.styleconverter.runtime.layout.position.StickyPage.sticks(child)
        // Wave 58 (L15 U3) — text, then blocks: the marker is on the text's line only.
        com.styleconverter.runtime.lists.InsideMarkerFirstLine
            .split(listConfig?.listStylePosition, child, marker, parentListPairs)?.let {
                RenderComponent(it)
                return
            }
        // Wave 56 (R1) — an `inside` marker in front of a block box stands on a
        // line of its own INSIDE the item (ListMarkerLinePlacement rule 2), so
        // the item paints it, as its first line box (RenderOwnListMarker).
        val lines = com.styleconverter.runtime.lists.ListMarkerLinePlacement
        if (listConfig != null && (lines.ownsFirstLine(listConfig.listStylePosition, child) ||
                sticks && lines.startsWithBlock(listConfig.listStylePosition, child))) {
            CompositionLocalProvider(
                com.styleconverter.runtime.lists.LocalHandedListMarker provides
                    com.styleconverter.runtime.lists.HandedListMarker(child.id, marker, listConfig)
            ) { RenderComponent(child) }
            return
        }
        // Wave 28 (lane MC) — the marker's typography, hoisted so BOTH
        // placements below paint with one resolution rather than two.
        val markerStyle = com.styleconverter.runtime.lists.ListMarkerOwnStyle.applied(
            ListMarkerTextStyle.forItem(inheritedTextStyle, textColor), child)
        // Wave 29 (lane MP) — the marker's own TextLayoutResult, the line
        // count [ListMarkerLineBox.snap] needs. A marker token never wraps
        // in the corpus, but the count is READ rather than assumed: an
        // assumed 1 would silently mis-size the one document that ever
        // wraps one, and the item's snap reads it too.
        val markerLayout = androidx.compose.runtime.remember {
            androidx.compose.runtime.mutableStateOf<androidx.compose.ui.text.TextLayoutResult?>(null)
        }
        // The snap itself, built once per marker: the resolved CSS line box
        // in px (Unspecified ⇒ 0f ⇒ no modifier — the declared-`normal`
        // state, where the face's natural box IS the CSS answer), and the
        // composed-WPT gate that keeps every other capture path
        // byte-identical. Density is read here because a Modifier factory
        // is not a composable scope.
        val markerSnapDensity = androidx.compose.ui.platform.LocalDensity.current
        // Wave 30 (lane 3, fix B3) — the residual carrier the snap rounds
        // its ACCUMULATED position against. Null outside composed WPT (no
        // provider is installed there), which is exactly the isolated
        // per-row rounding every other capture path keeps.
        val markerRowPitch = com.styleconverter.runtime.lists
            .LocalRowPitchAccumulator.current
        // Wave 47 (lane Z5) — the marker's resolved CSS line box in px,
        // HOISTED from the snap call below so the row-alignment decision
        // (`aligns`, inside the Row) can read the same number: 0f is the
        // declared-`normal` / no-box state where the snap is inert and the
        // faces' real metrics rule the line.
        val markerRefLineBoxPx = if (markerStyle.lineHeight != TextUnit.Unspecified)
            with(markerSnapDensity) { markerStyle.lineHeight.toPx() } else 0f
        // Wave 58 (L15 U11) — an `inside` counter marker is the first word of the text.
        val inText = com.styleconverter.runtime.lists.InsideMarkerText
        inText.join(listConfig, child, parentListPairs, sticks = sticks)?.let { joined ->
            inText.OnRowGrid(child.id, markerRefLineBoxPx, markerRowPitch) { RenderComponent(joined) }
            return
        }
        // Wave 47 (lane Z5) — is the marker row on ONE snapped line grid?
        // True exactly when the marker snap below is ACTIVE (composed WPT
        // + a resolvable CSS box), which is also when the item's own run
        // takes `composedLineBoxSnap` onto the same calibrated box — one
        // ListMarkerLineBox.resolve, one grid. Read by alignsByBaseline
        // below: two same-grid boxes stack by their tops (css-inline-3
        // §4.2 — the line box position is the block grid's), because
        // baseline-aligning them re-derives the row from claims the two
        // Texts deliver through DIFFERENT channels (measure-result direct
        // vs wrapper-propagated with the FIX-4 layer folded in — the
        // measured +1px/row of the wave-46 Rule-43 family; the full probe
        // table lives on ListMarkerRow.alignsByBaseline).
        val markerSharesSnappedLineGrid =
            LocalWptComposedMode.current && markerRefLineBoxPx > 0f
        val markerLineBoxSnapModifier = if (LocalWptComposedMode.current) {
            ListMarkerLineBox.snap(
                refLineBoxPx = markerRefLineBoxPx,
                lineCount = { markerLayout.value?.lineCount ?: 0 },
                // Keyed by the ITEM's IR id: stable across measure passes
                // (the idempotence the accumulator's ordering contract
                // depends on) and unique per row within a capture.
                prefixExactPx = { exact ->
                    markerRowPitch?.prefixFor(child.id, exact) ?: 0f
                }
            )
        } else Modifier
        // Wave 58 (L9 U8): `line-height: normal` has no box to snap into, but a
        // triangle from a symbol face must not outgrow the item's own line.
        val markerFaceLine = if (LocalWptComposedMode.current && markerRefLineBoxPx <= 0f &&
            com.styleconverter.runtime.lists.ListMarkerFaceLine.isShape(marker)) {
            val measurer = androidx.compose.ui.text.rememberTextMeasurer()
            val face = androidx.compose.runtime.remember(markerStyle) { measurer.measure("x", markerStyle) }
            com.styleconverter.runtime.lists.ListMarkerFaceLine
                .modifier(face.size.height, Math.round(face.firstBaseline))
        } else Modifier
        // Wave 39 (lane A1) — the ::marker's half of FIX 4. The item's own
        // text run gets a draw-time glyph translation in PlaceholderContent
        // that lands its baseline where Chromium puts it inside the line box
        // (see [HalfLeadingBaseline]); that translation is LAYOUT-NEUTRAL, so
        // the Row keeps aligning marker and item on the UNMOVED layout
        // baseline while only the item's INK descends. Left alone, the marker
        // would therefore sit 1px above its own item — a divergence this
        // renderer does not have today, and one css-lists-3 §3.5 forbids
        // outright (the marker IS the item's first inline box; they share one
        // line, one baseline). So the marker takes the identical correction,
        // computed from ITS resolved box and ITS measured layout — the same
        // "marker and item must not be able to disagree about the line they
        // share" rule ListMarkerLineBox states for the height half.
        //
        // Composed WPT only (same gate as the snap above) and inert whenever
        // the marker declares no CSS box or its layout has not settled, so
        // every other capture path is byte-identical.
        val markerHalfLeadingCompensation = if (LocalWptComposedMode.current) {
            Modifier.graphicsLayer {
                val ml = markerLayout.value
                // `toPx()` THROWS on a non-Sp TextUnit, so both conversions
                // are guarded by `isSp` — an Em-valued style resolves to the
                // browser default size / to "no CSS box", both of which the
                // helper already treats as nothing-to-correct.
                translationY = if (ml == null || ml.lineCount <= 0) 0f
                else com.styleconverter.runtime.typography.SystemFaceLine.deltaY(
                    ml,
                    fontSizePx = if (markerStyle.fontSize.isSp) markerStyle.fontSize.toPx()
                        else ListMarkerLineBox.DEFAULT_FONT_SIZE_SP,
                    lineHeightPx = if (markerStyle.lineHeight.isSp)
                        markerStyle.lineHeight.toPx() else 0f,
                )
            }
        } else Modifier
        // Wave 30 (lane 3, fix B6) — the disc/circle/square SHAPE that
        // replaces the symbol glyph's ink. `Modifier` (a no-op) for every
        // numeric/alphabetic style and for every baked string that does
        // not match our own symbol table, so nothing but the three UA
        // symbols changes. Resolved once, shared by both placements below.
        val markerSymbolPaint = com.styleconverter.runtime.lists.ListMarkerSymbol.paint(
            type = listConfig?.listStyleType
                ?: com.styleconverter.runtime.lists.ListStyleType.DISC,
            markerText = marker,
            // The marker's own resolved size, bottoming out at the same
            // browser default `PlaceholderContent` uses when nothing up
            // the chain declared one (ListMarkerLineBox.DEFAULT_FONT_SIZE_SP).
            fontSizePx = with(markerSnapDensity) {
                (if (markerStyle.fontSize != TextUnit.Unspecified) markerStyle.fontSize
                else ListMarkerLineBox.DEFAULT_FONT_SIZE_SP.sp).toPx()
            },
            // A draw scope cannot read a CompositionLocal, so the ink the
            // glyph would have taken is resolved here — same three-step
            // fallback `Text` itself applies (explicit style colour, then
            // the ambient content colour).
            color = markerStyle.color.takeOrElse {
                androidx.compose.material3.LocalContentColor.current
            },
            // Wave 56 (L4 U5): the symbol box's width — a 17px hang or a 22px
            // inside advance at 16px (ListMarkerSymbolMetrics).
            hangsOutside = ListMarkerRow.hangsOutside(listConfig?.listStylePosition)
        )
        if (LocalWptComposedMode.current) {
            val emPx = if (markerStyle.fontSize.isSp) markerStyle.fontSize.value else ListMarkerLineBox.DEFAULT_FONT_SIZE_SP
            // Wave 60: `list-style-image` is the marker (ListMarkerPicture).
            val pictureUrl = com.styleconverter.runtime.lists.ListMarkerPicture.url(child, parentListPairs)
            val picture = androidx.compose.runtime.remember(pictureUrl) { pictureUrl?.let(com.styleconverter.runtime.lists.ListMarkerPicture::load) }
            if (picture != null && !child._text.isNullOrBlank()) {
                val face = com.styleconverter.runtime.lists.ListMarkerSymbolMetrics.of(emPx)
                val line = markerRefLineBoxPx / markerSnapDensity.density
                val baseline = face.ascent + if (line > 0f) (line - face.ascent - face.descent) / 2f else 0f
                val drop = com.styleconverter.runtime.lists.ListMarkerPicture.drop(picture.height.toFloat(), baseline)
                val inset = com.styleconverter.runtime.lists.InsideSymbolMarker.start(child)
                val inside = com.styleconverter.runtime.lists.InsideSymbolMarker.plan(listConfig, child,
                    (picture.width + com.styleconverter.runtime.lists.ListMarkerPicture.GAP).toFloat())
                val shown = @Composable {
                    androidx.compose.foundation.Image(picture, null, Modifier.size(picture.width.dp, picture.height.dp))
                }
                if (inset != null && (inside != null || ListMarkerRow.hangsOutside(listConfig?.listStylePosition))) {
                    com.styleconverter.runtime.lists.ListMarkerOutsideHang.Hang(
                        gapPx = with(markerSnapDensity) { (if (inside != null) -picture.width else com.styleconverter.runtime.lists.ListMarkerPicture.GAP).dp.roundToPx() },
                        alignsByBaseline = false,
                        insetStartPx = with(markerSnapDensity) { inset.x.roundToPx() },
                        insetTopPx = with(markerSnapDensity) { (inset.y + (baseline - picture.height).coerceAtLeast(0f).dp).roundToPx() },
                        modifier = ownModifier, marker = shown,
                        item = { RenderComponent(com.styleconverter.runtime.lists.ListMarkerPicture.lowered(inside?.item ?: child, drop)) })
                    return
                }
            }
            // Wave 60: a symbol inside the item stands on its first line, over its background (InsideSymbolMarker).
            com.styleconverter.runtime.lists.InsideSymbolMarker.advance(listConfig, marker, emPx)
                ?.let { com.styleconverter.runtime.lists.InsideSymbolMarker.plan(listConfig, child, it) }?.let { plan ->
                    Box(modifier = ownModifier) {
                        RenderComponent(plan.item)
                        Box(Modifier.absoluteOffset(plan.at.x, plan.at.y).then(ListMarkerRow.insideMarkerOverlay())) {
                            Text(marker, style = markerStyle, softWrap = false, onTextLayout = { markerLayout.value = it },
                                modifier = Modifier.then(markerSymbolPaint).then(markerLineBoxSnapModifier).then(markerHalfLeadingCompensation))
                        }
                    }
                    return
                }
        }
        // Does the item's principal box carry a first text baseline at
        // all? Drives BOTH wave-28 decisions (which placement, and — in
        // the row — whether a baseline claim is meaningful).
        val exposesBaseline = ListMarkerRow.itemExposesTextBaseline(child)
        // Wave 52 (lane L6, T7 native half) — an EMPTY item (no text, no
        // children, no generated content, no declared block size —
        // ListMarkerEmptyItem.isEmpty) does NOT take the zero-size overlay:
        // its inside marker is the only content of its one line box
        // (css-lists-3 §3.5, CSS 2.1 §10.6.3), so the Row below, where the
        // marker sizes the line, is that layout. Probed: the post-F-E
        // cssom items collapsed onto ONE row under the overlay.
        if (com.styleconverter.runtime.lists.ListMarkerEmptyItem.rendersInsideOverlay(
                listConfig?.listStylePosition, child)) {
            // Wave 28 (lane MC), defect 1 — `list-style-position: inside`
            // on an item with no in-flow content. css-lists-3 §3.5 makes
            // the marker the item's FIRST INLINE BOX: it lives INSIDE the
            // principal box, so it must not move that box. The Row below
            // did move it, and the live counter-styles items anchor an
            // absolutely positioned reference glyph to it
            // (css-position-3 §2.1), so the whole reference column
            // inherited the displacement — see ListMarkerRow's header
            // for the measured columns.
            //
            // The Box sizes itself from the item ALONE: the marker's
            // modifier reports a zero size (ListMarkerRow.insideMarkerOverlay),
            // which also retires the vertical half of the same defect —
            // a marker taller than a definite-height item can no longer
            // stretch it (css-sizing-3 §5.1).
            //
            // Marker drawn LAST = on top. In the browser an inside marker
            // paints above the item's own background (it is the item's
            // content) but BELOW its positioned descendants; we cannot
            // split those two layers here, and painting it on top keeps
            // an item with an opaque background from swallowing its
            // marker entirely. The remaining deviation needs the marker
            // and the positioned glyph to physically overlap, which the
            // css-lists geometry never does.
            Box {
                RenderComponent(child)
                // NO line-box snap here, deliberately (wave 29, lane MP).
                // This marker already reports a ZERO size, so the snap's
                // HEIGHT half would be inert — but its ½px re-centring
                // would still move the drawn glyph ~1px up against the
                // wave-28 overlay origin these tests were tuned on, and
                // this branch has no row whose pitch it could fix. The
                // scope of the lane is the ROW's extent.
                //
                // SKEPTIC CORRECTION (wave 29): omitting the snap here is
                // VERIFIED — an A/B build with `markerLineBoxSnapModifier`
                // forced off produced BYTE-IDENTICAL captures for all three
                // `list-style-position: inside` documents
                // (css3-counter-styles-101/102/103), so the snap really is
                // inert on this branch. What is NOT byte-identical is the
                // branch's ink, because `markerStyle` itself is a wave-29
                // output: the line-box pin above plus the three mechanics
                // fields and the family bottom-out in ListMarkerTextStyle
                // all reach this `Text` too. MEASURED against the wave-28
                // captures: 101 moved 262 px, 102 2112 px, 103 60 px (SSIM
                // +0.0002 / +0.0011 / +0.0002 — a marginal improvement, not
                // a wash by luck). Stated so a later lane re-tuning the
                // overlay origin knows this branch already moved once.
                Text(
                    // Wave 34 (lane F1) — per-script fallback spans, same
                    // rule as the other two ::marker call sites. This is the
                    // `list-style-position: inside` branch, i.e. the one the
                    // arabic-indic 101/102/103 documents actually take.
                    text = com.styleconverter.runtime.typography.font
                        .ScriptFallbackFonts.annotate(marker, LocalWptCaptureMode.current),
                    style = markerStyle,
                    // Wave 30 (lane 3, fix B2) — css-lists-3 §3.5 makes the
                    // ::marker box shrink-to-fit inline-level content, sized
                    // by its glyphs and never by the space its item leaves
                    // over. `softWrap = false` is the closest Compose gets:
                    // it pins the run to ONE line, so a narrow constraint
                    // can no longer wrap the glyphs.
                    //
                    // HONEST SCOPE (corrected in the wave-30 fix round): it
                    // is NOT "the Compose spelling of `.fixedSize`", the
                    // claim this comment used to make. `Text` still measures
                    // against the incoming maxWidth, and its DEFAULT
                    // `TextOverflow.Clip` truncates whatever does not fit —
                    // where SwiftUI's `.fixedSize(horizontal:true,
                    // vertical:true)` takes the ideal width and OVERFLOWS
                    // its slot, painting every glyph. The two therefore
                    // still disagree for a marker wider than its constraint;
                    // that residual is inert on THIS branch by construction,
                    // because ListMarkerRow.insideMarkerOverlay measures
                    // with unbounded `Constraints()` and reports a zero
                    // size, so no constraint ever reaches the glyphs. Set
                    // here anyway so the two call sites agree about what a
                    // marker box is.
                    softWrap = false,
                    modifier = ListMarkerRow.insideMarkerOverlay()
                        .then(markerSymbolPaint)
                )
            }
            return
        }
        // Wave 52 (lane L6, T5) — `list-style-position: outside`: the marker
        // HANGS in the item's margin area instead of being a Row sibling
        // (css-lists-3 §3.5: the marker box sits outside the principal box,
        // before its start edge; the item's content edge does not move).
        // ListMarkerOutsideHang.Hang measures the marker UNBOUNDED, lays the
        // item out with the pair's full constraints, reports the ITEM's size
        // and places the marker at x = −(markerWidth + gap). Gated on the
        // resolved position alone (ListMarkerRow.hangsOutside); `inside`
        // with text and an unknown position keep the Row below unchanged.
        if (ListMarkerRow.hangsOutside(listConfig?.listStylePosition)) {
            // The same per-item baseline decision the Row makes (wave 28 /
            // wave 47 table on ListMarkerRow.alignsByBaseline): the Layout
            // reads both FirstBaselines only when it is true.
            // Wave 58 (L25 U5): tops are one line only for an item that starts with
            // its first line, so the own marker always reads the baselines.
            val hangAligns = ListMarkerRow.alignsByBaseline(
                exposesBaseline && own?.onText != false,
                markerSharesSnappedLineGrid && own == null && ListMarkerRow.firstLineIsAtTop(child))
            // Wave 60, round 6: the first line of an item that holds a float, or stands beside one, begins behind it.
            val lineSlot = com.styleconverter.runtime.layout.LocalFloatBand.current?.takeIf { it.id == child.id }
                ?: if (child.flowsAroundFloats) androidx.compose.runtime.remember(child.id) { com.styleconverter.runtime.layout.FloatBandSlot(child.id, beside = false) } else null
            CompositionLocalProvider(com.styleconverter.runtime.layout.LocalFloatBand provides lineSlot) {
            com.styleconverter.runtime.lists.ListMarkerOutsideHang.Hang(
                lineStartPx = { lineSlot?.firstLeft?.let(Math::round) ?: 0 },
                // The Row's end padding becomes the hang's offset. Wave 55
                // (lane L5, U2o-android): it is the stand-in for the
                // suffix's trimmed space, keyed on the RAW marker string —
                // 0 after a U+3001 suffix (css-counter-styles-3 §6.1), else
                // ListMarkerRow.gapDp (ListMarkerSuffixGap).
                gapPx = with(markerSnapDensity) {
                    com.styleconverter.runtime.lists.ListMarkerSuffixGap.gapDp(marker, markerIsString).roundToPx()
                },
                alignsByBaseline = hangAligns,
                // An EMPTY item's one line box is the marker's (seam-3's
                // ListMarkerEmptyItem rule, outside half).
                itemIsEmpty = com.styleconverter.runtime.lists.ListMarkerEmptyItem.isEmpty(child),
                insetStartPx = with(markerSnapDensity) { (own?.start ?: 0f).dp.roundToPx() },
                insetTopPx = with(markerSnapDensity) { (own?.top ?: 0f).dp.roundToPx() },
                modifier = ownModifier,
                marker = {
                    // The Row's marker Text, minus the two Row-only parts:
                    // the RowScope baseline claim (the Layout aligns by
                    // reading FirstBaseline itself) and the end padding (the
                    // gap is the hang offset). Glyph fallback, typography,
                    // one-line run, painted symbol, line-box snap and
                    // half-leading layer are byte-for-byte the Row's chain.
                    Text(
                        text = com.styleconverter.runtime.typography.font
                            .ScriptFallbackFonts.annotate(marker, LocalWptCaptureMode.current),
                        style = markerStyle,
                        softWrap = false,
                        onTextLayout = { markerLayout.value = it },
                        modifier = Modifier
                            .then(markerSymbolPaint)
                            .then(markerLineBoxSnapModifier)
                            .then(markerFaceLine)
                            .then(markerHalfLeadingCompensation)
                    )
                },
                // The item renders exactly as an unmarked child would.
                item = { RenderComponent(child) }
            ) }
            return
        }
        // Wave 63: its ground is under the whole row then.
        if (sticks) com.styleconverter.runtime.lists.InsideMarkerFirstLine.within(listConfig?.listStylePosition, child, marker, parentListPairs)?.let {
            RenderComponent(it)
            return
        }
        val endsLine = com.styleconverter.runtime.lists.ListMarkerEmptyItem
            .endsLineAfterMarker(child, listConfig?.listStyleType, marker)
        Row(verticalAlignment = Alignment.Top) {
            // Wave 28 (lane MC) — whether a baseline claim means anything
            // for THIS item. See repair 2 below.
            // Wave 47 (lane Z5) — vetoed when both children are snapped
            // onto ONE resolved CSS line grid (markerSharesSnappedLineGrid
            // above): same-grid boxes stack by their tops, and the row's
            // height becomes the snapped line box itself — the measured
            // repair for the constant-32 pitch on the 31.25px grid (full
            // probe table on ListMarkerRow.alignsByBaseline).
            val aligns = ListMarkerRow.alignsByBaseline(
                exposesBaseline, markerSharesSnappedLineGrid)
            // Marker text.
            //
            // Wave 28 (lane MC) — the trailing space is GONE. It was
            // described as "the browser's default marker suffix", but the
            // suffix is already inside the baked `meta.markerText` (and
            // inside StyleListApplier.getMarker's "n." for the unbaked
            // table); the space was a SECOND gap stacked on the 4dp
            // padding, worth ~7dp at the 25px these items inherit, and
            // the iOS twin never had it. That was a pure Android-vs-iOS
            // divergence on every marker row. The gap is now the shared
            // ListMarkerRow.gapDp alone. Safe for the committed captures:
            // a marker row needs `sourceTag` on both container and item,
            // and no file outside fixtures/wpt/ carries a tag at all, so
            // nothing under tools/visual/baseline/ builds one.
            //
            // Wave 27 (lane NMARK, B-RC8) — two repairs, both visible on
            // the wave27-gate arabic-indic capture:
            //
            //  1. `style`. This Text carried a colour and NOTHING else,
            //     so it painted at Compose's Material default (~14sp)
            //     while the item inherited `font-size: 25px`. The marker
            //     inherits from its originating element (css-lists-3
            //     §3.2), so it now takes the LIST CONTAINER's resolved
            //     style, narrowed to the character-level fields by
            //     ListMarkerTextStyle.forItem. Container, not `<li>` —
            //     that gap, and the fact that iOS shares it exactly, is
            //     documented under "Honest scope" in
            //     ListMarkerTextStyle. The explicit `textColor`
            //     still wins inside that call, so a document that only
            //     ever declared colour renders exactly as before.
            //
            //  2. `Modifier.alignByBaseline()`. `Alignment.Top` stacked
            //     the two boxes by their TOP edges, which put the marker
            //     and the item's text on different baselines the moment
            //     their line boxes differed in height (which, at 14sp vs
            //     25px, was always). The marker is the item's first
            //     inline box and shares the line's baseline.
            //
            //     WAVE 28 CORRECTION — the claim that followed here, that
            //     Compose "resolves an ABSENT FirstBaseline back to the
            //     cross-axis origin, i.e. exactly the Alignment.Top this
            //     replaces, so those rows are unchanged", is wrong about
            //     the row's EXTENT. RowColumnImpl reads an unspecified
            //     alignment line as offset 0, then sizes the row as
            //     max(baselineOffset) + max(height − baselineOffset) — so
            //     the marker's whole ascent is added ABOVE a baseline-less
            //     item instead of overlapping it. Measured on the live
            //     wave27-final capture: 43px pitch for a `height: 31.25px`
            //     item, and a first row 8px late, on Android only (iOS had
            //     already chosen per item). The claim is now MADE TRUE by
            //     construction — `aligns` is false for exactly the
            //     baseline-less items, and both children then fall back to
            //     the Row's `Alignment.Top`. The iOS twin spells the same
            //     two-case rule out in
            //     StyleEngine/lists/ListMarkerRow.swift, because SwiftUI
            //     falls back to the item's BOTTOM edge instead.
            //
            //     BOTH children take the modifier: `alignByBaseline` is a
            //     RowScope parent-data claim, and a row with only ONE
            //     baseline-aligned child has nothing to align it against,
            //     so marking the marker alone would be an inert no-op.
            //     `itemModifier` is documented (see RenderComponent's
            //     @param) as the OUTERMOST modifier, which is what puts
            //     the claim on the Row's direct child where parent data
            //     is read.
            //     The separate `color = textColor ?: Color.Unspecified`
            //     argument is GONE, not lost: forItem folds `textColor`
            //     in with the identical precedence (explicit wins, null
            //     falls through to the inherited value, and an
            //     Unspecified result still bottoms out at
            //     LocalContentColor inside Text). Keeping both would have
            //     left two places deciding one colour.
            Text(
                // Wave 34 (lane F1) — per-script fallback spans, same rule as
                // the other two ::marker call sites. This is the OUTSIDE
                // marker row (`list-style-position: outside`), the branch the
                // armenian / bengali / cambodian documents take.
                text = com.styleconverter.runtime.typography.font
                    .ScriptFallbackFonts.annotate(if (endsLine) marker.trimEnd(' ') else marker, LocalWptCaptureMode.current),
                style = markerStyle,
                // Wave 30 (lane 3, fix B2) — the one-line ::marker run
                // (css-lists-3 §3.5 wants the box shrink-to-fit). THIS is
                // the call site where it bites: the marker is a Row sibling
                // measured against whatever inline space the item's declared
                // width leaves, and the same over-constraint that made
                // SwiftUI compress its marker to zero width (see
                // ListMarkerRow's header, point 1) makes Compose wrap the
                // glyphs onto a second line — which the line-box snap below
                // then faithfully doubles the marker's height for.
                //
                // HONEST SCOPE (corrected in the wave-30 fix round): this is
                // NOT "the Compose spelling of `.fixedSize(horizontal:true,
                // vertical:true)`", as this comment used to claim. It stops
                // the WRAP, not the constraint: `Text` still measures
                // against the incoming maxWidth and its default
                // `TextOverflow.Clip` truncates the excess, where iOS's
                // `.fixedSize` keeps the ideal width and lets the marker
                // overflow its slot with every glyph painted. So for a
                // marker whose single-line width exceeds the space the row
                // leaves it, Compose now paints a CLIPPED marker where iOS
                // paints a full one — a smaller and non-compounding
                // divergence than the wrapped-and-doubled line box it
                // replaces (that one fed the snap and moved the whole row),
                // but a divergence, and it is stated rather than implied.
                softWrap = false,
                // The line-count channel the snap reads (see markerLineBox
                // + markerLineBoxSnap): Compose reports it after layout,
                // and writing the state re-runs the layout block, not the
                // composition.
                onTextLayout = { markerLayout.value = it },
                // Wave 57 (L9 U1): the suffix gap leads, OUTSIDE the symbol box
                // whose fixed width would swallow it (ListMarkerSuffixGap.insideBox).
                modifier = markerBaselineClaim(aligns)
                    // Wave 30 (lane 3, fix B6) — the painted disc/circle/
                    // square.
                    //
                    // CHAIN ORDER, corrected in the wave-30 fix round: this
                    // draw modifier is written BEFORE the snap, which makes
                    // it the OUTER of the two — so the size its DrawScope
                    // reads is the size the snap REPORTS, i.e. the snapped
                    // height, not the glyph's natural one. (The previous
                    // comment claimed the opposite.) It is self-neutralising
                    // rather than a bug: ListMarkerSymbol.topPx CENTRES the
                    // shape in whatever height reaches it, and the snap's
                    // trim is symmetric — it re-places the glyph band at
                    // (target − natural) / 2 — so the shape and the ink it
                    // replaces stay centred on the same line box either way.
                    .then(com.styleconverter.runtime.lists.ListMarkerSuffixGap
                        .insideBox(marker, markerIsString || endsLine, markerSymbolPaint))
                    // Wave 29 (lane MP) — the composed-WPT line-box snap the
                    // ITEM's text run has always had. Without it the marker
                    // box keeps its FACE's natural line (measured h=34 for a
                    // 31.25px CSS box, because the Armenian marker resolves
                    // through a system fallback face) and, this Row being
                    // baseline-aligned, the ROW inherits that height: the
                    // 34px pitch against web's 31–32 and iOS's 31. Composed
                    // WPT only — every other capture path is untouched.
                    .then(markerLineBoxSnapModifier)
                            .then(markerFaceLine)
                    // Wave 39 (lane A1) — AFTER the snap, deliberately: the
                    // snap decides the marker's BOX (height + the symmetric
                    // ½px re-centring inside it) and this layer then moves
                    // the drawn ink by the item's own half-leading delta, so
                    // the two ink runs stay on one baseline. Draw-time only,
                    // so the snap's reported height — which the Row's pitch
                    // depends on — is untouched.
                    .then(markerHalfLeadingCompensation)
            )
            RenderComponent(child, markerBaselineClaim(aligns))
        }
    }

    /**
     * Render an absolutely positioned child.
     *
     * The top/left offset and z-index are NOT applied here: the child's own
     * style chain already applies them (LayoutFacade → PositionApplier
     * `applyPosition`, ABSOLUTE branch → `Modifier.offset`). Applying them
     * again in this wrapper DOUBLED every inset — B_RelativeAnchor's
     * `top:10px; left:20px` child landed at ~(40,20) instead of (20,10),
     * drifting below-right of its in-flow sibling (Android-web 0.833 on the
     * floating-child crop). CSS 2.1 §10.6.4: the offset applies ONCE,
     * from the containing block's padding box — which is exactly what the
     * parent's overlay Box (RenderContent's positioned-container branch)
     * plus the child's own offset modifier already produce.
     *
     * Wave 8: the child is measured through [absposOverflowMeasure] so its
     * SPECIFIED size wins over the container's incoming constraints —
     * css-position-3 §2.1: an out-of-flow box is sized by its own
     * properties against its containing block and may overflow it; without
     * the unbounded measure a 69px child of a 50px positioned container
     * silently clamped to 50px (flex-abspos-staticpos-align-self-safe-001/
     * 002 natives 0.86-0.92 while web overflowed correctly).
     *
     * Wave 28 (lane NE): the mount is chosen per child. A box whose only
     * inset on an axis is `right`/`bottom` anchors from the containing
     * block's END edge (css-position-3 §4.3) — the wave-22 rule table the
     * canvas-hoist slot already applies to ROOT-level boxes, which this
     * NESTED slot never had: every child was placed at the slot origin, so
     * the child's own `−right`/`−bottom` offset (PositionConfig.offsetX/Y)
     * moved it OUTSIDE the parent's top-left corner instead of inward from
     * its bottom-right (position-right-bottom.json's RB_Px painted at
     * (−20,−20), not (220,60)). [PositionedAncestorAnchor] is that mount and
     * subsumes the unbounded measure; every other child — start-anchored,
     * over-constrained or inset-free — keeps [absposOverflowMeasure]
     * byte-identically, which is the frozen-baseline guarantee.
     */
    @Composable
    private fun RenderAbsoluteChild(
        child: IRComponent,
        // Wave 56 (L16 U5a): the corner a vertical container's flow starts
        // from, for a child whose insets are all auto; null = top left.
        flowStart: com.styleconverter.runtime.layout.position.VerticalFlowStart.Corner? = null,
        // Wave 58 (L2 U2): the container's height is its in-flow content's.
        flat: Boolean = false,
        // Wave 58 (L2 U10): the box whose padding box the insets count from.
        container: List<IRProperty> = emptyList(),
    ) {
        // Read the insets through the SAME extractor the child's own style
        // chain will use, so the mount and the offset can never disagree
        // about which sides are declared (the rule CanvasRootHoist
        // .canvasAnchor follows for the root-level slot).
        // anchorGate, NOT the bare extractor: this call site reads the RAW
        // wire while the child's own style chain reads the
        // DynamicValueResolver-resolved one, and the two disagree about a
        // `calc()`/`var()`/`%` START inset (see anchorGate's kdoc — a raw
        // `left: calc(10px + 5px)` reads as absent here and as +15dp there,
        // which would compose anchor and offset from opposite edges).
        // Wave 58 (L5 U4): with the insets in pixels that count from a font file of the document.
        val child = LateLengths.withReadableInsets(child, LocalInheritedProperties.current, LocalWptCaptureMode.current)
        val positionConfig = com.styleconverter.runtime.layout.position.PositionedAncestorAnchor
            .anchorGate(child.properties.map { it.type to it.data })
        // Wave 57 (L3 U2): an auto-width TEXT box is no wider than this slot,
        // so its sentence wraps; null (every other box) measures unbounded.
        val textWrap = com.styleconverter.runtime.layout.position.AbsposTextWrap
            .spec(child, LocalInheritedProperties.current)
        val mount =
            if (com.styleconverter.runtime.layout.position.PositionedAncestorAnchor
                    .anchors(positionConfig)
            ) {
                // End-anchored mount (A1/A5) — fills + anchors the axes that
                // declare only right/bottom, wave-8 measure for the rest.
                com.styleconverter.runtime.layout.position.PositionedAncestorAnchor
                    .endAnchoredMeasure(positionConfig, textWrap)
            } else if (flowStart != null && com.styleconverter.runtime.layout.position
                    .VerticalFlowStart.isStatic(child.properties)
            ) {
                // No inset at all: the static position of a vertical flow.
                com.styleconverter.runtime.layout.position.VerticalFlowStart.mount(flowStart)
            } else {
                // The wave-8 mount, verbatim (A2/A3/A4 and every in-flow-
                // anchored box).
                absposOverflowMeasure(textWrap = textWrap, reportsNoHeight = flat)
            }
        val toPaddingBox = com.styleconverter.runtime.layout.position.PaddingBoxOrigin.mount(
            container, child.properties, positionConfig, LocalLayoutDirection.current == LayoutDirection.Rtl)
            // Wave 58 (L44): the Box aligns to the right edge under rtl; `left` does not.
            .then(com.styleconverter.runtime.layout.position.RtlPhysicalLeft.modifier(
                positionConfig, containerRtl = LocalLayoutDirection.current == LayoutDirection.Rtl))
        RenderComponent(child, absposPaintOrder(child).then(toPaddingBox).then(mount))
    }

    /**
     * Wave 33 (lane C) — CSS 2.1 Appendix E paint order for a `z-index:
     * auto` positioned child of a `position: relative` container.
     *
     * ## The measured defect
     * The positioned-container branch of [RenderContent] emits every child
     * into ONE `Box` in DOCUMENT order, and a Compose `Box` draws later
     * children on top. Appendix E does not: step 4 paints the in-flow,
     * non-positioned block boxes, and step 8 paints the positioned
     * descendants with `z-index: auto | 0`. So an abspos child that comes
     * FIRST in the source must still paint LAST.
     *
     * css-tables/absolute-tables-007 is the pixel proof. Its relative
     * wrapper holds `[abspos green table, in-flow red 100px block]` in that
     * order; once the wave-33 cb-height channel gave the green table its
     * 100×100 used size, Compose painted it and then painted the red block
     * straight over it — a probe with the two children SWAPPED
     * (_diag33/laneC/probe, red first) rendered the identical IR fully
     * GREEN, isolating draw order from sizing. The Chromium ref is green.
     *
     * ## Why a fractional z and not a reorder
     * `Modifier.zIndex` reorders DRAWING without touching measurement,
     * placement or composition identity, so nothing else in the tree can
     * observe it. The value 0.5 places the box exactly where Appendix E
     * does: above the in-flow siblings and the negative-z backdrop layer
     * (both implicit 0 — step 4), below any DECLARED positive `z-index`
     * (step 9), above any declared negative one (step 3). A child that
     * declares its own `z-index` is left alone entirely: `PositionApplier`
     * already puts that value on the child's own chain, and an outer
     * wrapper z would shadow it (the outer node's z is what orders it in
     * the container).
     *
     * ## Blast radius, enumerated before the change
     * Only a container whose abspos child PRECEDES an in-flow sibling can
     * observe this — everything else already drew in Appendix-E order by
     * accident of document order. Across all 27 frozen wave32-final
     * sections that is THREE tests (css-tables/absolute-tables-007,
     * css-multicol/abspos-multicol-in-second-outer-clipped,
     * css-text/bidi/bidi-lines-002), and across the committed dark-stage
     * fixtures exactly ONE (fixtures/fidelity/trees/block-flow.json, whose
     * abspos red 60×30 at (20,10) is currently overpainted by the in-flow
     * orange 100×30 at (0,0) — the same defect, and the same divergence
     * from web). WPT-capture gated so that fixture's committed baseline
     * does NOT move in this wave; re-baselining it is a deferred item, not
     * a claim that the dark-stage path is right.
     *
     * ## Wave 35 (lane B1) — the gate is GONE, and why that was safe
     * The wave-33 capture gate was a schedule decision, not a correctness
     * one: Appendix E is Appendix E on the product path too, and iOS never
     * had the gate at all (`ComponentRenderer.outOfFlowChildren` mounts the
     * positioned half as an unconditional `.overlay`, so SwiftUI has always
     * painted step 8 above step 4 for every consumer). Android was the
     * odd platform out — an SDUI host embedding this runtime got a DIFFERENT
     * paint order from the same IR depending on a capture flag it cannot
     * see.
     *
     * The gate's stated cost of removal — "block-flow.json's committed
     * baseline moves" — was re-measured before pulling it, and it does not
     * exist. _diag35/laneB1/scan-appendixE.mjs enumerates every fixture
     * component in the repo carrying the observable shape (a `position:
     * relative` container whose z-index-less out-of-flow child precedes an
     * in-flow sibling) and cross-references the result against the 363
     * committed `tools/visual/baseline` PNG names: 87 components match, all
     * 87 report `baseline=none`, and the single non-WPT match is exactly
     * `fixtures/fidelity/trees/block-flow.json`'s `B_RelativeAnchor` —
     * which was never baselined. So there is no committed dark-stage
     * capture that can observe this change; the un-gate is byte-neutral for
     * the frozen set by enumeration, not by hope.
     */
    @Composable
    private fun absposPaintOrder(child: IRComponent): Modifier =
        // Un-gated (wave 35): Appendix E step 8 is the paint order for every
        // consumer of this renderer, product path included — see the kdoc's
        // enumeration for why no committed baseline can observe it.
        autoZForPositionedChild(child.properties)
            ?.let { Modifier.zIndex(it) } ?: Modifier

    /**
     * The pure half of [absposPaintOrder] — the draw order to FORCE on a
     * positioned child, or null to leave its chain untouched. Pure over the
     * IR so the whole decision is JVM-pinnable without Robolectric.
     *
     * - A DECLARED `z-index` → null. PositionApplier already puts that
     *   value on the child's own chain, and an outer wrapper z would
     *   shadow it (the outer node's z is what orders it in the container).
     * - Otherwise → [AUTO_Z_POSITIONED_DESCENDANT], Appendix E step 8.
     *
     * Wave 35 (lane B1): the `wptCaptureMode` parameter is GONE, not
     * defaulted. Appendix E does not have a capture mode, and leaving a
     * `wptCaptureMode = true` default in place would have kept a dead knob
     * that a future caller could silently flip back to the divergent
     * order — see [absposPaintOrder]'s kdoc for the enumeration proving the
     * committed dark-stage baselines cannot observe the un-gate.
     */
    internal fun autoZForPositionedChild(
        properties: List<IRProperty>,
    ): Float? {
        if (com.styleconverter.runtime.core.placement.ItemPlacementExtractor
                .zIndex(properties) != null
        ) return null
        return AUTO_Z_POSITIONED_DESCENDANT
    }

    /**
     * Out-of-flow test for a child's IR list (css-position-3 §2.1:
     * `absolute` and `fixed` take the box out of flow; `relative`/`sticky`
     * keep it in flow). Pure over the IR — JVM-pinned by
     * AbsposOverflowMeasureTest.
     */
    internal fun isOutOfFlowChild(properties: List<IRProperty>): Boolean =
        extractPositionType(properties)
            .let { it == PositionType.ABSOLUTE || it == PositionType.FIXED }

    /**
     * The size an out-of-flow child REPORTS to its parent on one axis:
     * the unbounded-measured size, coerced back into the incoming
     * constraints. The parent's own geometry must not change (an abspos
     * box never sizes its ancestors — css-position-3 §3), so the report
     * fits the constraint envelope while the INK is placed unclipped and
     * overflows. Pure math — JVM-pinned by AbsposOverflowMeasureTest.
     */
    internal fun absposReportedAxis(measuredPx: Int, minPx: Int, maxPx: Int): Int =
        measuredPx.coerceIn(minPx, maxPx)

    /**
     * Measurement wrapper for absolutely/fixed-positioned children
     * (wave 8): measure the child's whole style chain UNBOUNDED
     * (Constraints() == 0..∞ on both axes) so the child's own width/height
     * modifiers resolve to their SPECIFIED values instead of clamping to
     * the container — css-position-3 §2.1 sizes an out-of-flow box purely
     * from its own properties + containing block, and overflow is the
     * correct rendering (the WPT refs paint the 69px box spilling out of
     * the 50px container). The wrapper then reports a constraint-fitting
     * size (see [absposReportedAxis]) and anchors the oversized placeable
     * at the reported box's origin — the box's static position — so the
     * excess overflows toward the inline/block end exactly like the LTR
     * horizontal-tb refs. Compose does not clip children by default, so
     * the overflowing ink draws (matching CSS overflow:visible).
     *
     * Lane FLEX-SAFE: [crossSpec] carries the child's resolved abspos
     * static-position CROSS alignment (align-self center / safe center /
     * unsafe center — css-flexbox-1 §4.1 sole-item hypothetical +
     * css-align-3 §4.4 overflow keywords). The parent-side Box.align only
     * positions the REPORTED (constraint-clamped) box, which fills the
     * cross axis whenever the child overflows — so the OVERFLOWING ink's
     * alignment must be applied here, on the placeable itself:
     * crossOffset(child, reported) is 0 when the child fits (reported ==
     * measured; the parent Box.align then owns placement) and the
     * safe-aware centered/end offset when it overflows (reported ==
     * container cross size). Null spec ⇒ byte-identical wave-8 behaviour
     * (the RenderAbsoluteChild overlay path always passes null).
     *
     * internal (was private) since the wave-11 grid abspos partition:
     * GridRenderer's out-of-flow overlay (css-grid-1 §9.2) reuses the same
     * unbounded measure + cross-offset machinery for its overlay children.
     */
    internal fun absposOverflowMeasure(
        crossSpec: com.styleconverter.runtime.layout.flexbox.AbsposStaticAlignment.Spec? = null,
        crossIsVertical: Boolean = true,
        // Wave 57 (L3 U2): the shrink-to-fit clamp of an auto-width text box
        // (AbsposTextWrap); null = the wave-8 unbounded measure.
        textWrap: com.styleconverter.runtime.layout.position.AbsposTextWrap.Spec? = null,
        // Wave 58 (L2 U2): true inside a box that is as high as its in-flow
        // content (CSS 2.1 §10.6.3), see OutOfFlowOnlyBox.autoHeight.
        reportsNoHeight: Boolean = false,
    ): Modifier = Modifier.layout { measurable, constraints ->
        // Unbounded measure: min 0 / max ∞ both axes — the child's own
        // size chain (width/height/padding/border modifiers) decides.
        val placeable = measurable.measure(
            with(com.styleconverter.runtime.layout.position.AbsposTextWrap) {
                childConstraints(textWrap, measurable, constraints)
            })
        // Report a size the parent flow can live with (fits the incoming
        // envelope); the flow geometry is byte-identical to the clamped
        // behaviour, only the drawn ink now overflows.
        val reportedW = absposReportedAxis(placeable.width, constraints.minWidth, constraints.maxWidth)
        val reportedH = absposReportedAxis(if (reportsNoHeight) 0 else placeable.height, constraints.minHeight, constraints.maxHeight)
        layout(reportedW, reportedH) {
            // Cross-axis static-position shift for the overflow case —
            // the shared safe-fallback math (identically pinned on iOS).
            // roundToInt: Compose places on whole px; ties round half-up
            // on both platforms' captures at the SSIM scale used.
            val crossPx = crossSpec?.let { spec ->
                com.styleconverter.runtime.layout.flexbox.AbsposStaticAlignment.crossOffset(
                    // Child extent on the cross axis vs the reported box.
                    childPx = (if (crossIsVertical) placeable.height else placeable.width).toDouble(),
                    containerPx = (if (crossIsVertical) reportedH else reportedW).toDouble(),
                    spec = spec
                ).let { kotlin.math.round(it).toInt() }
            } ?: 0
            // Anchor at the reported box's origin (the static position
            // the parent placed us at), shifted by the cross offset;
            // place() beyond the reported size is legal and draws
            // unclipped — negative offsets spill toward the start edge.
            placeable.place(
                // Column flex: cross axis is horizontal (x shift).
                x = if (crossIsVertical) 0 else crossPx,
                // Row flex: cross axis is vertical (y shift).
                y = if (crossIsVertical) crossPx else 0
            )
        }
    }

    /**
     * Wave 19 (lane FLEX) — the FULL static-position measure for an
     * abspos child of a flex container, replacing [absposOverflowMeasure]
     * on the flex loops in WPT capture mode (the grid overlay and the
     * dark-stage flex path keep the wave-8/18 modifier byte-identically).
     *
     * Same unbounded-measure + constraint-fitting report contract as
     * absposOverflowMeasure (css-position-3 §2.1 — see its docs), but the
     * placement is PHYSICAL per axis via the shared
     * [AbsposStaticPosition.axisOffset] twins:
     *   • [containerWPx]/[containerHPx] carry the container's DEFINITE
     *     content extents from the IR (AbsposStaticPosition
     *     .definiteExtentPx) so the FITS case places internally too —
     *     the wave-18 split (parent align modifier for fits, internal
     *     shift for overflow) cannot express reversed axes (a vertical-rl
     *     cross axis is the Row loop's MAIN axis, where no per-child
     *     align modifier exists — the safe-003 C3 bottom-right anchor);
     *   • a null extent falls back to the REPORTED box (== the wave-18
     *     overflow-only correction: fits ⇒ reported == measured ⇒ offset
     *     0, and the caller's align-modifier fallback owns placement);
     *   • a null spec contributes 0 (axis owned by an inset, the
     *     arrangement, or nothing).
     * roundToInt matches absposOverflowMeasure's whole-px placement.
     */
    internal fun absposStaticMeasure(
        xSpec: com.styleconverter.runtime.layout.flexbox.AbsposStaticPosition.AxisSpec?,
        ySpec: com.styleconverter.runtime.layout.flexbox.AbsposStaticPosition.AxisSpec?,
        containerWPx: Double?,
        containerHPx: Double?,
        // Wave 56 (L10 U3): the containing block's end edge (dp from the
        // content start) for a child anchored by `right` alone; null keeps
        // the start anchor. See FlexRowEndInset.
        endEdgeXDp: Float? = null,
        // Wave 57 (L15 U1): the box shares a flex line with ordinary items, so
        // it reports nothing on that line's axis (true = x, false = y).
        outOfLineX: Boolean? = null,
    ): Modifier = Modifier.layout { measurable, constraints ->
        // Unbounded measure: the child's own size chain decides (wave 8).
        val placeable = measurable.measure(androidx.compose.ui.unit.Constraints())
        // Constraint-fitting report — flow geometry stays byte-identical
        // to the wave-8 modifier; only placement below differs.
        val reportedW = absposReportedAxis(if (outOfLineX == true) 0 else placeable.width, constraints.minWidth, constraints.maxWidth)
        val reportedH = absposReportedAxis(if (outOfLineX == false) 0 else placeable.height, constraints.minHeight, constraints.maxHeight)
        layout(reportedW, reportedH) {
            // Per-axis physical offset: IR extent when definite, else the
            // reported box (overflow-only correction — see the doc).
            val xOff = xSpec?.let { spec ->
                kotlin.math.round(
                    com.styleconverter.runtime.layout.flexbox.AbsposStaticPosition.axisOffset(
                        childPx = placeable.width.toDouble(),
                        containerPx = containerWPx?.times(density) ?: reportedW.toDouble(),
                        spec = spec
                    )
                ).toInt()
                // An inset owns the axis, so xSpec is null here: put the
                // box's end edge on the edge, `−right` follows in the chain.
            } ?: com.styleconverter.runtime.layout.position.EndInsetAnchor
                .placePx(endEdgeXDp?.let { it * density }, placeable.width)
            val yOff = ySpec?.let { spec ->
                kotlin.math.round(
                    com.styleconverter.runtime.layout.flexbox.AbsposStaticPosition.axisOffset(
                        childPx = placeable.height.toDouble(),
                        containerPx = containerHPx?.times(density) ?: reportedH.toDouble(),
                        spec = spec
                    )
                ).toInt()
            } ?: 0
            // Negative/overflowing placement draws unclipped (CSS
            // overflow:visible) — same contract as the wave-8 modifier.
            placeable.place(xOff, yOff)
        }
    }

    /**
     * Wave-9 companion to [absposOverflowMeasure]: rewrite percentage
     * Width/Height wires ({"type":"percentage","value":N} — the frozen
     * typed-sizing shape) to exact px ({"type":"length","px":…}) against
     * the containing-block channel, for OUT-OF-FLOW components only.
     *
     * Why: fillMaxWidth/fillMaxHeight(fraction) — SizingApplier's percent
     * mapping — resolve against the incoming MAX constraint, which the
     * wave-8 unbounded measure sets to Infinity; Compose documents the
     * fill modifiers as no-ops there, so a `position:absolute; width:50%`
     * child would collapse to content size (no ink) on the next device
     * run. css-values-4 §5.5: abspos percentages resolve against the
     * containing block — [cb] carries the nearest ancestor's CONTENT box
     * (the padding-box the spec names minus nothing further; content box
     * is the channel's existing, documented approximation — same base the
     * in-flow % path uses, kept consistent rather than re-derived).
     *
     * Axes with an UNKNOWN base (null cb axis: auto-sized ancestor) keep
     * their percentage wire — nothing honest to resolve against; the
     * fill-modifier no-op then matches the pre-wave-8 unknown-parent
     * behaviour instead of inventing a base. Identity (same list
     * instance) when nothing rewrites, preserving frozen-baseline
     * byte-stability. Pure over the IR — JVM-pinned by
     * AbsposOverflowMeasureTest.
     */
    internal fun resolveOutOfFlowPercentSizes(
        properties: List<IRProperty>,
        cb: com.styleconverter.runtime.core.variables.ContainingBlock
    ): List<IRProperty> {
        // Track whether any property actually rewrote — identity out when
        // not, so remember{} keys and downstream fast paths stay stable.
        var changed = false
        val out = properties.map { p ->
            // Axis base: physical + logical size types map to the cb axis
            // they resolve against (css-logical-1 §4.1, LTR horizontal-tb:
            // inline = width, block = height — the engine's normalization).
            val base = when (p.type) {
                "Width", "InlineSize" -> cb.widthPx
                "Height", "BlockSize" -> cb.heightPx
                else -> null
            } ?: return@map p // not a size axis, or base unknown → keep
            // Only the typed percentage wire rewrites; px/keyword/calc
            // shapes flow through untouched (px overflow is exactly what
            // the unbounded measure exists for).
            val obj = p.data as? JsonObject ?: return@map p
            if ((obj["type"] as? JsonPrimitive)?.contentOrNull != "percentage") return@map p
            val pct = (obj["value"] as? JsonPrimitive)?.doubleOrNull ?: return@map p
            changed = true
            // Emit the frozen typed-length wire ({"type":"length","px":N} —
            // the same shape DynamicValueResolver.lengthJson(typed=true)
            // writes), which SizingExtractor reads as LengthValue.Exact →
            // Modifier.width/height(px.dp): constraint-independent, so the
            // specified size survives the unbounded measure.
            IRProperty(p.type, buildJsonObject {
                put("type", "length")
                put("px", pct * base / 100.0)
            })
        }
        // Identity contract: hand back the ORIGINAL instance when no
        // percentage resolved (byte-stable for the whole static corpus).
        return if (changed) out else properties
    }

    /**
     * Position type enum.
     */
    enum class PositionType {
        STATIC, RELATIVE, ABSOLUTE, FIXED, STICKY
    }

    /**
     * CSS 2.1 §10.3.3 auto-margin resolution for a block-level child, as a
     * Compose 2D alignment (pure + internal for the JVM pinning suite).
     *
     * Returns non-null only when the auto margin actually moves the box:
     *  - definite width + margin-left:auto + margin-right:auto → Center
     *  - definite width + margin-left:auto only → End (left absorbs space)
     *  - margin-right:auto only → null (box stays at the left edge — the
     *    wrapper would be a no-op, so we skip it)
     *  - width:auto → null (the box fills the containing block; §10.3.3
     *    resolves auto margins to 0, nothing to center)
     */
    internal fun autoMarginAlignment(properties: List<IRProperty>, rtl: Boolean = false): Alignment? {
        // A margin is auto when the IR carries the bare "auto" keyword —
        // MarginPropertyParser emits it as a plain string primitive.
        fun isAuto(type: String) = properties.any { p ->
            p.type == type &&
                (p.data as? JsonPrimitive)?.contentOrNull?.equals("auto", ignoreCase = true) == true
        }
        // Logical inline margins behave identically in the LTR-normalized
        // engine (css-logical-1 §4.2 maps inline-start→left for LTR).
        // In a right-to-left block the start is the right side, for them and for the alignment.
        val leftAuto = isAuto("MarginLeft") || isAuto(if (rtl) "MarginInlineEnd" else "MarginInlineStart")
        val rightAuto = isAuto("MarginRight") || isAuto(if (rtl) "MarginInlineStart" else "MarginInlineEnd")
        if (!(if (rtl) rightAuto else leftAuto)) return null
        // §10.3.3 precondition: auto margins only absorb space when the
        // box's width is definite; with width:auto the width absorbs it.
        // Wave 58 (L24 U4): a height and an aspect ratio give one too
        // (css-sizing-4 §4.2; css-sizing/aspect-ratio/auto-margins-001).
        val hasDefiniteWidth = properties.any { it.type == "Width" || it.type == "InlineSize" } ||
            (hasDefiniteSize(properties, widthAxis = false) &&
                (com.styleconverter.runtime.sizing.extractAspectRatio(
                    properties.lastOrNull { it.type == "AspectRatio" }?.data)?.ratio ?: 0.0) > 0.0)
        if (!hasDefiniteWidth) return null
        return if (leftAuto && rightAuto) Alignment.TopCenter else Alignment.TopEnd
    }

    /**
     * Wave-19 lane FLOAT — the block child loop's float-run plan, or
     * null when the sibling list contains no packable run (the common
     * case: the caller then keeps the frozen per-child loop verbatim).
     * Pure over the IR + internal for the JVM pinning suite. Facts come
     * from FloatExtractor (the single owner of float/clear keyword
     * parsing — same reader FloatSide uses) and feed the shared
     * FloatRowPacking.segment twin (pins P1/P2).
     */
    internal fun blockFloatSegments(
        children: List<IRComponent>,
        containerProperties: List<IRProperty> = emptyList(),
        // Wave 59: a clearance plan places these floats itself (a multicol strip, §9.5.2).
        clearance: com.styleconverter.runtime.layout.FloatClearancePlan? = null,
    ): List<com.styleconverter.runtime.layout.FloatRowPacking.Segment>? {
        // Wave-20 W3: the container's own Direction keyword decides how
        // the LOGICAL float/clear members map to physical sides
        // (css-logical-1 §2.1: rtl swaps inline-start/end). Read from
        // the container's declared properties only — the engine has no
        // inherited-direction channel, and the corpus (descendant-
        // static-position-002/004) declares physical `right` anyway.
        val rtl = containerProperties.any {
            it.type == "Direction" &&
                ValueExtractors.extractKeyword(it.data)?.uppercase() == "RTL"
        }
        // Per-sibling facts: float side + the `<br clear>` break shape.
        val facts = children.map { child ->
            com.styleconverter.runtime.layout.FloatRowPacking.facts(
                config = com.styleconverter.runtime.layout.FloatExtractor
                    .extractFloatConfig(child.properties.map { it.type to it.data }),
                // The clear-break marker must be childless (pin P2) —
                // a clear on a content box is real layout, out of scope.
                hasChildren = !child.children.isNullOrEmpty(),
                // css-logical mapping per the container's direction.
                rtl = rtl,
            ).let {
                val fixed = com.styleconverter.runtime.layout.FloatRowPacking.hasFixedWidth(child.properties)
                it.copy(lineBreak = child.role == "line-break", fixedWidth = fixed,
                    relativeWidth = !fixed && child.properties.any { p -> p.type == "Width" },
                    clearing = com.styleconverter.runtime.layout.FloatMixedRow.clearing(child))
            }
        }
        // Segment once; only return a plan when a run actually exists so
        // run-free containers never leave the frozen loop.
        val oneSided = com.styleconverter.runtime.layout.FloatRowPacking.segment(facts)
        val planned = children.any { clearance?.adjustments?.containsKey(it.id) == true }
        val segments = if (planned) oneSided else com.styleconverter.runtime.layout.FloatMixedRow.joined(oneSided, facts)
        return if (segments.any { it.isRun }) segments else null
    }

    /**
     * Wave-20 W3 — the block child loop's inline-atom plan, or null when
     * the sibling list contains no packable atom run (pins P15/P19).
     * Pure over the IR + internal for the JVM pinning suite. An atom is
     * an inline-level UA widget (meta._tag widget set) or a text-only
     * anchor — the InlineAtomFlow twins own the predicate; this wrapper
     * only derives the per-child facts from the decoded IR.
     */
    internal fun blockInlineAtomSegments(
        children: List<IRComponent>,
        // Wave-33 C2 — the CONTAINER's own declarations, read only for
        // InlineBlockAtom's B7 line-box gate. Defaulted so every existing
        // wave-20 caller and JVM pin keeps its exact signature (and its
        // exact widget-lane behaviour: B7 can only ever REFUSE the new
        // inline-block family, never touch a UA widget atom).
        containerProperties: List<IRProperty> = emptyList(),
    ): List<com.styleconverter.runtime.layout.InlineAtomFlow.Segment>? {
        // Per-sibling atom facts from the decoded wire: originating tag
        // (meta.sourceTag → _tag), a declared Display override, element
        // children and text presence (the text-only-anchor guard, P15).
        val atomFlags = children.map { child ->
            com.styleconverter.runtime.layout.InlineAtomFlow.isAtom(
                tag = child._tag,
                // css-display-3 §2: a declared non-inline display makes
                // the box block-level — it leaves the inline flow.
                displayKeyword = child.properties.firstOrNull { it.type == "Display" }
                    ?.let { ValueExtractors.extractKeyword(it.data)?.uppercase() },
                hasElementChildren = !child.children.isNullOrEmpty(),
                hasText = !child._text.isNullOrEmpty(),
            // Wave-33 lane C (C2) — the SECOND atom family: an
            // author-declared `display: inline-block` box with a definite
            // size. Same §9.4.2 packing, different geometry SOURCE (the
            // wire, not the UA table), so it enters the identical run.
            // See InlineBlockAtom's B1–B6 gate table and its enumerated
            // 8-test blast radius.
            ) || inlineBlockAtomSpec(child, containerProperties) != null
        }
        // Segment once; only a plan with an actual run (≥2 consecutive
        // atoms) leaves the frozen block loop — mirror of the float gate.
        val segments = com.styleconverter.runtime.layout.InlineAtomFlow.segment(atomFlags)
        return if (segments.any { it.isRun }) segments else null
    }

    /**
     * Wave-33 lane C (C2) — the declared-inline-block AtomSpec for one
     * child, or null when it is not that family. Split out so the two
     * consumers (the segmenter above and the run's spec resolution in
     * the block child loop) read the SAME predicate and can never
     * disagree about which children are in the run.
     */
    internal fun inlineBlockAtomSpec(
        child: IRComponent,
        containerProperties: List<IRProperty>,
    ): com.styleconverter.runtime.layout.UAWidgetIntrinsics.AtomSpec? =
        com.styleconverter.runtime.layout.InlineBlockAtom.spec(
            properties = child.properties,
            // B6 — own text / inline runs are the statically visible
            // line-box source; either moves the baseline off the bottom
            // margin edge (§10.8.1) and the box leaves this lane.
            hasOwnText = !child._text.isNullOrEmpty(),
            hasOwnRuns = !child.runs.isNullOrEmpty(),
            // B7 — the strut pins are solved for the harness's default
            // line box; a declared container line-height invalidates them
            // (absolute-tables-013's `line-height: 0` <td>).
            containerDeclaresLineHeight = containerProperties.any { it.type == "LineHeight" },
            isEmpty = child.children.isNullOrEmpty() && child.pseudos == null,
        )

    /**
     * Wave-20 W3 — a run member's widget kind for the shared UA geometry
     * table (UAWidgetIntrinsics). The `type`/`multiple` attributes ride
     * the wire as `meta.attrs` (the wave-20 widget-identity contract)
     * and are decoded into [IRComponent.attrs] by lane W2's capsule —
     * an absent capsule (pre-wave-20 wires, non-widget tags) folds to
     * the TEXT_FIELD/menulist defaults exactly like the HTML parser's
     * missing-attribute states.
     */
    internal fun atomKindOf(child: IRComponent): com.styleconverter.runtime.layout.UAWidgetIntrinsics.Kind =
        com.styleconverter.runtime.layout.UAWidgetIntrinsics.kind(
            tag = child._tag,
            // The wire's `type` attribute (present-in-source only).
            typeAttr = child.attrs?.type,
            // The wire's boolean `multiple` presence (listbox height).
            multiple = child.attrs?.multiple == true,
        )

    /**
     * Extract position type from properties.
     */
    private fun extractPositionType(properties: List<IRProperty>): PositionType {
        properties.forEach { prop ->
            if (prop.type == "Position") {
                val keyword = ValueExtractors.extractKeyword(prop.data)?.uppercase()
                return when (keyword) {
                    "RELATIVE" -> PositionType.RELATIVE
                    "ABSOLUTE" -> PositionType.ABSOLUTE
                    "FIXED" -> PositionType.FIXED
                    "STICKY" -> PositionType.STICKY
                    else -> PositionType.STATIC
                }
            }
        }
        return PositionType.STATIC
    }

    /**
     * Wave 52 (lane L10, M2/M3) — render [component] through
     * FlexNowrapLine when its gate admits the container (css-flexbox-1
     * §9.5 by outer size, overflow visible); returns false — having
     * emitted NOTHING — for every other container, so the caller's
     * Row/Column path runs exactly as before.
     */
    @Composable
    private fun RenderNowrapLine(component: IRComponent, modifier: Modifier,
                                 rowAxis: Boolean, gap: androidx.compose.ui.unit.Dp): Boolean {
        // `order` is refused by the gate, so slot order IS flex order.
        val children = component.children.orEmpty()
        val nowrap = com.styleconverter.runtime.layout.flexbox.FlexNowrapLine
        // The container's own-or-inherited `direction` (RenderComponent's
        // LocalLayoutDirection provider): the gate refuses Rtl, where Row
        // mirrors the line to the right edge and the Line would not.
        val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
        if (!nowrap.engages(component.properties, children.map { it.properties },
                rowAxis = rowAxis, hasText = !component._text.isNullOrEmpty(), rtl = rtl)) return false
        nowrap.Line(
            modifier = modifier, rowAxis = rowAxis, gap = gap,
            // Negative main-axis margins shorten each OUTER size (§9.2 step 3).
            // On a column the item's own height is short already (NegativeBlockMargin).
            outerDeltas = children.map { if (rowAxis) nowrap.outerDeltaPx(it.properties, true).dp else 0.dp }
        ) {
            // Flex items ignore justify-self (css-align-3 §6) — the same
            // self-alignment hand-off RenderRowContent makes.
            CompositionLocalProvider(LocalSelfAlignmentHandled provides true) {
                // One Box per child keeps the measurables 1:1 with the
                // outer deltas, whatever the child renders to.
                children.forEach { child -> Box(com.styleconverter.runtime.layout.position.StickyPage.order(child)) { RenderComponent(child, Modifier) } }
            }
        }
        return true
    }

    /** Which children of this flex box are items of its line, and where the
     *  others stand; null = all items (OutOfFlowInLine). WPT capture only, like
     *  the static-position resolver it relies on. */
    @Composable
    private fun linePlaces(component: IRComponent, rowAxis: Boolean) =
        if (!LocalWptCaptureMode.current) null
        else com.styleconverter.runtime.layout.flexbox.OutOfFlowInLine
            .places(component.properties, sortByOrder(component.children.orEmpty()), rowAxis)

    /** Wave 58 (L24 U1): tells [child] that its flex line places it (AbsposAlignItemsFallback.owner). */
    @Composable
    private fun PlacedByFlexLoop(child: IRComponent, placed: Boolean, content: @Composable () -> Unit) {
        val local = com.styleconverter.runtime.layout.position.CanvasRootHoist.LocalStaticPositionOwner
        val owner = com.styleconverter.runtime.layout.flexbox.AbsposAlignItemsFallback.owner(child, placed, local.current)
        if (owner === local.current) content() else CompositionLocalProvider(local provides owner, content = content)
    }

    /**
     * Render content in Row scope with AlignSelf, FlexGrow, and Order support.
     *
     * [mainArrangement] / [crossAlignment] are the SAME values the caller
     * hands to the wrapping Row — the wave-9 intrinsic flex path re-uses
     * them so justify-content / align-items behave identically whether the
     * line resolves statically, intrinsically, or not at all.
     */
    @Composable
    fun RowScope.RenderRowContent(
        component: IRComponent,
        textColor: Color?,
        mainArrangement: Arrangement.Horizontal = Arrangement.Start,
        crossAlignment: Alignment.Vertical = Alignment.Top,
        // Wave 58 (L25 U3): set when the Row's height is its measured line.
        autoLine: com.styleconverter.runtime.layout.flexbox.FlexAutoLineStretch? = null
    ) {
        if (!component.children.isNullOrEmpty()) {
            // css-flexbox-1 §9.7: flex-grow distributes the container's FREE
            // space — which only exists when the container's main size is
            // DEFINITE. Our reference render (web harness) gives every
            // container `width: fit-content` unless the IR declares a width,
            // so an unsized flex container hugs its items and grow is a
            // visual no-op. Compose's `Modifier.weight` does the OPPOSITE:
            // it forces the Row to expand to the incoming max constraint
            // (the full canvas), which blew nested flex rows out to 358px
            // with the items spread across them (nested-3level 008_cellA
            // 0.68 / 011_cellB 0.77 vs web's compact cards). Only translate
            // flex-grow to weight when the container declares a definite
            // main-axis size.
            val mainSizeDefinite = placeholderFillsParentWidth(component.properties)
            // Wave 19 (lane FLEX): the abspos static-position resolver is
            // WPT-capture-gated — the dark-stage 327 corpus keeps the
            // wave-18 machinery byte-identically (see the loop below).
            val wptMode = LocalWptCaptureMode.current
            // Wave 47 (lane Z3) — css-flexbox-1 §8.3 cross-axis stretch for
            // `align-self: auto` items (align-items initial `normal` behaves
            // as stretch). Container-level inputs read ONCE: what auto
            // resolves to, and whether a definite cross size gives fillMax*
            // a real line-growth target (§9.4 step 8). Retro R2 (A11#12):
            // capture-mode independent — see FlexCrossStretch's banner.
            val containerItemsStretch = com.styleconverter.runtime.layout.flexbox
                .FlexCrossStretch.containerAlignItemsStretches(component.properties)
            // Row cross axis = vertical → the container's HEIGHT is the gate.
            val containerCrossDefinite = autoLine != null ||
                hasDefiniteSize(component.properties, widthAxis = false)
            // Sort children by order property; the line itself reads their auto margins (wave 59).
            val sortedChildren = com.styleconverter.runtime.layout.flexbox.FlexAutoMargins.items(
                sortByOrder(component.children), rowAxis = true, rtl = LocalLayoutDirection.current == LayoutDirection.Rtl)
            // Extract the line inputs once; run the static §9.7 pass when
            // every base is definite. A null resolvedSizes with a non-null
            // spec means some base is CONTENT-SIZED → the intrinsic-measure
            // layout below fills it at measure time (wave-9, #40).
            val lineSpec = flexLineSpec(component, sortedChildren, rowAxis = true)
            val resolvedSizes = lineSpec?.let {
                com.styleconverter.runtime.layout.flexbox.FlexSizeResolver
                    .resolve(it.contentMainPx, it.gapPx, it.items)
            }
            // Flex items ignore justify-self (css-align-3 §6) and this Row
            // already owns align-self — turn the block-level self-alignment
            // wrapper off for the whole subtree root at each child.
            CompositionLocalProvider(LocalSelfAlignmentHandled provides true) {
            if (lineSpec != null && resolvedSizes == null &&
                lineSpec.items.any { it.basisPx == null }
            ) {
                // Wave-9 intrinsic pass: content-sized bases are measured
                // (max-content, §9.2.3.E) inside this Layout, then the same
                // §9.7 loop pins every item — no more weight fallback here.
                com.styleconverter.runtime.layout.flexbox.FlexIntrinsicRow(
                    contentMainPx = lineSpec.contentMainPx,
                    gapPx = lineSpec.gapPx,
                    items = lineSpec.items,
                    cross = rowCrossPlacements(sortedChildren),
                    arrangement = mainArrangement,
                    containerCross = crossAlignment
                ) {
                    sortedChildren.forEach { child ->
                        // One Box per child keeps the measurable list 1:1
                        // with the item list regardless of what the child
                        // renders to. propagateMinConstraints forwards the
                        // EXACT width FlexIntrinsicRow measures with into
                        // the component root — a plain Box would relax min
                        // to 0 and the unsized child would hug its text
                        // inside the resolved slot (visible as gaps between
                        // grown items on the first flex-auto capture).
                        Box(com.styleconverter.runtime.layout.position.StickyPage.order(child), propagateMinConstraints = true) {
                            RenderComponent(child, Modifier)
                        }
                    }
                }
                return@CompositionLocalProvider
            }
            val places = linePlaces(component, rowAxis = true)
            sortedChildren.forEachIndexed { index, child ->
                // v2 placement contract: one union read per arriving child;
                // this flex container consumes ONLY the flex block + the
                // shared alignment claim (css-align-3 §6.2 align-self) — grid claims
                // on the same child are inert here, like `grid-area` on a
                // flex child in a browser (design §2.2 resolution rule).
                val childPlacement = com.styleconverter.runtime.core.placement
                    .ItemPlacementExtractor.extract(child.properties)
                val alignSelf = childPlacement.alignSelf
                val flexGrow = childPlacement.flex.grow
                // css-flexbox-1 §4.1: an absolutely-positioned child of a
                // flex container is NOT a flex item — it takes no flex
                // sizing (grow/shrink/resolved main size) and only borrows
                // the container's align/justify values to derive its STATIC
                // position (as if it were the sole flex item). The align
                // branch below still runs for it (that IS the static
                // position); the sizing branches are gated off it.
                val childIsOutOfFlow = isOutOfFlowChild(child.properties)
                // `align-self: stretch` only stretches an item whose cross
                // size is AUTO (css-flexbox-1 §8.3); with a definite cross
                // size it behaves as flex-start. Row cross axis = vertical.
                // §4.1: stretch never stretches an out-of-flow child either
                // (static position treats it as flex-start).
                val childHeightDefinite = hasDefiniteSize(child.properties, widthAxis = false)
                // Wave 47 (lane Z3): the whole stretch decision — the frozen
                // explicit-`align-self: stretch` arm (byte-identical to the
                // old inline predicate in every mode) PLUS the composed-WPT
                // `align-self: auto` → `align-items: normal/stretch` arm
                // (css-align-3 §6.2 align-self / §7.2 align-items) that
                // repaints calc-size-flex-001..003 / 009's zero-ink items
                // — lives in FlexCrossStretch (JVM-pinned). Cross axis
                // here is HEIGHT (row container).
                val stretches = com.styleconverter.runtime.layout.flexbox.FlexCrossStretch
                    .effectiveStretch(
                        alignSelf = alignSelf,
                        rowAxis = true,
                        containerItemsStretch = containerItemsStretch,
                        containerCrossDefinite = containerCrossDefinite,
                        childCrossDefinite = childHeightDefinite,
                        childIsOutOfFlow = childIsOutOfFlow,
                        childGeneratesBox = com.styleconverter.runtime.layout.flexbox
                            .FlexCrossStretch.childGeneratesBox(child.properties),
                    )
                // Wave 19 (lane FLEX): the FULL static-position resolve —
                // physical (x,y) claims from the RAW flex-direction /
                // writing-mode / direction wire (never the extractDisplayConfig
                // fold, which erases *_REVERSE) + align-self (child, both
                // channels) + justify-content-as-sole-item (container).
                // WPT-capture-gated: the dark-stage 327 corpus keeps the
                // wave-18 machinery below byte-identically.
                val absposStatic = if (childIsOutOfFlow && wptMode)
                    com.styleconverter.runtime.layout.flexbox.AbsposAlignItemsFallback
                        .resolve(component.properties, child.properties) else null
                // Definite container CONTENT extents (px) — the internal
                // placement basis; null (auto/percent) keeps the wave-18
                // fits-fallback (align modifier + overflow-only shift).
                val absposCbW = if (absposStatic != null)
                    com.styleconverter.runtime.layout.flexbox.AbsposStaticPosition
                        .definiteExtentPx(component.properties, vertical = false) else null
                val absposCbH = if (absposStatic != null)
                    com.styleconverter.runtime.layout.flexbox.AbsposStaticPosition
                        .definiteExtentPx(component.properties, vertical = true) else null
                // The Row arrangement (justify-content) already places the
                // reported box on X for TYPED keywords — internal x must
                // stand down then or the offset double-counts (Generic-only
                // justify never reaches the arrangement, so it stays).
                // Wave 57: beside ordinary items the arrangement places a
                // zero-wide box, and the box's own width is still to shift.
                val solePlace = places?.get(index) ==
                    com.styleconverter.runtime.layout.flexbox.OutOfFlowInLine.Place.SOLE_ITEM
                val absposX = absposStatic?.x?.takeUnless { absposStatic.justifyTyped && !solePlace }
                val absposY = absposStatic?.y
                // Internal ownership per axis: claim + definite extent.
                val internalY = absposY != null && absposCbH != null
                // Lane FLEX-SAFE (wave 18, kept as the non-WPT path): the
                // CROSS-only resolve — align-self incl. safe/unsafe via the
                // Generic wire; a vertical inset stands it down (§3.5).
                val absposCross = if (childIsOutOfFlow && absposStatic == null &&
                    !com.styleconverter.runtime.layout.flexbox.AbsposStaticAlignment
                        .hasCrossInset(child.properties, vertical = true)
                ) com.styleconverter.runtime.layout.flexbox.AbsposStaticAlignment
                    .resolveCross(child.properties) else null

                // Build modifier with align and weight
                var childModifier: Modifier = Modifier
                // Wave 19: the loop's ALIGN-modifier decision for the
                // resolver path (y is the Row loop's alignable axis).
                val staticAlign: Alignment.Vertical? = when {
                    absposStatic == null -> null // non-WPT path decides below
                    // Internal placement owns y — pin the reported box to
                    // the TOP so the internal offset measures from the
                    // container's physical start edge regardless of the
                    // Row's align-items-derived verticalAlignment.
                    internalY -> Alignment.Top
                    // Claim without a definite extent — the wave-18 fits
                    // fallback, but by the PHYSICAL outcome: a reversed
                    // cross axis flips start/end (css-flexbox-1 §5), and
                    // the overflow half still corrects inside the measure.
                    absposY != null -> when (absposY.base) {
                        com.styleconverter.runtime.layout.flexbox.AbsposStaticAlignment.Base.START ->
                            if (absposY.reversed) Alignment.Bottom else Alignment.Top
                        com.styleconverter.runtime.layout.flexbox.AbsposStaticAlignment.Base.CENTER ->
                            Alignment.CenterVertically
                        com.styleconverter.runtime.layout.flexbox.AbsposStaticAlignment.Base.END ->
                            if (absposY.reversed) Alignment.Top else Alignment.Bottom
                    }
                    // css-position-3 §3.5: an explicit NON-auto inset
                    // REPLACES the static position on the axis — the
                    // child's own PositionApplier owns the offset, so
                    // alignment must pin to the padding-box origin
                    // (RC-A5b's Android half: dynamic-align-self-001
                    // painted the green inset-anchored child 100px low
                    // via align(Bottom)). Auto-tolerant reader (skeptic
                    // fix): `top: auto` keeps the static position, so an
                    // auto-only inset falls through to the legacy branch.
                    com.styleconverter.runtime.layout.flexbox.AbsposStaticPosition
                        .hasNonAutoInset(child.properties, vertical = true) -> Alignment.Top
                    // No claim at all → the legacy branch below (container
                    // alignment inheritance / stretch handling) stands.
                    else -> null
                }
                childModifier = if (staticAlign != null) {
                    childModifier.align(staticAlign)
                } else if (absposCross != null) when (absposCross.base) {
                    // Static-position base alignment for the REPORTED
                    // (constraint-fitting) box — the overflow half of the
                    // same alignment happens inside absposOverflowMeasure.
                    // Base values mirror the typed arms below 1:1, so a
                    // typed CENTER routes identically through either path.
                    com.styleconverter.runtime.layout.flexbox.AbsposStaticAlignment.Base.START ->
                        childModifier.align(Alignment.Top)
                    com.styleconverter.runtime.layout.flexbox.AbsposStaticAlignment.Base.CENTER ->
                        childModifier.align(Alignment.CenterVertically)
                    com.styleconverter.runtime.layout.flexbox.AbsposStaticAlignment.Base.END ->
                        childModifier.align(Alignment.Bottom)
                } else when (alignSelf) {
                    AlignSelf.FLEX_START -> childModifier.align(Alignment.Top)
                    AlignSelf.FLEX_END -> childModifier.align(Alignment.Bottom)
                    AlignSelf.CENTER -> childModifier.align(Alignment.CenterVertically)
                    // Definite-height stretch = flex-start (see above). The
                    // auto-height case fills below instead of aligning.
                    AlignSelf.STRETCH -> if (stretches)
                            autoLine?.fillLine(childModifier) ?: childModifier.fillMaxHeight()
                        else childModifier.align(Alignment.Top)
                    // Wave 47 (lane Z3): `auto` may now resolve to stretch
                    // through the container's align-items (composed-WPT arm
                    // in FlexCrossStretch) — fill exactly like the explicit
                    // arm above; BASELINE also lands here and never
                    // stretches (positional per §8.3), so `stretches` is
                    // false for it by construction.
                    // Wave 58 (L25 U2): baseline items meet on their first lines.
                    else -> if (stretches)
                            autoLine?.fillLine(childModifier) ?: childModifier.fillMaxHeight()
                        else with(com.styleconverter.runtime.layout.flexbox.FlexBaselineItem) {
                            if (aligns(component.properties, alignSelf, childIsOutOfFlow))
                                alignFirstBaseline(childModifier) else childModifier
                        }
                }

                // LAST-RESORT legacy weight: only reachable when the line is
                // genuinely unmeasurable ahead of layout — the container's
                // main size is definite-but-not-px (percentage / relative
                // units the parser couldn't resolve), so neither the static
                // §9.7 pass nor the intrinsic pass has a free-space budget.
                // Logged so unexpected fallbacks surface in capture runs.
                // Out-of-flow children never take weight (§4.1: flex-grow
                // is a flex-ITEM property and they aren't items).
                if (resolvedSizes == null && flexGrow > 0f && mainSizeDefinite && !childIsOutOfFlow) {
                    android.util.Log.i(
                        "FlexSizeResolver",
                        "legacy weight fallback for ${component.id}/${child.id}: " +
                            "container main size not px-resolvable (row axis)"
                    )
                    childModifier = childModifier.weight(flexGrow)
                }

                // Resolved main size pins the child's width OUTERMOST so
                // basis/grow/shrink win over the placeholder's 50dp floor
                // (FR_GrowBasis b/c grew 40→93/145 on web; FR_ShrinkBasis
                // b shrank 100→58 — pixel-verified against web captures).
                var itemModifier: Modifier = Modifier
                if (childIsOutOfFlow) {
                    // Wave 8: an abspos/fixed child is sized by its OWN
                    // properties (css-position-3 §2.1), never by flex
                    // resolution or the container's constraint envelope —
                    // measure it unbounded so its specified size wins and
                    // overflows the container like the WPT refs
                    // (flex-abspos-staticpos-align-self-safe-001/002: a
                    // 69px box spilling out of a 50px flex container that
                    // Android was clamping to fit, natives 0.86-0.92).
                    // Wave 19: in WPT capture the FULL physical resolver
                    // places both axes (reverse directions + writing
                    // modes); the dark-stage path keeps the wave-18
                    // cross-only modifier byte-identically.
                    itemModifier = if (absposStatic != null)
                        absposStaticMeasure(
                            absposX, absposY, absposCbW.takeUnless { solePlace }, absposCbH,
                            endEdgeXDp = com.styleconverter.runtime.layout.position.FlexRowEndInset.endEdgePx(
                                component.properties, child.properties, absposCbW,
                                // Off the line it starts at the content start too.
                                onlyChild = sortedChildren.size == 1 || places != null,
                                ltr = LocalLayoutDirection.current == LayoutDirection.Ltr,
                                justifyPlaces = absposStatic.justifyTyped && places == null,
                            ),
                            outOfLineX = true.takeIf { places != null },
                        )
                    else
                        absposOverflowMeasure(absposCross, crossIsVertical = true)
                } else {
                    // Wave 25 CAL-RC4: the pin must be UNCLAMPED. Row hands
                    // each child only the main-axis space its predecessors
                    // left, and Modifier.width() constrains its request into
                    // that — so an overflowing line (6×50px `flex-shrink: 0`
                    // items in a 200px container, css-gaps
                    // flex-gap-decorations-008) squeezed its tail items to
                    // slivers instead of overflowing. §9.7's output IS the
                    // used main size; flexMainWidthPin forces it and lets the
                    // surplus overflow. Identical to Modifier.width whenever
                    // the line fits (the forced constraints are then already
                    // inside the incoming ones).
                    resolvedSizes?.get(index)?.let {
                        itemModifier = itemModifier.flexMainWidthPin(it.toFloat().dp)
                    }
                    // Wave 39 (lane A6) — css-flexbox-1 §4.5 automatic
                    // minimum size. This loop is also the fall-through for a
                    // flex container NO child of which declares a flex
                    // property (flexLineSpec's `anyFlex` gate returns null),
                    // and there Compose's Row hands a non-weighted item only
                    // the leftover main space — ZERO for a zero-width
                    // container, which collapsed the item to nothing. §4.5
                    // floors an `auto` main minimum at the content-based
                    // minimum instead, so the item OVERFLOWS. MEASURED on
                    // css-values/calc-size/calc-size-flex-001..003 (row
                    // half): the ref paints a 100×100 green square, iOS
                    // paints the 80-wide content minimum and passes, Android
                    // painted no green at all (0.9441 × 3). Applied only when
                    // §9.7 did NOT already pin a used main size (a pin IS the
                    // resolved size and already carries the §9.7.4 clamps),
                    // and composed-WPT-capture only — see FlexAutoMinSize.
                    //
                    // The gate is `lineSpec == null`, NOT `resolvedSizes ==
                    // null`: the diagnosed hole is precisely the line that
                    // never entered flex resolution AT ALL, and the wider
                    // predicate would also wrap the legacy-weight fallback
                    // (a line whose container main size is definite-but-not-px),
                    // which is a different, unmeasured shape.
                    //
                    // WAVE-39 HOTFIX: `MECHANISM_ENABLED` is measured-false,
                    // so this is a no-op today and `flexAutoMinMain` returns
                    // the receiver untouched (no extra layout node). The
                    // isolation numbers that disarmed it — 0 wins, 1 pass
                    // lost, 9 css-multicol captures lost — are in that
                    // constant's banner.
                    if (lineSpec == null) {
                        with(com.styleconverter.runtime.layout.flexbox.FlexAutoMinSize) {
                            itemModifier = itemModifier.flexAutoMinMain(
                                enabled = MECHANISM_ENABLED && LocalWptComposedMode.current,
                                rowAxis = true
                            )
                        }
                    }
                    if (stretches) itemModifier = itemModifier.fillMaxHeight()
                }

                Box(modifier = childModifier) {
                    // Wave 58 (L24 U1): this loop places the box by its size.
                    PlacedByFlexLoop(child, absposStatic != null) {
                        RenderComponent(child, itemModifier)
                    }
                }
            }
            }
        } else {
            PlaceholderContent(component.name, textColor, component.properties)
        }
    }

    /**
     * Render content in Column scope with AlignSelf, FlexGrow, and Order support.
     *
     * [mainArrangement] / [crossAlignment] mirror RenderRowContent: the
     * caller's Column arrangement values, re-used by the intrinsic path.
     */
    @Composable
    fun ColumnScope.RenderColumnContent(
        component: IRComponent,
        textColor: Color?,
        mainArrangement: Arrangement.Vertical = Arrangement.Top,
        crossAlignment: Alignment.Horizontal = Alignment.Start
    ) {
        if (!component.children.isNullOrEmpty()) {
            // Same css-flexbox-1 §9.7 rule as RenderRowContent, but the main
            // axis of a column flex container is BLOCK (height): free space
            // for flex-grow only exists when the container's height is
            // definite. Compose's weight would otherwise stretch the Column
            // to the full canvas height.
            val mainSizeDefinite = hasDefiniteSize(component.properties, widthAxis = false)
            // Wave 19 (lane FLEX): same WPT gate as the row loop — the
            // abspos static resolver never runs on the dark-stage corpus.
            val wptMode = LocalWptCaptureMode.current
            // Wave 47 (lane Z3) — column twin of the row loop's §8.3
            // cross-stretch inputs. The column cross axis is HORIZONTAL, so
            // the definite-cross gate reads the container's WIDTH. This arm
            // repaints calc-size-flex-004..006's items (0-wide × 100-tall
            // green under the frozen loop). Retro R2 (A11#12): capture-mode
            // independent — see FlexCrossStretch's banner.
            val containerItemsStretch = com.styleconverter.runtime.layout.flexbox
                .FlexCrossStretch.containerAlignItemsStretches(component.properties)
            // Column cross axis = horizontal → the container's WIDTH gates.
            val containerCrossDefinite = hasDefiniteSize(component.properties, widthAxis = true)
            // Sort children by order property; the line itself reads their auto margins (wave 59).
            val sortedChildren = com.styleconverter.runtime.layout.flexbox.FlexAutoMargins.items(
                sortByOrder(component.children), rowAxis = false, rtl = LocalLayoutDirection.current == LayoutDirection.Rtl)
            // §9.7 line inputs + static resolve — column main axis is
            // vertical (height). Same three-way outcome as the row path.
            val lineSpec = flexLineSpec(component, sortedChildren, rowAxis = false)
            val resolvedSizes = lineSpec?.let {
                com.styleconverter.runtime.layout.flexbox.FlexSizeResolver
                    .resolve(it.contentMainPx, it.gapPx, it.items)
            }
            // Same suppression rationale as RenderRowContent.
            CompositionLocalProvider(LocalSelfAlignmentHandled provides true) {
            if (lineSpec != null && resolvedSizes == null &&
                lineSpec.items.any { it.basisPx == null }
            ) {
                // Wave-9 intrinsic pass, block-axis flavour: content-sized
                // bases come from maxIntrinsicHeight at the container width.
                com.styleconverter.runtime.layout.flexbox.FlexIntrinsicColumn(
                    contentMainPx = lineSpec.contentMainPx,
                    gapPx = lineSpec.gapPx,
                    items = lineSpec.items,
                    cross = columnCrossPlacements(sortedChildren),
                    arrangement = mainArrangement,
                    containerCross = crossAlignment
                ) {
                    sortedChildren.forEach { child ->
                        // 1:1 measurable-per-item wrapper with the same
                        // min-constraint propagation as the row path (the
                        // resolved HEIGHT must reach the component root).
                        Box(com.styleconverter.runtime.layout.position.StickyPage.order(child), propagateMinConstraints = true) {
                            RenderComponent(child, Modifier)
                        }
                    }
                }
                return@CompositionLocalProvider
            }
            val places = linePlaces(component, rowAxis = false)
            sortedChildren.forEachIndexed { index, child ->
                // Same v2 single-union read as RenderRowContent — column
                // flex consumes only its own claim kinds.
                val childPlacement = com.styleconverter.runtime.core.placement
                    .ItemPlacementExtractor.extract(child.properties)
                val alignSelf = childPlacement.alignSelf
                val flexGrow = childPlacement.flex.grow
                // css-flexbox-1 §4.1 out-of-flow gate — same rationale as
                // the row loop: abspos/fixed children are not flex items;
                // alignment still derives their static position but every
                // sizing branch is gated off below.
                val childIsOutOfFlow = isOutOfFlowChild(child.properties)
                // Wave 47 (lane Z3): §8.3 — a definite WIDTH (column cross
                // axis) degrades any stretch to flex-start, mirroring the
                // row loop's childHeightDefinite read.
                val childWidthDefinite = hasDefiniteSize(child.properties, widthAxis = true)
                // The single stretch decision (FlexCrossStretch, JVM-pinned):
                // frozen behaviour outside composed-WPT capture (this loop
                // NEVER filled — explicit stretch mapped to Alignment.Start),
                // and the composed §6.4 auto→align-items resolution plus the
                // explicit-stretch fill inside it.
                val stretches = com.styleconverter.runtime.layout.flexbox.FlexCrossStretch
                    .effectiveStretch(
                        alignSelf = alignSelf,
                        rowAxis = false,
                        containerItemsStretch = containerItemsStretch,
                        containerCrossDefinite = containerCrossDefinite,
                        childCrossDefinite = childWidthDefinite,
                        childIsOutOfFlow = childIsOutOfFlow,
                        childGeneratesBox = com.styleconverter.runtime.layout.flexbox
                            .FlexCrossStretch.childGeneratesBox(child.properties),
                    )
                // Wave 19 (lane FLEX) — column twin of the row loop's full
                // resolve: physical (x,y) claims from the RAW wire, WPT
                // gated (dark-stage keeps the wave-18 machinery below).
                val absposStatic = if (childIsOutOfFlow && wptMode)
                    com.styleconverter.runtime.layout.flexbox.AbsposAlignItemsFallback
                        .resolve(component.properties, child.properties) else null
                // Definite container CONTENT extents (same read as the row
                // loop) — null keeps the wave-18 fits-fallback per axis.
                val absposCbW = if (absposStatic != null)
                    com.styleconverter.runtime.layout.flexbox.AbsposStaticPosition
                        .definiteExtentPx(component.properties, vertical = false) else null
                val absposCbH = if (absposStatic != null)
                    com.styleconverter.runtime.layout.flexbox.AbsposStaticPosition
                        .definiteExtentPx(component.properties, vertical = true) else null
                // The Column arrangement (justify-content) places the
                // reported box on Y for TYPED keywords — internal y stands
                // down then (arrangement double-count gate, row-loop twin).
                // Wave 57: see the Row twin.
                val solePlace = places?.get(index) ==
                    com.styleconverter.runtime.layout.flexbox.OutOfFlowInLine.Place.SOLE_ITEM
                val absposY = absposStatic?.y?.takeUnless { absposStatic.justifyTyped && !solePlace }
                val absposX = absposStatic?.x
                // Internal ownership of the loop's alignable axis (x).
                val internalX = absposX != null && absposCbW != null
                // Lane FLEX-SAFE (wave 18, kept as the non-WPT path) —
                // the column cross axis is HORIZONTAL, so the inset gate
                // checks left/right (css-position-3 §3.5) and the base
                // maps to horizontal alignments below.
                val absposCross = if (childIsOutOfFlow && absposStatic == null &&
                    !com.styleconverter.runtime.layout.flexbox.AbsposStaticAlignment
                        .hasCrossInset(child.properties, vertical = false)
                ) com.styleconverter.runtime.layout.flexbox.AbsposStaticAlignment
                    .resolveCross(child.properties) else null

                // Build modifier with align and weight
                var childModifier: Modifier = Modifier
                // Wave 19: align-modifier decision for the resolver path
                // (x is the Column loop's alignable axis) — row-loop twin.
                val staticAlign: Alignment.Horizontal? = when {
                    absposStatic == null -> null // non-WPT path decides below
                    // Internal placement owns x — pin the reported box to
                    // the START edge so the internal offset measures from
                    // the container's physical left edge regardless of the
                    // Column's align-items-derived horizontalAlignment.
                    internalX -> Alignment.Start
                    // Claim without a definite extent — wave-18 fits
                    // fallback by the PHYSICAL outcome (reversed flips
                    // start/end); the overflow half corrects inside.
                    absposX != null -> when (absposX.base) {
                        com.styleconverter.runtime.layout.flexbox.AbsposStaticAlignment.Base.START ->
                            if (absposX.reversed) Alignment.End else Alignment.Start
                        com.styleconverter.runtime.layout.flexbox.AbsposStaticAlignment.Base.CENTER ->
                            Alignment.CenterHorizontally
                        com.styleconverter.runtime.layout.flexbox.AbsposStaticAlignment.Base.END ->
                            if (absposX.reversed) Alignment.Start else Alignment.End
                    }
                    // css-position-3 §3.5: an explicit NON-auto inset
                    // replaces the static position — pin to the
                    // padding-box origin so the child's own
                    // PositionApplier owns the offset (RC-A5b's Android
                    // half, column flavour). Auto-tolerant reader
                    // (skeptic fix) — see the row-loop twin.
                    com.styleconverter.runtime.layout.flexbox.AbsposStaticPosition
                        .hasNonAutoInset(child.properties, vertical = false) -> Alignment.Start
                    // No claim → the legacy branch below stands.
                    else -> null
                }
                childModifier = if (staticAlign != null) {
                    childModifier.align(staticAlign)
                } else if (absposCross != null) when (absposCross.base) {
                    // Static-position base alignment of the reported box
                    // (overflow half lives in absposOverflowMeasure) —
                    // horizontal mirror of the row loop's mapping.
                    com.styleconverter.runtime.layout.flexbox.AbsposStaticAlignment.Base.START ->
                        childModifier.align(Alignment.Start)
                    com.styleconverter.runtime.layout.flexbox.AbsposStaticAlignment.Base.CENTER ->
                        childModifier.align(Alignment.CenterHorizontally)
                    com.styleconverter.runtime.layout.flexbox.AbsposStaticAlignment.Base.END ->
                        childModifier.align(Alignment.End)
                } else when (alignSelf) {
                    AlignSelf.FLEX_START -> childModifier.align(Alignment.Start)
                    AlignSelf.FLEX_END -> childModifier.align(Alignment.End)
                    AlignSelf.CENTER -> childModifier.align(Alignment.CenterHorizontally)
                    // Column cross axis is INLINE (width). The web harness
                    // wraps every unsized child in `width: fit-content`,
                    // which makes the cross size non-auto — so per
                    // css-flexbox-1 §8.3 stretch never actually stretches
                    // there and behaves as flex-start (pixel-verified:
                    // FC_AlignSelf `d` sits at content-left x=22 on web,
                    // not full-width). Mirror that: align Start, no fill.
                    // Compose's Column default would otherwise CENTER the
                    // child whenever align-items:center is set (0.963 row).
                    // Wave 47 (lane Z3): that fit-content wrapper only
                    // exists on the DARK-STAGE harness — the composed WPT
                    // page keeps the item's cross size genuinely auto, so
                    // the browser DOES stretch; `stretches` (composed-gated
                    // in FlexCrossStretch) fills there and Start stands
                    // everywhere else, byte-identically.
                    AlignSelf.STRETCH -> if (stretches) childModifier.fillMaxWidth()
                        else childModifier.align(Alignment.Start)
                    // Wave 47 (lane Z3): the `auto` → `align-items:
                    // normal/stretch` resolution (css-align-3 §6.2 / §7.2), composed
                    // arm only — repaints calc-size-flex-004..006's 0-wide
                    // items. BASELINE also lands here; never a stretch.
                    else -> if (stretches) childModifier.fillMaxWidth() else childModifier
                }

                // LAST-RESORT legacy weight — same gate + logging as the row
                // path: only percentage / unresolvable container heights land
                // here now that content-sized bases go through the intrinsic
                // pass above. Out-of-flow children never take weight (§4.1).
                if (resolvedSizes == null && flexGrow > 0f && mainSizeDefinite && !childIsOutOfFlow) {
                    android.util.Log.i(
                        "FlexSizeResolver",
                        "legacy weight fallback for ${component.id}/${child.id}: " +
                            "container main size not px-resolvable (column axis)"
                    )
                    childModifier = childModifier.weight(flexGrow)
                }

                // Resolved main size pins the child height (FC_GrowBasis
                // b/c grew 30→66/101 on web — pixel-verified).
                var itemModifier: Modifier = Modifier
                if (childIsOutOfFlow) {
                    // Wave 8: unbounded measure for the out-of-flow child —
                    // specified size wins and overflows the container
                    // (css-position-3 §2.1; see the row-loop twin for the
                    // fixture evidence). Wave 19: WPT capture routes through
                    // the full physical resolver; dark-stage keeps the
                    // wave-18 cross-only modifier byte-identically.
                    itemModifier = if (absposStatic != null)
                        absposStaticMeasure(absposX, absposY, absposCbW, absposCbH.takeUnless { solePlace },
                            outOfLineX = false.takeIf { places != null })
                    else
                        absposOverflowMeasure(absposCross, crossIsVertical = false)
                } else {
                    // Wave 25 CAL-RC4, column twin: same unclamped pin, block
                    // axis. A Column squeezes its tail children exactly the
                    // way a Row squeezes its tail items once the resolved
                    // sizes exceed the container's height.
                    resolvedSizes?.get(index)?.let {
                        itemModifier = itemModifier.flexMainHeightPin(it.toFloat().dp)
                    }
                    // Wave 39 (lane A6) — css-flexbox-1 §4.5 automatic
                    // minimum size, COLUMN twin of the row loop's floor (see
                    // that banner and FlexAutoMinSize for the mechanism). The
                    // measured half of the family here is
                    // css-values/calc-size/calc-size-flex-004..006:
                    // `flex-direction: column` containers with a ZERO height
                    // whose sole item holds a fixed 60/80px-tall grandchild.
                    // Android collapsed all three to nothing (0.9441 ×3)
                    // against iOS passes of 0.9754–0.9819. Same
                    // `lineSpec == null` gate as the row loop — see there.
                    // WAVE-39 HOTFIX: gated off with the row twin — see that
                    // call site and FlexAutoMinSize.MECHANISM_ENABLED.
                    if (lineSpec == null) {
                        with(com.styleconverter.runtime.layout.flexbox.FlexAutoMinSize) {
                            itemModifier = itemModifier.flexAutoMinMain(
                                enabled = MECHANISM_ENABLED && LocalWptComposedMode.current,
                                rowAxis = false
                            )
                        }
                    }
                    // Wave 47 (lane Z3): the item root itself must measure at
                    // the stretched cross size too (the row loop's
                    // fillMaxHeight twin) — the outer Box alone would report
                    // full width while the item inside hugged its content and
                    // painted narrow ink. Composed-gated via `stretches`.
                    if (stretches) itemModifier = itemModifier.fillMaxWidth()
                }

                Box(modifier = childModifier) {
                    // Wave 58 (L24 U1): this loop places the box by its size.
                    PlacedByFlexLoop(child, absposStatic != null) {
                        RenderComponent(child, itemModifier)
                    }
                }
            }
            }
        } else {
            PlaceholderContent(component.name, textColor, component.properties)
        }
    }

    /**
     * The extracted inputs of one non-wrapping flex line, in IR px (== dp)
     * units. Produced by [flexLineSpec]; consumed by BOTH resolution paths:
     * the static §9.7 pass (every base definite → [resolveFlexMainSizes])
     * and the wave-9 intrinsic-measure pass (some base content-sized →
     * FlexIntrinsicRow/Column fill the bases at measure time, #40).
     */
    internal data class FlexLineSpec(
        val contentMainPx: Double,
        val gapPx: Double,
        val items: List<com.styleconverter.runtime.layout.flexbox.FlexSizeResolver.Item>
    )

    /**
     * Statically run css-flexbox-1 §9.7 for a non-wrapping flex line.
     *
     * Returns the used main size (px) per child in [sortedChildren] order,
     * or null when the line isn't statically resolvable:
     *   - container main size isn't a definite px value, or
     *   - no child declares any flex property (nothing to resolve — keeps
     *     the legacy path byte-identical for plain rows/columns), or
     *   - some child's flex base is content-sized (flex-basis auto without
     *     a definite main-size property) — the renderer then hands the
     *     SAME spec to the intrinsic-measure layout instead of bailing to
     *     the legacy weight fallback (wave-9, #40).
     */
    internal fun resolveFlexMainSizes(
        component: IRComponent,
        sortedChildren: List<IRComponent>,
        rowAxis: Boolean
    ): List<Double>? = flexLineSpec(component, sortedChildren, rowAxis)?.let { spec ->
        com.styleconverter.runtime.layout.flexbox.FlexSizeResolver
            .resolve(spec.contentMainPx, spec.gapPx, spec.items)
    }

    /**
     * Extract the flex-line inputs (container content main size, gap, one
     * resolver Item per child) from the IR, or null when the line doesn't
     * participate in flex resolution at all:
     *   - no child declares any flex property (plain row/column), or
     *   - the container's main size isn't a definite px value (percentage /
     *     relative-unit sizes are only knowable at layout time — those keep
     *     the legacy weight fallback, logged at the call site).
     *
     * The per-item minimum mirrors the WEB harness wrapper
     * (`ComponentRenderer.tsx`): min = main-size ?? min-size ?? placeholder
     * floor (50px inline / 30px block) — that floor is what web's flex
     * algorithm clamps against (FR_GrowBasis `a`: basis 40 → rendered 50).
     * The maximum is the declared max-size property (max-width/max-height,
     * css-flexbox-1 §9.7 step 4.d max violations), +∞ when absent.
     */
    internal fun flexLineSpec(
        component: IRComponent,
        sortedChildren: List<IRComponent>,
        rowAxis: Boolean
    ): FlexLineSpec? {
        // Only engage when some child actually declares a flex property —
        // otherwise this is a plain Row/Column and legacy behaviour stands.
        // Retro R2 (A7#0, css-flexbox-1 §4.1): an absolutely-positioned
        // child of a flex container "does not participate in flex layout"
        // — its flex-basis/grow/shrink are inert, so it must not be the
        // reason a line engages either. Before this gate the 12 single-
        // abspos-child containers of css-flexbox/flexbox-abspos-child-002
        // engaged on the abspos child's own FlexBasis, and the ones whose
        // basis was not px-shaped fell into the intrinsic pass, which
        // measured the abspos child as an in-flow 50px-floor item (the
        // 50px-wide teal bars in the wave49-final Android capture).
        val anyFlex = sortedChildren.any { c ->
            !isOutOfFlowChild(c.properties) &&
                c.properties.any { it.type == "FlexBasis" || it.type == "FlexGrow" || it.type == "FlexShrink" }
        }
        if (!anyFlex) return null

        val props = component.properties
        // Declared main size (border-box — web sets box-sizing: border-box
        // globally, and the Compose chain is width→…→padding-last which is
        // border-box too).
        val mainPx = (if (rowAxis) pxOf(props, "Width", "InlineSize")
            else pxOf(props, "Height", "BlockSize")) ?: return null
        // Content box = declared size minus padding + border bands on the
        // main axis (both consume interior space under border-box).
        val padStart = (if (rowAxis) pxOf(props, "PaddingLeft", "PaddingInlineStart")
            else pxOf(props, "PaddingTop", "PaddingBlockStart")) ?: 0.0
        val padEnd = (if (rowAxis) pxOf(props, "PaddingRight", "PaddingInlineEnd")
            else pxOf(props, "PaddingBottom", "PaddingBlockEnd")) ?: 0.0
        val borderStart = (if (rowAxis) pxOf(props, "BorderLeftWidth")
            else pxOf(props, "BorderTopWidth")) ?: 0.0
        val borderEnd = (if (rowAxis) pxOf(props, "BorderRightWidth")
            else pxOf(props, "BorderBottomWidth")) ?: 0.0
        val contentMain = mainPx - padStart - padEnd - borderStart - borderEnd

        // Main-axis gap: column-gap separates row items, row-gap column items.
        val gap = (if (rowAxis) pxOf(props, "ColumnGap", "Gap")
            else pxOf(props, "RowGap", "Gap")) ?: 0.0

        val items = sortedChildren.map { child ->
            val cp = child.properties
            val mainSize = if (rowAxis) pxOf(cp, "Width", "InlineSize")
                else pxOf(cp, "Height", "BlockSize")
            val minSize = if (rowAxis) pxOf(cp, "MinWidth", "MinInlineSize")
                else pxOf(cp, "MinHeight", "MinBlockSize")
            // Declared main-axis maximum — feeds the §9.7.4.d max-violation
            // clamp (an item never grows past its max-width/max-height).
            val maxSize = if (rowAxis) pxOf(cp, "MaxWidth", "MaxInlineSize")
                else pxOf(cp, "MaxHeight", "MaxBlockSize")
            // Retro R2 (A7#0, css-flexbox-1 §4.1): an out-of-flow child is
            // not a flex item — it takes NO main-axis space from the line
            // (its size comes from its own static-position measure in the
            // loops below, which already skip the resolved pin for it). The
            // item list must stay 1:1 with sortedChildren (the loops index
            // resolvedSizes by position and the intrinsic Layout maps
            // measurables by position), so the child keeps a slot: an
            // inflexible zero-base, zero-band item that resolves to 0 and
            // perturbs neither §9.7 pass. Known residual, documented not
            // silent: the intrinsic pass (FlexIntrinsicRow/Column) has never
            // routed out-of-flow children through absposStaticMeasure, so a
            // MIXED line (content-sized in-flow items + an abspos sibling)
            // measures that sibling at 0 there — zero wave49-final cells
            // carry that shape. Executed scan of all 1435 per-test IR docs:
            // 172 flex containers hold an abspos child; 6 are mixed lines,
            // none with a content-sized in-flow flex item (the one with an
            // in-flow flex item, calc-size-flex-007 __1, is wrap-reverse
            // and never reaches this nowrap spec); the 12 whose abspos
            // child itself carries flex props are all single-child
            // (flexbox-abspos-child-002) and now take the `anyFlex ==
            // false` legacy path above.
            if (isOutOfFlowChild(cp)) {
                return@map com.styleconverter.runtime.layout.flexbox.FlexSizeResolver.Item(
                    basisPx = 0.0, grow = 0.0, shrink = 0.0, minPx = 0.0, maxPx = 0.0
                )
            }
            // v2 placement contract: the child's flex claims come from
            // the single ITEM union (grow 0 / shrink 1 / basis auto are
            // the CSS-initial defaults the union carries for absent
            // fields — design §2.2 resolution rule).
            val flexClaims = com.styleconverter.runtime.core.placement
                .ItemPlacementExtractor.extract(cp).flex
            // Retro R2 (A7#0, css-flexbox-1 §7.2.3): a PERCENT flex-basis
            // resolves against the flex container's inner main size — the
            // definite `contentMain` this spec already demanded above. The
            // `min(…, contentMain)` clamp is the iOS twin's rule verbatim
            // (ComponentRenderer.swift:2601 nowrap, :2733 wrap plan, and
            // FlowLayout.swift:213),
            // kept so the three runtimes agree on the wire; a >100% basis
            // with flex-shrink:0 is where that clamp and the browser would
            // differ — zero wave49-final carriers (values 0/50/80/100).
            // Before this arm the bare-number wire resolved to NO basis, the
            // line was declared content-sized, and the item measured at the
            // 50px placeholder floor instead of its percentage.
            val basisFromPercent = flexClaims.basisPercent?.let { pct ->
                minOf(contentMain * pct / 100.0, contentMain)
            }
            com.styleconverter.runtime.layout.flexbox.FlexSizeResolver.Item(
                // Used flex basis: flex-basis (px, else percent), else the
                // main-size property, else content (null → intrinsic pass).
                basisPx = flexClaims.basisPx ?: basisFromPercent ?: mainSize,
                grow = flexClaims.grow.toDouble(),
                shrink = flexClaims.shrink.toDouble(),
                // Web wrapper: minWidth = width || min-width || 50px (30px
                // floor on the block axis).
                minPx = mainSize ?: minSize ?: (if (rowAxis) 50.0 else 30.0),
                maxPx = maxSize ?: Double.POSITIVE_INFINITY
            )
        }
        return FlexLineSpec(contentMain, gap, items)
    }

    /**
     * Wave 25 CAL-RC5 — the wrapping ROW's cross-placement plan, or null to
     * keep the frozen FlowRow path.
     *
     * Returns a list index-aligned with `sortByOrder(component.children)`
     * (the order FlexWrapRow's content lambda emits) ONLY when at least one
     * item genuinely stretches, so a wrapping container that needs nothing
     * from the custom layout never enters it.
     *
     * STRETCH ELIGIBILITY is the CSS rule, not an approximation:
     * css-flexbox-1 §8.3 — `align-self: auto` resolves to the container's
     * `align-items`, whose initial value `normal` behaves as `stretch` in a
     * flex container (which is why extractDisplayConfig defaults alignItems
     * to STRETCH), and stretch only applies to an item whose CROSS size
     * (height, for a row) is `auto`.
     *
     * The four null gates are the RenderContent features FlexWrapRow's
     * content lambda does not reproduce. Each is a real behaviour, not a
     * hedge — falling into the wrap layout would silently drop it:
     *   1. a leading `_text` run (rendered as an inline sibling),
     *   2. list markers (`<li>` children of a list parent),
     *   3. non-static children (abspos/fixed get RenderAbsoluteChild; a
     *      negative-z relative child gets the backdrop layer),
     *   4. no children at all (the childless case is demoted to Box far
     *      above this call, so this is belt-and-braces).
     */
    private fun wrapRowStretchPlan(
        component: IRComponent,
        displayConfig: DisplayConfig,
        // Wave 47 (lane Z7): false lets a §9.6 positioning keyword route
        // through FlexWrapRow with a plan even when no item stretches —
        // the guard clauses below still refuse containers the wrap
        // layout cannot render (text, markers, non-static children).
        requireStretch: Boolean = true
    ): List<com.styleconverter.runtime.layout.flexbox.FlexCrossPlacement>? {
        val children = component.children
        if (children.isNullOrEmpty()) return null
        if (!component._text.isNullOrEmpty()) return null
        if (ListStyleExtractor.uaMarkerDefault(component._tag?.lowercase()) != null) return null
        if (children.any { extractPositionType(it.properties) != PositionType.STATIC }) return null
        // `normal` and `stretch` both arrive here as STRETCH — see the
        // extractDisplayConfig AlignItems mapping's `else` arm.
        val containerStretches = displayConfig.alignItems == AlignItems.STRETCH
        val plan = sortByOrder(children).map { child ->
            val alignSelf = com.styleconverter.runtime.core.placement
                .ItemPlacementExtractor.extract(child.properties).alignSelf
            // A declared height makes the item's cross size definite, and
            // §8.3 then degrades stretch to flex-start.
            val crossAuto = !hasDefiniteSize(child.properties, widthAxis = false)
            when (alignSelf) {
                AlignSelf.FLEX_START -> com.styleconverter.runtime.layout.flexbox.FlexCrossPlacement.START
                AlignSelf.FLEX_END -> com.styleconverter.runtime.layout.flexbox.FlexCrossPlacement.END
                AlignSelf.CENTER -> com.styleconverter.runtime.layout.flexbox.FlexCrossPlacement.CENTER
                // Baseline has no Compose cross-axis equivalent — the same
                // flex-start approximation FlexboxApplier documents.
                AlignSelf.BASELINE -> com.styleconverter.runtime.layout.flexbox.FlexCrossPlacement.START
                AlignSelf.STRETCH ->
                    if (crossAuto) com.styleconverter.runtime.layout.flexbox.FlexCrossPlacement.STRETCH
                    else com.styleconverter.runtime.layout.flexbox.FlexCrossPlacement.START
                // AUTO → inherit the container's align-items.
                AlignSelf.AUTO ->
                    if (containerStretches && crossAuto)
                        com.styleconverter.runtime.layout.flexbox.FlexCrossPlacement.STRETCH
                    else com.styleconverter.runtime.layout.flexbox.FlexCrossPlacement.DEFAULT
            }
        }
        return plan.takeIf {
            // Wave 47: a positioning-keyword caller takes the plan as-is
            // (its LINES need the wrap layout, stretch or not).
            // Wave 58 (L25 U4): an item off its line's start needs the lines too.
            !requireStretch || com.styleconverter.runtime.layout.flexbox.FlexWrapLines.itemsNeedLines(
                it, plainWrap = displayConfig.flexWrap == FlexWrap.WRAP,
                containerOffStart = displayConfig.alignItems == AlignItems.CENTER ||
                    displayConfig.alignItems == AlignItems.FLEX_END)
        }
    }

    /**
     * Wave 48 (lane W7) — the COLUMN twin of [wrapRowStretchPlan]: the
     * cross axis of a column container is INLINE, so "cross auto" is an
     * undeclared WIDTH and stretch fills the line's width band
     * (css-flexbox-1 §8.3/§8.4 on the transposed axis). Identical guard
     * clauses — the four RenderContent features FlexWrapColumn's content
     * lambda does not reproduce (leading `_text`, list markers,
     * non-static children, no children) refuse the container instead of
     * silently dropping a behaviour.
     *
     * Same [requireStretch] contract as the row twin: false lets a §9.6
     * positioning keyword or the line-stretch route (wave 48 — see
     * FlexWrapLines.routesForLineStretch) take the placements even when
     * nothing stretches, because their LINE geometry still needs the
     * real wrap layout.
     */
    private fun wrapColumnStretchPlan(
        component: IRComponent,
        displayConfig: DisplayConfig,
        requireStretch: Boolean = true
    ): List<com.styleconverter.runtime.layout.flexbox.FlexCrossPlacement>? {
        val children = component.children
        if (children.isNullOrEmpty()) return null
        if (!component._text.isNullOrEmpty()) return null
        if (ListStyleExtractor.uaMarkerDefault(component._tag?.lowercase()) != null) return null
        if (children.any { extractPositionType(it.properties) != PositionType.STATIC }) return null
        // `normal` and `stretch` both arrive here as STRETCH — see the
        // extractDisplayConfig AlignItems mapping's `else` arm.
        val containerStretches = displayConfig.alignItems == AlignItems.STRETCH
        val plan = sortByOrder(children).map { child ->
            val alignSelf = com.styleconverter.runtime.core.placement
                .ItemPlacementExtractor.extract(child.properties).alignSelf
            // A declared WIDTH makes the item's cross size definite on
            // this axis, and §8.3 then degrades stretch to flex-start.
            val crossAuto = !hasDefiniteSize(child.properties, widthAxis = true)
            when (alignSelf) {
                AlignSelf.FLEX_START -> com.styleconverter.runtime.layout.flexbox.FlexCrossPlacement.START
                AlignSelf.FLEX_END -> com.styleconverter.runtime.layout.flexbox.FlexCrossPlacement.END
                AlignSelf.CENTER -> com.styleconverter.runtime.layout.flexbox.FlexCrossPlacement.CENTER
                // Baseline has no Compose cross-axis equivalent — the same
                // flex-start approximation FlexboxApplier documents.
                AlignSelf.BASELINE -> com.styleconverter.runtime.layout.flexbox.FlexCrossPlacement.START
                AlignSelf.STRETCH ->
                    if (crossAuto) com.styleconverter.runtime.layout.flexbox.FlexCrossPlacement.STRETCH
                    else com.styleconverter.runtime.layout.flexbox.FlexCrossPlacement.START
                // AUTO → inherit the container's align-items.
                AlignSelf.AUTO ->
                    if (containerStretches && crossAuto)
                        com.styleconverter.runtime.layout.flexbox.FlexCrossPlacement.STRETCH
                    else com.styleconverter.runtime.layout.flexbox.FlexCrossPlacement.DEFAULT
            }
        }
        return plan.takeIf {
            // Wave 58 (L25 U4): an item off its line's start needs the lines too.
            !requireStretch || com.styleconverter.runtime.layout.flexbox.FlexWrapLines.itemsNeedLines(
                it, plainWrap = displayConfig.flexWrap == FlexWrap.WRAP,
                containerOffStart = displayConfig.alignItems == AlignItems.CENTER ||
                    displayConfig.alignItems == AlignItems.FLEX_END)
        }
    }

    /**
     * Per-child cross placements for the intrinsic ROW layout — the same
     * `align-self` mapping the static path applies via RowScope.align:
     * flex-start→top, flex-end→bottom, center→center, stretch→fill ONLY
     * when the child's cross (height) is auto (css-flexbox-1 §8.3), and
     * auto/absent→DEFAULT (container align-items decides).
     */
    private fun rowCrossPlacements(
        sortedChildren: List<IRComponent>
    ): List<com.styleconverter.runtime.layout.flexbox.FlexCrossPlacement> =
        sortedChildren.map { child ->
            // Single ITEM-union read, same as the static loop.
            val alignSelf = com.styleconverter.runtime.core.placement
                .ItemPlacementExtractor.extract(child.properties).alignSelf
            when (alignSelf) {
                AlignSelf.FLEX_START -> com.styleconverter.runtime.layout.flexbox.FlexCrossPlacement.START
                AlignSelf.FLEX_END -> com.styleconverter.runtime.layout.flexbox.FlexCrossPlacement.END
                AlignSelf.CENTER -> com.styleconverter.runtime.layout.flexbox.FlexCrossPlacement.CENTER
                // Definite-height stretch degrades to flex-start (§8.3).
                AlignSelf.STRETCH ->
                    if (!hasDefiniteSize(child.properties, widthAxis = false))
                        com.styleconverter.runtime.layout.flexbox.FlexCrossPlacement.STRETCH
                    else com.styleconverter.runtime.layout.flexbox.FlexCrossPlacement.START
                else -> com.styleconverter.runtime.layout.flexbox.FlexCrossPlacement.DEFAULT
            }
        }

    /**
     * Column twin of [rowCrossPlacements]. STRETCH maps to START outright:
     * the web reference wraps unsized children in `width: fit-content`
     * (a non-auto cross size), so §8.3 stretch never actually stretches
     * there — mirrored from the static column loop's STRETCH→Start.
     */
    private fun columnCrossPlacements(
        sortedChildren: List<IRComponent>
    ): List<com.styleconverter.runtime.layout.flexbox.FlexCrossPlacement> =
        sortedChildren.map { child ->
            val alignSelf = com.styleconverter.runtime.core.placement
                .ItemPlacementExtractor.extract(child.properties).alignSelf
            when (alignSelf) {
                AlignSelf.FLEX_START, AlignSelf.STRETCH ->
                    com.styleconverter.runtime.layout.flexbox.FlexCrossPlacement.START
                AlignSelf.FLEX_END -> com.styleconverter.runtime.layout.flexbox.FlexCrossPlacement.END
                AlignSelf.CENTER -> com.styleconverter.runtime.layout.flexbox.FlexCrossPlacement.CENTER
                else -> com.styleconverter.runtime.layout.flexbox.FlexCrossPlacement.DEFAULT
            }
        }

    /**
     * First px-resolvable value among [types], reading both length IR
     * shapes: `{"type":"length","px":N}` (Width/Height/Gap) and the bare
     * `{"px":N}` SizeValue shape (padding, logical sizes, borders).
     */
    private fun pxOf(properties: List<IRProperty>, vararg types: String): Double? {
        for (t in types) {
            val data = properties.firstOrNull { it.type == t }?.data ?: continue
            val obj = data as? JsonObject ?: continue
            val px = obj["px"]?.jsonPrimitive?.doubleOrNull
            if (px != null) return px
        }
        return null
    }

    // NOTE (v2 placement contract): the private flexBasisPx /
    // extractFlexShrink / extractFlexGrow copies were DELETED — every
    // flex claim now flows through the single ITEM union
    // (core/placement/ItemPlacementExtractor), read once per child in
    // RenderRowContent / RenderColumnContent / resolveFlexMainSizes.

    /**
     * Extract align-self value from properties.
     *
     * Internal (not private) so the unit test can pin the LIVE render-path
     * mapping directly — see ComponentRendererAlignSelfTest. The parsing
     * itself moved to core/placement/ItemPlacementExtractor (the v2
     * single-owner rule for ITEM-scoped properties — this delegation is
     * what guarantees a future keyword fix can no longer land in a dead
     * copy while the live path lags, the original ANCHOR_CENTER failure
     * mode).
     */
    internal fun extractAlignSelf(properties: List<IRProperty>): AlignSelf =
        com.styleconverter.runtime.core.placement.ItemPlacementExtractor.alignSelf(properties)

    enum class AlignSelf {
        AUTO, FLEX_START, FLEX_END, CENTER, STRETCH, BASELINE
    }

    /**
     * Justify-self values for grid item alignment along the inline (row) axis.
     */
    enum class JustifySelf {
        AUTO, NORMAL, START, END, CENTER, STRETCH, FLEX_START, FLEX_END, SELF_START, SELF_END, LEFT, RIGHT, BASELINE
    }

    /**
     * Extract order value from properties.
     * CSS order: integer (default 0), lower values appear first.
     * Delegates to the single ITEM-scope owner (core/placement).
     */
    fun extractOrder(properties: List<IRProperty>): Int =
        com.styleconverter.runtime.core.placement.ItemPlacementExtractor.order(properties)

    /**
     * Extract justify-self value from properties.
     * Delegates to the single ITEM-scope owner (core/placement).
     */
    fun extractJustifySelf(properties: List<IRProperty>): JustifySelf =
        com.styleconverter.runtime.core.placement.ItemPlacementExtractor.justifySelf(properties)

    /** Wave 58 (L25 U3): the stretch of an auto-height row's items, or null when nothing
     *  stretches or FlexIntrinsicRow lays the line out, which stretches its items itself. */
    private fun autoLineStretch(
        component: IRComponent
    ): com.styleconverter.runtime.layout.flexbox.FlexAutoLineStretch? =
        com.styleconverter.runtime.layout.flexbox.FlexAutoLineStretch().takeIf {
            com.styleconverter.runtime.layout.flexbox.FlexAutoLineStretch.engages(
                component, hasDefiniteSize(component.properties, widthAxis = false),
                isOutOfFlow = ::isOutOfFlowChild,
                hasDefiniteHeight = { hasDefiniteSize(it, widthAxis = false) },
            ) && flexLineSpec(component, sortByOrder(component.children!!), rowAxis = true)
                ?.items?.any { it.basisPx == null } != true
        }

    /**
     * Sort children by their order property.
     * Items with lower order values appear first.
     * Items with same order maintain their source order (stable sort).
     */
    fun sortByOrder(children: List<IRComponent>): List<IRComponent> {
        return children.mapIndexed { index, child -> IndexedChild(index, child) }
            .sortedWith(compareBy(
                { extractOrder(it.child.properties) },
                { it.originalIndex }
            ))
            .map { it.child }
    }

    private data class IndexedChild(val originalIndex: Int, val child: IRComponent)

    /**
     * True when an empty container should be demoted to block layout.
     *
     * Mirrors the web harness (`ComponentRenderer.tsx`): components with no
     * children force `display: block` when their declared display is
     * grid / flex / inline-grid / inline-flex, because track/arrangement
     * layout is meaningless around a lone placeholder label. Pure function
     * (no Compose deps) so the JVM unit suite can pin the rule.
     */
    internal fun demotesEmptyContainer(
        type: DisplayType, childrenEmpty: Boolean,
        // Wave 58 (L25 U11): a table's own text is an anonymous cell (CSS 2.1
        // §17.2.1), and one cell is a block; the rows below draw children only.
        hasText: Boolean = false
    ): Boolean {
        if (!childrenEmpty) return false
        if (type == DisplayType.TABLE) return hasText
        return type == DisplayType.FLEX_ROW ||
            type == DisplayType.FLEX_COLUMN ||
            type == DisplayType.GRID
    }

    /**
     * True when the placeholder text node should fill the parent's content
     * width (the Compose analogue of the web placeholder's
     * `display: block` span).
     *
     * CSS: a block-level text container spans 100% of the containing
     * block, which is what makes `text-align: center/right` visible. The
     * web harness wrapper defaults to `width: fit-content` (box hugs the
     * text — alignment is a no-op) UNLESS the IR declares a definite
     * width, in which case the block span stretches to it. We replicate
     * exactly that: fill only when a definite Width/InlineSize is present
     * (`length` with a resolved px, or `percentage`) — never for `auto` /
     * unresolvable (null px) values, where filling would blow the
     * wrap-content box out to the canvas width.
     */
    internal fun placeholderFillsParentWidth(properties: List<IRProperty>): Boolean =
        hasDefiniteSize(properties, widthAxis = true)

    /**
     * True when the IR declares a DEFINITE size on the given axis — an
     * absolute length the parser resolved to px, or a percentage (which
     * resolves against the parent at layout time). `auto`, unresolvable
     * relative units (em/vw/calc → px:null), and absent declarations are
     * all indefinite. Drives both the placeholder block-span rule and the
     * flex-grow gating (free space only exists on a definite main axis).
     */
    internal fun hasDefiniteSize(properties: List<IRProperty>, widthAxis: Boolean): Boolean {
        val types = if (widthAxis) setOf("Width", "InlineSize") else setOf("Height", "BlockSize")
        return properties.any { prop ->
            (prop.type in types) && run {
                val obj = prop.data as? JsonObject ?: return@run false
                when (obj["type"]?.jsonPrimitive?.contentOrNull) {
                    // Absolute length — definite only when the parser
                    // resolved it to px (em/vw/calc serialize px:null).
                    "length" -> obj["px"]?.jsonPrimitive?.doubleOrNull != null
                    // Percentages resolve against the parent at layout
                    // time (SizingApplier → fillMaxWidth(fraction)), so
                    // the box is always definite.
                    "percentage" -> obj["value"]?.jsonPrimitive?.doubleOrNull != null
                    // Logical sizes (InlineSize/BlockSize) ship the bare
                    // SizeValue shape `{"px":N}` with NO type tag — the
                    // Sizing_BoxModel fixture's `inline-size: 250px` was
                    // invisible to this check and the box fell back to the
                    // earlier `width: 240px`.
                    null -> obj["px"]?.jsonPrimitive?.doubleOrNull != null
                    else -> false
                }
            }
        }
    }

    /**
     * Placeholder content showing component name with text styling support.
     *
     * @param name The component name to display
     * @param textColor Optional text color override
     * @param properties IR properties for styling
     * @param itemIndex Index for numbered list markers (default 0)
     * @param rawText Optional verbatim source-text override. When non-null
     *   and non-empty, replaces the underscore-stripped `name` as the
     *   visible string. Powers the IR `_text` channel (swarm-001
     *   css-color__color-001 leaf-text fix, swarm-002 mixed-content fix).
     *   text-transform APPLIES to it — see [placeholderDisplayText].
     *   Absent rawText → existing placeholder behaviour, preserving the
     *   327-pair baseline.
     */
    @Composable
    internal fun PlaceholderContent(
        name: String,
        textColor: Color?,
        properties: List<IRProperty> = emptyList(),
        itemIndex: Int = 0,
        rawText: String? = null,
        // Wave 22 (lane DECOR, B-RC4b) — the merged `meta.decorations`
        // wire for a COLLAPSED inline run: the ordered, ancestor-first
        // list of every decorating box's line and its OWN color
        // (css-text-decor-3 §2.1 propagation + §2.2 per-box color). Wire
        // shape [{line, color?}] with `color` the AUTHORED CSS token
        // (absent = currentColor), turned into this list by
        // DecorationWire.toDecorationLines — see its banner for why the
        // token is resolved in the runtime and not in the converter.
        //
        // THREE STATES, all meaningful:
        //   null  → not a collapsed run (every legacy document): the pass
        //           synthesizes this component's own three flags exactly
        //           as before, so the dark-stage 327 baselines cannot move.
        //   list  → AUTHORITATIVE: it is the complete line set, the
        //           component's own flags are ignored, and the built-ins
        //           are suppressed (see `paintedTextStyle` below).
        //   empty → ALSO authoritative, and it says "no lines": paint
        //           nothing AND still suppress the built-ins, or the
        //           merged flat bag repaints what the wire just retired.
        // The full seam is live: extractor `_decorations` → converter
        // `meta.decorations` → IRDocumentDecoder → IRComponent.decorations
        // → DecorationWire → here.
        decorations: List<com.styleconverter.runtime.typography.DecorationColorOps.DecorationLine>? = null,
        // Wave 45 (lane X2) — the inline-fold ATOM RING: the painted empty
        // members of a folded runs host, one per U+FFFC marker in
        // [rawText], marker order (InlineRunFold.Outcome.Folded.atoms).
        // Only the fold seam passes this; null (every other caller, and
        // every atom-less fold) leaves this function byte-identical to
        // wave 44. Resolved HERE rather than at the seam because the ring
        // geometry needs this function's own effectiveFontSize (e.g.
        // inherit-computed-001's host declares `font-size: larger`, which
        // only the typography pipeline below resolves to 19.2px) and its
        // effectiveColor (the css-color-4 §7.1 currentColor base).
        inlineAtoms: List<com.styleconverter.runtime.typography.inline.InlineRunFold.Atom>? = null,
        // Wave 47 (lane Z6) — the inline-fold STYLED-SPAN RING: the styled
        // members of a folded runs host, each a range over [rawText] (the
        // fold's merged string) plus its typed attribution
        // (InlineRunFold.Span / InlineSpanRing.Style). Overlaid HERE, on
        // the FINAL AnnotatedString — after the soft-hyphen strip and the
        // rule-B pre-break, whose character surgery the ranges are mapped
        // through (InlineSpanRing.alignment) — because only this function
        // knows the final string and the resolved paragraph font size the
        // em-factor sizes multiply. null (every caller but the fold seam,
        // and every span-less fold) keeps this function byte-identical to
        // wave 45.
        inlineSpans: List<com.styleconverter.runtime.typography.inline.InlineRunFold.Span>? = null,
        // Wave 57 (lane L3) — the decoration lines of a folded host's members
        // (InlineRunFold.Outcome.Folded.lines), painted after this box's own.
        memberDecorations: List<com.styleconverter.runtime.typography.DecorationColorOps.DecorationLine> = emptyList(),
        // Wave 56 (R1) — the `inside` ::marker on this text's first line, or "".
        // Never passed together with [inlineAtoms] / [inlineSpans], whose
        // ranges count from the start of [rawText].
        leadingMarker: String = "",
        // Wave 58 (L14 U5) — this inline box's own background, line by line.
        fragments: InlineBoxFragments? = null,
        // Wave 59 (lane L3): the boxes of a folded host's members (Folded.boxes).
        memberBoxes: List<com.styleconverter.runtime.typography.inline.MemberBox> = emptyList(),
        memberMarks: List<com.styleconverter.runtime.typography.inline.MemberEmphasis> = emptyList(),
    ) {
        // When rawText is supplied (the IR's `_text` channel), it wins
        // over the synthesised "Component Name" placeholder. For legacy
        // fixtures with no _text we fall through to the
        // underscore-stripped name path. Both paths run text-transform —
        // see placeholderDisplayText for why (the old rawText bypass was
        // based on a false claim that the extractor pre-transformed it).
        val hasRawText = !rawText.isNullOrEmpty()
        // Wave 60, round 6: the last line feed of `<pre>` text ends a line and opens none.
        @Suppress("NAME_SHADOWING") val rawText = if (rawText?.endsWith('\n') == true)
            com.styleconverter.runtime.typography.inline.FoldLine(properties).closed(rawText) else rawText
        // WPT-capture-mode gate (mirrors the web harness's WPT_MODE label
        // suppression): in WPT capture the browser-reference shows no
        // component-name text, so when we'd fall back to the SYNTHESIZED name
        // (no real `_text`) we render NOTHING. Real leading text (hasRawText)
        // is never suppressed. Default mode → LocalWptCaptureMode is false →
        // this is a no-op, keeping the 327-pair baseline byte-identical.
        if (shouldSuppressSynthesizedName(LocalWptCaptureMode.current, rawText)) return
        // ── No synthesized-name label in the runtime (wave 51, PR A) ─────
        // A component with NO real leading text (`_text` null/empty) renders
        // NO text at all here: its styled box is painted by the modifier
        // chain above, and nothing stands in for the missing content. The
        // component-name debug label that used to be composed further down
        // this function (first a font-stack Text, then a block-font
        // placeholder Layout node from BlockLabel.kt) is now HARNESS CHROME —
        // the android-harness's `CaptureCanvas` draws it as a sibling layer
        // over the whole capture root, AFTER this component's paint, from
        // the PLAIN component name, at the capture frame's (8,6), gated by
        // the same `LocalWptCaptureMode` flag `shouldSuppressSynthesizedName`
        // reads above. Drawing it INSIDE the element (here) put the ink
        // through the element's own paint chain — offset by margin/relative
        // insets/translate, rotated and zoomed with it, clipped by filter and
        // blend layers, truncated at the CONTENT width where web/iOS used the
        // border-box width — so the three platforms' captures disagreed on
        // where the label sat. Normative rule: docs/DYNAMIC_CAPTURE.md
        // "Harness label chrome". Not a silent fallthrough: the label is
        // drawn elsewhere, not dropped.
        //
        // The return sits HERE, directly after the WPT gate (wave 51 PR A
        // skeptic nit), so a nameless leaf leaves BEFORE placeholderDisplayText
        // / applyTabSize / SoftHyphenPolicy / AutoHyphenation below run: each
        // of those shapes a display string this branch would only discard,
        // and the `hyphens: auto` PropertyTracker breadcrumb below must not
        // fire for a component that paints no text. Every REAL-`_text` path
        // is byte-identical: that work now runs iff hasRawText, i.e. exactly
        // when its result is painted. The gate above stays as the named seam
        // WptCaptureModeTest pins; it never fires for real text, so this
        // return only subsumes the nameless case it already covered.
        if (!hasRawText) return
        // The marker goes in front AFTER text-transform: the UA sheet gives
        // ::marker `text-transform: none` (css-lists-3 Appendix A).
        var displayText = leadingMarker + placeholderDisplayText(name, rawText, properties)

        // Extract tab-size and process tabs in text
        val tabConfig = TextStyleApplier.extractTabSize(properties)
        val keepsTabs = com.styleconverter.runtime.typography.inline.StackedRunText.preservesSpaces(properties)
        displayText = TextStyleApplier.applyTabSize(displayText, tabConfig, measured = keepsTabs)

        // Wave 37 (lane W7, rule A) — `hyphens: none` (css-text-3 §5.3):
        // U+00AD SOFT HYPHEN must not be a break opportunity. The twin of
        // the iOS PlaceholderLabel strip, and DELIBERATELY KEPT even though
        // it is measured-INERT on Compose today. The measurement, so the
        // next wave does not redo it:
        //
        //   Compose's default is `TextStyle.hyphens = Hyphens.None`, which
        //   sets Minikin's hyphenationFrequency to NONE — and Minikin then
        //   ignores U+00AD outright. So Android ALREADY renders `hyphens:
        //   none` correctly for soft hyphens, and the break it does take in
        //   css-text/hyphens-none-011 is the ordinary emergency CHARACTER
        //   break, not a soft-hyphen break. PROVEN by feeding a per-test IR
        //   with the soft hyphens deleted upstream: the emulator capture
        //   came back byte-identical (sha1 943f2b18…, both runs), i.e. the
        //   glyphs Android breaks between do not depend on U+00AD at all.
        //   iOS is the platform that needed the repair: TextKit honours soft
        //   hyphens unconditionally (device-measured 0.8181 → 0.9017 on that
        //   same test once they are stripped).
        //
        // It stays because it is a GUARD with a named trigger, not
        // decoration: the moment a future wave turns `TextStyle.hyphens =
        // Hyphens.Auto` on — the obvious closing move for
        // `requires-hyphenation-dictionary` once the IR carries a language —
        // Minikin starts honouring U+00AD, and without this strip `hyphens:
        // none` would silently start breaking at soft hyphens on Android.
        // Identity for `manual`/`auto` and for any run without a soft
        // hyphen, so it can cost nothing in the meantime.
        //
        // The keyword is read from THIS component's own list first and the
        // INHERITED channel second: `hyphens` is an inherited property
        // (css-text-3 §5.3; it is in this renderer's `inheritableTypes`
        // table), and the run that paints the glyphs is not always the box
        // that declared it.
        val hyphensMode = TextStyleApplier.extractHyphens(
            if (properties.any { it.type == "Hyphens" }) properties
            else LocalInheritedProperties.current
        ).name
        displayText = com.styleconverter.runtime.typography.wrapping.SoftHyphenPolicy
            .displayString(displayText, hyphensMode)
        // ── Wave 40 (lane T2) — THE DICTIONARY HALF, switched on ────────
        // §5.3's `auto` is "manual's opportunities PLUS the ones a
        // hyphenation resource appropriate to the LANGUAGE of the text
        // determines". Minikin ships those resources
        // (/system/usr/hyphen-data/hyph-<tag>.hyb, API 23+) and Compose can
        // ask for them — the missing input until wave 37 was the language,
        // and `meta.lang` (LocalContentLanguage) now carries it. So the
        // wall the block below used to declare is only a wall for UNTAGGED
        // content, which is exactly where §5.3 wants no hyphenation
        // anyway (WPT css-text/hyphens-auto-001).
        //
        // The keyword is read from THIS component's own list first and the
        // inherited channel second (see below); the LANGUAGE needs no such
        // ladder — the producer already resolved it per element.
        val autoHyphenLang = LocalContentLanguage.current
        val dictionaryHyphenation = com.styleconverter.runtime.typography.wrapping
            .AutoHyphenation.engaged(hyphensMode, autoHyphenLang)
        // No-silent-fallthrough twin of the iOS HyphensApplier breadcrumb —
        // now raised ONLY for the half that is still a wall: `auto` on a
        // run with no language tag, where no dictionary can be selected.
        // A tagged run no longer degrades, so it no longer logs.
        // logUnhandled dedupes by type.
        if (com.styleconverter.runtime.typography.wrapping.SoftHyphenPolicy
                .wantsDictionaryHyphenation(hyphensMode) && !dictionaryHyphenation) {
            com.styleconverter.runtime.PropertyTracker.logUnhandled(
                "Hyphens",
                "hyphens: auto — no hyphenation dictionary can be selected " +
                    "(this run carries no language tag); falls back to the " +
                    "explicit opportunities `manual` allows")
        }

        // Note: list-style markers are not prepended to placeholder text
        // to match web renderer behavior (web shows plain component name)

        // Extract line-clamp and text-overflow.
        //
        // Default = unlimited: CSS has NO implicit line clamp, and the web
        // placeholder (`PlaceholderContent` in ComponentRenderer.tsx) is a
        // plain block <span> that wraps freely. The previous `?: 2` default
        // silently dropped the 3rd+ line on narrow boxes (Edge_NegativeOffset:
        // web wrapped "Edge Negativ eOffset" onto 3 lines, Compose clipped it
        // to 2 — Android-web SSIM 0.91). Only an explicit line-clamp /
        // -webkit-line-clamp / max-lines IR property may limit lines.
        val maxLines = placeholderMaxLines(properties)
        val textOverflow = TextStyleApplier.extractTextOverflow(properties)

        // Extract text wrap configuration (word-break, overflow-wrap, white-space)
        val wrapConfig = TextStyleApplier.extractTextWrapConfig(properties)

        // Wave 39 (lane A3) — the clamp survives `white-space: pre|nowrap`.
        //
        // This used to read `when (softWrap) { false -> Int.MAX_VALUE; true
        // -> maxLines }`, i.e. `white-space: pre` (or `nowrap`, or
        // `text-wrap: nowrap`) DELETED the line-clamp limit outright. That
        // conflated two independent things: css-text-3 §4.1.1 `pre` governs
        // where SOFT wrap opportunities are, while css-overflow-4 §5
        // `line-clamp` caps LINE BOXES — and a preserved-newline run is all
        // line boxes, so the cap must still apply. The two rules never
        // interact; the old override only made sense back when `maxLines`
        // carried an implicit `?: 2` default that had to be neutralised for
        // nowrap runs (see the comment above — that default is long gone,
        // so the guard was protecting nothing and costing the clamp).
        //
        // Measured at wave38-final (composed WPT, android-ref SSIM): every
        // css-overflow test that pairs `white-space: pre` with `line-clamp`
        // rendered ALL its lines on Android while iOS honoured the cap —
        // line-clamp-004 0.9303 / -005 0.9476 / -006 0.9426 / -007 0.9426
        // and block-ellipsis-013 / -014 / -017 0.9089, -026 0.8843, each a
        // FAIL against iOS's pass, plus line-clamp-001 scraping through at
        // 0.9542. Eight of the section's nine Android-only failures, one
        // cause. iOS's twin never had the bug: `.lineLimit` there is applied
        // independently of `noWrap` (which only feeds `fixedSize(horizontal:)`
        // — Renderer/ComponentRenderer.swift), so this aligns the platforms.
        //
        // Blast radius is bounded BY CONSTRUCTION: `maxLines` is
        // Int.MAX_VALUE unless the component carries an explicit LineClamp /
        // MaxLines property, so `effectiveMaxLines` can only differ from the
        // frozen value where such a property meets softWrap = false. Across
        // the whole depth-48 corpus that is 12 components, all in
        // css-overflow; no committed fixture under fixtures/ declares
        // line-clamp at all, so the 327-pair dark stage cannot move.
        //
        // WHY THIS WORKS, and why the obvious "add an ellipsis too" is a
        // LANDMINE. Read off the shipped bytecode of
        // androidx.compose.foundation.text.modifiers.LayoutUtilsKt
        // (foundation-android 1.11.4, the BOM this module builds against):
        //
        //   finalMaxLines(softWrap, overflow, maxLines) =
        //       if (!softWrap && isEllipsis(overflow)) 1
        //       else maxLines.coerceAtLeast(1)
        //
        //   finalMaxWidth(constraints, softWrap, overflow, maxIntrinsic) =
        //       if ((softWrap || isEllipsis(overflow)) && hasBoundedWidth)
        //            constraints.maxWidth else Constraints.Infinity
        //
        // So on this softWrap = false path:
        //   • overflow Visible/Clip → the cap passes through VERBATIM (the
        //     clamp lands) and the width stays UNBOUNDED (the preserved
        //     lines keep overflowing the border box, exactly as the
        //     wave38-final captures and the Chromium reference both show).
        //   • overflow Ellipsis → maxLines is OVERWRITTEN WITH 1 and the
        //     width becomes bounded: `line-clamp: 4` on a `pre` run would
        //     collapse to a single re-wrapped line. Asking for the `…` glyph
        //     here would be strictly worse than not clamping at all.
        // Hence `effectiveOverflow` below deliberately keeps the
        // TextOverflow.Visible these components already had — see
        // placeholderOverflow's `unclippedLineWidths` parameter. Android
        // therefore truncates without painting `…`, which is the same thing
        // it already does for every soft-wrapped clamped run.
        val effectiveMaxLines = maxLines

        // Wave 21 (lane TEXTDECOR, B-RC7) — unbreakable runs must NOT
        // emergency-wrap in composed WPT capture. CSS gives a run with no
        // soft-wrap opportunity (UAX #14: no spaces, no break-after
        // punctuation, no ideographs — DecorationOps.hasSoftWrapOpportunity)
        // ONE overflowing line under `overflow-wrap: normal`; Compose's
        // softWrap=true instead breaks mid-run at the constraint edge (an
        // emergency break CSS reserves for break-word/anywhere). The
        // Chromium refs for text-decoration-dotted-001/002 keep
        // 'fooשלוםbaz' / 'foobarbaz' @92px on ONE line overflowing the
        // 390px canvas — the wrap, not the dots, dominated those scores.
        // Gated on LocalWptComposedMode so the per-component inbox and the
        // 327-pair baseline captures stay byte-identical (flag false
        // there); web twin: ComponentRenderer.tsx suppresses its span's
        // hardcoded `word-break: break-word` under the same composed gate,
        // iOS twin: fixedSize(horizontal:) in its PlaceholderLabel chain.
        //
        // Wave 40 (lane T2) — `dictionaryHyphenation` VETOES the gate. The
        // predicate above answers "does UAX #14 give this run a break
        // opportunity?", and its space/punctuation/ideograph approximation
        // is the complete answer only while the hyphenator is off. Under
        // `hyphens: auto` + a language tag, §5.3 adds the dictionary's
        // opportunities: `highway` becomes `high-way` and the run is no
        // longer unbreakable, so suppressing softWrap here would paint it
        // on one line and silently undo the switch (measured shape:
        // css-text/hyphens-span-002 and hyphens-out-of-flow-002, seven
        // single-word `highway` boxes each of which the Chromium ref
        // breaks). Identical veto to the one PreBreakPipeline takes, for
        // the identical reason.
        val effectiveSoftWrap = wrapConfig.softWrap &&
            // Wave 60, round 5: an address under `overflow-wrap: anywhere` may break (css-text-3 §5.5).
            !(LocalWptComposedMode.current && !dictionaryHyphenation && !wrapConfig.allowMidWordBreak &&
                !com.styleconverter.runtime.typography.DecorationOps.hasSoftWrapOpportunity(displayText))

        // Extract additional text style properties. The inherited font-size
        // (parent's RESOLVED px FontSize off the inheritance channel —
        // parents always publish resolved px, see DynamicValueResolver.
        // fontSizePxOf) is threaded as the base for the relative
        // font-size values (em / % / smaller / larger, css-values-4
        // §6.1.1 + CSS 2.1 §15.7 resolve against the INHERITED size),
        // matching iOS's inherited-size resolution. Null (no styled
        // ancestor) falls back to the extractor's 16sp browser default —
        // identical outcomes on the committed fixtures, which never style
        // ancestors.
        val inheritedFontSizeSp = com.styleconverter.runtime.core.variables.DynamicValueResolver
            .fontSizePxOf(LocalInheritedProperties.current)
        // Wave 56 (L16 U2): a `line-height: <n>ch` is filled in here, where the
        // font and the inline axis are both known; identity for all others.
        val textStyle = com.styleconverter.runtime.typography.text.UprightLineMetrics.withChLineHeight(
            TextStyleApplier.extractTextStyle(properties, inheritedFontSizeSp), properties, {
                com.styleconverter.runtime.typography.text.TextExtractor
                    .extractWritingModeConfig(properties.map { it.type to it.data })
            }).let { read -> read.shadow?.let { read.copy(shadow = it.inPixels(androidx.compose.ui.platform.LocalDensity.current.density)) } ?: read }

        // Build final text style with all extracted properties
        // For list-style-position: outside, we'd need padding on the left,
        // but for simplicity we include the marker inline (like "inside")
        // Placeholder default font size = 16.sp to match the web browser's
        // inherited body default (16px). The web placeholder
        // (`PlaceholderContent` in `ComponentRenderer.tsx`) sets no
        // explicit font-size and inherits CapturePage's body size, which
        // is the browser default 16px. Compose previously defaulted to
        // 11.sp here, leaving placeholder boxes ~30% smaller than their
        // web counterparts on every placeholder-only fixture without an
        // explicit `font-size` (Card_Complete, Input_Field, Outline_Solid,
        // Shadow_Simple, Neumorphic_Light, Tag_Chip, …). Box dimensions
        // follow text size under `wrapContentSize`, so the 11→16 bump
        // propagates to overall component geometry — which is what SSIM
        // is comparing across iOS / Android / web.
        val effectiveFontSize = if (textStyle.fontSize != TextUnit.Unspecified) textStyle.fontSize else 16.sp
        // Smart contrast: use dark text on light backgrounds, light text on dark backgrounds
        // Web uses color:inherit (#eee) with opacity:0.7 → rgba(238,238,238,0.7) for dark bg
        //
        // corpus-v4.1 ink sub-boundary — the pick is wrapped in
        // defaultTextInk: in WPT capture (LocalWptCaptureMode) the no-color
        // bottom-out is the spec BLACK (WPT_DEFAULT_TEXT_INK), because a
        // real WPT page's default prose is the UA CanvasText black and the
        // browser-ref now injects `:where(body) { color:#000 }` — the old
        // near-white 0xB3EEEEEE fallback vanished into the v4 white canvas
        // exactly like the ref's old white ink, so default-ink text tests
        // matched VACUOUSLY. Web flips the same way (index.html wpt-mode
        // rule + PlaceholderContent's WPT_MODE '#000000'), iOS via
        // WPTCanvas.textInk. The dark-stage contrast pick inside `run` is
        // untouched — LocalWptCaptureMode is false on every 327-pair path,
        // so those baselines stay byte-identical.
        val defaultPlaceholderColor = defaultTextInk(LocalWptCaptureMode.current, run {
            val bgColor = properties.find { it.type == "BackgroundColor" }?.data?.let {
                com.styleconverter.runtime.core.types.ValueExtractors.extractColor(it)
            }
            if (bgColor != null) {
                val brightness = 0.299f * bgColor.red + 0.587f * bgColor.green + 0.114f * bgColor.blue
                if (brightness > 0.6f) Color(0xB3333333) else Color(0xB3EEEEEE)
            } else {
                Color(0xB3EEEEEE) // default light text for dark card background
            }
        })
        // Wave 9: when the nearest component's Color is inherited-only the
        // merged `properties` list still carries it (currentColor consumers
        // need it there), but the WEB leaf placeholder never paints an
        // inherited color (its span pins own-or-contrast) — so the
        // textStyle.color fallback must not resurrect what the caller's
        // gate already suppressed.
        val effectiveColor = textColor
            ?: if (!LocalColorIsInheritedOnly.current && textStyle.color != Color.Unspecified) textStyle.color else defaultPlaceholderColor
        // CSS / iOS / web default for `text-align` is `start` (== left in
        // LTR). Android previously defaulted to `Center` for placeholder
        // text, which made every placeholder fixture (Card_Complete,
        // Input_Field, Tag_Chip, …) render with text horizontally
        // centered while iOS/web rendered it top-left. The visible offset
        // dragged Card_Complete iOS-Android SSIM to ~0.57. `TextAlign.Start`
        // matches iOS leading + web `text-align: start` byte-for-byte.
        val effectiveTextAlign = if (textStyle.textAlign != TextAlign.Unspecified) textStyle.textAlign.let { flow ->
            // Wave 60: `left` and `right` are sides of the page, also in right-to-left text (css-text-3 §7.1).
            if (LocalLayoutDirection.current == LayoutDirection.Rtl && com.styleconverter.runtime.layout.KnownWidth.Local.current)
                TextStyleApplier.physicalAlign(properties) ?: flow else flow
        } else TextAlign.Start

        // Default placeholder line-height = 1.2 × fontSize when no explicit
        // line-height is set, to match the line box on iOS / web.
        //   • SwiftUI Text default line-height for size=16 ≈ 19pt (≈1.19×).
        //   • Browser default `line-height: normal` for size=16px ≈ ~19px (≈1.2×).
        //   • Compose Material default for unspecified lineHeight resolves
        //     through Paragraph + the platform font's metrics, which on
        //     emulator-default Roboto comes out closer to 1.4-1.5×.
        // The 0.2-0.3 ratio gap added a visible 4-5px to every Compose
        // placeholder line box vs iOS/web. On Outline_Solid (081) /
        // Neumorphic_Light (098) etc. that translates to a taller box →
        // iOS-Android and Android-web SSIM dragged ~0.78-0.80. Forcing 1.2×
        // pulls Compose into the same band as the other two engines on the
        // single-line-text fixtures that dominate the placeholder corpus.
        // When the IR DOES carry an explicit `line-height` we keep using
        // that value verbatim — only the missing-value branch is bounded.
        //
        // Round-4b (composed WPT line-box, FIX 2; recalibrated at the
        // corpus-v4.1 LINE-HEIGHT sub-boundary): in composed WPT capture the
        // default box pins to the browser-ref's PINNED line box (20px @16px,
        // ratio 1.25 — the ref injection's explicit REF_LINE_HEIGHT, no
        // longer any font's `normal` metrics) instead of the native 1.2× — see
        // [composedDefaultLineHeightPx] / [LocalWptComposedMode]. Every other
        // path (per-component inbox, the 327-pair baseline) keeps 1.2× because
        // LocalWptComposedMode is false there, so those captures are byte-
        // identical. An IR-declared line-height still wins (the `if` above).
        //
        // Wave 22 (lane FONT) — the THIRD state, WPT-GATED. An IR that DECLARES
        // `line-height: normal` (css-fonts-4 §4.3: exactly what `font: 92px
        // Arial` resets to, now emitted by FontExpander.kt) must fall through to
        // the FONT's natural metrics, not to the calibration: Chromium renders
        // that div at Arial's own 1.1499em box (≈105.8px at 92px) because a
        // directly-matching declaration beats the ref injection's inherited
        // `:where(body){line-height:1.25}` (115px), and the calibration exists
        // only to stand in for that inherited rule. Outside WPT capture the
        // keyword keeps the extractors' historical 1.2× stand-in so the
        // committed 327-pair baselines never move — see
        // LineHeightNormal.lineBoxSource for the full table and the stated risk.
        // ABSENT line-height takes the calibration bit-for-bit in BOTH modes —
        // that is what the entire rest of the corpus rides on.
        // The three-state pick is delegated to the shared native decision so
        // this `when` and SwiftUI's ComponentRenderer.effectiveLineHeight can
        // never diverge (byte-parallel twins, identical pin tables).
        val lineBoxSource = com.styleconverter.runtime.typography.LineHeightNormal.lineBoxSource(
            hasDeclaredValue = textStyle.lineHeight != TextUnit.Unspecified,
            declaredNormal = com.styleconverter.runtime.typography.LineHeightNormal
                .isDeclaredNormal(properties),
            // LocalWptCaptureMode (NOT LocalWptComposedMode) is the exact twin
            // of SwiftUI's `@Environment(\.wptCaptureMode)` that gates the same
            // row there — both are false on the 327-pair dark stage, which is
            // the property that protects the committed baselines.
            wptCapture = LocalWptCaptureMode.current
        )
        val effectiveLineHeight = when (lineBoxSource) {
            // An explicit numeric/length line-height wins outright (author > us).
            com.styleconverter.runtime.typography.LineHeightNormal.LineBoxSource.DECLARED ->
                com.styleconverter.runtime.typography.LineHeightNormal.drawn(textStyle.lineHeight, LocalWptComposedMode.current)
            // Declared `normal` → stay Unspecified: Compose's Paragraph then
            // uses the resolved face's ascent+descent, the CSS `normal` model.
            com.styleconverter.runtime.typography.LineHeightNormal.LineBoxSource.NATURAL ->
                TextUnit.Unspecified
            // Nothing declared → the unchanged WPT / native calibration.
            com.styleconverter.runtime.typography.LineHeightNormal.LineBoxSource.CALIBRATED ->
                composedDefaultLineHeightPx(
                    LocalWptComposedMode.current, effectiveFontSize.value
                ).sp
        }

        // CSS `background-clip: text` plus a `background-image` clips the
        // bg paint to the glyph shape — web typically pairs it with
        // `color: transparent` so only the gradient-filled text shows.
        // Compose's TextStyle accepts a Brush: when both flags are
        // present we build a linear-gradient brush from the IR and feed
        // it as the text fill, replacing `color`. The bg-image painter
        // upstream still draws the rectangle behind, but ColorApplier's
        // suppress check (added together with this) skips it for the
        // clip:text case so the rendered output matches web's clipped
        // text only. Falls back to the regular `color` path when either
        // background-clip or a usable bg-image is absent.
        val clipTextBrush: androidx.compose.ui.graphics.Brush? = run {
            // BackgroundClip IR shape is `["TEXT"]` (array of keyword
            // strings — one per CSS layer). extractKeyword doesn't unwrap
            // arrays, so LayerClips finds the topmost layer cut to the letters.
            val firstGrad = com.styleconverter.runtime.color.LayerClips.letterImage(properties)
                ?: return@run null
            // Only the simplest linear/radial cases — pull colours via
            // ValueExtractors so the same logic that drives the regular
            // gradient brush stays the source of truth for stops.
            val stops = (firstGrad["stops"] as? kotlinx.serialization.json.JsonArray)
                ?.mapNotNull { st ->
                    val so = st as? kotlinx.serialization.json.JsonObject ?: return@mapNotNull null
                    val c = so["color"]?.let {
                        com.styleconverter.runtime.core.types.ValueExtractors.extractColor(it)
                    } ?: return@mapNotNull null
                    c
                } ?: return@run null
            if (stops.size < 2) return@run null
            // Direction-agnostic — Compose Brush.linearGradient defaults
            // to top-left → bottom-right which matches the most common
            // CSS `background-image: linear-gradient(to right, ...)` use
            // closely enough for the audit fixtures.
            androidx.compose.ui.graphics.Brush.linearGradient(stops)
        }

        // Reuse the platformStyle + lineHeightStyle TextStyleApplier
        // configured (PlatformTextStyle includeFontPadding=false +
        // LineHeightStyle Center/None) so the placeholder honors the
        // CSS-aligned line-box height. Without this, the per-frame
        // TextStyle(...) constructions below would lose those flags
        // (Compose's positional-arg ctor doesn't inherit Defaults) and
        // single-line text would collapse to font-natural metrics.
        // textMotion rides along for the same reason: TextStyleApplier
        // sets TextMotion.Animated (linear unhinted advances + subpixel
        // positioning, matching Chrome/CoreText — see the why-comment in
        // TextStyleApplier.extractTextStyle) and dropping it here would
        // silently revert the placeholder path to hinted quantized
        // advances, reintroducing the cumulative first-line glyph drift.
        val placeholderPlatformStyle = textStyle.platformStyle
        val placeholderLineHeightStyle = textStyle.lineHeightStyle
        val placeholderTextMotion = textStyle.textMotion
        val finalTextStyle = if (clipTextBrush != null) {
            TextStyle(
                brush = clipTextBrush,
                fontSize = effectiveFontSize,
                textAlign = effectiveTextAlign,
                letterSpacing = textStyle.letterSpacing,
                lineHeight = effectiveLineHeight,
                fontWeight = textStyle.fontWeight,
                fontStyle = textStyle.fontStyle,
                // Default to bundled Inter when CSS didn't declare a
                // font-family — keeps placeholder text matching iOS+web.
                fontFamily = textStyle.fontFamily
                    ?: com.styleconverter.runtime.typography.InterFontFamily,
                textDecoration = textStyle.textDecoration,
                shadow = textStyle.shadow,
                baselineShift = textStyle.baselineShift,
                textIndent = textStyle.textIndent,
                textGeometricTransform = textStyle.textGeometricTransform,
                platformStyle = placeholderPlatformStyle,
                lineHeightStyle = placeholderLineHeightStyle,
                // Preserve linear/subpixel glyph advances (see above).
                textMotion = placeholderTextMotion
            )
        } else {
            TextStyle(
                fontSize = effectiveFontSize,
                color = effectiveColor,
                textAlign = effectiveTextAlign,
                letterSpacing = textStyle.letterSpacing,
                lineHeight = effectiveLineHeight,
                fontWeight = textStyle.fontWeight,
                fontStyle = textStyle.fontStyle,
                // Default to bundled Inter when CSS didn't declare a
                // font-family — keeps placeholder text matching iOS+web.
                fontFamily = textStyle.fontFamily
                    ?: com.styleconverter.runtime.typography.InterFontFamily,
                textDecoration = textStyle.textDecoration,
                shadow = textStyle.shadow,
                baselineShift = textStyle.baselineShift,
                textIndent = textStyle.textIndent,
                textGeometricTransform = textStyle.textGeometricTransform,
                platformStyle = placeholderPlatformStyle,
                lineHeightStyle = placeholderLineHeightStyle,
                // Preserve linear/subpixel glyph advances (see above).
                textMotion = placeholderTextMotion
            )
        }

        // OpenType features from font-variant-* (ordn, smcp, liga off, …).
        // FontVariantApplier already built the CSS-syntax feature string;
        // it was just never wired into the placeholder's TextStyle, so
        // `font-variant-numeric: ordinal` had no Android effect while web
        // raised the "07" ordinals (Typography_C07 0.844).
        val propertyPairs = properties.map { it.type to it.data }
        val fontVariantConfig = try {
            TypographyExtractor.extractFontVariantConfig(propertyPairs)
        } catch (e: Exception) {
            null
        }
        // Wave 60, round 8: css-fonts-4 §2.8 `font-synthesis-weight/style: none` draws no slant and no weight the face lacks.
        val synthesis = TypographyExtractor.extractFontSynthesisConfig(propertyPairs)
        // Wave 61: small capitals of a face without them are drawn from its capitals; the feature would make those
        // smaller again. `font-synthesis-small-caps: none` leaves the letters to the face.
        val drawnCaps = com.styleconverter.runtime.typography.DrawnSmallCaps.of(fontVariantConfig?.caps)
            ?.takeIf { synthesis.smallCaps && !com.styleconverter.runtime.typography.DrawnSmallCaps.hasThem(finalTextStyle.fontFamily) }
        val featureSettings = listOfNotNull(
            fontVariantConfig?.let { if (drawnCaps == null) it else it.copy(caps = FontVariantCaps.NORMAL) }
                ?.let { FontVariantApplier.buildFontFeatureSettings(it) }?.takeIf { it.isNotEmpty() },
            com.styleconverter.runtime.typography.wrapping.AutoSpace.FULL_SQUARES
                .takeIf { com.styleconverter.runtime.typography.wrapping.AutoSpace.keepsSquares(properties) },
        ).joinToString(", ").ifEmpty { null }
        val spokenTextStyle = com.styleconverter.runtime.typography.MonospaceFace.plain(finalTextStyle, synthesis)
        val featuredTextStyle = if (featureSettings != null)
            spokenTextStyle.copy(fontFeatureSettings = featureSettings)
        else spokenTextStyle

        // Wave 40 (lane T2) — the two TextStyle fields Minikin's hyphenator
        // needs, applied together and ONLY when `hyphens: auto` meets a
        // language tag (TextWrapApplier.hyphensFor / hyphenationLocaleFor;
        // the gate is AutoHyphenation.engaged). Both `Hyphens.Auto` and the
        // `LocaleList` are required: the first sets Minikin's
        // hyphenationFrequency, the second picks the pattern file. Every
        // other run keeps the IDENTICAL instance it had before this wave —
        // `.copy` is not called at all — which is what makes the 363
        // committed baselines byte-stable by construction (no fixture
        // carries `_lang`, so `dictionaryHyphenation` is false for all of
        // them). See AutoHyphenation for the full inertness argument.
        val hyphenationLocale = com.styleconverter.runtime.typography.TextWrapApplier
            .hyphenationLocaleFor(hyphensMode, autoHyphenLang)
        val styledTextStyle = if (hyphenationLocale != null)
            featuredTextStyle.copy(
                hyphens = com.styleconverter.runtime.typography.TextWrapApplier
                    .hyphensFor(hyphensMode, autoHyphenLang),
                localeList = hyphenationLocale
            )
        else when (fontVariantConfig?.emoji) {
            // Wave 60, round 8: css-fonts-4 `font-variant-emoji`; the platform reads the choice from the locale's script.
            com.styleconverter.runtime.typography.FontVariantEmoji.EMOJI -> featuredTextStyle.copy(localeList = androidx.compose.ui.text.intl.LocaleList("und-Zsye"))
            com.styleconverter.runtime.typography.FontVariantEmoji.TEXT -> featuredTextStyle.copy(localeList = androidx.compose.ui.text.intl.LocaleList("und-Zsym"))
            else -> featuredTextStyle
        }

        // css-text-3 §7.1 word-spacing — real implementation. Compose's
        // TextStyle has no word-spacing, and the old letter-spacing
        // fallback inserted the gap between EVERY glyph pair (12px between
        // single digits pushed '0123 4567' half off its box). Instead, a
        // SpanStyle letter-spacing on ONLY the space characters adds the
        // extra advance after each space — exactly the CSS model, negatives
        // included. The span REPLACES the base tracking on those chars, so
        // resolveWordSpacingSpanSp folds the paragraph letter-spacing back
        // in (both trackings apply at a separator per spec). em/rem wire
        // values resolve inside extractWordSpacingSp (em × element
        // font-size, rem × 16px root — the letter-spacing escape hatch,
        // mirrored). Skipped entirely for absent/normal/zero values so the
        // frozen baseline renders byte-identically.
        val wordSpacingSp = TextStyleApplier.extractWordSpacingSp(properties, effectiveFontSize.value)

        // ── The run's plain-string → AnnotatedString transform ──────────
        // ONE lambda, called by BOTH the greedy fit measurement (wave 38,
        // lane N8 — see the wrap block below) and the render below, so a
        // fit test can never measure different glyphs than it paints. It
        // is literally the former `annotatedText` / `spacedText` /
        // `scriptedText` chain, verbatim and in the same order, so the
        // string handed to Text is byte-identical to the pre-wave-38 one:
        //
        //  • small caps — of a face without them (DrawnSmallCaps).
        //  • word-spacing — a SpanStyle letter-spacing on ONLY the space
        //    characters, which adds the extra advance after each space
        //    exactly like the CSS model (the old paragraph-wide
        //    letter-spacing fallback pushed '0123 4567' half off its box).
        //    The span REPLACES base tracking on those chars, so
        //    resolveWordSpacingSpanSp folds the paragraph letter-spacing
        //    back in — both trackings apply at a separator per spec.
        //    Skipped for absent/normal/zero values.
        //  • wave 34 (lane F1) PER-SCRIPT FONT FALLBACK — css-fonts-4 §5.2
        //    matches a font stack per CHARACTER; Compose's FontFamily
        //    selects ONE face for the whole Text and hands the rest to an
        //    opaque platform cascade (Typeface.CustomFallbackBuilder, the
        //    API that would pin it, is API 29 against this module's minSdk
        //    24). ScriptFallbackFonts splits the run by script and installs
        //    a BUNDLED face per run — ordinary text layout, no blocked API.
        //    Identity outside WPT capture and for any string with no
        //    target-script codepoint, so the 327 baselines cannot move.
        //
        // The capture-mode flag is READ HERE, in composition, not inside
        // the lambda: a CompositionLocal may only be dereferenced from a
        // @Composable, and this lambda is called from the plain-Kotlin
        // measurer too.
        val wptCaptureForRun = LocalWptCaptureMode.current
        val runAnnotated: (String) -> androidx.compose.ui.text.AnnotatedString = { plain ->
            val capped = drawnCaps?.let { com.styleconverter.runtime.typography.DrawnSmallCaps.drawn(plain, effectiveFontSize.value, it) }
                ?: androidx.compose.ui.text.AnnotatedString(plain)
            val spaced = if (wordSpacingSp != null && wordSpacingSp != 0f) {
                TextStyleApplier.applyWordSpacingSpans(
                    capped,
                    TextStyleApplier.resolveWordSpacingSpanSp(
                        wordSpacingSp, styledTextStyle.letterSpacing, effectiveFontSize.value
                    )
                )
            } else capped
            com.styleconverter.runtime.typography.font
                .ScriptFallbackFonts.applyTo(com.styleconverter.runtime.typography.wrapping.AutoSpace.spaced(properties, spaced), wptCaptureForRun)
        }

        // ── Wave 38 (lane N8) — css-text-3 §5.5 rule B, the PRE-BREAK ───
        // Minikin emergency-character-breaks any word too wide for the
        // line; CSS reserves that for `overflow-wrap: break-word|anywhere`
        // / `word-break: break-all` and otherwise lets the word OVERFLOW
        // (measured: css-text/hyphens-manual-010 + hyphens-none-011, where
        // Chromium keeps all 16 glyphs of "Deoxyribonucleic" on one
        // overflowing line and Compose rendered three lines — android-ref
        // 0.7500 at the wave37-final gate, against iOS's 0.9017 once lane
        // W7 landed the same rule there). Compose's breaker is inside Text
        // with no "let this word overflow" switch, so the string is the
        // only lever: PreBreakPipeline reproduces the CSS breaking with
        // GreedyLineBreaker and, ONLY when a committed line is a genuine
        // unbreakable overflow, returns it with hard newlines at our break
        // positions — paired with softWrap = false below so Minikin can
        // add none of its own. See PreBreakPipeline's banner for why the
        // sketched U+200B vehicle cannot serve (it can only ADD break
        // opportunities; this defect needs one REMOVED).
        //
        // THE WRAP WIDTH is latched from the FIRST layout pass's
        // constraints (see `onTextLayout` at the Text call site).
        // TextLayoutInput.constraints are parent-imposed and
        // content-independent, so one observation is enough — and latching
        // makes the extra composition strictly one-shot, which is what
        // rules out a measure/recompose oscillation. Frame 1 renders the
        // frozen behaviour, frame 2 the repair; the composed capture waits
        // 400ms for layout to settle (ScreenshotCaptureScreen), the same
        // settling `composedLineBoxSnap` already relies on.
        //
        // The latch is written ONLY under LocalWptComposedMode and ONLY by
        // the horizontal Text below — so outside composed WPT capture, and
        // for every vertical writing-mode run (whose rotated wrapper
        // measures against swapped constraints this pipeline does not
        // model), `wrapWidthPx` stays -1 and the pipeline is a provable
        // no-op. That is what keeps the 327 dark-stage captures
        // byte-identical BY CONSTRUCTION.
        val wptComposedWrap = LocalWptComposedMode.current
        // Wave 60: once per width of the page. A phone that is turned round
        // gives an app's page another one, and the old line breaks went on.
        val wrapWidthState = androidx.compose.runtime.remember(com.styleconverter.runtime.page.LocalStylePageWidth.current) {
            androidx.compose.runtime.mutableIntStateOf(-1)
        }
        val wrapWidthPx = if (wptComposedWrap) wrapWidthState.intValue else -1
        val textMeasurer = androidx.compose.ui.text.rememberTextMeasurer()
        // Single-line advance through the EXACT render style and the
        // EXACT run transform (runAnnotated), so measure and paint can
        // never disagree. getLineWidth(0) is the raw float advance —
        // TextLayoutResult.size.width would be the ceil'd integer box
        // and could shift a break by a pixel.
        // Wave 58: a word with a face of its own (bold, a member's size) is
        // measured in it — FaceMarks. Not under a dictionary, which reads letters.
        val faces = if (dictionaryHyphenation) null else
            com.styleconverter.runtime.typography.wrapping.FaceMarks.of(displayText, rawText, inlineSpans)
        val foldedText = faces?.text ?: displayText
        val lineAdvance: (String) -> Float = { candidate ->
            textMeasurer.measure(
                text = if (faces == null) runAnnotated(candidate) else
                    com.styleconverter.runtime.typography.inline.InlineSpanContent.faced(
                        faces.pieces(candidate), effectiveFontSize.value, runAnnotated),
                style = styledTextStyle,
                softWrap = false,
                maxLines = 1
            ).multiParagraph.getLineWidth(0)
        }
        // Wave 57 (L4 U1): `width: min-content` text sizes its own box — its
        // lines are cut at the widest unbreakable piece, not at a parent width
        // (MinContentText). Null for every other run, which then takes the
        // pre-break below. A live dictionary adds pieces it does not cut.
        val minContentLines = if (wptComposedWrap && wrapConfig.softWrap && !wrapConfig.allowMidWordBreak &&
            !dictionaryHyphenation && inlineAtoms.isNullOrEmpty() &&
            com.styleconverter.runtime.typography.wrapping.MinContentText.sizesTheBox(properties) &&
            TextStyleApplier.extractWhiteSpace(properties).let {
                it != TextStyleApplier.WhiteSpaceMode.PRE_WRAP && it != TextStyleApplier.WhiteSpaceMode.BREAK_SPACES
            }
        ) com.styleconverter.runtime.typography.wrapping.MinContentText.lines(
            foldedText,
            com.styleconverter.runtime.typography.wrapping.HyphenateCharacterApplier.preBreakString(
                com.styleconverter.runtime.typography.wrapping.HyphenateCharacterExtractor.extract(properties), false),
            lineAdvance
        ) else null
        // Wave 57 (L4 U6): dictionary breaks Minikin would get wrong — the author's
        // `hyphenate-limit-chars`, or a first syllable wider than the box
        // (DictionaryCuts). Null leaves the run to Minikin.
        val dictionaryLines = if (wptComposedWrap && dictionaryHyphenation && wrapConfig.softWrap &&
            !wrapConfig.allowMidWordBreak && inlineAtoms.isNullOrEmpty() &&
            com.styleconverter.runtime.typography.wrapping.DrawnLineClamp.cap(properties) == null &&
            TextStyleApplier.extractWhiteSpace(properties).let {
                it != TextStyleApplier.WhiteSpaceMode.PRE_WRAP && it != TextStyleApplier.WhiteSpaceMode.BREAK_SPACES
            }
        ) com.styleconverter.runtime.typography.wrapping.DictionaryCuts.lines(
            displayText, wrapWidthPx.toFloat(),
            com.styleconverter.runtime.typography.wrapping.HyphenateCharacterApplier.preBreakString(
                com.styleconverter.runtime.typography.wrapping.HyphenateCharacterExtractor.extract(properties), false),
            com.styleconverter.runtime.typography.wrapping.HyphenationLimits.extract(properties),
            { word -> com.styleconverter.runtime.typography.wrapping.MinikinDictionary.points(word, autoHyphenLang!!.trim()) },
            lineAdvance
        ) else null
        // Wave 58 (L27): lines that a hanging mark makes longer than the box, which
        // Minikin would break (HangingPunctuation). Null when nothing hangs.
        val strips = com.styleconverter.runtime.typography.wrapping.StripMarks.of(
            inlineAtoms, displayText, androidx.compose.ui.platform.LocalDensity.current.density)
        val hanging = if (wptComposedWrap && strips != null)
            com.styleconverter.runtime.typography.wrapping.HangingPunctuation.extract(properties) else null
        val hangingLines = if (hanging != null && wrapConfig.softWrap && !wrapConfig.allowMidWordBreak &&
            !dictionaryHyphenation && TextStyleApplier.extractWhiteSpace(properties).let {
                it != TextStyleApplier.WhiteSpaceMode.PRE_WRAP && it != TextStyleApplier.WhiteSpaceMode.BREAK_SPACES
            }
        ) hanging.lines(
            strips!!.mark(displayText), wrapWidthPx.toFloat(),
            com.styleconverter.runtime.typography.wrapping.HyphenateCharacterApplier.preBreakString(
                com.styleconverter.runtime.typography.wrapping.HyphenateCharacterExtractor.extract(properties), false),
            strips.measuring(lineAdvance), keepAll = wrapConfig.wordBreak == TextStyleApplier.WordBreakMode.KEEP_ALL)
            ?.map(strips::unmark) else null
        val hangingLeadPx = hanging?.leading(displayText)?.takeIf { it.isNotEmpty() }?.let(lineAdvance) ?: 0f
        // Wave 58 (L11 U6): a line that only the box's whole-pixel width made too long.
        val roundedLines = if (wptComposedWrap && effectiveSoftWrap && !wrapConfig.allowMidWordBreak &&
            minContentLines == null && dictionaryLines == null && inlineAtoms.isNullOrEmpty() &&
            inlineSpans.isNullOrEmpty() && effectiveTextAlign != TextAlign.Justify &&
            com.styleconverter.runtime.typography.wrapping.DrawnLineClamp.cap(properties) == null
        ) com.styleconverter.runtime.typography.wrapping.RoundedWidthLine.monospaceLines(
            properties, displayText, wrapWidthPx, androidx.compose.ui.platform.LocalDensity.current.density,
            { com.styleconverter.runtime.spacing.ChUnitMetrics.measure(styledTextStyle.fontFamily, effectiveFontSize.value) },
            lineAdvance
        ) else null
        // Wave 58 (L25 U10): the marker on the last line `continue: discard` keeps.
        val discardLines = if (wptComposedWrap && wrapConfig.softWrap && inlineAtoms.isNullOrEmpty())
            com.styleconverter.runtime.columns.MulticolDiscardEllipsis
                .lines(properties, displayText, wrapWidthPx.toFloat(), lineAdvance) else null
        // Wave 60, round 5: a word that may be cut between its letters.
        val anywhereLines = if (wptComposedWrap && wrapConfig.softWrap && wrapConfig.allowMidWordBreak && inlineAtoms.isNullOrEmpty() &&
            inlineSpans.isNullOrEmpty() && com.styleconverter.runtime.typography.wrapping.DrawnLineClamp.cap(properties) == null &&
            !com.styleconverter.runtime.typography.inline.StackedRunText.preservesSpaces(properties)
        ) com.styleconverter.runtime.typography.wrapping.AnywhereLines.lines(foldedText, wrapWidthPx.toFloat(),
            wrapConfig.wordBreak == TextStyleApplier.WordBreakMode.BREAK_ALL, lineAdvance) else null
        // Wave 60: `text-align-last` and `text-justify` work on known lines (LastLineAlign).
        val lastLine = if (wptComposedWrap && wrapConfig.softWrap && inlineAtoms.isNullOrEmpty() &&
            !com.styleconverter.runtime.typography.inline.StackedRunText.preservesSpaces(properties))
            com.styleconverter.runtime.typography.wrapping.LastLineAlign.of(properties) else null
        val lastLines = if (lastLine != null && !wrapConfig.allowMidWordBreak) com.styleconverter.runtime.typography.wrapping.LastLineAlign
            .lines(foldedText, wrapWidthPx.toFloat(), lineAdvance) else null
        val sidedLines = lastLines?.all
        val ownLines = anywhereLines ?: minContentLines ?: dictionaryLines ?: discardLines ?: hangingLines ?: sidedLines ?: roundedLines
        val folded = if (ownLines != null) {
            com.styleconverter.runtime.typography.wrapping.PreBreakPipeline.Result(ownLines.joinToString("\n"), true)
        } else com.styleconverter.runtime.typography.wrapping.PreBreakPipeline.preBreak(
            text = foldedText,
            wrapWidthPx = wrapWidthPx.toFloat(),
            enabled = wptComposedWrap,
            softWrapAllowed = wrapConfig.softWrap,
            // `overflow-wrap: break-word|anywhere` / `word-break: break-all`
            // ASK for the mid-word break — Minikin is right there.
            allowMidWordBreak = wrapConfig.allowMidWordBreak,
            // css-text-3 §4.1.2 preserved space runs would be collapsed by
            // the space-split breaker: a glyph-content rewrite, not a wrap
            // fix, so those modes decline.
            preservesSpaces = TextStyleApplier.extractWhiteSpace(properties)
                .let { it == TextStyleApplier.WhiteSpaceMode.PRE_WRAP ||
                    it == TextStyleApplier.WhiteSpaceMode.BREAK_SPACES },
            // Wave 40 (lane T2) — rule B's premise is "nowhere left to
            // break". Under `hyphens: auto` + a language tag Minikin has a
            // dictionary full of break points the space-split greedy
            // breaker cannot see, so no line is unbreakable and firing here
            // would hard-newline the run with softWrap OFF — suppressing
            // the hyphenation we just switched on.
            dictionaryHyphenation = dictionaryHyphenation,
            // Wave 52 (lane L9, F4) — a DRAWN-marker fixed-count clamp
            // (css-overflow-4 §5.1 → §4.2 `auto`) bakes its UA ellipsis into
            // a FIRED run, trimmed to the cap (PreBreakPipeline's banner: a
            // fired run renders with softWrap = false, where Ellipsis is the
            // wave-39 finalMaxLines landmine and Clip paints no marker —
            // block-ellipsis-025 android: overlong lines clipped, no "…").
            // Null for a suppressed marker, the bare `max-lines` longhand
            // and no clamp, so every other run answers exactly as before;
            // a run that does not fire keeps Minikin's wrapping and gets its
            // marker from placeholderOverflow below (F3) — one owner each.
            clampLines = com.styleconverter.runtime.typography.wrapping.DrawnLineClamp.cap(properties),
            // Wave 58 (L31) — a later block of the clamped element follows (ClampHandoff).
            clampFollowed = com.styleconverter.runtime.typography.wrapping.DrawnLineClamp.followed(properties),
            clampLetters = com.styleconverter.runtime.typography.wrapping.DrawnLineClamp.cutsLetters(properties),
            // Wave 54 (lane L3, U2-android) — css-text-4 §6.3 `hyphenate-character`:
            // the string a taken soft hyphen paints enters the FOLD, because its
            // width decides the breaks (HyphenateCharacterApplier's banner). No
            // declaration / `auto` yields the UA hyphen that is preBreak's default,
            // so every other run is byte-identical by construction; a hyphens:auto
            // run is reported once (Minikin paints its own dictionary hyphen).
            hyphenChar = com.styleconverter.runtime.typography.wrapping.HyphenateCharacterApplier.preBreakString(
                com.styleconverter.runtime.typography.wrapping.HyphenateCharacterExtractor.extract(properties),
                dictionaryHyphenation),
            // Wave 56 (lane L17, U2) — css-text-3 §5.1: a line may break after a
            // literal hyphen, which Minikin never does. Only for runs the fold
            // measures exactly (HardHyphenCuts.eligible names the exclusions).
            hardHyphenBreaks = com.styleconverter.runtime.typography.wrapping.HardHyphenCuts.eligible(
                hasAtoms = !inlineAtoms.isNullOrEmpty(), spans = inlineSpans.takeIf { faces == null },
                justified = effectiveTextAlign == TextAlign.Justify),
            measure = lineAdvance
        )
        // Rule B fired on marked text: put the letters back.
        val preBroken = if (faces == null) folded else folded.copy(
            text = com.styleconverter.runtime.typography.wrapping.FaceMarks.unmark(folded.text))
        // Rule B fired ⇒ the hard newlines are OUR line breaks and Minikin
        // must not add any (softWrap off is the only switch that stops the
        // emergency break); otherwise this is `effectiveSoftWrap` verbatim.
        // Wave 57: nor may a line wrap that only the box's whole-pixel width made
        // too long (RoundedWidthLine). Atoms measure as a bare marker, so not those.
        val lostToRounding = wptComposedWrap && effectiveSoftWrap && !preBroken.fired &&
            inlineAtoms.isNullOrEmpty() &&
            com.styleconverter.runtime.typography.wrapping.RoundedWidthLine.fits(
                properties, folded.text, wrapWidthPx,
                androidx.compose.ui.platform.LocalDensity.current.density, lineAdvance)
        val ruleBSoftWrap = effectiveSoftWrap && !preBroken.fired && !lostToRounding
        // Wave 60, round 7: a clamped text still wants the width of its whole line.
        val clampedText = com.styleconverter.runtime.typography.wrapping.DrawnLineClamp.cap(properties) != null
        val unbrokenWidth = androidx.compose.runtime.remember(foldedText, preBroken.fired, clampedText, styledTextStyle) {
            com.styleconverter.runtime.typography.wrapping.UnbrokenWidth.of(foldedText, preBroken.fired, clampedText, lineAdvance)
        }
        // Rewriting the run's string is exactly the kind of thing that must
        // never happen silently (repo rule): one breadcrumb per distinct
        // rewrite, carrying the width it was decided against so a capture
        // can be audited from logcat alone. Keyed through `remember` so a
        // plain recomposition does not re-log, and null (the overwhelming
        // majority) logs nothing at all.
        val ruleBLogKey = if (preBroken.fired) "$wrapWidthPx|${preBroken.text}" else null
        androidx.compose.runtime.remember(ruleBLogKey) {
            if (ruleBLogKey != null) {
                android.util.Log.i(
                    "ComponentRenderer",
                    "css-text-3 §5 pre-break: rewrote a " +
                        "run at ${wrapWidthPx}px into " +
                        "${preBroken.text.split("\n").size} line(s) " +
                        "(softWrap off) — ${preBroken.text.replace("\n", "\\n")}"
                )
            }
        }
        // Identity instance when the pipeline declined — the downstream
        // AnnotatedString is then built from the very same string as before.
        // Wave 58 (L15 U5): the line feeds of a broken run stop Android's own justification.
        val pxToSp = androidx.compose.ui.platform.LocalDensity.current
        val justifyBroken = preBroken.fired && effectiveTextAlign == TextAlign.Justify &&
            wordSpacingSp == null && '\n' !in displayText
        val scriptedText = runAnnotated(preBroken.text).let { run ->
            val growthSp = { extraPx: Float -> TextStyleApplier.resolveWordSpacingSpanSp(
                with(pxToSp) { extraPx.toSp().value }, styledTextStyle.letterSpacing, effectiveFontSize.value) }
            if (preBroken.fired && lastLine != null) {
                val drawn = folded.text.split('\n')
                val lasts = lastLines?.last?.takeIf { lastLines.all == drawn } ?: setOf(drawn.lastIndex)
                val growth = lastLine.growth(com.styleconverter.runtime.typography.wrapping.LastLineAlign.Lines(drawn, lasts),
                    wrapWidthPx.toFloat(), effectiveTextAlign == TextAlign.Justify, lineAdvance)
                val filled = if (lastLine.words) com.styleconverter.runtime.typography.wrapping.BrokenRunJustify.apply(run, growth, growthSp)
                    else lastLine.lettersApart(run, growth, growthSp)
                return@let lastLine.sided(filled, lasts)
            }
            if (!justifyBroken) return@let run
            val justify = com.styleconverter.runtime.typography.wrapping.BrokenRunJustify
            // Measured with the face marks, as the breaks were: a bold word is wider.
            justify.apply(run, justify.spaceGrowth(
                folded.text.split('\n'), wrapWidthPx.toFloat(),
                clamped = com.styleconverter.runtime.typography.wrapping.DrawnLineClamp.cap(properties) != null &&
                    preBroken.text.endsWith(com.styleconverter.runtime.typography.wrapping.GreedyLineBreaker.BLOCK_ELLIPSIS_MARKER),
                lineAdvance), growthSp)
        }

        // ── Wave 45 (lane X2) — the inline-fold ATOM RING mount ─────────
        // A folded runs host with painted empty members carries one U+FFFC
        // marker per atom in its merged string; here each marker becomes a
        // foundation InlineTextContent slot (id "x2atom:<k>", k = marker
        // order) whose Placeholder reserves the ring's advance and whose
        // composable paints the ring (InlineAtomContent's banner has the
        // line-box math). Annotation happens on the FINAL string — after
        // small caps / word-spacing / script fallback / rule-B pre-break,
        // none of which touches U+FFFC — so marker positions cannot drift.
        // Both values are identity (null / scriptedText) for every caller
        // without atoms: the wave-44 render is byte-identical there.
        // Honest limitation: the rule-B measure lambda above measures the
        // marker as a raw glyph (its Placeholder width is unknown to the
        // plain-Kotlin measurer); rule B only fires on unbreakable
        // OVERFLOW lines, which an atom-bearing paragraph does not hit in
        // the corpus — noted, not silent.
        val atomInlineContent = if (!inlineAtoms.isNullOrEmpty()) {
            com.styleconverter.runtime.typography.inline.InlineAtomContent.contentMap(
                atoms = inlineAtoms,
                // px == sp == dp (density-1 harness): .value is the px count.
                fontSizePx = effectiveFontSize.value,
                // The paragraph's computed ink — the currentColor base the
                // ring's sentinel paints resolve against (css-color-4 §7.1).
                currentColor = effectiveColor,
            )
        } else null
        val atomAnnotatedText = if (atomInlineContent != null) {
            com.styleconverter.runtime.typography.inline.InlineAtomContent.annotate(
                scriptedText,
                // LinkedHashMap: iteration order == atom (marker) order.
                atomInlineContent.keys.toList(),
            )
        } else scriptedText

        // ── Wave 47 (lane Z6) — the inline-fold STYLED-SPAN mount ───────
        // The fold's member ranges (recorded over rawText, the merged
        // string) are remapped through the pipeline's string surgery and
        // overlaid as SpanStyles on the FINAL AnnotatedString — added
        // last, so a member attribute wins over the paragraph-level spans
        // (word-spacing kerns, script fallback) where they overlap, the
        // CSS inner-box order. Identity (the same instance) for every
        // caller without spans, so wave-45 renders are byte-identical.
        // A null overlay means the final string was rewritten by surgery
        // outside the modeled op set — the paragraph renders UN-styled
        // rather than mis-ranged (degraded style, never wrong glyphs),
        // and the breadcrumb below names it (repo no-silent-fallthrough).
        val spanOverlaidText = if (!inlineSpans.isNullOrEmpty() && !rawText.isNullOrEmpty()) {
            com.styleconverter.runtime.typography.inline.InlineSpanContent.overlay(
                base = atomAnnotatedText,
                // The letters drawn small are capitals by now, one for one.
                original = drawnCaps?.let { com.styleconverter.runtime.typography.DrawnSmallCaps.drawn(rawText, 1f, it).text }
                    ?.takeIf { it.length == rawText.length } ?: rawText,
                spans = inlineSpans,
                // px == sp == dp (density-1 harness): the resolved
                // paragraph size the member em/% factors multiply.
                paragraphFontSizePx = effectiveFontSize.value,
                ascentEm = com.styleconverter.runtime.typography.font.DocumentFontTypefaces
                    .ascentEm(textStyle.fontFamily)
                    ?: com.styleconverter.runtime.typography.HalfLeadingBaseline.ASCENT_EM,
            ) ?: atomAnnotatedText.also {
                androidx.compose.runtime.remember("spanAlign|$rawText") {
                    runCatching {
                        android.util.Log.i(
                            "ComponentRenderer",
                            "styled-span overlay: alignment failed for " +
                                "${inlineSpans.size} span(s) — rendering the fold " +
                                "UN-styled (glyphs exact, member styles dropped)"
                        )
                    }
                }
            }
        } else atomAnnotatedText
        // Wave 56 (lane L18): the fold's raised / lowered members make their
        // line box taller (CSS 2.1 §10.8.1; see ShiftedSpanLabel).
        val shiftedSpans = com.styleconverter.runtime.typography.inline.ShiftedSpanLabel
            .members(textStyle, rawText, spanOverlaidText.text, inlineSpans)

        // CSS overflow is VISIBLE by default: text that exceeds its box
        // paints past the border box (CSS 2.1 §11.1.1 — overflow applies to
        // the box, and the initial value clips nothing). Compose Text
        // defaults to Clip, which chopped glyphs at the box edge in BOTH
        // axes: horizontally for nowrap lines (web C20/C21 draw the full
        // single line across the canvas) and VERTICALLY for wrapping text
        // in a height-bound box (Transforms_BoxModel: height 48 − padding
        // 20×2 − border 1×2 leaves a 6px content box, web paints the label
        // over the padding band, Compose clipped it to nothing). Force
        // Visible whenever the fixture declares no clipping intent — i.e.
        // no explicit text-overflow AND no line-clamp limit; declared
        // ellipsis / line-clamp fixtures keep their clipping behaviour.
        // Wave 39 (lane A3) amends the line-clamp half of that sentence for
        // `pre`/`nowrap` runs ONLY — see `unclippedLineWidths`.
        val effectiveOverflow = placeholderOverflow(
            properties, effectiveMaxLines, textOverflow,
            // Wave 39 (lane A3) — see the parameter's banner. `pre`/`nowrap`
            // runs keep the frozen TextOverflow.Visible they had while the
            // clamp was being dropped, so this wave moves exactly ONE thing
            // for them (the line cap) and leaves the horizontal-overflow
            // paint the wave38-final captures recorded untouched.
            // Wave 52 (lane L9, F3) — the gate is the Text's ACTUAL softWrap
            // (`ruleBSoftWrap`, :6868), not the declared `wrapConfig.softWrap`:
            // a rule-B pre-broken run and a B-RC7 unbreakable run render with
            // softWrap = false too, and there the wave-39 banner's landmine
            // is live — `Ellipsis` would collapse `finalMaxLines` to 1 and
            // re-wrap the run. Those runs lay their lines out at intrinsic
            // width exactly like `pre`, so Visible is the CSS 2.1 §11.1.1
            // answer for them as well (block-ellipsis-025 android: the
            // overlong lines now PAINT past the box as the ref does, instead
            // of being clipped at its edge). Only a genuinely soft-wrapped
            // clamp reaches the Ellipsis arm placeholderOverflow now has.
            unclippedLineWidths = !ruleBSoftWrap
        )

        // text-emphasis marks (css-text-decor-3 §3). Compose has no native
        // emphasis-mark support, so we paint one mark per typographic unit
        // from the TextLayoutResult glyph boxes: filled/open circles above
        // (over) or below (under) each non-space glyph. Web paints these
        // rows of dots on Typography_C16 (under left, #e74c3c) and C17
        // (over, text color); Android previously rendered nothing.
        val emphasisConfig = try {
            TypographyExtractor.extractTextEmphasisConfig(propertyPairs)
        } catch (e: Exception) {
            null
        }
        val layoutResult = androidx.compose.runtime.remember {
            androidx.compose.runtime.mutableStateOf<androidx.compose.ui.text.TextLayoutResult?>(null)
        }
        val emphasisLetter = com.styleconverter.runtime.typography.EmphasisMark.letter(propertyPairs, emphasisConfig?.style ?: TextEmphasisStyle.NONE)
        val emphasisModifier = if (emphasisLetter != null) {
            val measurer = androidx.compose.ui.text.rememberTextMeasurer()
            Modifier.drawBehind {
                val layout = layoutResult.value ?: return@drawBehind
                with(com.styleconverter.runtime.typography.EmphasisMark) {
                    marks(layout, measurer, emphasisLetter, emphasisConfig?.color ?: effectiveColor, effectiveFontSize.value,
                        over = emphasisConfig?.position != TextEmphasisPosition.UNDER_RIGHT && emphasisConfig?.position != TextEmphasisPosition.UNDER_LEFT)
                }
            }
        } else if (emphasisConfig?.hasEmphasis == true) {
            val under = emphasisConfig.position == TextEmphasisPosition.UNDER_RIGHT || emphasisConfig.position == TextEmphasisPosition.UNDER_LEFT
            Modifier.drawBehind {
                val layout = layoutResult.value ?: return@drawBehind
                with(com.styleconverter.runtime.typography.EmphasisMark) {
                    shapes(layout, emphasisConfig.style, emphasisConfig.color ?: effectiveColor, effectiveFontSize.value, over = !under)
                }
            }
        } else com.styleconverter.runtime.typography.inline.MemberEmphasis.behind(memberMarks, rawText.orEmpty(), effectiveFontSize.value, effectiveColor, layoutResult)

        // text-decoration-line OWNERSHIP (css-text-decor-3 §2.1). The
        // owned pass draws ALL flagged lines — underline, overline AND
        // line-through — with Chromium-matched geometry instead of
        // delegating any of them to Compose's 1px built-ins. Device
        // evidence (wave-5 gate): web draws pixel-snapped 2px-thick lines
        // at 22px Inter while the built-ins drew 1px at different offsets
        // (Underline 0.809, UnderOver 0.740, Triple 0.737 vs the
        // fixture's 0.8695 no-decoration floor). Geometry from the
        // onTextLayout-captured TextLayoutResult (the same layoutResult
        // state the emphasis pass reads): one band per flagged kind per
        // VISUAL line, anchored on getLineBaseline(i) and spanning
        // getLineLeft..getLineRight (each line box gets its own
        // decoration per spec). Color: text-decoration-color when
        // declared, else currentColor == the text color (§2.2 initial).
        // drawWithContent paints AFTER the glyphs — Blink's order for the
        // through line; the gaps around descenders are DecorationInkSkip's.
        //
        // Wave 21 (lane TEXTDECOR, B-RC8): the extractor's STYLE and
        // THICKNESS are no longer dropped on the floor.
        //   • thickness (css-text-decor-4 §2.4): an explicit
        //     `text-decoration-thickness` overrides the font-derived
        //     auto default (Blink underline gap = max(1, ceil(T/2)),
        //     ref-pinned to the dotted-001 band tops 207/363/519); the
        //     rows and both thicknesses are DecorationLineRules'.
        //   • style (css-text-decor-3 §2.3): every band is expanded via
        //     DecorationOps.styleOps — DOTTED paints Chromium round-cap
        //     circle runs (≤3px: square dashes), DASHED paints
        //     Blink-fitted rect runs, SOLID emits the band unchanged
        //     (legacy captures byte-identical), DOUBLE and WAVY come from
        //     DecorationLineRules.
        val ownedDecorations = TextStyleApplier.extractDecorationLineFlags(properties)
        // Wave 22 (lane DECOR, B-RC4b) — the ORDERED per-line request
        // list this pass paints, each entry carrying ITS OWN color
        // (css-text-decor-3 §2.2: every decorating box paints its line in
        // its own color, and §2.1 propagates all of them onto the one
        // collapsed inline run). `decorations` is the merged
        // `meta.decorations` wire; null (every document today, and every
        // run the extractor did not collapse) makes resolve() synthesize
        // this component's own three flags with null colors — literally
        // the pre-wave-22 band set, order and color, so the dark-stage
        // 327 baselines cannot move.
        // The ancestors' lines come first: a box's own line paints over them.
        val decorationRequests = com.styleconverter.runtime.typography.DecorationPropagation.LocalReceived.current +
            com.styleconverter.runtime.typography.DecorationColorOps.resolve(
            wire = decorations,
            underline = ownedDecorations.underline,
            overline = ownedDecorations.overline,
            lineThrough = ownedDecorations.lineThrough
        ) + memberDecorations
        // Wave 58 (lane L12): letters with an outline or a fill of their own.
        val glyphInk = com.styleconverter.runtime.typography.GlyphInk.of(properties, effectiveFontSize.value)
        val decorationModifier = if (decorationRequests.isNotEmpty()) {
            // Full decoration config: color + style + explicit thickness.
            val decorationConfig = try {
                TextStyleApplier.extractTextDecorationConfig(properties)
            } catch (e: Exception) {
                null
            }
            val ownedDecorationColor = decorationConfig?.color ?: glyphInk?.lineColor(effectiveColor) ?: effectiveColor
            // Map the applier's style enum onto the pure twin's own enum
            // (same member set — DecorationOps stays dependency-free so
            // the JVM pin suite compiles it standalone).
            val decorationLineStyle = when (decorationConfig?.style) {
                TextStyleApplier.TextDecorationStyleType.DOUBLE ->
                    com.styleconverter.runtime.typography.DecorationOps.LineStyle.DOUBLE
                TextStyleApplier.TextDecorationStyleType.DOTTED ->
                    com.styleconverter.runtime.typography.DecorationOps.LineStyle.DOTTED
                TextStyleApplier.TextDecorationStyleType.DASHED ->
                    com.styleconverter.runtime.typography.DecorationOps.LineStyle.DASHED
                TextStyleApplier.TextDecorationStyleType.WAVY ->
                    com.styleconverter.runtime.typography.DecorationOps.LineStyle.WAVY
                // SOLID and "no config extracted" both paint solid.
                else -> com.styleconverter.runtime.typography.DecorationOps.LineStyle.SOLID
            }
            val explicitThicknessPx = decorationConfig?.thickness
            // Wave 56 (lane L18): the declared `text-underline-offset` length;
            // null keeps the thickness-derived gap.
            val underlineOffsetPx = com.styleconverter.runtime.typography.UnderlineOffset
                .underPx(properties, effectiveFontSize.value) ?: com.styleconverter.runtime.typography.UnderlineOffset
                .forLabel(properties, decorationRequests)
            val underEmBox = com.styleconverter.runtime.typography.UnderlineOffset.isUnderEmBox(properties)
            // Wave 57 (lane L3) — boxes that cover part of the text, or bring
            // their own inset, offset, thickness or style. Null (no such box)
            // keeps the whole-paragraph pass below as it was.
            // The words an underline leaves free need that pass too.
            val loweredWords = com.styleconverter.runtime.typography.DecorationInkSkip
                .forLabel(properties, decorationRequests, rawText, spanOverlaidText.text, inlineSpans, effectiveFontSize.value)
            // Wave 58: an overline and a line-through follow a raised or resized word.
            val decorationMembers = com.styleconverter.runtime.typography.DecorationMembers
                .of(rawText.orEmpty(), spanOverlaidText.text, inlineSpans.orEmpty(), effectiveFontSize.value)
            val followsWords = decorationMembers.isNotEmpty() &&
                decorationRequests.any { it.kind != com.styleconverter.runtime.typography.DecorationColorOps.LineKind.UNDERLINE }
            val inkGaps = androidx.compose.runtime.remember { com.styleconverter.runtime.typography.DecorationInkGaps.Cache() }
                .takeIf { com.styleconverter.runtime.typography.DecorationInkSkip.isOn(properties) }
            // The text is laid out in pixels, the lengths of a line are css px.
            val lineDensity = androidx.compose.ui.platform.LocalDensity.current.density
            val rangedParagraph = if (loweredWords.isEmpty() && !followsWords && decorationRequests.none { it.extent != null }) null else
                com.styleconverter.runtime.typography.DecorationRanges.Paragraph(
                    fontSizePx = effectiveFontSize.value,
                    // 0.5em is css-values-4 §6.1.1's fallback for `ch`.
                    chPx = com.styleconverter.runtime.spacing.ChUnitMetrics
                        .measure(styledTextStyle.fontFamily, effectiveFontSize.value) ?: (effectiveFontSize.value * 0.5f),
                    style = decorationLineStyle,
                    thicknessPx = explicitThicknessPx,
                    underlineOffsetPx = com.styleconverter.runtime.typography.UnderlineOffset.forRanges(properties, decorationRequests),
                    members = decorationMembers,
                    underEmBox = underEmBox,
                    density = lineDensity,
                )
            Modifier.drawWithContent {
                drawContent()
                val layout = layoutResult.value ?: return@drawWithContent
                if (rangedParagraph != null) {
                    with(com.styleconverter.runtime.typography.DecorationRangePaint) {
                        drawRanges(layout, decorationRequests, rangedParagraph,
                            offsetMap(rawText.orEmpty(), layout.layoutInput.text.text, leadingMarker), effectiveColor,
                            ownedDecorationColor, loweredWords, inkGaps)
                    }
                    return@drawWithContent
                }
                // Wave 47 (lane Z7) — css-text-decor-4 §2.6
                // `text-decoration-skip-spaces` (initial `start end`):
                // per-line ink extents come through the pure trimmer so
                // edge spacer runs carry no decoration (WPT skip-
                // spaces-001; see DecorationSkipSpaces). A line without
                // edge spacers gets the raw getLineLeft/getLineRight
                // objects back untouched — the fast path every committed
                // baseline text rides — and a spacers-only line collapses
                // to a zero extent, which bands() already drops.
                val laidOutText = layout.layoutInput.text.text
                val trimmedExtent = { i: Int ->
                    val s = layout.getLineStart(i)
                    // visibleEnd=false keeps trailing spacers in the
                    // line's own text so the trimmer sees them; a hard
                    // '\n' terminator is stripped — its caret is the
                    // line right edge anyway.
                    val e = layout.getLineEnd(i, visibleEnd = false)
                    com.styleconverter.runtime.typography.DecorationSkipSpaces.trimmedExtent(
                        lineText = laidOutText.substring(s, e).trimEnd('\n'),
                        lineStart = s,
                        // Wave 57: the first glyph, not the start of the indent.
                        left = com.styleconverter.runtime.typography.DecorationRangePaint.inkLeft(layout, i),
                        right = layout.getLineRight(i),
                        // Caret x at a whole-string offset (LTR primary
                        // direction; the trimmer falls back to the raw
                        // extent when carets come back bidi-reversed).
                        caretX = { off -> layout.getHorizontalPosition(off, usePrimaryDirection = true) }
                    )
                }
                // Per-visual-line COLORED bands, one per requested line
                // per visual line, line-major then request order — which
                // for the legacy (no-wire) request list is exactly the
                // old underline → overline → line-through sequence.
                val bands = com.styleconverter.runtime.typography.DecorationColorOps.bands(
                    lineCount = layout.lineCount,
                    fontSizePx = effectiveFontSize.value * lineDensity,
                    // `text-decoration-thickness: auto` (css-text-decor-4 §2.4).
                    autoThicknessPx = com.styleconverter.runtime.typography.DecorationLineRules.autoThickness(effectiveFontSize.value) * lineDensity,
                    explicitThicknessPx = explicitThicknessPx?.times(lineDensity),
                    lines = decorationRequests,
                    lineBaseline = { layout.getLineBaseline(it) },
                    // Trimmed ink extents (§2.6). Equal left/right for a
                    // spacers-only line = the zero-extent drop above.
                    lineLeft = { trimmedExtent(it)?.first ?: layout.getLineLeft(it) },
                    lineRight = { trimmedExtent(it)?.second ?: layout.getLineLeft(it) },
                    underlineOffsetPx = underlineOffsetPx?.times(lineDensity),
                    underEmBox = underEmBox,
                )
                bands.forEach { band ->
                    // §2.2: a null wire color means `currentColor` → the
                    // declared text-decoration-color, else the text color.
                    // IR colors are normalized sRGB 0..1
                    // (schema/spec/02-values.md): Compose's own space.
                    val paint = band.color?.let {
                        androidx.compose.ui.graphics.Color(it.r, it.g, it.b, it.a)
                    } ?: ownedDecorationColor
                    with(com.styleconverter.runtime.typography.DecorationOpPaint) {
                        drawBand(layout, band, decorationLineStyle, paint, inkGaps)
                    }
                }
            }
        } else Modifier
        // Suppress the platform built-ins ONLY where the owned pass draws
        // (this label path has layout access via onTextLayout): leaving
        // TextDecoration.Underline/LineThrough in the style would paint
        // Compose's 1px lines UNDER the owned 2px rects at different
        // offsets — a visible double-draw. Paths without layout access
        // (list markers, non-label Text sites) keep extractTextDecoration's
        // TextDecoration untouched, so their existing rendering survives.
        // Wave 22 (B-RC4b): gated on the RESOLVED request list so a
        // merged run that inherited an ancestor's underline suppresses
        // the built-in too. Identical to `ownedDecorations.any` whenever
        // no merged wire arrived (resolve() synthesizes exactly those
        // flags), so no committed capture changes.
        //
        // …PLUS the authoritative-when-present clause: a PRESENT wire
        // suppresses the built-ins even when the resolved list is EMPTY.
        // Without the `decorations != null` disjunct, a wire whose entries
        // were all unknown keywords would resolve to zero bands here while
        // `styledTextStyle` still carried TextDecoration.Underline from
        // the component's merged flat bag — the wire would say "no lines"
        // and Compose would paint one anyway.
        val undecoratedTextStyle = if (decorations != null || decorationRequests.isNotEmpty())
            styledTextStyle.copy(textDecoration = androidx.compose.ui.text.style.TextDecoration.None)
        else styledTextStyle
        val paintedTextStyle = glyphInk?.fill?.let { undecoratedTextStyle.copy(color = it) } ?: undecoratedTextStyle
        // Innermost of the painters: a line-through lies over the outline.
        val outlineModifier = glyphInk?.outline(effectiveColor) { layoutResult.value } ?: Modifier

        // Block-level width fill — the web placeholder is a `display:block`
        // <span>, which spans the parent's content box whenever the parent
        // has a definite width. Compose Text hugs its glyphs by default, so
        // `text-align: center/right` had nothing to align within (the
        // TextAlign_Center fixture rendered left-flushed on Android while
        // web centered it). Fill only when the IR declares a definite
        // width — for `fit-content`-like unsized parents fillMaxWidth would
        // wrongly stretch the wrap-content box to the canvas width.
        // word-break: break-word — the web placeholder <span> declares it
        // (apps/web-harness ComponentRenderer.tsx), which makes the span's
        // MIN-CONTENT width a single grapheme: `width: min-content` boxes
        // collapse to a one-character column on web (PW_Sizing_Spacing_02's
        // 49px sliver) while Compose Text reports its longest WORD as the
        // min intrinsic (Android rendered a 100px box, A-w 0.868). The shim
        // caps the Text's reported min-intrinsic width at ~one em so
        // IntrinsicSize.Min measurement matches the harness's break-word
        // floor; normal measurement (bounded constraints) is untouched, and
        // Compose Text already breaks words mid-grapheme when the incoming
        // constraint is narrower than the word — the same fallback
        // break-word uses.
        // Wave 57 (L4 U1): a min-content run already carries its own breaks, so
        // the text's own answer — its widest line — is the width CSS asks for.
        val breakWordShim = if (minContentLines != null ||
            (com.styleconverter.runtime.typography.inline.LocalWholeWords.current && !wrapConfig.breaksLeastWidth)) Modifier else BreakWordMinIntrinsicModifier(effectiveFontSize.value)
        // Round-4b (composed WPT line-box, FIX 2): drop the 4dp placeholder pad
        // to 0 in composed WPT capture so a text bar is exactly one line box
        // tall (matching the ref's tight <p>); every other path keeps 4dp
        // (LocalWptComposedMode is false → byte-identical). See
        // [composedPlaceholderTextPaddingDp].
        val placeholderPad = composedPlaceholderTextPaddingDp(LocalWptComposedMode.current).dp
        // Wave 58 (L15 U5): a run that wrapped is as wide as its box; one that carries
        // its own breaks hugs its widest line, so `right` had nothing to align in.
        val alignsBrokenRun = preBroken.fired && com.styleconverter.runtime.typography.wrapping
            .PreBreakPipeline.alignsAwayFromStart(effectiveTextAlign)
        // Wave 60: the line is as wide as the block, whoever gave the block its width (css-text-3 §7.1).
        val alignsInKnown = com.styleconverter.runtime.layout.KnownWidth.Local.current &&
            com.styleconverter.runtime.typography.wrapping.PreBreakPipeline.alignsAwayFromStart(effectiveTextAlign,
                rtl = LocalLayoutDirection.current == LayoutDirection.Rtl && !com.styleconverter.runtime.layout.flexbox.FlexOwnTextItems.hugsWords(properties))
        val alignsLastLine = lastLine?.last?.let { com.styleconverter.runtime.typography.wrapping.PreBreakPipeline.alignsAwayFromStart(it) } == true &&
            (preBroken.fired || com.styleconverter.runtime.layout.KnownWidth.Local.current)
        val textModifier = if (placeholderFillsParentWidth(properties) || alignsBrokenRun || alignsInKnown || alignsLastLine) {
            Modifier.fillMaxWidth().padding(placeholderPad).then(breakWordShim)
        } else {
            Modifier.padding(placeholderPad).then(breakWordShim)
        }

        // Round-4b (composed WPT line-box, FIX 2) — enforce the CSS line box.
        // The browser lays a `<p>` line out at EXACTLY its `line-height` (18px
        // @16px for the ref's default font); Compose instead FLOORS a single
        // line at the font's natural glyph box, so Inter renders ~19px even with
        // lineHeight pinned to 18 (line-height below the glyph box is ignored,
        // and Trim can't shrink below it). That +1px/line makes a stacked 10-bar
        // test drift ~1px/bar off the ref and collapses SSIM (proven: perfect
        // 18px alignment scores ~0.90 vs ~0.59 with the drift). This snap
        // re-imposes the CSS model: measure the text, then report a height of
        // `lineCount × effectiveLineHeight` (from the onTextLayout result), the
        // glyph box centered inside — trimming the ~1px/line font excess without
        // clipping the ink (glyphs sit well inside the box). Composed WPT capture
        // ONLY (LocalWptComposedMode) so the 327 baseline + per-component inbox
        // path are byte-identical.
        val snapDensity = androidx.compose.ui.platform.LocalDensity.current
        // Wave 22 (lane FONT) — `effectiveLineHeight` can now legitimately be
        // TextUnit.Unspecified (the declared-`normal` state above), and
        // `TextUnit.toPx()` THROWS on a non-Sp unit, so the conversion is
        // guarded. 0f is the correct sentinel: it disables the composed
        // line-box snap below (`refLineBoxPx > 0f`) and nulls
        // `declaredLineHeightPx`, which is exactly right — with `normal` there
        // is no CSS-computed box to snap the natural glyph box into, the
        // natural box IS the answer. Every previously-reachable state still
        // takes the identical `toPx()` path, so no committed capture moves.
        val refLineBoxPx =
            if (effectiveLineHeight != TextUnit.Unspecified)
                with(snapDensity) { effectiveLineHeight.toPx() }
            else 0f
        // Wave 46 (lane Y5) — the per-line re-pitch plan the snap below
        // derives from the SETTLED layout and the draw modifier after it
        // consumes. A state, not a local: the layout block writes it and the
        // draw block reads it, and a changed plan must redraw without
        // recomposing (same channel discipline as `layoutResult`). Null for
        // every run that needs no re-pitch — see ComposedLinePitch's header
        // for the exact decline table (single line, integer box, `normal`,
        // non-uniform platform pitch).
        val linePitchPlan = androidx.compose.runtime.remember {
            androidx.compose.runtime.mutableStateOf<
                com.styleconverter.runtime.typography.ComposedLinePitch.Plan?>(null)
        }
        val composedLineBoxSnap: Modifier =
            if (LocalWptComposedMode.current && refLineBoxPx > 0f) {
                Modifier.layout { measurable, constraints ->
                    // Wave 60, round 7: letters taller than a box with a height (a drop cap: 58px in lines of 48px) are
                    // measured whole, or their line would be centred by its cut height, too low.
                    val placeable = measurable.measure(com.styleconverter.runtime.typography.ComposedLinePitch.uncut(constraints,
                        layoutResult.value?.let { it.multiParagraph.height to it.lineCount * refLineBoxPx }))
                    // lineCount comes from the previous frame's onTextLayout
                    // (below); until it settles (0) we pass the natural height
                    // through unchanged — the capture waits for layout to settle.
                    val settled = layoutResult.value
                    val lines = settled?.lineCount ?: 0
                    if (lines <= 0 || settled == null) {
                        // Wave 46 (lane Y5): no settled lines ⇒ no plan either.
                        if (linePitchPlan.value != null) linePitchPlan.value = null
                        layout(placeable.width, placeable.height) { placeable.place(0, 0) }
                    } else {
                        // Wave 56 (lane L18): a run with a raised / lowered member
                        // stacks GROWN line boxes; null = nothing grows, and the
                        // uniform N × L snap below stays exactly as it was.
                        val label = com.styleconverter.runtime.typography.inline.ShiftedSpanLabel
                        val grown = label.grow(
                            shiftedSpans, settled,
                            if (effectiveFontSize.isSp) effectiveFontSize.toPx() else 0f,
                            refLineBoxPx, label.lineHeightScales(textStyle, properties),
                            naturalHeightPx = placeable.height, density = density)
                        val target = grown?.heightPx
                            ?: Math.round(lines * refLineBoxPx).coerceAtLeast(0)
                        // Center the (slightly taller) glyph box in the
                        // tightened CSS line box — symmetric ½px trim.
                        val placementY = (target - placeable.height) / 2
                        // Wave 46 (lane Y5) — Compose lays every line of this
                        // run out ceil(L) tall (LineHeightStyleSpan, verified
                        // in ComposedLinePitch's header), so a multi-line run
                        // at a FRACTIONAL box advances faster than the
                        // browser's accumulated i × L edges. The plan is the
                        // per-line whole-pixel translation back onto that
                        // grid, measured from the same placement this block
                        // reports, so the two can never disagree about where
                        // the box top is. Written only on change so a settled
                        // frame does not invalidate the draw again.
                        val plan = grown?.plan ?: com.styleconverter.runtime.typography.ComposedLinePitch.plan(
                            lineBoxPx = refLineBoxPx,
                            lineTopsPx = FloatArray(lines) { settled.getLineTop(it) },
                            lineBottomsPx = FloatArray(lines) { settled.getLineBottom(it) },
                            // Wave 58 (L15 U6): not `placementY` when a definite
                            // height is shorter than the lines.
                            placementYPx = com.styleconverter.runtime.typography.ComposedLinePitch
                                .firstLineTopPx(target, placeable.height, constraints.maxHeight)
                        )
                        if (linePitchPlan.value != plan) linePitchPlan.value = plan
                        // A line of no height: its letters stand on a baseline below it.
                        val under = if (target > 0 || !effectiveFontSize.isSp) null else com.styleconverter.runtime.typography.HalfLeadingBaseline
                            .refBaselineFromLineTopPx(effectiveFontSize.toPx(), refLineBoxPx)?.let { Math.round(it) }
                        layout(placeable.width, target, if (under == null) emptyMap() else
                            mapOf(androidx.compose.ui.layout.FirstBaseline to under, androidx.compose.ui.layout.LastBaseline to under)) {
                            placeable.place(0, placementY)
                        }
                    }
                }
            } else Modifier
        // Wave 46 (lane Y5) — the draw half of the re-pitch: paint the run
        // once per line, each pass clipped to that line's band (in the
        // Text's own coordinates, so `clipRect` sits INSIDE `translate`) and
        // shifted by the plan's whole-pixel delta. Adjacent translated bands
        // can overlap by at most one pixel, and that pixel is leading on
        // both sides (the box is at least the face's content area — see the
        // uniform-pitch gate), so no ink is painted twice. A null plan keeps
        // the single `drawContent()` every run has today, and outside
        // composed WPT the modifier is not even in the chain, so the dark
        // stage's composition shape is untouched. Placed AFTER the FIX-2/3/4
        // graphicsLayer (its whole-run translation applies on top) and
        // BEFORE the emphasis / decoration painters, so their per-line rects
        // ride the bands with the glyphs — `drawContent()` here IS them.
        val linePitchRepitch: Modifier =
            if (LocalWptComposedMode.current && refLineBoxPx > 0f) {
                Modifier.drawWithContent {
                    val plan = linePitchPlan.value
                    if (plan == null) {
                        drawContent()
                    } else {
                        val w = size.width
                        for (band in plan.bands) {
                            translate(top = band.deltaYPx) {
                                // Horizontal clip is open on both sides: a
                                // `TextOverflow.Visible` run may paint past
                                // its own width and must keep doing so.
                                clipRect(
                                    left = -com.styleconverter.runtime.typography
                                        .ComposedLinePitch.OPEN_BAND_PX,
                                    top = band.clipTopPx,
                                    right = w + com.styleconverter.runtime.typography
                                        .ComposedLinePitch.OPEN_BAND_PX,
                                    bottom = band.clipBottomPx
                                ) {
                                    this@drawWithContent.drawContent()
                                }
                            }
                        }
                    }
                }
            } else Modifier

        // ── Glyph placement compensation (wave-7 text placement) ──
        // Two draw-time fractional translations of the glyph run, both pure
        // math in TextStyleApplier (JVM-pinned) and both applied via
        // Modifier.graphicsLayer so LAYOUT is untouched — box geometry,
        // intrinsics and the committed baselines' component sizes are
        // byte-identical; only the drawn ink moves sub-pixel.
        //
        // FIX 2 — center-align even-truncation: StaticLayout's ALIGN_CENTER
        // snaps the centered run to an integer start AT DRAW TIME (AOSP
        // Layout#getLineStartPos even-truncates the raw advance:
        // (W − ((int)advance & ~1)) >> 1) while the browser centers
        // fractionally — see TextStyleApplier.centerAlignFractionalDeltaX
        // for the draw-path model and the wave-7 meta-lesson (the first
        // version read the getLineLeft REPORT path, a different, floor'd
        // formula whose self-consistent rounding made the delta compute 0
        // while the pixels drew 0.65px right of the ideal center).
        //
        // FIX 3 — sub-natural line-height: when the DECLARED line-height is
        // below the font's natural content height, CSS negative half-leading
        // paints the glyph band (L − natural)/2 higher; StaticLayout clamps
        // it — see TextStyleApplier.subNaturalLineHeightDeltaY. This is the
        // shared cross-native contract with the iOS lane: both natives land
        // the SAME compensation so the currently-agreeing native pair
        // (0.993) moves to web together instead of splitting. Gates:
        //   • only when the IR DECLARES a line-height
        //     (textStyle.lineHeight != Unspecified) — the synthetic 1.2×
        //     placeholder default above is a harness-matching constant, not
        //     a CSS-resolved value, and compensating its ~0.2px sub-natural
        //     sliver would subtly shift EVERY committed placeholder baseline;
        //   • never in composed WPT mode — composedLineBoxSnap already
        //     centers the natural glyph box inside the L-sized line box
        //     there (the same (L−natural)/2 shift, done via placement), so
        //     translating too would double-compensate;
        //   • the natural height is read off the live TextLayoutResult's
        //     first line box (the Paint/FontMetrics the layout itself used —
        //     with includeFontPadding=false a clamped line IS the natural
        //     ascent+descent box). If Compose ever honors the smaller
        //     line-height, first-line height == L and the helper returns
        //     null — a safe no-op, not a wrong shift.
        val declaredLineHeightPx =
            if (textStyle.lineHeight != TextUnit.Unspecified) refLineBoxPx else null
        val wptComposedActive = LocalWptComposedMode.current
        val glyphPlacementCompensation = Modifier.graphicsLayer {
            // Reset both axes on every pass: the layer block re-runs when the
            // layoutResult state it reads changes (no recomposition), and a
            // stale translation must not survive a layout that no longer
            // needs compensating.
            var dx = 0f
            var dy = 0f
            val layout = layoutResult.value
            if (layout != null) {
                // FIX 2 — only when the effective alignment actually centers.
                // Wave-8 rework: wave 7 fed this from getLineLeft/getLineRight
                // — the REPORT accessors, whose ALIGN_CENTER floor/ceil
                // rounding is self-consistent, so the delta computed 0 while
                // the DRAW path (getLineStartPos even-truncation) actually
                // placed the run 1px right of getLineLeft's answer (fixture:
                // report 16, draw 17, ideal 16.35). The helper now models
                // the draw path from the UNROUNDED line advance instead.
                if (effectiveTextAlign == TextAlign.Center) {
                    TextStyleApplier.centerAlignFractionalDeltaX(
                        // TextLayoutResult.size is the text's own layout box
                        // (px == dp, density-1 harness) — the box
                        // StaticLayout centered within.
                        layoutWidthPx = layout.size.width.toFloat(),
                        lineCount = layout.lineCount,
                        // UNROUNDED advance: multiParagraph.getLineWidth
                        // delegates (AndroidParagraph → TextLayout) to
                        // android.text.Layout#getLineWidth — the raw float
                        // TextLine extent, no floor/ceil. getLineRight −
                        // getLineLeft would re-import the rounded report
                        // the wave-7 version was fooled by. (Honest nit:
                        // getLineWidth includes trailing whitespace where
                        // the draw path's getLineMax excludes it — identical
                        // for the corpus's trimmed single-line labels.)
                        lineAdvance = { layout.multiParagraph.getLineWidth(it) }
                    )?.let { dx = it }
                }
                // FIX 3 — declared sub-natural line-height (gates above).
                if (declaredLineHeightPx != null && !wptComposedActive && layout.lineCount > 0) {
                    // First visual line's box height = the natural glyph box
                    // whenever StaticLayout clamped the sub-natural value.
                    val naturalPx = layout.getLineBottom(0) - layout.getLineTop(0)
                    TextStyleApplier.subNaturalLineHeightDeltaY(
                        resolvedLineHeightPx = declaredLineHeightPx,
                        naturalLineBoxPx = naturalPx
                    )?.let { delta ->
                        dy = delta
                        // Honest limitation, logged ONCE per process: on
                        // multi-line sub-natural text only the PLACEMENT is
                        // compensated — the line-to-line advance stays at
                        // the natural height (StaticLayout can't compress a
                        // line below the glyph box), so line 2+ still sits
                        // lower than web's compressed stack.
                        if (layout.lineCount > 1 &&
                            subNaturalMultiLineLogged.compareAndSet(false, true)
                        ) {
                            android.util.Log.i(
                                "ComponentRenderer",
                                "sub-natural line-height: multi-line boxes remain " +
                                    "uncompressed (advance stays natural); only glyph-run " +
                                    "placement is compensated by (L-natural)/2"
                            )
                        }
                    }
                }
                // FIX 4 (wave 39, lane A1) — HALF-LEADING BASELINE ROUNDING.
                // COMPOSED WPT CAPTURE ONLY, and deliberately the EXCLUSIVE
                // alternative to FIX 3 above (`!wptComposedActive` there,
                // `wptComposedActive` here) so the two can never both write
                // `dy`: FIX 3 restores the SUB-natural half-leading the
                // platform clamps away, FIX 4 corrects the ±1px the two
                // engines' ascent ROUNDING disagrees by inside a line box
                // that is otherwise the right height.
                //
                // Measured (wave38-final, css-ui/box-sizing-010): the whole
                // Android glyph run — every line, constant offset — sits 1px
                // above the ref while the green box below it lands on the
                // ref's own row, i.e. the block flow and the line-box HEIGHT
                // are already right and only the ink inside is misplaced.
                // 545 of 906 scored Android tests carry that same +1
                // signature; 541 of them render text and only 4 of the 201
                // text-free tests do. See [HalfLeadingBaseline] for the
                // floor(a+0.5) vs ceil(a−0.5) arithmetic and why Inter at the
                // corpus's inherited 16px is exactly the .5 tie that splits.
                //
                // `refLineBoxPx > 0f` is the same "there IS a CSS box" gate
                // composedLineBoxSnap uses — declared `normal` resolves to
                // TextUnit.Unspecified upstream, has no leading to split, and
                // must keep the face's own metrics.
                // (wave 56: a grown-line plan already places every baseline.)
                if (wptComposedActive && refLineBoxPx > 0f && layout.lineCount > 0 &&
                    linePitchPlan.value?.ownsBaseline != true) {
                    // MEASURED platform side (not modelled): where Compose
                    // actually put the first line's alphabetic baseline
                    // relative to that line's box top. Both accessors are
                    // integral px out of StaticLayout, so the delta below is
                    // a whole pixel and the translation never resamples the
                    // glyph raster.
                    // (SystemFaceLine reads it, and the box of a fallback face.)
                    dy = com.styleconverter.runtime.typography.SystemFaceLine.deltaY(
                        layout,
                        // `refLineBoxPx` is already density-converted above;
                        // the font size is converted here (the layer block is
                        // a Density scope). `isSp` guards the same throw the
                        // refLineBoxPx conversion guards against.
                        fontSizePx = if (effectiveFontSize.isSp) effectiveFontSize.toPx() else 0f,
                        lineHeightPx = refLineBoxPx,
                    )
                }
            }
            // `hanging-punctuation: first` (wave 58): the mark stands before the
            // line. One line only: a translation moves every line.
            if (hangingLeadPx > 0f && layout != null) {
                if (layout.lineCount == 1) dx -= hangingLeadPx
                else if (hangingFirstMultiLineLogged.compareAndSet(false, true)) android.util.Log.i(
                    "ComponentRenderer",
                    "hanging-punctuation: first is not drawn for a text of several lines")
            }
            translationX = dx
            translationY = dy
        }

        // css-writing-modes-4 §3: vertical / sideways writing modes rotate
        // the TEXT FLOW inside the box (the box itself keeps its geometry —
        // see WritingModeApplier.applyWritingMode). Chrome lays the line
        // out against the box's HEIGHT and stacks lines along the width:
        // sideways-lr reads bottom-to-top with lines left→right (a -90°
        // glyph-run rotation), vertical-rl / sideways-rl read top-to-bottom
        // with lines right→left (+90°). We reproduce that with a wrapper
        // Layout that measures the Text against SWAPPED constraints and
        // rotates the laid-out run about its center — only the glyphs
        // rotate, not background/borders (PW_Layout_Typography_03 web
        // reference; Android previously drew horizontal text, A-w 0.568).
        val writingModeConfig = try {
            com.styleconverter.runtime.typography.text.TextExtractor
                .extractWritingModeConfig(propertyPairs)
        } catch (e: Exception) {
            null
        }
        if (writingModeConfig != null && writingModeConfig.isVertical) {
            val rotation = when (writingModeConfig.writingMode) {
                // lines stack left→right, glyphs read bottom-to-top.
                com.styleconverter.runtime.typography.text.WritingModeValue.SIDEWAYS_LR -> -90f
                // vertical-rl / sideways-rl / vertical-lr approximate as
                // +90° (top-to-bottom glyph run; the rl/lr difference is
                // the line-stacking side which the single-line placeholder
                // corpus can't distinguish).
                else -> 90f
            }
            // The sideways glyph run itself — unchanged; only its wrapper
            // moved (to VerticalTextFlowLayout.VerticalRotatedTextRun, which
            // is the same swap/coerce/centre-rotate measure policy verbatim).
            val verticalGlyphRun: @Composable () -> Unit = {
                Text(
                    // scriptedText = runAnnotated(the run string) = small
                    // caps + word-spacing spans (identity when
                    // word-spacing is absent/zero) + the wave-34
                    // per-script fallback spans (identity outside WPT
                    // capture and for any Latin-only string). The rule-B
                    // pre-break can never have fired on this branch — the
                    // wrap-width latch is written only by the horizontal
                    // Text below — so this is the frozen string verbatim.
                    text = scriptedText,
                    // paintedTextStyle == styledTextStyle unless the
                    // owned decoration pass is active (built-ins
                    // stripped there — see paintedTextStyle above).
                    style = paintedTextStyle,
                    maxLines = effectiveMaxLines,
                    overflow = effectiveOverflow,
                    softWrap = effectiveSoftWrap,  // wrapConfig.softWrap minus the B-RC7 composed-WPT unbreakable-run gate
                    onTextLayout = { layoutResult.value = it },
                    // decorationModifier no-ops without owned lines;
                    // inside the rotated branch it draws in the
                    // PRE-rotation frame, so the lines ride the
                    // rotated glyph run.
                    // Wave 56 (L16 U4): the same label padding and line-box snap
                    // the horizontal Text below uses. This branch kept a bare
                    // 4 dp when composed WPT capture dropped the other to 0,
                    // so every rotated run sat 4 px in and was 8 px too big.
                    modifier = Modifier.padding(placeholderPad).then(composedLineBoxSnap)
                        .then(emphasisModifier).then(decorationModifier).then(outlineModifier)
                )
            }
            // Wave 35 (lane B5) — css-writing-modes-4 §5.1 `text-orientation`.
            // A run whose glyphs are Vertical_Orientation U (CJK, kana,
            // FULLWIDTH forms) stands UPRIGHT inside the vertical line; the
            // rotated wrapper above cannot draw that, because it spins the
            // glyphs and the line stacking together. VerticalTextFlow decides
            // (pure, twinned with the Swift module of the same name) and
            // VerticalUprightTextFlow typesets it — declining back to the
            // rotated run when the wrap budget is unbounded. Every ASCII run,
            // every `sideways-*` mode and every `text-orientation: sideways`
            // answers ROTATED here, i.e. the frozen tree below, byte for byte.
            val uprightStack = verticalUprightStack(writingModeConfig, displayText)
            if (uprightStack != null) {
                val systemFont = com.styleconverter.runtime.typography.SystemUiLine.font()
                // Wave 56 (L16 U2): an author-upright line is `line-height`
                // wide and advances by the font's em box, both unknown to a
                // horizontally laid-out glyph — see UprightLineMetrics.
                // The line box is in pixels, what the font says in css px.
                val lineScale = snapDensity.density
                val uprightMetrics = (if (!LocalWptCaptureMode.current) null
                else com.styleconverter.runtime.typography.text.UprightLineMetrics.ofMixed(
                    // Wave 57 (L6 U2): glyphs upright by nature advance by 1em. WPT
                    // capture only, like the SwiftUI twin (VerticalUprightGate).
                    writingModeConfig, displayText,
                    emPx = effectiveFontSize.value * lineScale, lineHeightPx = refLineBoxPx,
                ) ?: com.styleconverter.runtime.typography.text.UprightLineMetrics.ofShape(
                    // Wave 59 (L5 U1): a triangle advances by the em box of the line's font.
                    writingModeConfig, displayText, lineHeightPx = refLineBoxPx, emBoxPx = {
                        val systemUi = com.styleconverter.runtime.typography.SystemUiLine
                        if (systemUi.isFirstFamily(properties))
                            systemUi.linePx(effectiveFontSize.value.toDouble(), systemFont).toFloat() * lineScale
                        else com.styleconverter.runtime.spacing.ChUnitMetrics.measure(
                            textStyle.fontFamily, effectiveFontSize.value, inlineAxisUpright = true)?.times(lineScale)
                    },
                )) ?: com.styleconverter.runtime.typography.text.UprightLineMetrics.of(
                    writingModeConfig,
                    emBoxPx = com.styleconverter.runtime.spacing.ChUnitMetrics.measure(
                        textStyle.fontFamily, effectiveFontSize.value, inlineAxisUpright = true)?.times(lineScale),
                    lineHeightPx = refLineBoxPx)
                // With a known advance the glyph paints at its natural height:
                // its horizontal line box says nothing about this line.
                val glyphStyle = if (uprightMetrics.advancePx == null) paintedTextStyle
                    else paintedTextStyle.copy(lineHeight = TextUnit.Unspecified)
                VerticalUprightTextFlow(
                    text = displayText,
                    stack = uprightStack,
                    metrics = uprightMetrics,
                    rotatedRun = { VerticalRotatedTextRun(rotation, run = verticalGlyphRun) },
                    // One upright glyph, styled exactly like the run it came
                    // from. No 4dp padding here (each glyph IS a line box —
                    // padding per glyph would insert 8dp of leading between
                    // every character) and no maxLines/softWrap plumbing (a
                    // single code point cannot wrap).
                    uprightGlyph = { glyph -> Text(text = glyph, style = glyphStyle) },
                )
            } else {
                // Wave 57 (L5 U3): the first line of an `*-rl` run is at the right.
                VerticalRotatedTextRun(
                    rotation,
                    modifier = VerticalRunEdge.modifier(
                        writingModeConfig.writingMode, properties, LocalWptCaptureMode.current),
                    run = verticalGlyphRun)
            }
            return
        }

        val pieceAdvance = com.styleconverter.runtime.typography.inline.LocalLineAdvance.current
        // Wave 58 (L40): backgrounds stand on the baseline, not on the line box.
        val spanFills = com.styleconverter.runtime.typography.inline.SpanFills
        val (unfilledText, fills) = if (!spanFills.applies(wptComposedActive, refLineBoxPx, properties)) spanOverlaidText to emptyList()
            else spanFills.take(spanOverlaidText, effectiveFontSize.value)
        // Wave 61: the tabs that are kept, measured in the faces they are drawn in.
        val tabbedText = if (!keepsTabs || '\t' !in unfilledText.text) unfilledText else {
            val tabDensity = androidx.compose.ui.platform.LocalDensity.current
            val tabLength = tabConfig.pixels?.let { with(tabDensity) { it.dp.toPx() } }
            val eightSpaces = runAnnotated("        ")
            // Each tab measures its line, so only when the text or its style is another.
            androidx.compose.runtime.remember(unfilledText, styledTextStyle, tabLength, tabConfig.effectiveSpaces, eightSpaces, textMeasurer) { com.styleconverter.runtime.typography.inline.TabStops.placed(unfilledText, tabLength, tabConfig.effectiveSpaces,
                spaces = eightSpaces,
                // From the first place to the last, which is to its left in an rtl line: the width of a line comes rounded.
                advance = { line -> textMeasurer.measure(line, styledTextStyle, softWrap = false, maxLines = 1).run {
                    kotlin.math.abs(getHorizontalPosition(line.length, true) - getHorizontalPosition(0, true)) } }) }
        }
        Text(
            // scriptedText = runAnnotated(the run string) = small caps +
            // word-spacing spans (identity when word-spacing is
            // absent/zero — baseline byte-identical) + the wave-34
            // per-script fallback spans (identity outside WPT capture and
            // for any Latin-only string). The run string is `displayText`
            // itself unless the wave-38 rule-B pre-break fired.
            // Wave 45 (lane X2): atomAnnotatedText === scriptedText unless
            // the fold seam passed inlineAtoms (see the mount block above).
            // Wave 47 (lane Z6): spanOverlaidText === atomAnnotatedText
            // unless the fold seam passed inlineSpans (styled-span mount).
            text = tabbedText,
            // Wave 45 (lane X2): the atom rings' InlineTextContent map —
            // material3 Text's own default (empty map) for every other call.
            inlineContent = atomInlineContent ?: emptyMap(),
            // paintedTextStyle == styledTextStyle unless the owned
            // decoration pass is active (built-ins stripped there).
            style = paintedTextStyle,
            maxLines = effectiveMaxLines,
            overflow = effectiveOverflow,
            // wrapConfig.softWrap minus the B-RC7 composed-WPT
            // unbreakable-RUN gate, minus the wave-38 rule-B PRE-BREAK (a
            // pre-broken run carries its own hard breaks and must not get
            // Minikin's emergency character break on top).
            softWrap = ruleBSoftWrap,
            onTextLayout = {
                layoutResult.value = it
                // The caret after the last letter: the width of a line is a whole number for plain text.
                if (it.lineCount == 1 && pieceAdvance != null) it.layoutInput.text.length.let { end ->
                    pieceAdvance.width = kotlin.math.abs(it.getHorizontalPosition(end, true) - it.getHorizontalPosition(0, true))
                    if (pieceAdvance.wantsLetters) pieceAdvance.letters = FloatArray(end) { n -> it.getHorizontalPosition(n + 1, true) } }
                // Wave 38 (lane N8) — latch the rule-B wrap width ONCE from
                // the parent-imposed constraints this text laid out against
                // (see the PreBreakPipeline block above for why one
                // observation suffices and why the latch is what bounds the
                // recomposition to a single extra pass). Composed WPT
                // capture only, and only bounded constraints qualify — an
                // unbounded proposal has no line box to overflow.
                if (wptComposedWrap && wrapWidthState.intValue < 0) {
                    val c = it.layoutInput.constraints
                    if (c.hasBoundedWidth && c.maxWidth > 0) {
                        wrapWidthState.intValue = c.maxWidth
                    }
                }
            },
            // composedLineBoxSnap (no-op outside composed WPT) tightens the box
            // to the CSS line box before emphasis paints over it; the owned
            // decoration pass draws last so its rects sit over the final
            // glyph layout. glyphPlacementCompensation sits BEFORE the
            // emphasis/decoration draw modifiers so its graphicsLayer wraps
            // them — marks and decoration rects translate together with the
            // glyph run, exactly as the whole inline band shifts on web.
            // (The rotated writing-mode branch above deliberately skips the
            // compensation: its glyph run is rotated ±90° and the corpus's
            // vertical fixtures are neither centered nor sub-natural.)
            // Wave 59 (L8 U3): a generated table cell's text is a column, not a rounded-up box.
            modifier = com.styleconverter.runtime.table.ColumnText.modifier(name, unfilledText, paintedTextStyle)
                .then(com.styleconverter.runtime.widgets.SelectArrow.width(propertyPairs, paintedTextStyle))
                .then(unbrokenWidth ?: Modifier)
                .then(com.styleconverter.runtime.typography.wrapping.TextBoxTrim.of(properties, effectiveFontSize.value,
                    paintedTextStyle.lineHeight.takeIf { it.isSp }?.value) ?: Modifier)
                .then(com.styleconverter.runtime.typography.inline.MemberEmphasis.room(memberMarks, rawText.orEmpty(), effectiveFontSize.value,
                    paintedTextStyle.lineHeight.takeIf { it.isSp }?.value, layoutResult))
                .then(textModifier).then(composedLineBoxSnap).then(glyphPlacementCompensation)
                // Outside the re-pitch: a box may reach over its line.
                .then(com.styleconverter.runtime.typography.inline.MemberBoxPaint.behind(
                    memberBoxes, rawText.orEmpty(), effectiveFontSize.value, effectiveColor, layoutResult, linePitchPlan))
                // Wave 46 (lane Y5): the per-line re-pitch sits between the
                // whole-run graphicsLayer and the per-line painters (see
                // linePitchRepitch's banner for why exactly here).
                .then(linePitchRepitch).then(spanFills.behind(fills, layoutResult)
                    .then(if (pieceAdvance == null || !unfilledText.text.endsWith('\u00A0')) Modifier else spanFills.lastPixel(unfilledText, fills, layoutResult)))
                .then(emphasisModifier).then(decorationModifier)
                .then(fragments?.behind(layoutResult) ?: Modifier).then(outlineModifier)
        )
    }

    /**
     * The visible string for a placeholder / real-text node, BEFORE
     * tab-size processing (pure + internal for the JVM pinning suite).
     *
     * css-text-3 §2.1: text-transform is a RENDER-time transformation of
     * the element's text — the converter never applies it, and the old
     * rawText branch here skipped the transform behind a FALSE comment
     * claiming the extractor pre-transformed `_text`. Result:
     * `text-transform: uppercase` on a real `_text` node rendered
     * verbatim lowercase on Android while web uppercased it. Both paths
     * now run the same transform machinery; `full-width` remains a
     * deliberate no-op inside extractTextTransform (documented there:
     * Chromium, the reference, leaves the Latin corpus unchanged).
     */
    internal fun placeholderDisplayText(
        name: String,
        rawText: String?,
        properties: List<IRProperty>
    ): String {
        val transform = TextStyleApplier.extractTextTransform(properties)
        val source = if (!rawText.isNullOrEmpty()) {
            // Real `_text` renders verbatim (no underscore stripping —
            // underscores in source text are content, not separators).
            rawText
        } else {
            // Synthesized placeholder label: component name with the
            // fixture-naming underscores turned back into spaces.
            name.replace("_", " ")
        }
        return TextStyleApplier.applyTextTransform(source, transform)
    }

    /**
     * The placeholder Text's line cap (pure + internal for the JVM pinning
     * suite). css-overflow-4 §5: `line-clamp` / `max-lines` cap the number
     * of LINE BOXES the block generates. Nothing else may cap it — CSS has
     * no implicit clamp — and in particular the white-space mode may not:
     * `pre`'s preserved newlines produce line boxes just like soft wraps do,
     * so a `white-space: pre` run is precisely the case where the cap has
     * the most work to do. Wave 39 (lane A3) removed the old
     * `softWrap == false → Int.MAX_VALUE` override that deleted the cap for
     * `pre` / `nowrap`; see the call site's banner for the measurement.
     *
     * Int.MAX_VALUE = uncapped = the answer for every component that carries
     * neither property, which is all of them outside css-overflow.
     */
    internal fun placeholderMaxLines(properties: List<IRProperty>): Int =
        // Wave 58 (L25 U9): `max-lines` counts the lines of the box's own block
        // formatting context (css-overflow-4), and each column is one of its own.
        TextStyleApplier.extractMaxLines(
            if (com.styleconverter.runtime.columns.MulticolDiscardEllipsis.isMulticol(properties))
                properties.filterNot { it.type == "MaxLines" } else properties
        ) ?: Int.MAX_VALUE

    /**
     * The placeholder Text's overflow policy (pure + internal for the JVM
     * pinning suite). Compose Text defaults to Clip, but CSS's initial
     * `overflow: visible` (CSS 2.1 §11.1.1) means overflowing glyphs PAINT
     * outside the box on the web reference — both past the right edge for
     * nowrap lines and past the bottom edge for wrapping text inside a
     * height-bound box (Transforms_BoxModel: 6px content box, web paints
     * the label over the padding band, Clip erased it entirely). Visible
     * unless the fixture declares clipping intent: an explicit
     * text-overflow (ellipsis fixtures) or a line-clamp limit.
     */
    internal fun placeholderOverflow(
        properties: List<IRProperty>,
        effectiveMaxLines: Int,
        declared: TextOverflow,
        // Wave 39 (lane A3) — true when this run's lines lay out at their
        // INTRINSIC width rather than the box's, i.e. `white-space: pre |
        // nowrap` / `text-wrap: nowrap` (softWrap off). Such a run is
        // SUPPOSED to paint past the border box, and the reference does
        // exactly that: css-overflow/line-clamp/block-ellipsis-013's
        // preserved first line runs off the 63.1ch box to the canvas edge in
        // Chromium, in the web runtime and on iOS alike.
        //
        // It exists because the clamp branch above now reaches this function
        // with a real cap for those runs (it used to be forced to
        // Int.MAX_VALUE), and a bare `line-clamp` must NOT start clipping
        // them: css-overflow-4 §5 expands `line-clamp: <n>` to `max-lines` +
        // `block-ellipsis` + `continue` and sets no `overflow` at all — the
        // `overflow: hidden` requirement belonged to the legacy
        // `-webkit-line-clamp` idiom, not to this property.
        //
        // Defaults false, so every call that existed before this parameter
        // answers byte-identically.
        unclippedLineWidths: Boolean = false
    ): TextOverflow {
        // Retrospective R3 (A5#4) — css-overflow-4 §4.2 `block-ellipsis:
        // no-ellipsis` / the empty string riding on `line-clamp` (the wire's
        // `ellipsis` component; TextStyleApplier.extractLineClampMarkerSuppressed,
        // the twin of Swift's LineClampCap.markerSuppressed and web's
        // suppressesMarker). Compose Text has ONE overflow knob and Ellipsis on
        // a clamped run paints the "…" the author forbade, so a marker-less
        // clamp must Clip — even over an explicit `text-overflow: ellipsis`,
        // which governs INLINE-axis overflow (css-overflow-3 §6.1) and has no
        // marker to paint on a wrapped, block-clamped run. `pre`/`nowrap` runs
        // keep their Visible below (no marker there either, and Ellipsis would
        // trip the finalMaxLines landmine documented at the call site).
        if (effectiveMaxLines != Int.MAX_VALUE && !unclippedLineWidths &&
            TextStyleApplier.extractLineClampMarkerSuppressed(properties)
        ) return TextOverflow.Clip
        // An explicit `text-overflow` is an author decision and always wins,
        // in either direction.
        if (properties.any { it.type == "TextOverflow" }) return declared
        if (effectiveMaxLines != Int.MAX_VALUE) {
            // Intrinsic-width lines (`pre`/`nowrap`, a rule-B pre-broken or
            // B-RC7 unbreakable run — softWrap off): Visible, wave 39's rule
            // and the landmine guard (Ellipsis here collapses finalMaxLines).
            if (unclippedLineWidths) return TextOverflow.Visible
            // Wave 52 (lane L9, F3) — css-overflow-4 §5.1: `line-clamp: <n>`
            // expands to `block-ellipsis: auto`, and §4.2 makes `auto` the
            // UA ellipsis — a bare clamp on a soft-wrapped run MUST paint the
            // "…". `declared` here is Compose's Clip default (no
            // `text-overflow` on the wire — the arm above returned for one),
            // which is why NO Compose clamp in the corpus ever painted a
            // marker (block-ellipsis-001 android P 0.9836 = `…room uncha`
            // clipped; -032 android f 0.9397: fold landed, no "…" in any
            // box) while the config-driven path (LineClampApplier
            // .getTextOverflow) has said Ellipsis all along. Safe on THIS
            // path only because the run soft-wraps: finalMaxLines keeps the
            // cap and finalMaxWidth stays bounded (the wave-39 banner's
            // table). The `max-lines` longhand alone keeps `declared`:
            // its block-ellipsis is the initial `none` (DrawnLineClamp.cap —
            // the ONE reader PreBreakPipeline consults too, so F3 and F4 can
            // never disagree about which clamp draws a marker).
            return if (com.styleconverter.runtime.typography.wrapping.DrawnLineClamp.cap(properties) != null) TextOverflow.Ellipsis else declared
        }
        return TextOverflow.Visible
    }

    /**
     * Wave 57 — does [box] emit its own text inside the Box of its positioned
     * children (PositionedBoxText)? The whole gate, so that a test can ask it.
     *
     * RELATIVE always takes that Box branch, so the text is never lost. Block
     * flow only (a table cell included): in a flex, grid or multicol box the
     * text is an item of its own, which the outer layout places.
     */
    internal fun textStandsInPositionedBox(display: DisplayType?, box: IRComponent): Boolean =
        display == DisplayType.BLOCK &&
            // The Box branch's own reader, so the two cannot disagree.
            holdsPlacedBoxes(box) &&
            com.styleconverter.runtime.layout.position.PositionedBoxText.sharesOrigin(box.children)

    /**
     * Wave 63: relative, or sticky with an out-of-flow child that AbsoluteLayer could not take (`aspect-ratio`, `width: max-content`).
     * In the plain flow that child stood below the text and counted `top: 100%` from there. Several children in the flow are
     * better off there: beside words or a list this branch lays them on one spot (PositionedBoxStack).
     */
    internal fun holdsPlacedBoxes(box: IRComponent): Boolean = when (extractPositionType(box.properties)) {
        PositionType.RELATIVE -> true
        PositionType.STICKY -> com.styleconverter.runtime.layout.position.PositionedBoxStack.let { stack ->
            box.children.orEmpty().any { isOutOfFlowChild(it.properties) } && (box.children.orEmpty().none(stack::isInFlow) ||
                stack.mode(box, clearanceCovers = false) != com.styleconverter.runtime.layout.position.PositionedBoxStack.Mode.OVERLAY)
        }
        else -> false
    }

    /**
     * Extract display configuration from properties. Internal, not private: a
     * test reads what a corpus box resolves to.
     */
    internal fun extractDisplayConfig(properties: List<IRProperty>, composed: Boolean = false): DisplayConfig {
        var displayType = DisplayType.BLOCK
        var flexDirection = FlexDirection.ROW
        var justifyContent = JustifyContent.FLEX_START
        var alignItems = AlignItems.STRETCH
        var flexWrap = FlexWrap.NOWRAP
        var rowGap = 0.dp
        var columnGap = 0.dp
        var alignContent = AlignContent.STRETCH

        properties.forEach { prop ->
            when (prop.type) {
                "Display" -> {
                    val keyword = ValueExtractors.extractKeyword(prop.data)?.uppercase()
                    displayType = when (keyword) {
                        "FLEX" -> DisplayType.FLEX_ROW // Default flex is row
                        "INLINE_FLEX", "INLINE-FLEX" -> DisplayType.FLEX_ROW
                        "GRID" -> DisplayType.GRID
                        // Wave 60, round 7: a grid inside (css-display-3 §2.4); the older pictures have a block here.
                        "INLINE_GRID", "INLINE-GRID" -> if (composed) DisplayType.GRID else DisplayType.BLOCK
                        // Wave 32 (lane P) — css-tables-3 §2.1: a table-CELL
                        // (and a table-CAPTION) "establishes a block
                        // container box for its contents"; it does NOT
                        // re-enter table layout. Sending them to
                        // DisplayType.TABLE made a cell re-run the row/cell
                        // synthesizer over its OWN content, turning every
                        // child-less child into a PlaceholderContent text run
                        // — no background, no box. MEASURED on
                        // CSS2/abspos/static-inside-table-cell, whose
                        // `display:table-cell` div holds a green abspos and a
                        // red decoy: Android painted NEITHER (capture carries
                        // only the header glyphs) while iOS painted the green
                        // 100×100 at the reference's [16,88..115,187].
                        // BLOCK routes them through RenderContent, which is
                        // where the positioned-container branch (CSS 2.2
                        // §10.1 padding-box anchor), the mixed-content text
                        // run, and every ordinary paint applier live.
                        // The cell's table CHROME is unaffected: the
                        // synthesizer still wraps each cell in
                        // TableApplier.TableCell before calling
                        // RenderComponent on it.
                        "TABLE", "TABLE_ROW", "TABLE-ROW" -> DisplayType.TABLE
                        "TABLE_CELL", "TABLE-CELL",
                        "TABLE_CAPTION", "TABLE-CAPTION" -> DisplayType.BLOCK
                        "INLINE", "INLINE_BLOCK", "INLINE-BLOCK" -> DisplayType.INLINE
                        "NONE" -> DisplayType.NONE
                        else -> DisplayType.BLOCK
                    }
                }
                "FlexDirection" -> {
                    val keyword = ValueExtractors.extractKeyword(prop.data)?.uppercase()
                    // AXIS fold only: *_REVERSE picks the same Row/Column
                    // composable as its forward twin (the main-axis
                    // ORIENTATION is what the container choice needs). The
                    // reversal itself is NOT modelled for in-flow item
                    // order (documented gap), but the wave-19 abspos
                    // static-position resolver (AbsposStaticPosition) reads
                    // the RAW wire keyword directly in the flex loops, so
                    // out-of-flow children DO honor *_REVERSE + writing
                    // modes — this fold no longer erases reversal for them.
                    flexDirection = when (keyword) {
                        "COLUMN", "COLUMN_REVERSE", "COLUMN-REVERSE" -> FlexDirection.COLUMN
                        else -> FlexDirection.ROW
                    }
                    // Update display type based on flex direction
                    if (displayType == DisplayType.FLEX_ROW && flexDirection == FlexDirection.COLUMN) {
                        displayType = DisplayType.FLEX_COLUMN
                    }
                }
                "JustifyContent" -> {
                    val keyword = ValueExtractors.extractKeyword(prop.data)?.uppercase()
                    justifyContent = when (keyword) {
                        "CENTER" -> JustifyContent.CENTER
                        // css-align-3 §5.2: physical `right` ≡ `end` in the
                        // LTR-normalized engine (matches FlexboxExtractor).
                        "FLEX_END", "FLEX-END", "END", "RIGHT" -> JustifyContent.FLEX_END
                        "SPACE_BETWEEN", "SPACE-BETWEEN" -> JustifyContent.SPACE_BETWEEN
                        "SPACE_AROUND", "SPACE-AROUND" -> JustifyContent.SPACE_AROUND
                        "SPACE_EVENLY", "SPACE-EVENLY" -> JustifyContent.SPACE_EVENLY
                        else -> JustifyContent.FLEX_START
                    }
                }
                "AlignItems" -> {
                    val keyword = ValueExtractors.extractKeyword(prop.data)?.uppercase()
                    // Wave 52 (lane L7): the ONE fold, now with the
                    // css-align-3 §6.1 self-start/self-end arms (they fell
                    // to STRETCH → the align-items-self-end abspos mark at
                    // START, −50 px android); pure + JVM-pinned in
                    // GridAbsposPartitionTest.
                    alignItems = com.styleconverter.runtime.layout.grid.GridRenderer
                        .foldAlignItems(keyword)
                }
                "AlignContent" -> {
                    val keyword = ValueExtractors.extractKeyword(prop.data)?.uppercase()
                    alignContent = when (keyword) {
                        "CENTER" -> AlignContent.CENTER
                        "FLEX_START", "FLEX-START", "START" -> AlignContent.FLEX_START
                        "FLEX_END", "FLEX-END", "END" -> AlignContent.FLEX_END
                        "SPACE_BETWEEN", "SPACE-BETWEEN" -> AlignContent.SPACE_BETWEEN
                        "SPACE_AROUND", "SPACE-AROUND" -> AlignContent.SPACE_AROUND
                        "SPACE_EVENLY", "SPACE-EVENLY" -> AlignContent.SPACE_EVENLY
                        else -> AlignContent.STRETCH
                    }
                }
                "FlexWrap" -> {
                    val keyword = ValueExtractors.extractKeyword(prop.data)?.uppercase()
                    flexWrap = when (keyword) {
                        "WRAP" -> FlexWrap.WRAP
                        "WRAP_REVERSE", "WRAP-REVERSE" -> FlexWrap.WRAP_REVERSE
                        else -> FlexWrap.NOWRAP
                    }
                }
                "Gap" -> {
                    ValueExtractors.extractDp(prop.data)?.let {
                        rowGap = it
                        columnGap = it
                    }
                }
                "RowGap" -> {
                    ValueExtractors.extractDp(prop.data)?.let { rowGap = it }
                }
                "ColumnGap" -> {
                    ValueExtractors.extractDp(prop.data)?.let { columnGap = it }
                }
            }
        }

        // ── Wave-35 lane B3: order-independent multicol promotion ─────────
        // css-multicol-1 §2: `column-count`/`column-width` turn a BLOCK
        // container into a multi-column one — the two declarations are not
        // in competition, `display: block` is the multicol container's OWN
        // display. The loop above, however, was order-sensitive: its
        // ColumnCount arm only promoted `if (displayType == BLOCK)`, and a
        // LATER `Display: BLOCK` arm then wrote BLOCK straight back over
        // the promotion (the arm is gone since wave 58). The extractor's wire order is the emitter's, not
        // the author's, so whether a container reached the multicol layout
        // at all depended on which key post-load-extract happened to write
        // first. Measured over the whole frozen wave34-final gate: exactly
        // TWO components carry ColumnCount BEFORE their Display and are
        // block-ish after it — css-multicol ancestor-toggle-spanner-001 and
        // -002, both of which render their `columns: 2` box as a plain
        // block today (-001 captures pure RED where every other platform is
        // GREEN). Re-asserting the promotion here makes the decision depend
        // on the DECLARATIONS rather than their order, and touches nothing
        // else in the corpus.
        if (displayType == DisplayType.BLOCK && MultiColumnExtractor.makesColumns(properties)) {
            displayType = DisplayType.MULTI_COLUMN
        }

        return DisplayConfig(
            type = displayType,
            flexDirection = flexDirection,
            justifyContent = justifyContent,
            alignItems = alignItems,
            alignContent = alignContent,
            flexWrap = flexWrap,
            rowGap = rowGap,
            columnGap = columnGap
        )
    }

    // ==================== CONFIG TYPES ====================

    data class DisplayConfig(
        val type: DisplayType,
        val flexDirection: FlexDirection,
        val justifyContent: JustifyContent,
        val alignItems: AlignItems,
        val alignContent: AlignContent = AlignContent.STRETCH,
        val flexWrap: FlexWrap,
        val rowGap: androidx.compose.ui.unit.Dp = 0.dp,
        val columnGap: androidx.compose.ui.unit.Dp = 0.dp
    ) {
        // Legacy support - get single gap value
        val gap: androidx.compose.ui.unit.Dp get() = maxOf(rowGap, columnGap)
    }

    enum class DisplayType {
        BLOCK, INLINE, FLEX_ROW, FLEX_COLUMN, GRID, TABLE, MULTI_COLUMN, NONE
    }

    enum class FlexDirection {
        ROW, COLUMN
    }

    enum class JustifyContent {
        FLEX_START, FLEX_END, CENTER, SPACE_BETWEEN, SPACE_AROUND, SPACE_EVENLY
    }

    enum class AlignItems {
        STRETCH, FLEX_START, FLEX_END, CENTER, BASELINE
    }

    enum class AlignContent {
        STRETCH, FLEX_START, FLEX_END, CENTER, SPACE_BETWEEN, SPACE_AROUND, SPACE_EVENLY
    }

    enum class FlexWrap {
        NOWRAP, WRAP, WRAP_REVERSE
    }

    // ==================== ARRANGEMENT/ALIGNMENT CONVERTERS ====================

    /**
     * Convert DisplayConfig to horizontal arrangement with gap support.
     */
    private fun DisplayConfig.toRowArrangement(): Arrangement.Horizontal {
        val spacing = columnGap
        return when (justifyContent) {
            JustifyContent.FLEX_START -> if (spacing > 0.dp) Arrangement.spacedBy(spacing, Alignment.Start) else Arrangement.Start
            JustifyContent.FLEX_END -> if (spacing > 0.dp) Arrangement.spacedBy(spacing, Alignment.End) else Arrangement.End
            JustifyContent.CENTER -> if (spacing > 0.dp) Arrangement.spacedBy(spacing, Alignment.CenterHorizontally) else Arrangement.Center
            JustifyContent.SPACE_BETWEEN -> Arrangement.SpaceBetween
            JustifyContent.SPACE_AROUND -> Arrangement.SpaceAround
            JustifyContent.SPACE_EVENLY -> Arrangement.SpaceEvenly
        }
    }

    /**
     * Convert DisplayConfig to vertical arrangement with gap support.
     */
    private fun DisplayConfig.toColumnArrangement(): Arrangement.Vertical {
        val spacing = rowGap
        return when (justifyContent) {
            JustifyContent.FLEX_START -> if (spacing > 0.dp) Arrangement.spacedBy(spacing, Alignment.Top) else Arrangement.Top
            JustifyContent.FLEX_END -> if (spacing > 0.dp) Arrangement.spacedBy(spacing, Alignment.Bottom) else Arrangement.Bottom
            JustifyContent.CENTER -> if (spacing > 0.dp) Arrangement.spacedBy(spacing, Alignment.CenterVertically) else Arrangement.Center
            JustifyContent.SPACE_BETWEEN -> Arrangement.SpaceBetween
            JustifyContent.SPACE_AROUND -> Arrangement.SpaceAround
            JustifyContent.SPACE_EVENLY -> Arrangement.SpaceEvenly
        }
    }

    private fun AlignItems.toRowAlignment(): Alignment.Vertical = when (this) {
        AlignItems.FLEX_START -> Alignment.Top
        AlignItems.FLEX_END -> Alignment.Bottom
        AlignItems.CENTER -> Alignment.CenterVertically
        AlignItems.BASELINE -> Alignment.CenterVertically // Baseline not directly supported
        AlignItems.STRETCH -> Alignment.CenterVertically
    }

    private fun AlignItems.toColumnAlignment(): Alignment.Horizontal = when (this) {
        AlignItems.FLEX_START -> Alignment.Start
        AlignItems.FLEX_END -> Alignment.End
        AlignItems.CENTER -> Alignment.CenterHorizontally
        AlignItems.BASELINE -> Alignment.Start
        AlignItems.STRETCH -> Alignment.CenterHorizontally
    }

    // `AlignItems.toBoxAlignment()` used to live here, mapping `align-items`
    // onto the block-flow fallback Box's contentAlignment (FLEX_END →
    // BottomEnd, CENTER → Center; STRETCH had already been corrected from
    // TopCenter to TopStart because Card_Complete / Input_Field / Tag_Chip
    // rendered their text mid-card). Wave 51 (BACKLOG 9(g)) deleted it: on a
    // non-flex, non-grid container `align-items` has no layout effect in
    // CSS, so the Box is TopStart unconditionally — see the call site.
}

/**
 * Placeholder break-word shim (wave 5). The web harness's placeholder
 * <span> declares `word-break: break-word`, which makes the span's
 * MIN-CONTENT contribution a single grapheme instead of the widest word
 * (css-text-3 §5.4: break-word allows breaks anywhere for intrinsic-size
 * purposes' worst case). Compose Text reports its longest word as the min
 * intrinsic, so `width: min-content` boxes measured word-wide on Android
 * while the web reference collapsed to a one-character column
 * (PW_Sizing_Spacing_02: 100px vs 49px, A-w 0.868).
 *
 * The shim caps ONLY the reported minIntrinsicWidth at ~1em of the
 * placeholder's font size; measurement itself (and the other three
 * intrinsics) pass through untouched, so plain bounded layouts see no
 * difference. When the capped intrinsic then feeds a narrow measure
 * constraint, Compose Text already breaks words mid-grapheme — the same
 * fallback rendering break-word produces.
 */
private class BreakWordMinIntrinsicModifier(
    private val fontSizeSp: Float
) : androidx.compose.ui.layout.LayoutModifier {
    override fun androidx.compose.ui.layout.MeasureScope.measure(
        measurable: androidx.compose.ui.layout.Measurable,
        constraints: androidx.compose.ui.unit.Constraints
    ): androidx.compose.ui.layout.MeasureResult {
        // Pass-through measurement — the shim only affects intrinsics.
        val placeable = measurable.measure(constraints)
        return layout(placeable.width, placeable.height) {
            placeable.placeRelative(0, 0)
        }
    }

    override fun androidx.compose.ui.layout.IntrinsicMeasureScope.minIntrinsicWidth(
        measurable: androidx.compose.ui.layout.IntrinsicMeasurable,
        height: Int
    ): Int {
        // One em ≈ the widest single grapheme ("W" at Inter 16 ≈ 15-16px) —
        // the break-word min-content floor. Never RAISE the child's own
        // min intrinsic (short labels stay exact).
        val oneChar = with(this) { fontSizeSp.sp.roundToPx() }
        // RAW forward, deliberately NOT routed through IntrinsicChannel
        // (campaign audit 2026-08-10): the NoIntrinsicsMeasurePolicy throw is
        // unreachable below this modifier. The shim wraps ONLY the
        // placeholder-Text chain (textModifier → composed line-box snap →
        // glyph compensation → emphasis → decoration → Text; the single
        // consumer is the label Text call), every link of which is a plain
        // layout/draw modifier ending at Compose Text's own measure policy —
        // which always answers intrinsics; no SubcomposeLayout can appear
        // under it. And this override only RUNS inside somebody's intrinsic
        // query, which in this runtime is always issued through
        // IntrinsicChannel.probe — a refusal below (were one ever possible)
        // would surface at that guarded caller, not escape from here.
        return minOf(measurable.minIntrinsicWidth(height), oneChar)
    }
}
