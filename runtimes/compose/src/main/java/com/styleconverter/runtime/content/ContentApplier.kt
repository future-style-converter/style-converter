package com.styleconverter.runtime.content

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
// Wave-42 lane W1: draw-time ink translation for the pseudo run's
// half-leading correction (layout-neutral, mirrors the ::marker site).
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
// Coil 3 (wave-8 #36 migration): coil.* → coil3.*; crossfade() is an
// extension in coil3.request; painter.state is a StateFlow (collected at
// the use sites); data: URIs route through DataUri.toModel.
import androidx.compose.runtime.collectAsState
import coil3.compose.AsyncImage
import coil3.compose.AsyncImagePainter
import coil3.compose.SubcomposeAsyncImage
import coil3.compose.SubcomposeAsyncImageContent
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.styleconverter.runtime.core.images.DataUri
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.ir.IRSelector
import com.styleconverter.runtime.StyleApplier
import com.styleconverter.runtime.typography.TextStyleApplier

/**
 * Applies CSS ::before/::after pseudo-elements as Compose content.
 *
 * ## CSS Features
 * ```css
 * .element::before {
 *     content: "→ ";
 *     color: blue;
 * }
 * .element::after {
 *     content: " ←";
 *     color: red;
 * }
 * ```
 *
 * ## Compose Implementation
 * Wraps the main content in a layout with before/after elements:
 * - Block display → Column with before, content, after
 * - Inline display → Row with before, content, after
 *
 * ## Limitations
 * - attr() requires runtime attribute lookup (not fully supported)
 * - Complex counters require counter state management
 * - URL content requires image loading
 */
object ContentApplier {

    /**
     * Configuration for a pseudo-element (::before or ::after).
     */
    data class PseudoElementConfig(
        val content: List<ContentValue>,
        val properties: List<IRProperty>,
        val isInline: Boolean = true
    ) {
        val hasContent: Boolean get() = content.isNotEmpty() &&
                content.any { it !is ContentValue.None && it !is ContentValue.Normal }
    }

    /**
     * Combined before/after configuration.
     */
    data class BeforeAfterConfig(
        val before: PseudoElementConfig? = null,
        val after: PseudoElementConfig? = null,
        val isInline: Boolean = true
    ) {
        val hasBeforeAfter: Boolean get() = before?.hasContent == true || after?.hasContent == true
    }

    /**
     * Extract before/after configuration from component selectors.
     */
    fun extractBeforeAfterConfig(selectors: List<IRSelector>): BeforeAfterConfig {
        var before: PseudoElementConfig? = null
        var after: PseudoElementConfig? = null
        var isInline = true

        for (selector in selectors) {
            val condition = selector.condition.lowercase()

            when {
                condition == "::before" || condition == ":before" -> {
                    val propertyPairs = selector.properties.map { it.type to it.data }
                    val content = ContentExtractor.extractContentValues(propertyPairs)
                    val displayType = extractDisplayType(propertyPairs)
                    isInline = isInline && (displayType == "inline" || displayType == null)
                    before = PseudoElementConfig(
                        content = content,
                        properties = selector.properties,
                        isInline = displayType == "inline" || displayType == null
                    )
                }
                condition == "::after" || condition == ":after" -> {
                    val propertyPairs = selector.properties.map { it.type to it.data }
                    val content = ContentExtractor.extractContentValues(propertyPairs)
                    val displayType = extractDisplayType(propertyPairs)
                    isInline = isInline && (displayType == "inline" || displayType == null)
                    after = PseudoElementConfig(
                        content = content,
                        properties = selector.properties,
                        isInline = displayType == "inline" || displayType == null
                    )
                }
            }
        }

        return BeforeAfterConfig(before = before, after = after, isInline = isInline)
    }

    /**
     * Extract display type from properties.
     */
    private fun extractDisplayType(properties: List<Pair<String, kotlinx.serialization.json.JsonElement?>>): String? {
        for ((type, data) in properties) {
            if (type == "Display") {
                val keyword = com.styleconverter.runtime.core.types.ValueExtractors.extractKeyword(data)
                return keyword?.lowercase()
            }
        }
        return null
    }

    /**
     * Wrap content with before/after pseudo-elements.
     *
     * @param config The before/after configuration
     * @param counters Current counter state for counter() content
     * @param quoteLevel Current quote nesting level
     * @param beforeOnFirstLine wave 58 (L9 U8): align ::before and content by
     *   baseline instead of by their tops (PseudoFirstLine)
     * @param content The main content composable
     */
    @Composable
    fun ContentWithPseudoElements(
        config: BeforeAfterConfig,
        beforeOnFirstLine: Boolean = false,
        counters: CounterState = LocalCounterState.current,
        quoteLevel: Int = 0,
        content: @Composable () -> Unit
    ) {
        if (!config.hasBeforeAfter) {
            content()
            return
        }

        val quotesConfig = QuotesConfig.Default

        if (config.isInline) {
            // Inline layout - use Row
            Row {
                // ::before element
                config.before?.let { beforeConfig ->
                    if (beforeConfig.hasContent) {
                        val before: @Composable () -> Unit = {
                            PseudoElement(
                                config = beforeConfig,
                                counters = counters,
                                quotesConfig = quotesConfig,
                                quoteLevel = quoteLevel
                            )
                        }
                        if (beforeOnFirstLine) Box(Modifier.alignByBaseline()) { before() } else before()
                    }
                }

                // Main content
                if (beforeOnFirstLine) Box(Modifier.alignByBaseline()) { content() } else content()

                // ::after element
                config.after?.let { afterConfig ->
                    if (afterConfig.hasContent) {
                        PseudoElement(
                            config = afterConfig,
                            counters = counters,
                            quotesConfig = quotesConfig,
                            quoteLevel = quoteLevel
                        )
                    }
                }
            }
        } else {
            // Block layout - use Column
            Column {
                // ::before element
                config.before?.let { beforeConfig ->
                    if (beforeConfig.hasContent) {
                        PseudoElement(
                            config = beforeConfig,
                            counters = counters,
                            quotesConfig = quotesConfig,
                            quoteLevel = quoteLevel
                        )
                    }
                }

                // Main content
                content()

                // ::after element
                config.after?.let { afterConfig ->
                    if (afterConfig.hasContent) {
                        PseudoElement(
                            config = afterConfig,
                            counters = counters,
                            quotesConfig = quotesConfig,
                            quoteLevel = quoteLevel
                        )
                    }
                }
            }
        }
    }

    /**
     * Render a single pseudo-element.
     */
    @Composable
    private fun PseudoElement(
        config: PseudoElementConfig,
        counters: CounterState,
        quotesConfig: QuotesConfig,
        quoteLevel: Int
    ) {
        // Apply modifier from pseudo-element properties. Pseudo-elements have
        // no 30dp placeholder floor, so the border-band content inset (moved
        // out of applyProperties — see StyleApplier.borderContentInset) is
        // chained directly after the style chain to keep the CSS box model
        // (border reserves layout space before the content).
        val modifier = try {
            StyleApplier.applyProperties(config.properties)
                .then(StyleApplier.borderContentInset(config.properties))
        } catch (e: Exception) {
            Modifier
        }

        // Extract text style. The inherited font-size base for relative
        // font-size values (em / % / smaller / larger — css-values-4
        // §6.1.1: they resolve against the INHERITED size) comes off the
        // renderer's inheritance channel; read OUTSIDE the try because
        // CompositionLocal.current is a composable read (Compose forbids
        // composable calls inside try blocks). Null when no ancestor
        // styles font-size → the extractor's honest 16sp browser default.
        val elementProperties = com.styleconverter.runtime.core.renderer.ComponentRenderer
            .LocalInheritedProperties.current
        val inheritedFontSizeSp = com.styleconverter.runtime.core.variables.DynamicValueResolver
            .fontSizePxOf(elementProperties)
        // Wave 58 (L15 U9): the element's own text properties reach its generated text.
        val textProperties = PseudoTextMetrics.withInherited(
            config.properties, elementProperties,
            com.styleconverter.runtime.core.renderer.LocalWptCaptureMode.current)
        val textStyle = try {
            TextStyleApplier.extractTextStyle(textProperties, inheritedFontSizeSp)
        } catch (e: Exception) {
            TextStyle.Default
        }

        // Wave-42 lane W1 — WPT metric parity for the pseudo run. The
        // pseudos-bucket channel carries no typed properties, so the raw
        // extraction above leaves every field Unspecified and the run fell
        // to Material defaults (~14sp/theme ink) while its SIBLING text
        // paints PlaceholderContent's browser bottom-outs. parityStyle is
        // the identity outside WPT capture (LocalWptCaptureMode false on
        // every committed-baseline path → byte-stability by construction);
        // see PseudoTextMetrics for the three bottom-outs and the shared
        // ::marker line-grid rule it reuses.
        val wptCapture = com.styleconverter.runtime.core.renderer.LocalWptCaptureMode.current
        val composedWpt = com.styleconverter.runtime.core.renderer.LocalWptComposedMode.current
        val effectiveStyle = PseudoTextMetrics.parityStyle(
            base = textStyle,
            // css-fonts-4 §4.3: a DECLARED `normal` keeps the face's own
            // metrics — same three-state input the marker resolution takes.
            declaredNormal = com.styleconverter.runtime.typography
                .LineHeightNormal.isDeclaredNormal(textProperties),
            wptCapture = wptCapture,
            composedWpt = composedWpt
        )

        // Check for image content first
        val imageUrl = config.content.filterIsInstance<ContentValue.Url>().firstOrNull()

        // Build text content (uses @Composable function for attr() support)
        val textContent = buildContentString(
            content = config.content,
            counters = counters,
            quotesConfig = quotesConfig,
            quoteLevel = quoteLevel
        )

        // Wave-42 lane W1 — the run's own TextLayoutResult, read by the
        // half-leading correction below (the settle contract is the same
        // one the ::marker call site documents: before the first layout
        // pass there is nothing to correct, translation 0).
        val pseudoLayout = remember {
            androidx.compose.runtime.mutableStateOf<androidx.compose.ui.text.TextLayoutResult?>(null)
        }
        // Wave-42 lane W1 — the wave-39 FIX-4 baseline correction, applied
        // to the pseudo run for the SAME reason the ::marker takes it: the
        // sibling item text gets a draw-time glyph translation that lands
        // its baseline where Chromium puts it inside the line box
        // (HalfLeadingBaseline), so a same-line run WITHOUT the correction
        // sits ~1px off its own siblings. Composed-WPT gated (flag false on
        // every other capture path → byte-identical) and layout-neutral
        // (graphicsLayer moves ink only, never the measured box).
        val pseudoHalfLeading = if (composedWpt) {
            Modifier.graphicsLayer {
                val ml = pseudoLayout.value
                // `toPx()` THROWS on a non-Sp TextUnit, so both conversions
                // are isSp-guarded — the same guard the marker site carries.
                translationY = if (ml == null || ml.lineCount <= 0) 0f
                else com.styleconverter.runtime.typography.SystemFaceLine.deltaY(
                    ml,
                    fontSizePx = if (effectiveStyle.fontSize.isSp) effectiveStyle.fontSize.toPx()
                    else com.styleconverter.runtime.lists.ListMarkerLineBox.DEFAULT_FONT_SIZE_SP,
                    lineHeightPx = if (effectiveStyle.lineHeight.isSp)
                        effectiveStyle.lineHeight.toPx() else 0f,
                    centred = false,
                )
            }
        } else Modifier

        // ── Wave-50 lane F4 (skeptic S3) — the pseudo's OWN containing block.
        // CSS 2.1 §10.1 / css-pseudo-4 §4: a tree-abiding ::before/::after box
        // is generated INSIDE the originating element, so the block it is laid
        // out in is the HOST's CONTENT box — one level DEEPER than the host's
        // own containing block. Lane B2's `LocalElementContainingBlock` is
        // published by `ComponentRenderer` with the host's own value and this
        // wrapper composes INSIDE that provider, so without this line a
        // percentage inset on a pseudo would resolve against the host's
        // containing block instead of the host's content box — one level too
        // SHALLOW. `LocalContainingBlock.current` read here IS the host's
        // child block (the renderer provides it in the same call), i.e. exactly
        // the pseudo's containing block.
        //
        // WHY THE PROVIDER WRAPS THE EMISSION AND NOT THE `applyProperties`
        // CALL ABOVE: `applyProperties` is a plain function returning a
        // `Modifier`, and the only reader of this channel
        // (`PercentInsetPositioned`) sits behind `Modifier.composed { }`,
        // whose factory runs at MATERIALIZATION — i.e. inside the composable
        // that hands the chain to a layout node, which is this `Box`. Wrapping
        // the value-producing call would provide nothing to it.
        //
        // REACHABILITY, stated rather than implied: no committed capture and no
        // corpus cell can move. `PseudoBucketExtractor` types only
        // color / font-size / font-family into `config.properties` (every other
        // declaration is named through `PropertyTracker`), so no `Top`/`Left`/
        // `Right`/`Bottom` entry reaches `applyProperties` from this path today
        // and the composed inset factory is never built. Census over all 1435
        // `tools/titan/runs/wave49-final/sections/*/per-test-ir` documents: NINE
        // components across TWO tests declare a percentage inset inside a
        // `pseudos` bucket — `css-anchor-position/anchor-name-multicol-003`
        // (1) and `css-anchor-position/anchor-position-multicol-002` (8), all
        // `::before`, all `position: absolute` + `top: 50%` / `left: 50%`, and
        // all currently dropped by that extractor. This provider makes the
        // LEVEL right for the day the extractor types them; it is not itself a
        // render change.
        CompositionLocalProvider(
            com.styleconverter.runtime.layout.position.ElementContainingBlock
                .LocalElementContainingBlock provides
                com.styleconverter.runtime.core.variables.LocalContainingBlock.current
        ) {
            // Render content
            Box(modifier = modifier) {
                when {
                    imageUrl != null -> {
                        // Render image
                        PseudoElementImage(url = imageUrl.url)
                    }
                    textContent.isNotEmpty() -> {
                        // Render text (parity style + ink-only baseline shim —
                        // both are the identity outside WPT capture, see above).
                        Text(
                            text = textContent,
                            style = effectiveStyle,
                            // Feed the correction's settle loop.
                            onTextLayout = { pseudoLayout.value = it },
                            // Wave 59 (L5 U1): one line of the system font, not of the fallback face.
                            modifier = pseudoHalfLeading.then(com.styleconverter.runtime.typography.SystemUiLine
                                .lineBox(textProperties, effectiveStyle.lineHeight, composedWpt))
                        )
                    }
                }
            }
        }
    }

    /**
     * Render image content for pseudo-element using Coil for async loading.
     *
     * @param url The URL of the image to load
     * @param modifier Optional modifier for the image
     * @param defaultSize Default size when no size is specified (24.dp)
     * @param contentScale How to scale the image content
     */
    @Composable
    private fun PseudoElementImage(
        url: String,
        modifier: Modifier = Modifier,
        defaultSize: Dp = 24.dp,
        contentScale: ContentScale = ContentScale.Fit
    ) {
        val context = LocalContext.current

        SubcomposeAsyncImage(
            model = ImageRequest.Builder(context)
                // data: URIs decode to ByteArray (Coil 3 native model).
                .data(DataUri.toModel(url))
                .crossfade(true)
                .build(),
            contentDescription = null, // Decorative content
            modifier = modifier.then(
                if (modifier == Modifier) Modifier.size(defaultSize) else Modifier
            ),
            contentScale = contentScale
        ) {
            // Coil 3: painter.state is a StateFlow — collect it so the
            // loading→success/error branches recompose on completion.
            when (painter.state.collectAsState().value) {
                is AsyncImagePainter.State.Loading -> {
                    Box(
                        modifier = Modifier.size(defaultSize),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp
                        )
                    }
                }
                is AsyncImagePainter.State.Error -> {
                    // Show placeholder on error
                    Box(
                        modifier = Modifier
                            .size(defaultSize)
                            .background(Color.LightGray.copy(alpha = 0.3f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "⚠",
                            style = TextStyle.Default
                        )
                    }
                }
                else -> {
                    SubcomposeAsyncImageContent()
                }
            }
        }
    }

    /**
     * Render image content with sizing from CSS properties.
     */
    @Composable
    fun PseudoElementImageWithSizing(
        url: String,
        width: Dp? = null,
        height: Dp? = null,
        contentScale: ContentScale = ContentScale.Fit
    ) {
        val sizeModifier = when {
            width != null && height != null -> Modifier.size(width, height)
            width != null -> Modifier.size(width)
            height != null -> Modifier.size(height)
            else -> Modifier
        }

        PseudoElementImage(
            url = url,
            modifier = sizeModifier,
            contentScale = contentScale
        )
    }

    /**
     * Build the content string from ContentValue list.
     */
    @Composable
    private fun buildContentString(
        content: List<ContentValue>,
        counters: CounterState,
        quotesConfig: QuotesConfig,
        quoteLevel: Int
    ): String {
        val attributeProvider = LocalAttributeProvider.current
        return buildContentStringInternal(content, counters, quotesConfig, quoteLevel, attributeProvider)
    }

    /**
     * Internal function to build content string with attribute provider.
     */
    private fun buildContentStringInternal(
        content: List<ContentValue>,
        counters: CounterState,
        quotesConfig: QuotesConfig,
        quoteLevel: Int,
        attributeProvider: AttributeProvider
    ): String {
        val builder = StringBuilder()

        for (value in content) {
            when (value) {
                is ContentValue.Text -> builder.append(value.value)
                is ContentValue.Counter -> {
                    val counterValue = counters.get(value.name)
                    builder.append(counters.formatCounterValue(counterValue, value.style))
                }
                is ContentValue.Counters -> {
                    // Get all nested counter values with separator
                    val formatted = counters.getFormatted(value.name, value.separator, value.style)
                    builder.append(formatted)
                }
                is ContentValue.OpenQuote -> {
                    val pair = quotesConfig.getQuotePair(quoteLevel)
                    builder.append(pair.open)
                }
                is ContentValue.CloseQuote -> {
                    val pair = quotesConfig.getQuotePair(quoteLevel)
                    builder.append(pair.close)
                }
                is ContentValue.NoOpenQuote -> {
                    // Increases nesting but no visible quote
                }
                is ContentValue.NoCloseQuote -> {
                    // Decreases nesting but no visible quote
                }
                is ContentValue.Attr -> {
                    // Get attribute value from provider
                    val attrValue = attributeProvider.getAttribute(value.attributeName)
                    if (attrValue != null) {
                        builder.append(attrValue)
                    } else {
                        // Fallback: show placeholder if attribute not found
                        builder.append("[${value.attributeName}]")
                    }
                }
                is ContentValue.Url -> {
                    // URL content handled separately as image
                }
                is ContentValue.Normal, is ContentValue.None -> {
                    // No content
                }
            }
        }

        return builder.toString()
    }
}

/**
 * Counter state for CSS counters with hierarchy support.
 *
 * CSS counters have hierarchical behavior:
 * - counter-reset creates a new counter scope
 * - counter-increment increments the counter in the current scope
 * - counter() returns the current scope's value
 * - counters() returns all ancestor values with a separator
 *
 * ## Example
 * ```html
 * <ol style="counter-reset: section">
 *   <li style="counter-increment: section">Section <!-- counter: 1 -->
 *     <ol style="counter-reset: section">
 *       <li style="counter-increment: section">Subsection <!-- counters: 1.1 -->
 *       <li style="counter-increment: section">Subsection <!-- counters: 1.2 -->
 *     </ol>
 *   </li>
 *   <li style="counter-increment: section">Section <!-- counter: 2 -->
 * </ol>
 * ```
 */
class CounterState(
    private val values: MutableMap<String, Int> = mutableMapOf(),
    private val parent: CounterState? = null,
    /** Track which counters were reset at this level (creating new scopes) */
    private val localCounters: MutableSet<String> = mutableSetOf()
) {
    /**
     * Get the current counter value (just the innermost scope).
     */
    fun get(name: String): Int {
        return if (name in localCounters) {
            values[name] ?: 0
        } else {
            parent?.get(name) ?: (values[name] ?: 0)
        }
    }

    /**
     * Get all counter values for counters() function (all scopes from root to current).
     * Returns a list from outermost to innermost scope.
     */
    fun getAll(name: String): List<Int> {
        val result = mutableListOf<Int>()
        collectAllValues(name, result)
        return result.reversed()
    }

    private fun collectAllValues(name: String, result: MutableList<Int>) {
        // First collect from parent (if any)
        parent?.collectAllValues(name, result)

        // Then add our value if we have this counter locally
        if (name in localCounters || (parent == null && name in values)) {
            result.add(values[name] ?: 0)
        }
    }

    /**
     * Get formatted counters() string with separator.
     */
    fun getFormatted(name: String, separator: String, style: ListStyleType): String {
        val allValues = getAll(name)
        if (allValues.isEmpty()) return formatCounterValue(0, style)
        return allValues.joinToString(separator) { formatCounterValue(it, style) }
    }

    /**
     * Format a single counter value according to list style type.
     */
    fun formatCounterValue(value: Int, style: ListStyleType): String {
        return when (style) {
            ListStyleType.DECIMAL -> value.toString()
            ListStyleType.DECIMAL_LEADING_ZERO -> value.toString().padStart(2, '0')
            ListStyleType.LOWER_ROMAN -> toRoman(value).lowercase()
            ListStyleType.UPPER_ROMAN -> toRoman(value)
            ListStyleType.LOWER_LATIN, ListStyleType.LOWER_ALPHA ->
                if (value in 1..26) ('a' + value - 1).toString() else value.toString()
            ListStyleType.UPPER_LATIN, ListStyleType.UPPER_ALPHA ->
                if (value in 1..26) ('A' + value - 1).toString() else value.toString()
            ListStyleType.LOWER_GREEK ->
                if (value in 1..24) ('α'.code + value - 1).toChar().toString() else value.toString()
            ListStyleType.DISC -> "•"
            ListStyleType.CIRCLE -> "○"
            ListStyleType.SQUARE -> "■"
            ListStyleType.ARMENIAN -> value.toString() // Simplified
            ListStyleType.GEORGIAN -> value.toString() // Simplified
            ListStyleType.NONE -> ""
        }
    }

    private fun toRoman(num: Int): String {
        if (num <= 0 || num > 3999) return num.toString()
        val romanPairs = listOf(
            1000 to "M", 900 to "CM", 500 to "D", 400 to "CD",
            100 to "C", 90 to "XC", 50 to "L", 40 to "XL",
            10 to "X", 9 to "IX", 5 to "V", 4 to "IV", 1 to "I"
        )
        var n = num
        val result = StringBuilder()
        for ((value, symbol) in romanPairs) {
            while (n >= value) {
                result.append(symbol)
                n -= value
            }
        }
        return result.toString()
    }

    /**
     * Set a counter value directly.
     */
    fun set(name: String, value: Int) {
        values[name] = value
        localCounters.add(name)
    }

    /**
     * Increment a counter.
     */
    fun increment(name: String, by: Int = 1) {
        values[name] = get(name) + by
        // If this is a new counter at this level, mark it as local
        if (name !in values) {
            localCounters.add(name)
        }
    }

    /**
     * Reset a counter, creating a new scope at this level.
     */
    fun reset(name: String, value: Int = 0) {
        values[name] = value
        localCounters.add(name) // Mark as locally scoped
    }

    /**
     * Apply counter configuration.
     */
    fun applyConfig(config: CounterConfig) {
        config.reset.forEach { (name, value) -> reset(name, value) }
        config.set.forEach { (name, value) -> set(name, value) }
        config.increment.forEach { (name, value) -> increment(name, value) }
    }

    /**
     * Create a child scope with this state as parent.
     */
    fun createChildScope(): CounterState {
        return CounterState(
            values = mutableMapOf(),
            parent = this,
            localCounters = mutableSetOf()
        )
    }

    /**
     * Check if a counter exists in this scope or any parent.
     */
    fun hasCounter(name: String): Boolean {
        return name in values || (parent?.hasCounter(name) ?: false)
    }
}

/**
 * CompositionLocal for counter state.
 */
val LocalCounterState = compositionLocalOf { CounterState() }

/**
 * Provider for counter state with proper hierarchy support.
 *
 * Creates a new counter scope that inherits from the parent.
 * Counters reset at this level create new scopes, allowing
 * counters() to show the full hierarchy.
 */
@Composable
fun CounterStateProvider(
    config: CounterConfig = CounterConfig(),
    content: @Composable () -> Unit
) {
    val parentState = LocalCounterState.current

    // Create a child scope that links to parent for hierarchy
    val state = remember(parentState, config) {
        val childState = if (config.hasCounters) {
            // Create child scope with parent reference for hierarchy
            parentState.createChildScope().also { it.applyConfig(config) }
        } else {
            // No counter changes at this level, reuse parent
            parentState
        }
        childState
    }

    CompositionLocalProvider(LocalCounterState provides state) {
        content()
    }
}

// ==================== ATTRIBUTE PROVIDER ====================

/**
 * Interface for providing attribute values for CSS attr() function.
 *
 * In CSS, attr() retrieves an attribute's value from the element. In SDUI context,
 * this maps to component data/properties that can be referenced by name.
 *
 * ## Usage
 * ```kotlin
 * // Define custom attribute provider
 * val myProvider = AttributeProvider { name ->
 *     when (name) {
 *         "data-price" -> "$19.99"
 *         "data-count" -> "5"
 *         else -> null
 *     }
 * }
 *
 * // Provide to composition
 * AttributeProviderProvider(myProvider) {
 *     // Content can now use attr(data-price) etc.
 * }
 * ```
 */
fun interface AttributeProvider {
    /**
     * Get the value of an attribute by name.
     *
     * @param name The attribute name (e.g., "data-tooltip", "aria-label", "href")
     * @return The attribute value as a string, or null if not found
     */
    fun getAttribute(name: String): String?

    companion object {
        /**
         * Empty provider that returns null for all attributes.
         */
        val Empty = AttributeProvider { null }

        /**
         * Create a provider from a map of attribute name to value.
         */
        fun fromMap(attributes: Map<String, String>): AttributeProvider =
            AttributeProvider { name -> attributes[name] }

        /**
         * Create a provider from a component's data properties.
         */
        fun fromData(data: Map<String, Any?>): AttributeProvider =
            AttributeProvider { name -> data[name]?.toString() }
    }
}

/**
 * CompositionLocal for attribute provider.
 */
val LocalAttributeProvider = compositionLocalOf<AttributeProvider> { AttributeProvider.Empty }

/**
 * Provider for element attributes.
 *
 * @param provider The attribute provider to use
 * @param content The composable content
 */
@Composable
fun AttributeProviderProvider(
    provider: AttributeProvider,
    content: @Composable () -> Unit
) {
    CompositionLocalProvider(LocalAttributeProvider provides provider) {
        content()
    }
}

/**
 * Provider for element attributes using a map.
 *
 * @param attributes Map of attribute name to value
 * @param content The composable content
 */
@Composable
fun AttributeProviderProvider(
    attributes: Map<String, String>,
    content: @Composable () -> Unit
) {
    val provider = remember(attributes) { AttributeProvider.fromMap(attributes) }
    CompositionLocalProvider(LocalAttributeProvider provides provider) {
        content()
    }
}
