package app.irmodels.properties.columns

// Only the IRProperty marker is needed — the value domain is a local enum.
import app.irmodels.IRProperty
import kotlinx.serialization.Serializable

/**
 * CSS Multi-column Layout Level 2 `column-wrap`: what happens to columns that do not fit.
 *
 *   - `auto` (initial) — `wrap` when `column-height` is a length, `nowrap` when it is `auto`.
 *   - `nowrap` — one row; further columns overflow in the inline direction (the Level 1 behaviour).
 *   - `wrap` — further columns start a new row below, one `row-gap` lower.
 */
@Serializable
data class ColumnWrapProperty(
    // Single field → flattened to the bare UPPERCASE enum name on the wire.
    val value: Wrap
) : IRProperty {
    // Canonical kebab-case CSS name.
    override val propertyName = "column-wrap"

    /** The three keywords; AUTO is the initial value. */
    enum class Wrap { AUTO, NOWRAP, WRAP }
}
