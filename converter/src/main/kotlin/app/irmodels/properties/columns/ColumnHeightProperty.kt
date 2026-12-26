package app.irmodels.properties.columns

import app.irmodels.*
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.*
import kotlinx.serialization.encoding.*
import kotlinx.serialization.json.*

/**
 * CSS Multi-column Layout Level 2 `column-height`: `auto | <length [0,∞]>`, initial `auto`.
 *
 * The height of one ROW of columns, independent of the container's own height. A value other than
 * `auto` makes the box a multicol container on its own, even without `column-count` or
 * `column-width` (WPT css-multicol/column-height-012 declares nothing else).
 */
@Serializable
data class ColumnHeightProperty(
    // Single field → the wire carries the value itself, like its sibling `column-width`.
    val height: ColumnHeight
) : IRProperty {
    // Canonical kebab-case CSS name.
    override val propertyName = "column-height"

    @Serializable(with = ColumnHeightSerializer::class)
    sealed interface ColumnHeight {
        /** One row of columns, as tall as the container allows (the Level 1 behaviour). */
        @Serializable data class Auto(val unit: kotlin.Unit = kotlin.Unit) : ColumnHeight
        /** Every row of columns is this tall. */
        @Serializable data class LengthValue(val length: IRLength) : ColumnHeight
    }
}

/** The same two JSON shapes as `column-width`: the string "auto", or the length object. */
object ColumnHeightSerializer : KSerializer<ColumnHeightProperty.ColumnHeight> {
    override val descriptor: SerialDescriptor = buildClassSerialDescriptor("ColumnHeight")
    override fun serialize(encoder: Encoder, value: ColumnHeightProperty.ColumnHeight) {
        require(encoder is JsonEncoder)
        encoder.encodeJsonElement(when (value) {
            is ColumnHeightProperty.ColumnHeight.Auto -> JsonPrimitive("auto")
            is ColumnHeightProperty.ColumnHeight.LengthValue -> encoder.json.encodeToJsonElement(IRLength.serializer(), value.length)
        })
    }
    override fun deserialize(decoder: Decoder): ColumnHeightProperty.ColumnHeight {
        require(decoder is JsonDecoder)
        val element = decoder.decodeJsonElement()
        return when {
            element is JsonObject -> ColumnHeightProperty.ColumnHeight.LengthValue(decoder.json.decodeFromJsonElement(IRLength.serializer(), element))
            // "auto" is the only string the serializer writes, and the initial value for anything else.
            else -> ColumnHeightProperty.ColumnHeight.Auto()
        }
    }
}
