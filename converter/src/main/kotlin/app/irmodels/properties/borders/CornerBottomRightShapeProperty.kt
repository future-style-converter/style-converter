package app.irmodels.properties.borders

import app.irmodels.IRProperty
import kotlinx.serialization.Serializable

/**
 * css-borders-4 `corner-bottom-right-shape`: the shape of the corner where the bottom and right sides meet. It bends
 * the corner that `border-bottom-right-radius` cuts, and does nothing where that radius is zero.
 */
@Serializable
data class CornerBottomRightShapeProperty(
    // Single field → the wire carries the value itself.
    val value: CornerShapeValue
) : IRProperty {
    override val propertyName = "corner-bottom-right-shape"
}
