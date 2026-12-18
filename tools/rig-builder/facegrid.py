import sys, importlib; sys.path.insert(0,'/home/claude/work')
import build
from PIL import Image, ImageDraw, ImageFont
spec=importlib.import_module(sys.argv[1]).SPEC; head=sys.argv[2] if len(sys.argv)>2 else 'head_normal'
h=build.sr(spec, head, spec['sprites'][head], 4); print(h.size)
bg=Image.new('RGBA',h.size,'white'); bg.alpha_composite(h); d=ImageDraw.Draw(bg); f=ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf',14)
for x in range(0,h.width,25): d.line([(x,0),(x,h.height)],fill=(0,120,255) if x%100==0 else (190,215,255)); 
for y in range(0,h.height,25): d.line([(0,y),(h.width,y)],fill=(0,120,255) if y%100==0 else (190,215,255))
for x in range(0,h.width,100): d.text((x+2,2),str(x),fill='red',font=f)
for y in range(100,h.height,100): d.text((2,y+2),str(y),fill='red',font=f)
bg.convert('RGB').save('fg.jpg',quality=90)
