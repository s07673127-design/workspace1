#!/usr/bin/env python3
"""Speaks and synthesises all bandit sounds and writes sounds.json.

  pip install kokoro-onnx soundfile scipy      (ffmpeg with libvorbis must be installed)
  python3 tools/generate_sounds.py <folder with kokoro-v1.0.onnx and voices-v1.0.bin>
"""
import json, subprocess, sys
from pathlib import Path
import numpy as np

MC = Path(__file__).resolve().parent.parent / "pack/assets/minecraft"
OUT = MC / "sounds/bandits"
RATE = 44100
VOICES = [("am_onyx", -1.5), ("am_fenrir", -1.0), ("am_michael", -2.0), ("bm_george", -1.5), ("bm_lewis", -0.5), ("am_puck", -1.5)]
LINES = ["Your money or your life!", "This road belongs to us.", "Empty your pockets, traveler.", "Look what we have here.", "I smell gold.",
         "Did you hear that?", "Nobody passes for free.", "The boss wants his share.", "Keep your eyes open, boys.", "Somebody is out there.",
         "Easy coin tonight.", "I am getting hungry.", "Come out, come out.", "That is a nice pair of boots.", "There is a toll on this road.",
         "Do not wake the captain.", "I hate night watch.", "Hand it over, all of it."]
BOW = ["I never miss.", "Stay in the shadows.", "I have a clear shot.", "Count your arrows, lads.", "Hold still.", "The wind is good tonight.",
       "One shot, one purse.", "I see you.", "Quiet. Listen."]
# phonemes: grunts are not words, the voice model would spell them
PAIN = ["ˈɑːɡ!", "ˈʌɡ!", "ˈɑː!", "hˈʌɡ!", "ˈɑːɹ!", "ˈuːf!"]
DEATH = ["ˈɑːɑːɡ...", "ˈuːɑː...", "nˈoʊoʊ...", "ˈʌɡ... ɑː..."]
MURMUR = ["hˈʌm...", "hˈɛh.", "m-hˈʌm.", "ˈɑː...", "hˈɑː hɑː hɑː."]


def pitch(x, rate, semitones):
    from scipy.signal import resample_poly
    ratio = 2 ** (-semitones / 12)
    return resample_poly(x, int(round(RATE * ratio)) // 10, rate // 10)


def shape(x, body=1.0, drive=1.6):
    """Rougher and closer: chest resonance, a little saturation, no silence at the ends."""
    from scipy.signal import butter, sosfilt
    x = x / (np.abs(x).max() + 1e-9)
    low = sosfilt(butter(2, [110, 320], "band", fs=RATE, output="sos"), x)
    x = np.tanh((x + low * 0.7 * body) * drive)
    x = sosfilt(butter(2, [80, 8500], "band", fs=RATE, output="sos"), x)
    on = np.nonzero(np.abs(x) > 0.02 * np.abs(x).max())[0]
    x = x[max(0, on[0] - 300): on[-1] + 2500]
    x[:200] *= np.linspace(0, 1, 200)
    x[-2200:] *= np.linspace(1, 0, 2200)
    return x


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


def coins(seed):
    r = np.random.default_rng(seed)
    out = np.zeros(int(RATE * 1.1))
    for i in range(7):
        at = int(RATE * (0.04 + 0.09 * i + r.uniform(0, 0.05)))
        n = min(int(RATE * 0.35), len(out) - at)
        t = np.arange(n) / RATE
        base = r.uniform(3300, 5200)
        out[at:at + n] += sum(np.sin(2 * np.pi * base * m * t + r.uniform(0, 6)) * np.exp(-t * (16 + 9 * m)) / m for m in (1, 1.51, 2.36)) * r.uniform(0.4, 1)
    return out


def step(seed):
    """A boot on the ground with a jingle of the belt."""
    from scipy.signal import butter, sosfilt
    r = np.random.default_rng(seed)
    n = int(RATE * 0.22)
    t = np.arange(n) / RATE
    noise = r.normal(size=n)
    heel = sosfilt(butter(2, [70, 420], "band", fs=RATE, output="sos"), noise) * np.exp(-t * 38) * 3
    sole = sosfilt(butter(2, [900, 3800], "band", fs=RATE, output="sos"), noise) * np.exp(-((t - 0.05) / 0.03) ** 2) * 0.5
    leather = np.sin(2 * np.pi * r.uniform(2600, 3400) * t) * np.exp(-np.abs(t - 0.07) * 45) * 0.06
    return heel + sole + leather


def main(models):
    from kokoro_onnx import Kokoro
    speaker = Kokoro(str(Path(models) / "kokoro-v1.0.onnx"), str(Path(models) / "voices-v1.0.bin"))
    names = {k: [] for k in ("line", "bow", "hurt", "death", "murmur", "whistle", "coins", "step")}
    seconds = 0

    def add(kind, x, level=0.17):
        nonlocal seconds
        name = f"{kind}{len(names[kind]) + 1}"
        seconds += save(name, x, level)
        names[kind].append(name)

    def say(kind, texts, each, speed, phonemes, level, deeper=0.0):
        for i, text in enumerate(texts):
            for j in range(each):
                voice, semitones = VOICES[(i + j * (3 if each == 2 else 1)) % len(VOICES)]
                x, rate = speaker.create(text, voice=voice, speed=speed, lang="en-us", is_phonemes=phonemes)
                add(kind, shape(pitch(np.asarray(x, float), rate, semitones + deeper), drive=2.4 if phonemes else 1.6), level)

    say("line", LINES, 1, 0.98, False, 0.16)
    say("bow", BOW, 1, 0.95, False, 0.14)
    say("hurt", PAIN, 2, 1.15, True, 0.22)
    say("death", DEATH, 2, 0.8, True, 0.2, -0.7)
    say("murmur", MURMUR, 2, 0.85, True, 0.11, -0.5)
    a = 1318.5
    for i, tune in enumerate((((0, .22), (3, .22), (7, .4), (5, .2), (3, .2), (0, .5)), ((7, .3), (5, .15), (7, .3), (10, .3), (7, .6)),
                              ((0, .18), (2, .18), (3, .36), (0, .18), (-2, .18), (0, .55)))):
        add("whistle", whistle([(a * 2 ** (n / 12), d) for n, d in tune], i), 0.045)
    for i in range(3):
        add("coins", coins(i), 0.07)
    for i in range(5):
        add("step", step(i), 0.12)

    def entries(*groups):
        return [{"name": f"bandits/{n}", "volume": v, "pitch": p, "weight": w} for kind, v, p, w in groups for n in names[kind]]

    def ambient(p, archer):
        # Quiet noises most of the time, words now and then: a mob is heard every few seconds.
        lines = [("bow", 0.9, p, 2)] if archer else []
        return entries(("murmur", 0.8, p, 5), ("whistle", 0.7, 1.0, 5), ("coins", 0.7, 1.0, 5), ("line", 1.0, p, 1), *lines)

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
