package com.styleconverter.runtime.typography

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.styleconverter.runtime.PropertyRegistry
import com.styleconverter.runtime.core.types.ValueExtractors
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.floatOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * Extracts typography-related configuration from IR properties.
 *
 * ## Supported Properties
 * - FontFamily: Font family name or generic family
 * - FontSize: Font size (IRLength format)
 * - FontWeight: Weight (100-900 or keywords)
 * - FontStyle: Style (normal, italic, oblique)
 * - LetterSpacing: Letter spacing (IRLength format)
 * - LineHeight: Line height (number multiplier or IRLength)
 * - TextAlign: Text alignment (start, end, center, justify)
 * - TextDecorationLine: Text decoration (underline, line-through)
 * - TextOverflow: Overflow behavior (clip, ellipsis, visible)
 * - Color: Text color (IRColor format)
 * - TextTransform: Text transformation (uppercase, lowercase, capitalize)
 * - TextIndent: First line indentation (IRLength format)
 * - WordSpacing: Word spacing (IRLength format)
 * - WhiteSpace: White space handling
 * - LineClamp: Maximum visible lines
 *
 * ## IR Formats
 *
 * ### FontFamily
 * ```json
 * { "families": ["Roboto", "sans-serif"] }
 * // or just: "sans-serif"
 * ```
 *
 * ### FontSize
 * ```json
 * { "px": 16.0 }
 * // or with original: { "px": 16.0, "original": { "v": 1.0, "u": "rem" } }
 * ```
 *
 * ### FontWeight
 * ```json
 * 700
 * // or: { "weight": 700, "original": "bold" }
 * // or: "bold"
 * ```
 *
 * ### LineHeight
 * ```json
 * { "multiplier": 1.5 }
 * // or: { "px": 24.0 }
 * // or: 1.5
 * ```
 */
object TypographyExtractor {

    // css-fonts-4 §2.5: bare `oblique` means `oblique 14deg`, and 14deg is
    // the slant at which Chromium's synthetic oblique kicks in on the
    // roman-only harness Inter — pinned empirically by the wave-6 web
    // captures (14deg/18deg == italic pixel-identical; 0/-10/11.46deg ==
    // normal pixel-identical). Shared by extractFontStyle below.
    private const val OBLIQUE_SLANT_THRESHOLD_DEG = 14.0

    init {
        // Phase 6: claim the entire CSS Fonts + CSS Text + CSS Text-Decoration
        // surface that this monolithic extractor (plus its TextEmphasis,
        // FontVariant, FontSynthesis companions) already handles, plus the
        // long tail of spec properties we parse but do not yet render on
        // Compose. (Retro sweep P2a, A6#8/A6#7: registration "stops the
        // legacy PropertyApplier switch from re-handling these IDs" was
        // never true on Compose — nothing consults PropertyRegistry at
        // render time, and both the `PropertyApplier` interface and
        // `TextFormattingApplier` were unreferenced and are deleted.
        // Rendering happens inside TextStyleApplier and, for the
        // paragraph-level bits, ComponentRenderer's own text path.)
        //
        // Sibling extractors own the five sub-families we delegate to:
        //   typography/advanced → AlignmentBaseline, BaselineShift, …
        //   typography/ruby     → Ruby*
        //   typography/text     → WritingMode, TextWrap*, HyphenateLimit*, …
        //   typography          → TextTransform, WhiteSpace, … (TextFormattingExtractor)
        //
        // CSS specs:
        //   Fonts 4          https://drafts.csswg.org/css-fonts-4/
        //   Text 4           https://drafts.csswg.org/css-text-4/
        //   Text-Decoration 4 https://drafts.csswg.org/css-text-decor-4/
        //   Inline 3         https://drafts.csswg.org/css-inline-3/
        PropertyRegistry.migrated(
            // ---- Core font descriptors (rendered via Compose TextStyle) ----
            "FontFamily", "FontSize", "FontWeight", "FontStyle", "FontStretch",
            // Retrospective R3 (A7#4): `font-size-adjust` IS rendered — the
            // used glyph size is scaled by the metric ratio (css-fonts-4 §2.6;
            // FontSizeAdjust.kt, hooked in TextStyleApplier.extractTextStyle).
            // It sat in the parse-only group below while the iOS twin applied
            // it since fidelity wave 2, a false "migrated" claim the audit
            // measured (zero corpus carriers, so no gate cell depended on it).
            "FontSizeAdjust",
            // ---- Font variant / feature / synthesis ----
            // extractFontVariantConfig() and extractFontSynthesisConfig() below.
            "FontVariantCaps", "FontVariantLigatures", "FontVariantNumeric",
            "FontVariantEastAsian", "FontVariantEmoji", "FontVariantPosition",
            "FontVariantAlternates", "FontFeatureSettings", "FontKerning",
            "FontOpticalSizing", "FontVariationSettings",
            "FontSynthesisWeight", "FontSynthesisStyle", "FontSynthesisSmallCaps",
            // FontSynthesisPosition is proposed CSS Fonts 5 — parse-only.
            "FontSynthesisPosition",
            // ---- Font identity / metadata (no Compose analogue — parse-only) ----
            "FontDisplay", "FontLanguageOverride", "FontNamedInstance",
            "FontPalette", "FontSmooth",
            "FontMinSize", "FontMaxSize",
            // ---- Caret (routed to AccentExtractor for actual rendering but
            //      the IR property lives under typography so we claim it
            //      here to close the category.) ----
            "CaretColor",
            // ---- Core text layout ----
            "LetterSpacing", "LineHeight", "WordSpacing",
            "TextAlign", "TextAlignLast", "TextAlignAll", "TextJustify",
            "TextOverflow",
            // ---- Text decoration family (rendered via TextDecorationConfig) ----
            "TextDecorationLine", "TextDecorationColor", "TextDecorationStyle",
            "TextDecorationThickness", "TextUnderlineOffset", "TextUnderlinePosition",
            // TextDecorationSkip* are parse-only — Compose has no API for them.
            "TextDecorationSkip", "TextDecorationSkipInk",
            // ---- Text emphasis (PARSE-ONLY on Compose: the overlay object
            // this line credited, TextEmphasisApplier, had no caller and was
            // deleted by the retro P2a sweep) ----
            "TextEmphasis", "TextEmphasisStyle", "TextEmphasisColor", "TextEmphasisPosition",
            // ---- Shadows, vertical-align, line-clamp ----
            "TextShadow", "VerticalAlign", "VerticalAlignLast",
            "LineClamp", "MaxLines", "LineBreak",
            // ---- CSS-Text-4 long tail (parse-only on Compose today) ----
            "TextAnchor",              // SVG text anchor
            "TextAutospace",           // CJK autospace
            "TextBoxEdge", "TextBoxTrim",
            "TextCombineUpright",      // tate-chu-yoko
            "TextGroupAlign",
            "TextRendering",           // geometricPrecision/optimizeSpeed
            "TextSizeAdjust",          // WebKit text zoom
            "TextSpaceCollapse", "TextSpaceTrim", "TextSpacing", "TextSpacingTrim",
            "WordSpaceTransform",
            "BlockEllipsis",
            "HangingPunctuation",
            // ---- Initial-letter / drop-cap (parse-only) ----
            "InitialLetter", "InitialLetterAlign",
            // ---- Line grid / snap / height-step (CSS Line Grid 3, parse-only) ----
            "LineGrid", "LineSnap", "LineHeightStep",
            // ---- Widows/Orphans — paging-only, parse-only on mobile ----
            "Orphans", "Widows",
            // ---- SVG-only kerning + glyph orientation (parse-only) ----
            "Kerning", "GlyphOrientationHorizontal", "GlyphOrientationVertical",
            owner = "typography"
        )
    }

    /**
     * Extract a complete TypographyConfig from a list of property type/data pairs.
     *
     * @param properties List of (propertyType, data) pairs from IR
     * @return TypographyConfig with all extracted values
     */
    fun extractTypographyConfig(properties: List<Pair<String, JsonElement?>>): TypographyConfig {
        var config = TypographyConfig()

        // For extended text decoration, we need to accumulate values
        var decoLine: TextDecoration? = null
        var decoColor: Color? = null
        var decoThickness: Float? = null
        var decoStyle: TextDecorationStyle = TextDecorationStyle.SOLID
        var decoUnderlineOffset: Float? = null
        var decoUnderlinePosition: TextUnderlinePosition = TextUnderlinePosition.AUTO

        // Pre-resolve FontSize so a unitless `line-height: <n>` that
        // appears BEFORE FontSize in property order still multiplies
        // against the right base. CSS author order is not guaranteed.
        val preResolvedFontSp: Float? = properties
            .firstOrNull { it.first == "FontSize" }
            ?.let { extractFontSize(it.second)?.value }

        for ((type, data) in properties) {
            config = when (type) {
                "FontFamily" -> config.copy(fontFamily = extractFontFamily(data))
                "FontSize" -> config.copy(fontSize = extractFontSize(data))
                "FontWeight" -> config.copy(fontWeight = extractFontWeight(data))
                "FontStyle" -> config.copy(fontStyle = extractFontStyle(data))
                "FontStretch" -> config.copy(fontStretch = extractFontStretch(data))
                "LetterSpacing" -> config.copy(letterSpacing = extractLetterSpacing(data))
                "LineHeight" -> config.copy(lineHeight = extractLineHeight(data, preResolvedFontSp))
                "TextAlign" -> config.copy(textAlign = extractTextAlign(data))
                "TextAlignLast" -> config.copy(textAlignLast = extractTextAlignLast(data))
                "TextDecorationLine" -> {
                    decoLine = extractTextDecoration(data)
                    config.copy(textDecoration = decoLine)
                }
                "TextDecorationColor" -> {
                    decoColor = ValueExtractors.extractColor(data)
                    config
                }
                "TextDecorationThickness" -> {
                    decoThickness = ValueExtractors.extractDp(data)?.value
                    config
                }
                "TextDecorationStyle" -> {
                    decoStyle = extractTextDecorationStyle(data)
                    config
                }
                "TextUnderlineOffset" -> {
                    decoUnderlineOffset = ValueExtractors.extractDp(data)?.value
                    config
                }
                "TextUnderlinePosition" -> {
                    decoUnderlinePosition = extractTextUnderlinePosition(data)
                    config
                }
                "TextOverflow" -> config.copy(textOverflow = extractTextOverflow(data))
                "Color" -> config.copy(color = extractTextColor(data))
                "TextTransform" -> config.copy(textTransform = extractTextTransform(data))
                "TextIndent" -> config.copy(textIndent = extractTextIndent(data))
                "WordSpacing" -> config.copy(wordSpacing = extractWordSpacing(data))
                "WhiteSpace" -> config.copy(whiteSpace = extractWhiteSpace(data))
                // Retrospective R3 (A5#4): the count read stays as it was; the
                // marker component (`no-ellipsis` / "") of the same declaration
                // is folded alongside it through the shared LineClampWire reader
                // — css-overflow-4 §5.1's two-value grammar, one declaration.
                "LineClamp" -> config.copy(
                    lineClamp = extractLineClamp(data),
                    lineClampMarkerSuppressed = LineClampWire.markerSuppressed(data)
                )
                "MaxLines" -> config.copy(maxLines = extractMaxLines(data))
                "TextShadow" -> config.copy(textShadow = extractTextShadow(data))
                "VerticalAlign" -> config.copy(baselineShift = extractBaselineShift(data))
                "TabSize" -> config.copy(tabSize = extractTabSize(data))
                "Direction" -> config.copy(direction = extractDirection(data))
                "LineBreak" -> config.copy(lineBreak = extractLineBreakMode(data))
                "WordBreak" -> config.copy(wordBreak = extractWordBreak(data))
                "OverflowWrap", "WordWrap" -> config.copy(overflowWrap = extractOverflowWrap(data))
                "Hyphens" -> config.copy(hyphens = extractHyphens(data))
                "HyphenateCharacter" -> config.copy(hyphenateCharacter = ValueExtractors.extractKeyword(data))
                "TextJustify" -> config.copy(textJustify = extractTextJustify(data))
                else -> config
            }
        }

        // wave-36 lane M8 — the UA fixed-default font size. An element that
        // declares NO font-size but whose FIRST declared family is the
        // `monospace` generic computes to 13px, not 16 (CSS Fonts 4 §3.5's
        // `medium` keyword resolved against `defaultFixedFontSize`; see
        // [MonospaceUAFontSize] for the two pixel measurements that pin it).
        // It has to land HERE, on the extracted config, because
        // StyleApplier.buildSpacingContext reads `config.typography.fontSize`
        // as the resolution base for every font-relative SIZING unit — and
        // block-ellipsis-001's `width: 63.1ch` is exactly such a unit, so a
        // 16px base mis-sized the box as well as the glyphs.
        if (config.fontSize == null) {
            MonospaceUAFontSize.resolveSpFromPairs(properties)?.let { config = config.copy(fontSize = it.sp) }
        }

        // Build extended text decoration if any decoration properties were set
        if (decoLine != null || decoColor != null || decoThickness != null ||
            decoUnderlineOffset != null || decoUnderlinePosition != TextUnderlinePosition.AUTO) {
            config = config.copy(
                textDecorationExtended = TextDecorationConfig(
                    line = decoLine,
                    color = decoColor,
                    thickness = decoThickness?.dp,
                    style = decoStyle,
                    underlineOffset = decoUnderlineOffset?.dp,
                    underlinePosition = decoUnderlinePosition
                )
            )
        }

        return config
    }

    /**
     * Extract font family from IR data.
     *
     * Wave 24 (lane LF, B-RC7): unified onto [CssFontFamilyResolver], the
     * SAME resolver TextStyleApplier uses. The old body ran the payload
     * through `ValueExtractors.extractKeyword`, which returns null for a
     * `JsonArray` — and the canonical converter wire for FontFamily is
     * ALWAYS an array (verified live: `["monospace"]`, `["Helvetica
     * Neue","Helvetica","Arial","sans-serif"]`). So every real
     * declaration extracted as null here, silently handing
     * `ChUnitMetrics.measure` (StyleApplier.buildSpacingContext, the `ch`
     * unit basis) and `TypographyApplier.buildTextStyle` a null family
     * while the glyphs on screen were painted from a DIFFERENT resolver.
     * One resolver now answers both.
     *
     * Handles formats (see [CssFontFamilyResolver.families]):
     * - Array of names: ["Inter", "sans-serif"] — the canonical wire
     * - Object with families array: { "families": ["Roboto", "sans-serif"] }
     * - String keyword: "sans-serif", "serif", "monospace", "cursive"
     *
     * @param json JSON element containing font family data
     * @return FontFamily, or null if not extractable
     */
    private fun extractFontFamily(json: JsonElement?): FontFamily? =
        CssFontFamilyResolver.resolve(json)

    /**
     * Extract font size from IR data.
     *
     * Converts pixel values to sp (scalable pixels) for accessibility.
     *
     * @param json JSON element containing font size data (IRLength format)
     * @return TextUnit in sp, or null if not extractable
     */
    private fun extractFontSize(json: JsonElement?): TextUnit? {
        val dp = ValueExtractors.extractDp(json) ?: return null
        return dp.value.sp
    }

    /**
     * Extract font weight from IR data.
     *
     * Handles formats:
     * - Direct numeric: 400, 700
     * - Object with weight: { "weight": 700 }
     * - Keyword: "normal", "bold"
     *
     * @param json JSON element containing font weight data
     * @return FontWeight, or null if not extractable
     */
    private fun extractFontWeight(json: JsonElement?): FontWeight? {
        val weight = ValueExtractors.extractFontWeight(json) ?: return null
        return when (weight) {
            100 -> FontWeight.Thin
            200 -> FontWeight.ExtraLight
            300 -> FontWeight.Light
            400 -> FontWeight.Normal
            500 -> FontWeight.Medium
            600 -> FontWeight.SemiBold
            700 -> FontWeight.Bold
            800 -> FontWeight.ExtraBold
            900 -> FontWeight.Black
            else -> FontWeight(weight.coerceIn(100, 900))
        }
    }

    /**
     * Extract font style from IR data.
     *
     * CSS values: normal, italic, oblique, oblique <angle>.
     * `oblique <angle>` arrives as {"oblique":{"deg":N,…}} on the live wire.
     * FontStylePropertyParser.kt normalizes ALL angle units (deg/rad/grad/
     * turn — grad suffix-order bug fixed) to a numeric "deg", clamps it to
     * css-fonts-4 §2.4's [-90, 90] band, and REJECTS the whole declaration
     * on an unparseable angle — so a well-formed wire always carries a real
     * "deg" (non-deg sources add an "original" key we ignore).
     *
     * Compose has no per-angle oblique — but neither does the reference
     * render: every harness bundles roman-only Inter, so Chromium
     * SYNTHESIZES the slant with one FIXED skew (Skia textSkewX -0.25,
     * ≈14deg) once the requested angle reaches css-fonts-4 §2.5's 14deg
     * default oblique angle, and leaves the roman upright below it
     * (wave-6 captures: 14deg/18deg pixel-identical to italic;
     * 0deg/-10deg/11.46deg pixel-identical to normal). Compose's fake
     * italic uses the SAME -0.25 skew (TextPaint#setTextSkewX via the
     * default FontSynthesis.All), so the threshold map below reproduces
     * the web output exactly — a per-angle skew would not.
     *
     * @param json JSON element containing font style data
     * @return FontStyle, or null if not extractable
     */
    private fun extractFontStyle(json: JsonElement?): FontStyle? {
        // Object shape: `oblique <angle>` → threshold against 14deg.
        (json as? JsonObject)?.get("oblique")?.let { obliquePayload ->
            // Malformed oblique payload (no numeric "deg") → null, so the
            // drop stays tracker-visible instead of guessing a slant.
            val deg = (obliquePayload as? JsonObject)
                ?.get("deg")?.jsonPrimitive?.doubleOrNull ?: return null
            return if (deg >= OBLIQUE_SLANT_THRESHOLD_DEG) FontStyle.Italic
                   else FontStyle.Normal
        }
        val style = ValueExtractors.extractKeyword(json)?.lowercase() ?: return null
        return when (style) {
            // Bare `oblique` = `oblique 14deg` (css-fonts-4 §2.5 default),
            // exactly at the threshold → slants like italic everywhere.
            "italic", "oblique" -> FontStyle.Italic
            "normal" -> FontStyle.Normal
            else -> null
        }
    }

    /**
     * Extract letter spacing from IR data.
     *
     * @param json JSON element containing letter spacing data (IRLength format)
     * @return TextUnit in sp, or null if not extractable
     */
    private fun extractLetterSpacing(json: JsonElement?): TextUnit? {
        val dp = ValueExtractors.extractDp(json) ?: return null
        return dp.value.sp
    }

    /**
     * Extract line height from IR data.
     *
     * Handles formats:
     * - Number (multiplier): 1.5 -> multiplied by base font size (default 16)
     * - Length (IRLength): { "px": 24.0 } -> direct sp value
     * - Keyword: "normal" -> the wire's legacy 1.2 compatibility multiplier
     *   (wave 22, lane FONT: the CSS-correct font-natural reading is applied
     *   WPT-gated in ComponentRenderer, not here — see the body comment)
     *
     * @param json JSON element containing line height data
     * @return TextUnit in sp, or null if not extractable
     */
    private fun extractLineHeight(json: JsonElement?, fontSizeSp: Float? = null): TextUnit? {
        // Wave 22 (lane FONT) note — twin of the TextStyleApplier comment: a
        // DECLARED `line-height: normal` still consumes the wire's legacy 1.2
        // compatibility multiplier here on purpose. The keyword's CSS-correct
        // answer (the face's own metrics) is applied WPT-GATED in
        // ComponentRenderer via LineHeightNormal.lineBoxSource, so the
        // committed dark-stage baselines that render through this extractor
        // keep the historical 1.2 box byte-for-byte.
        // The IR emits LineHeight as either `{ "px": N }` (length) or
        // `{ "multiplier": N, "original": ... }` (CSS unitless multiplier).
        // Try the multiplier path first via the JSON-object lookup so
        // the multiplier × font-size resolution lands on the correct
        // base when font-size was set in the same property pass.
        if (json is JsonObject) {
            val mult = json["multiplier"]?.let {
                if (it is kotlinx.serialization.json.JsonPrimitive) it.floatOrNull else null
            }
            if (mult != null) {
                // Use the rendered font-size (set earlier in the same
                // extractor pass) rather than the 16sp body default —
                // matches CSS spec: `line-height: 2` on a 14px element
                // computes to 28px line-box, not 32px.
                val base = fontSizeSp ?: 16f
                return (mult * base).sp
            }
        }
        // Fallback: extractFloat handles raw numbers (some legacy IR
        // shapes emit just `2.0`); still uses fontSizeSp when known.
        val floatValue = ValueExtractors.extractFloat(json)
        if (floatValue != null) {
            return (floatValue * (fontSizeSp ?: 16f)).sp
        }
        // Try extracting as length
        val dp = ValueExtractors.extractDp(json) ?: return null
        return dp.value.sp
    }

    /**
     * Extract text alignment from IR data.
     *
     * CSS values: left, right, center, justify, start, end
     *
     * @param json JSON element containing text align data
     * @return TextAlign, or null if not extractable
     */
    private fun extractTextAlign(json: JsonElement?): TextAlign? {
        val align = ValueExtractors.extractKeyword(json)?.lowercase() ?: return null
        return when (align) {
            "left", "start" -> TextAlign.Start
            "right", "end" -> TextAlign.End
            "center" -> TextAlign.Center
            "justify" -> TextAlign.Justify
            else -> null
        }
    }

    /**
     * Extract text decoration from IR data.
     *
     * CSS values: underline, line-through, overline, none
     * Note: Compose doesn't support overline.
     *
     * @param json JSON element containing text decoration data
     * @return TextDecoration, or null if not extractable
     */
    private fun extractTextDecoration(json: JsonElement?): TextDecoration? {
        val decoration = ValueExtractors.extractKeyword(json)?.lowercase() ?: return null
        return when (decoration) {
            "underline" -> TextDecoration.Underline
            "line-through" -> TextDecoration.LineThrough
            "none" -> TextDecoration.None
            else -> null
        }
    }

    /**
     * Extract text overflow behavior from IR data.
     *
     * CSS values: clip, ellipsis, visible
     *
     * @param json JSON element containing text overflow data
     * @return TextOverflow, or null if not extractable
     */
    private fun extractTextOverflow(json: JsonElement?): TextOverflow? {
        val overflow = ValueExtractors.extractKeyword(json)?.lowercase() ?: return null
        return when (overflow) {
            "clip" -> TextOverflow.Clip
            "ellipsis" -> TextOverflow.Ellipsis
            "visible" -> TextOverflow.Visible
            else -> null
        }
    }

    /**
     * Extract text color from IR data.
     *
     * @param json JSON element containing color data (IRColor format)
     * @return Color, or null if not extractable (e.g., var(), currentColor)
     */
    private fun extractTextColor(json: JsonElement?): Color? {
        return ValueExtractors.extractColor(json)
    }

    /**
     * Extract text transform from IR data.
     *
     * CSS values: none, uppercase, lowercase, capitalize
     * Note: Compose doesn't have built-in text-transform; must be applied to string.
     *
     * @param json JSON element containing text transform data
     * @return TextTransform, or null if not extractable
     */
    private fun extractTextTransform(json: JsonElement?): TextTransform? {
        val transform = ValueExtractors.extractKeyword(json)?.lowercase() ?: return null
        return when (transform) {
            "uppercase" -> TextTransform.UPPERCASE
            "lowercase" -> TextTransform.LOWERCASE
            "capitalize" -> TextTransform.CAPITALIZE
            "none" -> TextTransform.NONE
            else -> null
        }
    }

    /**
     * Extract text indent from IR data.
     *
     * @param json JSON element containing text indent data (IRLength format)
     * @return TextUnit in sp, or null if not extractable
     */
    private fun extractTextIndent(json: JsonElement?): TextUnit? {
        val dp = ValueExtractors.extractDp(json) ?: return null
        return dp.value.sp
    }

    /**
     * Extract word spacing from IR data.
     *
     * @param json JSON element containing word spacing data (IRLength format)
     * @return TextUnit in sp, or null if not extractable
     */
    private fun extractWordSpacing(json: JsonElement?): TextUnit? {
        val dp = ValueExtractors.extractDp(json) ?: return null
        return dp.value.sp
    }

    /**
     * Extract white space handling from IR data.
     *
     * CSS values: normal, nowrap, pre, pre-wrap, pre-line, break-spaces
     *
     * @param json JSON element containing white space data
     * @return WhiteSpace, or null if not extractable
     */
    private fun extractWhiteSpace(json: JsonElement?): WhiteSpace? {
        val ws = ValueExtractors.extractKeyword(json)?.lowercase() ?: return null
        return when (ws) {
            "normal" -> WhiteSpace.NORMAL
            "nowrap" -> WhiteSpace.NOWRAP
            "pre" -> WhiteSpace.PRE
            "pre-wrap" -> WhiteSpace.PRE_WRAP
            "pre-line" -> WhiteSpace.PRE_LINE
            "break-spaces" -> WhiteSpace.BREAK_SPACES
            else -> null
        }
    }

    /**
     * Extract line clamp value from IR data.
     *
     * CSS: -webkit-line-clamp
     *
     * @param json JSON element containing line clamp data
     * @return Int number of lines, or null if not extractable
     */
    private fun extractLineClamp(json: JsonElement?): Int? {
        if (json == null) return null
        // Handle object format: { "type": "lines", "count": 2.0 }
        if (json is JsonObject) {
            val type = json["type"]?.jsonPrimitive?.toString()?.trim('"')
            if (type == "none") return null
            if (type == "lines") {
                // Wave-19 skeptic fix: a sub-1 count is outside the
                // css-overflow-4 §5 grammar (<integer [1,∞]>) → clamp OFF,
                // matching the iOS twin (LineClampExtractor). Without the
                // guard a live `line-clamp: 0` wire ({"type":"lines",
                // "count":0.0} — the converter accepts it) flowed into
                // Text(maxLines = 0), which Compose's TextDelegate rejects
                // with require(maxLines > 0) — a render crash.
                return json["count"]?.jsonPrimitive?.floatOrNull?.toInt()
                    ?.takeIf { it >= 1 }
            }
        }
        return ValueExtractors.extractInt(json)
    }

    /**
     * Extract max-lines value from IR data.
     */
    private fun extractMaxLines(json: JsonElement?): Int? {
        if (json == null) return null
        if (json is JsonObject) {
            val type = json["type"]?.jsonPrimitive?.toString()?.trim('"')
            if (type == "none") return null
            if (type == "count") {
                val value = json["value"]
                return if (value is JsonObject) {
                    value["value"]?.jsonPrimitive?.intOrNull
                } else {
                    value?.jsonPrimitive?.intOrNull
                }
            }
        }
        return ValueExtractors.extractInt(json)
    }

    /**
     * Extract font stretch as percentage (50-200, where 100 is normal).
     */
    private fun extractFontStretch(json: JsonElement?): Float? {
        if (json == null) return null
        return when (json) {
            is kotlinx.serialization.json.JsonPrimitive -> {
                json.floatOrNull ?: when (json.toString().trim('"').lowercase()) {
                    "ultra-condensed" -> 50f
                    "extra-condensed" -> 62.5f
                    "condensed" -> 75f
                    "semi-condensed" -> 87.5f
                    "normal" -> 100f
                    "semi-expanded" -> 112.5f
                    "expanded" -> 125f
                    "extra-expanded" -> 150f
                    "ultra-expanded" -> 200f
                    else -> null
                }
            }
            is JsonObject -> {
                json["percentage"]?.jsonPrimitive?.floatOrNull
                    ?: json["value"]?.jsonPrimitive?.floatOrNull
            }
            else -> null
        }
    }

    /**
     * Extract text shadow from IR data.
     */
    private fun extractTextShadow(json: JsonElement?): TextShadowConfig? {
        if (json == null) return null
        // TextShadow is typically an array
        val array = json as? JsonArray
        if (array == null || array.isEmpty()) return null

        val firstShadow = array[0] as? JsonObject ?: return null
        val offsetX = firstShadow["x"]?.let { ValueExtractors.extractDp(it)?.value } ?: 0f
        val offsetY = firstShadow["y"]?.let { ValueExtractors.extractDp(it)?.value } ?: 0f
        val blur = firstShadow["blur"]?.let { ValueExtractors.extractDp(it)?.value } ?: 0f
        val color = firstShadow["c"]?.let { ValueExtractors.extractColor(it) }
            ?: firstShadow["color"]?.let { ValueExtractors.extractColor(it) }
            ?: Color.Black

        return TextShadowConfig(
            offsetX = offsetX.dp,
            offsetY = offsetY.dp,
            blurRadius = blur.dp,
            color = color
        )
    }

    /**
     * Extract baseline shift from vertical-align property.
     */
    private fun extractBaselineShift(json: JsonElement?): BaselineShift? {
        val keyword = ValueExtractors.extractKeyword(json)?.lowercase() ?: return null
        return when (keyword) {
            "sub" -> BaselineShift.Subscript
            "super" -> BaselineShift.Superscript
            "baseline" -> BaselineShift.None
            else -> null
        }
    }

    /**
     * Extract tab size configuration.
     */
    private fun extractTabSize(json: JsonElement?): TabSizeConfig? {
        if (json == null) return null
        return when (json) {
            is kotlinx.serialization.json.JsonPrimitive -> {
                val spaces = json.intOrNull
                if (spaces != null) TabSizeConfig(spaces = spaces, pixels = null)
                else null
            }
            is JsonObject -> {
                val type = json["type"]?.jsonPrimitive?.toString()?.trim('"')
                when (type) {
                    "number" -> {
                        val value = json["value"]
                        val spaces = if (value is JsonObject) {
                            value["value"]?.jsonPrimitive?.intOrNull
                        } else {
                            value?.jsonPrimitive?.intOrNull
                        }
                        TabSizeConfig(spaces = spaces ?: 8, pixels = null)
                    }
                    "length" -> {
                        val pixels = json["length"]?.let { ValueExtractors.extractDp(it)?.value }
                        TabSizeConfig(spaces = null, pixels = pixels)
                    }
                    else -> {
                        val spaces = json["value"]?.jsonPrimitive?.intOrNull
                            ?: json["spaces"]?.jsonPrimitive?.intOrNull
                        TabSizeConfig(spaces = spaces ?: 8, pixels = null)
                    }
                }
            }
            else -> null
        }
    }

    /**
     * Extract text direction from IR data.
     */
    private fun extractDirection(json: JsonElement?): DirectionMode? {
        val keyword = ValueExtractors.extractKeyword(json)?.uppercase() ?: return null
        return when (keyword) {
            "RTL" -> DirectionMode.RTL
            "LTR" -> DirectionMode.LTR
            else -> null
        }
    }

    /**
     * Extract line break mode from IR data.
     */
    private fun extractLineBreakMode(json: JsonElement?): LineBreakMode? {
        val keyword = ValueExtractors.extractKeyword(json)?.uppercase()?.replace("-", "_") ?: return null
        return try {
            LineBreakMode.valueOf(keyword)
        } catch (e: IllegalArgumentException) {
            null
        }
    }

    /**
     * Extract word break mode from IR data.
     */
    private fun extractWordBreak(json: JsonElement?): WordBreakMode? {
        val keyword = ValueExtractors.extractKeyword(json)?.uppercase()?.replace("-", "_") ?: return null
        return try {
            WordBreakMode.valueOf(keyword)
        } catch (e: IllegalArgumentException) {
            null
        }
    }

    /**
     * Extract overflow wrap mode from IR data.
     */
    private fun extractOverflowWrap(json: JsonElement?): OverflowWrapMode? {
        val keyword = ValueExtractors.extractKeyword(json)?.uppercase()?.replace("-", "_") ?: return null
        return try {
            OverflowWrapMode.valueOf(keyword)
        } catch (e: IllegalArgumentException) {
            null
        }
    }

    /**
     * Extract hyphens mode from IR data.
     */
    private fun extractHyphens(json: JsonElement?): HyphensMode? {
        val keyword = ValueExtractors.extractKeyword(json)?.uppercase() ?: return null
        return try {
            HyphensMode.valueOf(keyword)
        } catch (e: IllegalArgumentException) {
            null
        }
    }

    /**
     * Extract text justify mode from IR data.
     */
    private fun extractTextJustify(json: JsonElement?): TextJustifyMode? {
        val keyword = ValueExtractors.extractKeyword(json)?.uppercase()?.replace("-", "_") ?: return null
        return try {
            TextJustifyMode.valueOf(keyword)
        } catch (e: IllegalArgumentException) {
            null
        }
    }

    /**
     * Extract text align last from IR data.
     */
    private fun extractTextAlignLast(json: JsonElement?): TextAlignLast? {
        val keyword = ValueExtractors.extractKeyword(json)?.uppercase() ?: return null
        return try {
            TextAlignLast.valueOf(keyword)
        } catch (e: IllegalArgumentException) {
            null
        }
    }

    /**
     * Extract text decoration style from IR data.
     */
    private fun extractTextDecorationStyle(json: JsonElement?): TextDecorationStyle {
        val keyword = ValueExtractors.extractKeyword(json)?.uppercase() ?: return TextDecorationStyle.SOLID
        return try {
            TextDecorationStyle.valueOf(keyword)
        } catch (e: IllegalArgumentException) {
            TextDecorationStyle.SOLID
        }
    }

    /**
     * Extract text underline position from IR data.
     *
     * CSS values: auto, under, left, right, from-font
     */
    private fun extractTextUnderlinePosition(json: JsonElement?): TextUnderlinePosition {
        val keyword = ValueExtractors.extractKeyword(json)?.uppercase()?.replace("-", "_")
            ?: return TextUnderlinePosition.AUTO
        return try {
            TextUnderlinePosition.valueOf(keyword)
        } catch (e: IllegalArgumentException) {
            TextUnderlinePosition.AUTO
        }
    }

    // ==================== TEXT EMPHASIS ====================

    /**
     * Extract text emphasis configuration from properties.
     *
     * CSS properties: text-emphasis-style, text-emphasis-color, text-emphasis-position
     */
    fun extractTextEmphasisConfig(properties: List<Pair<String, JsonElement?>>): TextEmphasisConfig {
        var style = TextEmphasisStyle.NONE
        var color: Color? = null
        var position = TextEmphasisPosition.OVER_RIGHT

        for ((type, data) in properties) {
            when (type) {
                "TextEmphasisStyle" -> style = extractTextEmphasisStyle(data)
                "TextEmphasisColor" -> color = ValueExtractors.extractColor(data)
                "TextEmphasisPosition" -> position = extractTextEmphasisPosition(data)
                "TextEmphasis" -> {
                    // Shorthand combines style and optionally color
                    if (data is JsonObject) {
                        data["style"]?.let { style = extractTextEmphasisStyle(it) }
                        data["color"]?.let { color = ValueExtractors.extractColor(it) }
                    }
                }
            }
        }

        return TextEmphasisConfig(style = style, color = color, position = position)
    }

    private fun extractTextEmphasisStyle(json: JsonElement?): TextEmphasisStyle {
        // The IR serializes <text-emphasis-style> as a sealed-interface
        // object keyed by "type" ({"type":"circle"}), which extractKeyword
        // (keyword/value keys only) misses — every emphasis fixture came
        // back NONE and no marks rendered (Typography_C16 0.842 / C17
        // 0.898 while web painted the mark row). Fall back to the
        // type-aware reader. Per css-text-decor-3 §3.1 a bare shape
        // keyword defaults to FILLED, which the CIRCLE branch below yields.
        val keyword = (ValueExtractors.extractKeyword(json)
            ?: ValueExtractors.extractKeywordFromObject(json))
            ?.uppercase()?.replace("-", "_")
            ?: return TextEmphasisStyle.NONE
        return try {
            TextEmphasisStyle.valueOf(keyword)
        } catch (e: IllegalArgumentException) {
            // Handle compound values like "filled dot"
            when {
                keyword.contains("DOT") && keyword.contains("FILLED") -> TextEmphasisStyle.FILLED_DOT
                keyword.contains("DOT") && keyword.contains("OPEN") -> TextEmphasisStyle.OPEN_DOT
                keyword.contains("CIRCLE") && keyword.contains("FILLED") -> TextEmphasisStyle.FILLED_CIRCLE
                keyword.contains("CIRCLE") && keyword.contains("OPEN") -> TextEmphasisStyle.OPEN_CIRCLE
                keyword.contains("DOUBLE") && keyword.contains("FILLED") -> TextEmphasisStyle.FILLED_DOUBLE_CIRCLE
                keyword.contains("DOUBLE") && keyword.contains("OPEN") -> TextEmphasisStyle.OPEN_DOUBLE_CIRCLE
                keyword.contains("TRIANGLE") && keyword.contains("FILLED") -> TextEmphasisStyle.FILLED_TRIANGLE
                keyword.contains("TRIANGLE") && keyword.contains("OPEN") -> TextEmphasisStyle.OPEN_TRIANGLE
                keyword.contains("SESAME") && keyword.contains("FILLED") -> TextEmphasisStyle.FILLED_SESAME
                keyword.contains("SESAME") && keyword.contains("OPEN") -> TextEmphasisStyle.OPEN_SESAME
                keyword.contains("DOT") -> TextEmphasisStyle.FILLED_DOT
                keyword.contains("CIRCLE") -> TextEmphasisStyle.FILLED_CIRCLE
                keyword.contains("TRIANGLE") -> TextEmphasisStyle.FILLED_TRIANGLE
                keyword.contains("SESAME") -> TextEmphasisStyle.FILLED_SESAME
                else -> TextEmphasisStyle.NONE
            }
        }
    }

    private fun extractTextEmphasisPosition(json: JsonElement?): TextEmphasisPosition {
        // Two-axis wire shape {"vertical":"UNDER","horizontal":"LEFT"}
        // (TextEmphasisPositionProperty) — recombine into the enum's
        // VERTICAL_HORIZONTAL spelling. Without this, `under left`
        // defaulted to OVER_RIGHT and marks drew on the wrong side.
        if (json is kotlinx.serialization.json.JsonObject && json["vertical"] != null) {
            val v = (json["vertical"] as? kotlinx.serialization.json.JsonPrimitive)
                ?.contentOrNull?.uppercase() ?: "OVER"
            val h = (json["horizontal"] as? kotlinx.serialization.json.JsonPrimitive)
                ?.contentOrNull?.uppercase() ?: "RIGHT"
            return try {
                TextEmphasisPosition.valueOf("${v}_${h}")
            } catch (e: IllegalArgumentException) {
                TextEmphasisPosition.OVER_RIGHT
            }
        }
        val keyword = ValueExtractors.extractKeyword(json)?.uppercase()?.replace("-", "_")
            ?: return TextEmphasisPosition.OVER_RIGHT
        return try {
            TextEmphasisPosition.valueOf(keyword)
        } catch (e: IllegalArgumentException) {
            when {
                keyword.contains("OVER") && keyword.contains("LEFT") -> TextEmphasisPosition.OVER_LEFT
                keyword.contains("UNDER") && keyword.contains("RIGHT") -> TextEmphasisPosition.UNDER_RIGHT
                keyword.contains("UNDER") && keyword.contains("LEFT") -> TextEmphasisPosition.UNDER_LEFT
                keyword.contains("OVER") -> TextEmphasisPosition.OVER_RIGHT
                keyword.contains("UNDER") -> TextEmphasisPosition.UNDER_RIGHT
                else -> TextEmphasisPosition.OVER_RIGHT
            }
        }
    }

    // ==================== FONT VARIANT ====================

    /**
     * Extract font variant configuration from properties.
     *
     * CSS properties: font-variant-caps, font-variant-numeric, font-variant-ligatures,
     *                 font-feature-settings, font-kerning, font-optical-sizing
     */
    fun extractFontVariantConfig(properties: List<Pair<String, JsonElement?>>): FontVariantConfig {
        var caps = FontVariantCaps.NORMAL
        var ligatures = FontVariantLigatures.NORMAL
        var numeric = FontVariantNumeric()
        var eastAsian = FontVariantEastAsian.NORMAL
        var emoji = FontVariantEmoji.NORMAL
        var position = FontVariantPosition.NORMAL
        var alternates = FontVariantAlternates.NORMAL
        var fontFeatureSettings = emptyList<FontFeatureSetting>()
        var fontKerning = FontKerningValue.AUTO
        var fontOpticalSizing = FontOpticalSizingValue.AUTO

        for ((type, data) in properties) {
            when (type) {
                "FontVariantCaps" -> caps = extractFontVariantCaps(data)
                "FontVariantLigatures" -> ligatures = extractFontVariantLigatures(data)
                "FontVariantNumeric" -> numeric = extractFontVariantNumeric(data)
                "FontVariantEastAsian" -> eastAsian = extractFontVariantEastAsian(data)
                "FontVariantEmoji" -> emoji = extractFontVariantEmoji(data)
                "FontVariantPosition" -> position = extractFontVariantPosition(data)
                "FontVariantAlternates" -> alternates = extractFontVariantAlternates(data)
                "FontFeatureSettings" -> fontFeatureSettings = extractFontFeatureSettings(data)
                "FontKerning" -> fontKerning = extractFontKerning(data)
                "FontOpticalSizing" -> fontOpticalSizing = extractFontOpticalSizing(data)
            }
        }

        return FontVariantConfig(
            caps = caps,
            ligatures = ligatures,
            numeric = numeric,
            eastAsian = eastAsian,
            emoji = emoji,
            position = position,
            alternates = alternates,
            fontFeatureSettings = fontFeatureSettings,
            fontKerning = fontKerning,
            fontOpticalSizing = fontOpticalSizing
        )
    }

    private fun extractFontVariantCaps(json: JsonElement?): FontVariantCaps {
        val keyword = ValueExtractors.extractKeyword(json)?.uppercase()?.replace("-", "_")
            ?: return FontVariantCaps.NORMAL
        return try {
            FontVariantCaps.valueOf(keyword)
        } catch (e: IllegalArgumentException) {
            FontVariantCaps.NORMAL
        }
    }

    private fun extractFontVariantLigatures(json: JsonElement?): FontVariantLigatures {
        // Array wire shape (["NO_COMMON_LIGATURES","NO_CONTEXTUAL"]). The
        // config models a single enum slot — take the first entry (the
        // remaining flags only matter for ligature-heavy scripts the
        // placeholder corpus doesn't exercise).
        val keyword = (if (json is kotlinx.serialization.json.JsonArray) {
            (json.firstOrNull() as? kotlinx.serialization.json.JsonPrimitive)?.contentOrNull
        } else {
            ValueExtractors.extractKeyword(json)
        })?.uppercase()?.replace("-", "_")
            ?: return FontVariantLigatures.NORMAL
        return try {
            FontVariantLigatures.valueOf(keyword)
        } catch (e: IllegalArgumentException) {
            FontVariantLigatures.NORMAL
        }
    }

    private fun extractFontVariantNumeric(json: JsonElement?): FontVariantNumeric {
        if (json == null) return FontVariantNumeric()

        // The parser emits <font-variant-numeric> as an ARRAY of keyword
        // primitives (["ORDINAL"]) — one entry per feature. extractKeyword
        // can't unwrap arrays, so `ordinal` never reached the feature
        // string and web's raised "07" ordinals had no Android counterpart
        // (Typography_C07 0.844). Join the entries so the splitter below
        // sees every token.
        val keyword = (if (json is kotlinx.serialization.json.JsonArray) {
            json.mapNotNull {
                (it as? kotlinx.serialization.json.JsonPrimitive)?.contentOrNull
            }.joinToString(" ")
        } else {
            ValueExtractors.extractKeyword(json)
        })?.uppercase()?.replace("-", "_")
        if (keyword == "NORMAL" || keyword.isNullOrBlank()) return FontVariantNumeric()

        // Parse multiple values
        var figure = NumericFigure.NORMAL
        var spacing = NumericSpacing.NORMAL
        var fraction = NumericFraction.NORMAL
        var ordinal = false
        var slashedZero = false

        val values = keyword.split(" ", "_")
        for (v in values) {
            when (v) {
                "LINING", "LINING_NUMS" -> figure = NumericFigure.LINING_NUMS
                "OLDSTYLE", "OLDSTYLE_NUMS" -> figure = NumericFigure.OLDSTYLE_NUMS
                "PROPORTIONAL", "PROPORTIONAL_NUMS" -> spacing = NumericSpacing.PROPORTIONAL_NUMS
                "TABULAR", "TABULAR_NUMS" -> spacing = NumericSpacing.TABULAR_NUMS
                "DIAGONAL", "DIAGONAL_FRACTIONS" -> fraction = NumericFraction.DIAGONAL_FRACTIONS
                "STACKED", "STACKED_FRACTIONS" -> fraction = NumericFraction.STACKED_FRACTIONS
                "ORDINAL" -> ordinal = true
                "SLASHED", "SLASHED_ZERO" -> slashedZero = true
            }
        }

        return FontVariantNumeric(
            figure = figure,
            spacing = spacing,
            fraction = fraction,
            ordinal = ordinal,
            slashedZero = slashedZero
        )
    }

    private fun extractFontVariantEastAsian(json: JsonElement?): FontVariantEastAsian {
        val keyword = ValueExtractors.extractKeyword(json)?.uppercase()?.replace("-", "_")
            ?: return FontVariantEastAsian.NORMAL
        return try {
            FontVariantEastAsian.valueOf(keyword)
        } catch (e: IllegalArgumentException) {
            FontVariantEastAsian.NORMAL
        }
    }

    private fun extractFontVariantEmoji(json: JsonElement?): FontVariantEmoji {
        val keyword = ValueExtractors.extractKeyword(json)?.uppercase()
            ?: return FontVariantEmoji.NORMAL
        return try {
            FontVariantEmoji.valueOf(keyword)
        } catch (e: IllegalArgumentException) {
            FontVariantEmoji.NORMAL
        }
    }

    private fun extractFontVariantPosition(json: JsonElement?): FontVariantPosition {
        val keyword = ValueExtractors.extractKeyword(json)?.uppercase()
            ?: return FontVariantPosition.NORMAL
        return try {
            FontVariantPosition.valueOf(keyword)
        } catch (e: IllegalArgumentException) {
            FontVariantPosition.NORMAL
        }
    }

    private fun extractFontVariantAlternates(json: JsonElement?): FontVariantAlternates {
        val keyword = ValueExtractors.extractKeyword(json)?.uppercase()?.replace("-", "_")
            ?: return FontVariantAlternates.NORMAL
        return try {
            FontVariantAlternates.valueOf(keyword)
        } catch (e: IllegalArgumentException) {
            FontVariantAlternates.NORMAL
        }
    }

    /**
     * Extract font feature settings from IR data.
     *
     * CSS: font-feature-settings: "liga" on, "calt" 1, "smcp"
     *
     * Handles formats:
     * - Array of settings: [{"tag": "liga", "value": 1}, ...]
     * - String: "liga", "smcp"
     * - Keyword: "normal"
     */
    private fun extractFontFeatureSettings(json: JsonElement?): List<FontFeatureSetting> {
        if (json == null) return emptyList()

        // Check for "normal" keyword
        val keyword = ValueExtractors.extractKeyword(json)
        if (keyword?.lowercase() == "normal") return emptyList()

        // Handle array of settings
        // The converter writes {"type":"features","features":[{"tag":"smcp"}]}; a bare list is older.
        val array = json as? JsonArray ?: (json as? JsonObject)?.get("features") as? JsonArray ?: return emptyList()
        return array.mapNotNull { element ->
            val obj = element as? JsonObject ?: return@mapNotNull null
            val tag = obj["tag"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
            val value = obj["value"]?.jsonPrimitive?.intOrNull ?: 1
            FontFeatureSetting(tag = tag, value = value)
        }
    }

    /**
     * Extract font kerning value from IR data.
     *
     * CSS: font-kerning: auto | normal | none
     */
    private fun extractFontKerning(json: JsonElement?): FontKerningValue {
        val keyword = ValueExtractors.extractKeyword(json)?.uppercase()
            ?: return FontKerningValue.AUTO
        return try {
            FontKerningValue.valueOf(keyword)
        } catch (e: IllegalArgumentException) {
            FontKerningValue.AUTO
        }
    }

    /**
     * Extract font optical sizing value from IR data.
     *
     * CSS: font-optical-sizing: auto | none
     */
    private fun extractFontOpticalSizing(json: JsonElement?): FontOpticalSizingValue {
        val keyword = ValueExtractors.extractKeyword(json)?.uppercase()
            ?: return FontOpticalSizingValue.AUTO
        return try {
            FontOpticalSizingValue.valueOf(keyword)
        } catch (e: IllegalArgumentException) {
            FontOpticalSizingValue.AUTO
        }
    }

    // ==================== FONT SYNTHESIS ====================

    /**
     * Extract font synthesis configuration from properties.
     *
     * CSS properties: font-synthesis-weight, font-synthesis-style, font-synthesis-small-caps
     */
    fun extractFontSynthesisConfig(properties: List<Pair<String, JsonElement?>>): FontSynthesisConfig {
        var weight = true
        var style = true
        var smallCaps = true

        for ((type, data) in properties) {
            when (type) {
                "FontSynthesisWeight" -> weight = extractFontSynthesisValue(data)
                "FontSynthesisStyle" -> style = extractFontSynthesisValue(data)
                "FontSynthesisSmallCaps" -> smallCaps = extractFontSynthesisValue(data)
                "FontSynthesis" -> {
                    // Shorthand: "none", "weight", "style", "weight style", etc.
                    val values = extractFontSynthesisShorthand(data)
                    weight = values.first
                    style = values.second
                    smallCaps = values.third
                }
            }
        }

        return FontSynthesisConfig(
            weight = weight,
            style = style,
            smallCaps = smallCaps
        )
    }

    private fun extractFontSynthesisValue(json: JsonElement?): Boolean {
        val keyword = ValueExtractors.extractKeyword(json)?.lowercase() ?: return true
        return keyword != "none" && keyword != "off" && keyword != "false"
    }

    private fun extractFontSynthesisShorthand(json: JsonElement?): Triple<Boolean, Boolean, Boolean> {
        val keyword = ValueExtractors.extractKeyword(json)?.lowercase() ?: return Triple(true, true, true)

        if (keyword == "none") return Triple(false, false, false)

        val hasWeight = keyword.contains("weight")
        val hasStyle = keyword.contains("style")
        val hasSmallCaps = keyword.contains("small-caps") || keyword.contains("small_caps")

        // If specific values are mentioned, only those are enabled
        return if (hasWeight || hasStyle || hasSmallCaps) {
            Triple(hasWeight, hasStyle, hasSmallCaps)
        } else {
            Triple(true, true, true) // Default: all enabled
        }
    }

    /**
     * Check if a property type is a typography-related property.
     *
     * Used to filter properties before extraction.
     *
     * @param type The IR property type string
     * @return true if this is a typography property
     */
    fun isTypographyProperty(type: String): Boolean {
        return type in TYPOGRAPHY_PROPERTIES
    }

    /**
     * Set of all typography-related property types.
     */
    private val TYPOGRAPHY_PROPERTIES = setOf(
        // Font properties
        "FontFamily",
        "FontSize",
        "FontWeight",
        "FontStyle",
        "FontStretch",
        "FontVariantCaps",
        "FontVariantNumeric",
        "FontVariantLigatures",
        "FontVariantAlternates",
        "FontVariantEastAsian",
        "FontVariantEmoji",
        "FontVariantPosition",
        "FontFeatureSettings",
        "FontKerning",
        "FontOpticalSizing",
        "FontVariationSettings",

        // Font synthesis
        "FontSynthesis",
        "FontSynthesisWeight",
        "FontSynthesisStyle",
        "FontSynthesisSmallCaps",

        // Text properties
        "Color",
        "TextAlign",
        "TextAlignLast",
        "TextJustify",
        "TextTransform",
        "TextIndent",
        "TextOverflow",
        "TextDecorationLine",
        "TextDecorationColor",
        "TextDecorationStyle",
        "TextDecorationThickness",
        "TextUnderlineOffset",
        "TextUnderlinePosition",
        "TextShadow",
        "TextRendering",

        // Text emphasis
        "TextEmphasis",
        "TextEmphasisStyle",
        "TextEmphasisColor",
        "TextEmphasisPosition",

        // Spacing
        "LetterSpacing",
        "LineHeight",
        "WordSpacing",
        "TabSize",

        // Wrapping
        "WhiteSpace",
        "WordBreak",
        "WordWrap",
        "OverflowWrap",
        "Hyphens",
        "LineBreak",

        // Clipping
        "LineClamp",
        "MaxLines",

        // Direction and writing mode
        "Direction",
        "WritingMode",
        "TextOrientation",
        "UnicodeBidi",

        // Vertical alignment
        "VerticalAlign"
    )
}
