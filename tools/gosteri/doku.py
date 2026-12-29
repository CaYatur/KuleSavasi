"""Raunt sonu gösterisinin dokuları. Hepsi burada hesapla üretilir, hazır görsel kullanılmaz.

    python3 tools/gosteri/doku.py
"""
import math
import pathlib

import numpy as np
from PIL import Image, ImageDraw, ImageFilter

OUT = pathlib.Path(__file__).parents[2] / "src/main/resources/assets/kulesavasi/textures/gosteri"


def save(name, image, blur=True):
    OUT.mkdir(parents=True, exist_ok=True)
    image.save(OUT / f"{name}.png", optimize=True)
    if blur:
        (OUT / f"{name}.png.mcmeta").write_text('{\n  "texture": {\n    "blur": true,\n    "clamp": true\n  }\n}\n')


def noise(size, cells, random):
    grid = random.random((cells + 1, cells + 1))
    at = np.linspace(0, cells, size, endpoint=False)
    i = at.astype(int)
    f = at - i
    f = f * f * (3 - 2 * f)
    top = grid[np.ix_(i, i)] * (1 - f) + grid[np.ix_(i, i + 1)] * f
    low = grid[np.ix_(i + 1, i)] * (1 - f) + grid[np.ix_(i + 1, i + 1)] * f
    return top * (1 - f[:, None]) + low * f[:, None]


def puff(size, seed):
    """Üst üste binen toplardan karnabahar biçimli bir topak; kabartısından ışıklandırılır."""
    random = np.random.default_rng(seed)
    y, x = (np.mgrid[0:size, 0:size] + .5) / size * 2 - 1
    height = np.zeros((size, size))
    for i in range(46):
        ring = math.sqrt(random.random()) * .56
        turn = random.random() * math.tau
        r = .17 + .23 * random.random() * (1.25 - ring)
        d2 = ((x - math.cos(turn) * ring) ** 2 + (y - math.sin(turn) * ring) ** 2) / r ** 2
        bump = np.sqrt(np.clip(1 - d2, 0, 1)) * r + .5 * math.sqrt(max(0, 1 - ring ** 2 * 1.6))
        height = np.maximum(height, np.where(d2 < 1, bump, 0))
    fine = noise(size, 9, random) * .55 + noise(size, 19, random) * .3 + noise(size, 37, random) * .15
    height = height + (fine - .5) * .13
    soft = np.asarray(Image.fromarray((np.clip(height, 0, 1.2) / 1.2 * 255).astype("uint8")).filter(ImageFilter.GaussianBlur(size / 90)), float) / 255
    gy, gx = np.gradient(soft * size * .42)
    light = (-gx * -.35 + -gy * -.85 + .75) / np.sqrt(gx ** 2 + gy ** 2 + 1)
    shade = np.clip(.60 + .36 * light + (soft - .45) * .34, .32, 1)
    radius = np.sqrt(x ** 2 + y ** 2)
    edge = np.clip((height - .10) / .5, 0, 1) * np.clip((1 - radius) / .3, 0, 1)
    alpha = edge * (.8 + .4 * fine)
    value = (np.clip(shade, 0, 1) * 255).astype("uint8")
    return np.dstack([value, value, value, (np.clip(alpha, 0, 1) * 255).astype("uint8")])


def flame(cell):
    """Aynı topağın ateş hâli: aydınlık yer akkor, girintiler koyu kızıl."""
    level = np.clip((cell[..., 0] / 255. - .5) / .42, 0, 1)
    out = cell.astype(float)
    for k, (low, middle) in enumerate(((.62, 1.), (.16, .72), (.05, .42))):
        out[..., k] = 255 * np.where(level < .5, low + (middle - low) * level * 2, middle + (1 - middle) * (level * 2 - 1))
    return np.clip(out, 0, 255).astype("uint8")


def smoke():
    cell = 160
    sheet = np.zeros((cell * 2, cell * 4, 4), "uint8")
    for i in range(8):
        sheet[i // 4 * cell:(i // 4 + 1) * cell, i % 4 * cell:(i % 4 + 1) * cell] = flame(puff(cell, 40 + i)) if i > 3 else puff(cell, 40 + i)
    # Saydam yerin rengi de beyaz kalsın ki yumuşatmada koyu kenar çıkmasın
    sheet[:cell, :, :3][sheet[:cell, :, 3] == 0] = 200
    sheet[cell:, :, :3][sheet[cell:, :, 3] == 0] = (220, 90, 30)
    save("duman", Image.fromarray(sheet, "RGBA"))


def white(alpha):
    a = (np.clip(alpha, 0, 1) * 255).astype("uint8")
    return Image.fromarray(np.dstack([np.full_like(a, 255)] * 3 + [a]), "RGBA")


def lights():
    cell = 128
    big = cell * 4
    y, x = (np.mgrid[0:cell, 0:cell] + .5) / cell * 2 - 1
    r = np.sqrt(x ** 2 + y ** 2)
    parts = {0: white(np.clip(1 - r, 0, 1) ** 2.1)}
    up = (1 - y) / 2
    parts[1] = white((1 - up) ** 1.25 * np.clip((1 - np.abs(x)) / .55, 0, 1) ** 1.3)
    parts[5] = white(np.exp(-((r - .8) / .07) ** 2))

    def drawn(paint):
        image = Image.new("RGBA", (big, big), (255, 255, 255, 0))
        paint(ImageDraw.Draw(image))
        return image.resize((cell, cell), Image.LANCZOS)

    def trefoil(d):
        c = big / 2
        d.ellipse([c - 250, c - 250, c + 250, c + 250], fill=(24, 22, 18, 255))
        d.ellipse([c - 236, c - 236, c + 236, c + 236], fill=(242, 200, 30, 255))
        for k in range(3):
            d.pieslice([c - 205, c - 205, c + 205, c + 205], 60 + k * 120 - 90 - 30 + 30, 120 + k * 120 - 90 + 30 - 30, fill=(24, 22, 18, 255))
        d.ellipse([c - 66, c - 66, c + 66, c + 66], fill=(242, 200, 30, 255))
        d.ellipse([c - 42, c - 42, c + 42, c + 42], fill=(24, 22, 18, 255))

    def star(d):
        c = big / 2
        points = []
        for k in range(10):
            a = -math.pi / 2 + k * math.pi / 5
            q = 235 if k % 2 == 0 else 100
            points.append((c + math.cos(a) * q, c + 12 + math.sin(a) * q))
        d.polygon(points, fill=(255, 255, 255, 255))

    def hazard(d):
        d.rectangle([0, 0, big, big], fill=(242, 200, 30, 255))
        for k in range(-4, 9):
            s = k * big / 4
            d.polygon([(s, big), (s + big / 8, big), (s + big / 8 + big / 2, 0), (s + big / 2, 0)], fill=(24, 22, 18, 255))

    def crown(d):
        d.polygon([(70, 400), (40, 150), (160, 260), (256, 90), (352, 260), (472, 150), (442, 400)], fill=(255, 255, 255, 255))
        d.rectangle([70, 416, 442, 452], fill=(255, 255, 255, 255))
        for cx, cy in ((40, 140), (256, 78), (472, 140)):
            d.ellipse([cx - 26, cy - 26, cx + 26, cy + 26], fill=(255, 255, 255, 255))

    def note(d):
        d.ellipse([70, 350, 210, 460], fill=(255, 255, 255, 255))
        d.ellipse([300, 310, 440, 420], fill=(255, 255, 255, 255))
        d.rectangle([178, 110, 210, 405], fill=(255, 255, 255, 255))
        d.rectangle([408, 70, 440, 365], fill=(255, 255, 255, 255))
        d.polygon([(178, 110), (440, 70), (440, 150), (178, 190)], fill=(255, 255, 255, 255))

    for index, paint in ((2, trefoil), (3, star), (4, hazard), (6, crown), (7, note)):
        parts[index] = drawn(paint)
    sheet = Image.new("RGBA", (big, big), (255, 255, 255, 0))
    for index, image in parts.items():
        sheet.paste(image, (index % 4 * cell, index // 4 * cell))
    # Düz renk için dolu bölme
    sheet.paste((255, 255, 255, 255), (3 * cell, 3 * cell, big, big))
    save("isik", sheet)
    save("duz", Image.new("RGBA", (4, 4), (255, 255, 255, 255)), False)


if __name__ == "__main__":
    smoke()
    lights()
