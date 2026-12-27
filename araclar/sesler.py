#!/usr/bin/env python3
"""Kule Savaşı 0.8.0 — Çok katmanlı, gerçekçi FPS silah, şarjör ve kalkan ses üreticisi."""
import json
import os
import subprocess
import numpy as np

KOK = os.path.join(os.path.dirname(__file__), '..', 'src', 'main', 'resources', 'assets', 'kulesavasi')
HIZ = 44100
R = np.random.default_rng(42)


def zaman(sure):
    return np.arange(int(HIZ * sure)) / HIZ


def gurultu(sure, alt, ust):
    n = int(HIZ * sure)
    f = np.fft.rfft(R.normal(size=n))
    hz = np.fft.rfftfreq(n, 1 / HIZ)
    f *= 1 / (1 + (alt / np.maximum(hz, 1)) ** 4) / (1 + (hz / ust) ** 4)
    y = np.fft.irfft(f, n)
    m = np.abs(y).max()
    return y / m if m > 0 else y


def sonum(sure, hiz):
    return np.exp(-zaman(sure) * hiz)


def kayan(sure, ilk, son, hiz):
    t = zaman(sure)
    return np.sin(2 * np.pi * np.cumsum(son + (ilk - son) * np.exp(-t * hiz)) / HIZ)


def ekle(hedef, parca, yer_sn, siddet=1.0):
    a = int(HIZ * yer_sn)
    if a >= len(hedef):
        return
    u = min(len(parca), len(hedef) - a)
    hedef[a:a + u] += parca[:u] * siddet


def silah_fps(sure, crack_ust, govde_ust, sub_ilk, sub_son, kuyruk_hiz, mekanik_hz, bas_guc=1.0):
    t = zaman(sure)
    # 1. Supersonic namlu şaklaması (ilk 18 ms)
    crack = gurultu(sure, 1800, crack_ust) * np.exp(-t * 95) * 1.45
    # 2. Orta frekans barut patlaması
    body = gurultu(sure, 220, govde_ust) * np.exp(-t * 26) * 1.05
    # 3. Göğüs vuran sub-bass darbe
    sub = kayan(sure, sub_ilk, sub_son, 48) * np.exp(-t * 20) * (1.25 * bas_guc)
    # 4. Metal mekanizma / sürgü tıkırtısı (18 ms sonra)
    y = crack + body + sub
    mech = (gurultu(0.045, mekanik_hz * 0.7, mekanik_hz * 2.1) * sonum(0.045, 130)
            + 0.45 * np.sin(2 * np.pi * mekanik_hz * zaman(0.045)) * sonum(0.045, 170))
    ekle(y, mech, 0.018, 0.42)
    # 5. Açık alan akustik yansıma ve doğal sönüm kuyruğu
    tail = gurultu(sure, 85, govde_ust * 0.55) * np.exp(-t * kuyruk_hiz) * (1 - np.exp(-t * 60))
    y += tail * 0.34
    # Çoklu erken yansıma (açık arena duvarları)
    for gecikme, kazanc in ((0.045, 0.14), (0.095, 0.09), (0.17, 0.05)):
        ekle(y, body * 0.5 + tail * 0.3, gecikme, kazanc)
    # Yumuşak doygunluk + normalizasyon
    y = np.tanh(y * 1.45)
    return y / max(np.abs(y).max(), 1e-6) * 0.96


def metal_tik(sure, hz1, hz2, siddet=1.0):
    t = zaman(sure)
    g = gurultu(sure, min(hz1, hz2) * 0.5, max(hz1, hz2) * 2.2) * np.exp(-t * 110)
    ton = (np.sin(2 * np.pi * hz1 * t) * 0.6 + np.sin(2 * np.pi * hz2 * t) * 0.4) * np.exp(-t * 145)
    return (g * 0.75 + ton * 0.55) * siddet


def sarjor_sesi():
    y = np.zeros(int(HIZ * 0.75))
    # Şarjör kilidi + çıkış sürtünmesi
    ekle(y, metal_tik(0.05, 1750, 3200, 0.85), 0.02)
    ekle(y, gurultu(0.09, 600, 2600) * sonum(0.09, 35), 0.06, 0.32)
    # Yeni şarjör takma (tok tık)
    ekle(y, metal_tik(0.06, 950, 1950, 1.05), 0.28)
    ekle(y, kayan(0.04, 240, 110, 60) * sonum(0.04, 70), 0.28, 0.55)
    # Mekanizma çekip bırakma (çift metal şaklama)
    ekle(y, metal_tik(0.055, 2100, 4100, 0.95), 0.48)
    ekle(y, metal_tik(0.065, 1450, 2900, 1.15), 0.56)
    return np.tanh(y * 1.3)


def kalkan_kirilma():
    sure = 0.85
    t = zaman(sure)
    y = gurultu(sure, 2200, 13000) * np.exp(-t * 13) * 0.85
    for hz in (1650, 2240, 2980, 3890, 5120):
        a = R.uniform(0, 0.08)
        y += 0.32 * np.sin(2 * np.pi * hz * t) * np.exp(-np.maximum(t - a, 0) * 18) * (t > a)
    y += kayan(sure, 340, 58, 16) * np.exp(-t * 9) * 1.1
    return np.tanh(y * 1.25)


SESLER = {
    'gun/pistol': silah_fps(0.55, 11500, 2400, 290, 92, 9.5, 2600, 0.85),
    'gun/rifle': silah_fps(0.75, 10500, 1850, 250, 74, 6.8, 1950, 1.1),
    'gun/shotgun': silah_fps(1.15, 7800, 1250, 195, 44, 4.4, 1350, 1.45),
    'gun/sniper': silah_fps(1.75, 13500, 1650, 175, 38, 2.5, 1650, 1.4),
    'gun/reload': sarjor_sesi(),
    'gun/empty': metal_tik(0.11, 2650, 4400, 0.9),
    'shield/hit': (np.sin(2 * np.pi * 1180 * zaman(0.24)) * 0.5 + np.sin(2 * np.pi * 1790 * zaman(0.24)) * 0.35) * sonum(0.24, 24)
                  + 0.45 * gurultu(0.24, 2200, 9500) * sonum(0.24, 55),
    'shield/break': kalkan_kirilma(),
}

if __name__ == '__main__':
    liste = {}
    for ad, veri in SESLER.items():
        yol = os.path.join(KOK, 'sounds', ad + '.ogg')
        os.makedirs(os.path.dirname(yol), exist_ok=True)
        ham = np.clip(veri, -1, 1)
        pcm = (ham * 32767).astype('<i2').tobytes()
        subprocess.run(
            ['ffmpeg', '-y', '-loglevel', 'error', '-f', 's16le', '-ar', str(HIZ), '-ac', '1', '-i', 'pipe:0', '-c:a', 'libvorbis', '-q:a', '6', yol],
            input=pcm, check=True
        )
        anahtar = ad.replace('/', '.')
        liste[anahtar] = {'subtitle': 'subtitles.kulesavasi.' + anahtar, 'sounds': ['kulesavasi:' + ad]}
    with open(os.path.join(KOK, 'sounds.json'), 'w', encoding='utf-8') as f:
        json.dump(liste, f, indent=2, ensure_ascii=False)
        f.write('\n')
    print(f"Generated {len(liste)} realistic FPS OGG sounds.")
