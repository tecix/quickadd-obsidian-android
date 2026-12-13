from PIL import Image, ImageDraw, ImageFont
import sys
S=3; W,H=360,780
INTER='/usr/share/fonts/opentype/inter/Inter-Regular.otf'
INTERM='/usr/share/fonts/opentype/inter/Inter-Medium.otf'
SYM='/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf'
def F(p,sz): return ImageFont.truetype(p,int(sz*S))
def pal(kind):
    if kind=='purple': return dict(accent=(0x7C,0x5C,0xFF),on=(255,255,255),bg=(0xF7,0xF6,0xFB),surface=(255,255,255),surface2=(0xF2,0xF0,0xFA),text=(0x1C,0x1B,0x22),text2=(0x6B,0x68,0x78),outline=(0xDD,0xD9,0xEA))
    if kind=='you_dark': return dict(accent=(0x8C,0xD5,0xC6),on=(0x00,0x37,0x2F),bg=(0x19,0x1C,0x1B),surface=(0x2B,0x32,0x30),surface2=(0x3F,0x49,0x46),text=(0xE0,0xE3,0xE1),text2=(0xBE,0xC9,0xC5),outline=(0x56,0x61,0x5E))
    if kind=='you_light': return dict(accent=(0x9A,0x4F,0x2B),on=(255,255,255),bg=(0xFF,0xF8,0xF5),surface=(255,255,255),surface2=(0xFF,0xEA,0xDF),text=(0x22,0x1A,0x16),text2=(0x53,0x44,0x3D),outline=(0xD8,0xC2,0xB9))
class C:
    def __init__(s,p,bg):
        s.p=p; s.im=Image.new('RGB',(W*S,H*S),bg); s.d=ImageDraw.Draw(s.im,'RGBA')
    def rr(s,x,y,w,h,r,fill=None,outline=None,top=False):
        box=[x*S,y*S,(x+w)*S,(y+h)*S]
        if top: s.d.rounded_rectangle(box,r*S,fill=fill,outline=outline,width=S,corners=(True,True,False,False))
        else: s.d.rounded_rectangle(box,r*S,fill=fill,outline=outline,width=S)
    def t(s,x,y,txt,sz,col,bold=False,maxw=None):
        f=F(INTERM if bold else INTER,sz); fs=F(SYM,sz)
        cx=x*S
        for ch in txt:
            ff=fs if ch in '⚡↗›•→' else f
            s.d.text((cx,y*S),ch,font=ff,fill=col)
            cx+=s.d.textlength(ch,font=ff)
        return cx/S-x
    def tw(s,txt,sz,bold=False):
        f=F(INTERM if bold else INTER,sz); fs=F(SYM,sz)
        return sum(s.d.textlength(ch,font=(fs if ch in '⚡↗›•→' else f)) for ch in txt)/S
    def wrap(s,x,y,txt,sz,col,maxw,lh=1.4,bold=False):
        for para in txt.split('\n'):
            line=''
            for w in para.split(' '):
                cand=(line+' '+w).strip()
                if s.tw(cand,sz,bold)>maxw and line:
                    s.t(x,y,line,sz,col,bold); y+=sz*lh; line=w
                else: line=cand
            s.t(x,y,line,sz,col,bold); y+=sz*lh
        return y
    def statusbar(s,col):
        s.t(16,10,'9:41',12,col,True)
        s.t(W-62,10,'5G  92%',11,col)
    def gear(s,x,y,col):
        s.d.ellipse([(x-7)*S,(y-7)*S,(x+7)*S,(y+7)*S],outline=col,width=int(2.2*S))
        for i in range(8):
            import math
            a=i*math.pi/4
            s.d.line([(x+7*math.cos(a))*S,(y+7*math.sin(a))*S,(x+10*math.cos(a))*S,(y+10*math.sin(a))*S],fill=col,width=int(2.6*S))
        s.d.ellipse([(x-2.5)*S,(y-2.5)*S,(x+2.5)*S,(y+2.5)*S],fill=col)

def capture(kind,out,note,chips,sel,status,dark_home):
    p=pal(kind)
    home=(0x2E,0x3B,0x4E) if not dark_home else (0x10,0x14,0x18)
    c=C(p,home)
    # fake home screen: wallpaper gradient blocks + app icons
    for i in range(40):
        c.d.rectangle([0,i*H*S/40,W*S,(i+1)*H*S/40],fill=tuple(int(v*(0.85+0.3*i/40)) for v in home))
    for r in range(4):
        for k in range(4):
            c.rr(30+k*82,90+r*96,52,52,16,fill=(255,255,255,60))
    c.statusbar((255,255,255))
    c.d.rectangle([0,0,W*S,H*S],fill=(0,0,0,102))
    kb=270; top=H-kb-232
    c.rr(0,top,W,232+30,24,fill=p['surface'],top=True)
    c.rr(W/2-18,top+10,36,4,2,fill=p['outline'])
    c.t(16,top+30,'Capture to Obsidian',13,p['text2'],True)
    c.gear(W-34,top+38,p['accent'])
    y=top+60
    if note: c.t(18,y,note,17,p['text'])
    else: c.t(18,y,'Idea, task, note…',17,p['text2'])
    c.d.line([(18+ (c.tw(note,17) if note else 0)+1)*S,(y+2)*S,(18+(c.tw(note,17) if note else 0)+1)*S,(y+22)*S],fill=p['accent'],width=int(2*S))
    y=top+118; x=16
    for i,ch in enumerate(chips):
        w=c.tw(ch,14,True)+28
        if i==sel: c.rr(x,y,w,38,19,fill=p['accent'])
        else: c.rr(x,y,w,38,19,fill=p['surface2'],outline=p['outline'])
        c.t(x+14,y+10,ch,14,p['on'] if i==sel else p['text'],True)
        x+=w+8
    y=top+176
    c.wrap(16,y+4,status,12,p['text2'],230)
    bw=c.tw('Send',15,True)+36
    c.rr(W-16-bw,y,bw,42,21,fill=p['accent'])
    c.t(W-16-bw+18,y+11,'Send',15,p['on'],True)
    # keyboard
    kbc=(0x1F,0x1F,0x24) if dark_home else (0xE8,0xEA,0xED)
    keyc=(0x3A,0x3A,0x40) if dark_home else (255,255,255)
    kt=(230,230,235) if dark_home else (30,30,35)
    c.d.rectangle([0,(H-kb)*S,W*S,H*S],fill=kbc)
    rows=['qwertyuiop','asdfghjkl','zxcvbnm']
    for ri,row in enumerate(rows):
        n=len(row); kw=32; gap=3.6
        x0=(W-(n*kw+(n-1)*gap))/2
        for ki,ch in enumerate(row):
            kx=x0+ki*(kw+gap); ky=H-kb+16+ri*54
            c.rr(kx,ky,kw,44,6,fill=keyc)
            c.t(kx+11,ky+12,ch,17,kt)
    c.rr(80,H-kb+16+3*54,200,44,6,fill=keyc)
    c.im.save(out)

def settings(kind,out):
    p=pal(kind); c=C(p,p['bg'])
    c.statusbar(p['text'])
    x=18; y=44
    c.t(x,y,'QuickAdd',26,p['text'],True); y+=38
    y=c.wrap(x,y,'Unofficial companion for the QuickAdd plugin. Capture ideas into your Obsidian vault with your QuickAdd choices.',14,p['text2'],W-36)+6
    def card(y,h,title):
        c.rr(18,y,W-36,h,18,fill=p['surface']); c.t(34,y+14,title,16,p['text'],True); return y+44
    # vault card
    cy=card(y,150,'1. Vault')
    c.t(34,cy,'Using: Internal storage/Sync/Notes',14,p['text'])
    c.t(34,cy+30,'Vault name in Obsidian',13,p['text2'])
    c.rr(34,cy+50,W-68,40,12,fill=p['surface2'],outline=p['outline']); c.t(46,cy+61,'Notes',15,p['text'])
    y+=162
    cy=card(y,236,'2. Sending')
    opts=[('⚡ Fastest (recommended)','Capture choices write straight to the file.'),('⊘ Never open Obsidian','Writes to the file and shows a toast.'),('↗ Always open Obsidian','Every choice runs through QuickAdd.')]
    for i,(a,b) in enumerate(opts):
        oy=cy+i*64
        c.rr(34,oy,W-68,56,14,fill=p['surface2'] if i==0 else p['surface'],outline=p['accent'] if i==0 else p['outline'])
        c.t(48,oy+9,a,14,p['text']); c.t(48,oy+30,b,13,p['text2'])
    y+=248
    cy=card(y,112,'3. Language and look')
    c.t(34,cy,'App language',13,p['text2'])
    bw=c.tw('English',15,True)+36; c.rr(34,cy+22,bw,40,20,fill=p['accent']); c.t(52,cy+32,'English',15,p['on'],True)
    bw2=c.tw('Tiếng Việt',15,True)+36; c.rr(42+bw,cy+22,bw2,40,20,fill=p['surface'],outline=p['outline']); c.t(60+bw,cy+32,'Tiếng Việt',15,p['accent'],True)
    y+=124
    cy=card(y,178,'4. QuickAdd choices')
    rows=[('⚡ Add a Task','Capture → Daily/{{DATE:YYYY-MM-DD}}.md'),('⚡ Inbox','Capture → Inbox.md'),('↗ New meeting note','Template · a Template choice needs QuickAdd')]
    for i,(a,b) in enumerate(rows):
        ry=cy+i*46
        c.t(34,ry,a+('  · default' if i==0 else ''),15,p['text'],True)
        c.t(34,ry+20,b,12,p['text2'])
        pw=c.tw('Pin',15,True)+30
        c.rr(W-34-pw,ry,pw,36,18,fill=p['surface'],outline=p['outline']); c.t(W-34-pw+15,ry+8,'Pin',15,p['accent'],True)
    c.im.save(out)

capture('purple','/tmp/mock/capture.png','Call the bank about the card',['⚡ Add a Task','⚡ Inbox','↗ New meeting note'],0,'Writes straight to Daily/2026-12-13.md',False)
capture('you_dark','/tmp/mock/capture-dark.png','Read the QuickAdd docs on macros',['⚡ Add a Task','⚡ Inbox','↗ New meeting note'],1,'Writes straight to Inbox.md',True)
settings('you_light','/tmp/mock/settings.png')
