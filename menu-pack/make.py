# make.py <dir with pano_0..5.png> <out dir>: the main menu pack (own drawing for the buttons; views are photos of the game)
import sys,os,random,json
from PIL import Image,ImageDraw,ImageFilter
src,out=sys.argv[1:3]; V='/tmp/claude-0/s/303454462783/scratchpad/rp/van/assets/minecraft/textures/gui/'
G=out+'/assets/minecraft/textures/gui/'; os.makedirs(G+'title/background',exist_ok=True); random.seed(7)
for i in range(6): Image.open(f'{src}/pano_{i}.png').convert('RGB').resize((1024,1024),Image.LANCZOS).save(G+f'title/background/panorama_{i}.png')
Image.new('RGBA',(16,128),(0,0,0,0)).save(G+'title/background/panorama_overlay.png')
def bricks(w,h,base,edge,s=2):
    im=Image.new('RGBA',(w*s,h*s)); d=ImageDraw.Draw(im); rows=2; rh=h*s//rows
    d.rectangle((0,0,w*s,h*s),fill=tuple(int(c*.45) for c in base)+(255,))
    for r in range(rows):
        x=-(r*11*s)-2
        while x<w*s:
            bw=random.choice((20,22,24,26))*s; k=random.uniform(.86,1.1)
            for px in range(max(0,x),min(w*s,x+bw-2)):
                for py in range(r*rh+1,(r+1)*rh-1):
                    n=random.uniform(.93,1.07)*k; top=py==r*rh+1 or px==x; bot=py==(r+1)*rh-2 or px==x+bw-3
                    q=1.22 if top else .74 if bot else 1
                    im.putpixel((px,py),tuple(min(255,int(c*n*q)) for c in base)+(255,))
            x+=bw
    d.rectangle((0,0,w*s-1,h*s-1),outline=edge+(255,)); return im
W=Image.open(V+'widgets.png').convert('RGBA'); w2=W.resize((512,512),Image.NEAREST)
sl=Image.open(V+'slider.png').convert('RGBA').resize((512,512),Image.NEAREST)
off=bricks(200,20,(58,58,60),(12,12,14)); nor=bricks(200,20,(104,106,108),(14,14,16)); hov=bricks(200,20,(150,132,96),(244,206,120))
def join(im): # vanilla draws the two halves of the picture side by side: nothing to do, bricks run through
    return im
for y,im in ((46,off),(66,nor),(86,hov)): w2.paste(im,(0,y*2))
w2.save(G+'widgets.png')
kn=bricks(200,20,(140,140,142),(14,14,16)); kh=bricks(200,20,(190,160,100),(250,220,140))
for y,im in ((0,off),(20,off),(40,kn),(60,kh)): sl.paste(im,(0,y*2))
sl.save(G+'slider.png')
bg=bricks(16,16,(84,84,88),(40,40,42),2); bg=bg.resize((32,32)); bg.convert('RGB').save(G+'options_background.png')
json.dump({"pack":{"pack_format":15,"description":"\u00a76Wildcrown Menu\u00a7r\n\u00a77Views from the modpack"}},open(out+'/pack.mcmeta','w'))
Image.open(f'{src}/pano_0.png').convert('RGB').resize((256,256),Image.LANCZOS).save(out+'/pack.png')

# the pack's name: python3 logo.py <Almendra-Bold.ttf> <out dir>
