"""Draws the layers of villagers' skins: python3 art-source/villagers.py, from the app folder.

All are 64x64 in the layout of a player with its second layer. Folk.java stacks them: skin, clothes of the biome,
hair (grey, tinted there), work clothes, and paints the face itself.
"""
import random
from PIL import Image

OUT = "src/main/resources/assets/realhumancraft/textures/entity/folk/"
# u, v of the skin and of the second layer, width, height, depth
PARTS = {"head": (0, 0, 32, 0, 8, 8, 8), "body": (16, 16, 16, 32, 8, 12, 4),
         "rarm": (40, 16, 40, 32, 4, 12, 4), "larm": (32, 48, 48, 48, 4, 12, 4),
         "rleg": (0, 16, 0, 32, 4, 12, 4), "lleg": (16, 48, 0, 48, 4, 12, 4)}
rnd = random.Random(28)


def shade(c, k):
    return tuple(max(0, min(255, int(v * k))) for v in c[:3]) + (255,)


def paint(img, part, f, over=False):
    """f(face, x, y, w, h) gives a colour or None. Light from above and a little from the front, with grain."""
    u, v, ou, ov, w, h, d = PARTS[part]
    if over:
        u, v = ou, ov
    faces = {"right": (u, v + d, d, h, .86), "front": (u + d, v + d, w, h, 1.0), "left": (u + d + w, v + d, d, h, .86),
             "back": (u + 2 * d + w, v + d, w, h, .9), "top": (u + d, v, w, d, 1.08), "bottom": (u + d + w, v, w, d, .7)}
    for name, (fx, fy, fw, fh, light) in faces.items():
        for y in range(fh):
            for x in range(fw):
                c = f(name, x, y, fw, fh)
                if c is None:
                    continue
                k = light * (1 + rnd.uniform(-.045, .045))
                if name not in ("top", "bottom"):
                    k *= 1.05 - .14 * y / fh
                    if x == 0 or x == fw - 1:
                        k *= .93
                img.putpixel((fx + x, fy + y), shade(c, k))


def blank():
    return Image.new("RGBA", (64, 64), (0, 0, 0, 0))


def save(img, name):
    img.save(OUT + name + ".png")


# --- Skin -----------------------------------------------------------------

TONES = [(241, 201, 165), (224, 172, 126), (198, 140, 96), (160, 108, 72), (112, 76, 54)]

for i, tone in enumerate(TONES):
    img = blank()
    for part in PARTS:
        def skin(face, x, y, w, h, part=part):
            c = tone
            if part == "body" and face == "front" and y == 1 and 1 <= x <= 6:
                c = shade(tone, .9)
            if part in ("rarm", "larm") and face not in ("top", "bottom") and y >= 10:
                c = shade(tone, .95 if y == 10 else .9)
            if part == "head" and face in ("right", "left") and 3 <= y <= 4 and x in (3, 4):
                c = shade(tone, .86 if y == 4 else .92)  # ear
            if part == "head" and face == "front":
                if y == 5 and x in (3, 4):
                    c = shade(tone, 1.07 if x == 3 else .84)  # nose
                if y == 4 and x == 4:
                    c = shade(tone, .92)
                if y == 5 and x in (1, 6):
                    c = (tone[0], int(tone[1] * .93), int(tone[2] * .92))
                if y == 7:
                    c = shade(tone, .93)
            return c
        paint(img, part, skin)
    save(img, "skin%d" % i)

# --- Hair, grey so that it can be tinted -----------------------------------


def hair(name, front, side, back, long=0):
    """front/side/back: rows of hair per column of the face; long: rows down the back onto the shoulders."""
    img = blank()

    def head(face, x, y, w, h):
        v = 205 + rnd.choice((-35, -15, 0, 0, 20, 40))
        rows = {"front": front[x], "back": back, "right": side[x], "left": side[7 - x], "top": 8, "bottom": 0}[face]
        return (v, v, v) if y < rows else None

    paint(img, "head", head)
    # A second layer gives it volume, never over the eyes.
    def volume(face, x, y, w, h):
        v = 215 + rnd.choice((-40, -20, 0, 15, 35))
        rows = {"front": min(front[x], 3) - 1, "back": back, "right": side[x] - 1, "left": side[7 - x] - 1, "top": 8, "bottom": 0}[face]
        if face == "top" and rnd.random() < .12:
            return None
        return (v, v, v) if y < rows - (1 if rnd.random() < .3 else 0) else None

    paint(img, "head", volume, over=True)
    if long:
        def fall(face, x, y, w, h):
            v = 200 + rnd.choice((-35, -15, 0, 20, 35))
            if face == "back" and y < long - (1 if x in (0, 7) else 0):
                return (v, v, v)
            if face in ("right", "left") and y < long - 3 and (x >= 2 if face == "right" else x <= 1):
                return (v, v, v)
            return None
        paint(img, "body", fall, over=True)
    save(img, name)


hair("hair_m0", [2, 2, 1, 1, 1, 1, 2, 2], [6, 5, 4, 3, 3, 2, 3, 3], 6)        # short
hair("hair_m1", [3, 3, 2, 2, 2, 1, 1, 2], [8, 7, 6, 5, 4, 3, 3, 3], 7)        # side parted, longer
hair("hair_m2", [1, 0, 0, 0, 0, 0, 0, 1], [5, 5, 4, 2, 2, 1, 1, 1], 5)        # receding
hair("hair_m3", [3, 2, 2, 3, 2, 2, 3, 2], [7, 6, 5, 4, 3, 3, 3, 3], 6)        # shaggy
hair("hair_f0", [4, 3, 2, 1, 1, 2, 3, 4], [8, 8, 8, 8, 8, 5, 4, 4], 8, 7)     # long
hair("hair_f1", [3, 3, 3, 3, 3, 3, 3, 3], [8, 8, 8, 8, 7, 6, 5, 4], 8, 2)     # bob with fringe
hair("hair_f2", [2, 2, 1, 1, 1, 1, 2, 2], [6, 6, 5, 4, 4, 3, 3, 3], 8, 9)     # tied back, tail
hair("hair_f3", [3, 2, 2, 1, 2, 2, 2, 3], [8, 7, 6, 6, 5, 4, 3, 3], 7, 4)     # shoulder

# --- Clothes of the biome: shirt, trousers and shoes ------------------------

#         shirt            trim             trousers        shoes
TYPES = {"plains": ((176, 152, 118), (122, 92, 62), (92, 74, 58), (62, 46, 34)),
         "desert": ((222, 196, 142), (178, 88, 46), (188, 160, 112), (128, 94, 56)),
         "jungle": ((150, 166, 84), (206, 176, 76), (104, 82, 52), (82, 62, 38)),
         "savanna": ((186, 96, 58), (228, 178, 72), (98, 62, 46), (70, 48, 34)),
         "snow": ((112, 134, 160), (232, 232, 226), (74, 80, 96), (52, 44, 40)),
         "swamp": ((104, 100, 70), (110, 62, 96), (70, 66, 48), (48, 40, 30)),
         "taiga": ((122, 84, 66), (68, 100, 74), (66, 58, 52), (50, 38, 30))}

for kind, (shirt, trim, legs, shoes) in TYPES.items():
    img = blank()

    def body(face, x, y, w, h):
        if face == "front" and y == 0 and 2 <= x <= 5:
            return None
        if y == 11:
            return shade(legs, .75)
        if (face == "front" and y == 1 and x in (2, 5)) or (y == 0 and face in ("front", "back")):
            return trim
        if face == "front" and x == 3 and 2 <= y <= 7:
            return shade(shirt, .8)
        return shade(shirt, .92) if (x + 2 * y) % 7 == 0 else shirt

    def arm(face, x, y, w, h):
        if face == "bottom" or y >= 9 and face != "top":
            return None
        return trim if y == 8 else shirt

    def leg(face, x, y, w, h):
        if face == "bottom" or y >= 9 and face != "top":
            return shade(shoes, .8 if y == 11 else 1)
        if face == "front" and y == 5:
            return shade(legs, .85)  # knee crease
        return legs

    paint(img, "body", body)
    for p in ("rarm", "larm"):
        paint(img, p, arm)
    for p in ("rleg", "lleg"):
        paint(img, p, leg)
    save(img, "cloth_" + kind)

# --- Work clothes ----------------------------------------------------------


class Job:
    def __init__(self, name):
        self.name, self.img = name, blank()

    def apron(self, c, bib=True, length=8, strap=None):
        strap = strap or shade(c, .75)

        def body(face, x, y, w, h):
            if face == "front":
                if bib and y >= 2 and 1 <= x <= 6 or y >= 7:
                    return shade(c, .82) if y == 7 else c
                if y < 2 and x in (1, 6):
                    return strap
            if y == 7:
                return strap
            if face in ("right", "left") and y > 7:
                return shade(c, .9)
            return None

        def skirt(face, x, y, w, h):
            if y < length and face in ("front", "right", "left") and (face == "front" or x == (w - 1 if face == "right" else 0)):
                return shade(c, .8) if y == length - 1 else (shade(c, .92) if x == 1 else c)
            return None

        paint(self.img, "body", body, over=True)
        for p in ("rleg", "lleg"):
            paint(self.img, p, skirt, over=True)

    def coat(self, c, trim, open_=True, length=9, sleeves=9):
        def body(face, x, y, w, h):
            if face == "front" and open_ and x in (3, 4):
                return None
            if face == "front" and (x in (2, 5) if open_ else x == 4) or y == 0 and face != "top":
                return trim
            return c

        def arm(face, x, y, w, h):
            if face == "bottom" or face != "top" and y >= sleeves:
                return None
            return trim if y == sleeves - 1 else c

        def leg(face, x, y, w, h):
            if face in ("top", "bottom") or y >= length:
                return None
            return trim if y == length - 1 else c

        paint(self.img, "body", body, over=True)
        for p in ("rarm", "larm"):
            paint(self.img, p, arm, over=True)
        for p in ("rleg", "lleg"):
            paint(self.img, p, leg, over=True)

    def belt(self, c, buckle=None, y0=8):
        paint(self.img, "body", lambda f, x, y, w, h: (buckle if buckle and f == "front" and x in (3, 4) else c) if y == y0 and f not in ("top", "bottom") else None, over=True)

    def dots(self, part, spots, c):
        paint(self.img, part, lambda f, x, y, w, h: c if (f, x, y) in spots else None, over=True)

    def cap(self, c, band=None, rows=2, crown=True, hood=False):
        def head(face, x, y, w, h):
            if face == "bottom":
                return None
            if face == "top":
                return c if crown else None
            if hood and face != "front" and y < 8 or hood and face == "front" and (x in (0, 7) or y < 2):
                return c
            if y < rows:
                return band if band and y == rows - 1 else c
            return None
        paint(self.img, "head", head, over=True)

    def gloves(self, c):
        for p in ("rarm", "larm"):
            paint(self.img, p, lambda f, x, y, w, h: c if f == "bottom" or f != "top" and y >= 8 else None, over=True)

    def strap(self, c):
        """Over the right shoulder to the left hip."""
        paint(self.img, "body", lambda f, x, y, w, h: c if f == "front" and x == min(7, y * 7 // 8) or f == "back" and x == 7 - min(7, y * 7 // 8) else None, over=True)

    def done(self):
        save(self.img, "job_" + self.name)


j = Job("none")
j.belt((96, 70, 46), (190, 170, 110))
j.done()

j = Job("nitwit")
j.coat((72, 138, 66), (48, 96, 46), open_=False, length=5)
j.belt((150, 120, 60))
j.done()

j = Job("farmer")
j.apron((86, 108, 62), bib=False, length=6)
j.belt((120, 86, 48), (200, 180, 110))
j.cap((214, 180, 86), band=(150, 60, 40), rows=2)
j.done()

j = Job("armorer")
j.apron((70, 72, 78), bib=True, length=9, strap=(40, 40, 44))
j.dots("body", {("front", x, y) for x in (1, 6) for y in (2, 5)}, (190, 196, 204))
j.gloves((52, 44, 40))
j.cap((96, 100, 108), band=(48, 50, 56), rows=3)
j.dots("head", {("front", x, 2) for x in (2, 3, 4, 5)}, (30, 34, 42))
j.done()

j = Job("weaponsmith")
j.coat((128, 40, 36), (80, 26, 24), open_=False, length=0, sleeves=4)
j.apron((40, 34, 32), bib=True, length=8)
j.belt((110, 80, 44), (200, 200, 205), y0=7)
j.gloves((60, 40, 30))
j.cap((150, 36, 32), rows=2, crown=False)
j.done()

j = Job("toolsmith")
j.apron((184, 138, 80), bib=True, length=7)
j.belt((84, 56, 34), None, y0=7)
j.dots("body", {("front", 2, y) for y in (8, 9, 10)} | {("front", 5, 8), ("front", 5, 9)}, (170, 176, 184))
j.dots("body", {("front", 1, 8), ("front", 3, 8)}, (90, 96, 106))
j.cap((70, 90, 110), band=(40, 54, 68), rows=2)
j.done()

j = Job("butcher")
j.apron((232, 230, 222), bib=True, length=8, strap=(160, 40, 40))
j.dots("body", {("front", 2, 5), ("front", 3, 6), ("front", 5, 9), ("front", 2, 10), ("front", 3, 5)}, (150, 36, 32))
j.cap((236, 236, 230), band=(170, 44, 40), rows=2)
j.done()

j = Job("cleric")  # a healer and herbalist
j.coat((228, 224, 214), (112, 70, 140), open_=False, length=10, sleeves=10)
j.belt((70, 120, 70))
j.strap((124, 92, 56))
j.dots("body", {("front", x, y) for x in (5, 6, 7) for y in (8, 9, 10)}, (140, 104, 64))
j.dots("body", {("front", 5, 7), ("front", 6, 6), ("front", 7, 7)}, (84, 160, 74))
j.cap((120, 78, 146), hood=True, rows=2)
j.done()

j = Job("librarian")
j.coat((140, 34, 44), (220, 188, 100), open_=True, length=8, sleeves=10)
j.dots("body", {("front", 0, y) for y in (5, 6, 7, 8)} | {("front", 1, y) for y in (5, 6, 7, 8)}, (60, 92, 130))
j.dots("body", {("front", 1, y) for y in (5, 6, 7, 8)}, (232, 224, 196))
j.cap((236, 232, 224), rows=1, crown=False)
# Spectacles.
j.dots("head", {("front", x, 3) for x in (1, 2, 5, 6)} | {("front", x, 5) for x in (1, 2, 5, 6)} | {("front", x, 4) for x in (0, 3, 4, 7)}, (56, 44, 30))
j.done()

j = Job("fletcher")
j.coat((74, 106, 52), (124, 88, 50), open_=True, length=4, sleeves=3)
j.strap((106, 70, 40))
j.dots("body", {("back", x, y) for x in (1, 2) for y in range(0, 8)}, (132, 90, 52))
j.dots("body", {("back", 1, 0), ("back", 2, 1)}, (236, 236, 230))
j.gloves((124, 88, 50))
j.cap((64, 100, 48), band=(46, 72, 34), rows=2)
j.dots("head", {("right", 3, 0), ("right", 4, 0), ("right", 5, 1)}, (240, 240, 235))
j.done()

j = Job("fisherman")
j.coat((228, 178, 40), (170, 124, 24), open_=False, length=7, sleeves=10)
j.dots("body", {("front", 4, y) for y in (2, 4, 6, 8)}, (60, 50, 30))
j.cap((232, 184, 44), band=(160, 116, 22), rows=3)
j.done()

j = Job("shepherd")
j.coat((236, 228, 208), (176, 140, 100), open_=True, length=6, sleeves=3)
j.dots("body", {(f, x, y) for f in ("front", "back") for x in range(8) for y in range(1, 9) if (x * 3 + y * 5) % 7 == 0 and x not in (2, 3, 4, 5)}, (206, 196, 174))
j.belt((130, 90, 54))
j.cap((150, 104, 66), band=(232, 222, 200), rows=2)
j.done()

j = Job("cartographer")
j.coat((40, 92, 118), (208, 176, 98), open_=False, length=8, sleeves=10)
j.strap((110, 74, 44))
j.dots("body", {("front", x, y) for x in (5, 6, 7) for y in (8, 9)}, (222, 204, 160))
j.cap((36, 74, 96), band=(208, 176, 98), rows=2)
# One gold-rimmed glass.
j.dots("head", {("front", x, y) for x, y in ((5, 3), (6, 3), (7, 4), (5, 5), (6, 5), (4, 4))}, (228, 190, 70))
j.done()

j = Job("mason")
j.apron((138, 138, 132), bib=True, length=6)
j.dots("body", {("front", 2, 4), ("front", 3, 4), ("front", 5, 8), ("front", 1, 10), ("front", 4, 6)}, (190, 188, 180))
j.gloves((150, 126, 92))
j.cap((196, 120, 52), band=(130, 76, 36), rows=2)
j.done()

j = Job("leatherworker")
j.apron((126, 74, 40), bib=True, length=10, strap=(70, 42, 24))
j.coat((98, 62, 40), (70, 42, 24), open_=True, length=0, sleeves=3)
j.gloves((96, 56, 30))
j.dots("body", {("front", x, 8) for x in (1, 2, 5, 6)}, (80, 46, 26))
j.done()

j = Job("trader")
j.coat((46, 88, 168), (196, 58, 48), open_=False, length=11, sleeves=10)
j.belt((226, 190, 76), (120, 70, 40))
j.dots("body", {("front", x, y) for x in range(8) for y in (3, 4) if (x + y) % 2 == 0}, (226, 190, 76))
j.cap((46, 88, 168), hood=True, rows=2)
j.done()

j = Job("other")  # grey: tinted from the profession's id
j.coat((196, 196, 196), (130, 130, 130), open_=True, length=5)
j.apron((230, 230, 230), bib=True, length=7)
j.done()

# --- The wide brim of a straw hat ------------------------------------------

img = Image.new("RGBA", (64, 16), (0, 0, 0, 0))
for y in range(16):
    for x in range(64):
        k = 1 + rnd.uniform(-.14, .14) - (.12 if (x + y) % 3 == 0 else 0)
        img.putpixel((x, y), shade((216, 182, 90), k))
save(img, "brim")
