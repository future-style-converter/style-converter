//
//  UprightLineExcerpts.swift
//  Wave 60, round 8. Boxes of the property gallery, as the converter wrote them; each cell stands at the corner of its page.
//

enum UprightLineExcerpts {

    /// text-orientation: upright
    static let upright = ##"""
{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"wpt__ordinary-pages__gallery-25-with__1-2284","name":"wpt__ordinary-pages__gallery-25-with__1","properties":[{"type":"Position","data":"RELATIVE"},{"type":"Width","data":{"type":"length","px":358}},{"type":"Height","data":{"type":"length","px":980}},{"type":"FontSize","data":{"px":13,"original":{"type":"length","px":13}}},{"type":"FontFamily","data":["Arial","sans-serif"]},{"type":"LineHeight","data":{"original":{"type":"length","px":18}}}]},
{"id":"gallery-25-with__0__5-2295","name":"gallery-25-with__0__5","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Width","data":{"type":"length","px":160}},{"type":"Height","data":{"type":"length","px":120}},{"type":"Left","data":{"px":0}},{"type":"Top","data":{"px":0}}],"slot":{"parent":"wpt__ordinary-pages__gallery-25-with__1-2284"},"meta":{"role":"ws-after"}},
{"id":"gallery-25-with__0__5__0-2296","name":"gallery-25-with__0__5__0","properties":[{"type":"WritingMode","data":"VERTICAL_RL"},{"type":"Height","data":{"type":"length","px":115}},{"type":"FontSize","data":{"px":14,"original":{"type":"length","px":14}}},{"type":"LineHeight","data":{"original":{"type":"length","px":20}}},{"type":"FontFamily","data":["Arial","sans-serif"]},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"TextOrientation","data":"UPRIGHT"}],"slot":{"parent":"gallery-25-with__0__5-2295"},"text":"ABC 123","meta":{"sourceTag":"p"}}]}
"""##

    /// text-combine-upright: all
    static let combined = ##"""
{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"wpt__ordinary-pages__gallery-24-with__1-2223","name":"wpt__ordinary-pages__gallery-24-with__1","properties":[{"type":"Position","data":"RELATIVE"},{"type":"Width","data":{"type":"length","px":358}},{"type":"Height","data":{"type":"length","px":980}},{"type":"FontSize","data":{"px":13,"original":{"type":"length","px":13}}},{"type":"FontFamily","data":["Arial","sans-serif"]},{"type":"LineHeight","data":{"original":{"type":"length","px":18}}}]},
{"id":"gallery-24-with__0__4-2232","name":"gallery-24-with__0__4","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Width","data":{"type":"length","px":160}},{"type":"Height","data":{"type":"length","px":120}},{"type":"Left","data":{"px":0}},{"type":"Top","data":{"px":0}}],"slot":{"parent":"wpt__ordinary-pages__gallery-24-with__1-2223"},"meta":{"role":"ws-after"}},
{"id":"gallery-24-with__0__4__0-2233","name":"gallery-24-with__0__4__0","properties":[{"type":"WritingMode","data":"VERTICAL_RL"},{"type":"Height","data":{"type":"length","px":110}},{"type":"FontSize","data":{"px":22,"original":{"type":"length","px":22}}},{"type":"LineHeight","data":{"original":{"type":"length","px":30}}},{"type":"FontFamily","data":["Hiragino Mincho ProN","serif"]},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}}],"slot":{"parent":"gallery-24-with__0__4-2232"},"text":"平成年","meta":{"sourceTag":"p","runs":[{"text":"平成"},{"child":"gallery-24-with__0__4__0__0"},{"text":"年"}]}},
{"id":"gallery-24-with__0__4__0__0-2234","name":"gallery-24-with__0__4__0__0","properties":[{"type":"TextCombineUpright","data":{"type":"all"}}],"slot":{"parent":"gallery-24-with__0__4__0-2233"},"text":"31","meta":{"sourceTag":"span"}}]}
"""##
}
