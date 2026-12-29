#!/usr/bin/env python3
"""
Bomba, isabet ve zırh sesleri. Silahların kendi sesleri 0.10.0'dan beri tools/silah/ses.py ile üretilir.
Generates punchy, multi-layered .ogg audio files using Python 3 stdlib + ffmpeg (libvorbis).
"""
import json
import math
import os
import random
import struct
import subprocess
import tempfile
import wave

SR = 44100
ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SOUNDS_DIR = os.path.join(ROOT, "src/main/resources/assets/kulesavasi/sounds")
GUN_DIR = os.path.join(SOUNDS_DIR, "gun")
SOUNDS_JSON = os.path.join(ROOT, "src/main/resources/assets/kulesavasi/sounds.json")

os.makedirs(GUN_DIR, exist_ok=True)


def clamp(v):
    return max(-0.98, min(0.98, v))


def lowpass(samples, cutoff_hz):
    rc = 1.0 / (2.0 * math.pi * cutoff_hz)
    dt = 1.0 / SR
    alpha = dt / (rc + dt)
    out = [0.0] * len(samples)
    y = 0.0
    for i, x in enumerate(samples):
        y = y + alpha * (x - y)
        out[i] = y
    return out


def highpass(samples, cutoff_hz):
    rc = 1.0 / (2.0 * math.pi * cutoff_hz)
    dt = 1.0 / SR
    alpha = rc / (rc + dt)
    out = [0.0] * len(samples)
    y = 0.0
    px = 0.0
    for i, x in enumerate(samples):
        y = alpha * (y + x - px)
        out[i] = y
        px = x
    return out


def soft_clip(samples, drive=1.6):
    return [math.tanh(x * drive) / math.tanh(drive) for x in samples]


def normalize(samples, peak=0.92):
    m = max((abs(x) for x in samples), default=1.0)
    if m < 1e-6:
        return samples
    s = peak / m
    return [clamp(x * s) for x in samples]


def write_ogg(rel_path, samples):
    samples = normalize(samples, 0.92)
    out_path = os.path.join(SOUNDS_DIR, rel_path + ".ogg")
    os.makedirs(os.path.dirname(out_path), exist_ok=True)
    with tempfile.NamedTemporaryFile(suffix=".wav", delete=False) as tf:
        wav_path = tf.name
    try:
        with wave.open(wav_path, "wb") as wf:
            wf.setnchannels(1)
            wf.setsampwidth(2)
            wf.setframerate(SR)
            raw = bytearray()
            for s in samples:
                raw.extend(struct.pack("<h", int(clamp(s) * 32767)))
            wf.writeframes(raw)
        subprocess.run(
            ["ffmpeg", "-y", "-loglevel", "error", "-i", wav_path, "-c:a", "libvorbis", "-q:a", "5", out_path],
            check=True,
        )
    finally:
        if os.path.exists(wav_path):
            os.remove(wav_path)


def synth_gunshot(duration, punch_hz, punch_end_hz, crack_decay, body_decay, tail_decay, mech_hz, seed, drive=2.2, crack_gain=0.95, body_gain=0.85, tail_gain=0.35):
    rng = random.Random(seed)
    n = int(SR * duration)
    crack = [0.0] * n
    body = [0.0] * n
    tail = [0.0] * n
    phase = 0.0
    for i in range(n):
        t = i / SR
        noise = rng.uniform(-1.0, 1.0)
        # Supersonic crack transient (first 15ms)
        c_env = math.exp(-t / crack_decay)
        crack[i] = noise * c_env * crack_gain
        # Low-end punch sweep
        freq = punch_end_hz + (punch_hz - punch_end_hz) * math.exp(-t / 0.028)
        phase += 2.0 * math.pi * freq / SR
        b_env = math.exp(-t / body_decay)
        body[i] = (math.sin(phase) * 0.7 + noise * 0.35) * b_env * body_gain
        # Tail reverb/echo
        t_env = math.exp(-t / tail_decay) * (1.0 - math.exp(-t / 0.012))
        tail[i] = noise * t_env * tail_gain
    crack_f = highpass(crack, 1400)
    body_f = lowpass(body, 650)
    tail_f = lowpass(tail, 1100)
    out = [0.0] * n
    # Metallic bolt snap ~18ms in
    mech_start = int(0.016 * SR)
    for i in range(n):
        t = i / SR
        m = 0.0
        if i >= mech_start:
            mt = (i - mech_start) / SR
            m = math.sin(2.0 * math.pi * mech_hz * mt) * math.exp(-mt / 0.012) * 0.22
        out[i] = crack_f[i] + body_f[i] + tail_f[i] + m
    return soft_clip(out, drive)


def synth_suppressed(duration, base_hz, seed):
    rng = random.Random(seed)
    n = int(SR * duration)
    raw = [0.0] * n
    for i in range(n):
        t = i / SR
        noise = rng.uniform(-1.0, 1.0)
        puff = noise * math.exp(-t / 0.022) * 0.75
        thump = math.sin(2.0 * math.pi * (base_hz + 80 * math.exp(-t / 0.015)) * t) * math.exp(-t / 0.030) * 0.65
        bolt = math.sin(2.0 * math.pi * 2400 * t) * math.exp(-max(0.0, t - 0.012) / 0.008) * (0.28 if t >= 0.012 else 0.0)
        raw[i] = puff + thump + bolt
    return soft_clip(lowpass(raw, 2800), 1.5)


def synth_distant(duration, low_hz, decay, seed):
    rng = random.Random(seed)
    n = int(SR * duration)
    raw = [0.0] * n
    for i in range(n):
        t = i / SR
        env = math.exp(-t / decay) * (1.0 - math.exp(-t / 0.018))
        n1 = rng.uniform(-1.0, 1.0)
        boom = math.sin(2.0 * math.pi * low_hz * t) * math.exp(-t / (decay * 0.45)) * 0.5
        raw[i] = (n1 * 0.75 + boom) * env
    return lowpass(raw, 520)


def synth_click(duration, freqs, decay, seed, noise_amt=0.35):
    rng = random.Random(seed)
    n = int(SR * duration)
    out = [0.0] * n
    for i in range(n):
        t = i / SR
        env = math.exp(-t / decay)
        s = rng.uniform(-1.0, 1.0) * noise_amt
        for f, amp in freqs:
            s += math.sin(2.0 * math.pi * f * t) * amp
        out[i] = s * env
    return soft_clip(out, 1.4)


def synth_multi_click(duration, events, seed):
    rng = random.Random(seed)
    n = int(SR * duration)
    out = [0.0] * n
    for start_s, freqs, decay, gain, n_amt in events:
        s0 = int(start_s * SR)
        for i in range(s0, n):
            t = (i - s0) / SR
            if t > decay * 7:
                break
            env = math.exp(-t / decay)
            val = rng.uniform(-1.0, 1.0) * n_amt
            for f, amp in freqs:
                val += math.sin(2.0 * math.pi * f * t) * amp
            out[i] += val * env * gain
    return soft_clip(out, 1.4)


def synth_rpg(seed):
    rng = random.Random(seed)
    n = int(SR * 0.85)
    out = [0.0] * n
    for i in range(n):
        t = i / SR
        # Ignition pop + sustained rocket motor whoosh
        pop = math.sin(2.0 * math.pi * (140 * math.exp(-t / 0.04) + 55) * t) * math.exp(-t / 0.09) * 0.9
        whoosh = rng.uniform(-1.0, 1.0) * math.exp(-t / 0.42) * (1.0 - math.exp(-t / 0.02)) * 0.75
        out[i] = pop + whoosh
    return soft_clip(lowpass(out, 2200), 1.8)


def synth_flash_ring(seed):
    n = int(SR * 2.2)
    out = [0.0] * n
    for i in range(n):
        t = i / SR
        env = math.exp(-t / 0.95) * (1.0 - math.exp(-t / 0.02))
        s = (math.sin(2.0 * math.pi * 4180 * t) * 0.65 + math.sin(2.0 * math.pi * 4192 * t) * 0.35)
        out[i] = s * env * 0.55
    return out


def synth_smoke_hiss(seed):
    rng = random.Random(seed)
    n = int(SR * 1.4)
    raw = [rng.uniform(-1.0, 1.0) * math.exp(-i / (SR * 0.75)) * (1.0 - math.exp(-i / (SR * 0.05))) for i in range(n)]
    return highpass(lowpass(raw, 4800), 900)


def synth_glass_shatter(seed):
    rng = random.Random(seed)
    n = int(SR * 0.55)
    out = [0.0] * n
    for k in range(18):
        start = int(rng.uniform(0.0, 0.14) * SR)
        f = rng.uniform(2200, 6800)
        dec = rng.uniform(0.02, 0.09)
        for i in range(start, n):
            t = (i - start) / SR
            if t > dec * 6:
                break
            out[i] += math.sin(2.0 * math.pi * f * t) * math.exp(-t / dec) * 0.25
    for i in range(n):
        t = i / SR
        out[i] += rng.uniform(-1.0, 1.0) * math.exp(-t / 0.16) * 0.45
    return soft_clip(out, 1.5)


def synth_armor_plate(seed):
    # Tactical Velcro zip + ceramic plate thud
    rng = random.Random(seed)
    n = int(SR * 0.55)
    out = [0.0] * n
    for i in range(n):
        t = i / SR
        if t < 0.22:
            # Zip friction
            mod = 0.5 + 0.5 * math.sin(2.0 * math.pi * 65 * t)
            out[i] += rng.uniform(-1.0, 1.0) * mod * 0.35
        if t >= 0.24:
            dt = t - 0.24
            # Solid ceramic plate seat thump
            out[i] += math.sin(2.0 * math.pi * (160 * math.exp(-dt / 0.03) + 65) * dt) * math.exp(-dt / 0.055) * 0.9
            out[i] += math.sin(2.0 * math.pi * 920 * dt) * math.exp(-dt / 0.018) * 0.3
    return soft_clip(out, 1.4)


def main():
    print("Generating Kule Savasi v0.9.0 layered sound suite...")
    # Close gunshots (per caliber)
    # Silah atışları, mekanizma, kovan ve çarpma sesleri: tools/silah/ses.py
    write_ogg("gun/grenade_pin", synth_multi_click(0.24, [(0.0, [(3200, 0.6), (4800, 0.4)], 0.02, 0.75, 0.15), (0.07, [(2400, 0.5)], 0.03, 0.6, 0.2)], 501))
    write_ogg("gun/grenade_bounce", synth_click(0.14, [(820, 0.6), (1680, 0.45), (2900, 0.25)], 0.024, 502, 0.2))
    write_ogg("gun/flash_bang", synth_gunshot(0.55, 290, 65, 0.012, 0.085, 0.24, 3400, 503, 2.7, 1.2, 0.9, 0.45))
    write_ogg("gun/flash_ring", synth_flash_ring(504))
    write_ogg("gun/molotov_shatter", synth_glass_shatter(505))
    write_ogg("gun/smoke_hiss", synth_smoke_hiss(506))
    write_ogg("gun/armor_plate", synth_armor_plate(507))

    # CoD Hitmarkers
    write_ogg("gun/hit_body", synth_click(0.08, [(1950, 0.7), (3200, 0.5)], 0.010, 601, 0.2))
    write_ogg("gun/hit_shield_break", synth_multi_click(0.26, [(0.0, [(1400, 0.6), (2600, 0.6), (4200, 0.4)], 0.04, 0.9, 0.35), (0.05, [(3800, 0.5), (5200, 0.4)], 0.06, 0.7, 0.2)], 602))
    write_ogg("gun/hit_headshot", synth_multi_click(0.16, [(0.0, [(3450, 0.8), (5120, 0.6)], 0.022, 1.0, 0.1), (0.025, [(4100, 0.6)], 0.035, 0.8, 0.05)], 603))
    write_ogg("gun/hit_kill", synth_multi_click(0.20, [(0.0, [(2200, 0.7), (3300, 0.5)], 0.025, 0.9, 0.1), (0.045, [(2950, 0.75), (4400, 0.45)], 0.045, 0.95, 0.05)], 604))

    print("Bitti. sounds.json tools/silah/ses.py ile yazılır.")


if __name__ == "__main__":
    main()
