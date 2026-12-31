"""Box models of the animals. Model space is Minecraft's: y points down, the ground is y = 24, the animal looks towards -z.

A part is a dict: name, parent, pivot (relative to the parent), rot (radians), cubes. A cube: origin and size relative to the
pivot, mat (what it is made of; None = skin that gets the pattern of the species)."""
import math


class Model:
    def __init__(self):
        self.parts = []

    def part(self, name, parent, pivot, rot=(0, 0, 0)):
        self.parts.append(dict(name=name, parent=parent, pivot=list(pivot), rot=list(rot), cubes=[]))
        return name

    def cube(self, part, origin, size, mat=None, grow=0.0):
        next(p for p in self.parts if p['name'] == part)['cubes'].append(
            dict(o=list(origin), s=[max(0, s) for s in size], mat=mat, g=grow))


def snake(w=3, h=3, front=4, back=7, seg=5, head=(4, 3, 5), hood=0, fin=False, taper=True, rattle=False, sail=False, jaw=True, eye_front=False):
    """A chain of segments to both sides of the middle, so that the front can rise."""
    m = Model()
    m.part('mid', None, (0, 24 - h / 2, 0))
    m.cube('mid', (-w / 2, -h / 2, -seg / 2), (w, h, seg))
    parent, z = 'mid', -seg / 2
    for i in range(front):
        n = m.part(f'front{i}', parent, (0, 0, z))
        width = w - (1 if i >= front - 1 and w > 2 else 0)
        m.cube(n, (-width / 2, -h / 2 + .02 * i, -seg), (width, h, seg), grow=-.02 * (i % 2))
        if hood and i >= front - 2:
            m.part(f'hood{i}', n, (0, 0, 0))
            m.cube(f'hood{i}', (-hood / 2, -.5, -seg + .5), (hood, 1, seg), 'hood')
        if fin:
            m.cube(n, (-.0, h / 2 - .5, -seg), (0, 2, seg), 'fin')
        parent, z = n, -seg
    a, b, c = head
    m.part('head', parent, (0, 0, z))
    m.cube('head', (-a / 2, -b / 2, -c), (a, b - 1, c))
    m.cube('head', (-(a - 1) / 2, -b / 2 + .3, -c - 1), (a - 1, b - 1.6, 1))
    ex = a / 2
    for s in (-1, 1):
        m.cube('head', (s * ex - (.8 if s < 0 else .2), -b / 2 + .4, -c + 1), (1, 1, 1), 'eye')
    m.part('jaw', 'head', (0, b / 2 - 1, 0))
    m.cube('jaw', (-a / 2 + .25, 0, -c - .4), (a - .5, 1, c), 'belly')
    m.cube('head', (-a / 2 + .7, b / 2 - 1.2, -c - .2), (.6, 1.4, .6), 'tooth')
    m.cube('head', (a / 2 - 1.3, b / 2 - 1.2, -c - .2), (.6, 1.4, .6), 'tooth')
    m.part('tongue', 'head', (0, b / 2 - 1, -c))
    m.cube('tongue', (-.5, 0, -3), (1, 0, 3), 'tongue')
    parent, z = 'mid', seg / 2
    for i in range(back):
        n = m.part(f'back{i}', parent, (0, 0, z))
        t = i / max(1, back - 1)
        ww = max(1, round(w * (1 - .75 * max(0, t - .35) / .65))) if taper else w
        hh = max(1, round(h * (1 - .7 * max(0, t - .35) / .65))) if taper else h
        m.cube(n, (-ww / 2, h / 2 - hh, 0), (ww, hh, seg), grow=-.02 * (i % 2))
        if fin:
            m.cube(n, (0, h / 2 - .5, 0), (0, 2, seg), 'fin')
        if sail and i >= back - 2:
            m.cube(n, (0, -h / 2 - .6, 0), (0, h + 1, seg), 'skin2')
        if rattle and i == back - 1:
            m.cube(n, (-1, h / 2 - 2, seg), (2, 2, 4), 'horn')
        parent, z = n, seg
    return m


def arachnid(body=(5, 4, 5), abd=(7, 6, 8), leg=(9, 10), t=1, fangs=2, palps=True, spread=1.0, rise=.75, hourglass=False, hairy=0,
             eyes=4, tail=0, claws=None, gap=1.0):
    m = Model()
    bw, bh, bl = body
    y = 24 - 5 - bh / 2 if not claws else 24 - 3 - bh / 2
    m.part('body', None, (0, y, 0))
    m.cube('body', (-bw / 2, -bh / 2, -bl / 2), (bw, bh, bl))
    m.part('head', 'body', (0, 0, -bl / 2))
    m.cube('head', (-bw / 2 + .5, -bh / 2 + .3, -2), (bw - 1, bh - 1, 2))
    for i in range(eyes):
        s = -1 if i % 2 else 1
        d = .4 + (i // 2) * 1.1
        m.cube('head', (s * (d + .4) - .4, -bh / 2 - .1 + (i // 2) * .5, -2.4), (.8, .8, .8), 'eye')
    if fangs:
        for s in (-1, 1):
            n = m.part('fang_' + 'lr'[s > 0], 'head', (s * 1.1, bh / 2 - 1.4, -2))
            m.cube(n, (-.8, -.8, -1.4), (1.6, 1.8, 1.6), 'skin2')
            m.cube(n, (-.3, .8, -1.2), (.6, fangs, .6), 'claw')
    if palps and not claws:
        for s in (-1, 1):
            n = m.part('palp_' + 'lr'[s > 0], 'head', (s * (bw / 2 - .6), 0, -1.5), (.35, -s * .15, 0))
            m.cube(n, (-.5, -.5, -5), (1, 1, 5), 'leg')
    if claws:
        cw, cl = claws
        for s in (-1, 1):
            n = m.part('arm_' + 'lr'[s > 0], 'head', (s * (bw / 2 - .5), 0, -1), (0, -s * .75, 0))
            m.cube(n, (-.75, -.75, -5), (1.5, 1.5, 5), 'leg')
            k = m.part('claw_' + 'lr'[s > 0], n, (0, 0, -5), (0, s * 1.0, 0))
            m.cube(k, (-cw / 2, -1, -cl * .55), (cw, 2, cl * .55), 'skin2')
            m.cube(k, (-cw / 2, -.6, -cl), (max(1, cw / 2 - .4), 1.2, cl * .5), 'skin2')
            f = m.part('finger_' + 'lr'[s > 0], k, (cw / 2 - .5, 0, -cl * .5))
            m.cube(f, (-.6, -.6, -cl * .5), (1, 1.2, cl * .5), 'claw')
    if tail:
        a = 'body'
        m.cube('body', (-bw / 2 + .3, -bh / 2 + .3, bl / 2), (bw - .6, bh - .6, 5), None)
        z, yy = bl / 2 + 5, 0
        for i in range(tail):
            n = m.part(f'tail{i}', a, (0, yy, z), (.62 if i else .35, 0, 0))
            r = 2.4 - .12 * i
            m.cube(n, (-r / 2, -r / 2, 0), (r, r, 4), 'skin2' if i % 2 else None)
            a, z, yy = n, 4, 0
        n = m.part('sting', a, (0, 0, 4), (.8, 0, 0))
        m.cube(n, (-1.2, -1.2, 0), (2.4, 2.4, 3), 'skin2')
        m.cube(n, (-.4, -.9, 3), (.8, .8, 2.4), 'claw')
    else:
        aw, ah, al = abd
        m.part('abdomen', 'body', (0, -.3, bl / 2 + gap - 1), (.12, 0, 0))
        if gap > 1:
            m.cube('abdomen', (-.7, -.4, -gap + 1), (1.4, 1.4, gap), 'leg')
        m.cube('abdomen', (-aw / 2, -ah / 2 - .8, 0), (aw, ah, al))
        m.cube('abdomen', (-aw / 2 + 1, -ah / 2 - 1.4, 1), (aw - 2, ah + 1.2, al - 2))
        m.cube('abdomen', (-.8, ah / 2 - 2, al - .3), (1.6, 1.4, 1.2), 'claw')
        if hourglass:
            m.cube('abdomen', (-1, ah / 2 - .15, 2), (2, .6, 1.4), 'mark')
            m.cube('abdomen', (-.5, ah / 2 - .15, 3.2), (1, .6, 1), 'mark')
            m.cube('abdomen', (-1, ah / 2 - .15, 4), (2, .6, 1.4), 'mark')
    up, down = leg
    fan = [.85, .3, -.25, -.8]
    for s in (-1, 1):
        for i, f in enumerate(fan):
            side = 'lr'[s > 0]
            length = up * (1 if i in (0, 3) else .85)
            n = m.part(f'leg_{side}{i}', 'body', (s * bw / 2 * .8, .2, -bl / 2 + (i + .5) * bl / 4), (0, s * f * spread, -s * rise))
            m.cube(n, (0 if s > 0 else -length, -t / 2, -t / 2), (length, t, t), 'leg', grow=hairy)
            k = m.part(f'shin_{side}{i}', n, (s * length, 0, 0), (0, 0, s * (rise + 1.05)))
            # The foot has to reach the ground whatever the proportions are.
            top = y + .2 - math.sin(rise) * length
            d = (24 - top) / math.sin(1.05)
            m.cube(k, (0 if s > 0 else -d, -t / 2 + .1, -t / 2 + .1), (d, t - .2, t - .2), 'leg2', grow=hairy * .6)
    return m


def centipede(n=11, w=5, h=2.6, seg=3.4):
    m = Model()
    m.part('mid', None, (0, 24 - 1.6 - h / 2, 0))

    def ring(p, z, i):
        m.cube(p, (-w / 2, -h / 2, z), (w, h, seg - .4), 'skin2' if i % 2 else None)
        for s in (-1, 1):
            k = m.part(f'cleg_{"lr"[s > 0]}{len([x for x in m.parts if x["name"].startswith("cleg")])}', p, (s * w / 2, .4, z + seg / 2), (0, 0, s * .45))
            m.cube(k, (0 if s > 0 else -5, -.4, -.4), (5, .8, .8), 'leg')
    ring('mid', -seg / 2, 0)
    a, z = 'mid', -seg / 2
    for i in range(4):
        q = m.part(f'front{i}', a, (0, 0, z)); ring(q, -seg, i + 1); a, z = q, -seg
    m.part('head', a, (0, 0, z))
    m.cube('head', (-w / 2 + .3, -h / 2, -3.4), (w - .6, h, 3.4), 'head')
    for s in (-1, 1):
        m.cube('head', (s * (w / 2 - .4) - .5, -h / 2 + .1, -3), (1, 1, 1), 'eye')
        k = m.part('antenna_' + 'lr'[s > 0], 'head', (s * 1.4, -h / 2 + .6, -3.4), (-.3, -s * .5, 0))
        m.cube(k, (-.3, -.3, -8), (.6, .6, 8), 'leg')
        k = m.part('fang_' + 'lr'[s > 0], 'head', (s * (w / 2 - .5), h / 2 - .6, -2), (0, s * .35, 0))
        m.cube(k, (-.5, -.5, -3.4), (1, 1, 3.4), 'claw')
    a, z = 'mid', seg / 2
    for i in range(n - 5):
        q = m.part(f'back{i}', a, (0, 0, z)); ring(q, 0, i + 1); a, z = q, seg
    for s in (-1, 1):
        k = m.part('cerci_' + 'lr'[s > 0], a, (s * 1.5, 0, seg - .4), (0, s * .35, 0))
        m.cube(k, (-.5, -.5, 0), (1, 1, 6), 'leg')
    return m


def insect(head=(5, 4, 3), thorax=(5, 5, 5), abd=(6, 6, 10), wings=0, waist=1, sting=3, jaws=0, beak=0, legs=(5, 6), ant=5, lift=0, wide=False):
    m = Model()
    tw, th, tl = thorax
    y = 24 - 5 - th / 2 - lift
    m.part('body', None, (0, y, 0))
    m.cube('body', (-tw / 2, -th / 2, -tl / 2), (tw, th, tl), 'thorax')
    a, b, c = head
    m.part('head', 'body', (0, .4, -tl / 2), (.15, 0, 0))
    m.cube('head', (-a / 2, -b / 2, -c), (a, b, c), 'head')
    for s in (-1, 1):
        m.cube('head', (s * a / 2 - .7, -b / 2 + .3, -c + .3), (1.4, b * .6, c * .6), 'eye')
        k = m.part('antenna_' + 'lr'[s > 0], 'head', (s * .9, -b / 2 + .4, -c), (-.5, -s * .35, 0))
        m.cube(k, (-.3, -.3, -ant), (.6, .6, ant), 'leg')
        if jaws:
            k = m.part('fang_' + 'lr'[s > 0], 'head', (s * (a / 2 - .8), b / 2 - .8, -c), (0, s * .3, 0))
            m.cube(k, (-.5, -.6, -jaws), (1, 1.2, jaws), 'claw')
    if beak:
        m.part('beak', 'head', (0, b / 2 - .6, -c + .4), (.9, 0, 0))
        m.cube('beak', (-.4, -.4, -beak), (.8, .8, beak), 'claw')
    aw, ah, al = abd
    m.part('abdomen', 'body', (0, 0, tl / 2), (-.25 if wings else -.05, 0, 0))
    m.cube('abdomen', (-.8, -.8, -.3), (1.6, 1.6, waist + .6), 'leg')
    m.cube('abdomen', (-aw / 2 + .7, -ah / 2 + .7, waist), (aw - 1.4, ah - 1.4, al * .2))
    m.cube('abdomen', (-aw / 2, -ah / 2, waist + al * .2), (aw, ah, al * .5))
    m.cube('abdomen', (-aw / 2 + 1, -ah / 2 + 1, waist + al * .7), (aw - 2, ah - 2, al * .3))
    if sting:
        m.cube('abdomen', (-.35, -.35, waist + al), (.7, .7, sting), 'claw')
    for i in range(wings):
        for s in (-1, 1):
            k = m.part(f'wing_{"lr"[s > 0]}{i}', 'body', (s * tw / 2 * .5, -th / 2, -tl / 4 + i * 2), (0, -s * (.25 + .45 * i), 0))
            ln = 12 - 4 * i
            m.cube(k, (0 if s > 0 else -ln, 0, 0), (ln, 0, 5 - i), 'wing')
    if wide:
        m.cube('body', (-tw / 2 - .5, -th / 2 - .3, -.5), (tw + 1, 1.4, al * .75), 'cape')
    up, down = legs
    for s in (-1, 1):
        for i, f in enumerate((.7, 0, -.7)):
            side = 'lr'[s > 0]
            n = m.part(f'leg_{side}{i}', 'body', (s * tw / 2 * .7, th / 2 - .6, -tl / 3 + i * tl / 3), (0, s * f, -s * .5))
            m.cube(n, (0 if s > 0 else -up, -.45, -.45), (up, .9, .9), 'leg')
            k = m.part(f'shin_{side}{i}', n, (s * up, 0, 0), (0, 0, s * 1.6))
            top = y + th / 2 - .6 - math.sin(.5) * up
            d = down if lift else (24 - top) / math.sin(1.1)
            m.cube(k, (0 if s > 0 else -d, -.35, -.35), (d, .7, .7), 'leg2')
    return m


def frog(w=8, h=5, l=9, warts=False):
    m = Model()
    y = 24 - h / 2 - 1.2
    m.part('body', None, (0, y, 0), (-.18, 0, 0))
    m.cube('body', (-w / 2, -h / 2, -l / 2), (w, h, l))
    m.part('head', 'body', (0, -.2, -l / 2), (.12, 0, 0))
    m.cube('head', (-w / 2 + .5, -h / 2, -4), (w - 1, h - 1.4, 4))
    m.part('jaw', 'head', (0, h / 2 - 1.4, 0))
    m.cube('jaw', (-w / 2 + .7, 0, -3.8), (w - 1.4, 1.2, 4), 'belly')
    for s in (-1, 1):
        m.cube('head', (s * (w / 2 - 1.2) - 1, -h / 2 - 1.3, -3), (2, 2, 2))
        m.cube('head', (s * (w / 2 - .6) - .5 + s * .3, -h / 2 - .9, -2.5), (1, 1.2, 1.2), 'eye')
        if warts:
            m.cube('body', (s * (w / 2 - 1.6) - 1, -h / 2 - .8, -l / 2), (2, 1, 4), 'skin2')
        side = 'lr'[s > 0]
        n = m.part(f'arm_{side}', 'body', (s * (w / 2 - .6), 1, -l / 2 + 1.5), (.18, 0, 0))
        m.cube(n, (-.8, -.6, -.8), (1.6, h / 2 + 1.6, 1.6), 'leg')
        m.cube(n, (-1.4, h / 2 + .6, -2.6), (2.8, .6, 3), 'leg')
        n = m.part(f'thigh_{side}', 'body', (s * (w / 2 - .4), .6, l / 2 - 2), (.18, s * .35, 0))
        m.cube(n, (-1.2, -1.4, -5), (2.4, 2.8, 6), 'leg')
        k = m.part(f'shin_{side}', n, (s * .6, 1, -4.6), (0, 0, 0))
        m.cube(k, (-.7, -.4, 0), (1.4, 1.6, 6), 'leg')
        m.cube(k, (-1.4, 1, -2.4), (2.8, .6, 5), 'leg')
    return m


def lizard(body=(8, 5, 16), leg=4, head=(6, 4, 7), snout=(4, 3, 4), tail=(4, 6), tw=5, scutes=0, teeth=False, neck=0, lt=2.4):
    m = Model()
    w, h, l = body
    y = 24 - leg * .7 - h / 2
    m.part('body', None, (0, y, 0))
    m.cube('body', (-w / 2, -h / 2, -l / 2), (w, h, l))
    m.cube('body', (-w / 2 - .6, -h / 2 + 1, -l / 4), (w + 1.2, h - 1.6, l / 2))
    for i in range(scutes):
        for s in (-1, 1):
            m.cube('body', (s * w / 5 - .5, -h / 2 - 1, -l / 2 + 1 + i * l / scutes), (1, 1, max(1, l / scutes - 1)), 'skin2')
    a, z = 'body', -l / 2
    if neck:
        m.part('neck', 'body', (0, -.5, z), (-.35, 0, 0))
        m.cube('neck', (-w / 2 + 1.2, -h / 2 + .7, -neck), (w - 2.4, h - 1.4, neck + 1))
        a, z = 'neck', -neck
    hw, hh, hl = head
    sw, sh, sl = snout
    m.part('head', a, (0, 0, z), (.35 if neck else 0, 0, 0))
    m.cube('head', (-hw / 2, -hh / 2, -hl), (hw, hh * .65, hl))
    m.cube('head', (-sw / 2, -hh / 2 + max(0, hh * .65 - sh * .6), -hl - sl), (sw, sh * .6, sl))
    m.part('jaw', 'head', (0, -hh / 2 + hh * .65, 0))
    m.cube('jaw', (-hw / 2 + .2, 0, -hl), (hw - .4, hh * .35, hl), 'belly')
    m.cube('jaw', (-sw / 2 + .2, 0, -hl - sl + .2), (sw - .4, sh * .4, sl), 'belly')
    for s in (-1, 1):
        m.cube('head', (s * hw / 2 - .8 + s * .1, -hh / 2 - .3, -hl + 1.2), (1.6, 1.2, 1.4), 'eye')
        if teeth:
            for i in range(int(sl // 2)):
                m.cube('head', (s * (sw / 2 - .3) - .3, -hh / 2 + hh * .65 - .2, -hl - sl + .6 + i * 2), (.6, 1.1, .6), 'tooth')
                m.cube('jaw', (s * (sw / 2 - .3) - .3, -.9, -hl - sl + 1.5 + i * 2), (.6, 1.1, .6), 'tooth')
    m.part('tongue', 'head', (0, -hh / 2 + hh * .65, -hl - sl + 1))
    m.cube('tongue', (-.5, 0, -4), (1, 0, 4), 'tongue')
    a, z = 'body', l / 2
    n, tl = tail
    for i in range(n):
        q = m.part(f'tail{i}', a, (0, 0, z), (-.05 if i else -.08, 0, 0))
        t = 1 - i / n
        ww, hh2 = max(1, tw * t), max(1.2, h * .85 * t)
        m.cube(q, (-ww / 2, -h / 2 + .4, 0), (ww, hh2, tl))
        if scutes:
            m.cube(q, (-.4, -h / 2 - 1, .4), (.8, 1.6, tl - .8), 'skin2')
        a, z = q, tl
    for s in (-1, 1):
        for i, zz in enumerate((-l / 2 + 2.5, l / 2 - 2.5)):
            side = 'lr'[s > 0]
            q = m.part(f'leg_{side}{i}', 'body', (s * w / 2 * .85, h / 2 - 1.8, zz), (0, s * (.25 if i == 0 else -.25), s * .28))
            m.cube(q, (-.3 if s > 0 else -3.7, -lt / 2, -lt / 2), (4, lt, lt), 'leg')
            k = m.part(f'shin_{side}{i}', q, (s * 3, .3, 0), (0, 0, -s * .28))
            d = 24 - (y + h / 2 - 1.8) - 1.4
            m.cube(k, (-lt / 2 + .2, 0, -lt / 2 + .2), (lt - .4, max(1, d), lt - .4), 'leg')
            m.cube(k, (-lt / 2 - .1, max(1, d) - .6, -lt / 2 - 1.4), (lt + .2, .8, lt + 1), 'leg')
            for c in (-1, 0, 1):
                m.cube(k, (c * lt / 3 - .2, max(1, d) - .5, -lt / 2 - 2.2), (.4, .6, 1), 'claw')
    return m


def beast(L=16, H=9, W=7, D=8, hips=.86, neck=4, nang=.5, nt=5, head=(6, 5, 5), muzzle=(4, 3, 3), ear='round', tail=(3, 4, 1.4), tuft=False,
          lt=2.6, mane=0, horns=0, slope=0.0, fangs=True, belly=0, claws=0, ruff=0, upright=0.0, bigeye=False, tang=.9):
    """Four-legged mammals from the slow loris to the buffalo."""
    m = Model()
    y = 24 - H - D / 2 + 1
    m.part('body', None, (0, y, 0), (-slope, 0, 0))
    m.cube('body', (-W / 2, -D / 2, -L / 2), (W, D, L * .5))
    hw, hd = W * hips, D * hips
    m.cube('body', (-hw / 2, -D / 2 + .3, 0), (hw, hd, L * .5))
    if belly:
        m.cube('body', (-W / 2 + .8, D / 2 - .6, -L / 4), (W - 1.6, belly, L / 2), 'belly')
    if mane:
        m.cube('body', (-W * .3, -D / 2 - mane, -L / 2 + .5), (W * .6, mane + .6, L * .55), 'mane')
    if horns:
        m.cube('body', (-W / 2 + 1, -D / 2 - 1.6, -L / 2 + 1), (W - 2, 2, L * .4))
    m.part('neck', 'body', (0, -D / 2 + nt / 2 + .3, -L / 2 + 1), (-nang + slope, 0, 0))
    m.cube('neck', (-nt / 2, -nt / 2, -neck - 1), (nt, nt, neck + 2))
    if ruff:
        m.cube('neck', (-nt / 2 - ruff, -nt / 2 - ruff * .6, -neck * .7), (nt + 2 * ruff, nt + ruff * 1.4, neck * .7 + 1), 'mane')
    elif mane:
        m.cube('neck', (-.8, -nt / 2 - mane, -neck), (1.6, mane + .5, neck + 1), 'mane')
    a, b, c = head
    mw, mh, ml = muzzle
    m.part('head', 'neck', (0, 0, -neck), (nang, 0, 0))
    m.cube('head', (-a / 2, -b / 2 - .5, -c), (a, b, c))
    m.cube('head', (-mw / 2, b / 2 - .5 - mh, -c - ml), (mw, mh * .65, ml), 'muzzle')
    m.cube('head', (-mw / 4 - .25, b / 2 - .7 - mh, -c - ml - .3), (mw / 2 + .5, max(.9, mh * .35), .9), 'nose')
    m.part('jaw', 'head', (0, b / 2 - .5 - mh * .35, -c + 1))
    m.cube('jaw', (-mw / 2 + .2, 0, -ml - .8), (mw - .4, mh * .35, ml + .8), 'muzzle')
    es = 1.6 if bigeye else 1
    for s in (-1, 1):
        m.cube('head', (s * (a / 2 - (.9 if not bigeye else 1.3)) - es / 2, -b / 2 + b * .28, -c - .25), (es, es, .6), 'eye')
        if fangs:
            m.cube('head', (s * (mw / 2 - .6) - .35, b / 2 - .7 - mh * .35, -c - ml + .2), (.7, 1.4, .7), 'tooth')
        if ear == 'round':
            m.cube('head', (s * (a / 2 - .9) - 1, -b / 2 - 1.9, -c / 2), (2, 1.8, 1), 'ear')
        elif ear == 'point':
            m.cube('head', (s * (a / 2 - 1) - 1, -b / 2 - 2.4, -c / 2), (2, 2.2, 1), 'ear')
            m.cube('head', (s * (a / 2 - 1) - .5, -b / 2 - 3.3, -c / 2), (1, 1.2, 1), 'ear')
        elif ear == 'big':
            m.cube('head', (s * (a / 2 + .2) - 1.5, -b / 2 - 3.6, -c / 2), (3, 3.6, 1), 'ear')
            m.cube('head', (s * (a / 2 + .2) - 1, -b / 2 - 4.3, -c / 2), (2, 1, 1), 'ear')
        elif ear == 'side':
            q = m.part('ear_' + 'lr'[s > 0], 'head', (s * a / 2, -b / 4, -c / 2 + 1), (0, 0, s * .45))
            m.cube(q, (0 if s > 0 else -4, -1, -.5), (4, 2.2, 1), 'ear')
        elif ear == 'tiny':
            m.cube('head', (s * a / 2 - .5, -b / 2, -c / 2), (1, 1.4, 1.4), 'ear')
        if horns:
            q = m.part('horn_' + 'lr'[s > 0], 'head', (s * 1, -b / 2 - .4, -c / 2), (0, 0, s * .3))
            m.cube(q, (0 if s > 0 else -5, -1.6, -1.6), (5, 3, 3), 'horn')
            r = m.part('hornb_' + 'lr'[s > 0], q, (s * 4.6, .2, 0), (0, 0, -s * .75))
            m.cube(r, (0 if s > 0 else -5, -1.1, -1), (5, 2, 2), 'horn')
            t = m.part('hornc_' + 'lr'[s > 0], r, (s * 4.6, 0, 0), (0, 0, -s * 1.0))
            m.cube(t, (0 if s > 0 else -4, -.7, -.5), (4, 1.2, 1.2), 'horn')
    n, tl, tt = tail
    p, py, z = 'body', -D / 2 + tt, L / 2 - .3
    for i in range(n):
        q = m.part(f'tail{i}', p, (0, py, z), (-tang if i == 0 else .28, 0, 0))
        last = tuft and i == n - 1
        g = tt * (1.7 if last else 1)
        m.cube(q, (-g / 2, -g / 2, 0), (g, g, tl), 'tuft' if last else None)
        p, py, z = q, 0, tl - .2
    for s in (-1, 1):
        side = 'lr'[s > 0]
        for i, zz in enumerate((-L / 2 + lt / 2 + .4, L / 2 - lt / 2 - .2)):
            x = s * ((W if i == 0 else hw) / 2 - lt / 2 + .1)
            q = m.part(f'leg_{side}{i}', 'body', (x, D / 2 - 3 - (math.tan(slope) * zz if slope else 0), zz), (slope, 0, 0))
            hh = H + 2 - (y + D / 2 - 1 + H - 24)
            top = y + D / 2 - 3
            full = 24 - top
            u = full * .52
            fat = 1.35 if i else 1.15
            m.cube(q, (-lt * fat / 2, -1, -lt * fat / 2), (lt * fat, u + 1, lt * fat))
            k = m.part(f'shin_{side}{i}', q, (0, u - .3, .2), (0, 0, 0))
            m.cube(k, (-lt / 2, 0, -lt / 2), (lt, full - u + .3, lt), 'sock')
            m.cube(k, (-lt / 2 - .2, full - u - .9, -lt / 2 - 1), (lt + .4, 1.2, lt + 1), 'hoof' if horns else 'sock')
            if claws:
                for cc in (-1, 0, 1):
                    m.cube(k, (cc * lt / 3 - .2, full - u - .5, -lt / 2 - 1 - claws), (.4, .7, claws), 'claw')
    return m


def eagle():
    m = Model()
    m.part('body', None, (0, 13, 0), (-.55, 0, 0))
    m.cube('body', (-3.5, -3.5, -5), (7, 7, 11))
    m.part('neck', 'body', (0, -1, -4.5), (.55, 0, 0))
    m.cube('neck', (-2.5, -2.5, -3), (5, 5, 4), 'collar')
    m.part('head', 'neck', (0, -1, -2.5))
    m.cube('head', (-2.5, -4, -4), (5, 5, 5), 'head')
    m.cube('head', (-1, -2.4, -6.4), (2, 2, 2.6), 'beak'); m.cube('head', (-.7, -1.2, -6.8), (1.4, 2, 1), 'beak')
    for s in (-1, 1):
        m.cube('head', (s * 2.3 - .5, -2.6, -3.4), (1, 1.2, 1.2), 'eye')
        q = m.part('crest_' + 'lr'[s > 0], 'head', (s * 1.4, -3.6, 0), (.9, 0, s * .35))
        m.cube(q, (-1, -4.5, -.4), (2, 5, .8), 'crest')
        q = m.part('wing_' + 'lr'[s > 0], 'body', (s * 3.3, -2.6, -2.5))
        m.cube(q, (0 if s > 0 else -11, -.5, -1), (11, 1, 9), 'wing')
        r = m.part('tip_' + 'lr'[s > 0], q, (s * 11, 0, 0))
        m.cube(r, (0 if s > 0 else -11, -.3, -.8), (11, .6, 8), 'wingtip')
        q = m.part('leg_' + 'lr'[s > 0] + '0', 'body', (s * 2, 2.6, 2), (.55, 0, 0))
        m.cube(q, (-1.5, -.5, -1.5), (3, 5, 3), 'belly')
        m.cube(q, (-.7, 4, -.7), (1.4, 3.4, 1.4), 'beak2')
        for c in (-1, 0, 1):
            m.cube(q, (c * 1.1 - .4, 6.8, -3), (.8, .8, 3), 'beak2')
            m.cube(q, (c * 1.1 - .25, 7, -4), (.5, 1, 1.1), 'claw')
    m.part('tail0', 'body', (0, -2, 5.5), (.15, 0, 0))
    m.cube('tail0', (-3, -.5, 0), (6, 1, 9), 'tail')
    return m


def octopus(mantle=(6, 7, 7), arm=6, n=3):
    m = Model()
    a, b, c = mantle
    m.part('body', None, (0, 24 - 4 - b / 2, 0))
    m.cube('body', (-a / 2 + .5, -b / 2 + 2, -a / 2 + .5), (a - 1, b - 2, a - 1))
    m.part('mantle', 'body', (0, -b / 2 + 2.6, .5), (.7, 0, 0))
    m.cube('mantle', (-a / 2, -a / 2, -.6), (a, a, c))
    m.cube('mantle', (-a / 2 + 1, -a / 2 + 1, c - .6), (a - 2, a - 2, 2))
    for s in (-1, 1):
        m.cube('body', (s * (a / 2 - .8) - 1, -b / 2 + 1, -a / 2), (2, 2, 2))
        m.cube('body', (s * (a / 2 - .2) - .6, -b / 2 + 1.5, -a / 2 + .4), (1.2, .9, 1.2), 'eye')
    for i in range(8):
        ang = (i + .5) * math.pi / 4
        p, x, y, z = 'body', math.sin(ang) * a * .36, b / 2 - .4, math.cos(ang) * a * .36
        for k in range(n):
            q = m.part(f'arm{i}_{k}', p, (x, y, z), (.9 if k == 0 else -.32, ang, 0) if k == 0 else (-.35, 0, 0))
            t = 1.8 - .5 * k
            m.cube(q, (-t / 2, 0 if k == 0 else 0, -t / 2), (t, arm, t))
            p, x, y, z = q, 0, arm - .2, 0
    return m


def squid():
    m = Model()
    m.part('body', None, (0, 18, 0))
    m.cube('body', (-3.5, -3.5, -4), (7, 7, 16))
    m.cube('body', (-2, -2, 12), (4, 4, 4))
    for s in (-1, 1):
        q = m.part('fin_' + 'lr'[s > 0], 'body', (s * 2.5, 0, 8))
        m.cube(q, (0 if s > 0 else -6, -.4, -1), (6, .8, 8), 'skin2')
    m.part('head', 'body', (0, 0, -4))
    m.cube('head', (-3, -3, -4), (6, 6, 4))
    m.cube('head', (-1, -1, -5.4), (2, 2, 1.6), 'claw')
    for s in (-1, 1):
        m.cube('head', (s * 2.9 - .6, -1, -3), (1.2, 2, 2), 'eye')
    for i in range(8):
        ang = (i + .5) * math.pi / 4
        q = m.part(f'arm{i}_0', 'head', (math.sin(ang) * 2.2, math.cos(ang) * 2.2, -4))
        m.cube(q, (-.7, -.7, -6), (1.4, 1.4, 6))
        r = m.part(f'arm{i}_1', q, (0, 0, -5.8))
        m.cube(r, (-.45, -.45, -5), (.9, .9, 5))
    for s in (-1, 1):
        q = m.part('feeler_' + 'lr'[s > 0], 'head', (s * .9, 0, -4))
        m.cube(q, (-.4, -.4, -15), (.8, .8, 15), 'skin2')
        m.cube(q, (-.9, -.6, -19), (1.8, 1.2, 4), 'skin2')
    return m


def cone_snail():
    m = Model()
    m.part('body', None, (0, 24, 0))
    m.cube('body', (-2.5, -1.4, -7), (5, 1.4, 13), 'belly')
    m.part('shell', 'body', (0, -1, 0), (-.12, 0, 0))
    for i, (r, z, l) in enumerate(((3, -7, 2), (5, -5, 3), (7, -2, 4), (8, 2, 2.4), (6, 4.4, 1.2), (4, 5.6, 1), (2, 6.6, 1.4))):
        m.cube('shell', (-r / 2, -r + .4, z), (r, r, l))
    m.part('siphon', 'body', (0, -1.6, -7), (-.45, 0, 0))
    m.cube('siphon', (-.9, -.9, -5), (1.8, 1.8, 5), 'siphon')
    m.part('beak', 'body', (0, -.8, -7), (0, 0, 0))
    m.cube('beak', (-.4, -.4, -7), (.8, .8, 7), 'claw')
    for s in (-1, 1):
        q = m.part('antenna_' + 'lr'[s > 0], 'body', (s * 1.6, -1.2, -6.6), (-.6, -s * .4, 0))
        m.cube(q, (-.3, -.3, -3), (.6, .6, 3), 'siphon')
        m.cube(q, (-.5, -.5, -3.4), (1, 1, 1), 'eye')
    return m


def man_o_war():
    m = Model()
    m.part('body', None, (0, 6, 0))
    m.cube('body', (-3.5, -3, -8), (7, 6, 15), 'float')
    m.cube('body', (-2.5, -4.5, -6), (5, 2, 11), 'float')
    m.cube('body', (-2, -1, -11), (4, 3, 3), 'float')
    m.cube('body', (0, -8, -6), (0, 5, 11), 'sail')
    m.cube('body', (-2.5, 2.6, -4), (5, 2, 9), 'polyp')
    import random
    r = random.Random(4)
    for i in range(11):
        x, z = (i % 3 - 1) * 1.8, -4 + i * .85
        p, y = 'body', 3.6
        for k in range(4 if i % 2 else 3):
            q = m.part(f'arm{i}_{k}', p, (x, y, z) if k == 0 else (0, y, 0))
            t = .9 if i % 2 else 1.4
            ln = 8 if i % 2 else 5
            m.cube(q, (-t / 2, 0, -t / 2), (t, ln, t), 'tentacle' if i % 2 else 'polyp')
            p, y = q, ln
    return m


def seal():
    m = Model()
    m.part('body', None, (0, 18, 0))
    m.cube('body', (-5, -5, -8), (10, 10, 14))
    m.part('neck', 'body', (0, -.4, -8))
    m.cube('neck', (-4, -4, -7), (8, 8, 8))
    m.part('head', 'neck', (0, -.4, -7))
    m.cube('head', (-3.5, -3.5, -6), (7, 5, 6)); m.cube('head', (-2.5, -1.8, -10), (5, 3, 4), 'muzzle')
    m.cube('head', (-1.2, -2.2, -10.4), (2.4, 1.2, 1), 'nose')
    m.part('jaw', 'head', (0, 1.4, -1)); m.cube('jaw', (-2.6, 0, -8.4), (5.2, 1.6, 8.6), 'belly')
    for s in (-1, 1):
        m.cube('head', (s * 3.2 - .6, -2.4, -5.4), (1.2, 1.4, 1.4), 'eye')
        for i in range(3):
            m.cube('head', (s * 2 - .4, .8, -9.6 + i * 1.6), (.8, 1.5, .8), 'tooth')
        q = m.part('flipper_' + 'lr'[s > 0], 'body', (s * 4.6, 2, -5), (0, -s * .35, s * .5))
        m.cube(q, (0 if s > 0 else -9, -.6, -1), (9, 1.2, 5), 'skin2')
    a, z = 'body', 6
    for i, (r, l) in enumerate(((8, 7), (5, 6), (3, 4))):
        q = m.part(f'tail{i}', a, (0, 0, z)); m.cube(q, (-r / 2, -r / 2, -.2), (r, r, l)); a, z = q, l - .3
    for s in (-1, 1):
        q = m.part('fluke_' + 'lr'[s > 0], a, (s * .8, 0, z), (0, s * .3, 0)); m.cube(q, (-1.6, -.5, 0), (3.2, 1, 7), 'skin2')
    return m


def shark():
    m = Model()
    m.part('body', None, (0, 16, 0))
    m.cube('body', (-5.5, -5.5, -11), (11, 11, 20))
    m.part('head', 'body', (0, -.4, -11))
    m.cube('head', (-5, -5, -7), (10, 6.5, 7)); m.cube('head', (-4, -4, -12), (8, 4.4, 5)); m.cube('head', (-2.8, -3, -14), (5.6, 2.6, 2))
    m.part('jaw', 'head', (0, 1.5, -2)); m.cube('jaw', (-4, 0, -7), (8, 2.4, 8), 'belly')
    for i in range(5):
        m.cube('head', (-3.6 + i * 1.6, .3, -8.6), (.8, 1.5, .8), 'tooth'); m.cube('jaw', (-3 + i * 1.3, -1.1, -6.6), (.7, 1.3, .7), 'tooth')
    for s in (-1, 1):
        m.cube('head', (s * 4.4 - .7, -2.4, -9), (1.4, 1.3, 1.3), 'eye')
        q = m.part('flipper_' + 'lr'[s > 0], 'body', (s * 5, 3, -6), (0, -s * .45, s * .35)); m.cube(q, (0 if s > 0 else -13, -.5, 0), (13, 1, 6), 'skin2')
        q = m.part('pelvic_' + 'lr'[s > 0], 'body', (s * 3.5, 4.6, 6), (0, -s * .5, s * .5)); m.cube(q, (0 if s > 0 else -5, -.5, 0), (5, 1, 3), 'skin2')
    m.part('dorsal', 'body', (0, -5, -3), (-.5, 0, 0)); m.cube('dorsal', (-.5, -9, 0), (1, 9, 6), 'skin2')
    a, z = 'body', 9
    for i, (r, l) in enumerate(((8, 9), (5, 8))):
        q = m.part(f'tail{i}', a, (0, -.6, z)); m.cube(q, (-r / 2, -r / 2, -.2), (r, r, l)); a, z = q, l - .4
    q = m.part('caudal', a, (0, 0, z)); 
    u = m.part('caudal_up', q, (0, 0, 0), (.75, 0, 0)); m.cube(u, (-.5, -2, 0), (1, 4, 14), 'skin2')
    u = m.part('caudal_low', q, (0, 0, 0), (-.9, 0, 0)); m.cube(u, (-.5, -2, 0), (1, 3, 7), 'skin2')
    return m


BUILDERS = dict(snake=snake, arachnid=arachnid, centipede=centipede, insect=insect, frog=frog, lizard=lizard, beast=beast, eagle=eagle,
                octopus=octopus, squid=squid, cone_snail=cone_snail, man_o_war=man_o_war, seal=seal, shark=shark)
