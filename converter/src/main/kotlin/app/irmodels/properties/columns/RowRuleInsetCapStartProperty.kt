package app.irmodels.properties.columns

import app.irmodels.*
import kotlinx.serialization.Serializable

/** css-gaps-1 `row-rule-inset-cap-start`: one end of the row-axis rule segments. Wire: a bare length, as [ColumnRuleInsetProperty]. */
@Serializable
data class RowRuleInsetCapStartProperty(
    val inset: IRLength
) : IRProperty {
    override val propertyName = "row-rule-inset-cap-start"
}
