package app.irmodels.properties.borders

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.descriptors.buildClassSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonEncoder
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonPrimitive

/**
 * One css-borders-4 `<corner-shape-value>`, held as its superellipse parameter: every keyword is
 * defined as one (`round` = 1, `bevel` = 0, `scoop` = -1, `squircle` = 2, `square` = infinity,
 * `notch` = -infinity), so two spellings of one shape are equal here, as they are in computed style.
 *
 * Wire: the UPPERCASE keyword when the parameter has one (JSON has no infinity), else the number.
 */
@Serializable(with = CornerShapeValueSerializer::class)
data class CornerShapeValue(val parameter: Double) {
    /** The keyword that names this parameter, or null for a plain `superellipse(<number>)`. */
    val keyword: String? get() = KEYWORDS.entries.firstOrNull { it.value == parameter }?.key

    companion object {
        /** css-borders-4 §corner-shape-value: keyword (wire spelling) → superellipse parameter. */
        val KEYWORDS: Map<String, Double> = linkedMapOf(
            "ROUND" to 1.0, "BEVEL" to 0.0, "SCOOP" to -1.0, "SQUIRCLE" to 2.0,
            "SQUARE" to Double.POSITIVE_INFINITY, "NOTCH" to Double.NEGATIVE_INFINITY,
        )
    }
}

/** The keyword string or the bare number. */
object CornerShapeValueSerializer : KSerializer<CornerShapeValue> {
    override val descriptor: SerialDescriptor = buildClassSerialDescriptor("CornerShapeValue")
    override fun serialize(encoder: Encoder, value: CornerShapeValue) {
        require(encoder is JsonEncoder)
        encoder.encodeJsonElement(value.keyword?.let { JsonPrimitive(it) } ?: JsonPrimitive(value.parameter))
    }
    override fun deserialize(decoder: Decoder): CornerShapeValue {
        require(decoder is JsonDecoder)
        val p = decoder.decodeJsonElement().jsonPrimitive
        val parameter = CornerShapeValue.KEYWORDS[p.content] ?: p.doubleOrNull
        // Neither shape: `round`, the initial value.
        return CornerShapeValue(parameter ?: 1.0)
    }
}
