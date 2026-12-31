# logo.py <font.ttf> <out dir> [NAME] [SUBTITLE]: the pack's name in place of the big title, in blocky carved gold
import sys,os,random
from PIL import Image,ImageDraw,ImageFont,ImageFilter,ImageChops
font,out=sys.argv[1:3]; NAME=sys.argv[3] if len(sys.argv)>3 else 'WILDCROWN'; SUB=sys.argv[4] if len(sys.argv)>4 else 'MEDIEVAL SURVIVAL'
P=out+'/assets/minecraft/textures/gui/title/'; os.makedirs(P,exist_ok=True); random.seed(3)
def mask(text,w,h,gap): # coarse letters (1 dot = 2 pixels of the picture), fitted to w x h
    for size in range(120,8,-1):
        f=ImageFont.truetype(font,size); W=sum(f.getlength(c)+gap for c in text)-gap; b=f.getbbox(text)
        if W<=w and b[3]-b[1]<=h: break
    m=Image.new('L',(w,h)); d=ImageDraw.Draw(m); x=(w-W)/2
    for c in text: d.text((x,(h-(b[3]-b[1]))/2-b[1]),c,font=f,fill=255); x+=f.getlength(c)+gap
    return m.point(lambda v:255 if v>110 else 0)
def carve(text,w,h,gap,depth,top,bottom):
    m=mask(text,w-8,h-depth-6,gap); full=Image.new('L',(w,h)); full.paste(m,(4,3)); im=Image.new('RGBA',(w,h))
    side=full.copy()
    for i in range(depth+1): side=ImageChops.lighter(side,ImageChops.offset(full,0,i))
    edge=side.filter(ImageFilter.MaxFilter(3)).filter(ImageFilter.MaxFilter(3)); im.paste((18,14,12,255),mask=edge); im.paste((74,46,22,255),mask=side)
    px=im.load(); f=full.load()
    for y in range(h):
        for x in range(w):
            if not f[x,y]: continue
            t=y/h; c=[top[i]+(bottom[i]-top[i])*t for i in range(3)]; k=random.Random((x//3)*977+(y//3)*31).uniform(.92,1.08)
            if y==0 or not f[x,y-1]: k*=1.25
            elif not f[x-1,y]: k*=1.12
            elif y+1<h and not f[x,y+1]: k*=.72
            px[x,y]=tuple(min(255,int(v*k)) for v in c)+(255,)
    return im
name=carve(NAME,512,88,3,6,(255,226,142),(196,122,40)); big=Image.new('RGBA',(1024,256)); big.paste(name.resize((1024,176),Image.NEAREST),(0,0)); big.save(P+'minecraft.png'); big.save(P+'minceraft.png')
sub=carve(SUB,256,28,2,2,(240,236,224),(176,170,156)); s=Image.new('RGBA',(512,64)); s.paste(sub.resize((512,56),Image.NEAREST),(0,0)); s.save(P+'edition.png')
