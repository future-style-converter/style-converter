package app.irmodels.properties.borders

import app.irmodels.IRProperty
import kotlinx.serialization.Serializable

/**
 * css-borders-4 `corner-bottom-left-shape`: the shape of the corner where the bottom and left sides meet. It bends
 * the corner that `border-bottom-left-radius` cuts, and does nothing where that radius is zero.
 */
@Serializable
data class CornerBottomLeftShapeProperty(
    // Single field → the wire carries the value itself.
    val value: CornerShapeValue
) : IRProperty {
    override val propertyName = "corner-bottom-left-shape"
}
