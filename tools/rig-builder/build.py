"""EROAI karakter rig olusturucu.
Bir karakter tanimi (spec) alir; atlastan parcalari keser, alfa kenarlarini temizler,
AI ile 2x buyutur (Real-ESRGAN), yuz katmanlarini (agiz + goz kapagi) uretir ve
app/src/main/assets/rigs/<id>/ altina webp + rig.json yazar.
Kullanim: python3 build.py <spec_modulu>
"""
import sys, os, glob, json, importlib, re
import numpy as np, cv2
from PIL import Image
sys.path.insert(0, os.path.dirname(__file__))
from sr import up
from mouth import key_skin, place, eyelid_patch, match_color

LAST_BB = (0, 0, 0, 0)
ORIGIN = {}
CACHE = '/home/claude/work/cache'; os.makedirs(CACHE, exist_ok=True)


def part_path(d, n):
    return glob.glob(f'{d}/02_tekil_parcalar/part_{n:03d}_*.png')[0]


def atlas(d):
    return Image.open(glob.glob(f'{d}/01_orijinal_ve_hd/*orijinal_1254.png')[0]).convert('RGBA')


def clean_alpha(im, lo=40, hi=200, keep=0.12):
    a = np.array(im.convert('RGBA'))
    al = a[..., 3].astype(np.float32)
    al = np.clip((al - lo) / (hi - lo), 0, 1)
    m = (al > 0.5).astype(np.uint8)
    n, lbl, st, _ = cv2.connectedComponentsWithStats(m, 8)
    if n > 2:
        areas = st[1:, cv2.CC_STAT_AREA]; big = areas.max()
        ok = np.zeros(n, bool); ok[1:] = areas >= keep * big
        mask = cv2.dilate(ok[lbl].astype(np.uint8), np.ones((3, 3), np.uint8))
        al *= mask
    # renk kirliligi (kirmizi hale): yari saydam kenar piksellerinin rengini ic renkle degistir
    rgb = a[..., :3].copy()
    solid = (al > 0.95).astype(np.uint8)
    if solid.any():
        inp = cv2.inpaint(rgb, (1 - solid) * 255, 3, cv2.INPAINT_TELEA) if solid.mean() < 0.999 else rgb
        edge = (al > 0) & (al <= 0.95)
        rgb[edge] = inp[edge]
    a[..., :3] = rgb; a[..., 3] = (al * 255).round().astype(np.uint8)
    im = Image.fromarray(a, 'RGBA')
    bb = im.getbbox()
    global LAST_BB
    LAST_BB = bb or (0, 0, im.width, im.height)
    return im.crop(bb) if bb else im


def get_src(spec, src):
    """src: parca numarasi (int) ya da atlas dikdortgeni (x, y, w, h)."""
    d = spec['dir']
    if isinstance(src, int):
        return clean_alpha(Image.open(part_path(d, src)))
    x, y, w, h = src
    return clean_alpha(atlas(d).crop((x, y, x + w, y + h)))


def sr(spec, key, src, scale):
    """Kaynak parcayi `scale` * (sahne carpani) boyutuna getirir. dict kaynak: {'src','scale','erase'}"""
    extra = 1.0; erase = None; lo = 40; src_fade = 0
    if isinstance(src, dict):
        extra = src.get('scale', 1.0); erase = src.get('erase'); lo = src.get('lo', 40); src_fade = src.get('fade', 0); src = src['src']
    k = spec.get('unit', 2) * extra * (scale / 2)
    f = f"{CACHE}/{spec['id']}_{key}_{k:.3f}.png"
    if os.path.exists(f):
        if os.path.exists(f + '.json'): ORIGIN[key] = tuple(json.load(open(f + '.json')))
        return Image.open(f)
    if isinstance(src, int):
        im = get_src(spec, src)
    else:
        x0, y0, w0, h0 = src
        raw = atlas(spec['dir']).crop((x0, y0, x0 + w0, y0 + h0))
        if erase:  # atlas koordinatlarinda silinecek cokgenler (bas gibi)
            from PIL import ImageDraw, ImageFilter
            m = Image.new('L', raw.size, 255); d = ImageDraw.Draw(m)
            for poly in erase: d.polygon([(p[0] - x0, p[1] - y0) for p in poly], fill=0)
            m = m.filter(ImageFilter.GaussianBlur(2))
            a = np.array(raw); a[..., 3] = (a[..., 3].astype(np.float32) * np.array(m) / 255).astype(np.uint8); raw = Image.fromarray(a)
        fade = src_fade
        if fade:  # hucre kenarlarinda yumusak gecis (komsu parcalarin sac uclari duz kesik gorunmesin)
            a = np.array(raw).astype(np.float32); w = a.shape[1]; hh = a.shape[0]
            xs = np.arange(w); fx = np.clip(np.minimum(xs, w - 1 - xs) / fade, 0, 1) ** 1.5
            ys = np.arange(hh); fy = np.clip(np.minimum(ys, hh - 1 - ys) / (fade * 0.6), 0, 1) ** 1.5
            a[..., 3] *= fy[:, None] * fx[None, :]; raw = Image.fromarray(a.astype(np.uint8))
        im = clean_alpha(raw, lo=lo)
        ORIGIN[key] = (x0 + LAST_BB[0], y0 + LAST_BB[1], k)
    im = up(im, spec.get('model', 'anime6b'), k) if k > 1.01 else (im.resize((round(im.width * k), round(im.height * k)), Image.LANCZOS) if k < 0.99 else im)
    im.save(f)
    if key in ORIGIN: json.dump(list(ORIGIN[key]), open(f + '.json', 'w'))
    return im


def save_webp(im, path):
    im.save(path, 'WEBP', quality=90, alpha_quality=100, method=6)


def build(spec):
    out = f"/home/claude/andro-d/app/src/main/assets/rigs/{spec['id']}"
    os.makedirs(out, exist_ok=True)
    for f in glob.glob(out + '/*'):
        os.remove(f)
    sizes = {}
    for name, src in spec['sprites'].items():
        im = sr(spec, name, src, 2)
        if name in spec.get('flip', []):
            im = im.transpose(Image.FLIP_LEFT_RIGHT)
        save_webp(im, f'{out}/{name}.webp'); sizes[name] = im.size
    # Yuz katmanlari: 4x calisilir, 2x kaydedilir. Konumlar 4x bas goruntusune gore.
    overlays = {}
    for head, face in spec.get('faces', {}).items():
        base4 = sr(spec, head, spec['sprites'][head], 4)
        W2, H2 = sizes[head]
        def emit(key, layer):
            layer = layer.resize((W2, H2), Image.LANCZOS)
            bb = layer.getbbox()
            if not bb: return
            save_webp(layer.crop(bb), f'{out}/{key}.webp')
            overlays[key] = {'head': head, 'x': bb[0], 'y': bb[1]}
        for mk, (src, cx, cy, w, ang) in face.get('mouths', {}).items():
            m = sr(spec, f'mouthsrc_{src}', src, 4)
            k, _ = key_skin(m, *face.get('key', (38, 22)))
            empty = Image.new('RGBA', base4.size, (0, 0, 0, 0))
            emit(f'{head}__m_{mk}', place(empty, k, cx, cy, w, ang))
        bl = face.get('blink')
        if bl:
            src, eyes = bl
            s = sr(spec, f'eyesrc_{src}', src, 4)
            layer = Image.new('RGBA', base4.size, (0, 0, 0, 0))
            for half, cx, cy, w, ang in eyes:
                if isinstance(half, int):  # tek goz parcasi (kapali goz) oldugu gibi
                    p = sr(spec, f'eyesrc_{half}', half, 4)
                else:
                    p = match_color(eyelid_patch(s, half, face.get('lidbox', (0, .35, 1, 1))), base4, cx, cy, w * 0.3)
                layer = place(layer, p, cx, cy, w, ang)
            emit(f'{head}__blink', layer)
    rig = dict(spec['rig'])
    # Otomatik pivotlar: 'bottom' = alttaki opak satirlarin ortasi, 'top' = ustteki opak satirlarin ortasi
    piv = {}
    for name, mode in spec.get('pivots', {}).items():
        if isinstance(mode, (list, tuple)) and not isinstance(mode[0], str):
            piv[name] = list(mode); continue
        mode, dx, dy = (mode, 0, 0) if isinstance(mode, str) else mode
        a = np.array(Image.open(f'{out}/{name.split("#")[0]}.webp'))[..., 3] > 128
        ys = np.where(a.any(1))[0]; h = len(ys)
        band = ys[-max(3, h // 8):] if mode == 'bottom' else ys[:max(3, h // 8)]
        xs = np.where(a[band].any(0))[0]
        y = band[-1] if mode == 'bottom' else band[0]
        piv[name] = [int((xs[0] + xs[-1]) / 2) + dx, int(y) + dy]
    rig['pivots'] = piv
    # 'at' degerlerinde "#isim" -> o pivot noktasi (+dx,dy)
    for n in rig['nodes']:
        a = n['at']
        if a[0] == '@':  # atlas koordinati -> ebeveyn resminin yerel koordinati
            ox, oy, k = ORIGIN[n['parent_img']] if 'parent_img' in n else ORIGIN[[m for m in rig['nodes'] if m['id'] == n['parent']][0]['img']]
            n['at'] = [round((a[1] - ox) * k, 1), round((a[2] - oy) * k, 1)]
        elif isinstance(a[0], str):
            p = piv[a[0]]; n['at'] = [p[0] + (a[1] if len(a) > 1 else 0), p[1] + (a[2] if len(a) > 2 else 0)]
    rig['id'] = spec['id']
    rig['sizes'] = {k: list(v) for k, v in sizes.items()}
    rig['overlays'] = overlays
    with open(f'{out}/rig.json', 'w') as fh:
        json.dump(rig, fh, ensure_ascii=False, indent=1)
    tot = sum(os.path.getsize(f) for f in glob.glob(out + '/*'))
    print(spec['id'], len(os.listdir(out)), 'dosya', tot // 1024, 'KB')
    return out


if __name__ == '__main__':
    spec = importlib.import_module(sys.argv[1]).SPEC
    build(spec)
