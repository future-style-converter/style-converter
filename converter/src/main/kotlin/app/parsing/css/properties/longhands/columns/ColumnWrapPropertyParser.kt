package app.parsing.css.properties.longhands.columns

// IR model + the PropertyParser SAM contract.
import app.irmodels.IRProperty
import app.irmodels.properties.columns.ColumnWrapProperty
import app.parsing.css.properties.longhands.PropertyParser

/** `column-wrap` — css-multicol-2: `auto | nowrap | wrap`. */
object ColumnWrapPropertyParser : PropertyParser {
    override fun parse(value: String): IRProperty? {
        // CSS idents are ASCII case-insensitive.
        val keyword = when (value.trim().lowercase()) {
            "auto" -> ColumnWrapProperty.Wrap.AUTO
            "nowrap" -> ColumnWrapProperty.Wrap.NOWRAP
            "wrap" -> ColumnWrapProperty.Wrap.WRAP
            // No silent fallthrough — unknown idents stay visibly unmapped.
            else -> return null
        }
        return ColumnWrapProperty(keyword)
    }
}
