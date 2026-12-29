#!/usr/bin/env python3
"""Silah seslerini sıfırdan üretir (numpy + ffmpeg). Hiçbir kayıt veya başka oyunun sesi kullanılmaz.

Çalıştırma: python3 tools/silah/ses.py
Her atış katman katman kurulur: basınç darbesi, patlama gürültüsü, göğüs gümbürtüsü, mekanizma ve ilk yansımalar.
Aynı ses arka arkaya çalmasın diye her birinin birkaç çeşidi vardır. sounds.json da buradan yazılır.
"""
import json
import os
import subprocess
from concurrent.futures import ThreadPoolExecutor

import numpy as np

SR = 44100
KOK = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..', 'src', 'main', 'resources', 'assets', 'kulesavasi')
SES = os.path.join(KOK, 'sounds')
TEPE = .80  # sıkıştırma tepeyi biraz yükseltir; .95'i geçmesin


def sure(sn):
    return np.arange(int(SR * sn)) / SR


def suz(x, alt=None, ust=None, egim=2.):
    """Yumuşak eğimli bant süzgeci (FFT)."""
    n = len(x)
    f = np.fft.rfftfreq(2 * n, 1 / SR)
    g = np.ones_like(f)
    if ust: g /= 1 + (f / ust) ** (2 * egim)
    if alt: g *= (f / alt) ** (2 * egim) / (1 + (f / alt) ** (2 * egim))
    return np.fft.irfft(np.fft.rfft(x, 2 * n) * np.sqrt(g))[:n]


def ekle(y, x, t0, k=1.):
    i = int(t0 * SR)
    n = min(len(x), len(y) - i)
    if n > 0: y[i:i + n] += x[:n] * k
    return y


def doygun(x, g):
    return np.tanh(x * g) / np.tanh(g)


def bitir(x, tepe=TEPE, son=.02):
    x = x - np.mean(x)
    n = int(son * SR)
    x[-n:] *= np.linspace(1, 0, n) ** 2
    return x / max(1e-9, np.abs(x).max()) * tepe


def darbe(ms, sn=.03):
    """Friedlander basınç dalgası."""
    t = sure(sn); T = ms / 1000
    return (1 - t / T) * np.exp(-1.3 * t / T)


def gurultu(r, sn, tau, alt=None, ust=None, egim=2., vur=.0004):
    t = sure(sn)
    return suz(r.normal(size=len(t)), alt, ust, egim) * np.exp(-t / tau) * (1 - np.exp(-t / vur))


def tok(f0, f1, sn, tau, kay=.03):
    """Alçalan gümbürtü."""
    t = sure(sn)
    f = f1 + (f0 - f1) * np.exp(-t / kay)
    return np.sin(2 * np.pi * np.cumsum(f) / SR) * np.exp(-t / tau) * (1 - np.exp(-t / .0008))


def tin(r, frek, tau, sn=.25, parlak=1.):
    """Vurulan parça: her frekans kendi hızında söner."""
    t = sure(sn); y = np.zeros_like(t)
    for i, f in enumerate(frek):
        f *= r.uniform(.985, 1.015)
        y += np.sin(2 * np.pi * f * t + r.uniform(0, 6)) * np.exp(-t / (tau * (frek[0] / f) ** .5)) * parlak ** i / (1 + i * .35)
    return y * (1 - np.exp(-t / .0002))


def tak(r, sert=1., govde=320, sn=.16):
    """Metal parçanın yerine oturması: çat + gövde + kısa çınlama."""
    y = np.zeros(int(sn * SR))
    ekle(y, gurultu(r, .02, .0022, 1800, 9000), 0, 1.1 * sert)
    ekle(y, tin(r, [govde, govde * 2.3, govde * 3.9], .016, .1), 0, .7)
    ekle(y, tin(r, [1730, 2890, 4270, 6120], .012, .12, .85), .0005, .34 * sert)
    return y


def surt(r, sn, alt, ust, zarf=None):
    """Metal veya plastiğin kayması."""
    t = sure(sn)
    e = np.sin(np.pi * np.clip(t / sn, 0, 1)) ** .7 if zarf is None else zarf(t / sn)
    pur = 1 + .5 * np.sin(2 * np.pi * r.uniform(70, 110) * t) * r.uniform(.6, 1)
    return suz(r.normal(size=len(t)), alt, ust) * e * pur


def yansima(y, r, adet, ilk, aralik, sonum, ust):
    """Seyrek ilk yansımalar."""
    out = y.copy(); t = ilk
    for i in range(adet):
        ekle(out, suz(y, None, ust * .82 ** i), t, sonum * .72 ** i * r.choice([-1, 1]))
        t += aralik * r.uniform(.7, 1.4)
    return out


# --- Atışlar: ms basınç, kr çatlama, gv gövde gürültüsü, tk gümbürtü (f0, f1, tau), mek mekanizma
ATIS = {
    'pistol':  dict(ms=.45, kr=(2600, 11000, .0045, 1.0), gv=(350, 4200, .030, .85), tk=(230, 95, .040, .75), mek=(.030, .30, 900), g=2.2, sn=.42),
    'deagle':  dict(ms=.80, kr=(1500, 9500, .0070, 1.0), gv=(170, 3000, .060, 1.1), tk=(170, 58, .085, 1.25), mek=(.045, .26, 700), g=3.0, sn=.60),
    'mp5':     dict(ms=.40, kr=(2400, 9500, .0040, .85), gv=(420, 3600, .026, .85), tk=(210, 105, .032, .65), mek=(.026, .42, 820), g=2.0, sn=.34),
    'vector':  dict(ms=.45, kr=(1900, 8200, .0036, .75), gv=(300, 2800, .026, .95), tk=(185, 85, .036, .85), mek=(.020, .40, 1050), g=2.1, sn=.32),
    'rifle':   dict(ms=.42, kr=(2900, 13000, .0060, 1.25), gv=(330, 4800, .038, 1.0), tk=(195, 82, .048, .85), mek=(.034, .30, 1150), g=2.7, sn=.44),
    'ak47':    dict(ms=.62, kr=(1700, 9800, .0070, 1.15), gv=(200, 3300, .050, 1.15), tk=(165, 62, .068, 1.15), mek=(.040, .44, 620), g=3.0, sn=.50),
    'shotgun': dict(ms=1.1, kr=(1100, 8200, .0100, 1.0), gv=(110, 2600, .090, 1.35), tk=(130, 44, .120, 1.45), mek=None, g=3.4, sn=.75),
    'mk14':    dict(ms=.62, kr=(2100, 11500, .0080, 1.2), gv=(210, 3800, .058, 1.1), tk=(165, 60, .078, 1.1), mek=(.048, .32, 700), g=3.0, sn=.62),
    'sniper':  dict(ms=.95, kr=(1600, 12500, .0120, 1.35), gv=(130, 3000, .100, 1.3), tk=(135, 42, .130, 1.45), mek=None, g=3.6, sn=.95),
    'm249':    dict(ms=.45, kr=(2300, 10500, .0055, 1.05), gv=(260, 3900, .036, 1.05), tk=(180, 74, .048, .95), mek=(.028, .50, 560), g=2.8, sn=.42),
}


def atis(p, r):
    j = lambda v, k=.06: v * r.uniform(1 - k, 1 + k)
    y = np.zeros(int(p['sn'] * SR))
    ekle(y, darbe(j(p['ms'])), 0, 1.6)
    ekle(y, -darbe(j(p['ms'] * 1.7)), j(.0011), .7)
    a, b, tau, k = p['kr']; ekle(y, gurultu(r, .12, j(tau), j(a), b), 0, 3.0 * k)
    a, b, tau, k = p['gv']; ekle(y, gurultu(r, .40, j(tau), a, j(b), 1.5), .0004, 3.4 * k)
    ekle(y, gurultu(r, .40, tau * 2.6, a * .7, b * .32, 1.5), .002, 1.5 * k)
    f0, f1, tau, k = p['tk']; ekle(y, tok(j(f0), j(f1), .45, j(tau)), .0006, 1.5 * k)
    y = yansima(y, r, 4, j(.0062, .2), .011, .30, 5200)
    y = doygun(y / np.abs(y).max(), p['g'] * .85)
    if p['mek']:
        t0, k, govde = p['mek']
        ekle(y, tak(r, 1.2, j(govde), .11), j(t0, .1), k * .45)
        ekle(y, tak(r, .9, j(govde * .8), .11), j(t0 + .030, .1), k * .34)
    return bitir(suz(y, 32, None, 1.))


def roket(r):
    y = np.zeros(int(1.5 * SR)); t = sure(1.5)
    ekle(y, darbe(1.6), 0, 1.6)
    ekle(y, gurultu(r, .5, .055, 90, 2400), 0, 4)
    ekle(y, tok(120, 40, .5, .13), 0, 2.2)
    his = suz(r.normal(size=len(t)), 420, 5200, 1.2) * (1 - np.exp(-t / .03)) * np.exp(-t / .42) * (1 + .4 * suz(r.normal(size=len(t)), 8, 40) * 6)
    y = doygun(y / np.abs(y).max(), 2.6) + his * .55
    return bitir(suz(y, 32, None, 1.), son=.2)


def susturucu(r, agir):
    y = np.zeros(int((.26 + .12 * agir) * SR))
    ekle(y, gurultu(r, .2, .016 + .014 * agir, 260 - 90 * agir, 3400 - 700 * agir, 1.6), 0, 2.4)
    ekle(y, gurultu(r, .05, .004, 2500, 7500), 0, .55)
    ekle(y, tok(210 - 60 * agir, 90 - 25 * agir, .2, .028 + .02 * agir), 0, .8 + .4 * agir)
    y = doygun(y / np.abs(y).max(), 1.7)
    ekle(y, tak(r, 1., 780 - 200 * agir, .1), .026, .30)
    ekle(y, tak(r, .8, 640 - 150 * agir, .1), .055, .22)
    return bitir(suz(y, 45, None, 1.), .7)


def uzak(r, agir):
    """Uzaktan: tizi havada kaybolmuş patlama ve araziden dönen gümbürtü."""
    sn = 1.3 + .5 * agir; y = np.zeros(int(sn * SR)); t = sure(sn)
    ust = 1500 - 650 * agir
    ekle(y, gurultu(r, .5, .030 + .035 * agir, 90, ust, 1.4, .002), 0, 3)
    ekle(y, tok(135 - 45 * agir, 58 - 18 * agir, .5, .06 + .06 * agir, .05), 0, 1.6)
    kuyruk = np.zeros(len(t))
    for _ in range(9 + int(5 * agir)):
        t0 = r.uniform(.05, .62) * (1 + .4 * agir)
        ekle(kuyruk, gurultu(r, .5, r.uniform(.05, .13), 70, ust * r.uniform(.28, .6), 1.4, .012), t0, r.uniform(.3, 1) * np.exp(-t0 * 3.2))
    y += kuyruk * 1.5 + suz(r.normal(size=len(t)), 60, ust * .35, 1.3) * np.exp(-t / (.28 + .16 * agir)) * .5
    return bitir(doygun(y / np.abs(y).max(), 1.6), .8, .25)


def kuyruk(r, agir):
    """Açık alanda yankı: geniş hışırtı ve birkaç uzak duvar dönüşü."""
    sn = 1.4 + .8 * agir; t = sure(sn); y = np.zeros(len(t))
    y += suz(r.normal(size=len(t)), 140, 2000, 2.) * np.exp(-t / (.16 + .10 * agir)) * (1 - np.exp(-t / .02)) * .8
    y += suz(r.normal(size=len(t)), 80, 700, 2.) * np.exp(-t / (.34 + .2 * agir)) * (1 - np.exp(-t / .05))
    for t0 in sorted(r.uniform(.12, .8, 5 + int(3 * agir))):
        ekle(y, gurultu(r, .5, r.uniform(.04, .10), 110, 1900 * np.exp(-t0 * 1.6), 1.3, .010), t0, 1.5 * np.exp(-t0 * 2.6))
    return bitir(y, .62, .4)


def oda(r):
    """Kapalı yer: sık, kısa, parlak yansımalar."""
    t = sure(.75); y = np.zeros(len(t))
    for _ in range(90):
        t0 = r.exponential(.10)
        if t0 < .6: ekle(y, gurultu(r, .06, .006, 200, 5200 * np.exp(-t0 * 4)), t0, r.choice([-1, 1]) * np.exp(-t0 / .13))
    y += suz(r.normal(size=len(t)), 120, 1700, 1.2) * np.exp(-t / .13) * .9
    return bitir(y, .66, .15)


# --- Mekanik sesler

def sarjor_cik(r):
    y = np.zeros(int(.34 * SR))
    ekle(y, tak(r, .9, 900, .08), 0, .55)
    ekle(y, surt(r, .13, 900, 5200), .035, .30)
    ekle(y, tak(r, .5, 260, .14), .165, .75)
    return bitir(y, .7)


def sarjor_tak(r):
    y = np.zeros(int(.36 * SR))
    ekle(y, surt(r, .075, 800, 4600, lambda k: k ** 1.5), 0, .34)
    ekle(y, tak(r, 1.3, 240, .18), .075, 1.2)
    ekle(y, tak(r, 1.1, 980, .1), .094, .5)
    ekle(y, gurultu(r, .1, .02, 90, 500), .075, 1.0)
    return bitir(y, .8)


def surgu_cek(r):
    y = np.zeros(int(.34 * SR))
    ekle(y, tak(r, .9, 700, .1), 0, .5)
    ekle(y, surt(r, .15, 1000, 6500, lambda k: .4 + .6 * k), .025, .36)
    ekle(y, tak(r, 1.1, 460, .15), .172, 1.0)
    return bitir(y, .78)


def surgu_birak(r):
    y = np.zeros(int(.34 * SR))
    ekle(y, surt(r, .055, 1300, 7500, lambda k: k), 0, .4)
    ekle(y, tak(r, 1.5, 380, .2), .052, 1.3)
    ekle(y, tin(r, [2210, 3380, 5150], .045, .25, .8), .053, .18)
    ekle(y, gurultu(r, .1, .012, 120, 700), .052, .9)
    return bitir(y, .8)


def fisek(r):
    y = np.zeros(int(.30 * SR))
    ekle(y, surt(r, .10, 500, 3000, lambda k: k), 0, .4)
    ekle(y, tak(r, .6, 420, .12), .10, .9)
    ekle(y, tin(r, [1480, 2610], .02, .1), .118, .28)
    return bitir(y, .68)


def pompa(r):
    y = np.zeros(int(.78 * SR))
    ekle(y, surt(r, .17, 600, 5000, lambda k: .3 + .7 * k), .02, .42)
    ekle(y, tak(r, 1.4, 300, .2), .200, 1.25)
    ekle(y, gurultu(r, .1, .014, 100, 600), .200, .9)
    ekle(y, surt(r, .17, 700, 5600, lambda k: .3 + .7 * k), .300, .42)
    ekle(y, tak(r, 1.6, 250, .2), .478, 1.45)
    ekle(y, gurultu(r, .1, .016, 90, 560), .478, 1.1)
    return bitir(y, .8)


def roket_tak(r):
    y = np.zeros(int(.60 * SR))
    ekle(y, surt(r, .30, 250, 1900), 0, .55)
    ekle(y, tak(r, 1.0, 170, .25), .30, 1.4)
    ekle(y, tak(r, 1.1, 820, .1), .39, .55)
    return bitir(y, .82)


def bos(r):
    y = np.zeros(int(.12 * SR)); ekle(y, tak(r, 1.0, 1250, .1), 0, .8); ekle(y, tak(r, .5, 760, .06), .016, .3)
    return bitir(y, .55)


def mod(r):
    y = np.zeros(int(.12 * SR)); ekle(y, tak(r, .7, 1750, .08), 0, .6); ekle(y, tak(r, .8, 1320, .07), .024, .6)
    return bitir(y, .5)


def takma(r):
    y = np.zeros(int(.30 * SR)); ekle(y, surt(r, .09, 1200, 6000), 0, .3); ekle(y, tak(r, 1.1, 640, .15), .09, 1.); ekle(y, tak(r, .8, 1100, .08), .15, .5)
    return bitir(y, .66)


def cekme(r):
    y = np.zeros(int(.42 * SR))
    ekle(y, surt(r, .24, 350, 2600), 0, .5)
    ekle(y, surt(r, .10, 1500, 7000), .07, .14)
    ekle(y, tak(r, .5, 520, .1), .21, .34); ekle(y, tak(r, .4, 880, .08), .27, .20)
    return bitir(y, .55, .08)


def kovan(r, plastik=False):
    y = np.zeros(int(.55 * SR)); t0 = 0; k = 1.
    for i in range(r.integers(3, 6)):
        s = tin(r, [620, 1130, 1900], .012, .1, .7) if plastik else tin(r, [3850, 5570, 7900, 10400], .030 + .01 * i, .22, .8)
        ekle(y, s, t0, k); ekle(y, gurultu(r, .01, .0012, 1500 if plastik else 4000, 12000), t0, k * .5)
        t0 += r.uniform(.055, .12) * (1 - i * .12); k *= r.uniform(.45, .68)
    return bitir(y, .55, .08)


# --- Çarpma

def carp_tas(r):
    y = np.zeros(int(.34 * SR))
    ekle(y, gurultu(r, .1, .004, 1400, 9000), 0, 2.6); ekle(y, gurultu(r, .15, .018, 260, 2400), 0, 2.0); ekle(y, tok(260, 120, .1, .018), 0, .7)
    for _ in range(12): ekle(y, gurultu(r, .02, r.uniform(.001, .004), r.uniform(1200, 3000), 8000), r.uniform(.03, .24), r.uniform(.1, .5))
    return bitir(doygun(y / np.abs(y).max(), 1.6), .7, .06)


def carp_metal(r):
    y = np.zeros(int(.50 * SR)); f = r.uniform(720, 1250)
    ekle(y, gurultu(r, .05, .0022, 2500, 12000), 0, 2.4)
    ekle(y, tin(r, [f, f * 2.41, f * 3.86, f * 5.72, f * 7.6], .085, .48, .86), 0, .9)
    ekle(y, tok(300, 160, .1, .014), 0, .7)
    return bitir(doygun(y / np.abs(y).max(), 1.4), .7, .1)


def carp_ahsap(r):
    y = np.zeros(int(.26 * SR)); f = r.uniform(230, 330)
    ekle(y, tin(r, [f, f * 1.72, f * 2.9], .022, .16, .7), 0, 1.5); ekle(y, gurultu(r, .06, .006, 500, 4200), 0, 2.0)
    for _ in range(6): ekle(y, gurultu(r, .02, .0018, 1500, 6000), r.uniform(.02, .14), r.uniform(.1, .4))
    return bitir(doygun(y / np.abs(y).max(), 1.5), .7, .05)


def carp_yumusak(r):
    y = np.zeros(int(.30 * SR))
    ekle(y, tok(170, 70, .15, .030), 0, 1.3); ekle(y, gurultu(r, .2, .028, 180, 1700, 1.5), 0, 2.2); ekle(y, gurultu(r, .2, .05, 1500, 5500), .012, .30)
    return bitir(doygun(y / np.abs(y).max(), 1.4), .74, .06)


def carp_cam(r):
    y = np.zeros(int(.60 * SR)); ekle(y, gurultu(r, .06, .005, 3000, 14000), 0, 2.0)
    for i in range(18):
        t0 = r.exponential(.09)
        if t0 < .45: ekle(y, tin(r, [r.uniform(2600, 7200), r.uniform(7000, 11000)], r.uniform(.012, .05), .2), t0, r.uniform(.2, .7) * np.exp(-t0 * 4))
    return bitir(y, .74, .1)


def viz(r):
    """Sesten hızlı geçen mermi: kısa çatlama ve arkasından vınlama."""
    t = sure(.32); y = np.zeros(len(t))
    ekle(y, darbe(.16, .01), .004, 1.5); ekle(y, -darbe(.16, .01), .0052, 1.5); ekle(y, gurultu(r, .02, .0022, 3000, 13000), .004, 2.0)
    f = r.uniform(3400, 5200) * np.exp(-t / .16) + 700
    e = np.exp(-((t - .035) / .045) ** 2)
    ton = np.sin(2 * np.pi * np.cumsum(f * (1 + .03 * np.sin(2 * np.pi * 47 * t))) / SR)
    y += (ton * .35 + suz(r.normal(size=len(t)), 1700, 6500) * 1.7) * e
    return bitir(y, .72, .1)


def sekme(r):
    t = sure(.62); f0 = r.uniform(2600, 3900); y = np.zeros(len(t))
    f = f0 * np.exp(-t / r.uniform(.38, .55)) + 380
    vib = 1 + .035 * np.sin(2 * np.pi * r.uniform(26, 40) * t)
    ton = np.sin(2 * np.pi * np.cumsum(f * vib) / SR) + .4 * np.sin(4 * np.pi * np.cumsum(f * vib) / SR + 1)
    y += ton * np.exp(-t / .17) * (1 - np.exp(-t / .012)) * (1 + .3 * np.sin(2 * np.pi * 33 * t))
    ekle(y, gurultu(r, .03, .003, 2500, 11000), 0, 1.6)
    return bitir(y, .6, .15)


def isler():
    out = {}
    for ad, p in ATIS.items(): out['gun.' + ad] = (4, lambda r, p=p: atis(p, r))
    out['gun.rpg_fire'] = (2, roket)
    for ad, a in (('light', 0), ('rifle', .5), ('heavy', 1)):
        out['gun.suppressed_' + ad] = (3, lambda r, a=a: susturucu(r, a))
        out['gun.distant_' + ad] = (3, lambda r, a=a: uzak(r, a))
    out['gun.tail_light'] = (3, lambda r: kuyruk(r, .2)); out['gun.tail_heavy'] = (3, lambda r: kuyruk(r, 1)); out['gun.tail_indoor'] = (3, oda)
    for ad, n, f in (('mag_out', 2, sarjor_cik), ('mag_in', 2, sarjor_tak), ('bolt_pull', 2, surgu_cek), ('bolt_release', 2, surgu_birak),
                     ('shotgun_shell', 3, fisek), ('shotgun_pump', 2, pompa), ('reload', 1, roket_tak), ('empty', 2, bos), ('fire_mode_click', 1, mod),
                     ('attach_snap', 1, takma), ('draw', 2, cekme), ('shell_clink', 4, kovan), ('shell_hull', 3, lambda r: kovan(r, True)),
                     ('impact_stone', 4, carp_tas), ('impact_metal', 4, carp_metal), ('impact_wood', 4, carp_ahsap), ('impact_soft', 4, carp_yumusak),
                     ('impact_glass', 3, carp_cam), ('whiz', 4, viz), ('ricochet', 3, sekme)):
        out['gun.' + ad] = (n, f)
    return out


def yaz(yol, y):
    for _ in range(5):
        pcm = (np.clip(y, -1, 1) * 32767).astype('<i2').tobytes()
        subprocess.run(['ffmpeg', '-y', '-loglevel', 'error', '-f', 's16le', '-ar', str(SR), '-ac', '1', '-i', '-', '-map_metadata', '-1',
                        '-fflags', '+bitexact', '-flags:a', '+bitexact', '-c:a', 'libvorbis', '-q:a', '5', yol], input=pcm, check=True)
        geri = subprocess.run(['ffmpeg', '-loglevel', 'error', '-i', yol, '-f', 'f32le', '-ac', '1', '-'], capture_output=True, check=True).stdout
        tepe = np.abs(np.frombuffer(geri, '<f4')).max()
        if tepe < .93:
            return
        y = y * .90 / tepe


def main():
    yol = os.path.join(KOK, 'sounds.json')
    liste = json.load(open(yol, encoding='utf-8'))
    dosyalar = []
    for no, (ad, (adet, f)) in enumerate(isler().items()):
        kisa = ad.split('.')[1]
        adlar = [kisa] if adet == 1 else ['%s_%d' % (kisa, i + 1) for i in range(adet)]
        eski = os.path.join(SES, 'gun', kisa + '.ogg')
        if adet > 1 and os.path.exists(eski): os.remove(eski)
        for i, a in enumerate(adlar):
            dosyalar.append((os.path.join(SES, 'gun', a + '.ogg'), f(np.random.default_rng(1000 * no + i))))
        liste[ad] = {'subtitle': 'subtitles.kulesavasi.' + ad, 'sounds': ['kulesavasi:gun/' + a for a in adlar]}
    with ThreadPoolExecutor(8) as p: list(p.map(lambda x: yaz(*x), dosyalar))
    json.dump(liste, open(yol, 'w', encoding='utf-8'), indent=2, ensure_ascii=False); open(yol, 'a').write('\n')
    print(len(dosyalar), 'ses dosyası')


if __name__ == '__main__':
    main()
