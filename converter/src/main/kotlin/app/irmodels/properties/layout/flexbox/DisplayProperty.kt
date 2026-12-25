package app.irmodels.properties.layout.flexbox

import app.irmodels.IRProperty
import kotlinx.serialization.Serializable

@Serializable
data class DisplayProperty(
    val value: DisplayValue
) : IRProperty {
    override val propertyName = "display"

    enum class DisplayValue {
        NONE, BLOCK, INLINE, INLINE_BLOCK,
        FLEX, INLINE_FLEX,
        GRID, INLINE_GRID,
        TABLE, INLINE_TABLE, TABLE_ROW, TABLE_CELL, TABLE_COLUMN,
        TABLE_ROW_GROUP, TABLE_COLUMN_GROUP, TABLE_HEADER_GROUP,
        TABLE_FOOTER_GROUP, TABLE_CAPTION,
        LIST_ITEM, CONTENTS, FLOW_ROOT,
        // css-display-3 §2.4: `<display-listitem>` = outside? && [flow | flow-root]? && list-item.
        // The only two-keyword member kept as its own value: it is BOTH a BFC root and a list item.
        FLOW_ROOT_LIST_ITEM,
        RUBY, RUBY_BASE, RUBY_TEXT, RUBY_BASE_CONTAINER, RUBY_TEXT_CONTAINER
    }
}
