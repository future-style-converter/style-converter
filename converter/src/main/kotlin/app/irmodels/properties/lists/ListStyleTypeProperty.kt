package app.irmodels.properties.lists

import app.irmodels.IRProperty
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.*
import kotlinx.serialization.encoding.*
import kotlinx.serialization.json.*

@Serializable
data class ListStyleTypeProperty(
    val type: ListStyleType
) : IRProperty {
    override val propertyName = "list-style-type"

    @Serializable(with = ListStyleTypeSerializer::class)
    sealed interface ListStyleType {
        @Serializable data class None(val unit: kotlin.Unit = kotlin.Unit) : ListStyleType
        @Serializable data class Keyword(val value: ListMarkerKeyword) : ListStyleType
        @Serializable data class CustomString(val value: String) : ListStyleType
        /**
         * css-lists-3 §3.3 `<string>`: [text] is the DECODED marker text, case and
         * spaces kept. Its wire form is a quoted CSS string token (`"\"2. \""` in
         * JSON): without the quotes a string named like a counter style (`"disc"`)
         * could not be told from the keyword, and a reader had to drop the rest.
         */
        @Serializable data class StringMarker(val text: String) : ListStyleType
        @Serializable data class Symbols(val type: SymbolsType, val symbols: List<String>) : ListStyleType
    }

    enum class SymbolsType { CYCLIC, NUMERIC, ALPHABETIC, SYMBOLIC, FIXED }

    enum class ListMarkerKeyword {
        DISC, CIRCLE, SQUARE, DECIMAL, DECIMAL_LEADING_ZERO,
        LOWER_ROMAN, UPPER_ROMAN, LOWER_GREEK, LOWER_LATIN,
        UPPER_LATIN, LOWER_ALPHA, UPPER_ALPHA, ARMENIAN,
        GEORGIAN, HEBREW, HIRAGANA, KATAKANA
    }
}

object ListStyleTypeSerializer : KSerializer<ListStyleTypeProperty.ListStyleType> {
    override val descriptor: SerialDescriptor = buildClassSerialDescriptor("ListStyleType")
    override fun serialize(encoder: Encoder, value: ListStyleTypeProperty.ListStyleType) {
        require(encoder is JsonEncoder)
        encoder.encodeJsonElement(when (value) {
            is ListStyleTypeProperty.ListStyleType.None -> JsonPrimitive("none")
            is ListStyleTypeProperty.ListStyleType.Keyword -> JsonPrimitive(value.value.name.lowercase().replace("_", "-"))
            is ListStyleTypeProperty.ListStyleType.CustomString -> JsonPrimitive(value.value)
            is ListStyleTypeProperty.ListStyleType.StringMarker -> JsonPrimitive(quote(value.text))
            is ListStyleTypeProperty.ListStyleType.Symbols -> buildJsonObject {
                put("type", "symbols")
                put("symbolsType", value.type.name.lowercase())
                put("symbols", JsonArray(value.symbols.map { JsonPrimitive(it) }))
            }
        })
    }

    /**
     * [text] as ONE double-quoted CSS string token (css-syntax-3 §4.3.5). Only the
     * backslash, the quote and the line feed need an escape; every other code point
     * is written raw, so both natives can undo this with the same three rules.
     */
    private fun quote(text: String): String =
        // Backslash first, or the two later escapes would be escaped again.
        "\"" + text.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\A ") + "\""

    /** The inverse of [quote] for a wire value that starts with a double quote. */
    private fun unquote(token: String): String {
        // Drop the two quote marks, then undo the three escapes left to right.
        val body = token.removePrefix("\"").removeSuffix("\"")
        return Regex("\\\\(A |[\\\\\"])").replace(body) { if (it.groupValues[1] == "A ") "\n" else it.groupValues[1] }
    }

    override fun deserialize(decoder: Decoder): ListStyleTypeProperty.ListStyleType {
        require(decoder is JsonDecoder)
        val element = decoder.decodeJsonElement()
        return when {
            element is JsonPrimitive && element.content == "none" -> ListStyleTypeProperty.ListStyleType.None()
            element is JsonObject && element["type"]?.jsonPrimitive?.content == "symbols" -> {
                val typeStr = element["symbolsType"]?.jsonPrimitive?.content ?: "cyclic"
                val type = ListStyleTypeProperty.SymbolsType.values().find { it.name.lowercase() == typeStr }
                    ?: ListStyleTypeProperty.SymbolsType.CYCLIC
                val symbols = element["symbols"]?.jsonArray?.mapNotNull { it.jsonPrimitive.contentOrNull } ?: emptyList()
                ListStyleTypeProperty.ListStyleType.Symbols(type, symbols)
            }
            // A quoted token is a `<string>` marker, never a counter-style name.
            element is JsonPrimitive && element.content.startsWith("\"") ->
                ListStyleTypeProperty.ListStyleType.StringMarker(unquote(element.content))
            element is JsonPrimitive -> {
                val normalized = element.content.uppercase().replace("-", "_")
                val keyword = ListStyleTypeProperty.ListMarkerKeyword.values().find { it.name == normalized }
                if (keyword != null) ListStyleTypeProperty.ListStyleType.Keyword(keyword)
                else ListStyleTypeProperty.ListStyleType.CustomString(element.content)
            }
            else -> ListStyleTypeProperty.ListStyleType.None()
        }
    }
}
