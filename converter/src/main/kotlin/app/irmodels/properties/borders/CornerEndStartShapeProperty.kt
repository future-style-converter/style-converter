package app.irmodels.properties.borders

import app.irmodels.IRProperty
import kotlinx.serialization.Serializable

/**
 * css-borders-4 `corner-end-start-shape`: the shape of the corner where the block-end and inline-start sides meet. It bends
 * the corner that `border-end-start-radius` cuts, and does nothing where that radius is zero.
 */
@Serializable
data class CornerEndStartShapeProperty(
    // Single field → the wire carries the value itself.
    val value: CornerShapeValue
) : IRProperty {
    override val propertyName = "corner-end-start-shape"
}
