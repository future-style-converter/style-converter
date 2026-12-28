//
//  MirroredFloatExcerpts.swift
//  Wave 60 (lane ios). Floats in a right-to-left block and beside kept white space.
//  The converter's output, verbatim; only the slot of the first box is removed.
//

enum MirroredFloatExcerpts {

    /// float: right in a right-to-left block
    static let atTheRight = ##"""
{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"wpt__ordinary-pages__m1-x__60-247","name":"wpt__ordinary-pages__m1-x__60","properties":[{"type":"Height","data":{"type":"length","px":72}},{"type":"OverflowX","data":"HIDDEN"},{"type":"OverflowY","data":"HIDDEN"},{"type":"BorderBottomWidth","data":{"px":1}},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderBottomColor","data":{"srgb":{"r":0.7333333333333333,"g":0.7333333333333333,"b":0.7333333333333333},"original":"#bbb"}},{"type":"BoxSizing","data":"BORDER_BOX"},{"type":"FontSize","data":{"px":13,"original":{"type":"length","px":13}}},{"type":"FontFamily","data":["Arial","sans-serif"]},{"type":"Color","data":{"srgb":{"r":0.13333333333333333,"g":0.13333333333333333,"b":0.13333333333333333},"original":"#222"}},{"type":"LineHeight","data":{"original":{"type":"length","px":16}}}],"meta":{"role":"ws-after","lang":"en"}},
{"id":"m1-x__59__0-248","name":"m1-x__59__0","properties":[{"type":"Direction","data":"RTL"}],"slot":{"parent":"wpt__ordinary-pages__m1-x__60-247"},"text":"The quick brown fox jumps over the lazy dog and runs far away from here.","meta":{"lang":"en","runs":[{"child":"m1-x__59__0__0"},{"text":"The quick brown fox jumps over the lazy dog and runs far away from here."}]}},
{"id":"m1-x__59__0__0-249","name":"m1-x__59__0__0","properties":[{"type":"Float","data":"RIGHT"},{"type":"Width","data":{"type":"length","px":50}},{"type":"Height","data":{"type":"length","px":30}},{"type":"BackgroundColor","data":{"srgb":{"r":0.6,"g":0.8,"b":1},"original":"#9cf"}},{"type":"MarginLeft","data":{"px":6}}],"slot":{"parent":"m1-x__59__0-248"},"meta":{"sourceTag":"i","lang":"en"}}]}
"""##

    /// float: left in a right-to-left block
    static let atTheLeft = ##"""
{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"wpt__ordinary-pages__m1-x__61-250","name":"wpt__ordinary-pages__m1-x__61","properties":[{"type":"Height","data":{"type":"length","px":72}},{"type":"OverflowX","data":"HIDDEN"},{"type":"OverflowY","data":"HIDDEN"},{"type":"BorderBottomWidth","data":{"px":1}},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderBottomColor","data":{"srgb":{"r":0.7333333333333333,"g":0.7333333333333333,"b":0.7333333333333333},"original":"#bbb"}},{"type":"BoxSizing","data":"BORDER_BOX"},{"type":"FontSize","data":{"px":13,"original":{"type":"length","px":13}}},{"type":"FontFamily","data":["Arial","sans-serif"]},{"type":"Color","data":{"srgb":{"r":0.13333333333333333,"g":0.13333333333333333,"b":0.13333333333333333},"original":"#222"}},{"type":"LineHeight","data":{"original":{"type":"length","px":16}}}],"meta":{"role":"ws-after","lang":"en"}},
{"id":"m1-x__60__0-251","name":"m1-x__60__0","properties":[{"type":"Direction","data":"RTL"}],"slot":{"parent":"wpt__ordinary-pages__m1-x__61-250"},"text":"The quick brown fox jumps over the lazy dog and runs far away from here.","meta":{"lang":"en","runs":[{"child":"m1-x__60__0__0"},{"text":"The quick brown fox jumps over the lazy dog and runs far away from here."}]}},
{"id":"m1-x__60__0__0-252","name":"m1-x__60__0__0","properties":[{"type":"Float","data":"LEFT"},{"type":"Width","data":{"type":"length","px":50}},{"type":"Height","data":{"type":"length","px":30}},{"type":"BackgroundColor","data":{"srgb":{"r":0.6,"g":0.8,"b":1},"original":"#9cf"}},{"type":"MarginRight","data":{"px":6}}],"slot":{"parent":"m1-x__60__0-251"},"meta":{"sourceTag":"i","lang":"en"}}]}
"""##

    /// white-space: pre-wrap beside a float
    static let preWrap = ##"""
{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"wpt__ordinary-pages__m1-x__62-253","name":"wpt__ordinary-pages__m1-x__62","properties":[{"type":"Height","data":{"type":"length","px":72}},{"type":"OverflowX","data":"HIDDEN"},{"type":"OverflowY","data":"HIDDEN"},{"type":"BorderBottomWidth","data":{"px":1}},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderBottomColor","data":{"srgb":{"r":0.7333333333333333,"g":0.7333333333333333,"b":0.7333333333333333},"original":"#bbb"}},{"type":"BoxSizing","data":"BORDER_BOX"},{"type":"FontSize","data":{"px":13,"original":{"type":"length","px":13}}},{"type":"FontFamily","data":["Arial","sans-serif"]},{"type":"Color","data":{"srgb":{"r":0.13333333333333333,"g":0.13333333333333333,"b":0.13333333333333333},"original":"#222"}},{"type":"LineHeight","data":{"original":{"type":"length","px":16}}}],"meta":{"role":"ws-after","lang":"en"}},
{"id":"m1-x__61__0-254","name":"m1-x__61__0","properties":[{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"WhiteSpace","data":"PRE_WRAP"}],"slot":{"parent":"wpt__ordinary-pages__m1-x__62-253"},"text":"The quick  brown\nfox jumps over the lazy dog and runs far away from here and on","meta":{"sourceTag":"p","lang":"en","runs":[{"child":"m1-x__61__0__0"},{"text":"The quick  brown\nfox jumps over the lazy dog and runs far away from here and on"}]}},
{"id":"m1-x__61__0__0-255","name":"m1-x__61__0__0","properties":[{"type":"Float","data":"LEFT"},{"type":"Width","data":{"type":"length","px":50}},{"type":"Height","data":{"type":"length","px":30}},{"type":"BackgroundColor","data":{"srgb":{"r":0.6,"g":0.8,"b":1},"original":"#9cf"}},{"type":"MarginRight","data":{"px":6}}],"slot":{"parent":"m1-x__61__0-254"},"meta":{"sourceTag":"i","lang":"en"}}]}
"""##

    /// white-space: pre-line beside a float
    static let preLine = ##"""
{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"wpt__ordinary-pages__m1-x__63-256","name":"wpt__ordinary-pages__m1-x__63","properties":[{"type":"Height","data":{"type":"length","px":72}},{"type":"OverflowX","data":"HIDDEN"},{"type":"OverflowY","data":"HIDDEN"},{"type":"BorderBottomWidth","data":{"px":1}},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderBottomColor","data":{"srgb":{"r":0.7333333333333333,"g":0.7333333333333333,"b":0.7333333333333333},"original":"#bbb"}},{"type":"BoxSizing","data":"BORDER_BOX"},{"type":"FontSize","data":{"px":13,"original":{"type":"length","px":13}}},{"type":"FontFamily","data":["Arial","sans-serif"]},{"type":"Color","data":{"srgb":{"r":0.13333333333333333,"g":0.13333333333333333,"b":0.13333333333333333},"original":"#222"}},{"type":"LineHeight","data":{"original":{"type":"length","px":16}}}],"meta":{"role":"ws-after","lang":"en"}},
{"id":"m1-x__62__0-257","name":"m1-x__62__0","properties":[{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"WhiteSpace","data":"PRE_LINE"}],"slot":{"parent":"wpt__ordinary-pages__m1-x__63-256"},"text":"The quick brown\nfox jumps over the lazy dog and runs far away from here and on","meta":{"sourceTag":"p","lang":"en","runs":[{"child":"m1-x__62__0__0"},{"text":"The quick brown\nfox jumps over the lazy dog and runs far away from here and on"}]}},
{"id":"m1-x__62__0__0-258","name":"m1-x__62__0__0","properties":[{"type":"Float","data":"RIGHT"},{"type":"Width","data":{"type":"length","px":50}},{"type":"Height","data":{"type":"length","px":30}},{"type":"BackgroundColor","data":{"srgb":{"r":0.6,"g":0.8,"b":1},"original":"#9cf"}},{"type":"MarginLeft","data":{"px":6}}],"slot":{"parent":"m1-x__62__0-257"},"meta":{"sourceTag":"i","lang":"en"}}]}
"""##
}
