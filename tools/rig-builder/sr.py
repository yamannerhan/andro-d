import sys, torch, numpy as np, spandrel
from PIL import Image
torch.set_num_threads(2)
_m={}
def model(name):
    if name not in _m:
        m=spandrel.ModelLoader().load_from_file(f'/home/claude/models/{name}.pth'); m.eval(); _m[name]=m
    return _m[name]
def up(img, name='anime6b', scale=2):
    """RGBA PIL -> RGBA PIL upscaled by `scale` (model x4 then Lanczos down)."""
    img=img.convert('RGBA'); a=np.array(img)
    rgb=a[...,:3].astype(np.float32)/255; al=a[...,3]
    m=model(name)
    with torch.no_grad():
        t=torch.from_numpy(rgb).permute(2,0,1)[None]
        o=m(t)[0].permute(1,2,0).clamp(0,1).numpy()
        ta=torch.from_numpy(np.repeat(al[...,None].astype(np.float32)/255,3,2)).permute(2,0,1)[None]
        oa=m(ta)[0].permute(1,2,0).clamp(0,1).numpy().mean(2)
    out=np.dstack([(o*255).round(),(oa*255).round()]).astype(np.uint8)
    im=Image.fromarray(out,'RGBA')
    W,H=img.size
    return im.resize((round(W*scale),round(H*scale)),Image.LANCZOS) if scale!=4 else im
if __name__=='__main__':
    import time; t=time.time()
    im=Image.open(sys.argv[1]); up(im,sys.argv[3] if len(sys.argv)>3 else 'anime6b').save(sys.argv[2]); print(time.time()-t)
