#!/usr/bin/env python3
"""Generates every texture and sound of End Cataclysm from scratch (numpy, Pillow, ffmpeg with libvorbis).

The results are committed, so this is only needed to change them:  python3 tools/generate_assets.py [textures|sounds]
"""
import json
import subprocess
import sys
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

import numpy as np
from PIL import Image

RES = Path(__file__).resolve().parent.parent / "src/main/resources"
ASSETS = RES / "assets/endcataclysm"
RATE = 44100


# ---------------------------------------------------------------- textures
# Light is screen-blended in game: black is transparent, so every texture is opaque RGB.

def save(name, rgb, smooth=None):
    if rgb.ndim == 2:
        rgb = np.repeat(rgb[..., None], 3, axis=2)
    path = ASSETS / "textures" / f"{name}.png"
    path.parent.mkdir(parents=True, exist_ok=True)
    Image.fromarray((np.clip(rgb, 0, 1) * 255 + 0.5).astype(np.uint8), "RGB").save(path, optimize=True)
    if smooth is not None:
        meta = {"texture": {"blur": True, "clamp": smooth == "clamp"}}
        path.with_suffix(".png.mcmeta").write_text(json.dumps(meta, indent=2) + "\n")


def grid(size):
    axis = (np.arange(size) + 0.5) / size * 2 - 1
    x, y = np.meshgrid(axis, axis)
    return x, y, np.hypot(x, y), np.arctan2(y, x)


def noise(shape, seed, slope=2.0, low=1, high=1e9, stretch=(1.0, 1.0)):
    """Tileable fractal noise in 0..1 by shaping a random spectrum."""
    rng = np.random.default_rng(seed)
    fy = np.fft.fftfreq(shape[0])[:, None] * shape[0] * stretch[0]
    fx = np.fft.fftfreq(shape[1])[None, :] * shape[1] * stretch[1]
    f = np.hypot(fx, fy)
    amp = np.where((f >= low) & (f <= high), 1 / np.maximum(f, 1e-6) ** slope, 0)
    out = np.fft.ifft2(np.fft.fft2(rng.standard_normal(shape)) * amp).real
    lo, hi = np.percentile(out, [0.5, 99.5])
    return np.clip((out - lo) / (hi - lo), 0, 1)


def edge(r, start=0.75):
    t = np.clip((1 - r) / (1 - start), 0, 1)
    return t * t * (3 - 2 * t)


def line(shape, points, width):
    y, x = np.mgrid[0:shape, 0:shape] + 0.5
    best = np.full((shape, shape), 1e9)
    for (x1, y1), (x2, y2) in zip(points, points[1:]):
        dx, dy = x2 - x1, y2 - y1
        t = np.clip(((x - x1) * dx + (y - y1) * dy) / (dx * dx + dy * dy + 1e-9), 0, 1)
        best = np.minimum(best, np.hypot(x - x1 - t * dx, y - y1 - t * dy))
    return np.exp(-(best / width) ** 2) + 0.35 * np.exp(-best / (width * 3))


def textures():
    x, y, r, a = grid(256)
    save("environment/glow", (np.exp(-r * r * 5.5) * 0.7 + np.exp(-r * 9) * 0.5) * edge(r, 0.35), "clamp")

    # Aurora: fine vertical rays with broader folds, brightest at the hem.
    folds = noise((1, 512), 3, 0.7, 1, 40)
    fine = noise((1, 512), 4, 0.35, 12, 120)
    v = np.linspace(0, 1, 128)[:, None]
    rays = 0.25 + 0.75 * folds ** 1.4 * (0.45 + 0.55 * fine)
    save("environment/aurora", rays * (0.55 + 0.45 * v) * (0.85 + 0.15 * noise((128, 512), 5, 1.5, 1, 30)), "repeat")

    n = noise((512, 512), 11, 1.75, 2)
    ridged = 1 - np.abs(noise((512, 512), 12, 1.6, 2) * 2 - 1)
    save("environment/storm_clouds", np.clip(n * 1.5 - 0.35, 0, 1) * (0.45 + 0.55 * ridged ** 2), "repeat")

    x, y, r, a = grid(512)
    plasma = 1 - np.abs(noise((512, 512), 21, 1.5, 4) * 2 - 1)
    body = np.clip((0.80 - r) / 0.05, 0, 1)
    limb = np.sqrt(np.clip(1 - (r / 0.8) ** 2, 0, 1))
    heat = body * (0.45 + 0.55 * limb) * (0.62 + 0.38 * plasma ** 2)
    corona = np.exp(-np.clip(r - 0.78, 0, None) * 16) * edge(r, 0.78) * 0.9
    core = np.maximum(heat, corona * (1 - body))
    save("environment/star", np.stack([core * 1.05, core ** 1.5 * 0.92, core ** 0.85], -1), "clamp")

    rng = np.random.default_rng(31)
    beam = np.zeros_like(r)
    for _ in range(46):
        delta = np.angle(np.exp(1j * (a - rng.uniform(-np.pi, np.pi))))
        beam += rng.uniform(0.2, 1) * np.exp(-(delta / rng.uniform(0.012, 0.06)) ** 2) \
            * np.exp(-r * rng.uniform(1.6, 5))
    save("environment/rays", np.clip(beam, 0, 1) * edge(r, 0.45) * np.clip(r / 0.12, 0, 1), "clamp")

    wobble = (noise((512, 512), 41, 1.7, 2) - 0.5) * 0.05
    rr = r + wobble
    ring = np.exp(-((rr - 0.86) / 0.022) ** 2) + 0.45 * np.exp(-np.clip(0.86 - rr, 0, None) * 9) * (rr < 0.86)
    save("environment/shock_ring", ring * (0.65 + 0.35 * noise((512, 512), 42, 1.4, 3)) * edge(r, 0.9), "clamp")

    cloud = noise((512, 512), 51, 1.7, 2)
    veins = (1 - np.abs(noise((512, 512), 52, 1.6, 3) * 2 - 1)) ** 5
    shell = np.exp(-((r - 0.45 - (cloud - 0.5) * 0.35) / 0.2) ** 2)
    dust = np.clip(shell * (0.25 + 0.9 * cloud * 0.6 + 0.8 * veins) + 0.5 * np.exp(-r * 7), 0, 1.2) * edge(r, 0.55)
    hue = noise((512, 512), 53, 2.0, 1)
    save("environment/nebula", np.stack([dust * (0.55 + 0.45 * hue), dust * (0.22 + 0.25 * veins),
                                         dust * (1.0 - 0.35 * hue)], -1), "clamp")

    # Particles, stitched into the vanilla particle atlas.
    x, y, r, a = grid(32)
    save("particle/energy_mote", np.clip(np.exp(-(r / 0.16) ** 2) + 0.5 * np.exp(-r * 4.5), 0, 1) * edge(r, 0.4))
    save("particle/quake_ember", np.clip(np.exp(-(r / 0.24) ** 2) + 0.35 * np.exp(-r * 4), 0, 1) * edge(r, 0.4))
    cross = np.exp(-np.abs(x) * 26 - np.abs(y) * 3.6) + np.exp(-np.abs(y) * 26 - np.abs(x) * 3.6)
    save("particle/star_dust", np.clip(cross + np.exp(-(r / 0.13) ** 2) + 0.25 * np.exp(-r * 5), 0, 1) * edge(r, 0.3))
    save("particle/rain_splash", np.clip(np.exp(-((r - 0.72) / 0.09) ** 2) + 0.15 * (r < 0.72), 0, 1) * edge(r, 0.9))
    along = (np.arange(64) + 0.5) / 64
    across = np.linspace(-1, 1, 16)[None, :]
    drop = (np.exp(-(across / 0.3) ** 2) + 0.35 * np.exp(-np.abs(across) * 3)) * (1 - np.abs(across) ** 4)
    head = np.where(along < 0.86, (along / 0.86) ** 1.8, np.cos((along - 0.86) / 0.14 * np.pi / 2))
    # The sprite's bottom edge points in the direction of flight.
    save("particle/energy_rain", square(np.clip(drop * head[:, None], 0, 1)))
    save("particle/wind_streak", square(np.clip(drop * (np.sin(along * np.pi) ** 1.5)[:, None], 0, 1)))

    x, y, r, a = grid(64)
    for i in range(3):
        puff = noise((64, 64), 61 + i, 1.8, 1)
        save(f"particle/end_mist_{i}", np.exp(-(r / 0.5) ** 2) * (0.25 + 0.75 * puff) * edge(r, 0.3))
    for i in range(4):
        rng = np.random.default_rng(71 + i)
        points = [(8 + 48 * t, 32 + rng.uniform(-13, 13) * np.sin(t * np.pi)) for t in np.linspace(0, 1, 8)]
        mid = points[int(rng.integers(2, 6))]
        twig = [mid, (mid[0] + rng.uniform(4, 9), mid[1] + rng.uniform(-14, 14)),
                (mid[0] + rng.uniform(11, 17), mid[1] + rng.uniform(-20, 20))]
        save(f"particle/energy_arc_{i}", np.clip(line(64, points, 1.1) + 0.6 * line(64, twig, 0.8), 0, 1) * edge(r, 0.6))

    logo()


def square(img):
    """Pads a 64x16 streak to a square by widening it: sprites are stretched to their quad anyway."""
    return np.repeat(img, 4, axis=1)


def logo():
    tex = lambda n: np.asarray(Image.open(ASSETS / f"textures/environment/{n}.png").convert("RGB")) / 255.0
    canvas = np.zeros((512, 512, 3)) + np.array([0.035, 0.012, 0.07])
    screen = lambda base, layer: base + layer * (1 - base)
    canvas = screen(canvas, tex("storm_clouds") * [0.35, 0.12, 0.55])
    canvas = screen(canvas, tex("nebula") * 0.8)
    canvas = screen(canvas, tex("rays") * [0.8, 0.45, 1.0])
    canvas = screen(canvas, tex("shock_ring") * [0.7, 0.3, 0.9])
    small = Image.fromarray((tex("star") * 255).astype(np.uint8)).resize((200, 200), Image.LANCZOS)
    layer = np.zeros_like(canvas)
    layer[156:356, 156:356] = np.asarray(small) / 255.0
    canvas = screen(canvas, layer)
    Image.fromarray((np.clip(canvas, 0, 1) * 255).astype(np.uint8)).resize((256, 256), Image.LANCZOS) \
        .save(RES / "endcataclysm_logo.png", optimize=True)


# ---------------------------------------------------------------- sounds

def band(seconds, seed, shape):
    """Noise with the given spectrum. Built from whole cycles only, hence it loops without a seam."""
    n = int(seconds * RATE)
    f = np.fft.rfftfreq(n, 1 / RATE)
    f[0] = 1e-3
    rng = np.random.default_rng(seed)
    spectrum = shape(f) * np.exp(2j * np.pi * rng.random(f.size))
    spectrum[0] = 0
    out = np.fft.irfft(spectrum, n)
    return out / np.std(out)


def bump(center, octaves):
    return lambda f: np.exp(-(np.log2(f / center) / octaves) ** 2) / np.sqrt(f)


def tone(seconds, freq, cycles_lfo=0, depth=0.0, phase=0.0):
    """Sine rounded to whole cycles, with an optional looping tremolo."""
    t = np.arange(int(seconds * RATE)) / RATE
    wave = np.sin(2 * np.pi * round(freq * seconds) / seconds * t + phase)
    return wave * (1 - depth + depth * np.sin(2 * np.pi * cycles_lfo / seconds * t + phase * 1.7))


def lfo(seconds, seed, highest):
    """Smooth looping random curve, 0..1."""
    n = int(seconds * RATE)
    t = np.arange(n) / n
    rng = np.random.default_rng(seed)
    out = sum(rng.normal() / k ** 0.5 * np.sin(2 * np.pi * (k * t + rng.random())) for k in range(1, highest + 1))
    return (out - out.min()) / (out.max() - out.min())


def pings(seconds, seed, amount, low, high, decay, wrap=True):
    """Scattered glassy plinks. Tails wrap around so that the loop stays seamless."""
    n = int(seconds * RATE)
    out = np.zeros(n)
    rng = np.random.default_rng(seed)
    for _ in range(amount):
        d = decay * rng.uniform(0.5, 1.6)
        t = np.arange(int(min(d * 7, seconds * 0.9) * RATE)) / RATE
        f = np.exp(rng.uniform(np.log(low), np.log(high)))
        ping = (np.sin(2 * np.pi * f * t) + 0.3 * np.sin(2 * np.pi * f * 2.76 * t)) * np.exp(-t / d)
        ping *= rng.uniform(0.2, 1) * np.minimum(1, t / 0.002)
        start = rng.integers(0, n)
        if wrap:
            np.add.at(out, (start + np.arange(ping.size)) % n, ping)
        else:
            end = min(n, start + ping.size)
            out[start:end] += ping[:end - start]
    return out


def stereo(make):
    return np.stack([make(0), make(1)], -1)


def reverb(x, seconds, seed, wet, brightness=2500):
    n = int(seconds * RATE)
    rng = np.random.default_rng(seed)
    t = np.arange(n) / RATE
    channels = []
    for c in range(x.shape[1]):
        impulse = rng.standard_normal(n) * np.exp(-t * 6.0 / seconds)
        size = x.shape[0] + n
        f = np.fft.rfftfreq(size, 1 / RATE)
        tail = np.fft.irfft(np.fft.rfft(x[:, c], size) * np.fft.rfft(impulse, size) / (1 + (f / brightness) ** 2), size)
        tail *= np.max(np.abs(x)) / np.max(np.abs(tail))
        dry = np.pad(x[:, c], (0, n))
        channels.append(dry * (1 - wet) + tail * wet)
    return np.stack(channels, -1)


def write(name, x, peak=0.85, fade=0.0):
    x = x if x.ndim == 2 else x[:, None]
    x = np.tanh(x / np.max(np.abs(x)) * 1.3)
    x = x / np.max(np.abs(x)) * peak
    if fade:
        n = int(fade * RATE)
        x[-n:] *= np.linspace(1, 0, n)[:, None] ** 2
    path = ASSETS / "sounds" / f"{name}.ogg"
    path.parent.mkdir(parents=True, exist_ok=True)
    pcm = (x * 32767).astype("<i2").tobytes()
    subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-f", "s16le", "-ar", str(RATE), "-ac", str(x.shape[1]),
                    "-i", "-", "-map_metadata", "-1", "-fflags", "+bitexact", "-flags:a", "+bitexact",
                    "-c:a", "libvorbis", "-q:a", "4", str(path)], input=pcm, check=True)


def s_fog():
    d = 14
    write("ambient/fog", stereo(lambda c: 0.5 * band(d, 100 + c, bump(140, 1.0)) * (0.4 + 0.6 * lfo(d, 110 + c, 4))
          + 0.12 * band(d, 120 + c, bump(900, 0.7)) * lfo(d, 130 + c, 6)
          + 0.5 * tone(d, 55, 3, 0.4, c) + 0.3 * tone(d, 82.5, 2, 0.5, 1 + c) + 0.16 * tone(d, 116.5, 5, 0.5, 2 + c)), 0.6)


def s_rain():
    d = 12
    write("ambient/rain", stereo(lambda c: 0.30 * band(d, 200 + c, bump(5200, 1.0)) * (0.7 + 0.3 * lfo(d, 210 + c, 5))
          + 0.14 * band(d, 220 + c, bump(700, 1.0)) + 0.8 * pings(d, 230 + c, 420, 1400, 6500, 0.035)
          + 0.35 * pings(d, 240 + c, 26, 500, 1300, 0.35)), 0.6)


def howl(d, seed, center, width, highest):
    """Wind as several resonances that swell at different times."""
    out = 0
    for i in range(6):
        f = center * 2 ** ((i - 2) * 0.45)
        out = out + band(d, seed + i, bump(f, width)) * lfo(d, seed + 20 + i, highest) ** 1.8 / (1 + 0.35 * i)
    return out


def s_wind():
    d = 16
    write("ambient/wind", stereo(lambda c: howl(d, 300 + 50 * c, 260, 0.22, 7) + 0.5 * band(d, 390 + c, bump(120, 1.0))), 0.75)


def s_storm():
    d = 16
    write("ambient/storm", stereo(lambda c: 1.2 * howl(d, 400 + 50 * c, 190, 0.32, 10)
          + 1.0 * band(d, 490 + c, bump(65, 0.9)) * (0.5 + 0.5 * lfo(d, 494 + c, 5))
          + 0.25 * band(d, 498 + c, bump(2600, 1.0)) * lfo(d, 502 + c, 9)), 0.85)


def s_aurora():
    d = 16
    notes = [220, 277.2, 329.6, 415.3, 554.4, 659.3]
    write("ambient/aurora", stereo(lambda c: sum(
        (tone(d, n + 0.4 * c, 1 + i % 4, 0.5, i * 1.3 + c) + 0.5 * tone(d, n * 1.004, 2 + i % 3, 0.5, i + c * 2))
        / (1 + i * 0.4) for i, n in enumerate(notes))
        + 0.5 * pings(d, 510 + c, 30, 1100, 3600, 0.5) + 0.10 * band(d, 520 + c, bump(3000, 0.8)) * lfo(d, 530 + c, 5)), 0.55)


def thunder(seed, distant):
    d = 6.5
    n = int(d * RATE)
    t = np.arange(n) / RATE
    rng = np.random.default_rng(seed)
    low = band(d, seed, bump(48 if distant else 60, 0.9))
    roll = sum(rng.uniform(0.3, 1) * np.exp(-np.clip(t - s, 0, None) * rng.uniform(1.5, 4)) * (1 - np.exp(-np.clip(t - s, 0, None) * 25))
               for s in np.sort(rng.uniform(0, 3.2, 9)))
    x = low * roll * np.exp(-t * 0.45)
    if not distant:
        crack = band(d, seed + 1, bump(1900, 1.7))
        hits = sum(rng.uniform(0.4, 1) * np.where(t >= s, np.exp(-(t - s) * rng.uniform(18, 45)), 0)
                   for s in np.concatenate([[0], rng.uniform(0.02, 0.45, 9)]))
        # An electric, descending zap gives the bolt its otherworldly colour.
        zap = np.sin(2 * np.pi * np.cumsum(180 + 2600 * np.exp(-t * 14)) / RATE) * np.exp(-t * 9)
        x = 0.8 * x + 0.75 * crack * hits + 0.7 * zap
    x = reverb(x[:, None], 2.5, seed + 2, 0.35, 900 if distant else 2200)
    return x[:int(7.5 * RATE)]


def s_thunder(i):
    write(f"storm/thunder_{i}", thunder(600 + 10 * i, False), 0.95, 1.5)


def s_distant(i):
    write(f"storm/thunder_distant_{i}", thunder(650 + 10 * i, True), 0.8, 1.5)


def s_quake():
    d = 12
    def side(c):
        grind = band(d, 710 + c, bump(210, 0.6)) * lfo(d, 720 + c, 60) ** 3
        return (1.3 * band(d, 700 + c, bump(42, 0.7)) * (0.55 + 0.45 * lfo(d, 730 + c, 14)) + 0.7 * grind
                + 0.5 * tone(d, 36, 6, 0.4, c) + 0.10 * band(d, 740 + c, bump(1400, 0.8)) * lfo(d, 750 + c, 70) ** 5)
    write("quake/rumble", stereo(side), 0.9)


def s_quake_wave():
    d = 4.0
    t = np.arange(int(d * RATE)) / RATE
    env = (1 - np.exp(-t * 9)) * np.exp(-t * 1.5)
    sweep = np.sin(2 * np.pi * np.cumsum(38 + 60 * np.exp(-t * 2.2)) / RATE)
    write("quake/wave", stereo(lambda c: env * (1.0 * sweep + 0.6 * band(d, 760 + c, bump(150, 1.1))
          + 0.12 * band(d, 770 + c, bump(1500, 0.8)) * np.exp(-t * 2))), 0.8, 0.8)


def s_charge():
    d = 12
    write("supernova/charge", stereo(lambda c: sum(tone(d, f * (1 + 0.002 * c), 24 + 6 * i, 0.35, i + c) / (1 + i * 0.5)
          for i, f in enumerate([48, 72, 96.3, 144, 192.5, 288])) + 0.5 * band(d, 800 + c, bump(420, 0.5)) * lfo(d, 810 + c, 24)
          + 0.12 * band(d, 820 + c, bump(3800, 0.5)) * lfo(d, 830 + c, 30)), 0.75)


def s_swell():
    d = 7.0
    t = np.arange(int(d * RATE)) / RATE
    env = np.clip(t / 4.2, 0, 1) ** 2.4 * np.where(t > 4.2, np.exp(-(t - 4.2) * 1.5), 1)
    chord = [65.4, 98, 130.8, 155.6, 196, 311.1]
    x = stereo(lambda c: env * (sum(np.sin(2 * np.pi * f * (1 + 0.0015 * (c * 2 - 1)) * t + i) / (1 + 0.3 * i)
        for i, f in enumerate(chord)) + 0.5 * band(d, 850 + c, bump(1100, 1.0)) * np.clip(t / 4.2, 0, 1) ** 2))
    write("supernova/swell", reverb(x, 2.5, 860, 0.35)[:int(8.5 * RATE)], 0.8, 1.5)


def s_blast():
    d = 14.0
    t = np.arange(int(d * RATE)) / RATE
    drop = np.sin(2 * np.pi * np.cumsum(24 + 130 * np.exp(-t * 3.2)) / RATE) * np.exp(-t * 0.42)
    x = stereo(lambda c: 1.7 * drop
        + 1.2 * band(d, 900 + c, bump(55, 1.0)) * np.exp(-t * 0.35)
        + 1.0 * band(d, 910 + c, bump(700, 1.8)) * (np.exp(-t * 5) + 0.18 * np.exp(-t * 0.8))
        + 0.35 * band(d, 920 + c, bump(5000, 1.0)) * np.exp(-t * 1.6)
        + 0.5 * sum(np.sin(2 * np.pi * f * (1 + 0.002 * c) * t) / (i + 1) for i, f in enumerate([65.4, 98, 196, 392]))
        * np.exp(-t * 0.4) * (1 - np.exp(-t * 2))
        + 0.25 * pings(d, 930 + c, 90, 900, 5000, 0.5, wrap=False) * np.exp(-t * 0.25) * (1 - np.exp(-t)))
    write("supernova/blast", reverb(x, 4.0, 940, 0.35, 3000)[:int(16 * RATE)], 0.98, 5.0)


def s_aftermath():
    d = 16
    notes = [98, 146.8, 196, 233.1, 293.7, 440]
    write("supernova/aftermath", stereo(lambda c: sum(tone(d, n * (1 + 0.0015 * c), 1 + i % 3, 0.55, i * 2 + c) / (1 + 0.45 * i)
          for i, n in enumerate(notes)) + 0.45 * pings(d, 950 + c, 34, 1200, 4800, 0.6)
          + 0.15 * band(d, 960 + c, bump(500, 0.9)) * lfo(d, 970 + c, 5)), 0.6)


def sounds():
    jobs = [s_fog, s_rain, s_wind, s_storm, s_aurora, s_quake, s_quake_wave, s_charge, s_swell, s_blast, s_aftermath]
    jobs += [lambda i=i: s_thunder(i) for i in range(1, 4)] + [lambda i=i: s_distant(i) for i in range(1, 3)]
    with ThreadPoolExecutor(3) as pool:
        for job in [pool.submit(j) for j in jobs]:
            job.result()


if __name__ == "__main__":
    what = sys.argv[1] if len(sys.argv) > 1 else "all"
    if what in ("all", "textures"):
        textures()
    if what in ("all", "sounds"):
        sounds()
