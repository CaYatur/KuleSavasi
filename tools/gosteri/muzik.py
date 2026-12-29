#!/usr/bin/env python3
"""Raunt sonu gösterisinin siren, patlama ve sahne müziklerini sıfırdan üretir (numpy + ffmpeg).

Hiçbir kayıt, hazır örnek veya var olan bir ezgi kullanılmaz; notalar da sesler de bu dosyadadır.

    python3 tools/gosteri/muzik.py [ad ...]

Tempolar core'daki Tune ile aynı olmalıdır.
"""
import pathlib
import subprocess
import sys
from concurrent.futures import ProcessPoolExecutor

import numpy as np

SR = 44100
OUT = pathlib.Path(__file__).parents[2] / "src/main/resources/assets/kulesavasi/sounds/gosteri"


def secs(s):
    return np.arange(int(SR * s)) / SR


def band(x, low=None, high=None, slope=2.):
    n = len(x)
    f = np.fft.rfftfreq(2 * n, 1 / SR)
    g = np.ones_like(f)
    if high:
        g /= 1 + (f / high) ** (2 * slope)
    if low:
        g *= (f / low) ** (2 * slope) / (1 + (f / low) ** (2 * slope))
    return np.fft.irfft(np.fft.rfft(x, 2 * n) * np.sqrt(g))[:n]


def drive(x, k):
    return np.tanh(x * k) / np.tanh(k)


def hz(note):
    """MIDI notası -> frekans; kesirli nota olur (makam perdeleri için)."""
    return 440 * 2 ** ((note - 69) / 12)


def env(n, attack, release, hold=1.):
    """Yumuşak giriş ve çıkış."""
    t = np.arange(n) / SR
    return np.clip(t / attack, 0, 1) * np.clip((n / SR - t) / release, 0, 1) * hold


class Mix:
    """Stereo karışım; yankı ayrı kanaldan gider."""

    def __init__(self, length):
        self.n = int(length * SR)
        self.dry = np.zeros((self.n, 2))
        self.wet = np.zeros((self.n, 2))

    def add(self, x, at, gain=1., pan=0., wet=.15):
        i = int(at * SR) % self.n
        left, right = np.cos((pan + 1) * np.pi / 4) * gain, np.sin((pan + 1) * np.pi / 4) * gain
        pair = np.stack([x * left, x * right], 1)
        # Sona taşan kısım başa sarılır ki müzik dikişsiz dönsün.
        while len(pair):
            m = min(len(pair), self.n - i)
            self.dry[i:i + m] += pair[:m]
            self.wet[i:i + m] += pair[:m] * wet
            pair, i = pair[m:], 0

    def done(self, room=1.6, bright=5200, wet=.5, loud=1.8, loop=True):
        r = np.random.default_rng(1)
        t = secs(room)
        out = self.dry.copy()
        for c in range(2):
            tail = band(r.normal(size=len(t)), 180, bright) * np.exp(-t * 6.2 / room)
            tail /= np.sqrt((tail ** 2).sum())
            if loop:
                n = self.n
                full = np.fft.irfft(np.fft.rfft(self.wet[:, c]) * np.fft.rfft(np.pad(tail, (0, n - len(tail)))), n)
            else:
                size = self.n + len(tail)
                full = np.fft.irfft(np.fft.rfft(self.wet[:, c], size) * np.fft.rfft(tail, size), size)[:self.n]
            out[:, c] += full * wet
        out -= out.mean(0)
        out /= np.percentile(np.abs(out), 99.7)
        out = drive(out * .62, loud)
        return out / np.abs(out).max() * .84


# --- Çalgılar

def kick(deep=46, click=1., tail=.34):
    t = secs(tail + .12)
    f = deep + 150 * np.exp(-t / .022) + 40 * np.exp(-t / .07)
    x = np.sin(2 * np.pi * np.cumsum(f) / SR) * np.exp(-t / (tail * .42))
    return drive(x * 1.5, 1.4) + click * .25 * np.random.default_rng(2).normal(size=len(t)) * np.exp(-t / .003)


def snare(tone=190, snap=.16):
    t = secs(.32)
    r = np.random.default_rng(3)
    body = np.sin(2 * np.pi * np.cumsum(tone + 90 * np.exp(-t / .012)) / SR) * np.exp(-t / .07)
    return body * .7 + band(r.normal(size=len(t)), 1500, 9500) * np.exp(-t / snap * 2.4) * .95


def clap():
    t = secs(.34)
    r = np.random.default_rng(4)
    noise = band(r.normal(size=len(t)), 800, 6500)
    e = sum(np.where(t >= d, np.exp(-(t - d) / .008), 0) for d in (0, .011, .022)) + np.where(t >= .03, np.exp(-(t - .03) / .075), 0)
    return noise * e * .8


def hat(open_=False, seed=5):
    t = secs(.3 if open_ else .07)
    x = band(np.random.default_rng(seed).normal(size=len(t)), 7200, 15000)
    return x * np.exp(-t / (.09 if open_ else .016))


def crash(length=2.4, seed=6):
    t = secs(length)
    r = np.random.default_rng(seed)
    x = band(r.normal(size=len(t)), 3200, 14000) * .8
    for _ in range(26):
        x += np.sin(2 * np.pi * r.uniform(2400, 9800) * t + r.uniform(0, 6)) * .06
    return x * np.exp(-t / (length * .3)) * np.clip(t / .002, 0, 1)


def tom(note, tail=.5):
    t = secs(tail)
    f = hz(note) * (1 + .5 * np.exp(-t / .03))
    r = np.random.default_rng(int(note))
    return np.sin(2 * np.pi * np.cumsum(f) / SR) * np.exp(-t / (tail * .33)) + band(r.normal(size=len(t)), 200, 2400) * np.exp(-t / .02) * .5


def davul(low=True):
    """Tokmak ve çubuk: davulun iki yüzü."""
    r = np.random.default_rng(8 if low else 9)
    if low:
        t = secs(.7)
        f = 62 + 58 * np.exp(-t / .035)
        x = np.sin(2 * np.pi * np.cumsum(f) / SR) * np.exp(-t / .2)
        x += .5 * np.sin(2 * np.pi * np.cumsum(f * 1.6) / SR) * np.exp(-t / .09)
        return drive(x + band(r.normal(size=len(t)), 120, 1500) * np.exp(-t / .02) * .8, 1.6)
    t = secs(.16)
    return band(r.normal(size=len(t)), 1700, 7500) * np.exp(-t / .022) + np.sin(2 * np.pi * 420 * t) * np.exp(-t / .02) * .6


def darbuka(kind):
    r = np.random.default_rng(10 + kind)
    if kind == 0:
        t = secs(.4)
        return np.sin(2 * np.pi * np.cumsum(92 + 60 * np.exp(-t / .02)) / SR) * np.exp(-t / .11) + band(r.normal(size=len(t)), 300, 2500) * np.exp(-t / .008) * .5
    t = secs(.18)
    ring = sum(np.sin(2 * np.pi * f * t) * a for f, a in ((640, .5), (1130, .4), (1890, .25)))
    return ring * np.exp(-t / (.045 if kind == 1 else .02)) + band(r.normal(size=len(t)), 2200, 9000) * np.exp(-t / .012) * .9


def saw(note, length, detune=.08, voices=5, low=None, high=3200, attack=.01, release=.06, sweep=0.):
    n = int(length * SR)
    t = np.arange(n) / SR
    r = np.random.default_rng(int(note * 10))
    x = np.zeros(n)
    for v in np.linspace(-1, 1, voices):
        f = hz(note + v * detune)
        phase = (f * t + r.random()) % 1
        x += 2 * phase - 1
    x = band(x / voices ** .7, low, high)
    if sweep:
        bright = band(x, None, high * .3)
        k = np.exp(-t / sweep)
        x = x * k + bright * (1 - k)
    return x * env(n, attack, release)


def square(note, length, duty=.5, release=.02, vibrato=0., attack=.002):
    n = int(length * SR)
    t = np.arange(n) / SR
    f = hz(note) * (1 + vibrato * np.sin(2 * np.pi * 6 * t) * np.clip(t / .15 - .5, 0, 1))
    phase = np.cumsum(f) / SR % 1
    return band(np.where(phase < duty, 1., -1.), 60, 9000) * env(n, attack, release)


def pluck(note, length=1.2, bright=.55, seed=0):
    """Karplus-Strong tel: bağlama ve arp için."""
    period = SR / hz(note)
    n = int(length * SR)
    size = int(period)
    r = np.random.default_rng(int(note * 7) + seed)
    line = band(np.tile(r.uniform(-1, 1, size), 3), None, 2200 + 9000 * bright)[size:2 * size]
    out = np.zeros(n)
    keep = .996 if note < 60 else .993
    frac = period - size
    for i in range(0, n, size):
        m = min(size, n - i)
        out[i:i + m] = line[:m]
        line = keep * ((1 - .5 * (1 - bright * .5) - frac * .2) * line + (.5 * (1 - bright * .5) + frac * .2) * np.roll(line, 1))
    return out * env(n, .001, .08)


def reed(note, length, bend=0., vibrato=.012):
    """Zurna gibi keskin, burundan bir ses."""
    n = int(length * SR)
    t = np.arange(n) / SR
    f = hz(note) * 2 ** (-bend * np.exp(-t / .04) / 12) * (1 + vibrato * np.sin(2 * np.pi * 5.6 * t) * np.clip(t / .12 - .6, 0, 1))
    phase = 2 * np.pi * np.cumsum(f) / SR
    x = np.zeros(n)
    for k in range(1, 15):
        # 1100 ve 2900 Hz çevresindeki tınlama çalgının burnunu verir
        g = np.exp(-((k * hz(note) - 1100) / 700) ** 2) + .6 * np.exp(-((k * hz(note) - 2900) / 900) ** 2) + .25 / k
        x += np.sin(k * phase + .3 * k) * g
    r = np.random.default_rng(int(note))
    x += band(r.normal(size=n), 2000, 6000) * .05
    return drive(x * .5, 1.2) * env(n, .018, .04)


def brass(note, length, bright=1.):
    n = int(length * SR)
    t = np.arange(n) / SR
    swell = np.clip(t / .05, 0, 1) * (.75 + .25 * np.exp(-t / .25))
    x = np.zeros(n)
    for v in (-.06, 0, .07):
        phase = 2 * np.pi * np.cumsum(hz(note + v) * (1 + .004 * np.sin(2 * np.pi * 5 * t + v * 40) - .02 * np.exp(-t / .02))) / SR
        for k in range(1, 16):
            x += np.sin(k * phase) / k ** (1.45 - .55 * bright * swell) * .3
    return drive(x * .7, 1.3) * env(n, .02, .09)


def bell(note, length=1.6):
    t = secs(length)
    f = hz(note)
    mod = np.sin(2 * np.pi * f * 3.5 * t) * np.exp(-t / .25) * 2.2
    return np.sin(2 * np.pi * f * t + mod) * np.exp(-t / (length * .28)) * np.clip(t / .002, 0, 1)


def pad(notes, length, high=1500):
    return sum(saw(n, length, .12, 7, 120, high, .25, .4) for n in notes) / len(notes) ** .6


def bass808(note, length, slide=0.):
    n = int(length * SR)
    t = np.arange(n) / SR
    f = hz(note) * 2 ** (slide / 12 * np.clip((t - length * .6) / (length * .25), 0, 1)) + 110 * np.exp(-t / .014)
    return drive(np.sin(2 * np.pi * np.cumsum(f) / SR) * 1.5, 1.9) * np.exp(-t / (length * .8)) * env(n, .002, .05)


def timpani(note):
    t = secs(1.5)
    f = hz(note)
    x = sum(np.sin(2 * np.pi * f * k * t * (1 + .01 * np.exp(-t / .05))) * a * np.exp(-t / d) for k, a, d in ((1, 1, .5), (1.5, .55, .3), (1.99, .35, .22), (2.44, .2, .15)))
    return x + band(np.random.default_rng(11).normal(size=len(t)), 60, 900) * np.exp(-t / .03) * .8


def play(mix, beat, notes, voice, at=0., gain=.3, pan=0., wet=.25):
    """notes: (nota ya da None, vuruş uzunluğu) dizisi."""
    for note, length in notes:
        if note is not None:
            mix.add(voice(note, length * beat), at * beat, gain, pan, wet)
        at += length
    return at


# --- Müzikler. Uzunluk hep tam ölçüdür, baştan sona dikişsiz döner.

def zafer():
    bpm, bars = 116, 16
    b = 60 / bpm
    m = Mix(bars * 4 * b)
    roots = [50, 57, 47, 55, 50, 57, 55, 57]  # Re La Si Sol
    minor = {47}
    k, s, c = kick(), snare(), clap()
    for bar in range(bars):
        t = bar * 4 * b
        root = roots[bar % 8]
        third = 3 if root in minor else 4
        full = bar >= 4
        m.add(timpani(root - 12), t, .75, wet=.4)
        if bar % 2:
            for i in range(4):
                m.add(timpani(root - 12), t + (3 + i / 4) * b, .3 + .12 * i, wet=.4)
        if full:
            for q in (0, 1.5, 2, 3.5):
                m.add(k, t + q * b, .85, wet=.03)
            for q in (1, 3):
                m.add(s, t + q * b, .5, wet=.25)
                m.add(c, t + q * b, .5, wet=.3)
            for i in range(8):
                m.add(hat(i == 7), t + i * b / 2, .22 if i % 2 else .14, .3, .05)
        for i in range(8):
            m.add(saw(root - 12 + (12 if i % 4 == 3 else 0), b * .42, .05, 3, 40, 900, sweep=.12), t + i * b / 2, .42, wet=.05)
        chord = [root, root + 7, root + 12, root + 12 + third]
        m.add(pad([n + 12 for n in chord], 4 * b, 2300), t, .20, wet=.5)
        if bar % 4 == 0:
            m.add(crash(), t, .32, wet=.4)
    theme = [(74, 1.5), (69, .5), (74, .5), (76, .5), (78, 1), (76, 1.5), (73, .5), (69, 2),
             (71, 1.5), (74, .5), (78, .5), (76, .5), (74, 1), (74, 1), (71, .5), (74, .5), (79, 2),
             (78, 1.5), (74, .5), (81, 1), (78, 1), (76, 1), (73, 1), (76, 2),
             (79, 1), (78, .5), (76, .5), (74, 1), (71, 1), (73, 1), (76, 1), (81, 2)]
    for turn in (0, 1):
        play(m, b, theme, lambda n, l: brass(n, l * .96), turn * 32, .30, -.1, .4)
        play(m, b, theme, lambda n, l: brass(n - 12, l * .96, .6), turn * 32, .22, .25, .4)
        if turn:
            play(m, b, theme, lambda n, l: bell(n + 12, l + .6), 32, .11, .4, .5)
            low = [(n - 5 if n - 5 in (66, 69, 71, 73, 74, 76, 78) else n - 3, l) for n, l in theme]
            play(m, b, low, lambda n, l: brass(n, l * .96, .7), 32, .17, -.4, .4)
    return m.done(1.9)


def neon():
    bpm, bars = 124, 16
    b = 60 / bpm
    m = Mix(bars * 4 * b)
    pump = Mix(bars * 4 * b)
    chords = [(57, [57, 60, 64, 67]), (53, [53, 57, 60, 64]), (48, [55, 60, 64, 67]), (55, [55, 59, 62, 67])]
    k, c = kick(48, 1.2, .3), clap()
    for bar in range(bars):
        t = bar * 4 * b
        root, chord = chords[bar // 1 % 4]
        for q in range(4):
            m.add(k, t + q * b, .95, wet=.02)
            m.add(hat(True), t + (q + .5) * b, .2, .25, .1)
            if q % 2:
                m.add(c, t + q * b, .55, wet=.35)
        for i in range(16):
            m.add(hat(seed=5 + i % 3), t + i * b / 4, .09 if i % 4 else .04, -.3, .05)
        for i in range(8):
            pump.add(saw(root - 24 if i % 2 == 0 else root - 12, b * .46, .06, 4, 35, 700, sweep=.1), t + i * b / 2, .62, wet=.02)
        pump.add(pad([n + 12 for n in chord], 4 * b, 2600 + 1800 * np.sin(np.pi * bar / bars)), t, .34, wet=.5)
        arp = [chord[j % 4] + 12 * (1 + j // 4 % 2) for j in (0, 2, 1, 3, 4, 2, 5, 3)]
        for i in range(16):
            pump.add(pluck(arp[i % 8] + 12, .5, .8), t + i * b / 4, .20, .5 * np.sin(i * 1.3), .45)
        if bar % 8 == 0:
            m.add(crash(), t, .3, wet=.4)
    lead = [(76, .75), (74, .75), (72, .5), (74, 1), (76, 1), (77, .75), (76, .75), (72, .5), (69, 2),
            (79, .75), (76, .75), (72, .5), (76, 1), (79, 1), (78 - 1, .75), (74, .75), (71, .5), (74, 1), (79, 1),
            (81, .75), (79, .75), (76, .5), (72, 1), (76, 1), (77, .75), (76, .75), (74, .5), (72, 1), (69, 1),
            (79, 1.5), (76, .5), (72, 1), (67, 1), (71, .75), (74, .75), (79, .5), (83, 2)]
    play(pump, b, lead, lambda n, l: saw(n, l * .95, .14, 7, 300, 6000, .008, .07), 32, .30, 0, .45)
    play(pump, b, lead, lambda n, l: square(n + 12, l * .6, .25), 32, .05, .4, .5)
    play(pump, b, lead, lambda n, l: pluck(n, l + .3, .9), 0, .30, -.2, .5)
    # Vurmalı davulda öteki sesler çekilir.
    at = np.arange(m.n) / SR / b % 1
    duck = (.22 + .78 * np.clip(at / .55, 0, 1) ** 1.3)[:, None]
    m.dry += pump.dry * duck
    m.wet += pump.wet * duck
    return m.done(1.7, 7000)


def dokuzlu():
    """9/8, 2+2+2+3; hicaz dizisinde kendi ezgisi."""
    bpm, bars = 132, 16
    e = 60 / bpm / 2  # sekizlik
    m = Mix(bars * 9 * e)
    low, high = davul(True), davul(False)
    dum, tek, ka = darbuka(0), darbuka(1), darbuka(2)
    for bar in range(bars):
        t = bar * 9 * e
        for q in (0, 4, 6):
            m.add(low, t + q * e, .95 if q == 0 else .7, wet=.18)
        for q in (2, 3.5, 5, 7, 8):
            m.add(high, t + q * e, .30, .25, .15)
        for q, d, g in ((0, dum, .6), (1, ka, .22), (2, tek, .4), (3, ka, .2), (4, dum, .5), (5, tek, .34), (6, dum, .45), (6.5, ka, .2), (7, tek, .42), (8, tek, .36),
                        (8.5, ka, .24)):
            m.add(d, t + q * e, g, -.3, .15)
        for i in range(18):
            m.add(hat(seed=5 + i % 3), t + i * e / 2, .05 + .05 * (i % 4 == 0), .5, .05)
        root = [45, 45, 50, 45, 45, 43, 46, 45][bar % 8]
        for q in (0, 2, 4, 6, 7.5):
            m.add(pluck(root, .6, .35), t + q * e, .62, wet=.08)
        if bar % 8 == 0:
            m.add(crash(1.8), t, .25, wet=.3)
        if bar % 8 == 7:
            for i in range(6):
                m.add(low if i % 2 == 0 else high, t + (6 + i / 2) * e, .5, wet=.15)
    # La hicaz: La Si♭(biraz dik) Do♯ Re Mi Fa Sol
    A, B, C, D, E, F, G, H = 69, 70.2, 72.9, 74, 76, 77, 79, 81
    one = [(A, 2), (C, 2), (D, 2), (E, 1), (D, 1), (C, 1)]
    two = [(D, 1), (C, 1), (B, 2), (C, 1), (B, 1), (A, 3)]
    three = [(E, 2), (E, 1), (F, 1), (E, 1), (D, 1), (C, 1), (D, 2)]
    four = [(C, 1), (D, 1), (C, 1), (B, 1), (A, 2), (A, 3)]
    five = [(H, 2), (G, 1), (F, 1), (E, 2), (F, 1), (G, 1), (F, 1)]
    six = [(G, 1), (F, 1), (E, 1), (D, 1), (E, 2), (D, 1), (C, 1), (D, 1)]
    seven = [(F, 1), (E, 1), (D, 1), (C, 1), (D, 1), (C, 1), (B, 1), (C, 2)]
    song = one + two + three + four + one + two + seven + four
    high_part = five + six + five + seven + three + two + seven + four

    def strings(n, l):
        # Bağlama gibi çift tel, uzun notada mızrap tekrarı
        parts = max(1, int(round(l / e)))
        out = np.zeros(int((l + .35) * SR))
        for i in range(parts):
            for d in (0, 12.04):
                x = pluck(n - 12 + d, min(l - i * e + .3, .9), .85, i) * (.9 if i == 0 else .5)
                at = int(i * e * SR)
                size = min(len(x), len(out) - at)
                out[at:at + size] += x[:size]
        return out

    play(m, e, song, strings, 0, .40, -.2, .25)
    play(m, e, high_part, strings, 72, .28, -.3, .25)
    play(m, e, high_part, lambda n, l: reed(n, l * .97, 1.2), 72, .20, .15, .3)
    play(m, e, song[len(one + two):], lambda n, l: reed(n, l * .97, 1.2), 18, .12, .2, .35)
    drone = pad([45, 52, 57], bars * 9 * e, 900)
    m.add(drone, 0, .13, 0, .3)
    return m.done(1.2, 5200)


def davul_():
    """Ağır davullar ve boru: galip ordunun geçişi."""
    bpm, bars = 108, 16
    b = 60 / bpm
    m = Mix(bars * 4 * b)
    low, high = davul(True), davul(False)
    for bar in range(bars):
        t = bar * 4 * b
        pattern = (0, .75, 1.5, 2, 2.75, 3.5) if bar % 2 == 0 else (0, .75, 1.5, 2, 2.5, 3, 3.25, 3.5, 3.75)
        for q in pattern:
            m.add(low, t + q * b, 1 if q in (0, 2) else .62, wet=.35)
            m.add(tom(41 + int(q * 4) % 3 * 3), t + q * b, .42, .4 * np.sin(q * 5), .35)
        for i in range(16):
            m.add(high, t + i * b / 4, .32 if i % 4 == 2 else .13, .3 * (-1) ** i, .2)
        for q in (1, 3):
            m.add(clap(), t + q * b, .5, wet=.45)
            m.add(snare(150, .22), t + q * b, .32, wet=.35)
        if bar % 4 == 0:
            m.add(crash(2.8), t, .35, wet=.5)
            m.add(timpani(38), t, .8, wet=.4)
        root = [38, 38, 34, 36][bar // 2 % 4]
        m.add(saw(root, 4 * b, .1, 5, 40, 520, .05, .2), t, .42, wet=.15)
        m.add(pad([root + 12, root + 19, root + 24], 4 * b, 1200), t, .20, wet=.4)
    call = [(62, 1), (62, .5), (65, .5), (69, 2), (67, .75), (65, .75), (64, .5), (62, 2),
            (58, 1), (62, .5), (65, .5), (70, 2), (67, 1), (64, 1), (67, 2)]
    answer = [(74, 1), (72, .5), (70, .5), (69, 2), (70, .75), (69, .75), (67, .5), (65, 2),
              (70, 1), (69, .5), (67, .5), (65, 1), (62, 1), (64, 1), (67, 1), (69, 2)]
    for at, line, gain in ((0, call, .34), (16, call, .34), (32, answer, .34), (48, call, .36)):
        play(m, b, line, lambda n, l: brass(n, l * .95, .9), at, gain, -.15, .5)
        play(m, b, line, lambda n, l: brass(n - 12, l * .95, .5), at, gain * .8, .2, .5)
    play(m, b, answer, lambda n, l: brass(n, l * .95, .9), 48, .20, .4, .5)
    return m.done(2.4, 4200, .6)


def agir():
    bpm, bars = 140, 20
    b = 60 / bpm
    m = Mix(bars * 4 * b)
    s, c, k = snare(200, .2), clap(), kick(44, 1, .26)
    roots = [38, 38, 34, 36]
    r = np.random.default_rng(12)
    for bar in range(bars):
        t = bar * 4 * b
        root = roots[bar // 2 % 4]
        hits = ((0, 1.4), (1.5, .9), (2.75, 1.2)) if bar % 2 == 0 else ((0, .7), (.75, .7), (1.5, 1.2), (3.25, .7))
        for i, (q, l) in enumerate(hits):
            m.add(bass808(root - 2 + 2, l * b, 5 if bar % 4 == 3 and i == 3 else 0), t + q * b, .85, wet=.02)
            m.add(k, t + q * b, .7, wet=.02)
        m.add(s, t + 2 * b, .55, wet=.25)
        m.add(c, t + 2 * b, .6, wet=.35)
        i = 0.
        while i < 4:
            step = .5 if r.random() < .55 else .25
            if r.random() < .22:
                for j in range(4):
                    m.add(hat(seed=5 + j), t + (i + j * step / 4) * b, .12 + .03 * j, .35, .05)
            else:
                m.add(hat(), t + i * b, .2, .2, .05)
            i += step
        if bar % 4 == 3:
            m.add(hat(True), t + 3.5 * b, .22, -.2, .1)
        m.add(pad([root + 24, root + 27 if root != 36 else root + 28, root + 31], 4 * b, 1100), t, .20, wet=.5)
        if bar % 8 == 0:
            m.add(crash(2.6), t, .28, wet=.5)
    line = [(74, .5), (77, .5), (81, 1), (79, .5), (77, .5), (76, 1), (74, 1), (69, 1), (72, 1), (74, 1),
            (70, .5), (74, .5), (77, 1), (76, .5), (74, .5), (70, 1), (72, .5), (76, .5), (79, 1), (77, .5), (76, .5), (72, 1)]
    other = [(86, 1.5), (81, .5), (84, 1), (82, 1), (81, 2), (77, 1), (79, 1), (82, 1.5), (81, .5), (77, 1), (74, 1), (76, 1), (79, 1), (84, 2)]
    for turn in range(5):
        play(m, b, line, lambda n, l: bell(n, l * b + .9), turn * 16, .24, -.2, .5)
        play(m, b, [(n - 12, l) for n, l in line], lambda n, l: pluck(n, 1.1, .4), turn * 16, .20, .3, .4)
        if turn % 2:
            play(m, b, other, lambda n, l: saw(n - 12, l * .9, .1, 5, 250, 3600, .02, .1), turn * 16, .15, .1, .55)
    return m.done(2., 6000)


def piksel():
    bpm, bars = 150, 24
    b = 60 / bpm
    m = Mix(bars * 4 * b)
    chords = [[60, 64, 67], [55, 59, 62], [57, 60, 64], [53, 57, 60]]
    r = np.random.default_rng(13)
    for bar in range(bars):
        t = bar * 4 * b
        chord = chords[bar % 4]
        for i in range(8):
            m.add(square(chord[0] - 24 + (12 if i % 2 else 0), b * .4, .5), t + i * b / 2, .28, wet=.02)
        for i in range(16):
            m.add(square(chord[i % 3] + 12 + (12 if i % 4 == 3 else 0), b * .22, .25), t + i * b / 4, .11, .4 * (-1) ** i, .1)
        for q in range(4):
            if q % 2 == 0:
                m.add(kick(52, .6, .2), t + q * b, .8, wet=0)
            else:
                n = np.repeat(r.uniform(-1, 1, 900), 7)
                m.add(n * np.exp(-np.arange(len(n)) / SR / .05), t + q * b, .32, wet=.05)
            m.add(np.repeat(r.uniform(-1, 1, 700), 2) * np.exp(-np.arange(1400) / SR / .012), t + (q + .5) * b, .16, .2, 0)
    a = [(79, .5), (76, .5), (72, .5), (76, .5), (79, 1), (84, 1), (83, .5), (79, .5), (74, .5), (79, .5), (83, 1), (86, 1),
         (84, .5), (81, .5), (76, .5), (81, .5), (84, 1), (88, 1), (86, .75), (84, .75), (81, .5), (77, 1), (81, 1)]
    c = [(84, 1), (88, .5), (86, .5), (84, .5), (79, 1.5), (83, 1), (86, .5), (84, .5), (83, .5), (74, 1.5),
         (81, 1), (84, .5), (83, .5), (81, .5), (76, 1.5), (77, .5), (81, .5), (84, .5), (89, .5), (88, 1), (86, 1)]
    for turn, line in enumerate((a, a, c, a, c, a)):
        play(m, b, line, lambda n, l: square(n, l * .9, .5, .03, .008), turn * 16, .24, 0, .12)
        if turn > 1:
            play(m, b, line, lambda n, l: square(n - 5 if (n - 5) % 12 in (0, 2, 4, 5, 7, 9, 11) else n - 4, l * .9, .125, .03), turn * 16, .10, -.35, .12)
    return m.done(.5, 9000, .3)


# --- Bomba

def siren():
    """Kurmalı siren: ağır ağır yükselir, tepede dalgalanır. 12 saniye, istenince kısılarak susturulur."""
    t = secs(12)
    m = Mix(12)
    for start, base, pan, gain in ((0, 1., -.35, .6), (.55, .944, .45, .42)):
        x = np.clip(t - start, 0, None)
        rise = 1 - np.exp(-x / 1.15)
        f = base * (130 + 330 * rise + 55 * np.sin(2 * np.pi * x / 4.2 - 1) * np.clip(x / 3 - .6, 0, 1))
        phase = 2 * np.pi * np.cumsum(f) / SR
        tone = sum(np.sin(k * phase + k) / k ** 1.15 for k in range(1, 9))
        tone = drive(tone * .8, 1.5) * np.clip(x / .5, 0, 1) * (.86 + .14 * np.sin(phase / 12))
        m.add(band(tone, 170, 2600), 0, gain, pan, .5)
    return m.done(3.2, 2600, .9, 1.4, False)


def dusus():
    """Düşen bombanın ıslığı ve rüzgârı; 5 saniyenin sonunda kesilir."""
    t = secs(5)
    r = np.random.default_rng(21)
    part = t / 5
    f = 1500 - 1080 * part ** 1.25 + 9 * np.sin(2 * np.pi * 7 * t)
    phase = 2 * np.pi * np.cumsum(f) / SR
    x = (np.sin(phase) + .35 * np.sin(2.01 * phase) + .18 * np.sin(3.02 * phase)) * (.12 + .88 * part ** 1.6)
    wind = band(r.normal(size=len(t)), 160, 1300) * part ** 1.8 * 1.5
    m = Mix(5)
    m.add(x * .5 + wind, 0, .7, 0, .3)
    out = m.done(1.4, 4000, .5, 1.3, False)
    return out * (np.clip(t / .8, 0, 1) * np.clip((5 - t) / .03, 0, 1))[:, None]


def patlama():
    """Önce çatırtı, sonra göğüsten gelen dip ses, uzun gümbürtü ve dönüp gelen yankılar. 11 saniye."""
    n = 11
    t = secs(n)
    m = Mix(n)
    r = np.random.default_rng(22)
    crack = band(r.normal(size=len(t)), 300, 9000) * (np.exp(-t / .05) + .35 * np.exp(-t / .4))
    m.add(crack, 0, .95, 0, .5)
    f = 26 + 74 * np.exp(-t / .28)
    m.add(drive(np.sin(2 * np.pi * np.cumsum(f) / SR) * 2, 1.7) * np.exp(-t / 1.9), .01, 1.1, 0, .1)
    for side in (-1, 1):
        rumble = band(r.normal(size=len(t)), 22, 170, 1.6)
        slow = np.interp(t, np.arange(0, n + 1, .16), r.uniform(.45, 1, len(np.arange(0, n + 1, .16))))
        m.add(rumble / rumble.std() * slow * np.clip(t / .08, 0, 1) * np.exp(-t / 3.4), .02, .55, side * .8, .2)
        roar = band(r.normal(size=len(t)), 120, 900, 1.4)
        m.add(roar / roar.std() * np.interp(t, np.arange(0, n + 1, .1), r.uniform(.3, 1, len(np.arange(0, n + 1, .1)))) * np.exp(-t / 1.7), .05, .26, side * .6, .35)
    for at, g, pan in ((1.1, .4, -.7), (1.9, .3, .7), (2.9, .2, -.4)):
        echo = band(crack, None, 700 / (1 + at * .4))
        m.add(echo[:int(3 * SR)], at, g * 3, pan, .8)
    out = m.done(3.6, 1800, .8, 2.2, False)
    return out * np.clip((n - t) / 2.5, 0, 1)[:, None]


def dalga():
    """Şok dalgasının kameraya vurması: üfleme, tok darbe, savrulan taş. 4 saniye."""
    t = secs(4)
    r = np.random.default_rng(23)
    m = Mix(4)
    blow = band(r.normal(size=len(t)), 90, 2600)
    shape = np.where(t < .35, (t / .35) ** 3, np.exp(-(t - .35) / .55))
    m.add(blow / blow.std() * shape * .5, 0, .6, 0, .3)
    hit = secs(1.6)
    m.add(drive(np.sin(2 * np.pi * np.cumsum(38 + 90 * np.exp(-hit / .05)) / SR) * 1.8, 1.5) * np.exp(-hit / .38), .33, 1., 0, .15)
    for _ in range(60):
        at = .4 + r.exponential(.7)
        if at < 3.7:
            q = secs(.09)
            stone = band(r.normal(size=len(q)), 500, r.uniform(1800, 5200)) * np.exp(-q / r.uniform(.006, .02))
            m.add(stone, at, .5 * np.exp(-at * .6), r.uniform(-.9, .9), .3)
    out = m.done(1.8, 3000, .5, 1.6, False)
    return out * np.clip((4 - t) / 1., 0, 1)[:, None]


MUSIC = {"zafer": zafer, "neon": neon, "dokuzlu": dokuzlu, "davul": davul_, "agir": agir, "piksel": piksel}
EFFECTS = {"siren": siren, "dusus": dusus, "patlama": patlama, "dalga": dalga}


def write(name):
    x = (MUSIC | EFFECTS)[name]()
    OUT.mkdir(parents=True, exist_ok=True)
    data = (np.clip(x, -1, 1) * 32767).astype("<i2").tobytes()
    subprocess.run(["ffmpeg", "-v", "error", "-y", "-f", "s16le", "-ar", str(SR), "-ac", "2", "-i", "-", "-c:a", "libvorbis", "-q:a", "3.5" if name in MUSIC else "4",
                    "-map_metadata", "-1", "-fflags", "+bitexact", "-flags:a", "+bitexact", str(OUT / f"{name}.ogg")], input=data, check=True)
    return f"{name}: {len(x) / SR:.2f} sn, tepe {np.abs(x).max():.2f}, ortalama {20 * np.log10(np.sqrt((x ** 2).mean())):.1f} dB"


if __name__ == "__main__":
    names = sys.argv[1:] or [*MUSIC, *EFFECTS]
    with ProcessPoolExecutor(4) as pool:
        for line in pool.map(write, names):
            print(line)
