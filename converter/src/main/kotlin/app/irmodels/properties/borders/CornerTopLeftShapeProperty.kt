package app.irmodels.properties.borders

import app.irmodels.IRProperty
import kotlinx.serialization.Serializable

/**
 * css-borders-4 `corner-top-left-shape`: the shape of the corner where the top and left sides meet. It bends
 * the corner that `border-top-left-radius` cuts, and does nothing where that radius is zero.
 */
@Serializable
data class CornerTopLeftShapeProperty(
    // Single field → the wire carries the value itself.
    val value: CornerShapeValue
) : IRProperty {
    override val propertyName = "corner-top-left-shape"
}
