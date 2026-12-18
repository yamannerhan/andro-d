import sys,glob
from PIL import Image,ImageDraw,ImageFont
src,out=sys.argv[1],sys.argv[2]; x0,y0,x1,y1=map(int,sys.argv[3:7]); k=float(sys.argv[7])
im=Image.open(glob.glob(src+'/01_*/*orijinal_1254.png')[0]).convert('RGBA').crop((x0,y0,x1,y1))
bg=Image.new('RGBA',im.size,'white'); bg.alpha_composite(im)
bg=bg.resize((int(im.width*k),int(im.height*k)),Image.LANCZOS); d=ImageDraw.Draw(bg)
f=ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf',11)
for x in range((x0//25+1)*25,x1,25):
    X=(x-x0)*k; d.line([(X,0),(X,bg.height)],fill=(0,120,255) if x%100==0 else (200,220,255))
    if x%100==0: d.text((X+2,2),str(x),fill=(255,0,0),font=f)
for y in range((y0//25+1)*25,y1,25):
    Y=(y-y0)*k; d.line([(0,Y),(bg.width,Y)],fill=(0,120,255) if y%100==0 else (200,220,255))
    if y%100==0: d.text((2,Y+2),str(y),fill=(255,0,0),font=f)
bg.convert('RGB').save(out,quality=88)
