import os
from PIL import Image, ImageDraw

BASE = "/workspace/KuleSavasi/src/main/resources/assets/kulesavasi/textures"

# Palette: matte tactical charcoal/slate + gunmetal + ballistic ceramic (NO cross/plus marks anywhere!)
DARK = (34, 38, 44, 255)
MID = (52, 58, 66, 255)
PLATE = (68, 76, 86, 255)
HI = (92, 102, 114, 255)
STRAP = (26, 29, 34, 255)
POUCH = (44, 49, 56, 255)
VISOR = (22, 28, 36, 255)
VISOR_GLINT = (84, 108, 128, 255)
BOOT = (24, 26, 30, 255)
TRIM = (255, 255, 255, 255)
TRIM_DIM = (210, 210, 210, 255)

def draw_humanoid_layer():
    img = Image.new("RGBA", (64, 32), (0, 0, 0, 0))
    trim = Image.new("RGBA", (64, 32), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    t = ImageDraw.Draw(trim)

    # Helmet (0..32, 0..16): tactical FAST helmet with horizontal visor & side rails (NO cross!)
    d.rectangle([0, 0, 31, 15], fill=MID)
    d.rectangle([8, 0, 15, 7], fill=PLATE)   # top shell
    d.rectangle([8, 8, 15, 15], fill=MID)    # front
    d.rectangle([9, 10, 14, 12], fill=VISOR) # horizontal visor
    d.line([(10, 10), (13, 10)], fill=VISOR_GLINT)
    d.rectangle([8, 8, 15, 9], fill=DARK)    # brow rim
    # Side rails (horizontal bars only)
    d.rectangle([1, 10, 6, 11], fill=DARK)
    d.rectangle([17, 10, 22, 11], fill=DARK)
    # Team trim: clean horizontal forehead band & side stripe (NO vertical line!)
    t.rectangle([8, 9, 15, 9], fill=TRIM)
    t.rectangle([0, 12, 7, 12], fill=TRIM_DIM)
    t.rectangle([16, 12, 23, 12], fill=TRIM_DIM)

    # Torso / Plate Carrier (16..40, 16..32): horizontal ballistic plates + 3 mag pouches (NO cross!)
    d.rectangle([16, 16, 39, 31], fill=DARK)
    # Front plate (20..27, 20..31)
    d.rectangle([20, 20, 27, 31], fill=MID)
    d.rectangle([21, 21, 26, 25], fill=PLATE) # upper chest plate (clean horizontal block)
    d.line([(21, 23), (26, 23)], fill=HI)     # single horizontal bevel seam
    # 3 mag pouches at waist (side by side)
    for px in (21, 23, 25):
        d.rectangle([px, 27, px + 1, 30], fill=POUCH)
        d.point((px, 27), fill=HI)
    # Shoulder straps (two separate vertical edges, NOT intersecting into a cross)
    d.rectangle([20, 20, 20, 22], fill=STRAP)
    d.rectangle([27, 20, 27, 22], fill=STRAP)
    # Back plate (32..39, 20..31)
    d.rectangle([32, 20, 39, 31], fill=MID)
    d.rectangle([33, 21, 38, 28], fill=PLATE)
    d.line([(33, 24), (38, 24)], fill=DARK)
    d.line([(33, 27), (38, 27)], fill=DARK)
    # Team trim on chest: sleek horizontal chest bar + shoulder stripes (ZERO cross!)
    t.rectangle([21, 21, 26, 21], fill=TRIM)
    t.rectangle([33, 21, 38, 21], fill=TRIM)
    t.rectangle([20, 26, 27, 26], fill=TRIM_DIM)

    # Arms / Shoulder pads (40..55, 16..31)
    d.rectangle([40, 16, 55, 31], fill=MID)
    d.rectangle([40, 20, 55, 23], fill=PLATE)
    d.rectangle([40, 28, 55, 31], fill=DARK)
    t.rectangle([40, 22, 55, 22], fill=TRIM)

    # Boots (0..15, 16..31)
    d.rectangle([0, 16, 15, 31], fill=BOOT)
    d.rectangle([0, 26, 15, 28], fill=MID)
    d.rectangle([0, 30, 15, 31], fill=STRAP)
    t.rectangle([0, 27, 15, 27], fill=TRIM_DIM)

    img.save(os.path.join(BASE, "entity/equipment/humanoid/team.png"))
    trim.save(os.path.join(BASE, "entity/equipment/humanoid/team_trim.png"))

def draw_leggings_layer():
    img = Image.new("RGBA", (64, 32), (0, 0, 0, 0))
    trim = Image.new("RGBA", (64, 32), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    t = ImageDraw.Draw(trim)

    # Waist belt (16..39, 16..31)
    d.rectangle([16, 16, 39, 31], fill=DARK)
    d.rectangle([16, 27, 39, 29], fill=STRAP)
    t.rectangle([20, 28, 27, 28], fill=TRIM)

    # Legs with knee pads & side cargo pockets (0..15, 16..31)
    d.rectangle([0, 16, 15, 31], fill=MID)
    d.rectangle([4, 24, 7, 27], fill=PLATE) # front knee pad
    d.rectangle([1, 22, 3, 25], fill=POUCH) # cargo pocket
    d.rectangle([8, 22, 10, 25], fill=POUCH)
    t.rectangle([4, 24, 7, 24], fill=TRIM_DIM)

    img.save(os.path.join(BASE, "entity/equipment/humanoid_leggings/team.png"))
    trim.save(os.path.join(BASE, "entity/equipment/humanoid_leggings/team_trim.png"))

def draw_item_icons():
    # 1. Helmet icon (16x16)
    h = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    ht = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    d, t = ImageDraw.Draw(h), ImageDraw.Draw(ht)
    d.rectangle([3, 3, 12, 11], fill=MID)
    d.rectangle([4, 2, 11, 4], fill=PLATE)
    d.rectangle([2, 6, 13, 12], fill=DARK)
    d.rectangle([4, 6, 11, 9], fill=VISOR)
    d.line([(5, 6), (10, 6)], fill=VISOR_GLINT)
    t.rectangle([4, 4, 11, 4], fill=TRIM)
    h.save(os.path.join(BASE, "item/team_helmet.png"))
    ht.save(os.path.join(BASE, "item/team_helmet_trim.png"))

    # 2. Chestplate icon (16x16) — clean horizontal plate carrier, ZERO cross/plus!
    c = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    ct = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    d, t = ImageDraw.Draw(c), ImageDraw.Draw(ct)
    # Shoulder pads & torso silhouette
    d.rectangle([1, 3, 4, 8], fill=MID)
    d.rectangle([11, 3, 14, 8], fill=MID)
    d.rectangle([3, 2, 5, 4], fill=STRAP)
    d.rectangle([10, 2, 12, 4], fill=STRAP)
    d.rectangle([4, 4, 11, 13], fill=DARK)
    d.rectangle([5, 5, 10, 8], fill=PLATE)  # horizontal ballistic chest plate
    d.line([(5, 7), (10, 7)], fill=HI)      # horizontal bevel only
    # 3 mag pouches at bottom
    for px in (5, 7, 9):
        d.rectangle([px, 10, px + 1, 12], fill=POUCH)
    # Trim: horizontal chest bar + shoulder stripes (ZERO cross!)
    t.rectangle([5, 5, 10, 5], fill=TRIM)
    t.rectangle([1, 5, 3, 5], fill=TRIM_DIM)
    t.rectangle([12, 5, 14, 5], fill=TRIM_DIM)
    c.save(os.path.join(BASE, "item/team_chestplate.png"))
    ct.save(os.path.join(BASE, "item/team_chestplate_trim.png"))

    # 3. Leggings icon (16x16)
    l = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    lt = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    d, t = ImageDraw.Draw(l), ImageDraw.Draw(lt)
    d.rectangle([3, 2, 12, 5], fill=DARK)
    d.rectangle([3, 5, 7, 14], fill=MID)
    d.rectangle([8, 5, 12, 14], fill=MID)
    d.rectangle([4, 9, 6, 11], fill=PLATE) # knee pad
    d.rectangle([9, 9, 11, 11], fill=PLATE)
    t.rectangle([4, 3, 11, 3], fill=TRIM)
    l.save(os.path.join(BASE, "item/team_leggings.png"))
    lt.save(os.path.join(BASE, "item/team_leggings_trim.png"))

    # 4. Boots icon (16x16)
    b = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    bt = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    d, t = ImageDraw.Draw(b), ImageDraw.Draw(bt)
    d.rectangle([2, 7, 6, 13], fill=BOOT)
    d.rectangle([1, 11, 6, 13], fill=DARK)
    d.rectangle([9, 7, 13, 13], fill=BOOT)
    d.rectangle([9, 11, 14, 13], fill=DARK)
    t.rectangle([2, 8, 6, 8], fill=TRIM)
    t.rectangle([9, 8, 13, 8], fill=TRIM)
    b.save(os.path.join(BASE, "item/team_boots.png"))
    bt.save(os.path.join(BASE, "item/team_boots_trim.png"))

draw_humanoid_layer()
draw_leggings_layer()
draw_item_icons()
print("Regenerated all 12 tactical armor textures & item icons with ZERO cross symbols.")
