"""Silah modeli kiti: kutulardan parçalı model, silah başına doku atlası, iki çıktı.

Ölçü: 1 birim = 2,5 cm. Orijin tetiğin üstünde, namlu ekseninde. Namlu -z, sağ +x, yukarı +y.
Aynı kutular hem birinci şahıs (gunmodel/*.txt) hem eşya modeli (models/item/*.json) olur.
"""
import json, math, os
import numpy as np
from PIL import Image

D = 5.0  # birim başına piksel
FACES = ('north', 'south', 'up', 'down', 'east', 'west')
rng0 = np.random.default_rng(7)
N3 = rng0.random((64, 64, 64))


def noise(x, y, z, f):
    a = np.floor(np.asarray(x) * f).astype(int) % 64
    b = np.floor(np.asarray(y) * f).astype(int) % 64
    c = np.floor(np.asarray(z) * f).astype(int) % 64
    return N3[a, b, c]


def smooth(x, y, z, f):
    """Yumuşak (üç doğrusal) gürültü."""
    x, y, z = [np.asarray(v, float) * f for v in (x, y, z)]
    x, y, z = np.broadcast_arrays(x, y, z)
    i, j, k = [np.floor(v).astype(int) for v in (x, y, z)]
    fx, fy, fz = [(lambda t: t * t * (3 - 2 * t))(v - np.floor(v)) for v in (x, y, z)]
    r = 0
    for a in (0, 1):
        for b in (0, 1):
            for c in (0, 1):
                r = r + N3[(i + a) % 64, (j + b) % 64, (k + c) % 64] * (fx if a else 1 - fx) * (fy if b else 1 - fy) * (fz if c else 1 - fz)
    return r


# ad: (taban renk, tane, geniş leke, kenar parlaklığı, aşınma)
MATS = {
    'steel': ((88, 92, 101), .07, .10, .42, .55),
    'dsteel': ((58, 61, 69), .07, .10, .42, .45),
    'poly': ((44, 45, 50), .12, .05, .28, .0),
    'rubber': ((29, 29, 33), .14, .05, .22, .0),
    'alu': ((108, 112, 120), .06, .08, .35, .40),
    'chrome': ((176, 182, 190), .04, .10, .22, .10),
    'olive': ((92, 100, 68), .08, .07, .24, .10),
    'dolive': ((66, 74, 50), .08, .07, .24, .10),
    'tan': ((168, 141, 103), .07, .06, .20, .08),
    'dtan': ((128, 105, 75), .08, .06, .20, .08),
    'brass': ((214, 170, 78), .05, .08, .25, .0),
    'copper': ((186, 112, 70), .05, .08, .25, .0),
    'wood': ((134, 78, 40), .05, .0, .18, .0),
    'rwood': ((146, 82, 44), .05, .0, .18, .0),
    'yellow': ((236, 186, 44), .04, .04, .16, .0),
    'red': ((190, 46, 40), .06, .05, .2, .0),
    'white': ((214, 214, 208), .04, .04, .1, .0),
    'dark': ((14, 14, 17), .10, .0, .0, .0),
    'glass': ((38, 66, 92), .0, .0, .0, .0),
    'rglass': ((96, 40, 52), .0, .0, .0, .0),
    'gdot': ((120, 255, 140), .0, .0, .0, .0),
    'rdot': ((255, 70, 60), .0, .0, .0, .0),
}


def shade(mat, X, Y, Z, W, H, up):
    base, grain, blot, edge, wear = MATS[mat]
    h, w = X.shape
    c = np.ones((h, w))
    c += (noise(X + 9.1, Y + 3.7, Z + 5.3, D) - .5) * 2 * grain
    if blot:
        c += (smooth(X, Y, Z, .45) - .5) * 2 * blot
    col = np.array(base, float)[None, None] * c[..., None]
    if mat in ('wood', 'rwood'):
        g = smooth(X * 2.2, Y * 3.2, Z * .28, 1.6) * .6 + smooth(X * 5, Y * 7, Z * .5, 1.6) * .4
        ring = .5 + .5 * np.sin(g * 26)
        col = np.array(base, float) * (.78 + .42 * ring[..., None]) * c[..., None]
        col[..., 2] *= .92
    if mat in ('steel', 'dsteel', 'alu', 'chrome'):
        col *= (1 + (smooth(X * 1.0, Y * 6, Z * .35, 1.4) - .5) * .14)[..., None]
    if mat in ('glass', 'rglass'):
        u = np.linspace(0, 1, w)[None]; v = np.linspace(0, 1, h)[:, None]
        col = col * (1.0 + .9 * np.clip(1 - np.abs(u + v - .7) * 5, 0, 1))[..., None]
    if edge and w >= 3 and h >= 3:
        e = np.zeros((h, w)); e[0, :] = 1; e[:, 0] = np.maximum(e[:, 0], .55); e[-1, :] = -.8; e[:, -1] = -.45
        e[0, -1] = .4
        k = 1.0
        if min(w, h) < 5:
            k = .7
        col *= (1 + e * edge * k)[..., None]
        if wear and w >= 7 and h >= 5:
            m = np.zeros((h, w), bool); m[0, :] = m[-1, :] = True; m[:, 0] = m[:, -1] = True
            hit = m & (noise(X + 2.2, Y + 8.8, Z + 1.1, D) > 1 - wear * .22)
            col[hit] = col[hit] * .62 + np.array((150, 154, 162)) * .38
    if up == 'side' and h >= 6 and edge:
        col *= np.linspace(1.07, .90, h)[:, None, None]
    return col


class Model:
    def __init__(self, name):
        self.name = name
        self.boxes = []
        self.anchor = {}

    def bx(self, part, x0, x1, y0, y1, z0, z1, mat, rot=None, paint=(), glow=False, item=True):
        self.boxes.append(dict(part=part, a=(min(x0, x1), min(y0, y1), min(z0, z1)), b=(max(x0, x1), max(y0, y1), max(z0, z1)),
                               mat=mat, rot=rot, paint=list(paint), glow=glow, item=item))
        return self

    def b(self, part, w, y0, y1, z0, z1, mat, **k):
        return self.bx(part, -w / 2, w / 2, y0, y1, z0, z1, mat, **k)

    def pair(self, part, x0, x1, y0, y1, z0, z1, mat, **k):
        self.bx(part, x0, x1, y0, y1, z0, z1, mat, **k)
        k2 = dict(k)
        if k2.get('rot') and k2['rot'][0] in 'yz':
            ax, deg, o = k2['rot']; k2['rot'] = (ax, -deg, (-o[0], o[1], o[2]))
        return self.bx(part, -x1, -x0, y0, y1, z0, z1, mat, **k2)

    def cb(self, part, w, y0, y1, z0, z1, mat, c=.18, **k):
        """Pahlı kutu: üst ve alt kenarları kırık."""
        self.b(part, w, y0 + c, y1 - c, z0, z1, mat, **k)
        return self.b(part, w - 2 * c, y0, y1, z0, z1, mat)

    def cyl(self, part, r, z0, z1, mat, y=0., x=0., item=True):
        """Sekizgen silindir (z ekseni)."""
        s = r * .4142
        self.bx(part, x - s, x + s, y - r, y + r, z0, z1, mat, item=item)
        self.bx(part, x - r, x + r, y - s, y + s, z0, z1, mat, item=item)
        for a in (45, -45):
            self.bx(part, x - s, x + s, y - r, y + r, z0, z1, mat, rot=('z', a, (x, y, 0)), item=item)
        return self

    def rail(self, part, w, y, z0, z1, mat='dsteel', h=.34, step=1.0, side=None):
        """Dişli ray. side: None üst, 'down' alt, 'r'/'l' yan (y yerine x konumu)."""
        n = int(round((z1 - z0) / step))
        st = (z1 - z0) / n
        def put(lo, hi, wd, a, b):
            if side is None: self.b(part, wd, y + lo, y + hi, a, b, mat)
            elif side == 'down': self.b(part, wd, y - hi, y - lo, a, b, mat)
            else:
                s = 1 if side == 'r' else -1
                self.bx(part, s * (y + lo), s * (y + hi), -wd / 2, wd / 2, a, b, mat)
        put(0, h * .55, w * .82, z0, z1)
        for i in range(n):
            put(h * .5, h, w, z0 + i * st, z0 + i * st + st * .56)
        return self

    def chain(self, part, w, start, ang0, seg, n, dang, depth, mat, paint=(), taper=0.):
        """Kavisli şarjör: her parça öncekinin ucuna eklenir. ang: x ekseni etrafında derece."""
        y, z = start; a = ang0
        for i in range(n):
            # parça (y..y-seg) kendi üst ortasında döner
            self.b(part, w - taper * i, y - seg - .12, y + .06, z - depth / 2, z + depth / 2, mat, rot=('x', a, (0, y, z)), paint=paint if i == 0 else ())
            t = math.radians(a)
            # aşağı vektörü (0,-1,0) x etrafında döner
            y, z = y - seg * math.cos(t), z - seg * math.sin(t)
            a += dang
        return y, z, a - dang

    # --- doku

    def bake(self):
        S = 256
        while True:
            try:
                return self._bake(S)
            except OverflowError:
                S *= 2

    def _bake(self, S):
        faces = []
        for i, q in enumerate(self.boxes):
            (x0, y0, z0), (x1, y1, z1) = q['a'], q['b']
            for f in FACES:
                if f in ('north', 'south'): W, H = x1 - x0, y1 - y0
                elif f in ('up', 'down'): W, H = x1 - x0, z1 - z0
                else: W, H = z1 - z0, y1 - y0
                w, h = max(1, int(round(W * D))), max(1, int(round(H * D)))
                w, h = min(w, 250), min(h, 250)
                u = (np.arange(w) + .5) / w; v = (np.arange(h) + .5) / h
                U, V = np.meshgrid(u, v)
                # ekran yönleri: north dıştan bakınca sol = +x; east sol = +z(güney)... köşe eşlemesi quads() ile aynı
                if f == 'north': X, Y, Z = x0 + U * W, y1 - V * H, np.full_like(U, z0)
                elif f == 'south': X, Y, Z = x1 - U * W, y1 - V * H, np.full_like(U, z1)
                elif f == 'up': X, Y, Z = x0 + U * W, np.full_like(U, y1), z1 - V * H
                elif f == 'down': X, Y, Z = x0 + U * W, np.full_like(U, y0), z0 + V * H
                elif f == 'east': X, Y, Z = np.full_like(U, x1), y1 - V * H, z0 + U * W
                else: X, Y, Z = np.full_like(U, x0), y1 - V * H, z1 - U * W
                img = shade(q['mat'], X, Y, Z, W, H, 'side' if f in ('east', 'west', 'north', 'south') else 'flat')
                for p in q['paint']:
                    where, a0, b0, a1, b1, col = p
                    if where == 'side' and f in ('east', 'west') or where == 'right' and f == 'east' or where == 'left' and f == 'west':
                        m = (Z >= a0) & (Z <= a1) & (Y >= b0) & (Y <= b1)
                    elif where == 'top' and f == 'up' or where == 'bottom' and f == 'down':
                        m = (X >= a0) & (X <= a1) & (Z >= b0) & (Z <= b1)
                    elif where == 'back' and f == 'south' or where == 'front' and f == 'north':
                        m = (X >= a0) & (X <= a1) & (Y >= b0) & (Y <= b1)
                    else:
                        continue
                    if isinstance(col, (int, float)): img[m] = img[m] * col
                    else: img[m] = np.array(col, float)
                faces.append((i, f, np.clip(img, 0, 255).astype(np.uint8)))
        order = sorted(range(len(faces)), key=lambda k: (-faces[k][2].shape[0], -faces[k][2].shape[1]))
        atlas = np.zeros((S, S, 4), np.uint8); atlas[..., 3] = 255
        seen = {}; uv = {}
        x = y = rowh = 0
        for k in order:
            i, f, im = faces[k]
            h, w = im.shape[:2]
            key = (h, w, im.tobytes())
            if key not in seen:
                if x + w + 2 > S: x, y, rowh = 0, y + rowh, 0
                if y + h + 2 > S: raise OverflowError
                pad = np.pad(im, ((1, 1), (1, 1), (0, 0)), 'edge')
                atlas[y:y + h + 2, x:x + w + 2, :3] = pad
                seen[key] = (x + 1, y + 1, x + 1 + w, y + 1 + h)
                x += w + 2; rowh = max(rowh, h + 2)
            uv[(i, f)] = tuple(t / S for t in seen[key])
        self.size = S; self.uv = uv
        return Image.fromarray(atlas)

    # --- geometri

    @staticmethod
    def corners(a, b):
        (x0, y0, z0), (x1, y1, z1) = a, b
        # her yüz: sol-alt, sol-üst, sağ-üst, sağ-alt (dokuya göre)
        return {
            'north': ([(x0, y0, z0), (x0, y1, z0), (x1, y1, z0), (x1, y0, z0)], (0, 0, -1)),
            'south': ([(x1, y0, z1), (x1, y1, z1), (x0, y1, z1), (x0, y0, z1)], (0, 0, 1)),
            'up': ([(x0, y1, z0), (x0, y1, z1), (x1, y1, z1), (x1, y1, z0)], (0, 1, 0)),
            'down': ([(x0, y0, z1), (x0, y0, z0), (x1, y0, z0), (x1, y0, z1)], (0, -1, 0)),
            'east': ([(x1, y0, z0), (x1, y1, z0), (x1, y1, z1), (x1, y0, z1)], (1, 0, 0)),
            'west': ([(x0, y0, z1), (x0, y1, z1), (x0, y1, z0), (x0, y0, z0)], (-1, 0, 0)),
        }

    @staticmethod
    def rotm(rot):
        ax, deg, o = rot
        t = math.radians(deg); c, s = math.cos(t), math.sin(t)
        R = {'x': [[1, 0, 0], [0, c, -s], [0, s, c]], 'y': [[c, 0, s], [0, 1, 0], [-s, 0, c]], 'z': [[c, -s, 0], [s, c, 0], [0, 0, 1]]}[ax]
        return np.array(R), np.array(o, float)

    def quads(self, parts=None, item=False):
        for i, q in enumerate(self.boxes):
            if parts is not None and q['part'] not in parts: continue
            if item and not q['item']: continue
            R = o = None
            if q['rot']: R, o = self.rotm(q['rot'])
            for f, (cs, n) in self.corners(q['a'], q['b']).items():
                P = np.array(cs, float); nn = np.array(n, float)
                if R is not None: P = (P - o) @ R.T + o; nn = R @ nn
                yield q, f, P, nn, self.uv[(i, f)]

    def write_txt(self, path):
        with open(path, 'w', encoding='utf-8') as fh:
            fh.write('# tools/silah/uret.py üretir, elle değiştirmeyin\n')
            for k, v in self.anchor.items():
                fh.write('a %s %s\n' % (k, ' '.join('%.4g' % t for t in v)))
            cur = None
            for q, f, P, n, uv in self.quads():
                key = q['part'] + (' glow' if q['glow'] else '')
                if key != cur: fh.write('p %s\n' % key); cur = key
                fh.write('q %s %s %s\n' % (' '.join('%.4g' % t for t in P.ravel()), ' '.join('%.3g' % t for t in n), ' '.join('%.5g' % t for t in uv)))

    def item_uv(self, i, f):
        """Oyunun eşya modelinde doku yönü bizim köşe sıramızın aynasıdır."""
        u0, v0, u1, v1 = self.uv[(i, f)]
        return (u0, v1, u1, v0) if f in ('up', 'down') else (u1, v0, u0, v1)

    def bounds(self):
        P = np.concatenate([p for q, f, p, n, uv in self.quads(item=True)])
        return P.min(0), P.max(0)

    def write_item(self, path, tex, third=.56, grip=(0, -3.6, 1.9), gui=14.2, hide=()):
        lo, hi = self.bounds(); c = (lo + hi) / 2; L = (hi - lo).max()
        k = min(1.0, 46.5 / L)
        tr = lambda p: [round(float((p[i] - c[i]) * k + 8), 4) for i in range(3)]
        els = []
        for i, q in enumerate(self.boxes):
            if not q['item'] or q['part'] in hide: continue
            e = {'from': tr(q['a']), 'to': tr(q['b'])}
            if q['rot']:
                e['rotation'] = {'origin': tr(q['rot'][2]), 'axis': q['rot'][0], 'angle': round(q['rot'][1], 3)}
            if q['glow']: e['light_emission'] = 15
            e['faces'] = {f: {'uv': [round(t * 16, 4) for t in self.item_uv(i, f)], 'texture': '#0'} for f in FACES}
            els.append(e)
        s3 = third / k
        want = np.array([0, -.21, 1.14])
        g = (np.array(grip) - c) * k * s3
        t3 = [round(float(t), 3) for t in want - g]
        sg = round(gui / (L * k), 4)
        disp = {
            'thirdperson_righthand': {'rotation': [0, 0, 0], 'translation': t3, 'scale': [round(s3, 4)] * 3},
            'thirdperson_lefthand': {'rotation': [0, 0, 0], 'translation': t3, 'scale': [round(s3, 4)] * 3},
            'firstperson_righthand': {'rotation': [0, 0, 0], 'translation': [.5, 2.3, -1.2], 'scale': [.6] * 3},
            'firstperson_lefthand': {'rotation': [0, 0, 0], 'translation': [.5, 2.3, -1.2], 'scale': [.6] * 3},
            'gui': {'rotation': [14, -64, 0], 'translation': [0, 0, 0], 'scale': [sg] * 3},
            'ground': {'translation': [0, 2.2, 0], 'scale': [round(sg * .85, 4)] * 3},
            'fixed': {'rotation': [0, 90, 0], 'scale': [round(sg * 1.1, 4)] * 3},
        }
        json.dump({'textures': {'0': tex, 'particle': tex}, 'gui_light': 'front', 'display': disp, 'elements': els},
                  open(path, 'w'), separators=(',', ':'))
        return len(els)
