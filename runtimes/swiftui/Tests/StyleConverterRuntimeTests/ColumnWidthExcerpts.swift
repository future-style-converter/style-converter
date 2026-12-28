//
//  ColumnWidthExcerpts.swift
//  Wave 60, round 10. Rows of ordinary pages, as the converter wrote them.
//

enum ColumnWidthExcerpts {

    /// column-width auto count, plain text
    static let fittingX9rows25 = ##"""
{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"wpt__ordinary-pages__x9-rows__26-461","name":"wpt__ordinary-pages__x9-rows__26","properties":[{"type":"Height","data":{"type":"length","px":72}},{"type":"OverflowX","data":"HIDDEN"},{"type":"OverflowY","data":"HIDDEN"},{"type":"BorderBottomWidth","data":{"px":1}},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderBottomColor","data":{"srgb":{"r":0.7333333333333333,"g":0.7333333333333333,"b":0.7333333333333333},"original":"#bbb"}},{"type":"BoxSizing","data":"BORDER_BOX"},{"type":"FontSize","data":{"px":13,"original":{"type":"length","px":13}}},{"type":"FontFamily","data":["Arial","sans-serif"]},{"type":"Color","data":{"srgb":{"r":0.13333333333333333,"g":0.13333333333333333,"b":0.13333333333333333},"original":"#222"}},{"type":"LineHeight","data":{"original":{"type":"length","px":16}}}],"meta":{"role":"ws-after","lang":"en"}},
{"id":"x9-rows__25__0-462","name":"x9-rows__25__0","properties":[{"type":"ColumnWidth","data":{"px":100}},{"type":"ColumnGap","data":{"type":"length","px":10}}],"slot":{"parent":"wpt__ordinary-pages__x9-rows__26-461"},"text":"Plain words flow in as many columns as fit the width of this box, one after the other, until the end.","meta":{"lang":"en"}}]}
"""##

    /// column-width list and cards
    static let fittingY1rows21 = ##"""
{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"wpt__ordinary-pages__y1-rows__22-150","name":"wpt__ordinary-pages__y1-rows__22","properties":[{"type":"OverflowX","data":"HIDDEN"},{"type":"OverflowY","data":"HIDDEN"},{"type":"BorderBottomWidth","data":{"px":1}},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderBottomColor","data":{"srgb":{"r":0.7333333333333333,"g":0.7333333333333333,"b":0.7333333333333333},"original":"#bbb"}},{"type":"BoxSizing","data":"BORDER_BOX"},{"type":"Height","data":{"type":"length","px":160}},{"type":"FontSize","data":{"px":13,"original":{"type":"length","px":13}}},{"type":"FontFamily","data":["Arial","sans-serif"]},{"type":"Color","data":{"srgb":{"r":0.13333333333333333,"g":0.13333333333333333,"b":0.13333333333333333},"original":"#222"}},{"type":"LineHeight","data":{"original":{"type":"length","px":16}}}],"meta":{"role":"ws-after","lang":"en"}},
{"id":"y1-rows__21__0-151","name":"y1-rows__21__0","properties":[{"type":"ColumnWidth","data":{"px":150}},{"type":"ColumnGap","data":{"type":"length","px":12}}],"slot":{"parent":"wpt__ordinary-pages__y1-rows__22-150"},"meta":{"lang":"en"}},
{"id":"y1-rows__21__0__0-152","name":"y1-rows__21__0__0","properties":[{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}}],"slot":{"parent":"y1-rows__21__0-151"},"text":"Head","meta":{"sourceTag":"h4","lang":"en"}},
{"id":"y1-rows__21__0__1-153","name":"y1-rows__21__0__1","properties":[{"type":"MarginTop","data":{"px":4}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":4}},{"type":"MarginLeft","data":{"px":0}}],"slot":{"parent":"y1-rows__21__0-151"},"text":"Some text here in it","meta":{"sourceTag":"p","lang":"en"}},
{"id":"y1-rows__21__0__2-154","name":"y1-rows__21__0__2","properties":[{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"PaddingLeft","data":{"px":16}}],"slot":{"parent":"y1-rows__21__0-151"},"meta":{"sourceTag":"ul","lang":"en"}},
{"id":"y1-rows__21__0__2__0-155","name":"y1-rows__21__0__2__0","properties":[],"slot":{"parent":"y1-rows__21__0__2-154"},"text":"a","meta":{"sourceTag":"li","lang":"en"}},
{"id":"y1-rows__21__0__2__1-156","name":"y1-rows__21__0__2__1","properties":[],"slot":{"parent":"y1-rows__21__0__2-154"},"text":"b","meta":{"sourceTag":"li","lang":"en"}},
{"id":"y1-rows__21__0__2__2-157","name":"y1-rows__21__0__2__2","properties":[],"slot":{"parent":"y1-rows__21__0__2-154"},"text":"c","meta":{"sourceTag":"li","lang":"en"}}]}
"""##
}
