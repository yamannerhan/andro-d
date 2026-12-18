import numpy as np, glob
from PIL import Image
def auto_cells(d, y0, y1, centers, x_min=0, x_max=1254, win=30):
    """Satir bandinda bas sutunlarini alfa vadilerinden ayirir; her merkez icin (x, y0, w, h) doner."""
    a=np.array(Image.open(glob.glob(d+'/01_orijinal_ve_hd/*orijinal_1254.png')[0]))[y0:y1,:,3]
    prof=(a>128).sum(0).astype(float)
    prof=np.convolve(prof,np.ones(5)/5,'same')
    bounds=[]
    for l,r in zip(centers[:-1],centers[1:]):
        m=(l+r)//2; lo,hi=max(l+10,m-win),min(r-10,m+win)
        bounds.append(lo+int(np.argmin(prof[lo:hi])))
    first=max(x_min,centers[0]-(bounds[0]-centers[0]) - 10) if bounds else x_min
    last=min(x_max,centers[-1]+(centers[-1]-bounds[-1]) + 10) if bounds else x_max
    edges=[first]+bounds+[last]
    return [(edges[i],y0,edges[i+1]-edges[i],y1-y0) for i in range(len(centers))]
