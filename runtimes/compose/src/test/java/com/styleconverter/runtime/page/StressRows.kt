package com.styleconverter.runtime.page

// Wave 60, round 4 (lane android). Rows of the stress pages that hung, crashed or stood on the wrong side,
// as the converter writes them, verbatim; only the slot of the first box is removed.

object StressRows {

    val spanPastTheEnd = """
{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"wpt__ck-pages__ka-grid-hang2__2-905","name":"wpt__ck-pages__ka-grid-hang2__2","properties":[{"type":"Display","data":"GRID"},{"type":"GridTemplateColumns","data":[{"fr":1},{"fr":1}]},{"type":"RowGap","data":{"type":"length","px":4}},{"type":"ColumnGap","data":{"type":"length","px":4}},{"type":"FontSize","data":{"px":13,"original":{"type":"length","px":13}}},{"type":"FontFamily","data":["Arial","sans-serif"]},{"type":"Color","data":{"srgb":{"r":0.13333333333333333,"g":0.13333333333333333,"b":0.13333333333333333},"original":"#222"}},{"type":"LineHeight","data":{"original":{"type":"length","px":16}}}],"meta":{"lang":"en"}},
{"id":"ka-grid-hang2__1__0-906","name":"ka-grid-hang2__1__0","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0.8,"g":0.8666666666666667,"b":0.9333333333333333},"original":"#cde"}},{"type":"PaddingTop","data":{"px":2}},{"type":"PaddingRight","data":{"px":2}},{"type":"PaddingBottom","data":{"px":2}},{"type":"PaddingLeft","data":{"px":2}}],"slot":{"parent":"wpt__ck-pages__ka-grid-hang2__2-905"},"text":"a","meta":{"lang":"en"}},
{"id":"ka-grid-hang2__1__1-907","name":"ka-grid-hang2__1__1","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0.8,"g":0.8666666666666667,"b":0.9333333333333333},"original":"#cde"}},{"type":"PaddingTop","data":{"px":2}},{"type":"PaddingRight","data":{"px":2}},{"type":"PaddingBottom","data":{"px":2}},{"type":"PaddingLeft","data":{"px":2}},{"type":"GridColumnStart","data":{"type":"number","number":2}},{"type":"GridColumnEnd","data":{"type":"span","count":2}}],"slot":{"parent":"wpt__ck-pages__ka-grid-hang2__2-905"},"text":"wide","meta":{"lang":"en"}},
{"id":"ka-grid-hang2__1__2-908","name":"ka-grid-hang2__1__2","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0.8,"g":0.8666666666666667,"b":0.9333333333333333},"original":"#cde"}},{"type":"PaddingTop","data":{"px":2}},{"type":"PaddingRight","data":{"px":2}},{"type":"PaddingBottom","data":{"px":2}},{"type":"PaddingLeft","data":{"px":2}}],"slot":{"parent":"wpt__ck-pages__ka-grid-hang2__2-905"},"text":"c","meta":{"lang":"en"}}
]}
"""

    val shareLessThanNothing = """
{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"ka-pct__6__5-2597","name":"ka-pct__6__5","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0.8,"g":0.8666666666666667,"b":0.9333333333333333},"original":"#cde"}},{"type":"PaddingTop","data":{"px":2}},{"type":"PaddingRight","data":{"px":2}},{"type":"PaddingBottom","data":{"px":2}},{"type":"PaddingLeft","data":{"px":2}},{"type":"FlexGrow","data":{"value":{"type":"app.irmodels.properties.layout.flexbox.FlexGrowProperty.FlexGrowValue.Number","value":0},"normalizedValue":0}},{"type":"FlexShrink","data":{"value":{"type":"app.irmodels.properties.layout.flexbox.FlexShrinkProperty.FlexShrinkValue.Number","value":1},"normalizedValue":1}},{"type":"FlexBasis","data":"auto"},{"type":"Width","data":{"type":"expression","expr":"calc(100% - 500px)"}}],"text":"calc neg","meta":{"lang":"en"}}
]}
"""

    val hugePicture = """
{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"ka-img__0__12-1023","name":"ka-img__0__12","properties":[{"type":"Width","data":{"type":"length","px":99999}},{"type":"MaxWidth","data":{"type":"percentage","percentage":100}}],"meta":{"sourceTag":"img","attrs":{"src":"css/ck-pages/support/icon.png"},"lang":"en"}}
]}
"""

    val tableInCentre = """
{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"cv-centre__3__0-1827","name":"cv-centre__3__0","properties":[{"type":"Display","data":"BLOCK"},{"type":"TextAlign","data":"CENTER"}],"meta":{"sourceTag":"center","lang":"en"}},
{"id":"cv-centre__3__0__0-1828","name":"cv-centre__3__0__0","properties":[{"type":"TextAlign","data":"START"},{"type":"MarginLeft","data":"auto"},{"type":"MarginRight","data":"auto"},{"type":"BorderTopWidth","data":{"px":1}},{"type":"BorderTopStyle","data":"OUTSET"},{"type":"BorderRightWidth","data":{"px":1}},{"type":"BorderRightStyle","data":"OUTSET"},{"type":"BorderBottomWidth","data":{"px":1}},{"type":"BorderBottomStyle","data":"OUTSET"},{"type":"BorderLeftWidth","data":{"px":1}},{"type":"BorderLeftStyle","data":"OUTSET"},{"type":"BorderSpacing","data":{"type":"single","px":0}}],"slot":{"parent":"cv-centre__3__0-1827"},"meta":{"sourceTag":"table","lang":"en"}},
{"id":"cv-centre__3__0__0__0-1829","name":"cv-centre__3__0__0__0","properties":[],"slot":{"parent":"cv-centre__3__0__0-1828"},"meta":{"sourceTag":"tr","lang":"en"}},
{"id":"cv-centre__3__0__0__0__0-1830","name":"cv-centre__3__0__0__0__0","properties":[{"type":"BorderTopWidth","data":{"px":1}},{"type":"BorderTopStyle","data":"INSET"},{"type":"BorderRightWidth","data":{"px":1}},{"type":"BorderRightStyle","data":"INSET"},{"type":"BorderBottomWidth","data":{"px":1}},{"type":"BorderBottomStyle","data":"INSET"},{"type":"BorderLeftWidth","data":{"px":1}},{"type":"BorderLeftStyle","data":"INSET"},{"type":"PaddingTop","data":{"px":1}},{"type":"PaddingRight","data":{"px":1}},{"type":"PaddingBottom","data":{"px":1}},{"type":"PaddingLeft","data":{"px":1}}],"slot":{"parent":"cv-centre__3__0__0__0-1829"},"text":"cell","meta":{"sourceTag":"td","lang":"en"}}
]}
"""

    val rtlLeftAuto = """
{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"ka-rtl__0__1-2665","name":"ka-rtl__0__1","properties":[{"type":"Display","data":"FLEX"},{"type":"RowGap","data":{"type":"length","px":4}},{"type":"ColumnGap","data":{"type":"length","px":4}},{"type":"MarginTop","data":{"px":2}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":2}},{"type":"MarginLeft","data":{"px":0}}],"meta":{"lang":"en"}},
{"id":"ka-rtl__0__1__0-2666","name":"ka-rtl__0__1__0","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0.8,"g":0.8666666666666667,"b":0.9333333333333333},"original":"#cde"}},{"type":"PaddingTop","data":{"px":2}},{"type":"PaddingRight","data":{"px":2}},{"type":"PaddingBottom","data":{"px":2}},{"type":"PaddingLeft","data":{"px":2}},{"type":"MarginLeft","data":"auto"}],"slot":{"parent":"ka-rtl__0__1-2665"},"text":"ml auto","meta":{"lang":"en"}},
{"id":"ka-rtl__0__1__1-2667","name":"ka-rtl__0__1__1","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0.8,"g":0.8666666666666667,"b":0.9333333333333333},"original":"#cde"}},{"type":"PaddingTop","data":{"px":2}},{"type":"PaddingRight","data":{"px":2}},{"type":"PaddingBottom","data":{"px":2}},{"type":"PaddingLeft","data":{"px":2}}],"slot":{"parent":"ka-rtl__0__1-2665"},"text":"x","meta":{"lang":"en"}}
]}
"""

    val rtlStartAuto = """
{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"ka-rtl__0__2-2668","name":"ka-rtl__0__2","properties":[{"type":"Display","data":"FLEX"},{"type":"RowGap","data":{"type":"length","px":4}},{"type":"ColumnGap","data":{"type":"length","px":4}},{"type":"MarginTop","data":{"px":2}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":2}},{"type":"MarginLeft","data":{"px":0}}],"meta":{"lang":"en"}},
{"id":"ka-rtl__0__2__0-2669","name":"ka-rtl__0__2__0","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0.8,"g":0.8666666666666667,"b":0.9333333333333333},"original":"#cde"}},{"type":"PaddingTop","data":{"px":2}},{"type":"PaddingRight","data":{"px":2}},{"type":"PaddingBottom","data":{"px":2}},{"type":"PaddingLeft","data":{"px":2}},{"type":"MarginInlineStart","data":"auto"}],"slot":{"parent":"ka-rtl__0__2-2668"},"text":"mis auto","meta":{"lang":"en"}}
]}
"""

    val rtlMaxStartAuto = """
{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"ka-rtl__0__9-2694","name":"ka-rtl__0__9","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0.8,"g":0.8666666666666667,"b":0.9333333333333333},"original":"#cde"}},{"type":"PaddingTop","data":{"px":2}},{"type":"PaddingRight","data":{"px":2}},{"type":"PaddingBottom","data":{"px":2}},{"type":"PaddingLeft","data":{"px":2}},{"type":"MaxWidth","data":{"type":"length","px":100}},{"type":"MarginInlineStart","data":"auto"}],"text":"max mis","meta":{"lang":"en"}}
]}
"""

    val containerUnits = """
{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"cv-cq__11__0-1983","name":"cv-cq__11__0","properties":[{"type":"ContainerType","data":"INLINE_SIZE"},{"type":"Width","data":{"type":"length","px":200}}],"meta":{"lang":"en"}},
{"id":"cv-cq__11__0__0-1984","name":"cv-cq__11__0__0","properties":[{"type":"Width","data":{"type":"length","original":{"v":50,"u":"CQW"}}},{"type":"Height","data":{"type":"length","px":16}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.6666666666666666,"b":0.4666666666666667},"original":"#0a7"}}],"slot":{"parent":"cv-cq__11__0-1983"},"meta":{"lang":"en"}}
]}
"""
}
