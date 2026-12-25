package app.irmodels.properties.typography

import app.irmodels.IRProperty
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
sealed interface HyphenateLimitCharsValue {
    @Serializable
    @SerialName("auto")
    data object Auto : HyphenateLimitCharsValue

    @Serializable
    @SerialName("values")
    data class Values(
        // null = the author wrote `auto` for this position (css-text-4 §5.4: each of the
        // three values may be `auto` on its own). The wire then omits the key, exactly as
        // it already does for the two positions below.
        val wordMin: Int? = null,
        val charsBefore: Int? = null,
        val charsAfter: Int? = null
    ) : HyphenateLimitCharsValue

    @Serializable
    @SerialName("keyword")
    data class Keyword(val keyword: String) : HyphenateLimitCharsValue

    @Serializable
    @SerialName("raw")
    data class Raw(val value: String) : HyphenateLimitCharsValue
}

/**
 * Represents the CSS `hyphenate-limit-chars` property.
 * Sets minimum word length and character counts for hyphenation.
 */
@Serializable
data class HyphenateLimitCharsProperty(
    val value: HyphenateLimitCharsValue
) : IRProperty {
    override val propertyName = "hyphenate-limit-chars"
}
