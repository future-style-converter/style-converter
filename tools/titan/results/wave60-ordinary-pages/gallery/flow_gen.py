import json,re
o=[];n=[0]
def add(prop,cat,decl,html,css,shows):
    n[0]+=1;p=f"fl{n[0]}"
    o.append({"property":prop,"category":cat,"decl":decl,"html":html.replace('§',p),"css":css.replace('§',p),"visible":True,"shows":shows})
def no(cat,why,*props):
    for p in props:o.append({"property":p,"category":cat,"visible":False,"why":why})
F="font:13px/16px Arial,sans-serif;margin:0"
txt="Small boats rest in the quiet harbor while gulls circle above the old stone pier and the tide slowly comes back in again."
P='<div class="§" data-t>'+txt+'</div>'
base=".§{width:150px;"+F+"}"
two=".§{width:150px;column-count:2;column-gap:14px;"+F+"}"
ruled=".§{width:150px;column-count:2;column-gap:20px;column-rule:4px solid #d33;"+F+"}"
C="columns"
add("column-count",C,"column-count: 2",P,base,"text splits into two columns")
add("column-width",C,"column-width: 65px",P,base,"text splits into columns about 65 px wide")
add("columns",C,"columns: 3",P,".§{width:156px;column-gap:8px;font:11px/14px Arial,sans-serif;margin:0}","text splits into three columns")
add("column-gap",C,"column-gap: 40px",P,".§{width:150px;column-count:2;column-gap:6px;"+F+"}","wide space between the two columns")
add("column-fill",C,"column-fill: auto",'<div class="§" data-t>Small boats rest in the quiet harbor while gulls circle above.</div>',".§{width:150px;height:112px;column-count:2;column-gap:14px;"+F+"}","first column fills before the second starts")
items='<div class="§" data-t>One<br>Two<br>Three<br>Four<br>Five<br>Six</div>'
add("column-height",C,"column-height: 32px",items,".§{width:150px;column-count:2;column-gap:14px;"+F+"}","columns are two lines tall and wrap into new rows")
add("column-wrap",C,"column-wrap: nowrap",items,".§{width:100px;column-count:2;column-gap:8px;column-height:32px;"+F+"}","extra columns go sideways and not below")
rb='<div class="§" data-t>'+txt+'</div>'
add("column-rule",C,"column-rule: 3px solid #2563eb",rb,".§{width:150px;column-count:2;column-gap:20px;"+F+"}","a blue line between the columns")
add("column-rule-color",C,"column-rule-color: #16a34a",rb,ruled,"the line between columns turns green")
add("column-rule-style",C,"column-rule-style: dashed",rb,ruled,"the line between columns is dashed")
add("column-rule-width",C,"column-rule-width: 10px",rb,ruled,"the line between columns is thicker")
span='<div class="§"><h4 data-t>Harbor notes</h4>Small boats rest in the quiet harbor while gulls circle above the old stone pier.</div>'
add("column-span",C,"column-span: all",span,two+".§ h4{margin:0;background:#fde68a;font-size:13px}","the heading stretches across both columns")
grid='<div class="§" data-t>'+''.join(f'<i>{i}</i>' for i in range(1,10))+'</div>'
def g(rules): return ".§{display:grid;grid-template-columns:repeat(3,36px);grid-auto-rows:24px;gap:16px;width:140px;"+F+";"+rules+"}.§ i{background:#e5e7eb;text-align:center;font-style:normal}"
R="row-rule:4px solid #2563eb";K="column-rule:4px solid #d33"
both=R+";"+K
add("row-rule-width",C,"row-rule-width: 12px",grid,g(R),"lines between rows are thicker")
add("row-rule-color",C,"row-rule-color: #16a34a",grid,g(R),"lines between rows turn green")
add("row-rule-style",C,"row-rule-style: dashed",grid,g(R),"lines between rows are dashed")
add("column-rule-break",C,"column-rule-break: intersection",grid,g(both),"column lines break where they cross row gaps")
add("row-rule-break",C,"row-rule-break: intersection",grid,g(both),"row lines break where they cross column gaps")
for ax,rule in (("column",K),("row",R)):
    add(f"{ax}-rule-inset",C,f"{ax}-rule-inset: 14px",grid,g(rule),f"{ax} lines are shortened at their ends")
    for end in ("start","end"):
        add(f"{ax}-rule-inset-cap-{end}",C,f"{ax}-rule-inset-cap-{end}: 20px",grid,g(rule),f"{ax} lines stop 20 px short at the {end} edge")
    for end in ("start","end"):
        add(f"{ax}-rule-inset-junction-{end}",C,f"{ax}-rule-inset-junction-{end}: 8px",grid,g(both+f";{ax}-rule-break:intersection"),f"{ax} line pieces are shortened on their {end} side at crossings")
add("rule-overlap",C,"rule-overlap: column-over-row",grid,g("row-rule:8px solid #2563eb;column-rule:8px solid #d33"),"column lines are painted over row lines where they cross")

T="table"
tb='<table class="§" data-t><tr><td>Tea</td><td>2.50</td></tr><tr><td>Coffee</td><td>3.00</td></tr></table>'
tc=".§{"+F+"}.§ td{border:3px solid #555;padding:4px 10px}"
add("border-collapse",T,"border-collapse: collapse",tb,tc,"neighbouring cell borders merge into one")
add("border-spacing",T,"border-spacing: 12px",tb,tc,"wide space between cells")
add("caption-side",T,"caption-side: bottom",'<table class="§" data-t><caption>Price list</caption><tr><td>Tea</td><td>2.50</td></tr><tr><td>Coffee</td><td>3.00</td></tr></table>',tc,"the caption sits below the table")
add("empty-cells",T,"empty-cells: hide",'<table class="§" data-t><tr><td>Tea</td><td></td></tr><tr><td></td><td>3.00</td></tr></table>',".§{border-collapse:separate;border-spacing:4px;"+F+"}.§ td{border:3px solid #555;background:#fde68a;width:50px;height:24px}","empty cells lose border and background")
add("table-layout",T,"table-layout: fixed",'<table class="§" data-t><tr><td>Extraordinarily long</td><td>A</td></tr><tr><td>Tea</td><td>B</td></tr></table>',".§{width:150px;border-collapse:collapse;"+F+"}.§ td{border:2px solid #555;overflow:hidden;white-space:nowrap}","both columns get equal width")

L="lists"
ul='<ul class="§" data-t><li>Apples</li><li>Pears</li><li>Plums</li></ul>'
uc=".§{width:110px;padding:0 0 0 30px;"+F.replace('line-height','')+"}.§ li{line-height:22px}"
add("list-style-type",L,"list-style-type: square",ul,uc,"square bullets")
add("list-style-type",L,"list-style-type: decimal",ul,uc,"numbered items")
add("list-style-type",L,"list-style-type: upper-roman",ul,uc,"roman numeral markers")
add("list-style-image",L,"list-style-image: url(support/icon.png)",ul,".§{width:90px;padding:0 0 0 60px;"+F+"}.§ li{line-height:36px;height:36px}","a picture replaces each bullet")
add("list-style-position",L,"list-style-position: inside",ul,".§{width:110px;padding:0 0 0 24px;"+F+"}.§ li{background:#dbeafe;margin:0 0 4px}","bullets move inside the item box")
add("list-style",L,"list-style: inside upper-alpha",ul,".§{width:110px;padding:0 0 0 24px;"+F+"}.§ li{background:#dbeafe;margin:0 0 4px}","letter markers inside the item box")

T="content"
add("content",T,'content: "New: "','<p class="§">Summer menu</p>'.replace('Summer menu','<span data-t>Summer menu</span>'),".§{"+F+"}.§ span::before{content:inherit;color:#d33;font-weight:bold}","the word New: appears before the text")
add("quotes",T,'quotes: "\\00AB" "\\00BB"','<p class="§"><q data-t>Fresh bread daily</q></p>',".§{"+F+"}","angle quotation marks around the text")

T="counters"
steps='<div class="§"><p>Mix</p><p data-t>Knead</p><p>Bake</p></div>'
sc=".§{counter-reset:s;"+F+"}.§ p{margin:0;line-height:20px;counter-increment:s}.§ p::before{content:counter(s) '. '}"
add("counter-increment",T,"counter-increment: s 5",steps,sc,"the second number jumps by five")
add("counter-reset",T,"counter-reset: s 7",steps,sc,"numbering restarts at the second item, which reads 8")
add("counter-set",T,"counter-set: s 20",steps,sc,"the second item is numbered 20")

T="paging"
br='<div class="§"><div>Alpha<br>Bravo</div><div class="§b" data-t>Charlie<br>Delta</div><div>Echo<br>Foxtrot<br>Golf<br>Hotel</div></div>'
bc=".§{width:150px;column-count:2;column-gap:14px;"+F+"}.§b{background:#fde68a}"
add("break-before",T,"break-before: column",br,bc,"the highlighted block starts the second column")
br2='<div class="§"><div class="§b" data-t>Charlie<br>Delta</div><div>Echo<br>Foxtrot<br>Golf<br>Hotel<br>India<br>Juliet</div></div>'
add("break-after",T,"break-after: column",br2,bc,"the text after the highlighted block starts the second column")
av='<div class="§"><div>One<br>Two<br>Three</div><div class="§b" data-t>Charlie<br>Delta<br>Echo</div></div>'
ac=".§{width:150px;height:64px;column-count:2;column-fill:auto;column-gap:14px;orphans:1;widows:1;"+F+"}.§b{background:#fde68a}"
add("break-inside",T,"break-inside: avoid",av,ac,"the highlighted block is not split between columns")
add("page-break-inside",T,"page-break-inside: avoid",av,ac,"the highlighted block is not split between columns")
no(T,"print","page-break-after","page-break-before")
no(T,"not in Chrome","margin-break")

no("print","print","page","size")
no("print","not in Chrome","bleed","bookmark-label","bookmark-level","bookmark-state","bookmark-target","footnote-display","footnote-policy","leader","marks")
names=json.load(open('names.json'))
no("regions","not in Chrome",*names["regions"])
no("rhythm","not in Chrome",*names["rhythm"])
no("speech","speech",*names["speech"])
json.dump(o,open('flow.json','w'),indent=1)

d=json.load(open('flow.json'))
have={(x['category'],x['property']) for x in d}
cats="columns table lists content counters paging print regions rhythm speech".split()
print("missing",[(c,p) for c in cats for p in names[c] if (c,p) not in have])
print("bad data-t",[x['property'] for x in d if x['visible'] and len(re.findall(r'\bdata-t\b',x['html']))!=1])
print(len(d),sum(not x['visible'] for x in d))
