#!/usr/bin/env python3
"""Cuts all bandit sounds out of recordings of real people and writes sounds.json.

  python3 tools/generate_sounds.py <folder>      (numpy, scipy and ffmpeg with libvorbis must be installed)

The folder holds clones of https://github.com/karolpiczak/ESC-50, https://github.com/wesnoth/wesnoth and https://github.com/0ad/0ad.
clips.txt names the recordings, pack/CREDITS.txt their authors. The bandits speak Old Persian and Egyptian.
"""
import json, shutil, subprocess, sys
from pathlib import Path
import numpy as np

MC = Path(__file__).resolve().parent.parent / "src/main/resources/bandit_pack/assets/minecraft"
OUT = MC / "sounds/bandits"
RATE = 44100
CLIPS = [l.strip().split("|") for l in (Path(__file__).parent / "clips.txt").read_text().splitlines() if l and l[0] != "#"]


def ends(x, threshold=0.02, tail=2500):
    on = np.nonzero(np.abs(x) > threshold * np.abs(x).max())[0]
    x = x[max(0, on[0] - 400): on[-1] + tail].copy()
    x[:200] *= np.linspace(0, 1, 200)
    n = min(2200, len(x) // 2)
    x[-n:] *= np.linspace(1, 0, n) ** 2
    return x


def recording(folder, clip):
    path = next(Path(folder).glob(f"ESC-50/audio/{clip}-*"), None) or next(Path(folder).glob(f"wesnoth/data/core/sounds/{clip}.*"), None)
    if "/" in clip:
        path = Path(folder) / "0ad/binaries/data/mods/public/audio/voice" / clip.replace("/", "/civ/")
        path = path.with_name(path.name + ".ogg")
    # Reads the file, takes the rumble out and lowers constant background noise.
    raw = subprocess.run(["ffmpeg", "-loglevel", "error", "-i", str(path), "-af", "highpass=f=70,afftdn=nr=14:nf=-45:tn=1", "-ar", str(RATE), "-ac", "1",
                          "-f", "f32le", "-"], capture_output=True, check=True).stdout
    return np.frombuffer(raw, "<f4").astype(float)


def loudness(x, window=882):
    k = np.ones(window) / window
    return np.sqrt(np.convolve(x * x, k, "same"))


def phrase(x, longest, pause=0.45):
    """The loudest part of a recording that is not interrupted by a longer pause."""
    e = loudness(x)
    on = np.nonzero(e > 0.06 * e.max())[0]
    cuts = np.nonzero(np.diff(on) > pause * RATE)[0]
    parts = [(p[0], p[-1]) for p in np.split(on, cuts + 1)]
    top = e.argmax()
    a, b = next(p for p in parts if p[0] <= top <= p[1])
    if b - a > longest * RATE:
        b = a + int(longest * RATE) if top < a + longest * RATE * 0.8 else b
        a = max(a, b - int(longest * RATE))
        # do not stop in the middle of a syllable
        tail = e[int(b - 0.5 * RATE):b]
        b = int(b - 0.5 * RATE) + tail.argmin()
    return ends(x[max(0, a - 900):b + 2500], 0.012, 1200)


def steps(x, count):
    """Single steps of somebody who walks."""
    e = loudness(x, 1323)
    out = []
    e2 = e.copy()
    while len(out) < count and e2.max() > 0.35 * e.max():
        i = e2.argmax()
        a, b = max(0, i - int(0.07 * RATE)), i + int(0.2 * RATE)
        if b < len(x):
            out.append(ends(x[a:b], 0.03, 800))
        e2[max(0, i - int(0.3 * RATE)): i + int(0.3 * RATE)] = 0
    return out


def save(name, x, level=0.17):
    rms = np.sqrt(np.mean(x[np.abs(x) > 0.05 * np.abs(x).max()] ** 2))
    x = x * level / rms
    x = np.tanh(x * 1.05) * 0.95 if np.abs(x).max() > 0.95 else x
    path = OUT / f"{name}.ogg"
    path.parent.mkdir(parents=True, exist_ok=True)
    subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-f", "f32le", "-ar", str(RATE), "-ac", "1", "-i", "-", "-map_metadata", "-1", "-c:a",
                    "libvorbis", "-q:a", "4", str(path)], input=x.astype(np.float32).tobytes(), check=True)
    return len(x) / RATE


def whistle(notes, seed):
    """Somebody whistles to himself: a sine with vibrato and breath."""
    r = np.random.default_rng(seed)
    f = np.concatenate([np.full(int(RATE * d), h) for h, d in notes])
    k = np.ones(1400) / 1400
    f = np.convolve(np.pad(f, 1400, "edge"), k, "same")[1400:-1400]
    t = np.arange(len(f)) / RATE
    f = f * (1 + 0.006 * np.sin(2 * np.pi * 5.4 * t))
    loud = np.concatenate([np.hanning(int(RATE * d)) ** 0.35 for _, d in notes])
    breath = np.convolve(r.normal(size=len(f)), [1, -0.9], "same") * 0.03
    return (np.sin(2 * np.pi * np.cumsum(f) / RATE) + breath) * loud


def main(recordings):
    names = {k: [] for k in ("line", "bow", "murmur", "cough", "laugh", "breath", "hurt", "death", "whistle", "coins", "step")}
    seconds = 0

    def add(kind, x, level=0.17):
        nonlocal seconds
        name = f"{kind}{len(names[kind]) + 1}"
        seconds += save(name, x, level)
        names[kind].append(name)

    if OUT.exists():
        shutil.rmtree(OUT)
    for kind, clips in CLIPS:
        for clip in clips.split():
            x = recording(recordings, clip)
            if kind == "step":
                for one in steps(x, 2):
                    add(kind, one, 0.1)
            else:
                level, longest = {"line": (0.16, 3), "bow": (0.15, 2), "murmur": (0.07, 3), "cough": (0.17, 2.2), "laugh": (0.16, 2.6), "breath": (0.05, 2.5), "hurt": (0.2, 1), "death": (0.2, 2), "coins": (0.06, 1.2)}[kind]
                add(kind, phrase(x, longest), level)
    add("whistle", whistle([(1318.5 * 2 ** (n / 12), d) for n, d in ((7, .3), (5, .15), (7, .3), (10, .3), (7, .6))], 1), 0.035)

    def entries(*groups):
        return [{"name": f"bandits/{n}", "volume": v, "pitch": p, "weight": w} for kind, v, p, w in groups for n in names[kind]]

    def ambient(p, archer):
        # weights: the groups have different sizes; what counts is about 40 % speech, 25 % coughs, 15 % laughs, 20 % the rest
        def group(kind, volume, share, pitch=p):
            return kind, volume, pitch, max(1, round(share * 20 / len(names[kind])))
        # every sentence in a lower and a higher voice
        shares = (("line", 1.0, 14), ("bow", 0.9, 6)) if archer else (("line", 1.0, 17), ("bow", 1.0, 3))
        speech = [group(kind, volume, share, round(p * q, 2)) for kind, volume, share in shares for q in (0.92, 1.05)]
        return entries(*speech, group("cough", 0.9, 25), group("laugh", 0.9, 15), group("murmur", 0.9, 8), group("breath", 0.8, 6),
                       group("whistle", 0.6, 3, 1.0), group("coins", 0.7, 3, 1.0))

    sounds = {}
    for mob, p, archer in (("zombie", 1.0, False), ("husk", 0.94, False), ("drowned", 0.9, False), ("skeleton", 1.04, True), ("stray", 0.97, True)):
        for event, kinds in (("ambient", None), ("hurt", ("hurt", 1.0, p, 1)), ("death", ("death", 1.0, p, 1)), ("step", ("step", 1.0, p, 1))):
            key = f"entity.{mob}.{event}"
            sounds[key] = {"replace": True, "subtitle": f"subtitles.entity.{mob}.{event}" if event != "step" else "subtitles.block.generic.footsteps",
                           "sounds": entries(kinds) if kinds else ambient(p, archer)}
    for event in ("ambient", "hurt", "death"):
        sounds[f"entity.drowned.{event}_water"] = {**sounds[f"entity.drowned.{event}"], "subtitle": f"subtitles.entity.drowned.{event}_water"
                                                  if event == "ambient" else f"subtitles.entity.drowned.{event}"}
    (MC / "sounds.json").write_text(json.dumps(sounds, indent=1))
    print(sum(map(len, names.values())), "sounds,", round(seconds), "seconds")


if __name__ == "__main__":
    main(sys.argv[1])
