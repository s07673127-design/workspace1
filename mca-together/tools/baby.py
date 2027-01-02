"""The baby in its blanket: item models and textures, both made here. Needs Pillow."""
import json, pathlib, random
from PIL import Image
ASSETS = pathlib.Path(__file__).parent.parent / "src/main/resources/assets/mcatogether"
SIZE, DENSE = 128, 2          # pixels of the texture, pixels for each sixteenth of a block
SKIN, DARK_SKIN = (238, 192, 160), (224, 170, 140)
LIGHT = {"up": 1.06, "north": .97, "south": .95, "east": .93, "west": .93, "down": .80}


def clamp(c, f=1.0):
    return tuple(max(0, min(255, round(v * f))) for v in c) + (255,)


def face(px, w, h, hair):
    """Seen from above, hair towards the top: big open eyes, a small smile and red cheeks."""
    for x in range(w):
        for y in range(2 if x in (0, 1, w - 2, w - 1) else 1):
            px[x, y] = clamp(hair, .95 + .1 * ((x * 7 + y) % 3) / 2)
    for left in (2, w - 4):
        for x in range(2):
            for y in range(5, 8):
                px[left + x, y] = (54, 38, 36, 255)
            px[left + x, 7] = (120, 84, 62, 255)
        px[left, 5] = (255, 255, 255, 255)
    for x in (1, 2, w - 3, w - 2):
        px[x, 8] = (246, 160, 146, 255)
    for x in (w // 2 - 2, w // 2 + 1):
        px[x, 9] = (206, 112, 104, 255)
    for x in (w // 2 - 1, w // 2):
        px[x, 10] = (196, 88, 90, 255)


class Baby:
    def __init__(self, cloth, trim, hair, seed):
        self.colour = {"cloth": cloth, "trim": trim, "hair": hair, "skin": SKIN, "ear": DARK_SKIN, "white": (250, 246, 236), "lining": (252, 244, 230)}
        self.image = Image.new("RGBA", (SIZE, SIZE))
        self.random = random.Random(seed)
        self.elements, self.x, self.y, self.row = [], 0, 0, 0

    def place(self, w, h):
        if self.x + w > SIZE:
            self.x, self.y, self.row = 0, self.y + self.row, 0
        assert self.y + h <= SIZE, "texture is full"
        at = self.x, self.y
        self.x += w
        self.row = max(self.row, h)
        return at

    def paint(self, side, w, h, kind, front):
        part = Image.new("RGBA", (w, h))
        px = part.load()
        base = self.colour[kind]
        for x in range(w):
            for y in range(h):
                f = LIGHT[side] * (1 + self.random.uniform(-.025, .025))
                # Darker towards the edges: the boxes look round.
                edge = min(x, y, w - 1 - x, h - 1 - y)
                if min(w, h) > 4:
                    f *= (.86, .95)[edge] if edge < 2 else 1.0
                if kind == "hair" and x % 3 == 0:
                    f *= .9
                c = base
                if kind == "cloth" and min(w, h) > 8:
                    # Little dots on the blanket.
                    if (x % 6, y % 6) in ((2, 2), (5, 5)):
                        c = (255, 250, 242)
                px[x, y] = clamp(c, f)
        if front == "face" and side == "up":
            face(px, w, h, self.colour["hair"])
        return part

    def box(self, kind, low, high, front=None, turn=None):
        size = [b - a for a, b in zip(low, high)]
        faces = {}
        for side, (a, b) in {"up": (0, 2), "down": (0, 2), "north": (0, 1), "south": (0, 1), "east": (2, 1), "west": (2, 1)}.items():
            w, h = (max(1, round(size[i] * DENSE)) for i in (a, b))
            x, y = self.place(w, h)
            self.image.paste(self.paint(side, w, h, kind, front), (x, y))
            f = 16 / SIZE
            faces[side] = {"uv": [x * f, y * f, (x + w) * f, (y + h) * f], "texture": "#t"}
        e = {"from": low, "to": high, "faces": faces}
        if turn:
            axis, angle, origin = turn
            e["rotation"] = {"angle": angle, "axis": axis, "origin": origin}
        self.elements.append(e)

    def blanket(self, full):
        rise = 0 if full else -2.6
        self.box("cloth", [3.9, 4, 7.2], [12.1, 9.4 + rise, 13.2])
        self.box("cloth", [4.5, 4.4, 7.4], [11.5, 10.2 + rise, 12.4])
        self.box("cloth", [4.6, 4.2, 13.2], [11.4, 8.8 + rise, 15.2])
        self.box("trim", [3.7, 4.6, 9.9], [12.3, 9.7 + rise, 10.9])
        self.box("trim", [4.3, 5, 10.0], [11.7, 10.5 + rise, 10.8])
        # The hood behind and beside the head.
        self.box("cloth", [3.6, 3.6, 0], [12.4, 5.2, 7.6])
        self.box("cloth", [3.4, 4.4, .6], [4.6, 7.8 + rise / 2, 7.6])
        self.box("cloth", [11.4, 4.4, .6], [12.6, 7.8 + rise / 2, 7.6])
        self.box("cloth", [4.2, 4.4, -.6], [11.8, 7.8 + rise / 2, .6])
        self.box("trim", [3.9, 7.4 + rise / 2, 0], [4.7, 8.2 + rise / 2, 7.4])
        self.box("trim", [11.3, 7.4 + rise / 2, 0], [12.1, 8.2 + rise / 2, 7.4])
        self.box("trim", [4.6, 7.4 + rise / 2, -.3], [11.4, 8.2 + rise / 2, .5])

    def child(self, girl):
        # Head, rounded with two smaller boxes on its sides and one on top.
        self.box("skin", [5, 4.8, .9], [11, 10.6, 7], front="face")
        self.box("skin", [4.6, 5.4, 1.5], [11.4, 9.9, 6.6])
        self.box("hair", [4.9, 5, .5], [11.1, 10.4, 1.7])
        self.box("hair", [4.5, 5.2, 1.2], [11.5, 9.3, 3.2])
        self.box("hair", [7.2, 10.2, .7], [8.8, 11.3, 2.1], turn=("y", 22.5, [8, 10.6, 1.4]))
        self.box("ear", [4.1, 7.1, 3.7], [4.9, 8.7, 5.1])
        self.box("ear", [11.1, 7.1, 3.7], [11.9, 8.7, 5.1])
        self.box("skin", [7.5, 10.5, 4.3], [8.5, 11.0, 5])
        # Arms in white sleeves, the hands meet on the chest.
        for side in (-1, 1):
            a = lambda x: 8 + side * x
            span = lambda p, q: (min(a(p), a(q)), max(a(p), a(q)))
            lo, hi = span(1.5, 4.1)
            turn = ("y", 22.5 * side, [a(2.8), 10, 8.2])
            self.box("white", [lo, 9.2, 7.4], [hi, 11.2, 9.2], turn=turn)
            lo, hi = span(.3, 1.7)
            self.box("skin", [lo, 9.5, 7.6], [hi, 11.0, 9.1], turn=turn)
        # Two feet lift the cloth.
        self.box("cloth", [5.1, 8, 13], [7.6, 9.9, 15.0])
        self.box("cloth", [8.4, 8, 13], [10.9, 9.9, 15.0])
        if girl:
            self.box("trim", [5.5, 10.2, .6], [7, 11.6, 1.8], turn=("z", 22.5, [6.2, 10.8, 1.2]))
            self.box("trim", [9, 10.2, .6], [10.5, 11.6, 1.8], turn=("z", -22.5, [9.8, 10.8, 1.2]))


DISPLAY = {
    "gui": {"rotation": [52, 20, 0], "translation": [0, .3, 0], "scale": [.92, .92, .92]},
    "ground": {"translation": [0, 2, 0], "scale": [.55, .55, .55]},
    "fixed": {"rotation": [90, 0, 0], "scale": [.8, .8, .8]},
    "thirdperson_righthand": {"rotation": [0, 90, 0], "translation": [1.5, 2.5, -1], "scale": [.66, .66, .66]},
    "thirdperson_lefthand": {"rotation": [0, 90, 0], "translation": [1.5, 2.5, -1], "scale": [.66, .66, .66]},
    "firstperson_righthand": {"rotation": [56, -40, 59], "translation": [-3, 3, 0], "scale": [.7, .7, .7]},
    "firstperson_lefthand": {"rotation": [56, -40, 59], "translation": [-3, 3, 0], "scale": [.7, .7, .7]},
}


def write(name, baby, overrides=None):
    model = {"gui_light": "side", "textures": {"t": "mcatogether:item/" + name, "particle": "mcatogether:item/" + name}, "elements": baby.elements, "display": DISPLAY}
    if overrides:
        model["overrides"] = overrides
    (ASSETS / "models/item" / (name + ".json")).write_text(json.dumps(model, indent=1) + "\n")
    baby.image.save(ASSETS / "textures/item" / (name + ".png"))


for name, look in {"baby_boy": ((150, 186, 226), (96, 138, 196), (104, 72, 48), 1), "baby_girl": ((242, 176, 200), (210, 116, 154), (150, 98, 54), 2)}.items():
    baby = Baby(*look)
    baby.blanket(True)
    baby.child(name == "baby_girl")
    # As in MCA: what is left in the hand when the baby is no longer there.
    write(name, baby, [{"predicate": {"invalidated": 1}, "model": "mcatogether:item/" + name + "_empty"}])
    empty = Baby(*look)
    empty.blanket(False)
    write(name + "_empty", empty)
