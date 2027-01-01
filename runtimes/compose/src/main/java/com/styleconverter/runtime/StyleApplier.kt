package com.styleconverter.runtime

import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.absolutePadding
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.borders.BordersFacade
import com.styleconverter.runtime.borders.sides.AllBordersConfig
import com.styleconverter.runtime.borders.radius.BorderRadiusConfig
import com.styleconverter.runtime.animations.AnimationConfig
import com.styleconverter.runtime.animations.AnimationExtractor
import com.styleconverter.runtime.animations.TransitionConfig
import com.styleconverter.runtime.color.ColorApplier
import com.styleconverter.runtime.color.ColorConfig
import com.styleconverter.runtime.color.ColorExtractor
import com.styleconverter.runtime.columns.MultiColumnConfig
import com.styleconverter.runtime.columns.MultiColumnExtractor
import com.styleconverter.runtime.content.ContentExtractor
import com.styleconverter.runtime.content.CounterConfig
import com.styleconverter.runtime.content.QuotesConfig
import com.styleconverter.runtime.effects.EffectsFacade
import com.styleconverter.runtime.interactions.forms.FormStylingConfig
import com.styleconverter.runtime.interactions.forms.FormStylingExtractor
import com.styleconverter.runtime.images.ObjectFitConfig
import com.styleconverter.runtime.images.ObjectFitExtractor
import com.styleconverter.runtime.performance.BoxModelConfig
import com.styleconverter.runtime.performance.PerformanceConfig
import com.styleconverter.runtime.performance.PerformanceExtractor
import com.styleconverter.runtime.typography.text.TextExtractor
import com.styleconverter.runtime.typography.text.TextWrapConfig
import com.styleconverter.runtime.typography.text.WritingModeApplier
import com.styleconverter.runtime.typography.text.WritingModeConfig
import com.styleconverter.runtime.interactions.InteractionApplier
import com.styleconverter.runtime.interactions.InteractionConfig
import com.styleconverter.runtime.interactions.InteractionExtractor
import com.styleconverter.runtime.layout.LayoutFacade
import com.styleconverter.runtime.lists.ListStyleConfig
import com.styleconverter.runtime.lists.ListStyleExtractor
import com.styleconverter.runtime.scrolling.OverflowApplier
import com.styleconverter.runtime.scrolling.OverflowConfig
import com.styleconverter.runtime.scrolling.OverflowExtractor
import com.styleconverter.runtime.scrolling.ScrollApplier
import com.styleconverter.runtime.scrolling.ScrollConfig
import com.styleconverter.runtime.scrolling.ScrollExtractor
import com.styleconverter.runtime.table.TableConfig
import com.styleconverter.runtime.table.TableExtractor
import com.styleconverter.runtime.transforms.TransformApplier
import com.styleconverter.runtime.transforms.TransformConfig
import com.styleconverter.runtime.transforms.TransformExtractor
import com.styleconverter.runtime.typography.TypographyConfig
import com.styleconverter.runtime.typography.TypographyExtractor
import com.styleconverter.runtime.effects.mask.MaskConfig
import com.styleconverter.runtime.effects.mask.MaskExtractor
import com.styleconverter.runtime.borders.image.BorderImageConfig
import com.styleconverter.runtime.borders.image.BorderImageExtractor
import com.styleconverter.runtime.svg.SvgConfig
import com.styleconverter.runtime.svg.SvgExtractor
import com.styleconverter.runtime.container.ContainerQueryConfig
import com.styleconverter.runtime.container.ContainerQueryExtractor
import com.styleconverter.runtime.color.AccentConfig
import com.styleconverter.runtime.color.AccentExtractor
import com.styleconverter.runtime.layout.FloatConfig
import com.styleconverter.runtime.layout.FloatExtractor
import com.styleconverter.runtime.print.PrintConfig
import com.styleconverter.runtime.print.PrintExtractor
import com.styleconverter.runtime.typography.advanced.BaselineConfig
import com.styleconverter.runtime.typography.advanced.BaselineExtractor
import com.styleconverter.runtime.rendering.RenderingConfig
import com.styleconverter.runtime.rendering.RenderingExtractor
import com.styleconverter.runtime.shapes.ShapeConfig
import com.styleconverter.runtime.shapes.ShapeExtractor
import com.styleconverter.runtime.typography.ruby.RubyConfig
import com.styleconverter.runtime.typography.ruby.RubyExtractor
import com.styleconverter.runtime.layout.advanced.OffsetPathConfig
import com.styleconverter.runtime.layout.advanced.OffsetPathExtractor
import com.styleconverter.runtime.rendering.ZoomApplier
import com.styleconverter.runtime.rendering.ZoomConfig
import com.styleconverter.runtime.rendering.ZoomExtractor
import com.styleconverter.runtime.transforms.Transform3DConfig
import com.styleconverter.runtime.transforms.Transform3DExtractor
import com.styleconverter.runtime.interactions.SpatialNavigationConfig
import com.styleconverter.runtime.interactions.SpatialNavigationExtractor
import com.styleconverter.runtime.typography.TextFormattingConfig
import com.styleconverter.runtime.typography.TextFormattingExtractor
import com.styleconverter.runtime.speech.SpeechConfig
import com.styleconverter.runtime.speech.SpeechExtractor
import com.styleconverter.runtime.regions.RegionFlowConfig
import com.styleconverter.runtime.regions.RegionFlowExtractor
import com.styleconverter.runtime.math.MathTypographyConfig
import com.styleconverter.runtime.math.MathTypographyExtractor
import com.styleconverter.runtime.scrolling.ScrollTimelineConfig
import com.styleconverter.runtime.scrolling.ScrollTimelineExtractor
import com.styleconverter.runtime.spacing.MarginTrimConfig
import com.styleconverter.runtime.spacing.MarginTrimExtractor
import com.styleconverter.runtime.background.BackgroundBoxConfig
import com.styleconverter.runtime.background.BackgroundBoxExtractor
import com.styleconverter.runtime.performance.IsolationApplier
import com.styleconverter.runtime.performance.IsolationConfig
import com.styleconverter.runtime.performance.IsolationExtractor
import com.styleconverter.runtime.typography.TextEmphasisConfig
import com.styleconverter.runtime.typography.FontVariantConfig
import com.styleconverter.runtime.typography.FontSynthesisConfig
import kotlinx.serialization.json.JsonElement

/**
 * Main facade for applying all CSS properties to Compose Modifiers.
 *
 * This is the entry point for the modular style system architecture.
 * It orchestrates all category-specific facades (layout, colors, borders, effects, transforms).
 *
 * ## Architecture
 *
 * ```
 * StyleApplier (this file)
 *     |
 *     +-- LayoutFacade (sizing, spacing, position, flex, grid)
 *     |       +-- SizingExtractor/Applier
 *     |       +-- SpacingExtractor/Applier
 *     |       +-- PositionExtractor/Applier
 *     |       +-- FlexExtractor
 *     |       +-- GridExtractor
 *     |
 *     +-- ColorExtractor/Applier (background, opacity, gradients)
 *     |
 *     +-- BordersFacade (sides, radius, outline)
 *     |       +-- BorderSideExtractor/Applier
 *     |       +-- BorderRadiusExtractor/Applier
 *     |       +-- OutlineExtractor/Applier
 *     |
 *     +-- EffectsFacade (filters, backdrop, shadows, clip-path)
 *     |       +-- FilterExtractor/Applier
 *     |       +-- ShadowExtractor/Applier
 *     |       +-- ClipPathExtractor/Applier
 *     |
 *     +-- TransformExtractor/Applier (rotate, scale, translate)
 *     |
 *     +-- TypographyExtractor/Applier (font, text styling)
 *     |
 *     +-- OverflowExtractor/Applier (overflow behavior)
 *     |
 *     +-- ListStyleExtractor/Applier (list markers)
 * ```
 *
 * ## Usage
 *
 * ```kotlin
 * // Simple usage with IRProperty list
 * val modifier = StyleApplier.applyProperties(component.properties)
 *
 * // For more control, extract config first
 * val pairs = properties.map { it.type to it.data }
 * val config = StyleApplier.extractConfig(pairs)
 * val modifier = StyleApplier.applyConfig(Modifier, config)
 * ```
 *
 * ## Order of Application
 *
 * Modifiers are applied in a specific order that matches CSS cascading behavior:
 * 1. **Layout** (sizing, spacing, position) - Sets dimensions and spacing
 * 2. **Borders** (sides and radius) - Draws borders and clips corners
 * 3. **Colors** (background, opacity, gradients) - Fills backgrounds
 * 4. **Effects** (filters, shadows, clip-path) - Applies visual effects
 * 5. **Transforms** (rotate, scale, translate) - Visual transformations
 * 6. **Overflow** (scroll, clip) - Overflow behavior
 *
 * Note: Typography and Lists are extracted but not applied to modifiers -
 * they are used by text rendering components.
 *
 * This order ensures proper visual layering and that transforms don't affect
 * the layout of other elements.
 */
object StyleApplier {

    /**
     * Complete style configuration extracted from IR properties.
     *
     * This aggregates all category-specific configurations into a single
     * data class for easy passing and manipulation.
     */
    data class StyleConfig(
        val layout: LayoutFacade.LayoutConfig = LayoutFacade.LayoutConfig(),
        val colors: ColorConfig = ColorConfig(),
        val borders: BordersFacade.BordersConfig = BordersFacade.BordersConfig(
            sides = AllBordersConfig(),
            radius = BorderRadiusConfig()
        ),
        val effects: EffectsFacade.EffectsConfig = EffectsFacade.EffectsConfig(),
        val transforms: TransformConfig = TransformConfig(),
        val typography: TypographyConfig = TypographyConfig(),
        val overflow: OverflowConfig = OverflowConfig(),
        val lists: ListStyleConfig = ListStyleConfig(),
        val interactions: InteractionConfig = InteractionConfig(),
        val scroll: ScrollConfig = ScrollConfig(),
        val animations: AnimationConfig = AnimationConfig(),
        val transitions: TransitionConfig = TransitionConfig(),
        val tables: TableConfig = TableConfig(),
        val columns: MultiColumnConfig = MultiColumnConfig(),
        val forms: FormStylingConfig = FormStylingConfig(),
        // New configs
        val objectFit: ObjectFitConfig = ObjectFitConfig(),
        val boxModel: BoxModelConfig = BoxModelConfig(),
        val performance: PerformanceConfig = PerformanceConfig(),
        val counters: CounterConfig = CounterConfig(),
        val quotes: QuotesConfig = QuotesConfig(),
        val writingMode: WritingModeConfig = WritingModeConfig(),
        val textWrap: TextWrapConfig = TextWrapConfig(),
        // Additional configs
        val mask: MaskConfig = MaskConfig(),
        /** The declarations of a box with a mask, for MaskLayers; empty for any other box. */
        val maskProperties: List<Pair<String, JsonElement?>> = emptyList(),
        val borderImage: BorderImageConfig = BorderImageConfig(),
        val svg: SvgConfig = SvgConfig(),
        // Phase 2 configs
        val containerQuery: ContainerQueryConfig = ContainerQueryConfig(),
        val accent: AccentConfig = AccentConfig(),
        val float: FloatConfig = FloatConfig(),
        val print: PrintConfig = PrintConfig(),
        val baseline: BaselineConfig = BaselineConfig(),
        val rendering: RenderingConfig = RenderingConfig(),
        val shape: ShapeConfig = ShapeConfig(),
        val ruby: RubyConfig = RubyConfig(),
        val offsetPath: OffsetPathConfig = OffsetPathConfig(),
        // Phase 3 configs
        val zoom: ZoomConfig = ZoomConfig(),
        val transform3D: Transform3DConfig = Transform3DConfig(),
        val spatialNavigation: SpatialNavigationConfig = SpatialNavigationConfig(),
        val textFormatting: TextFormattingConfig = TextFormattingConfig(),
        val speech: SpeechConfig = SpeechConfig(),
        val regionFlow: RegionFlowConfig = RegionFlowConfig(),
        val mathTypography: MathTypographyConfig = MathTypographyConfig(),
        val scrollTimeline: ScrollTimelineConfig = ScrollTimelineConfig(),
        val marginTrim: MarginTrimConfig = MarginTrimConfig(),
        val backgroundBox: BackgroundBoxConfig = BackgroundBoxConfig(),
        // Typography sub-configs
        val textEmphasis: TextEmphasisConfig = TextEmphasisConfig(),
        val fontVariant: FontVariantConfig = FontVariantConfig(),
        val fontSynthesis: FontSynthesisConfig = FontSynthesisConfig(),
        // Phase 4 addition — CSS isolation (AUTO/ISOLATE). See IsolationConfig.
        val isolation: IsolationConfig = IsolationConfig()
    ) {
        /**
         * Returns true if any style properties are present.
         */
        val hasStyles: Boolean
            get() = layout.hasLayout ||
                    colors.hasColor ||
                    borders.hasBorders ||
                    effects.hasEffects ||
                    transforms.hasTransform ||
                    typography.hasTypography ||
                    overflow.hasOverflow ||
                    lists.hasListStyle ||
                    interactions.hasInteraction ||
                    scroll.hasScrollConfig ||
                    animations.hasAnimations ||
                    transitions.hasTransitions ||
                    tables.hasTableConfig ||
                    columns.hasMultiColumn ||
                    forms.hasFormStyling ||
                    objectFit.hasObjectFit ||
                    boxModel.hasBoxModelConfig ||
                    performance.hasPerformanceConfig ||
                    counters.hasCounters ||
                    quotes.hasQuotes ||
                    writingMode.hasWritingMode ||
                    textWrap.hasTextWrap ||
                    mask.hasMask ||
                    borderImage.hasBorderImage ||
                    svg.hasSvgProperties ||
                    containerQuery.hasContainerQuery ||
                    accent.hasAccentColor ||
                    float.hasFloatProperties ||
                    print.hasPrintProperties ||
                    baseline.hasBaselineProperties ||
                    rendering.hasRenderingProperties ||
                    shape.hasShapeProperties ||
                    ruby.hasRubyProperties ||
                    offsetPath.hasOffsetPathProperties ||
                    zoom.hasZoom ||
                    transform3D.hasTransform3D ||
                    spatialNavigation.hasSpatialNavigation ||
                    textFormatting.hasTextFormatting ||
                    speech.hasSpeech ||
                    regionFlow.hasRegionFlow ||
                    mathTypography.hasMathTypography ||
                    scrollTimeline.hasScrollTimeline ||
                    marginTrim.hasMarginTrim ||
                    backgroundBox.hasBackgroundBox ||
                    textEmphasis.hasEmphasis ||
                    fontVariant.hasFontVariant ||
                    fontSynthesis.hasFontSynthesis ||
                    isolation.hasIsolation
    }

    /**
     * Apply a list of IR properties to a Modifier.
     *
     * This is the primary entry point for most use cases. It extracts
     * all configurations from the properties and applies them in the
     * correct order.
     *
     * @param properties List of IR properties to apply
     * @return Modified Modifier with all applicable styles
     */
    fun applyProperties(
        properties: List<IRProperty>,
        // CSS2 §8.3.1 collapsed-margin override from the parent block
        // container's plan (BlockMarginCollapse.LocalCollapsedMargin, read
        // by ComponentRenderer since this static chain can't). Null on every
        // path outside the block child loop — byte-identical behavior there.
        collapsedMargin: com.styleconverter.runtime.spacing.CollapsedMargin? = null,
        // TITAN WPT lane — LocalWptCaptureMode, read by ComponentRenderer
        // (same static-chain-can't-read-locals rationale as collapsedMargin).
        // Consumed by the sizing extractor's box-sizing tri-state default,
        // the RC-B6b relative-width overflow gate, and the RC-B1 border/
        // outline currentColor ink split; default false keeps every non-WPT
        // call site byte-identical.
        wptCaptureMode: Boolean = false,
        // Wave 63 — FilterConfig.reach: a fact of the component too.
        reach: com.styleconverter.runtime.effects.filter.PlacedReach? = null,
        placed: ((androidx.compose.ui.unit.Dp) -> Modifier)? = null, // see applyConfig
        // Wave-50 (lane B9) — the COMPONENT-AWARE line-clamp cap, resolved by
        // ComponentRenderer (same static-chain-can't-see-the-component
        // rationale as collapsedMargin and wptCaptureMode). css-overflow-4
        // §5.2 counts LINE BOXES, and the ones a clamp root's block children
        // contribute are as tall as THOSE children (CSS 2.1 §10.8) — a fact
        // that lives on the component, not in a property list, so
        // OverflowExtractor's uniform LineClampCap.capPx cannot see it.
        // Null on every path outside the renderer, AND whenever the resolver
        // itself declines: it returns null exactly when capPx does (no
        // fixed-count clamp on the wire), so the guard below can never wipe
        // a cap the extractor legitimately produced.
        lineClampCapPx: Float? = null,
        // Wave 56 (L10 U4) — the preserve-3d rotation above this element,
        // read by ComponentRenderer for the same reason as the others.
        backfaceAncestry: com.styleconverter.runtime.transforms.BackfaceAncestry =
            com.styleconverter.runtime.transforms.BackfaceAncestry.NONE,
        // Wave 58 (L32 U2) — the parent's `perspective` and this element's own.
        perspective: com.styleconverter.runtime.transforms.ParentPerspective.Link =
            com.styleconverter.runtime.transforms.ParentPerspective.Link.NONE,
        // Wave 63 — see applyConfig.
        frame: Pair<Modifier, Modifier>? = null,
    ): Modifier {
        // Convert to type/data pairs for extractors
        val pairs = properties.map { it.type to it.data }

        // Extract all configurations
        val extracted = extractConfig(pairs, wptCaptureMode).let { c ->
            if (reach != null) c.copy(effects = c.effects.copy(filters = c.effects.filters.copy(reach = reach))) else c
        }
        // The renderer's census answer replaces the extractor's uniform one
        // when it has one; every other call site keeps the extractor's
        // config object byte-identically (no copy, no allocation).
        val capped = if (lineClampCapPx == null) extracted else extracted.copy(
            overflow = extracted.overflow.copy(lineClampCapPx = lineClampCapPx),
        )
        // Wave 58 (L29 U7) — the browser's grip on a resizable box.
        val config = if (!wptCaptureMode || !com.styleconverter.runtime.widgets.UAResizeGrip.isShown(properties)) capped
            else capped.copy(overflow = capped.overflow.copy(resizeGrip = true))
        val arrow = com.styleconverter.runtime.widgets.SelectArrow.ink(properties)

        // Apply in correct order. Wave-43 lane V3: the WPT flag and the
        // declared-`normal` discriminator ride into the spacing context so
        // the `lh` unit resolves against the element's USED line-height
        // (css-values-4 §6.1.1) instead of a hardcoded 1.2em — the keyword
        // test is the shared LineHeightNormal predicate over the SAME
        // cascade order (last declaration wins) the typography extractor
        // folded, so the gate and the extracted number can never disagree.
        return applyConfig(
            com.styleconverter.runtime.widgets.ControlOwnWidth.start(properties)
                .then(com.styleconverter.runtime.layout.MeasuredLine.start(properties)), if (arrow == null) config else config.copy(overflow = config.overflow.copy(selectArrow = arrow)), collapsedMargin,
            wptCaptureMode = wptCaptureMode,
            lineHeightDeclaredNormal = com.styleconverter.runtime.typography
                .LineHeightNormal.isDeclaredNormal(properties),
            backfaceAncestry = backfaceAncestry,
            perspective = perspective,
            frame = frame,
            placed = placed,
            // Only a document in the two-pass backdrop render asks (BackdropRoot).
            isBackdropRoot = com.styleconverter.runtime.effects.backdrop.BackdropPassCoordinator.current.enabled &&
                com.styleconverter.runtime.effects.backdrop.BackdropRoot.establishes(pairs, config.effects),
        )
    }

    /**
     * Extract complete style configuration from property pairs.
     *
     * Use this when you need access to the extracted configuration
     * before applying it, for example to inspect flex container settings
     * or to conditionally apply certain styles.
     *
     * @param properties List of (propertyType, data) pairs from IR
     * @return StyleConfig with all extracted configurations
     */
    fun extractConfig(
        properties: List<Pair<String, JsonElement?>>,
        // TITAN WPT lane — see applyProperties; consumed by the layout/
        // sizing lane (box-sizing tri-state default + RC-B6b relative-width
        // overflow) and the borders lane (RC-B1 currentColor ink split),
        // default false everywhere.
        wptCaptureMode: Boolean = false,
    ): StyleConfig {
        return StyleConfig(
            layout = LayoutFacade.extractConfig(properties, wptCaptureMode),
            colors = ColorExtractor.extractColorConfig(properties),
            // RC-B1: the borders lane also reads the WPT flag — its
            // currentColor bottom-out is mode-split (WPT black / dark #eee).
            borders = BordersFacade.extractConfig(properties, wptCaptureMode),
            // retro R6 (A7#1): the effects lane reads the WPT flag too — its
            // drop-shadow / box-shadow `currentcolor` bottom-out is the SAME
            // mode-split ink as the borders lane's (EffectsCurrentColorInk:
            // WPT black / dark-stage #eee), so the three currentcolor
            // consumers on one element can never disagree.
            effects = EffectsFacade.extractConfig(properties, wptCaptureMode),
            transforms = TransformExtractor.extractTransformConfig(properties),
            typography = TypographyExtractor.extractTypographyConfig(properties),
            overflow = OverflowExtractor.extractOverflowConfig(properties),
            lists = ListStyleExtractor.extractListStyleConfig(properties),
            interactions = InteractionExtractor.extractInteractionConfig(properties),
            scroll = ScrollExtractor.extractScrollConfig(properties),
            animations = AnimationExtractor.extractAnimationConfig(properties),
            transitions = AnimationExtractor.extractTransitionConfig(properties),
            tables = TableExtractor.extractTableConfig(properties),
            columns = MultiColumnExtractor.extractMultiColumnConfig(properties),
            forms = FormStylingExtractor.extractFormConfig(properties),
            // New extractors
            objectFit = ObjectFitExtractor.extractObjectFitConfig(properties),
            boxModel = PerformanceExtractor.extractBoxModelConfig(properties),
            performance = PerformanceExtractor.extractPerformanceConfig(properties),
            counters = ContentExtractor.extractCounterConfig(properties),
            quotes = ContentExtractor.extractQuotesConfig(properties),
            writingMode = TextExtractor.extractWritingModeConfig(properties),
            textWrap = TextExtractor.extractTextWrapConfig(properties),
            // Additional extractors
            mask = if (com.styleconverter.runtime.effects.mask.MaskLayers.of(properties) != null) MaskConfig()
                else MaskExtractor.extractMaskConfig(properties),
            maskProperties = if (properties.any { it.first == "MaskImage" }) properties else emptyList(),
            borderImage = BorderImageExtractor.extractBorderImageConfig(properties),
            svg = SvgExtractor.extractSvgConfig(properties),
            // Phase 2 extractors
            containerQuery = ContainerQueryExtractor.extractContainerQueryConfig(properties),
            accent = AccentExtractor.extractAccentConfig(properties),
            float = FloatExtractor.extractFloatConfig(properties),
            print = PrintExtractor.extractPrintConfig(properties),
            baseline = BaselineExtractor.extractBaselineConfig(properties),
            rendering = RenderingExtractor.extractRenderingConfig(properties),
            shape = ShapeExtractor.extractShapeConfig(properties),
            ruby = RubyExtractor.extractRubyConfig(properties),
            offsetPath = OffsetPathExtractor.extractOffsetPathConfig(properties),
            // Phase 3 extractors
            zoom = ZoomExtractor.extractZoomConfig(properties),
            transform3D = Transform3DExtractor.extractTransform3DConfig(properties),
            spatialNavigation = SpatialNavigationExtractor.extractSpatialNavigationConfig(properties),
            textFormatting = TextFormattingExtractor.extractTextFormattingConfig(properties),
            speech = SpeechExtractor.extractSpeechConfig(properties),
            regionFlow = RegionFlowExtractor.extractRegionFlowConfig(properties),
            mathTypography = MathTypographyExtractor.extractMathTypographyConfig(properties),
            scrollTimeline = ScrollTimelineExtractor.extractScrollTimelineConfig(properties),
            marginTrim = MarginTrimExtractor.extractMarginTrimConfig(properties),
            backgroundBox = BackgroundBoxExtractor.extractBackgroundBoxConfig(properties),
            // Typography sub-extractors
            textEmphasis = TypographyExtractor.extractTextEmphasisConfig(properties),
            fontVariant = TypographyExtractor.extractFontVariantConfig(properties),
            fontSynthesis = TypographyExtractor.extractFontSynthesisConfig(properties),
            // Isolation is pulled from IsolationExtractor — keeps this module
            // self-contained and easy to unit test.
            isolation = IsolationExtractor.extractIsolationConfig(properties)
        )
    }

    /**
     * Apply style configuration to a modifier.
     *
     * The order of application matters for proper visual layering:
     * 1. Layout first (sets dimensions)
     * 2. Padding/margin (affects internal spacing)
     * 3. Position (affects placement)
     * 4. Borders (including radius for clipping)
     * 5. Colors/backgrounds
     * 6. Effects (filters, shadows, clip-path)
     * 7. Transforms (visual modifications)
     * 8. Overflow (clipping and scrolling)
     *
     * Note: Typography and Lists are not applied to modifiers directly -
     * they are used by text components and list rendering logic.
     *
     * @param modifier The base modifier to extend
     * @param config The complete style configuration
     * @return Modified Modifier with all styles applied
     */
    fun applyConfig(
        modifier: Modifier,
        config: StyleConfig,
        // Optional §8.3.1 collapse override — see applyProperties. Default
        // null keeps every existing call site byte-identical.
        collapsedMargin: com.styleconverter.runtime.spacing.CollapsedMargin? = null,
        // Wave-43 lane V3 — the two `lh`-unit inputs the spacing context
        // needs (see buildSpacingContext): the ambient WPT-capture flag
        // (applyProperties threads LocalWptCaptureMode; this static chain
        // cannot read CompositionLocals) and the declared-`normal`
        // line-height discriminator (LineHeightNormal — the keyword's
        // extracted 1.2 stand-in must not pose as an author value under
        // capture). Defaults keep every direct applyConfig call site
        // (ContentApplier's pseudo boxes, tests) byte-identical.
        wptCaptureMode: Boolean = false,
        lineHeightDeclaredNormal: Boolean = false,
        // Wave 56 (L10 U4) — see applyProperties; NONE = element-local rule.
        backfaceAncestry: com.styleconverter.runtime.transforms.BackfaceAncestry =
            com.styleconverter.runtime.transforms.BackfaceAncestry.NONE,
        // Wave 58 (L32 U2) — the parent's `perspective` and this element's own.
        perspective: com.styleconverter.runtime.transforms.ParentPerspective.Link =
            com.styleconverter.runtime.transforms.ParentPerspective.Link.NONE,
        // Wave 59 (L4) — see EffectsFacade.apply.
        isBackdropRoot: Boolean = false,
        // Wave 63 — what tells a sticky box inside where it is without the transform: round it, and in it (StickyPage.frame).
        frame: Pair<Modifier, Modifier>? = null,
        // Wave 63 — on the border box of an out-of-flow box in one with a filter, given how far its shadows reach (PlacedReach.on).
        placed: ((androidx.compose.ui.unit.Dp) -> Modifier)? = null,
    ): Modifier {
        var result = modifier

        // CSS rendering model: transforms, clip, opacity, and visibility apply to the
        // ENTIRE element (including background). In Compose, modifier order is outer→inner,
        // so these "whole-element" effects must come FIRST (outermost) in the chain.

        // -1. Zoom (css-viewport-1 §"The zoom property") — THE outermost
        //     node, ahead of even isolation. `zoom` multiplies the element's
        //     USED values (every length, spacing band, border width, font
        //     size) AND the layout slot it occupies, so every step below —
        //     transforms, effects, sizing, margin, borders, background,
        //     padding — has to sit INSIDE it to be multiplied. Identity
        //     unless the IR carried a real factor, so the 327-pair corpus
        //     outside the three Zoom_* fixtures is byte-identical.
        //     See rendering/ZoomApplier.kt for the measure-then-scale
        //     mechanism and its byte-parallel SwiftUI twin.
        result = ZoomApplier.applyZoom(
            result, config.zoom,
            if (config.zoom.hasZoom) com.styleconverter.runtime.rendering.ZoomDeclaredBox.of(config.layout) else null,
        )

        // -0.5. Negative top/bottom margins (wave 58): the room the finished
        //     box takes in its parent, so outside everything that draws it.
        if (config.layout.margin.hasMargin) {
            result = com.styleconverter.runtime.spacing.MarginApplier.applyBlockPull(
                result, config.layout.margin,
                ctx = buildSpacingContext(config, wptCaptureMode, lineHeightDeclaredNormal),
                collapsed = collapsedMargin,
            )
        }

        // 0. Isolation — `isolation: isolate` creates a new stacking/blending
        //    context. We apply it as the outermost modifier so the offscreen
        //    compositing boundary wraps everything this element paints,
        //    preventing mix-blend-mode inside from leaking through to ancestors.
        result = IsolationApplier.applyIsolation(result, config.isolation)

        // 1. Interactions (visibility/alpha) — outermost: hides entire element
        result = InteractionApplier.applyInteraction(result, config.interactions)

        // 1.5 Backface culling. css-transforms-2 §10 (`backface-visibility`):
        //     when the flag is `hidden` and the element's transformed plane
        //     faces away from the viewer, hide it. The check has to be
        //     cross-applier (rotation lives in TransformConfig, the visibility
        //     flag in InteractionConfig) so it is resolved here.
        //
        //     retro R1 — DELIBERATELY still the element-local DEGREE rule, and
        //     the reason is measured. §10 evaluates the ACCUMULATED matrix of
        //     the element's 3D rendering context (§4.1.2), i.e. the ancestors'
        //     transforms under `transform-style: preserve-3d` — which a
        //     Modifier cannot see (the same renderer-seam limit
        //     OrthographicFlatten names for an inherited `perspective`). A
        //     matrix-aware rule reading the sign of this element's OWN §6
        //     matrix m22 was tried and REJECTED on the corpus:
        //     css-transforms/backface-visibility-hidden-animated-001 (and
        //     -002) put `matrix3d(−1,0,0,0, 0,1,0,0, 0,0,−1,0, 0,0,0,1)` —
        //     rotateY(180deg) — on BOTH `#flip` (preserve-3d) and its
        //     `#back` child, so the accumulated matrix is the IDENTITY and
        //     Chromium PAINTS the light-blue box (frozen ref: 19360 px of
        //     (173,216,230); Android today 39360). Culling on the child's own
        //     m22 = −1 would have drawn ZERO — a regression on two cells that
        //     pass at 0.9647. The degree rule leaves them painted and still
        //     culls every single-axis carrier the corpus has
        //     (backface-visibility-hidden-001's `rotateY(180deg)` red child,
        //     composited-under-rotateY-180deg-perspective's red block), where
        //     cos θ < 0 ⇔ θ ∈ (90°, 270°) mod 360 is exact.
        //
        //     Wave 52 (lane L4, T5) — the degree rule now lives in
        //     transforms/BackfaceCull.isBackFacing (verbatim), and the
        //     DECISION is split by `transform-style` (css-transforms-2
        //     §4.1.2): under FLAT the subtree is flattened into this plane,
        //     so `alpha(0f)` on the whole chain is the back face; under
        //     PRESERVE_3D the children are their own planes with their own
        //     `backface-visibility`, so only this element's OWN box (its
        //     background + borders) is culled and the children keep
        //     painting. Measured on css-transforms/composited-under-
        //     rotateY-180deg-preserve-3d (ios/android f 0.9565): the parent
        //     `rotateY(180deg); backface-visibility: hidden; preserve-3d`
        //     alpha'd its green 100×100 child and painted a BLANK canvas
        //     where the frozen ref paints the square at (16,16).
        //     Wave 56 (L10 U4): the degree sum starts from the preserve-3d
        //     context above (BackfaceAncestry), so a child judged alone is
        //     no longer hidden or shown the wrong way round
        //     (backface-visibility-hidden-004). matrix3d still adds nothing.
        val backface = com.styleconverter.runtime.transforms.BackfaceCull.decide(config, backfaceAncestry)
        if (backface == com.styleconverter.runtime.transforms.BackfaceCull.Decision.HIDE_SUBTREE) {
            result = result.alpha(0f)
        }
        // The config the decoration steps (5./6. below) paint: the culled
        // own face has its background and borders removed; every other lane
        // (layout, effects, overflow, padding, opacity) keeps reading
        // `config` unchanged, so a NONE / HIDE_SUBTREE element is byte-
        // identical to the pre-wave-52 chain (`paint === config`).
        val paint =
            if (backface == com.styleconverter.runtime.transforms.BackfaceCull.Decision.CULL_OWN_FACE)
                com.styleconverter.runtime.transforms.BackfaceCull.stripOwnFace(config)
            else config

        // 2. Transforms — rotate/scale/skew the entire element including bg.
        //    retro R1 (A11#0): this node is OUTER of step 4's absoluteOffset,
        //    so its pivot must be conjugated by the SAME resolved offset the
        //    effects consumers below already read (PositionApplier.
        //    resolvedOffset — the value form of the step-4 modifier, so the
        //    two cannot disagree). Without it a positioned child pivoted
        //    about its local centre expressed in the PARENT frame — the
        //    nested-transforms control rotated about (20,20) for a centre
        //    at (80,40); css-transform-3d-rotateY-positive sat 10px left of
        //    the frozen ref. Zero for every unpositioned element.
        //    Wave 58 (L24 U3): and it holds the margins, so the origin is
        //    taken back to the border box (TransformMarginBox).
        //    Wave 59 (L4): a `width` above 100% is painted wider than the node.
        val widthFactor = com.styleconverter.runtime.sizing.PercentWidthOverflow.factor(config.layout.sizing)
        val (transforms, pivotShift) = com.styleconverter.runtime.transforms.TransformMarginBox.conjugate(
            com.styleconverter.runtime.sizing.PercentWidthOverflow.conjugate(config.transforms, widthFactor),
            com.styleconverter.runtime.layout.position.PositionApplier.resolvedOffset(config.layout.position),
            // Read only for a transformed element; the context measures text.
            margins = if (!config.transforms.hasTransform) com.styleconverter.runtime.spacing.MarginInsets.NONE
                else com.styleconverter.runtime.spacing.MarginApplier
                    .signedInsets(config.layout.margin, collapsed = collapsedMargin),
            width = if (!config.transforms.hasTransform) null
                else com.styleconverter.runtime.effects.clip.ClipDeclaredWidth.exactBorderBoxWidth(
                    config.layout.sizing, buildSpacingContext(config, wptCaptureMode, lineHeightDeclaredNormal)),
        )
        //    Wave 59 (L4): the backdrop of a transformed element is measured
        //    from outside its transform, so the reader is chained first.
        val backdropSlot = com.styleconverter.runtime.effects.backdrop.BackdropSlot
            .of(config.effects.filters, transforms, pivotShift, widthFactor) {
                com.styleconverter.runtime.effects.clip.ClipDeclaredWidth.exactBorderBoxWidth(
                    config.layout.sizing, buildSpacingContext(config, wptCaptureMode, lineHeightDeclaredNormal))
            }
        if (backdropSlot != null && backdropSlot.isOutside) result = backdropSlot.track(result)
        //    Wave 58 (L32 U2): a 3D transform under the parent's `perspective`
        //    is projected through it (css-transforms-2 §8); null otherwise.
        //    Wave 59 (L4): and a box of a shared 3D space takes its place in it.
        if (frame != null) result = result.then(frame.first)
        result = perspective.apply(result, transforms, pivotShift) {
            TransformApplier.applyTransforms(it, transforms, pivotShift)
        }
        if (frame != null) result = result.then(frame.second)

        // 2.2 CSS Motion Path (css-motion-1). Only the static ray() case is
        //     wired: it behaves like a whole-element transform (translate
        //     anchor→ray start + rotate to the ray direction), so it chains
        //     right after transforms. offset-distance / offset-anchor WITHOUT
        //     an offset-path stay a no-op per spec ("offset-distance has no
        //     effect when offset-path is none") — applyRayOffset guards on
        //     the Ray variant so that invariant holds structurally.
        if (config.offsetPath.offsetPath is com.styleconverter.runtime.layout.advanced.OffsetPathValue.Ray) {
            result = com.styleconverter.runtime.layout.advanced.OffsetPathApplier
                .applyRayOffset(result, config.offsetPath)
        }
        // Wave 60: and a box stands on a path() (MotionPath).
        if (config.offsetPath.offsetPath is com.styleconverter.runtime.layout.advanced.OffsetPathValue.Path) {
            result = com.styleconverter.runtime.layout.advanced.MotionPath.applied(result, config.offsetPath)
        }

        // 2.5. Writing mode (vertical text, rotation)
        if (config.writingMode.hasWritingMode) {
            result = WritingModeApplier.applyWritingMode(result, config.writingMode)
        }

        // Wave 59 (L4): a backdrop root keeps a picture of itself inside all its own
        // effects. Its opacity group is made by step 6, the others by step 3.
        // Of a box with a drop-shadow() step 3 fades the whole picture (ShadowOfWhole).
        val fades = (paint.colors.opacity ?: 1f) < 1f && !com.styleconverter.runtime.effects.filter.ShadowOfWhole.holds(config.effects.filters)
        val keepPicture: (Modifier) -> Modifier = {
            if (!isBackdropRoot || !fades) it
            else com.styleconverter.runtime.effects.backdrop.BackdropRoot.mark(
                it, com.styleconverter.runtime.effects.backdrop.BackdropPassCoordinator.current)
        }

        // 3. Effects (filters, clip-path, shadows) — clip/filter the element.
        //    The border-radius config rides along so the box-shadow painter
        //    can shape its perimeter like the border box (spread ring on a
        //    `border-radius: 50%` element = concentric ellipse, not a rect).
        // wave-26 skeptic fix: the element's own opacity rides along for the
        // two-pass backdrop path. ColorApplier's `Modifier.alpha` lands at
        // step 6 (INSIDE this node), so it can never attenuate the filtered
        // backdrop the backdrop painter draws here — but filter-effects-2 §2
        // composites that image into the element's group, so the group's
        // opacity must apply to it (`backdrop-filter-basic-opacity.html`:
        // `opacity: 0` on the inverting box, ref = the UNFILTERED backdrop).
        // wave-26 skeptic fix #2: the resolved MARGIN bands ride along too.
        // The effects step is chained OUTSIDE the margin step below, and
        // MarginApplier emits positive margins as `Modifier.absolutePadding`,
        // so the backdrop draw node's box is the MARGIN box — while
        // filter-effects-2 §2 samples and clips the BORDER box (and, since
        // retro round-2 F1, the box-shadow nodes' box too — while
        // css-backgrounds-3 §6.1.1 knocks the shadow out of the BORDER box).
        // Read from
        // MarginApplier.resolvedInsets, i.e. literally the numbers step 4 is
        // about to add, with the SAME collapse override. NOTE (wave-45 X4):
        // applyMargin now receives the facade-threaded SpacingContext while
        // this read keeps the DEFAULT context — the divergence MarginApplier
        // documents; only pre-pass-kept units (ch/ex/lh/ic/cap) can differ,
        // and no corpus backdrop carries one (skeptic S5's enumeration).
        // wave 56 L9: a clipped box wider than its parent reports the parent's
        // width; ClipDeclaredWidth hands the clip the width step 4 will paint.
        val effects = com.styleconverter.runtime.effects.clip.ClipDeclaredWidth.attach(
            config.effects, config.layout.sizing,
        ) { buildSpacingContext(config, wptCaptureMode, lineHeightDeclaredNormal) }
            // wave 58 L7: an inset shadow starts at the padding edge.
            .let { it.copy(shadows = it.shadows.withBorderBands(config.borders.sides)) }
        result = EffectsFacade.apply(
            result, effects, config.borders.radius,
            elementAlpha = config.colors.opacity ?: 1f,
            // Gated on a consumer actually being declared: the resolve is
            // cheap but not free, and every element in the corpus would pay
            // it for a value only two lanes can consume. TWO consumers now:
            // the backdrop path, and (retro round-2 F1, skeptic S3 must-fix)
            // the box-shadow painters — their css-backgrounds-3 §6.1.1
            // knockout and perimeter read the draw node's `size`, i.e. this
            // same MARGIN box (CSS2 §8.1), so a margined element knocked out
            // its whole margin box and cast its ring one margin band too far
            // out (fixtures/properties/effects/box-shadow-opacity-knockout.json
            // BSK_Op55_RingDominant: a 98×98 ring instead of its 50×50; the
            // wave49-final fractional-box-with-shadow-new/-old cells likewise).
            // Pinned by StyleApplierShadowMarginThreadingTest.
            marginInsets = if (config.effects.filters.hasBackdropFilters ||
                config.effects.shadows.hasShadow)
                com.styleconverter.runtime.spacing.MarginApplier.resolvedInsets(
                    config = config.layout.margin,
                    collapsed = collapsedMargin,
                )
            else com.styleconverter.runtime.spacing.MarginInsets.NONE,
            // wave-27 fix — the resolved POSITION offset, the second half of
            // the same "step 3 is chained OUTSIDE step 4" correction the
            // margin bands above make. `LayoutFacade.applyToModifier` ends
            // with `PositionApplier.applyPosition`, whose `absoluteOffset`
            // slides the element's own paint (background at step 6, borders
            // at step 5) away from this draw node's origin; the backdrop
            // painter has to slide with it or it filters the rectangle the
            // box USED to occupy. Read from PositionApplier.resolvedOffset —
            // literally the value form of the modifier step 4 emits, so the
            // two cannot disagree. Gated on a consumer being declared, for
            // the same reason as the margin read: every other element would
            // pay the resolve for nothing. THREE lanes consume it now: the
            // backdrop path; (same defect, found next on WPT
            // `backdrop-filter-box-shadow.html`) the box-shadow painter,
            // whose `drawBehind` also lives at this step and was painting a
            // positioned element's shadow at its UN-offset layout slot; and
            // (wave-41 skeptic S3, found on WPT `css-color/
            // composited-filters-under-opacity`) the element color-matrix
            // group in FilterApplier.applyGroupColorFilters, whose saveLayer
            // bounds must cover the offset box or the flagless layer clips
            // the positioned paint exactly like the retired RenderEffect
            // buffer did. hasFilters is deliberately a little broader than
            // "has a color-matrix filter": blur/drop-shadow element filters
            // ignore the value, and the resolve is a cheap value read.
            positionOffset = if (config.effects.filters.hasBackdropFilters ||
                config.effects.filters.hasFilters ||
                config.effects.shadows.hasShadow)
                com.styleconverter.runtime.layout.position.PositionApplier
                    .resolvedOffset(config.layout.position)
            else androidx.compose.ui.unit.DpOffset.Zero,
            // wave-46 (lane Y4, skeptic S2) — the SAME §8.3.1 collapse
            // override step 4 below hands MarginApplier, threaded on to the
            // clip-path lane so its css-masking-1 §5.1 reference box
            // subtracts the bands that were actually applied. It cannot read
            // the CompositionLocal itself: this step's modifiers materialise
            // inside the provider that resets LocalCollapsedMargin to null
            // for descendants, so the local always read null here while the
            // margin step used the real value (WPT clip-path-ellipse-006
            // then clipped a zero-height border box and rendered empty).
            collapsed = collapsedMargin,
            backdropSlot = backdropSlot,
            isBackdropRoot = isBackdropRoot && !fades,
        )

        // 3.5. Mask — applied INSIDE EffectsFacade.apply (step 3), which
        //    extracts its own MaskConfig from the same properties. A
        //    standalone MaskApplier.applyMask(config.mask) call here ran
        //    the DstIn gradient pass a SECOND time, multiplying the mask
        //    alpha with itself: measured Android alpha == web alpha² at
        //    every sampled pixel of the mask fixtures (a 50%-alpha stop
        //    rendered at 25%). EffectsFacade owns the single application.

        // 4. Layout — sizing + margin + position (NOT padding; see step 8).
        //    The collapse override rides into the margin step so a parent
        //    block container's §8.3.1 plan replaces the block-axis margins.
        //    Wave-18 lane 2 (pin P1): the spacing context carries the
        //    element's resolved font size and — only when a sizing value
        //    actually uses the ch unit (zero overhead otherwise) — the
        //    measured advance of '0' from ChUnitMetrics, so `width: 63.1ch`
        //    resolves against real font metrics instead of collapsing to 0.
        val spacingCtx = buildSpacingContext(config, wptCaptureMode, lineHeightDeclaredNormal)
        result = LayoutFacade.applyToModifier(result, config.layout, collapsedMargin, spacingCtx)
        // Wave 58 (L32 U2): inside margin and offset, this node is the border box.
        result = perspective.markOwnBox(result)
        if (placed != null) result = result.then(placed(com.styleconverter.runtime.effects.filter.PlacedReach.ink(config.effects.shadows.shadows)))
        // Wave 60: a gradient mask lies on the border box, inside the margins (MaskLayers).
        com.styleconverter.runtime.effects.mask.MaskLayers.of(config.maskProperties)?.let {
            result = com.styleconverter.runtime.effects.mask.MaskLayers.applied(result, it) }

        // 4.5. `opacity` fades the box as a whole (css-color-4 §3.3), so its outline and its border too. Wave 63: it was
        //      inside of both, an outline stayed black, and a round box had to cut its children to keep its ground inside.
        if (fades) result = keepPicture(com.styleconverter.runtime.color.OpacityApplier.applyOpacity(result, paint.colors.opacity ?: 1f))

        // 5./6. Borders then colors — with a wave-42 mode split for
        //    border-radius. css-backgrounds-3 §4.3 rounds the element's OWN
        //    background and border; DESCENDANTS are clipped only under
        //    overflow != visible (css-overflow-3 §3). The legacy
        //    `Modifier.clip` route clips children too (measured: WPT
        //    filter-effects/backdrop-filter-clip-rect.html's red abspos
        //    `.menu` boxes — 1552 red px in ref+iOS, 0 on Android), so when
        //    every radius-shaped paint is expressible as self-paint
        //    (uniform/no border, plain color background — the pure gate in
        //    BorderRadiusApplier.selfPaintsWithoutClip), the radius shapes
        //    the background fill + border band directly and clips NOTHING.
        //    Both routes read `paint` (step 1.5): the element's own
        //    decoration, minus the culled back face under preserve-3d;
        //    `paint === config` everywhere else.
        if (com.styleconverter.runtime.borders.radius.BorderRadiusApplier.selfPaintsWithoutClip(
                radius = paint.borders.radius,
                sides = paint.borders.sides,
                // css-overflow-3 §3 used values: any clipping axis keeps the
                // legacy children-clipping mode (that clip IS the spec then).
                // One clipping axis is a straight cut, never the rounded one (wave 58, L28).
                overflowClips = config.overflow.clipsBothAxes,
                // Rectangular layer paints (gradients/url layers, clip
                // insets) would lose their rounding without the clip.
                hasBackgroundLayers = paint.colors.backgroundImages.isNotEmpty(),
                hasClipInsets = paint.colors.backgroundClipInsets != null,
            )
        ) {
            // Rounded fill + band, no clip — children paint unclipped.
            result = com.styleconverter.runtime.borders.radius.BorderRadiusApplier.applySelfPaint(
                result, paint.borders.radius, paint.borders.sides,
                paint.colors.backgroundColor,
            )
            // Outline unchanged — it draws OUTSIDE the box and never rode
            // the radius clip (BordersFacade applies it after the sides).
            result = com.styleconverter.runtime.borders.outline.OutlineApplier
                .applyOutline(result, paint.borders.outline, paint.borders.radius)
            // Colors with the solid fill suppressed (applySelfPaint is its
            // single owner in this mode); layers logic unchanged.
            result = ColorApplier.applyColors(result, paint.colors.copy(opacity = null, backgroundColor = null))
        } else {
            // Legacy route (no radius, or a combination self-paint cannot
            // express yet): radius clip sits between the outer sizing frame
            // and the background, so the rounded corners clip the full
            // border-box including the padding band; background then paints
            // the full sized box, INCLUDING the padding region (padding is
            // applied in step 8 below, INSIDE bg in chain order).
            // Wave 55 (L6 U2): the sides chain INNER of the background and
            // paint behind the content (CSS 2.1 Appendix E §E.2) — unless the
            // box clips (css-overflow-3 §3: content is clipped at the PADDING
            // edge, never reaching the band, while step 7's clip sits at the
            // border box): there the band stays over the clipped content.
            result = BordersFacade.apply(result, paint.borders, sidesBehindContent = !config.overflow.shouldClip)
            result = ColorApplier.applyColors(result, paint.colors.copy(opacity = null), paint.borders.radius,
                cutImages = config.overflow.shouldClip)
            if (!config.overflow.shouldClip) result = BordersFacade.applySidesBehindContent(result, paint.borders)
        }

        // 6.9. The resize grip lies over the content and does not scroll with it.
        if (config.overflow.resizeGrip) {
            result = com.styleconverter.runtime.widgets.UAResizeGrip.draw(result, paint.borders.sides)
        }

        config.overflow.selectArrow?.let { result = com.styleconverter.runtime.widgets.SelectArrow.draw(result, it) }

        // 7. Overflow (clipping and scrolling)
        result = OverflowApplier.applyOverflow(result, config.overflow)

        // 7.2. `contain: paint` cuts the content too (wave 58, L28), and so does the
        //      overflow behind a border one can see through (L40).
        result = com.styleconverter.runtime.performance.PaintContainmentClip
            .apply(result, config.performance, config.borders, config.overflow)

        // 7.5. Scroll behavior (overscroll, snap)
        if (config.scroll.hasScrollConfig) {
            result = ScrollApplier.applyScroll(result, config.scroll)
        }

        // 7.8 (moved) Border-band content inset now lives in
        //    [borderContentInset], chained by ComponentRenderer AFTER its
        //    30dp placeholder floor (defaultMinSize). Round 1 placed the
        //    band HERE — outside the floor — which stacked border width ON
        //    TOP of the min-bound content box and grew every min-bound
        //    bordered placeholder by the band (094_Input_Field 54→56,
        //    097_Glass_Effect 70→72 vs web's 54/70: the wave-1 +2px
        //    regression). Inside the floor, the band participates in the
        //    30dp minimum exactly like web's `minHeight: 30px` border-box
        //    minimum absorbs the border, restoring the committed geometry.

        // 8. Padding LAST (innermost). With padding deferred to the end of
        //    the chain, the modifier order becomes
        //      width(W) → radius/border → bg → overflow → padding(P)
        //    which gives border-box semantics (total = W) and lets the
        //    background fill the entire card including the padding band.
        //    This matches web's `* { box-sizing: border-box }` and the
        //    iOS chain (`engineSpacingPadding → engineSizing`). Without
        //    this, fixtures like Card_Complete (`width: 250; padding: 20`)
        //    rendered as 290 wide on Android with bg only filling the
        //    inner 250×content_h.
        result = LayoutFacade.applyPaddingOnly(result, config.layout)

        // 9. `background-attachment: local` needs the height of the content.
        return config.colors.backgroundOrigin?.scrollArea?.probe(result) ?: result
    }

    /**
     * Wave-18 lane 2 (pin P1) — the resolution context for font-relative
     * SIZING units. Font size comes from the extracted typography config
     * (TextUnit in sp; the runtime's px==sp==dp space makes .value the px
     * count), defaulting to the CSS 16px. The ch advance is measured only
     * when a sizing slot actually carries a ch length — ChUnitMetrics hits
     * the platform text engine, and the corpus overwhelmingly doesn't use
     * ch, so the gate keeps applyConfig allocation-free on the hot path.
     *
     * Wave-43 lane V3 — the context now also carries the `lh` unit's
     * line-height source (css-values-4 §6.1.1: lh = the element's USED
     * line-height, not a 1.2 constant): LhUnitLineHeight's three-state
     * pick over the extracted line-height, the declared-`normal`
     * discriminator and the WPT flag. Both new parameters default to the
     * pre-wave-43 state (no capture, no keyword) so every legacy caller
     * builds a byte-identical context with a null [SpacingContext.lineHeightPx].
     */
    internal fun buildSpacingContext(
        config: StyleConfig,
        wptCaptureMode: Boolean = false,
        lineHeightDeclaredNormal: Boolean = false,
    ): com.styleconverter.runtime.spacing.SpacingContext {
        // Element font size in px (css-values-4 §6.1.1 resolved value). A
        // non-sp TextUnit (em, unspecified) can't be converted statically —
        // keep the 16px default rather than guessing.
        val fontSizePx = config.typography.fontSize
            ?.takeIf { it.type == androidx.compose.ui.unit.TextUnitType.Sp }
            ?.value ?: 16f
        // Measure the '0' advance only when some sizing value needs it.
        val sizing = config.layout.sizing
        val needsCh = com.styleconverter.runtime.spacing.usesChUnit(
            sizing.width, sizing.height, sizing.inlineSize, sizing.blockSize,
            sizing.minWidth, sizing.maxWidth, sizing.minHeight, sizing.maxHeight,
            sizing.minInlineSize, sizing.maxInlineSize, sizing.minBlockSize, sizing.maxBlockSize,
        )
        return com.styleconverter.runtime.spacing.SpacingContext(
            fontSizePx = fontSizePx,
            chAdvancePx = if (needsCh) {
                com.styleconverter.runtime.spacing.ChUnitMetrics.measure(
                    config.typography.fontFamily, fontSizePx,
                    // Wave 52 lane L8 (M-B) — css-values-4 §6.1.1: `ch` is the
                    // '0' advance "in the inline axis of the element"; under
                    // `vertical-*` + `text-orientation: upright` that is the
                    // VERTICAL advance (24 px at 20 px Inter, so the
                    // ch-units-vrl orange `width: 5ch` box is the ref's 120).
                    // `config` is extracted from the MERGED list, so an
                    // inherited writing-mode reaches the decision.
                    inlineAxisUpright = com.styleconverter.runtime.typography.text.VerticalInlineAxis
                        .chAdvanceIsVertical(config.writingMode.writingMode, config.writingMode.textOrientation),
                )
            } else null,
            // The lh basis: declared line-height (Sp-typed — every shape
            // the typography extractor emits) wins; declared-`normal` and
            // bare text take the calibrated composed grid under WPT
            // capture; null elsewhere keeps the resolver's historical
            // 1.2 × font-size fallback (see LhUnitLineHeight's table).
            lineHeightPx = com.styleconverter.runtime.spacing.LhUnitLineHeight.usedLineHeightPx(
                declaredLineHeightPx = config.typography.lineHeight
                    ?.takeIf { it.type == androidx.compose.ui.unit.TextUnitType.Sp }
                    ?.value,
                declaredNormal = lineHeightDeclaredNormal,
                fontSizePx = fontSizePx,
                wptCapture = wptCaptureMode,
            ),
        )
    }

    /**
     * Border-band content inset (CSS box model §3: border-box → padding-box).
     *
     * Our stroke painter (BorderSideApplier drawWithContent) only PAINTS the
     * border band without reserving layout space, so a 6px border must be
     * compensated with 6px of padding or the label text sits border-width px
     * off vs web (Borders_C02/C08/C09: doubled text in the round-1 diffs).
     *
     * IMPORTANT chain position: this modifier must sit INSIDE (after)
     * ComponentRenderer's defaultMinSize(30.dp) placeholder floor. Web's
     * floor is `minHeight: 30px` on the BORDER box, so the border band is
     * absorbed by the minimum whenever the floor is what determines the
     * height. Chaining the band outside the floor instead ADDED the band to
     * the floored content (the wave-1 +2px height regression on
     * 094_Input_Field / 097_Glass_Effect). See [borderBandInsets] for the
     * per-side width math (unit-tested separately).
     */
    fun borderContentInset(properties: List<IRProperty>): Modifier {
        // Extract just the border sides — cheap relative to a full
        // extractConfig, and the only config the band depends on.
        val sides = com.styleconverter.runtime.borders.sides.BorderSideExtractor
            .extractBorderConfig(properties.map { it.type to it.data })
        val (start, top, end, bottom) = borderBandInsets(sides)
        // No border anywhere → keep the chain untouched (Modifier identity).
        if (start.value <= 0f && top.value <= 0f && end.value <= 0f && bottom.value <= 0f) {
            return Modifier
        }
        // Wave 57 (L5 U2): PHYSICAL sides. `border-left` stays left under
        // `direction: rtl` (css-logical-1 §4) and the stroke painter draws it
        // there; `padding(start = …)` mirrored the reserved room to the right
        // (css-flexbox/abspos/abspos-autopos-*-rtl: a 10-px red strip).
        // A logical `border-inline-*` shares these fields and keeps its
        // left-to-right side, like the painter; no recorded document has one
        // under rtl. Swift twin: borders/sides/PhysicalInsets.swift.
        return Modifier.absolutePadding(left = start, top = top, right = end, bottom = bottom)
    }

    /**
     * Pure per-side band math for [borderContentInset]: a side reserves its
     * computed width only when it actually has a visible border (style not
     * none/hidden, width > 0) — mirrors how web's border-box layout only
     * consumes space for rendered borders. Returned in CSS order
     * (start, top, end, bottom). Kept separate + internal for JVM tests.
     */
    internal fun borderBandInsets(
        sides: com.styleconverter.runtime.borders.sides.AllBordersConfig
    ): List<androidx.compose.ui.unit.Dp> {
        fun bandOf(side: com.styleconverter.runtime.borders.sides.BorderSideConfig) =
            if (side.hasBorder) side.width ?: androidx.compose.ui.unit.Dp(0f)
            else androidx.compose.ui.unit.Dp(0f)
        return listOf(bandOf(sides.start), bandOf(sides.top), bandOf(sides.end), bandOf(sides.bottom))
    }

    /**
     * BORDER-BOX placeholder floor (wave-4 "+2px on every default-font
     * leaf" fix — Decorated rows across all 33 categories, plus
     * Color_Hex / Padding_All / Flex_Row / … in the visual-test corpus).
     *
     * Web's placeholder floor is `minWidth: 50px; minHeight: 30px` on the
     * component `<div>` (apps/web-harness/src/sdui/ComponentRenderer.tsx)
     * under the harness's `* { box-sizing: border-box }` reset — so the
     * 50/30 minimum constrains the whole card INCLUDING its padding and
     * border bands (CSS 2.1 §10.7 min-height applies to the box that
     * box-sizing selects). Compose's `defaultMinSize(50.dp, 30.dp)` sits
     * INSIDE the style chain (padding is chained last/innermost — see
     * applyConfig step 8), which made it a CONTENT-box floor: a default-
     * font placeholder (Text 20px + 4dp label padding = 28px) under
     * `padding: 8px` measured max(28, 30) + 16 = 46px on Android while
     * web computed max(27.4 + 16, 30) = 43.4px — the systematic +2px
     * canvas delta on every Decorated row (76→78, 84→86, 92→94, 100→102).
     *
     * Fix: subtract the CSS PADDING from the 50/30 floor so the
     * *content-box* minimum equals what web's border-box minimum leaves
     * below it. The floor stays at its chain position (inside padding,
     * outside the border-band inset) so margin handling and the wave-1
     * "band absorbed by the minimum" behaviour (Input_Field /
     * Glass_Effect) are unchanged — the band is inside the floor node, so
     * it is absorbed by the minimum without being subtracted from it.
     * [placeholderFloorInsets] carries the chain-position argument and the
     * measured before/after for the wave-50 band correction.
     */
    fun placeholderFloorMinSize(
        properties: List<IRProperty>,
        applyWidthFloor: Boolean,
        applyHeightFloor: Boolean
    ): Modifier {
        // Both axes explicitly sized → no floor at all (web only injects
        // the 50/30 defaults when width/height are absent).
        if (!applyWidthFloor && !applyHeightFloor) return Modifier
        // Insets the floor must give back to the border box — padding only.
        val (horizontalInset, verticalInset) = placeholderFloorInsets(properties)
        val (minW, minH) = borderBoxFloorMins(
            horizontalInset = horizontalInset,
            verticalInset = verticalInset,
            applyWidthFloor = applyWidthFloor,
            applyHeightFloor = applyHeightFloor
        )
        return Modifier.defaultMinSize(minWidth = minW, minHeight = minH)
    }

    /**
     * Pure inset math for [placeholderFloorMinSize] (JVM-pinnable): how much
     * of web's 50x30 BORDER-box floor is already spent OUTSIDE the Compose
     * floor node, and therefore has to be subtracted from it.
     *
     * The answer is PADDING ONLY, and the reason is the chain position.
     * ComponentRenderer builds the component as
     *
     *     ... .then(baseModifier)          // applyConfig; padding is step 8,
     *                                      //   i.e. baseModifier's INNERMOST
     *                                      //   node — so it wraps everything
     *                                      //   below
     *         .then(placeholderFloor)      // THIS defaultMinSize
     *         .then(borderContentInset)    // the per-side band
     *
     * and Compose measures outside-in: the floor's child is the band node,
     * so the band is ALREADY INSIDE the minimum, while padding is added
     * after it. Total height therefore comes out as
     *
     *     padding + max(content + band, minH)
     *
     * With minH = 30 - padding that equals max(content + band + padding, 30)
     * — byte-for-byte web's `box-sizing: border-box` + `min-height: 30px`
     * (CSS 2.1 §10.7: min-height constrains the box box-sizing selects).
     *
     * WAVE-50 FIX (BACKLOG queue 9(f); ledger owner
     * `android-harness-placeholder-floor`, 6 lines). The band used to be
     * subtracted here TOO, which made the total `padding + max(content +
     * band, 30 - padding - band)` = 30 - band whenever the floor bound:
     * the band was subtracted once and never added back, so every
     * floor-bound BORDERED placeholder rendered exactly 2x(border-width)
     * short. MEASURED on the committed baselines (ink bounding boxes of
     * tools/visual/baseline/{platform}__NNN_Name.png):
     *
     *     091_Button_Outline   web 115x30  iOS 50x30   Android 115x26
     *     094_Input_Field      web 200x30  iOS 200x30  Android 200x28
     *     105_Edge_DeepNesting web 115x30  iOS 50x30   Android 115x26
     *
     * — 4px short at border 2px, 2px short at border 1px, exactly the band.
     * Border_Solid / Border_Dashed / Glass_Effect are bordered too and are
     * EXACT on all three, because their padding alone (30/30/40px) already
     * exceeds the 30px floor, so the minimum never binds and the bug cannot
     * show. That is the same reason this change moves nothing else: it only
     * differs from the old math when `content + band + padding < 30` (or
     * `< 50` horizontally) AND a border exists.
     *
     * Padding resolution mirrors PaddingApplier.apply: resolveToDp with the
     * default SpacingContext (px-exact values dominate the fixture corpus;
     * relative units resolve against the same defaults the applier uses, so
     * floor and padding never disagree).
     *
     * @return (horizontal, vertical) inset in dp-as-float, CSS axis order.
     */
    internal fun placeholderFloorInsets(properties: List<IRProperty>): Pair<Float, Float> {
        val pairs = properties.map { it.type to it.data }
        // CSS padding, resolved exactly like the padding modifier will be.
        val resolved = com.styleconverter.runtime.spacing.SpacingExtractor
            .extractPaddingConfig(pairs)
            .resolve(isRtl = false)
        val ctx = com.styleconverter.runtime.spacing.SpacingContext()
        fun side(v: com.styleconverter.runtime.core.types.LengthValue?): Float =
            com.styleconverter.runtime.spacing.resolveToDp(v, ctx).value.coerceAtLeast(0f)
        // Deliberately NO borderBandInsets term here — see the note above.
        // The band is chained INSIDE this floor by borderContentInset, so it
        // is part of the floor's own child measurement, not of the space the
        // floor has to give back.
        return Pair(
            side(resolved.left) + side(resolved.right),
            side(resolved.top) + side(resolved.bottom)
        )
    }

    /**
     * Pure floor math for [placeholderFloorMinSize] (JVM-pinnable): the
     * web floor is 50×30 on the border box, so the content-box minimum is
     * the floor minus everything the border box spends on padding + border
     * bands — clamped at 0 (a fully-consumed floor means "no minimum").
     * Dp.Unspecified disables an axis (explicit width/height present, or
     * the floor is entirely absorbed by the insets).
     */
    internal fun borderBoxFloorMins(
        horizontalInset: Float,
        verticalInset: Float,
        applyWidthFloor: Boolean,
        applyHeightFloor: Boolean
    ): Pair<androidx.compose.ui.unit.Dp, androidx.compose.ui.unit.Dp> {
        // Web defaults from ComponentRenderer.tsx: minWidth 50, minHeight 30.
        val minW = if (applyWidthFloor && horizontalInset < PLACEHOLDER_FLOOR_MIN_WIDTH)
            androidx.compose.ui.unit.Dp(PLACEHOLDER_FLOOR_MIN_WIDTH - horizontalInset)
        else androidx.compose.ui.unit.Dp.Unspecified
        val minH = if (applyHeightFloor && verticalInset < PLACEHOLDER_FLOOR_MIN_HEIGHT)
            androidx.compose.ui.unit.Dp(PLACEHOLDER_FLOOR_MIN_HEIGHT - verticalInset)
        else androidx.compose.ui.unit.Dp.Unspecified
        return minW to minH
    }

    /** Web placeholder floor constants (px == dp at the harness's 160dpi). */
    internal const val PLACEHOLDER_FLOOR_MIN_WIDTH = 50f
    internal const val PLACEHOLDER_FLOOR_MIN_HEIGHT = 30f

    /**
     * Apply only layout-related properties (sizing, spacing, position).
     *
     * Useful when you need to separate layout from visual styling,
     * for example when the layout is determined by a container.
     *
     * @param modifier The base modifier
     * @param config The style configuration
     * @return Modifier with only layout applied
     */
    fun applyLayoutOnly(modifier: Modifier, config: StyleConfig): Modifier {
        // Padding-last to mirror applyConfig's chain (border-box). Callers
        // who don't want padding can pass a config with empty padding.
        return LayoutFacade.applyPaddingOnly(
            LayoutFacade.applyToModifier(modifier, config.layout),
            config.layout
        )
    }

    /**
     * Apply only visual properties (colors, borders, effects, transforms).
     *
     * Useful when layout is handled separately by the container.
     *
     * @param modifier The base modifier
     * @param config The style configuration
     * @return Modifier with only visual styling applied
     */
    fun applyVisualsOnly(modifier: Modifier, config: StyleConfig): Modifier {
        var result = modifier
        result = BordersFacade.apply(result, config.borders)
        // Note: Border image requires BorderImageBox composable for async loading
        result = ColorApplier.applyColors(result, config.colors)
        // Radius rides along for border-box-shaped shadows (§7.1.1).
        // Mask included: EffectsFacade.apply runs MaskApplier once via its
        // own MaskConfig — a second config.mask pass here squared the mask
        // alpha exactly like the applyConfig duplicate did (see step 3.5).
        // No positionOffset here, deliberately: this entry point exists for
        // callers that hand LAYOUT to a container, so there is no
        // `absoluteOffset` of ours for the backdrop node to compensate for —
        // whatever the container places is already the element's final slot.
        // (It is also unreferenced today; the composed WPT canvas and every
        // live render go through applyConfig above.)
        result = EffectsFacade.apply(
            result, config.effects, config.borders.radius,
            elementAlpha = config.colors.opacity ?: 1f,
        )
        result = TransformApplier.applyTransforms(result, config.transforms)
        if (config.writingMode.hasWritingMode) {
            result = WritingModeApplier.applyWritingMode(result, config.writingMode)
        }
        return result
    }

    /**
     * Get a report of which properties are handled by the style system.
     *
     * @return Set of property type strings that are supported
     */
    fun getSupportedPropertyTypes(): Set<String> {
        return setOf(
            // Sizing
            "Width", "Height", "MinWidth", "MaxWidth", "MinHeight", "MaxHeight",
            "BlockSize", "InlineSize", "MinBlockSize", "MaxBlockSize", "MinInlineSize", "MaxInlineSize",
            // Spacing
            "PaddingTop", "PaddingRight", "PaddingBottom", "PaddingLeft",
            "PaddingBlockStart", "PaddingBlockEnd", "PaddingInlineStart", "PaddingInlineEnd",
            "MarginTop", "MarginRight", "MarginBottom", "MarginLeft",
            "MarginBlockStart", "MarginBlockEnd", "MarginInlineStart", "MarginInlineEnd",
            "Gap", "RowGap", "ColumnGap",
            // Position
            "Position", "Top", "Right", "Bottom", "Left", "ZIndex",
            "InsetBlockStart", "InsetBlockEnd", "InsetInlineStart", "InsetInlineEnd",
            // Flex
            "Display", "FlexDirection", "FlexWrap", "JustifyContent", "AlignItems", "AlignContent",
            "FlexGrow", "FlexShrink", "FlexBasis", "AlignSelf", "Order",
            // Grid
            "GridTemplateColumns", "GridTemplateRows", "GridTemplateAreas",
            "GridAutoColumns", "GridAutoRows", "GridAutoFlow",
            "GridColumnStart", "GridColumnEnd", "GridRowStart", "GridRowEnd",
            "GridColumn", "GridRow", "GridArea",
            "JustifyItems", "JustifySelf",
            // Colors
            "BackgroundColor", "Opacity", "BackgroundImage",
            // Borders
            "BorderWidth", "BorderStyle", "BorderColor",
            "BorderTopWidth", "BorderRightWidth", "BorderBottomWidth", "BorderLeftWidth",
            "BorderTopColor", "BorderRightColor", "BorderBottomColor", "BorderLeftColor",
            "BorderTopStyle", "BorderRightStyle", "BorderBottomStyle", "BorderLeftStyle",
            "BorderInlineStartWidth", "BorderInlineEndWidth", "BorderBlockStartWidth", "BorderBlockEndWidth",
            "BorderInlineStartColor", "BorderInlineEndColor", "BorderBlockStartColor", "BorderBlockEndColor",
            "BorderInlineStartStyle", "BorderInlineEndStyle", "BorderBlockStartStyle", "BorderBlockEndStyle",
            // Border radius
            "BorderTopLeftRadius", "BorderTopRightRadius", "BorderBottomLeftRadius", "BorderBottomRightRadius",
            "BorderStartStartRadius", "BorderStartEndRadius", "BorderEndStartRadius", "BorderEndEndRadius",
            "CornerTopLeftShape", "CornerTopRightShape", "CornerBottomLeftShape", "CornerBottomRightShape",
            "CornerStartStartShape", "CornerStartEndShape", "CornerEndStartShape", "CornerEndEndShape",
            // Outline
            "OutlineWidth", "OutlineStyle", "OutlineColor", "OutlineOffset",
            // Effects
            "Filter", "BackdropFilter", "BoxShadow",
            // Clip path
            "ClipPath", "Clip",
            // Transforms
            "Transform", "TransformOrigin", "Rotate", "Scale", "Translate",
            // Typography
            "FontFamily", "FontSize", "FontWeight", "FontStyle", "FontStretch",
            "LetterSpacing", "LineHeight", "TextAlign", "TextDecorationLine",
            "TextOverflow", "Color", "TextTransform", "TextIndent", "WordSpacing",
            "WhiteSpace", "LineClamp",
            // Overflow
            "Overflow", "OverflowX", "OverflowY", "OverflowBlock", "OverflowInline",
            "OverflowAnchor", "OverflowClipMargin",
            // Interactions
            "Visibility", "ContentVisibility", "PointerEvents", "UserSelect",
            "Cursor", "TouchAction", "Appearance", "BackfaceVisibility",
            // Lists
            "ListStyleType", "ListStylePosition", "ListStyleImage",
            // Writing mode
            "WritingMode", "TextOrientation", "Direction", "UnicodeBidi"
        )
    }

    /**
     * Check if a property type is supported by the style system.
     *
     * @param type The property type string
     * @return True if this property type is handled
     */
    fun isPropertySupported(type: String): Boolean {
        return type in getSupportedPropertyTypes() ||
               LayoutFacade.isLayoutProperty(type) ||
               BordersFacade.isBorderProperty(type) ||
               EffectsFacade.isEffectProperty(type) ||
               TypographyExtractor.isTypographyProperty(type) ||
               OverflowExtractor.isOverflowProperty(type) ||
               ListStyleExtractor.isListStyleProperty(type) ||
               InteractionExtractor.isInteractionProperty(type)
    }
}
