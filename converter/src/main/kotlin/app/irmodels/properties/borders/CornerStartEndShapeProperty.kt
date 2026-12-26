package app.irmodels.properties.borders

import app.irmodels.IRProperty
import kotlinx.serialization.Serializable

/**
 * css-borders-4 `corner-start-end-shape`: the shape of the corner where the block-start and inline-end sides meet. It bends
 * the corner that `border-start-end-radius` cuts, and does nothing where that radius is zero.
 */
@Serializable
data class CornerStartEndShapeProperty(
    // Single field → the wire carries the value itself.
    val value: CornerShapeValue
) : IRProperty {
    override val propertyName = "corner-start-end-shape"
}
