"""Generates the pet screen and pets list textures (leather and gold theme).

Run from the project root:  python tools/gen_gui_textures.py
Writes into src/main/resources/assets/cmsj_pets/textures/gui/.
Layout numbers here must match PetScreen / PetMenu and PetsScreen.
"""
import os
import random

from PIL import Image, ImageDraw

ROOT = os.path.join(os.path.dirname(__file__), "..", "src", "main", "resources", "assets", "cmsj_pets", "textures", "gui")
SPRITES = os.path.join(ROOT, "sprites", "pet")

# Palette
LEATHER_DARK = (52, 31, 17)
LEATHER = (107, 66, 38)
LEATHER_LIGHT = (138, 90, 52)
STITCH = (214, 178, 120)
GOLD = (242, 201, 76)
GOLD_DARK = (168, 120, 24)
GOLD_LIGHT = (255, 236, 150)
PARCHMENT = (233, 220, 192)
PARCHMENT_DARK = (200, 180, 142)
PARCHMENT_LIGHT = (246, 238, 220)
INK = (74, 46, 26)
SLOT_BG = (139, 115, 85)
SLOT_SHADOW = (92, 72, 50)
SLOT_LIGHT = (250, 244, 230)
PREVIEW_TOP = (38, 26, 18)
PREVIEW_BOTTOM = (78, 52, 32)

W, H = 300, 222
random.seed(7)


def noisy(color, amount=6):
    d = random.randint(-amount, amount)
    return tuple(max(0, min(255, c + d)) for c in color) + (255,)


def fill_noise(img, box, color, amount=6):
    x0, y0, x1, y1 = box
    for y in range(y0, y1 + 1):
        for x in range(x0, x1 + 1):
            img.putpixel((x, y), noisy(color, amount))


def bevel(d, box, light, dark):
    x0, y0, x1, y1 = box
    d.line([(x0, y0), (x1, y0)], fill=light)
    d.line([(x0, y0), (x0, y1)], fill=light)
    d.line([(x0, y1), (x1, y1)], fill=dark)
    d.line([(x1, y0), (x1, y1)], fill=dark)


def card(img, d, box):
    """Parchment card with a dark leather rim and an inner highlight."""
    x0, y0, x1, y1 = box
    d.rectangle(box, outline=LEATHER_DARK)
    fill_noise(img, (x0 + 1, y0 + 1, x1 - 1, y1 - 1), PARCHMENT, 4)
    bevel(d, (x0 + 1, y0 + 1, x1 - 1, y1 - 1), PARCHMENT_LIGHT, PARCHMENT_DARK)


def slot(d, x, y):
    """18x18 inset slot whose top-left is (x, y)."""
    d.rectangle((x, y, x + 17, y + 17), fill=SLOT_BG)
    d.line([(x, y), (x + 16, y)], fill=SLOT_SHADOW)
    d.line([(x, y), (x, y + 16)], fill=SLOT_SHADOW)
    d.line([(x + 1, y + 17), (x + 17, y + 17)], fill=SLOT_LIGHT)
    d.line([(x + 17, y + 1), (x + 17, y + 17)], fill=SLOT_LIGHT)


def rivet(d, cx, cy):
    d.rectangle((cx - 2, cy - 2, cx + 2, cy + 2), fill=GOLD_DARK)
    d.rectangle((cx - 2, cy - 2, cx + 1, cy + 1), fill=GOLD)
    d.point((cx - 1, cy - 1), fill=GOLD_LIGHT)


def frame(img, d, W, H):
    """Leather frame with rounded corners, stitching and rivets."""

    # Leather frame with rounded corners.
    fill_noise(img, (1, 0, W - 2, H - 1), LEATHER, 7)
    fill_noise(img, (0, 1, W - 1, H - 2), LEATHER, 7)
    for p in [(0, 0), (W - 1, 0), (0, H - 1), (W - 1, H - 1)]:
        img.putpixel(p, (0, 0, 0, 0))
    d.line([(1, 0), (W - 2, 0)], fill=LEATHER_DARK)
    d.line([(1, H - 1), (W - 2, H - 1)], fill=LEATHER_DARK)
    d.line([(0, 1), (0, H - 2)], fill=LEATHER_DARK)
    d.line([(W - 1, 1), (W - 1, H - 2)], fill=LEATHER_DARK)
    d.line([(2, 1), (W - 3, 1)], fill=LEATHER_LIGHT)
    d.line([(1, 2), (1, H - 3)], fill=LEATHER_LIGHT)

    # Stitching just inside the edge.
    for x in range(5, W - 5, 4):
        d.line([(x, 3), (x + 1, 3)], fill=STITCH)
        d.line([(x, H - 4), (x + 1, H - 4)], fill=STITCH)
    for y in range(5, H - 5, 4):
        d.line([(3, y), (3, y + 1)], fill=STITCH)
        d.line([(W - 4, y), (W - 4, y + 1)], fill=STITCH)

    # Gold rivets on the corners.
    for cx, cy in [(5, 5), (W - 6, 5), (5, H - 6), (W - 6, H - 6)]:
        rivet(d, cx, cy)


def preview_box(d, px0, py0, px1, py1):
    """Dark vertical gradient with a gold rim and a floor shadow."""
    d.rectangle((px0 - 1, py0 - 1, px1 + 1, py1 + 1), outline=GOLD_DARK)
    for y in range(py0, py1 + 1):
        t = (y - py0) / (py1 - py0)
        c = tuple(int(PREVIEW_TOP[i] + (PREVIEW_BOTTOM[i] - PREVIEW_TOP[i]) * t) for i in range(3))
        d.line([(px0, y), (px1, y)], fill=c)
    d.ellipse((px0 + 10, py1 - 10, px1 - 10, py1 - 4), fill=(30, 20, 12))


def background():
    img = Image.new("RGBA", (512, 256), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    frame(img, d, W, H)

    # Cards: equipment, stats, inventory.
    card(img, d, (8, 8, 109, 118))
    card(img, d, (113, 8, 291, 118))
    card(img, d, (8, 122, 291, 214))

    # Pet preview.
    preview_box(d, 32, 23, 84, 97)

    # Name field.
    d.rectangle((117, 20, 287, 34), fill=LEATHER_DARK)
    d.rectangle((118, 21, 286, 33), fill=(64, 40, 24))
    d.line([(118, 33), (286, 33)], fill=LEATHER)

    # Divider between stats and buttons.
    for x in range(118, 287, 2):
        d.point((x, 67), fill=PARCHMENT_DARK)

    # Player inventory slots (equipment slots are drawn by the screen, only when the pet uses them).
    inv_x, inv_y = 69, 136
    for row in range(3):
        for col in range(9):
            slot(d, inv_x + col * 18, inv_y + row * 18)
    for col in range(9):
        slot(d, inv_x + col * 18, inv_y + 58)

    img.save(os.path.join(ROOT, "pet.png"))


# Pets list screen (PetsScreen): list on the left, details on the right.
LW, LH = 320, 236


def pets_background():
    img = Image.new("RGBA", (512, 256), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    frame(img, d, LW, LH)

    card(img, d, (8, 22, 129, 228))
    card(img, d, (133, 22, 311, 228))

    # List well: slightly darker parchment where the rows scroll.
    d.rectangle((11, 25, 126, 225), fill=PARCHMENT_DARK)
    fill_noise(img, (12, 26, 125, 224), (222, 206, 172), 3)

    preview_box(d, 139, 28, 183, 96)

    # Dotted dividers: above the actions and above the "all pets" buttons.
    for x in range(138, 307, 2):
        d.point((x, 127), fill=PARCHMENT_DARK)
        d.point((x, 201), fill=PARCHMENT_DARK)

    img.save(os.path.join(ROOT, "pets.png"))


def sprite(name, size, draw):
    img = Image.new("RGBA", size, (0, 0, 0, 0))
    draw(img, ImageDraw.Draw(img))
    img.save(os.path.join(SPRITES, name + ".png"))


def draw_slot(img, d):
    slot(d, 0, 0)


def bar_frame(img, d):
    w, h = img.size
    d.rectangle((0, 0, w - 1, h - 1), fill=LEATHER_DARK)
    d.rectangle((1, 1, w - 2, h - 2), fill=(40, 24, 14))


def bar_fill(top, mid, bottom):
    def draw(img, d):
        w, h = img.size
        for y in range(h):
            c = top if y < 2 else (bottom if y >= h - 2 else mid)
            d.line([(0, y), (w - 1, y)], fill=c)
        # Segment ticks every 10% so the bar reads like the vanilla icons.
        for i in range(1, 10):
            x = round(w * i / 10)
            d.line([(x, 0), (x, h - 1)], fill=tuple(max(0, c - 40) for c in bottom))
    return draw


def button(face, rim, light, shadow):
    def draw(img, d):
        d.rectangle((0, 0, 19, 19), fill=rim)
        fill_noise(img, (1, 1, 18, 18), face, 5)
        bevel(d, (1, 1, 18, 18), light, shadow)
    return draw


def icon(pixels, palette):
    """pixels: 16 strings of 16 chars; palette maps char -> RGB."""
    def draw(img, d):
        for y, row in enumerate(pixels):
            for x, ch in enumerate(row):
                if ch != ".":
                    img.putpixel((x, y), palette[ch] + (255,))
    return draw


ICON_FOLLOW = [
    "................",
    "................",
    "........G.......",
    "........GG......",
    "........GgG.....",
    "........GggG....",
    ".GGGGGGGGgggG...",
    ".GggggggggggGG..",
    ".GggggggggggGd..",
    ".GGGGGGGGgggd...",
    "........Gggd....",
    "........Ggd.....",
    "........Gd......",
    "........d.......",
    "................",
    "................",
]
ICON_STAY = [
    "................",
    "......SSSS......",
    "......S..S......",
    "......SSSS......",
    ".......SS.......",
    "....SSSSSSSS....",
    ".......SS.......",
    ".......SS.......",
    ".......SS.......",
    ".......SS.......",
    "..S....SS....S..",
    "..SS...SS...SS..",
    "...SS..SS..SS...",
    "....SSSSSSSS....",
    "......SSSS......",
    "................",
]
ICON_PASSIVE = [
    "................",
    "..PWWWWWWWW.....",
    "..PWWWWWWWWW....",
    "..PWwWWWWWWWW...",
    "..PWWwWWWWWWW...",
    "..PWWWWWWWWW....",
    "..PWWWWWWWw.....",
    "..PWWWWWW.......",
    "..P.............",
    "..P.............",
    "..P.............",
    "..P.............",
    "..P.............",
    "..P.............",
    ".PPP............",
    "................",
]
ICON_DEFENSIVE = [
    "................",
    "..YYYYYYYYYYYY..",
    "..YBBBBBBBBBBY..",
    "..YBBBBYYBBBBY..",
    "..YBBBBYYBBBBY..",
    "..YBBYYYYYYBBY..",
    "..YBBYYYYYYBBY..",
    "..YBBBBYYBBBBY..",
    "..YbBBBYYBBBbY..",
    "...YbBBYYBBbY...",
    "...YbbBBBBbbY...",
    "....YbbBBbbY....",
    ".....YbbbbY.....",
    "......YbbY......",
    ".......YY.......",
    "................",
]
ICON_AGGRESSIVE = [
    "............SSS.",
    "...........SWWS.",
    "..........SWWWS.",
    ".........SWWWS..",
    "........SWWWS...",
    ".......SWWWS....",
    "......SWWWS.....",
    "..YY.SWWWS......",
    "..YYSWWWS.......",
    "...YYWWS........",
    "....YYS.........",
    "...HHYYY........",
    "..HHH.YY........",
    ".HHH............",
    ".HH.............",
    "................",
]


def tab(face, rim, light):
    """Side tab on the left of the window: rounded on the left, open on the right where it meets the frame."""
    def draw(img, d):
        w, h = img.size
        d.rectangle((0, 0, w - 1, h - 1), fill=rim)
        fill_noise(img, (1, 1, w - 1, h - 2), face, 5)
        d.line([(1, 1), (w - 1, 1)], fill=light)
        d.line([(1, 1), (1, h - 2)], fill=light)
        img.putpixel((0, 0), (0, 0, 0, 0))
        img.putpixel((0, h - 1), (0, 0, 0, 0))
    return draw


# Skills screen (PetSkillsScreen): three branch cards side by side.
SKILL_CARDS = [8, 111, 214]
SKILL_CARD_W = 98
SKILL_DIVIDERS = [38, 76, 116, 156]


def skills_background():
    img = Image.new("RGBA", (512, 256), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    frame(img, d, LW, LH)
    for x in SKILL_CARDS:
        card(img, d, (x, 22, x + SKILL_CARD_W - 1, 206))
        for y in SKILL_DIVIDERS:
            for dx in range(x + 4, x + SKILL_CARD_W - 4, 2):
                d.point((dx, y), fill=PARCHMENT_DARK)
    img.save(os.path.join(ROOT, "skills.png"))


def text_button(face, rim, light, shadow, w=70, h=20):
    def draw(img, d):
        d.rectangle((0, 0, w - 1, h - 1), fill=rim)
        fill_noise(img, (1, 1, w - 2, h - 2), face, 5)
        bevel(d, (1, 1, w - 2, h - 2), light, shadow)
    return draw


def skill_frame(face, rim, light, shadow):
    def draw(img, d):
        w, h = img.size
        d.rectangle((0, 0, w - 1, h - 1), fill=rim)
        fill_noise(img, (1, 1, w - 2, h - 2), face, 4)
        bevel(d, (1, 1, w - 2, h - 2), light, shadow)
        for p in [(0, 0), (w - 1, 0), (0, h - 1), (w - 1, h - 1)]:
            img.putpixel(p, (0, 0, 0, 0))
    return draw


def row(face, rim):
    def draw(img, d):
        w, h = img.size
        d.rectangle((0, 0, w - 1, h - 1), fill=rim)
        fill_noise(img, (1, 1, w - 2, h - 2), face, 3)
    return draw


STAR = [
    "....Y....",
    "....Y....",
    "...YYY...",
    "YYYYYYYYY",
    ".YYYYYYY.",
    "..YYYYY..",
    "..YY.YY..",
    ".YY...YY.",
    ".Y.....Y.",
]


def star(img, d):
    for y, line in enumerate(STAR):
        for x, ch in enumerate(line):
            if ch == "Y":
                img.putpixel((x, y), (GOLD_DARK if y >= 6 else GOLD) + (255,))


def main():
    os.makedirs(SPRITES, exist_ok=True)
    background()
    pets_background()
    skills_background()
    sprite("slot", (18, 18), draw_slot)
    sprite("bar_frame", (158, 11), bar_frame)
    sprite("bar_health", (156, 9), bar_fill((240, 110, 110), (214, 48, 48), (150, 20, 20)))
    sprite("bar_hunger", (156, 9), bar_fill((246, 196, 110), (214, 140, 50), (150, 90, 24)))
    sprite("button", (20, 20), button(LEATHER, LEATHER_DARK, LEATHER_LIGHT, (70, 42, 22)))
    sprite("button_hover", (20, 20), button(LEATHER_LIGHT, LEATHER_DARK, (170, 120, 74), LEATHER))
    sprite("button_selected", (20, 20), button((90, 56, 30), GOLD, GOLD_LIGHT, GOLD_DARK))
    sprite("icon_follow", (16, 16), icon(ICON_FOLLOW, {"G": (40, 110, 40), "g": (110, 200, 90), "d": (30, 80, 30)}))
    sprite("icon_stay", (16, 16), icon(ICON_STAY, {"S": (190, 196, 204)}))
    sprite("icon_passive", (16, 16), icon(ICON_PASSIVE, {"P": (120, 80, 44), "W": (245, 245, 240), "w": (200, 200, 196)}))
    sprite("icon_defensive", (16, 16), icon(ICON_DEFENSIVE, {"Y": GOLD, "B": (60, 100, 190), "b": (40, 70, 140)}))
    sprite("icon_aggressive", (16, 16), icon(ICON_AGGRESSIVE, {"S": (70, 70, 80), "W": (240, 240, 248), "Y": GOLD, "H": (140, 90, 50)}))
    sprite("tab", (28, 28), tab(LEATHER, LEATHER_DARK, LEATHER_LIGHT))
    sprite("tab_selected", (28, 28), tab(PARCHMENT, LEATHER_DARK, PARCHMENT_LIGHT))
    sprite("text_button", (70, 20), text_button(LEATHER, LEATHER_DARK, LEATHER_LIGHT, (70, 42, 22)))
    sprite("text_button_hover", (70, 20), text_button(LEATHER_LIGHT, LEATHER_DARK, (170, 120, 74), LEATHER))
    sprite("text_button_disabled", (70, 20), text_button((120, 100, 80), (90, 74, 58), (140, 120, 98), (100, 84, 66)))
    sprite("text_button_danger", (70, 20), text_button((150, 40, 30), (70, 14, 10), (200, 80, 64), (100, 24, 16)))
    sprite("row_hover", (114, 24), row((240, 228, 202), PARCHMENT_DARK))
    sprite("row_selected", (114, 24), row(PARCHMENT_LIGHT, GOLD_DARK))
    sprite("star", (9, 9), star)
    sprite("skill", (22, 22), skill_frame(LEATHER, LEATHER_DARK, LEATHER_LIGHT, (70, 42, 22)))
    sprite("skill_hover", (22, 22), skill_frame(LEATHER_LIGHT, LEATHER_DARK, (170, 120, 74), LEATHER))
    sprite("skill_learned", (22, 22), skill_frame((110, 70, 36), GOLD, GOLD_LIGHT, GOLD_DARK))
    sprite("skill_maxed", (22, 22), skill_frame((150, 104, 40), GOLD_LIGHT, (255, 248, 200), GOLD))
    sprite("skill_locked", (22, 22), skill_frame((96, 84, 72), (60, 52, 44), (120, 108, 96), (70, 62, 54)))
    print("textures written to", os.path.abspath(ROOT))


if __name__ == "__main__":
    main()
