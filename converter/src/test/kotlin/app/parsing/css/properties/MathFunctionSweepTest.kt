package app.parsing.css.properties

import app.irmodels.IRWireV2
import app.parsing.IRFlattener
import app.parsing.css.cssParsing
import app.parsing.css.properties.longhands.PropertyParserRegistry
import app.parsing.css.properties.shorthands.ShorthandRegistry
import kotlinx.serialization.json.*
import java.io.File
import java.io.PrintStream
import java.io.OutputStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * A math function survives wherever a length does (schema/spec/02-values.md, "Lengths").
 *
 * Every registered property is offered a set of values written in px. Where the px spelling gives a
 * typed property with those pixels in it, the same value written with `calc()`, `min()` and `clamp()`
 * must give the SAME property types with every function in it byte for byte: never `Generic`, never
 * dropped, never a default. A property added later is swept without a change here.
 */
class MathFunctionSweepTest {
    /** `L` is a length. One entry per way a value is built: single, lists, slashes, functions, mixed with words. */
    private val templates = listOf(
        "L", "L L", "L L L L", "L L L red", "L / L", "L solid red", "auto L", "blur(L)", "drop-shadow(L L L red)", "circle(L at L L)",
        "inset(L round L)", "rect(L, L, L, L)", "rect(L L L L)", "xywh(L L L L)", "polygon(L L, L L, L L)", "translate(L, L)",
        "radial-gradient(circle L at L L, red 10%, blue L)", "linear-gradient(red L, blue L)", "100 / L",
        "url(a.png) 30 / L / L stretch", "url(a.png) L L / L L", "L 1fr", "minmax(L, 1fr)", "fit-content(L)", "italic L/L serif", "1 1 L",
        "underline L", "content-box L", "view(inline L L)",
    )
    private val hole = Regex("(?<![A-Za-z-])L(?![a-z-])")

    private fun fill(template: String, length: (Int) -> String): Pair<String, List<String>> {
        val used = mutableListOf<String>()
        return hole.replace(template) { length(used.size).also { used += it } } to used
    }

    /** The properties of one component per declaration, in order. */
    private fun convert(declarations: List<Pair<String, String>>): List<JsonArray> {
        val input = buildJsonObject {
            putJsonObject("components") {
                declarations.forEachIndexed { i, (name, value) ->
                    putJsonObject("C$i") { putJsonObject("properties") { put(name, value) } }
                }
            }
        }
        // The parser logs a line per declaration; thousands of them say nothing here.
        val out = System.out
        System.setOut(PrintStream(OutputStream.nullOutputStream()))
        try {
            return IRWireV2.encodeDocument(IRFlattener.flatten(cssParsing(input)))["components"]!!.jsonArray
                .map { it.jsonObject["properties"]?.jsonArray ?: JsonArray(emptyList()) }
        } finally {
            System.setOut(out)
        }
    }

    private fun types(properties: JsonArray) = properties.map { it.jsonObject["type"]!!.jsonPrimitive.content }

    private val cases = (PropertyParserRegistry.registeredPropertyNames() + ShorthandRegistry.registeredPropertyNames())
        .flatMap { name -> templates.map { name to it } }

    private val px by lazy { convert(cases.map { (name, t) -> name to fill(t) { "${10 + it}px" }.first }) }

    /** The cases whose px spelling is understood, with each of its lengths on the wire. */
    private val kept by lazy {
        cases.indices.filter { i ->
            val json = px[i].toString()
            "Generic" !in types(px[i]) && "\"px\":" in json && hole.findAll(cases[i].second).toList().indices.all { "${10 + it}.0" in json }
        }
    }

    @Test fun `calc, min and clamp stand wherever a px length does`() {
        assertTrue(kept.map { cases[it].first }.toSet().size > 200, "the sweep covers ${kept.size} values only")

        val ways = listOf<(Int) -> String>({ "calc(0.${it + 1}em + 2px)" }, { "min(${it + 1}rem, 90px)" }, { "clamp(1px, ${it + 1}em, 90px)" })
        val lost = mutableListOf<String>()
        for (way in ways) {
            val filled = kept.map { fill(cases[it].second, way) }
            val got = convert(kept.mapIndexed { k, i -> cases[i].first to filled[k].first })
            kept.forEachIndexed { k, i ->
                val json = got[k].toString()
                if (types(got[k]) != types(px[i]) || filled[k].second.any { it !in json }) lost += "${cases[i].first}: ${filled[k].first} -> $json"
            }
        }
        assertEquals(emptyList(), lost.take(20), "${lost.size} values lost a math function")
    }

    @Test fun `every math function has the form of calc, in any case`() {
        fun converted(length: String) = convert(kept.map { i -> cases[i].first to fill(cases[i].second) { length }.first })
        // The author's text is all that may differ.
        fun forms(length: String) = converted(length).map { it.toString().replace(length, "F", ignoreCase = true) }
        val calc = forms("calc(1em + 2px)")
        val differ = mutableListOf<String>()
        for (other in listOf("CALC(1EM + 2PX)", "-webkit-calc(1em + 2px)", "round(1em, 2px)", "mod(1em, 2px)", "abs(1em - 2px)", "hypot(1em, 2px)"))
            forms(other).forEachIndexed { k, form -> if (form != calc[k]) differ += "${cases[kept[k]]} $other: $form, not ${calc[k]}" }
        assertEquals(emptyList(), differ.take(12), "${differ.size} values change their form with the function")
    }

    @Test fun `a function that is no length is no value of a box property`() {
        val properties = listOf("margin-top", "padding-left", "scroll-padding-top", "top", "inset-inline-end", "width", "height", "block-size",
            "inline-size", "min-block-size", "max-inline-size", "flex-basis")
        val invalid = listOf("calc(2)", "calc(1px * 2px)", "calc(red)", "calc(1s)", "calc(1em+2px)", "calc(1em + 2px)) 3px", "round(1.5em)")
        for (name in properties) for (value in invalid) assertTrue("_unmapped" in data(name, value).single(), "$name: $value")
        // Only the runtime knows these.
        for (name in properties) for (value in listOf("var(--Gap)", "calc(var(--Gap) * 2)", "calc(anchor-size(width) + 1em)", "env(safe-area-inset-top)"))
            assertTrue("$value\"" in data(name, value).single() && "_unmapped" !in data(name, value).single(), "$name: $value")
    }

    @Test fun `quoted text is no expression`() =
        assertEquals(data("content", "\"max(a) var(b)\"").single().replace("max(a) var(b)", "T"), data("content", "\"T\"").single())

    private fun data(name: String, value: String) = convert(listOf(name to value)).single().map { it.jsonObject["data"].toString() }

    @Test fun `the expression stands in the place of the px value`() {
        assertEquals(listOf("""{"type":"length","expr":"calc(100% - 40px)"}"""), data("max-width", "calc(100% - 40px)"))
        assertEquals(listOf("""{"expr":"calc(1em + 2px)"}"""), data("border-top-width", "calc(1em + 2px)"))
        assertEquals(
            listOf("""{"horizontal":{"expr":"calc(1em + 30px)"},"vertical":{"original":{"v":3.0,"u":"EM"}}}"""),
            data("border-top-right-radius", "calc(1em + 30px) 3em"),
        )
        assertEquals(listOf("""[{"px":10.0},{"expr":"min(2em, 40px)"}]"""), data("grid-auto-rows", "10px min(2em, 40px)"))
        // Verbatim, upper case and custom property names included.
        assertEquals(listOf("""{"type":"length","expr":"CALC(var(--Gap) * 2)"}"""), data("outline-width", "CALC(var(--Gap) * 2)"))
        // The share of a radius that is not known here is a product around the author's text.
        assertTrue("""{"expr":"calc(calc(1em + 2px) * 0.4)"}""" in data("mask-image", "radial-gradient(circle calc(1em + 2px), red 40%, blue)").single())
    }

    @Test fun `a stop of a mask stands at a length, as one of a background does`() {
        fun stops(value: String) = data("mask-image", "linear-gradient($value)").single()
        assertTrue(""""position":null,"positionLength":{"px":10.0}""" in stops("red 10px, blue"), stops("red 10px, blue"))
        assertTrue(""""position":null,"positionLength":{"original":{"v":1.0,"u":"EM"}}""" in stops("red 1em, blue"))
        assertTrue(""""position":null,"positionLength":{"expr":"calc(100% - 1em)"}""" in stops("red, blue calc(100% - 1em)"))
        // A percentage stays in its own place, with no second key.
        assertTrue(""""position":40.0}""" in stops("red 40%, blue"), stops("red 40%, blue"))
    }

    @Test fun `translate takes a percentage inside a function`() =
        assertTrue("""{"expr":"calc(100% - 1em)"}""" in data("translate", "calc(100% - 1em) 3px").single().replace(""""type":"length",""", ""))

    @Test fun `what is no length keeps its earlier form`() {
        for ((name, value) in listOf("outline-width" to "calc(2)", "outline-width" to "calc(10% + 2px)", "max-width" to "calc(1em+2px)"))
            assertTrue("_unmapped" in data(name, value).single(), "$name: $value")
        assertEquals(listOf("""{"px":3.0,"original":"calc(10% + 2px)"}"""), data("border-top-width", "calc(10% + 2px)"))
        assertEquals(listOf("""{"px":3.0,"original":"var(--BW)"}"""), data("border-top-width", "var(--BW)"))
    }

    @Test fun `the golden is what the converter writes`() {
        // The three runtimes decode this file in their own suites.
        val css = buildJsonObject {
            putJsonObject("components") {
                putJsonObject("MathLengths") {
                    putJsonObject("properties") {
                        put("max-width", "calc(100% - 40px)")
                        put("border-top-width", "calc(1em + 2px)")
                        put("border-top-right-radius", "calc(1em + 30px) 3em")
                        put("outline-width", "min(0.5em, 6px)")
                        put("background-size", "calc(1em + 2px) 2em")
                        put("grid-auto-rows", "10px clamp(1px, 2em, 40px)")
                        put("letter-spacing", "calc(0.1em + 1px)")
                        put("text-shadow", "calc(1em + 2px) 2px 3px red")
                        put("row-gap", "calc(1em + 2px)")
                        put("translate", "calc(100% - 1em)")
                        put("mask-image", "radial-gradient(circle calc(1em + 2px), black 40%, transparent)")
                    }
                }
            }
        }
        var root = File(System.getProperty("user.dir"))
        while (!File(root, "schema/ir-v2.schema.json").exists()) root = root.parentFile ?: error("repo root not found")
        val golden = File(root, "schema/conformance/fixtures/v2/math-lengths.json")
        assertEquals(Json.parseToJsonElement(golden.readText()), IRWireV2.encodeDocument(IRFlattener.flatten(cssParsing(css))))
    }
}
