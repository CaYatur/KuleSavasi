"""Şarjör, sınırsız cephane ve hedef kuklası. uret.py çağırır."""
import math
import kit
from kit import Model, MATS

MATS.update({
    'gold': ((255, 203, 74), .0, .0, .0, .0),
    'can': ((86, 98, 58), .06, .08, .30, .30),
    'dcan': ((60, 70, 41), .06, .08, .26, .20),
    'foam': ((196, 158, 110), .05, .05, .22, .0),
    'dfoam': ((150, 114, 74), .05, .05, .20, .0),
    'hot': ((206, 52, 42), .04, .04, .18, .0),
    'blue': ((70, 98, 134), .05, .05, .20, .0),
    'dblue': ((50, 72, 102), .05, .05, .20, .0),
    'glowhead': ((255, 236, 214), .0, .0, .0, .0),
    'glowline': ((255, 176, 40), .0, .0, .0, .0),
})


def fisek(m, x, y, z, boy=2.6, r=.40, yon='z'):
    """Yatan fişek: pirinç kovan, bakır uç; ucu -z yönünde."""
    s = r * .72
    m.bx('body', x - r, x + r, y - s, y + s, z - boy * .16, z + boy * .5, 'brass')
    m.bx('body', x - s, x + s, y - r, y + r, z - boy * .16, z + boy * .5, 'brass')
    m.bx('body', x - r * 1.04, x + r * 1.04, y - r * 1.04, y + r * 1.04, z + boy * .42, z + boy * .5, 'copper')
    m.bx('body', x - s, x + s, y - s, y + s, z - boy * .36, z - boy * .16, 'copper')
    m.bx('body', x - s * .55, x + s * .55, y - s * .55, y + s * .55, z - boy * .5, z - boy * .36, 'copper')


def dik(m, x, z, y, boy=2.3, r=.42):
    """Dik duran fişek, ucu yukarıda."""
    s = r * .72
    m.bx('body', x - r, x + r, y, y + boy * .62, z - s, z + s, 'brass')
    m.bx('body', x - s, x + s, y, y + boy * .62, z - r, z + r, 'brass')
    m.bx('body', x - s, x + s, y + boy * .62, y + boy * .84, z - s, z + s, 'copper')
    m.bx('body', x - s * .55, x + s * .55, y + boy * .84, y + boy, z - s * .55, z + s * .55, 'copper')


def sarjor():
    """Bütün silahların ortak şarjörü: kavisli çelik gövde, sarı mühimmat bandı, ağzında iki fişek."""
    m = Model('sarjor')
    w, seg, n = 1.75, 1.75, 5
    y, z, a = 4.0, .0, 4
    for i in range(n):
        band = i == 2
        m.b('body', w + (.12 if band else 0), y - seg - (.0 if band else .1), y + (.12 if band else .05), z - (1.72 if band else 1.65), z + (1.72 if band else 1.65), 'yellow' if band else 'dsteel', rot=('x', a, (0, y, z)))
        # Yanlardaki baskı kaburgalar
        if not band:
            for zz in (-.95, 0, .95):
                m.b('body', w + .22, y - seg + .1, y - .12, z + zz - .22, z + zz + .22, 'steel', rot=('x', a, (0, y, z)))
        else:
            # Bandın üstünde koyu fişek işareti
            m.b('body', w + .26, y - 1.12, y - .62, z - .55, z + .95, 'dark', rot=('x', a, (0, y, z)))
            m.b('body', w + .26, y - 1.02, y - .72, z - .95, z - .55, 'dark', rot=('x', a, (0, y, z)))
        t = math.radians(a)
        y, z = y - seg * math.cos(t), z - seg * math.sin(t)
        a += 5
    m.b('body', w + .42, y - .5, y + .12, z - 1.95, z + 1.9, 'poly', rot=('x', a, (0, y, z)))
    m.b('body', w + .30, y - .74, y - .5, z - 1.5, z + 1.5, 'rubber', rot=('x', a, (0, y, z)))
    # Dudaklar ve üst fişekler
    m.pair('body', .58, .92, 3.95, 4.75, -1.45, 1.55, 'steel')
    m.b('body', w + .06, 3.9, 5.0, 1.42, 1.74, 'steel')
    m.b('body', w + .06, 3.9, 4.4, -1.74, -1.42, 'steel')
    fisek(m, .20, 4.92, -.02, boy=2.76, r=.46)
    fisek(m, -.20, 4.30, -.02, boy=2.76, r=.46)
    return m


def sinirsiz():
    """Kapağı açık mühimmat kutusu: içi fişek dolu, kemer dışarı sarkar, yanında parlayan sonsuz işareti."""
    m = Model('sinirsiz')
    X, Z, H = 2.5, 4.6, 5.2
    m.bx('body', -X, X, 0, H, -Z, Z, 'can')
    for y0, y1 in ((.0, .45), (H - .5, H)):
        m.bx('body', -X - .18, X + .18, y0, y1, -Z - .18, Z + .18, 'dcan')
    for zz in (-Z + .1, Z - .8):
        m.bx('body', -X - .14, X + .14, .45, H - .5, zz, zz + .7, 'dcan')
    m.bx('body', -X + .35, X - .35, H - .3, H + .06, -Z + .35, Z - .35, 'dark')
    # Kapak arkaya açık, tutamağı üstünde
    k = ('z', 108, (-X, H, 0))
    m.bx('body', -X, X, H, H + .7, -Z, Z, 'can', rot=k)
    m.bx('body', -X - .1, X + .1, H + .1, H + .4, -Z - .14, Z + .14, 'dcan', rot=k)
    m.bx('body', -.35, .35, H + .7, H + 1.2, -1.9, -1.5, 'steel', rot=k)
    m.bx('body', -.35, .35, H + .7, H + 1.2, 1.5, 1.9, 'steel', rot=k)
    m.bx('body', -.3, .3, H + 1.0, H + 1.3, -1.9, 1.9, 'steel', rot=k)
    # Mandal
    m.bx('body', X, X + .5, H - 1.7, H - .2, -.6, .6, 'steel')
    for i in range(7):
        for j in range(3):
            dik(m, -1.45 + j * 1.45, -3.6 + i * 1.2, H - 1.0 + (.18 if (i + j) % 2 else 0), boy=2.5, r=.50)
    # Dışarı sarkan kemer
    for i in range(6):
        y = H + .45 - i * .92
        x = X + (.55 if i else .1)
        m.bx('body', x - .36, x + .36, y - .34, y + .34, 1.0, 3.2, 'brass')
        m.bx('body', x - .26, x + .26, y - .24, y + .24, .3, 1.0, 'copper')
        m.bx('body', x - .44, x + .30, y - .40, y + .40, 1.5, 2.0, 'dsteel')
        m.bx('body', x - .44, x + .30, y - .40, y + .40, 2.4, 2.9, 'dsteel')
    # Sonsuz işareti: piksel piksel, iki yan yüzde ve önde
    desen = ('.XX...XX.', 'X..X.X..X', 'X...X...X', 'X..X.X..X', '.XX...XX.')
    p = .42
    for r, satir in enumerate(desen):
        c = 0
        while c < len(satir):
            if satir[c] != 'X':
                c += 1; continue
            e = c
            while e < len(satir) and satir[e] == 'X': e += 1
            y1 = 3.85 - r * p
            a, b = (c - 4.5) * p, (e - 4.5) * p
            m.bx('sign', -X - .26, -X, y1 - p, y1, a - .2, b - .2, 'gold', glow=True)
            m.bx('sign', X, X + .26, y1 - p, y1, a - 2.1, b - 2.1, 'gold', glow=True)
            m.bx('sign', a, b, y1 - p, y1, -Z - .30, -Z, 'gold', glow=True)
            m.bx('sign', a, b, y1 - p, y1, Z, Z + .30, 'gold', glow=True)
            c = e
    return m


# --- Hedef kuklası. Birim 2,5 cm: boy 72 birim = 1,8 blok. Kafa bölgesi 1,34 bloktan, gövde 0,62 bloktan başlar.
KAFA = 1.34 / .025
GOVDE = .62 / .025


def halka(m, part, x, y, z, yon, yaricaplar, renkler, kalin=.35):
    """Piksel piksel hedef dairesi. yon -1 ön, +1 arka."""
    p = 1.0
    R = max(yaricaplar)
    n = int(R)
    for j in range(-n, n):
        i = -n
        while i < n:
            def renk(i):
                d = math.hypot(i + .5, j + .5)
                for r, c in zip(sorted(yaricaplar), renkler):
                    if d <= r: return c
                return None
            c = renk(i)
            if c is None:
                i += 1; continue
            e = i
            while e < n and renk(e) == c: e += 1
            parla = c in ('glowhead', 'glowline')
            m.bx(part, x + i * p, x + e * p, y + j * p, y + (j + 1) * p, z, z + yon * kalin, c, glow=parla)
            i = e


def kukla():
    m = Model('kukla')
    # Taban: ağır lastik ayak, çelik plaka, sarı siyah kenar
    m.b('base', 26, 0, 1.4, -13, 13, 'rubber')
    m.b('base', 22, 1.4, 2.2, -11, 11, 'dsteel')
    for i in range(6):
        m.b('base', 26.4, .3, 1.2, -12.4 + i * 4.4, -12.4 + i * 4.4 + 2.2, 'yellow')
    m.pair('base', 7.5, 9, 2.2, 3.0, 7.5, 9, 'steel')
    m.pair('base', 7.5, 9, 2.2, 3.0, -9, -7.5, 'steel')
    # Bacaklar: mavi, kol bacak bölgesi
    m.pair('limb', .7, 8.6, 2.2, GOVDE - .4, -4.2, 4.2, 'blue')
    m.pair('limb', .5, 8.8, 11.0, 14.2, -4.6, 4.6, 'dblue')
    m.pair('limb', .5, 8.8, 2.2, 5.0, -4.6, 5.4, 'dblue')
    # Bölge sınırı: gece de parlayan ince şerit
    m.b('line', 18.6, GOVDE - .4, GOVDE + .4, -4.8, 4.8, 'glowline', glow=True)
    # Gövde
    m.b('body', 18.4, GOVDE + .4, KAFA - .5, -4.6, 4.6, 'foam')
    m.b('body', 19.2, GOVDE + 1.6, GOVDE + 4.2, -5.0, 5.0, 'dfoam')
    m.b('body', 19.0, KAFA - 6.4, KAFA - 4.2, -4.9, 4.9, 'dfoam')
    # Kollar: yanlarda kısa ve bitişik, isabet kutusunun içinde kalır
    m.pair('body', 9.2, 13.6, KAFA - 15.5, KAFA - .9, -3.8, 3.8, 'foam')
    m.pair('body', 9.4, 13.9, KAFA - 15.9, KAFA - 12.6, -4.1, 4.1, 'dfoam')
    halka(m, 'body', 0, GOVDE + 14.6, -4.6, -1, (2.2, 4.4, 6.6, 8.6), ('hot', 'white', 'hot', 'white'), kalin=.7)
    halka(m, 'body', 0, GOVDE + 14.6, 4.6, 1, (2.2, 4.4, 6.6, 8.6), ('hot', 'white', 'hot', 'white'), kalin=.7)
    halka(m, 'mark', 0, GOVDE + 14.6, -5.3, -1, (1.5,), ('glowhead',), kalin=.2)
    halka(m, 'mark', 0, GOVDE + 14.6, 5.3, 1, (1.5,), ('glowhead',), kalin=.2)
    m.b('line', 19.0, KAFA - .4, KAFA + .4, -4.9, 4.9, 'glowline', glow=True)
    # Boyun ve kafa: kırmızı kask, önde ve arkada beyaz hedef
    m.b('head', 7.5, KAFA + .4, KAFA + 2.4, -3.6, 3.6, 'dfoam')
    m.b('head', 15.2, KAFA + 2.4, 70.4, -7.6, 7.6, 'hot')
    m.b('head', 13.0, 70.4, 71.8, -6.4, 6.4, 'hot')
    m.b('head', 15.9, KAFA + 5.4, KAFA + 6.6, -8.0, 8.0, 'dfoam')
    halka(m, 'head', 0, KAFA + 9.4, -7.6, -1, (2.2, 4.0, 5.6), ('white', 'hot', 'white'), kalin=.8)
    halka(m, 'head', 0, KAFA + 9.4, 7.6, 1, (2.2, 4.0, 5.6), ('white', 'hot', 'white'), kalin=.8)
    halka(m, 'mark', 0, KAFA + 9.4, -8.4, -1, (2.2,), ('glowhead',), kalin=.2)
    halka(m, 'mark', 0, KAFA + 9.4, 8.4, 1, (2.2,), ('glowhead',), kalin=.2)
    return m


ESYA_KONUM = {
    'gun_clip': {
        'firstperson_righthand': {'rotation': [8, -58, 6], 'translation': [1.2, 3.4, 1.2], 'scale': [.62] * 3},
        'thirdperson_righthand': {'rotation': [70, 0, 0], 'translation': [0, 3.2, 1.4], 'scale': [.42] * 3},
        'gui': {'rotation': [16, -58, -14], 'translation': [.4, .2, 0], 'scale': [1.42] * 3},
        'ground': {'rotation': [90, 0, 0], 'translation': [0, 2, 0], 'scale': [.5] * 3},
        'fixed': {'rotation': [0, 90, 0], 'scale': [1.4] * 3},
    },
    'infinite_ammo': {
        'firstperson_righthand': {'rotation': [8, -66, 0], 'translation': [.6, 3.0, .6], 'scale': [.54] * 3},
        'thirdperson_righthand': {'rotation': [75, 45, 0], 'translation': [0, 2.6, 1.6], 'scale': [.42] * 3},
        'gui': {'rotation': [24, -56, 0], 'translation': [.2, -.2, 0], 'scale': [1.02] * 3},
        'ground': {'translation': [0, 2.4, 0], 'scale': [.5] * 3},
        'fixed': {'rotation': [0, 90, 0], 'scale': [1.1] * 3},
    },
    'rpg_rocket': {
        'firstperson_righthand': {'rotation': [34, -28, 0], 'translation': [.6, 3.4, 0], 'scale': [.62] * 3},
        'thirdperson_righthand': {'rotation': [-20, 0, 0], 'translation': [0, 3.4, 1.2], 'scale': [.72] * 3},
        'gui': {'rotation': [60, -50, 0], 'translation': [0, 0, 0], 'scale': [1.12] * 3},
        'ground': {'translation': [0, 2, 0], 'scale': [.5] * 3},
        'fixed': {'rotation': [0, 90, 0], 'scale': [1.0] * 3},
    },
    'target_dummy': {
        'firstperson_righthand': {'rotation': [4, 158, 0], 'translation': [.8, 3.4, -.5], 'scale': [.20] * 3},
        'thirdperson_righthand': {'rotation': [75, 135, 0], 'translation': [0, 2.8, 1.8], 'scale': [.19] * 3},
        'gui': {'rotation': [16, 152, 0], 'translation': [0, .1, 0], 'scale': [.315] * 3},
        'ground': {'rotation': [0, 180, 0], 'translation': [0, 2.6, 0], 'scale': [.17] * 3},
        'fixed': {'rotation': [0, 180, 0], 'scale': [.33] * 3},
    },
}


def yaz(kok, uret=('gun_clip', 'infinite_ammo', 'target_dummy')):
    import json, os
    for ad, fn, olcek in (('gun_clip', sarjor, 1.0), ('infinite_ammo', sinirsiz, 1.0), ('target_dummy', kukla, 1.0)):
        eski = kit.D
        kit.D = 1.4 if ad == 'target_dummy' else 5.0
        m = fn(); m.bake().save(f'{kok}/textures/block/gun/{ad}_esya.png', optimize=True)
        if ad == 'target_dummy':
            m.write_txt(f'{kok}/gunmodel/kukla.txt')
        yol = f'{kok}/models/item/{ad}.json'
        n = m.write_item(yol, f'kulesavasi:block/gun/{ad}_esya')
        kit.D = eski
        konum(yol, ad)
        print(ad, len(m.boxes), 'kutu,', n, 'eşya parçası, atlas', m.size)
    konum(f'{kok}/models/item/rpg_rocket.json', 'rpg_rocket')


def konum(yol, ad):
    import json
    d = json.load(open(yol))
    for k, v in ESYA_KONUM[ad].items():
        v = dict(v)
        if v.get('scale') is None:
            v['scale'] = d['display'][k]['scale']
        d['display'][k] = v
    d['display']['firstperson_lefthand'] = d['display']['firstperson_righthand']
    d['display']['thirdperson_lefthand'] = d['display']['thirdperson_righthand']
    json.dump(d, open(yol, 'w'), separators=(',', ':'))
