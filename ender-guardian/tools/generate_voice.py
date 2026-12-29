#!/usr/bin/env python3
"""Speaks every line of voice_lines.txt with the Kokoro voice model and writes one OGG file per line.

  pip install kokoro-onnx soundfile scipy      (ffmpeg with libvorbis must be installed)
  python3 tools/generate_voice.py <folder with kokoro-v1.0.onnx and voices-v1.0.bin> [start of a name ...]

Any file in assets/enderguardian/sounds/voice can be replaced by a recording with the same name; run
`python3 tools/generate_voice.py --envelopes` afterwards so that the mouth moves with the new recording.
"""
import json, subprocess, sys
from pathlib import Path
import numpy as np
import soundfile as sf

ROOT = Path(__file__).resolve().parent
OUT = ROOT.parent / "src/main/resources/assets/enderguardian/sounds/voice"
ENVELOPES = ROOT.parent / "src/main/resources/assets/enderguardian/voice_envelopes.json"
RATE = 44100
# speaking rate and pitch in semitones
MOODS = {"neutral": (0.93, -1.2), "curious": (0.95, -0.8), "happy": (0.95, -0.6), "sad": (0.86, -1.5), "angry": (0.97, -2.2),
         "protective": (1.04, -1.2), "bored": (0.84, -1.5), "annoyed": (0.99, -1.7), "tired": (0.78, -1.8), "excited": (1.08, -0.2)}


def lines():
    seen = {}
    for row in (ROOT / "voice_lines.txt").read_text("utf-8").splitlines():
        if row and row[0] != "#":
            topic, mood, en, ru = row.split("|")
            seen[topic] = seen.get(topic, 0) + 1
            yield f"{topic}.{seen[topic]}", topic, mood, en, ru


def reverb(x, seconds=0.9, seed=7):
    """A large, soft room: the hall of an old being, still close enough to understand every word."""
    from scipy.signal import butter, fftconvolve, sosfilt
    r = np.random.default_rng(seed)
    t = np.arange(int(RATE * seconds)) / RATE
    tail = r.normal(size=(2, len(t))).mean(0) * np.exp(-t * 6.5)
    tail = sosfilt(butter(2, [250, 4200], "band", fs=RATE, output="sos"), tail)
    tail[: int(0.018 * RATE)] = 0
    wet = fftconvolve(np.pad(x, (0, len(t))), tail / np.sqrt((tail ** 2).sum()))[: len(x) + len(t)]
    return np.pad(x, (0, len(t))) + 0.10 * wet


def shift(x, semitones):
    f = 2 ** (semitones / 12)
    cmd = ["ffmpeg", "-v", "error", "-f", "f32le", "-ar", str(RATE), "-ac", "1", "-i", "-", "-af",
           f"asetrate={RATE * f},aresample={RATE},atempo={1 / f}", "-f", "f32le", "-"]
    return np.frombuffer(subprocess.run(cmd, input=x.astype("<f4").tobytes(), capture_output=True, check=True).stdout, "<f4")


def speak(model, voice, text, mood):
    from scipy.signal import butter, resample_poly, sosfilt
    speed, pitch = MOODS[mood]
    raw, rate = model.create(text, voice=voice, speed=speed, lang="en-us")
    x = resample_poly(raw, RATE, rate)
    x = shift(x, pitch)
    low = sosfilt(butter(2, 900, fs=RATE, output="sos"), shift(x, -12))
    n = min(len(x), len(low))
    x = x[:n] + (0.22 if mood == "angry" else 0.06) * low[:n]          # a trace of something much larger
    x = np.concatenate([np.zeros(int(0.04 * RATE)), x])
    x = reverb(x)
    loud = np.sqrt(np.mean(x[np.abs(x) > 0.02] ** 2))
    x = np.tanh(x * 0.17 / loud * 1.15) / 1.05
    end = np.nonzero(np.abs(x) > 0.004)[0][-1]
    x = x[: end + 400]
    x[-400:] *= np.linspace(1, 0, 400)
    return x


def envelope(path):
    """Loudness 20 times a second as digits 0 to 9, for the movement of the mouth."""
    x, rate = sf.read(path)
    step = rate // 20
    e = np.array([np.sqrt(np.mean(x[i: i + step] ** 2)) for i in range(0, len(x), step)])
    e = np.clip((e - 0.012) / max(np.percentile(e, 95) - 0.012, 1e-3), 0, 1)
    return "".join(str(int(round(v * 9))) for v in e)


if __name__ == "__main__":
    OUT.mkdir(parents=True, exist_ok=True)
    if sys.argv[1] != "--envelopes":
        from kokoro_onnx import Kokoro
        folder, wanted = Path(sys.argv[1]), sys.argv[2:]
        model = Kokoro(str(folder / "kokoro-v1.0.onnx"), str(folder / "voices-v1.0.bin"))
        voice = 0.7 * model.get_voice_style("af_heart") + 0.3 * model.get_voice_style("af_bella")
        for name, _, mood, text, _ in lines():
            if not wanted or any(name.startswith(w) for w in wanted):
                x = speak(model, voice, text, mood)
                subprocess.run(["ffmpeg", "-v", "error", "-y", "-f", "f32le", "-ar", str(RATE), "-ac", "1", "-i", "-", "-c:a", "libvorbis",
                                "-q:a", "2", "-map_metadata", "-1", str(OUT / f"{name}.ogg")], input=x.astype("<f4").tobytes(), check=True)
    names = [n for n, *_ in lines()]
    ENVELOPES.write_text(json.dumps({n: envelope(OUT / f"{n}.ogg") for n in names}, indent=1) + "\n")
