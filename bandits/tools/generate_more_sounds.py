#!/usr/bin/env python3
"""Makes the voices of the dwarf bandits and the cannibals out of the finished bandit recordings (run generate_sounds.py first; numpy, scipy, ffmpeg).

Dwarfs: the same people, deeper and broader, with the echo of a mine. Cannibals: much deeper, rough like a growl, with breath, whispers and cracking bones."""
import json
import shutil
import subprocess
import zlib
from pathlib import Path
import numpy as np
from scipy.signal import butter, fftconvolve, resample_poly, sosfilt

ASSETS = Path(__file__).resolve().parent.parent / "src/main/resources/bandit_pack/assets"
SOURCE = ASSETS / "minecraft/sounds/bandits"
OUT = ASSETS / "bandits/sounds"
RATE = 44100


def read(name):
    raw = subprocess.run(["ffmpeg", "-loglevel", "error", "-i", str(SOURCE / f"{name}.ogg"), "-ar", str(RATE), "-ac", "1", "-f", "f32le", "-"], capture_output=True, check=True).stdout
    return np.frombuffer(raw, "<f4").astype(float)


def band(x, low, high):
    return sosfilt(butter(2, [low, high], "band", fs=RATE, output="sos"), x)


def deeper(x, factor, hold=0.5):
    """Lower voice. A part of the longer duration is taken back, so the words do not drag."""
    y = resample_poly(x, 1000, int(1000 * factor))
    speed = (1 / factor) ** hold
    raw = subprocess.run(["ffmpeg", "-loglevel", "error", "-f", "f32le", "-ar", str(RATE), "-ac", "1", "-i", "-", "-af", f"atempo={speed:.4f}", "-f", "f32le", "-"],
                         input=y.astype(np.float32).tobytes(), capture_output=True, check=True).stdout
    return np.frombuffer(raw, "<f4").astype(float)


def cave(x, seconds, share, r):
    t = np.arange(int(RATE * seconds)) / RATE
    echo = r.normal(size=len(t)) * np.exp(-t * 6.5 / seconds)
    echo = band(echo, 150, 2600)
    echo /= np.sqrt(np.sum(echo ** 2))
    return np.pad(x, (0, len(t) - 1)) + share * fftconvolve(x, echo)


def save(name, x, level):
    x = x[np.nonzero(np.abs(x) > 0.004 * np.abs(x).max())[0][0]:]
    last = np.nonzero(np.abs(x) > 0.01 * np.abs(x).max())[0][-1]
    x = x[:last + 1].copy()
    n = min(3000, len(x) // 3)
    x[-n:] *= np.linspace(1, 0, n)
    rms = np.sqrt(np.mean(x[np.abs(x) > 0.05 * np.abs(x).max()] ** 2))
    x = np.tanh(x * level / rms)
    path = OUT / f"{name}.ogg"
    path.parent.mkdir(parents=True, exist_ok=True)
    subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-f", "f32le", "-ar", str(RATE), "-ac", "1", "-i", "-", "-map_metadata", "-1", "-c:a", "libvorbis", "-q:a", "4", str(path)],
                   input=x.astype(np.float32).tobytes(), check=True)


def dwarf(name, factor):
    r = np.random.default_rng(zlib.crc32(name.encode()))
    x = deeper(read(name), factor, 0.6)
    x = x + 0.9 * band(x, 90, 320) + 0.25 * np.tanh(4 * band(x, 200, 900)) * np.abs(x).max()
    return cave(x, 0.7, 0.22, r)


def crack(r, count):
    """Bones that break: short hard clicks with a hollow ring."""
    out = np.zeros(int(RATE * 0.6))
    at = 0.02
    for _ in range(count):
        n = int(RATE * r.uniform(0.02, 0.05))
        t = np.arange(n) / RATE
        click = r.normal(size=n) * np.exp(-t * r.uniform(120, 260)) + 0.7 * np.sin(2 * np.pi * r.uniform(700, 1700) * t) * np.exp(-t * 130)
        i = int(at * RATE)
        out[i:i + n] += click[:len(out) - i] * r.uniform(0.4, 1)
        at += r.uniform(0.03, 0.12)
        if at > 0.5:
            break
    return out


def cannibal(name, factor, rough=0.6, whisper=0.0, cracks=0, echo=0.3):
    r = np.random.default_rng(zlib.crc32(("c" + name).encode()))
    x = deeper(read(name), factor, 0.75)
    t = np.arange(len(x)) / RATE
    wobble = np.cumsum(27 + 7 * np.convolve(r.normal(size=len(t)), np.ones(4000) / 63, "same")) / RATE
    growl = np.tanh(5 * x / np.abs(x).max()) * np.abs(x).max()
    y = (1 - rough) * x + rough * growl * (0.45 + 0.55 * (np.sin(2 * np.pi * wobble) > -0.2))
    if whisper:
        loud = np.sqrt(np.convolve(x * x, np.ones(900) / 900, "same"))
        y = y * (1 - whisper) + whisper * 2.5 * loud * band(r.normal(size=len(x)), 1200, 6000)
    if cracks:
        c = crack(r, cracks) * np.abs(y).max() * 0.8
        y = np.pad(y, (0, max(0, len(c) - len(y))))
        y[:len(c)] += c
    return cave(y, 1.1, echo, r)


def main():
    if OUT.exists():
        shutil.rmtree(OUT)
    files = {}

    def add(group, x, level=0.17):
        files.setdefault(group, [])
        name = f"{group}{len(files[group]) + 1}"
        save(name, x, level)
        files[group].append(name)

    for i in range(1, 35, 3):
        add("dwarf/line", dwarf(f"line{i}", 0.8 + 0.02 * (i % 4)))
    for i in range(1, 11, 2):
        add("dwarf/laugh", dwarf(f"laugh{i}", 0.78))
    for i in (1, 5, 9):
        add("dwarf/cough", dwarf(f"cough{i}", 0.84))
    for i in range(1, 9):
        add("dwarf/shout", dwarf(f"bow{i}", 0.8), 0.22)
    for i in range(1, 13, 2):
        add("dwarf/hurt", dwarf(f"hurt{i}", 0.8), 0.2)
    for i in range(1, 10, 2):
        add("dwarf/death", dwarf(f"death{i}", 0.8), 0.2)

    for i in range(1, 5):
        add("cannibal/whisper", cannibal(f"murmur{i}", 0.78, 0.2, 0.75), 0.1)
    for i in (2, 8, 14, 20, 26, 32):
        add("cannibal/growl", cannibal(f"line{i}", 0.62, 0.8))
    for i in (2, 6, 10):
        add("cannibal/laugh", cannibal(f"laugh{i}", 0.7, 0.55, cracks=3))
    for i in (2, 4, 6, 8):
        add("cannibal/hurt", cannibal(f"hurt{i}", 0.72, 0.6), 0.2)
    for i in (2, 4, 6):
        add("cannibal/death", cannibal(f"death{i}", 0.64, 0.6, cracks=5), 0.2)
    for i in (1, 2, 3):
        add("cannibal/crack", cave(crack(np.random.default_rng(40 + i), 7), 0.5, 0.25, np.random.default_rng(i)), 0.14)
    for i in (3, 5, 7):
        add("cannibal/roar", cannibal(f"death{i}", 0.5, 0.85, echo=0.5), 0.24)
    for i in (11, 17, 29):
        add("cannibal/chief", cannibal(f"line{i}", 0.5, 0.8, echo=0.4), 0.19)
    for i in (1, 3, 10):
        add("cannibal/chief_hurt", cannibal(f"hurt{i}", 0.52, 0.7), 0.21)

    def entries(*groups):
        return [{"name": f"bandits:{n}", "weight": w, "pitch": p, "volume": v} for group, w, p, v in groups for n in files[group]]

    def event(subtitle, *groups, replace=False):
        out = {"subtitle": subtitle, "sounds": entries(*groups)}
        return {"replace": True, **out} if replace else out

    own = {"entity.dwarf.ambient": event("subtitles.bandits.dwarf.ambient", ("dwarf/line", 4, 1, 1), ("dwarf/laugh", 4, 1, 1), ("dwarf/cough", 2, 1, .8)),
           "entity.dwarf.hurt": event("subtitles.bandits.dwarf.hurt", ("dwarf/hurt", 1, 1, 1)), "entity.dwarf.death": event("subtitles.bandits.dwarf.death", ("dwarf/death", 1, 1, 1)),
           "entity.dwarf.shout": event("subtitles.bandits.dwarf.shout", ("dwarf/shout", 1, 1, 1))}
    c = "subtitles.bandits.cannibal."
    theirs = {"entity.preserved.idle": event(c + "ambient", ("cannibal/whisper", 3, 1, 1), ("cannibal/growl", 3, 1, 1), ("cannibal/laugh", 2, 1, 1), ("cannibal/crack", 2, 1, .8), replace=True),
              "entity.preserved.hurt": event(c + "hurt", ("cannibal/hurt", 1, 1, 1), replace=True),
              "entity.preserved.death": event(c + "death", ("cannibal/death", 1, 1, 1), replace=True),
              "entity.berserker.idle": event(c + "chief_ambient", ("cannibal/chief", 1, 1, 1), replace=True),
              "entity.berserker.hurt": event(c + "chief_hurt", ("cannibal/chief_hurt", 1, 1, 1), replace=True),
              "entity.berserker.death": event(c + "chief_death", ("cannibal/roar", 1, .85, 1), replace=True),
              "entity.berserker.roar": event(c + "chief_roar", ("cannibal/roar", 1, 1, 1), replace=True)}
    for namespace, sounds in (("bandits", own), ("galosphere", theirs)):
        path = ASSETS / namespace / "sounds.json"
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(json.dumps(sounds, indent=1))
    credits = ASSETS.parent / "CREDITS.txt"
    note = "\nDwarf bandits and cannibals: the recordings above, changed (deeper, rougher, with echo) for this mod. The same licences apply.\n"
    if note not in credits.read_text("utf-8"):
        credits.write_text(credits.read_text("utf-8") + note, "utf-8")
    print(sum(map(len, files.values())), "more sounds")


if __name__ == "__main__":
    main()
