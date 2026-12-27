#!/usr/bin/env python3
"""
Kule Savasi v0.9.0 - Generates textures, particle definitions, and NeoForge 26.3 item models.
Pure Python 3 stdlib (no PIL required).
"""
import json
import math
import os
import random
import struct
import zlib

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ASSETS = os.path.join(ROOT, "src/main/resources/assets/kulesavasi")


def write_png(path, w, h, pixels):
    """pixels: list of h rows, each row is list of w (r,g,b,a) tuples 0..255."""
    os.makedirs(os.path.dirname(path), exist_ok=True)
    raw = bytearray()
    for row in pixels:
        raw.append(0)
        for r, g, b, a in row:
            raw.extend((r & 255, g & 255, b & 255, a & 255))

    def chunk(tag, data):
        return struct.pack(">I", len(data)) + tag + data + struct.pack(">I", zlib.crc32(tag + data) & 0xFFFFFFFF)

    ihdr = struct.pack(">IIBBBBB", w, h, 8, 6, 0, 0, 0)
    png = b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", ihdr) + chunk(b"IDAT", zlib.compress(bytes(raw), 9)) + chunk(b"IEND", b"")
    with open(path, "wb") as f:
        f.write(png)


def make_material(path, base_rgb, noise=10, seed=1):
    rng = random.Random(seed)
    px = []
    for y in range(16):
        row = []
        for x in range(16):
            d = rng.randint(-noise, noise)
            # subtle metallic brushed grain
            streak = ((x + y * 3) % 5 - 2) * 2
            r = max(0, min(255, base_rgb[0] + d + streak))
            g = max(0, min(255, base_rgb[1] + d + streak))
            b = max(0, min(255, base_rgb[2] + d + streak))
            row.append((r, g, b, 255))
        px.append(row)
    write_png(path, 16, 16, px)


def make_muzzle_flash(path):
    px = []
    for y in range(16):
        row = []
        for x in range(16):
            dx = (x - 7.5) / 7.5
            dy = (y - 7.5) / 7.5
            r = math.hypot(dx, dy)
            ang = math.atan2(dy, dx)
            star = 0.55 + 0.45 * abs(math.cos(ang * 3.0))
            v = max(0.0, 1.0 - r / star)
            if v <= 0.05:
                row.append((0, 0, 0, 0))
            else:
                cr = 255
                cg = int(min(255, 160 + v * 95))
                cb = int(min(255, 40 + v * 190))
                ca = int(min(255, v * 255))
                row.append((cr, cg, cb, ca))
        px.append(row)
    write_png(path, 16, 16, px)


def make_reticle(path):
    px = [[(255, 255, 255, 255) for _ in range(8)] for _ in range(8)]
    write_png(path, 8, 8, px)


def make_shell_particle(path):
    px = [[(0, 0, 0, 0) for _ in range(8)] for _ in range(8)]
    for y in range(2, 6):
        for x in range(1, 7):
            c = (238, 198, 72, 255) if x < 5 else (196, 152, 48, 255)
            px[y][x] = c
    write_png(path, 8, 8, px)


def make_tracer_particle(path):
    px = []
    for y in range(8):
        row = []
        for x in range(8):
            d = math.hypot((x - 3.5) / 3.5, (y - 3.5) / 3.5)
            v = max(0.0, 1.0 - d)
            row.append((255, int(215 + 40 * v), int(120 + 135 * v), int(255 * v)))
        px.append(row)
    write_png(path, 8, 8, px)


def draw_icon(path, rows, palette):
    px = []
    for r in rows:
        row = []
        for ch in r:
            row.append(palette.get(ch, (0, 0, 0, 0)))
        px.append(row)
    write_png(path, 16, 16, px)


def write_item_model_2d(name):
    item_def = os.path.join(ASSETS, "items", f"{name}.json")
    model_def = os.path.join(ASSETS, "models/item", f"{name}.json")
    os.makedirs(os.path.dirname(item_def), exist_ok=True)
    os.makedirs(os.path.dirname(model_def), exist_ok=True)
    with open(item_def, "w", encoding="utf-8") as f:
        json.dump({"model": {"type": "minecraft:model", "model": f"kulesavasi:item/{name}"}}, f)
        f.write("\n")
    with open(model_def, "w", encoding="utf-8") as f:
        json.dump({"parent": "minecraft:item/generated", "textures": {"layer0": f"kulesavasi:item/{name}"}}, f, indent=2)
        f.write("\n")


def write_particle_json(name):
    p = os.path.join(ASSETS, "particles", f"{name}.json")
    os.makedirs(os.path.dirname(p), exist_ok=True)
    with open(p, "w", encoding="utf-8") as f:
        json.dump({"textures": [f"kulesavasi:{name}"]}, f, indent=2)
        f.write("\n")


def main():
    # Block/viewmodel material textures
    make_material(os.path.join(ASSETS, "textures/block/gun_olive.png"), (72, 86, 56), 8, 11)
    make_material(os.path.join(ASSETS, "textures/block/gun_tan.png"), (168, 146, 112), 9, 12)
    make_material(os.path.join(ASSETS, "textures/block/gun_chrome.png"), (198, 206, 214), 10, 13)
    make_material(os.path.join(ASSETS, "textures/block/gun_brass.png"), (218, 178, 66), 10, 14)
    make_material(os.path.join(ASSETS, "textures/block/gun_glove.png"), (42, 46, 52), 7, 15)
    make_reticle(os.path.join(ASSETS, "textures/block/gun_reticle.png"))
    make_muzzle_flash(os.path.join(ASSETS, "textures/block/gun_muzzle_flash.png"))

    # Particles
    make_shell_particle(os.path.join(ASSETS, "textures/particle/shell_casing.png"))
    make_tracer_particle(os.path.join(ASSETS, "textures/particle/bullet_tracer.png"))
    write_particle_json("shell_casing")
    write_particle_json("bullet_tracer")

    P = {
        ".": (0, 0, 0, 0),
        "k": (34, 38, 44, 255),     # dark steel
        "m": (118, 126, 138, 255),  # gunmetal
        "c": (205, 214, 224, 255),  # chrome
        "w": (138, 86, 46, 255),    # wood
        "o": (76, 94, 58, 255),     # olive
        "t": (176, 152, 116, 255),  # tan
        "r": (214, 56, 48, 255),    # red
        "y": (236, 194, 62, 255),   # brass/gold
        "b": (58, 156, 224, 255),   # tactical blue
        "g": (180, 225, 240, 255),  # glass/white
        "f": (255, 138, 36, 255),   # fire
        "s": (228, 232, 236, 255),  # smoke/white
    }

    icons = {
        "gun_deagle": [
            "................",
            "................",
            "................",
            "................",
            "...ccccccccccc..",
            "..cmmmmmmmmmmcc.",
            "..ckkkkkkkkkkc..",
            "....kkk..k......",
            "....kkk.........",
            "...kkk..........",
            "...kkk..........",
            "..kkk...........",
            "................",
            "................",
            "................",
            "................",
        ],
        "gun_mp5": [
            "................",
            "................",
            "................",
            "......kk........",
            "..kkkkkkkkkkkk..",
            ".kmmmmmmmmmmmkk.",
            ".kk.kkkkkkkk....",
            ".k..kk..kk......",
            "....kk...kk.....",
            "...kk....kk.....",
            "..........kk....",
            "................",
            "................",
            "................",
            "................",
            "................",
        ],
        "gun_vector": [
            "................",
            "................",
            "................",
            "......mm........",
            ".kkkkkkkkkkkk...",
            ".ttttttttttttkk.",
            "..k..tttttttt...",
            "..k..kk.tt......",
            ".....kk.tt......",
            "....kk..tt......",
            "........kk......",
            "................",
            "................",
            "................",
            "................",
            "................",
        ],
        "gun_ak47": [
            "................",
            "................",
            "................",
            "................",
            ".......mmmmm....",
            ".wwwkkkkkkkkkmm.",
            "wwwwmmmmwwwwm...",
            "www..kk..kk.....",
            "....kk....kk....",
            "..........kk....",
            "...........kk...",
            "................",
            "................",
            "................",
            "................",
            "................",
        ],
        "gun_mk14": [
            "................",
            "................",
            "......kkkk......",
            "......kbbk......",
            ".kkkkkkkkkkkkmm.",
            "kmmmmmmmmmmmmmm.",
            "kkk..kk..mm.....",
            "....kk...mm.....",
            ".........mm.....",
            "................",
            "................",
            "................",
            "................",
            "................",
            "................",
            "................",
        ],
        "gun_m249": [
            "................",
            "................",
            "......mmmm......",
            ".kkkkkkkkkkkkmm.",
            "kmmmmmmmmmmmmmm.",
            "kk..kooooook.k..",
            "....kooooook..k.",
            "...kkooooook....",
            "....kkkkkkkk....",
            "................",
            "................",
            "................",
            "................",
            "................",
            "................",
            "................",
        ],
        "gun_rpg7": [
            "................",
            "................",
            "................",
            ".............oo.",
            "............ooo.",
            ".kkkwwwkkkkkooo.",
            ".kmmwwwmmmmkooo.",
            "....kk..kk..oo..",
            "....kk..kk......",
            "................",
            "................",
            "................",
            "................",
            "................",
            "................",
            "................",
        ],
        "rpg_rocket": [
            "................",
            "................",
            "................",
            "...........oo...",
            "..........oooo..",
            "..kkmmmmmooooo..",
            "..kkmmmmmooooo..",
            "..........oooo..",
            "...........oo...",
            "................",
            "................",
            "................",
            "................",
            "................",
            "................",
            "................",
        ],
        "frag_grenade": [
            "................",
            ".......yy.......",
            "......ykk.......",
            "......kkk.......",
            ".....ooooo......",
            "....okooook.....",
            "....ooooooo.....",
            "....okooook.....",
            "....ooooooo.....",
            "....okooook.....",
            ".....ooooo......",
            "......ooo.......",
            "................",
            "................",
            "................",
            "................",
        ],
        "smoke_grenade": [
            "................",
            ".......yy.......",
            "......ykk.......",
            "......kkk.......",
            ".....mmmmm......",
            ".....sssss......",
            ".....mmmmm......",
            ".....mmmmm......",
            ".....sssss......",
            ".....mmmmm......",
            ".....mmmmm......",
            "......mmm.......",
            "................",
            "................",
            "................",
            "................",
        ],
        "flashbang": [
            "................",
            ".......yy.......",
            "......ykk.......",
            "......kkk.......",
            ".....kkkkk......",
            ".....kbbbk......",
            ".....ksssk......",
            ".....kbbbk......",
            ".....ksssk......",
            ".....kkkkk......",
            ".....kkkkk......",
            "......kkk.......",
            "................",
            "................",
            "................",
            "................",
        ],
        "molotov": [
            "................",
            "........ff......",
            ".......fff......",
            ".......ss.......",
            ".......gg.......",
            "......gggg......",
            ".....gffffg.....",
            ".....gffffg.....",
            ".....gffffg.....",
            ".....grrrrg.....",
            ".....grrrrg.....",
            "......gggg......",
            "................",
            "................",
            "................",
            "................",
        ],
        "armor_plate": [
            "................",
            "................",
            "....kkkkkkkk....",
            "...kbbbbbbbbk...",
            "..kbbccccccbbk..",
            "..kbbccccccbbk..",
            "..kbbccccccbbk..",
            "..kbbbbbbbbbbk..",
            "..kbbbbbbbbbbk..",
            "..kbbccccccbbk..",
            "...kbbbbbbbbk...",
            "....kkkkkkkk....",
            "................",
            "................",
            "................",
            "................",
        ],
        "target_dummy": [
            "................",
            "......rrrr......",
            ".....rssssr.....",
            ".....rsrrsr.....",
            "......rrrr......",
            ".......ww.......",
            "....wwwwwwww....",
            "...wrrssssrrw...",
            "...wrsrrrrsrw...",
            "....rrssssrr....",
            ".....rrrrrr.....",
            ".......ww.......",
            ".......ww.......",
            "......wwww......",
            ".....wwwwww.....",
            "................",
        ],
    }

    for name, rows in icons.items():
        draw_icon(os.path.join(ASSETS, "textures/item", f"{name}.png"), rows, P)
        write_item_model_2d(name)

    print(f"Generated 7 viewmodel textures, 2 particle textures/defs, and {len(icons)} item icons + models.")


if __name__ == "__main__":
    main()
