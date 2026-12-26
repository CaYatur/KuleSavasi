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


TNT = {'big': (150, 40, 34), 'push': (70, 150, 200), 'smoke': (120, 124, 130), 'fire': (232, 128, 34), 'breach': (60, 60, 70)}
TNT_IM = {
    'big': ['wwww.wwww', 'wwwwwwwww', '.www.www.'], 'push': ['..w...w..', '.www.www.', '..w...w..'],
    'smoke': ['.ww..ww..', 'wwwwwwwww', '..ww..ww.'], 'fire': ['....w....', '..www.w..', '.wwwwwww.'], 'breach': ['....w....', 'wwwwwwwww', '....w....']}
# FalseBlock.LOOKS ile aynı sıra
GORUNUM = ['stone', 'cobblestone', 'stone_bricks', 'deepslate_bricks', 'bricks', 'oak_planks', 'spruce_planks', 'dark_oak_planks', 'smooth_stone',
           'dirt', 'sand', 'polished_andesite', 'obsidian', 'iron_block', 'quartz_block', 'netherite_block']


def tuzaklar():
    cekirdek = cerceve(dolgu(KOYU, 20), KOYU)
    c = ImageDraw.Draw(cekirdek)
    c.rectangle([4, 4, 11, 11], outline=ton((196, 58, 48), 1), fill=ton((96, 28, 26), 1))
    c.rectangle([6, 6, 9, 9], fill=ton((240, 96, 70), 1))
    for x, y in ((2, 2), (13, 2), (2, 13), (13, 13)):
        cekirdek.putpixel((x, y), ton((165, 172, 180), 1))
    kaydet('block/trap_core', cekirdek)
    yaz('models/block/trap_core.json', {'parent': 'minecraft:block/cube_all', 'textures': {'all': 'kulesavasi:block/trap_core'}})
    # Geçilebilir kaplamada kendi takımı ortada küçük bir işaret görür.
    yaz('models/block/trap_core_open.json', {'parent': 'minecraft:block/block', 'textures': {'all': 'kulesavasi:block/trap_core', 'particle': 'kulesavasi:block/trap_core'},
                                             'elements': [kutu([5, 5, 5], [11, 11, 11], '#all')]})
    yaz('models/block/trap_core_chest.json', {'parent': 'minecraft:block/block', 'textures': {'all': 'kulesavasi:block/trap_core', 'particle': 'kulesavasi:block/trap_core'},
                                              'elements': [kutu([1, 0, 1], [15, 14, 15], '#all')]})
    yaz('models/block/trap_core_door.json', {'parent': 'minecraft:block/block', 'textures': {'all': 'kulesavasi:block/trap_core', 'particle': 'kulesavasi:block/trap_core'},
                                             'elements': [kutu([0, 0, 13], [16, 16, 16], '#all')]})
    donus = {'north': 0, 'east': 90, 'south': 180, 'west': 270}
    durumlar = {}
    for yon, aci in donus.items():
        for bicim in ('cube', 'open', 'chest', 'door'):
            model = {'model': 'kulesavasi:block/trap_core' + ('' if bicim == 'cube' else '_' + bicim)}
            if bicim == 'door' and aci:
                model['y'] = aci
            durumlar[f'bicim={bicim},facing={yon}'] = model
    yaz('blockstates/trap_core.json', {'variants': durumlar})
    yaz('items/trap_core.json', {'model': {'type': 'minecraft:model', 'model': 'kulesavasi:block/trap_core'}})
    yaz('blockstates/trap_top.json', {'variants': {f'facing={yon}': dict({'model': 'kulesavasi:block/trap_core_door'}, **({'y': aci} if aci else {})) for yon, aci in donus.items()}})
    yaz('blockstates/false_block.json', {'variants': {f'gorunum={i}': {'model': f'minecraft:block/{ad}'} for i, ad in enumerate(GORUNUM)}})

    for ad, renk in TNT.items():
        yan = dolgu(renk, 'tnt' + ad)
        c = ImageDraw.Draw(yan)
        for x in (3, 7, 11):
            c.line([(x, 0), (x, 15)], fill=ton(renk, 0.8))
        c.rectangle([0, 5, 15, 10], fill=ton((232, 226, 210), 1))
        desen(yan, TNT_IM[ad], {'w': ton(renk, 0.75)}, 3, 6)
        kaydet(f'block/{ad}_tnt_side', yan)
        ust = dolgu(renk, 'ust' + ad)
        c = ImageDraw.Draw(ust)
        for x in range(1, 15, 5):
            for y in range(1, 15, 5):
                c.rectangle([x, y, x + 3, y + 3], outline=ton(renk, 0.7), fill=ton((214, 200, 170), 1))
        kaydet(f'block/{ad}_tnt_top', ust)
        kaydet(f'block/{ad}_tnt_bottom', cerceve(dolgu(renk, 'alt' + ad), renk))
        blok(f'{ad}_tnt', kup(f'{ad}_tnt_top', f'{ad}_tnt_side', f'{ad}_tnt_bottom'), {'': {'model': f'kulesavasi:block/{ad}_tnt'}})

    yan = cerceve(dolgu(CELIK, 30), CELIK)
    c = ImageDraw.Draw(yan)
    c.rectangle([3, 4, 12, 11], fill=ton(KOYU, 1))
    for i, renk in enumerate([(90, 220, 120), (90, 220, 120), (222, 178, 60)]):
        c.rectangle([4 + i * 3, 9 - i * 2, 5 + i * 3, 10], fill=ton(renk, 1))
    kaydet('block/generator_side', yan)
    ust = cerceve(dolgu(CELIK, 31), CELIK)
    c = ImageDraw.Draw(ust)
    c.ellipse([3, 3, 12, 12], fill=ton(KOYU, 1), outline=ton(CELIK, 1.3))
    desen(ust, ['..yy', '.yy.', 'yyyy', '.yy.', 'yy..'], {'y': (250, 220, 90)}, 6, 5)
    kaydet('block/generator_top', ust)
    blok('generator', kup('generator_top', 'generator_side'))

    alet = Image.new('RGBA', (16, 16))
    desen(alet, ['..........kk', '.........kKk', '........kKk.', '.......kKk..', '..rr..kKk...', '.rRRr.kk....', '.rRRRr......', '..rRRr......', '.oorr.......', 'ooo.........', 'oo..........'],
          {'k': (92, 98, 106), 'K': (206, 212, 218), 'r': (140, 36, 30), 'R': (220, 70, 56), 'o': (122, 88, 54)}, 2, 2)
    kaydet('item/trap_linker', alet)
    esya('trap_linker')
    kumanda = Image.new('RGBA', (16, 16))
    desen(kumanda, ['.....s..', '.....s..', '.....s..', 'kkkkkkk.', 'kKKKKKk.', 'kKrrrKk.', 'kKrrrKk.', 'kKKKKKk.', 'kKgKyKk.', 'kKKKKKk.', 'kkkkkkk.'],
          {'s': (150, 156, 164), 'k': (42, 46, 52), 'K': (84, 92, 102), 'r': (230, 60, 48), 'g': (90, 220, 120), 'y': (240, 200, 70)}, 4, 2)
    kaydet('item/trap_remote', kumanda)
    esya('trap_remote')


def yuz(doku, *yonler):
    return {yon: {'texture': doku} for yon in yonler}


HEPSI = ('north', 'south', 'east', 'west', 'up', 'down')


def kutu(a, b, doku, yonler=HEPSI):
    return {'from': a, 'to': b, 'faces': yuz(doku, *yonler)}


def parca(a, b, doku):
    """Silah parçası: her yüz dokunun tamamını kullanır, 0-16 dışına taşabilir."""
    return {'from': a, 'to': b, 'faces': {yon: {'texture': doku, 'uv': [0, 0, 16, 16]} for yon in HEPSI}}


# Namlu kuzeye (-z) bakar.
SILAHLAR = {
    'pistol': [([7, 7, 2], [9, 9.4, 11], '#metal'), ([7.4, 7.6, 1], [8.6, 8.8, 2], '#koyu'), ([7, 2.5, 8.4], [9, 7, 11], '#ahsap'),
               ([7.6, 5.4, 6], [8.4, 6, 8.4], '#koyu'), ([7.6, 9.4, 2.6], [8.4, 10, 3.2], '#vurgu')],
    'rifle': [([7, 6.6, 0], [9, 9.4, 12], '#metal'), ([7.4, 7.4, -9], [8.6, 8.6, 0], '#koyu'), ([6.8, 6.2, -5], [9.2, 8, 0], '#ahsap'),
              ([7, 5.4, 12], [9, 8.8, 21], '#ahsap'), ([7, 2.6, 9.4], [9, 6.6, 11.4], '#ahsap'), ([7.1, 1.6, 3], [8.9, 6.6, 6], '#koyu'),
              ([7.6, 9.4, 1], [8.4, 10.6, 3], '#koyu'), ([7.6, 8.6, -8.6], [8.4, 10, -7.8], '#vurgu')],
    'shotgun': [([7, 6.4, 2], [9, 9.4, 11], '#koyu'), ([7.2, 8, -9], [8.8, 9.4, 2], '#metal'), ([7.4, 6.6, -7], [8.6, 7.8, 2], '#metal'),
                ([6.7, 6.1, -4.5], [9.3, 8, 0], '#ahsap'), ([7, 4.6, 11], [9, 8.4, 20], '#ahsap'), ([7.1, 3.4, 9], [8.9, 6.4, 11], '#ahsap'),
                ([9, 7.4, 4], [9.3, 8.6, 7], '#vurgu')],
    'sniper': [([7, 6.6, 1], [9, 9, 12], '#koyu'), ([7.5, 7.3, -15], [8.5, 8.3, 1], '#metal'), ([7.2, 7, -16], [8.8, 8.6, -14.4], '#koyu'),
               ([6.9, 5.8, -4], [9.1, 7.4, 1], '#ahsap'), ([7, 5, 12], [9, 8.8, 22], '#ahsap'), ([7, 2.8, 9.6], [9, 6.6, 11.6], '#ahsap'),
               ([7.2, 4.6, 4], [8.8, 6.6, 6.6], '#metal'), ([7.1, 10, 1.4], [8.9, 11.8, 9], '#koyu'), ([7.3, 10.2, 0.8], [8.7, 11.6, 1.4], '#cam'),
               ([7.3, 10.2, 9], [8.7, 11.6, 9.4], '#cam'), ([7.6, 9, 3], [8.4, 10, 4], '#metal'), ([7.6, 9, 7], [8.4, 10, 8], '#metal')]}


def silahlar():
    for ad, renk in (('gun_metal', (128, 136, 146)), ('gun_dark', (46, 50, 56)), ('gun_wood', (112, 74, 42)), ('gun_accent', (214, 92, 50)), ('gun_glass', (110, 196, 220))):
        kaydet('block/' + ad, cerceve(dolgu(renk, ad, 0.06), renk))
    dokular = {'metal': 'kulesavasi:block/gun_metal', 'koyu': 'kulesavasi:block/gun_dark', 'ahsap': 'kulesavasi:block/gun_wood',
               'vurgu': 'kulesavasi:block/gun_accent', 'cam': 'kulesavasi:block/gun_glass', 'particle': 'kulesavasi:block/gun_metal'}
    for ad, parcalar in SILAHLAR.items():
        uzun = ad != 'pistol'
        birinci = {'rotation': [0, 0, 0], 'translation': [0.5, 2.5, -1 if uzun else -2], 'scale': [0.72] * 3}
        ucuncu = {'rotation': [90, 0, 0], 'translation': [0, 1.5 if uzun else 1, 1.5], 'scale': [0.62] * 3}
        yaz(f'models/item/gun_{ad}.json', {'textures': dokular, 'gui_light': 'front', 'elements': [parca(*p) for p in parcalar], 'display': {
            'firstperson_righthand': birinci, 'firstperson_lefthand': birinci, 'thirdperson_righthand': ucuncu, 'thirdperson_lefthand': ucuncu,
            'gui': {'rotation': [15, -75, 0], 'translation': [0, 0, 0] if uzun else [0, 1.5, 0], 'scale': [0.44 if ad == 'sniper' else 0.52 if uzun else 1.0] * 3},
            'ground': {'translation': [0, 2, 0], 'scale': [0.45] * 3}, 'fixed': {'rotation': [0, 90, 0], 'scale': [0.6] * 3}}})
        yaz(f'items/gun_{ad}.json', {'model': {'type': 'minecraft:model', 'model': f'kulesavasi:item/gun_{ad}'}})
    sarjor = Image.new('RGBA', (16, 16))
    desen(sarjor, ['.yy.yy.yy', 'yYyyYyyYy', 'kkkkkkkkk', 'kKKKKKKKk', 'kKkkkkkKk', 'kKKKKKKKk', 'kKkkkkkKk', 'kKKKKKKKk', 'kKkkkkkKk', 'kKKKKKKKk', 'kkkkkkkkk'],
          {'y': (214, 164, 60), 'Y': (246, 214, 120), 'k': (40, 44, 50), 'K': (92, 100, 110)}, 3, 2)
    kaydet('item/gun_clip', sarjor)
    esya('gun_clip')
    yan = cerceve(dolgu((86, 96, 70), 60), (86, 96, 70))
    c = ImageDraw.Draw(yan)
    for y in (3, 8):
        c.rectangle([2, y, 13, y + 4], fill=ton(KOYU, 0.8))
        for x in range(3, 13, 3):
            c.rectangle([x, y + 1, x + 1, y + 3], fill=ton((226, 178, 72), 1))
    kaydet('block/ammo_rack_side', yan)
    kaydet('block/ammo_rack_top', cerceve(dolgu((86, 96, 70), 61), (86, 96, 70), 2))
    blok('ammo_rack', kup('ammo_rack_top', 'ammo_rack_side'))


def savas_esyalari():
    ust = cerceve(dolgu(AHSAP, 70), AHSAP)
    c = ImageDraw.Draw(ust)
    c.rectangle([2, 2, 13, 13], outline=ton(KOYU, 1))
    desen(ust, ['..yy....', '.y..y...', 'y....yyy', '.y..y.y.', '..yy..y.'], {'y': SARI}, 4, 5)
    kaydet('block/workshop_top', ust)
    yan = cerceve(dolgu(AHSAP, 71), AHSAP)
    c = ImageDraw.Draw(yan)
    c.rectangle([0, 0, 15, 2], fill=ton(KOYU, 1))
    c.rectangle([3, 5, 12, 12], fill=ton(KOYU, 1.1))
    for i, renk in enumerate([SARI, KIRMIZI, (80, 160, 220)]):
        c.rectangle([4 + i * 3, 7, 5 + i * 3, 10], fill=ton(renk, 1))
    kaydet('block/workshop_side', yan)
    blok('workshop', kup('workshop_top', 'workshop_side'))

    yesil = (74, 98, 62)
    yan = cerceve(dolgu(yesil, 72), yesil, 2)
    c = ImageDraw.Draw(yan)
    c.rectangle([5, 5, 10, 10], fill=ton((232, 232, 222), 1))
    c.rectangle([7, 5, 8, 10], fill=ton(KIRMIZI, 1))
    c.rectangle([5, 7, 10, 8], fill=ton(KIRMIZI, 1))
    kaydet('block/supply_crate_side', yan)
    kaydet('block/supply_crate_top', cerceve(dolgu(yesil, 73), yesil, 3))
    yaz('models/block/supply_crate.json', kup('supply_crate_top', 'supply_crate_side'))
    yaz('blockstates/supply_crate.json', {'variants': {'': {'model': 'kulesavasi:block/supply_crate'}}})

    kum = (168, 146, 104)
    siper = dolgu(kum, 74)
    c = ImageDraw.Draw(siper)
    for sira in range(4):
        for x in range(-4 if sira % 2 else 0, 16, 8):
            c.rectangle([x, sira * 4, x + 7, sira * 4 + 3], outline=ton(kum, 0.7))
    kaydet('block/pop_cover', siper)
    yaz('models/block/pop_cover_block.json', {'parent': 'minecraft:block/cube_all', 'textures': {'all': 'kulesavasi:block/pop_cover'}})
    yaz('blockstates/pop_cover_block.json', {'variants': {'': {'model': 'kulesavasi:block/pop_cover_block'}}})

    # Top: namlu kuzeye bakar.
    dokular = {'metal': 'kulesavasi:block/gun_metal', 'koyu': 'kulesavasi:block/gun_dark', 'ahsap': 'kulesavasi:block/gun_wood', 'particle': 'kulesavasi:block/gun_dark'}
    yaz('models/block/siege_cannon.json', {'parent': 'minecraft:block/block', 'textures': dokular, 'elements': [
        parca([2, 0, 3], [14, 4, 14], '#ahsap'), parca([2, 4, 5], [4, 10, 12], '#ahsap'), parca([12, 4, 5], [14, 10, 12], '#ahsap'),
        parca([0.5, 0, 9], [2, 6, 15], '#koyu'), parca([14, 0, 9], [15.5, 6, 15], '#koyu'),
        parca([4.5, 6, 0], [11.5, 13, 14], '#koyu'), parca([5.5, 7, -6], [10.5, 12, 0], '#metal'), parca([4.8, 6.4, -7.5], [11.2, 12.6, -5.5], '#koyu')]})
    yaz('blockstates/siege_cannon.json', {'variants': {f'facing={yon}': dict({'model': 'kulesavasi:block/siege_cannon'}, **({'y': aci} if aci else {}))
                                                       for yon, aci in (('north', 0), ('east', 90), ('south', 180), ('west', 270))}})
    yaz('items/siege_cannon.json', {'model': {'type': 'minecraft:model', 'model': 'kulesavasi:block/siege_cannon'}})

    renkler = {'k': (40, 44, 50), 'K': (92, 100, 110), 'w': (232, 232, 222), 'r': KIRMIZI, 'y': SARI, 'o': AHSAP, 'O': (160, 120, 78), 'b': (96, 200, 230), 'B': (190, 240, 250), 's': kum, 'S': (200, 180, 140)}
    cizimler = {
        'repair_kit': ['...kkkk...', '..k....k..', 'rrrrrrrrrr', 'rrrwwwwrrr', 'rrrrwwrrrr', 'rwwwwwwwwr', 'rwwwwwwwwr', 'rrrrwwrrrr', 'rrrwwwwrrr', 'rrrrrrrrrr'],
        'pop_cover': ['ssssSssss', 'sSSSsSSSs', 'ssssSssss', 'SSsSSSsSS', 'ssssSssss', 'sSSSsSSSs', 'ssssSssss', 'SSsSSSsSS', 'k...k...k', 'k...k...k'],
        'siege_shell': ['...rr...', '..rrrr..', '..yyyy..', '.kKKKKk.', '.kKKKKk.', '.kKKKKk.', '.kKKKKk.', '.kKKKKk.', '.yyyyyy.', '.kkkkkk.'],
        'grapple': ['K.K.K......', '.KKK.......', '..KKo......', '....oo.....', '.....kkkkk.', '.....kKKKk.', '......kkkk.', '........oo.', '........Oo.', '.........oo'],
        'clone_device': ['kkkkkkkkk', 'kbbbbbbbk', 'kb.BBB.bk', 'kb.BBB.bk', 'kb..B..bk', 'kb.BBB.bk', 'kbBBBBBbk', 'kbbbbbbbk', 'kkkKKKkkk', '...yyy...'],
    }
    for ad, satirlar in cizimler.items():
        resim = Image.new('RGBA', (16, 16))
        desen(resim, satirlar, renkler, (16 - len(satirlar[0])) // 2, (16 - len(satirlar)) // 2)
        kaydet('item/' + ad, resim)
        esya(ad)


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
    tuzaklar()
    silahlar()
    savas_esyalari()
