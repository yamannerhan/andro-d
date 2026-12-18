import numpy as np, cv2
from PIL import Image
def key_skin(im, thr=38, soft=22):
    """Remove the skin-coloured background of a mouth/eye strip: keep pixels far from the border skin colour."""
    a=np.array(im.convert('RGBA')).astype(np.float32)
    h,w=a.shape[:2]
    # skin colour = median of opaque pixels in a ring near the strip border
    ring=np.zeros((h,w),bool); b=max(3,h//8); ring[:b,:]=ring[-b:,:]=ring[:,:b]=ring[:,-b:]=True
    ring &= a[...,3]>200
    # fallback: opaque pixels in the outer 20% columns
    if ring.sum()<20: ring=(a[...,3]>200); ring[:, w//5:4*w//5]=False
    skin=np.median(a[...,:3][ring],0)
    lab=cv2.cvtColor(a[...,:3].astype(np.uint8),cv2.COLOR_RGB2LAB).astype(np.float32)
    sl=cv2.cvtColor(skin.reshape(1,1,3).astype(np.uint8),cv2.COLOR_RGB2LAB).astype(np.float32)[0,0]
    d=np.sqrt(((lab-sl)**2).sum(-1))
    k=np.clip((d-thr)/soft,0,1)
    # keep only the main blob (connected to centre)
    m=(k>0.3).astype(np.uint8)
    n,lbl,st,_=cv2.connectedComponentsWithStats(m)
    if n>1:
        keep=np.zeros(n,bool)
        areas=st[1:,cv2.CC_STAT_AREA]; big=areas.max()
        for i in range(1,n):
            if st[i,cv2.CC_STAT_AREA]>0.08*big: keep[i]=True
        k=k*cv2.dilate(keep[lbl].astype(np.uint8),np.ones((5,5),np.uint8)).astype(np.float32)
    k=cv2.GaussianBlur(k,(0,0),1.2)
    a[...,3]=a[...,3]*k
    return Image.fromarray(a.clip(0,255).astype(np.uint8),'RGBA'), skin
def place(base, ins, cx, cy, width, angle=0):
    s=width/ins.width; ins=ins.resize((int(ins.width*s),int(ins.height*s)),Image.LANCZOS)
    if angle: ins=ins.rotate(angle,Image.BICUBIC,expand=True)
    out=base.copy(); out.alpha_composite(ins,(int(cx-ins.width/2),int(cy-ins.height/2))); return out
def eyelid_patch(strip, half, box_frac=(0.0,0.35,1.0,1.0)):
    """Return one eye (half='L'/'R') of a closed-eye strip, cropped below the brow, with a feathered oval alpha."""
    w,h=strip.size
    x0=0 if half=='L' else w//2; x1=w//2 if half=='L' else w
    c=strip.crop((x0,int(h*box_frac[1]),x1,int(h*box_frac[3]))).convert('RGBA')
    a=np.array(c).astype(np.float32); hh,ww=a.shape[:2]
    yy,xx=np.mgrid[0:hh,0:ww]; e=((xx-ww/2)/(ww*0.47))**2+((yy-hh/2)/(hh*0.47))**2
    m=np.clip((1-e)/0.35,0,1)
    a[...,3]=np.minimum(a[...,3],m*255)
    return Image.fromarray(a.astype(np.uint8),'RGBA')
def match_color(patch, base, cx, cy, r):
    """Shift patch skin tone to the base image's tone around (cx,cy)."""
    b=np.array(base).astype(np.float32); p=np.array(patch).astype(np.float32)
    y0,y1,x0,x1=int(cy-r),int(cy+r),int(cx-r*1.6),int(cx+r*1.6)
    reg=b[max(0,y0):y1,max(0,x0):x1]; sel=reg[...,3]>250
    ref=np.median(reg[...,:3][sel],0)
    pm=np.median(p[...,:3][p[...,3]>200],0)
    p[...,:3]=np.clip(p[...,:3]+(ref-pm),0,255)
    return Image.fromarray(p.astype(np.uint8),'RGBA')
