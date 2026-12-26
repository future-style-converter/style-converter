package app.irmodels.properties.columns

import app.irmodels.*
import kotlinx.serialization.Serializable

/** css-gaps-1 `column-rule-inset-junction-end`: one end of the column-axis rule segments. Wire: a bare length, as [ColumnRuleInsetProperty]. */
@Serializable
data class ColumnRuleInsetJunctionEndProperty(
    val inset: IRLength
) : IRProperty {
    override val propertyName = "column-rule-inset-junction-end"
}
