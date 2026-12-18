"""Kotlin motorunun (CharacterRig.kt) Python ikizi: rig.json + webp'leri ayni kurallarla cizer.
Sadece kontrol icin. python3 preview.py <id> <cikti.jpg> [durum...]"""
import sys, json, math
import numpy as np
from PIL import Image

ROOT = '/home/claude/andro-d/app/src/main/assets/rigs/'


def mat_t(x, y): return np.array([[1, 0, x], [0, 1, y], [0, 0, 1]], float)
def mat_r(deg):
    r = math.radians(deg); c, s = math.cos(r), math.sin(r)
    return np.array([[c, -s, 0], [s, c, 0], [0, 0, 1]], float)  # y asagi: pozitif = saat yonu
def mat_s(sx, sy): return np.array([[sx, 0, 0], [0, sy, 0], [0, 0, 1]], float)


class Rig:
    def __init__(self, cid):
        self.d = ROOT + cid + '/'
        self.r = json.load(open(self.d + 'rig.json'))
        self.cache = {}

    def img(self, n):
        if n not in self.cache:
            self.cache[n] = Image.open(self.d + n + '.webp').convert('RGBA')
        return self.cache[n]

    def blit(self, canvas, name, M, alpha=1.0):
        im = self.img(name)
        if alpha < 1:
            a = np.array(im); a[..., 3] = (a[..., 3] * alpha).astype(np.uint8); im = Image.fromarray(a)
        inv = np.linalg.inv(M)
        t = im.transform(canvas.size, Image.AFFINE, tuple(inv[:2].ravel()), Image.BICUBIC)
        canvas.alpha_composite(t)


def render(cid, st, scale=1.0, bg=(255, 255, 255, 255)):
    rig = Rig(cid); r = rig.r
    W, H = int(r['w'] * scale), int(r['h'] * scale)
    cv = Image.new('RGBA', (W, H), bg)
    base = mat_s(scale, scale)
    if st.get('pose'):
        p = next(p for p in r['poses'] if p['img'] == st['pose'])
        sz = r['sizes'][p['img']]
        rig.blit(cv, p['img'], base @ mat_t(p['at'][0] - sz[0] / 2, p['at'][1] - sz[1]))
        return cv
    nodes = {n['id']: n for n in r['nodes']}
    imgs = {}
    for n in r['nodes']:
        role = n['role']; im = n['img']
        if role == 'head': im = r['heads'].get(st.get('mood', 'normal'), r['heads']['normal'])
        if role in ('handL', 'handR'):
            side = role[-1]; im = r['hands'][side].get(st.get('hand' + side, 'open'), im)
        imgs[n['id']] = im
    ang = st.get('angles', {})
    world = {}
    def M(nid):
        if nid in world: return world[nid]
        n = nodes[nid]; im = imgs[nid]; pv = r['pivots'][im]
        P = M(n['parent']) if n.get('parent') else base
        m = P @ mat_t(*n['at']) @ mat_r(ang.get(n['role'], 0) + n.get('rot', 0)) @ mat_s(n.get('scale', 1), n.get('scale', 1)) @ mat_t(-pv[0], -pv[1])
        world[nid] = m; return m
    for nid in r['draw']:
        m = M(nid); rig.blit(cv, imgs[nid], m)
        if nodes[nid]['role'] == 'head':
            for key in (f"{imgs[nid]}__m_{st.get('mouth')}", f"{imgs[nid]}__blink" if st.get('blink') else None):
                if key and key in r['overlays']:
                    o = r['overlays'][key]; rig.blit(cv, key, m @ mat_t(o['x'], o['y']))
    return cv


if __name__ == '__main__':
    cid, out = sys.argv[1], sys.argv[2]
    states = [json.loads(s) for s in sys.argv[3:]] or [{}]
    ims = [render(cid, s, 0.5) for s in states]
    w = sum(i.width for i in ims); h = max(i.height for i in ims)
    c = Image.new('RGB', (w, h), 'white'); x = 0
    for i in ims: c.paste(i.convert('RGB'), (x, 0)); x += i.width
    c.save(out, quality=88)
