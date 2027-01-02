"""Makes the toilet sounds from nothing. Usage: toilet_sounds.py <out>
Voices are a model of throat and mouth (pulses of the vocal folds and breath through moving resonances); the stream is
hundreds of single impacts and bubbles."""
import sys, subprocess, numpy as np
from concurrent.futures import ProcessPoolExecutor
from scipy.signal import lfilter, butter, sosfilt
R = 44100

def env(n, *points):
    return np.interp(np.arange(n) / n, [p[0] for p in points], [p[1] for p in points])

def band(x, low, high, order=2):
    return sosfilt(butter(order, [low, high], 'band', fs=R, output='sos'), x)

def unit(x):
    return x / max(1e-9, np.abs(x).max())

def resonance(x, f, width, gain):
    r = np.exp(-np.pi * width / R)
    return gain * lfilter([1 - r], [1, -2 * r * np.cos(2 * np.pi * f / R), r * r], x)

def room(x, rng, wet=.12, seconds=.18):
    """A little air around it, so that it does not sound like inside the head."""
    n = int(seconds * R)
    tail = rng.normal(size=n) * np.exp(-np.arange(n) / R * 32)
    tail[:int(.006 * R)] = 0
    y = np.convolve(x, band(tail, 200, 5000))[:len(x) + n // 2]
    return np.pad(unit(x), (0, n // 2)) + wet * unit(y)

def save(name, x, loud=.8):
    x = unit(x) * loud
    fade = min(len(x) // 4, 200)
    x[:fade] *= np.linspace(0, 1, fade); x[-fade:] *= np.linspace(1, 0, fade)
    subprocess.run(['ffmpeg', '-loglevel', 'error', '-y', '-f', 'f32le', '-ar', str(R), '-ac', '1', '-i', '-', '-c:a', 'libvorbis', '-q:a', '4',
                    '-map_metadata', '-1', f'{sys.argv[1]}/{name}.ogg'], input=x.astype(np.float32).tobytes(), check=True)

# ---- voices

def tract(x, track, size):
    """track: (time 0..1, F1, F2, F3). Resonances one after another, moving in small steps."""
    n = len(x)
    step = 220
    mids = (np.arange(0, n, step) + step / 2) / n
    t = [p[0] for p in track]
    for k, width in enumerate((75, 100, 150, 230, 320)):
        f = np.interp(mids, t, [p[k + 1] for p in track]) if k < 3 else np.full(len(mids), (3500, 4500)[k - 3])
        out = np.zeros(n)
        state = np.zeros(2)
        for i, at in enumerate(range(0, n, step)):
            r = np.exp(-np.pi * width / R)
            c = -2 * r * np.cos(2 * np.pi * min(f[i] * size, 15000) / R)
            out[at:at + step], state = lfilter([1 + c + r * r], [1, c, r * r], x[at:at + step], zi=state)
        x = out
    return np.diff(x, prepend=0)  # the lips

def folds(f, open_, rng):
    """Air through the vocal folds: opens slowly, closes fast, never twice the same."""
    n = len(f)
    slow = np.interp(np.arange(n), np.arange(0, n + 400, 400), rng.normal(size=n // 400 + 2))
    phase = np.cumsum(f * (1 + .012 * slow)) / R
    p = phase % 1
    o = np.clip(open_, .2, .95)
    a = o * .66
    flow = np.where(p < a, .5 - .5 * np.cos(np.pi * p / a), np.where(p < o, np.cos(np.pi / 2 * (p - a) / np.maximum(o - a, 1e-3)), 0))
    return flow * (1 + .08 * slow), flow

def voice(rng, seconds, pitch, tune, track, size, tone, breath, open_=.7):
    """tune: pitch over time; tone, breath: how much voice and how much air over time."""
    n = int(seconds * R)
    flow, gate = folds(pitch * env(n, *tune), env(n, (0, open_), (1, min(.95, open_ + .15))), rng)
    air = band(rng.normal(size=n), 400, 9000, 1)
    x = 3.5 * flow * env(n, *tone) + air * env(n, *breath) * (.45 + .55 * gate)
    return tract(x, track, size)

AH, OH, UH, EH = (730, 1180, 2500), (520, 900, 2450), (600, 1150, 2400), (560, 1700, 2500)
OO, CLOSED = (340, 800, 2250), (260, 1000, 2200)

def relief(kind, pitch, size, rng):
    if kind == 1:    # "phew": the lips blow, then the breath sinks
        return voice(rng, 1.0, pitch, [(0, 1)], [(0, *OO), (.3, 480, 1500, 2500), (1, *OO)], size, [(0, 0), (1, 0)],
                     [(0, 0), (.06, .9), (.2, .5), (.35, 1), (.6, .5), (1, 0)])
    if kind == 2:    # a deep sigh, first voiced, then only air
        return voice(rng, 1.3, pitch, [(0, 1.12), (.15, 1.2), (.6, .9), (1, .74)], [(0, *EH), (.3, *AH), (1, *UH)], size,
                     [(0, 0), (.1, .6), (.3, .5), (.6, .1), (.75, 0), (1, 0)], [(0, .05), (.15, .3), (.5, .55), (1, 0)], .8)
    if kind == 3:    # "whooo": long, through round lips
        return voice(rng, 1.5, pitch, [(0, 1)], [(0, *CLOSED), (.15, *OO), (.8, 380, 700, 2200), (1, *OO)], size, [(0, 0), (1, 0)],
                     [(0, 0), (.1, 1), (.6, .7), (1, 0)])
    if kind == 4:    # "aah", as after a cold drink
        return voice(rng, .95, pitch, [(0, 1.02), (.2, 1.1), (1, .82)], [(0, *EH), (.2, *AH), (1, *AH)], size,
                     [(0, 0), (.07, .9), (.35, .6), (.7, .12), (.85, 0), (1, 0)], [(0, .1), (.1, .12), (.5, .4), (1, 0)], .7)
    if kind == 5:    # "hoo - haa": in two puffs
        return voice(rng, 1.4, pitch, [(0, 1)], [(0, *OO), (.4, *OO), (.5, *UH), (1, *AH)], size, [(0, 0), (1, 0)],
                     [(0, 0), (.06, .9), (.3, .5), (.4, .02), (.48, .02), (.56, 1), (.75, .5), (1, 0)])
    # "hm-hmm", content, with closed lips
    return voice(rng, .8, pitch, [(0, 1), (.35, .98), (.45, 1.2), (.7, 1.16), (1, .95)], [(0, *CLOSED), (1, *CLOSED)], size * .95,
                 [(0, 0), (.08, .7), (.32, .6), (.4, .05), (.5, .9), (.8, .6), (1, 0)], [(0, 0), (.9, .03), (1, .02)], .6)

def ease(kind, pitch, size, rng):
    """Short breaths in between."""
    if kind == 1:
        return voice(rng, .5, pitch, [(0, 1)], [(0, *UH), (1, *OO)], size, [(0, 0), (1, 0)], [(0, 0), (.15, 1), (1, 0)])
    if kind == 2:
        return voice(rng, .6, pitch, [(0, 1)], [(0, *OO), (1, *OO)], size, [(0, 0), (1, 0)], [(0, 0), (.1, .8), (.3, 1), (1, 0)])
    if kind == 3:
        return voice(rng, .55, pitch, [(0, 1.05), (.3, 1.05), (1, .8)], [(0, *UH), (1, *UH)], size, [(0, 0), (.1, .5), (.5, .1), (.7, 0), (1, 0)],
                     [(0, .1), (.3, .5), (1, 0)], .8)
    # through the nose
    return voice(rng, .7, pitch, [(0, 1)], [(0, 300, 1900, 2700), (1, 300, 1700, 2600)], size, [(0, 0), (1, 0)], [(0, 0), (.25, 1), (.6, .7), (1, 0)])

def strain(pitch, size, seconds, rng):
    """A pressed 'hnnng' behind closed lips, trembling with effort; then the breath that was held goes out."""
    n = int(seconds * R)
    t = np.arange(n) / R
    f = pitch * env(n, (0, .9), (.2, 1), (.65, 1.12), (.85, 1.02), (1, .9)) * (1 + .018 * np.sin(2 * np.pi * 8.5 * t))
    flow, gate = folds(f, env(n, (0, .5), (.5, .36), (1, .5)), rng)
    half = (np.cumsum(f) / R % 2 < 1)
    flow *= 1 - .4 * half * env(n, (0, .2), (.5, 1), (1, .7))  # creaks: every second pulse is weaker
    flow *= env(n, (0, 0), (.07, .6), (.45, 1), (.78, .85), (.86, 0), (1, 0)) * (1 + .22 * np.sin(2 * np.pi * 8.5 * t + 1))
    x = tract(flow + .02 * rng.normal(size=n) * gate, [(0, *CLOSED), (.8, 290, 1100, 2200), (1, *UH)], size)
    puff = tract(band(rng.normal(size=n), 400, 9000, 1) * env(n, (0, 0), (.84, 0), (.88, 1), (1, 0)), [(0, *UH), (1, *OO)], size)
    return unit(x) + .45 * unit(puff)

# ---- water

def bubble(f, rng, length=.05):
    n = int(length * 2 * R)
    t = np.arange(n) / R
    return np.sin(2 * np.pi * np.cumsum(f * (1 + rng.uniform(.5, 4) * t)) / R + rng.uniform(0, 6)) * np.exp(-t / length * 4) * np.minimum(1, t * 2500)

def scatter(n, rng, rate, make):
    x = np.zeros(n + R)
    for at in rng.integers(0, n, int(n / R * rate)):
        d = make()
        x[at:at + len(d)] += d * rng.uniform(.1, 1) ** 2
    x[:R] += x[n:n + R]  # what rings over the end goes on at the beginning
    return x[:n]

def tap(rng, low, high):
    n = int(rng.uniform(.002, .009) * R)
    return np.sin(2 * np.pi * rng.uniform(low, high) * np.arange(n) / R) * np.hanning(n) * rng.choice((-1, 1))

def steady(n, rng):
    """Unrest of a stream: never quite even."""
    return 1 + .22 * np.interp(np.arange(n), np.arange(0, n + 3000, 3000), rng.normal(size=n // 3000 + 2)).clip(-1.5, 1.5)

def overlap(x):
    """Comes and goes, so that one piece a second melts into the next."""
    n = len(x)
    return x * np.sqrt(env(n, (0, 0), (.25, 1), (.75, 1), (1, 0)))

def ground(rng):
    n = int(1.34 * R)
    patter = unit(scatter(n, rng, 900, lambda: tap(rng, 500, 3800)))
    wet = unit(scatter(n, rng, 60, lambda: bubble(rng.uniform(500, 1500), rng, .03)))
    hiss = unit(band(rng.normal(size=n), 1200, 7000))
    low = unit(band(rng.normal(size=n), 180, 700))
    return overlap((patter + .35 * wet + .22 * hiss + .18 * low) * steady(n, rng))

def bowl(rng):
    n = int(1.34 * R)
    bubbles = unit(scatter(n, rng, 230, lambda: bubble(rng.uniform(420, 1900), rng, rng.uniform(.02, .06))))
    hiss = unit(band(rng.normal(size=n), 900, 5000))
    x = (bubbles + .2 * hiss) * steady(n, rng)
    return overlap(unit(x) + .5 * unit(resonance(x, 260, 60, 1)) + .3 * unit(resonance(x, 610, 90, 1)))  # hollow

def drops(rng):
    n = int(.9 * R)
    x = np.zeros(n + R)
    for at in np.cumsum(rng.uniform(.05, .22, 6)):
        d = bubble(rng.uniform(700, 1700), rng, .05)
        c = tap(rng, 1500, 4000) * .6
        i = int(at * R)
        x[i:i + len(c)] += c
        x[i + 300:i + 300 + len(d)] += d * rng.uniform(.4, 1)
    return x[:n]

# ---- the rest

def plop(f, rng):
    """Falls into the bowl: a slap, the hole in the water closes, a few drops fall back."""
    n = int(.6 * R)
    t = np.arange(n) / R
    slap = unit(band(rng.normal(size=n), 500, 4000)) * np.exp(-t * 90)
    late = np.maximum(0, t - .035)
    hollow = np.sin(2 * np.pi * np.cumsum(f * (1 + 7 * late)) / R) * np.exp(-late * 26) * (t > .035) * np.minimum(1, late * 300)
    x = .5 * slap + hollow
    for at in rng.uniform(.13, .4, 5):
        d = bubble(rng.uniform(800, 2200), rng, .03) * rng.uniform(.06, .22)
        i = int(at * R)
        x[i:i + len(d)] += d[:n - i]
    return x

def thud(rng):
    """Falls onto the ground: soft, heavy, a little wet."""
    n = int(.3 * R)
    t = np.arange(n) / R
    low = np.sin(2 * np.pi * np.cumsum(95 * (1 + 1.2 * np.exp(-t * 60))) / R) * np.exp(-t * 32)
    wet = unit(band(rng.normal(size=n), 300, 1800)) * np.exp(-t * 45) * (1 + .6 * np.sign(np.sin(2 * np.pi * 70 * t)))
    return low + .55 * wet

def squelch(rng):
    """Small wet crackles, closer and closer."""
    n = int(.55 * R)
    x = np.zeros(n + R)
    for at in np.sort(rng.beta(2.2, 1.6, 42)) * .5:
        m = int(rng.uniform(.004, .016) * R)
        t = np.arange(m) / R
        d = np.sin(2 * np.pi * np.cumsum(rng.uniform(260, 900) * (1 + 30 * t)) / R) * np.hanning(m) + .5 * rng.normal(size=m) * np.hanning(m)
        x[int(at * R):int(at * R) + m] += d * rng.uniform(.2, 1)
    return band(x[:n], 180, 2600)

def fart(f, seconds, wet, rng):
    """Flapping: single puffs at an uneven pace, each one with its own strength."""
    n = int(seconds * R)
    x = np.zeros(n + R)
    at = 0.01
    drift = rng.uniform(-.25, .25)
    while at < seconds - .03:
        along = at / seconds
        gap = 1 / (f * (1 + drift * along) * (1.15 - .45 * along ** 3) * rng.normal(1, .07 + .1 * wet))
        m = int(gap * rng.uniform(.5, .8) * R)
        puff = np.sin(np.pi * np.arange(m) / m) ** .6 * (1 + .5 * rng.normal(size=m))
        i = int(at * R)
        x[i:i + m] += puff * rng.uniform(.65, 1) * np.interp(along, [0, .08, .6, 1], [.4, 1, .75, .2])
        at += max(gap, .004)
    x = np.diff(x[:n], prepend=0)
    return unit(resonance(x, 230, 110, 1)) + .6 * unit(resonance(x, 560, 200, 1)) + .25 * unit(resonance(x, 1350, 420, 1))

def make(job):
    name, kind, *args = job
    rng = np.random.default_rng(sum(name.encode()) * 31 + len(name))
    x = globals()[kind](*args, rng)
    save(name, room(x, rng) if kind in ('relief', 'ease', 'strain', 'plop', 'thud', 'fart') else x)

MAN, WOMAN = (115, 1.0), (208, 1.17)
JOBS = []
for who, (pitch, size) in (('male', MAN), ('female', WOMAN)):
    for i in range(1, 7):
        JOBS.append((f'relief_{who}{i}', 'relief', i, pitch, size))
    for i in range(1, 5):
        JOBS.append((f'ease_{who}{i}', 'ease', i, pitch, size))
    for i, (p, s) in enumerate([(.98, 1.25), (1.08, 1.6), (1.03, .9), (.92, 1.1)], 1):
        JOBS.append((f'strain_{who}{i}', 'strain', pitch * p, size, s))
for i in range(1, 5):
    JOBS += [(f'stream_ground{i}', 'ground'), (f'stream_bowl{i}', 'bowl'), (f'squelch{i}', 'squelch')]
for i in range(1, 4):
    JOBS += [(f'drops{i}', 'drops'), (f'plop{i}', 'plop', 190 + 45 * i), (f'thud{i}', 'thud')]
for i, (f, s, w) in enumerate([(82, .35, .2), (105, .55, .5), (66, .85, .4), (140, .28, .1), (74, .6, 1)], 1):
    JOBS.append((f'fart{i}', 'fart', f, s, w))

if __name__ == '__main__':
    with ProcessPoolExecutor() as pool:
        list(pool.map(make, JOBS))
