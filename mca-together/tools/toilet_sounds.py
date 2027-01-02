"""Makes the toilet sounds from nothing: straining, a sigh of relief, drops and plops. Usage: toilet_sounds.py <out>"""
import sys, subprocess, numpy as np
from scipy.signal import lfilter, butter, sosfilt
R = 44100
rng = np.random.default_rng(7)

def formants(x, bands):
    out = np.zeros_like(x)
    for f, width, gain in bands:
        r = np.exp(-np.pi * width / R)
        out += gain * lfilter([1 - r], [1, -2 * r * np.cos(2 * np.pi * f / R), r * r], x)
    return out

def env(n, *points):
    return np.interp(np.arange(n) / n, [p[0] for p in points], [p[1] for p in points])

def save(name, x):
    x = x / np.abs(x).max() * 0.8
    subprocess.run(['ffmpeg', '-loglevel', 'error', '-y', '-f', 'f32le', '-ar', str(R), '-ac', '1', '-i', '-', '-c:a', 'libvorbis', '-q:a', '4',
                    '-map_metadata', '-1', f'{sys.argv[1]}/{name}.ogg'], input=x.astype(np.float32).tobytes(), check=True)

def strain(pitch, size, seconds):
    """A pressed 'hnnng' behind closed lips, trembling with effort, and a short puff at the end."""
    n = int(seconds * R)
    t = np.arange(n) / R
    shake = 1 + 0.02 * np.sin(2 * np.pi * 9 * t) + 0.012 * np.cumsum(rng.normal(size=n)) / np.sqrt(n)
    f = pitch * env(n, (0, .92), (.25, 1), (.7, 1.1), (1, .95)) * shake
    phase = np.cumsum(f) / R
    voice = (phase % 1 < .22) * 1.0 - .22 + .05 * rng.normal(size=n)          # a tight throat: short pulses
    voice *= 1 - .45 * (np.sin(np.pi * phase) > .2) * env(n, (0, 0), (.5, .4), (.9, 1), (1, 1))  # creaks
    x = formants(voice, [(290 * size, 70, 1), (1050 * size, 180, .22), (2300 * size, 260, .1)])
    x *= env(n, (0, 0), (.06, .7), (.5, 1), (.88, .9), (.94, 0), (1, 0)) * (1 + .25 * np.sin(2 * np.pi * 9 * t))
    puff = formants(rng.normal(size=n), [(900 * size, 500, 1), (2200 * size, 900, .8)])
    return x / np.abs(x).max() + .35 * puff / np.abs(puff).max() * env(n, (0, 0), (.9, 0), (.93, 1), (1, 0))

def relief(size, seconds):
    """'Phew': only breath, no voice."""
    n = int(seconds * R)
    noise = rng.normal(size=n)
    a = formants(noise, [(1500 * size, 500, 1), (2900 * size, 900, .6)]) * env(n, (0, 0), (.08, .8), (.3, 1), (.5, .2), (1, 0))
    b = formants(noise, [(650 * size, 260, 1), (1100 * size, 400, .6)]) * env(n, (0, 0), (.25, .1), (.45, 1), (1, 0))
    return a / np.abs(a).max() + .9 * b / np.abs(b).max()

def drop(f, seconds=.09):
    n = int(seconds * R)
    t = np.arange(n) / R
    return np.sin(2 * np.pi * np.cumsum(f * (1 + 6 * t)) / R) * np.exp(-t * 55)

def trickle(seconds):
    n = int(seconds * R)
    x = np.zeros(n + R)
    for at in np.sort(rng.uniform(0, seconds - .15, int(seconds * 34))):
        d = drop(rng.uniform(700, 2100)) * rng.uniform(.15, 1)
        x[int(at * R):int(at * R) + len(d)] += d
    hiss = sosfilt(butter(2, [1800, 6000], 'band', fs=R, output='sos'), rng.normal(size=n)) * .05
    return (x[:n] + hiss) * env(n, (0, 0), (.06, 1), (.92, 1), (1, 0))

def plop(f):
    n = int(.35 * R)
    t = np.arange(n) / R
    x = np.sin(2 * np.pi * np.cumsum(f * (1 + 1.6 * np.exp(-t * 40))) / R) * np.exp(-t * 20)
    squash = sosfilt(butter(2, [250, 1400], 'band', fs=R, output='sos'), rng.normal(size=n)) * np.exp(-t * 28)
    return x + .8 * squash / np.abs(squash).max() + np.roll(np.pad(drop(f * 3.5), (0, n))[:n], int(.1 * R)) * .3

for i, (p, s) in enumerate([(112, 1.3), (124, 1.7), (118, .9)], 1):
    save(f'strain_male{i}', strain(p, 1, s))
for i, (p, s) in enumerate([(205, 1.2), (222, 1.6), (214, .85)], 1):
    save(f'strain_female{i}', strain(p, 1.17, s))
for i, s in enumerate([.9, 1.15], 1):
    save(f'relief_male{i}', relief(1, s))
    save(f'relief_female{i}', relief(1.18, s))
for i in 1, 2, 3:
    save(f'drops{i}', trickle(1))
    save(f'plop{i}', plop(95 + 22 * i))

def fart(f, seconds):
    n = int(seconds * R)
    t = np.arange(n) / R
    wobble = np.interp(t, np.linspace(0, seconds, 9), rng.uniform(.8, 1.2, 9))
    phase = np.cumsum(f * wobble * env(n, (0, 1.1), (.6, 1), (1, .7))) / R
    x = formants((phase % 1 < .3) - .3 + .15 * rng.normal(size=n), [(240, 130, 1), (620, 260, .5)])
    return x * env(n, (0, 0), (.05, 1), (.7, .8), (1, 0))

for i, (f, s) in enumerate([(78, .35), (95, .55), (62, .8)], 1):
    save(f'fart{i}', fart(f, s))
