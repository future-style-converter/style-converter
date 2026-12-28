//
//  PageLineExcerpts.swift
//  Wave 60 (lane ios). Sentences with boxes, and boxes made by ::before and ::after.
//  The converter's output, verbatim; only the slot of the first box is removed.
//

enum PageLineExcerpts {

    /// a checkbox and its label
    static let rememberMe = ##"""
{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"ck-controls__18__0-045","name":"ck-controls__18__0","properties":[],"text":"Remember me","meta":{"sourceTag":"label","role":"ws-after","lang":"en","runs":[{"child":"ck-controls__18__0__0"},{"text":" Remember me"}]}},
{"id":"ck-controls__18__0__0-046","name":"ck-controls__18__0__0","properties":[],"slot":{"parent":"ck-controls__18__0-045"},"meta":{"sourceTag":"input","attrs":{"type":"checkbox","checked":true},"lang":"en"}}]}
"""##

    /// a link, a code word, a badge and a picture in one sentence
    static let mixed = ##"""
{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"ck-lines__0__0-845","name":"ck-lines__0__0","properties":[{"type":"BoxSizing","data":"BORDER_BOX"},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}}],"text":"Read the first, then run with admin rights and check the icon before you continue with the next step of the long setup.","meta":{"sourceTag":"p","lang":"en","runs":[{"text":"Read the "},{"child":"ck-lines__0__0__0"},{"text":" first, then run "},{"child":"ck-lines__0__0__1"},{"text":" with admin rights "},{"child":"ck-lines__0__0__2"},{"text":" and check the "},{"child":"ck-lines__0__0__3"},{"text":" icon"},{"child":"ck-lines__0__0__4"},{"text":" before you continue with the next step of the long setup."}]}},
{"id":"ck-lines__0__0__0-846","name":"ck-lines__0__0__0","properties":[{"type":"BoxSizing","data":"BORDER_BOX"},{"type":"Color","data":{"srgb":{"r":0,"g":0.4,"b":0.8},"original":"#06c"}},{"type":"TextDecorationLine","data":["UNDERLINE"]}],"slot":{"parent":"ck-lines__0__0-845"},"text":"installation guide","meta":{"sourceTag":"a","role":"ws-after","lang":"en"}},
{"id":"ck-lines__0__0__1-847","name":"ck-lines__0__0__1","properties":[{"type":"BoxSizing","data":"BORDER_BOX"},{"type":"FontFamily","data":["Menlo","monospace"]},{"type":"FontSize","data":{"px":12,"original":{"type":"length","px":12}}},{"type":"BackgroundColor","data":{"srgb":{"r":0.9333333333333333,"g":0.9333333333333333,"b":0.9333333333333333},"original":"#eee"}},{"type":"PaddingTop","data":{"px":1}},{"type":"PaddingRight","data":{"px":4}},{"type":"PaddingBottom","data":{"px":1}},{"type":"PaddingLeft","data":{"px":4}},{"type":"BorderTopLeftRadius","data":{"px":3}},{"type":"BorderTopRightRadius","data":{"px":3}},{"type":"BorderBottomRightRadius","data":{"px":3}},{"type":"BorderBottomLeftRadius","data":{"px":3}}],"slot":{"parent":"ck-lines__0__0-845"},"text":"npm install","meta":{"sourceTag":"code","role":"ws-after","lang":"en"}},
{"id":"ck-lines__0__0__2-848","name":"ck-lines__0__0__2","properties":[{"type":"BoxSizing","data":"BORDER_BOX"},{"type":"Display","data":"INLINE_BLOCK"},{"type":"BackgroundColor","data":{"srgb":{"r":0.8,"g":0,"b":0},"original":"#c00"}},{"type":"Color","data":{"srgb":{"r":1,"g":1,"b":1},"original":"#fff"}},{"type":"FontSize","data":{"px":10,"original":{"type":"length","px":10}}},{"type":"PaddingTop","data":{"px":1}},{"type":"PaddingRight","data":{"px":5}},{"type":"PaddingBottom","data":{"px":1}},{"type":"PaddingLeft","data":{"px":5}},{"type":"BorderTopLeftRadius","data":{"px":8}},{"type":"BorderTopRightRadius","data":{"px":8}},{"type":"BorderBottomRightRadius","data":{"px":8}},{"type":"BorderBottomLeftRadius","data":{"px":8}}],"slot":{"parent":"ck-lines__0__0-845"},"text":"NEW","meta":{"sourceTag":"span","role":"ws-after","lang":"en"}},
{"id":"ck-lines__0__0__3-849","name":"ck-lines__0__0__3","properties":[{"type":"Width","data":{"type":"length","px":14}},{"type":"Height","data":{"type":"length","px":14}},{"type":"BoxSizing","data":"BORDER_BOX"}],"slot":{"parent":"ck-lines__0__0-845"},"meta":{"sourceTag":"img","role":"ws-after","attrs":{"src":"css/ordinary-pages/support/icon.png"},"lang":"en"}},
{"id":"ck-lines__0__0__4-850","name":"ck-lines__0__0__4","properties":[{"type":"BoxSizing","data":"BORDER_BOX"}],"slot":{"parent":"ck-lines__0__0-845"},"text":"1","meta":{"sourceTag":"sup","lang":"en"}}]}
"""##

    /// a block `::before` with a ground, before the text
    static let noteTitle = ##"""
{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"ck-pseudo__11__0-1656","name":"ck-pseudo__11__0","properties":[{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}}],"text":"Body of the note","pseudos":{"before":{"properties":{"content":"\"Note\"","display":"block","background":"#fea","font-weight":"bold"},"_text":"Note","_lossy":true,"_lossyReasons":["generated-content-baked"]}},"meta":{"sourceTag":"p","lang":"en"}}]}
"""##

    /// an `::after` that is an item of a flex row
    static let settings = ##"""
{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"ck-pseudo__40__0-1731","name":"ck-pseudo__40__0","properties":[{"type":"Display","data":"FLEX"},{"type":"JustifyContent","data":"SPACE_BETWEEN"}],"text":"Settings","pseudos":{"after":{"properties":{"content":"\"›\""},"_text":"›","_lossy":true,"_lossyReasons":["generated-content-baked"]}},"meta":{"lang":"en"}}]}
"""##

    /// an empty `::before` with a size
    static let bullet = ##"""
{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"ck-pseudo__1__0-1625","name":"ck-pseudo__1__0","properties":[{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}}],"text":"Bullet from a box","pseudos":{"before":{"properties":{"content":"\"\"","display":"inline-block","width":"8px","height":"8px","background":"#06c","margin-right":"6px"}}},"meta":{"sourceTag":"p","lang":"en"}}]}
"""##

    /// an `::after` with the padding shorthand
    static let priceTag = ##"""
{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"ck-pseudo__45__0-1743","name":"ck-pseudo__45__0","properties":[{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}}],"text":"Price 80","pseudos":{"after":{"properties":{"content":"\"-20%\"","display":"inline-block","background":"#c00","color":"#fff","padding":"0 6px","margin-left":"6px","border-radius":"3px"},"_lossy":true,"_lossyReasons":["percentage","generated-content-baked"],"_text":"-20%"}},"meta":{"sourceTag":"p","lang":"en"}}]}
"""##

    /// a bar between `top: 0` and `bottom: 0` of a box without a height
    static let leftBar = ##"""
{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"ck-pseudo__36__0-1721","name":"ck-pseudo__36__0","properties":[{"type":"Position","data":"RELATIVE"},{"type":"PaddingTop","data":{"px":2}},{"type":"PaddingRight","data":{"px":10}},{"type":"PaddingBottom","data":{"px":2}},{"type":"PaddingLeft","data":{"px":10}},{"type":"BackgroundColor","data":{"srgb":{"r":0.9333333333333333,"g":0.9333333333333333,"b":1},"original":"#eef"}}],"text":"Notice text","pseudos":{"before":{"properties":{"content":"\"\"","position":"absolute","left":"0","top":"0","bottom":"0","width":"4px","background":"#06c"}}},"meta":{"lang":"en"}}]}
"""##
}
