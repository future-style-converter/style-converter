import json,re
D='<scratch>/gallery/'
out=[];n=[0]
def S(cat,prop,decl,html,css,shows):
    n[0]+=1; p='pt%d'%n[0]
    out.append(dict(property=prop,category=cat,decl=decl,html=html.replace('@',p),css=css.replace('@',p),visible=True,shows=shows))
def H(cat,prop,why):
    out.append(dict(property=prop,category=cat,visible=False,why=why))
F='font:13px/18px Arial,sans-serif;margin:0;'
BOX='<div class="@" data-t></div>'
WRAP='<div class="@w"><div class="@" data-t></div></div>'
L='url(support/landscape.png)'
# background
c='background'
def bg(prop,decl,css,shows): S(c,prop,decl,BOX,'.@{width:150px;height:100px;%s}'%css,shows)
S(c,'background-attachment','background-attachment: fixed',WRAP,'.@w{padding:40px 0 0 50px}.@{width:100px;height:70px;background-image:%s}'%L,'the picture is placed against the window, so another part shows')
bg('background-clip','background-clip: content-box','box-sizing:border-box;padding:16px;border:6px dashed #334155;background-color:#f59e0b','the colour stops at the content box')
S(c,'background-clip','background-clip: text','<div class="@" data-t>SAMPLE</div>','.@{width:150px;font:bold 34px/50px Arial,sans-serif;color:transparent;background-image:linear-gradient(90deg,#dc2626,#2563eb)}','the gradient shows only inside the letters')
bg('background-image','background-image: linear-gradient(135deg, #2563eb, #f472b6)','','diagonal blue to pink gradient')
bg('background-image','background-image: radial-gradient(circle at center, #fde047, #dc2626 70%)','','yellow centre fading to red')
bg('background-image','background-image: conic-gradient(#ef4444, #eab308, #22c55e, #3b82f6, #ef4444)','','colour wheel sweep')
bg('background-image','background-image: url(support/product.png)','background-size:100px 100px;background-repeat:no-repeat;border:1px solid #94a3b8','a picture appears in the box')
bg('background-origin','background-origin: content-box','box-sizing:border-box;padding:20px;border:1px solid #334155;background-image:%s;background-size:100px 56px;background-repeat:no-repeat'%L,'the picture starts inside the padding')
P='background-image:url(support/icon.png);background-repeat:no-repeat;background-color:#e2e8f0'
bg('background-position','background-position: right bottom',P,'the icon moves to the bottom right corner')
H(c,'background-position-block','not in Chrome'); H(c,'background-position-inline','not in Chrome')
bg('background-position-x','background-position-x: 100%',P,'the icon moves to the right edge')
bg('background-position-y','background-position-y: 100%',P,'the icon moves to the bottom edge')
bg('background-repeat','background-repeat: no-repeat','background-image:url(support/icon.png);background-color:#e2e8f0','one icon instead of a tiled pattern')
bg('background-repeat','background-repeat: space','background-image:url(support/icon.png);background-color:#e2e8f0','whole icons with even gaps')
B='background-image:url(support/portrait.png);background-repeat:no-repeat;background-color:#e2e8f0'
bg('background-size','background-size: cover',B,'the picture fills the whole box, cropped')
bg('background-size','background-size: contain',B,'the whole picture fits inside the box')
bg('background-size','background-size: 60px 40px',B,'the picture is drawn 60 by 40 px')
bg('background','background: #0f766e url(support/icon.png) no-repeat center','','teal box with a centred icon')
# borders
c='borders'
def bx(prop,decl,css,shows): S(c,prop,decl,BOX,'.@{box-sizing:border-box;width:130px;height:80px;%s}'%css,shows)
sides={'top':'top','right':'right','bottom':'bottom','left':'left','block-start':'top','block-end':'bottom','inline-start':'left','inline-end':'right'}
cols=['#dc2626','#2563eb','#16a34a','#d97706','#9333ea','#db2777','#0891b2','#65a30d']
styles=['dashed','dotted','double','dashed','dotted','double','dashed','dotted']
for i,(s,e) in enumerate(sides.items()):
    bx('border-%s-color'%s,'border-%s-color: %s'%(s,cols[i]),'border:10px solid #cbd5e1','the %s edge is coloured'%e)
    bx('border-%s-style'%s,'border-%s-style: %s'%(s,styles[i]),'border:8px solid #334155','the %s edge is %s'%(e,styles[i]))
    bx('border-%s-width'%s,'border-%s-width: 16px'%s,'border:3px solid #334155','the %s edge is thick'%e)
for prop,e in [('top-left','top left'),('top-right','top right'),('bottom-right','bottom right'),('bottom-left','bottom left'),('start-start','top left'),('start-end','top right'),('end-start','bottom left'),('end-end','bottom right')]:
    bx('border-%s-radius'%prop,'border-%s-radius: 32px'%prop,'background:#2563eb','the %s corner is rounded'%e)
    shape={'top-left':'bevel','top-right':'scoop','bottom-right':'notch','bottom-left':'squircle','start-start':'scoop','start-end':'bevel','end-start':'notch','end-end':'bevel'}[prop]
    bx('corner-%s-shape'%prop,'corner-%s-shape: %s'%(prop,shape),'background:#7c3aed;border-radius:34px','the %s corner has a %s shape'%(e,shape))
bx('border-radius','border-radius: 16px','background:#0f766e','all corners are rounded')
bx('border-radius','border-radius: 50% / 30%','background:#be123c','elliptical corners')
bx('border','border: 4px solid #dc2626','background:#fee2e2','a red frame appears')
bx('border-width','border-width: 4px 10px 16px 22px','border-style:solid;border-color:#334155','each edge has its own width')
bx('border-style','border-style: dashed','border-width:6px;border-color:#2563eb','dashed frame')
bx('border-style','border-style: double','border-width:10px;border-color:#16a34a','double frame')
bx('border-style','border-style: groove','border-width:12px;border-color:#94a3b8','carved groove frame')
H(c,'border-boundary','not in Chrome')
G='border:14px solid #94a3b8;border-image-slice:30;'
SRC='border-image-source:url(support/product.png);'
bx('border-image-source','border-image-source: linear-gradient(45deg, #dc2626, #2563eb)','border:12px solid #94a3b8;border-image-slice:1','the frame is painted with a gradient')
bx('border-image-slice','border-image-slice: 100','border:18px solid transparent;'+SRC,'the frame pieces are cut from 100 px of the picture')
bx('border-image-width','border-image-width: 24px','border:8px solid transparent;border-image-slice:100;'+SRC,'the picture frame is wider than the border')
S(c,'border-image-outset','border-image-outset: 12px',WRAP,'.@w{padding:18px}.@{box-sizing:border-box;width:110px;height:70px;background:#fde68a;border:8px solid transparent;border-image-source:linear-gradient(45deg,#dc2626,#2563eb);border-image-slice:1}','the frame is drawn outside the box')
bx('border-image-repeat','border-image-repeat: round','border:20px solid transparent;border-image-slice:100;'+SRC,'edge pieces are tiled, not stretched')
S(c,'box-decoration-break','box-decoration-break: clone','<p class="@"><span data-t>Short sample text that wraps onto several lines here.</span></p>','.@{width:130px;font:13px/28px Arial,sans-serif;margin:0;padding:4px}.@ span{border:2px solid #2563eb;border-radius:8px;padding:2px 8px;background:#dbeafe}','each line gets its own full border and padding')
def sh(prop,decl,shows,css='background:#fff;border:1px solid #e2e8f0;border-radius:6px'):
    S(c,prop,decl,WRAP,'.@w{padding:20px}.@{width:100px;height:60px;%s}'%css,shows)
sh('box-shadow','box-shadow: 0 6px 14px rgba(0,0,0,0.3)','soft shadow below the card')
sh('box-shadow','box-shadow: inset 0 0 14px rgba(0,0,0,0.45)','shadow inside the box')
sh('box-shadow','box-shadow: 0 0 0 4px #2563eb, 8px 8px 0 4px #f59e0b','a ring and an offset solid shadow')
for prop,decl,css,shows in [('outline','outline: 4px solid #dc2626','background:#e2e8f0','a red line around the box'),
 ('outline-color','outline-color: #16a34a','background:#e2e8f0;outline:6px solid #94a3b8','the outline is green'),
 ('outline-style','outline-style: dashed','background:#e2e8f0;outline-width:5px;outline-color:#334155','a dashed outline appears'),
 ('outline-width','outline-width: 10px','background:#e2e8f0;outline:2px solid #7c3aed','the outline is thick'),
 ('outline-offset','outline-offset: 10px','background:#e2e8f0;outline:3px solid #2563eb','a gap between box and outline')]:
    sh(prop,decl,shows,css)
# color
c='color'
S(c,'accent-color','accent-color: #dc2626','<div class="@" data-t><input type="checkbox" checked> <input type="radio" checked> <input type="range" value="60"></div>','.@{width:155px;%s}.@ input{vertical-align:middle}.@ input[type=range]{width:90px}'%F,'the controls are red')
S(c,'background-blend-mode','background-blend-mode: multiply',BOX,'.@{width:150px;height:100px;background-color:#f472b6;background-image:%s;background-size:cover}'%L,'the picture is mixed with the pink colour')
S(c,'background-color','background-color: #fbbf24',BOX,'.@{width:130px;height:80px}','the box is amber')
S(c,'color','color: #2563eb','<p class="@" data-t>Short sample text in colour.</p>','.@{width:140px;%s}'%F,'blue text')
S(c,'color-scheme','color-scheme: dark','<div class="@" data-t><input value="Name"> <button>Save</button> <input type="checkbox"></div>','.@{width:140px;padding:8px;%sbackground:Canvas;color:CanvasText}.@ input:not([type]){width:100px}'%F,'the panel and controls turn dark')
H(c,'dynamic-range-limit','hint only')
IM='<img class="@" data-t src="support/landscape.png" alt="">'
ICSS='.@{display:block;width:150px;height:100px;object-fit:cover}'
for decl,shows in [('filter: grayscale(1)','the picture is grey'),('filter: blur(4px)','the picture is blurred'),('filter: hue-rotate(120deg) saturate(2)','the colours are shifted')]:
    S(c,'filter',decl,IM,ICSS,shows)
S(c,'mix-blend-mode','mix-blend-mode: difference','<div class="@w"><div class="@" data-t></div></div>','.@w{width:150px;height:100px;background:%s center/cover}.@{width:90px;height:60px;margin:0;position:relative;top:20px;left:30px;background:#facc15}'%L,'the yellow block is mixed with the picture behind')
S(c,'opacity','opacity: 0.35',IM,ICSS,'the picture is faded')
# images
c='images'
S(c,'image-rendering','image-rendering: pixelated','<img class="@" data-t src="support/icon.png" alt="">','.@{display:block;width:115px;height:115px}','hard pixel edges when enlarged')
OI='<img class="@" data-t src="support/portrait.png" alt="">'
OC='.@{display:block;width:150px;height:100px;background:#e2e8f0;%s}'
for decl,shows in [('object-fit: cover','the picture fills the box, cropped'),('object-fit: contain','the whole picture with empty sides'),('object-fit: none','the picture at its natural size, cropped')]:
    S(c,'object-fit',decl,OI,OC%'',shows)
S(c,'object-position','object-position: left top',OI,OC%'object-fit:none','the top left part of the picture shows')
S(c,'object-view-box','object-view-box: inset(25% 25% 25% 25%)','<img class="@" data-t src="support/landscape.png" alt="">','.@{display:block;width:150px;height:84px}','zoomed into the middle of the picture')
# appearance
c='appearance'
S(c,'appearance','appearance: none','<div class="@"><input type="checkbox" checked data-t> Option</div>','.@{width:120px;%s}.@ input{width:20px;height:20px;border:2px solid #7c3aed;vertical-align:middle}'%F,'the native checkbox look is removed')
H(c,'appearance-variant','not in Chrome'); H(c,'color-adjust','print'); H(c,'image-rendering-quality','not in Chrome')
# interactions
c='interactions'
for p,w in [('caret','interaction'),('caret-shape','interaction'),('cursor','interaction'),('interactivity','interaction'),('pointer-events','interaction')]: H(c,p,w)
S(c,'resize','resize: both',BOX,'.@{width:130px;height:80px;overflow:auto;border:1px solid #64748b}','a resize grip in the bottom right corner')
H(c,'scroll-behavior','scrolling'); H(c,'touch-action','interaction'); H(c,'user-select','interaction')
# rendering
c='rendering'
H(c,'color-interpolation','not in Chrome')
S(c,'color-interpolation-filters','color-interpolation-filters: sRGB','<svg class="@" width="150" height="80"><filter id="@f" data-t><feColorMatrix type="saturate" values="0"/></filter><g filter="url(#@f)"><rect width="50" height="80" fill="#ff0000"/><rect x="50" width="50" height="80" fill="#00ff00"/><rect x="100" width="50" height="80" fill="#0000ff"/></g></svg>','.@{display:block}','the grey tones of the filtered bars change')
H(c,'color-rendering','not in Chrome')
S(c,'content-visibility','content-visibility: hidden','<div class="@" data-t><p>Hidden sample text inside the box.</p></div>','.@{width:130px;height:80px;border:2px solid #334155}.@ p{%spadding:6px}'%F,'the content is not drawn, the frame stays')
S(c,'field-sizing','field-sizing: content','<input class="@" data-t value="Hi">','.@{%spadding:3px}'%F,'the input shrinks to fit its text')
H(c,'forced-color-adjust','hint only'); H(c,'image-orientation','hint only'); H(c,'image-resolution','not in Chrome')
H(c,'input-security','not in Chrome'); H(c,'interpolate-size','motion'); H(c,'print-color-adjust','print')
S(c,'zoom','zoom: 1.6','<div class="@" data-t>Sample</div>','.@{width:80px;height:44px;background:#fde68a;border:2px solid #b45309;%s}'%F,'the box and its text are larger')

json.dump(out,open(D+'paint.json','w'),indent=1)
d=json.load(open(D+'paint.json'));names=json.load(open(D+'names.json'))
cats='background borders color images appearance interactions rendering'.split()
for k in cats:
    have={x['property'] for x in d if x['category']==k}
    print(k,'missing',set(names[k])-have,'extra',have-set(names[k]))
bad=[x['property'] for x in d if x['visible'] and len(re.findall(r'\bdata-t\b',x['html']))!=1]
v=[x for x in d if x['visible']]
print(len(d),len(v),len(d)-len(v),'bad',bad)
pref=[re.findall(r'pt\d+',x['html']+x['css']) for x in v]
print('dupdecl',len(v)-len({(x['property'],x['decl']) for x in v}))
