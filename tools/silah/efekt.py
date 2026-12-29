#!/usr/bin/env python3
"""Alev, duman, mermi izi, nişan noktası ve ışıma dokularını üretir. Çalıştırma: python3 tools/silah/efekt.py"""
import os
import numpy as np
from PIL import Image

KOK = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..', 'src', 'main', 'resources', 'assets', 'kulesavasi')
FX = os.path.join(KOK, 'textures', 'fx')
PAR = os.path.join(KOK, 'textures', 'particle')


def kaydet(yol, rgb, a):
    im = np.concatenate([np.clip(rgb, 0, 255), np.clip(a, 0, 1)[..., None] * 255], -1).astype(np.uint8)
    os.makedirs(os.path.dirname(yol), exist_ok=True)
    Image.fromarray(im).save(yol)


def izgara(n):
    t = (np.arange(n) + .5) / n * 2 - 1
    return np.meshgrid(t, t)


def ates(h):
    """0 kenar turuncusu .. 1 çekirdek beyazı."""
    h = np.clip(h, 0, 1)[..., None]
    c0, c1, c2, c3 = (np.array(c, float) for c in ((214, 74, 14), (255, 150, 38), (255, 222, 120), (255, 252, 236)))
    return np.where(h < .35, c0 + (c1 - c0) * h / .35, np.where(h < .7, c1 + (c2 - c1) * (h - .35) / .35, c2 + (c3 - c2) * (h - .7) / .3))


def piksel(a, adim=8):
    """Oyunun piksel diline uysun diye tonları basamaklar."""
    return np.round(a * adim) / adim


def alev_on(k):
    n = 32
    rng = np.random.default_rng(40 + k)
    X, Y = izgara(n)
    R, T = np.hypot(X, Y), np.arctan2(Y, X)
    kol = rng.integers(5, 8)
    faz = rng.uniform(0, 6.28)
    boy = np.zeros_like(R)
    for i in range(kol):
        t0 = faz + i * 2 * np.pi / kol + rng.uniform(-.25, .25)
        d = np.angle(np.exp(1j * (T - t0)))
        boy = np.maximum(boy, rng.uniform(.66, 1.0) * np.exp(-np.abs(d / rng.uniform(.20, .34)) ** 1.4))
    boy = np.maximum(boy, .46)
    h = 1 - R / boy
    a = piksel(np.clip(h * 2.2, 0, 1))
    kaydet(os.path.join(FX, 'flash_front_%d.png' % k), ates(np.clip(h * 1.75, 0, 1)), a)


def alev_yan(k):
    h_, w = 48, 24
    rng = np.random.default_rng(80 + k)
    x = (np.arange(w) + .5) / w * 2 - 1
    y = 1 - (np.arange(h_) + .5) / h_          # 0 namlu, 1 uç
    X, L = np.meshgrid(x, y)
    en = .30 + .55 * np.sin(np.clip(L * 1.25, 0, 1) * np.pi) ** .8
    for f in (3, 5, 8):
        en += rng.uniform(.04, .12) * np.sin(L * f * 3 + rng.uniform(0, 6) + X * 2)
    en *= np.clip((1 - L) * 2.2, 0, 1) ** .7
    h = 1 - np.abs(X) / np.maximum(en, .02)
    h = np.clip(h, 0, 1) * (1 - L * .55)
    kaydet(os.path.join(FX, 'flash_side_%d.png' % k), ates(np.clip(h * 1.5, 0, 1)), piksel(np.clip(h * 2.4, 0, 1)))


def durbun(ad, buyut):
    n = 1024
    c = (np.arange(n) + .5) - n / 2
    X, Y = np.meshgrid(c, c)
    R = np.hypot(X, Y) / (n / 2)
    # Dışı kara, kenarı yumuşak gölge
    a = np.clip((R - .955) / .012, 0, 1)
    a = np.maximum(a, np.clip((R - .74) / .215, 0, 1) ** 2.6 * .92)
    rgb = np.zeros((n, n, 3))
    ic = R < .95
    AX, AY = np.abs(X), np.abs(Y)
    cizgi = np.zeros((n, n), bool)
    if buyut == 4:
        kalin = ((AY < 5) & (AX > 210)) | ((AX < 5) & (AY > 210))
        ince = ((AY < 1.5) & (AX > 14)) | ((AX < 1.5) & (AY > 14))
        cizgi |= kalin | ince
        for k in range(1, 5):
            cizgi |= (np.hypot(AX - k * 46, Y) < 5) | (np.hypot(X, AY - k * 46) < 5)
    else:
        cizgi |= ((AY < 1.5) & (AX > 10)) | ((AX < 1.5) & (AY > 10))
        cizgi |= ((AY < 5) & (AX > 330)) | ((AX < 5) & (AY > 330) & (Y < 0))
        for k in range(1, 9):
            boy = 13 if k % 2 == 0 else 7
            cizgi |= (np.abs(AX - k * 40) < 1.5) & (AY < boy)
            cizgi |= (np.abs(AY - k * 40) < 1.5) & (AX < boy)
        for k in (2, 4, 6, 8):              # aşağı doğru genişleyen düşüş çizelgesi
            for j in range(1, k // 2 + 2):
                cizgi |= (np.abs(Y - k * 40) < 1.5) & (np.abs(AX - j * 28) < 6)
    a = np.where(cizgi & ic, np.maximum(a, .93), a)
    rgb[cizgi & ic] = (12, 13, 15)
    nokta = R * n / 2 < (4.2 if buyut == 4 else 3.2)
    a = np.where(nokta, 1, a)
    rgb[nokta] = (255, 44, 36)
    kaydet(os.path.join(FX, ad), rgb, a)


def kovan(ad, govde, dip, uzun):
    im = np.zeros((8, 8, 4))
    y0, y1 = 3, 5
    x0, x1 = (0, 8) if uzun else (1, 7)
    im[y0 - 1:y1 + 1, x0:x1] = (*govde, 255)
    im[y0 - 1, x0:x1, :3] *= 1.18
    im[y1, x0:x1, :3] *= .66
    im[y0 - 1:y1 + 1, x0:x0 + 2] = (*dip, 255)
    im[y1, x0:x0 + 2, :3] *= .7
    if not uzun:
        im[y0 - 1, x1 - 1] = im[y1, x1 - 1] = 0
    kaydet(os.path.join(PAR, ad), im[..., :3], im[..., 3] / 255)


def yumusak(n, f, rng):
    """Döşenmeyen yumuşak gürültü, 0..1."""
    g = rng.random((f + 2, f + 2))
    t = (np.arange(n) + .5) / n * f
    i = np.floor(t).astype(int)
    q = t - i
    q = q * q * (3 - 2 * q)
    A = g[i][:, i] * (1 - q)[None] + g[i][:, i + 1] * q[None]
    B = g[i + 1][:, i] * (1 - q)[None] + g[i + 1][:, i + 1] * q[None]
    return A * (1 - q)[:, None] + B * q[:, None]


def sis():
    """Sis yumakları: yan yana dört çeşit. Örtmesi SmokePuffs.falloff eğrisidir, kenarı pamuk gibi girintili."""
    n = 128
    genis = []
    for k in range(4):
        rng = np.random.default_rng(500 + k)
        X, Y = izgara(n)
        g = yumusak(n, 5, rng) * .55 + yumusak(n, 11, rng) * .30 + yumusak(n, 23, rng) * .15
        R = np.hypot(X, Y) * (1 + (g - .5) * .85)
        t = np.clip(1 - R ** 2, 0, 1)
        a = t * t * (3 - 2 * t) * np.clip((1 - np.hypot(X, Y)) * 5, 0, 1)
        # Işık yukarıdan: tepesi açık, altı hafif gölgeli; girintiler koyu.
        ton = 232 - 20 * Y + (g - .5) * 62
        genis.append(np.concatenate([np.clip(np.repeat(ton[..., None], 3, -1), 0, 255), a[..., None] * 255], -1))
    im = np.concatenate(genis, 1)
    kaydet(os.path.join(FX, 'sis.png'), im[..., :3], im[..., 3] / 255)


def mermi_izleri():
    """Duvardaki izler: satırlar taş, metal, tahta, yumuşak, cam; her birinin dört çeşidi. Kare başına 32 piksel."""
    n = 32
    X, Y = izgara(n)
    R, T = np.hypot(X, Y), np.arctan2(Y, X)
    satirlar = []
    for s in range(5):
        kareler = []
        for k in range(4):
            rng = np.random.default_rng(900 + s * 10 + k)
            g = yumusak(n, 9, rng)
            pur = rng.random((n, n))
            faz = rng.uniform(0, 6.28, 4)
            kenar = 1 + .16 * np.sin(T * 3 + faz[0]) + .12 * np.sin(T * 5 + faz[1]) + .10 * np.sin(T * 9 + faz[2]) + (g - .5) * .35
            Q = R / kenar
            # Işık yukarıdan: çukurun üst kenarı gölgede, alt kenarı aydınlık.
            egim = np.clip(Y / np.maximum(R, .05), -1, 1)
            rgb = np.zeros((n, n, 3))
            a = np.zeros((n, n))

            def sur(maske, renk, ort):
                nonlocal rgb, a
                ort = np.clip(ort, 0, 1) * maske
                rgb = rgb * (1 - ort[..., None]) + np.asarray(renk, float) * np.ones((n, n, 1)) * ort[..., None] if a.max() > 0 else np.asarray(renk, float) * np.ones((n, n, 3))
                a = a + (1 - a) * ort

            def catlak(adet, r0, r1, kalin):
                m = np.zeros((n, n), bool)
                for c in range(adet):
                    aci = faz[3] + c * 6.283 / adet + rng.uniform(-.35, .35)
                    boy = r1 * rng.uniform(.65, 1)
                    kir = rng.uniform(-.5, .5)
                    d = np.angle(np.exp(1j * (T - aci - kir * (R - r0))))
                    m |= (np.abs(d) * R < kalin) & (R > r0) & (R < boy)
                return m

            if s == 0:
                sur(Q < .98, (30, 28, 26), np.clip((.98 - Q) * .5, 0, .26))
                sur(catlak(5, .40, .96, .034), (24, 22, 21), .62)
                ic = (Q < .60) & (Q >= .27)
                ton = 176 + 46 * egim + (pur - .5) * 46
                sur(ic, np.repeat(ton[..., None], 3, -1) * (1, .985, .95), .80)
                sur((Q < .36) & (Q >= .24), (58, 54, 50), .9)
                sur(Q < .27, (13, 12, 12), 1)
            elif s == 1:
                sur(Q < .95, (22, 22, 26), np.clip((.95 - R) * .9, 0, .5))
                halka = (R < .47) & (R >= .25)
                ton = 188 + 62 * egim + (pur - .5) * 22
                sur(halka, np.repeat(ton[..., None], 3, -1) * (.97, 1, 1.03), .95)
                sur(catlak(7, .42, .74, .040), (214, 220, 228), .55)
                sur(R < .26, (9, 9, 11), 1)
            elif s == 2:
                # Lif boyunca yukarı aşağı açılan kıymıklar
                en = np.abs(X) * 1.0
                for c in range(9):
                    x0 = rng.uniform(-.36, .36)
                    boy = rng.uniform(.45, .96) * (1 - abs(x0))
                    acik = c % 3 != 0
                    sur((np.abs(X - x0) < .055) & (np.abs(Y - rng.uniform(-.12, .12)) < boy), (214, 178, 120) if acik else (62, 40, 22), .78)
                D = np.hypot(X * 1.15, Y * .82) / kenar
                sur(D < .44, (74, 47, 25), .9)
                sur(D < .29, (17, 10, 6), 1)
            elif s == 3:
                sur(Q < .92, (26, 20, 14), np.clip((.92 - Q) * .95, 0, .5))
                sur((Q < .92) & (pur > .80), (20, 15, 10), .5)
                sur((Q < .56) & (egim > .35) & (Q > .30), (232, 220, 198), .24)
                sur(Q < .34, (14, 11, 8), np.clip((.36 - Q) * 6, .55, .92))
            else:
                sur(R < .5, (226, 240, 246), .20)
                sur(catlak(9, .10, 1.0, .030), (244, 252, 255), .92)
                for r0 in (.36, .62):
                    sur((np.abs(Q - r0) < .035) & (np.sin(T * 4 + faz[int(r0 * 4)]) > -.35), (236, 247, 252), .74)
                sur((R < .24) & (pur > .3), (250, 255, 255), .9)
                sur(R < .12, (30, 40, 46), .92)
            a = np.where(a < .11, 0, a)
            kareler.append(np.concatenate([np.clip(rgb, 0, 255), a[..., None] * 255], -1))
        satirlar.append(np.concatenate(kareler, 1))
    im = np.concatenate(satirlar, 0)
    kaydet(os.path.join(FX, 'mermi_izi.png'), im[..., :3], im[..., 3] / 255)


def kalkan():
    """Kalkan simgesi, 16x16 üç kare: sağlam, yıpranmış, kırık. Kenarı koyu, solu ışıklı."""
    n = 16
    kare = []
    for k, (ac, koyu) in enumerate((((96, 208, 255), (28, 104, 160)), ((255, 190, 74), (158, 92, 20)), ((190, 76, 74), (92, 30, 34)))):
        im = np.zeros((n, n, 4))
        # Her satırın yarım genişliği
        yarim = [6, 7, 7, 7, 7, 7, 7, 6, 6, 5, 5, 4, 3, 2, 1]
        ic = np.zeros((n, n), bool)
        for y, g in enumerate(yarim):
            ic[y, 8 - g:8 + g] = True
        ic[0, 6:10] = True
        dis = ic & ~(np.roll(ic, 1, 0) & np.roll(ic, -1, 0) & np.roll(ic, 1, 1) & np.roll(ic, -1, 1))
        im[ic] = (*ac, 255)
        im[:, 8:][ic[:, 8:]] = (*[a * .72 + b * .28 for a, b in zip(ac, koyu)], 255)
        serit = ic & ~dis
        for y in range(2, 6):
            im[y, 3:5][serit[y, 3:5]] = (*[c + (255 - c) * .6 for c in ac], 255)
        im[dis] = (*koyu, 255)
        catlak = [(9, 1), (9, 2), (8, 3), (8, 4), (9, 5), (10, 6)] if k == 1 else []
        if k == 2:
            catlak = [(9, 0), (9, 1), (8, 2), (7, 3), (7, 4), (8, 5), (9, 6), (8, 7), (7, 8), (7, 9), (8, 10), (8, 11), (7, 12), (7, 13), (7, 14),
                      (6, 4), (5, 5), (4, 5), (10, 7), (11, 7), (12, 8)]
        for x, y in catlak:
            im[y, x] = (0, 0, 0, 0) if k == 2 else (*koyu, 255)
        kare.append(im)
    im = np.concatenate(kare, 1)
    kaydet(os.path.join(FX, 'kalkan.png'), im[..., :3], im[..., 3] / 255)


def main():
    sis()
    kalkan()
    mermi_izleri()
    durbun('scope_4x.png', 4)
    durbun('scope_8x.png', 8)
    kovan('shell_casing.png', (226, 178, 72), (176, 132, 46), False)
    kovan('shell_hull.png', (196, 40, 34), (222, 176, 76), True)
    for k in range(4):
        alev_on(k)
        alev_yan(k)
    X, Y = izgara(64)
    R = np.hypot(X, Y)
    beyaz = np.full((64, 64, 3), 255.)
    kaydet(os.path.join(FX, 'glow.png'), beyaz, np.clip(1 - R, 0, 1) ** 2.6)
    X, Y = izgara(16)
    R = np.hypot(X, Y)
    kaydet(os.path.join(FX, 'reticle_dot.png'), np.full((16, 16, 3), 255.), np.clip((1 - R) * 1.8, 0, 1) ** 1.5)
    X, Y = izgara(64)
    R = np.hypot(X, Y)
    halka = np.clip(1 - np.abs(R - .80) / .055, 0, 1)
    nokta = np.clip((.11 - R) / .05, 0, 1)
    cent = ((np.abs(X) < .035) | (np.abs(Y) < .035)) & (R > .80) & (R < .99)
    kaydet(os.path.join(FX, 'reticle_ring.png'), np.full((64, 64, 3), 255.), np.maximum(np.maximum(halka, nokta), cent))
    # Ters V: tepesi tam merkezde, altında uzaklık çizgileri
    v = (np.abs(np.abs(X) * 1.25 - Y) < .075) & (Y > 0) & (Y < .42)
    sap = (np.abs(X) < .022) & (Y > .46) & (Y < .95)
    for i, y0 in enumerate((.58, .72, .86)):
        sap |= (np.abs(Y - y0) < .02) & (np.abs(X) < .17 - i * .04)
    kaydet(os.path.join(FX, 'reticle_chevron.png'), np.full((64, 64, 3), 255.), (v | sap).astype(float))
    # Lazer ve mermi izi: enine yumuşak, boyuna sönen
    t = (np.arange(8) + .5) / 8 * 2 - 1
    u = (np.arange(64) + .5) / 64
    T, U = np.meshgrid(t, u)
    kaydet(os.path.join(FX, 'beam.png'), np.full((64, 8, 3), 255.), np.clip(1 - np.abs(T), 0, 1) * U ** 1.6)
    ic = np.clip(1 - np.abs(T) * 1.1, 0, 1)
    boy = np.clip((1 - U) * 1.0, 0, 1) ** 1.3 * np.clip(U * 14, 0, 1)
    kaydet(os.path.join(FX, 'tracer.png'), ates(ic * .75 + .25), ic * boy)
    # Kıvılcım, toz ve namlu dumanı
    X, Y = izgara(8)
    R = np.hypot(X, Y)
    kaydet(os.path.join(PAR, 'spark.png'), ates(1.1 - R), piksel(np.clip((1 - R) * 1.7, 0, 1), 5))
    for k in range(4):
        rng = np.random.default_rng(200 + k)
        X, Y = izgara(16)
        a = np.zeros((16, 16))
        for _ in range(7):
            cx, cy, r = rng.uniform(-.38, .38), rng.uniform(-.38, .38), rng.uniform(.28, .55)
            a = np.maximum(a, np.clip(1 - np.hypot(X - cx, Y - cy) / r, 0, 1))
        ton = 215 + 40 * np.clip(a + (rng.random((16, 16)) - .5) * .5, 0, 1)
        kaydet(os.path.join(PAR, 'puff_%d.png' % k), np.repeat(ton[..., None], 3, -1), piksel(np.clip(a * 1.5, 0, .92), 6))


if __name__ == '__main__':
    main()
