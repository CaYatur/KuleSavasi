#!/usr/bin/env python3
"""Blok ve eşya görsellerini, modellerini üretir. Gereken: Pillow.

Çalıştırma: python3 araclar/varliklar.py
Her görsel burada kodla çizilir; elle değiştirilmiş bir resmi korumak için adını ELLE kümesine yazın.
"""
import json
import os
import random
from PIL import Image, ImageDraw

KOK = os.path.join(os.path.dirname(__file__), '..', 'src', 'main', 'resources', 'assets', 'kulesavasi')
ELLE = set()


def yaz(yol, veri):
    tam = os.path.join(KOK, yol)
    os.makedirs(os.path.dirname(tam), exist_ok=True)
    with open(tam, 'w') as dosya:
        dosya.write(json.dumps(veri, separators=(', ', ': ')) + '\n')


def kaydet(ad, resim):
    if ad in ELLE:
        return
    tam = os.path.join(KOK, 'textures', ad + '.png')
    os.makedirs(os.path.dirname(tam), exist_ok=True)
    resim.save(tam, optimize=True)


def ton(renk, k):
    return tuple(max(0, min(255, int(c * k))) for c in renk[:3]) + (255,)


def dolgu(renk, tohum, oynama=0.08, boy=16):
    """Hafif benekli düz yüzey."""
    r = random.Random(tohum)
    resim = Image.new('RGBA', (boy, boy))
    for x in range(boy):
        for y in range(boy):
            resim.putpixel((x, y), ton(renk, 1 + r.uniform(-oynama, oynama)))
    return resim


def cerceve(resim, renk, kalin=1):
    c = ImageDraw.Draw(resim)
    n = resim.width - 1
    for i in range(kalin):
        c.line([(i, i), (n - i, i)], fill=ton(renk, 1.25))
        c.line([(i, i), (i, n - i)], fill=ton(renk, 1.1))
        c.line([(n - i, i), (n - i, n - i)], fill=ton(renk, 0.7))
        c.line([(i, n - i), (n - i, n - i)], fill=ton(renk, 0.6))
    return resim


def desen(resim, satirlar, renkler, x0=0, y0=0):
    """Harflerle çizilmiş deseni resme basar; '.' boştur."""
    for y, satir in enumerate(satirlar):
        for x, harf in enumerate(satir):
            if harf in renkler:
                resim.putpixel((x0 + x, y0 + y), tuple(renkler[harf]) + ((255,) if len(renkler[harf]) == 3 else ()))
    return resim


CELIK = (92, 100, 110)
KOYU = (52, 57, 64)
AHSAP = (122, 88, 54)
SARI = (222, 178, 60)
KIRMIZI = (196, 58, 48)


def blok(ad, model, durumlar=None, esya=None):
    yaz(f'models/block/{ad}.json', model)
    yaz(f'blockstates/{ad}.json', {'variants': durumlar or {'': {'model': f'kulesavasi:block/{ad}'}}})
    yaz(f'items/{ad}.json', {'model': {'type': 'minecraft:model', 'model': esya or f'kulesavasi:block/{ad}'}})


def kup(ust, yan, alt=None):
    return {'parent': 'minecraft:block/cube_bottom_top', 'textures': {
        'top': f'kulesavasi:block/{ust}', 'side': f'kulesavasi:block/{yan}', 'bottom': f'kulesavasi:block/{alt or ust}'}}


def esya(ad, boya=None):
    yaz(f'models/item/{ad}.json', {'parent': 'minecraft:item/generated', 'textures': {'layer0': f'kulesavasi:item/{ad}'}})
    model = {'type': 'minecraft:model', 'model': f'kulesavasi:item/{ad}'}
    if boya:
        model['tints'] = [{'type': 'minecraft:dye', 'default': -1}]
    yaz(f'items/{ad}.json', {'model': model})


# --- Üstteki görev blokları

TAKIM = {0: 0xD83A34, 1: 0x3F5FE0, 2: 0x3FA64A, 3: 0xF2CB35, 4: 0x9A45C9, 5: 0x38C3C9, 6: 0xE88A24, 7: 0x8A9099}


def gorev_bloklari():
    ust = cerceve(dolgu(CELIK, 1), CELIK)
    desen(ust, ['..dddddd..', '.dssssssd.', 'dssddddssd', 'dsd....dsd', '.d......d.'], {'d': KOYU, 's': (150, 214, 220)}, 3, 5)
    kaydet('block/armor_bench_top', ust)
    yan = cerceve(dolgu(AHSAP, 2), AHSAP)
    c = ImageDraw.Draw(yan)
    c.rectangle([0, 0, 15, 3], fill=ton(CELIK, 1))
    c.line([(0, 4), (15, 4)], fill=ton(KOYU, 1))
    desen(yan, ['..kk....', '.kkkk...', '..kkkk..', '....kkk.', '.....kkk', '......kk'], {'k': (170, 176, 184)}, 4, 7)
    kaydet('block/armor_bench_side', yan)
    kaydet('block/armor_bench_bottom', cerceve(dolgu(AHSAP, 3), AHSAP))
    blok('armor_bench', kup('armor_bench_top', 'armor_bench_side', 'armor_bench_bottom'))

    zindan = cerceve(dolgu(KOYU, 4), KOYU)
    c = ImageDraw.Draw(zindan)
    for x in (3, 6, 9, 12):
        c.line([(x, 2), (x, 13)], fill=ton((165, 172, 180), 1))
    for y in (4, 11):
        c.line([(2, y), (13, y)], fill=ton((130, 137, 146), 1))
    kaydet('block/dungeon_marker_side', zindan)
    ust = cerceve(dolgu(KOYU, 5), KOYU)
    desen(ust, ['.kkkk.', 'k....k', 'k....k', 'kkkkkk', 'kkddkk', 'kkddkk', 'kkkkkk'], {'k': SARI, 'd': KOYU}, 5, 4)
    kaydet('block/dungeon_marker_top', ust)
    blok('dungeon_marker', kup('dungeon_marker_top', 'dungeon_marker_side'))

    kaydet('block/banner_pole', dolgu(AHSAP, 6))
    durumlar = {}
    for no, renk in TAKIM.items():
        rgb = (renk >> 16, renk >> 8 & 255, renk & 255)
        kumas = dolgu(rgb, 10 + no, 0.05)
        c = ImageDraw.Draw(kumas)
        c.line([(0, 0), (15, 0)], fill=ton(rgb, 1.3))
        c.line([(0, 15), (15, 15)], fill=ton(rgb, 0.65))
        desen(kumas, ['..ww..', '.wwww.', 'wwwwww', '.wwww.', '..ww..'], {'w': (240, 240, 236)}, 5, 5)
        kaydet(f'block/banner_cloth_{no}', kumas)
        for dolu in (True, False):
            ad = f'banner_stand_{no}' if dolu else 'banner_stand_empty'
            durumlar[f'dolu={str(dolu).lower()},takim={no}'] = {'model': f'kulesavasi:block/{ad}'}
        yaz(f'models/block/banner_stand_{no}.json', sancak(no))
    yaz('models/block/banner_stand_empty.json', sancak(None))
    yaz('blockstates/banner_stand.json', {'variants': durumlar})
    yaz('items/banner_stand.json', {'model': {'type': 'minecraft:model', 'model': 'kulesavasi:block/banner_stand_0'}})

    kunye = Image.new('RGBA', (16, 16))
    desen(kunye, ['..zz......', '.z..z.....', '.z...z....', '..z..z....', '...zz.....', '...mmmm...', '..mMMMMm..', '..mMddMm..', '..mMMMMm..', '..mMddMm..', '..mMMMMm..', '...mmmm...'],
          {'z': (120, 126, 134), 'm': (120, 126, 134), 'M': (206, 212, 218), 'd': (92, 98, 106)}, 3, 2)
    kaydet('item/dog_tag', kunye)
    esya('dog_tag', True)
    sancak_esya = Image.new('RGBA', (16, 16))
    desen(sancak_esya, ['g.........', 'gwwwwwwww.', 'gwwwwwwwww', 'gwwwwwwww.', 'gwwwwwww..', 'gwwwwwwww.', 'gwwwwwwwww', 'g.........', 'g.........', 'g.........', 'g.........', 'g.........'],
          {'g': (150, 150, 150), 'w': (245, 245, 245)}, 3, 2)
    kaydet('item/team_banner', sancak_esya)
    esya('team_banner', True)


def yuz(doku, *yonler):
    return {yon: {'texture': doku} for yon in yonler}


HEPSI = ('north', 'south', 'east', 'west', 'up', 'down')


def kutu(a, b, doku, yonler=HEPSI):
    return {'from': a, 'to': b, 'faces': yuz(doku, *yonler)}


def sancak(no):
    parcalar = [kutu([4, 0, 4], [12, 2, 12], '#taban'), kutu([7, 2, 7], [9, 16, 9], '#direk')]
    dokular = {'taban': 'minecraft:block/smooth_stone', 'direk': 'kulesavasi:block/banner_pole', 'particle': 'minecraft:block/smooth_stone'}
    if no is not None:
        parcalar.append({'from': [9, 7, 7.5], 'to': [16, 15, 8.5], 'faces': {
            yon: {'texture': '#kumas', 'uv': [0, 0, 16, 16] if yon in ('north', 'south') else [0, 0, 1, 16]} for yon in HEPSI}})
        dokular['kumas'] = f'kulesavasi:block/banner_cloth_{no}'
    return {'parent': 'minecraft:block/block', 'textures': dokular, 'elements': parcalar}


if __name__ == '__main__':
    gorev_bloklari()
