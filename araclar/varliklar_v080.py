#!/usr/bin/env python3
"""0.8.0 Görsel varlık üreticisi: Modern taktik zırhlar, CS2 beyaz sis parçacıkları, Resim Panosu dokusu."""
import os
import struct
import zlib
import numpy as np

ASSETS = os.path.join(os.path.dirname(__file__), '..', 'src', 'main', 'resources', 'assets', 'kulesavasi')


def save_png(path, rgba):
    """Saf Python + zlib RGBA PNG yazıcı (harici PIL gerektirmez)."""
    os.makedirs(os.path.dirname(path), exist_ok=True)
    h, w, _ = rgba.shape
    raw = b''.join(b'\x00' + rgba[y].astype(np.uint8).tobytes() for y in range(h))

    def chunk(tag, data):
        return struct.pack('>I', len(data)) + tag + data + struct.pack('>I', zlib.crc32(tag + data) & 0xffffffff)

    ihdr = struct.pack('>IIBBBBB', w, h, 8, 6, 0, 0, 0)
    png = b'\x89PNG\r\n\x1a\n' + chunk(b'IHDR', ihdr) + chunk(b'IDAT', zlib.compress(raw, 9)) + chunk(b'IEND', b'')
    with open(path, 'wb') as f:
        f.write(png)


def rect(img, x0, y0, x1, y1, col):
    img[max(0, y0):min(img.shape[0], y1), max(0, x0):min(img.shape[1], x1)] = col


def make_white_smoke_particles():
    """4 adet yumuşak, kabarık, CS2 tarzı 64x64 RGBA beyaz-gri sis bulutu dokusu."""
    rng = np.random.default_rng(2026)
    for idx in range(4):
        size = 64
        yy, xx = np.mgrid[0:size, 0:size].astype(np.float32)
        cx, cy = size * 0.5, size * 0.5
        acc = np.zeros((size, size), dtype=np.float32)
        # 7 örtüşen kabarık bulut lobu
        for _ in range(7):
            ox = cx + rng.uniform(-12, 12)
            oy = cy + rng.uniform(-12, 12)
            rad = rng.uniform(13, 21)
            d = np.sqrt((xx - ox) ** 2 + (yy - oy) ** 2) / rad
            lobe = np.clip(1.0 - d * d, 0.0, 1.0) ** 1.65
            acc = np.maximum(acc, lobe * rng.uniform(0.75, 1.0))
        # Kenar yumuşatma maskesi
        edge = np.clip(1.0 - (np.sqrt((xx - cx) ** 2 + (yy - cy) ** 2) / (size * 0.48)) ** 2.4, 0.0, 1.0)
        alpha = np.clip(acc * edge * 1.15, 0.0, 1.0)
        # Üstte parlak beyaz, altta hafif soğuk gri gölgeleme (hacim hissi)
        shade = np.clip(0.96 - (yy / size) * 0.14 + (acc - 0.5) * 0.08, 0.78, 1.0)
        rgba = np.zeros((size, size, 4), dtype=np.uint8)
        rgba[..., 0] = (shade * 246).astype(np.uint8)
        rgba[..., 1] = (shade * 249).astype(np.uint8)
        rgba[..., 2] = (shade * 255).astype(np.uint8)
        rgba[..., 3] = (alpha * 235).astype(np.uint8)
        save_png(os.path.join(ASSETS, 'textures', 'particle', f'white_smoke_{idx}.png'), rgba)


def make_modern_tactical_armor():
    """Modern taktik askeri zırh dokuları (plaka taşıyıcı yelek, MOLLE cepler, vizörlü kask, dizlik, bot)."""
    # --- 1. Humanoid layer 1 (helmet, chestplate, boots): 64x32
    # team.png: boyanabilir taban (beyaz/gri tonlar takım rengine boyanır)
    base = np.zeros((32, 64, 4), dtype=np.uint8)
    trim = np.zeros((32, 64, 4), dtype=np.uint8)

    # Kask (0..32, 0..16): takım renginde modern taktik kabuk + raylar + koyu vizör
    rect(base, 0, 0, 32, 16, (215, 220, 226, 255))
    # Kask üst dikiş ve yan raylar (trim)
    rect(trim, 8, 8, 16, 12, (28, 34, 42, 255))   # ön koyu taktik vizör
    rect(trim, 9, 9, 15, 11, (48, 86, 118, 255))  # vizör cam yansıması
    rect(trim, 11, 6, 13, 8, (55, 60, 68, 255))   # NVG bağlantı yuvası
    rect(trim, 2, 10, 6, 12, (45, 50, 58, 255))   # sağ yan taktik ray
    rect(trim, 18, 10, 22, 12, (45, 50, 58, 255)) # sol yan taktik ray

    # Göğüs plaka taşıyıcı yelek (16..40, 16..32)
    rect(base, 16, 16, 40, 32, (200, 206, 214, 255))
    # Koyu karbon plaka + MOLLE şeritleri + 3 şarjör cebi (ön: x=20..28, y=20..32)
    rect(trim, 20, 20, 28, 31, (44, 50, 58, 255))
    for py in (22, 24, 26):
        rect(trim, 21, py, 27, py + 1, (68, 76, 86, 255))  # MOLLE kayışları
    for px in (20, 23, 26):
        rect(trim, px, 27, px + 2, 31, (56, 62, 70, 255))  # şarjör cepleri
    # Arka plaka (x=32..40, y=20..32)
    rect(trim, 33, 21, 39, 30, (44, 50, 58, 255))
    rect(trim, 34, 23, 38, 28, (64, 72, 82, 255))
    # Omuz askıları
    rect(trim, 21, 16, 23, 20, (38, 44, 52, 255))
    rect(trim, 25, 16, 27, 20, (38, 44, 52, 255))

    # Kollar / omuzluklar (40..56, 16..32)
    rect(base, 40, 16, 56, 32, (195, 202, 210, 255))
    rect(trim, 40, 20, 56, 24, (50, 56, 66, 255))  # taktik omuz koruyucu
    rect(trim, 40, 27, 56, 30, (40, 46, 54, 255))  # dirseklik / bilek bandı

    # Taktik savaş botları (0..16, 16..32)
    rect(base, 0, 24, 16, 32, (180, 186, 194, 255))
    rect(trim, 0, 26, 16, 32, (34, 38, 44, 255))   # güçlendirilmiş siyah bot
    rect(trim, 0, 30, 16, 32, (22, 25, 30, 255))   # kalın taban

    save_png(os.path.join(ASSETS, 'textures', 'entity', 'equipment', 'humanoid', 'team.png'), base)
    save_png(os.path.join(ASSETS, 'textures', 'entity', 'equipment', 'humanoid', 'team_trim.png'), trim)

    # --- 2. Humanoid leggings (pantolon + taktik kemer + dizlikler): 64x32
    leg_base = np.zeros((32, 64, 4), dtype=np.uint8)
    leg_trim = np.zeros((32, 64, 4), dtype=np.uint8)
    rect(leg_base, 0, 16, 16, 32, (192, 198, 206, 255))
    rect(leg_base, 16, 24, 40, 32, (192, 198, 206, 255))
    # Taktik kemer ve toka
    rect(leg_trim, 16, 26, 40, 29, (38, 43, 50, 255))
    rect(leg_trim, 23, 26, 25, 29, (120, 128, 138, 255))
    # Güçlendirilmiş dizlikler ve kargo cepleri
    rect(leg_trim, 4, 23, 8, 27, (42, 48, 56, 255))
    rect(leg_trim, 0, 20, 4, 24, (54, 60, 70, 255))
    rect(leg_trim, 8, 20, 12, 24, (54, 60, 70, 255))

    save_png(os.path.join(ASSETS, 'textures', 'entity', 'equipment', 'humanoid_leggings', 'team.png'), leg_base)
    save_png(os.path.join(ASSETS, 'textures', 'entity', 'equipment', 'humanoid_leggings', 'team_trim.png'), leg_trim)


def make_image_frame_placeholder():
    """Resim Panosu boş/yükleniyor placeholder dokusu (64x64)."""
    img = np.zeros((64, 64, 4), dtype=np.uint8)
    rect(img, 0, 0, 64, 64, (28, 34, 42, 255))
    rect(img, 3, 3, 61, 61, (40, 48, 60, 255))
    rect(img, 6, 6, 58, 58, (22, 27, 34, 255))
    # Ortada stilize dağ + güneş fotoğraf ikonu
    rect(img, 18, 18, 25, 25, (235, 195, 78, 255))
    for i in range(22):
        rect(img, 14 + i, 46 - i // 2, 16 + i, 48, (72, 142, 184, 255))
    for i in range(18):
        rect(img, 30 + i, 46 - (18 - abs(i - 9)), 32 + i, 48, (96, 178, 212, 255))
    save_png(os.path.join(ASSETS, 'textures', 'block', 'image_frame_empty.png'), img)


if __name__ == '__main__':
    make_white_smoke_particles()
    make_modern_tactical_armor()
    make_image_frame_placeholder()
    print("Generated white smoke particles, modern tactical armor textures, and image frame placeholder.")
