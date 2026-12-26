package app.irmodels.properties.borders

import app.irmodels.IRProperty
import kotlinx.serialization.Serializable

/**
 * css-borders-4 `corner-end-end-shape`: the shape of the corner where the block-end and inline-end sides meet. It bends
 * the corner that `border-end-end-radius` cuts, and does nothing where that radius is zero.
 */
@Serializable
data class CornerEndEndShapeProperty(
    // Single field → the wire carries the value itself.
    val value: CornerShapeValue
) : IRProperty {
    override val propertyName = "corner-end-end-shape"
}
