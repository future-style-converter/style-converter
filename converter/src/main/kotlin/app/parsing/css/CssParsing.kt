package app.parsing.css

import app.irmodels.*
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import app.parsing.css.properties.BodyMarginEm
import app.parsing.css.properties.BorderWidthContext
import app.parsing.css.properties.PropertiesParser
import app.parsing.css.properties.WritingContext
import app.parsing.css.selectors.parseSelectors
import app.parsing.css.mediaQueries.parseMedia

/**
 * Main CSS parsing entry point.
 *
 * ## Processing Pipeline
 * ```
 * JSON Input
 *   ↓ JsonInputToCssComponents()
 * CssComponents (intermediate model)
 *   ↓ cssParsing()
 * IRDocument (final IR model)
 * ```
 *
 * ## Responsibilities
 * - Parse JSON input into intermediate CssComponents model
 * - Delegate property parsing to PropertiesParser
 * - Delegate selector parsing to parseSelectors
 * - Delegate media query parsing to parseMedia
 * - Assemble final IRDocument with all parsed components
 *
 * @see PropertiesParser for CSS property parsing
 * @see parseSelectors for pseudo-class selector handling
 * @see parseMedia for media query handling
 */

/**
 * Transforms a raw JSON object into the strongly-typed CssComponents model.
 *
 * Handles JSON structure:
 * ```json
 * {
 *   "components": {
 *     "ComponentName": {
 *       "properties": { "color": "red", ... },
 *       "selectors": [{ "selector": ":hover", "properties": {...} }],
 *       "media": [{ "query": "(min-width: 768px)", "properties": {...} }]
 *     }
 *   }
 * }
 * ```
 */
fun JsonInputToCssComponents(doc: JsonObject): CssComponents {
    val componentsJson = doc["components"]?.jsonObject ?: return CssComponents(emptyMap())

    fun toValue(el: JsonElement): CssPropertyValue {
        val prim = el.jsonPrimitive
        val content = when {
            prim.isString -> prim.content
            prim.booleanOrNull != null -> prim.booleanOrNull.toString()
            prim.intOrNull != null -> prim.intOrNull.toString()  // Check int BEFORE double
            prim.doubleOrNull != null -> prim.doubleOrNull.toString()
            else -> prim.content
        }
        return CssPropertyValue(content)
    }

    fun toProperties(obj: JsonObject?): Map<String, CssPropertyValue>? {
        if (obj == null) return null
        return obj.mapValues { (_, v) -> toValue(v) }
    }

    // Recursive function to parse a component and its children
    fun parseComponent(obj: JsonObject): CssComponent {
        val props = toProperties(obj["properties"]?.jsonObject)

        val selectors = obj["selectors"]?.jsonArray?.mapNotNull { el ->
            val selObj = el.jsonObject
            val selectorStr = selObj["selector"]?.jsonPrimitive?.content ?: return@mapNotNull null
            val selProps = toProperties(selObj["properties"]?.jsonObject) ?: emptyMap()
            CssSelector(selector = selectorStr, properties = selProps)
        }

        val media = obj["media"]?.jsonArray?.mapNotNull { el ->
            val mObj = el.jsonObject
            val query = mObj["query"]?.jsonPrimitive?.content ?: return@mapNotNull null
            val mProps = toProperties(mObj["properties"]?.jsonObject) ?: emptyMap()
            CssMedia(query = query, properties = mProps)
        }

        // Parse nested children recursively. WPT input keeps these as a
        // name->component map (each child keyed by its extractor-assigned id
        // like `color-001__1__0`); we mirror that structure into the
        // CssComponent and let convertToIR() flatten to a list at the IR
        // boundary so the renderer-facing IRComponent stays array-shaped.
        val children = obj["children"]?.jsonObject?.mapValues { (_, childNode) ->
            parseComponent(childNode.jsonObject)
        }

        // Read optional element-text content. Source field is `_text` (the
        // leading underscore is the renderer-only metadata convention used
        // by the WPT extractor — see tools/titan/extract-fixture.mjs).
        // Strip the underscore at the parser boundary so the CssComponent
        // identifier stays idiomatic Kotlin; the IR serializer puts it back
        // on the output side. JSON null → null (treated identically to
        // "field absent"); any other primitive content is preserved as-is,
        // including the empty string (it's a meaningful "extracted, was
        // empty" signal).
        val text = obj["_text"]?.let { el ->
            if (el is kotlinx.serialization.json.JsonNull) null
            else el.jsonPrimitive.content
        }

        // Read optional `_role` marker the WPT extractor stamps on
        // synthetic / specially-treated components (today only
        // `"body-root"`, set at extract-fixture.mjs:1417). Same wire
        // convention as `_text`: underscore on the JSON side, idiomatic
        // identifier on the Kotlin side. Without this branch the Kotlin
        // convert pipeline silently dropped `_role` before it could reach
        // tmpOutput.json — see swarm-003 backdrop-filter-root-element
        // investigation for the original root-cause walk.
        val role = obj["_role"]?.let { el ->
            if (el is kotlinx.serialization.json.JsonNull) null
            else el.jsonPrimitive.content
        }

        // Read optional `_tag` (originating HTML tag, lowercase — emitted
        // by the extractor for non-generic tags). Historically the
        // converter dropped this hint entirely (spec 04 field matrix);
        // reading it here closes that lossy hop so IR v2 can forward it
        // as `meta.sourceTag`. The legacy v1 serializer still ignores it,
        // preserving v1 byte-stability.
        val tag = obj["_tag"]?.let { el ->
            if (el is kotlinx.serialization.json.JsonNull) null
            else el.jsonPrimitive.content
        }

        // Read optional `_pseudo` ({before?, after?, marker?} component-
        // shaped generated-content slots) as an OPAQUE JsonObject — the
        // extractor owns the payload shape and pseudo nodes never flatten
        // (design §4.2). Forwarded verbatim to the v2 `pseudos` field;
        // dropped by the legacy v1 serializer exactly as before.
        val pseudos = obj["_pseudo"]?.let { el ->
            if (el is kotlinx.serialization.json.JsonNull) null
            else el.jsonObject
        }

        // wave-20 W1: read optional `_attrs` (widget-identity attributes for
        // form/widget tags, emitted by the extractor's widgetAttrsFor) as an
        // OPAQUE JsonObject — the extractor owns key set and value typing
        // (strings / booleans / numbers per its wire contract) and the
        // converter forwards the object verbatim to v2 `meta.attrs`. Same
        // null-tolerance as `_pseudo`: JSON null ≡ absent.
        val attrs = obj["_attrs"]?.let { el ->
            if (el is kotlinx.serialization.json.JsonNull) null
            else el.jsonObject
        }

        // wave-22 lane DECOR: read optional `_decorations` (the ordered
        // per-line decoration list the extractor hoists onto a COLLAPSED
        // inline run — see tools/titan/extract-fixture.mjs, the
        // "_decorations" wire banner) as an OPAQUE JsonArray. Same opacity
        // contract as `_attrs`: the extractor owns the entry shape
        // ({line, color?}, colour tokens AS AUTHORED) and the converter
        // forwards the array verbatim to v2 `meta.decorations`. Same
        // null-tolerance as `_pseudo`/`_attrs`: JSON null ≡ absent.
        val decorations = obj["_decorations"]?.let { el ->
            if (el is kotlinx.serialization.json.JsonNull) null
            else el.jsonArray
        }

        // wave-27 lane CBAKE: read optional `_markerText` (the resolved
        // list-marker string one `<li>` renders — see the counter-style bake
        // banner in tools/titan/counter-style-bake.mjs) as an opaque STRING.
        // Same opacity + null-tolerance contract as `_attrs`/`_decorations`:
        // the extractor owns the spelling (css-counter-styles-3 §6
        // representation + suffix), the converter forwards it verbatim to v2
        // `meta.markerText`, and JSON null ≡ absent.
        val markerText = obj["_markerText"]?.let { el ->
            if (el is kotlinx.serialization.json.JsonNull) null
            else el.jsonPrimitive.content
        }

        // wave-37 lane W4 (THE LANG WIRE): read optional `_lang` (the
        // element's COMPUTED content language — see the LANG WIRE banner in
        // tools/titan/extract-fixture.mjs) as an opaque STRING. Same opacity
        // + null-tolerance contract as `_markerText`: the extractor owns the
        // spelling (the authored BCP-47 tag, uncanonicalised), the converter
        // forwards it verbatim to v2 `meta.lang`, and JSON null ≡ absent.
        val lang = obj["_lang"]?.let { el ->
            if (el is kotlinx.serialization.json.JsonNull) null
            else el.jsonPrimitive.content
        }

        // wave-32 lane R: read optional `_runs` (the extractor's ordered
        // inline-content list — see the "_runs" wire banner in
        // tools/titan/extract-fixture.mjs) as an OPAQUE JsonArray. Same
        // opacity contract as `_decorations`: the extractor owns the entry
        // shape ({text} | {child}), the ORDER is the whole payload, and the
        // converter forwards the array verbatim to v2 `meta.runs` without
        // ever resolving a `child` id against the children map. Same
        // null-tolerance as `_pseudo`/`_attrs`/`_decorations`: JSON null ≡
        // absent.
        val runs = obj["_runs"]?.let { el ->
            if (el is kotlinx.serialization.json.JsonNull) null
            else el.jsonArray
        }

        // wave-58: optional `_textStyles` (tools/titan/phrase-styles.mjs), as opaque
        // as `_runs`; JSON null ≡ absent.
        val textStyles = obj["_textStyles"]?.let { el ->
            if (el is kotlinx.serialization.json.JsonNull) null
            else el.jsonArray
        }

        return CssComponent(
            textStyles = textStyles,
            properties = props,
            selectors = selectors,
            media = media,
            children = children,
            text = text,
            role = role,
            tag = tag,
            pseudos = pseudos,
            attrs = attrs,
            // wave-22 lane DECOR: the collapsed run's per-line decoration
            // list, opaque all the way to the v2 wire (meta.decorations).
            decorations = decorations,
            // wave-27 lane CBAKE: the baked list-marker string, opaque all
            // the way to the v2 wire (meta.markerText).
            markerText = markerText,
            // wave-37 lane W4: the computed content language, opaque all the
            // way to the v2 wire (meta.lang).
            lang = lang,
            // wave-32 lane R: the ordered inline-content list, opaque all
            // the way to the v2 wire (meta.runs).
            runs = runs
        )
    }

    val components = componentsJson.mapValues { (_, node) ->
        parseComponent(node.jsonObject)
    }

    // Document-level `keyframes` block (wave 8, schema/spec/07-animations.md):
    // { "<name>": [ { "offset": "0%"|"from"|"to", "declarations": {prop: value} }, … ] }.
    // Mirrors CSS @keyframes at-rules being document-scoped. Malformed
    // entries (non-object stop, missing offset) are skipped here with the
    // same mapNotNull tolerance the selectors/media parsers use; offset
    // VALUE validation happens at the IR boundary (parseKeyframeOffset in
    // cssParsing) where a skip can be logged with the resolved context.
    val keyframes = doc["keyframes"]?.jsonObject?.mapValues { (_, stopsEl) ->
        stopsEl.jsonArray.mapNotNull { stopEl ->
            val stopObj = stopEl.jsonObject
            // A stop without an offset selector is unaddressable — drop it
            // (matches the selector-bucket "missing selector ⇒ skip" rule).
            val offset = stopObj["offset"]?.jsonPrimitive?.content ?: return@mapNotNull null
            // Declarations reuse the exact base-properties value coercion
            // (string/bool/number primitives → CssPropertyValue).
            val declarations = toProperties(stopObj["declarations"]?.jsonObject) ?: emptyMap()
            CssKeyframeStop(offset = offset, declarations = declarations)
        }
    }

    // Document-level `fontFaces` block (wave 34, schema/spec/01-envelope.md §5):
    // [ { "family": "test", "src": "css/…/X.woff", "weight"?, "style"? }, … ].
    // Mirrors CSS @font-face being document-scoped (css-fonts-4 §4.1). An
    // entry missing either REQUIRED descriptor is skipped with the same
    // mapNotNull tolerance the keyframe-stop parser uses above — a face with
    // no family is unreferenceable and one with no src names no file, so
    // neither can be rendered and inventing a default would be worse than
    // dropping it. Order is preserved: §4.1 makes a later same-key face win.
    val fontFaces = doc["fontFaces"]?.jsonArray?.mapNotNull { el ->
        val o = el.jsonObject
        val family = o["family"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() }
            ?: return@mapNotNull null
        val src = o["src"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() }
            ?: return@mapNotNull null
        CssFontFace(
            family = family,
            src = src,
            weight = o["weight"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() },
            style = o["style"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() }
        )
    }

    return CssComponents(components, keyframes, fontFaces)
}

/**
 * Resolve one authored keyframe selector to a fractional offset in [0, 1].
 *
 * css-animations-1 §4.2 keyframe-selector grammar: `from` (= 0%), `to`
 * (= 100%), or a <percentage>. Percentages outside 0–100% make the
 * keyframe rule INVALID per the same section — we return null and the
 * caller drops the stop with a log (no silent fallthrough, no clamping:
 * clamping would invent a stop the author never wrote).
 */
private fun parseKeyframeOffset(raw: String): Double? {
    val t = raw.trim().lowercase()
    return when {
        t == "from" -> 0.0                       // css-animations-1 §4.2: from = 0%
        t == "to" -> 1.0                         // css-animations-1 §4.2: to = 100%
        t.endsWith("%") -> t.dropLast(1).trim().toDoubleOrNull()
            ?.takeIf { it in 0.0..100.0 }        // out-of-range percentage ⇒ invalid rule
            ?.div(100.0)                         // wire carries the 0..1 fraction (spec 07)
        else -> null                             // anything else is not a keyframe selector
    }
}

/**
 * Convert the authored keyframes map into the typed IR form the v2 wire
 * carries (schema/spec/07-animations.md):
 *   name → [ IRKeyframeStop(offset: 0..1, properties: typed IR list) ]
 * sorted ascending by offset (stable — equal offsets keep authoring order,
 * mirroring the css-animations-1 §4.2 "last rule wins for equal selectors"
 * cascade the runtimes apply).
 *
 * Declarations run through the SAME PropertiesParser as component base
 * properties: shorthands expand, animatable values become typed IR data
 * (colors → sRGB floats, lengths → px, …) exactly like base declarations —
 * there is no separate "keyframe value" grammar.
 */
private fun convertKeyframesToIR(
    authored: Map<String, List<CssKeyframeStop>>?
): Map<String, List<IRKeyframeStop>>? {
    if (authored.isNullOrEmpty()) return null
    val out = LinkedHashMap<String, List<IRKeyframeStop>>()
    for ((name, stops) in authored) {
        val irStops = stops.mapNotNull { stop ->
            val offset = parseKeyframeOffset(stop.offset)
            if (offset == null) {
                // Invalid selector ⇒ the keyframe rule is dropped, loudly
                // (css-animations-1 §4.2; the no-silent-fallthrough rule).
                println("[CSS Parser] keyframes '$name': invalid offset '${stop.offset}' — stop dropped")
                return@mapNotNull null
            }
            // Reuse the component property pipeline for the payload.
            IRKeyframeStop(offset = offset, properties = PropertiesParser.parse(stop.declarations))
        }.sortedBy { it.offset } // sortedBy is stable: equal offsets keep authoring order
        if (irStops.isEmpty()) {
            // A set whose every stop was invalid (or that was authored
            // empty) is dropped whole — an empty set can't animate and the
            // v2 schema pins minItems 1 per set.
            println("[CSS Parser] keyframes '$name': no valid stops — set dropped")
            continue
        }
        out[name] = irStops
    }
    return out.ifEmpty { null }
}

/**
 * Main entry point: parses JSON input into an IRDocument.
 *
 * Steps:
 * 1. Convert JSON to CssComponents intermediate model
 * 2. Parse each component's properties via PropertiesParser
 * 3. Parse selectors and media queries
 * 4. Generate unique IDs for each component
 * 5. Recursively parse children for SDUI support
 * 6. Assemble into IRDocument
 *
 * @param doc Raw JSON input containing component definitions
 * @return IRDocument with all parsed components and their properties
 */
fun cssParsing(doc: JsonObject): IRDocument {
    val components = JsonInputToCssComponents(doc)

    // Counter for generating unique component IDs
    var componentCounter = 0

    // Recursive function to convert CssComponent to IRComponent.
    // `parentContext` is the ancestor chain's computed writing-mode/direction
    // (css-writing-modes-4 §3.2 / §2.1 — both inherited), so a child with no
    // own declaration resolves logical aliases under its ancestor's mode.
    fun convertToIR(name: String, component: CssComponent, parentContext: WritingContext, parentBorders: BorderWidthContext): IRComponent {
        componentCounter++
        val id = "${name.lowercase().replace(" ", "-")}-${componentCounter.toString().padStart(3, '0')}"

        // The component's OWN computed writing context: css-logical-1 §4 pairs
        // each flow-relative longhand with its physical twin "using the
        // element's own computed writing mode", and that mode is the own
        // declaration when present, the parent's otherwise. Same instance as
        // the parent's when this component declares neither property.
        val writingContext = WritingContext.derive(parentContext, component.properties?.mapValues { (_, v) -> v.value })

        // Parse properties directly to specific property classes. This is
        // the BASE-declaration bucket — the per-component cascade winners —
        // so redundant `inherit` on inherited-by-default longhands resolves
        // here (drop == natural inheritance, CSS22 §6.2.1; see
        // InheritedDefaultResolution). Selector/media buckets and keyframe
        // stops keep the flag off: there `inherit` overrides the base.
        // `component.tag` (the extractor's `_tag`) rides along because the
        // drop is only identity on an element the UA sheet leaves alone: on
        // a UA-styled tag (<select>, <h1>, <th>, …) removing the declaration
        // hands the slot to the UA rule on web instead of to inheritance,
        // so InheritedDefaultResolution exempts those components (guard 4).
        // `writingContext` rides along for the same base-bucket-only reason:
        // logical/physical alias pairs collapse by cascade order here, where
        // the pair is one declaration block (css-logical-1 §4) — see
        // LogicalAliasResolution; selector/media buckets keep both.
        val parsed = component.properties
            ?.let { PropertiesParser.parse(it, resolveInheritedDefaults = true, sourceTag = component.tag, writingContext = writingContext) }
            ?: mutableListOf()
        // `em` and `inherit` border widths need the font size and the parent that a single
        // declaration does not have; the context is passed down beside the writing context.
        val (resolved, borders) = parentBorders.resolve(parsed, component.tag)
        // The body's `em` margins need the same font size: the canvas readers take px only (BodyMarginEm).
        val properties = BodyMarginEm.resolve(resolved, component.role, borders.fontSizePx)

        // Extract custom-property declarations (--name: value) from the SAME
        // base properties map into the component-level `variables` map.
        // PropertiesParser filtered these names out of the typed pipeline;
        // here they are lifted verbatim (case + raw value preserved — the
        // css-variables-1 §2 "untyped until substitution" rule) so the IR v2
        // wire can carry them as the additive `variables` envelope key.
        // null when the component declares none, so the serializer omits it.
        val variables = component.properties?.let {
            app.parsing.css.properties.CustomPropertyParser.extractVariables(it)
        }

        val selectors = parseSelectors(component.selectors)
        val media = parseMedia(component.media)

        // Recursively convert children. Map → List flattening happens here:
        // WPT input ships children as a name-keyed map (preserving stable
        // extractor IDs like `color-001__1__0`), but the renderer-facing IR
        // needs an array (matches IRComponent[] in
        // runtimes/web/src/core/ir/IRModels.ts so the JS renderer can
        // index positionally without a Map<String, IRComponent>). The
        // child's map key becomes its `name`, so the original ID survives
        // verbatim in the output.
        val children = component.children?.map { (childName, childComponent) ->
            convertToIR(childName, childComponent, writingContext, borders) // children inherit this component's writing context
        }

        return IRComponent(
            id = id,
            name = name,
            properties = properties,
            selectors = selectors,
            media = media,
            children = children,
            // Forward the optional `_text` payload extracted by CssParsing.
            // Stays null for non-WPT fixtures (visual-test.json etc.) so the
            // IR serializer can omit the field and keep those existing
            // tmpOutput.json captures byte-stable.
            text = component.text,
            // Forward the optional `_role` marker (today only "body-root").
            // Stays null for non-WPT fixtures and for any WPT fixture whose
            // styled element isn't the document root, so the serializer can
            // omit the field and the BASELINE=1 byte-identical contract is
            // preserved.
            role = component.role,
            // Forward `_tag` / `_pseudo` for the IR v2 wire (meta.sourceTag
            // / pseudos). Both stay null on non-extractor fixtures; the
            // legacy v1 serializer ignores them regardless, so v1 output
            // bytes are untouched.
            tag = component.tag,
            pseudos = component.pseudos,
            // wave-20 W1: forward `_attrs` verbatim for the v2 wire
            // (meta.attrs — grouped beside meta.sourceTag). Null on every
            // non-widget component; the v1 serializer ignores it, so v1
            // output bytes are untouched (same rule as tag/pseudos).
            attrs = component.attrs,
            // wave-22 lane DECOR: forward `_decorations` verbatim for the
            // v2 wire (meta.decorations — grouped beside meta.attrs). Null
            // on every component the extractor did not collapse; the v1
            // serializer ignores it, so v1 output bytes are untouched
            // (same rule as tag/pseudos/attrs).
            decorations = component.decorations,
            // wave-27 lane CBAKE: forward `_markerText` verbatim for the v2
            // wire (meta.markerText — grouped beside meta.attrs). Null on
            // every component that is not a baked `<li>`; the v1 serializer
            // ignores it, so v1 output bytes are untouched.
            markerText = component.markerText,
            // wave-37 lane W4: forward `_lang` verbatim for the v2 wire
            // (meta.lang — grouped beside meta.markerText). Null on every
            // component whose document declares no language; the v1
            // serializer ignores it, so v1 output bytes are untouched.
            lang = component.lang,
            // wave-32 lane R: forward `_runs` verbatim for the v2 wire
            // (meta.runs — grouped beside meta.decorations). Null on every
            // component whose own text does not interleave with its kept
            // children; the v1 serializer ignores it, so v1 output bytes
            // are untouched (same rule as tag/pseudos/attrs/decorations).
            runs = component.runs,
            // wave-58: the same for `_textStyles` (meta.textStyles).
            textStyles = component.textStyles,
            // Forward the custom-property definitions (IR v2 `variables`
            // key). Stays null on fixtures without --* declarations; the
            // legacy v1 serializer ignores it either way, so v1 output
            // bytes are untouched.
            variables = variables
        )
    }

    val irComponents = components.components.map { (name, component) ->
        // Top-level components hang off the document root, whose writing
        // context is the initial horizontal-tb / ltr (css-writing-modes-4
        // §3.2 / §2.1 initial values — the harness never restyles <html>).
        convertToIR(name, component, WritingContext.ROOT, BorderWidthContext.ROOT)
    }
    // Document-level keyframes (wave 8): typed + offset-sorted at this
    // boundary so every downstream consumer (wire codec, runtimes) sees
    // one canonical shape. Null when the input authored none, so the v2
    // serializer omits the envelope key and pre-motion documents stay
    // byte-identical (spec 05 additive-revision rule).
    return IRDocument(
        irComponents,
        keyframes = convertKeyframesToIR(components.keyframes),
        // Document-level @font-face list (wave 34, spec 01 §5). No typing
        // pass: the authored shape IS the wire shape (see CssFontFace), so
        // this is a straight structural hop — the ONE place the converter is
        // a courier rather than a normalizer, and deliberately so. Null when
        // the input authored none, so the v2 serializer omits the envelope
        // key and every pre-wave-34 document stays byte-identical.
        fontFaces = components.fontFaces?.takeIf { it.isNotEmpty() }?.map { f ->
            IRFontFace(family = f.family, src = f.src, weight = f.weight, style = f.style)
        }
    )
}