"""Bakes the surface maps of the mod. Needs numpy, scipy and Pillow: python textures.py <name|all> <output folder>"""
import sys, os
import numpy as np
from PIL import Image

def sphere(w, h):
    lon = (np.arange(w) + .5) / w * 2 * np.pi - np.pi
    lat = np.pi / 2 - (np.arange(h) + .5) / h * np.pi
    lon, lat = np.meshgrid(lon, lat)
    return np.stack([np.cos(lat) * np.cos(lon), np.sin(lat), np.cos(lat) * np.sin(lon)], -1).astype(np.float32), lat

class Noise:
    def __init__(self, seed):
        r = np.random.default_rng(seed)
        self.p = np.tile(r.permutation(256), 3).astype(np.int32)
        g = r.normal(size=(256, 3)); self.g = (g / np.linalg.norm(g, axis=1, keepdims=True)).astype(np.float32)
    def __call__(self, x):
        i = np.floor(x).astype(np.int32); f = x - i; i &= 255
        u = f * f * f * (f * (f * 6 - 15) + 10)
        out = 0
        for c in range(8):
            o = np.array([c & 1, c >> 1 & 1, c >> 2 & 1])
            q = i + o
            h = self.p[self.p[self.p[q[..., 0]] + q[..., 1]] + q[..., 2]]
            w = np.prod(np.where(o, u, 1 - u), -1)
            out = out + w * np.einsum('...k,...k->...', self.g[h], f - o)
        return out * 1.6

def fbm(n, x, octaves, gain=.5, ridged=False):
    a, s, t = 1., 0., 0.
    for o in range(octaves):
        v = n(x * 2 ** o + o * 17.3)
        if ridged: v = 1 - 2 * np.abs(v)
        s = s + a * v; t += a; a *= gain
    return s / t

def step(a, b, x):
    t = np.clip((x - a) / (b - a), 0, 1); return t * t * (3 - 2 * t)
def mix(a, b, t):
    t = np.asarray(t)[..., None]; return np.asarray(a, np.float32) * (1 - t) + np.asarray(b, np.float32) * t
def ramp(x, stops):
    xs = [s[0] for s in stops]; return np.stack([np.interp(x, xs, [s[1][k] for s in stops]) for k in range(3)], -1)
def relief(h, strength):
    dx = np.roll(h, -1, 1) - np.roll(h, 1, 1); dy = np.roll(h, -1, 0) - np.roll(h, 1, 0)
    return np.clip(1 + (-dx - dy) * strength * h.shape[1] / 2048, .55, 1.5)[..., None]
def craters(p, count, small, big, seed):
    r = np.random.default_rng(seed); H = p.shape[0]
    out = np.zeros(p.shape[:2], np.float32)
    for k in range(count):
        c = r.normal(size=3); c /= np.linalg.norm(c)
        rad = small * (big / small) ** (r.random() ** 3)
        lat = np.arcsin(c[1]); a = int((np.pi / 2 - lat - 1.7 * rad) / np.pi * H); b = int((np.pi / 2 - lat + 1.7 * rad) / np.pi * H) + 2
        a = max(a, 0); b = min(b, H)
        d = np.arccos(np.clip(p[a:b] @ c.astype(np.float32), -1, 1)) / rad
        bowl = np.where(d < 1, (d * d - 1) * .9, 0) + np.exp(-((d - 1) / .13) ** 2) * .55 + np.exp(-(d / .16) ** 2) * .4
        out[a:b] += bowl * (rad / big) ** .35 * (d < 1.7)
    return out
def save(name, rgb, alpha=None):
    a = np.clip(rgb, 0, 1)
    if alpha is not None: a = np.concatenate([a, np.clip(alpha, 0, 1)[..., None]], -1)
    Image.fromarray((a * 255 + .5).astype(np.uint8)).save(os.path.join(OUT, name + '.png'), optimize=True)

def blue():
    p, lat = sphere(2048, 1024); n, m = Noise(11), Noise(12)
    warp = np.stack([fbm(m, p * 1.6 + k * 9, 4) for k in range(3)], -1)
    h = fbm(n, p * 1.35 + warp * .55, 9, .53) + .05
    mount = fbm(m, p * 5 + warp, 7, .55, True)
    land = step(.035, .05, h)
    al = np.abs(np.sin(lat)); wet = fbm(n, p * 2.6 + 40, 6) + .25 * np.cos(lat * 6)
    ground = ramp(wet + .1, [(-.35, (.66, .53, .33)), (-.1, (.53, .47, .25)), (.08, (.20, .36, .13)), (.4, (.06, .23, .09))])
    ground = mix(ground, (.40, .35, .29), step(.25, .6, mount) * step(.09, .28, h) * .85)
    ground = mix(ground, (.93, .95, .98), np.clip(step(.45, .7, mount) * step(.16, .33, h) + step(.80, .90, al + .22 * fbm(m, p * 6, 5)), 0, 1))
    sea = ramp(h, [(-.6, (.006, .035, .15)), (-.2, (.012, .075, .27)), (-.02, (.02, .17, .42)), (.035, (.07, .42, .55))])
    ice = step(.88, .93, al + .2 * fbm(n, p * 7, 5))
    sea = mix(sea, (.86, .92, .97), ice)
    c = sea * (1 - land[..., None]) + ground * land[..., None] * relief(h + mount * .12, 9)
    save('blue_world', c, .15 + .85 * (1 - land) * (1 - ice))

def burning():
    p, lat = sphere(2048, 1024); n, m = Noise(21), Noise(22)
    warp = np.stack([fbm(m, p * 2 + k * 9, 4) for k in range(3)], -1)
    h = fbm(n, p * 1.7 + warp * .5, 9, .55); cr = craters(p, 620, .009, .24, 5)
    c = ramp(h, [(-.5, (.085, .028, .024)), (-.12, (.21, .062, .042)), (.12, (.34, .11, .066)), (.45, (.50, .23, .14))])
    c = c * relief(h * .8 + cr * .10, 11) * (1 + np.clip(cr, -.6, .7) * .35)[..., None]
    vein = fbm(m, p * 3.2 + warp * .9, 7, .56, True); region = step(-.03, .24, fbm(n, p * 1.5 + 70, 5))
    lava = step(.62, .80, vein) * region + step(.17, .36, -h) * region * .95 * step(.0, .5, vein)
    pits = step(-.1, -.5, cr) * step(.05, .25, fbm(m, p * 2 + 5, 3)); lava = np.clip(lava + pits * .75, 0, 1)
    c = c * (1 - .75 * step(.02, .5, lava) * (1 - lava))[..., None]
    save('burning_world', c, lava)

def clouds():
    p, lat = sphere(2048, 1024); n, m = Noise(31), Noise(32)
    r = np.random.default_rng(8); q = p.copy()
    for k in range(26):   # cyclones: turn the domain around random points
        c = r.normal(size=3); c[1] *= .7; c /= np.linalg.norm(c); rad = r.uniform(.12, .42)
        d = np.arccos(np.clip(p @ c.astype(np.float32), -1, 1)); a = (np.exp(-(d / rad) ** 2) * r.uniform(2.5, 5) * np.sign(c[1]))[..., None]
        q = q * np.cos(a) + np.cross(c, q) * np.sin(a) + c * (q @ c)[..., None] * (1 - np.cos(a))
    q = q.astype(np.float32); s = q * np.array([1, 2.1, 1], np.float32)
    warp = np.stack([fbm(m, s * 2 + k * 9, 4) for k in range(3)], -1)
    a = fbm(n, s * 1.9 + warp * .7, 9, .56); a = step(.0, .42, a + .10 * np.cos(lat * 5))
    b = step(.02, .5, fbm(m, s * 1.5 + warp * 1.1 + 30, 8, .55))
    d = fbm(n, p * 14, 6, .62) * .5 + .5
    save('clouds', np.stack([a, b, d], -1))

LIVING = 'living'
WORLDS = [  # kind, palette low to high
 (LIVING, [(.02,.10,.30),(.05,.35,.50),(.18,.40,.13),(.55,.50,.30)]), ('gas', [(.55,.36,.22),(.85,.70,.50),(.95,.88,.74),(.62,.33,.20)]),
 ('desert', [(.42,.20,.09),(.70,.40,.18),(.86,.60,.32),(.95,.80,.55)]), ('ice', [(.45,.65,.80),(.70,.86,.94),(.93,.97,1.),(.35,.50,.72)]),
 ('lava', [(.05,.03,.03),(.14,.07,.06),(.25,.12,.09),(1.,.45,.08)]), (LIVING, [(.03,.05,.22),(.16,.14,.48),(.46,.14,.42),(.80,.50,.62)]),
 ('gas', [(.10,.22,.52),(.20,.42,.75),(.52,.74,.92),(.12,.30,.62)]), ('rock', [(.20,.19,.19),(.38,.36,.35),(.56,.54,.51),(.72,.70,.66)]),
 ('ocean', [(.00,.12,.25),(.01,.26,.42),(.05,.46,.55),(.40,.80,.80)]), ('toxic', [(.30,.34,.05),(.56,.60,.14),(.76,.80,.32),(.88,.90,.62)]),
 ('gas', [(.40,.16,.34),(.70,.36,.56),(.92,.66,.74),(.56,.24,.46)]), (LIVING, [(.01,.16,.22),(.03,.40,.42),(.42,.30,.10),(.80,.62,.32)]),
 ('desert', [(.30,.08,.05),(.55,.17,.09),(.72,.30,.17),(.86,.50,.34)]), ('ice', [(.55,.50,.70),(.78,.74,.90),(.97,.95,1.),(.40,.36,.60)]),
 ('rock', [(.12,.10,.13),(.24,.20,.25),(.36,.32,.36),(.52,.47,.48)]), ('gas', [(.62,.60,.40),(.86,.84,.62),(.97,.96,.84),(.70,.62,.36)]),
 (LIVING, [(.02,.13,.36),(.06,.42,.62),(.10,.33,.12),(.60,.56,.40)])]
def tile(k):
    p, lat = sphere(512, 256)
    n, m = Noise(100 + k), Noise(200 + k)
    warp = np.stack([fbm(m, p * 2 + i * 9, 4) for i in range(3)], -1)
    if k == 17:   # the moon
        h = fbm(n, p * 1.6 + warp * .4, 7, .55); cr = craters(p, 420, .02, .22, 9)
        c = ramp(h, [(-.35, (.30, .30, .32)), (-.05, (.42, .42, .43)), (.08, (.68, .67, .65)), (.4, (.82, .81, .78))])
        return c * relief(h * .3 + cr * .12, 14) * (1 + np.clip(cr, -.5, .8) * .22)[..., None]
    kind, c = WORLDS[k]; at = lambda v: ramp(v, [(-.4, c[0]), (-.02, c[1]), (.06, c[2]), (.4, c[3])])
    h = fbm(n, p * 1.7 + warp * .6, 7, .55); al = np.abs(np.sin(lat))
    if kind in (LIVING, 'ocean'):
        h = h - (.22 if kind == 'ocean' else 0)
        v = at(h) * relief(h * (h > .02), 14); v = mix(v, (.93, .96, 1), step(.82, .93, al + .2 * fbm(m, p * 5, 4)))
        return mix(v, (.97, .98, 1), step(.05, .42, fbm(m, p * np.array([2, 4, 2]) + warp * 1.2 + 9, 7, .56)) * .9)
    if kind == 'gas':
        y = lat + .10 * fbm(n, p * np.array([3, 9, 3]) + warp, 5)
        v = ramp(np.sin(y * (9 + k % 5)) * .28 + .16 * np.sin(y * 23 + k) + .12 * fbm(m, p * np.array([2, 16, 2]), 5), [(-.4, c[0]), (-.1, c[1]), (.15, c[2]), (.4, c[3])])
        s = np.array([np.cos(.4) * np.cos(k), -.38, np.cos(.4) * np.sin(k)]); s /= np.linalg.norm(s)
        e = p - s; d = np.sqrt(e[..., 0] ** 2 + e[..., 2] ** 2 + (2 * e[..., 1]) ** 2)
        return mix(v, np.array(c[3]) * .8, np.exp(-(d / .24) ** 2) * .85)
    if kind == 'lava':
        r = fbm(m, p * 3 + warp, 6, .55, True); return mix(ramp(h, [(-.4, c[0]), (0, c[1]), (.4, c[2])]) * relief(h, 12), c[3], step(.55, .8, r))
    if kind == 'toxic':
        return ramp(fbm(n, p * np.array([1.6, 5, 1.6]) + warp * 1.6, 7, .55), [(-.4, c[0]), (-.1, c[1]), (.15, c[2]), (.4, c[3])])
    cr = craters(p, 260, .02, .22, k) if kind == 'rock' else craters(p, 60, .02, .15, k) * .5
    v = ramp(h, [(-.4, c[0]), (-.1, c[1]), (.15, c[2]), (.4, c[3])]) * relief(h * .7 + cr * .1, 12)
    if kind == 'ice': v = mix(v, c[3], step(.72, .86, fbm(m, p * 4 + warp * .5, 6, .55, True)) * .7)
    if kind == 'desert': v = mix(v, (.96, .93, .90), step(.90, .96, al + .1 * fbm(m, p * 6, 4)))
    return v
def worlds():
    a = np.zeros((1280, 2048, 3), np.float32)   # 4 x 5 tiles; 17 worlds, then the moon
    for k in range(18): a[k // 4 * 256:k // 4 * 256 + 256, k % 4 * 512:k % 4 * 512 + 512] = tile(k)
    save('worlds', a)

OUT = sys.argv[2]
for f in (blue, burning, clouds, worlds):
    if sys.argv[1] in ('all', f.__name__): f()
