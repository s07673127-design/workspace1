#!/usr/bin/env python3
"""Generates all textures and sounds of Nether Dynamic Weather (numpy, Pillow, ffmpeg with libvorbis).

The results are committed; run this only to change them:  python3 tools/generate_assets.py [textures]
"""
import json
import subprocess
import sys
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

import numpy as np
from PIL import Image

RES = Path(__file__).resolve().parent.parent / "src/main/resources"
ASSETS = RES / "assets/netherweather"
RATE = 44100
T = 128


def save(name, rgb):
    rgb = np.repeat(rgb[..., None], 3, 2) if rgb.ndim == 2 else rgb
    path = ASSETS / f"textures/{name}.png"
    path.parent.mkdir(parents=True, exist_ok=True)
    Image.fromarray((np.clip(rgb, 0, 1) * 255 + 0.5).astype(np.uint8)).save(path, optimize=True)
    path.with_suffix(".png.mcmeta").write_text(json.dumps({"texture": {"blur": True, "clamp": False}}, indent=2) + "\n")


def fractal(size, seed, slope, low=1, high=1e9):
    rng = np.random.default_rng(seed)
    f = np.hypot(*np.meshgrid(np.fft.fftfreq(size) * size, np.fft.fftfreq(size) * size))
    out = np.fft.ifft2(np.fft.fft2(rng.standard_normal((size, size))) * np.where((f >= low) & (f <= high), 1 / np.maximum(f, 1e-6) ** slope, 0)).real
    lo, hi = np.percentile(out, [0.5, 99.5])
    return np.clip((out - lo) / (hi - lo), 0, 1)


def textures():
    # R: white noise, G: the same one z-slice further, B: soft patches.
    r = np.random.default_rng(1).random((256, 256))
    r = np.round(r * 255) / 255
    save("environment/noise", np.stack([r, np.roll(r, (-17, -37), (0, 1)), fractal(256, 2, 1.3, 2)], -1))

    axis = (np.arange(T) + 0.5) / T * 2 - 1
    x, y = np.meshgrid(axis, axis)
    d, a = np.hypot(x, y), np.arctan2(y, x)
    edge = np.clip((1 - d) / 0.25, 0, 1)
    edge = edge * edge * (3 - 2 * edge)
    wob = lambda seed, amount: np.interp(a, np.linspace(-np.pi, np.pi, 65), np.append(w := np.convolve(np.tile(np.random.default_rng(seed).standard_normal(64), 3), np.ones(5) / 5, "same")[64:128], w[0])) * amount
    tiles = [np.zeros((T, T)) for _ in range(16)]
    tiles[0] = np.clip(np.exp(-(d / 0.20) ** 2) + 0.34 * np.exp(-d * 4.2), 0, 1) * edge
    tiles[1] = np.clip(np.exp(-(x / 0.22) ** 2) * np.clip(1 - np.abs(y) ** 1.5, 0, 1) ** 1.6 + 0.25 * np.exp(-np.abs(x) * 5) * (1 - y * y), 0, 1) * np.clip((1 - np.abs(x)) * 5, 0, 1)
    for i, seed in ((2, 11), (3, 12)):
        # Torn paper-thin flakes: a stretched blob whose rim is eaten away by noise.
        body = 0.80 - np.hypot(x * 1.05 + y * 0.35, y * 1.45 - x * 0.25) + 0.75 * (fractal(T, seed, 1.7, 1, 24) - 0.5)
        tiles[i] = np.clip(body / 0.09, 0, 1) * (0.55 + 0.45 * fractal(T, seed + 5, 1.1, 2)) * edge
    # A spore: fuzzy grainy ball with a halo of short irregular hairs.
    hairs = np.clip(0.5 + 1.6 * wob(17, 0.9), 0, 1) * (0.6 + 0.4 * np.cos(a * 23 + 3 * np.sin(a * 5)))
    tiles[4] = np.clip(np.exp(-(d / 0.30) ** 2.4) * (0.62 + 0.5 * fractal(T, 19, 1.2, 3)) + 0.30 * hairs * np.exp(-((d - 0.36) / 0.17) ** 2) + 0.20 * np.exp(-d * 2.8), 0, 1) * edge
    rng = np.random.default_rng(21)
    blob = np.zeros((T, T))
    for _ in range(15):
        cx, cy = rng.normal(0, 0.27, 2)
        blob = np.maximum(blob, rng.uniform(0.55, 1) * np.exp(-(np.hypot(x - cx, y - cy) / rng.uniform(0.07, 0.19)) ** 2))
    tiles[5] = np.clip(blob + 0.14 * np.exp(-d * 2.5), 0, 1) * edge
    # A soul: rounded head with hollow eyes, trailing off into a wavy tail.
    head = np.exp(-((x / 0.34) ** 2 + ((y + 0.28) / 0.36) ** 2) ** 1.5)
    tail = np.exp(-((x - 0.16 * np.sin(y * 6)) / (0.30 * np.clip(0.95 - y, 0.02, 2) ** 1.1)) ** 2) * np.clip((y + 0.3) * 4, 0, 1) * np.clip((0.95 - y) * 1.3, 0, 1)
    eyes = np.exp(-(((np.abs(x) - 0.135) / 0.065) ** 2 + ((y + 0.30) / 0.10) ** 2)) + 0.8 * np.exp(-((x / 0.06) ** 2 + ((y + 0.06) / 0.09) ** 2))
    tiles[6] = np.clip(np.maximum(head, tail * 0.8) - 0.9 * eyes, 0, 1) * 0.85 * edge + 0.10 * np.exp(-d * 2.5) * edge
    arms = np.abs(np.cos(a * 3)) ** 26 * np.clip(0.9 - d, 0, 1) + 0.6 * np.exp(-((d - 0.42) / 0.05) ** 2) * np.abs(np.cos(a * 3)) ** 4
    tiles[7] = np.clip(arms * 0.55 + 0.9 * np.exp(-(d / 0.30) ** 2) + 0.30 * np.exp(-d * 2.6), 0, 1) * edge
    hot = fractal(T, 31, 1.2, 3)
    tiles[8] = np.clip(np.clip((0.55 + wob(33, 0.25) - d) / 0.12, 0, 1) * (0.25 + 1.1 * np.clip(hot - 0.35, 0, 1) * 1.6) + 0.22 * np.exp(-d * 3.2), 0, 1) * edge
    tiles[9] = np.exp(-(x / 0.3) ** 2) * np.sin((y + 1) / 2 * np.pi) ** 2
    for i in range(4):
        n = fractal(T, 41 + i, 1.55, 1)
        m = fractal(T, 51 + i, 1.2, 4)
        tiles[12 + i] = np.clip((0.30 + 0.85 * n) * (0.75 + 0.35 * m) - 0.75 * d ** 1.6, 0, 1) ** 1.15 * edge
    save("particle/weather_atlas", np.concatenate([np.concatenate(tiles[i * 4:i * 4 + 4], 1) for i in range(4)], 0))

    # Logo: one wedge per biome around a burning core.
    n = 256
    axis = (np.arange(n) + 0.5) / n * 2 - 1
    x, y = np.meshgrid(axis, axis)
    d, a = np.hypot(x, y), np.arctan2(y, x)
    colors = np.array([[1.0, .42, .08], [.95, .08, .12], [.10, .85, .80], [.55, .85, .95], [.36, .32, .32]])
    turn = (a / (2 * np.pi) + 0.75 * d + 0.25 * (fractal(n, 61, 1.6) - .5)) % 1 * 5
    k = turn.astype(int) % 5
    f = np.clip((turn % 1 - 0.75) * 4, 0, 1)[..., None]
    col = colors[k] * (1 - f) + colors[(k + 1) % 5] * f
    glow = (0.25 + 0.9 * fractal(n, 62, 1.5, 2)) * np.clip(1.15 - d, 0, 1)
    img = col * glow[..., None] + np.exp(-(d / 0.16) ** 2)[..., None] * [1, .8, .5]
    for _ in range(140):
        cx, cy, s = *rng.uniform(-1, 1, 2), rng.uniform(.006, .02)
        img += np.exp(-(np.hypot(x - cx, y - cy) / s) ** 2)[..., None] * colors[rng.integers(5)] * 1.3
    Image.fromarray((np.clip(img, 0, 1) * 255).astype(np.uint8)).save(RES / "netherweather_logo.png", optimize=True)


def band(seconds, seed, center, octaves):
    """Noise around a frequency, made of whole cycles only: it loops seamlessly."""
    n = int(seconds * RATE)
    f = np.fft.rfftfreq(n, 1 / RATE)
    f[0] = 1e-3
    s = np.exp(-(np.log2(f / center) / octaves) ** 2) / np.sqrt(f) * np.exp(2j * np.pi * np.random.default_rng(seed).random(f.size))
    s[0] = 0
    out = np.fft.irfft(s, n)
    return out / out.std()


def lfo(seconds, seed, highest):
    t = np.arange(int(seconds * RATE)) / int(seconds * RATE)
    rng = np.random.default_rng(seed)
    out = sum(rng.normal() / k ** 0.5 * np.sin(2 * np.pi * (k * t + rng.random())) for k in range(1, highest + 1))
    return (out - out.min()) / (out.max() - out.min())


def howl(d, seed, center, width, highest):
    return sum(band(d, seed + i, center * 2 ** ((i - 2) * 0.45), width) * lfo(d, seed + 20 + i, highest) ** 1.9 / (1 + 0.35 * i) for i in range(6))


def crackle(d, seed, amount, low, high):
    n = int(d * RATE)
    out = np.zeros(n)
    rng = np.random.default_rng(seed)
    for _ in range(amount):
        m = int(rng.uniform(0.002, 0.02) * RATE)
        t = np.arange(m) / m
        pop = np.sin(2 * np.pi * rng.uniform(low, high) * t * m / RATE) * rng.standard_normal(m) * np.exp(-t * 6) * rng.uniform(0.1, 1) ** 2
        np.add.at(out, (rng.integers(n) + np.arange(m)) % n, pop)
    return out


def write(name, x, peak, fade=0.0):
    x = np.tanh(x / np.abs(x).max() * 1.4)
    x = x / np.abs(x).max() * peak
    if fade:
        n = int(fade * RATE)
        x[-n:] *= (np.linspace(1, 0, n) ** 2)[:, None]
    path = ASSETS / f"sounds/{name}.ogg"
    path.parent.mkdir(parents=True, exist_ok=True)
    subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-f", "s16le", "-ar", str(RATE), "-ac", str(x.shape[1]), "-i", "-",
                    "-map_metadata", "-1", "-fflags", "+bitexact", "-flags:a", "+bitexact", "-c:a", "libvorbis", "-q:a", "4", str(path)],
                   input=(x * 32767).astype("<i2").tobytes(), check=True)


def stereo(make):
    return np.stack([make(0), make(1)], -1)


def rumble(i):
    d = 5.5
    t = np.arange(int(d * RATE)) / RATE
    rng = np.random.default_rng(700 + i)
    roll = sum(rng.uniform(.3, 1) * np.exp(-np.clip(t - s, 0, None) * rng.uniform(1.4, 4)) * (1 - np.exp(-np.clip(t - s, 0, None) * 22)) for s in np.sort(rng.uniform(0, 2.4, 8)))
    x = band(d, 710 + i, 52, 0.9) * roll * np.exp(-t * 0.5) + 0.25 * band(d, 720 + i, 420, 1.2) * np.exp(-t * 5) * (1 - np.exp(-t * 60))
    write(f"rumble_{i}", x[:, None], 0.9, 1.5)


def sounds():
    d = 14
    jobs = [
        lambda: write("wind", stereo(lambda c: howl(d, 100 + 50 * c, 230, .25, 7) + .5 * band(d, 190 + c, 110, 1.0)), .7),
        lambda: write("ember_storm", stereo(lambda c: howl(d, 200 + 50 * c, 170, .35, 9) + .9 * band(d, 290 + c, 70, .9) * (.5 + .5 * lfo(d, 291 + c, 6)) + 2.6 * crackle(d, 295 + c, 700, 900, 5000)), .85),
        lambda: write("spore_storm", stereo(lambda c: .8 * howl(d, 300 + 50 * c, 300, .30, 8) + .35 * band(d, 390 + c, 3600, .9) * lfo(d, 391 + c, 9) + .7 * band(d, 393 + c, 95, .8) * (.4 + .6 * lfo(d, 395 + c, 4))), .75),
        lambda: write("soul_storm", stereo(lambda c: howl(d, 400 + 50 * c, 420, .10, 6) + .6 * howl(d, 420 + 50 * c, 640, .06, 9) + .45 * band(d, 490 + c, 2600, 1.1) * lfo(d, 491 + c, 7) + .5 * band(d, 493 + c, 85, .9)), .8),
        lambda: write("ash_storm", stereo(lambda c: howl(d, 500 + 50 * c, 130, .40, 10) + 1.3 * band(d, 590 + c, 48, .8) * (.5 + .5 * lfo(d, 591 + c, 8)) + .30 * band(d, 593 + c, 1900, 1.2) * lfo(d, 595 + c, 12) ** 2), .9),
    ] + [lambda i=i: rumble(i) for i in (1, 2, 3)]
    with ThreadPoolExecutor(4) as pool:
        for job in [pool.submit(j) for j in jobs]:
            job.result()


if __name__ == "__main__":
    textures()
    if "textures" not in sys.argv:
        sounds()
