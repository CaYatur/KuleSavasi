"""11 silahın ve eklentilerin tarifi. Ölçüler gerçek silahların oranlarından, çizim bize ait."""
from kit import Model


def grip(m, z=1.2, y=-1.9, h=4.3, ang=18, mat='poly', w=1.25, d=1.75, lines=True, cap='dsteel'):
    p = []
    if lines:
        for i in range(5):
            p.append(('side', z - 5, y - 1.0 - i * .55, z + 5, y - .82 - i * .55, .72))
    r = ('x', -ang, (0, y, z))
    m.b('body', w, y - h, y + .2, z, z + d, mat, rot=r, paint=p)
    m.b('body', w - .35, y - h + .3, y, z - .16, z + .1, mat, rot=r)
    m.b('body', w - .3, y - h + .5, y, z + d - .1, z + d + .18, mat, rot=r)
    m.b('body', w + .06, y - h - .16, y - h + .1, z - .05, z + d + .08, cap, rot=r)


def trigger(m, z0=-2.0, z1=1.1, y=-1.9, d=1.75, w=.55, mat='dsteel', tz=-.55, tm='steel'):
    m.b('body', w, y - d, y - d + .22, z0, z1, mat)
    m.b('body', w, y - d + .1, y, z0 - .02, z0 + .22, mat)
    m.b('trigger', .3, y - d * .52, y + .1, tz, tz + .24, tm)
    m.b('trigger', .3, y - d * .78, y - d * .46, tz - .16, tz + .1, tm)


def tube_sights(m, zr, zf, y, base, w=1.5, mat='dsteel', ear=.7):
    """Arka gez (iki kulak) ve ön arpacık. y: nişan hattı, base: oturduğu yüzey."""
    m.b('iron', w * .8, base, base + (y - base) * .45, zr - .35, zr + .35, mat)
    m.pair('iron', .2, .5, base, y + .12, zr - .14, zr + .14, mat)
    m.pair('iron', .27, .43, y - .1, y + .06, zr + .12, zr + .16, 'gdot', glow=True)
    m.b('iron', .9, base, base + .3, zf - .4, zf + .4, mat)
    m.b('iron', .16, base, y, zf - .1, zf + .1, mat)
    m.pair('iron', .34, .5, base, y + .2, zf - .16, zf + .16, mat)
    m.b('iron', .13, y - .13, y + .01, zf + .09, zf + .13, 'gdot', glow=True)


def m4():
    m = Model('rifle'); d = 'dsteel'
    # üst gövde
    m.cb('body', 1.62, -.95, 1.15, -6.6, 2.3, d, .2)
    m.b('body', 1.3, 1.1, 1.36, -6.5, 2.2, d)
    m.rail('body', 1.42, 1.3, -6.5, 2.2, d, .4, .8)
    m.bx('body', .81, .9, -.35, .62, -4.7, -1.5, 'dark')
    m.bx('body', .84, .98, -.72, -.32, -4.8, -1.4, 'steel')            # toz kapağı
    m.bx('body', .8, 1.18, -.2, .62, -1.35, -.45, d, rot=('y', 22, (.8, 0, -.9)))  # kovan saptırıcı
    m.bx('body', .8, 1.12, -.32, .38, .1, .95, 'steel')                # ileri itici
    m.bx('bolt', .74, .88, -.22, .5, -4.6, -1.7, 'chrome', paint=[('side', -3.4, -.3, -3.2, .6, .5)])
    m.b('charge', 1.9, .62, .98, 2.2, 2.62, 'steel'); m.b('charge', .7, .68, .95, .6, 2.4, 'steel')
    # alt gövde
    m.b('body', 1.46, -1.95, -.9, -6.2, 2.5, d, paint=[('side', -6.3, -1.0, 2.6, -.93, .5)])
    m.b('body', 1.6, -3.7, -.9, -5.7, -2.35, d, paint=[('left', -5.0, -2.6, -3.2, -2.45, 1.5), ('left', -4.8, -2.95, -3.6, -2.82, 1.4)])
    m.b('body', 1.72, -3.9, -3.55, -5.8, -2.25, d)
    m.b('body', 1.2, -1.95, .3, 2.2, 3.0, d)
    for z, y in ((-1.4, -1.45), (1.7, -1.45), (-6.0, -1.4)): m.b('body', 1.62, y - .14, y + .14, z - .14, z + .14, 'steel')
    m.bx('body', -.92, -.72, -1.75, -1.0, -2.1, -1.75, 'steel'); m.bx('body', .72, .92, -1.7, -1.35, -2.2, -1.75, 'steel')
    m.bx('body', -.9, -.7, -1.5, -1.25, .5, 1.25, 'steel')
    trigger(m); grip(m)
    # el kundağı: dört raylı
    m.cb('body', 1.7, -1.05, 1.05, -14.6, -6.6, d, .28, paint=[('side', z - .35, -.28, z + .35, .28, (13, 13, 16)) for z in (-13.6, -12.2, -10.8, -9.4, -8.0)])
    m.rail('body', 1.42, 1.0, -14.5, -6.7, d, .7, .8)
    m.rail('body', 1.1, .8, -14.3, -7.2, d, .34, .8, 'r'); m.rail('body', 1.1, .8, -14.3, -7.2, d, .34, .8, 'l')
    m.rail('body', 1.1, -.98, -14.3, -7.2, d, .34, .8, 'down')
    m.b('body', 1.95, -1.2, 1.2, -7.0, -6.45, 'steel')
    # namlu
    m.cyl('body', .42, -19.2, -14.5, 'steel'); m.cyl('body', .6, -17.4, -16.6, d); m.b('body', .5, -.2, 1.0, -17.3, -16.7, d)
    m.cyl('muzzle', .56, -20.9, -19.1, d); m.pair('muzzle', .5, .6, -.18, .18, -20.6, -19.6, 'dark'); m.b('muzzle', .2, .5, .6, -20.6, -19.6, 'dark')
    # dipçik
    m.cyl('body', .58, 2.9, 9.6, d, y=.05)
    m.cb('body', 1.5, -1.2, .95, 6.0, 11.6, 'poly', .25, paint=[('side', 7.0, -.35, 10.6, -.2, .55), ('side', 7.0, .15, 10.6, .3, .55)])
    m.b('body', 1.1, -3.4, -1.0, 8.9, 11.6, 'poly'); m.b('body', .9, -2.4, -1.0, 7.4, 9.2, 'poly', rot=('x', -32, (0, -1.1, 8.0)))
    m.b('body', 1.52, -3.7, 1.05, 11.5, 12.1, 'rubber', paint=[('back', -1, y, 1, y + .12, .6) for y in (-3, -2.3, -1.6, -.9, -.2)])
    # şarjör
    p = [('side', z, -9, z + .14, 0, .62) for z in (-5.2, -4.4, -3.6)]
    m.chain('mag', 1.22, (-3.3, -4.0), 4, 1.75, 3, 5, 2.75, 'steel', p)
    y, z, a = m.chain('mag', 1.3, (-8.45, -4.72), 17, .5, 1, 0, 2.95, 'poly')
    m.b('magtop', .5, -3.4, -2.95, -5.1, -3.2, 'brass')
    tube_sights(m, 1.2, -13.6, 3.0, 1.65)
    m.anchor = dict(muzzle=(0, 0, -20.9), optic=(0, 1.72, -1.6), iron=(0, 3.0, 1.2), under=(0, -1.3, -11.2), laser=(1.16, 0, -12.6),
                    eject=(1, .1, -3.0), rhand=(0, -3.9, 2.2), lhand=(0, -1.35, -10.2), mag=(0, -6.0, -4.2), charge=(0, .8, 2.4), hip=(4.1, -4.6, -8.6))
    return m


def ak():
    m = Model('ak47'); s = 'steel'; w = 'rwood'
    # gövde
    m.b('body', 1.5, -2.0, .55, -8.2, 2.6, s, paint=[('side', -6.4, -1.7, -3.2, -1.1, .8), ('side', -8.2, -.95, 2.6, -.86, .62)])
    m.cb('body', 1.42, .3, 1.35, -5.9, 2.5, 'dsteel', .3)
    for z in (-4.8, -3.6, -2.4, -1.2, 0, 1.2): m.b('body', 1.5, .5, 1.42, z, z + .28, 'dsteel')
    m.b('body', 1.6, -1.9, 1.0, -8.8, -7.4, 'dsteel')
    for z, y in ((-7.6, -1.5), (-6.9, -.5), (1.6, -1.5), (-2.6, -1.6), (.6, -.4)): m.b('body', 1.6, y - .13, y + .13, z - .13, z + .13, 'chrome')
    m.bx('body', .75, .92, -.95, -.55, -4.5, 1.2, 'dsteel'); m.bx('body', .8, 1.12, -.95, -.6, -4.8, -4.2, 'dsteel')   # emniyet kolu
    m.bx('body', .72, .8, .05, .62, -5.6, -2.6, 'dark')
    m.bx('bolt', .66, .84, .1, .6, -5.4, -2.7, 'chrome'); m.bx('bolt', .7, 1.62, .2, .5, -5.2, -4.8, 'chrome'); m.bx('bolt', 1.42, 1.72, .12, .58, -5.3, -4.7, 'chrome')
    trigger(m, -2.4, 1.1, -2.0, 1.6, tm='chrome'); grip(m, 1.2, -2.0, 4.1, 20, w, 1.3, 1.7, cap=w)
    m.b('body', .5, -3.4, -2.0, -2.9, -2.6, 'dsteel')
    # gaz borusu, el kundağı
    m.cb('body', 1.85, -1.55, .35, -14.6, -8.7, w, .3, paint=[('side', -13.6, -.8, -9.8, -.5, .55)])
    m.b('body', 2.05, -1.35, -.1, -13.4, -10.4, w)
    m.cb('body', 1.5, .45, 1.55, -14.4, -8.7, w, .25, paint=[('side', z, .85, z + .7, 1.1, (20, 12, 8)) for z in (-13.4, -12, -10.6)])
    m.b('body', 1.95, -1.65, .5, -15.1, -14.5, 'dsteel'); m.b('body', 1.6, .4, 1.6, -14.8, -14.3, 'dsteel')
    m.b('body', 1.1, .9, 1.75, -9.0, -7.7, 'dsteel')
    m.cyl('body', .42, -16.9, -14.6, s, y=1.0); m.b('body', .95, -.5, 1.5, -17.5, -16.4, 'dsteel')
    m.cyl('body', .4, -21.6, -14.6, s)
    m.b('body', .8, -.55, .75, -20.4, -19.2, 'dsteel')
    m.cyl('body', .17, -20.6, -15.0, 'chrome', y=-.72)                 # harbi
    m.cyl('muzzle', .52, -22.6, -21.3, 'dsteel'); m.b('muzzle', .9, -.52, -.1, -23.2, -22.4, 'dsteel')
    # dipçik
    r = ('x', 7, (0, -.2, 2.6))
    m.b('body', 1.3, -1.8, .2, 2.4, 6.2, w, rot=r); m.cb('body', 1.42, -2.6, .3, 6.0, 11.6, w, .28, rot=None)
    m.b('body', 1.36, -3.9, -1.8, 7.6, 11.6, w, rot=('x', -10, (0, -2.4, 7.6))); m.b('body', 1.5, -4.6, .4, 11.5, 12.0, 'dsteel')
    m.b('body', .3, -2.4, -2.0, 8.0, 9.0, 'dsteel')
    # muz şarjör
    pr = [('side', -8, -20, -7.9, 0, 1)]
    y, z, a = m.chain('mag', 1.26, (-1.8, -5.0), 6, 1.45, 5, 9, 2.75, 'dsteel')
    m.chain('mag', 1.36, (-1.9, -5.0), 6, 1.45, 5, 9, .34, 'steel'); m.chain('mag', 1.36, (-1.9, -4.2), 6, 1.4, 5, 9, .25, 'steel')
    m.chain('mag', 1.38, (y + .2, z), a, .35, 1, 0, 2.95, 'steel')
    m.b('magtop', .5, -1.9, -1.5, -5.9, -4.2, 'copper')
    # demir nişangâh AK tarzı
    m.b('iron', 1.0, 1.6, 2.0, -9.0, -5.6, 'dsteel', rot=('x', 4, (0, 1.7, -9.0))); m.pair('iron', .18, .46, 1.9, 2.72, -6.0, -5.7, 'dsteel')
    m.pair('iron', .25, .4, 2.44, 2.6, -5.72, -5.66, 'gdot', glow=True)
    m.b('body', .5, .6, 1.7, -20.2, -19.5, 'dsteel'); m.pair('iron', .3, .46, 1.6, 2.8, -20.05, -19.65, 'dsteel'); m.b('iron', .16, 1.6, 2.6, -19.95, -19.75, 'dsteel')
    m.b('iron', .13, 2.47, 2.6, -19.76, -19.7, 'gdot', glow=True)
    m.anchor = dict(muzzle=(0, 0, -23.2), optic=(0, 1.55, -1.6), iron=(0, 2.6, -5.7), under=(0, -1.6, -12.0), laser=(1.1, -.6, -13.2),
                    eject=(1, .4, -3.6), rhand=(0, -3.9, 2.2), lhand=(0, -1.7, -11.6), mag=(0, -5.0, -5.8), charge=(1.6, .35, -5.0), hip=(4.1, -4.7, -8.6))
    return m


def mp5():
    m = Model('mp5'); s = 'dsteel'
    m.cyl('body', .92, -6.6, 5.6, s, y=.35)
    m.b('body', 1.5, -.75, .4, -6.6, 5.2, s, paint=[('side', -5.6, -.2, 4.6, -.05, .6), ('side', -1.8, -.6, 4.6, -.5, .6)])
    m.bx('body', .9, .98, .05, .75, -2.9, -.7, 'dark'); m.bx('bolt', .84, .95, .12, .68, -2.8, -.9, 'chrome')
    m.b('body', 1.4, -2.4, -.7, -5.4, -2.7, s, paint=[('side', -5.0, -2.2, -4.85, -.8, .65), ('side', -3.4, -2.2, -3.25, -.8, .65)])
    # alt gövde polimer
    m.b('body', 1.5, -2.2, -.6, -2.6, 3.7, 'poly', paint=[('left', 1.0, -1.3, 1.25, -1.05, (190, 50, 40)), ('left', 1.5, -1.3, 1.75, -1.05, (210, 210, 205))])
    m.bx('body', -.95, -.7, -1.5, -.8, .6, 1.1, 'poly')
    trigger(m, -2.3, 1.1, -2.1, 1.7, w=.7, mat='poly'); grip(m, 1.1, -2.0, 4.2, 14, 'poly', 1.3, 1.8, cap='poly')
    m.b('body', .6, -3.0, -2.2, -2.75, -2.45, s)
    # el kundağı
    m.cb('body', 1.95, -1.5, .75, -12.6, -6.6, 'poly', .35, paint=[('side', -11.8, y, -7.4, y + .16, .6) for y in (-1.0, -.6, -.2, .2)])
    m.b('body', 2.1, -1.1, .3, -11.8, -7.6, 'poly')
    m.cyl('body', .42, -13.6, -6.0, s, y=1.05)                         # kurma borusu
    m.bx('charge', -1.35, -.4, .85, 1.2, -9.4, -9.05, 'steel'); m.bx('charge', -1.5, -1.2, .75, 1.3, -9.55, -8.9, 'steel')
    m.b('body', 1.0, -.75, 1.4, -14.2, -13.2, s)
    m.cyl('body', .36, -15.2, -13.4, 'steel'); m.cyl('muzzle', .48, -16.0, -15.0, s); m.pair('muzzle', .42, .56, -.1, .1, -15.7, -15.3, 'steel')
    # dipçik (geri çekilir)
    m.b('body', 1.4, -.9, 1.1, 5.4, 6.4, 'poly'); m.pair('body', .55, .8, .05, .4, 3.0, 11.4, 'steel')
    m.b('body', 1.5, -2.8, 1.0, 11.2, 11.9, 'poly'); m.b('body', 1.3, -2.5, .8, 11.8, 12.2, 'rubber')
    # kavisli şarjör
    y, z, a = m.chain('mag', 1.02, (-2.1, -4.1), 3, 1.5, 5, 6.5, 1.75, 'steel'); m.chain('mag', 1.1, (-2.2, -4.1), 3, 1.5, 5, 6.5, .22, s)
    m.chain('mag', 1.14, (y + .2, z), a, .35, 1, 0, 1.95, s); m.b('magtop', .4, -2.1, -1.8, -4.6, -3.6, 'brass')
    # halka arpacık, tambur gez
    m.cyl('iron', .5, 3.9, 4.8, s, y=1.75); m.b('iron', .8, 1.0, 1.5, 3.8, 4.9, s); m.pair('iron', .17, .42, 1.9, 2.5, 4.2, 4.5, s); m.pair('iron', .22, .36, 2.14, 2.3, 4.48, 4.54, 'gdot', glow=True)
    m.b('body', .8, 1.2, 1.6, -14.1, -13.3, s)
    for a in (0, 45, 90, 135): pass
    m.pair('iron', .56, .74, 1.7, 2.9, -13.9, -13.5, s); m.b('iron', 1.1, 2.84, 3.02, -13.9, -13.5, s); m.b('iron', 1.3, 1.5, 1.72, -13.9, -13.5, s); m.b('iron', .15, 1.6, 2.3, -13.8, -13.6, s)
    m.b('iron', .12, 2.18, 2.3, -13.61, -13.55, 'gdot', glow=True)
    m.rail('body', 1.1, 1.2, -4.6, 3.4, s, .34, .8)
    m.anchor = dict(muzzle=(0, 0, -16.0), optic=(0, 1.54, -.8), iron=(0, 2.3, 4.4), under=(0, -1.5, -10.0), laser=(1.05, -.2, -11.0),
                    eject=(1, .4, -1.8), rhand=(0, -3.9, 2.1), lhand=(0, -1.5, -9.6), mag=(0, -5.5, -4.6), charge=(-1.4, 1.0, -9.2), hip=(4.0, -4.5, -8.8))
    return m


def vector():
    m = Model('vector'); t = 'tan'; d = 'poly'
    # üst gövde: uzun düz kutu
    m.cb('body', 1.7, -.5, 1.75, -7.4, 5.2, t, .25, paint=[('side', -7.0, .95, 4.8, 1.05, .7), ('side', -3.6, .1, -.9, .8, (16, 16, 18)), ('side', 1.0, -.2, 4.6, -.08, .7)])
    m.bx('bolt', .8, .92, .14, .76, -3.5, -1.0, 'chrome')
    m.rail('body', 1.42, 1.7, -7.2, 5.0, d, .4, .8)
    m.bx('charge', -1.3, -.8, .75, 1.05, -5.4, -4.4, d)
    # imza şekli: öne eğik Super V kutusu
    m.b('body', 1.6, -3.6, -.3, -7.2, -3.4, t, paint=[('side', -6.8, -1.4, -3.8, -1.28, .68), ('side', -6.8, -2.3, -3.8, -2.18, .68)])
    m.b('body', 1.5, -5.4, -3.2, -7.0, -4.0, t, rot=('x', -14, (0, -3.4, -7.0)))
    m.b('body', 1.64, -3.2, -.4, -7.7, -7.0, d); m.b('body', 1.2, -4.6, -3.1, -7.4, -6.9, d)
    m.b('body', 1.5, -1.9, -.3, -3.6, 4.0, t); m.b('body', 1.56, -1.6, -.9, -3.0, 3.4, d)
    for z, y in ((-6.3, -.9), (-4.3, -2.9), (.2, .2), (3.6, .4)): m.b('body', 1.78, y - .16, y + .16, z - .16, z + .16, 'steel')
    m.b('body', 1.5, -3.7, -1.5, -3.9, -1.9, t); m.b('body', 1.6, -3.95, -3.55, -4.0, -1.8, d)
    # tetik korkuluğu: büyük, köşeli
    m.b('body', .8, -4.0, -3.65, -2.0, 1.0, t); m.b('trigger', .3, -2.9, -1.8, -.75, -.5, 'steel'); m.b('trigger', .3, -3.2, -2.7, -.95, -.6, 'steel')
    grip(m, 1.0, -1.8, 4.5, 14, t, 1.35, 1.9, cap=d)
    m.b('body', 1.0, -4.0, -1.6, .7, 1.3, t)
    # namlu alçakta
    m.cyl('body', .4, -9.8, -7.4, 'steel'); m.cyl('muzzle', .55, -10.8, -9.6, 'dsteel')
    m.b('body', 1.3, -.7, .7, -8.3, -7.3, d)
    # katlanır dipçik
    m.b('body', 1.5, -.4, 1.5, 5.1, 6.0, d); m.b('body', .8, .9, 1.4, 5.9, 11.6, d); m.b('body', .7, -.7, -.3, 5.8, 11.4, d, rot=('x', 19, (0, -.4, 5.8)))
    m.b('body', .8, -.6, 1.1, 5.9, 6.6, d); m.b('body', 1.35, -3.0, 1.6, 11.4, 12.1, 'rubber'); m.b('body', .9, -2.4, 1.2, 10.7, 11.5, d)
    # şarjör: öndeki kutunun arkasından düz aşağı
    m.chain('mag', 1.05, (-3.0, -2.9), -6, 1.9, 3, 0, 1.6, d, [('side', -9, -5.2 - i, 9, -5.1 - i, .7) for i in range(3)])
    m.b('mag', 1.2, -9.05, -8.6, -3.25, -1.35, 'steel', rot=None); m.b('magtop', .45, -3.1, -2.7, -3.4, -2.6, 'brass')
    tube_sights(m, 4.0, -6.4, 3.35, 2.05, mat=d)
    m.anchor = dict(muzzle=(0, 0, -10.8), optic=(0, 2.12, -1.0), iron=(0, 3.35, 4.0), under=(0, -3.6, -5.6), laser=(1.0, 1.2, -6.4),
                    eject=(1, .5, -2.4), rhand=(0, -3.9, 2.1), lhand=(0, -4.6, -6.0), mag=(0, -6.0, -2.6), charge=(-1.2, .9, -4.9), hip=(4.0, -4.9, -9.0))
    return m


def shotgun():
    m = Model('shotgun'); s = 'dsteel'; w = 'wood'
    m.cb('body', 1.62, -1.5, 1.2, -5.2, 3.6, s, .28, paint=[('right', -3.9, -.55, -.7, .55, (14, 14, 17)), ('left', -3.4, -.9, 1.8, -.82, .7)])
    m.b('body', 1.2, -1.2, .7, 3.4, 4.6, s, rot=('x', 12, (0, .7, 3.4)))
    m.bx('bolt', .74, .86, -.45, .45, -3.7, -.9, 'chrome', paint=[('side', -2.4, -.5, -2.2, .5, .5)])
    m.b('body', 1.1, -1.8, -1.4, -4.2, -.8, 'dark'); m.b('shellgate', .9, -1.7, -1.5, -4.0, -1.0, 'steel')
    m.b('body', 1.5, -2.0, -1.4, -.9, 3.0, s); trigger(m, -1.6, 1.3, -1.95, 1.65, mat=s, tm='chrome')
    m.bx('body', .7, .95, -1.65, -1.35, 1.1, 1.4, 'red')
    # namlu, tüp şarjör
    m.cyl('body', .58, -22.0, -5.0, 'steel', y=.45); m.cyl('body', .52, -18.6, -5.0, 'steel', y=-.75); m.cyl('body', .62, -19.2, -18.4, s, y=-.75)
    m.b('body', .7, -.9, .7, -18.2, -17.4, s); m.cyl('muzzle', .66, -22.3, -21.4, s, y=.45)
    m.b('body', .34, .95, 1.22, -21.6, -5.0, s)
    for z in range(-21, -5, 1): m.b('body', .36, 1.2, 1.3, z, z + .5, s)
    # oluklu pompa
    m.cyl('pump', 1.0, -15.4, -9.4, w, y=-.72)
    for i in range(7): m.cyl('pump', 1.07, -14.9 + i * .78, -14.55 + i * .78, w, y=-.72)
    m.pair('pump', .5, .62, -.95, -.55, -9.6, -4.6, 'steel')
    # kabza ve dipçik (tek parça ahşap)
    m.b('body', 1.3, -1.7, .2, 3.0, 7.6, w, rot=('x', 20, (0, -.2, 3.2))); m.b('body', 1.22, -2.6, -1.5, 3.9, 7.4, w, rot=('x', 24, (0, -.6, 3.6)), paint=[('side', 4.2, -2.4 + i * .25, 6.2, -2.3 + i * .25, .7) for i in range(4)]); m.b('body', 1.26, -4.2, -2.0, 6.2, 7.4, w, rot=('x', 14, (0, -2.6, 6.6)))
    m.cb('body', 1.5, -4.4, -1.4, 6.6, 14.4, w, .3, paint=[('side', 6.7, -4.3, 14.2, -4.2, .7)])
    m.b('body', 1.46, -5.3, -3.6, 9.6, 14.4, w, rot=('x', -8, (0, -4.2, 9.6))); m.b('body', 1.56, -5.9, -1.3, 14.3, 15.1, 'rubber', paint=[('back', -1, y, 1, y + .14, .6) for y in (-5, -4, -3, -2)])
    # yan fişeklik
    for i in range(4):
        m.bx('body', -1.35, -.8, .5, .95, -3.6 + i * 1.05, -2.8 + i * 1.05, 'brass'); m.bx('body', -1.35, -.8, -1.1, .5, -3.6 + i * 1.05, -2.8 + i * 1.05, 'red')
    m.b('shell', .74, -.37, .37, -.9, .5, 'red'); m.b('shell', .8, -.4, .4, .5, .95, 'brass')
    m.b('iron', .8, 1.1, 1.5, 1.6, 2.4, s); m.pair('iron', .18, .44, 1.4, 2.2, 1.9, 2.2, s); m.pair('iron', .24, .38, 1.9, 2.06, 2.18, 2.24, 'gdot', glow=True)
    m.b('iron', .5, 1.0, 1.3, -21.6, -20.8, s); m.b('iron', .16, 1.2, 2.05, -21.3, -21.0, s); m.b('iron', .2, 1.86, 2.06, -21.04, -20.94, 'rdot', glow=True)
    m.anchor = dict(muzzle=(0, .45, -22.3), optic=(0, 1.2, -.4), iron=(0, 2.05, 2.0), under=(0, -1.35, -17.6), laser=(1.0, .4, -6.6),
                    eject=(1, 0, -2.4), rhand=(0, -3.0, 4.2), lhand=(0, -1.7, -12.4), mag=(0, -2.2, -2.6), charge=(.9, 0, -3.0), hip=(4.0, -4.4, -8.4))
    return m


def mk14():
    m = Model('mk14'); s = 'dsteel'; t = 'alu'
    m.cb('body', 1.6, -.6, 1.1, -7.0, 3.6, s, .25)                      # M14 mekanizması
    m.bx('bolt', .4, 1.0, .5, 1.25, -5.0, -.6, 'steel'); m.bx('bolt', .9, 1.7, .55, .95, -5.0, -4.4, 'steel')
    m.b('body', 1.1, .95, 1.3, -6.8, -4.8, s); m.rail('body', 1.42, 1.85, -11.4, 1.0, s, .4, .8); m.pair('body', .45, .7, .9, 1.95, -.6, .8, s); m.b('body', 1.3, .7, 1.9, -8.2, -7.2, s)
    # EBR iskelet şasi
    m.cb('body', 1.9, -1.9, .1, -8.6, 3.4, t, .25, paint=[('side', -7.6, -1.4, -6.4, -.5, (18, 18, 21)), ('side', -8.4, .0, 3.3, .08, .6), ('side', 1.2, -1.3, 2.8, -.6, .75)])
    m.b('body', 1.6, -3.4, -1.7, -6.0, -2.3, t); m.b('body', 1.7, -3.6, -3.3, -6.1, -2.2, s)
    trigger(m, -2.2, 1.0, -1.9, 1.7, mat=t); grip(m, 1.2, -1.8, 4.3, 18, 'poly', 1.25, 1.8)
    m.cb('body', 1.95, -1.5, .7, -16.0, -8.5, t, .3, paint=[('side', z, -.75, z + 1.0, .05, (16, 16, 19)) for z in (-15.2, -13.6, -12.0, -10.4)])
    m.rail('body', 1.1, .92, -15.6, -9.2, s, .32, .8, 'r'); m.rail('body', 1.1, .92, -15.6, -9.2, s, .32, .8, 'l'); m.rail('body', 1.1, -1.42, -15.6, -9.2, s, .34, .8, 'down')
    m.cyl('body', .42, -21.4, -15.8, 'steel'); m.cyl('body', .34, -18.6, -15.8, 'steel', y=-.85); m.b('body', .8, -1.3, .5, -19.2, -18.2, s)
    m.b('body', .5, .3, 1.3, -20.8, -20.2, s)
    m.cyl('muzzle', .56, -23.8, -21.2, s)
    for z in (-23.3, -22.7, -22.1): m.pair('muzzle', .48, .6, -.2, .2, z, z + .35, 'dark')
    # iskelet dipçik
    m.b('body', 1.4, -1.5, .7, 3.3, 4.4, t); m.cyl('body', .5, 4.2, 9.2, s, y=.1); m.b('body', 1.3, .4, 1.5, 6.0, 10.4, 'poly', paint=[('side', 6.4, .8, 10.0, .92, .7)])
    m.b('body', .9, -1.4, -.8, 4.0, 10.4, t, rot=('x', 17, (0, -1.1, 4.2))); m.b('body', 1.1, -3.4, .8, 9.6, 10.8, t); m.b('body', 1.5, -4.2, 1.2, 10.8, 11.6, 'rubber')
    m.chain('mag', 1.3, (-3.0, -4.1), 5, 1.5, 3, 3, 3.2, 'steel', [('side', z, -9, z + .16, 0, .65) for z in (-5.2, -4.2, -3.2)])
    m.b('mag', 1.42, -7.95, -7.5, -6.35, -2.85, s, rot=('x', 11, (0, -7.6, -4.6))); m.b('magtop', .5, -3.1, -2.7, -5.2, -3.4, 'copper')
    tube_sights(m, .4, -20.5, 3.4, 2.2)
    m.anchor = dict(muzzle=(0, 0, -23.8), optic=(0, 2.27, -2.2), iron=(0, 3.4, .4), under=(0, -1.8, -13.0), laser=(1.25, -.4, -14.4),
                    eject=(1, 1.0, -2.6), rhand=(0, -3.9, 2.2), lhand=(0, -1.8, -12.2), mag=(0, -5.6, -4.4), charge=(1.5, .75, -4.7), hip=(4.2, -4.9, -8.6))
    return m


def awp():
    m = Model('sniper'); o = 'olive'; s = 'dsteel'
    # delik kabzalı gövde (thumbhole)
    m.cb('body', 1.9, -2.3, -.1, -14.6, 3.2, o, .3, paint=[('side', -13.6, -1.35, -8.8, -1.2, .7), ('side', -7.6, -2.3, -7.45, -.1, .6), ('side', .2, -1.6, 2.6, -1.5, .7)])
    m.b('body', 1.95, -2.6, -.9, -5.6, -2.0, o)
    m.cyl('body', .84, -7.6, 4.2, s, y=.35); m.b('body', 1.2, .9, 1.25, -7.4, 3.8, s); m.rail('body', 1.42, 1.2, -7.2, 3.4, s, .4, .8)
    m.bx('body', .76, .9, .0, .75, -4.6, -1.0, 'dark')
    m.cyl('bolt', .46, -4.4, 5.0, 'chrome', y=.35); m.cyl('bolt', .62, 3.9, 5.4, s, y=.35)
    m.bx('bolt', .3, 2.0, -.05, .3, 3.0, 3.4, 'chrome', rot=('z', -28, (.3, .1, 3.2))); m.cyl('bolt', .42, 2.8, 3.6, 'poly', y=-.95, x=1.95)
    trigger(m, -1.9, 1.0, -2.25, 1.6, tm='chrome')
    # kabza + başparmak deliği + dipçik
    m.b('body', 1.5, -6.2, -1.8, 1.2, 3.1, o, rot=('x', -14, (0, -2.0, 1.4)), paint=[('side', 0, -5.6 + i * .5, 6, -5.45 + i * .5, .72) for i in range(6)])
    m.b('body', 1.7, -1.6, .1, 3.0, 13.0, o, paint=[('side', 6.0, -.8, 12, -.7, .75)]); m.b('body', 1.6, .0, .95, 6.4, 11.8, 'dolive')
    m.b('body', 1.66, -5.0, -1.4, 7.4, 13.0, o); m.b('body', 1.5, -6.2, -4.6, 2.8, 8.2, o, rot=('x', -9, (0, -5.0, 8.2)))
    m.b('body', 1.5, -3.6, -1.4, 6.6, 7.6, o, rot=('x', 20, (0, -1.4, 7.4))); m.b('body', 1.74, -5.3, .3, 12.9, 13.8, 'rubber', paint=[('back', -1, y, 1, y + .14, .6) for y in (-4.6, -3.6, -2.6, -1.6, -.6)])
    # ağır oluklu namlu
    m.cyl('body', .66, -10.4, -7.4, s, y=.35); m.cyl('body', .52, -26.4, -10.2, 'steel', y=.35)
    m.pair('body', .46, .55, .27, .43, -24.5, -11.4, 'dark'); m.b('body', .16, .82, .89, -24.5, -11.4, 'dark')
    m.b('muzzle', 1.3, -.25, .95, -28.8, -26.2, s, paint=[('side', z, -.05, z + .45, .75, (12, 12, 15)) for z in (-28.3, -27.6, -26.9)]); m.b('muzzle', 1.42, -.1, .8, -28.9, -28.6, s)
    # katlı ayak
    m.b('body', 1.5, -2.7, -2.2, -14.4, -13.4, s); m.pair('body', .3, .62, -3.0, -2.6, -14.0, -7.8, 'steel'); m.pair('body', .24, .68, -3.1, -2.5, -8.3, -7.6, 'rubber')
    m.b('mag', 1.4, -4.3, -2.2, -5.3, -2.3, s, paint=[('side', -5.0, -3.7, -2.6, -3.55, .7)]); m.b('mag', 1.5, -4.5, -4.2, -5.4, -2.2, 'steel'); m.b('magtop', .5, -2.2, -1.8, -4.9, -2.7, 'brass')
    tube_sights(m, 2.8, -25.6, 2.95, 1.55)
    m.b('iron', .5, .8, 1.7, -25.9, -25.3, s)
    m.anchor = dict(muzzle=(0, .35, -28.9), optic=(0, 1.62, -1.6), iron=(0, 2.95, 2.8), under=(0, -2.3, -11.4), laser=(1.1, -.8, -13.0),
                    eject=(1, .4, -2.8), rhand=(0, -4.0, 2.4), lhand=(0, -2.4, -9.8), mag=(0, -3.4, -3.8), charge=(2.0, -.9, 3.2), hip=(4.3, -4.7, -8.4))
    return m


def m249():
    m = Model('m249'); s = 'dsteel'; o = 'olive'
    m.b('body', 2.1, -1.8, .7, -8.6, 4.4, s, paint=[('side', -8.6, -.55, 4.4, -.45, .6), ('side', -7.6, -1.5, -6.0, -.9, .75)])
    m.cb('cover', 2.2, .6, 1.7, -7.6, 3.4, s, .3); m.rail('cover', 1.42, 1.65, -5.6, 2.4, s, .4, .8)
    m.b('body', 1.8, .4, 1.4, 3.3, 4.6, s); m.bx('bolt', 1.0, 1.7, -.5, -.1, -3.4, -2.6, 'steel'); m.bx('body', 1.02, 1.12, -.7, .1, -7.0, -1.0, 'dark')
    for z in (-7.8, -4.4, .8, 3.4): m.b('body', 2.2, -1.5, -1.2, z - .15, z + .15, 'steel')
    trigger(m, -1.8, 1.1, -1.8, 1.7, mat=s); grip(m, 1.2, -1.8, 4.3, 16, 'poly', 1.3, 1.85)
    # el kundağı, namlu, gaz borusu
    m.cb('body', 2.0, -2.0, .3, -15.6, -8.5, 'poly', .35, paint=[('side', z, -1.5, z + .2, -.1, .55) for z in (-14.8, -13.8, -12.8, -11.8, -10.8, -9.8)])
    m.b('body', 1.5, .2, 1.1, -15.0, -8.5, s, paint=[('side', z, .5, z + .7, .85, (12, 12, 14)) for z in (-14.2, -12.8, -11.4, -10.0)])
    m.cyl('body', .54, -23.4, -8.4, 'steel', y=.35); m.cyl('body', .42, -19.0, -15.4, 'steel', y=-.9); m.b('body', .9, -1.4, .9, -19.6, -18.4, s)
    m.cyl('muzzle', .62, -25.6, -23.2, s, y=.35)
    for z in (-25.2, -24.6, -24.0): m.pair('muzzle', .54, .66, .15, .55, z, z + .35, 'dark')
    m.b('body', .34, 1.4, 3.0, -9.0, -8.3, 'poly', rot=('x', 0, (0, 1.4, -8.6))); m.b('body', .7, 2.7, 3.3, -9.2, -5.4, 'poly')      # taşıma kolu
    # ayak
    m.b('body', 1.4, -1.8, -1.1, -18.2, -17.0, s); m.pair('body', .5, .86, -2.5, -2.1, -17.4, -10.0, 'steel', rot=('y', 3, (.6, 0, -17))); m.pair('body', .4, 1.0, -2.7, -1.9, -10.2, -9.4, 'rubber')
    # dipçik
    m.cb('body', 1.6, -1.5, 1.0, 4.4, 11.6, 'poly', .3); m.b('body', 1.5, -3.9, -1.2, 8.2, 11.6, 'poly'); m.b('body', 1.3, -2.6, -1.2, 5.6, 8.6, 'poly', rot=('x', -14, (0, -1.3, 5.6)))
    m.b('body', 1.76, -4.2, 1.2, 11.5, 12.4, 'rubber')
    # kutu şarjör + şerit
    m.b('mag', 3.6, -7.2, -2.3, -6.6, -2.2, o, paint=[('side', -6.2, -6.8, -2.6, -6.6, .7), ('side', -6.2, -2.9, -2.6, -2.7, .7), ('back', -1.5, -6.6, 1.5, -6.4, .7), ('left', -5.4, -5.4, -3.4, -4.4, (226, 196, 70))])
    m.b('mag', 3.75, -2.7, -2.2, -6.7, -2.1, 'dolive'); m.b('mag', 2.0, -2.3, -1.7, -5.8, -3.0, s)
    for i in range(6):
        y = -1.9 + i * .52; x = -1.45 - .22 * (1 - abs(i - 2.5) / 2.5)
        m.cyl('belt', .2, -5.6, -3.6, 'brass', y=y, x=x); m.cyl('belt', .13, -6.2, -5.6, 'copper', y=y, x=x)
        m.bx('belt', x - .26, x + .26, y - .1, y + .1, -4.6, -4.2, 'steel')
    for i in range(3):
        m.cyl('belt', .2, -5.6, -3.6, 'brass', y=1.0 - .02 * i, x=-1.3 + i * .48)
    tube_sights(m, 2.0, -18.9, 3.35, 2.0); m.b('iron', .5, .8, 2.2, -19.2, -18.6, s)
    m.anchor = dict(muzzle=(0, .35, -25.6), optic=(0, 2.07, -1.8), iron=(0, 3.35, 2.0), under=(0, -2.0, -12.8), laser=(1.2, -.4, -13.8),
                    eject=(1.2, -.2, -3.0), rhand=(0, -3.9, 2.2), lhand=(0, -2.2, -11.8), mag=(0, -4.8, -4.4), charge=(1.6, -.3, -3.0), hip=(4.6, -5.2, -8.4))
    return m


def pistol():
    m = Model('pistol'); p = 'poly'; s = 'dsteel'
    ser = [('side', z, -.1, z + .14, 1.2, .5) for z in (1.35, 1.65, 1.95, 2.25)] + [('side', z, -.1, z + .14, 1.2, .55) for z in (-4.2, -3.9, -3.6)]
    m.cb('slide', 1.12, -.35, 1.05, -4.75, 2.85, s, .16, paint=ser)
    m.bx('slide', .5, .6, .2, 1.0, -1.7, .1, 'dark'); m.bx('body', .3, .54, .25, .92, -1.65, .05, 'chrome')
    m.b('slide', .5, .25, .85, -4.85, -4.7, 'dark'); m.cyl('body', .28, -5.0, -1.0, 'steel', y=.55)
    m.b('body', 1.04, -1.15, -.3, -4.5, 2.6, p, paint=[('side', -4.4, -.95, -2.4, -.8, .6)])
    m.rail('body', .8, -1.1, -4.4, -2.4, p, .26, .7, 'down')
    trigger(m, -2.05, 1.0, -1.1, 1.75, w=.5, mat=p, tz=-.5, tm='steel')
    r = ('x', -20, (0, -1.1, .9)); tx = [('side', -9, -1.8 - i * .42, 9, -1.65 - i * .42, .68) for i in range(7)]
    m.b('body', 1.1, -5.0, -.9, .75, 2.6, p, rot=r, paint=tx); m.b('body', .85, -4.8, -1.1, .6, .8, p, rot=r); m.b('body', .8, -4.6, -.9, 2.55, 2.75, p, rot=r)
    m.b('body', .9, -.9, -.35, 2.4, 3.25, p, rot=('x', 18, (0, -.6, 2.4)))
    m.b('body', 1.2, -.75, -.5, -.9, -.4, 'steel'); m.b('body', 1.16, -.62, -.42, .2, 1.1, 'steel')
    m.b('mag', .84, -5.2, -1.4, .95, 2.4, 'steel', rot=r); m.b('mag', 1.14, -5.35, -4.98, .7, 2.75, p, rot=r); m.b('magtop', .36, -1.45, -1.15, .9, 1.8, 'brass', rot=r)
    m.b('iron2', .9, 1.0, 1.28, 2.1, 2.6, s); m.pair('iron2', .14, .42, 1.2, 1.56, 2.15, 2.55, s); m.pair('iron2', .2, .36, 1.32, 1.48, 2.53, 2.58, 'gdot', glow=True)
    m.b('iron2', .22, 1.0, 1.52, -4.4, -4.05, s); m.b('iron2', .15, 1.36, 1.51, -4.07, -4.0, 'gdot', glow=True)
    m.anchor = dict(muzzle=(0, .55, -5.0), optic=(0, 1.02, 1.2), iron=(0, 1.5, 2.35), under=(0, -1.4, -3.4), laser=(.55, -.9, -3.4),
                    eject=(.6, .6, -.8), rhand=(0, -3.1, 2.0), lhand=(-.5, -3.3, 1.2), mag=(0, -3.4, 2.2), charge=(0, .5, 2.2), hip=(3.6, -4.2, -11.5))
    return m


def deagle():
    m = Model('deagle'); c = 'chrome'; p = 'poly'
    # üçgen kesitli ağır namlu
    m.b('body', 1.5, -.5, .75, -7.4, -.6, c, paint=[('side', -7.2, -.1, -1.0, .0, .7)]); m.b('body', 1.14, .7, 1.25, -7.4, -.6, c); m.b('body', .74, 1.2, 1.55, -7.2, -.8, c)
    m.rail('body', .72, 1.5, -6.6, -1.2, c, .22, .8); m.b('body', .74, .0, .74, -7.5, -7.35, 'dark'); m.cyl('body', .46, -7.62, -7.2, c, y=.4)
    ser = [('side', z, -.3, z + .16, 1.1, .5) for z in (1.6, 1.95, 2.3, 2.65)]
    m.b('slide', 1.5, -.5, .9, -.6, 3.4, c, paint=ser); m.b('slide', 1.12, .85, 1.35, -.6, 3.4, c); m.bx('slide', .7, .78, .1, .95, -.5, 1.0, 'dark'); m.bx('body', .4, .72, .15, .85, -.45, .95, 'steel')
    m.pair('slide', .7, .86, -.2, .35, 2.7, 3.2, 'steel')
    m.b('body', 1.36, -1.5, -.45, -6.8, 3.1, c, paint=[('side', -6.6, -1.2, -2.6, -1.08, .7), ('left', -5.6, -.95, -3.2, -.75, .62)])
    m.b('body', 1.1, -1.75, -1.4, -6.6, -2.2, c)
    trigger(m, -2.3, 1.1, -1.45, 1.8, w=.6, mat=c, tz=-.55, tm='steel')
    r = ('x', -14, (0, -1.4, 1.0)); tx = [('side', -9, -2.2 - i * .4, 9, -2.05 - i * .4, .6) for i in range(8)]
    m.b('body', 1.2, -5.8, -1.2, .8, 3.0, c, rot=r); m.b('body', 1.42, -5.5, -1.7, .95, 2.85, p, rot=r, paint=tx); m.b('body', 1.46, -3.7, -3.4, 1.75, 2.05, 'steel', rot=r)
    m.b('body', .9, -1.2, -.6, 2.9, 3.9, c, rot=('x', 14, (0, -.9, 2.9)))
    m.b('hammer', .5, -.2, .9, 3.3, 3.75, 'steel', rot=('x', -20, (0, -.2, 3.4))); m.b('hammer', .56, .75, 1.05, 3.5, 4.1, 'steel', rot=('x', -20, (0, -.2, 3.4)))
    m.b('mag', .9, -6.0, -1.8, 1.1, 2.7, 'steel', rot=r); m.b('mag', 1.24, -6.15, -5.78, .75, 3.1, p, rot=r); m.b('magtop', .5, -1.8, -1.45, 1.1, 2.1, 'copper', rot=r)
    m.b('iron2', 1.0, 1.3, 1.58, 2.6, 3.1, 'steel'); m.pair('iron2', .15, .45, 1.5, 1.92, 2.65, 3.05, 'steel'); m.pair('iron2', .21, .39, 1.66, 1.84, 3.03, 3.08, 'gdot', glow=True)
    m.b('iron2', .24, 1.6, 1.9, -6.9, -6.4, 'steel'); m.b('iron2', .16, 1.72, 1.88, -6.42, -6.35, 'gdot', glow=True)
    m.anchor = dict(muzzle=(0, .4, -7.6), optic=(0, 1.72, -2.0), iron=(0, 1.87, 2.85), under=(0, -1.8, -4.6), laser=(.7, -1.0, -4.6),
                    eject=(.8, .7, .2), rhand=(0, -3.6, 2.2), lhand=(-.6, -3.8, 1.3), mag=(0, -4.0, 2.2), charge=(0, .5, 2.8), hip=(3.8, -4.5, -11.5))
    return m


def rpg():
    m = Model('rpg7'); s = 'steel'; w = 'rwood'
    m.cyl('body', .86, -10.6, 13.5, s, y=.6)
    m.cyl('body', 1.08, -1.4, 8.0, w, y=.6)
    for z in (-1.5, 2.8, 7.7): m.cyl('body', 1.14, z, z + .4, 'dsteel', y=.6)
    m.cyl('body', 1.02, -10.9, -10.0, 'dsteel', y=.6); m.cyl('body', .98, -5.6, -4.9, 'dsteel', y=.6)
    # arka huni
    for i, r in enumerate((.98, 1.14, 1.32, 1.52)): m.cyl('body', r, 13.4 + i * .8, 14.3 + i * .8, 'dsteel', y=.6)
    m.cyl('body', 1.2, 16.7, 16.75, 'dark', y=.6)
    # tetik grubu ve iki kabza
    m.b('body', .9, -1.5, -.2, -2.6, 2.8, 'dsteel'); trigger(m, -2.1, .9, -1.4, 1.6, tm='chrome'); m.b('hammer', .4, -1.1, -.2, 2.7, 3.2, s, rot=('x', -20, (0, -1, 2.8)))
    grip(m, .9, -1.4, 3.7, 14, w, 1.2, 1.5, lines=False, cap=w)
    grip(m, 5.2, -.3, 3.9, 6, w, 1.15, 1.5, lines=False, cap=w); m.b('body', .8, -.7, -.2, 4.8, 7.2, 'dsteel')
    # nişangâhlar
    m.b('iron2', .5, 1.4, 2.2, -.9, -.5, 'dsteel'); m.pair('iron2', .18, .45, 2.1, 3.0, -.85, -.6, 'dsteel'); m.pair('iron2', .24, .39, 2.72, 2.88, -.6, -.55, 'gdot', glow=True)
    m.b('iron2', .4, 1.5, 2.3, -9.4, -9.0, 'dsteel'); m.b('iron2', .16, 2.2, 2.88, -9.3, -9.1, 'dsteel'); m.b('iron2', .14, 2.74, 2.88, -9.11, -9.05, 'gdot', glow=True)
    m.bx('body', -1.5, -.8, .8, 1.6, -3.4, -1.4, 'dsteel'); m.bx('body', -1.9, -1.4, 1.0, 2.6, -3.0, -1.8, 'dsteel'); m.bx('body', -1.86, -1.44, 1.9, 2.4, -1.82, -1.76, 'glass')
    m.pair('body', .84, 1.0, .4, .8, 9.0, 9.6, s)
    # PG-7V: sap, arka koni, gövde, ön koni, burun
    m.cyl('rocket', .5, -13.0, -9.0, 'dolive', y=.6)
    prof = [(-13.6, -13.0, .7), (-14.4, -13.6, 1.0), (-15.2, -14.4, 1.3), (-17.4, -15.2, 1.55), (-18.4, -17.4, 1.42), (-19.4, -18.4, 1.2), (-20.4, -19.4, .96), (-21.4, -20.4, .72), (-22.2, -21.4, .5)]
    for a, b, r in prof: m.cyl('rocket', r, a, b, 'olive', y=.6)
    m.cyl('rocket', 1.58, -15.6, -15.3, 'dolive', y=.6); m.cyl('rocket', 1.58, -17.4, -17.2, (lambda: 'brass')(), y=.6); m.cyl('rocket', .3, -23.0, -22.2, 'steel', y=.6)
    m.anchor = dict(muzzle=(0, .6, -10.9), optic=(0, 1.5, -2.0), iron=(0, 2.87, -.7), under=(0, -.4, -6.4), laser=(1.1, .6, -6.0),
                    eject=(1, 0, 0), rhand=(0, -3.2, 1.7), lhand=(0, -2.4, 5.9), mag=(0, .6, -14.0), charge=(0, 0, 0), hip=(4.4, -3.6, -8.2))
    return m


def attachments():
    """Eklentiler: orijin takıldığı nokta. Optiklerde y=0 ray üstü."""
    m = Model('eklenti'); s = 'dsteel'
    # kırmızı nokta (kapalı tüp), göz hattı y=1.45
    m.b('red_dot', 1.5, 0, .35, -1.1, 1.1, s); m.b('red_dot', .8, .3, .75, -.8, .8, s)
    for a in ((-.95, -.72, .72, 2.18), (.72, .95, .72, 2.18)): m.bx('red_dot', a[0], a[1], a[2], a[3], -1.2, 1.2, s)
    m.b('red_dot', 1.9, 2.1, 2.34, -1.2, 1.2, s); m.b('red_dot', 1.9, .56, .8, -1.2, 1.2, s)
    m.pair('red_dot', .9, 1.2, 1.2, 1.7, -.3, .3, 'steel'); m.b('red_dot', .4, 2.3, 2.55, -.3, .3, 'steel')
    for sx in (-1, 1):
        for yy in (.86, 2.04): m.bx('red_dot', sx * .62, sx * .76, yy - .1, yy + .1, -1.18, 1.18, s)
    # holografik, göz hattı y=1.6
    m.b('holo', 1.7, 0, .7, -1.9, 1.9, s, paint=[('side', -1.5, .3, 1.5, .4, .6), ('left', .6, .1, 1.4, .3, (200, 90, 40))]); m.b('holo', 1.5, .6, .8, -1.7, .4, s)
    m.pair('holo', .8, 1.02, .6, 2.6, -1.5, .5, s); m.b('holo', 2.04, 2.5, 2.74, -1.5, .5, s); m.pair('holo', .66, .82, 2.3, 2.52, -1.45, .45, s)
    m.pair('holo', .85, .98, .2, .5, 1.0, 1.7, 'steel')
    # ACOG 2x, göz hattı y=1.55
    m.b('acog_2x', 1.2, 0, .55, -1.5, 1.3, s)
    for y0, y1, x0, x1 in ((.75, .98, -.8, .8), (2.12, 2.35, -.8, .8)): m.bx('acog_2x', x0, x1, y0, y1, -2.2, 1.9, s)
    m.pair('acog_2x', .57, .8, .9, 2.2, -2.2, 1.9, s); m.b('acog_2x', 1.0, .5, .8, -1.4, 1.2, s)
    m.pair('acog_2x', .55, .98, .6, .85, -3.1, -2.1, s); m.b('acog_2x', 1.96, .58, .82, -3.1, -2.1, s); m.b('acog_2x', 1.96, 2.3, 2.54, -3.1, -2.1, s); m.pair('acog_2x', .74, .98, .7, 2.4, -3.1, -2.1, s)
    m.b('acog_2x', .16, 2.34, 2.5, -2.0, .6, 'rdot', glow=True); m.bx('acog_2x', .78, 1.12, 1.3, 1.8, -.3, .3, 'steel')
    # dürbünler, göz hattı y=1.75
    for name, L, R in (('scope_4x', 3.6, .82), ('scope_8x', 4.8, .98)):
        for z in (-1.6, 1.3): m.b(name, 1.3, 0, .9, z, z + .7, s); m.cyl(name, .76, z, z + .7, 'steel', y=1.75)
        m.cyl(name, .58, -L + 1.2, L - 1.2, s, y=1.75)
        m.cyl(name, R - .14, -L, -L + 1.0, s, y=1.75); m.cyl(name, R, -L - 1.4, -L, s, y=1.75); m.cyl(name, R - .14, -L - 1.42, -L - 1.38, 'glass', y=1.75)
        m.cyl(name, .74, L - 1.3, L, s, y=1.75); m.cyl(name, .6, L - .02, L + .02, 'glass', y=1.75)
        m.b(name, .8, 2.2, 2.85, -.4, .4, 'steel'); m.bx(name, .5, 1.15, 1.35, 2.15, -.4, .4, 'steel'); m.bx(name, .78, .84, 1.6, 1.8, L - 1.2, L - .6, 'steel')
    # namlu uçları (z=0 namlu ucu, öne doğru)
    m.cyl('suppressor', .82, -7.2, .3, s); m.cyl('suppressor', .88, -7.0, -6.6, 'steel'); m.cyl('suppressor', .88, -.6, -.2, 'steel'); m.cyl('suppressor', .3, -7.26, -7.1, 'dark')
    for z in (-5.4, -4.0, -2.6): m.cyl('suppressor', .85, z, z + .16, 'poly')
    m.b('compensator', 1.34, -.62, .62, -2.4, .2, s, paint=[('side', z, -.4, z + .4, .4, (12, 12, 14)) for z in (-2.0, -1.2)] + [('top', -.4, z, .4, z + .35, (12, 12, 14)) for z in (-2.0, -1.2)]); m.b('compensator', .5, -.25, .25, -2.46, -2.3, 'dark')
    # dikey tutamak, lazer
    m.b('vertical_grip', 1.0, -.4, .05, -.9, .9, s); m.b('vertical_grip', 1.0, -3.6, -.3, -.6, .6, 'poly', paint=[('side', -1, -3.2 + i * .5, 1, -3.05 + i * .5, .65) for i in range(6)]); m.b('vertical_grip', 1.1, -3.85, -3.5, -.68, .68, 'poly')
    m.bx('laser_sight', 0, .85, -.5, .45, -1.5, 1.4, 'poly'); m.bx('laser_sight', .2, .6, -.2, .2, -1.6, -1.45, 'rglass'); m.bx('laser_sight', .3, .55, .44, .56, .2, .8, 'steel')
    return m


GUNS = dict(pistol=pistol, deagle=deagle, mp5=mp5, vector=vector, rifle=m4, ak47=ak, shotgun=shotgun, mk14=mk14, sniper=awp, m249=m249, rpg7=rpg)
OPTIC = dict(pistol=None, deagle=None, mp5='red_dot', vector='holo', rifle='holo', ak47=None, shotgun=None, mk14='acog_2x', sniper='scope_8x', m249='holo', rpg7=None)
