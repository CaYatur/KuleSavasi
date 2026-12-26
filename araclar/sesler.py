#!/usr/bin/env python3
"""Modun seslerini sıfırdan üretir; hiçbir kayıt kullanılmaz. Gereken: numpy, ffmpeg.

Çalıştırma: python3 araclar/sesler.py
"""
import json
import os
import subprocess
import numpy as np

KOK = os.path.join(os.path.dirname(__file__), '..', 'src', 'main', 'resources', 'assets', 'kulesavasi')
HIZ = 44100
R = np.random.default_rng(7)


def zaman(sure):
    return np.arange(int(HIZ * sure)) / HIZ


def gurultu(sure, alt, ust):
    """Bant geçiren gürültü."""
    n = int(HIZ * sure)
    f = np.fft.rfft(R.normal(size=n))
    hz = np.fft.rfftfreq(n, 1 / HIZ)
    f *= 1 / (1 + (alt / np.maximum(hz, 1)) ** 4) / (1 + (hz / ust) ** 4)
    y = np.fft.irfft(f, n)
    return y / np.abs(y).max()


def sonum(sure, hiz):
    return np.exp(-zaman(sure) * hiz)


def kayan(sure, ilk, son, hiz):
    t = zaman(sure)
    return np.sin(2 * np.pi * np.cumsum(son + (ilk - son) * np.exp(-t * hiz)) / HIZ)


def silah(sure, tiz, govde, dip, kuyruk):
    patlak = gurultu(sure, 900, tiz) * sonum(sure, 55)
    gov = gurultu(sure, 120, govde) * sonum(sure, 18)
    vur = kayan(sure, dip * 3, dip, 40) * sonum(sure, 16)
    yanki = gurultu(sure, 90, govde * 0.6) * sonum(sure, kuyruk)
    return np.tanh((patlak * 1.1 + gov * 0.9 + vur * 1.1 + yanki * 0.28) * 1.6)


def tik(sure, hz, yer, siddet=1.0):
    y = np.zeros(int(HIZ * sure))
    a = int(HIZ * yer)
    p = (gurultu(0.05, hz * 0.6, hz * 1.8) * sonum(0.05, 120) + 0.5 * np.sin(2 * np.pi * hz * zaman(0.05)) * sonum(0.05, 160)) * siddet
    y[a:a + len(p)] += p[:len(y) - a]
    return y


def cam(sure):
    t = zaman(sure)
    y = gurultu(sure, 2500, 12000) * sonum(sure, 14)
    for hz in (1830, 2470, 3120, 4260, 5390):
        a = R.uniform(0, 0.09)
        y += 0.35 * np.sin(2 * np.pi * hz * t) * np.exp(-np.maximum(t - a, 0) * 16) * (t > a)
    return np.tanh((y + kayan(sure, 320, 70, 14) * sonum(sure, 9)) * 1.3)


SESLER = {
    'gun/pistol': silah(0.55, 9000, 1500, 95, 9),
    'gun/rifle': silah(0.7, 8000, 1200, 80, 7),
    'gun/shotgun': silah(1.0, 6000, 800, 55, 5),
    'gun/sniper': silah(1.6, 10000, 1000, 48, 2.8),
    'gun/reload': tik(0.6, 1500, 0.02) + tik(0.6, 900, 0.22, 0.8) + tik(0.6, 2100, 0.42, 1.1),
    'gun/empty': tik(0.12, 2400, 0.01),
    'shield/hit': (np.sin(2 * np.pi * 1250 * zaman(0.22)) * 0.6 + np.sin(2 * np.pi * 1890 * zaman(0.22)) * 0.4) * sonum(0.22, 26) + 0.4 * gurultu(0.22, 2000, 9000) * sonum(0.22, 60),
    'shield/break': cam(0.9),
}

if __name__ == '__main__':
    liste = {}
    for ad, y in SESLER.items():
        y = y / np.abs(y).max() * 0.92
        y[-400:] *= np.linspace(1, 0, 400)
        yol = os.path.join(KOK, 'sounds', ad + '.ogg')
        os.makedirs(os.path.dirname(yol), exist_ok=True)
        subprocess.run(['ffmpeg', '-v', 'error', '-y', '-f', 's16le', '-ar', str(HIZ), '-ac', '1', '-i', '-', '-map_metadata', '-1', '-c:a', 'libvorbis', '-q:a', '4', yol],
                       input=(y * 32767).astype('<i2').tobytes(), check=True)
        liste[ad.replace('/', '.')] = {'subtitle': 'subtitles.kulesavasi.' + ad.replace('/', '.'), 'sounds': ['kulesavasi:' + ad]}
    with open(os.path.join(KOK, 'sounds.json'), 'w') as dosya:
        json.dump(liste, dosya, indent=2)
        dosya.write('\n')
