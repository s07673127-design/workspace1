"""Packs the boxes of a model into a texture and paints them; the pattern follows the shape because it is computed in space."""
import math
import numpy as np
from PIL import Image


def rgb(h): return np.array([int(h[i:i + 2], 16) for i in (0, 2, 4)], float)


def rot(r):
    (sx, cx), (sy, cy), (sz, cz) = [(math.sin(a), math.cos(a)) for a in r]
    X = np.array([[1, 0, 0], [0, cx, -sx], [0, sx, cx]]); Y = np.array([[cy, 0, sy], [0, 1, 0], [-sy, 0, cy]])
    Z = np.array([[cz, -sz, 0], [sz, cz, 0], [0, 0, 1]])
    return Z @ Y @ X


def place(model):
    """Bind matrices: name -> (rotation, origin)."""
    out = {}
    for p in model.parts:
        R, o = out[p['parent']] if p['parent'] else (np.eye(3), np.zeros(3))
        out[p['name']] = (R @ rot(p['rot']), o + R @ np.array(p['pivot'], float))
    return out


def dims(s): return [max(0 if v == 0 else 1, math.ceil(v - 1e-6)) for v in s]


def pack(model):
    """Shelf packing; returns the texture size and sets c['uv']."""
    cubes = [c for p in model.parts for c in p['cubes']]
    cubes.sort(key=lambda c: -(dims(c['s'])[2] + dims(c['s'])[1]))
    for W, H in ((64, 64), (128, 64), (128, 128), (256, 128), (256, 256)):
        x = y = shelf = 0
        ok = True
        for c in cubes:
            a, b, d = dims(c['s'])
            w, h = 2 * (a + d) + 1, b + d + 1
            if w > W: ok = False; break
            if x + w > W: x, y, shelf = 0, y + shelf, 0
            if y + h > H: ok = False; break
            c['uv'] = (x, y); x += w; shelf = max(shelf, h)
        if ok: return W, H
    raise ValueError('too big')


def faces(c):
    """(face name, u, v, width, height, function (i, j in 0..1) -> point in the cube 0..1, normal). The layout of ModelPart.Cube."""
    a, b, d = dims(c['s']); u, v = c['uv']
    return [('top', u + d, v, a, d, lambda i, j: (i, 0, 1 - j), (0, -1, 0)),
            ('bottom', u + d + a, v, a, d, lambda i, j: (i, 1, 1 - j), (0, 1, 0)),
            ('west', u, v + d, d, b, lambda i, j: (0, j, 1 - i), (-1, 0, 0)),
            ('north', u + d, v + d, a, b, lambda i, j: (i, j, 0), (0, 0, -1)),
            ('east', u + d + a, v + d, d, b, lambda i, j: (1, j, i), (1, 0, 0)),
            ('south', u + 2 * d + a, v + d, a, b, lambda i, j: (1 - i, j, 1), (0, 0, 1))]


class Noise:
    def __init__(self, seed):
        r = np.random.default_rng(seed); self.g = r.random((16, 16, 16)); self.r = r

    def __call__(self, p, s):
        q = np.asarray(p, float) / s + 100; i = np.floor(q).astype(int); f = q - i; f = f * f * (3 - 2 * f); t = 0
        for a in (0, 1):
            for b in (0, 1):
                for c in (0, 1):
                    w = (f[0] if a else 1 - f[0]) * (f[1] if b else 1 - f[1]) * (f[2] if c else 1 - f[2])
                    t += w * self.g[(i[0] + a) % 16, (i[1] + b) % 16, (i[2] + c) % 16]
        return t

    def cell(self, p, s):
        """Distance to the nearest scattered point and to the second nearest one, in cells."""
        q = np.asarray(p, float) / s + 100; i = np.floor(q).astype(int); best = [9, 9]
        for a in (-1, 0, 1):
            for b in (-1, 0, 1):
                for c in (-1, 0, 1):
                    k = i + (a, b, c); g = self.g
                    o = np.array([g[k[0] % 16, k[1] % 16, k[2] % 16], g[k[1] % 16, k[2] % 16, (k[0] + 5) % 16], g[k[2] % 16, (k[0] + 9) % 16, k[1] % 16]])
                    e = float(np.linalg.norm(k + o - q))
                    if e < best[0]: best = [e, best[0]]
                    elif e < best[1]: best[1] = e
        return best


LIMBS = ('leg', 'shin', 'arm', 'thigh', 'claw', 'finger', 'cleg', 'palp', 'antenna')


def pattern(sk, p, n, part, noise, h):
    """The colour of skin at point p (x, y down, z); h = 0 at the back, 1 at the belly."""
    base, belly = rgb(sk['base']), rgb(sk['belly'])
    k = sk.get('pattern', 'plain'); cs = [rgb(c) for c in sk.get('colors', [])]
    x, y, z = p; per = sk.get('period', 6); w = sk.get('width', 1.5)
    col = base
    wob = (noise(p, 3) - .5) * 1.6
    if k == 'bands' or k == 'segments':
        if (z + wob * .6) % per < w: col = cs[0]
    elif k == 'rings':
        t = z % sum(sk['widths'])
        for c, ww in zip(cs, sk['widths']):
            if t < ww: col = c; break
            t -= ww
        return col
    elif k == 'chevrons':
        if (z + abs(x) * .8 + wob * .4) % per < w: col = cs[0]
    elif k == 'zigzag':
        d = abs(x + (abs((z % per) - per / 2) - per / 4) * 1.1)
        if n[1] < -.5: col = cs[1] if d < .9 else base
        elif (z % per) < 1.4 and h < .7: col = cs[0]
    elif k == 'diamonds':
        t = abs((z % per) - per / 2) / (per / 2)
        d = abs(x) * .55 / 2 + t if n[1] < -.3 else .55 + (h * 1.3) * .5 + abs(t - .5) * .9
        if n[1] < -.3:
            col = cs[0] if d < .62 else (cs[1] if d < .82 else base)
            if len(cs) > 2 and d < .3: col = cs[2]
        elif abs(t - .15) < .22 + .25 * (1 - h): col = cs[0]
    elif k == 'spots':
        if noise.cell(p, sk['size'])[0] < .36 and h < .92: col = cs[0]
    elif k == 'rosettes':
        if any(part.startswith(q) for q in LIMBS) or part in ('head', 'jaw', 'neck') or part.startswith('tail'):
            if noise.cell(p, sk['size'] * .55)[0] < .4: col = cs[0]
        else:
            d = noise.cell(p, sk['size'])[0]
            col = cs[1] if d < .26 else (cs[0] if d < .5 and noise(p * 3.1, 2.2) > .3 else base)
    elif k == 'rings2':
        d = noise.cell(p, sk['size'])[0]
        col = cs[1] if d < .16 else (cs[0] if d < .36 else (cs[1] if d < .46 else base))
    elif k == 'blotch':
        if noise(p, sk['size']) > .55: col = cs[0]
    elif k == 'patches':
        v = noise(p, sk['size'])
        col = cs[0] if v > .6 else (cs[1] if v < .36 else base)
    elif k == 'speckle':
        v = noise(p, 1.7)
        col = cs[0] if v > .64 else (cs[1] if len(cs) > 1 and v < .34 else base)
    elif k == 'net':
        a, b = noise.cell(p, 2.6)
        if b - a < .17: col = cs[0]
    elif k == 'saddle':
        if h < .36 and part in ('body', 'neck', 'head') or part.startswith('tail') and h < .3: col = cs[0]
    elif k == 'sideband':
        if .25 < h < .6 and part == 'body': col = cs[0]
    elif k == 'dorsal':
        if abs(x) < .9 and n[1] < -.2: col = cs[0]
    elif k == 'edge':
        if abs(x) > 2.6 and z % 3 < 1.6: col = cs[0]
    elif k == 'sidestripes':
        if .12 < h < .55 and (z + wob) % per < 1.3: col = cs[0]
    elif k == 'wingbars':
        if h > .85: col = belly
    limb = any(part.startswith(q) for q in LIMBS)
    if h > .7 and not limb:
        t = min(1, (h - .7) / .18); col = col * (1 - t) + belly * t
    return col


def shade(c, n, g):
    f = {-1: 1.06, 1: .80}.get(round(n[1]), .94 if abs(n[0]) > .5 else .97)
    return c * f * g


def material(sk, m, p, n, i, j, w, h, noise, z01):
    """Colour and alpha of a special part."""
    get = lambda key, d: rgb(sk.get(key, d))
    a = 255
    if m == 'eye': c = get('eye', '000000'); c = c + 60 if i < .5 and j < .5 and w > 1 else c
    elif m in ('tooth',): c = rgb('efe8d2')
    elif m == 'claw': c = get('claw', '2a2320')
    elif m == 'horn': c = get('horn', 'c9b98f')
    elif m == 'nose': c = rgb('1a1412')
    elif m == 'tongue': c = rgb('d0485a')
    elif m in ('leg', 'leg2'):
        c = get('leg', sk['base'])
        if m == 'leg2' and 'band' in sk and int(p[0] * .7) % 2: c = rgb(sk['band'])
    elif m == 'mark': c = rgb(sk.get('mark', 'd01818'))
    elif m == 'wing' and 'crest' not in sk:
        vein = min(abs(j * h - k) for k in (0, 1.6, 3.2)) < .5 or i < .06
        c = rgb('5a4a34') if vein else rgb('cfc7a8'); a = 255 if vein else 120
    elif m in ('wing', 'wingtip'):
        bar = int(z01 * 4 + noise(p, 3)) % 2 and n[1] > 0
        c = get('belly', 'ffffff') if n[1] > 0 and not bar else get('base', '333333')
        if n[1] < 0: c = get('base', '333333') if noise(p, 2) > .35 else get('alt', '222222')
        if m == 'wingtip' and (p[0] % 3 < .8) and z01 > .55: c = get('alt', '222222')
    elif m == 'tail': c = rgb(sk['colors'][0]) if int(z01 * 5) % 2 else get('alt', '222222')
    elif m == 'fin': c = get('fin', sk['alt']); a = 235
    elif m == 'sail':
        c = rgb('e58ad8') * (1 - j) + rgb('9ab0f4') * j; a = 190
    elif m == 'float': c = rgb('b9a6ee') * (1 - z01) + rgb('86b4f2') * z01 + (noise(p, 2) - .5) * 40; a = 200
    elif m == 'hood':
        c = get('hood', sk['base'])
        if n[1] < 0 and abs(abs(p[0]) - 2) < .9 and .3 < z01 < .8: c = get('belly', 'ffffff')
        elif n[1] > 0: c = get('belly', 'ffffff') * (.85 if int(z01 * 5) % 2 else 1)
    elif m == 'skin2': c = get('alt', sk['base'])
    elif m == 'cape': c = get('cape', sk['alt']) if abs(p[0]) > 1 else get('base', '000000')
    elif m == 'head': c = get('headcol', sk['base'])
    elif m == 'ear': c = get('ear', sk['base']) * (.7 if n[2] < 0 else 1)
    elif m == 'muzzle': c = get('muzzle', sk['base'])
    elif m == 'collar': c = get('collar', sk['alt'])
    elif m == 'mane': c = get('mane', sk['alt'])
    elif m == 'sock': c = get('sock', sk['base'])
    elif m == 'siphon': c = get('siphon', sk['alt']) if int(z01 * 5) % 2 else rgb('f0e0d0')
    else: c = get(m, sk['alt'])
    return c, a


def paint(model, sk, seed):
    W, H = pack(model)
    img = np.zeros((H, W, 4), np.uint8); noise = Noise(seed); B = place(model); rnd = np.random.default_rng(seed + 1)
    # The height of the animal at each point of its length decides where back and belly are.
    span = {}
    for p in model.parts:
        R, o = B[p['name']]
        ys = [(o + R @ (np.array(c['o']) + np.array(c['s']) * q))[1] for c in p['cubes'] if c['mat'] in (None, 'hood', 'thorax') for q in ((0, 0, 0), (1, 1, 1), (0, 1, 0), (0, 0, 1), (1, 1, 0), (0, 1, 1))]
        if ys: span[p['name']] = (min(ys), max(ys))
    for p in model.parts:
        R, o = B[p['name']]; name = p['name']
        for c in p['cubes']:
            for fn, u, v, w, h, f, nn in faces(c):
                if w == 0 or h == 0: continue
                n = R @ np.array(nn, float); n = np.round(n, 3)
                for j in range(h):
                    for i in range(w):
                        q = np.array(f((i + .5) / w, (j + .5) / h)); loc = np.array(c['o']) + np.array(c['s']) * q; P = o + R @ loc
                        a = 255
                        if c['mat'] in (None, 'thorax'):
                            lo, hi = span.get(name, (0, 24)); ht = (P[1] - lo) / max(.1, hi - lo)
                            if fn == 'bottom' and hi - lo < 3 and not any(name.startswith(l) for l in LIMBS): ht = 1
                            if c['mat'] == 'thorax' and 'thorax' in sk: col = rgb(sk['thorax'])
                            elif name in ('head',) and 'headcol' in sk: col = rgb(sk['headcol']) if ht < .75 else rgb(sk['belly']) * .5 + rgb(sk['headcol']) * .5
                            else: col = pattern(sk, P, n, name, noise, ht)
                            if name.startswith('shin') and 'sock' in sk: col = rgb(sk['sock'])
                            if name == 'head' and 'mask' in sk and nn[2] < 0 and abs(P[0]) > 1: col = rgb(sk['mask'])
                            if 'tailtip' in sk and name.startswith('tail') and int(name[4:]) >= 4: col = rgb(sk['tailtip'])
                            if 'chest' in sk and name == 'body' and fn == 'north' and abs(ht - .55 + abs(P[0]) * .06) < .09: col = rgb(sk['chest'])
                        else:
                            col, a = material(sk, c['mat'], P, n, (i + .5) / w, (j + .5) / h, w, h, noise, q[2])
                        g = 1 + (rnd.random() - .5) * (.16 if sk.get('shaggy') else .09) + (noise(P, 2.5) - .5) * .16
                        if sk.get('gloss') and n[1] < -.4 and (i + j) % 5 == 0 and c['mat'] != 'eye': g += .22
                        if c['mat'] == 'eye': g = 1
                        img[v + j, u + i] = [*np.clip(shade(col, n, g), 0, 255), a]
    return Image.fromarray(img), W, H


def preview(model, img, size=240, yaw=-.7, pitch=.45, zoom=None):
    """A quick picture of the model at rest, drawn face by face from back to front."""
    from PIL import ImageDraw
    px = np.asarray(img); B = place(model); V = rot((pitch, 0, 0)) @ rot((0, yaw + math.pi, 0)); quads = []
    for p in model.parts:
        R, o = B[p['name']]
        for c in p['cubes']:
            for fn, u, v, w, h, f, nn in faces(c):
                if not w or not h: continue
                n = V @ R @ np.array(nn, float)
                flat = 0 in c['s']
                if n[2] > 0 and not flat: continue
                for j in range(h):
                    for i in range(w):
                        t = px[v + j, u + i]
                        if t[3] < 30: continue
                        k = [V @ (o + R @ (np.array(c['o']) + np.array(c['s']) * np.array(f(a, b)))) for a, b in ((i / w, j / h), ((i + 1) / w, j / h), ((i + 1) / w, (j + 1) / h), (i / w, (j + 1) / h))]
                        quads.append((sum(q[2] for q in k), [(q[0], q[1]) for q in k], tuple(int(e) for e in t[:3])))
    xs = [q[0] for k in quads for q in k[1]]; ys = [q[1] for k in quads for q in k[1]]
    s = zoom or (size - 16) / max(max(xs) - min(xs), max(ys) - min(ys)); cx, cy = (max(xs) + min(xs)) / 2, (max(ys) + min(ys)) / 2
    im = Image.new('RGB', (size, size), (120, 150, 110)); d = ImageDraw.Draw(im)
    for _, k, col in sorted(quads, key=lambda q: -q[0]):
        d.polygon([((x - cx) * s + size / 2, (y - cy) * s + size / 2) for x, y in k], fill=col)
    return im
