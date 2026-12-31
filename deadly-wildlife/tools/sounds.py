"""Makes the voices. Usage: sounds.py <folder with the ESC-50 clips and esc.json> <folder with the animal sounds of 0 A.D.> <out>

Only ESC-50 clips under CC0 or CC-BY are used (esc.json lists them). Snakes, spiders and sea animals have quiet voices in nature, so
those are synthesised."""
import json, os, subprocess, sys, zlib
from concurrent.futures import ThreadPoolExecutor
import numpy as np
from species import SPECIES

SR = 44100
ESC, OAD, OUT = sys.argv[1:4]
CLIPS = json.load(open(ESC + '/esc.json'))
USED = {}


def read(path):
    raw = subprocess.run(['ffmpeg', '-v', 'error', '-i', path, '-ac', '1', '-ar', str(SR), '-f', 'f32le', '-'], capture_output=True).stdout
    return np.frombuffer(raw, np.float32).astype(float)


def band(x, lo, hi):
    f = np.fft.rfft(x); q = np.fft.rfftfreq(len(x), 1 / SR)
    g = 1 / (1 + (lo / np.maximum(q, 1)) ** 6) * 1 / (1 + (q / hi) ** 6)
    return np.fft.irfft(f * g, len(x))


def pitch(x, k):
    n = int(len(x) / k); return np.interp(np.arange(n) * k, np.arange(len(x)), x)


def env(n, a=.02, r=.2):
    e = np.ones(n); i, o = max(1, int(a * SR)), max(1, int(r * SR)); i, o = min(i, n // 2), min(o, n // 2)
    e[:i] *= np.linspace(0, 1, i) ** 1.5; e[-o:] *= np.linspace(1, 0, o) ** 1.5; return e


def norm(x, peak=.85): return x / max(1e-6, np.abs(x).max()) * peak


def loud(x, sec, skip=0):
    """The strongest part of a recording that lasts sec seconds."""
    n = int(sec * SR)
    if len(x) <= n: return x
    e = np.convolve(x ** 2, np.ones(n), 'valid')[::441]; k = int(np.argmax(e)) * 441
    return x[max(0, k - 1200):max(0, k - 1200) + n]


CACHE = {}


def real(kind, rng, sec, k, lo=60, hi=14000):
    """A piece of a real recording of this kind, played k times as fast."""
    if kind[0] == '@': names = sorted(f for f in os.listdir(OAD) if f.startswith(kind[1:])); base = OAD
    else: names = sorted(n + '.wav' for n, v in CLIPS.items() if v[0] == kind); base = ESC
    for _ in range(12):
        f = names[rng.integers(len(names))]
        x = CACHE.setdefault(f, read(base + '/' + f))
        y = loud(x, sec * k)
        if len(y) < SR * .1 or np.abs(y).max() < .03: continue
        # Recordings with a loud background are no use here.
        fr = np.sqrt(np.convolve(x ** 2, np.ones(2205) / 2205, 'same')[::2205])
        if kind[0] != '@' and kind not in ('insects', 'crickets', 'frog') and np.percentile(fr, 15) > .25 * fr.max(): continue
        USED[f] = 1
        y = band(pitch(y, k), lo, hi); return norm(y * env(len(y), .008, min(.18, len(y) / SR / 3)))
    raise ValueError(kind)


def t(sec): return np.arange(int(sec * SR)) / SR
def noise(rng, sec): return rng.standard_normal(int(sec * SR))


def mix(*xs):
    out = np.zeros(max(len(x) for x in xs))
    for x in xs: out[:len(x)] += x
    return norm(out)


def hiss(rng, sec, k, rasp=0):
    x = band(noise(rng, sec), 1800 * k, 8500 * min(1.4, k)); a = t(sec)
    slow = 1 + .35 * np.sin(2 * np.pi * (1.3 + rng.random()) * a + rng.random() * 6) + .15 * band(noise(rng, sec), 5, 40) * 6
    if rasp: slow *= .35 + .65 * (np.sin(2 * np.pi * rasp * a) > 0)
    return norm(x * slow * env(len(x), .12 * sec, .45 * sec), .6)


def clicks(rng, sec, rate, f, sharp=900, jitter=.3):
    x = np.zeros(int(sec * SR)); p = 0.0
    while p < sec - .02:
        i = int(p * SR); n = min(len(x) - i, 900); a = np.arange(n) / SR; q = f * (1 + (rng.random() - .5) * .3)
        x[i:i + n] += np.sin(2 * np.pi * q * a) * np.exp(-a * sharp) * (.6 + .4 * rng.random()); p += (1 + (rng.random() - .5) * jitter) / rate
    return norm(x * env(len(x), .02, .15 * sec), .7)


def bubbles(rng, sec, n, lo, hi):
    x = np.zeros(int(sec * SR))
    for _ in range(n):
        i = int(rng.random() * (sec - .1) * SR); a = np.arange(min(len(x) - i, 4000)) / SR; f = lo * (hi / lo) ** rng.random()
        x[i:i + len(a)] += np.sin(2 * np.pi * (f * a + f * 3 * a * a)) * np.exp(-a * 42) * rng.random()
    return norm(x, .7)


def tone(sec, f0, f1, harmonics, vib=0, rough=0, rng=None, bend=1.0):
    a = t(sec); f = f0 + (f1 - f0) * (a / sec) ** bend
    ph = 2 * np.pi * np.cumsum(f * (1 + vib * np.sin(2 * np.pi * 7 * a))) / SR
    x = sum(g * np.sin(ph * (i + 1)) for i, g in enumerate(harmonics))
    if rough: x *= 1 + rough * band(rng.standard_normal(len(x)), 20, 90) * 10
    return norm(x * env(len(x), .03, .3 * sec))


def join(*xs, gap=.04):
    g = np.zeros(int(gap * SR)); out = []
    for x in xs: out += [x, g]
    return np.concatenate(out)


def bite(rng, k=1):
    x = band(noise(rng, .16), 200 * k, 2600 * k) * np.exp(-t(.16) * 34)
    return norm(mix(x, np.sin(2 * np.pi * 95 * k * t(.16)) * np.exp(-t(.16) * 40) * .7), .8)


def splash(rng, k=1): return norm(band(noise(rng, .5), 300 * k, 3200 * k) * env(int(.5 * SR), .02, .42) * .5 + bubbles(rng, .5, 14, 250 * k, 900 * k), .75)


def voice(kind, k, ev, rng):
    A, W, B, H, D = (ev == e for e in ('ambient', 'warn', 'attack', 'hurt', 'death'))
    sec = dict(ambient=1.1, warn=1.6, attack=.45, hurt=.45, death=1.3)[ev]
    if kind.startswith('hiss'):
        k *= .72 if 'deep' in kind else 1
        x = hiss(rng, sec * (1.2 if W else 1), k)
        if 'deep' in kind and (W or D): x = mix(x, .5 * band(noise(rng, sec), 90 * k, 500 * k) * env(int(sec * SR), .2, .5))
        if 'wet' in kind: x = mix(x * .6, bubbles(rng, sec, 14, 400, 1500) * .5)
        return mix(x, bite(rng, 1.3 * k)) if B else (x * np.exp(-t(len(x) / SR)[:len(x)] * 2.2) if D else x)
    if kind == 'rattle_hiss':
        r = clicks(rng, sec, 55, 5200 * k, 1500); return mix(r, hiss(rng, sec, k * .8) * .5) if not B else mix(hiss(rng, .4, k), bite(rng))
    if kind == 'saw': return hiss(rng, sec, k, 0 if B or H else 26) if not B else mix(hiss(rng, .35, k), bite(rng, 1.5))
    if kind in ('spider', 'scorpion', 'centipede'):
        n = dict(spider=(34, 2100), scorpion=(22, 3100), centipede=(60, 2600))[kind]
        if A: return clicks(rng, .9, n[0] * .7, n[1] * k, 700, .9) * .7
        if W: return mix(hiss(rng, 1.3, .8 * k, 38 if kind != 'scorpion' else 24), real('crickets', rng, 1.2, .5 * k, 300, 7000) * .45)
        if B: return mix(clicks(rng, .25, 70, n[1] * k), bite(rng, 2))
        return mix(hiss(rng, sec, 1.1 * k, 60), clicks(rng, sec, 45 if H else 26, n[1] * k * 1.2) * .7)
    if kind in ('buzz', 'buzz_low'):
        f = 215 * k if kind == 'buzz' else 118 * k
        b = tone(sec + .3, f, f * (1.35 if W or B else .55 if D else 1.02), [1, .8, .7, .5, .45, .3, .25, .2, .15], .03, .05, rng)
        return mix(b, real('insects', rng, sec + .2, .8 * k, 120, 9000) * .55)
    if kind == 'ant':
        return mix(clicks(rng, sec, 40 if W else 24, 4200 * k, 1400, .8), real('crickets', rng, sec, .8 * k, 900, 11000) * (.5 if W or D else .25), *( [bite(rng, 2.4)] if B else []))
    if kind == 'frog_high':
        if A or W: return real('frog', rng, 1.0, 1.35 * k, 500, 12000)
        return tone(sec * .6, 2600 * k, 1500 * k, [1, .4, .2], .04, .06, rng)
    if kind == 'frog_low':
        if A or W: return real('frog', rng, 1.2, .8 * k, 90, 7000)
        return real('frog', rng, sec, 1.0 * k, 150, 8000)
    if kind == 'cat_big':
        if A: return real('@lion_select', rng, 1.4, 1.15 * k)
        if W: return real('@lion_attack', rng, 1.7, 1.25 * k)
        if B: return mix(real('@lion', rng, .7, 1.5 * k), bite(rng, .8))
        return real('@lion', rng, sec + .2, 1.55 * k if H else 1.2 * k)
    if kind == 'cat_scream':
        if A: return real('cat', rng, 1.1, .62 * k * 1.3, 80, 9000)
        if W: return mix(real('cat', rng, 1.6, .75, 100, 10000), real('@lion_attack', rng, 1.6, 1.7) * .6)
        if B: return mix(real('@lion', rng, .6, 1.8), bite(rng))
        return real('cat', rng, sec + .2, .85, 100, 10000)
    if kind == 'growl_huge':
        low = band(noise(rng, sec + .5), 40, 260) * (1 + .8 * np.sign(np.sin(2 * np.pi * 21 * t(sec + .5)))) * env(int((sec + .5) * SR), .2, .6)
        if B: return mix(bite(rng, .6), low[:int(.5 * SR)] * .5)
        return mix(norm(low), real('@lion', rng, sec + .5, .62) * .7)
    if kind == 'growl_big':
        if A: return mix(real('pig', rng, 1.0, .55 * k * 1.2, 60, 5000), real('snoring', rng, 1.0, .9, 60, 4000) * .6)
        if B: return mix(real('@lion', rng, .7, .9), bite(rng, .8))
        return real('@lion', rng, sec + .3, .95 if not H else 1.15)
    if kind == 'hyena':
        whoop = lambda f: tone(.42, f, f * 2.1, [1, .55, .3, .15], .01, .02, rng, 2.2)
        if A: return join(whoop(300 * k), whoop(330 * k), whoop(360 * k), gap=.16)
        if W: return join(*[tone(.11 + .03 * rng.random(), (750 + 260 * rng.random()) * k, (520 + 90 * i) * k, [1, .7, .5, .3], .05, .08, rng) for i in range(8)], gap=.045)
        if B: return mix(real('dog', rng, .5, .8), bite(rng, .9))
        return mix(tone(sec, 900 * k, 480 * k, [1, .7, .5, .3], .06, .1, rng), real('dog', rng, sec, 1.1) * .5)
    if kind == 'dog_yap':
        if A: return join(*[tone(.09, 1500 * k * .75, 900 * k * .75, [1, .5, .3], .02, .05, rng) for _ in range(5)], gap=.06)
        return mix(real('dog', rng, sec * .8, k), *([bite(rng)] if B else []))
    if kind == 'badger':
        if W or D: return mix(real('@lion_attack', rng, sec, 1.9 * k), hiss(rng, sec, .8, 32) * .4)
        return mix(real('pig', rng, sec, .85 * k, 100, 8000), *([bite(rng)] if B else []))
    if kind == 'bull':
        if A: return real('@cattle', rng, 1.8, .9 * k)
        if W: return mix(band(noise(rng, .9), 150, 1500) * env(int(.9 * SR), .05, .6) * .5, real('@cattle', rng, 1.4, k))
        if B: return mix(bite(rng, .5), real('cow', rng, .5, .8) * .6)
        return real('@cattle', rng, sec + .4, 1.15 * k)
    if kind == 'baboon':
        if A: return join(*[real('pig', rng, .22, .9, 90, 5000) for _ in range(3)], gap=.12)
        if W: return join(tone(.28, 330 * k, 620 * k, [1, .9, .7, .5, .3], .02, .12, rng), mix(tone(.4, 560 * k, 250 * k, [1, .9, .7, .5, .3], .02, .12, rng), real('dog', rng, .4, .75) * .6))
        return mix(tone(sec, 1200 * k, 700 * k, [1, .8, .6, .4, .3], .07, .18, rng), real('dog', rng, sec, 1.2) * .4)
    if kind == 'loris':
        if A: return tone(.5, 2300 * k * .7, 2900 * k * .7, [1, .2], .03)
        return join(*[tone(.07, 2600 * k * .6, 1900 * k * .6, [1, .5, .3], .05, .1, rng) for _ in range(9 if W else 4)], gap=.03)
    if kind == 'eagle':
        if A: return join(tone(.7, 1900 * k, 1450 * k, [1, .35, .15], .012, .02, rng), tone(.5, 1750 * k, 1300 * k, [1, .35, .15], .012, .02, rng))
        if B: return mix(band(noise(rng, .4), 200, 1800) * env(int(.4 * SR), .1, .25) * .6, tone(.35, 2300 * k, 1500 * k, [1, .5, .3], .03, .06, rng))
        return mix(tone(sec, 2300 * k, 1300 * k, [1, .5, .3, .2], .03, .08, rng), real('crow', rng, sec, 1.25, 400, 9000) * .5)
    if kind == 'seal':
        if A: return mix(tone(1.5, 330 * k, 210 * k, [1, .5, .2], .03, .02, rng), bubbles(rng, 1.4, 12, 200, 700) * .4)
        return mix(real('sheep', rng, sec + .2, .55 * k, 60, 5000), real('@lion', rng, sec + .2, .8) * .6, *([splash(rng, .8)] if B else []))
    if kind == 'wet':
        if A: return bubbles(rng, 1.0, 12, 220 * k, 1100 * k)
        if B: return mix(splash(rng, k), bite(rng, k))
        return mix(splash(rng, k), bubbles(rng, sec, 26, 200 * k, 1300 * k) * .8)
    raise KeyError(kind)


def main():
    jobs = []
    for s in SPECIES:
        d = f"{OUT}/{s['id']}"; os.makedirs(d, exist_ok=True)
        for ev in ('ambient', 'warn', 'attack', 'hurt', 'death'):
            rng = np.random.default_rng(zlib.crc32(f"{s['id']}/{ev}".encode()))
            x = np.nan_to_num(voice(*s['voice'], ev, rng)); x = norm(x * env(len(x), .004, .05), .8 if ev != 'ambient' else .6)
            assert .05 < len(x) / SR < 4 and np.sqrt((x ** 2).mean()) > .01, (s['id'], ev)
            jobs.append((x.astype(np.float32).tobytes(), f'{d}/{ev}.ogg'))
    def write(j): subprocess.run(['ffmpeg', '-v', 'error', '-y', '-f', 'f32le', '-ar', str(SR), '-ac', '1', '-i', '-', '-c:a', 'libvorbis', '-q:a', '1', '-map_metadata', '-1', '-fflags', '+bitexact', '-flags:a', '+bitexact', j[1]], input=j[0], check=True)
    with ThreadPoolExecutor(8) as e: list(e.map(write, jobs))
    lines = ['DEADLY WILDLIFE - SOUND CREDITS', '', 'The recordings were cut, filtered, played faster or slower and mixed. Everything not listed here is synthesised.', '',
             'Animals of 0 A.D. by Wildfire Games, https://play0ad.com', '  Creative Commons Attribution-ShareAlike 3.0, https://creativecommons.org/licenses/by-sa/3.0/ - the sound files made from them are under the same licence']
    lines += ['  ' + f for f in sorted(USED) if f.endswith('.ogg')]
    lines += ['', 'Freesound recordings, collected in ESC-50 by K. J. Piczak, https://github.com/karolpiczak/ESC-50',
              '  CC0: https://creativecommons.org/publicdomain/zero/1.0/   CC-BY: https://creativecommons.org/licenses/by/3.0/']
    lines += ['  ' + CLIPS[f[:-4]][1].lstrip('- ') for f in sorted(USED) if f.endswith('.wav')]
    open(OUT + '/../../../SOUND_CREDITS.txt', 'w').write('\n'.join(lines) + '\n')


main()
