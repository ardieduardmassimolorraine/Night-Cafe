from PIL import Image,ImageDraw,ImageFilter
import numpy as np
from scipy import ndimage as ndi
N=1024;CY=(98,224,255);CORE=(235,252,255)
def shape_layers():
    L=[]
    # each item: mask image (L) of the stroke
    m=Image.new('L',(N,N),0);d=ImageDraw.Draw(m)
    d.rounded_rectangle((250,470,700,790),radius=95,outline=255,width=34)
    d.arc((650,520,830,720),-80,80,fill=255,width=34)
    d.rounded_rectangle((200,815,760,848),radius=16,fill=255)
    for x in (345,470):
        pts=[(x+i*3+ (24 if i%2 else 0)*(1 if i<6 else -1)*0,0) for i in range(1)]
    for x0 in (360,490):
        pts=[]
        for t in range(0,41):
            y=420-t*6.3; xx=x0+np.sin(t/40*np.pi*2)*22+ t*.0
            pts.append((xx,y))
        d.line(pts,fill=255,width=26,joint='curve')
    # moon crescent outline
    yy,xx=np.mgrid[0:N,0:N]
    outer=((xx-745)**2+(yy-275)**2)<=105**2
    inner=((xx-795)**2+(yy-235)**2)<=88**2
    cres=outer&~inner
    edge=cres&~ndi.binary_erosion(cres,iterations=11)
    mm=np.array(m)>0
    return mm|edge
mask=shape_layers()
mimg=Image.fromarray((mask*255).astype('uint8'))
# fit glyph into safe zone: crop bbox and scale to ~600px, centered
bb=mimg.getbbox();crop=mimg.crop(bb);s=600/max(crop.size);crop=crop.resize((int(crop.width*s),int(crop.height*s)),Image.LANCZOS)
core=Image.new('L',(N,N),0);core.paste(crop,((N-crop.width)//2,(N-crop.height)//2))
dist=ndi.distance_transform_edt(np.array(core)>128)
thin=Image.fromarray(((dist>6)*255).astype('uint8')).filter(ImageFilter.GaussianBlur(1.2))
glow=Image.new('RGBA',(N,N),(0,0,0,0))
for r,a in ((60,.55),(28,.8),(12,1)):
    g=core.filter(ImageFilter.GaussianBlur(r)).point(lambda v,a=a:int(min(255,v*a*1.6)))
    layer=Image.new('RGBA',(N,N),CY+(0,));layer.putalpha(g);glow=Image.alpha_composite(glow,layer)
body=Image.new('RGBA',(N,N),CY+(0,));body.putalpha(core);fg=Image.alpha_composite(glow,body)
cr=Image.new('RGBA',(N,N),CORE+(0,));cr.putalpha(thin);fg=Image.alpha_composite(fg,cr)
fg.save('fg.png')
# background gradient
bg=Image.new('RGB',(N,N));px=bg.load()
for y in range(N):
    t=y/N;c=(int(5+14*t),int(10+22*t),int(31+60*t))
    for x in range(N):px[x,y]=c
full=bg.convert('RGBA');full.alpha_composite(fg);full.convert('RGB').save('icon.png')
print('ok',bb)
